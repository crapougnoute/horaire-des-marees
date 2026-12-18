package com.tidalwatch.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.os.Bundle
import android.util.Log
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import androidx.compose.ui.graphics.toArgb
import com.tidalwatch.R
import com.tidalwatch.TidalWatchApp
import com.tidalwatch.appContainer
import com.tidalwatch.complication.coefLabel
import com.tidalwatch.core.astro.MoonCalculator
import com.tidalwatch.core.astro.PhotoEvent
import com.tidalwatch.core.astro.SkyCalculator
import com.tidalwatch.core.format.TideFormat
import com.tidalwatch.core.model.Port
import com.tidalwatch.core.model.TideDataSet
import com.tidalwatch.core.model.TideType
import com.tidalwatch.core.tide.TideCalculator
import com.tidalwatch.core.tide.TideTrend
import com.tidalwatch.ui.MainActivity
import com.tidalwatch.ui.components.bandColor
import com.tidalwatch.ui.components.bandName
import com.tidalwatch.ui.components.eventName
import com.tidalwatch.ui.components.lightBands
import com.tidalwatch.ui.components.photoInfo
import com.tidalwatch.ui.phone.PhonePage
import com.tidalwatch.ui.screens.phaseName
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.Instant
import java.time.LocalDate

/** Tout ce qu'affichent les widgets, calculé une seule fois par rafraîchissement (paresseusement). */
class WidgetData(val port: Port, val data: TideDataSet, val now: Instant, val showCoef: Boolean) {
    val zone get() = port.timeZone
    val today: LocalDate = now.atZone(port.timeZone).toLocalDate()
    val snapshot by lazy { TideCalculator.snapshot(now, data) }
    val photo by lazy { photoInfo(port, today) }
    val moon by lazy { MoonCalculator.info(now) }
}

/** Ligne « libellé — valeur » d'un widget. */
data class WidgetRow(val label: String, val value: String, val highlight: Boolean = false)

/**
 * Widgets d'écran d'accueil du téléphone. Économes : aucun réveil du téléphone.
 * Rafraîchis par une alarme « non réveillante » (toutes les ~15 min, seulement quand l'écran est allumé),
 * au démarrage, après une mise à jour de l'application, un changement d'heure ou de fuseau,
 * et dès que les données ou le port changent.
 */
abstract class BaseTideWidget : AppWidgetProvider() {
    /** Mise en page (sert aussi d'aperçu dans le sélecteur de widgets). */
    abstract val layout: Int

    /** Rubrique ouverte d'un appui sur le widget. */
    open val page: PhonePage = PhonePage.HOME

    /** Remplit le widget ; false = rien à afficher (données absentes). */
    abstract fun fill(v: RemoteViews, ctx: Context, d: WidgetData, options: Bundle?): Boolean

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            TideWidgets.ACTION_REFRESH, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_MY_PACKAGE_REPLACED, Intent.ACTION_LOCALE_CHANGED -> refresh(context)
            else -> super.onReceive(context, intent)
        }
    }

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = refresh(context)

    // Seul le widget redimensionné est redessiné.
    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) = refresh(context, id)

    override fun onDisabled(context: Context) {
        if (!TideWidgets.anyWidget(context)) TideWidgets.cancelRefresh(context)
    }

    private fun refresh(context: Context, onlyId: Int? = null) {
        val pending = goAsync()
        (context.applicationContext as TidalWatchApp).appScope.launch {
            try { TideWidgets.render(context, onlyId) } finally { pending.finish() }
        }
    }
}

object TideWidgets {
    const val ACTION_REFRESH = "com.tidalwatch.widget.REFRESH"
    const val EXTRA_PAGE = "com.tidalwatch.PAGE"
    internal val fmt = TideFormat()

    /** Côté maximal (px) des bitmaps envoyés dans les RemoteViews. */
    internal const val MAX_BITMAP_PX = 600f

    /** Tous les widgets proposés (instances servant uniquement au rendu). */
    val all: List<BaseTideWidget> by lazy {
        listOf(
            TideNowWidget(), TideCurveWidget(), TideClockWidget(), NextTidesWidget(), CoefficientsWidget(),
            PhotoLightWidget(), NightSkyWidget(), MoonWidget(), SunWidget(), CountdownWidget(), WeekTidesWidget(),
        )
    }

    /** Appelé quand les marées ou le port changent. */
    fun updateAll(context: Context) {
        if (!anyWidget(context)) return
        (context.applicationContext as TidalWatchApp).appScope.launch { render(context) }
    }

    private fun ids(context: Context, cls: Class<*>): IntArray {
        // Null sur les montres sans gestionnaire de widgets.
        val mgr: AppWidgetManager = AppWidgetManager.getInstance(context) ?: return IntArray(0)
        return runCatching { mgr.getAppWidgetIds(ComponentName(context, cls)) }.getOrDefault(IntArray(0))
    }

    fun anyWidget(context: Context) = all.any { ids(context, it.javaClass).isNotEmpty() }

    suspend fun render(context: Context, onlyId: Int? = null) {
        try {
            val placed = all.map { it to ids(context, it.javaClass) }.filter { it.second.isNotEmpty() }
            if (placed.isEmpty()) return
            val mgr = AppWidgetManager.getInstance(context) ?: return
            val container = context.appContainer
            val d = container.dataForSelectedPort()?.let { (port, data) ->
                WidgetData(port, data, Instant.now(), container.settings.current().showCoefficients)
            }
            placed.forEach { (w, ids) ->
                ids.forEach { id ->
                    if (onlyId != null && id != onlyId) return@forEach
                    // Un widget en erreur ne doit jamais empêcher les autres de s'afficher.
                    try {
                        mgr.updateAppWidget(id, views(context, w, d, mgr.getAppWidgetOptions(id)))
                    } catch (e: Exception) {
                        Log.w("TideWidgets", "Widget $id non mis à jour", e)
                    }
                }
            }
            // Un rendu ciblé (changement de taille d'un seul widget) ne touche pas à l'alarme de rafraîchissement.
            if (onlyId == null) scheduleRefresh(context)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Jamais d'exception hors du receiver (processus tué sinon).
            Log.w("TideWidgets", "Rendu des widgets impossible", e)
        }
    }

    /** Vues d'un widget ; en l'absence de données, invitation à ouvrir l'application. */
    fun views(context: Context, w: BaseTideWidget, d: WidgetData?, options: Bundle?): RemoteViews {
        val v = RemoteViews(context.packageName, w.layout)
        v.setOnClickPendingIntent(R.id.widget_root, openApp(context, w.page))
        val ok = d != null && try {
            w.fill(v, context, d, options)
        } catch (e: Exception) {
            Log.w("TideWidgets", "Remplissage de ${w.javaClass.simpleName} impossible", e)
            false
        }
        if (!ok) v.noData(context)
        return v
    }

    // --- Rafraîchissement ---

    private fun refreshIntent(context: Context) = PendingIntent.getBroadcast(
        context, 0,
        Intent(context, TideNowWidget::class.java).setAction(ACTION_REFRESH),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    /** RTC (et non RTC_WAKEUP) : l'alarme attend que l'écran se rallume, elle ne réveille jamais le téléphone. */
    private fun scheduleRefresh(context: Context) {
        context.getSystemService(AlarmManager::class.java).setInexactRepeating(
            AlarmManager.RTC, System.currentTimeMillis() + AlarmManager.INTERVAL_FIFTEEN_MINUTES,
            AlarmManager.INTERVAL_FIFTEEN_MINUTES, refreshIntent(context),
        )
    }

    fun cancelRefresh(context: Context) = context.getSystemService(AlarmManager::class.java).cancel(refreshIntent(context))

    // --- Outils de rendu partagés ---

    private fun openApp(context: Context, page: PhonePage) = PendingIntent.getActivity(
        context, page.ordinal,
        Intent(context, MainActivity::class.java)
            .putExtra(EXTRA_PAGE, page.name)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    fun label(context: Context, type: TideType) =
        context.getString(if (type == TideType.HIGH) R.string.pm_short else R.string.bm_short)

    /** Taille réelle du widget en dp (portrait : largeur min, hauteur max). */
    fun sizeDp(options: Bundle?, defW: Int, defH: Int): Pair<Int, Int> =
        (options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)?.takeIf { it > 0 } ?: defW) to
            (options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)?.takeIf { it > 0 } ?: defH)

    /** Widget étroit (≈ 2 colonnes) : textes un peu plus petits pour ne rien tronquer. */
    fun isCompact(options: Bundle?) = sizeDp(options, 250, 180).first < 230

    /** Ajuste la taille du titre principal et du sous-titre à la largeur du widget. */
    fun RemoteViews.fitHero(options: Bundle?) {
        if (!isCompact(options)) return
        setTextViewTextSize(R.id.big, TypedValue.COMPLEX_UNIT_SP, 17f)
        setTextViewTextSize(R.id.sub, TypedValue.COMPLEX_UNIT_SP, 12f)
    }

    /**
     * Remplace les lignes d'aperçu par [rows], autant qu'il en tient entièrement dans la hauteur du widget
     * moins [reservedDp] (en-tête et titre). Jamais de ligne coupée à moitié.
     */
    fun RemoteViews.rows(context: Context, rows: List<WidgetRow>, options: Bundle?, reservedDp: Int) {
        removeAllViews(R.id.rows)
        val compact = isCompact(options)
        val hDp = sizeDp(options, 250, 180).second
        val max = ((hDp - reservedDp) / (if (compact) 20 else 22)).coerceAtLeast(1)
        rows.take(max).forEach { r ->
            val row = RemoteViews(context.packageName, R.layout.widget_row)
            row.setTextViewText(R.id.label, r.label)
            row.setTextViewText(R.id.value, r.value)
            if (compact) {
                row.setTextViewTextSize(R.id.label, TypedValue.COMPLEX_UNIT_SP, 12f)
                row.setTextViewTextSize(R.id.value, TypedValue.COMPLEX_UNIT_SP, 12f)
            }
            if (r.highlight) row.setTextColor(R.id.value, context.getColor(R.color.cyan))
            addView(R.id.rows, row)
        }
    }

    fun dayLabel(context: Context, d: WidgetData, t: Instant): String = when (t.atZone(d.zone).toLocalDate()) {
        d.today -> context.getString(R.string.today)
        d.today.plusDays(1) -> context.getString(R.string.tomorrow)
        else -> fmt.dayShort(t, d.zone)
    }

    /** Efface les textes d'aperçu ; les identifiants absents de la mise en page sont ignorés par RemoteViews. */
    private fun RemoteViews.noData(context: Context) {
        setTextViewText(R.id.port, context.getString(R.string.app_name))
        setTextViewText(R.id.height, "—")
        setTextViewText(R.id.big, "—")
        setTextViewText(R.id.trend, context.getString(R.string.widget_no_data))
        setTextViewText(R.id.sub, context.getString(R.string.widget_no_data))
        listOf(R.id.next, R.id.other, R.id.next_high, R.id.next_low, R.id.coef).forEach { setTextViewText(it, "") }
        listOf(R.id.curve, R.id.timeline, R.id.hero_img, R.id.clock).forEach { setViewVisibility(it, View.INVISIBLE) }
        removeAllViews(R.id.rows)
    }

    /** Courbe de now − 4 h à now + 20 h : remplissage dégradé, extrema annotés, repère orange « maintenant ». */
    fun curveBitmap(data: TideDataSet, now: Instant, zone: java.time.ZoneId, w: Int, h: Int, density: Float): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val start = now.minus(Duration.ofHours(4))
        val end = now.plus(Duration.ofHours(20))
        val pts = generateSequence(start) { it.plus(Duration.ofMinutes(15)) }.takeWhile { !it.isAfter(end) }
            .mapNotNull { t -> TideCalculator.heightAt(t, data.heights, data.events)?.let { t to it } }.toList()
        if (pts.size < 2) return bmp
        val cv = Canvas(bmp)
        val text = 11f * density
        val padTop = text + 6 * density
        val padBottom = text + 6 * density
        val minH = pts.minOf { it.second }
        val maxH = pts.maxOf { it.second }.coerceAtLeast(minH + 0.1)
        val totalMs = Duration.between(start, end).toMillis().toFloat()
        fun x(t: Instant) = Duration.between(start, t).toMillis() / totalMs * w
        fun y(m: Double) = padTop + (h - padTop - padBottom) * (1f - ((m - minH) / (maxH - minH)).toFloat())

        val line = Path()
        pts.forEachIndexed { i, (t, m) -> if (i == 0) line.moveTo(x(t), y(m)) else line.lineTo(x(t), y(m)) }
        val fill = Path(line).apply { lineTo(w.toFloat(), h.toFloat()); lineTo(0f, h.toFloat()); close() }
        cv.drawPath(fill, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, padTop, 0f, h.toFloat(), 0x5519C7D5, 0x0519C7D5, Shader.TileMode.CLAMP)
        })
        // Halo sous le trait : la courbe « flotte » légèrement au-dessus du fond.
        cv.drawPath(line, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 6f * density; color = 0x2243E4E8
            strokeJoin = Paint.Join.ROUND; strokeCap = Paint.Cap.ROUND
        })
        cv.drawPath(line, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 2.5f * density; color = 0xFF43E4E8.toInt()
            strokeJoin = Paint.Join.ROUND; strokeCap = Paint.Cap.ROUND
        })

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = text; color = 0xFFF4F8FA.toInt(); textAlign = Paint.Align.CENTER }
        val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF43E4E8.toInt() }
        data.events.filter { it.time.isAfter(start) && it.time.isBefore(end) }.forEach { e ->
            val ex = x(e.time); val ey = y(e.heightM)
            cv.drawCircle(ex, ey, 3 * density, dot)
            val label = fmt.time(e.time, zone)
            val half = labelPaint.measureText(label) / 2
            val lx = ex.coerceIn(half, w - half)
            if (e.type == TideType.HIGH) cv.drawText(label, lx, ey - 6 * density, labelPaint)
            else cv.drawText(label, lx, ey + 6 * density + text, labelPaint)
        }

        val nx = x(now)
        val orange = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFB45C.toInt(); strokeWidth = 1.5f * density }
        cv.drawLine(nx, padTop / 2, nx, h.toFloat(), orange)
        TideCalculator.heightAt(now, data.heights, data.events)?.let { cv.drawCircle(nx, y(it), 4.5f * density, orange) }
        return bmp
    }
}

// ---------------------------------------------------------------------------------------------
// Les widgets
// ---------------------------------------------------------------------------------------------

/** Petit widget : hauteur actuelle, tendance, prochaines PM / BM. */
class TideNowWidget : BaseTideWidget() {
    override val layout = R.layout.widget_now
    override val page = PhonePage.TIDES
    override fun fill(v: RemoteViews, ctx: Context, d: WidgetData, options: Bundle?): Boolean {
        val s = d.snapshot ?: return false
        val fmt = TideWidgets.fmt
        val rising = s.trend == TideTrend.RISING
        v.setTextViewText(R.id.port, d.port.name)
        v.setTextViewText(R.id.height, fmt.height(s.heightM) + if (rising) " ↑" else " ↓")
        v.setTextViewText(R.id.trend, ctx.getString(if (rising) R.string.tide_rising else R.string.tide_falling))
        v.setTextViewText(R.id.next, "${TideWidgets.label(ctx, s.next.type)} ${fmt.time(s.next.time, d.zone)} · ${fmt.height(s.next.heightM)}")
        val other = if (s.next.type == TideType.HIGH) s.nextLow else s.nextHigh
        v.setTextViewText(R.id.other, other?.let { "${TideWidgets.label(ctx, it.type)} ${fmt.time(it.time, d.zone)} · ${fmt.height(it.heightM)}" } ?: "")
        return true
    }
}

/** Grand widget : courbe sur 24 h avec l'heure actuelle. */
class TideCurveWidget : BaseTideWidget() {
    override val layout = R.layout.widget_curve
    override val page = PhonePage.TIDES
    override fun fill(v: RemoteViews, ctx: Context, d: WidgetData, options: Bundle?): Boolean {
        val s = d.snapshot ?: return false
        val fmt = TideWidgets.fmt
        val rising = s.trend == TideTrend.RISING
        v.setTextViewText(R.id.port, d.port.name)
        v.setTextViewText(R.id.height, fmt.height(s.heightM) + if (rising) " ↑" else " ↓")
        v.setTextViewText(R.id.trend, ctx.getString(if (rising) R.string.rising_short else R.string.falling_short))
        v.setTextViewText(R.id.next_high, s.nextHigh?.let { "${TideWidgets.label(ctx, TideType.HIGH)} ${fmt.time(it.time, d.zone)}" } ?: "")
        v.setTextViewText(R.id.next_low, s.nextLow?.let { "${TideWidgets.label(ctx, TideType.LOW)} ${fmt.time(it.time, d.zone)}" } ?: "")
        val coef = if (d.showCoef) TideCalculator.dayCoefficient(d.today, d.zone, d.data.events) else null
        v.setTextViewText(R.id.coef, coef?.let { ctx.getString(R.string.coef_value, it) } ?: "")
        val density = ctx.resources.displayMetrics.density
        val (wDp, hDp) = TideWidgets.sizeDp(options, 300, 150)
        val w = ((wDp - 28) * density).toInt().coerceIn(100, 1400)
        val h = ((hDp - 80) * density).toInt().coerceIn((40 * density).toInt(), (400 * density).toInt())
        // Plafond ~600 px de côté (proportions et épaisseur des traits conservées) : évite TransactionTooLargeException.
        val k = minOf(1f, TideWidgets.MAX_BITMAP_PX / maxOf(w, h).toFloat())
        v.setImageViewBitmap(R.id.curve, TideWidgets.curveBitmap(d.data, d.now, d.zone, (w * k).toInt().coerceAtLeast(1), (h * k).toInt().coerceAtLeast(1), density * k))
        return true
    }
}

/** Horloge des marées (PM en haut, BM en bas), hauteur au centre. */
class TideClockWidget : BaseTideWidget() {
    override val layout = R.layout.widget_clock
    override val page = PhonePage.TIDES
    override fun fill(v: RemoteViews, ctx: Context, d: WidgetData, options: Bundle?): Boolean {
        val s = d.snapshot ?: return false
        val fmt = TideWidgets.fmt
        val rising = s.trend == TideTrend.RISING
        val density = ctx.resources.displayMetrics.density
        val (wDp, hDp) = TideWidgets.sizeDp(options, 160, 160)
        val side = ((minOf(wDp, hDp) - 12) * density).toInt().coerceIn((80 * density).toInt(), (420 * density).toInt())
        val k = minOf(1f, TideWidgets.MAX_BITMAP_PX / side.toFloat()) // plafond ~600 px (TransactionTooLargeException)
        v.setImageViewBitmap(
            R.id.clock,
            WidgetArt.tideClock(s.previous.type, s.cycleProgress.toFloat(), (side * k).toInt().coerceAtLeast(1), density * k, ctx.getString(R.string.pm_short), ctx.getString(R.string.bm_short)),
        )
        v.setTextViewText(R.id.trend, ctx.getString(if (rising) R.string.rising_short else R.string.falling_short))
        v.setTextViewText(R.id.height, fmt.height(s.heightM, 1))
        v.setTextViewText(R.id.next, "${TideWidgets.label(ctx, s.next.type)} ${fmt.time(s.next.time, d.zone)}")
        return true
    }
}

/** Les prochaines pleines et basses mers, avec hauteur et coefficient. */
class NextTidesWidget : BaseTideWidget() {
    override val layout = R.layout.widget_tides
    override val page = PhonePage.TIDES
    override fun fill(v: RemoteViews, ctx: Context, d: WidgetData, options: Bundle?): Boolean = with(TideWidgets) {
        val s = d.snapshot ?: return false
        v.setTextViewText(R.id.port, d.port.name)
        v.fitHero(options)
        v.setTextViewText(R.id.big, "${label(ctx, s.next.type)} ${fmt.time(s.next.time, d.zone)}")
        v.setTextViewText(R.id.sub, ctx.getString(R.string.in_duration, fmt.countdown(s.timeToNext())) + " · " + fmt.height(s.next.heightM))
        val events = d.data.events.filter { it.time.isAfter(s.next.time) }.take(6)
        v.rows(ctx, events.map { e ->
            val coef = if (d.showCoef) e.coefficient?.let { " · $it" } ?: "" else ""
            WidgetRow("${dayLabel(ctx, d, e.time)} · ${label(ctx, e.type)} ${fmt.time(e.time, d.zone)}", fmt.height(e.heightM) + coef, e.type == TideType.HIGH)
        }, options, 96)
        true
    }
}

/** Coefficient du jour et des jours suivants (côtes françaises). */
class CoefficientsWidget : BaseTideWidget() {
    override val layout = R.layout.widget_coef
    override val page = PhonePage.TIDES
    override fun fill(v: RemoteViews, ctx: Context, d: WidgetData, options: Bundle?): Boolean = with(TideWidgets) {
        v.setTextViewText(R.id.port, d.port.name)
        val today = TideCalculator.dayCoefficient(d.today, d.zone, d.data.events)
        if (today == null) {
            v.setTextViewText(R.id.big, "—")
            v.setTextViewText(R.id.sub, ctx.getString(R.string.coef_not_applicable))
            v.removeAllViews(R.id.rows)
            return true
        }
        v.setTextViewText(R.id.big, "$today")
        v.setTextViewText(R.id.sub, ctx.getString(coefLabel(today)))
        val days = (1L..6L).mapNotNull { i ->
            val day = d.today.plusDays(i)
            TideCalculator.dayCoefficient(day, d.zone, d.data.events)?.let { c ->
                WidgetRow(dayLabel(ctx, d, day.atStartOfDay(d.zone).toInstant().plusSeconds(43_200)), if (isCompact(options)) "$c" else "$c · ${ctx.getString(coefLabel(c))}", c >= 95)
            }
        }
        v.rows(ctx, days, options, 100)
        true
    }
}

/** Lumière actuelle, prochain moment photo, heures bleue et dorée du jour. */
class PhotoLightWidget : BaseTideWidget() {
    override val layout = R.layout.widget_photo
    override val page = PhonePage.PHOTO
    override fun fill(v: RemoteViews, ctx: Context, d: WidgetData, options: Bundle?): Boolean = with(TideWidgets) {
        val p = d.port
        val density = ctx.resources.displayMetrics.density
        val band = SkyCalculator.band(SkyCalculator.sun(d.now, p.latitude, p.longitude).altitudeDeg)
        v.setTextViewText(R.id.port, p.name)
        v.setImageViewBitmap(R.id.hero_img, WidgetArt.dot(bandColor(band).toArgb(), (16 * density).toInt()))
        v.fitHero(options)
        v.setTextViewText(R.id.big, ctx.getString(bandName(band)))
        val next = (d.photo.day.events + d.photo.nextDay.events).firstOrNull { it.second.isAfter(d.now) }
        v.setTextViewText(R.id.sub, next?.let { ctx.getString(R.string.photo_next, ctx.getString(eventName(it.first)), fmt.time(it.second, d.zone)) } ?: "")
        val (wDp, _) = sizeDp(options, 250, 180)
        val start = d.today.atStartOfDay(d.zone).toInstant()
        val dayMs = Duration.between(start, d.today.plusDays(1).atStartOfDay(d.zone).toInstant()).toMillis().toFloat()
        val frac = Duration.between(start, d.now).toMillis() / dayMs
        v.setImageViewBitmap(R.id.timeline, WidgetArt.lightTimeline(lightBands(p, d.today), frac, ((wDp - 28) * density).toInt().coerceIn(60, 1400), (14 * density).toInt(), density))
        val day = d.photo.day
        fun t(e: PhotoEvent) = day[e]?.let { fmt.time(it, d.zone) } ?: "—"
        v.rows(ctx, listOf(
            WidgetRow(ctx.getString(R.string.row_blue_morning), "${t(PhotoEvent.BLUE_MORNING_START)} → ${t(PhotoEvent.GOLDEN_MORNING_START)}"),
            WidgetRow(ctx.getString(R.string.row_golden_morning), "${t(PhotoEvent.GOLDEN_MORNING_START)} → ${t(PhotoEvent.GOLDEN_MORNING_END)}"),
            WidgetRow(ctx.getString(R.string.row_golden_evening), "${t(PhotoEvent.GOLDEN_EVENING_START)} → ${t(PhotoEvent.BLUE_EVENING_START)}", true),
            WidgetRow(ctx.getString(R.string.row_blue_evening), "${t(PhotoEvent.BLUE_EVENING_START)} → ${t(PhotoEvent.CIVIL_DUSK)}", true),
        ), options, 118)
        true
    }
}

/** Nuit noire : fenêtre de ciel noir sans lune, crépuscule astronomique, lune. */
class NightSkyWidget : BaseTideWidget() {
    override val layout = R.layout.widget_night
    override val page = PhonePage.PHOTO
    override fun fill(v: RemoteViews, ctx: Context, d: WidgetData, options: Bundle?): Boolean = with(TideWidgets) {
        val density = ctx.resources.displayMetrics.density
        val info = d.photo
        fun t(i: Instant?) = i?.let { fmt.time(it, d.zone) } ?: "—"
        v.setTextViewText(R.id.port, d.port.name)
        v.setImageViewBitmap(R.id.hero_img, WidgetArt.moon(d.moon.elongationDeg, (40 * density).toInt()))
        val dark = info.darkSky
        v.fitHero(options)
        v.setTextViewText(R.id.big, dark?.let { "${t(it.start)} → ${t(it.end)}" } ?: ctx.getString(R.string.no_dark_night))
        v.setTextViewText(R.id.sub, ctx.getString(R.string.dark_sky_sub, ctx.getString(phaseName(d.moon.phase)), fmt.percent(d.moon.illumination)))
        v.rows(ctx, listOf(
            WidgetRow(ctx.getString(R.string.row_astro_dusk), t(info.day[PhotoEvent.ASTRO_DUSK])),
            WidgetRow(ctx.getString(R.string.row_astro_dawn), t(info.nextDay[PhotoEvent.ASTRO_DAWN])),
            WidgetRow(ctx.getString(R.string.row_moonrise), t(info.day.moonrise)),
            WidgetRow(ctx.getString(R.string.row_moonset), t(info.day.moonset)),
        ), options, 100)
        true
    }
}

/** Lune : phase dessinée, illumination, lever / coucher, prochaines phases. */
class MoonWidget : BaseTideWidget() {
    override val layout = R.layout.widget_moon
    override val page = PhonePage.MOON
    override fun fill(v: RemoteViews, ctx: Context, d: WidgetData, options: Bundle?): Boolean = with(TideWidgets) {
        val density = ctx.resources.displayMetrics.density
        val m = d.moon
        fun t(i: Instant?) = i?.let { fmt.time(it, d.zone) } ?: "—"
        v.setTextViewText(R.id.port, d.port.name)
        v.setImageViewBitmap(R.id.hero_img, WidgetArt.moon(m.elongationDeg, (56 * density).toInt()))
        v.fitHero(options)
        v.setTextViewText(R.id.big, ctx.getString(phaseName(m.phase)))
        v.setTextViewText(R.id.sub, ctx.getString(R.string.moon_illumination, fmt.percent(m.illumination)))
        v.rows(ctx, listOf(
            WidgetRow(ctx.getString(R.string.row_moonrise), t(d.photo.day.moonrise)),
            WidgetRow(ctx.getString(R.string.row_moonset), t(d.photo.day.moonset)),
            WidgetRow(ctx.getString(R.string.next_full_moon), fmt.dayShort(m.nextFullMoon, d.zone), true),
            WidgetRow(ctx.getString(R.string.next_new_moon), fmt.dayShort(m.nextNewMoon, d.zone)),
            WidgetRow(ctx.getString(R.string.moon_age), ctx.getString(R.string.days_value, fmt.decimal1(m.ageDays))),
        ), options, 110)
        true
    }
}

/** Soleil : lever, coucher, durée du jour, midi solaire, heure dorée du soir. */
class SunWidget : BaseTideWidget() {
    override val layout = R.layout.widget_sun
    override val page = PhonePage.PHOTO
    override fun fill(v: RemoteViews, ctx: Context, d: WidgetData, options: Bundle?): Boolean = with(TideWidgets) {
        val density = ctx.resources.displayMetrics.density
        val day = d.photo.day
        fun t(i: Instant?) = i?.let { fmt.time(it, d.zone) } ?: "—"
        val rise = day[PhotoEvent.SUNRISE]
        val set = day[PhotoEvent.SUNSET]
        v.setTextViewText(R.id.port, d.port.name)
        v.setImageViewBitmap(R.id.hero_img, WidgetArt.dot(0xFFFFB45C.toInt(), (16 * density).toInt()))
        v.fitHero(options)
        v.setTextViewText(R.id.big, "${t(rise)} → ${t(set)}")
        v.setTextViewText(R.id.sub, if (rise != null && set != null) {
            val len = Duration.between(rise, set)
            ctx.getString(R.string.daylight) + " " + ctx.getString(R.string.hours_minutes, len.toHours().toInt(), (len.toMinutes() % 60).toInt())
        } else "")
        v.rows(ctx, listOf(
            WidgetRow(ctx.getString(R.string.row_sunrise), t(rise) + (day.sunriseAzimuthDeg?.let { " · " + fmt.azimuth(it) } ?: "")),
            WidgetRow(ctx.getString(R.string.row_noon), t(day.solarNoon) + " · " + fmt.degrees(day.noonAltitudeDeg)),
            WidgetRow(ctx.getString(R.string.row_sunset), t(set) + (day.sunsetAzimuthDeg?.let { " · " + fmt.azimuth(it) } ?: "")),
            WidgetRow(ctx.getString(R.string.row_golden_evening), "${t(day[PhotoEvent.GOLDEN_EVENING_START])} → ${t(day[PhotoEvent.BLUE_EVENING_START])}", true),
        ), options, 96)
        true
    }
}

/** Compte à rebours jusqu'à la prochaine marée (petit widget), avec le coefficient du jour. */
class CountdownWidget : BaseTideWidget() {
    override val layout = R.layout.widget_now
    override val page = PhonePage.TIDES
    override fun fill(v: RemoteViews, ctx: Context, d: WidgetData, options: Bundle?): Boolean = with(TideWidgets) {
        val s = d.snapshot ?: return false
        v.setTextViewText(R.id.port, d.port.name)
        v.setTextViewText(R.id.height, fmt.countdown(s.timeToNext()))
        v.setTextViewText(R.id.trend, ctx.getString(R.string.widget_before, label(ctx, s.next.type), fmt.time(s.next.time, d.zone)))
        v.setTextViewText(R.id.next, fmt.height(s.heightM) + if (s.trend == TideTrend.RISING) " ↑" else " ↓")
        val coef = if (d.showCoef) TideCalculator.dayCoefficient(d.today, d.zone, d.data.events) else null
        v.setTextViewText(R.id.other, coef?.let { ctx.getString(R.string.coef_value, it) } ?: "")
        true
    }
}

/** Les pleines mers des 7 prochains jours (heures et coefficients) : pour prévoir sa semaine. */
class WeekTidesWidget : BaseTideWidget() {
    override val layout = R.layout.widget_tides
    override val page = PhonePage.TIDES
    override fun fill(v: RemoteViews, ctx: Context, d: WidgetData, options: Bundle?): Boolean = with(TideWidgets) {
        v.setTextViewText(R.id.port, d.port.name)
        v.fitHero(options)
        v.setTextViewText(R.id.big, ctx.getString(R.string.widget_week_name))
        v.setTextViewText(R.id.sub, ctx.getString(R.string.widget_week_sub, label(ctx, TideType.HIGH)))
        val rows = (0L..6L).mapNotNull { i ->
            val day = d.today.plusDays(i)
            val highs = TideCalculator.eventsOn(day, d.zone, d.data.events).filter { it.type == TideType.HIGH }
            if (highs.isEmpty()) return@mapNotNull null
            val coef = if (d.showCoef) TideCalculator.dayCoefficient(day, d.zone, d.data.events) else null
            WidgetRow(
                dayLabel(ctx, d, day.atStartOfDay(d.zone).toInstant().plusSeconds(43_200)),
                highs.joinToString(" · ") { fmt.time(it.time, d.zone) } + (coef?.let { "  ($it)" } ?: ""),
                coef != null && coef >= 95,
            )
        }
        if (rows.isEmpty()) return false
        v.rows(ctx, rows, options, 96)
        true
    }
}
