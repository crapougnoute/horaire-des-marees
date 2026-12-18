package com.tidalwatch.core

import com.tidalwatch.core.catalog.PortCatalog
import com.tidalwatch.core.harmonic.HarmonicTideProvider
import com.tidalwatch.core.model.DataSource
import com.tidalwatch.core.model.Port
import com.tidalwatch.core.model.TideDataSet
import com.tidalwatch.core.provider.TideDataProvider
import com.tidalwatch.core.provider.TideProviderException
import com.tidalwatch.core.repository.InMemoryTideCache
import com.tidalwatch.core.repository.TideRepository
import com.tidalwatch.core.repository.TideResult
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset

class RepositoryTest {
    private val now = utc("2026-06-10T12:00:00Z")
    private val clock = Clock.fixed(now, ZoneOffset.UTC)
    private val brest = PortCatalog.require("brest")

    /** Fournisseur instrumenté : compte les appels, peut échouer. */
    private class CountingProvider(val clock: Clock, var fail: Boolean = false) : TideDataProvider {
        var calls = 0
        private val real = HarmonicTideProvider(clock)
        override val source = DataSource.HARMONIC
        override suspend fun fetch(port: Port, from: Instant, span: Duration): TideDataSet {
            calls++
            if (fail) throw TideProviderException.Unexpected(IllegalStateException("panne"))
            return real.fetch(port, from, span)
        }
    }

    @Test fun computedOnceThenServedFromCache() = runTest {
        val repo = TideRepository(InMemoryTideCache(), clock)
        val p = CountingProvider(clock)
        assertTrue(repo.get(brest, p) is TideResult.Fresh)
        val second = repo.get(brest, p)
        assertTrue(second is TideResult.Cached && second.error == null)
        assertEquals(1, p.calls)
    }

    @Test fun failureFallsBackToCacheWithFlag() = runTest {
        val cache = InMemoryTideCache()
        val p = CountingProvider(clock)
        TideRepository(cache, clock).get(brest, p)
        p.fail = true
        val r = TideRepository(cache, clock).get(brest, p, forceRefresh = true)
        assertTrue(r is TideResult.Cached && r.error != null)
        assertEquals(now, (r as TideResult.Cached).data.fetchedAt)
    }

    @Test fun failureWithoutCacheIsFailure() = runTest {
        assertTrue(TideRepository(InMemoryTideCache(), clock).get(brest, CountingProvider(clock, fail = true)) is TideResult.Failure)
    }

    @Test fun oldCacheIsRecomputedNeverShownAsCurrent() = runTest {
        val cache = InMemoryTideCache()
        TideRepository(cache, clock).get(brest, CountingProvider(clock))
        val later = Clock.fixed(now.plus(Duration.ofDays(30)), ZoneOffset.UTC)
        val r = TideRepository(cache, later).get(brest, CountingProvider(later))
        assertTrue(r is TideResult.Fresh)
        assertTrue((r as TideResult.Fresh).data.covers(later.instant()))
    }

    @Test fun staleCacheTriggersRecompute() = runTest {
        val cache = InMemoryTideCache()
        TideRepository(cache, clock).get(brest, CountingProvider(clock))
        val later = Clock.fixed(now.plus(Duration.ofHours(25)), ZoneOffset.UTC)
        val p2 = CountingProvider(later)
        assertTrue(TideRepository(cache, later).get(brest, p2) is TideResult.Fresh)
        assertEquals(1, p2.calls)
    }

    @Test fun fetchStartsAtLocalMidnightYesterday() {
        // 10 juin 12:00 UTC → minuit du 9 juin à Paris = 8 juin 22:00 UTC.
        assertEquals(utc("2026-06-08T22:00:00Z"), TideRepository.fetchStart(now, brest))
    }

    @Test fun unavailableStationIsRejected() = runTest {
        val r = TideRepository(InMemoryTideCache(), clock).get(PortCatalog.require("nantes"), HarmonicTideProvider(clock))
        assertTrue(r is TideResult.Failure && r.error is TideProviderException.StationUnavailable)
    }

    @Test fun clockGoingBackwardsMakesCacheStale() = runTest {
        val cache = InMemoryTideCache()
        val p = CountingProvider(clock)
        TideRepository(cache, clock).get(brest, p)
        val earlier = Clock.fixed(now.minus(Duration.ofHours(2)), ZoneOffset.UTC)
        val r = TideRepository(cache, earlier).get(brest, p)
        assertTrue(r is TideResult.Fresh)
        assertEquals(2, p.calls)
    }
}
