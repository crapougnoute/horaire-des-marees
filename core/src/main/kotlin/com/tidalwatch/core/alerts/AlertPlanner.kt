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
)

enum class AlertKind { HIGH, LOW, COEFFICIENT }

/** Alerte planifiée. [id] est stable : replanifier ne crée jamais de doublon. */
data class PlannedAlert(val id: Int, val kind: AlertKind, val fireAt: Instant, val event: TideEvent)

/**
 * Calcule les alertes à programmer sur [horizon]. Une seule alerte « coefficient » par jour,
 * déclenchée à 8 h (heure du port) ou tout de suite si 8 h est passé et la marée encore à venir.
 */
object AlertPlanner {
    private val COEF_ALERT_TIME: LocalTime = LocalTime.of(8, 0)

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
            if (enabled && fire.isAfter(now)) out += PlannedAlert(id(kind, e.time), kind, fire, e)
        }
        if (config.coefficient) {
            upcoming.filter { it.type == TideType.HIGH && (it.coefficient ?: 0) >= config.coefThreshold }
                .groupBy { it.time.atZone(zone).toLocalDate() }
                .forEach { (day, list) ->
                    val best = list.maxBy { it.coefficient!! }
                    val morning = day.atTime(COEF_ALERT_TIME).atZone(zone).toInstant()
                    val fire = if (morning.isAfter(now)) morning else now.plusSeconds(5)
                    if (fire.isBefore(best.time)) out += PlannedAlert(id(AlertKind.COEFFICIENT, morning), AlertKind.COEFFICIENT, fire, best)
                }
        }
        return out.sortedBy { it.fireAt }
    }

    private fun id(kind: AlertKind, t: Instant): Int = (kind.ordinal * 100_000_000) + ((t.epochSecond / 60) % 100_000_000).toInt()
}
