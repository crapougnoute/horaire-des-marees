package com.tidalwatch.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import com.tidalwatch.R
import com.tidalwatch.core.astro.SkyCalculator
import com.tidalwatch.core.format.TideFormat
import com.tidalwatch.ui.components.InfoRow
import com.tidalwatch.ui.components.LightTimeline
import com.tidalwatch.ui.components.Note
import com.tidalwatch.ui.components.OceanBackground
import com.tidalwatch.ui.components.SectionLabel
import com.tidalwatch.ui.components.TidalCard
import com.tidalwatch.ui.components.bandName
import com.tidalwatch.ui.components.eventName
import com.tidalwatch.ui.components.moonRows
import com.tidalwatch.ui.components.nextEvent
import com.tidalwatch.ui.components.photoRows
import com.tidalwatch.ui.components.rememberPhotoInfo
import com.tidalwatch.ui.theme.LocalTidalColors
import com.tidalwatch.ui.theme.TidalType
import com.tidalwatch.ui.viewmodel.TideUiState

/** Photo et lumière : heures bleue et dorée, crépuscules, nuit noire, lune (calcul local). */
@Composable
fun PhotoScreen(state: TideUiState?) {
    val c = LocalTidalColors.current
    val fmt = remember { TideFormat() }
    val listState = rememberTransformingLazyColumnState()
    OceanBackground(waterLevel = 0f) {
        if (state == null) {
            LoadingMessage()
            return@OceanBackground
        }
        val port = state.port
        val zone = port.timeZone
        val info = rememberPhotoInfo(port, state.today)
        // Mémorisés : recalculés seulement quand l'instant (1 par minute), le port ou la journée changent.
        val sun = remember(state.now, port.id) { SkyCalculator.sun(state.now, port.latitude, port.longitude) }
        val moon = remember(state.now, port.id) { SkyCalculator.moon(state.now, port.latitude, port.longitude) }
        val next = remember(info, state.now) { info.nextEvent(state.now) }
        ScreenScaffold(scrollState = listState) {
            TransformingLazyColumn(
                state = listState,
                contentPadding = PaddingValues(top = 26.dp, bottom = 40.dp, start = 12.dp, end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                item {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(stringResource(R.string.photo_now).uppercase(), style = TidalType.label, color = c.accent)
                        Text(stringResource(bandName(SkyCalculator.band(sun.altitudeDeg))), style = TidalType.value, color = c.text, textAlign = TextAlign.Center)
                        if (next != null) {
                            Text(
                                stringResource(R.string.photo_next, stringResource(eventName(next.first)), fmt.time(next.second, zone)),
                                style = TidalType.caption, color = c.accentBright, textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
                item {
                    LightTimeline(port, state.today, state.now, Modifier.fillMaxWidth().padding(horizontal = 6.dp), barHeight = 16.dp, compact = true)
                }
                item {
                    TidalCard {
                        photoRows(info, port, fmt).forEach { InfoRow(stringResource(it.label), it.value, highlight = it.highlight) }
                    }
                }
                item { SectionLabel(stringResource(R.string.photo_moon_section)) }
                item {
                    TidalCard {
                        moonRows(info, port, fmt).forEach { InfoRow(stringResource(it.label), it.value) }
                        InfoRow(stringResource(phaseName(state.moon.phase)), fmt.percent(state.moon.illumination))
                    }
                }
                item {
                    Note(
                        stringResource(R.string.photo_sun_position, fmt.degrees(sun.altitudeDeg), fmt.azimuth(sun.azimuthDeg)) + "\n" +
                            stringResource(R.string.photo_moon_position, fmt.degrees(moon.altitudeDeg), fmt.azimuth(moon.azimuthDeg)),
                    )
                }
                item { Note(stringResource(R.string.photo_note_watch)) }
            }
        }
    }
}
