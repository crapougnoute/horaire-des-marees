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
import android.widget.RemoteViews
import com.tidalwatch.R
import com.tidalwatch.TidalWatchApp
import com.tidalwatch.appContainer
import com.tidalwatch.core.format.TideFormat
import com.tidalwatch.core.model.Port
import com.tidalwatch.core.model.TideDataSet
import com.tidalwatch.core.model.TideType
import com.tidalwatch.core.tide.TideCalculator
import com.tidalwatch.core.tide.TideTrend
import com.tidalwatch.ui.MainActivity
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.Instant

/**
 * Widgets d'écran d'accueil du téléphone. Économes : aucun réveil du téléphone.
 * Rafraîchis par une alarme « non réveillante » (toutes les ~15 min, seulement quand l'écran est allumé),
 * au démarrage, et dès que les données ou le port changent.
 */
abstract class BaseTideWidget : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == TideWidgets.ACTION_REFRESH) refresh(context) else super.onReceive(context, intent)
    }

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = refresh(context)

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) = refresh(context)

    override fun onDisabled(context: Context) {
        if (!TideWidgets.anyWidget(context)) TideWidgets.cancelRefresh(context)
    }

    private fun refresh(context: Context) {
        val pending = goAsync()
        (context.applicationContext as TidalWatchApp).appScope.launch {
            try { TideWidgets.render(context) } finally { pending.finish() }
        }
    }
}

/** Petit widget : hauteur actuelle, tendance, prochaines PM / BM. */
class TideNowWidget : BaseTideWidget()

/** Grand widget : courbe sur 24 h avec l'heure actuelle. */
class TideCurveWidget : BaseTideWidget()

object TideWidgets {
    const val ACTION_REFRESH = "com.tidalwatch.widget.REFRESH"
    private val fmt = TideFormat()

    /** Appelé quand les marées ou le port changent. */
    fun updateAll(context: Context) {
        if (!anyWidget(context)) return
        (context.applicationContext as TidalWatchApp).appScope.launch { render(context) }
    }

    private fun ids(context: Context, cls: Class<*>): IntArray {
        // Null sur les montres sans gestionnaire de widgets.
        val mgr: AppWidgetManager = AppWidgetManager.getInstance(context) ?: return IntArray(0)
        return mgr.getAppWidgetIds(ComponentName(context, cls))
    }

    fun anyWidget(context: Context) =
        ids(context, TideNowWidget::class.java).isNotEmpty() || ids(context, TideCurveWidget::class.java).isNotEmpty()

    suspend fun render(context: Context) {
        val nowIds = ids(context, TideNowWidget::class.java)
        val curveIds = ids(context, TideCurveWidget::class.java)
        if (nowIds.isEmpty() && curveIds.isEmpty()) return
        val mgr = AppWidgetManager.getInstance(context)
        val container = context.appContainer
        val cached = container.dataForSelectedPort()
        val showCoef = container.settings.current().showCoefficients
        val now = Instant.now()
        nowIds.forEach { mgr.updateAppWidget(it, nowViews(context, cached, now)) }
        curveIds.forEach { mgr.updateAppWidget(it, curveViews(context, cached, now, showCoef, mgr.getAppWidgetOptions(it))) }
        scheduleRefresh(context)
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

    // --- Rendu ---

    private fun openApp(context: Context) = PendingIntent.getActivity(
        context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
    )

    private fun label(context: Context, type: TideType) =
        context.getString(if (type == TideType.HIGH) R.string.pm_short else R.string.bm_short)

    fun nowViews(context: Context, cached: Pair<Port, TideDataSet>?, now: Instant): RemoteViews {
        val v = RemoteViews(context.packageName, R.layout.widget_now)
        v.setOnClickPendingIntent(R.id.widget_root, openApp(context))
        val (port, data) = cached ?: return v.noData(context)
        val s = TideCalculator.snapshot(now, data) ?: return v.noData(context)
        val rising = s.trend == TideTrend.RISING
        val zone = port.timeZone
        v.setTextViewText(R.id.port, port.name)
        v.setTextViewText(R.id.height, fmt.height(s.heightM) + if (rising) " ↑" else " ↓")
        v.setTextViewText(R.id.trend, context.getString(if (rising) R.string.tide_rising else R.string.tide_falling))
        v.setTextViewText(R.id.next, "${label(context, s.next.type)} ${fmt.time(s.next.time, zone)} · ${fmt.height(s.next.heightM)}")
        val other = if (s.next.type == TideType.HIGH) s.nextLow else s.nextHigh
        v.setTextViewText(R.id.other, other?.let { "${label(context, it.type)} ${fmt.time(it.time, zone)} · ${fmt.height(it.heightM)}" } ?: "")
        return v
    }

    fun curveViews(context: Context, cached: Pair<Port, TideDataSet>?, now: Instant, showCoef: Boolean, options: Bundle?): RemoteViews {
        val v = RemoteViews(context.packageName, R.layout.widget_curve)
        v.setOnClickPendingIntent(R.id.widget_root, openApp(context))
        val (port, data) = cached ?: return v.noData(context)
        val s = TideCalculator.snapshot(now, data) ?: return v.noData(context)
        val zone = port.timeZone
        val rising = s.trend == TideTrend.RISING
        v.setTextViewText(R.id.port, port.name)
        v.setTextViewText(R.id.height, fmt.height(s.heightM) + if (rising) " ↑" else " ↓")
        v.setTextViewText(R.id.trend, context.getString(if (rising) R.string.rising_short else R.string.falling_short))
        v.setTextViewText(R.id.next_high, s.nextHigh?.let { "${label(context, TideType.HIGH)} ${fmt.time(it.time, zone)}" } ?: "")
        v.setTextViewText(R.id.next_low, s.nextLow?.let { "${label(context, TideType.LOW)} ${fmt.time(it.time, zone)}" } ?: "")
        val coef = if (showCoef) TideCalculator.dayCoefficient(now.atZone(zone).toLocalDate(), zone, data.events) else null
        v.setTextViewText(R.id.coef, coef?.let { context.getString(R.string.coef_value, it) } ?: "")

        // Taille réelle du widget (portrait : largeur min, hauteur max) ; marges et lignes de texte déduites.
        val d = context.resources.displayMetrics.density
        val wDp = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)?.takeIf { it > 0 } ?: 300
        val hDp = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)?.takeIf { it > 0 } ?: 150
        val w = ((wDp - 28) * d).toInt().coerceIn(100, 1400)
        val h = ((hDp - 80) * d).toInt().coerceIn((40 * d).toInt(), (400 * d).toInt())
        v.setImageViewBitmap(R.id.curve, curveBitmap(data, now, zone, w, h, d))
        return v
    }

    /** Efface les textes d'aperçu ; les identifiants absents de la mise en page sont ignorés par RemoteViews. */
    private fun RemoteViews.noData(context: Context): RemoteViews {
        setTextViewText(R.id.port, context.getString(R.string.app_name))
        setTextViewText(R.id.height, "—")
        setTextViewText(R.id.trend, context.getString(R.string.widget_no_data))
        listOf(R.id.next, R.id.other, R.id.next_high, R.id.next_low, R.id.coef).forEach { setTextViewText(it, "") }
        setViewVisibility(R.id.curve, android.view.View.INVISIBLE)
        return this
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
