package com.tidalwatch.complication

import androidx.wear.watchface.complications.data.ComplicationData
import androidx.wear.watchface.complications.data.ComplicationType
import com.tidalwatch.R
import com.tidalwatch.core.model.Port
import com.tidalwatch.core.model.TideDataSet
import com.tidalwatch.core.model.TideType
import com.tidalwatch.core.tide.TideCalculator
import com.tidalwatch.core.tide.TideTrend
import java.time.Duration
import java.time.Instant

/** Hauteur actuelle + tendance. Ex. « 4,82 m ↑ ». Formats : texte court, long, jauge circulaire. */
class HeightComplicationService : BaseTideComplicationService() {
    override fun build(type: ComplicationType, port: Port, data: TideDataSet, at: Instant): ComplicationData? {
        val s = TideCalculator.snapshot(at, data) ?: return null
        val arrow = if (s.trend == TideTrend.RISING) "↑" else "↓"
        val trendWord = getString(if (s.trend == TideTrend.RISING) R.string.rising_short else R.string.falling_short)
        val desc = getString(R.string.cd_height, fmt.height(s.heightM), trendWord)
        val icon = if (s.trend == TideTrend.RISING) R.drawable.ic_tide_up else R.drawable.ic_tide_down
        return when (type) {
            ComplicationType.SHORT_TEXT ->
                shortText(fmt.heightValue(s.heightM) + arrow, demoTitle(data, "m"), desc, icon)
            ComplicationType.LONG_TEXT -> {
                val next = s.next
                val nextLabel = getString(if (next.type == TideType.HIGH) R.string.pm_short else R.string.bm_short)
                longText(
                    "${fmt.height(s.heightM)} $arrow $trendWord",
                    demoTitle(data, "$nextLabel ${fmt.time(next.time, port.timeZone)} · ${port.name}"),
                    desc, icon,
                )
            }
            ComplicationType.RANGED_VALUE -> ranged(
                s.heightM.toFloat(),
                minOf(s.previous.heightM, s.next.heightM).toFloat(),
                maxOf(s.previous.heightM, s.next.heightM).toFloat(),
                fmt.heightValue(s.heightM, 1) + arrow,
                demoTitle(data, "m"), desc, icon,
            )
            else -> null
        }
    }

    // Toutes les 15 min sur 6 h : courbe suivie finement sans réveiller l'application.
    override fun changePoints(now: Instant, port: Port, data: TideDataSet): List<Instant> {
        val start = Instant.ofEpochSecond((now.epochSecond / 900 + 1) * 900)
        return (0 until 24).map { start.plus(Duration.ofMinutes(15L * it)) }
    }

    override fun preview(type: ComplicationType): ComplicationData? = when (type) {
        ComplicationType.SHORT_TEXT -> shortText("4,82↑", "m", "4,82 m", R.drawable.ic_tide_up)
        ComplicationType.LONG_TEXT -> longText("4,82 m ↑ montante", "PM 16:42 · Brest", "4,82 m", R.drawable.ic_tide_up)
        ComplicationType.RANGED_VALUE -> ranged(4.82f, 1.1f, 5.8f, "4,8↑", "m", "4,82 m", R.drawable.ic_tide_up)
        else -> null
    }
}

/** Base commune « prochaine pleine mer / basse mer ». Ex. « PM 16:42 ». */
abstract class NextEventComplicationService(private val tideType: TideType) : BaseTideComplicationService() {
    private val labelRes get() = if (tideType == TideType.HIGH) R.string.pm_short else R.string.bm_short
    private val longLabelRes get() = if (tideType == TideType.HIGH) R.string.high_tide else R.string.low_tide
    private val iconRes get() = if (tideType == TideType.HIGH) R.drawable.ic_tide_up else R.drawable.ic_tide_down

    override fun build(type: ComplicationType, port: Port, data: TideDataSet, at: Instant): ComplicationData? {
        val e = TideCalculator.nextOfType(at, data.events, tideType) ?: return null
        val time = fmt.time(e.time, port.timeZone)
        val desc = getString(longLabelRes) + " " + time
        return when (type) {
            ComplicationType.SHORT_TEXT -> shortText(time, demoTitle(data, getString(labelRes)), desc, iconRes)
            ComplicationType.LONG_TEXT -> longText(
                "${getString(longLabelRes)} $time · ${fmt.height(e.heightM)}",
                demoTitle(data, port.name), desc, iconRes,
            )
            else -> null
        }
    }

    override fun changePoints(now: Instant, port: Port, data: TideDataSet): List<Instant> =
        data.events.filter { it.type == tideType && it.time.isAfter(now) }.map { it.time.plusSeconds(1) }

    override fun preview(type: ComplicationType): ComplicationData? = when (type) {
        ComplicationType.SHORT_TEXT -> shortText(if (tideType == TideType.HIGH) "16:42" else "22:51", getString(labelRes), "", iconRes)
        ComplicationType.LONG_TEXT -> longText("${getString(longLabelRes)} 16:42 · 5,82 m", "Brest", "", iconRes)
        else -> null
    }
}

class NextHighComplicationService : NextEventComplicationService(TideType.HIGH)
class NextLowComplicationService : NextEventComplicationService(TideType.LOW)

/** Coefficient du jour (plus forte pleine mer de la journée). Ex. « Coef. 92 ». */
class CoefficientComplicationService : BaseTideComplicationService() {
    override fun build(type: ComplicationType, port: Port, data: TideDataSet, at: Instant): ComplicationData? {
        val day = at.atZone(port.timeZone).toLocalDate()
        val coef = TideCalculator.dayCoefficient(day, port.timeZone, data.events) ?: return null
        val desc = getString(R.string.cd_coef, coef)
        return when (type) {
            ComplicationType.SHORT_TEXT -> shortText("$coef", demoTitle(data, getString(R.string.coef_short)), desc, R.drawable.ic_moon)
            ComplicationType.LONG_TEXT -> longText(
                getString(R.string.coef_long, coef, getString(coefLabel(coef))),
                demoTitle(data, port.name), desc, R.drawable.ic_moon,
            )
            ComplicationType.RANGED_VALUE -> ranged(coef.toFloat(), 20f, 120f, "$coef", demoTitle(data, getString(R.string.coef_short)), desc, R.drawable.ic_moon)
            else -> null
        }
    }

    override fun changePoints(now: Instant, port: Port, data: TideDataSet): List<Instant> {
        val today = now.atZone(port.timeZone).toLocalDate()
        return (1L..3L).map { today.plusDays(it).atStartOfDay(port.timeZone).toInstant() }
    }

    override fun preview(type: ComplicationType): ComplicationData? = when (type) {
        ComplicationType.SHORT_TEXT -> shortText("92", getString(R.string.coef_short), "", R.drawable.ic_moon)
        ComplicationType.LONG_TEXT -> longText(getString(R.string.coef_long, 92, getString(R.string.coef_spring)), "Brest", "", R.drawable.ic_moon)
        ComplicationType.RANGED_VALUE -> ranged(92f, 20f, 120f, "92", getString(R.string.coef_short), "", R.drawable.ic_moon)
        else -> null
    }
}

/** Qualification usuelle du coefficient. */
fun coefLabel(coef: Int): Int = when {
    coef >= 100 -> R.string.coef_very_high
    coef >= 70 -> R.string.coef_spring
    coef >= 45 -> R.string.coef_medium
    else -> R.string.coef_neap
}
