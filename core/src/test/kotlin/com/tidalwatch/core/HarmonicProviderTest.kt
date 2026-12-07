package com.tidalwatch.core

import com.tidalwatch.core.catalog.PortCatalog
import com.tidalwatch.core.harmonic.HarmonicTideProvider
import com.tidalwatch.core.model.TideType
import com.tidalwatch.core.tide.TideCalculator
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneOffset

class HarmonicProviderTest {
    private val now = utc("2026-12-07T12:00:00Z")
    private val provider = HarmonicTideProvider(Clock.fixed(now, ZoneOffset.UTC))

    @Test fun everyPortWithDataHasStationAndNantesHasNone() {
        PortCatalog.ports.forEach { p ->
            assertEquals(p.id, p.dataAvailable, HarmonicTideProvider.hasStation(p.id))
        }
    }

    @Test fun everyPortProducesPlausibleAlternatingTides() = runTest {
        PortCatalog.ports.filter { it.dataAvailable }.forEach { port ->
            val d = provider.fetch(port, now, Duration.ofDays(7))
            // ~4 marées par jour (régime semi-diurne).
            assertTrue("${port.id}: ${d.events.size}", d.events.size in 24..30)
            d.events.zipWithNext().forEach { (a, b) ->
                assertTrue("${port.id} alternance", a.type != b.type)
                val gap = Duration.between(a.time, b.time).toMinutes()
                assertTrue("${port.id} intervalle $gap min", gap in 120..480)
            }
            // Hauteurs au-dessus du zéro hydrographique : jamais très négatives, jamais absurdes.
            assertTrue(port.id, d.heights.all { it.heightM > -1.0 && it.heightM < 15.0 })
            assertTrue(port.id, d.events.filter { it.type == TideType.HIGH }.all { it.coefficient in 20..120 })
            // Cohérence courbe / extrema.
            val e = d.events[3]
            assertEquals(e.heightM, TideCalculator.heightAt(e.time, d.heights, d.events)!!, 0.05)
        }
    }

    @Test fun saintMaloHasFrancesBiggestTides() = runTest {
        val sm = provider.fetch(PortCatalog.require("saint-malo"), now, Duration.ofDays(15))
        val range = sm.events.maxOf { it.heightM } - sm.events.minOf { it.heightM }
        assertTrue("marnage $range", range in 8.0..14.0)
    }

    @Test fun dstDayHasNoMissingOrDuplicatedTide() = runTest {
        val paris = PortCatalog.require("brest").timeZone
        val from = LocalDate.of(2026, 3, 28).atStartOfDay(paris).toInstant()
        val d = provider.fetch(PortCatalog.require("brest"), from, Duration.ofDays(3))
        val day = TideCalculator.eventsOn(LocalDate.of(2026, 3, 29), paris, d.events)
        assertTrue(day.size in 3..4)
        assertEquals(day.size, day.map { it.time }.distinct().size)
    }

    @Test fun fastEnoughForAWatch() = runTest {
        val t0 = System.nanoTime()
        repeat(5) { provider.fetch(PortCatalog.require("le-havre"), now.plus(Duration.ofDays(it * 30L)), Duration.ofDays(7)) }
        val ms = (System.nanoTime() - t0) / 1_000_000 / 5
        println("Calcul 7 jours : $ms ms")
        assertTrue("$ms ms", ms < 400)
    }

    @Test fun attributionIsAlwaysPresent() = runTest {
        assertNotNull(provider.fetch(PortCatalog.require("brest"), now, Duration.ofDays(1)).copyright)
    }
}
