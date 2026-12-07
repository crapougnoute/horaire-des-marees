package com.tidalwatch.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.tidalwatch.core.catalog.PortCatalog
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

/** Préférences utilisateur (mémorisées même hors ligne). */
data class UserSettings(
    val portId: String = PortCatalog.DEFAULT_PORT_ID,
    val favorites: Set<String> = setOf(PortCatalog.DEFAULT_PORT_ID),
    val darkTheme: Boolean = true,
    val showCoefficients: Boolean = true,
    val demoMode: Boolean = false,
    val syncHours: Int = 24,
    val alertHigh: Boolean = false,
    val alertHighLeadMin: Int = 30,
    val alertLow: Boolean = false,
    val alertLowLeadMin: Int = 30,
    val alertCoef: Boolean = false,
    val coefThreshold: Int = 95,
)

class SettingsRepository(private val context: Context) {

    private object K {
        val PORT = stringPreferencesKey("port_id")
        val FAVORITES = stringSetPreferencesKey("favorites")
        val DARK = booleanPreferencesKey("dark_theme")
        val SHOW_COEF = booleanPreferencesKey("show_coefficients")
        val DEMO = booleanPreferencesKey("demo_mode")
        val SYNC_HOURS = intPreferencesKey("sync_hours")
        val ALERT_HIGH = booleanPreferencesKey("alert_high")
        val ALERT_HIGH_LEAD = intPreferencesKey("alert_high_lead")
        val ALERT_LOW = booleanPreferencesKey("alert_low")
        val ALERT_LOW_LEAD = intPreferencesKey("alert_low_lead")
        val ALERT_COEF = booleanPreferencesKey("alert_coef")
        val COEF_THRESHOLD = intPreferencesKey("coef_threshold")
    }

    val settings: Flow<UserSettings> = context.dataStore.data.map { p ->
        val d = UserSettings()
        UserSettings(
            portId = p[K.PORT]?.takeIf { PortCatalog.byId(it)?.dataAvailable == true } ?: d.portId,
            favorites = p[K.FAVORITES] ?: d.favorites,
            darkTheme = p[K.DARK] ?: d.darkTheme,
            showCoefficients = p[K.SHOW_COEF] ?: d.showCoefficients,
            demoMode = p[K.DEMO] ?: d.demoMode,
            syncHours = p[K.SYNC_HOURS] ?: d.syncHours,
            alertHigh = p[K.ALERT_HIGH] ?: d.alertHigh,
            alertHighLeadMin = p[K.ALERT_HIGH_LEAD] ?: d.alertHighLeadMin,
            alertLow = p[K.ALERT_LOW] ?: d.alertLow,
            alertLowLeadMin = p[K.ALERT_LOW_LEAD] ?: d.alertLowLeadMin,
            alertCoef = p[K.ALERT_COEF] ?: d.alertCoef,
            coefThreshold = p[K.COEF_THRESHOLD] ?: d.coefThreshold,
        )
    }

    suspend fun current(): UserSettings = settings.first()

    suspend fun selectPort(id: String) = context.dataStore.edit { it[K.PORT] = id }

    suspend fun toggleFavorite(id: String) = context.dataStore.edit { p ->
        val cur = p[K.FAVORITES] ?: UserSettings().favorites
        p[K.FAVORITES] = if (id in cur) cur - id else cur + id
    }

    suspend fun setDarkTheme(v: Boolean) = context.dataStore.edit { it[K.DARK] = v }
    suspend fun setShowCoefficients(v: Boolean) = context.dataStore.edit { it[K.SHOW_COEF] = v }
    suspend fun setDemoMode(v: Boolean) = context.dataStore.edit { it[K.DEMO] = v }
    suspend fun setSyncHours(v: Int) = context.dataStore.edit { it[K.SYNC_HOURS] = v }
    suspend fun setAlertHigh(v: Boolean) = context.dataStore.edit { it[K.ALERT_HIGH] = v }
    suspend fun setAlertHighLead(v: Int) = context.dataStore.edit { it[K.ALERT_HIGH_LEAD] = v }
    suspend fun setAlertLow(v: Boolean) = context.dataStore.edit { it[K.ALERT_LOW] = v }
    suspend fun setAlertLowLead(v: Int) = context.dataStore.edit { it[K.ALERT_LOW_LEAD] = v }
    suspend fun setAlertCoef(v: Boolean) = context.dataStore.edit { it[K.ALERT_COEF] = v }
    suspend fun setCoefThreshold(v: Int) = context.dataStore.edit { it[K.COEF_THRESHOLD] = v.coerceIn(40, 120) }
}
