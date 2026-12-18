package com.tidalwatch.data.astro

import android.content.Context
import android.content.SharedPreferences
import com.tidalwatch.BuildConfig
import com.tidalwatch.core.astro.MetNoAstro
import com.tidalwatch.core.astro.OnlineSky
import com.tidalwatch.core.model.Port
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import java.time.LocalDate

/**
 * Lever / coucher du soleil et de la lune récupérés en ligne (MET Norway, sans clé) et gardés sur le téléphone.
 * En ligne : synchronisation des prochains jours. Hors ligne : les valeurs déjà téléchargées restent utilisées ;
 * sans elles, le calcul local (précis à quelques minutes) prend le relais.
 */
object OnlineAstro {
    private const val DAYS_AHEAD = 10L
    private const val RESYNC_MS = 6 * 3600 * 1000L
    private var prefs: SharedPreferences? = null
    private val mutex = Mutex()
    private val _version = MutableStateFlow(0)

    /** Change à chaque nouvelle donnée téléchargée : les écrans se recalculent. */
    val version: StateFlow<Int> = _version.asStateFlow()

    fun init(context: Context) {
        prefs = context.getSharedPreferences("astro_online", Context.MODE_PRIVATE)
    }

    private fun key(port: Port, date: LocalDate) = "%.3f,%.3f|%s".format(java.util.Locale.ROOT, port.latitude, port.longitude, date)

    /** Valeurs en cache pour ce jour, ou null si jamais téléchargées. */
    fun get(port: Port, date: LocalDate): OnlineSky? {
        val raw = prefs?.getString(key(port, date), null) ?: return null
        val v = raw.split(';').map { it.toLongOrNull()?.let(Instant::ofEpochMilli) }
        return if (v.size == 4) OnlineSky(v[0], v[1], v[2], v[3]) else null
    }

    /** Synchronise aujourd'hui et les jours suivants (au plus toutes les 6 h, sauf [force]). Silencieux hors ligne. */
    suspend fun sync(port: Port, today: LocalDate = LocalDate.now(port.timeZone), force: Boolean = false): Boolean {
        val p = prefs ?: return false
        val stamp = "last|" + key(port, today)
        if (!force && System.currentTimeMillis() - p.getLong(stamp, 0) < RESYNC_MS) return false
        purgeOld(p, today)
        val before = _version.value
        for (i in 0..DAYS_AHEAD) {
            val date = today.plusDays(i)
            // Aujourd'hui et demain sont toujours retéléchargés (valeurs affinées) ; les autres jours déjà en cache sont conservés.
            if (i >= 2 && get(port, date) != null) continue
            if (!fetch(port, date)) return _version.value != before // hors ligne : on réessaiera
        }
        p.edit().putLong(stamp, System.currentTimeMillis()).apply()
        return _version.value != before
    }

    /** Supprime les clés dont la date (après le dernier « | ») précède hier (marge d'un jour pour les fuseaux). */
    private fun purgeOld(p: SharedPreferences, today: LocalDate) {
        val limit = today.minusDays(1)
        val old = p.all.keys.filter { k ->
            val d = runCatching { LocalDate.parse(k.substringAfterLast('|')) }.getOrNull()
            d != null && d.isBefore(limit)
        }
        if (old.isNotEmpty()) p.edit().apply { old.forEach { remove(it) } }.apply()
    }

    /** Télécharge un jour précis s'il n'est pas déjà en cache (date choisie dans le calendrier). */
    suspend fun ensure(port: Port, date: LocalDate) {
        if (get(port, date) == null) fetch(port, date)
    }

    private suspend fun fetch(port: Port, date: LocalDate): Boolean = mutex.withLock {
        val p = prefs ?: return false
        val sky = withContext(Dispatchers.IO) {
            try {
                val sun = download(MetNoAstro.url("sun", port.latitude, port.longitude, date, port.timeZone))
                val moon = download(MetNoAstro.url("moon", port.latitude, port.longitude, date, port.timeZone))
                OnlineSky(
                    MetNoAstro.time(sun, "sunrise"), MetNoAstro.time(sun, "sunset"),
                    MetNoAstro.time(moon, "moonrise"), MetNoAstro.time(moon, "moonset"),
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
        } ?: return false
        val raw = listOf(sky.sunrise, sky.sunset, sky.moonrise, sky.moonset).joinToString(";") { it?.toEpochMilli()?.toString() ?: "-" }
        if (p.getString(key(port, date), null) != raw) {
            p.edit().putString(key(port, date), raw).apply()
            _version.value++
        }
        return true
    }

    private fun download(url: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 10_000
            c.readTimeout = 15_000
            // Exigé par MET Norway : identifier l'application.
            c.setRequestProperty("User-Agent", "HoraireDesMarees/${BuildConfig.VERSION_NAME} github.com/crapougnoute/horaire-des-marees")
            if (c.responseCode !in 200..299) error("HTTP ${c.responseCode}")
            return c.inputStream.bufferedReader().use { it.readText() }
        } finally {
            c.disconnect()
        }
    }
}
