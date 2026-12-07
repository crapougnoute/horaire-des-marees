package com.tidalwatch.core.provider.demo

import com.tidalwatch.core.catalog.PortCatalog
import com.tidalwatch.core.model.DataSource
import com.tidalwatch.core.model.Port
import com.tidalwatch.core.model.TideDataSet
import com.tidalwatch.core.model.TideEvent
import com.tidalwatch.core.model.TideHeight
import com.tidalwatch.core.model.TideType
import com.tidalwatch.core.provider.TideDataProvider
import com.tidalwatch.core.provider.TideProviderException
import com.tidalwatch.core.tide.CoefficientCalculator
import java.time.Clock
import java.time.Duration
import java.time.Instant
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos

/**
 * ⚠️ DONNÉES FICTIVES. Courbe synthétique (quelques ondes de période réaliste, amplitudes et phases
 * arbitraires) destinée à tester l'interface sans clé API. Ce ne sont PAS des prédictions :
 * l'application affiche un bandeau « DÉMO » partout où ces données apparaissent.
 */
class DemoTideProvider(private val clock: Clock = Clock.systemUTC()) : TideDataProvider {

    override val source = DataSource.DEMO

    override suspend fun fetch(port: Port, from: Instant, span: Duration): TideDataSet {
        if (!port.dataAvailable) throw TideProviderException.StationUnavailable(port.name)
        val seed = abs(port.id.hashCode() % 360).toDouble()
        val heights = sample(from, span, seed)
        var events = extrema(heights)
        if (port.coefficientApplicable) {
            val brestSeed = abs(PortCatalog.COEFFICIENT_REFERENCE_ID.hashCode() % 360).toDouble()
            val brest = extrema(sample(from.minus(Duration.ofHours(12)), span.plusHours(24), brestSeed))
            events = CoefficientCalculator.apply(events, brest)
        }
        return TideDataSet(
            portId = port.id,
            source = source,
            events = events,
            heights = heights.filterIndexed { i, _ -> i % 6 == 0 }, // pas de 30 min comme une vraie API
            fetchedAt = clock.instant(),
            sourceStationName = "Démonstration (données fictives)",
            datum = "DÉMO",
            copyright = null,
        )
    }

    /** Somme d'ondes (périodes M2, S2, N2, K1, O1) : uniquement pour la forme de la courbe. */
    private fun sample(from: Instant, span: Duration, seed: Double): List<TideHeight> {
        val waves = listOf(
            Triple(12.4206012, 1.9, seed),
            Triple(12.0, 0.7, seed * 1.3),
            Triple(12.6583482, 0.4, seed * 0.7),
            Triple(23.9344696, 0.08, seed * 0.5),
            Triple(25.8193417, 0.07, seed * 0.2),
        )
        val step = Duration.ofMinutes(5)
        val out = ArrayList<TideHeight>()
        var t = from
        val end = from.plus(span)
        while (!t.isAfter(end)) {
            val hours = t.epochSecond / 3600.0
            val h = 3.8 + waves.sumOf { (period, amp, phase) -> amp * cos(2 * PI * hours / period + Math.toRadians(phase)) }
            out += TideHeight(t, (h * 100).toLong() / 100.0)
            t = t.plus(step)
        }
        return out
    }

    private fun extrema(heights: List<TideHeight>): List<TideEvent> {
        val out = ArrayList<TideEvent>()
        for (i in 1 until heights.size - 1) {
            val (p, c, n) = Triple(heights[i - 1].heightM, heights[i].heightM, heights[i + 1].heightM)
            if (c > p && c >= n) out += TideEvent(heights[i].time, c, TideType.HIGH)
            if (c < p && c <= n) out += TideEvent(heights[i].time, c, TideType.LOW)
        }
        return out
    }
}
