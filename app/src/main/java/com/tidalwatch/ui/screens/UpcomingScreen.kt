package com.tidalwatch.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import com.tidalwatch.R
import com.tidalwatch.core.format.TideFormat
import com.tidalwatch.core.model.TideEvent
import com.tidalwatch.core.model.TideType
import com.tidalwatch.ui.components.DemoBadge
import com.tidalwatch.ui.components.Note
import com.tidalwatch.ui.components.OceanBackground
import com.tidalwatch.ui.components.TidalCard
import com.tidalwatch.ui.components.WaveGlyph
import com.tidalwatch.ui.theme.LocalTidalColors
import com.tidalwatch.ui.theme.TidalType
import com.tidalwatch.ui.viewmodel.TideUiState
import java.time.ZoneId

/** Chronologie des prochaines marées, groupées par jour (heure locale du port). */
@Composable
fun UpcomingScreen(state: TideUiState?) {
    val c = LocalTidalColors.current
    val fmt = remember { TideFormat() }
    val listState = rememberScalingLazyListState()
    val data = state?.load?.data
    val zone = state?.port?.timeZone ?: ZoneId.systemDefault()
    val now = state?.now
    val upcoming = if (data != null && now != null) data.events.filter { it.time.isAfter(now) } else emptyList()
    val byDay = upcoming.groupBy { it.time.atZone(zone).toLocalDate() }

    OceanBackground(waterLevel = 0.1f) {
        ScreenScaffold(scrollState = listState) {
            ScalingLazyColumn(
                state = listState,
                contentPadding = PaddingValues(top = 28.dp, bottom = 40.dp, start = 10.dp, end = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                item {
                    ListHeader { Text(stringResource(R.string.menu_upcoming), color = c.text) }
                }
                if (state?.isDemo == true) item { DemoBadge() }
                if (upcoming.isEmpty()) {
                    item { Note(errorText(state?.load?.error)) }
                }
                byDay.forEach { (day, events) ->
                    item(key = "h$day") {
                        val label = when (day) {
                            state!!.today -> stringResource(R.string.today)
                            state.today.plusDays(1) -> stringResource(R.string.tomorrow)
                            else -> fmt.dayLong(events.first().time, zone)
                        }
                        Text(label.uppercase(), style = TidalType.label, color = c.accent)
                    }
                    items(events, key = { it.time.epochSecond }) { e ->
                        EventCard(e, zone, fmt, showCoef = state!!.settings.showCoefficients)
                    }
                }
                if (data != null) item {
                    Note(stringResource(R.string.last_update, fmt.dayShort(data.fetchedAt, zone), fmt.time(data.fetchedAt, zone)))
                }
            }
        }
    }
}

@Composable
private fun EventCard(e: TideEvent, zone: ZoneId, fmt: TideFormat, showCoef: Boolean) {
    val c = LocalTidalColors.current
    val high = e.type == TideType.HIGH
    val typeLabel = stringResource(if (high) R.string.high_tide else R.string.low_tide)
    val time = fmt.time(e.time, zone)
    val desc = "$typeLabel $time, ${fmt.height(e.heightM)}" + (e.coefficient?.takeIf { showCoef }?.let { ", coefficient $it" } ?: "")
    TidalCard(Modifier.semantics(mergeDescendants = true) { contentDescription = desc }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            WaveGlyph(high)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(time, style = TidalType.big, color = c.text)
                Text(typeLabel, style = TidalType.caption, color = if (high) c.accentBright else c.textMuted)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(fmt.height(e.heightM), style = TidalType.value, color = c.text)
                if (showCoef && e.coefficient != null) {
                    Text(stringResource(R.string.coef_value, e.coefficient!!), style = TidalType.caption, color = if (e.coefficient!! >= 95) c.alert else c.textMuted)
                }
            }
        }
    }
}
