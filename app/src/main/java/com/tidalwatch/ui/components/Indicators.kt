package com.tidalwatch.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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

/** Flèche de tendance qui « respire » doucement dans le sens de la marée. */
@Composable
fun TrendArrow(rising: Boolean, modifier: Modifier = Modifier, size: Dp = 14.dp) {
    val c = LocalTidalColors.current
    val reduce = LocalReduceMotion.current
    val shift = if (reduce) {
        0f
    } else {
        rememberInfiniteTransition(label = "arrow")
            .animateFloat(0f, 1f, infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "shift").value
    }
    Canvas(modifier.size(size)) {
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

/** Pastille d'état des données : turquoise = à jour, orange = hors ligne / ancien / démo. */
@Composable
fun SyncDot(status: SyncStatus, stale: Boolean, modifier: Modifier = Modifier) {
    val c = LocalTidalColors.current
    val color = when {
        status == SyncStatus.UP_TO_DATE && !stale -> c.accentBright
        status == SyncStatus.LOADING -> c.textMuted
        else -> c.alert
    }
    val desc = stringResource(
        when (status) {
            SyncStatus.UP_TO_DATE -> if (stale) R.string.status_old else R.string.status_up_to_date
            SyncStatus.OFFLINE -> R.string.status_offline
            SyncStatus.DEMO -> R.string.status_demo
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

/** Badge « DÉMO » : obligatoire dès que des données fictives sont affichées. */
@Composable
fun DemoBadge(modifier: Modifier = Modifier) {
    Text(
        stringResource(R.string.demo_badge),
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(Brand.SoftOrange)
            .padding(horizontal = 6.dp, vertical = 1.dp),
        style = TidalType.label,
        color = Brand.Night,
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
