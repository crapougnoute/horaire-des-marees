package com.tidalwatch

import com.tidalwatch.ui.DialInfo
import com.tidalwatch.ui.WatchMenuItem
import com.tidalwatch.ui.chosen
import com.tidalwatch.ui.theme.AppTheme
import com.tidalwatch.ui.viewmodel.SettingsViewModel
import org.junit.Assert.assertEquals
import org.junit.Test

class CustomizationTest {
    @Test fun chosenKeepsUserOrderAndIgnoresUnknown() {
        assertEquals(DialInfo.DEFAULT_TILES, chosen(null, DialInfo.TILES, DialInfo.DEFAULT_TILES))
        assertEquals(listOf(DialInfo.WIND, DialInfo.SEA), chosen(listOf("WIND", "OLD", "SEA", "WIND"), DialInfo.TILES, DialInfo.DEFAULT_TILES))
        // Une info du centre n'est pas acceptée parmi les pastilles.
        assertEquals(listOf(DialInfo.MOON), chosen(listOf("HEIGHT", "MOON"), DialInfo.TILES, DialInfo.DEFAULT_TILES))
        assertEquals(emptyList<WatchMenuItem>(), chosen(emptyList(), WatchMenuItem.entries, WatchMenuItem.DEFAULT))
    }

    @Test fun leadStepsMoveByHandAndStayInRange() {
        assertEquals(45, SettingsViewModel.stepLead(30, 1))
        assertEquals(20, SettingsViewModel.stepLead(30, -1))
        assertEquals(0, SettingsViewModel.stepLead(0, -1))
        assertEquals(360, SettingsViewModel.stepLead(360, 1))
        assertEquals(30, SettingsViewModel.stepLead(25, 1)) // valeur réglée sur le téléphone : rejoint le pas voisin
    }

    @Test fun unknownThemeFallsBackToOcean() {
        assertEquals(AppTheme.OCEAN, AppTheme.of("INCONNU"))
        assertEquals(AppTheme.SUNSET, AppTheme.of("SUNSET"))
    }
}
