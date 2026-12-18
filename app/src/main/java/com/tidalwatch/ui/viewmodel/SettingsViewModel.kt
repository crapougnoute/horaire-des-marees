package com.tidalwatch.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.tidalwatch.appContainer
import com.tidalwatch.data.prefs.SettingsRepository
import com.tidalwatch.data.prefs.UserSettings
import com.tidalwatch.notifications.TideAlertScheduler
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(app: Application) : AndroidViewModel(app) {
    private val container = app.appContainer

    val settings: StateFlow<UserSettings> =
        container.settings.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UserSettings())

    private fun edit(rescheduleAlerts: Boolean = false, block: suspend SettingsRepository.() -> Unit) {
        viewModelScope.launch {
            try {
                container.settings.block()
                if (rescheduleAlerts) TideAlertScheduler.reschedule(getApplication(), container)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Échec d'écriture DataStore (disque plein, fichier corrompu) : on ignore, l'interface garde l'ancienne valeur.
            }
        }
    }

    fun setDarkTheme(v: Boolean) = edit { setDarkTheme(v) }
    fun setShowCoefficients(v: Boolean) = edit(true) { setShowCoefficients(v) }
    fun setAlertHigh(v: Boolean) = edit(true) { setAlertHigh(v) }
    fun setAlertLow(v: Boolean) = edit(true) { setAlertLow(v) }
    fun setAlertCoef(v: Boolean) = edit(true) { setAlertCoef(v) }
    fun setHomeOrder(ids: List<String>) = edit { setHomeOrder(ids) }
    fun setHomeLayout(order: List<String>, hidden: Set<String>) = edit { setHomeLayout(order, hidden) }

    fun setAlertDaily(v: Boolean) = edit(true) { setAlertDaily(v) }
    fun setQuietNight(v: Boolean) = edit(true) { setQuietNight(v) }

    /** Délais proposés, en boucle : à l'heure, 15 min, 30 min, 1 h, 2 h avant. */
    // Valeur calculée hors du bloc : dans edit {}, « settings » désigne le Flow du dépôt.
    fun cycleHighLead() { val v = nextLead(settings.value.alertHighLeadMin); edit(true) { setAlertHighLead(v) } }
    fun cycleLowLead() { val v = nextLead(settings.value.alertLowLeadMin); edit(true) { setAlertLowLead(v) } }

    /** Heures proposées pour l'alerte coefficient et le résumé du jour. */
    fun cycleCoefHour() { val v = nextHour(settings.value.coefAlertHour); edit(true) { setCoefAlertHour(v) } }
    fun cycleDailyHour() { val v = nextHour(settings.value.dailyHour); edit(true) { setDailyHour(v) } }

    /** Valeurs choisies librement dans la fenêtre de réglage (téléphone). */
    fun setHighLead(min: Int) = edit(true) { setAlertHighLead(min.coerceIn(0, MAX_LEAD)) }
    fun setLowLead(min: Int) = edit(true) { setAlertLowLead(min.coerceIn(0, MAX_LEAD)) }
    fun setCoefHour(h: Int) = edit(true) { setCoefAlertHour(h) }
    fun setDailyHour(h: Int) = edit(true) { setDailyHour(h) }

    fun changeCoefThreshold(delta: Int) {
        val next = settings.value.coefThreshold + delta
        edit(true) { setCoefThreshold(next) }
    }

    companion object {
        val LEADS = listOf(0, 15, 30, 60, 120)
        const val MAX_LEAD = 360
        val HOURS = listOf(6, 7, 8, 9, 12, 18, 20)
        fun nextLead(cur: Int) = LEADS.firstOrNull { it > cur } ?: LEADS.first()
        fun nextHour(cur: Int) = HOURS.firstOrNull { it > cur } ?: HOURS.first()
    }
}
