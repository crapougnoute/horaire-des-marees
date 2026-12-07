package com.tidalwatch.core

import com.tidalwatch.core.astro.LightBand
import com.tidalwatch.core.astro.MoonCalculator
import com.tidalwatch.core.astro.PhotoEvent
import com.tidalwatch.core.astro.SkyCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Références : PyEphem pour Brest le 07/12/2026 (UTC), Meeus exemple 47.a pour la lune. */
class SkyCalculatorTest {
    private val brestLat = 48.3833
    private val brestLon = -4.495
    private val paris = ZoneId.of("Europe/Paris")

    private fun near(expected: String, actual: Instant?, minutes: Long = 3) {
        val d = Duration.between(Instant.parse(expected), actual!!).abs()
        assertTrue("écart $d pour $expected (obtenu $actual)", d <= Duration.ofMinutes(minutes))
    }

    @Test fun moonEclipticCoordinates() {
        val t = Instant.parse("1992-04-12T00:00:00Z")
        assertEquals(133.162655, MoonCalculator.moonLongitude(t), 0.05)
        assertEquals(-3.229126, MoonCalculator.moonLatitude(t), 0.05)
    }

    @Test fun brestDecember() {
        val day = SkyCalculator.photoDay(LocalDate.of(2026, 12, 7), paris, brestLat, brestLon)
        near("2026-12-07T06:01:15Z", day[PhotoEvent.ASTRO_DAWN])
        near("2026-12-07T07:18:48Z", day[PhotoEvent.BLUE_MORNING_START])
        near("2026-12-07T07:55:06Z", day[PhotoEvent.SUNRISE])
        near("2026-12-07T16:23:31Z", day[PhotoEvent.SUNSET])
        near("2026-12-07T16:59:49Z", day[PhotoEvent.CIVIL_DUSK])
        near("2026-12-07T18:17:21Z", day[PhotoEvent.ASTRO_DUSK])
        near("2026-12-07T06:48:17Z", day.moonrise, 5)
        near("2026-12-07T14:46:34Z", day.moonset, 5)
        // Ordre chronologique et heure bleue avant l'heure dorée le matin.
        assertEquals(day.events.sortedBy { it.second }, day.events)
        assertTrue(day[PhotoEvent.BLUE_MORNING_START]!! < day[PhotoEvent.GOLDEN_MORNING_START]!!)
        assertTrue(day.solarNoon > day[PhotoEvent.SUNRISE]!! && day.solarNoon < day[PhotoEvent.SUNSET]!!)
        assertTrue(day.sunriseAzimuthDeg!! in 120.0..135.0) // lever au sud-est en hiver
    }

    @Test fun positionsNow() {
        val t = Instant.parse("2026-12-07T09:40:00Z")
        val sun = SkyCalculator.sun(t, brestLat, brestLon)
        assertEquals(11.52, sun.altitudeDeg, 0.3)
        assertEquals(145.15, sun.azimuthDeg, 0.3)
        val moon = SkyCalculator.moon(t, brestLat, brestLon)
        assertEquals(14.74, moon.altitudeDeg, 0.5)
        assertEquals(163.93, moon.azimuthDeg, 0.5)
        assertEquals(LightBand.DAY, SkyCalculator.band(sun.altitudeDeg))
    }

    @Test fun noTrueNightAtParisMidsummer() {
        val day = SkyCalculator.photoDay(LocalDate.of(2025, 6, 21), paris, 48.8566, 2.3522)
        assertNull(day[PhotoEvent.ASTRO_DUSK])
        near("2025-06-21T03:47:00Z", day[PhotoEvent.SUNRISE])
    }

    @Test fun darkSkyAvoidsTheMoon() {
        val day = SkyCalculator.photoDay(LocalDate.of(2026, 12, 7), paris, brestLat, brestLon)
        val next = SkyCalculator.photoDay(LocalDate.of(2026, 12, 8), paris, brestLat, brestLon)
        val w = SkyCalculator.darkSky(day[PhotoEvent.ASTRO_DUSK]!!, next[PhotoEvent.ASTRO_DAWN]!!, brestLat, brestLon)!!
        // Lune couchée à 15 h 46 et relevée après l'aube : toute la nuit noire est utilisable.
        assertTrue(w.duration > Duration.ofHours(11))
        // 1er janvier 2026 (lune presque pleine) : pas de ciel noir avant le coucher de la lune.
        val jan = SkyCalculator.photoDay(LocalDate.of(2026, 1, 1), paris, brestLat, brestLon)
        val jan2 = SkyCalculator.photoDay(LocalDate.of(2026, 1, 2), paris, brestLat, brestLon)
        val wj = SkyCalculator.darkSky(jan[PhotoEvent.ASTRO_DUSK]!!, jan2[PhotoEvent.ASTRO_DAWN]!!, brestLat, brestLon)
        assertTrue(wj == null || wj.duration < Duration.ofHours(3))
    }
}
