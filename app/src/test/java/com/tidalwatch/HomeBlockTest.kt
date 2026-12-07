package com.tidalwatch

import com.tidalwatch.ui.phone.HomeBlock
import org.junit.Assert.assertEquals
import org.junit.Test

class HomeBlockTest {
    @Test fun savedOrderIsKeptAndCompleted() {
        val order = HomeBlock.ordered(listOf("MOON", "UNKNOWN", "CHART", "MOON"))
        assertEquals(listOf(HomeBlock.MOON, HomeBlock.CHART, HomeBlock.TIDE_NOW, HomeBlock.UPCOMING, HomeBlock.PHOTO), order)
        assertEquals(HomeBlock.entries, HomeBlock.ordered(emptyList()))
    }
}
