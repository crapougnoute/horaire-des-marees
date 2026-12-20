package com.tidalwatch.ui.phone

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tidalwatch.R
import com.tidalwatch.core.format.TideFormat
import com.tidalwatch.core.weather.OpenMeteo
import com.tidalwatch.core.weather.Place
import com.tidalwatch.data.weather.WeatherRepository
import com.tidalwatch.ui.DialInfo
import com.tidalwatch.ui.chosen
import com.tidalwatch.ui.components.WeatherGlyph
import com.tidalwatch.ui.screens.placeLabel
import com.tidalwatch.ui.temp
import com.tidalwatch.ui.theme.AppTheme
import com.tidalwatch.ui.theme.LocalTidalColors
import com.tidalwatch.ui.viewmodel.SettingsViewModel
import com.tidalwatch.ui.viewmodel.TideUiState
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

/** Carte météo (modèles Météo-France) : maintenant, heure par heure, 4 jours, mer ; lieu modifiable. */
@Composable
internal fun WeatherCard(state: TideUiState, settingsVm: SettingsViewModel) {
    val c = LocalTidalColors.current
    val fmt = remember { TideFormat() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val weather by WeatherRepository.state.collectAsStateWithLifecycle()
    var picking by remember { mutableStateOf(false) }
    val zone = state.port.timeZone
    val r = weather.report
    PhoneCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SectionTitle("Météo", R.drawable.ic_weather)
            Spacer(Modifier.weight(1f))
            Text(
                placeLabel(state), color = c.accent, style = PhoneType.callout, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 180.dp).clip(RoundedCornerShape(Radius.pill)).clickable { picking = true }
                    .background(c.accent.copy(alpha = 0.14f)).padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }
        Spacer(Modifier.height(Space.xs))
        if (r == null) {
            Text(
                if (weather.loading) "Chargement de la météo…" else "Météo indisponible pour l'instant (réseau ?).",
                color = c.textMuted, style = PhoneType.body, modifier = Modifier.padding(vertical = Space.m),
            )
        } else {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = Space.s)) {
                WeatherGlyph(r.current.kind, Modifier.size(64.dp))
                Spacer(Modifier.width(Space.m))
                Column(Modifier.weight(1f)) {
                    Text(temp(r.current.temperatureC), color = c.text, fontSize = 44.sp, fontWeight = FontWeight.Light)
                    Text(r.current.kind.label + (r.current.feelsLikeC?.let { " · ressenti ${temp(it)}" } ?: ""), color = c.textMuted, style = PhoneType.callout)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                StatTile("Vent", "${r.current.windKmh.roundToInt()} km/h" + (r.current.windDirectionDeg?.let { " " + fmt.azimuth(it) } ?: ""),
                    valueColor = if (r.current.windKmh >= 50) c.alert else c.text)
                r.current.gustKmh?.let { StatTile("Rafales", "${it.roundToInt()} km/h", valueColor = if (it >= 70) c.alert else c.text) }
                r.current.humidityPct?.let { StatTile("Humidité", "${it.roundToInt()} %") }
            }
            r.marine?.let { m ->
                Spacer(Modifier.height(Space.s))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                    m.seaTemperatureC?.let { StatTile("Eau", String.format(Locale.FRANCE, "%.1f°", it)) }
                    m.waveHeightM?.let { StatTile("Houle", String.format(Locale.FRANCE, "%.1f m", it) + (m.waveDirectionDeg?.let { d -> " " + fmt.azimuth(d) } ?: "")) }
                    m.wavePeriodS?.let { StatTile("Période", "${it.roundToInt()} s") }
                }
            }
            Spacer(Modifier.height(Space.m))
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                r.nextHours(state.now, 24).forEach { h ->
                    Column(
                        Modifier.clip(RoundedCornerShape(Radius.control)).background(c.surfaceHigh.copy(alpha = if (c.isDark) 0.5f else 1f))
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(fmt.time(h.time, zone).substringBefore(':') + " h", color = c.textMuted, style = PhoneType.caption)
                        WeatherGlyph(h.kind, Modifier.size(28.dp).padding(vertical = 2.dp))
                        Text(temp(h.temperatureC), color = c.text, style = PhoneType.bodyStrong)
                        Text(
                            h.precipitationMm?.takeIf { it >= 0.1 }?.let { String.format(Locale.FRANCE, "%.1f", it) } ?: " ",
                            color = Color(0xFF5CB8FF), style = PhoneType.caption,
                        )
                    }
                }
            }
            Spacer(Modifier.height(Space.m))
            r.days.forEach { d ->
                Row(Modifier.fillMaxWidth().heightIn(min = 36.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(fmt.dayShort(d.start, zone), color = c.text, style = PhoneType.body, modifier = Modifier.width(90.dp), maxLines = 1)
                    WeatherGlyph(d.kind, Modifier.size(24.dp))
                    Spacer(Modifier.width(Space.s))
                    Text(d.kind.label, color = c.textMuted, style = PhoneType.callout, modifier = Modifier.weight(1f), maxLines = 1)
                    Text("${temp(d.minC)}  ${temp(d.maxC)}", color = c.text, style = PhoneType.bodyStrong)
                }
            }
            Spacer(Modifier.height(Space.s))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Mis à jour à ${fmt.time(r.fetchedAt, zone)}" + if (weather.failed) " (hors ligne)" else "",
                    color = c.textMuted, style = PhoneType.caption, modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { scope.launch { WeatherRepository.refresh(context, state.settings, state.port, force = true) } }) {
                    Text(if (weather.loading) "Actualisation…" else "Actualiser", color = c.accent)
                }
            }
            Text(OpenMeteo.ATTRIBUTION, color = c.textMuted, style = PhoneType.caption.copy(fontSize = 11.sp))
        }
    }
    if (picking) WeatherPlaceDialog(state, settingsVm) { picking = false }
}

/** Choix du lieu de la météo : port choisi, ma position, ou recherche de ville. */
@Composable
internal fun WeatherPlaceDialog(state: TideUiState?, vm: SettingsViewModel, onDismiss: () -> Unit) {
    val c = LocalTidalColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<Place>?>(null) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) { vm.setWeatherPlace("GPS"); onDismiss() }
    }
    fun search() { scope.launch { results = WeatherRepository.search(query) } }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surface,
        shape = RoundedCornerShape(Radius.card),
        title = { Text("Lieu de la météo", color = c.text, style = PhoneType.title) },
        text = {
            Column {
                PlaceLine("Port choisi", state?.port?.name, state?.settings?.weatherMode == "PORT") { vm.setWeatherPlace("PORT"); onDismiss() }
                PlaceLine("Ma position", "Position du téléphone", state?.settings?.weatherMode == "GPS") {
                    if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
                        vm.setWeatherPlace("GPS"); onDismiss()
                    } else {
                        permission.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                    }
                }
                Spacer(Modifier.height(Space.s))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = query, onValueChange = { query = it }, singleLine = true, modifier = Modifier.weight(1f),
                        label = { Text("Ville") },
                    )
                    IconButton(onClick = ::search) { Icon(painterResource(R.drawable.ic_search), "Rechercher", tint = c.accent) }
                }
                results?.let { list ->
                    if (list.isEmpty()) Text("Aucune ville trouvée (ou pas de réseau).", color = c.textMuted, style = PhoneType.caption)
                    list.forEach { p ->
                        PlaceLine(p.name, p.region, false) { vm.setWeatherPlace("CITY", WeatherRepository.encode(p)); onDismiss() }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Fermer", color = c.accent) } },
    )
}

@Composable
private fun PlaceLine(title: String, subtitle: String?, selected: Boolean, onClick: () -> Unit) {
    val c = LocalTidalColors.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(Radius.control)).clickable(onClick = onClick)
            .background(if (selected) c.accent.copy(alpha = 0.14f) else Color.Transparent).padding(horizontal = Space.s, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = c.text, style = PhoneType.bodyStrong)
            subtitle?.let { Text(it, color = c.textMuted, style = PhoneType.caption, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
        if (selected) Text("✓", color = c.accent, style = PhoneType.headline)
    }
}

/** Personnalisation du cadran d'accueil (téléphone) : horloge, infos du centre, pastilles du bas. */
@Composable
internal fun DialOrganizeCard(vm: SettingsViewModel) {
    val c = LocalTidalColors.current
    val s by vm.settings.collectAsStateWithLifecycle()
    val center = chosen(s.dialCenter, DialInfo.CENTER, DialInfo.DEFAULT_CENTER)
    val tiles = chosen(s.dialTiles, DialInfo.TILES, DialInfo.DEFAULT_TILES)
    fun save(cn: List<DialInfo> = center, tl: List<DialInfo> = tiles, ring: Boolean = s.dialRing) = vm.setDial(cn.map { it.name }, tl.map { it.name }, ring)
    PhoneCard {
        SectionTitle("Cadran d'accueil", R.drawable.ic_tune)
        Text("Choisissez ce que le grand cadran affiche, et dans quel ordre.", color = c.textMuted, style = PhoneType.callout)
        Row(Modifier.fillMaxWidth().heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Horloge des marées autour", color = c.text, style = PhoneType.body, modifier = Modifier.weight(1f))
            Switch(s.dialRing, { save(ring = it) }, colors = SwitchDefaults.colors(checkedTrackColor = c.accent, checkedThumbColor = Color.White))
        }
        Spacer(Modifier.height(Space.s))
        Text("AU CENTRE", color = c.accent, style = PhoneType.overline)
        EditableRows(center, DialInfo.CENTER, max = 5) { save(cn = it) }
        Spacer(Modifier.height(Space.m))
        Text("PASTILLES DU BAS (4 au plus)", color = c.accent, style = PhoneType.overline)
        EditableRows(tiles, DialInfo.TILES, max = DialInfo.MAX_TILES) { save(tl = it) }
        TextButton(onClick = { save(DialInfo.DEFAULT_CENTER, DialInfo.DEFAULT_TILES, true) }) {
            Text("Cadran par défaut", color = c.textMuted)
        }
    }
}

@Composable
private fun EditableRows(visible: List<DialInfo>, all: List<DialInfo>, max: Int, onChange: (List<DialInfo>) -> Unit) {
    val c = LocalTidalColors.current
    visible.forEachIndexed { i, e ->
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(e.label, color = c.text, style = PhoneType.bodyStrong, modifier = Modifier.weight(1f))
            IconButton(onClick = { onChange(visible.toMutableList().apply { add(i - 1, removeAt(i)) }) }, enabled = i > 0) {
                Icon(painterResource(R.drawable.ic_arrow_up), "Monter ${e.label}", tint = if (i > 0) c.textMuted else c.textMuted.copy(alpha = 0.3f))
            }
            IconButton(onClick = { onChange(visible.toMutableList().apply { add(i + 1, removeAt(i)) }) }, enabled = i < visible.lastIndex) {
                Icon(painterResource(R.drawable.ic_arrow_down), "Descendre ${e.label}", tint = if (i < visible.lastIndex) c.textMuted else c.textMuted.copy(alpha = 0.3f))
            }
            IconButton(onClick = { onChange(visible - e) }, enabled = visible.size > 1) {
                Icon(painterResource(R.drawable.ic_close), "Retirer ${e.label}", tint = c.alert)
            }
        }
    }
    if (visible.size < max) all.filter { it !in visible }.forEach { e ->
        Row(
            Modifier.fillMaxWidth().heightIn(min = 44.dp).clip(RoundedCornerShape(Radius.control)).clickable { onChange(visible + e) }.padding(start = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(e.label, color = c.textMuted, style = PhoneType.body, modifier = Modifier.weight(1f))
            Icon(painterResource(R.drawable.ic_add), "Ajouter ${e.label}", Modifier.padding(Space.m), tint = c.accent)
        }
    }
}

/** Choix du thème de couleurs : pastilles touchables. */
@Composable
internal fun ThemePicker(selected: AppTheme, onSelect: (AppTheme) -> Unit) {
    val c = LocalTidalColors.current
    Text("Thème de couleurs", color = c.text, style = PhoneType.body, modifier = Modifier.padding(top = Space.s))
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = Space.s), horizontalArrangement = Arrangement.spacedBy(Space.m)) {
        AppTheme.entries.forEach { t ->
            Column(Modifier.clip(RoundedCornerShape(Radius.control)).clickable { onSelect(t) }.padding(4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier.size(40.dp).background(t.colors(true).backgroundBottom, CircleShape)
                        .border(if (t == selected) 3.dp else 1.dp, if (t == selected) c.accent else c.textMuted.copy(alpha = 0.5f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) { Box(Modifier.size(18.dp).background(t.swatch, CircleShape)) }
                Text(t.label, color = if (t == selected) c.text else c.textMuted, style = PhoneType.caption, maxLines = 1)
            }
        }
    }
}
