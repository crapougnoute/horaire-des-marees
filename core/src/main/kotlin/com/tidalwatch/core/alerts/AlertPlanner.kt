package com.tidalwatch.core.alerts

import com.tidalwatch.core.model.TideEvent
import com.tidalwatch.core.model.TideType
import java.time.Duration
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

data class AlertConfig(
    val high: Boolean,
    val highLead: Duration,
    val low: Boolean,
    val lowLead: Duration,
    val coefficient: Boolean,
    val coefThreshold: Int,
    /** Heure (port) de l'alerte « fort coefficient ». */
    val coefTime: LocalTime = LocalTime.of(8, 0),
    /** Résumé quotidien des marées à [dailyTime]. */
    val daily: Boolean = false,
    val dailyTime: LocalTime = LocalTime.of(7, 0),
    /** Pas d'alerte PM/BM entre [QUIET_START] et [QUIET_END] (heure du port). */
    val quietNight: Boolean = false,
)

enum class AlertKind { HIGH, LOW, COEFFICIENT, DAILY }

/** Alerte planifiée. [id] est stable : replanifier ne crée jamais de doublon. */
data class PlannedAlert(val id: Int, val kind: AlertKind, val fireAt: Instant, val event: TideEvent)

/**
 * Calcule les alertes à programmer sur [horizon]. Une seule alerte « coefficient » par jour,
 * déclenchée à [AlertConfig.coefTime] (heure du port) ou tout de suite si l'heure est passée et la marée encore à venir.
 * Le résumé quotidien porte sur les marées qui suivent son heure d'envoi ([AlertConfig.dailyTime]).
 */
object AlertPlanner {
    val QUIET_START: LocalTime = LocalTime.of(22, 0)
    val QUIET_END: LocalTime = LocalTime.of(7, 0)

    fun isQuiet(t: Instant, zone: ZoneId): Boolean {
        val local = t.atZone(zone).toLocalTime()
        return !local.isBefore(QUIET_START) || local.isBefore(QUIET_END)
    }

    fun plan(
        now: Instant,
        events: List<TideEvent>,
        zone: ZoneId,
        config: AlertConfig,
        horizon: Duration = Duration.ofHours(36),
    ): List<PlannedAlert> {
        val end = now.plus(horizon)
        val upcoming = events.filter { it.time.isAfter(now) && it.time.isBefore(end) }
        val out = ArrayList<PlannedAlert>()
        for (e in upcoming) {
            val (enabled, lead, kind) = when (e.type) {
                TideType.HIGH -> Triple(config.high, config.highLead, AlertKind.HIGH)
                TideType.LOW -> Triple(config.low, config.lowLead, AlertKind.LOW)
            }
            val fire = e.time.minus(lead)
            if (config.quietNight && isQuiet(fire, zone)) continue
            if (enabled && fire.isAfter(now)) out += PlannedAlert(id(kind, e.time), kind, fire, e)
        }
        if (config.coefficient) {
            upcoming.filter { it.type == TideType.HIGH && it.coefficient?.let { c -> c >= config.coefThreshold } == true }
                .groupBy { it.time.atZone(zone).toLocalDate() }
                .forEach { (day, list) ->
                    val best = list.maxByOrNull { it.coefficient ?: 0 } ?: return@forEach
                    val morning = day.atTime(config.coefTime).atZone(zone).toInstant()
                    val fire = if (morning.isAfter(now)) morning else now.plusSeconds(5)
                    if (fire.isBefore(best.time)) out += PlannedAlert(id(AlertKind.COEFFICIENT, morning), AlertKind.COEFFICIENT, fire, best)
                }
        }
        if (config.daily) {
            val today = now.atZone(zone).toLocalDate()
            for (d in 0L..2L) {
                val fire = today.plusDays(d).atTime(config.dailyTime).atZone(zone).toInstant()
                if (!fire.isAfter(now) || !fire.isBefore(end)) continue
                val first = events.firstOrNull { it.time.isAfter(fire) } ?: continue
                out += PlannedAlert(id(AlertKind.DAILY, fire), AlertKind.DAILY, fire, first)
            }
        }
        return out.sortedBy { it.fireAt }
    }

    private fun id(kind: AlertKind, t: Instant): Int = (kind.ordinal * 100_000_000) + ((t.epochSecond / 60) % 100_000_000).toInt()
}
