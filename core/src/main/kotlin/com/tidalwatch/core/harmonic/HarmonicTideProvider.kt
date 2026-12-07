package com.tidalwatch.core.harmonic

import com.tidalwatch.core.catalog.PortCatalog
import com.tidalwatch.core.model.DataSource
import com.tidalwatch.core.model.Port
import com.tidalwatch.core.model.TideDataSet
import com.tidalwatch.core.model.TideEvent
import com.tidalwatch.core.model.TideType
import com.tidalwatch.core.provider.TideDataProvider
import com.tidalwatch.core.provider.TideProviderException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Clock
import java.time.Duration
import java.time.Instant
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Prédictions calculées sur la montre à partir de constantes harmoniques ouvertes :
 * aucune clé, aucun réseau, disponibles immédiatement et pour n'importe quelle date.
 * Validé contre l'annuaire officiel de Brest (écarts ≤ 6 min et ≤ 7 cm, voir tests).
 */
class HarmonicTideProvider(private val clock: Clock = Clock.systemUTC()) : TideDataProvider {

    override val source = DataSource.HARMONIC

    private val predictors = HashMap<String, HarmonicPredictor>()

    @Synchronized
    private fun predictor(portId: String): HarmonicPredictor? =
        predictors[portId] ?: station(portId)?.let { HarmonicPredictor(it).also { p -> predictors[portId] = p } }

    override suspend fun fetch(port: Port, from: Instant, span: Duration): TideDataSet = withContext(Dispatchers.Default) {
        if (!port.dataAvailable) throw TideProviderException.StationUnavailable(port.name)
        val p = predictor(port.id) ?: throw TideProviderException.StationUnavailable(port.name)
        var events = p.extrema(from, span)
        if (port.coefficientApplicable) events = Coefficients.apply(events, Coefficients.brest(from.minus(HALF_DAY), span.plus(HALF_DAY).plus(HALF_DAY)))
        TideDataSet(
            portId = port.id,
            source = source,
            events = events,
            heights = p.series(from, span, Duration.ofMinutes(10)),
            fetchedAt = clock.instant(),
            sourceStationName = stationLabel(port.id),
            datum = datum(port.id),
            copyright = ATTRIBUTION,
        )
    }

    companion object {
        private val HALF_DAY: Duration = Duration.ofHours(12)
        const val ATTRIBUTION = "Constantes harmoniques : TICON-3, Hart-Davis, Dettmering & Seitz (2022), " +
            "PANGAEA, doi:10.1594/PANGAEA.951610 (CC BY 4.0). Niveaux moyens : Références Altimétriques " +
            "Maritimes, Shom (Licence Ouverte 2.0). Noms de lieux : GeoNames (CC BY 4.0). Calcul de l'application Horaire des Marées, non validé par le Shom."

        private fun station(portId: String): HarmonicStation? =
            HarmonicData.stations[portId] ?: WorldStations.entries[portId]?.station

        fun hasStation(portId: String): Boolean = portId in HarmonicData.stations || portId in WorldStations.entries

        /** Zéro hydrographique (Shom) en France ; ailleurs, plus basse mer astronomique estimée par le calcul. */
        fun datum(portId: String): String =
            if (WorldStations.entries[portId]?.chartDatum == false) "≈ plus basse mer (estimée)" else "ZH"

        fun stationLabel(portId: String): String? =
            (HarmonicData.stations[portId] ?: WorldStations.entries[portId]?.station)
                ?.let { "${it.ramSite} (marégraphe, mesures ${it.records})" }
    }
}

/**
 * Coefficients de marée calculés comme le Shom : à partir de la seule marée semi-diurne à Brest,
 * C = demi-marnage semi-diurne / U × 100 avec U = 3,05 m (unité de hauteur de Brest).
 * Écart observé avec l'annuaire officiel : ±1 point.
 */
object Coefficients {
    const val BREST_HEIGHT_UNIT_M = 3.05
    const val MIN = 20
    const val MAX = 120

    private val SEMI_DIURNAL = setOf("M2", "S2", "N2", "K2", "2N2", "MI2", "NI2", "L2", "T2", "LM2", "EP2", "R2", "MKS", "MA2", "MB2")

    private val brestSemi by lazy {
        HarmonicPredictor(HarmonicData.stations.getValue(PortCatalog.COEFFICIENT_REFERENCE_ID)) { it in SEMI_DIURNAL }
    }

    /** Coefficient de chaque pleine mer de Brest sur la période. */
    @Synchronized
    fun brest(from: Instant, span: Duration): List<Pair<Instant, Int>> {
        val ev = brestSemi.extrema(from, span)
        return ev.indices.filter { ev[it].type == TideType.HIGH }.mapNotNull { i ->
            val lows = listOfNotNull(ev.getOrNull(i - 1), ev.getOrNull(i + 1)).map { it.heightM }
            if (lows.isEmpty()) return@mapNotNull null
            val halfRange = (ev[i].heightM - lows.average()) / 2
            ev[i].time to (halfRange / BREST_HEIGHT_UNIT_M * 100).roundToInt().coerceIn(MIN, MAX)
        }
    }

    /** Chaque pleine mer du port reçoit le coefficient de la pleine mer de Brest la plus proche (< 13 h). */
    fun apply(portEvents: List<TideEvent>, brest: List<Pair<Instant, Int>>): List<TideEvent> {
        if (brest.isEmpty()) return portEvents
        return portEvents.map { e ->
            if (e.type != TideType.HIGH) return@map e.copy(coefficient = null)
            val best = brest.minBy { abs(Duration.between(it.first, e.time).seconds) }
            e.copy(coefficient = if (abs(Duration.between(best.first, e.time).toHours()) <= 13) best.second else null)
        }
    }
}
