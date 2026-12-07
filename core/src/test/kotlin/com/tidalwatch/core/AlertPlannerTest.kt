package com.tidalwatch.core

import com.tidalwatch.core.alerts.AlertConfig
import com.tidalwatch.core.alerts.AlertKind
import com.tidalwatch.core.alerts.AlertPlanner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.ZoneId

class AlertPlannerTest {
    private val paris = ZoneId.of("Europe/Paris")
    private val events = listOf(
        low("2026-06-10T08:00:00Z", 1.0),
        high("2026-06-10T14:00:00Z", 6.0, 98),
        low("2026-06-10T20:00:00Z", 1.0),
    )
    private val off = AlertConfig(false, Duration.ofMinutes(30), false, Duration.ofMinutes(30), false, 95)

    @Test fun nothingWhenDisabled() =
        assertTrue(AlertPlanner.plan(utc("2026-06-10T06:00:00Z"), events, paris, off).isEmpty())

    @Test fun highAndLowLeadTimes() {
        val cfg = off.copy(high = true, highLead = Duration.ofHours(1), low = true)
        val a = AlertPlanner.plan(utc("2026-06-10T06:00:00Z"), events, paris, cfg)
        assertEquals(listOf(utc("2026-06-10T07:30:00Z"), utc("2026-06-10T13:00:00Z"), utc("2026-06-10T19:30:00Z")), a.map { it.fireAt })
    }

    @Test fun pastFireTimesAreSkipped() {
        val a = AlertPlanner.plan(utc("2026-06-10T13:45:00Z"), events, paris, off.copy(high = true))
        assertTrue(a.isEmpty())
    }

    @Test fun coefficientAlertOncePerDayAt8LocalAndStableIds() {
        val cfg = off.copy(coefficient = true)
        val a = AlertPlanner.plan(utc("2026-06-10T03:00:00Z"), events, paris, cfg)
        assertEquals(1, a.size)
        assertEquals(AlertKind.COEFFICIENT, a[0].kind)
        assertEquals(utc("2026-06-10T06:00:00Z"), a[0].fireAt) // 08:00 heure d'été
        val again = AlertPlanner.plan(utc("2026-06-10T03:10:00Z"), events, paris, cfg)
        assertEquals(a[0].id, again[0].id)
        assertTrue(AlertPlanner.plan(utc("2026-06-10T03:00:00Z"), events, paris, cfg.copy(coefThreshold = 100)).isEmpty())
    }

    @Test fun customCoefTime() {
        val a = AlertPlanner.plan(utc("2026-06-10T03:00:00Z"), events, paris, off.copy(coefficient = true, coefTime = java.time.LocalTime.of(6, 0)))
        assertEquals(utc("2026-06-10T04:00:00Z"), a.single().fireAt)
    }

    @Test fun quietNightSkipsTideAlerts() {
        // BM 20:00Z = 22:00 heure d'été : alerte 21:30 locale conservée ; à l'heure de la marée (22:00) supprimée.
        val cfg = off.copy(low = true, quietNight = true)
        assertEquals(2, AlertPlanner.plan(utc("2026-06-10T06:00:00Z"), events, paris, cfg).size)
        assertEquals(1, AlertPlanner.plan(utc("2026-06-10T06:00:00Z"), events, paris, cfg.copy(lowLead = Duration.ZERO)).size)
    }

    @Test fun dailySummaryEachMorning() {
        val a = AlertPlanner.plan(utc("2026-06-10T03:00:00Z"), events, paris, off.copy(daily = true))
        assertEquals(listOf(AlertKind.DAILY), a.map { it.kind })
        assertEquals(utc("2026-06-10T05:00:00Z"), a[0].fireAt) // 07:00 heure d'été
        assertEquals(utc("2026-06-10T08:00:00Z"), a[0].event.time)
    }
}
