package com.tidalwatch.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material3.Text
import com.tidalwatch.R
import com.tidalwatch.ui.theme.Brand
import com.tidalwatch.ui.theme.LocalReduceMotion
import com.tidalwatch.ui.theme.LocalTidalColors
import com.tidalwatch.ui.theme.TidalType
import com.tidalwatch.ui.viewmodel.SyncStatus

/** Flèche de tendance : trois « respirations » dans le sens de la marée, puis immobile. */
@Composable
fun TrendArrow(rising: Boolean, modifier: Modifier = Modifier, size: Dp = 14.dp) {
    val c = LocalTidalColors.current
    val reduce = LocalReduceMotion.current
    val anim = remember { Animatable(0f) }
    LaunchedEffect(rising, reduce) {
        if (!reduce) repeat(3) {
            anim.animateTo(1f, tween(700, easing = FastOutSlowInEasing))
            anim.animateTo(0f, tween(700, easing = FastOutSlowInEasing))
        }
    }
    Canvas(modifier.size(size)) {
        // Valeur lue pendant le dessin : l'animation ne recompose pas l'écran, elle redessine seulement la flèche.
        val shift = anim.value
        val dir = if (rising) -1f else 1f
        val dy = dir * shift * this.size.height * 0.15f
        val w = this.size.width
        val h = this.size.height
        val stroke = Stroke(2.dp.toPx(), cap = StrokeCap.Round)
        val tipY = if (rising) h * 0.15f else h * 0.85f
        val baseY = if (rising) h * 0.85f else h * 0.15f
        drawLine(c.accentBright, Offset(w / 2, baseY + dy), Offset(w / 2, tipY + dy), stroke.width, StrokeCap.Round)
        val head = Path().apply {
            moveTo(w * 0.2f, tipY - dir * h * 0.3f + dy)
            lineTo(w / 2, tipY + dy)
            lineTo(w * 0.8f, tipY - dir * h * 0.3f + dy)
        }
        drawPath(head, c.accentBright, style = stroke)
    }
}

/** Pastille d'état des données : turquoise = à jour, gris = calcul, orange = indisponible. */
@Composable
fun SyncDot(status: SyncStatus, modifier: Modifier = Modifier) {
    val c = LocalTidalColors.current
    val color = when (status) {
        SyncStatus.UP_TO_DATE -> c.accentBright
        SyncStatus.LOADING -> c.textMuted
        SyncStatus.ERROR -> c.alert
    }
    val desc = stringResource(
        when (status) {
            SyncStatus.UP_TO_DATE -> R.string.status_up_to_date
            SyncStatus.LOADING -> R.string.status_loading
            SyncStatus.ERROR -> R.string.status_error
        },
    )
    Box(
        modifier
            .size(7.dp)
            .clip(CircleShape)
            .background(color)
            .semantics { contentDescription = desc },
    )
}

/** Petit glyphe de vague (icône PM/BM dessinée). */
@Composable
fun WaveGlyph(high: Boolean, modifier: Modifier = Modifier) {
    val c = LocalTidalColors.current
    Canvas(modifier.size(22.dp)) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            val y = if (high) h * 0.35f else h * 0.7f
            moveTo(0f, y)
            cubicTo(w * 0.25f, y - h * 0.18f, w * 0.25f, y + h * 0.18f, w * 0.5f, y)
            cubicTo(w * 0.75f, y - h * 0.18f, w * 0.75f, y + h * 0.18f, w, y)
        }
        drawPath(path, if (high) c.accentBright else c.textMuted, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
        val ay = if (high) h * 0.12f else h * 0.92f
        drawLine(c.grid, Offset(w * 0.1f, ay), Offset(w * 0.9f, ay), 1.5.dp.toPx())
    }
}
