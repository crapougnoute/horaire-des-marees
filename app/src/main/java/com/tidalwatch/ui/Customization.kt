package com.tidalwatch.ui

import com.tidalwatch.R
import com.tidalwatch.core.astro.SkyCalculator
import com.tidalwatch.core.format.TideFormat
import com.tidalwatch.core.model.TideType
import com.tidalwatch.core.tide.TideCalculator
import com.tidalwatch.core.weather.WeatherReport
import com.tidalwatch.ui.navigation.Routes
import com.tidalwatch.ui.viewmodel.TideUiState
import java.util.Locale
import kotlin.math.roundToInt

/** Ordre choisi par l'utilisateur (ids inconnus ignorés), ou [defaults] s'il n'a jamais personnalisé. */
fun <E : Enum<E>> chosen(saved: List<String>?, all: List<E>, defaults: List<E>): List<E> =
    saved?.mapNotNull { id -> all.firstOrNull { it.name == id } }?.distinct() ?: defaults

/** Infos du cadran d'accueil : [center] = grandes lignes au centre, sinon pastille du bas. */
enum class DialInfo(val label: String, val center: Boolean) {
    TREND("Marée montante / descendante", true),
    HEIGHT("Hauteur d'eau", true),
    NEXT_TIDE("Prochaine marée", true),
    COUNTDOWN("Compte à rebours", true),
    WEATHER_LINE("Météo (température et ciel)", true),
    COEF("Coefficient", false),
    MOON("Lune", false),
    OTHER_TIDE("Marée suivante", false),
    SUN("Lever / coucher du soleil", false),
    WEATHER("Température", false),
    WIND("Vent", false),
    SEA("Mer (eau, houle)", false),
    LIGHT("Lumière (heure dorée…)", false),
    ;

    companion object {
        val CENTER = entries.filter { it.center }
        val TILES = entries.filter { !it.center }
        val DEFAULT_CENTER = listOf(TREND, HEIGHT, NEXT_TIDE, COUNTDOWN)
        val DEFAULT_TILES = listOf(COEF, MOON, OTHER_TIDE)
        /** Au plus 4 pastilles sur le téléphone, 3 sur la montre (place disponible). */
        const val MAX_TILES = 4
    }
}

/** Pastille du cadran prête à afficher ; null = rien à montrer (ex. pas de coefficient ici, météo pas encore reçue). */
data class DialTile(val info: DialInfo, val label: String, val value: String, val alert: Boolean = false)

fun dialTile(info: DialInfo, s: TideUiState, weather: WeatherReport?, fmt: TideFormat): DialTile? {
    val zone = s.port.timeZone
    val snap = s.snapshot
    return when (info) {
        DialInfo.COEF -> {
            if (!s.settings.showCoefficients) return null
            val coef = s.load.data?.let { TideCalculator.dayCoefficient(s.today, zone, it.events) } ?: return null
            DialTile(info, "Coef", "$coef", alert = coef >= 95)
        }
        DialInfo.MOON -> DialTile(info, "Lune", fmt.percent(s.moon.illumination))
        DialInfo.OTHER_TIDE -> {
            val next = snap?.next ?: return null
            val other = (if (next.type == TideType.HIGH) snap.nextLow else snap.nextHigh) ?: return null
            DialTile(info, if (other.type == TideType.HIGH) "PM" else "BM", fmt.time(other.time, zone))
        }
        DialInfo.SUN -> {
            val rise = s.sun.sunrise
            val set = s.sun.sunset
            when {
                rise != null && s.now.isBefore(rise) -> DialTile(info, "Lever", fmt.time(rise, zone))
                set != null && s.now.isBefore(set) -> DialTile(info, "Coucher", fmt.time(set, zone))
                rise != null -> DialTile(info, "Lever", fmt.time(rise.plusSeconds(86_400), zone))
                else -> null
            }
        }
        DialInfo.WEATHER -> weather?.let { DialTile(info, it.current.kind.label, temp(it.current.temperatureC)) }
        DialInfo.WIND -> weather?.let { w ->
            DialTile(info, "Vent", "${w.current.windKmh.roundToInt()} km/h" + (w.current.windDirectionDeg?.let { " " + fmt.azimuth(it).substringAfter(' ') } ?: ""), alert = w.current.windKmh >= 50)
        }
        DialInfo.SEA -> weather?.marine?.let { m ->
            val parts = listOfNotNull(m.seaTemperatureC?.let(::temp), m.waveHeightM?.let { String.format(Locale.FRANCE, "%.1f m", it) })
            if (parts.isEmpty()) null else DialTile(info, "Mer", parts.joinToString(" · "))
        }
        DialInfo.LIGHT -> {
            val alt = SkyCalculator.sun(s.now, s.port.latitude, s.port.longitude).altitudeDeg
            DialTile(info, "Lumière", bandShort(SkyCalculator.band(alt)))
        }
        else -> null
    }
}

fun temp(c: Double): String = "${c.roundToInt()}°".replace("-", "−")

private fun bandShort(b: com.tidalwatch.core.astro.LightBand) = when (b) {
    com.tidalwatch.core.astro.LightBand.DAY -> "Jour"
    com.tidalwatch.core.astro.LightBand.GOLDEN -> "Dorée"
    com.tidalwatch.core.astro.LightBand.BLUE -> "Bleue"
    com.tidalwatch.core.astro.LightBand.NAUTICAL -> "Nautique"
    com.tidalwatch.core.astro.LightBand.ASTRONOMICAL -> "Astro"
    com.tidalwatch.core.astro.LightBand.NIGHT -> "Nuit"
}

/** Entrées du menu d'accueil de la montre ; les Réglages restent toujours en dernier (jamais retirés). */
enum class WatchMenuItem(val label: String, val icon: Int, val route: String?) {
    CURVE("Courbe du jour", R.drawable.ic_wave, null),
    WEATHER("Météo", R.drawable.ic_weather, Routes.WEATHER),
    CHART("Courbe des marées", R.drawable.ic_chart, Routes.CHART),
    UPCOMING("Prochaines marées", R.drawable.ic_list, Routes.UPCOMING),
    MOON("Lune et soleil", R.drawable.ic_moon, Routes.MOON),
    PHOTO("Photo et lumière", R.drawable.ic_camera, Routes.PHOTO),
    PORTS("Ports", R.drawable.ic_pin, Routes.PORTS),
    ORGANIZE("Personnaliser", R.drawable.ic_tune, Routes.ORGANIZE),
    ;

    companion object {
        val DEFAULT = entries.toList()
    }
}
