package com.tidalwatch

import com.tidalwatch.ui.phone.HomeBlock
import org.junit.Assert.assertEquals
import org.junit.Test

class HomeBlockTest {
    @Test fun savedOrderIsKeptAndCompleted() {
        val order = HomeBlock.ordered(listOf("MOON", "UNKNOWN", "CHART", "MOON"))
        assertEquals(
            listOf(HomeBlock.MOON, HomeBlock.CHART) + HomeBlock.entries.filter { it != HomeBlock.MOON && it != HomeBlock.CHART },
            order,
        )
        assertEquals(HomeBlock.entries, HomeBlock.ordered(emptyList()))
    }

    @Test fun hiddenBlocksDefaultToNewOnesAndFollowUserChoice() {
        assertEquals(setOf(HomeBlock.COEFFICIENTS, HomeBlock.SUN, HomeBlock.NIGHT_SKY), HomeBlock.hidden(null))
        assertEquals(emptySet<HomeBlock>(), HomeBlock.hidden(emptySet()))
        assertEquals(setOf(HomeBlock.CHART), HomeBlock.hidden(setOf("CHART", "UNKNOWN")))
    }
}
