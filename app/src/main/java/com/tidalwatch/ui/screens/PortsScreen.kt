package com.tidalwatch.ui.screens

import android.Manifest
import android.app.RemoteInput
import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.IconButton
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.OutlinedButton
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import androidx.wear.input.RemoteInputIntentHelper
import com.tidalwatch.R
import com.tidalwatch.core.catalog.PortCatalog
import com.tidalwatch.core.model.Port
import com.tidalwatch.ui.components.Note
import com.tidalwatch.ui.components.OceanBackground
import com.tidalwatch.ui.components.SectionLabel
import com.tidalwatch.ui.components.TidalCard
import com.tidalwatch.ui.theme.LocalTidalColors
import com.tidalwatch.ui.theme.TidalType
import com.tidalwatch.ui.viewmodel.LocateState
import com.tidalwatch.ui.viewmodel.PortsViewModel

private const val SEARCH_KEY = "port_query"

/** Sélection du port : recherche (clavier / voix), position GPS, favoris, liste complète. */
@Composable
fun PortsScreen(vm: PortsViewModel, onSelected: () -> Unit) {
    val c = LocalTidalColors.current
    val state by vm.state.collectAsStateWithLifecycle()
    val locate by vm.locate.collectAsStateWithLifecycle()
    val listState = rememberTransformingLazyColumnState()
    var expandedId by rememberSaveable { mutableStateOf<String?>(null) }

    val searchLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        result.data?.let { RemoteInput.getResultsFromIntent(it)?.getCharSequence(SEARCH_KEY) }?.let { vm.setQuery(it.toString()) }
    }
    val searchLabel = stringResource(R.string.search_hint)
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        // Refus : on affiche « position indisponible » plutôt que de ne rien montrer.
        if (granted) vm.locateNearest() else vm.markLocateUnavailable()
    }
    LaunchedEffect(Unit) { vm.resetLocate() }

    fun select(p: Port) {
        vm.select(p)
        onSelected()
    }

    OceanBackground(waterLevel = 0.1f) {
        ScreenScaffold(scrollState = listState) {
            TransformingLazyColumn(
                state = listState,
                contentPadding = PaddingValues(top = 28.dp, bottom = 40.dp, start = 10.dp, end = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                item { ListHeader { Text(stringResource(R.string.menu_ports), color = c.text) } }
                item {
                    Button(
                        onClick = {
                            val intent: Intent = RemoteInputIntentHelper.createActionRemoteInputIntent()
                            RemoteInputIntentHelper.putRemoteInputsExtra(
                                intent, listOf(RemoteInput.Builder(SEARCH_KEY).setLabel(searchLabel).build()),
                            )
                            // Pas de clavier / dictée installé : on ignore le toucher au lieu de planter.
                            try { searchLauncher.launch(intent) } catch (e: ActivityNotFoundException) { }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.filledTonalButtonColors(),
                        icon = { Icon(painterResource(R.drawable.ic_search), null, Modifier.size(20.dp)) },
                    ) { Text(stringResource(R.string.search)) }
                }
                item {
                    val locLabel: String? = when (locate) {
                        LocateState.Searching -> stringResource(R.string.locating)
                        LocateState.Unavailable -> stringResource(R.string.location_unavailable)
                        else -> null
                    }
                    Button(
                        onClick = { if (vm.hasLocationPermission()) vm.locateNearest() else permissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.filledTonalButtonColors(),
                        icon = { Icon(painterResource(R.drawable.ic_pin), null, Modifier.size(20.dp)) },
                        secondaryLabel = if (locLabel != null) { { Text(locLabel) } } else null,
                    ) { Text(stringResource(R.string.nearest_port)) }
                }
                (locate as? LocateState.Found)?.let { found ->
                    item {
                        PortRow(
                            port = found.port,
                            subtitle = stringResource(R.string.distance_km, found.distanceKm.toInt()),
                            selected = found.port.id == state.selectedId,
                            favorite = found.port.id in state.favoriteIds,
                            onClick = { select(found.port) },
                            onStar = { vm.toggleFavorite(found.port) },
                        )
                    }
                }
                if (state.query.isNotEmpty()) {
                    item {
                        OutlinedButton(
                            onClick = { vm.setQuery("") },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text(stringResource(R.string.clear_search, state.query), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    }
                } else if (state.favorites.isNotEmpty()) {
                    item { SectionLabel(stringResource(R.string.favorites)) }
                    items(state.favorites, key = { "fav-" + it.id }) { p ->
                        PortRow(p, p.zone, p.id == state.selectedId, true, { select(p) }, { vm.toggleFavorite(p) })
                    }
                }
                item { SectionLabel(stringResource(if (state.query.isEmpty()) R.string.all_ports else R.string.results)) }
                if (state.results.isEmpty()) item { Note(stringResource(R.string.no_result)) }
                items(state.results, key = { it.id }) { p ->
                    if (p.dataAvailable) {
                        PortRow(p, p.zone, p.id == state.selectedId, p.id in state.favoriteIds, { select(p) }, { vm.toggleFavorite(p) })
                    } else {
                        UnavailablePortRow(p, expanded = expandedId == p.id, onToggle = { expandedId = if (expandedId == p.id) null else p.id }) {
                            PortCatalog.byId(p.alternativeId)?.let { select(it) }
                        }
                    }
                }
                item { Note(stringResource(R.string.ports_note_watch)) }
            }
        }
    }
}

@Composable
private fun PortRow(
    port: Port,
    subtitle: String,
    selected: Boolean,
    favorite: Boolean,
    onClick: () -> Unit,
    onStar: () -> Unit,
) {
    val c = LocalTidalColors.current
    TidalCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(port.name, style = TidalType.body, color = if (selected) c.accentBright else c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = TidalType.caption, color = c.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            IconButton(onClick = onStar, modifier = Modifier.size(48.dp)) {
                Icon(
                    painterResource(if (favorite) R.drawable.ic_star else R.drawable.ic_star_outline),
                    contentDescription = stringResource(if (favorite) R.string.remove_favorite else R.string.add_favorite),
                    tint = if (favorite) c.alert else c.textMuted,
                )
            }
        }
        port.note?.let { Text(it, style = TidalType.caption, color = c.textMuted) }
    }
}

/** Port sans station adaptée (ex. Nantes) : explication et renvoi vers la station de référence. */
@Composable
private fun UnavailablePortRow(port: Port, expanded: Boolean, onToggle: () -> Unit, onUseAlternative: () -> Unit) {
    val c = LocalTidalColors.current
    val alt = PortCatalog.byId(port.alternativeId)
    TidalCard(onClick = onToggle) {
        Text(port.name, style = TidalType.body, color = c.textMuted)
        Text(stringResource(R.string.no_station_short), style = TidalType.caption, color = c.alert)
        if (expanded) {
            port.note?.let { Text(it, style = TidalType.caption, color = c.text) }
            if (alt != null) {
                Text(
                    stringResource(R.string.use_alternative, alt.name),
                    style = TidalType.value, color = c.accentBright,
                    modifier = Modifier.fillMaxWidth().clickable(onClick = onUseAlternative),
                )
            }
        }
    }
}
