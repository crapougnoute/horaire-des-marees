package com.tidalwatch.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tidalwatch.core.model.TideType
import com.tidalwatch.ui.theme.LocalReduceMotion
import com.tidalwatch.ui.theme.LocalTidalColors
import kotlin.math.cos
import kotlin.math.sin

/**
 * Horloge des marées sur le pourtour de l'écran rond.
 * - En haut (12 h) : pleine mer (PM). En bas (6 h) : basse mer (BM).
 * - L'aiguille tourne dans le sens horaire : côté droit = marée descendante (PM → BM),
 *   côté gauche = marée montante (BM → PM).
 * - La position est calculée à partir des heures réelles des marées précédente et suivante
 *   (et non d'un cycle moyen de 12 h 25) : à PM l'aiguille est exactement en haut.
 * - 12 graduations ≈ 1 heure de marée chacune.
 */
@Composable
fun TideClock(
    previousType: TideType,
    progress: Float,
    modifier: Modifier = Modifier,
    pmLabel: String = "PM",
    bmLabel: String = "BM",
) {
    val c = LocalTidalColors.current
    val reduce = LocalReduceMotion.current
    val measurer = rememberTextMeasurer()
    // Angle depuis le haut, sens horaire : 0° = PM, 180° = BM.
    val target = (if (previousType == TideType.HIGH) 0f else 180f) + 180f * progress.coerceIn(0f, 1f)
    val angle by animateFloatAsState(target, if (reduce) tween(0) else tween(800), label = "hand")
    // Styles mémorisés : pas de nouvel objet à chaque image de l'animation de l'aiguille.
    val labelStyle = remember(c.textMuted) {
        TextStyle(fontSize = 10.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp, color = c.textMuted)
    }

    Canvas(modifier.fillMaxSize()) {
        val stroke = 4.dp.toPx()
        val inset = 5.dp.toPx() + stroke / 2
        val radius = size.minDimension / 2 - inset
        val center = Offset(size.width / 2, size.height / 2)
        val arcTopLeft = Offset(center.x - radius, center.y - radius)
        val arcSize = Size(radius * 2, radius * 2)

        // Piste : moitié droite (descendante) et gauche (montante) légèrement différenciées.
        drawArc(c.grid, -90f, 180f, false, arcTopLeft, arcSize, style = Stroke(stroke))
        drawArc(c.accent.copy(alpha = if (c.isDark) 0.16f else 0.22f), 90f, 180f, false, arcTopLeft, arcSize, style = Stroke(stroke))

        // Progression depuis la dernière marée.
        val start = if (previousType == TideType.HIGH) 0f else 180f
        val sweep = angle - start
        if (sweep > 0.5f) {
            drawArc(
                Brush.sweepGradient(listOf(c.accent.copy(alpha = 0.3f), c.accentBright), center),
                start - 90f, sweep, false, arcTopLeft, arcSize,
                style = Stroke(stroke, cap = StrokeCap.Round),
            )
        }

        // Graduations : 12 « heures de marée », PM et BM plus marquées.
        for (i in 0 until 12) {
            val major = i == 0 || i == 6
            val len = (if (major) 9.dp else 4.dp).toPx()
            rotate(i * 30f, center) {
                drawLine(
                    if (major) c.text else c.textMuted.copy(alpha = 0.7f),
                    Offset(center.x, center.y - radius + stroke),
                    Offset(center.x, center.y - radius + stroke + len),
                    (if (major) 2.dp else 1.2.dp).toPx(),
                    cap = StrokeCap.Round,
                )
            }
        }
        val pm = measurer.measure(pmLabel, labelStyle)
        drawText(pm, topLeft = Offset(center.x - pm.size.width / 2, center.y - radius + stroke + 11.dp.toPx()))
        val bm = measurer.measure(bmLabel, labelStyle)
        drawText(bm, topLeft = Offset(center.x - bm.size.width / 2, center.y + radius - stroke - 11.dp.toPx() - bm.size.height))

        // Aiguille : pointe effilée vers l'intérieur + point lumineux sur l'anneau.
        val rad = Math.toRadians((angle - 90f).toDouble())
        val dir = Offset(cos(rad).toFloat(), sin(rad).toFloat())
        val normal = Offset(-dir.y, dir.x)
        val tip = center + dir * (radius - 20.dp.toPx())
        val base = center + dir * radius
        val w = 3.dp.toPx()
        val needle = Path().apply {
            moveTo(tip.x, tip.y)
            lineTo(base.x + normal.x * w, base.y + normal.y * w)
            lineTo(base.x - normal.x * w, base.y - normal.y * w)
            close()
        }
        drawPath(needle, c.alert)
        if (!reduce) drawCircle(Brush.radialGradient(listOf(c.alert.copy(alpha = 0.45f), Color.Transparent), base, 11.dp.toPx()), 11.dp.toPx(), base)
        drawCircle(c.alert, 4.5.dp.toPx(), base)
        drawCircle(c.backgroundBottom, 1.8.dp.toPx(), base)
    }
}
