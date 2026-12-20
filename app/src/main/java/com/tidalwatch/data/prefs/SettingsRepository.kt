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
    val alertHigh: Boolean = false,
    val alertHighLeadMin: Int = 30,
    val alertLow: Boolean = false,
    val alertLowLeadMin: Int = 30,
    val alertCoef: Boolean = false,
    val coefThreshold: Int = 95,
    /** Ordre des blocs de l'accueil du téléphone (identifiants ; vide = ordre par défaut). */
    val homeOrder: List<String> = emptyList(),
    /** Blocs masqués de l'accueil ; null = jamais personnalisé (choix par défaut). */
    val homeHidden: Set<String>? = null,
    val coefAlertHour: Int = 8,
    val alertDaily: Boolean = false,
    val dailyHour: Int = 7,
    val quietNight: Boolean = false,
    /** Thème de couleurs (nom de AppTheme). */
    val theme: String = "OCEAN",
    /** Cadran d'accueil : infos au centre et pastilles du bas (noms de DialInfo, dans l'ordre) ; null = choix par défaut. */
    val dialCenter: List<String>? = null,
    val dialTiles: List<String>? = null,
    /** Horloge des marées autour du cadran. */
    val dialRing: Boolean = true,
    /** Menu d'accueil de la montre : entrées visibles, dans l'ordre (noms de WatchMenuItem) ; null = par défaut. */
    val watchMenu: List<String>? = null,
    /** Lieu de la météo : PORT (port choisi), GPS (ma position) ou CITY (ville choisie). */
    val weatherMode: String = "PORT",
    /** Ville choisie pour la météo : « nom|latitude|longitude ». */
    val weatherCity: String? = null,
)

class SettingsRepository(private val context: Context) {

    private object K {
        val PORT = stringPreferencesKey("port_id")
        val FAVORITES = stringSetPreferencesKey("favorites")
        val DARK = booleanPreferencesKey("dark_theme")
        val SHOW_COEF = booleanPreferencesKey("show_coefficients")
        val ALERT_HIGH = booleanPreferencesKey("alert_high")
        val ALERT_HIGH_LEAD = intPreferencesKey("alert_high_lead")
        val ALERT_LOW = booleanPreferencesKey("alert_low")
        val ALERT_LOW_LEAD = intPreferencesKey("alert_low_lead")
        val ALERT_COEF = booleanPreferencesKey("alert_coef")
        val COEF_THRESHOLD = intPreferencesKey("coef_threshold")
        val HOME_ORDER = stringPreferencesKey("home_order")
        val HOME_HIDDEN = stringPreferencesKey("home_hidden")
        val COEF_HOUR = intPreferencesKey("coef_alert_hour")
        val DAILY = booleanPreferencesKey("alert_daily")
        val DAILY_HOUR = intPreferencesKey("daily_hour")
        val QUIET = booleanPreferencesKey("quiet_night")
        val THEME = stringPreferencesKey("theme")
        val DIAL_CENTER = stringPreferencesKey("dial_center")
        val DIAL_TILES = stringPreferencesKey("dial_tiles")
        val DIAL_RING = booleanPreferencesKey("dial_ring")
        val WATCH_MENU = stringPreferencesKey("watch_menu")
        val WEATHER_MODE = stringPreferencesKey("weather_mode")
        val WEATHER_CITY = stringPreferencesKey("weather_city")
    }

    private fun csv(v: String?): List<String>? = v?.split(',')?.filter { it.isNotBlank() }

    val settings: Flow<UserSettings> = context.dataStore.data.map { p ->
        val d = UserSettings()
        UserSettings(
            portId = p[K.PORT]?.takeIf { PortCatalog.byId(it)?.dataAvailable == true } ?: d.portId,
            favorites = p[K.FAVORITES] ?: d.favorites,
            darkTheme = p[K.DARK] ?: d.darkTheme,
            showCoefficients = p[K.SHOW_COEF] ?: d.showCoefficients,
            alertHigh = p[K.ALERT_HIGH] ?: d.alertHigh,
            alertHighLeadMin = p[K.ALERT_HIGH_LEAD] ?: d.alertHighLeadMin,
            alertLow = p[K.ALERT_LOW] ?: d.alertLow,
            alertLowLeadMin = p[K.ALERT_LOW_LEAD] ?: d.alertLowLeadMin,
            alertCoef = p[K.ALERT_COEF] ?: d.alertCoef,
            coefThreshold = (p[K.COEF_THRESHOLD] ?: d.coefThreshold).coerceIn(40, 120),
            homeOrder = p[K.HOME_ORDER]?.split(',')?.filter { it.isNotBlank() } ?: d.homeOrder,
            homeHidden = p[K.HOME_HIDDEN]?.split(',')?.filter { it.isNotBlank() }?.toSet() ?: d.homeHidden,
            coefAlertHour = p[K.COEF_HOUR] ?: d.coefAlertHour,
            alertDaily = p[K.DAILY] ?: d.alertDaily,
            dailyHour = p[K.DAILY_HOUR] ?: d.dailyHour,
            quietNight = p[K.QUIET] ?: d.quietNight,
            theme = p[K.THEME] ?: d.theme,
            dialCenter = csv(p[K.DIAL_CENTER]),
            dialTiles = csv(p[K.DIAL_TILES]),
            dialRing = p[K.DIAL_RING] ?: d.dialRing,
            watchMenu = csv(p[K.WATCH_MENU]),
            weatherMode = p[K.WEATHER_MODE] ?: d.weatherMode,
            weatherCity = p[K.WEATHER_CITY],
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
    suspend fun setAlertHigh(v: Boolean) = context.dataStore.edit { it[K.ALERT_HIGH] = v }
    suspend fun setAlertHighLead(v: Int) = context.dataStore.edit { it[K.ALERT_HIGH_LEAD] = v }
    suspend fun setAlertLow(v: Boolean) = context.dataStore.edit { it[K.ALERT_LOW] = v }
    suspend fun setAlertLowLead(v: Int) = context.dataStore.edit { it[K.ALERT_LOW_LEAD] = v }
    suspend fun setAlertCoef(v: Boolean) = context.dataStore.edit { it[K.ALERT_COEF] = v }
    suspend fun setHomeOrder(ids: List<String>) = context.dataStore.edit { it[K.HOME_ORDER] = ids.joinToString(",") }

    /** Ordre et blocs masqués de l'accueil, enregistrés ensemble. */
    suspend fun setHomeLayout(order: List<String>, hidden: Set<String>) = context.dataStore.edit {
        it[K.HOME_ORDER] = order.joinToString(",")
        it[K.HOME_HIDDEN] = hidden.joinToString(",")
    }
    suspend fun setCoefThreshold(v: Int) = context.dataStore.edit { it[K.COEF_THRESHOLD] = v.coerceIn(40, 120) }
    suspend fun setCoefAlertHour(v: Int) = context.dataStore.edit { it[K.COEF_HOUR] = v.mod(24) }
    suspend fun setAlertDaily(v: Boolean) = context.dataStore.edit { it[K.DAILY] = v }
    suspend fun setDailyHour(v: Int) = context.dataStore.edit { it[K.DAILY_HOUR] = v.mod(24) }
    suspend fun setQuietNight(v: Boolean) = context.dataStore.edit { it[K.QUIET] = v }
    suspend fun setTheme(v: String) = context.dataStore.edit { it[K.THEME] = v }
    suspend fun setDial(center: List<String>, tiles: List<String>, ring: Boolean) = context.dataStore.edit {
        it[K.DIAL_CENTER] = center.joinToString(",")
        it[K.DIAL_TILES] = tiles.joinToString(",")
        it[K.DIAL_RING] = ring
    }
    suspend fun setWatchMenu(ids: List<String>) = context.dataStore.edit { it[K.WATCH_MENU] = ids.joinToString(",") }

    /** Lieu de la météo ; [city] = « nom|latitude|longitude » pour le mode CITY. */
    suspend fun setWeatherPlace(mode: String, city: String? = null) = context.dataStore.edit {
        it[K.WEATHER_MODE] = mode
        if (city != null) it[K.WEATHER_CITY] = city
    }
}
