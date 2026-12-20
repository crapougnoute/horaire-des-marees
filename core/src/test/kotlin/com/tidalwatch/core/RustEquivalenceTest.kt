package com.tidalwatch.core

import com.tidalwatch.core.astro.MoonCalculator
import com.tidalwatch.core.catalog.PortCatalog
import com.tidalwatch.core.astro.SkyCalculator
import com.tidalwatch.core.astro.SunCalculator
import com.tidalwatch.core.harmonic.HarmonicData
import com.tidalwatch.core.harmonic.HarmonicPredictor
import com.tidalwatch.core.harmonic.WorldStations
import com.tidalwatch.core.rust.RustCore
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs

/**
 * Le cœur Rust (rust/) doit donner les mêmes résultats que le calcul Kotlin d'origine.
 * Ignoré si la bibliothèque Rust n'est pas compilée (cargo build --release dans rust/).
 */
class RustEquivalenceTest {
    @Before fun needRust() { assumeTrue("bibliothèque Rust absente", RustCore.available) }
    @After fun restore() { RustCore.enabled = RustCore.available }

    private fun <T> both(block: () -> T): Pair<T, T> {
        RustCore.enabled = true
        val rust = block()
        RustCore.enabled = false
        val kotlin = block()
        RustCore.enabled = true
        return rust to kotlin
    }

    private fun near(a: Instant?, b: Instant?, toleranceMs: Long, what: String) {
        assertEquals("$what : présence", a == null, b == null)
        if (a != null && b != null) assert(abs(a.toEpochMilli() - b.toEpochMilli()) <= toleranceMs) { "$what : $a ≠ $b" }
    }

    private val from = Instant.parse("2026-12-20T00:00:00Z")

    @Test fun tidesMatch() {
        val stations = HarmonicData.stations.values + WorldStations.entries.values.take(300).map { it.station }
        for (st in stations) {
            val rust = HarmonicPredictor(st, useNative = true)
            val kotlin = HarmonicPredictor(st, useNative = false)
            val er = rust.extrema(from, Duration.ofDays(30))
            val ek = kotlin.extrema(from, Duration.ofDays(30))
            assertEquals("${st.ramSite} : nombre d'extrema", ek.size, er.size)
            er.zip(ek).forEach { (r, k) ->
                assertEquals(k.type, r.type)
                // Arrondi à la minute : un écart d'un dernier bit de sinus peut faire basculer l'arrondi.
                assert(abs(r.time.epochSecond - k.time.epochSecond) <= 60) { "${st.ramSite} ${k.time} ≠ ${r.time}" }
                assertEquals(k.heightM, r.heightM, 1e-3)
            }
            val sr = rust.series(from, Duration.ofDays(7), Duration.ofMinutes(10))
            val sk = kotlin.series(from, Duration.ofDays(7), Duration.ofMinutes(10))
            assertEquals(sk.map { it.time }, sr.map { it.time })
            sr.zip(sk).forEach { (r, k) -> assertEquals(k.heightM, r.heightM, 1e-9) }
        }
    }

    @Test fun sunMoonSkyMatch() {
        val places = listOf(Triple(48.38, -4.49, "Europe/Paris"), Triple(69.65, 18.96, "Europe/Oslo"), Triple(-33.86, 151.21, "Australia/Sydney"))
        for ((lat, lon, tz) in places) for (d in 0L until 366L step 17) {
            val date = LocalDate.of(2026, 1, 1).plusDays(d)
            val zone = ZoneId.of(tz)
            val (sr, sk) = both { SunCalculator.times(date, lat, lon) }
            near(sr.sunrise, sk.sunrise, 1000, "lever $date $lat")
            near(sr.sunset, sk.sunset, 1000, "coucher $date $lat")

            val (pr, pk) = both { SkyCalculator.photoDay(date, zone, lat, lon) }
            assertEquals("moments $date $lat", pk.events.map { it.first }, pr.events.map { it.first })
            pr.events.zip(pk.events).forEach { (r, k) -> near(r.second, k.second, 1000, "${k.first} $date $lat") }
            near(pr.solarNoon, pk.solarNoon, 1000, "midi $date")
            near(pr.moonrise, pk.moonrise, 1000, "lever de lune $date $lat")
            near(pr.moonset, pk.moonset, 1000, "coucher de lune $date $lat")
            assertEquals(pk.noonAltitudeDeg, pr.noonAltitudeDeg, 1e-6)

            val start = date.atStartOfDay(zone).toInstant().plus(Duration.ofHours(18))
            val (dr, dk) = both { SkyCalculator.darkSky(start, start.plus(Duration.ofHours(14)), lat, lon) }
            near(dr?.start, dk?.start, 0, "nuit noire $date $lat")
            near(dr?.end, dk?.end, 0, "nuit noire $date $lat")

            val t = date.atStartOfDay(zone).toInstant()
            val (mr, mk) = both { MoonCalculator.info(t) }
            near(mr.nextNewMoon, mk.nextNewMoon, 1000, "nouvelle lune $date")
            near(mr.nextFullMoon, mk.nextFullMoon, 1000, "pleine lune $date")
            near(mr.nextFirstQuarter, mk.nextFirstQuarter, 1000, "premier quartier $date")
            near(mr.nextLastQuarter, mk.nextLastQuarter, 1000, "dernier quartier $date")
            assertEquals(mk.ageDays, mr.ageDays, 1e-6)
        }
    }

    @Test fun catalogMatches() {
        for (q in listOf("bre", "san", "Saint", "espagne", "japon", "les sables", "île", "ÉTEL", "new york", "zzzz", "a")) {
            val (r, k) = both { PortCatalog.search(q).map { it.id } }
            assertEquals("recherche « $q »", k, r)
        }
        for ((lat, lon) in listOf(48.4 to -4.5, 43.3 to 5.4, 40.7 to -74.0, -33.9 to 151.2, 64.1 to -21.9, 0.0 to 0.0)) {
            val (r, k) = both { PortCatalog.nearest(lat, lon) }
            assertEquals("plus proche de $lat, $lon", k.first.id, r.first.id)
            assertEquals(k.second, r.second, 1e-6)
        }
        val (r, k) = both { PortCatalog.byId("brest")?.name to WorldStations.entry(WorldStations.entries.keys.last())?.port }
        assertEquals(k, r)
    }
}
