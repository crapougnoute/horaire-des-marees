package com.tidalwatch.core.tide

import com.tidalwatch.core.model.TideDataSet
import com.tidalwatch.core.model.TideEvent
import com.tidalwatch.core.model.TideHeight
import com.tidalwatch.core.model.TideType
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.PI
import kotlin.math.cos

enum class TideTrend { RISING, FALLING }

/** Situation de la marée à un instant donné, calculée à partir d'un [TideDataSet]. */
data class TideSnapshot(
    val now: Instant,
    val heightM: Double,
    val trend: TideTrend,
    val previous: TideEvent,
    val next: TideEvent,
    val nextHigh: TideEvent?,
    val nextLow: TideEvent?,
) {
    /** Progression (0..1) entre l'extremum précédent et le suivant. */
    val cycleProgress: Double
        get() {
            val total = Duration.between(previous.time, next.time).seconds.toDouble()
            if (total <= 0) return 0.0
            return (Duration.between(previous.time, now).seconds / total).coerceIn(0.0, 1.0)
        }

    /** Niveau relatif (0 = basse mer, 1 = pleine mer) dans le cycle en cours. */
    val levelFraction: Double
        get() {
            val low = minOf(previous.heightM, next.heightM)
            val high = maxOf(previous.heightM, next.heightM)
            if (high - low < 1e-6) return 0.5
            return ((heightM - low) / (high - low)).coerceIn(0.0, 1.0)
        }

    fun timeToNext(): Duration = Duration.between(now, next.time)
}

object TideCalculator {

    /**
     * Hauteur à l'instant [t] : interpolation linéaire des hauteurs régulières si elles couvrent [t]
     * (pas de 30 min ⇒ erreur négligeable), sinon règle du cosinus entre les deux extrema encadrants.
     * Renvoie null si [t] est hors de la période couverte : on n'extrapole jamais.
     */
    fun heightAt(t: Instant, heights: List<TideHeight>, events: List<TideEvent>): Double? {
        interpolateHeights(t, heights)?.let { return it }
        return cosineBetweenExtrema(t, events)
    }

    fun interpolateHeights(t: Instant, heights: List<TideHeight>): Double? {
        if (heights.size < 2) return null
        if (t.isBefore(heights.first().time) || t.isAfter(heights.last().time)) return null
        val idx = heights.binarySearchBy(t) { it.time }
        if (idx >= 0) return heights[idx].heightM
        val after = -idx - 1
        val a = heights[after - 1]
        val b = heights[after]
        val span = Duration.between(a.time, b.time).toMillis().toDouble()
        // Pas trop espacés : au-delà de 2 h on préfère la règle du cosinus.
        if (span > Duration.ofHours(2).toMillis()) return null
        val f = Duration.between(a.time, t).toMillis() / span
        return a.heightM + (b.heightM - a.heightM) * f
    }

    fun cosineBetweenExtrema(t: Instant, events: List<TideEvent>): Double? {
        val (prev, next) = surrounding(t, events) ?: return null
        val total = Duration.between(prev.time, next.time).toMillis().toDouble()
        if (total <= 0) return prev.heightM
        val f = Duration.between(prev.time, t).toMillis() / total
        return prev.heightM + (next.heightM - prev.heightM) * (1 - cos(PI * f)) / 2
    }

    /** Extrema précédant et suivant [t] (le précédent peut être égal à [t]). */
    fun surrounding(t: Instant, events: List<TideEvent>): Pair<TideEvent, TideEvent>? {
        val nextIdx = events.indexOfFirst { it.time.isAfter(t) }
        if (nextIdx <= 0) return null
        return events[nextIdx - 1] to events[nextIdx]
    }

    /** Tendance : montante si le prochain extremum est une pleine mer. */
    fun trend(t: Instant, events: List<TideEvent>): TideTrend? =
        events.firstOrNull { it.time.isAfter(t) }?.let { if (it.type == TideType.HIGH) TideTrend.RISING else TideTrend.FALLING }

    fun nextOfType(t: Instant, events: List<TideEvent>, type: TideType): TideEvent? =
        events.firstOrNull { it.time.isAfter(t) && it.type == type }

    /** Instantané complet ; null si les données ne couvrent pas [now] (jamais d'extrapolation). */
    fun snapshot(now: Instant, data: TideDataSet): TideSnapshot? {
        val (prev, next) = surrounding(now, data.events) ?: return null
        val h = heightAt(now, data.heights, data.events) ?: return null
        return TideSnapshot(
            now = now,
            heightM = h,
            trend = if (next.type == TideType.HIGH) TideTrend.RISING else TideTrend.FALLING,
            previous = prev,
            next = next,
            nextHigh = nextOfType(now, data.events, TideType.HIGH),
            nextLow = nextOfType(now, data.events, TideType.LOW),
        )
    }

    /** Extrema d'un jour civil dans le fuseau du port (gère été/hiver : jours de 23 h ou 25 h). */
    fun eventsOn(date: LocalDate, zone: ZoneId, events: List<TideEvent>): List<TideEvent> {
        val start = date.atStartOfDay(zone).toInstant()
        val end = date.plusDays(1).atStartOfDay(zone).toInstant()
        return events.filter { !it.time.isBefore(start) && it.time.isBefore(end) }
    }

    /**
     * Courbe échantillonnée d'un jour civil (pas [step]) ; points sans donnée omis.
     */
    fun curveOn(date: LocalDate, zone: ZoneId, data: TideDataSet, step: Duration = Duration.ofMinutes(15)): List<TideHeight> {
        val start = date.atStartOfDay(zone).toInstant()
        val end = date.plusDays(1).atStartOfDay(zone).toInstant()
        val out = ArrayList<TideHeight>()
        var t = start
        while (!t.isAfter(end)) {
            heightAt(t, data.heights, data.events)?.let { out += TideHeight(t, it) }
            t = t.plus(step)
        }
        return out
    }

    /** Plus fort coefficient d'une journée (affiché « coefficient du jour »). */
    fun dayCoefficient(date: LocalDate, zone: ZoneId, events: List<TideEvent>): Int? =
        eventsOn(date, zone, events).mapNotNull { it.coefficient }.maxOrNull()

    /** Jours (dans le fuseau du port) pour lesquels on dispose d'au moins un extremum. */
    fun availableDays(zone: ZoneId, events: List<TideEvent>): List<LocalDate> =
        events.map { it.time.atZone(zone).toLocalDate() }.distinct().sorted()
}
