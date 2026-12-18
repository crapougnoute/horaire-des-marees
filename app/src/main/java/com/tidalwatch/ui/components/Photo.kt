package com.tidalwatch.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import com.tidalwatch.data.astro.OnlineAstro
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.tidalwatch.R
import com.tidalwatch.core.astro.LightBand
import com.tidalwatch.core.astro.PhotoDay
import com.tidalwatch.core.astro.PhotoEvent
import com.tidalwatch.core.astro.SkyCalculator
import com.tidalwatch.core.astro.TimeWindow
import com.tidalwatch.core.format.TideFormat
import com.tidalwatch.core.model.Port
import java.time.Duration
import java.time.Instant
import java.time.LocalDate

/** Journée photo d'un port, avec la nuit qui suit (pour la nuit noire et le ciel sans lune). */
data class PhotoInfo(val day: PhotoDay, val nextDay: PhotoDay, val darkSky: TimeWindow?)

/** Petit cache LRU partagé (accueil, page Photo, montre, widgets) : chaque journée n'est calculée qu'une fois. */
private class Lru<V>(private val max: Int) {
    private val map = object : LinkedHashMap<String, V>(max, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, V>?) = size > max
    }
    fun peek(key: String): V? = synchronized(map) { map[key] }
    fun getOrPut(key: String, compute: () -> V): V = synchronized(map) { map[key] } ?: compute().also { v -> synchronized(map) { map[key] = v } }
}

private val photoCache = Lru<PhotoInfo>(12)
private val bandCache = Lru<List<LightBand>>(12)

private fun photoKey(port: Port, date: LocalDate) = "${port.id}|$date|${OnlineAstro.version.value}"

/**
 * Journée photo (calcul local de quelques millisecondes, mis en cache). Lever / coucher du soleil et de la lune
 * remplacés par les valeurs officielles téléchargées quand elles existent (voir OnlineAstro).
 */
fun photoInfo(port: Port, date: LocalDate): PhotoInfo = photoCache.getOrPut(photoKey(port, date)) {
    val day = withOnline(port, SkyCalculator.photoDay(date, port.timeZone, port.latitude, port.longitude))
    val next = withOnline(port, SkyCalculator.photoDay(date.plusDays(1), port.timeZone, port.latitude, port.longitude))
    val dusk = day[PhotoEvent.ASTRO_DUSK]
    val dawn = next[PhotoEvent.ASTRO_DAWN]
    PhotoInfo(day, next, if (dusk != null && dawn != null) SkyCalculator.darkSky(dusk, dawn, port.latitude, port.longitude) else null)
}

private fun withOnline(port: Port, day: PhotoDay): PhotoDay {
    val o = OnlineAstro.get(port, day.date) ?: return day
    val events = day.events.map { (e, t) ->
        e to when (e) {
            PhotoEvent.SUNRISE -> o.sunrise ?: t
            PhotoEvent.SUNSET -> o.sunset ?: t
            else -> t
        }
    }
    return day.copy(
        events = events, moonrise = o.moonrise, moonset = o.moonset,
        moonriseAzimuthDeg = day.moonriseAzimuthDeg.takeIf { o.moonrise != null },
        moonsetAzimuthDeg = day.moonsetAzimuthDeg.takeIf { o.moonset != null },
    )
}

@Composable
fun rememberPhotoInfo(port: Port, date: LocalDate): PhotoInfo {
    val v by OnlineAstro.version.collectAsState()
    // Calcul synchrone (quelques ms, cache LRU) : jamais de valeur factice affichée ni de saut de mise en page.
    // La version des données en ligne est une clé : les horaires officiels remplacent le calcul local dès leur arrivée.
    return remember(port.id, date, v) { photoInfo(port, date) }
}

/** Lumière de la journée par tranches de 5 min (288 valeurs), pour la frise colorée. */
private fun bandKey(port: Port, date: LocalDate) = "${port.id}|$date"

fun lightBands(port: Port, date: LocalDate): List<LightBand> = bandCache.getOrPut(bandKey(port, date)) {
    val start = date.atStartOfDay(port.timeZone).toInstant()
    val minutes = Duration.between(start, date.plusDays(1).atStartOfDay(port.timeZone).toInstant()).toMinutes().toInt()
    (0 until minutes step 5).map {
        SkyCalculator.band(SkyCalculator.sun(start.plusSeconds(it * 60L + 150L), port.latitude, port.longitude).altitudeDeg)
    }
}

/** Prochain moment de lumière après [now] (aujourd'hui ou demain). */
fun PhotoInfo.nextEvent(now: Instant): Pair<PhotoEvent, Instant>? =
    (day.events + nextDay.events).firstOrNull { it.second.isAfter(now) }

fun bandName(b: LightBand): Int = when (b) {
    LightBand.DAY -> R.string.band_day
    LightBand.GOLDEN -> R.string.band_golden
    LightBand.BLUE -> R.string.band_blue
    LightBand.NAUTICAL -> R.string.band_nautical
    LightBand.ASTRONOMICAL -> R.string.band_astronomical
    LightBand.NIGHT -> R.string.band_night
}

fun bandColor(b: LightBand): Color = when (b) {
    LightBand.DAY -> Color(0xFF8EC9F0)
    LightBand.GOLDEN -> Color(0xFFF2A93B)
    LightBand.BLUE -> Color(0xFF3C6FD1)
    LightBand.NAUTICAL -> Color(0xFF26387A)
    LightBand.ASTRONOMICAL -> Color(0xFF18204A)
    LightBand.NIGHT -> Color(0xFF080B1C)
}

fun eventName(e: PhotoEvent): Int = when (e) {
    PhotoEvent.ASTRO_DAWN -> R.string.event_astro_dawn
    PhotoEvent.NAUTICAL_DAWN -> R.string.event_nautical_dawn
    PhotoEvent.BLUE_MORNING_START -> R.string.event_blue_morning
    PhotoEvent.GOLDEN_MORNING_START -> R.string.event_golden_morning
    PhotoEvent.SUNRISE -> R.string.event_sunrise
    PhotoEvent.GOLDEN_MORNING_END -> R.string.event_golden_morning_end
    PhotoEvent.GOLDEN_EVENING_START -> R.string.event_golden_evening
    PhotoEvent.SUNSET -> R.string.event_sunset
    PhotoEvent.BLUE_EVENING_START -> R.string.event_blue_evening
    PhotoEvent.CIVIL_DUSK -> R.string.event_civil_dusk
    PhotoEvent.NAUTICAL_DUSK -> R.string.event_nautical_dusk
    PhotoEvent.ASTRO_DUSK -> R.string.event_astro_dusk
}

/** Ligne « libellé — valeur » prête à afficher (montre et téléphone). */
data class PhotoRow(val label: Int, val value: String, val highlight: Boolean = false)

/** Les horaires utiles au photographe, dans l'ordre de la journée. */
fun photoRows(info: PhotoInfo, port: Port, fmt: TideFormat): List<PhotoRow> {
    val zone = port.timeZone
    val d = info.day
    fun t(i: Instant?) = i?.let { fmt.time(it, zone) } ?: "—"
    fun range(a: PhotoEvent, b: PhotoEvent) = "${t(d[a])} → ${t(d[b])}"
    fun withDir(i: Instant?, az: Double?) = if (i == null) "—" else t(i) + (az?.let { " · " + fmt.azimuth(it) } ?: "")
    return listOf(
        PhotoRow(R.string.row_astro_dawn, t(d[PhotoEvent.ASTRO_DAWN])),
        PhotoRow(R.string.row_nautical_dawn, t(d[PhotoEvent.NAUTICAL_DAWN])),
        PhotoRow(R.string.row_blue_morning, range(PhotoEvent.BLUE_MORNING_START, PhotoEvent.GOLDEN_MORNING_START), highlight = true),
        PhotoRow(R.string.row_golden_morning, range(PhotoEvent.GOLDEN_MORNING_START, PhotoEvent.GOLDEN_MORNING_END), highlight = true),
        PhotoRow(R.string.row_sunrise, withDir(d[PhotoEvent.SUNRISE], d.sunriseAzimuthDeg)),
        PhotoRow(R.string.row_noon, t(d.solarNoon) + " · " + fmt.degrees(d.noonAltitudeDeg)),
        PhotoRow(R.string.row_golden_evening, range(PhotoEvent.GOLDEN_EVENING_START, PhotoEvent.BLUE_EVENING_START), highlight = true),
        PhotoRow(R.string.row_sunset, withDir(d[PhotoEvent.SUNSET], d.sunsetAzimuthDeg)),
        PhotoRow(R.string.row_blue_evening, range(PhotoEvent.BLUE_EVENING_START, PhotoEvent.CIVIL_DUSK), highlight = true),
        PhotoRow(R.string.row_nautical_dusk, t(d[PhotoEvent.NAUTICAL_DUSK])),
        PhotoRow(R.string.row_astro_dusk, t(d[PhotoEvent.ASTRO_DUSK])),
        PhotoRow(R.string.row_dark_sky, info.darkSky?.let { "${t(it.start)} → ${t(it.end)}" } ?: "—", highlight = true),
    )
}

fun moonRows(info: PhotoInfo, port: Port, fmt: TideFormat): List<PhotoRow> {
    val zone = port.timeZone
    val d = info.day
    fun withDir(i: Instant?, az: Double?) = if (i == null) "—" else fmt.time(i, zone) + (az?.let { " · " + fmt.azimuth(it) } ?: "")
    return listOf(
        PhotoRow(R.string.row_moonrise, withDir(d.moonrise, d.moonriseAzimuthDeg)),
        PhotoRow(R.string.row_moonset, withDir(d.moonset, d.moonsetAzimuthDeg)),
    )
}

/**
 * Bande de 24 h colorée selon la lumière (nuit, crépuscules, heure bleue, heure dorée, jour),
 * avec un trait pour l'heure actuelle.
 */
@Composable
fun LightTimeline(port: Port, date: LocalDate, now: Instant?, modifier: Modifier = Modifier, markerColor: Color = Color.White) {
    val start = date.atStartOfDay(port.timeZone).toInstant()
    val minutes = Duration.between(start, date.plusDays(1).atStartOfDay(port.timeZone).toInstant()).toMinutes().toInt()
    // 288 calculs : hors du thread principal. Le temps du calcul (cache froid), liste vide = rien n'est dessiné
    // (ni la frise de la veille, ni une fausse nuit).
    val bands by produceState(emptyList<LightBand>(), port.id, date) {
        value = bandCache.peek(bandKey(port, date)) ?: emptyList()
        if (value.isNotEmpty()) return@produceState
        value = withContext(Dispatchers.Default) { lightBands(port, date) }
    }
    Canvas(modifier.clip(RoundedCornerShape(8.dp))) {
        if (bands.isEmpty()) return@Canvas
        drawRect(bandColor(LightBand.NIGHT))
        val w = size.width / bands.size
        bands.forEachIndexed { i, b ->
            if (b != LightBand.NIGHT) drawRect(bandColor(b), Offset(i * w, 0f), Size(w + 0.5f, size.height))
        }
        if (now != null) {
            val f = Duration.between(start, now).toMinutes().toFloat() / minutes
            if (f in 0f..1f) {
                val x = f * size.width
                drawLine(markerColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 2.dp.toPx())
            }
        }
    }
}
