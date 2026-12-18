package com.tidalwatch.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.rotary.onRotaryScrollEvent
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.IconButton
import androidx.wear.compose.material3.Text
import com.tidalwatch.R
import com.tidalwatch.core.format.TideFormat
import com.tidalwatch.core.tide.TideCalculator
import com.tidalwatch.ui.components.OceanBackground
import com.tidalwatch.ui.components.TideCurve
import com.tidalwatch.ui.theme.LocalTidalColors
import com.tidalwatch.ui.theme.TidalType
import com.tidalwatch.ui.viewmodel.TideUiState

/**
 * Courbe sur 24 h d'un jour civil (heure locale du port). Jours précédents / suivants
 * via les flèches ou la couronne rotative, dans la limite des données en cache.
 */
@Composable
fun ChartScreen(state: TideUiState?) {
    val c = LocalTidalColors.current
    val fmt = remember { TideFormat() }
    var dayOffset by rememberSaveable { mutableIntStateOf(0) }
    val focus = remember { FocusRequester() }
    var rotaryAcc by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) { focus.requestFocus() }

    val data = state?.load?.data
    val zone = state?.port?.timeZone
    val days = remember(data, zone) {
        if (data != null && zone != null) TideCalculator.availableDays(zone, data.events) else emptyList()
    }
    val today = state?.today
    val day = today?.plusDays(dayOffset.toLong())
    val canPrev = day != null && days.any { it < day }
    val canNext = day != null && days.any { it > day }

    OceanBackground(
        Modifier
            .onRotaryScrollEvent {
                rotaryAcc += it.verticalScrollPixels
                if (rotaryAcc > 120f && canNext) { dayOffset++; rotaryAcc = 0f }
                if (rotaryAcc < -120f && canPrev) { dayOffset--; rotaryAcc = 0f }
                true
            }
            .focusRequester(focus)
            .focusable(),
        waterLevel = 0.15f,
    ) {
        if (state == null || data == null || day == null || zone == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                // Pendant le chargement : « Chargement… », pas « Aucune donnée » (même logique que le tableau de bord).
                Text(
                    if (state == null) stringResource(R.string.loading) else errorMessage(state),
                    style = TidalType.body, color = c.textMuted, textAlign = TextAlign.Center, modifier = Modifier.padding(24.dp),
                )
            }
            return@OceanBackground
        }
        val start = day.atStartOfDay(zone).toInstant()
        val end = day.plusDays(1).atStartOfDay(zone).toInstant()
        val coef = remember(day, zone, data, state.settings.showCoefficients) {
            if (state.settings.showCoefficients) TideCalculator.dayCoefficient(day, zone, data.events) else null
        }
        val points = remember(day, zone, data) { TideCalculator.curveOn(day, zone, data) }

        Column(
            Modifier.fillMaxSize().padding(top = 24.dp, bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Marges latérales : le haut de l'écran rond est étroit (nom de port long = points de suspension).
            Column(Modifier.padding(horizontal = 30.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    when (dayOffset) {
                        0 -> stringResource(R.string.today)
                        1 -> stringResource(R.string.tomorrow)
                        -1 -> stringResource(R.string.yesterday)
                        else -> fmt.dayShort(start.plusSeconds(43_200), zone)
                    }.uppercase(),
                    style = TidalType.label, color = c.accent,
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        state.port.name, style = TidalType.caption, color = c.textMuted, maxLines = 1,
                        overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
                    )
                    if (coef != null) Text(stringResource(R.string.coef_value, coef), style = TidalType.caption, color = c.text)
                }
            }
            TideCurve(
                points = points,
                events = data.events,
                start = start, end = end,
                now = if (dayOffset == 0) state.now else null,
                zone = zone,
                // Prend la place restante entre l'en-tête et les boutons : sur 192 dp, une hauteur fixe écrasait les boutons.
                modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 18.dp),
                showLabels = true,
                showHourTicks = true,
                animationKey = day,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp), verticalAlignment = Alignment.CenterVertically) {
                DayButton(R.drawable.ic_chevron_left, R.string.previous_day, canPrev) { dayOffset-- }
                DayButton(R.drawable.ic_chevron_right, R.string.next_day, canNext) { dayOffset++ }
            }
        }
    }
}

@Composable
private fun DayButton(icon: Int, desc: Int, enabled: Boolean, onClick: () -> Unit) {
    val c = LocalTidalColors.current
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(48.dp).clip(CircleShape).background(c.surface),
    ) {
        Icon(painterResource(icon), contentDescription = stringResource(desc), tint = if (enabled) c.accentBright else c.grid)
    }
}
