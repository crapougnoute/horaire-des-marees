package com.tidalwatch.ui.screens

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.res.painterResource
import androidx.wear.compose.material3.Icon
import com.tidalwatch.ui.theme.AppTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.FilledTonalButton
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.SwitchButton
import androidx.wear.compose.material3.Text
import com.tidalwatch.BuildConfig
import com.tidalwatch.R
import com.tidalwatch.core.format.TideFormat
import com.tidalwatch.ui.components.InfoRow
import com.tidalwatch.ui.components.Note
import com.tidalwatch.ui.components.OceanBackground
import com.tidalwatch.ui.components.SectionLabel
import com.tidalwatch.ui.components.TidalCard
import com.tidalwatch.ui.navigation.Routes
import com.tidalwatch.ui.theme.LocalTidalColors
import com.tidalwatch.ui.theme.TidalType
import com.tidalwatch.ui.viewmodel.SettingsViewModel
import com.tidalwatch.ui.viewmodel.TideUiState
import com.tidalwatch.appContainer
import com.tidalwatch.update.UpdateState
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope

@Composable
fun SettingsScreen(vm: SettingsViewModel, tide: TideUiState?, onNavigate: (String) -> Unit) {
    val c = LocalTidalColors.current
    val s by vm.settings.collectAsStateWithLifecycle()
    val listState = rememberTransformingLazyColumnState()
    val context = LocalContext.current
    val fmt = remember { TideFormat() }

    // Les alertes nécessitent la permission de notifications (Android 13+).
    val pendingAlert = remember { mutableStateOf<((Boolean) -> Unit)?>(null) }
    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) pendingAlert.value?.invoke(true)
    }
    fun enableAlert(setter: (Boolean) -> Unit, enable: Boolean) {
        val needs = enable && Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        if (needs) {
            pendingAlert.value = setter
            notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            setter(enable)
        }
    }

    OceanBackground(waterLevel = 0f) {
        ScreenScaffold(scrollState = listState) {
            TransformingLazyColumn(
                state = listState,
                contentPadding = PaddingValues(top = 28.dp, bottom = 40.dp, start = 10.dp, end = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                item { ListHeader { Text(stringResource(R.string.menu_settings), color = c.text) } }

                item {
                    Button(
                        onClick = { onNavigate(Routes.PORTS) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.filledTonalButtonColors(),
                        secondaryLabel = { Text(tide?.port?.name ?: "—") },
                    ) { Text(stringResource(R.string.main_port)) }
                }

                item {
                    Button(
                        onClick = { onNavigate(Routes.ORGANIZE) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.filledTonalButtonColors(),
                        icon = { Icon(painterResource(R.drawable.ic_tune), null, Modifier.size(20.dp)) },
                        secondaryLabel = { Text("Menu d'accueil et cadran") },
                    ) { Text("Personnaliser") }
                }
                item {
                    Button(
                        onClick = { onNavigate(Routes.WEATHER_PLACE) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.filledTonalButtonColors(),
                        icon = { Icon(painterResource(R.drawable.ic_weather), null, Modifier.size(20.dp)) },
                        secondaryLabel = { Text(placeLabel(tide), maxLines = 1) },
                    ) { Text("Lieu de la météo") }
                }

                item { SectionLabel(stringResource(R.string.display)) }
                item { Toggle(stringResource(R.string.dark_theme), s.darkTheme, vm::setDarkTheme) }
                item { Note("Thème de couleurs") }
                AppTheme.entries.forEach { t ->
                    item {
                        Button(
                            onClick = { vm.setTheme(t.name) },
                            modifier = Modifier.fillMaxWidth(),
                            colors = if (AppTheme.of(s.theme) == t) ButtonDefaults.buttonColors() else ButtonDefaults.filledTonalButtonColors(),
                            icon = { Box(Modifier.size(18.dp).background(t.swatch, CircleShape).border(1.dp, c.textMuted, CircleShape)) },
                        ) { Text(t.label, maxLines = 1) }
                    }
                }
                item { Toggle(stringResource(R.string.show_coefficients), s.showCoefficients, vm::setShowCoefficients) }
                item { TidalCard { InfoRow(stringResource(R.string.height_unit), stringResource(R.string.meters)) } }

                item { SectionLabel(stringResource(R.string.alerts)) }
                item {
                    Toggle(
                        stringResource(R.string.alert_high), s.alertHigh, { enableAlert(vm::setAlertHigh, it) },
                        secondary = leadText(s.alertHighLeadMin),
                    )
                }
                if (s.alertHigh) item { Stepper(stringResource(R.string.alert_lead), leadText(s.alertHighLeadMin), vm::stepHighLead) }
                item {
                    Toggle(
                        stringResource(R.string.alert_low), s.alertLow, { enableAlert(vm::setAlertLow, it) },
                        secondary = leadText(s.alertLowLeadMin),
                    )
                }
                if (s.alertLow) item { Stepper(stringResource(R.string.alert_lead), leadText(s.alertLowLeadMin), vm::stepLowLead) }
                item {
                    Toggle(
                        stringResource(R.string.alert_coef), s.alertCoef, { enableAlert(vm::setAlertCoef, it) },
                        secondary = stringResource(R.string.coef_threshold_value, s.coefThreshold),
                        enabled = s.showCoefficients,
                    )
                }
                if (s.alertCoef) item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                        FilledTonalButton(onClick = { vm.changeCoefThreshold(-5) }, modifier = Modifier.size(48.dp)) { Text("−") }
                        Text("${s.coefThreshold}", style = TidalType.big, color = c.text, textAlign = TextAlign.Center)
                        FilledTonalButton(onClick = { vm.changeCoefThreshold(5) }, modifier = Modifier.size(48.dp)) { Text("+") }
                    }
                }
                if (s.alertCoef) item { Stepper(stringResource(R.string.alert_hour), stringResource(R.string.hour_value, s.coefAlertHour), vm::stepCoefHour) }
                item { Toggle(stringResource(R.string.alert_daily), s.alertDaily, { enableAlert(vm::setAlertDaily, it) }) }
                if (s.alertDaily) item { Stepper(stringResource(R.string.alert_daily_hour), stringResource(R.string.hour_value, s.dailyHour), vm::stepDailyHour) }
                item { Toggle(stringResource(R.string.quiet_night), s.quietNight, vm::setQuietNight, secondary = "22 h – 7 h") }

                item { SectionLabel(stringResource(R.string.data_section)) }
                item {
                    TidalCard {
                        val data = tide?.load?.data
                        val zone = tide?.port?.timeZone
                        InfoRow(stringResource(R.string.source), stringResource(R.string.source_harmonic))
                        data?.sourceStationName?.let { InfoRow(stringResource(R.string.station), it) }
                        data?.datum?.let { InfoRow(stringResource(R.string.datum), it) }
                        if (data != null && zone != null) {
                            InfoRow(stringResource(R.string.computed), "${fmt.dayShort(data.fetchedAt, zone)} ${fmt.time(data.fetchedAt, zone)}")
                        }
                        data?.copyright?.let { Text(it, style = TidalType.caption, color = c.textMuted) }
                    }
                }
                item { Note(stringResource(R.string.source_note_watch)) }
                item { Note(stringResource(R.string.coef_note_watch)) }
                item { TidalCard { InfoRow(stringResource(R.string.version), BuildConfig.VERSION_NAME) } }
                item { WatchUpdateButton() }
            }
        }
    }
}

/** « À l'heure de la marée », « 15 min avant », « 2 h avant »… (montre et téléphone). */
@Composable
fun leadText(min: Int): String = when {
    min == 0 -> stringResource(R.string.at_tide_time)
    min % 60 == 0 -> stringResource(R.string.before_hours, min / 60)
    min > 60 -> stringResource(R.string.before_hours_minutes, min / 60, min % 60)
    else -> stringResource(R.string.before_minutes, min)
}

@Composable
private fun Toggle(label: String, checked: Boolean, onChange: (Boolean) -> Unit, secondary: String? = null, enabled: Boolean = true) {
    SwitchButton(
        checked = checked,
        onCheckedChange = onChange,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth(),
        secondaryLabel = if (secondary != null) { { Text(secondary) } } else null,
    ) { Text(label) }
}

/** Réglage précis à la main : − valeur + (au lieu de faire défiler des valeurs imposées). */
@Composable
private fun Stepper(label: String, value: String, onStep: (Int) -> Unit) {
    val c = LocalTidalColors.current
    TidalCard {
        Text(label, style = TidalType.caption, color = c.textMuted, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            FilledTonalButton(onClick = { onStep(-1) }, modifier = Modifier.size(40.dp)) { Text("−") }
            Text(value, style = TidalType.value, color = c.text, textAlign = TextAlign.Center, modifier = Modifier.weight(1f), maxLines = 2)
            FilledTonalButton(onClick = { onStep(1) }, modifier = Modifier.size(40.dp)) { Text("+") }
        }
    }
}

/** Mise à jour depuis GitHub, sur la montre. */
@Composable
private fun WatchUpdateButton() {
    val context = LocalContext.current
    val updater = context.appContainer.updater
    val st by updater.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val label = when (val u = st) {
        is UpdateState.Available -> stringResource(R.string.update_install)
        is UpdateState.Downloading -> stringResource(R.string.update_downloading, u.percent)
        UpdateState.NeedsPermission -> stringResource(R.string.update_allow)
        UpdateState.Installing -> stringResource(R.string.update_installing)
        UpdateState.Failed -> stringResource(R.string.update_failed)
        UpdateState.UpToDate -> stringResource(R.string.update_up_to_date)
        UpdateState.Checking -> stringResource(R.string.update_checking)
        UpdateState.Idle -> stringResource(R.string.update_check)
    }
    Button(
        onClick = {
            when (st) {
                is UpdateState.Available, UpdateState.Failed -> scope.launch { updater.downloadAndInstall() }
                UpdateState.NeedsPermission -> try {
                    context.startActivity(updater.permissionIntent())
                } catch (e: ActivityNotFoundException) {
                    // Écran « sources inconnues » absent : repli sur les réglages de sécurité, sinon rien (pas de plantage).
                    try { context.startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS)) } catch (e: ActivityNotFoundException) { }
                }
                UpdateState.Idle, UpdateState.UpToDate -> scope.launch { updater.check(force = true) }
                else -> Unit
            }
        },
        modifier = Modifier.fillMaxWidth(),
        colors = if (st is UpdateState.Available) ButtonDefaults.buttonColors() else ButtonDefaults.filledTonalButtonColors(),
    ) { Text(label) }
}
