package com.tidalwatch.core.weather

import java.time.Instant
import java.util.Locale

/** Grandes familles de temps (codes WMO), pour l'icône et le libellé. */
enum class WeatherKind(val label: String) {
    CLEAR("Ensoleillé"),
    PARTLY("Éclaircies"),
    CLOUDY("Couvert"),
    FOG("Brouillard"),
    DRIZZLE("Bruine"),
    RAIN("Pluie"),
    SHOWERS("Averses"),
    SNOW("Neige"),
    STORM("Orage"),
    ;

    companion object {
        /** Code météo WMO (0–99) tel que fourni par Open-Meteo. */
        fun of(code: Int): WeatherKind = when (code) {
            0, 1 -> CLEAR
            2 -> PARTLY
            3 -> CLOUDY
            45, 48 -> FOG
            in 51..57 -> DRIZZLE
            in 61..67 -> RAIN
            in 71..77, 85, 86 -> SNOW
            in 80..82 -> SHOWERS
            in 95..99 -> STORM
            else -> CLOUDY
        }
    }
}

data class WeatherNow(
    val time: Instant,
    val temperatureC: Double,
    val feelsLikeC: Double?,
    val humidityPct: Double?,
    val code: Int,
    val windKmh: Double,
    val windDirectionDeg: Double?,
    val gustKmh: Double?,
    val precipitationMm: Double?,
) {
    val kind get() = WeatherKind.of(code)
}

data class WeatherHour(val time: Instant, val temperatureC: Double, val code: Int, val precipitationMm: Double?, val windKmh: Double?) {
    val kind get() = WeatherKind.of(code)
}

/** Une journée ; [start] = minuit, heure locale du lieu. */
data class WeatherDay(val start: Instant, val code: Int, val maxC: Double, val minC: Double, val precipitationMm: Double?, val windMaxKmh: Double?) {
    val kind get() = WeatherKind.of(code)
}

/** État de la mer (houle, température de l'eau) ; absent loin des côtes. */
data class MarineNow(val waveHeightM: Double?, val waveDirectionDeg: Double?, val wavePeriodS: Double?, val seaTemperatureC: Double?)

data class WeatherReport(
    val place: String,
    val fetchedAt: Instant,
    val current: WeatherNow,
    val hours: List<WeatherHour>,
    val days: List<WeatherDay>,
    val marine: MarineNow?,
) {
    /** Prochaines heures à partir de [now] (l'heure en cours comprise). */
    fun nextHours(now: Instant, count: Int): List<WeatherHour> =
        hours.filter { it.time.plusSeconds(3600).isAfter(now) }.take(count)
}

/** Lieu trouvé par la recherche de ville. */
data class Place(val name: String, val region: String, val latitude: Double, val longitude: Double, val timeZone: String) {
    val label get() = if (region.isBlank()) name else "$name, $region"
}

/**
 * Open-Meteo, sans clé (usage non commercial, données CC BY 4.0) : prévisions des modèles Météo-France
 * (AROME, ARPEGE : « meteofrance_seamless »), mer (houle, température de l'eau) et recherche de villes.
 */
object OpenMeteo {
    const val ATTRIBUTION = "Météo : modèles AROME et ARPEGE de Météo-France, via Open-Meteo.com (CC BY 4.0)."

    private fun coords(lat: Double, lon: Double) = "latitude=%.4f&longitude=%.4f".format(Locale.ROOT, lat, lon)

    fun forecastUrl(lat: Double, lon: Double): String = "https://api.open-meteo.com/v1/forecast?" + coords(lat, lon) +
        "&models=meteofrance_seamless" +
        "&current=temperature_2m,apparent_temperature,relative_humidity_2m,weather_code,wind_speed_10m,wind_direction_10m,wind_gusts_10m,precipitation" +
        "&hourly=temperature_2m,weather_code,precipitation,wind_speed_10m" +
        "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_sum,wind_speed_10m_max" +
        "&forecast_days=4&timezone=auto&timeformat=unixtime&wind_speed_unit=kmh"

    fun marineUrl(lat: Double, lon: Double): String = "https://marine-api.open-meteo.com/v1/marine?" + coords(lat, lon) +
        "&current=wave_height,wave_direction,wave_period,sea_surface_temperature&timezone=auto&timeformat=unixtime"

    fun searchUrl(name: String): String =
        "https://geocoding-api.open-meteo.com/v1/search?count=8&language=fr&format=json&name=" + java.net.URLEncoder.encode(name.trim(), "UTF-8")

    @Suppress("UNCHECKED_CAST")
    private fun Any?.obj() = this as? Map<String, Any?>
    private fun Any?.list() = this as? List<*>
    private fun Map<String, Any?>.num(k: String) = this[k] as? Double
    private fun instant(v: Any?) = (v as? Double)?.let { Instant.ofEpochSecond(it.toLong()) }

    /** Prévisions (sans la mer, ajoutée par [withMarine]) ; null si la réponse est inutilisable. */
    fun parseForecast(json: String, place: String, fetchedAt: Instant): WeatherReport? = runCatching {
        val root = Json.parse(json).obj() ?: return null
        val c = root["current"].obj() ?: return null
        val current = WeatherNow(
            time = instant(c["time"]) ?: return null,
            temperatureC = c.num("temperature_2m") ?: return null,
            feelsLikeC = c.num("apparent_temperature"),
            humidityPct = c.num("relative_humidity_2m"),
            code = c.num("weather_code")?.toInt() ?: 3,
            windKmh = c.num("wind_speed_10m") ?: 0.0,
            windDirectionDeg = c.num("wind_direction_10m"),
            gustKmh = c.num("wind_gusts_10m"),
            precipitationMm = c.num("precipitation"),
        )
        val h = root["hourly"].obj()
        val hours = h?.get("time").list()?.indices?.mapNotNull { i ->
            val t = instant(h!!["time"].list()!![i]) ?: return@mapNotNull null
            val temp = h["temperature_2m"].list()?.getOrNull(i) as? Double ?: return@mapNotNull null
            WeatherHour(
                t, temp, (h["weather_code"].list()?.getOrNull(i) as? Double)?.toInt() ?: 3,
                h["precipitation"].list()?.getOrNull(i) as? Double, h["wind_speed_10m"].list()?.getOrNull(i) as? Double,
            )
        }.orEmpty()
        val d = root["daily"].obj()
        val days = d?.get("time").list()?.indices?.mapNotNull { i ->
            val t = instant(d!!["time"].list()!![i]) ?: return@mapNotNull null
            val max = d["temperature_2m_max"].list()?.getOrNull(i) as? Double ?: return@mapNotNull null
            val min = d["temperature_2m_min"].list()?.getOrNull(i) as? Double ?: return@mapNotNull null
            WeatherDay(
                t, (d["weather_code"].list()?.getOrNull(i) as? Double)?.toInt() ?: 3, max, min,
                d["precipitation_sum"].list()?.getOrNull(i) as? Double, d["wind_speed_10m_max"].list()?.getOrNull(i) as? Double,
            )
        }.orEmpty()
        WeatherReport(place, fetchedAt, current, hours, days, null)
    }.getOrNull()

    fun parseMarine(json: String): MarineNow? = runCatching {
        val c = Json.parse(json).obj()?.get("current").obj() ?: return null
        MarineNow(c.num("wave_height"), c.num("wave_direction"), c.num("wave_period"), c.num("sea_surface_temperature"))
            .takeIf { it.waveHeightM != null || it.seaTemperatureC != null }
    }.getOrNull()

    fun parseSearch(json: String): List<Place> = runCatching {
        Json.parse(json).obj()?.get("results").list().orEmpty().mapNotNull { r ->
            val o = r.obj() ?: return@mapNotNull null
            Place(
                name = o["name"] as? String ?: return@mapNotNull null,
                region = listOfNotNull(o["admin1"] as? String, o["country"] as? String).distinct().joinToString(", "),
                latitude = o.num("latitude") ?: return@mapNotNull null,
                longitude = o.num("longitude") ?: return@mapNotNull null,
                timeZone = o["timezone"] as? String ?: "UTC",
            )
        }
    }.getOrDefault(emptyList())
}
