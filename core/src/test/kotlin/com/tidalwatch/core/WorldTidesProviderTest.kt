package com.tidalwatch.core

import com.tidalwatch.core.catalog.PortCatalog
import com.tidalwatch.core.model.TideType
import com.tidalwatch.core.provider.TideProviderException
import com.tidalwatch.core.provider.worldtides.WorldTidesProvider
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import java.time.Duration

class WorldTidesProviderTest {
    private lateinit var server: MockWebServer
    private val from = utc("2026-06-09T22:00:00Z")

    @Before fun setUp() { server = MockWebServer(); server.start() }
    @After fun tearDown() = server.shutdown()

    private fun provider(key: String = "k") =
        WorldTidesProvider(key, WorldTidesProvider.createApi(server.url("/").toString()))

    private val body = """
        {"status":200,"callCount":2,"requestDatum":"CD","responseDatum":"CD","station":"BREST",
         "copyright":"Tidal data retrieved from www.worldtides.info. Copyright (c) 2014-2026 Brainware LLC.",
         "heights":[{"dt":1781042400,"date":"x","height":1.5},{"dt":1781044200,"date":"x","height":1.9}],
         "extremes":[{"dt":1781046000,"date":"x","height":1.0,"type":"Low"},
                     {"dt":1781068320,"date":"x","height":7.1,"type":"High"},
                     {"dt":1781090640,"date":"x","height":1.0,"type":"Low"}],
         "unknownField":true}
    """.trimIndent()

    @Test fun parsesExtremesHeightsAndComputesBrestCoefficientInOneCall() = runTest {
        server.enqueue(MockResponse().setBody(body))
        val data = provider().fetch(PortCatalog.require("brest"), from, Duration.ofDays(7))
        assertEquals(3, data.events.size)
        assertEquals(2, data.heights.size)
        assertEquals(TideType.HIGH, data.events[1].type)
        assertEquals(100, data.events[1].coefficient)
        assertEquals("BREST", data.sourceStationName)
        assertNotNull(data.copyright)
        val req = server.takeRequest().requestUrl!!
        assertEquals("CD", req.queryParameter("datum"))
        assertEquals(from.epochSecond.toString(), req.queryParameter("start"))
        assertTrue(req.queryParameterNames.containsAll(listOf("heights", "extremes")))
        assertEquals(1, server.requestCount) // Brest : pas d'appel supplémentaire
    }

    @Test fun otherPortMakesSecondCallForBrestCoefficients() = runTest {
        server.enqueue(MockResponse().setBody(body))
        server.enqueue(MockResponse().setBody(body))
        provider().fetch(PortCatalog.require("saint-malo"), from, Duration.ofDays(7))
        assertEquals(2, server.requestCount)
    }

    @Test fun missingKeyFailsWithoutNetwork() = runTest {
        try { provider(key = "").fetch(PortCatalog.require("brest"), from, Duration.ofDays(7)); fail() }
        catch (e: TideProviderException.MissingApiKey) { assertEquals(0, server.requestCount) }
    }

    @Test fun badKeyIsUnauthorized() = runTest {
        server.enqueue(MockResponse().setResponseCode(400).setBody("""{"status":400,"error":"Invalid api key"}"""))
        try { provider().fetch(PortCatalog.require("brest"), from, Duration.ofDays(7)); fail() }
        catch (_: TideProviderException.Unauthorized) {}
    }

    @Test fun noCreditsIsQuotaExceeded() = runTest {
        server.enqueue(MockResponse().setResponseCode(400).setBody("""{"status":400,"error":"No more credits"}"""))
        try { provider().fetch(PortCatalog.require("brest"), from, Duration.ofDays(7)); fail() }
        catch (_: TideProviderException.QuotaExceeded) {}
    }

    @Test fun disconnectIsNetworkError() = runTest {
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START))
        try { provider().fetch(PortCatalog.require("brest"), from, Duration.ofDays(7)); fail() }
        catch (_: TideProviderException.Network) {}
    }

    @Test fun garbageIsInvalidResponse() = runTest {
        server.enqueue(MockResponse().setBody("<html>oops</html>"))
        try { provider().fetch(PortCatalog.require("brest"), from, Duration.ofDays(7)); fail() }
        catch (_: TideProviderException.InvalidResponse) {}
    }
}
