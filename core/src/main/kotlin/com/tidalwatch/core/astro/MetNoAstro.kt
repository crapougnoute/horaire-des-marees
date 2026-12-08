package com.tidalwatch.core.astro

import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId

/** Lever / coucher officiels d'un jour (soleil et lune), tels que publiés par MET Norway. */
data class OnlineSky(
    val sunrise: Instant?,
    val sunset: Instant?,
    val moonrise: Instant?,
    val moonset: Instant?,
)

/**
 * Service « Sunrise 3.0 » de l'institut météorologique norvégien (api.met.no) : gratuit, sans clé,
 * mondial (données astronomiques de référence). Seule contrainte : un User-Agent identifiant l'appli.
 */
object MetNoAstro {
    private const val BASE = "https://api.met.no/weatherapi/sunrise/3.0/"

    /** URL d'un jour pour [body] = "sun" ou "moon" ; décalage horaire du fuseau du port ce jour-là. */
    fun url(body: String, lat: Double, lon: Double, date: LocalDate, zone: ZoneId): String {
        val offset = zone.rules.getOffset(date.atTime(12, 0)).id.let { if (it == "Z") "+00:00" else it }
        return BASE + body + "?lat=%.4f&lon=%.4f&date=%s&offset=%s".format(java.util.Locale.ROOT, lat, lon, date, offset.replace("+", "%2B"))
    }

    /** Heure de l'événement [key] (sunrise, sunset, moonrise, moonset) ; null s'il n'a pas lieu ce jour-là. */
    fun time(json: String, key: String): Instant? {
        val m = Regex("\"$key\"\\s*:\\s*\\{[^}]*?\"time\"\\s*:\\s*\"([^\"]+)\"").find(json) ?: return null
        return runCatching { OffsetDateTime.parse(m.groupValues[1]).toInstant() }.getOrNull()
    }
}
