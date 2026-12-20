package com.tidalwatch.core.astro

import com.tidalwatch.core.rust.RustCore
import java.time.Duration
import java.time.Instant
import kotlin.math.cos
import kotlin.math.sin

enum class MoonPhase {
    NEW_MOON, WAXING_CRESCENT, FIRST_QUARTER, WAXING_GIBBOUS,
    FULL_MOON, WANING_GIBBOUS, LAST_QUARTER, WANING_CRESCENT,
}

data class MoonInfo(
    val instant: Instant,
    /** Élongation Lune–Soleil en degrés (0 = nouvelle lune, 180 = pleine lune). */
    val elongationDeg: Double,
    /** Fraction éclairée 0..1. */
    val illumination: Double,
    /** Âge lunaire en jours depuis la dernière nouvelle lune. */
    val ageDays: Double,
    val phase: MoonPhase,
    val waxing: Boolean,
    val nextNewMoon: Instant,
    val nextFirstQuarter: Instant,
    val nextFullMoon: Instant,
    val nextLastQuarter: Instant,
)

/**
 * Phases lunaires calculées localement (aucun réseau).
 * Longitudes écliptiques basse précision (Meeus, « Astronomical Algorithms », ch. 25 et 47,
 * termes principaux) : précision ≈ 0,3° sur l'élongation, soit ≈ 1 h sur l'heure des phases.
 */
object MoonCalculator {
    const val SYNODIC_MONTH_DAYS = 29.530588853

    private fun julianCenturies(t: Instant): Double {
        val jd = t.toEpochMilli() / 86_400_000.0 + 2440587.5
        return (jd - 2451545.0) / 36525.0
    }

    private fun norm(deg: Double): Double = ((deg % 360.0) + 360.0) % 360.0
    private fun s(deg: Double) = sin(Math.toRadians(deg))

    fun sunLongitude(t: Instant): Double {
        val T = julianCenturies(t)
        val l0 = 280.46646 + 36000.76983 * T + 0.0003032 * T * T
        val m = 357.52911 + 35999.05029 * T - 0.0001537 * T * T
        val c = (1.914602 - 0.004817 * T) * s(m) + (0.019993 - 0.000101 * T) * s(2 * m) + 0.000289 * s(3 * m)
        return norm(l0 + c)
    }

    fun moonLongitude(t: Instant): Double {
        val T = julianCenturies(t)
        val lp = 218.3164477 + 481267.88123421 * T
        val d = 297.8501921 + 445267.1114034 * T
        val m = 357.5291092 + 35999.0502909 * T
        val mp = 134.9633964 + 477198.8675055 * T
        val f = 93.2720950 + 483202.0175233 * T
        val lon = lp +
            6.288774 * s(mp) +
            1.274027 * s(2 * d - mp) +
            0.658314 * s(2 * d) +
            0.213618 * s(2 * mp) -
            0.185116 * s(m) -
            0.114332 * s(2 * f) +
            0.058793 * s(2 * d - 2 * mp) +
            0.057066 * s(2 * d - m - mp) +
            0.053322 * s(2 * d + mp) +
            0.045758 * s(2 * d - m) -
            0.040923 * s(m - mp) -
            0.034720 * s(d) -
            0.030383 * s(m + mp) +
            0.015327 * s(2 * d - 2 * f) +
            0.010980 * s(mp - 2 * f) +
            0.010675 * s(4 * d - mp) +
            0.010034 * s(3 * mp) +
            0.008548 * s(4 * d - 2 * mp)
        return norm(lon)
    }

    /** Latitude écliptique de la Lune (termes principaux, Meeus ch. 47), en degrés. */
    fun moonLatitude(t: Instant): Double {
        val T = julianCenturies(t)
        val d = 297.8501921 + 445267.1114034 * T
        val mp = 134.9633964 + 477198.8675055 * T
        val f = 93.2720950 + 483202.0175233 * T
        return 5.128122 * s(f) + 0.280602 * s(mp + f) + 0.277693 * s(mp - f) + 0.173237 * s(2 * d - f) +
            0.055413 * s(2 * d - mp + f) + 0.046271 * s(2 * d - mp - f) + 0.032573 * s(2 * d + f) +
            0.017198 * s(2 * mp + f) + 0.009266 * s(2 * d + mp - f) + 0.008822 * s(2 * mp - f)
    }

    fun elongation(t: Instant): Double = norm(moonLongitude(t) - sunLongitude(t))

    /** Prochain instant (après [from]) où l'élongation vaut [targetDeg]. */
    fun nextPhaseTime(from: Instant, targetDeg: Double): Instant {
        if (RustCore.enabled) return Instant.ofEpochMilli(RustCore.nextPhaseTime(from.toEpochMilli(), targetDeg))
        fun diff(t: Instant): Double = norm(elongation(t) - targetDeg + 180.0) - 180.0 // -180..180
        // L'élongation croît d'environ 12,19°/jour : estimation puis bissection.
        val current = elongation(from)
        var daysAhead = norm(targetDeg - current) / 360.0 * SYNODIC_MONTH_DAYS
        if (daysAhead < 0.05) daysAhead += SYNODIC_MONTH_DAYS
        val guess = from.plusMillis((daysAhead * 86_400_000).toLong())
        var lo = guess.minus(Duration.ofDays(2))
        var hi = guess.plus(Duration.ofDays(2))
        if (lo.isBefore(from)) lo = from.plusSeconds(1)
        repeat(40) {
            val mid = lo.plusMillis(Duration.between(lo, hi).toMillis() / 2)
            if (diff(mid) < 0) lo = mid else hi = mid
        }
        return lo
    }

    fun info(t: Instant): MoonInfo {
        val e = elongation(t)
        val illumination = (1 - cos(Math.toRadians(e))) / 2
        val phase = when {
            e < 6 || e >= 354 -> MoonPhase.NEW_MOON
            e < 84 -> MoonPhase.WAXING_CRESCENT
            e < 96 -> MoonPhase.FIRST_QUARTER
            e < 174 -> MoonPhase.WAXING_GIBBOUS
            e < 186 -> MoonPhase.FULL_MOON
            e < 264 -> MoonPhase.WANING_GIBBOUS
            e < 276 -> MoonPhase.LAST_QUARTER
            else -> MoonPhase.WANING_CRESCENT
        }
        val nextNew = nextPhaseTime(t, 0.0)
        var lastNew = nextPhaseTime(t.minus(Duration.ofDays(31)), 0.0)
        while (true) {
            val n = nextPhaseTime(lastNew, 0.0)
            if (n.isAfter(t)) break
            lastNew = n
        }
        val age = Duration.between(lastNew, t).toMillis() / 86_400_000.0
        return MoonInfo(
            instant = t,
            elongationDeg = e,
            illumination = illumination,
            ageDays = age,
            phase = phase,
            waxing = e < 180,
            nextNewMoon = nextNew,
            nextFirstQuarter = nextPhaseTime(t, 90.0),
            nextFullMoon = nextPhaseTime(t, 180.0),
            nextLastQuarter = nextPhaseTime(t, 270.0),
        )
    }
}
