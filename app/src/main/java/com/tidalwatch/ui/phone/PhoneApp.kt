package com.tidalwatch.ui.phone

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tidalwatch.BuildConfig
import com.tidalwatch.R
import com.tidalwatch.core.catalog.PortCatalog
import com.tidalwatch.core.format.TideFormat
import com.tidalwatch.core.model.Port
import com.tidalwatch.core.model.TideType
import com.tidalwatch.core.tide.TideCalculator
import com.tidalwatch.core.tide.TideTrend
import com.tidalwatch.ui.components.MoonGlyph
import com.tidalwatch.ui.components.TideClock
import com.tidalwatch.ui.components.TideCurve
import com.tidalwatch.ui.screens.errorText
import com.tidalwatch.ui.screens.leadText
import com.tidalwatch.ui.screens.phaseName
import com.tidalwatch.ui.theme.Brand
import com.tidalwatch.ui.theme.DarkTidalColors
import com.tidalwatch.ui.theme.LightTidalColors
import com.tidalwatch.ui.theme.LocalReduceMotion
import com.tidalwatch.ui.theme.LocalTidalColors
import com.tidalwatch.ui.theme.TidalColors
import com.tidalwatch.ui.viewmodel.PortsViewModel
import com.tidalwatch.ui.viewmodel.SettingsViewModel
import com.tidalwatch.ui.viewmodel.TideUiState
import com.tidalwatch.appContainer
import com.tidalwatch.update.UpdateState
import kotlinx.coroutines.launch

/** Thème téléphone : Material 3 « mobile » avec la palette de l'application. */
@Composable
fun PhoneTheme(dark: Boolean, reduceMotion: Boolean, content: @Composable () -> Unit) {
    val c = if (dark) DarkTidalColors else LightTidalColors
    val scheme = if (dark) {
        darkColorScheme(
            primary = c.accent, onPrimary = Brand.Night, secondary = c.accentBright, tertiary = c.alert,
            background = c.backgroundBottom, onBackground = c.text, surface = c.surface, onSurface = c.text,
            surfaceVariant = c.surfaceHigh, onSurfaceVariant = c.textMuted, outline = c.textMuted,
        )
    } else {
        lightColorScheme(
            primary = c.accent, onPrimary = Color.White, secondary = c.accentBright, tertiary = c.alert,
            background = c.backgroundBottom, onBackground = c.text, surface = c.surface, onSurface = c.text,
            surfaceVariant = c.surfaceHigh, onSurfaceVariant = c.textMuted, outline = c.textMuted,
        )
    }
    CompositionLocalProvider(LocalTidalColors provides c, LocalReduceMotion provides reduceMotion) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}

/** Écran unique du téléphone : marée actuelle, courbe, prochaines marées, lune et soleil, réglages. */
@Composable
fun PhoneHome(state: TideUiState?, settingsVm: SettingsViewModel, portsVm: PortsViewModel) {
    val c = LocalTidalColors.current
    var pickPort by rememberSaveable { mutableStateOf(false) }

    Scaffold(containerColor = c.backgroundBottom) { insets ->
        Box(
            Modifier.fillMaxSize()
                .background(Brush.verticalGradient(listOf(c.backgroundTop, c.backgroundBottom)))
                .padding(insets),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                Modifier.widthIn(max = 600.dp).fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item { Header(state, onPickPort = { pickPort = true }) }
                item { UpdateBanner(showIdle = false) }
                if (state != null) {
                    item { HeroCard(state) }
                    if (state.load.data != null) {
                        item { ChartCard(state) }
                        item { UpcomingCard(state) }
                    }
                    item { MoonSunCard(state) }
                }
                item { SettingsCard(state, settingsVm) }
            }
        }
    }
    if (pickPort) PortPicker(portsVm, onDismiss = { pickPort = false })
}

@Composable
private fun Header(state: TideUiState?, onPickPort: () -> Unit) {
    val c = LocalTidalColors.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(R.string.app_name), color = c.text, fontSize = 22.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        TextButton(onClick = onPickPort) {
            Icon(painterResource(R.drawable.ic_pin), null, Modifier.size(16.dp), tint = c.accent)
            Spacer(Modifier.width(4.dp))
            Text(state?.port?.name ?: "—", color = c.text, fontSize = 16.sp)
        }
    }
}

@Composable
private fun PhoneCard(content: @Composable ColumnScope.() -> Unit) {
    val c = LocalTidalColors.current
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = c.surface.copy(alpha = if (c.isDark) 0.75f else 1f)),
        modifier = Modifier.fillMaxWidth(),
    ) { Column(Modifier.padding(18.dp), content = content) }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text.uppercase(), color = LocalTidalColors.current.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.2.sp)
    Spacer(Modifier.height(10.dp))
}

@Composable
private fun HeroCard(state: TideUiState) {
    val c = LocalTidalColors.current
    val fmt = remember { TideFormat() }
    val zone = state.port.timeZone
    val snap = state.snapshot
    PhoneCard {
        if (snap == null) {
            Text(
                if (!state.port.dataAvailable) stringResource(R.string.no_station) else errorText(state.load.error),
                color = c.text, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(24.dp),
            )
            return@PhoneCard
        }
        val rising = snap.trend == TideTrend.RISING
        val next = snap.next
        Box(Modifier.fillMaxWidth().heightIn(max = 340.dp).aspectRatio(1f).align(Alignment.CenterHorizontally), contentAlignment = Alignment.Center) {
            TideClock(
                snap.previous.type, snap.cycleProgress.toFloat(), Modifier.fillMaxSize(),
                pmLabel = stringResource(R.string.pm_short), bmLabel = stringResource(R.string.bm_short),
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    stringResource(if (rising) R.string.tide_rising else R.string.tide_falling).uppercase(),
                    color = c.accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.2.sp,
                )
                Text(fmt.height(snap.heightM), color = c.text, fontSize = 54.sp, fontWeight = FontWeight.Light)
                Text(
                    stringResource(if (next.type == TideType.HIGH) R.string.next_high else R.string.next_low) + " " + fmt.time(next.time, zone),
                    color = c.text, fontSize = 18.sp, fontWeight = FontWeight.Medium,
                )
                Text(stringResource(R.string.in_duration, fmt.countdown(snap.timeToNext())), color = c.accentBright, fontSize = 15.sp)
            }
        }
        val coef = if (state.settings.showCoefficients) TideCalculator.dayCoefficient(state.today, zone, state.load.data!!.events) else null
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            if (coef != null) Text(stringResource(R.string.coef_value, coef), color = c.text, fontSize = 15.sp)
            MoonGlyph(state.moon.elongationDeg, Modifier.size(22.dp), glow = false)
            val other = if (next.type == TideType.HIGH) snap.nextLow else snap.nextHigh
            if (other != null) {
                Text(
                    stringResource(if (other.type == TideType.HIGH) R.string.pm_short else R.string.bm_short) + " " + fmt.time(other.time, zone),
                    color = c.text, fontSize = 15.sp,
                )
            }
        }
    }
}

@Composable
private fun ChartCard(state: TideUiState) {
    val c = LocalTidalColors.current
    val fmt = remember { TideFormat() }
    val data = state.load.data ?: return
    val zone = state.port.timeZone
    var offset by rememberSaveable { mutableIntStateOf(0) }
    val days = remember(data) { TideCalculator.availableDays(zone, data.events) }
    val day = state.today.plusDays(offset.toLong())
    val start = day.atStartOfDay(zone).toInstant()
    val end = day.plusDays(1).atStartOfDay(zone).toInstant()
    val points = remember(day, data) { TideCalculator.curveOn(day, zone, data) }
    PhoneCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { offset-- }, enabled = days.any { it < day }) {
                Icon(painterResource(R.drawable.ic_chevron_left), stringResource(R.string.previous_day), tint = c.accent)
            }
            Text(
                when (offset) {
                    0 -> stringResource(R.string.today)
                    1 -> stringResource(R.string.tomorrow)
                    -1 -> stringResource(R.string.yesterday)
                    else -> fmt.dayLong(start.plusSeconds(43_200), zone)
                },
                color = c.text, fontSize = 16.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center, modifier = Modifier.weight(1f),
            )
            IconButton(onClick = { offset++ }, enabled = days.any { it > day }) {
                Icon(painterResource(R.drawable.ic_chevron_right), stringResource(R.string.next_day), tint = c.accent)
            }
        }
        TideCurve(
            points = points, events = data.events, start = start, end = end,
            now = if (offset == 0) state.now else null, zone = zone,
            modifier = Modifier.fillMaxWidth().height(190.dp),
            showLabels = true, showHourTicks = true, animationKey = day,
        )
    }
}

@Composable
private fun UpcomingCard(state: TideUiState) {
    val c = LocalTidalColors.current
    val fmt = remember { TideFormat() }
    val zone = state.port.timeZone
    val events = state.load.data!!.events.filter { it.time.isAfter(state.now) }.take(8)
    PhoneCard {
        SectionTitle(stringResource(R.string.menu_upcoming))
        var lastDay = ""
        events.forEach { e ->
            val dayLabel = when (e.time.atZone(zone).toLocalDate()) {
                state.today -> stringResource(R.string.today)
                state.today.plusDays(1) -> stringResource(R.string.tomorrow)
                else -> fmt.dayLong(e.time, zone)
            }
            if (dayLabel != lastDay) {
                if (lastDay.isNotEmpty()) HorizontalDivider(Modifier.padding(vertical = 6.dp), color = c.grid)
                Text(dayLabel, color = c.textMuted, fontSize = 13.sp, modifier = Modifier.padding(vertical = 4.dp))
                lastDay = dayLabel
            }
            val high = e.type == TideType.HIGH
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(fmt.time(e.time, zone), color = c.text, fontSize = 20.sp, modifier = Modifier.width(72.dp))
                Text(
                    stringResource(if (high) R.string.high_tide else R.string.low_tide),
                    color = if (high) c.accentBright else c.textMuted, fontSize = 15.sp, modifier = Modifier.weight(1f),
                )
                Text(fmt.height(e.heightM), color = c.text, fontSize = 15.sp)
                if (state.settings.showCoefficients && e.coefficient != null) {
                    Text(
                        "  " + e.coefficient, color = if (e.coefficient!! >= 95) c.alert else c.textMuted, fontSize = 15.sp,
                        modifier = Modifier.width(40.dp), textAlign = TextAlign.End,
                    )
                }
            }
        }
    }
}

@Composable
private fun MoonSunCard(state: TideUiState) {
    val c = LocalTidalColors.current
    val fmt = remember { TideFormat() }
    val moon = state.moon
    val zone = state.port.timeZone
    PhoneCard {
        SectionTitle(stringResource(R.string.menu_moon))
        Row(verticalAlignment = Alignment.CenterVertically) {
            MoonGlyph(moon.elongationDeg, Modifier.size(64.dp))
            Spacer(Modifier.width(14.dp))
            Column {
                Text(stringResource(phaseName(moon.phase)), color = c.text, fontSize = 17.sp, fontWeight = FontWeight.Medium)
                Text(stringResource(R.string.moon_illumination, fmt.percent(moon.illumination)), color = c.textMuted, fontSize = 14.sp)
            }
        }
        Spacer(Modifier.height(8.dp))
        InfoLine(stringResource(R.string.next_full_moon), fmt.dayShort(moon.nextFullMoon, zone))
        InfoLine(stringResource(R.string.next_new_moon), fmt.dayShort(moon.nextNewMoon, zone))
        InfoLine(stringResource(R.string.sunrise), state.sun.sunrise?.let { fmt.time(it, zone) } ?: "—")
        InfoLine(stringResource(R.string.sunset), state.sun.sunset?.let { fmt.time(it, zone) } ?: "—")
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    val c = LocalTidalColors.current
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(label, color = c.textMuted, fontSize = 15.sp)
        Spacer(Modifier.width(12.dp))
        Text(value, color = c.text, fontSize = 15.sp, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun SettingsCard(state: TideUiState?, vm: SettingsViewModel) {
    val c = LocalTidalColors.current
    val fmt = remember { TideFormat() }
    val s by vm.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    // Les alertes nécessitent la permission de notifications (Android 13+).
    var pending by remember { mutableStateOf<((Boolean) -> Unit)?>(null) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) pending?.invoke(true)
    }
    fun alert(setter: (Boolean) -> Unit, on: Boolean) {
        if (on && Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            pending = setter
            permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            setter(on)
        }
    }
    PhoneCard {
        SectionTitle(stringResource(R.string.menu_settings))
        SwitchLine(stringResource(R.string.dark_theme), s.darkTheme, vm::setDarkTheme)
        SwitchLine(stringResource(R.string.show_coefficients), s.showCoefficients, vm::setShowCoefficients)
        HorizontalDivider(Modifier.padding(vertical = 10.dp), color = c.grid)
        SectionTitle(stringResource(R.string.alerts))
        SwitchLine(stringResource(R.string.alert_high), s.alertHigh) { alert(vm::setAlertHigh, it) }
        if (s.alertHigh) ChoiceLine(stringResource(R.string.alert_lead), leadText(s.alertHighLeadMin), vm::cycleHighLead)
        SwitchLine(stringResource(R.string.alert_low), s.alertLow) { alert(vm::setAlertLow, it) }
        if (s.alertLow) ChoiceLine(stringResource(R.string.alert_lead), leadText(s.alertLowLeadMin), vm::cycleLowLead)
        if (s.showCoefficients) {
            SwitchLine(stringResource(R.string.alert_coef), s.alertCoef) { alert(vm::setAlertCoef, it) }
            if (s.alertCoef) {
                Row(Modifier.fillMaxWidth().padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.alert_coef_threshold), color = c.textMuted, fontSize = 14.sp, modifier = Modifier.weight(1f))
                    TextButton(onClick = { vm.changeCoefThreshold(-5) }) { Text("−", color = c.accent, fontSize = 20.sp) }
                    Text("${s.coefThreshold}", color = c.text, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                    TextButton(onClick = { vm.changeCoefThreshold(5) }) { Text("+", color = c.accent, fontSize = 20.sp) }
                }
                ChoiceLine(stringResource(R.string.alert_hour), stringResource(R.string.hour_value, s.coefAlertHour), vm::cycleCoefHour)
            }
        }
        SwitchLine(stringResource(R.string.alert_daily), s.alertDaily) { alert(vm::setAlertDaily, it) }
        if (s.alertDaily) ChoiceLine(stringResource(R.string.alert_daily_hour), stringResource(R.string.hour_value, s.dailyHour), vm::cycleDailyHour)
        SwitchLine(stringResource(R.string.quiet_night), s.quietNight, vm::setQuietNight)
        if (s.quietNight) Text(stringResource(R.string.quiet_night_desc), color = c.textMuted, fontSize = 13.sp)
        Spacer(Modifier.height(4.dp))
        Text(stringResource(R.string.alerts_note), color = c.textMuted, fontSize = 12.sp)
        HorizontalDivider(Modifier.padding(vertical = 10.dp), color = c.grid)
        state?.load?.data?.sourceStationName?.let { InfoLine(stringResource(R.string.station), it) }
        InfoLine(stringResource(R.string.version), BuildConfig.VERSION_NAME)
        UpdateBanner(showIdle = true)
        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.source_note), color = c.textMuted, fontSize = 12.sp)
        Spacer(Modifier.height(4.dp))
        Text(stringResource(R.string.coef_note), color = c.textMuted, fontSize = 12.sp)
        state?.load?.data?.let { d ->
            Spacer(Modifier.height(4.dp))
            Text(stringResource(R.string.last_update, fmt.dayShort(d.fetchedAt, state.port.timeZone), fmt.time(d.fetchedAt, state.port.timeZone)), color = c.textMuted, fontSize = 12.sp)
        }
    }
}

/** Réglage à valeurs prédéfinies : un appui passe à la valeur suivante. */
@Composable
private fun ChoiceLine(label: String, value: String, onClick: () -> Unit) {
    val c = LocalTidalColors.current
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(start = 16.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = c.textMuted, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Text(value, color = c.accent, fontSize = 15.sp, fontWeight = FontWeight.Medium)
        Icon(painterResource(R.drawable.ic_chevron_right), null, Modifier.size(18.dp), tint = c.accent)
    }
}

@Composable
private fun SwitchLine(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val c = LocalTidalColors.current
    Row(Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = c.text, fontSize = 15.sp, modifier = Modifier.weight(1f))
        Switch(checked, onChange, colors = SwitchDefaults.colors(checkedTrackColor = c.accent))
    }
}

/**
 * Mise à jour depuis GitHub : bandeau quand une version est disponible,
 * bouton « Rechercher » dans les réglages (showIdle).
 */
@Composable
private fun UpdateBanner(showIdle: Boolean) {
    val c = LocalTidalColors.current
    val context = LocalContext.current
    val updater = context.appContainer.updater
    val st by updater.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val text = when (val u = st) {
        is UpdateState.Available -> stringResource(R.string.update_available)
        is UpdateState.Downloading -> stringResource(R.string.update_downloading, u.percent)
        UpdateState.NeedsPermission -> stringResource(R.string.update_permission)
        UpdateState.Installing -> stringResource(R.string.update_installing)
        UpdateState.Failed -> stringResource(R.string.update_failed)
        UpdateState.UpToDate -> stringResource(R.string.update_up_to_date)
        UpdateState.Checking -> stringResource(R.string.update_checking)
        UpdateState.Idle -> null
    }
    val action: Pair<String, () -> Unit>? = when (st) {
        is UpdateState.Available, UpdateState.Failed -> stringResource(R.string.update_install) to { scope.launch { updater.downloadAndInstall() }; Unit }
        UpdateState.NeedsPermission -> stringResource(R.string.update_allow) to { context.startActivity(updater.permissionIntent()) }
        UpdateState.Idle, UpdateState.UpToDate -> if (showIdle) stringResource(R.string.update_check) to { scope.launch { updater.check(force = true) }; Unit } else null
        else -> null
    }
    val important = st is UpdateState.Available || st is UpdateState.Downloading || st == UpdateState.NeedsPermission || st == UpdateState.Installing
    if (!showIdle && !important) return
    if (showIdle && important) return // déjà affiché en haut de page
    val body: @Composable ColumnScope.() -> Unit = {
        if (text != null) Text(text, color = c.text, fontSize = 15.sp)
        if (action != null) {
            TextButton(onClick = action.second) { Text(action.first, color = c.accent) }
        }
    }
    if (important) {
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = c.accent.copy(alpha = 0.18f)),
            modifier = Modifier.fillMaxWidth(),
        ) { Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), content = body) }
    } else {
        Column(Modifier.padding(top = 4.dp), content = body)
    }
}

/** Choix du port : recherche, port le plus proche (GPS facultatif), liste. */
@Composable
private fun PortPicker(vm: PortsViewModel, onDismiss: () -> Unit) {
    val c: TidalColors = LocalTidalColors.current
    val ui by vm.state.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    fun pick(p: Port) {
        val target = if (p.dataAvailable) p else p.alternativeId?.let { PortCatalog.byId(it) } ?: return
        vm.select(target)
        onDismiss()
    }
    Dialog(onDismissRequest = onDismiss) {
        Card(shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = c.surface)) {
            Column(Modifier.padding(16.dp)) {
                Text(stringResource(R.string.menu_ports), color = c.text, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it; vm.setQuery(it) },
                    placeholder = { Text(stringResource(R.string.search_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                LazyColumn(Modifier.heightIn(max = 420.dp)) {
                    items(ui.results, key = { it.id }) { p ->
                        Row(
                            Modifier.fillMaxWidth().clickable { pick(p) }.padding(vertical = 10.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(p.name, color = if (p.dataAvailable) c.text else c.textMuted, fontSize = 16.sp)
                                Text(
                                    if (p.dataAvailable) p.zone
                                    else p.alternativeId?.let { PortCatalog.byId(it) }?.let { stringResource(R.string.use_alternative, it.name) } ?: stringResource(R.string.no_station_short),
                                    color = c.textMuted, fontSize = 13.sp,
                                )
                            }
                            if (p.id == ui.selectedId) Icon(painterResource(R.drawable.ic_pin), null, Modifier.size(16.dp), tint = c.accent)
                        }
                    }
                    if (ui.results.isEmpty()) item { Text(stringResource(R.string.no_result), color = c.textMuted, modifier = Modifier.padding(8.dp)) }
                }
            }
        }
    }
}
