package com.tidalwatch.complication

import android.app.PendingIntent
import android.content.Intent
import android.graphics.drawable.Icon
import android.util.Log
import androidx.wear.watchface.complications.data.ComplicationData
import androidx.wear.watchface.complications.data.ComplicationText
import androidx.wear.watchface.complications.data.ComplicationType
import androidx.wear.watchface.complications.data.LongTextComplicationData
import androidx.wear.watchface.complications.data.MonochromaticImage
import androidx.wear.watchface.complications.data.NoDataComplicationData
import androidx.wear.watchface.complications.data.PlainComplicationText
import androidx.wear.watchface.complications.data.RangedValueComplicationData
import androidx.wear.watchface.complications.data.ShortTextComplicationData
import androidx.wear.watchface.complications.datasource.TimeInterval
import androidx.wear.watchface.complications.datasource.ComplicationDataTimeline
import androidx.wear.watchface.complications.datasource.ComplicationRequest
import androidx.wear.watchface.complications.datasource.SuspendingTimelineComplicationDataSourceService
import androidx.wear.watchface.complications.datasource.TimelineEntry
import com.tidalwatch.appContainer
import com.tidalwatch.core.format.TideFormat
import com.tidalwatch.core.model.Port
import com.tidalwatch.core.model.TideDataSet
import com.tidalwatch.ui.MainActivity
import kotlinx.coroutines.CancellationException
import java.time.Instant

/**
 * Base des complications : lit uniquement le cache (aucun réseau, aucun réveil) et fournit
 * une chronologie (timeline) de valeurs futures. Le cadran bascule seul d'une valeur à l'autre,
 * ce qui garde l'affichage à jour avec une mise à jour système toutes les 30 min seulement.
 */
abstract class BaseTideComplicationService : SuspendingTimelineComplicationDataSourceService() {

    protected val fmt = TideFormat()

    /** Valeur affichée à l'instant [at] ; null si les données ne couvrent pas cet instant. */
    protected abstract fun build(type: ComplicationType, port: Port, data: TideDataSet, at: Instant): ComplicationData?

    /** Instants où la valeur change (après [now]), pour la timeline. */
    protected abstract fun changePoints(now: Instant, port: Port, data: TideDataSet): List<Instant>

    /** Exemple affiché dans le sélecteur de complications du cadran. */
    protected abstract fun preview(type: ComplicationType): ComplicationData?

    override fun getPreviewData(type: ComplicationType): ComplicationData? = preview(type)

    override suspend fun onComplicationRequest(request: ComplicationRequest): ComplicationDataTimeline? {
        return try {
            val type = request.complicationType
            // Cache seul : une complication ne lance ni recalcul ni réseau.
            val cached = applicationContext.appContainer.cachedDataForSelectedPort()
                ?: return ComplicationDataTimeline(NoDataComplicationData(), emptyList())
            val (port, data) = cached
            val now = Instant.now()
            val default = build(type, port, data, now) ?: NoDataComplicationData()
            val points = (listOf(now) + changePoints(now, port, data).filter { it.isAfter(now) }).distinct().sorted()
            val entries = points.zipWithNext().take(MAX_ENTRIES).mapNotNull { (start, end) ->
                build(type, port, data, start)?.let { TimelineEntry(TimeInterval(start, end), it) }
            }
            ComplicationDataTimeline(default, entries)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Jamais d'exception vers le cadran : valeur vide sûre.
            Log.w("TideComplication", "Complication impossible", e)
            ComplicationDataTimeline(NoDataComplicationData(), emptyList())
        }
    }

    protected fun text(s: String): ComplicationText = PlainComplicationText.Builder(s).build()

    protected fun tapAction(): PendingIntent = PendingIntent.getActivity(
        this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
    )

    protected fun icon(res: Int): MonochromaticImage =
        MonochromaticImage.Builder(Icon.createWithResource(this, res)).build()

    protected fun shortText(value: String, title: String, desc: String, iconRes: Int): ShortTextComplicationData =
        ShortTextComplicationData.Builder(text(value), text(desc))
            .setTitle(text(title))
            .setMonochromaticImage(icon(iconRes))
            .setTapAction(tapAction())
            .build()

    protected fun longText(value: String, title: String, desc: String, iconRes: Int): LongTextComplicationData =
        LongTextComplicationData.Builder(text(value), text(desc))
            .setTitle(text(title))
            .setMonochromaticImage(icon(iconRes))
            .setTapAction(tapAction())
            .build()

    protected fun ranged(value: Float, min: Float, rawMax: Float, label: String, title: String, desc: String, iconRes: Int): RangedValueComplicationData {
        val max = if (rawMax - min < 0.01f) min + 0.01f else rawMax
        return RangedValueComplicationData.Builder(value.coerceIn(min, max), min, max, text(desc))
            .setText(text(label))
            .setTitle(text(title))
            .setMonochromaticImage(icon(iconRes))
            .setTapAction(tapAction())
            .build()
    }

    companion object {
        /** Timeline bornée : limite le travail du cadran et la mémoire. */
        const val MAX_ENTRIES = 24
    }
}
