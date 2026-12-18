package com.tidalwatch.core

import com.tidalwatch.core.astro.MoonCalculator
import com.tidalwatch.core.astro.MoonPhase
import com.tidalwatch.core.astro.SunCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

class AstroTest {
    private fun assertNear(expected: Instant, actual: Instant, tolerance: Duration) {
        val d = Duration.between(expected, actual).abs()
        assertTrue("écart $d entre $expected et $actual", d <= tolerance)
    }

    @Test fun fullAndNewMoonTimes() {
        // Éphémérides de référence (UTC) : pleine lune 13/01/2025 22:27, nouvelle lune 29/01/2025 12:36,
        // nouvelle lune 08/04/2024 18:21 (éclipse totale).
        assertNear(utc("2025-01-13T22:27:00Z"), MoonCalculator.nextPhaseTime(utc("2025-01-05T00:00:00Z"), 180.0), Duration.ofHours(2))
        assertNear(utc("2025-01-29T12:36:00Z"), MoonCalculator.nextPhaseTime(utc("2025-01-20T00:00:00Z"), 0.0), Duration.ofHours(2))
        assertNear(utc("2024-04-08T18:21:00Z"), MoonCalculator.nextPhaseTime(utc("2024-04-01T00:00:00Z"), 0.0), Duration.ofHours(2))
    }

    @Test fun moonInfoAroundFullMoon() {
        val info = MoonCalculator.info(utc("2025-01-13T22:00:00Z"))
        assertEquals(MoonPhase.FULL_MOON, info.phase)
        assertTrue(info.illumination > 0.98)
        assertTrue(info.ageDays in 13.5..14.5)
        assertTrue(info.nextNewMoon.isAfter(info.instant))
        assertTrue(info.nextFullMoon.isAfter(info.instant))
    }

    @Test fun parisSunriseSunsetAtSolstice() {
        // Paris, 21 juin 2025 : lever ≈ 05:47, coucher ≈ 21:58 (heure d'été).
        val zone = ZoneId.of("Europe/Paris")
        val t = SunCalculator.times(LocalDate.of(2025, 6, 21), 48.8566, 2.3522)
        val rise = t.sunrise!!.atZone(zone).toLocalTime()
        val set = t.sunset!!.atZone(zone).toLocalTime()
        assertTrue("lever $rise", Duration.between(LocalTime.of(5, 47), rise).abs() <= Duration.ofMinutes(3))
        assertTrue("coucher $set", Duration.between(LocalTime.of(21, 58), set).abs() <= Duration.ofMinutes(3))
    }

    @Test fun tokyoSunriseIsOnTheRequestedLocalDay() {
        // Tokyo, 15 juin 2026 : lever ≈ 04:25 JST (≈ 19:24 UTC la veille ; régression : dérive d'un jour).
        val zone = ZoneId.of("Asia/Tokyo")
        val t = SunCalculator.times(LocalDate.of(2026, 6, 15), 35.6762, 139.6503)
        val rise = t.sunrise!!
        assertNear(utc("2026-06-15T12:00:00Z"), rise, Duration.ofHours(36))
        val local = rise.atZone(zone)
        assertEquals(LocalDate.of(2026, 6, 15), local.toLocalDate())
        assertTrue("lever $local", Duration.between(LocalTime.of(4, 25), local.toLocalTime()).abs() <= Duration.ofMinutes(15))
    }

    @Test fun newYorkSunsetIsOnTheRequestedLocalDay() {
        // New York, 15 juin 2026 : coucher ≈ 20:30 EDT (≈ 00:28 UTC le 16 ; régression : dérive d'un jour).
        val zone = ZoneId.of("America/New_York")
        val t = SunCalculator.times(LocalDate.of(2026, 6, 15), 40.7128, -74.0060)
        val set = t.sunset!!
        assertNear(utc("2026-06-15T12:00:00Z"), set, Duration.ofHours(36))
        val local = set.atZone(zone)
        assertEquals(LocalDate.of(2026, 6, 15), local.toLocalDate())
        assertTrue("coucher $local", Duration.between(LocalTime.of(20, 30), local.toLocalTime()).abs() <= Duration.ofMinutes(15))
    }
}
