package com.tidalwatch.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import com.tidalwatch.ui.theme.Brand
import com.tidalwatch.ui.theme.LocalTidalColors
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
data class PhotoRow(val label: Int, val value: String, val highlight: Boolean = false, val band: LightBand? = null)

/** Les horaires utiles au photographe, dans l'ordre de la journée. */
fun photoRows(info: PhotoInfo, port: Port, fmt: TideFormat): List<PhotoRow> {
    val zone = port.timeZone
    val d = info.day
    fun t(i: Instant?) = i?.let { fmt.time(it, zone) } ?: "—"
    fun range(a: PhotoEvent, b: PhotoEvent) = "${t(d[a])} → ${t(d[b])}"
    fun withDir(i: Instant?, az: Double?) = if (i == null) "—" else t(i) + (az?.let { " · " + fmt.azimuth(it) } ?: "")
    return listOf(
        PhotoRow(R.string.row_astro_dawn, t(d[PhotoEvent.ASTRO_DAWN]), band = LightBand.ASTRONOMICAL),
        PhotoRow(R.string.row_nautical_dawn, t(d[PhotoEvent.NAUTICAL_DAWN]), band = LightBand.NAUTICAL),
        PhotoRow(R.string.row_blue_morning, range(PhotoEvent.BLUE_MORNING_START, PhotoEvent.GOLDEN_MORNING_START), highlight = true, band = LightBand.BLUE),
        PhotoRow(R.string.row_golden_morning, range(PhotoEvent.GOLDEN_MORNING_START, PhotoEvent.GOLDEN_MORNING_END), highlight = true, band = LightBand.GOLDEN),
        PhotoRow(R.string.row_sunrise, withDir(d[PhotoEvent.SUNRISE], d.sunriseAzimuthDeg), band = LightBand.DAY),
        PhotoRow(R.string.row_noon, t(d.solarNoon) + " · " + fmt.degrees(d.noonAltitudeDeg), band = LightBand.DAY),
        PhotoRow(R.string.row_golden_evening, range(PhotoEvent.GOLDEN_EVENING_START, PhotoEvent.BLUE_EVENING_START), highlight = true, band = LightBand.GOLDEN),
        PhotoRow(R.string.row_sunset, withDir(d[PhotoEvent.SUNSET], d.sunsetAzimuthDeg), band = LightBand.GOLDEN),
        PhotoRow(R.string.row_blue_evening, range(PhotoEvent.BLUE_EVENING_START, PhotoEvent.CIVIL_DUSK), highlight = true, band = LightBand.BLUE),
        PhotoRow(R.string.row_nautical_dusk, t(d[PhotoEvent.NAUTICAL_DUSK]), band = LightBand.NAUTICAL),
        PhotoRow(R.string.row_astro_dusk, t(d[PhotoEvent.ASTRO_DUSK]), band = LightBand.NIGHT),
        PhotoRow(R.string.row_dark_sky, info.darkSky?.let { "${t(it.start)} → ${t(it.end)}" } ?: "—", highlight = true, band = LightBand.NIGHT),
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
 * Frise de la lumière sur 24 h : couleur de chaque moment (nuit, crépuscules, heure bleue, heure dorée, jour),
 * graduations horaires, repère « maintenant » bien visible avec son heure, et légende des couleurs.
 * [compact] (montre) : graduations toutes les 6 h et légende resserrée.
 */
@Composable
fun LightTimeline(
    port: Port,
    date: LocalDate,
    now: Instant?,
    modifier: Modifier = Modifier,
    markerColor: Color = Color.White,
    barHeight: Dp = 22.dp,
    compact: Boolean = false,
    legend: Boolean = true,
) {
    val c = LocalTidalColors.current
    val fmt = remember { TideFormat() }
    val start = date.atStartOfDay(port.timeZone).toInstant()
    val minutes = Duration.between(start, date.plusDays(1).atStartOfDay(port.timeZone).toInstant()).toMinutes().toInt()
    // 288 calculs : hors du thread principal. Le temps du calcul (cache froid), liste vide = rien n'est dessiné
    // (ni la frise de la veille, ni une fausse nuit).
    val bands by produceState(emptyList<LightBand>(), port.id, date) {
        value = bandCache.peek(bandKey(port, date)) ?: emptyList()
        if (value.isNotEmpty()) return@produceState
        value = withContext(Dispatchers.Default) { lightBands(port, date) }
    }
    val f = now?.let { Duration.between(start, it).toMinutes().toFloat() / minutes }?.takeIf { it in 0f..1f }
    val current = f?.let { bands.getOrNull((it * bands.size).toInt().coerceAtMost(bands.size - 1)) }
    val labelSize = if (compact) 9.sp else 11.sp
    Column(modifier) {
        // Repère « maintenant » : pastille avec l'heure, au-dessus de la frise.
        if (f != null && now != null) {
            Box(Modifier.fillMaxWidth().padding(bottom = 2.dp)) {
                Text(
                    fmt.time(now, port.timeZone),
                    color = if (current == LightBand.DAY || current == LightBand.GOLDEN) Brand.Night else Color.White,
                    fontSize = labelSize, fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(BiasAlignment(f * 2 - 1, 0f))
                        .background(current?.let(::bandColor) ?: c.accent, RoundedCornerShape(50))
                        .border(1.dp, markerColor.copy(alpha = 0.8f), RoundedCornerShape(50))
                        .padding(horizontal = 5.dp, vertical = 1.dp),
                )
            }
        }
        Canvas(Modifier.fillMaxWidth().height(barHeight).clip(RoundedCornerShape(6.dp))) {
            if (bands.isEmpty()) return@Canvas
            drawRect(bandColor(LightBand.NIGHT))
            val w = size.width / bands.size
            bands.forEachIndexed { i, b ->
                if (b != LightBand.NIGHT) drawRect(bandColor(b), Offset(i * w, 0f), Size(w + 0.5f, size.height))
            }
            // Graduations : petits traits en bas, toutes les 3 h (6 h en compact).
            val step = if (compact) 6 else 3
            for (h in step until 24 step step) {
                val x = size.width * h / 24f
                drawLine(Color.Black.copy(alpha = 0.35f), Offset(x, size.height * 0.6f), Offset(x, size.height), 1.dp.toPx())
            }
            if (f != null) {
                val x = f * size.width
                // Trait épais cerné de sombre : lisible sur le jour clair comme sur la nuit.
                drawLine(Color.Black.copy(alpha = 0.55f), Offset(x, 0f), Offset(x, size.height), 5.dp.toPx())
                drawLine(markerColor, Offset(x, 0f), Offset(x, size.height), 2.5.dp.toPx())
            }
        }
        Box(Modifier.fillMaxWidth().padding(top = 2.dp)) {
            val hours = if (compact) listOf(0, 6, 12, 18, 24) else listOf(0, 3, 6, 9, 12, 15, 18, 21, 24)
            hours.forEach { h ->
                Text("$h h", color = c.textMuted, fontSize = labelSize, modifier = Modifier.align(BiasAlignment(h / 12f - 1f, 0f)))
            }
        }
        if (legend) {
            Spacer(Modifier.height(if (compact) 4.dp else 8.dp))
            val items = listOf(LightBand.DAY, LightBand.GOLDEN, LightBand.BLUE, LightBand.NAUTICAL, LightBand.ASTRONOMICAL, LightBand.NIGHT)
            items.chunked(if (compact) 2 else 3).forEach { row ->
                Spacer(Modifier.height(2.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    row.forEach { b ->
                        val on = b == current
                        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                            Box(Modifier.size(if (compact) 8.dp else 10.dp).background(bandColor(b), CircleShape).border(1.dp, c.textMuted.copy(alpha = 0.5f), CircleShape))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                stringResource(
                                    when (b) {
                                        LightBand.NAUTICAL -> R.string.band_nautical_short
                                        LightBand.ASTRONOMICAL -> R.string.band_astronomical_short
                                        else -> bandName(b)
                                    },
                                ),
                                fontSize = labelSize, maxLines = 1, softWrap = false, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                color = if (on) c.text else c.textMuted, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
                            )
                        }
                    }
                }
            }
        }
    }
}
