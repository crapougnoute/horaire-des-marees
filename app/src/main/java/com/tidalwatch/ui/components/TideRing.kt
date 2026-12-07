package com.tidalwatch.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.tidalwatch.ui.theme.LocalReduceMotion
import com.tidalwatch.ui.theme.LocalTidalColors
import kotlin.math.cos
import kotlin.math.sin

/**
 * Anneau de marée qui épouse le bord de l'écran rond : arc de 270° ouvert en haut.
 * Le remplissage indique le niveau entre la basse mer (0) et la pleine mer (1) du cycle en cours.
 */
@Composable
fun TideRing(level: Float, modifier: Modifier = Modifier) {
    val c = LocalTidalColors.current
    val reduce = LocalReduceMotion.current
    val animated by animateFloatAsState(level.coerceIn(0f, 1f), if (reduce) tween(0) else tween(900), label = "ring")
    Canvas(modifier.fillMaxSize()) {
        val stroke = 5.dp.toPx()
        val inset = 4.dp.toPx() + stroke / 2
        val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
        val topLeft = Offset(inset, inset)
        // Ouverture en haut (225°→315°) pour laisser la place à l'heure (TimeText).
        val start = 315f
        val sweep = 270f
        drawArc(c.grid, start, sweep, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
        if (animated > 0.001f) {
            drawArc(
                Brush.sweepGradient(listOf(c.accent, c.accentBright, c.accent)),
                start, sweep * animated, false, topLeft, arcSize,
                style = Stroke(stroke, cap = StrokeCap.Round),
            )
            // Point lumineux à l'extrémité (effet « glow » discret).
            val angle = Math.toRadians((start + sweep * animated).toDouble())
            val r = arcSize.width / 2
            val center = Offset(size.width / 2 + (r * cos(angle)).toFloat(), size.height / 2 + (r * sin(angle)).toFloat())
            if (!reduce) drawCircle(c.accentBright.copy(alpha = 0.25f), stroke * 1.6f, center)
            drawCircle(c.accentBright, stroke * 0.7f, center)
        }
    }
}
