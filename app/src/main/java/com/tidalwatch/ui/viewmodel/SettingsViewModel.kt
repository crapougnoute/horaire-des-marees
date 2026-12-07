package com.tidalwatch.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.tidalwatch.appContainer
import com.tidalwatch.data.prefs.SettingsRepository
import com.tidalwatch.data.prefs.UserSettings
import com.tidalwatch.notifications.TideAlertScheduler
import com.tidalwatch.sync.SyncScheduler
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(app: Application) : AndroidViewModel(app) {
    private val container = app.appContainer
    val apiKeyConfigured = container.apiKeyConfigured

    val settings: StateFlow<UserSettings> =
        container.settings.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UserSettings())

    private fun edit(rescheduleAlerts: Boolean = false, block: suspend SettingsRepository.() -> Unit) {
        viewModelScope.launch {
            container.settings.block()
            if (rescheduleAlerts) TideAlertScheduler.reschedule(getApplication(), container)
        }
    }

    fun setDarkTheme(v: Boolean) = edit { setDarkTheme(v) }
    fun setShowCoefficients(v: Boolean) = edit(true) { setShowCoefficients(v) }
    fun setDemoMode(v: Boolean) = edit { setDemoMode(v) }
    fun setAlertHigh(v: Boolean) = edit(true) { setAlertHigh(v) }
    fun setAlertLow(v: Boolean) = edit(true) { setAlertLow(v) }
    fun setAlertCoef(v: Boolean) = edit(true) { setAlertCoef(v) }

    /** Délais proposés : 30 min ou 1 h (bascule). */
    fun cycleHighLead() {
        val next = if (settings.value.alertHighLeadMin == 30) 60 else 30
        edit(true) { setAlertHighLead(next) }
    }

    fun cycleLowLead() {
        val next = if (settings.value.alertLowLeadMin == 30) 60 else 30
        edit(true) { setAlertLowLead(next) }
    }

    fun changeCoefThreshold(delta: Int) {
        val next = settings.value.coefThreshold + delta
        edit(true) { setCoefThreshold(next) }
    }

    /** Fréquences autorisées : 6, 12, 24 ou 48 h (WorkManager impose 15 min minimum ; on reste sobre). */
    fun cycleSyncHours() {
        val options = listOf(6, 12, 24, 48)
        val next = options[(options.indexOf(settings.value.syncHours).coerceAtLeast(0) + 1) % options.size]
        edit { setSyncHours(next) }
        SyncScheduler.schedule(getApplication(), next)
    }
}
