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
import com.tidalwatch.ui.components.DemoBadge
import com.tidalwatch.ui.components.MoonGlyph
import com.tidalwatch.ui.components.Note
import com.tidalwatch.ui.components.OceanBackground
import com.tidalwatch.ui.components.SyncDot
import com.tidalwatch.ui.components.TidalCard
import com.tidalwatch.ui.components.TideCurve
import com.tidalwatch.ui.components.TideRing
import com.tidalwatch.ui.components.TrendArrow
import com.tidalwatch.ui.navigation.Routes
import com.tidalwatch.ui.theme.LocalTidalColors
import com.tidalwatch.ui.theme.TidalType
import com.tidalwatch.ui.viewmodel.SyncStatus
import com.tidalwatch.ui.viewmodel.TideUiState
import com.tidalwatch.ui.viewmodel.TideViewModel
import java.time.Duration

/**
 * Tableau de bord : l'essentiel tient dans le premier écran (sans défilement).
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
                    TideRing(level = state.snapshot?.levelFraction?.toFloat() ?: 0f)
                    // Transition douce lors d'un changement de port.
                    AnimatedContent(
                        targetState = state.port.id,
                        transitionSpec = { (fadeIn() + slideInVertically { it / 8 }) togetherWith fadeOut() },
                        label = "port",
                    ) { _ -> Hero(state, onNavigate, onRetry) }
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
private fun Hero(state: TideUiState, onNavigate: (String) -> Unit, onRetry: () -> Unit) {
    val c = LocalTidalColors.current
    val fmt = remember { TideFormat() }
    val zone = state.port.timeZone
    val snap = state.snapshot
    val stale = state.load.data?.let { Duration.between(it.fetchedAt, state.now) > TideViewModel.STALE_AFTER } ?: false

    Column(
        Modifier.fillMaxSize().padding(top = 26.dp, bottom = 14.dp, start = 20.dp, end = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        // En haut : port, localisation, état de synchronisation.
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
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
                SyncDot(state.load.status, stale)
            }
            when {
                state.isDemo -> DemoBadge()
                state.load.status == SyncStatus.OFFLINE || stale -> state.load.data?.let {
                    Text(
                        stringResource(R.string.offline_since, fmt.dayShort(it.fetchedAt, zone), fmt.time(it.fetchedAt, zone)),
                        style = TidalType.caption, color = c.alert, maxLines = 1,
                    )
                }
                else -> Unit
            }
        }

        if (snap == null) {
            // Aucune donnée couvrant l'instant présent : on explique au lieu d'afficher une valeur fausse.
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    errorMessage(state), style = TidalType.body, color = c.text, textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 6.dp),
                )
                state.load.expiredFetchedAt?.let {
                    Text(stringResource(R.string.last_update, fmt.dayShort(it, zone), fmt.time(it, zone)), style = TidalType.caption, color = c.textMuted)
                }
                Spacer(Modifier.height(6.dp))
                Button(onClick = onRetry, modifier = Modifier.height(36.dp), colors = ButtonDefaults.filledTonalButtonColors()) {
                    Text(stringResource(R.string.retry))
                }
            }
            Spacer(Modifier.height(1.dp))
        } else {
            val rising = snap.trend == TideTrend.RISING
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.clickable { onNavigate(Routes.CHART) }.semantics { heading() },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TrendArrow(rising)
                    Spacer(Modifier.width(4.dp))
                    Text(
                        stringResource(if (rising) R.string.tide_rising else R.string.tide_falling).uppercase(),
                        style = TidalType.label, color = c.accent,
                    )
                }
                Text(fmt.height(snap.heightM), style = TidalType.hero, color = c.text)
                val next = snap.next
                Text(
                    stringResource(if (next.type == TideType.HIGH) R.string.next_high else R.string.next_low) + " " + fmt.time(next.time, zone),
                    style = TidalType.value, color = c.text,
                )
                Text(stringResource(R.string.in_duration, fmt.countdown(snap.timeToNext())), style = TidalType.caption, color = c.accentBright)
            }
            // En bas : coefficient, lune, extremum opposé.
            Row(
                Modifier.clickable { onNavigate(Routes.MOON) }.padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val coef = if (state.settings.showCoefficients) TideCalculator.dayCoefficient(state.today, zone, state.load.data!!.events) else null
                if (coef != null) {
                    Text(stringResource(R.string.coef_value, coef), style = TidalType.caption, color = c.text)
                    Spacer(Modifier.width(8.dp))
                }
                MoonGlyph(state.moon.elongationDeg, Modifier.size(16.dp), glow = false)
                val other = if (snap.next.type == TideType.HIGH) snap.nextLow else snap.nextHigh
                if (other != null) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        stringResource(if (other.type == TideType.HIGH) R.string.pm_short else R.string.bm_short) + " " + fmt.time(other.time, zone),
                        style = TidalType.caption, color = c.text,
                    )
                }
            }
        }
    }
}

@Composable
private fun errorMessage(state: TideUiState): String = when {
    !state.port.dataAvailable -> stringResource(R.string.no_station)
    state.load.status == SyncStatus.LOADING || state.load.refreshing -> stringResource(R.string.loading)
    state.load.expiredFetchedAt != null -> stringResource(R.string.data_expired)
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
        state.load.data?.let { data ->
            val zone = state.port.timeZone
            val start = state.today.atStartOfDay(zone).toInstant()
            val end = state.today.plusDays(1).atStartOfDay(zone).toInstant()
            TidalCard(onClick = { onNavigate(Routes.CHART) }) {
                Text(stringResource(R.string.today).uppercase(), style = TidalType.label, color = c.accent)
                TideCurve(
                    points = TideCalculator.curveOn(state.today, zone, data),
                    events = data.events,
                    start = start, end = end, now = state.now, zone = zone,
                    modifier = Modifier.fillMaxWidth().height(86.dp),
                    showLabels = true,
                    animationKey = state.port.id,
                )
            }
            if (state.isDemo) Note(stringResource(R.string.demo_warning), alert = true)
        }
        MenuButton(R.string.menu_chart, R.drawable.ic_chart) { onNavigate(Routes.CHART) }
        MenuButton(R.string.menu_upcoming, R.drawable.ic_list) { onNavigate(Routes.UPCOMING) }
        MenuButton(R.string.menu_moon, R.drawable.ic_moon) { onNavigate(Routes.MOON) }
        MenuButton(R.string.menu_ports, R.drawable.ic_pin) { onNavigate(Routes.PORTS) }
        MenuButton(R.string.menu_settings, R.drawable.ic_settings) { onNavigate(Routes.SETTINGS) }
    }
}

@Composable
private fun MenuButton(label: Int, icon: Int, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = ButtonDefaults.filledTonalButtonColors(),
        icon = { Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(20.dp)) },
    ) { Text(stringResource(label), maxLines = 1) }
}
