package com.tidalwatch.ui.screens

import android.Manifest
import android.app.RemoteInput
import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import androidx.wear.input.RemoteInputIntentHelper
import com.tidalwatch.R
import com.tidalwatch.core.format.TideFormat
import com.tidalwatch.core.weather.OpenMeteo
import com.tidalwatch.core.weather.Place
import com.tidalwatch.data.weather.WeatherRepository
import com.tidalwatch.ui.components.InfoRow
import com.tidalwatch.ui.components.Note
import com.tidalwatch.ui.components.OceanBackground
import com.tidalwatch.ui.components.SectionLabel
import com.tidalwatch.ui.components.TidalCard
import com.tidalwatch.ui.components.WeatherGlyph
import com.tidalwatch.ui.navigation.Routes
import com.tidalwatch.ui.temp
import com.tidalwatch.ui.theme.LocalTidalColors
import com.tidalwatch.ui.theme.TidalType
import com.tidalwatch.ui.viewmodel.SettingsViewModel
import com.tidalwatch.ui.viewmodel.TideUiState
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

/** Météo (modèles Météo-France) du lieu choisi : maintenant, prochaines heures, prochains jours, état de la mer. */
@Composable
fun WeatherScreen(state: TideUiState?, onNavigate: (String) -> Unit) {
    val c = LocalTidalColors.current
    val fmt = remember { TideFormat() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val weather by WeatherRepository.state.collectAsStateWithLifecycle()
    val listState = rememberTransformingLazyColumnState()
    val zone = state?.port?.timeZone ?: java.time.ZoneId.systemDefault()
    val r = weather.report

    OceanBackground(waterLevel = 0.2f) {
        ScreenScaffold(scrollState = listState) {
            TransformingLazyColumn(
                state = listState,
                contentPadding = PaddingValues(top = 28.dp, bottom = 40.dp, start = 10.dp, end = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                item { ListHeader { Text("Météo", color = c.text) } }
                if (r == null) {
                    item {
                        Text(
                            if (weather.loading) "Chargement…" else if (weather.failed) "Météo indisponible (pas de réseau ?)" else "Météo en attente…",
                            style = TidalType.body, color = c.textMuted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
                        )
                    }
                } else {
                    item {
                        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(r.place, style = TidalType.caption, color = c.accent, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                WeatherGlyph(r.current.kind, Modifier.size(40.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(temp(r.current.temperatureC), style = TidalType.hero, color = c.text)
                            }
                            Text(r.current.kind.label, style = TidalType.value, color = c.text)
                            r.current.feelsLikeC?.let { Text("Ressenti ${temp(it)}", style = TidalType.caption, color = c.textMuted) }
                        }
                    }
                    item {
                        TidalCard {
                            val wind = "${r.current.windKmh.roundToInt()} km/h" + (r.current.windDirectionDeg?.let { " " + fmt.azimuth(it) } ?: "")
                            InfoRow("Vent", wind, highlight = r.current.windKmh >= 50)
                            r.current.gustKmh?.let { InfoRow("Rafales", "${it.roundToInt()} km/h", highlight = it >= 70) }
                            r.current.humidityPct?.let { InfoRow("Humidité", "${it.roundToInt()} %") }
                            r.current.precipitationMm?.let { InfoRow("Pluie", String.format(Locale.FRANCE, "%.1f mm", it)) }
                        }
                    }
                    r.marine?.let { m ->
                        item { SectionLabel("Mer") }
                        item {
                            TidalCard {
                                m.seaTemperatureC?.let { InfoRow("Eau", String.format(Locale.FRANCE, "%.1f °C", it)) }
                                m.waveHeightM?.let { InfoRow("Houle", String.format(Locale.FRANCE, "%.1f m", it) + (m.waveDirectionDeg?.let { d -> " " + fmt.azimuth(d) } ?: "")) }
                                m.wavePeriodS?.let { InfoRow("Période", "${it.roundToInt()} s") }
                            }
                        }
                    }
                    item { SectionLabel("Prochaines heures") }
                    item {
                        TidalCard {
                            r.nextHours(state?.now ?: java.time.Instant.now(), 8).forEach { h ->
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Text(fmt.time(h.time, zone), style = TidalType.caption, color = c.textMuted, modifier = Modifier.width(44.dp))
                                    WeatherGlyph(h.kind, Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(temp(h.temperatureC), style = TidalType.value, color = c.text, modifier = Modifier.weight(1f))
                                    h.precipitationMm?.takeIf { it >= 0.1 }?.let { Text(String.format(Locale.FRANCE, "%.1f mm", it), style = TidalType.caption, color = c.accentBright) }
                                }
                            }
                        }
                    }
                    item { SectionLabel("Prochains jours") }
                    item {
                        TidalCard {
                            r.days.forEach { d ->
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Text(fmt.dayShort(d.start, zone), style = TidalType.caption, color = c.textMuted, modifier = Modifier.width(52.dp), maxLines = 1)
                                    WeatherGlyph(d.kind, Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("${temp(d.minC)} / ${temp(d.maxC)}", style = TidalType.value, color = c.text)
                                }
                            }
                        }
                    }
                    item { Note("Mis à jour à ${fmt.time(r.fetchedAt, zone)}. Actualisé toutes les 15 min quand l'appli est ouverte.") }
                }
                item {
                    Button(
                        onClick = { state?.let { s -> scope.launch { WeatherRepository.refresh(context, s.settings, s.port, force = true) } } },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.filledTonalButtonColors(),
                    ) { Text(if (weather.loading) "Actualisation…" else "Actualiser") }
                }
                item {
                    Button(
                        onClick = { onNavigate(Routes.WEATHER_PLACE) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.filledTonalButtonColors(),
                        icon = { Icon(painterResource(R.drawable.ic_pin), null, Modifier.size(20.dp)) },
                        secondaryLabel = { Text(placeLabel(state), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    ) { Text("Lieu de la météo") }
                }
                item { Note(OpenMeteo.ATTRIBUTION) }
            }
        }
    }
}

fun placeLabel(state: TideUiState?): String = when (state?.settings?.weatherMode) {
    "GPS" -> "Ma position"
    "CITY" -> WeatherRepository.cityName(state.settings.weatherCity) ?: "Ville"
    else -> "Port : " + (state?.port?.name ?: "—")
}

/** Choix du lieu de la météo sur la montre : port choisi, position, ou ville (clavier / dictée). */
@Composable
fun WeatherPlaceScreen(vm: SettingsViewModel, state: TideUiState?, onDone: () -> Unit) {
    val c = LocalTidalColors.current
    val scope = rememberCoroutineScope()
    val listState = rememberTransformingLazyColumnState()
    var results by remember { mutableStateOf<List<Place>?>(null) }
    var searching by remember { mutableStateOf(false) }
    val searchLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val q = result.data?.let { RemoteInput.getResultsFromIntent(it)?.getCharSequence(CITY_KEY) }?.toString() ?: return@rememberLauncherForActivityResult
        searching = true
        scope.launch { results = WeatherRepository.search(q); searching = false }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) { vm.setWeatherPlace("GPS"); onDone() }
    }
    val context = LocalContext.current

    OceanBackground(waterLevel = 0.1f) {
        ScreenScaffold(scrollState = listState) {
            TransformingLazyColumn(
                state = listState,
                contentPadding = PaddingValues(top = 28.dp, bottom = 40.dp, start = 10.dp, end = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                item { ListHeader { Text("Lieu de la météo", color = c.text) } }
                item {
                    Choice("Port choisi", state?.port?.name, state?.settings?.weatherMode == "PORT") { vm.setWeatherPlace("PORT"); onDone() }
                }
                item {
                    Choice("Ma position", null, state?.settings?.weatherMode == "GPS") {
                        val granted = androidx.core.content.ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
                            android.content.pm.PackageManager.PERMISSION_GRANTED
                        if (granted) { vm.setWeatherPlace("GPS"); onDone() } else permission.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                    }
                }
                item {
                    Choice(
                        "Rechercher une ville",
                        if (state?.settings?.weatherMode == "CITY") WeatherRepository.cityName(state.settings.weatherCity) else null,
                        state?.settings?.weatherMode == "CITY",
                    ) {
                        val intent = RemoteInputIntentHelper.createActionRemoteInputIntent()
                        RemoteInputIntentHelper.putRemoteInputsExtra(intent, listOf(RemoteInput.Builder(CITY_KEY).setLabel("Ville").build()))
                        try { searchLauncher.launch(intent) } catch (e: ActivityNotFoundException) { }
                    }
                }
                if (searching) item { Note("Recherche…") }
                results?.let { list ->
                    if (list.isEmpty()) item { Note("Aucune ville trouvée (ou pas de réseau).") }
                    list.forEach { p ->
                        item {
                            Choice(p.name, p.region, false) { vm.setWeatherPlace("CITY", WeatherRepository.encode(p)); onDone() }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Choice(label: String, secondary: String?, selected: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = if (selected) ButtonDefaults.buttonColors() else ButtonDefaults.filledTonalButtonColors(),
        secondaryLabel = if (secondary != null) { { Text(secondary, maxLines = 1, overflow = TextOverflow.Ellipsis) } } else null,
    ) { Text(label, maxLines = 2) }
}

private const val CITY_KEY = "city"
