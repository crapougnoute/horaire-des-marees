package com.tidalwatch.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.tidalwatch.core.weather.WeatherKind
import kotlin.math.cos
import kotlin.math.sin

private val Sun = Color(0xFFFFC94D)
private val CloudLight = Color(0xFFE6EEF4)
private val CloudDark = Color(0xFF9FB2C2)
private val Rain = Color(0xFF5CB8FF)
private val Bolt = Color(0xFFFFD84D)

/** Pictogramme météo dessiné (soleil, nuages, pluie, neige, orage, brouillard), net à toutes les tailles. */
@Composable
fun WeatherGlyph(kind: WeatherKind, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.minDimension
        when (kind) {
            WeatherKind.CLEAR -> sun(Offset(size.width / 2, size.height / 2), w * 0.22f)
            WeatherKind.PARTLY -> {
                sun(Offset(size.width * 0.36f, size.height * 0.36f), w * 0.16f)
                cloud(w, CloudLight, dy = 0.08f)
            }
            WeatherKind.CLOUDY -> {
                cloud(w, CloudDark, dx = -0.10f, dy = -0.10f, scale = 0.8f)
                cloud(w, CloudLight, dy = 0.06f)
            }
            WeatherKind.FOG -> for (i in 0..2) {
                val y = size.height * (0.38f + i * 0.14f)
                drawLine(CloudLight, Offset(size.width * (0.18f + i * 0.04f), y), Offset(size.width * (0.82f - i * 0.04f), y), w * 0.07f, StrokeCap.Round)
            }
            WeatherKind.DRIZZLE, WeatherKind.RAIN, WeatherKind.SHOWERS -> {
                if (kind == WeatherKind.SHOWERS) sun(Offset(size.width * 0.34f, size.height * 0.28f), w * 0.13f)
                cloud(w, CloudLight, dy = -0.10f)
                val n = if (kind == WeatherKind.DRIZZLE) 2 else 3
                for (i in 0 until n) {
                    val x = size.width * (0.36f + i * 0.14f)
                    drawLine(Rain, Offset(x, size.height * 0.68f), Offset(x - w * 0.05f, size.height * 0.84f), w * 0.06f, StrokeCap.Round)
                }
            }
            WeatherKind.SNOW -> {
                cloud(w, CloudLight, dy = -0.10f)
                for (i in 0..2) drawCircle(Color.White, w * 0.045f, Offset(size.width * (0.36f + i * 0.14f), size.height * (0.74f + (i % 2) * 0.08f)))
            }
            WeatherKind.STORM -> {
                cloud(w, CloudDark, dy = -0.10f)
                val p = Path().apply {
                    moveTo(size.width * 0.52f, size.height * 0.56f)
                    lineTo(size.width * 0.42f, size.height * 0.74f)
                    lineTo(size.width * 0.52f, size.height * 0.74f)
                    lineTo(size.width * 0.46f, size.height * 0.92f)
                    lineTo(size.width * 0.62f, size.height * 0.68f)
                    lineTo(size.width * 0.52f, size.height * 0.68f)
                    close()
                }
                drawPath(p, Bolt)
            }
        }
    }
}

private fun DrawScope.sun(c: Offset, r: Float) {
    drawCircle(Sun, r, c)
    for (i in 0 until 8) {
        val a = i * Math.PI / 4
        val d1 = r * 1.4f
        val d2 = r * 1.85f
        drawLine(
            Sun, Offset(c.x + d1 * cos(a).toFloat(), c.y + d1 * sin(a).toFloat()),
            Offset(c.x + d2 * cos(a).toFloat(), c.y + d2 * sin(a).toFloat()), r * 0.28f, StrokeCap.Round,
        )
    }
}

/** Nuage centré (décalage et échelle en fraction de la taille). */
private fun DrawScope.cloud(w: Float, color: Color, dx: Float = 0f, dy: Float = 0f, scale: Float = 1f) {
    val cx = size.width / 2 + dx * w
    val cy = size.height / 2 + dy * w
    val u = w * scale
    drawCircle(color, u * 0.17f, Offset(cx - u * 0.17f, cy + u * 0.04f))
    drawCircle(color, u * 0.22f, Offset(cx + u * 0.04f, cy - u * 0.06f))
    drawCircle(color, u * 0.15f, Offset(cx + u * 0.24f, cy + u * 0.06f))
    drawRect(color, Offset(cx - u * 0.17f, cy + u * 0.02f), Size(u * 0.41f, u * 0.19f))
}

