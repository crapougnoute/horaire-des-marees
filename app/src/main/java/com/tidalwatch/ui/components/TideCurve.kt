package com.tidalwatch.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tidalwatch.core.format.TideFormat
import com.tidalwatch.core.model.TideEvent
import com.tidalwatch.core.model.TideHeight
import com.tidalwatch.core.model.TideType
import com.tidalwatch.ui.theme.LocalReduceMotion
import com.tidalwatch.ui.theme.LocalTidalColors
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

/**
 * Courbe de marée lissée (Catmull-Rom) sur [start, end] avec extrema annotés
 * et position actuelle. Animation de tracé à l'apparition / au changement de jour.
 */
@Composable
fun TideCurve(
    points: List<TideHeight>,
    events: List<TideEvent>,
    start: Instant,
    end: Instant,
    now: Instant?,
    zone: ZoneId,
    modifier: Modifier = Modifier,
    showLabels: Boolean = true,
    showHourTicks: Boolean = false,
    animationKey: Any? = null,
) {
    val c = LocalTidalColors.current
    val reduce = LocalReduceMotion.current
    val measurer = rememberTextMeasurer()
    val fmt = remember { TideFormat() }
    val progress = remember(animationKey) { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(animationKey, reduce) {
        if (!reduce) progress.animateTo(1f, tween(700, easing = FastOutSlowInEasing)) else progress.snapTo(1f)
    }
    // Styles mémorisés : pas de nouvel objet à chaque image du dessin.
    val labelStyle = remember(c.text) { TextStyle(color = c.text, fontSize = 11.sp, fontFeatureSettings = "tnum") }
    val mutedStyle = remember(c.textMuted) { TextStyle(color = c.textMuted, fontSize = 10.sp, fontFeatureSettings = "tnum") }

    Canvas(modifier) {
        if (points.size < 2) return@Canvas
        val totalMs = Duration.between(start, end).toMillis().toFloat()
        if (totalMs <= 0f) return@Canvas
        // Canevas trop bas (moins de ≈ 56 dp) : pas d'étiquettes, sinon la hauteur utile deviendrait négative.
        val labelsOn = showLabels && size.height > 56.dp.toPx()
        val minH = (points.minOf { it.heightM } - 0.3).toFloat()
        val maxH = (points.maxOf { it.heightM } + 0.3).toFloat()
        val padTop = if (labelsOn) 20.dp.toPx() else 4.dp.toPx()
        val padBottom = if (labelsOn) 20.dp.toPx() else 4.dp.toPx()
        val h = (size.height - padTop - padBottom).coerceAtLeast(0f)
        fun x(t: Instant) = Duration.between(start, t).toMillis() / totalMs * size.width
        fun y(m: Double) = padTop + h * (1f - ((m.toFloat() - minH) / (maxH - minH)))

        // Étiquettes des extrema sur une ligne (« 15:52 6,3 ») : PM au-dessus, BM en dessous.
        val visible = events.filter { !it.time.isBefore(start) && !it.time.isAfter(end) }
        val gap = 3.dp.toPx()
        val labels = if (!labelsOn) emptyList() else visible.map { e ->
            val t1 = measurer.measure(fmt.time(e.time, zone), labelStyle)
            val t2 = measurer.measure(fmt.heightValue(e.heightM, 1), mutedStyle)
            val w = t1.size.width + gap + t2.size.width
            val left = (x(e.time) - w / 2).coerceIn(0f, maxOf(0f, size.width - w))
            Triple(e, left, Pair(t1, t2))
        }
        val lowRanges = labels.filter { it.first.type == TideType.LOW }.map { (_, left, t) ->
            left..(left + t.first.size.width + gap + t.second.size.width)
        }

        if (showHourTicks) {
            var t = start.atZone(zone).withMinute(0).withSecond(0).withNano(0)
            while (!t.toInstant().isAfter(end)) {
                if (t.hour % 6 == 0 && !t.toInstant().isBefore(start)) {
                    val px = x(t.toInstant())
                    drawLine(c.grid, Offset(px, padTop), Offset(px, size.height - padBottom), 1.dp.toPx())
                    // Minuit tombe sur les bords (coupés par l'écran rond) ; pas d'heure sous une étiquette de BM.
                    val txt = measurer.measure("%02d h".format(t.hour), mutedStyle)
                    val tx = px - txt.size.width / 2
                    val free = lowRanges.none { r -> tx < r.endInclusive + gap && tx + txt.size.width > r.start - gap }
                    if (t.hour != 0 && free && labelsOn) drawText(txt, topLeft = Offset(tx, size.height - padBottom + 4.dp.toPx()))
                }
                t = t.plusHours(1)
            }
        }

        val pts = points.map { Offset(x(it.time), y(it.heightM)) }
        val line = Path().apply {
            moveTo(pts[0].x, pts[0].y)
            for (i in 0 until pts.size - 1) {
                val p0 = pts[maxOf(i - 1, 0)]; val p1 = pts[i]; val p2 = pts[i + 1]; val p3 = pts[minOf(i + 2, pts.size - 1)]
                cubicTo(
                    p1.x + (p2.x - p0.x) / 6f, p1.y + (p2.y - p0.y) / 6f,
                    p2.x - (p3.x - p1.x) / 6f, p2.y - (p3.y - p1.y) / 6f,
                    p2.x, p2.y,
                )
            }
        }
        val fill = Path().apply {
            addPath(line)
            lineTo(pts.last().x, size.height - padBottom)
            lineTo(pts.first().x, size.height - padBottom)
            close()
        }
        clipRect(right = size.width * progress.value) {
            drawPath(fill, Brush.verticalGradient(listOf(c.curveFill, Color.Transparent), startY = padTop, endY = size.height - padBottom))
            drawPath(line, c.accent, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round))
        }

        // Extrema : point + heure + hauteur.
        visible.forEach { e ->
            val p = Offset(x(e.time), y(e.heightM))
            drawCircle(c.backgroundBottom, 4.5.dp.toPx(), p)
            drawCircle(if (e.type == TideType.HIGH) c.accentBright else c.textMuted, 3.dp.toPx(), p)
        }
        labels.forEach { (e, left, t) ->
            val (t1, t2) = t
            val py = y(e.heightM)
            val top = if (e.type == TideType.HIGH) py - t1.size.height - 5.dp.toPx() else py + 5.dp.toPx()
            drawText(t1, topLeft = Offset(left, top))
            drawText(t2, topLeft = Offset(left + t1.size.width + gap, top + (t1.size.height - t2.size.height) / 2f))
        }

        // Position actuelle.
        if (now != null && !now.isBefore(start) && !now.isAfter(end)) {
            val nx = x(now)
            val idx = points.indexOfFirst { !it.time.isBefore(now) }
            // idx == -1 : « maintenant » est après le dernier point (idx == 0 : avant le premier point) : on se cale sur le point le plus proche.
            val ny = when {
                idx < 0 -> y(points.last().heightM)
                idx == 0 -> y(points.first().heightM)
                else -> {
                    val a = points[idx - 1]; val b = points[idx]
                    val span = Duration.between(a.time, b.time).toMillis().coerceAtLeast(1)
                    val f = Duration.between(a.time, now).toMillis().toFloat() / span
                    y(a.heightM + (b.heightM - a.heightM) * f)
                }
            }
            drawLine(c.alert.copy(alpha = 0.5f), Offset(nx, padTop), Offset(nx, size.height - padBottom), 1.dp.toPx())
            if (!reduce) drawCircle(c.accentBright.copy(alpha = 0.25f), 8.dp.toPx(), Offset(nx, ny))
            drawCircle(c.alert, 4.dp.toPx(), Offset(nx, ny))
        }
    }
}
