package com.tidalwatch.ui.phone

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import com.tidalwatch.ui.viewmodel.LocateState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalUriHandler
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
import androidx.activity.compose.BackHandler
import androidx.compose.ui.BiasAlignment
import com.tidalwatch.core.astro.SkyCalculator
import com.tidalwatch.ui.components.LightTimeline
import com.tidalwatch.ui.components.bandColor
import com.tidalwatch.ui.components.bandName
import com.tidalwatch.ui.components.eventName
import com.tidalwatch.ui.components.moonRows
import com.tidalwatch.ui.components.nextEvent
import com.tidalwatch.ui.components.photoRows
import com.tidalwatch.ui.components.rememberPhotoInfo
import java.time.Duration
import java.time.Instant
import java.time.LocalDate

/** Historique des versions et notes de mise à jour (page des releases GitHub). */
private const val RELEASES_URL = "https://github.com/crapougnoute/horaire-des-marees/releases"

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

/**
 * Onglets de la barre de navigation inférieure (ex-menu hamburger) : [title] en grand en haut de page,
 * [tab] sous l'icône. Le choix du port, ancienne entrée du menu, est dans l'en-tête et dans Réglages.
 */
enum class PhonePage(val title: Int, val tab: Int, val icon: Int) {
    HOME(R.string.menu_home, R.string.menu_home, R.drawable.ic_home),
    TIDES(R.string.menu_tides, R.string.menu_tides, R.drawable.ic_wave),
    PHOTO(R.string.menu_photo, R.string.tab_photo, R.drawable.ic_camera),
    MOON(R.string.menu_moon, R.string.menu_moon_only, R.drawable.ic_moon),
    SETTINGS(R.string.menu_settings, R.string.tab_settings, R.drawable.ic_settings),
}

/** Blocs de l'accueil, dans l'ordre par défaut ; l'utilisateur peut les réordonner. */
enum class HomeBlock(val title: Int, val shownByDefault: Boolean = true) {
    TIDE_NOW(R.string.block_tide_now),
    CHART(R.string.menu_chart),
    UPCOMING(R.string.menu_upcoming),
    PHOTO(R.string.menu_photo),
    MOON(R.string.menu_moon),
    COEFFICIENTS(R.string.block_coefficients, shownByDefault = false),
    SUN(R.string.block_sun, shownByDefault = false),
    NIGHT_SKY(R.string.block_night, shownByDefault = false),
    ;

    companion object {
        /** Ordre mémorisé, complété par les blocs ajoutés depuis (ids inconnus ignorés). */
        fun ordered(saved: List<String>): List<HomeBlock> {
            val known = saved.mapNotNull { id -> entries.firstOrNull { it.name == id } }.distinct()
            return known + entries.filter { it !in known }
        }

        /** Blocs masqués : choix de l'utilisateur, sinon les blocs non affichés par défaut. */
        fun hidden(saved: Set<String>?): Set<HomeBlock> =
            saved?.mapNotNull { id -> entries.firstOrNull { it.name == id } }?.toSet() ?: entries.filter { !it.shownByDefault }.toSet()
    }
}

/**
 * Téléphone : barre d'onglets en bas, accueil personnalisable.
 * Chaque onglet garde son défilement et ses choix (jour affiché…) quand on passe d'un onglet à l'autre ;
 * toucher l'onglet déjà ouvert remonte en haut de la page ; « retour » ramène à l'accueil.
 */
@Composable
fun PhoneHome(
    state: TideUiState?,
    settingsVm: SettingsViewModel,
    portsVm: PortsViewModel,
    startPage: PhonePage = PhonePage.HOME,
    startOrganizing: Boolean = false,
    requestedPage: PhonePage? = null,
    onPageShown: () -> Unit = {},
) {
    val c = LocalTidalColors.current
    val reduce = LocalReduceMotion.current
    var pickPort by rememberSaveable { mutableStateOf(false) }
    var page by rememberSaveable { mutableStateOf(startPage) }
    var organize by rememberSaveable { mutableStateOf(startOrganizing) }
    val scope = rememberCoroutineScope()
    val tabs = rememberSaveableStateHolder()
    val lists = PhonePage.entries.associateWith { rememberLazyListState() }

    fun open(p: PhonePage) {
        if (p == page) {
            // Onglet déjà ouvert : retour en haut (comportement iOS), sans recharger la page.
            scope.launch { if (reduce) lists.getValue(p).scrollToItem(0) else lists.getValue(p).animateScrollToItem(0) }
        } else {
            page = p
        }
        if (p != PhonePage.HOME) organize = false
    }

    // Appui sur un widget : ouvre directement la rubrique correspondante.
    LaunchedEffect(requestedPage) {
        if (requestedPage != null) {
            page = requestedPage
            organize = false
            onPageShown()
        }
    }

    BackHandler(enabled = page != PhonePage.HOME || organize) {
        if (organize) organize = false else page = PhonePage.HOME
    }

    Scaffold(
        containerColor = c.backgroundBottom,
        bottomBar = { BottomTabBar(page, ::open) },
    ) { insets ->
        Box(
            Modifier.fillMaxSize()
                .background(Brush.verticalGradient(listOf(c.backgroundTop, c.backgroundBottom)))
                .padding(top = insets.calculateTopPadding()),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(Modifier.widthIn(max = 600.dp).fillMaxSize()) {
                Header(page, state, onPickPort = { pickPort = true })
                AnimatedContent(
                    targetState = page,
                    transitionSpec = {
                        if (reduce) EnterTransition.None togetherWith ExitTransition.None
                        else fadeIn(tween(220, delayMillis = 60)) + scaleIn(tween(220, delayMillis = 60), initialScale = 0.985f) togetherWith fadeOut(tween(90))
                    },
                    label = "tab",
                ) { p ->
                    tabs.SaveableStateProvider(p.name) {
                        PageList(
                            p, state, settingsVm, organize, lists.getValue(p),
                            bottom = insets.calculateBottomPadding(),
                            setOrganize = { organize = it; if (it) page = PhonePage.HOME },
                            onPickPort = { pickPort = true },
                        )
                    }
                }
            }
        }
    }
    if (pickPort) PortPicker(portsVm, onDismiss = { pickPort = false })
}

/** Contenu défilant d'un onglet. */
@Composable
private fun PageList(
    page: PhonePage,
    state: TideUiState?,
    settingsVm: SettingsViewModel,
    organize: Boolean,
    list: LazyListState,
    bottom: Dp,
    setOrganize: (Boolean) -> Unit,
    onPickPort: () -> Unit,
) {
    val c = LocalTidalColors.current
    val settings by settingsVm.settings.collectAsStateWithLifecycle()
    LazyColumn(
        Modifier.fillMaxSize(),
        state = list,
        // Marge basse = barre d'onglets + barre système : le dernier élément n'est jamais masqué.
        contentPadding = PaddingValues(start = Space.l, end = Space.l, top = Space.xs, bottom = bottom + Space.xl),
        verticalArrangement = Arrangement.spacedBy(Space.cardGap),
    ) {
        item(key = "update") { UpdateBanner(showIdle = false) }
        fun card(key: String, index: Int, content: @Composable () -> Unit) =
            item(key = key) { Box(Modifier.animateItem().enterAnimation(index)) { content() } }
        when (page) {
            PhonePage.HOME -> {
                val blocks = HomeBlock.ordered(settings.homeOrder)
                val hidden = HomeBlock.hidden(settings.homeHidden)
                if (organize) {
                    card("organize", 0) {
                        OrganizeCard(
                            blocks, hidden, onDone = { setOrganize(false) },
                            onChange = { order, h -> settingsVm.setHomeLayout(order.map(HomeBlock::name), h.map(HomeBlock::name).toSet()) },
                        )
                    }
                } else if (state != null) {
                    val visible = blocks.filter { it !in hidden }
                    if (visible.isEmpty()) card("empty", 0) { PhoneCard { Text(stringResource(R.string.home_empty), color = c.textMuted, style = PhoneType.body) } }
                    visible.forEachIndexed { i, b -> card(b.name, i) { HomeBlockContent(b, state) } }
                    item(key = "organize_button") {
                        TextButton(onClick = { setOrganize(true) }, modifier = Modifier.fillMaxWidth().heightIn(min = Space.touch)) {
                            Icon(painterResource(R.drawable.ic_list), null, Modifier.size(18.dp), tint = c.accent)
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.organize_home), color = c.accent, style = PhoneType.bodyStrong)
                        }
                    }
                }
            }
            PhonePage.TIDES -> if (state != null) {
                card("hero", 0) { HeroCard(state) }
                if (state.load.data != null) {
                    card("chart", 1) { ChartCard(state) }
                    card("coefs", 2) { CoefficientsCard(state) }
                    card("upcoming", 3) { UpcomingCard(state) }
                }
            }
            PhonePage.PHOTO -> if (state != null) {
                card("photo", 0) { PhotoDayCard(state) }
                card("sun", 1) { SunCard(state) }
                card("night", 2) { NightSkyCard(state) }
                card("moon", 3) { MoonSunCard(state) }
            }
            PhonePage.MOON -> if (state != null) {
                card("moon", 0) { MoonSunCard(state) }
                card("night", 1) { NightSkyCard(state) }
            }
            PhonePage.SETTINGS -> {
                card("port", 0) { PortSettingsCard(state, onPickPort, onOrganize = { setOrganize(true) }) }
                card("display", 1) { DisplaySettingsCard(settingsVm) }
                card("alerts", 2) { AlertSettingsCard(settingsVm) }
                card("about", 3) { AboutCard(state) }
            }
        }
    }
}

@Composable
private fun HomeBlockContent(b: HomeBlock, state: TideUiState) {
    when (b) {
        HomeBlock.TIDE_NOW -> HeroCard(state)
        HomeBlock.CHART -> if (state.load.data != null) ChartCard(state)
        HomeBlock.UPCOMING -> if (state.load.data != null) UpcomingCard(state)
        HomeBlock.PHOTO -> PhotoSummaryCard(state)
        HomeBlock.MOON -> MoonSunCard(state)
        HomeBlock.COEFFICIENTS -> if (state.load.data != null) CoefficientsCard(state)
        HomeBlock.SUN -> SunCard(state)
        HomeBlock.NIGHT_SKY -> NightSkyCard(state)
    }
}

/**
 * Mode « Organiser » : flèches pour monter ou descendre un bloc, croix pour le retirer de l'accueil,
 * « + » pour ajouter un bloc masqué. Ordre et choix mémorisés.
 */
@Composable
private fun OrganizeCard(
    blocks: List<HomeBlock>,
    hidden: Set<HomeBlock>,
    onDone: () -> Unit,
    onChange: (order: List<HomeBlock>, hidden: Set<HomeBlock>) -> Unit,
) {
    val c = LocalTidalColors.current
    val visible = blocks.filter { it !in hidden }
    val available = blocks.filter { it in hidden }
    fun move(i: Int, delta: Int) {
        val l = visible.toMutableList()
        l.add(i + delta, l.removeAt(i))
        onChange(l + available, hidden)
    }
    PhoneCard {
        SectionTitle(stringResource(R.string.organize))
        Text(stringResource(R.string.organize_hint), color = c.textMuted, fontSize = 14.sp)
        Spacer(Modifier.height(12.dp))
        Text(stringResource(R.string.home_on), color = c.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        visible.forEachIndexed { i, b ->
            if (i > 0) HorizontalDivider(color = c.grid)
            val name = stringResource(b.title)
            Row(Modifier.fillMaxWidth().animateContentSize().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(name, color = c.text, fontSize = 16.sp, modifier = Modifier.weight(1f))
                IconButton(onClick = { move(i, -1) }, enabled = i > 0) {
                    Icon(painterResource(R.drawable.ic_arrow_up), stringResource(R.string.move_up, name), tint = if (i > 0) c.accent else c.grid)
                }
                IconButton(onClick = { move(i, 1) }, enabled = i < visible.lastIndex) {
                    Icon(painterResource(R.drawable.ic_arrow_down), stringResource(R.string.move_down, name), tint = if (i < visible.lastIndex) c.accent else c.grid)
                }
                IconButton(onClick = { onChange(blocks, hidden + b) }) {
                    Icon(painterResource(R.drawable.ic_close), stringResource(R.string.home_remove, name), tint = c.alert)
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Text(stringResource(R.string.home_add), color = c.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        if (available.isEmpty()) {
            Text(stringResource(R.string.home_all_added), color = c.textMuted, fontSize = 14.sp, modifier = Modifier.padding(vertical = 8.dp))
        }
        available.forEach { b ->
            val name = stringResource(b.title)
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onChange(visible + b + (available - b), hidden - b) }.padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(name, color = c.textMuted, fontSize = 16.sp, modifier = Modifier.weight(1f).padding(start = 4.dp))
                IconButton(onClick = { onChange(visible + b + (available - b), hidden - b) }) {
                    Icon(painterResource(R.drawable.ic_add), stringResource(R.string.home_add_block, name), tint = c.accent)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { onChange(HomeBlock.entries.toList(), HomeBlock.hidden(null)) }) {
                Icon(painterResource(R.drawable.ic_restore), null, Modifier.size(16.dp), tint = c.textMuted)
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.home_reset), color = c.textMuted)
            }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onDone) { Text(stringResource(R.string.organize_done), color = c.accent, fontWeight = FontWeight.SemiBold) }
        }
    }
}

/** En-tête façon iOS : date du jour, grand titre de l'onglet et pastille du port (touchée = changer de port). */
@Composable
private fun Header(page: PhonePage, state: TideUiState?, onPickPort: () -> Unit) {
    val c = LocalTidalColors.current
    val fmt = remember { TideFormat() }
    Row(
        Modifier.fillMaxWidth().padding(start = Space.xl, end = Space.m, top = Space.m, bottom = Space.s),
        verticalAlignment = Alignment.Bottom,
    ) {
        Column(Modifier.weight(1f)) {
            if (state != null) {
                Text(fmt.dayLong(state.now, state.port.timeZone).uppercase(), color = c.textMuted, style = PhoneType.overline, maxLines = 1)
            }
            RollingText(stringResource(page.title), c.text, PhoneType.largeTitle.fontSize, FontWeight.Bold, Modifier.semantics { heading() })
        }
        Row(
            Modifier.padding(bottom = 2.dp).heightIn(min = 40.dp).widthIn(max = 170.dp)
                .clip(RoundedCornerShape(Radius.pill))
                .background(c.surface.copy(alpha = if (c.isDark) 0.7f else 1f))
                .border(1.dp, c.accent.copy(alpha = 0.35f), RoundedCornerShape(Radius.pill))
                .clickable(onClickLabel = stringResource(R.string.change_port), onClick = onPickPort)
                .padding(horizontal = Space.m),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(painterResource(R.drawable.ic_pin), null, Modifier.size(16.dp), tint = c.accent)
            Spacer(Modifier.width(6.dp))
            Text(state?.port?.name ?: "—", color = c.text, style = PhoneType.bodyStrong, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Accueil : lumière actuelle, prochain moment photo et heures bleue / dorée du jour. */
@Composable
private fun PhotoSummaryCard(state: TideUiState) {
    val c = LocalTidalColors.current
    val fmt = remember { TideFormat() }
    val port = state.port
    val info = rememberPhotoInfo(port, state.today)
    val sun = SkyCalculator.sun(state.now, port.latitude, port.longitude)
    val next = info.nextEvent(state.now)
    PhoneCard {
        SectionTitle(stringResource(R.string.menu_photo), R.drawable.ic_camera)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(14.dp).background(bandColor(SkyCalculator.band(sun.altitudeDeg)), RoundedCornerShape(7.dp)))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(bandName(SkyCalculator.band(sun.altitudeDeg))), color = c.text, fontSize = 17.sp, fontWeight = FontWeight.Medium)
        }
        if (next != null) {
            Text(
                stringResource(R.string.photo_next, stringResource(eventName(next.first)), fmt.time(next.second, port.timeZone)) +
                    " · " + stringResource(R.string.in_duration, fmt.countdown(Duration.between(state.now, next.second))).lowercase(),
                color = c.accentBright, fontSize = 15.sp,
            )
        }
        Spacer(Modifier.height(10.dp))
        LightTimelineWithHours(state, state.today, now = state.now)
        Spacer(Modifier.height(6.dp))
        val keep = setOf(R.string.row_blue_morning, R.string.row_golden_morning, R.string.row_golden_evening, R.string.row_blue_evening)
        photoRows(info, port, fmt).filter { it.label in keep }.forEach { InfoLine(stringResource(it.label), it.value) }
    }
}

/** Page Photo : tous les horaires de lumière d'un jour au choix. */
@Composable
private fun PhotoDayCard(state: TideUiState) {
    val c = LocalTidalColors.current
    val fmt = remember { TideFormat() }
    val port = state.port
    val zone = port.timeZone
    var offset by rememberSaveable { mutableIntStateOf(0) }
    val day = state.today.plusDays(offset.toLong())
    val info = rememberPhotoInfo(port, day)
    val sun = SkyCalculator.sun(state.now, port.latitude, port.longitude)
    PhoneCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { offset-- }) {
                Icon(painterResource(R.drawable.ic_chevron_left), stringResource(R.string.previous_day), tint = c.accent)
            }
            SlidingDayLabel(
                offset,
                when (offset) {
                    0 -> stringResource(R.string.today)
                    1 -> stringResource(R.string.tomorrow)
                    -1 -> stringResource(R.string.yesterday)
                    else -> fmt.dayLong(day.atStartOfDay(zone).toInstant().plusSeconds(43_200), zone)
                },
                Modifier.weight(1f),
            )
            IconButton(onClick = { offset++ }) {
                Icon(painterResource(R.drawable.ic_chevron_right), stringResource(R.string.next_day), tint = c.accent)
            }
        }
        LightTimelineWithHours(state, day, now = if (offset == 0) state.now else null)
        Spacer(Modifier.height(10.dp))
        photoRows(info, port, fmt).forEach { InfoLine(stringResource(it.label), it.value, highlight = it.highlight) }
        if (offset == 0) {
            HorizontalDivider(Modifier.padding(vertical = 10.dp), color = c.grid)
            Text(stringResource(R.string.photo_sun_position, fmt.degrees(sun.altitudeDeg), fmt.azimuth(sun.azimuthDeg)), color = c.text, fontSize = 15.sp)
        }
        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.photo_note), color = c.textMuted, fontSize = 12.sp)
    }
}

@Composable
private fun LightTimelineWithHours(state: TideUiState, day: LocalDate, now: Instant?) {
    val c = LocalTidalColors.current
    LightTimeline(state.port, day, now, Modifier.fillMaxWidth().height(22.dp), markerColor = if (c.isDark) Color.White else Brand.Night)
    Box(Modifier.fillMaxWidth().padding(top = 2.dp)) {
        listOf("0 h", "6 h", "12 h", "18 h", "24 h").forEachIndexed { i, h ->
            Text(h, color = c.textMuted, fontSize = 11.sp, modifier = Modifier.align(BiasAlignment(i / 2f - 1f, 0f)))
        }
    }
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
                RollingText(fmt.height(snap.heightM), c.text, 54.sp, FontWeight.Light)
                Text(
                    stringResource(if (next.type == TideType.HIGH) R.string.next_high else R.string.next_low) + " " + fmt.time(next.time, zone),
                    color = c.text, fontSize = 18.sp, fontWeight = FontWeight.Medium,
                )
                RollingText(stringResource(R.string.in_duration, fmt.countdown(snap.timeToNext())), c.accentBright, 15.sp)
            }
        }
        val coef = if (state.settings.showCoefficients) TideCalculator.dayCoefficient(state.today, zone, state.load.data!!.events) else null
        // Trois repères d'un coup d'œil : coefficient, lune, l'autre marée à venir.
        Row(Modifier.fillMaxWidth().padding(top = Space.m), horizontalArrangement = Arrangement.spacedBy(Space.s)) {
            if (coef != null) StatTile(stringResource(R.string.coef_short), "$coef", valueColor = if (coef >= 95) c.alert else c.text)
            StatTile(stringResource(R.string.moon_short), fmt.percent(state.moon.illumination), leading = {
                MoonGlyph(state.moon.elongationDeg, Modifier.size(18.dp), glow = false)
                Spacer(Modifier.width(6.dp))
            })
            val other = if (next.type == TideType.HIGH) snap.nextLow else snap.nextHigh
            if (other != null) {
                StatTile(stringResource(if (other.type == TideType.HIGH) R.string.pm_short else R.string.bm_short), fmt.time(other.time, zone))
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
            SlidingDayLabel(
                offset,
                when (offset) {
                    0 -> stringResource(R.string.today)
                    1 -> stringResource(R.string.tomorrow)
                    -1 -> stringResource(R.string.yesterday)
                    else -> fmt.dayLong(start.plusSeconds(43_200), zone)
                },
                Modifier.weight(1f),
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
        SectionTitle(stringResource(R.string.menu_upcoming), R.drawable.ic_list)
        var lastDay = ""
        events.forEach { e ->
            val dayLabel = when (e.time.atZone(zone).toLocalDate()) {
                state.today -> stringResource(R.string.today)
                state.today.plusDays(1) -> stringResource(R.string.tomorrow)
                else -> fmt.dayLong(e.time, zone)
            }
            if (dayLabel != lastDay) {
                if (lastDay.isNotEmpty()) HorizontalDivider(Modifier.padding(vertical = 6.dp), color = c.grid)
                Text(dayLabel.replaceFirstChar { it.uppercase() }, color = c.textMuted, style = PhoneType.callout.copy(fontWeight = FontWeight.Medium), modifier = Modifier.padding(vertical = 4.dp))
                lastDay = dayLabel
            }
            val high = e.type == TideType.HIGH
            Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painterResource(if (high) R.drawable.ic_tide_up else R.drawable.ic_tide_down), null,
                    Modifier.size(20.dp), tint = if (high) c.accentBright else c.textMuted,
                )
                Spacer(Modifier.width(Space.m))
                Text(fmt.time(e.time, zone), color = c.text, style = PhoneType.title.copy(fontFeatureSettings = "tnum"), modifier = Modifier.width(72.dp))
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
        SectionTitle(stringResource(R.string.menu_moon), R.drawable.ic_moon)
        Row(verticalAlignment = Alignment.CenterVertically) {
            MoonGlyph(moon.elongationDeg, Modifier.size(64.dp))
            Spacer(Modifier.width(14.dp))
            Column {
                Text(stringResource(phaseName(moon.phase)), color = c.text, fontSize = 17.sp, fontWeight = FontWeight.Medium)
                Text(stringResource(R.string.moon_illumination, fmt.percent(moon.illumination)), color = c.textMuted, fontSize = 14.sp)
            }
        }
        Spacer(Modifier.height(8.dp))
        val port = state.port
        val sky = SkyCalculator.moon(state.now, port.latitude, port.longitude)
        moonRows(rememberPhotoInfo(port, state.today), port, fmt).forEach { InfoLine(stringResource(it.label), it.value) }
        InfoLine(stringResource(R.string.moon_age), stringResource(R.string.days_value, fmt.decimal1(moon.ageDays)))
        InfoLine(stringResource(R.string.next_full_moon), fmt.dayShort(moon.nextFullMoon, zone))
        InfoLine(stringResource(R.string.next_last_quarter), fmt.dayShort(moon.nextLastQuarter, zone))
        InfoLine(stringResource(R.string.next_new_moon), fmt.dayShort(moon.nextNewMoon, zone))
        InfoLine(stringResource(R.string.next_first_quarter), fmt.dayShort(moon.nextFirstQuarter, zone))
        InfoLine(stringResource(R.string.sunrise), state.sun.sunrise?.let { fmt.time(it, zone) } ?: "—")
        InfoLine(stringResource(R.string.sunset), state.sun.sunset?.let { fmt.time(it, zone) } ?: "—")
        Spacer(Modifier.height(6.dp))
        Text(stringResource(R.string.photo_moon_position, fmt.degrees(sky.altitudeDeg), fmt.azimuth(sky.azimuthDeg)), color = c.textMuted, fontSize = 13.sp)
    }
}

/** Réglages, carte 1 : port principal et organisation de l'accueil (ex-entrées du menu). */
@Composable
private fun PortSettingsCard(state: TideUiState?, onPickPort: () -> Unit, onOrganize: () -> Unit) {
    PhoneCard(padding = Space.l) {
        SectionTitle(stringResource(R.string.main_port), R.drawable.ic_pin)
        NavRow(
            R.drawable.ic_pin, state?.port?.name ?: stringResource(R.string.change_port),
            subtitle = state?.let { s -> s.load.data?.sourceStationName?.let { stringResource(R.string.station) + " : " + it } ?: s.port.zone },
            onClick = onPickPort,
        )
        NavRow(R.drawable.ic_list, stringResource(R.string.organize_home), stringResource(R.string.organize_home_desc), onClick = onOrganize)
    }
}

@Composable
private fun DisplaySettingsCard(vm: SettingsViewModel) {
    val s by vm.settings.collectAsStateWithLifecycle()
    PhoneCard(padding = Space.l) {
        SectionTitle(stringResource(R.string.display), R.drawable.ic_settings)
        SwitchLine(stringResource(R.string.dark_theme), s.darkTheme, vm::setDarkTheme)
        SwitchLine(stringResource(R.string.show_coefficients), s.showCoefficients, vm::setShowCoefficients)
    }
}

@Composable
private fun AlertSettingsCard(vm: SettingsViewModel) {
    val c = LocalTidalColors.current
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
    PhoneCard(padding = Space.l) {
        SectionTitle(stringResource(R.string.alerts), R.drawable.ic_tide_up)
        SwitchLine(stringResource(R.string.alert_high), s.alertHigh) { alert(vm::setAlertHigh, it) }
        if (s.alertHigh) ChoiceLine(stringResource(R.string.alert_lead), leadText(s.alertHighLeadMin), vm::cycleHighLead)
        SwitchLine(stringResource(R.string.alert_low), s.alertLow) { alert(vm::setAlertLow, it) }
        if (s.alertLow) ChoiceLine(stringResource(R.string.alert_lead), leadText(s.alertLowLeadMin), vm::cycleLowLead)
        if (s.showCoefficients) {
            SwitchLine(stringResource(R.string.alert_coef), s.alertCoef) { alert(vm::setAlertCoef, it) }
            if (s.alertCoef) {
                Row(Modifier.fillMaxWidth().padding(start = Space.l), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.alert_coef_threshold), color = c.textMuted, style = PhoneType.callout, modifier = Modifier.weight(1f))
                    Stepper(s.coefThreshold, onMinus = { vm.changeCoefThreshold(-5) }, onPlus = { vm.changeCoefThreshold(5) })
                }
                ChoiceLine(stringResource(R.string.alert_hour), stringResource(R.string.hour_value, s.coefAlertHour), vm::cycleCoefHour)
            }
        }
        SwitchLine(stringResource(R.string.alert_daily), s.alertDaily) { alert(vm::setAlertDaily, it) }
        if (s.alertDaily) ChoiceLine(stringResource(R.string.alert_daily_hour), stringResource(R.string.hour_value, s.dailyHour), vm::cycleDailyHour)
        SwitchLine(stringResource(R.string.quiet_night), s.quietNight, vm::setQuietNight)
        if (s.quietNight) Text(stringResource(R.string.quiet_night_desc), color = c.textMuted, style = PhoneType.caption)
        Spacer(Modifier.height(Space.s))
        Text(stringResource(R.string.alerts_note), color = c.textMuted, style = PhoneType.caption)
    }
}

/** Seuil réglable : boutons − / + ronds de part et d'autre de la valeur. */
@Composable
private fun Stepper(value: Int, onMinus: () -> Unit, onPlus: () -> Unit) {
    val c = LocalTidalColors.current
    Row(
        Modifier.clip(RoundedCornerShape(Radius.pill)).background(c.surfaceHigh.copy(alpha = if (c.isDark) 0.6f else 1f)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onMinus) { Text("−", color = c.accent, fontSize = 20.sp) }
        Text("$value", color = c.text, style = PhoneType.headline.copy(fontFeatureSettings = "tnum"))
        IconButton(onClick = onPlus) { Text("+", color = c.accent, fontSize = 20.sp) }
    }
}

@Composable
private fun AboutCard(state: TideUiState?) {
    val c = LocalTidalColors.current
    val fmt = remember { TideFormat() }
    PhoneCard(padding = Space.l) {
        SectionTitle(stringResource(R.string.about))
        InfoLine(stringResource(R.string.version), BuildConfig.VERSION_NAME)
        UpdateBanner(showIdle = true)
        val uri = LocalUriHandler.current
        TextButton(onClick = { runCatching { uri.openUri(RELEASES_URL) } }) {
            Text(stringResource(R.string.version_history), color = c.accent, style = PhoneType.bodyStrong)
        }
        Spacer(Modifier.height(Space.s))
        Text(stringResource(R.string.source_note), color = c.textMuted, style = PhoneType.caption)
        Spacer(Modifier.height(Space.xs))
        Text(stringResource(R.string.coef_note), color = c.textMuted, style = PhoneType.caption)
        state?.load?.data?.let { d ->
            Spacer(Modifier.height(Space.xs))
            Text(stringResource(R.string.last_update, fmt.dayShort(d.fetchedAt, state.port.timeZone), fmt.time(d.fetchedAt, state.port.timeZone)), color = c.textMuted, style = PhoneType.caption)
        }
    }
}

/** Réglage à valeurs prédéfinies : un appui passe à la valeur suivante. */
@Composable
private fun ChoiceLine(label: String, value: String, onClick: () -> Unit) {
    val c = LocalTidalColors.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = Space.touch).clip(RoundedCornerShape(Radius.control)).clickable(onClick = onClick).padding(start = Space.l),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = c.textMuted, style = PhoneType.callout, modifier = Modifier.weight(1f))
        Text(value, color = c.accent, style = PhoneType.bodyStrong)
        Icon(painterResource(R.drawable.ic_chevron_right), null, Modifier.size(18.dp), tint = c.accent)
    }
}

@Composable
private fun SwitchLine(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val c = LocalTidalColors.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).toggleable(checked, role = Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = c.text, style = PhoneType.body, modifier = Modifier.weight(1f))
        // Le Switch suit la ligne entière (toggleable) : une seule cible pour TalkBack.
        Switch(checked, null, colors = SwitchDefaults.colors(checkedTrackColor = c.accent, checkedThumbColor = Color.White))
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

/**
 * Choix du port, en feuille glissée depuis le bas : recherche, port le plus proche (GPS facultatif),
 * favoris (étoile), puis tous les ports.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PortPicker(vm: PortsViewModel, onDismiss: () -> Unit) {
    val c: TidalColors = LocalTidalColors.current
    val ui by vm.state.collectAsStateWithLifecycle()
    val locate by vm.locate.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf(ui.query) }
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) vm.locateNearest()
    }
    LaunchedEffect(Unit) { vm.resetLocate() }
    fun pick(p: Port) {
        val target = if (p.dataAvailable) p else p.alternativeId?.let { PortCatalog.byId(it) } ?: return
        vm.select(target)
        scope.launch { sheet.hide() }.invokeOnCompletion { onDismiss() }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss, sheetState = sheet, containerColor = c.surface,
        shape = RoundedCornerShape(topStart = Radius.card, topEnd = Radius.card),
    ) {
        Column(Modifier.padding(horizontal = Space.l)) {
            Text(stringResource(R.string.menu_ports), color = c.text, style = PhoneType.title)
            Spacer(Modifier.height(Space.m))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it; vm.setQuery(it) },
                placeholder = { Text(stringResource(R.string.search_hint)) },
                leadingIcon = { Icon(painterResource(R.drawable.ic_search), null, Modifier.size(20.dp), tint = c.textMuted) },
                trailingIcon = if (query.isNotEmpty()) {
                    { IconButton(onClick = { query = ""; vm.setQuery("") }) { Icon(painterResource(R.drawable.ic_close), stringResource(R.string.clear_search), tint = c.textMuted) } }
                } else null,
                singleLine = true,
                shape = RoundedCornerShape(Radius.control),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(Space.s))
            NavRow(
                R.drawable.ic_pin, stringResource(R.string.nearest_port),
                subtitle = when (val l = locate) {
                    LocateState.Searching -> stringResource(R.string.locating)
                    LocateState.Unavailable -> stringResource(R.string.location_unavailable)
                    is LocateState.Found -> l.port.name + " · " + stringResource(R.string.distance_km, l.distanceKm.toInt()).lowercase()
                    else -> null
                },
                onClick = {
                    when (val l = locate) {
                        is LocateState.Found -> pick(l.port)
                        else -> if (vm.hasLocationPermission()) vm.locateNearest() else permission.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                    }
                },
            )
        }
        LazyColumn(Modifier.fillMaxWidth().heightIn(max = 520.dp), contentPadding = PaddingValues(start = Space.l, end = Space.l, bottom = Space.xxl)) {
            if (query.isEmpty() && ui.favorites.isNotEmpty()) {
                item(key = "fav_title") { ListLabel(stringResource(R.string.favorites)) }
                items(ui.favorites, key = { "fav_" + it.id }) { p -> PortLine(p, p.id == ui.selectedId, favorite = true, onStar = { vm.toggleFavorite(p) }) { pick(p) } }
                item(key = "all_title") { ListLabel(stringResource(R.string.all_ports)) }
            }
            items(ui.results, key = { it.id }) { p ->
                PortLine(p, p.id == ui.selectedId, favorite = p.id in ui.favoriteIds, onStar = { vm.toggleFavorite(p) }) { pick(p) }
            }
            if (ui.results.isEmpty()) item { Text(stringResource(R.string.no_result), color = c.textMuted, modifier = Modifier.padding(Space.s)) }
        }
    }
}

@Composable
private fun ListLabel(text: String) {
    Text(text.uppercase(), color = LocalTidalColors.current.accent, style = PhoneType.overline, modifier = Modifier.padding(top = Space.l, bottom = Space.xs))
}

@Composable
private fun PortLine(p: Port, selected: Boolean, favorite: Boolean, onStar: () -> Unit, onClick: () -> Unit) {
    val c = LocalTidalColors.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(RoundedCornerShape(Radius.control))
            .background(if (selected) c.accent.copy(alpha = 0.12f) else Color.Transparent)
            .clickable(onClick = onClick).padding(start = Space.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(vertical = Space.s)) {
            Text(p.name, color = if (p.dataAvailable) c.text else c.textMuted, style = PhoneType.bodyStrong)
            Text(
                if (p.dataAvailable) p.zone
                else p.alternativeId?.let { PortCatalog.byId(it) }?.let { stringResource(R.string.use_alternative, it.name) } ?: stringResource(R.string.no_station_short),
                color = c.textMuted, style = PhoneType.callout,
            )
        }
        if (selected) Icon(painterResource(R.drawable.ic_pin), null, Modifier.size(16.dp), tint = c.accent)
        if (p.dataAvailable) {
            IconButton(onClick = onStar) {
                Icon(
                    painterResource(if (favorite) R.drawable.ic_star else R.drawable.ic_star_outline),
                    stringResource(if (favorite) R.string.remove_favorite else R.string.add_favorite),
                    tint = if (favorite) c.alert else c.textMuted,
                )
            }
        }
    }
}
