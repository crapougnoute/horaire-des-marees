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
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import com.tidalwatch.R
import com.tidalwatch.core.format.TideFormat
import com.tidalwatch.core.model.TideEvent
import com.tidalwatch.core.model.TideType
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
    val listState = rememberTransformingLazyColumnState()
    val data = state?.load?.data
    val zone = state?.port?.timeZone ?: ZoneId.systemDefault()
    val now = state?.now
    // Recalculé seulement quand les données, le port ou l'instant (une fois par minute) changent ; doublons éventuels écartés.
    val byDay = remember(data, now, zone) {
        if (data != null && now != null) {
            data.events.filter { it.time.isAfter(now) }
                .distinctBy { "${it.type}-${it.time.epochSecond}" }
                .groupBy { it.time.atZone(zone).toLocalDate() }
        } else emptyMap()
    }
    val today = state?.today
    val showCoef = state?.settings?.showCoefficients ?: false

    OceanBackground(waterLevel = 0.1f) {
        ScreenScaffold(scrollState = listState) {
            TransformingLazyColumn(
                state = listState,
                contentPadding = PaddingValues(top = 28.dp, bottom = 40.dp, start = 10.dp, end = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                item {
                    ListHeader { Text(stringResource(R.string.menu_upcoming), color = c.text) }
                }
                if (byDay.isEmpty()) {
                    // Chargement, erreur, ou données chargées mais plus aucune marée à venir : message adapté.
                    item {
                        Note(
                            when {
                                state == null -> stringResource(R.string.loading)
                                data != null -> stringResource(R.string.no_upcoming_tides)
                                else -> errorMessage(state)
                            },
                        )
                    }
                }
                byDay.forEach { (day, events) ->
                    item(key = "h$day") {
                        val label = when (day) {
                            today -> stringResource(R.string.today)
                            today?.plusDays(1) -> stringResource(R.string.tomorrow)
                            else -> fmt.dayLong(events.first().time, zone)
                        }
                        Text(label.uppercase(), style = TidalType.label, color = c.accent)
                    }
                    items(events, key = { "${it.type}-${it.time.epochSecond}" }) { e ->
                        EventCard(e, zone, fmt, showCoef = showCoef)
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
                val coef = e.coefficient
                if (showCoef && coef != null) {
                    Text(stringResource(R.string.coef_value, coef), style = TidalType.caption, color = if (coef >= 95) c.alert else c.textMuted)
                }
            }
        }
    }
}
