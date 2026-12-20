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

    /** Valeurs choisies librement dans la fenêtre de réglage (téléphone). */
    fun setHighLead(min: Int) = edit(true) { setAlertHighLead(min.coerceIn(0, MAX_LEAD)) }
    fun setLowLead(min: Int) = edit(true) { setAlertLowLead(min.coerceIn(0, MAX_LEAD)) }
    fun setCoefHour(h: Int) = edit(true) { setCoefAlertHour(h) }
    fun setDailyHour(h: Int) = edit(true) { setDailyHour(h) }

    fun setTheme(name: String) = edit { setTheme(name) }
    fun setDial(center: List<String>, tiles: List<String>, ring: Boolean) = edit { setDial(center, tiles, ring) }
    fun setWatchMenu(ids: List<String>) = edit { setWatchMenu(ids) }
    fun setWeatherPlace(mode: String, city: String? = null) = edit { setWeatherPlace(mode, city) }

    /** Montre : délai d'alerte réglé pas à pas (−/+) parmi [LEAD_STEPS]. */
    fun stepHighLead(dir: Int) { val v = stepLead(settings.value.alertHighLeadMin, dir); edit(true) { setAlertHighLead(v) } }
    fun stepLowLead(dir: Int) { val v = stepLead(settings.value.alertLowLeadMin, dir); edit(true) { setAlertLowLead(v) } }
    /** Montre : heure réglée à ±1 h, en boucle sur 24 h. */
    fun stepCoefHour(dir: Int) { val v = (settings.value.coefAlertHour + dir).mod(24); edit(true) { setCoefAlertHour(v) } }
    fun stepDailyHour(dir: Int) { val v = (settings.value.dailyHour + dir).mod(24); edit(true) { setDailyHour(v) } }

    fun changeCoefThreshold(delta: Int) {
        val next = settings.value.coefThreshold + delta
        edit(true) { setCoefThreshold(next) }
    }

    companion object {
        /** Raccourcis proposés dans la fenêtre de réglage du téléphone. */
        val LEADS = listOf(0, 15, 30, 60, 120)
        const val MAX_LEAD = 360
        val HOURS = listOf(6, 7, 8, 9, 12, 18, 20)
        val LEAD_STEPS = listOf(0, 5, 10, 15, 20, 30, 45, 60, 90, 120, 180, 240, 300, 360)

        /** Pas suivant (dir = +1) ou précédent (−1) ; une valeur hors liste rejoint le pas le plus proche. */
        fun stepLead(cur: Int, dir: Int): Int =
            if (dir > 0) LEAD_STEPS.firstOrNull { it > cur } ?: LEAD_STEPS.last()
            else LEAD_STEPS.lastOrNull { it < cur } ?: LEAD_STEPS.first()
    }
}
