package com.tidalwatch.core

import com.tidalwatch.core.catalog.PortCatalog
import com.tidalwatch.core.model.DataSource
import com.tidalwatch.core.model.Port
import com.tidalwatch.core.model.TideDataSet
import com.tidalwatch.core.provider.TideDataProvider
import com.tidalwatch.core.provider.TideProviderException
import com.tidalwatch.core.provider.demo.DemoTideProvider
import com.tidalwatch.core.repository.InMemoryTideCache
import com.tidalwatch.core.repository.TideRepository
import com.tidalwatch.core.repository.TideResult
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset

class RepositoryTest {
    private val now = utc("2026-06-10T12:00:00Z")
    private val clock = Clock.fixed(now, ZoneOffset.UTC)
    private val brest = PortCatalog.require("brest")

    /** Fournisseur factice : renvoie un jeu de données « réel » ou échoue. */
    private class FakeProvider(val clock: Clock, var fail: Boolean = false) : TideDataProvider {
        var calls = 0
        override val source = DataSource.WORLDTIDES
        override suspend fun fetch(port: Port, from: Instant, span: Duration): TideDataSet {
            calls++
            if (fail) throw TideProviderException.Network(IOException("offline"))
            return DemoTideProvider(clock).fetch(port, from, span).copy(source = DataSource.WORLDTIDES, fetchedAt = clock.instant())
        }
    }

    @Test fun freshFetchThenServedFromCacheWithoutNetwork() = runTest {
        val cache = InMemoryTideCache()
        val repo = TideRepository(cache, clock)
        val p = FakeProvider(clock)
        assertTrue(repo.get(brest, p) is TideResult.Fresh)
        val second = repo.get(brest, p)
        assertTrue(second is TideResult.Cached && second.error == null)
        assertEquals(1, p.calls)
    }

    @Test fun networkErrorFallsBackToCacheWithFlag() = runTest {
        val cache = InMemoryTideCache()
        val p = FakeProvider(clock)
        TideRepository(cache, clock).get(brest, p)
        p.fail = true
        val r = TideRepository(cache, clock).get(brest, p, forceRefresh = true)
        assertTrue(r is TideResult.Cached)
        assertTrue((r as TideResult.Cached).error is TideProviderException.Network)
        // L'heure de dernière actualisation reste celle de la récupération initiale.
        assertEquals(now, r.data.fetchedAt)
    }

    @Test fun networkErrorWithoutCacheIsFailure() = runTest {
        val r = TideRepository(InMemoryTideCache(), clock).get(brest, FakeProvider(clock, fail = true))
        assertTrue(r is TideResult.Failure)
    }

    @Test fun expiredCacheIsNeverShownAsCurrent() = runTest {
        val cache = InMemoryTideCache()
        TideRepository(cache, clock).get(brest, FakeProvider(clock))
        val later = Clock.fixed(now.plus(Duration.ofDays(30)), ZoneOffset.UTC)
        val r = TideRepository(cache, later).get(brest, FakeProvider(later, fail = true))
        assertTrue(r is TideResult.Failure)
        assertTrue((r as TideResult.Failure).expired != null)
    }

    @Test fun demoAndRealCachesAreSeparate() = runTest {
        val cache = InMemoryTideCache()
        val repo = TideRepository(cache, clock)
        repo.get(brest, DemoTideProvider(clock))
        assertEquals(null, repo.cachedOnly("brest", DataSource.WORLDTIDES))
        assertEquals(DataSource.DEMO, repo.cachedOnly("brest", DataSource.DEMO)!!.source)
    }

    @Test fun staleCacheTriggersRefresh() = runTest {
        val cache = InMemoryTideCache()
        val p = FakeProvider(clock)
        TideRepository(cache, clock).get(brest, p)
        val later = Clock.fixed(now.plus(Duration.ofHours(25)), ZoneOffset.UTC)
        val p2 = FakeProvider(later)
        val r = TideRepository(cache, later).get(brest, p2)
        assertTrue(r is TideResult.Fresh)
        assertEquals(1, p2.calls)
    }

    @Test fun fetchStartsAtLocalMidnightYesterday() {
        // 10 juin 12:00 UTC → minuit du 9 juin à Paris = 8 juin 22:00 UTC.
        assertEquals(utc("2026-06-08T22:00:00Z"), TideRepository.fetchStart(now, brest))
    }

    @Test fun unavailableStationIsRejected() = runTest {
        val r = TideRepository(InMemoryTideCache(), clock).get(PortCatalog.require("nantes"), DemoTideProvider(clock))
        assertTrue(r is TideResult.Failure && r.error is TideProviderException.StationUnavailable)
    }

    @Test fun demoDataIsLabelled() = runTest {
        val d = DemoTideProvider(clock).fetch(brest, now, Duration.ofDays(2))
        assertSame(DataSource.DEMO, d.source)
        assertTrue(!d.source.isReal)
        assertTrue(d.events.any { it.coefficient != null })
    }
}
