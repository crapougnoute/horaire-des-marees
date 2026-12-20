package com.tidalwatch.core.astro

import com.tidalwatch.core.rust.RustCore
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

/** Hauteur au-dessus de l'horizon et azimut (0 = nord, 90 = est), en degrés. */
data class SkyPosition(val altitudeDeg: Double, val azimuthDeg: Double)

/** Lumière naturelle selon la hauteur du soleil (repères usuels des photographes). */
enum class LightBand { DAY, GOLDEN, BLUE, NAUTICAL, ASTRONOMICAL, NIGHT }

/** Moments de lumière d'une journée, dans l'ordre chronologique. */
enum class PhotoEvent(val altitudeDeg: Double, val rising: Boolean) {
    ASTRO_DAWN(-18.0, true), // fin de la nuit noire
    NAUTICAL_DAWN(-12.0, true),
    BLUE_MORNING_START(-6.0, true), // aube civile
    GOLDEN_MORNING_START(-4.0, true), // fin de l'heure bleue
    SUNRISE(-0.833, true),
    GOLDEN_MORNING_END(6.0, true),
    GOLDEN_EVENING_START(6.0, false),
    SUNSET(-0.833, false),
    BLUE_EVENING_START(-4.0, false), // fin de l'heure dorée
    CIVIL_DUSK(-6.0, false), // fin de l'heure bleue
    NAUTICAL_DUSK(-12.0, false),
    ASTRO_DUSK(-18.0, false), // début de la nuit noire
}

data class TimeWindow(val start: Instant, val end: Instant) {
    val duration: Duration get() = Duration.between(start, end)
}

data class PhotoDay(
    val date: LocalDate,
    /** Moments présents ce jour-là (absents l'été pour la nuit noire, par exemple), triés. */
    val events: List<Pair<PhotoEvent, Instant>>,
    val solarNoon: Instant,
    val noonAltitudeDeg: Double,
    val sunriseAzimuthDeg: Double?,
    val sunsetAzimuthDeg: Double?,
    val moonrise: Instant?,
    val moonset: Instant?,
    val moonriseAzimuthDeg: Double?,
    val moonsetAzimuthDeg: Double?,
) {
    operator fun get(e: PhotoEvent): Instant? = events.firstOrNull { it.first == e }?.second
}

/**
 * Position du soleil et de la lune, heures bleue et dorée, crépuscules, lever et coucher de lune.
 * Calcul local, sans réseau (formules basse précision de Meeus) : ≈ 1–2 min sur les heures.
 */
object SkyCalculator {
    /** Hauteur géocentrique de la lune à son lever (Meeus : 0,7275 × parallaxe − 0,5667°). */
    private const val MOONRISE_ALTITUDE = 0.125
    private val STEP: Duration = Duration.ofMinutes(10)

    private fun rad(d: Double) = Math.toRadians(d)
    private fun deg(r: Double) = Math.toDegrees(r)

    fun band(sunAltitudeDeg: Double): LightBand = when {
        sunAltitudeDeg >= 6 -> LightBand.DAY
        sunAltitudeDeg >= -4 -> LightBand.GOLDEN
        sunAltitudeDeg >= -6 -> LightBand.BLUE
        sunAltitudeDeg >= -12 -> LightBand.NAUTICAL
        sunAltitudeDeg >= -18 -> LightBand.ASTRONOMICAL
        else -> LightBand.NIGHT
    }

    fun sun(t: Instant, lat: Double, lon: Double): SkyPosition =
        horizontal(t, lat, lon, MoonCalculator.sunLongitude(t), 0.0)

    /** Position vue depuis le lieu (parallaxe lunaire ≈ 0,95° retranchée de la hauteur). */
    fun moon(t: Instant, lat: Double, lon: Double): SkyPosition =
        geocentricMoon(t, lat, lon).let { it.copy(altitudeDeg = it.altitudeDeg - 0.95 * cos(rad(it.altitudeDeg))) }

    private fun geocentricMoon(t: Instant, lat: Double, lon: Double): SkyPosition =
        horizontal(t, lat, lon, MoonCalculator.moonLongitude(t), MoonCalculator.moonLatitude(t))

    private fun horizontal(t: Instant, lat: Double, lon: Double, eclLon: Double, eclLat: Double): SkyPosition {
        val d = t.toEpochMilli() / 86_400_000.0 + 2440587.5 - 2451545.0
        val eps = rad(23.439 - 0.0000004 * d)
        val l = rad(eclLon)
        val b = rad(eclLat)
        val ra = atan2(sin(l) * cos(eps) - tan(b) * sin(eps), cos(l))
        val dec = asin(sin(b) * cos(eps) + cos(b) * sin(eps) * sin(l))
        val lst = rad(280.46061837 + 360.98564736629 * d + lon)
        val h = lst - ra
        val phi = rad(lat)
        val alt = asin(sin(phi) * sin(dec) + cos(phi) * cos(dec) * cos(h))
        val az = atan2(sin(h), cos(h) * sin(phi) - tan(dec) * cos(phi)) + Math.PI
        return SkyPosition(deg(alt), (deg(az) + 360) % 360)
    }

    /** Instants de [from, to) où f franchit [threshold] ; true = en montant. */
    private fun crossings(from: Instant, to: Instant, threshold: Double, f: (Instant) -> Double): List<Pair<Instant, Boolean>> {
        val out = mutableListOf<Pair<Instant, Boolean>>()
        var a = from
        var fa = f(a) - threshold
        while (a.isBefore(to)) {
            val b = a.plus(STEP)
            val fb = f(b) - threshold
            if ((fa < 0) != (fb < 0)) {
                var lo = a
                var hi = b
                repeat(16) { // 10 min / 2^16 : bien en dessous de la seconde
                    val mid = lo.plusMillis(Duration.between(lo, hi).toMillis() / 2)
                    if ((f(mid) - threshold < 0) == (fa < 0)) lo = mid else hi = mid
                }
                if (lo.isBefore(to)) out += lo to (fa < 0)
            }
            a = b
            fa = fb
        }
        return out
    }

    fun photoDay(date: LocalDate, zone: ZoneId, lat: Double, lon: Double): PhotoDay {
        val start = date.atStartOfDay(zone).toInstant()
        val end = date.plusDays(1).atStartOfDay(zone).toInstant()
        if (RustCore.enabled) RustCore.photoDay(start.toEpochMilli(), end.toEpochMilli(), lat, lon)?.let { return photoDayOf(date, it) }
        val sunAlt = { t: Instant -> sun(t, lat, lon).altitudeDeg }
        val events = PhotoEvent.entries.mapNotNull { e ->
            crossings(start, end, e.altitudeDeg, sunAlt).firstOrNull { it.second == e.rising }?.let { e to it.first }
        }.sortedBy { it.second }

        // Midi solaire : hauteur maximale (échantillon puis recherche ternaire).
        var noon = start
        var t = start
        while (t.isBefore(end)) { if (sunAlt(t) > sunAlt(noon)) noon = t; t = t.plus(STEP) }
        var lo = noon.minus(STEP)
        var hi = noon.plus(STEP)
        repeat(30) {
            val m1 = lo.plusMillis(Duration.between(lo, hi).toMillis() / 3)
            val m2 = hi.minusMillis(Duration.between(lo, hi).toMillis() / 3)
            if (sunAlt(m1) < sunAlt(m2)) lo = m1 else hi = m2
        }
        noon = lo

        val moonAlt = { x: Instant -> geocentricMoon(x, lat, lon).altitudeDeg }
        val moonEvents = crossings(start, end, MOONRISE_ALTITUDE, moonAlt)
        val moonrise = moonEvents.firstOrNull { it.second }?.first
        val moonset = moonEvents.firstOrNull { !it.second }?.first
        val pairs = events.toMap()
        return PhotoDay(
            date = date,
            events = events,
            solarNoon = noon,
            noonAltitudeDeg = sunAlt(noon),
            sunriseAzimuthDeg = pairs[PhotoEvent.SUNRISE]?.let { sun(it, lat, lon).azimuthDeg },
            sunsetAzimuthDeg = pairs[PhotoEvent.SUNSET]?.let { sun(it, lat, lon).azimuthDeg },
            moonrise = moonrise,
            moonset = moonset,
            moonriseAzimuthDeg = moonrise?.let { moon(it, lat, lon).azimuthDeg },
            moonsetAzimuthDeg = moonset?.let { moon(it, lat, lon).azimuthDeg },
        )
    }

    /** Journée photo à partir des 20 valeurs calculées par le cœur Rust (NaN = absent). */
    private fun photoDayOf(date: LocalDate, v: DoubleArray): PhotoDay {
        fun at(i: Int) = v[i].takeUnless { it.isNaN() }?.let { Instant.ofEpochMilli(it.toLong()) }
        fun num(i: Int) = v[i].takeUnless { it.isNaN() }
        return PhotoDay(
            date = date,
            events = PhotoEvent.entries.mapIndexedNotNull { i, e -> at(i)?.let { e to it } }.sortedBy { it.second },
            solarNoon = at(12)!!,
            noonAltitudeDeg = v[13],
            sunriseAzimuthDeg = num(14),
            sunsetAzimuthDeg = num(15),
            moonrise = at(16),
            moonset = at(17),
            moonriseAzimuthDeg = num(18),
            moonsetAzimuthDeg = num(19),
        )
    }

    /**
     * Plus longue période de [from, to) où le ciel est vraiment noir pour l'astrophoto :
     * soleil sous −18° et lune sous l'horizon. null s'il n'y en a pas.
     */
    fun darkSky(from: Instant, to: Instant, lat: Double, lon: Double): TimeWindow? {
        if (RustCore.enabled) {
            RustCore.darkSky(from.toEpochMilli(), to.toEpochMilli(), lat, lon)?.let { w ->
                return if (w.size == 2) TimeWindow(Instant.ofEpochMilli(w[0]), Instant.ofEpochMilli(w[1])) else null
            }
        }
        val step = Duration.ofMinutes(5)
        var best: TimeWindow? = null
        var open: Instant? = null
        fun close(at: Instant) {
            val w = TimeWindow(open ?: return, at)
            if (best == null || w.duration > best!!.duration) best = w
            open = null
        }
        var t = from
        while (t.isBefore(to)) {
            val dark = sun(t, lat, lon).altitudeDeg < -18 && moon(t, lat, lon).altitudeDeg < -0.5
            if (dark && open == null) open = t
            if (!dark) close(t)
            t = t.plus(step)
        }
        close(to)
        return best?.takeIf { it.duration >= step }
    }
}
