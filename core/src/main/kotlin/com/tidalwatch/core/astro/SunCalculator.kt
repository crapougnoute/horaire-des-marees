package com.tidalwatch.core.astro

import com.tidalwatch.core.rust.RustCore
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

data class SunTimes(val sunrise: Instant?, val sunset: Instant?) {
    val daylight: Duration? get() = if (sunrise != null && sunset != null) Duration.between(sunrise, sunset) else null
}

/**
 * Lever / coucher du soleil (algorithme du NOAA, réfraction standard −0,833°).
 * Précision ≈ 1 min aux latitudes françaises. Calcul local, sans réseau.
 */
object SunCalculator {
    private fun rad(d: Double) = Math.toRadians(d)
    private fun deg(r: Double) = Math.toDegrees(r)

    fun times(date: LocalDate, latitude: Double, longitude: Double): SunTimes {
        // Midi UTC du jour civil demandé comme point de départ, puis deux itérations.
        val noon = date.atTime(12, 0).toInstant(ZoneOffset.UTC)
        return SunTimes(
            sunrise = event(noon, latitude, longitude, rising = true),
            sunset = event(noon, latitude, longitude, rising = false),
        )
    }

    private fun event(start: Instant, lat: Double, lon: Double, rising: Boolean): Instant? {
        if (RustCore.enabled) {
            return RustCore.sunEvent(start.toEpochMilli(), lat, lon, rising).takeIf { it != RustCore.NONE }?.let(Instant::ofEpochMilli)
        }
        // Base du jour UTC fixée une fois : la recalculer depuis t dérive d'un jour dès que minutes sort de [0, 1440).
        val dayStart = start.atOffset(ZoneOffset.UTC).toLocalDate().atStartOfDay().toInstant(ZoneOffset.UTC)
        var t = start
        repeat(3) {
            val jd = t.toEpochMilli() / 86_400_000.0 + 2440587.5
            val T = (jd - 2451545.0) / 36525.0
            val l0 = (280.46646 + T * (36000.76983 + 0.0003032 * T)) % 360
            val m = 357.52911 + T * (35999.05029 - 0.0001537 * T)
            val e = 0.016708634 - T * (0.000042037 + 0.0000001267 * T)
            val c = sin(rad(m)) * (1.914602 - T * (0.004817 + 0.000014 * T)) +
                sin(rad(2 * m)) * (0.019993 - 0.000101 * T) + sin(rad(3 * m)) * 0.000289
            val trueLon = l0 + c
            val omega = 125.04 - 1934.136 * T
            val lambda = trueLon - 0.00569 - 0.00478 * sin(rad(omega))
            val eps0 = 23.0 + (26.0 + (21.448 - T * (46.815 + T * (0.00059 - T * 0.001813))) / 60.0) / 60.0
            val eps = eps0 + 0.00256 * cos(rad(omega))
            val decl = deg(asin(sin(rad(eps)) * sin(rad(lambda))))
            val y = tan(rad(eps / 2)) * tan(rad(eps / 2))
            val eqTime = 4 * deg(
                y * sin(2 * rad(l0)) - 2 * e * sin(rad(m)) + 4 * e * y * sin(rad(m)) * cos(2 * rad(l0)) -
                    0.5 * y * y * sin(4 * rad(l0)) - 1.25 * e * e * sin(2 * rad(m)),
            ) // minutes
            val cosH = (cos(rad(90.833)) - sin(rad(lat)) * sin(rad(decl))) / (cos(rad(lat)) * cos(rad(decl)))
            if (cosH > 1 || cosH < -1) return null // jour ou nuit polaire
            val ha = deg(acos(cosH))
            val minutes = 720 - 4 * (lon + if (rising) ha else -ha) - eqTime
            t = dayStart.plusMillis((minutes * 60_000).toLong())
        }
        return t
    }

}
