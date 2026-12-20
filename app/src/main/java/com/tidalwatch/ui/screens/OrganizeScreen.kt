package com.tidalwatch.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import com.tidalwatch.R
import com.tidalwatch.ui.components.TideClock
import com.tidalwatch.ui.viewmodel.TideUiState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.TransformingLazyColumnScope
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.FilledTonalButton
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.OutlinedButton
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.SwitchButton
import androidx.wear.compose.material3.Text
import com.tidalwatch.ui.DialInfo
import com.tidalwatch.ui.WatchMenuItem
import com.tidalwatch.ui.chosen
import com.tidalwatch.ui.components.Note
import com.tidalwatch.ui.components.OceanBackground
import com.tidalwatch.ui.components.SectionLabel
import com.tidalwatch.ui.components.TidalCard
import com.tidalwatch.ui.theme.LocalTidalColors
import com.tidalwatch.ui.theme.TidalType
import com.tidalwatch.ui.viewmodel.SettingsViewModel

/**
 * Personnalisation sur la montre, comme sur le téléphone : ordre du menu d'accueil, infos du cadran
 * (centre et pastilles du bas) et horloge des marées. Flèches pour déplacer, croix pour retirer, « + » pour ajouter.
 */
@Composable
fun OrganizeScreen(vm: SettingsViewModel, tide: TideUiState?) {
    val c = LocalTidalColors.current
    val s by vm.settings.collectAsStateWithLifecycle()
    val listState = rememberTransformingLazyColumnState()
    val menu = chosen(s.watchMenu, WatchMenuItem.entries, WatchMenuItem.DEFAULT)
    val center = chosen(s.dialCenter, DialInfo.CENTER, DialInfo.DEFAULT_CENTER)
    val tiles = chosen(s.dialTiles, DialInfo.TILES, DialInfo.DEFAULT_TILES)
    fun saveDial(cn: List<DialInfo> = center, tl: List<DialInfo> = tiles, ring: Boolean = s.dialRing) =
        vm.setDial(cn.map { it.name }, tl.map { it.name }, ring)

    OceanBackground(waterLevel = 0f) {
        ScreenScaffold(scrollState = listState) {
            TransformingLazyColumn(
                state = listState,
                contentPadding = PaddingValues(top = 28.dp, bottom = 40.dp, start = 10.dp, end = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                item { ListHeader { Text("Personnaliser", color = c.text) } }

                item { SectionLabel("Cadran d'accueil") }
                // Aperçu en direct du cadran, réduit, mis à jour à chaque changement.
                if (tide != null) item {
                    val preview = tide.copy(settings = tide.settings.copy(dialCenter = center.map { it.name }, dialTiles = tiles.map { it.name }, dialRing = s.dialRing))
                    val w = LocalConfiguration.current.screenWidthDp.dp
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Box(
                            Modifier.size(w * 0.62f).clip(CircleShape).background(c.backgroundBottom).border(2.dp, c.accent.copy(alpha = 0.5f), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(Modifier.requiredSize(w).graphicsLayer { scaleX = 0.62f; scaleY = 0.62f }) {
                                if (preview.settings.dialRing) preview.snapshot?.let {
                                    TideClock(it.previous.type, it.cycleProgress.toFloat(), pmLabel = stringResource(R.string.pm_short), bmLabel = stringResource(R.string.bm_short))
                                }
                                Hero(preview, onNavigate = {}, onRetry = {})
                            }
                        }
                    }
                }
                item {
                    SwitchButton(
                        checked = s.dialRing, onCheckedChange = { saveDial(ring = it) }, modifier = Modifier.fillMaxWidth(),
                        secondaryLabel = { Text("PM en haut, BM en bas") },
                    ) { Text("Horloge des marées") }
                }
                item { Note("Au centre du cadran") }
                editable(center, DialInfo.CENTER, { it.label }, max = 5) { saveDial(cn = it) }
                item { Note("En bas du cadran (3 au plus sur la montre)") }
                editable(tiles, DialInfo.TILES, { it.label }, max = DialInfo.MAX_TILES) { saveDial(tl = it) }

                item { SectionLabel("Menu d'accueil") }
                editable(menu, WatchMenuItem.entries, { it.label }, max = null) { vm.setWatchMenu(it.map { m -> m.name }) }
                item { Note("Les Paramètres restent toujours en bas du menu.") }

                item {
                    Button(
                        onClick = { vm.setWatchMenu(WatchMenuItem.DEFAULT.map { it.name }); vm.setDial(DialInfo.DEFAULT_CENTER.map { it.name }, DialInfo.DEFAULT_TILES.map { it.name }, true) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.filledTonalButtonColors(),
                    ) { Text("Tout remettre par défaut") }
                }
            }
        }
    }
}

/** Liste éditable : éléments visibles (monter, descendre, retirer) puis ceux qu'on peut ajouter. */
private fun <E> TransformingLazyColumnScope.editable(
    visible: List<E>,
    all: List<E>,
    label: (E) -> String,
    max: Int?,
    onChange: (List<E>) -> Unit,
) {
    visible.forEachIndexed { i, e ->
        item {
            val c = LocalTidalColors.current
            TidalCard {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(label(e), style = TidalType.caption, color = c.text, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    SmallButton("↑", enabled = i > 0) { onChange(visible.toMutableList().apply { add(i - 1, removeAt(i)) }) }
                    SmallButton("↓", enabled = i < visible.lastIndex) { onChange(visible.toMutableList().apply { add(i + 1, removeAt(i)) }) }
                    SmallButton("✕", enabled = visible.size > 1) { onChange(visible - e) }
                }
            }
        }
    }
    val addable = all.filter { it !in visible }
    if (max == null || visible.size < max) addable.forEach { e ->
        item {
            OutlinedButton(onClick = { onChange(visible + e) }, modifier = Modifier.fillMaxWidth()) { Text("+ " + label(e), maxLines = 2) }
        }
    }
}

@Composable
private fun SmallButton(text: String, enabled: Boolean, onClick: () -> Unit) {
    Spacer(Modifier.width(2.dp))
    FilledTonalButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(30.dp), contentPadding = PaddingValues(0.dp)) {
        Text(text, fontSize = 13.sp, modifier = Modifier.padding(0.dp))
    }
}
