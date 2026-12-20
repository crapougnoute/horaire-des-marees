package com.tidalwatch.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import com.tidalwatch.R
import com.tidalwatch.core.astro.MoonPhase
import com.tidalwatch.core.format.TideFormat
import com.tidalwatch.ui.components.InfoRow
import com.tidalwatch.ui.components.MoonGlyph
import com.tidalwatch.ui.components.Note
import com.tidalwatch.ui.components.OceanBackground
import com.tidalwatch.ui.components.SectionLabel
import com.tidalwatch.ui.components.TidalCard
import com.tidalwatch.ui.components.moonRows
import com.tidalwatch.ui.components.rememberPhotoInfo
import com.tidalwatch.ui.theme.LocalTidalColors
import com.tidalwatch.ui.theme.TidalType
import com.tidalwatch.ui.viewmodel.TideUiState

/** Lune (calcul astronomique local) et soleil au port sélectionné. */
@Composable
fun MoonScreen(state: TideUiState?) {
    val c = LocalTidalColors.current
    val fmt = remember { TideFormat() }
    val listState = rememberTransformingLazyColumnState()
    OceanBackground(waterLevel = 0f) {
        if (state == null) {
            LoadingMessage()
            return@OceanBackground
        }
        val moon = state.moon
        val zone = state.port.timeZone
        ScreenScaffold(scrollState = listState) {
            TransformingLazyColumn(
                state = listState,
                contentPadding = PaddingValues(top = 26.dp, bottom = 40.dp, start = 12.dp, end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                item {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        MoonGlyph(moon.elongationDeg, Modifier.size(86.dp))
                        Text(
                            stringResource(phaseName(moon.phase)), style = TidalType.value, color = c.text,
                            textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            stringResource(R.string.moon_illumination, fmt.percent(moon.illumination)),
                            style = TidalType.caption, color = c.textMuted,
                        )
                    }
                }
                item {
                    TidalCard {
                        InfoRow(stringResource(R.string.moon_age), stringResource(R.string.days_value, fmt.decimal1(moon.ageDays)))
                        moonRows(rememberPhotoInfo(state.port, state.today), state.port, fmt).forEach { InfoRow(stringResource(it.label), it.value) }
                        InfoRow(stringResource(R.string.next_full_moon), fmt.dayShort(moon.nextFullMoon, zone), highlight = true)
                        InfoRow(stringResource(R.string.next_new_moon), fmt.dayShort(moon.nextNewMoon, zone))
                        InfoRow(stringResource(R.string.next_first_quarter), fmt.dayShort(moon.nextFirstQuarter, zone))
                        InfoRow(stringResource(R.string.next_last_quarter), fmt.dayShort(moon.nextLastQuarter, zone))
                    }
                }
                item { SectionLabel(stringResource(R.string.sun_section, state.port.name)) }
                item {
                    TidalCard {
                        InfoRow(stringResource(R.string.sunrise), state.sun.sunrise?.let { fmt.time(it, zone) } ?: "—")
                        InfoRow(stringResource(R.string.sunset), state.sun.sunset?.let { fmt.time(it, zone) } ?: "—")
                        state.sun.daylight?.let {
                            InfoRow(stringResource(R.string.daylight), stringResource(R.string.hours_minutes, it.toHours(), it.toMinutes() % 60))
                        }
                    }
                }
                item { Note(stringResource(R.string.astro_note_watch)) }
            }
        }
    }
}

fun phaseName(p: MoonPhase): Int = when (p) {
    MoonPhase.NEW_MOON -> R.string.phase_new
    MoonPhase.WAXING_CRESCENT -> R.string.phase_waxing_crescent
    MoonPhase.FIRST_QUARTER -> R.string.phase_first_quarter
    MoonPhase.WAXING_GIBBOUS -> R.string.phase_waxing_gibbous
    MoonPhase.FULL_MOON -> R.string.phase_full
    MoonPhase.WANING_GIBBOUS -> R.string.phase_waning_gibbous
    MoonPhase.LAST_QUARTER -> R.string.phase_last_quarter
    MoonPhase.WANING_CRESCENT -> R.string.phase_waning_crescent
}
