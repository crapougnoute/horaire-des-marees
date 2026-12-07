package com.tidalwatch.core

import com.tidalwatch.core.tide.CoefficientCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CoefficientCalculatorTest {
    @Test fun rangeToCoefficient() {
        assertEquals(100, CoefficientCalculator.fromRange(6.10))
        assertEquals(120, CoefficientCalculator.fromRange(9.0)) // borné
        assertEquals(20, CoefficientCalculator.fromRange(0.5)) // borné
        assertEquals(70, CoefficientCalculator.fromRange(4.27))
    }

    @Test fun appliesNearestBrestCoefficientToPortHighs() {
        val brest = listOf(
            low("2026-06-10T02:00:00Z", 1.0),
            high("2026-06-10T08:00:00Z", 7.1), // marnage 6,1 → 100
            low("2026-06-10T14:00:00Z", 1.0),
        )
        val port = listOf(low("2026-06-10T07:00:00Z", 0.8), high("2026-06-10T13:00:00Z", 6.5), high("2026-06-12T13:00:00Z", 6.5))
        val out = CoefficientCalculator.apply(port, brest)
        assertNull(out[0].coefficient)
        assertEquals(100, out[1].coefficient)
        assertNull(out[2].coefficient) // trop loin de toute PM de Brest connue
    }
}
