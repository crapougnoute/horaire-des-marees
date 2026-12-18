package com.tidalwatch.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.tidalwatch.ui.theme.LocalAmbient
import com.tidalwatch.ui.theme.LocalTidalColors
import kotlin.math.cos

/**
 * Lune dessinée : partie éclairée exacte selon l'élongation (terminateur elliptique).
 * Croissante éclairée à droite (hémisphère nord).
 */
@Composable
fun MoonGlyph(elongationDeg: Double, modifier: Modifier = Modifier, glow: Boolean = true) {
    val c = LocalTidalColors.current
    val ambient = LocalAmbient.current
    Canvas(modifier) {
        val r = size.minDimension / 2 * if (glow) 0.82f else 1f
        val center = Offset(size.width / 2, size.height / 2)
        if (glow && !ambient) {
            drawCircle(Brush.radialGradient(listOf(c.accentBright.copy(alpha = 0.18f), Color.Transparent), center, size.minDimension / 2), size.minDimension / 2, center)
        }
        val dark = if (ambient) Color.Black else Color(0xFF16324A)
        val lit = if (ambient) Color(0xFFCCCCCC) else Color(0xFFE9F1F4)
        drawCircle(dark, r, center)
        if (ambient) drawCircle(Color(0xFF777777), r, center, style = Stroke(1.dp.toPx()))

        val e = Math.toRadians(((elongationDeg % 360) + 360) % 360)
        val waxing = e < Math.PI
        // Demi-largeur du terminateur : +r (nouvelle lune) → −r (pleine lune).
        val k = (cos(e) * r).toFloat()
        val path = Path().apply {
            val rect = Rect(center.x - r, center.y - r, center.x + r, center.y + r)
            moveTo(center.x, center.y - r)
            // Limbe éclairé : demi-cercle droit si croissante, gauche sinon.
            arcTo(rect, -90f, if (waxing) 180f else -180f, false)
            // Terminateur : demi-ellipse de demi-largeur |k| refermant le chemin.
            val term = Rect(center.x - kotlin.math.abs(k), center.y - r, center.x + kotlin.math.abs(k), center.y + r)
            // Croissant (k > 0) : le terminateur passe du côté éclairé ; gibbeuse : du côté sombre.
            val crescent = k > 0
            val sweep = if (waxing == crescent) -180f else 180f
            arcTo(term, 90f, sweep, false)
            close()
        }
        drawPath(path, lit)
    }
}
