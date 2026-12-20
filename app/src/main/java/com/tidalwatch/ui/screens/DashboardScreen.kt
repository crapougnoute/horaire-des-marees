package com.tidalwatch.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.foundation.rotary.RotaryScrollableDefaults
import androidx.wear.compose.foundation.rotary.rotaryScrollable
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.Text
import com.tidalwatch.R
import com.tidalwatch.core.format.TideFormat
import com.tidalwatch.core.model.TideType
import com.tidalwatch.core.tide.TideCalculator
import com.tidalwatch.core.tide.TideTrend
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tidalwatch.data.weather.WeatherRepository
import com.tidalwatch.ui.DialInfo
import com.tidalwatch.ui.WatchMenuItem
import com.tidalwatch.ui.chosen
import com.tidalwatch.ui.dialTile
import com.tidalwatch.ui.temp
import com.tidalwatch.ui.components.WeatherGlyph
import com.tidalwatch.ui.components.MoonGlyph
import com.tidalwatch.ui.components.OceanBackground
import com.tidalwatch.ui.components.SyncDot
import com.tidalwatch.ui.components.TidalCard
import com.tidalwatch.ui.components.TideCurve
import com.tidalwatch.ui.components.TideClock
import com.tidalwatch.ui.components.TrendArrow
import com.tidalwatch.ui.navigation.Routes
import com.tidalwatch.ui.theme.LocalTidalColors
import com.tidalwatch.ui.theme.TidalType
import com.tidalwatch.ui.viewmodel.SyncStatus
import com.tidalwatch.ui.viewmodel.TideUiState

/**
 * Tableau de bord : horloge des marées sur le pourtour, l'essentiel au centre (sans défilement).
 * En tournant la couronne / en glissant vers le haut : courbe du jour puis menu.
 */
@Composable
fun DashboardScreen(state: TideUiState?, onNavigate: (String) -> Unit, onRetry: () -> Unit) {
    val scroll = rememberScrollState()
    val focus = remember { FocusRequester() }
    val screenH = LocalConfiguration.current.screenHeightDp.dp
    LaunchedEffect(Unit) { focus.requestFocus() }

    OceanBackground(waterLevel = state?.snapshot?.levelFraction?.toFloat() ?: 0.3f) {
        Column(
            Modifier
                .fillMaxSize()
                .rotaryScrollable(RotaryScrollableDefaults.behavior(scrollableState = scroll), focusRequester = focus)
                .verticalScroll(scroll),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.fillMaxWidth().height(screenH)) {
                if (state == null) {
                    Loading()
                } else {
                    if (state.settings.dialRing) state.snapshot?.let { TideClock(it.previous.type, it.cycleProgress.toFloat(), pmLabel = stringResource(R.string.pm_short), bmLabel = stringResource(R.string.bm_short)) }
                    // Transition douce lors d'un changement de port.
                    AnimatedContent(
                        targetState = state,
                        // Anime seulement au changement de port ; les tics d'horloge mettent juste le contenu à jour.
                        contentKey = { it.port.id },
                        transitionSpec = { (fadeIn() + slideInVertically { it / 8 }) togetherWith fadeOut() },
                        label = "port",
                    ) { s -> Hero(s, onNavigate, onRetry) }
                }
            }
            if (state != null) Below(state, onNavigate)
        }
    }
}

@Composable
private fun Loading() {
    val c = LocalTidalColors.current
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(stringResource(R.string.loading), style = TidalType.body, color = c.textMuted)
    }
}

@Composable
internal fun Hero(state: TideUiState, onNavigate: (String) -> Unit, onRetry: () -> Unit) {
    val c = LocalTidalColors.current
    val fmt = remember { TideFormat() }
    val zone = state.port.timeZone
    val snap = state.snapshot
    val small = LocalConfiguration.current.screenWidthDp < 205

    Column(
        Modifier.fillMaxSize().padding(top = if (small) 30.dp else 36.dp, bottom = if (small) 26.dp else 32.dp, start = 26.dp, end = 26.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        // En haut : port, localisation, état des données.
        Row(
            Modifier.clickable { onNavigate(Routes.PORTS) }.padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(painterResource(R.drawable.ic_pin), null, Modifier.size(12.dp), tint = c.accent)
            Spacer(Modifier.width(3.dp))
            Text(
                state.port.name, style = TidalType.body, color = c.text, maxLines = 1,
                overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
            )
            Spacer(Modifier.width(5.dp))
            SyncDot(state.load.status)
        }

        if (snap == null) {
            // Aucune donnée pour cet instant : on explique au lieu d'afficher une valeur fausse.
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    errorMessage(state), style = TidalType.body, color = c.text, textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 6.dp),
                )
                if (state.load.status == SyncStatus.ERROR && state.port.dataAvailable) {
                    Spacer(Modifier.height(6.dp))
                    Button(onClick = onRetry, colors = ButtonDefaults.filledTonalButtonColors()) {
                        Text(stringResource(R.string.retry))
                    }
                }
            }
            Spacer(Modifier.height(1.dp))
        } else {
            val rising = snap.trend == TideTrend.RISING
            val next = snap.next
            val weather by WeatherRepository.state.collectAsStateWithLifecycle()
            val report = weather.report
            val center = chosen(state.settings.dialCenter, DialInfo.CENTER, DialInfo.DEFAULT_CENTER)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.clickable { onNavigate(Routes.CHART) }.semantics(mergeDescendants = true) { heading() },
            ) {
                center.forEach { info ->
                    when (info) {
                        DialInfo.TREND -> Row(verticalAlignment = Alignment.CenterVertically) {
                            TrendArrow(rising)
                            Spacer(Modifier.width(4.dp))
                            Text(
                                stringResource(if (rising) R.string.tide_rising else R.string.tide_falling).uppercase(),
                                // Écran étroit : interlettrage resserré et une seule ligne (jamais de retour à la ligne ni de débord).
                                style = if (small) TidalType.label.copy(fontSize = 10.sp, letterSpacing = 0.2.sp) else TidalType.label, color = c.accent,
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                        }
                        DialInfo.HEIGHT -> Text(fmt.height(snap.heightM), style = if (small) TidalType.hero.copy(fontSize = 34.sp) else TidalType.hero, color = c.text)
                        DialInfo.NEXT_TIDE -> Text(
                            stringResource(if (next.type == TideType.HIGH) R.string.next_high else R.string.next_low) + " " + fmt.time(next.time, zone),
                            style = TidalType.value, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                        DialInfo.COUNTDOWN -> Text(stringResource(R.string.in_duration, fmt.countdown(snap.timeToNext())), style = TidalType.caption, color = c.accentBright, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        DialInfo.WEATHER_LINE -> if (report != null) Row(
                            Modifier.clickable { onNavigate(Routes.WEATHER) },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            WeatherGlyph(report.current.kind, Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("${temp(report.current.temperatureC)} · ${report.current.kind.label}", style = TidalType.caption, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        else -> Unit
                    }
                }
            }
            // En bas : pastilles choisies (3 au plus sur la montre).
            val tiles = chosen(state.settings.dialTiles, DialInfo.TILES, DialInfo.DEFAULT_TILES)
                .mapNotNull { dialTile(it, state, report, fmt) }.take(3)
                // L'écran rond est étroit en bas : on garde les pastilles qui tiennent sur une ligne (~22 caractères).
                .let { all -> var used = 0; all.filterIndexed { i, t -> used += t.value.length + 4; i == 0 || used <= 22 } }
            Row(
                Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                tiles.forEachIndexed { i, t ->
                    if (i > 0) Spacer(Modifier.width(7.dp))
                    // Chaque pastille ouvre l'écran qui la détaille.
                    val route = when (t.info) {
                        DialInfo.MOON -> Routes.MOON
                        DialInfo.SUN, DialInfo.LIGHT -> Routes.PHOTO
                        DialInfo.WEATHER, DialInfo.WIND, DialInfo.SEA -> Routes.WEATHER
                        else -> Routes.UPCOMING
                    }
                    Row(Modifier.clickable { onNavigate(route) }, verticalAlignment = Alignment.CenterVertically) {
                    when (t.info) {
                        DialInfo.MOON -> MoonGlyph(state.moon.elongationDeg, Modifier.size(15.dp), glow = false)
                        DialInfo.WEATHER -> report?.let {
                            WeatherGlyph(it.current.kind, Modifier.size(16.dp))
                            Spacer(Modifier.width(2.dp))
                            Text(t.value, style = TidalType.caption, color = c.text, maxLines = 1)
                        }
                        DialInfo.COEF -> Text("Coef ${t.value}", style = TidalType.caption, color = if (t.alert) c.alert else c.text, maxLines = 1)
                        DialInfo.OTHER_TIDE, DialInfo.SUN -> Text("${t.label} ${t.value}", style = TidalType.caption, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        else -> Text(t.value, style = TidalType.caption, color = if (t.alert) c.alert else c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    }
                }
            }
        }
    }
}

@Composable
internal fun errorMessage(state: TideUiState): String = when {
    !state.port.dataAvailable -> stringResource(R.string.no_station)
    state.load.status == SyncStatus.LOADING || state.load.refreshing -> stringResource(R.string.loading)
    else -> errorText(state.load.error)
}

/** Sous le premier écran : courbe du jour et accès aux autres écrans. */
@Composable
private fun Below(state: TideUiState, onNavigate: (String) -> Unit) {
    val c = LocalTidalColors.current
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 18.dp).padding(bottom = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        val showCurve = WatchMenuItem.CURVE in chosen(state.settings.watchMenu, WatchMenuItem.entries, WatchMenuItem.DEFAULT)
        if (showCurve) state.load.data?.let { data ->
            val zone = state.port.timeZone
            val start = state.today.atStartOfDay(zone).toInstant()
            val end = state.today.plusDays(1).atStartOfDay(zone).toInstant()
            TidalCard(onClick = { onNavigate(Routes.CHART) }) {
                Text(stringResource(R.string.today).uppercase(), style = TidalType.label, color = c.accent)
                val points = remember(state.today, data) { TideCalculator.curveOn(state.today, zone, data) }
                TideCurve(
                    points = points,
                    events = data.events,
                    start = start, end = end, now = state.now, zone = zone,
                    modifier = Modifier.fillMaxWidth().height(86.dp),
                    showLabels = true,
                    animationKey = state.port.id,
                )
            }
        }
        // Menu d'accueil personnalisable (Personnaliser) ; les Paramètres restent toujours en dernier.
        chosen(state.settings.watchMenu, WatchMenuItem.entries, WatchMenuItem.DEFAULT).forEach { item ->
            if (item == WatchMenuItem.CURVE) return@forEach
            MenuButton(item.label, item.icon) { item.route?.let(onNavigate) }
        }
        MenuButton(stringResource(R.string.menu_settings), R.drawable.ic_settings) { onNavigate(Routes.SETTINGS) }
    }
}

@Composable
private fun MenuButton(label: String, icon: Int, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = ButtonDefaults.filledTonalButtonColors(),
        icon = { Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(20.dp)) },
    ) { Text(label, maxLines = 1) }
}
