package com.tidalwatch.core

import com.tidalwatch.core.astro.MetNoAstro
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class MetNoAstroTest {
    private val moon = """{"type":"Feature","properties":{"body":"Moon","moonrise":{"time":"2026-12-08T08:55+01:00","azimuth":118.2},
        "moonset":{"time":null,"azimuth":null},"high_moon":{"time":"2026-12-08T12:10+01:00","disc_centre_elevation":20.1}}}"""

    @Test fun parsesTimesAndMissingEvents() {
        assertEquals(Instant.parse("2026-12-08T07:55:00Z"), MetNoAstro.time(moon, "moonrise"))
        assertNull(MetNoAstro.time(moon, "moonset"))
        assertNull(MetNoAstro.time("not json", "moonrise"))
    }

    @Test fun urlEncodesOffsetOfThatDay() {
        val paris = ZoneId.of("Europe/Paris")
        assertEquals(
            "https://api.met.no/weatherapi/sunrise/3.0/moon?lat=48.3830&lon=-4.4950&date=2026-07-01&offset=%2B02:00",
            MetNoAstro.url("moon", 48.383, -4.495, LocalDate.of(2026, 7, 1), paris),
        )
        assert(MetNoAstro.url("sun", 0.0, 0.0, LocalDate.of(2026, 1, 1), ZoneId.of("UTC")).endsWith("offset=%2B00:00"))
    }
}
