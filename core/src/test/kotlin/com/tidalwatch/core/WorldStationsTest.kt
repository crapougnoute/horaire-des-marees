package com.tidalwatch.core

import com.tidalwatch.core.catalog.PortCatalog
import com.tidalwatch.core.harmonic.HarmonicTideProvider
import com.tidalwatch.core.model.TideType
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Duration
import java.time.ZoneOffset

class WorldStationsTest {
    private val now = utc("2026-12-07T12:00:00Z")
    private val provider = HarmonicTideProvider(Clock.fixed(now, ZoneOffset.UTC))

    @Test fun worldCatalogIsLoadedWithUniqueIds() {
        assertTrue(PortCatalog.all.size > 2000)
        assertEquals(PortCatalog.all.size, PortCatalog.all.map { it.id }.toSet().size)
        assertTrue(PortCatalog.all.filter { it.dataAvailable }.all { HarmonicTideProvider.hasStation(it.id) })
    }

    @Test fun searchFindsCitiesAndCountriesWorldwide() {
        assertTrue(PortCatalog.search("sydney").isNotEmpty())
        assertTrue(PortCatalog.search("Japon").size > 50)
        assertEquals("brest", PortCatalog.search("brest").first().id)
        assertEquals(PortCatalog.ports, PortCatalog.search(""))
    }

    @Test fun nearestWorksAbroadWithLocalTimeZone() {
        val (ny, km) = PortCatalog.nearest(40.7128, -74.0060) // Manhattan
        assertTrue("$km km", km < 15)
        assertEquals("America/New_York", ny.timeZone.id)
        val (sydney, _) = PortCatalog.nearest(-33.8568, 151.2153)
        assertEquals("Australia/Sydney", sydney.timeZone.id)
    }

    @Test fun abroadTidesArePlausibleAndHaveNoFrenchCoefficient() = runTest {
        val (port, _) = PortCatalog.nearest(-33.8568, 151.2153)
        val d = provider.fetch(port, now, Duration.ofDays(7))
        assertTrue("${d.events.size}", d.events.size in 24..30)
        assertTrue(d.events.all { it.coefficient == null })
        // Hauteurs au-dessus de la plus basse mer estimée : marnage de Sydney ≈ 1 à 2 m.
        assertTrue(d.heights.all { it.heightM > -0.3 && it.heightM < 3.0 })
        assertTrue(d.datum!!.contains("estimée"))
    }

    @Test fun frenchStationsFromShomKeepChartDatumAndCoefficient() = runTest {
        val calais = PortCatalog.search("calais").first()
        val d = provider.fetch(calais, now, Duration.ofDays(3))
        assertEquals("ZH", d.datum)
        assertTrue(d.events.filter { it.type == TideType.HIGH }.all { it.coefficient in 20..120 })
        val nice = PortCatalog.search("nice").first { it.zone == "Méditerranée" }
        assertNull(provider.fetch(nice, now, Duration.ofDays(1)).events.firstNotNullOfOrNull { it.coefficient })
    }
}
