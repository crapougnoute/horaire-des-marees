package com.tidalwatch.core.format

import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Formats d'affichage localisés (français par défaut : virgule décimale, 24 h). */
class TideFormat(private val locale: Locale = Locale.FRANCE) {
    private val time = DateTimeFormatter.ofPattern("HH:mm", locale)
    private val dayShort = DateTimeFormatter.ofPattern("EEE d MMM", locale)
    private val dayLong = DateTimeFormatter.ofPattern("EEEE d MMMM", locale)

    /** « 4,82 m » */
    fun height(m: Double, decimals: Int = 2): String = String.format(locale, "%.${decimals}f m", m)

    /** « 4,82 » (sans unité) */
    fun heightValue(m: Double, decimals: Int = 2): String = String.format(locale, "%.${decimals}f", m)

    /** « 16:42 » dans le fuseau du port. */
    fun time(t: Instant, zone: ZoneId): String = time.format(t.atZone(zone))

    fun dayShort(t: Instant, zone: ZoneId): String = dayShort.format(t.atZone(zone)).replace(".", "")
    fun dayLong(t: Instant, zone: ZoneId): String = dayLong.format(t.atZone(zone))

    /** Compte à rebours « 01 h 24 » ; « 0 min » si dépassé ; « 24 min » sous l'heure. */
    fun countdown(d: Duration): String {
        val totalMin = d.toMinutes().coerceAtLeast(0)
        val h = totalMin / 60
        val m = totalMin % 60
        return if (h == 0L) String.format(locale, "%d min", m) else String.format(locale, "%02d h %02d", h, m)
    }

    /** Âge en jours « 12,3 » */
    fun decimal1(v: Double): String = String.format(locale, "%.1f", v)

    fun percent(fraction: Double): String = String.format(locale, "%d %%", (fraction * 100).toInt())

    /** Hauteur angulaire « 12° » / « −5° ». */
    fun degrees(v: Double): String = String.format(locale, "%d°", Math.round(v)).replace("-", "−")

    /** Direction « 128° SE » (rose des vents en français, O = ouest). */
    fun azimuth(deg: Double): String {
        val points = arrayOf("N", "NNE", "NE", "ENE", "E", "ESE", "SE", "SSE", "S", "SSO", "SO", "OSO", "O", "ONO", "NO", "NNO")
        val d = ((Math.round(deg) % 360) + 360) % 360
        return "$d° " + points[(((d + 11.25) / 22.5).toInt()) % 16]
    }
}
