package com.tidalwatch.complication

import androidx.wear.watchface.complications.data.ComplicationData
import androidx.wear.watchface.complications.data.ComplicationType
import com.tidalwatch.R
import com.tidalwatch.core.astro.MoonCalculator
import com.tidalwatch.core.astro.PhotoEvent
import com.tidalwatch.core.model.Port
import com.tidalwatch.core.model.TideDataSet
import com.tidalwatch.ui.components.eventName
import com.tidalwatch.ui.components.photoInfo
import com.tidalwatch.ui.screens.phaseName
import java.time.Duration
import java.time.Instant

/** Phase de la lune. Ex. « 38 % » (texte court), « Dernier croissant · 38 % » (long), jauge d'illumination. */
class MoonComplicationService : BaseTideComplicationService() {
    override fun build(type: ComplicationType, port: Port, data: TideDataSet, at: Instant): ComplicationData? {
        val m = MoonCalculator.info(at)
        val pct = fmt.percent(m.illumination)
        val phase = getString(phaseName(m.phase))
        return when (type) {
            ComplicationType.SHORT_TEXT -> shortText(pct.replace(" ", ""), getString(R.string.complication_moon_title), "$phase $pct", R.drawable.ic_moon)
            ComplicationType.LONG_TEXT -> longText("$phase · $pct", getString(R.string.next_full_moon) + " " + fmt.dayShort(m.nextFullMoon, port.timeZone), phase, R.drawable.ic_moon)
            ComplicationType.RANGED_VALUE -> ranged((m.illumination * 100).toFloat(), 0f, 100f, pct.replace(" ", ""), getString(R.string.complication_moon_title), phase, R.drawable.ic_moon)
            else -> null
        }
    }

    // L'illumination évolue lentement : une valeur toutes les 3 h suffit.
    override fun changePoints(now: Instant, port: Port, data: TideDataSet): List<Instant> =
        (1L..16L).map { now.plus(Duration.ofHours(3 * it)) }

    override fun preview(type: ComplicationType): ComplicationData? = when (type) {
        ComplicationType.SHORT_TEXT -> shortText("38%", getString(R.string.complication_moon_title), "", R.drawable.ic_moon)
        ComplicationType.LONG_TEXT -> longText("Dernier croissant · 38 %", "Pleine lune jeu 24 déc", "", R.drawable.ic_moon)
        ComplicationType.RANGED_VALUE -> ranged(38f, 0f, 100f, "38%", getString(R.string.complication_moon_title), "", R.drawable.ic_moon)
        else -> null
    }
}

/** Prochain lever ou coucher du soleil. Ex. « 17:12 » avec le titre « Couch. ». */
class SunComplicationService : BaseTideComplicationService() {
    private fun next(port: Port, at: Instant): Pair<PhotoEvent, Instant>? {
        val day = at.atZone(port.timeZone).toLocalDate()
        val info = photoInfo(port, day)
        return (info.day.events + info.nextDay.events)
            .firstOrNull { (e, t) -> (e == PhotoEvent.SUNRISE || e == PhotoEvent.SUNSET) && t.isAfter(at) }
    }

    override fun build(type: ComplicationType, port: Port, data: TideDataSet, at: Instant): ComplicationData? {
        val (e, t) = next(port, at) ?: return null
        val time = fmt.time(t, port.timeZone)
        val name = getString(eventName(e))
        val title = getString(if (e == PhotoEvent.SUNRISE) R.string.complication_sunrise_short else R.string.complication_sunset_short)
        return when (type) {
            ComplicationType.SHORT_TEXT -> shortText(time, title, "$name $time", R.drawable.ic_camera)
            ComplicationType.LONG_TEXT -> longText("$name $time", port.name, "$name $time", R.drawable.ic_camera)
            else -> null
        }
    }

    override fun changePoints(now: Instant, port: Port, data: TideDataSet): List<Instant> {
        val day = now.atZone(port.timeZone).toLocalDate()
        return (0L..2L).flatMap { photoInfo(port, day.plusDays(it)).day.events }
            .filter { it.first == PhotoEvent.SUNRISE || it.first == PhotoEvent.SUNSET }
            .map { it.second.plusSeconds(1) }
    }

    override fun preview(type: ComplicationType): ComplicationData? = when (type) {
        ComplicationType.SHORT_TEXT -> shortText("17:12", getString(R.string.complication_sunset_short), "", R.drawable.ic_camera)
        ComplicationType.LONG_TEXT -> longText("Coucher du soleil 17:12", "Brest", "", R.drawable.ic_camera)
        else -> null
    }
}

/** Prochain moment photo (heure bleue, heure dorée, nuit noire…). Ex. « Heure dorée du soir 16:02 ». */
class PhotoComplicationService : BaseTideComplicationService() {
    private fun next(port: Port, at: Instant): Pair<PhotoEvent, Instant>? {
        val info = photoInfo(port, at.atZone(port.timeZone).toLocalDate())
        return (info.day.events + info.nextDay.events).firstOrNull { it.second.isAfter(at) }
    }

    override fun build(type: ComplicationType, port: Port, data: TideDataSet, at: Instant): ComplicationData? {
        val (e, t) = next(port, at) ?: return null
        val time = fmt.time(t, port.timeZone)
        val name = getString(eventName(e))
        return when (type) {
            ComplicationType.SHORT_TEXT -> shortText(time, getString(R.string.complication_photo_short), "$name $time", R.drawable.ic_camera)
            ComplicationType.LONG_TEXT -> longText("$name $time", port.name, "$name $time", R.drawable.ic_camera)
            else -> null
        }
    }

    override fun changePoints(now: Instant, port: Port, data: TideDataSet): List<Instant> {
        val day = now.atZone(port.timeZone).toLocalDate()
        return (0L..1L).flatMap { photoInfo(port, day.plusDays(it)).day.events }.map { it.second.plusSeconds(1) }
    }

    override fun preview(type: ComplicationType): ComplicationData? = when (type) {
        ComplicationType.SHORT_TEXT -> shortText("16:02", getString(R.string.complication_photo_short), "", R.drawable.ic_camera)
        ComplicationType.LONG_TEXT -> longText("Heure dorée du soir 16:02", "Brest", "", R.drawable.ic_camera)
        else -> null
    }
}
