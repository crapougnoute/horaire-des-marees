package com.tidalwatch.core

import com.tidalwatch.core.model.DataSource
import com.tidalwatch.core.model.TideDataSet
import com.tidalwatch.core.model.TideHeight
import com.tidalwatch.core.tide.TideCalculator
import com.tidalwatch.core.tide.TideTrend
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId

class TideCalculatorTest {
    private val events = listOf(
        low("2026-06-10T02:00:00Z", 1.0),
        high("2026-06-10T08:12:00Z", 6.0, 90),
        low("2026-06-10T14:24:00Z", 1.2),
        high("2026-06-10T20:36:00Z", 5.8, 88),
    )
    private val data = TideDataSet("brest", DataSource.WORLDTIDES, events, emptyList(), utc("2026-06-10T00:00:00Z"))

    @Test fun cosineRuleGivesExtremaAndMidpoint() {
        assertEquals(1.0, TideCalculator.cosineBetweenExtrema(utc("2026-06-10T02:00:00Z"), events)!!, 1e-9)
        assertEquals(3.5, TideCalculator.cosineBetweenExtrema(utc("2026-06-10T05:06:00Z"), events)!!, 1e-6)
    }

    @Test fun trendRisingBeforeHighFallingAfter() {
        assertEquals(TideTrend.RISING, TideCalculator.trend(utc("2026-06-10T05:00:00Z"), events))
        assertEquals(TideTrend.FALLING, TideCalculator.trend(utc("2026-06-10T09:00:00Z"), events))
        // Exactement à la pleine mer : on est déjà dans le jusant.
        assertEquals(TideTrend.FALLING, TideCalculator.trend(utc("2026-06-10T08:12:00Z"), events))
    }

    @Test fun snapshotNextHighAndLowAndCountdown() {
        val s = TideCalculator.snapshot(utc("2026-06-10T06:48:00Z"), data)!!
        assertEquals(TideTrend.RISING, s.trend)
        assertEquals(utc("2026-06-10T08:12:00Z"), s.nextHigh!!.time)
        assertEquals(utc("2026-06-10T14:24:00Z"), s.nextLow!!.time)
        assertEquals(Duration.ofMinutes(84), s.timeToNext())
        assert(s.heightM in 5.0..6.0)
    }

    @Test fun noExtrapolationOutsideCoverage() {
        assertNull(TideCalculator.snapshot(utc("2026-06-10T01:00:00Z"), data))
        assertNull(TideCalculator.snapshot(utc("2026-06-11T01:00:00Z"), data))
        assertNull(TideCalculator.heightAt(utc("2026-06-12T00:00:00Z"), emptyList(), events))
    }

    @Test fun missingDataReturnsNull() {
        val empty = data.copy(events = emptyList())
        assertNull(TideCalculator.snapshot(utc("2026-06-10T06:00:00Z"), empty))
        assertNull(TideCalculator.trend(utc("2026-06-10T06:00:00Z"), emptyList()))
    }

    @Test fun linearInterpolationOfRegularHeights() {
        val h = listOf(TideHeight(utc("2026-06-10T06:00:00Z"), 4.0), TideHeight(utc("2026-06-10T06:30:00Z"), 5.0))
        assertEquals(4.5, TideCalculator.interpolateHeights(utc("2026-06-10T06:15:00Z"), h)!!, 1e-9)
        assertNull(TideCalculator.interpolateHeights(utc("2026-06-10T07:00:00Z"), h))
    }

    @Test fun dayFilteringUsesPortTimeZoneInSummer() {
        // 22:30 UTC le 9 juin = 00:30 le 10 juin à Paris (UTC+2).
        val ev = listOf(high("2026-06-09T22:30:00Z", 5.0), low("2026-06-10T21:59:00Z", 1.0), high("2026-06-10T22:01:00Z", 5.0))
        val paris = ZoneId.of("Europe/Paris")
        val day = TideCalculator.eventsOn(LocalDate.of(2026, 6, 10), paris, ev)
        assertEquals(2, day.size)
        assertEquals(utc("2026-06-09T22:30:00Z"), day.first().time)
    }

    @Test fun dstChangeDayHas23Hours() {
        // 29 mars 2026 : passage à l'heure d'été en France (journée de 23 h).
        val paris = ZoneId.of("Europe/Paris")
        val ev = listOf(
            low("2026-03-28T22:00:00Z", 1.0), // 23:00 le 28 (UTC+1)
            high("2026-03-28T23:30:00Z", 6.0), // 00:30 le 29
            low("2026-03-29T21:30:00Z", 1.0), // 23:30 le 29 (UTC+2)
            high("2026-03-29T22:30:00Z", 6.0), // 00:30 le 30
        )
        val day = TideCalculator.eventsOn(LocalDate.of(2026, 3, 29), paris, ev)
        assertEquals(listOf(utc("2026-03-28T23:30:00Z"), utc("2026-03-29T21:30:00Z")), day.map { it.time })
    }

    @Test fun dayCoefficientIsMaxOfDay() {
        assertEquals(90, TideCalculator.dayCoefficient(LocalDate.of(2026, 6, 10), ZoneId.of("UTC"), events))
    }
}
