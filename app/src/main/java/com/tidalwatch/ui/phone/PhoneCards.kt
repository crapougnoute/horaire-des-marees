package com.tidalwatch.ui.phone

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tidalwatch.R
import com.tidalwatch.complication.coefLabel
import com.tidalwatch.core.astro.PhotoEvent
import com.tidalwatch.core.astro.SkyCalculator
import com.tidalwatch.core.format.TideFormat
import com.tidalwatch.core.tide.TideCalculator
import com.tidalwatch.ui.components.MoonGlyph
import com.tidalwatch.ui.components.rememberPhotoInfo
import com.tidalwatch.ui.screens.phaseName
import com.tidalwatch.ui.theme.LocalReduceMotion
import com.tidalwatch.ui.theme.LocalTidalColors
import com.tidalwatch.ui.viewmodel.TideUiState
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.Instant
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// ---------------------------------------------------------------------------------------------
// Effets : apparition des cartes, textes animés. Tous désactivés en mode économie d'énergie.
// ---------------------------------------------------------------------------------------------

/**
 * Apparition douce (fondu + léger glissement vers le haut), décalée selon [index].
 * Jouée une seule fois par carte : l'état survit au défilement de la liste.
 */
@Composable
fun Modifier.enterAnimation(index: Int): Modifier {
    if (LocalReduceMotion.current) return this
    var shown by rememberSaveable { mutableStateOf(false) }
    val progress = remember { Animatable(if (shown) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!shown) {
            delay(45L * index.coerceAtMost(6))
            progress.animateTo(1f, tween(420, easing = FastOutSlowInEasing))
            shown = true
        }
    }
    return graphicsLayer {
        alpha = progress.value
        translationY = (1f - progress.value) * 28.dp.toPx()
        val s = 0.97f + 0.03f * progress.value
        scaleX = s
        scaleY = s
    }
}

/** Valeur qui part de 0 et rejoint [target] (graphiques qui « poussent » à l'affichage), puis suit ses changements. */
@Composable
fun animateFromZero(target: Float, durationMs: Int): Float {
    val reduce = LocalReduceMotion.current
    val anim = remember { Animatable(if (reduce) target else 0f) }
    LaunchedEffect(target, reduce) {
        if (reduce) anim.snapTo(target) else anim.animateTo(target, tween(durationMs, easing = FastOutSlowInEasing))
    }
    return anim.value
}

/** Texte qui glisse et se fond quand sa valeur change (hauteur d'eau, compte à rebours…). */
@Composable
fun RollingText(text: String, color: Color, fontSize: TextUnit, fontWeight: FontWeight? = null, modifier: Modifier = Modifier) {
    if (LocalReduceMotion.current) {
        Text(text, color = color, fontSize = fontSize, fontWeight = fontWeight, modifier = modifier)
        return
    }
    AnimatedContent(
        targetState = text,
        transitionSpec = {
            (slideInVertically(tween(320)) { it / 2 } + fadeIn(tween(320))) togetherWith
                (slideOutVertically(tween(260)) { -it / 2 } + fadeOut(tween(200)))
        },
        modifier = modifier,
        label = "rolling",
    ) { Text(it, color = color, fontSize = fontSize, fontWeight = fontWeight) }
}

/** Libellé de jour qui glisse à gauche ou à droite selon le sens de navigation. */
@Composable
fun SlidingDayLabel(offset: Int, label: String, modifier: Modifier = Modifier) {
    val c = LocalTidalColors.current
    if (LocalReduceMotion.current) {
        Text(label, color = c.text, fontSize = 16.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center, modifier = modifier)
        return
    }
    AnimatedContent(
        targetState = offset to label,
        transitionSpec = {
            val dir = if (targetState.first > initialState.first) 1 else -1
            ContentTransform(
                slideInHorizontally(tween(280)) { dir * it / 3 } + fadeIn(tween(280)),
                slideOutHorizontally(tween(220)) { -dir * it / 3 } + fadeOut(tween(180)),
            )
        },
        modifier = modifier,
        label = "day",
    ) { (_, text) ->
        Text(text, color = c.text, fontSize = 16.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
}

// ---------------------------------------------------------------------------------------------
// Blocs supplémentaires de l'accueil
// ---------------------------------------------------------------------------------------------

/** Coefficient du jour et histogramme des 7 prochains jours. */
@Composable
internal fun CoefficientsCard(state: TideUiState) {
    val c = LocalTidalColors.current
    val fmt = remember { TideFormat() }
    val data = state.load.data ?: return
    val zone = state.port.timeZone
    val days = remember(data, state.today) {
        (0L..6L).map { i -> state.today.plusDays(i).let { it to TideCalculator.dayCoefficient(it, zone, data.events) } }
    }
    PhoneCard {
        SectionTitle(stringResource(R.string.block_coefficients))
        val today = days.first().second
        if (today == null) {
            Text(stringResource(R.string.coef_not_applicable), color = c.textMuted, fontSize = 15.sp)
            return@PhoneCard
        }
        Row(verticalAlignment = Alignment.Bottom) {
            Text("$today", color = if (today >= 95) c.alert else c.text, fontSize = 48.sp, fontWeight = FontWeight.Light)
            Spacer(Modifier.width(10.dp))
            Text(stringResource(coefLabel(today)), color = c.accentBright, fontSize = 16.sp, modifier = Modifier.padding(bottom = 10.dp))
        }
        Spacer(Modifier.height(10.dp))
        val grow = animateFromZero(1f, 700)
        val measurer = rememberTextMeasurer()
        val labels = days.mapIndexed { i, (d, _) ->
            if (i == 0) stringResource(R.string.today_short) else fmt.dayShort(d.atStartOfDay(zone).toInstant().plusSeconds(43_200), zone).substringBefore(' ')
        }
        val labelStyle = TextStyle(fontSize = 11.sp, color = c.textMuted)
        val valueStyle = TextStyle(fontSize = 11.sp, color = c.text, fontWeight = FontWeight.SemiBold)
        Canvas(Modifier.fillMaxWidth().height(130.dp)) {
            val n = days.size
            val slot = size.width / n
            val barW = slot * 0.5f
            val top = 18.dp.toPx()
            val bottom = size.height - 18.dp.toPx()
            days.forEachIndexed { i, (_, coef) ->
                val cx = slot * i + slot / 2
                if (coef != null) {
                    val f = ((coef - 20f) / 100f).coerceIn(0.05f, 1f) * grow
                    val h = (bottom - top) * f
                    val strong = coef >= 95
                    drawRoundRect(
                        Brush.verticalGradient(
                            if (strong) listOf(c.alert, c.alert.copy(alpha = 0.45f)) else listOf(c.accentBright, c.accent.copy(alpha = 0.35f)),
                            startY = bottom - h, endY = bottom,
                        ),
                        topLeft = Offset(cx - barW / 2, bottom - h), size = Size(barW, h), cornerRadius = CornerRadius(barW / 3),
                    )
                    val v = measurer.measure("$coef", valueStyle)
                    drawText(v, topLeft = Offset(cx - v.size.width / 2, bottom - h - v.size.height - 2.dp.toPx()))
                }
                val l = measurer.measure(labels[i], labelStyle)
                drawText(l, topLeft = Offset(cx - l.size.width / 2, bottom + 3.dp.toPx()))
            }
        }
    }
}

/** Soleil : course du jour (arc), lever, coucher, durée du jour, midi solaire. */
@Composable
internal fun SunCard(state: TideUiState) {
    val c = LocalTidalColors.current
    val fmt = remember { TideFormat() }
    val port = state.port
    val zone = port.timeZone
    val day = rememberPhotoInfo(port, state.today).day
    val rise = day[PhotoEvent.SUNRISE]
    val set = day[PhotoEvent.SUNSET]
    PhoneCard {
        SectionTitle(stringResource(R.string.block_sun))
        if (rise != null && set != null) {
            val f = (Duration.between(rise, state.now).toMillis().toFloat() / Duration.between(rise, set).toMillis()).coerceIn(-0.05f, 1.05f)
            SunArc(f, Modifier.fillMaxWidth().height(110.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text(stringResource(R.string.sunrise), color = c.textMuted, fontSize = 13.sp)
                    Text(fmt.time(rise, zone), color = c.text, fontSize = 22.sp, fontWeight = FontWeight.Light)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(stringResource(R.string.sunset), color = c.textMuted, fontSize = 13.sp)
                    Text(fmt.time(set, zone), color = c.text, fontSize = 22.sp, fontWeight = FontWeight.Light)
                }
            }
            Spacer(Modifier.height(6.dp))
            val len = Duration.between(rise, set)
            InfoLine(stringResource(R.string.daylight), stringResource(R.string.hours_minutes, len.toHours().toInt(), (len.toMinutes() % 60).toInt()))
        }
        InfoLine(stringResource(R.string.row_noon), fmt.time(day.solarNoon, zone) + " · " + fmt.degrees(day.noonAltitudeDeg))
        day.sunriseAzimuthDeg?.let { InfoLine(stringResource(R.string.sunrise_direction), fmt.azimuth(it)) }
        day.sunsetAzimuthDeg?.let { InfoLine(stringResource(R.string.sunset_direction), fmt.azimuth(it)) }
        val sun = SkyCalculator.sun(state.now, port.latitude, port.longitude)
        Spacer(Modifier.height(6.dp))
        Text(stringResource(R.string.photo_sun_position, fmt.degrees(sun.altitudeDeg), fmt.azimuth(sun.azimuthDeg)), color = c.textMuted, fontSize = 13.sp)
    }
}

/** Arc de la course du soleil, horizon en pointillés, soleil à sa position du moment. */
@Composable
private fun SunArc(fraction: Float, modifier: Modifier) {
    val c = LocalTidalColors.current
    val f = animateFromZero(fraction, 900)
    val sunColor = c.alert
    Canvas(modifier) {
        val pad = 14.dp.toPx()
        val baseY = size.height - 8.dp.toPx()
        val rx = size.width / 2 - pad
        val ry = baseY - pad
        val cx = size.width / 2
        fun point(t: Float): Offset {
            val a = PI * (1 - t)
            return Offset(cx + (cos(a) * rx).toFloat(), baseY - (sin(a) * ry).toFloat())
        }
        drawLine(c.textMuted.copy(alpha = 0.5f), Offset(0f, baseY), Offset(size.width, baseY), 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)))
        val path = Path().apply {
            val p0 = point(0f); moveTo(p0.x, p0.y)
            for (i in 1..60) { val p = point(i / 60f); lineTo(p.x, p.y) }
        }
        drawPath(path, c.grid.copy(alpha = 0.9f), style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
        val done = Path().apply {
            val p0 = point(0f); moveTo(p0.x, p0.y)
            val end = f.coerceIn(0f, 1f)
            for (i in 1..60) { val t = end * i / 60f; val p = point(t); lineTo(p.x, p.y) }
        }
        if (f > 0f) drawPath(done, Brush.horizontalGradient(listOf(sunColor.copy(alpha = 0.3f), sunColor)), style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
        if (f in 0f..1f) {
            val p = point(f)
            drawCircle(Brush.radialGradient(listOf(sunColor.copy(alpha = 0.5f), Color.Transparent), p, 18.dp.toPx()), 18.dp.toPx(), p)
            drawCircle(sunColor, 7.dp.toPx(), p)
        }
    }
}

/** Nuit noire : fenêtre de ciel noir sans lune, crépuscule et aube astronomiques, lune. */
@Composable
internal fun NightSkyCard(state: TideUiState) {
    val c = LocalTidalColors.current
    val fmt = remember { TideFormat() }
    val port = state.port
    val zone = port.timeZone
    val info = rememberPhotoInfo(port, state.today)
    fun t(i: Instant?) = i?.let { fmt.time(it, zone) } ?: "—"
    PhoneCard {
        SectionTitle(stringResource(R.string.block_night))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(56.dp), contentAlignment = Alignment.Center) { MoonGlyph(state.moon.elongationDeg, Modifier.size(56.dp)) }
            Spacer(Modifier.width(14.dp))
            Column {
                Text(
                    info.darkSky?.let { "${t(it.start)} → ${t(it.end)}" } ?: stringResource(R.string.no_dark_night),
                    color = c.text, fontSize = 22.sp, fontWeight = FontWeight.Light,
                )
                Text(stringResource(R.string.row_dark_sky), color = c.accentBright, fontSize = 14.sp)
            }
        }
        Spacer(Modifier.height(8.dp))
        InfoLine(stringResource(R.string.row_astro_dusk), t(info.day[PhotoEvent.ASTRO_DUSK]))
        InfoLine(stringResource(R.string.row_astro_dawn), t(info.nextDay[PhotoEvent.ASTRO_DAWN]))
        InfoLine(stringResource(R.string.row_moonrise), t(info.day.moonrise))
        InfoLine(stringResource(R.string.row_moonset), t(info.day.moonset))
        InfoLine(stringResource(phaseName(state.moon.phase)), fmt.percent(state.moon.illumination))
        HorizontalDivider(Modifier.padding(vertical = 8.dp), color = c.grid)
        Text(stringResource(R.string.night_note), color = c.textMuted, fontSize = 12.sp)
    }
}

// ---------------------------------------------------------------------------------------------
// Navigation par jour : flèches + date touchable qui ouvre un calendrier (n'importe quelle année)
// ---------------------------------------------------------------------------------------------

/** Libellé du jour à [offset] jours d'aujourd'hui ; l'année est ajoutée si ce n'est pas l'année en cours. */
@Composable
fun dayLabel(today: LocalDate, offset: Int, zone: ZoneId): String {
    val day = today.plusDays(offset.toLong())
    return when (offset) {
        0 -> stringResource(R.string.today)
        1 -> stringResource(R.string.tomorrow)
        -1 -> stringResource(R.string.yesterday)
        else -> TideFormat().dayLong(day.atStartOfDay(zone).toInstant().plusSeconds(43_200), zone).replaceFirstChar { it.uppercase() } +
            if (day.year != today.year) " ${day.year}" else ""
    }
}

/**
 * Flèches jour précédent / suivant autour de la date ; toucher la date ouvre un calendrier.
 * Un petit bouton « Aujourd'hui » apparaît dès qu'on s'est éloigné du jour présent.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DayNavigator(today: LocalDate, offset: Int, zone: ZoneId, onOffset: (Int) -> Unit) {
    val c = LocalTidalColors.current
    var picking by rememberSaveable { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { onOffset(offset - 1) }) {
            Icon(painterResource(R.drawable.ic_chevron_left), stringResource(R.string.previous_day), tint = c.accent)
        }
        Column(
            Modifier.weight(1f).clip(RoundedCornerShape(Radius.control))
                .clickable(onClickLabel = stringResource(R.string.pick_date)) { picking = true }.padding(vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            SlidingDayLabel(offset, dayLabel(today, offset, zone), Modifier.fillMaxWidth())
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(R.drawable.ic_calendar), null, Modifier.size(12.dp), tint = c.textMuted)
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.pick_date), color = c.textMuted, style = PhoneType.caption)
            }
        }
        IconButton(onClick = { onOffset(offset + 1) }) {
            Icon(painterResource(R.drawable.ic_chevron_right), stringResource(R.string.next_day), tint = c.accent)
        }
    }
    AnimatedVisibility(offset != 0, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            TextButton(onClick = { onOffset(0) }) { Text(stringResource(R.string.back_to_today), color = c.accent, style = PhoneType.callout) }
        }
    }
    if (picking) {
        val day = today.plusDays(offset.toLong())
        val picker = rememberDatePickerState(
            initialSelectedDateMillis = day.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            yearRange = 1900..2100,
        )
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton(onClick = {
                    picker.selectedDateMillis?.let { ms ->
                        val chosen = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate()
                        onOffset(ChronoUnit.DAYS.between(today, chosen).toInt())
                    }
                    picking = false
                }) { Text(stringResource(R.string.ok), color = c.accent) }
            },
            dismissButton = { TextButton(onClick = { picking = false }) { Text(stringResource(R.string.cancel), color = c.textMuted) } },
            colors = DatePickerDefaults.colors(containerColor = c.surface),
        ) {
            DatePicker(
                picker,
                colors = DatePickerDefaults.colors(
                    containerColor = c.surface, selectedDayContainerColor = c.accent, todayDateBorderColor = c.accent,
                    todayContentColor = c.accent, selectedYearContainerColor = c.accent,
                ),
            )
        }
    }
}
