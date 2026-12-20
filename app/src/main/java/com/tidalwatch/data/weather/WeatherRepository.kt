package com.tidalwatch.data.weather

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.CancellationSignal
import androidx.core.content.ContextCompat
import com.tidalwatch.BuildConfig
import com.tidalwatch.core.catalog.PortCatalog
import com.tidalwatch.core.model.Port
import com.tidalwatch.core.weather.OpenMeteo
import com.tidalwatch.core.weather.Place
import com.tidalwatch.core.weather.WeatherReport
import com.tidalwatch.data.prefs.UserSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import java.util.Locale
import kotlin.coroutines.resume

/** État de la météo affiché : dernier relevé (gardé hors ligne) et chargement en cours. */
data class WeatherState(val report: WeatherReport? = null, val loading: Boolean = false, val failed: Boolean = false)

/**
 * Météo sans clé : modèles Météo-France (AROME / ARPEGE) via Open-Meteo, plus l'état de la mer.
 * Lieu : port choisi, position du téléphone/de la montre ou ville choisie. Rafraîchie au plus toutes les
 * 15 min pendant que l'appli est ouverte ; le dernier relevé reste affiché hors ligne (avec son heure).
 */
object WeatherRepository {
    private const val MAX_AGE_MS = 15 * 60 * 1000L
    private var prefs: SharedPreferences? = null
    private val mutex = Mutex()
    private val _state = MutableStateFlow(WeatherState())
    val state: StateFlow<WeatherState> = _state.asStateFlow()

    /** Captures d'écran et tests : météo d'exemple, sans réseau. */
    internal fun showForPreview(report: WeatherReport?) { _state.value = WeatherState(report) }

    fun init(context: Context) {
        prefs = context.getSharedPreferences("weather", Context.MODE_PRIVATE)
    }

    /** Dernier relevé gardé hors ligne (à appeler hors du thread principal). Ne remplace jamais un relevé plus récent. */
    fun loadCache() {
        val p = prefs ?: return
        val json = p.getString("forecast", null) ?: return
        val report = OpenMeteo.parseForecast(json, p.getString("place", "") ?: "", Instant.ofEpochMilli(p.getLong("at", 0))) ?: return
        _state.compareAndSet(WeatherState(), WeatherState(report.copy(marine = p.getString("marine", null)?.let(OpenMeteo::parseMarine))))
    }

    /** Ville au format enregistré dans les réglages : « nom|latitude|longitude ». */
    fun encode(place: Place) = "%s|%.4f|%.4f".format(Locale.ROOT, place.label.replace("|", " "), place.latitude, place.longitude)

    fun cityName(raw: String?): String? = raw?.substringBefore('|')?.takeIf { it.isNotBlank() }

    /** Met à jour si le relevé a plus de 15 min, si le lieu a changé ou si [force]. Silencieux hors ligne. */
    suspend fun refresh(context: Context, settings: UserSettings, port: Port, force: Boolean = false) = mutex.withLock {
        val p = prefs ?: return@withLock
        val target = target(context, settings, port) ?: return@withLock
        val (name, lat, lon) = target
        val key = "%.2f,%.2f".format(Locale.ROOT, lat, lon)
        val fresh = System.currentTimeMillis() - p.getLong("at", 0) < MAX_AGE_MS && p.getString("key", null) == key
        if (fresh && !force) return@withLock
        _state.value = _state.value.copy(loading = true, failed = false)
        val now = Instant.now()
        // Écran quitté pendant le téléchargement (annulation) : on n'affiche pas « chargement » indéfiniment.
        val result = try { withContext(Dispatchers.IO) {
            try {
                val json = download(OpenMeteo.forecastUrl(lat, lon))
                // La mer est facultative (lieu loin des côtes, service indisponible) : l'échec n'empêche pas la météo.
                val marine = runCatching { download(OpenMeteo.marineUrl(lat, lon)) }.getOrNull()
                Triple(json, marine, OpenMeteo.parseForecast(json, name, now))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
        } } catch (e: CancellationException) {
            _state.value = _state.value.copy(loading = false)
            throw e
        }
        val report = result?.third
        if (result == null || report == null) {
            _state.value = _state.value.copy(loading = false, failed = true)
            return@withLock
        }
        p.edit().putString("forecast", result.first).putString("marine", result.second).putString("place", name)
            .putLong("at", now.toEpochMilli()).putString("key", key).apply()
        _state.value = WeatherState(report.copy(marine = result.second?.let(OpenMeteo::parseMarine)))
    }

    /** Recherche de ville (Open-Meteo, noms GeoNames). Liste vide hors ligne. */
    suspend fun search(name: String): List<Place> = withContext(Dispatchers.IO) {
        if (name.isBlank()) return@withContext emptyList()
        try {
            OpenMeteo.parseSearch(download(OpenMeteo.searchUrl(name)))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            emptyList()
        }
    }

    /** (nom affiché, latitude, longitude) selon le lieu choisi ; position introuvable : le port. */
    private suspend fun target(context: Context, s: UserSettings, port: Port): Triple<String, Double, Double>? {
        when (s.weatherMode) {
            "CITY" -> s.weatherCity?.split('|')?.takeIf { it.size == 3 }?.let { f ->
                val lat = f[1].toDoubleOrNull()
                val lon = f[2].toDoubleOrNull()
                if (lat != null && lon != null) return Triple(f[0], lat, lon)
            }
            "GPS" -> locate(context)?.let { loc ->
                val near = withContext(Dispatchers.Default) { PortCatalog.nearest(loc.latitude, loc.longitude).first }
                return Triple("Ma position (près de ${near.name})", loc.latitude, loc.longitude)
            }
        }
        return Triple(port.name, port.latitude, port.longitude)
    }

    @SuppressLint("MissingPermission")
    private suspend fun locate(context: Context): Location? {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) return null
        val lm = context.getSystemService(LocationManager::class.java) ?: return null
        val enabled = runCatching { lm.getProviders(true) }.getOrDefault(emptyList())
        val provider = listOf("fused", LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER).firstOrNull { it in enabled }
            ?: return null
        return withTimeoutOrNull(15_000) {
            suspendCancellableCoroutine<Location?> { cont ->
                val signal = CancellationSignal()
                cont.invokeOnCancellation { signal.cancel() }
                lm.getCurrentLocation(provider, signal, context.mainExecutor) { loc -> cont.resume(loc) }
            }
        } ?: enabled.firstNotNullOfOrNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }
    }

    private fun download(url: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 10_000
            c.readTimeout = 15_000
            c.setRequestProperty("User-Agent", "HoraireDesMarees/${BuildConfig.VERSION_NAME}")
            if (c.responseCode !in 200..299) error("HTTP ${c.responseCode}")
            return c.inputStream.bufferedReader().use { it.readText() }
        } finally {
            c.disconnect()
        }
    }
}
