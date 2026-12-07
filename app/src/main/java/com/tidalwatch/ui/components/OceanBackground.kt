package com.tidalwatch.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import com.tidalwatch.ui.theme.LocalReduceMotion
import com.tidalwatch.ui.theme.LocalTidalColors
import kotlin.math.PI
import kotlin.math.sin

/**
 * Fond océan : dégradé radial sombre + deux houles très lentes en bas de l'écran.
 * [waterLevel] (0..1) règle la hauteur de la houle selon le niveau de la marée.
 * Animation coupée en mode ambiant / économie d'énergie.
 */
@Composable
fun OceanBackground(
    modifier: Modifier = Modifier,
    waterLevel: Float = 0.3f,
    content: @Composable BoxScope.() -> Unit,
) {
    val c = LocalTidalColors.current
    val reduce = LocalReduceMotion.current
    val phase = if (reduce) {
        0f
    } else {
        val t = rememberInfiniteTransition(label = "swell")
        t.animateFloat(0f, 1f, infiniteRepeatable(tween(9_000, easing = LinearEasing), RepeatMode.Restart), label = "phase").value
    }
    Box(modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) {
            drawRect(
                Brush.radialGradient(
                    listOf(c.backgroundTop, c.backgroundBottom),
                    center = Offset(size.width / 2, size.height * 0.35f),
                    radius = size.maxDimension * 0.75f,
                ),
            )
            if (c.curveFill.alpha == 0f) return@Canvas // ambiant : fond noir uni
            val baseY = size.height * (1f - 0.12f - 0.18f * waterLevel.coerceIn(0f, 1f))
            listOf(0.10f to 0f, 0.07f to 0.5f).forEachIndexed { i, (alpha, offset) ->
                val path = Path().apply {
                    moveTo(0f, size.height)
                    var x = 0f
                    while (x <= size.width) {
                        val y = baseY + (6f + 3f * i) * sin(2 * PI * (x / size.width * (1.3 + 0.4 * i) + phase + offset)).toFloat()
                        lineTo(x, y + i * 7f)
                        x += 6f
                    }
                    lineTo(size.width, size.height)
                    close()
                }
                drawPath(path, Brush.verticalGradient(listOf(c.accent.copy(alpha = alpha), c.accent.copy(alpha = 0f)), startY = baseY - 10f, endY = size.height))
            }
        }
        content()
    }
}
