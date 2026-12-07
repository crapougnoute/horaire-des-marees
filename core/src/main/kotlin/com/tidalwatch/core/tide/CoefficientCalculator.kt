package com.tidalwatch.core.tide

import com.tidalwatch.core.model.TideEvent
import com.tidalwatch.core.model.TideType
import java.time.Duration
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Coefficient de marée calculé (approximation).
 *
 * Le coefficient officiel français est publié par le SHOM à partir de la composante semi-diurne
 * de la marée à Brest : C = (H − N0) / U × 100, U = 3,05 m (unité de hauteur à Brest).
 * Faute d'accès libre aux coefficients officiels, on l'approche par le marnage de Brest :
 * C ≈ marnage / (2 U) × 100 = marnage / 6,10 m × 100, borné à 20–120.
 * Écart typique observé : quelques points. Il est toujours affiché comme « calculé ».
 */
object CoefficientCalculator {
    const val BREST_HEIGHT_UNIT_M = 3.05
    const val MIN = 20
    const val MAX = 120

    fun fromRange(rangeM: Double): Int =
        (rangeM / (2 * BREST_HEIGHT_UNIT_M) * 100).roundToInt().coerceIn(MIN, MAX)

    /** Coefficient de chaque pleine mer de Brest (moyenne des basses mers encadrantes). */
    fun brestCoefficients(brestEvents: List<TideEvent>): List<Pair<TideEvent, Int>> {
        val sorted = brestEvents.sortedBy { it.time }
        return sorted.mapIndexedNotNull { i, e ->
            if (e.type != TideType.HIGH) return@mapIndexedNotNull null
            val lows = listOfNotNull(
                sorted.getOrNull(i - 1)?.takeIf { it.type == TideType.LOW },
                sorted.getOrNull(i + 1)?.takeIf { it.type == TideType.LOW },
            )
            if (lows.isEmpty()) return@mapIndexedNotNull null
            e to fromRange(e.heightM - lows.map { it.heightM }.average())
        }
    }

    /**
     * Attribue à chaque pleine mer du port le coefficient de la pleine mer de Brest la plus proche
     * dans le temps (moins de 13 h d'écart), comme le font les annuaires de marée.
     */
    fun apply(portEvents: List<TideEvent>, brestEvents: List<TideEvent>): List<TideEvent> {
        val ref = brestCoefficients(brestEvents)
        if (ref.isEmpty()) return portEvents
        return portEvents.map { e ->
            if (e.type != TideType.HIGH) return@map e.copy(coefficient = null)
            val best = ref.minBy { abs(Duration.between(it.first.time, e.time).seconds) }
            val gap = abs(Duration.between(best.first.time, e.time).toHours())
            e.copy(coefficient = if (gap <= 13) best.second else null)
        }
    }
}
