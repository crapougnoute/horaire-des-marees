package com.tidalwatch.core

import com.tidalwatch.core.format.TideFormat
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Duration
import java.time.ZoneId

class FormatTest {
    private val f = TideFormat()
    private val paris = ZoneId.of("Europe/Paris")

    @Test fun frenchDecimalComma() = assertEquals("4,82 m", f.height(4.8213))

    @Test fun countdown() {
        assertEquals("01 h 24", f.countdown(Duration.ofMinutes(84)))
        assertEquals("12 min", f.countdown(Duration.ofMinutes(12)))
        assertEquals("0 min", f.countdown(Duration.ofMinutes(-5)))
    }

    @Test fun twentyFourHourClockInPortZoneAcrossDst() {
        assertEquals("16:42", f.time(utc("2026-07-01T14:42:00Z"), paris)) // été UTC+2
        assertEquals("15:42", f.time(utc("2026-12-01T14:42:00Z"), paris)) // hiver UTC+1
    }
}
