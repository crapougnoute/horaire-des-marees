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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.zIndex
import androidx.compose.runtime.key
import kotlin.math.roundToInt
import androidx.compose.runtime.produceState
import com.tidalwatch.data.astro.OnlineAstro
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
import com.tidalwatch.ui.theme.AppTheme
import com.tidalwatch.ui.screens.placeLabel
import com.tidalwatch.data.weather.WeatherRepository
import com.tidalwatch.ui.DialInfo
import com.tidalwatch.ui.chosen
import com.tidalwatch.ui.dialTile
import com.tidalwatch.ui.temp
import com.tidalwatch.ui.components.WeatherGlyph
import com.tidalwatch.ui.theme.Brand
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
fun PhoneTheme(dark: Boolean, reduceMotion: Boolean, theme: AppTheme = AppTheme.OCEAN, content: @Composable () -> Unit) {
    val c = theme.colors(dark)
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
    WEATHER(R.string.block_weather),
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
 * toucher l'onglet déjà ouvert remonte en haut de la page ; « retour » ferme une sous-page puis ramène à l'accueil.
 * Transitions : glissement latéral dans le sens de l'onglet choisi, « push » plein écran pour une sous-page.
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
    var page by rememberSaveable { mutableStateOf(if (startOrganizing) PhonePage.SETTINGS else startPage) }
    // Sous-page « Organiser l'accueil » des Réglages.
    var organize by rememberSaveable { mutableStateOf(startOrganizing) }
    val scope = rememberCoroutineScope()
    val tabs = rememberSaveableStateHolder()
    val lists = PhonePage.entries.associateWith { rememberLazyListState() }

    fun open(p: PhonePage) {
        when {
            p == page && organize -> organize = false
            // Onglet déjà ouvert : retour en haut (comportement iOS), sans recharger la page.
            p == page -> scope.launch { if (reduce) lists.getValue(p).scrollToItem(0) else lists.getValue(p).animateScrollToItem(0) }
            else -> { page = p; organize = false }
        }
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
                Header(
                    if (organize) R.string.organize_home else page.title, state,
                    onPickPort = { pickPort = true },
                    onBack = if (organize) ({ organize = false }) else null,
                )
                AnimatedContent(
                    targetState = page to organize,
                    transitionSpec = {
                        val (fromPage, fromSub) = initialState
                        val (toPage, toSub) = targetState
                        val slow = tween<IntOffset>(340, easing = FastOutSlowInEasing)
                        when {
                            reduce -> EnterTransition.None togetherWith ExitTransition.None
                            // Sous-page : arrive de la droite par-dessus la page, repart vers la droite.
                            fromPage == toPage && toSub && !fromSub ->
                                (slideInHorizontally(slow) { it } + fadeIn(tween(200))) togetherWith
                                    (slideOutHorizontally(slow) { -it / 4 } + fadeOut(tween(260)))
                            fromPage == toPage ->
                                (slideInHorizontally(slow) { -it / 4 } + fadeIn(tween(260))) togetherWith
                                    (slideOutHorizontally(slow) { it } + fadeOut(tween(200)))
                            else -> {
                                val dir = if (toPage.ordinal > fromPage.ordinal) 1 else -1
                                (slideInHorizontally(slow) { dir * it / 6 } + fadeIn(tween(240, delayMillis = 40))) togetherWith
                                    (slideOutHorizontally(slow) { -dir * it / 6 } + fadeOut(tween(160)))
                            }
                        }.using(SizeTransform(clip = false))
                    },
                    label = "screen",
                ) { (p, sub) ->
                    tabs.SaveableStateProvider(p.name + if (sub) "/organize" else "") {
                        PageList(
                            p, sub, state, settingsVm, if (sub) rememberLazyListState() else lists.getValue(p),
                            bottom = insets.calculateBottomPadding(),
                            onOrganize = { organize = it },
                            onPickPort = { pickPort = true },
                        )
                    }
                }
            }
        }
    }
    if (pickPort) PortPicker(portsVm, onDismiss = { pickPort = false })
}

/** Contenu défilant d'un onglet (ou de la sous-page « Organiser l'accueil » si [organize]). */
@Composable
private fun PageList(
    page: PhonePage,
    organize: Boolean,
    state: TideUiState?,
    settingsVm: SettingsViewModel,
    list: LazyListState,
    bottom: Dp,
    onOrganize: (Boolean) -> Unit,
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
        if (organize) {
            card("organize", 0) {
                OrganizeCard(
                    HomeBlock.ordered(settings.homeOrder), HomeBlock.hidden(settings.homeHidden), onDone = { onOrganize(false) },
                    onChange = { order, h -> settingsVm.setHomeLayout(order.map(HomeBlock::name), h.map(HomeBlock::name).toSet()) },
                )
            }
            card("dial", 1) { DialOrganizeCard(state, settingsVm) }
            return@LazyColumn
        }
        when (page) {
            PhonePage.HOME -> if (state != null) {
                val hidden = HomeBlock.hidden(settings.homeHidden)
                val visible = HomeBlock.ordered(settings.homeOrder).filter { it !in hidden }
                if (visible.isEmpty()) card("empty", 0) { PhoneCard { Text(stringResource(R.string.home_empty), color = c.textMuted, style = PhoneType.body) } }
                visible.forEachIndexed { i, b -> card(b.name, i) { HomeBlockContent(b, state, settingsVm) } }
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
                card("port", 0) {
                    var picking by rememberSaveable { mutableStateOf(false) }
                    PortSettingsCard(state, onPickPort, onOrganize = { onOrganize(true) }, onPickWeather = { picking = true })
                    if (picking) WeatherPlaceDialog(state, settingsVm) { picking = false }
                }
                card("display", 1) { DisplaySettingsCard(settingsVm) }
                card("alerts", 2) { AlertSettingsCard(settingsVm) }
                card("about", 3) { AboutCard(state) }
            }
        }
    }
}

@Composable
private fun HomeBlockContent(b: HomeBlock, state: TideUiState, settingsVm: SettingsViewModel) {
    when (b) {
        HomeBlock.TIDE_NOW -> HeroCard(state)
        HomeBlock.WEATHER -> WeatherCard(state, settingsVm)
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
 * « Organiser l'accueil » (sous-page des Réglages) : glisser la poignée (ou appui long sur la ligne) pour
 * changer l'ordre, croix pour retirer un bloc, « + » pour en ajouter un. Ordre et choix mémorisés.
 * Pour TalkBack, chaque ligne propose aussi « monter » / « descendre ».
 */
@Composable
private fun OrganizeCard(
    blocks: List<HomeBlock>,
    hidden: Set<HomeBlock>,
    onDone: () -> Unit,
    onChange: (order: List<HomeBlock>, hidden: Set<HomeBlock>) -> Unit,
) {
    val c = LocalTidalColors.current
    val haptic = LocalHapticFeedback.current
    val available = blocks.filter { it in hidden }
    // Ordre affiché pendant le glisser : enregistré au lâcher seulement (une seule écriture).
    var order by remember(blocks, hidden) { mutableStateOf(blocks.filter { it !in hidden }) }
    var dragged by remember { mutableStateOf<HomeBlock?>(null) }
    var dragY by remember { mutableFloatStateOf(0f) }
    val rowPx = with(LocalDensity.current) { 60.dp.toPx() }
    fun commit() = onChange(order + available, hidden)
    fun move(b: HomeBlock, to: Int) {
        val from = order.indexOf(b)
        if (to != from && to in order.indices) order = order.toMutableList().apply { add(to, removeAt(from)) }
    }
    PhoneCard {
        SectionTitle(stringResource(R.string.home_on), R.drawable.ic_home)
        Text(stringResource(R.string.organize_hint), color = c.textMuted, style = PhoneType.callout)
        Spacer(Modifier.height(Space.s))
        order.forEach { b ->
            key(b) {
                val name = stringResource(b.title)
                val isDragged = b == dragged
                val lift by animateFloatAsState(if (isDragged) 1f else 0f, label = "lift")
                // Poignée : glisser direct ; reste de la ligne : appui long puis glisser.
                fun dragOn(longPress: Boolean) = Modifier.pointerInput(b, hidden, longPress) {
                    val start: (Offset) -> Unit = { dragged = b; dragY = 0f; haptic.performHapticFeedback(HapticFeedbackType.LongPress) }
                    val end: () -> Unit = { dragged = null; dragY = 0f; commit() }
                    val onDrag: (PointerInputChange, Offset) -> Unit = { change, amount ->
                        change.consume()
                        dragY += amount.y
                        val from = order.indexOf(b)
                        val to = (from + (dragY / rowPx).roundToInt()).coerceIn(0, order.lastIndex)
                        if (to != from) {
                            move(b, to)
                            dragY -= (to - from) * rowPx
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                    }
                    if (longPress) detectDragGesturesAfterLongPress(onDragStart = start, onDragEnd = end, onDragCancel = end, onDrag = onDrag)
                    else detectDragGestures(onDragStart = start, onDragEnd = end, onDragCancel = end, onDrag = onDrag)
                }
                val up = stringResource(R.string.move_up, name)
                val down = stringResource(R.string.move_down, name)
                Row(
                    Modifier.fillMaxWidth().height(60.dp)
                        .zIndex(if (isDragged) 1f else 0f)
                        .then(if (isDragged) Modifier else Modifier.animateContentSize())
                        .graphicsLayer {
                            translationY = if (isDragged) dragY else 0f
                            val sc = 1f + 0.03f * lift
                            scaleX = sc; scaleY = sc
                            shadowElevation = 12.dp.toPx() * lift
                            shape = RoundedCornerShape(Radius.control)
                            clip = lift > 0f
                        }
                        .background(c.surfaceHigh.copy(alpha = 0.9f * lift), RoundedCornerShape(Radius.control))
                        .then(dragOn(longPress = true))
                        .semantics {
                            customActions = listOf(
                                CustomAccessibilityAction(up) { move(b, order.indexOf(b) - 1); commit(); true },
                                CustomAccessibilityAction(down) { move(b, order.indexOf(b) + 1); commit(); true },
                            )
                        },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        painterResource(R.drawable.ic_drag), null,
                        Modifier.padding(horizontal = Space.s).size(24.dp).then(dragOn(longPress = false)), tint = if (isDragged) c.accent else c.textMuted,
                    )
                    Text(name, color = c.text, style = PhoneType.bodyStrong, modifier = Modifier.weight(1f))
                    IconButton(onClick = { onChange(blocks, hidden + b) }) {
                        Icon(painterResource(R.drawable.ic_close), stringResource(R.string.home_remove, name), tint = c.alert)
                    }
                }
            }
        }
        Spacer(Modifier.height(Space.l))
        SectionTitle(stringResource(R.string.home_add), R.drawable.ic_add)
        if (available.isEmpty()) {
            Text(stringResource(R.string.home_all_added), color = c.textMuted, style = PhoneType.callout, modifier = Modifier.padding(vertical = Space.s))
        }
        available.forEach { b ->
            key(b) {
                val name = stringResource(b.title)
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 52.dp).pressScale().clip(RoundedCornerShape(Radius.control))
                        .clickable { onChange(order + b + (available - b), hidden - b) }.padding(start = Space.s),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(name, color = c.textMuted, style = PhoneType.body, modifier = Modifier.weight(1f))
                    Icon(painterResource(R.drawable.ic_add), stringResource(R.string.home_add_block, name), Modifier.padding(Space.m), tint = c.accent)
                }
            }
        }
        Spacer(Modifier.height(Space.s))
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

/** En-tête façon iOS : date du jour, grand titre de la page, retour (sous-page) et pastille du port (touchée = changer de port). */
@Composable
private fun Header(title: Int, state: TideUiState?, onPickPort: () -> Unit, onBack: (() -> Unit)?) {
    val c = LocalTidalColors.current
    val fmt = remember { TideFormat() }
    Row(
        Modifier.fillMaxWidth().padding(start = if (onBack != null) Space.xs else Space.xl, end = Space.m, top = Space.m, bottom = Space.s),
        verticalAlignment = Alignment.Bottom,
    ) {
        AnimatedVisibility(onBack != null, enter = fadeIn() + expandHorizontally(), exit = fadeOut() + shrinkHorizontally()) {
            IconButton(onClick = { onBack?.invoke() }) {
                Icon(painterResource(R.drawable.ic_chevron_left), stringResource(R.string.back), tint = c.accent)
            }
        }
        Column(Modifier.weight(1f)) {
            if (state != null) {
                Text(fmt.dayLong(state.now, state.port.timeZone).uppercase(), color = c.textMuted, style = PhoneType.overline, maxLines = 1)
            }
            // Une seule ligne : un titre long rétrécit au lieu de passer sur deux lignes et chevaucher le contenu.
            FitText(stringResource(title), c.text, PhoneType.largeTitle.copy(fontWeight = FontWeight.Bold), Modifier.semantics { heading() })
        }
        Row(
            Modifier.padding(bottom = 2.dp).heightIn(min = 40.dp).widthIn(max = 170.dp)
                .pressScale()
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
    // Date choisie au calendrier : heures officielles en ligne si possible (sinon calcul local).
    LaunchedEffect(port.id, day) { OnlineAstro.ensure(port, day) }
    val info = rememberPhotoInfo(port, day)
    val sun = SkyCalculator.sun(state.now, port.latitude, port.longitude)
    PhoneCard {
        DayNavigator(state.today, offset, zone) { offset = it }
        LightTimelineWithHours(state, day, now = if (offset == 0) state.now else null)
        Spacer(Modifier.height(10.dp))
        photoRows(info, port, fmt).forEach { InfoLine(stringResource(it.label), it.value, highlight = it.highlight, dot = it.band?.let(::bandColor)) }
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
    LightTimeline(state.port, day, now, Modifier.fillMaxWidth(), markerColor = if (c.isDark) Color.White else Brand.Night, barHeight = 26.dp)
}

@Composable
internal fun HeroCard(state: TideUiState) {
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
        val weather by WeatherRepository.state.collectAsStateWithLifecycle()
        val report = weather.report
        val center = chosen(state.settings.dialCenter, DialInfo.CENTER, DialInfo.DEFAULT_CENTER)
        Box(Modifier.fillMaxWidth().heightIn(max = 340.dp).aspectRatio(1f).align(Alignment.CenterHorizontally), contentAlignment = Alignment.Center) {
            if (state.settings.dialRing) TideClock(
                snap.previous.type, snap.cycleProgress.toFloat(), Modifier.fillMaxSize(),
                pmLabel = stringResource(R.string.pm_short), bmLabel = stringResource(R.string.bm_short),
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                center.forEach { info ->
                    when (info) {
                        DialInfo.TREND -> Text(
                            stringResource(if (rising) R.string.tide_rising else R.string.tide_falling).uppercase(),
                            color = c.accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.2.sp,
                        )
                        DialInfo.HEIGHT -> RollingText(fmt.height(snap.heightM), c.text, 54.sp, FontWeight.Light)
                        DialInfo.NEXT_TIDE -> Text(
                            stringResource(if (next.type == TideType.HIGH) R.string.next_high else R.string.next_low) + " " + fmt.time(next.time, zone),
                            color = c.text, fontSize = 18.sp, fontWeight = FontWeight.Medium,
                        )
                        DialInfo.COUNTDOWN -> RollingText(stringResource(R.string.in_duration, fmt.countdown(snap.timeToNext())), c.accentBright, 15.sp)
                        DialInfo.WEATHER_LINE -> if (report != null) Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                            WeatherGlyph(report.current.kind, Modifier.size(22.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("${temp(report.current.temperatureC)} · ${report.current.kind.label}", color = c.text, fontSize = 15.sp)
                        }
                        else -> Unit
                    }
                }
            }
        }
        // Pastilles choisies dans « Organiser l'accueil » (coefficient, lune, marée suivante… par défaut).
        val tiles = chosen(state.settings.dialTiles, DialInfo.TILES, DialInfo.DEFAULT_TILES).mapNotNull { dialTile(it, state, report, fmt) }
        // 4 pastilles : deux lignes de deux, pour que rien ne soit coupé.
        val shown = tiles.take(DialInfo.MAX_TILES)
        shown.chunked(if (shown.size > 3) 2 else 3).forEach { line -> Row(Modifier.fillMaxWidth().padding(top = Space.s), horizontalArrangement = Arrangement.spacedBy(Space.s)) {
            line.forEach { t ->
                when (t.info) {
                    DialInfo.MOON -> StatTile(stringResource(R.string.moon_short), t.value, leading = {
                        MoonGlyph(state.moon.elongationDeg, Modifier.size(18.dp), glow = false)
                        Spacer(Modifier.width(6.dp))
                    })
                    DialInfo.WEATHER -> StatTile(t.label, t.value, leading = {
                        report?.let { WeatherGlyph(it.current.kind, Modifier.size(20.dp)) }
                        Spacer(Modifier.width(4.dp))
                    })
                    else -> StatTile(t.label, t.value, valueColor = if (t.alert) c.alert else c.text)
                }
            }
        } }
    }
}

/**
 * Courbe d'un jour au choix : flèches ou calendrier (toute année). Hors de la période déjà calculée,
 * la journée est calculée à la demande (prédiction harmonique locale, quelques millisecondes).
 */
@Composable
private fun ChartCard(state: TideUiState) {
    val c = LocalTidalColors.current
    val fmt = remember { TideFormat() }
    val data = state.load.data ?: return
    val zone = state.port.timeZone
    val provider = LocalContext.current.appContainer.provider
    var offset by rememberSaveable { mutableIntStateOf(0) }
    val days = remember(data) { TideCalculator.availableDays(zone, data.events) }
    val day = state.today.plusDays(offset.toLong())
    val start = day.atStartOfDay(zone).toInstant()
    val end = day.plusDays(1).atStartOfDay(zone).toInstant()
    // Jour strictement à l'intérieur des données : la courbe a ses extrema voisins.
    val inRange = days.size > 2 && day > days.first() && day < days.last()
    val dayData by produceState(if (inRange) data else null, day, data) {
        value = if (inRange) data else runCatching { provider.fetch(state.port, start.minus(Duration.ofHours(12)), Duration.ofHours(48)) }.getOrNull()
    }
    val points = remember(day, dayData) { dayData?.let { TideCalculator.curveOn(day, zone, it) }.orEmpty() }
    PhoneCard {
        DayNavigator(state.today, offset, zone) { offset = it }
        val d = dayData
        if (d == null) {
            Box(Modifier.fillMaxWidth().height(190.dp))
        } else {
            TideCurve(
                points = points, events = d.events, start = start, end = end,
                now = if (offset == 0) state.now else null, zone = zone,
                modifier = Modifier.fillMaxWidth().height(190.dp),
                showLabels = true, showHourTicks = true, animationKey = day,
            )
            // Récapitulatif du jour choisi (utile pour une date lointaine).
            val dayEvents = TideCalculator.eventsOn(day, zone, d.events)
            if (offset != 0 && dayEvents.isNotEmpty()) {
                Spacer(Modifier.height(Space.s))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                    dayEvents.take(4).forEach { e ->
                        StatTile(
                            stringResource(if (e.type == TideType.HIGH) R.string.pm_short else R.string.bm_short),
                            fmt.time(e.time, zone),
                            valueColor = if (e.type == TideType.HIGH) c.accentBright else c.text,
                        )
                    }
                }
                val coef = if (state.settings.showCoefficients) TideCalculator.dayCoefficient(day, zone, d.events) else null
                if (coef != null) InfoLine(stringResource(R.string.coef_short), "$coef", highlight = coef >= 95)
            }
        }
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
private fun PortSettingsCard(state: TideUiState?, onPickPort: () -> Unit, onOrganize: () -> Unit, onPickWeather: () -> Unit) {
    PhoneCard(padding = Space.l) {
        SectionTitle(stringResource(R.string.main_port), R.drawable.ic_pin)
        NavRow(
            R.drawable.ic_pin, state?.port?.name ?: stringResource(R.string.change_port),
            subtitle = state?.let { s -> s.load.data?.sourceStationName?.let { stringResource(R.string.station) + " : " + it } ?: s.port.zone },
            onClick = onPickPort,
        )
        NavRow(R.drawable.ic_list, stringResource(R.string.organize_home), stringResource(R.string.organize_home_desc), onClick = onOrganize)
        NavRow(R.drawable.ic_weather, "Lieu de la météo", placeLabel(state), onClick = onPickWeather)
    }
}

@Composable
private fun DisplaySettingsCard(vm: SettingsViewModel) {
    val s by vm.settings.collectAsStateWithLifecycle()
    PhoneCard(padding = Space.l) {
        SectionTitle(stringResource(R.string.display), R.drawable.ic_settings)
        SwitchLine(stringResource(R.string.dark_theme), s.darkTheme, vm::setDarkTheme)
        SwitchLine(stringResource(R.string.show_coefficients), s.showCoefficients, vm::setShowCoefficients)
        ThemePicker(AppTheme.of(s.theme), onSelect = { vm.setTheme(it.name) })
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
        if (s.alertHigh) LeadLine(s.alertHighLeadMin, vm::setHighLead)
        SwitchLine(stringResource(R.string.alert_low), s.alertLow) { alert(vm::setAlertLow, it) }
        if (s.alertLow) LeadLine(s.alertLowLeadMin, vm::setLowLead)
        if (s.showCoefficients) {
            SwitchLine(stringResource(R.string.alert_coef), s.alertCoef) { alert(vm::setAlertCoef, it) }
            if (s.alertCoef) {
                Row(Modifier.fillMaxWidth().padding(start = Space.l), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.alert_coef_threshold), color = c.textMuted, style = PhoneType.callout, modifier = Modifier.weight(1f))
                    Stepper(s.coefThreshold, onMinus = { vm.changeCoefThreshold(-5) }, onPlus = { vm.changeCoefThreshold(5) })
                }
                HourLine(stringResource(R.string.alert_hour), s.coefAlertHour, vm::setCoefHour)
            }
        }
        SwitchLine(stringResource(R.string.alert_daily), s.alertDaily) { alert(vm::setAlertDaily, it) }
        if (s.alertDaily) HourLine(stringResource(R.string.alert_daily_hour), s.dailyHour, vm::setDailyHour)
        SwitchLine(stringResource(R.string.quiet_night), s.quietNight, vm::setQuietNight)
        if (s.quietNight) Text(stringResource(R.string.quiet_night_desc), color = c.textMuted, style = PhoneType.caption)
        Spacer(Modifier.height(Space.s))
        Text(stringResource(R.string.alerts_note), color = c.textMuted, style = PhoneType.caption)
    }
}

/** Seuil réglable : boutons − / + ronds de part et d'autre de la valeur (ou d'un contenu sur mesure). */
@Composable
private fun Stepper(value: Int?, onMinus: () -> Unit, onPlus: () -> Unit, content: (@Composable () -> Unit)? = null) {
    val c = LocalTidalColors.current
    Row(
        Modifier.clip(RoundedCornerShape(Radius.pill)).background(c.surfaceHigh.copy(alpha = if (c.isDark) 0.6f else 1f)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onMinus) { Text("−", color = c.accent, fontSize = 20.sp) }
        if (content != null) content() else RollingText("$value", c.text, PhoneType.headline.fontSize, FontWeight.SemiBold)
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

/** Délai d'alerte : un appui ouvre la fenêtre de réglage (0 à 6 h, par pas de 5 min). */
@Composable
private fun LeadLine(value: Int, onSet: (Int) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    val label = stringResource(R.string.alert_lead)
    ChoiceLine(label, leadText(value)) { open = true }
    if (open) ValueDialog(label, value, 0..SettingsViewModel.MAX_LEAD, step = 5, presets = SettingsViewModel.LEADS, text = { leadText(it) },
        onDismiss = { open = false }, onConfirm = { onSet(it); open = false })
}

/** Heure d'une alerte quotidienne : un appui ouvre la fenêtre de réglage (0 h à 23 h). */
@Composable
private fun HourLine(label: String, value: Int, onSet: (Int) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    ChoiceLine(label, stringResource(R.string.hour_value, value)) { open = true }
    if (open) ValueDialog(label, value, 0..23, step = 1, presets = SettingsViewModel.HOURS, text = { stringResource(R.string.hour_value, it) },
        onDismiss = { open = false }, onConfirm = { onSet(it); open = false })
}

/** Fenêtre de réglage d'une valeur : grande valeur animée, curseur, boutons − / + et raccourcis. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ValueDialog(
    title: String,
    initial: Int,
    range: IntRange,
    step: Int,
    presets: List<Int>,
    text: @Composable (Int) -> String,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit,
) {
    val c = LocalTidalColors.current
    var v by rememberSaveable { mutableIntStateOf(initial.coerceIn(range)) }
    fun set(x: Int) { v = x.coerceIn(range) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surface,
        shape = RoundedCornerShape(Radius.card),
        title = { Text(title, color = c.text, style = PhoneType.title) },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Stepper(null, onMinus = { set(v - step) }, onPlus = { set(v + step) }) {
                        RollingText(text(v), c.accent, 26.sp, FontWeight.SemiBold, Modifier.widthIn(min = 150.dp))
                    }
                }
                Spacer(Modifier.height(Space.m))
                Slider(
                    value = v.toFloat(),
                    onValueChange = { set((it / step).roundToInt() * step) },
                    valueRange = range.first.toFloat()..range.last.toFloat(),
                    colors = SliderDefaults.colors(thumbColor = c.accent, activeTrackColor = c.accent),
                )
                Text(stringResource(R.string.set_value_hint), color = c.textMuted, style = PhoneType.caption)
                Spacer(Modifier.height(Space.m))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s), verticalArrangement = Arrangement.spacedBy(Space.s)) {
                    presets.forEach { p ->
                        FilterChip(
                            selected = p == v, onClick = { set(p) }, label = { Text(text(p)) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = c.accent.copy(alpha = 0.22f), selectedLabelColor = c.text, labelColor = c.textMuted),
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(v) }) { Text(stringResource(R.string.ok), color = c.accent, fontWeight = FontWeight.SemiBold) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel), color = c.textMuted) } },
    )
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
        UpdateState.NeedsPermission -> stringResource(R.string.update_allow) to {
            // Écran « sources inconnues » absent : repli sur les réglages de sécurité, sinon rien (pas de plantage).
            try {
                context.startActivity(updater.permissionIntent())
            } catch (e: android.content.ActivityNotFoundException) {
                try { context.startActivity(android.content.Intent(android.provider.Settings.ACTION_SECURITY_SETTINGS)) } catch (e: android.content.ActivityNotFoundException) { }
            }
        }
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
                    { IconButton(onClick = { query = ""; vm.setQuery("") }) { Icon(painterResource(R.drawable.ic_close), stringResource(R.string.search_clear), tint = c.textMuted) } }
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
                item(key = "all_title") { ListLabel(stringResource(R.string.ports_all)) }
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
            .pressScale().clickable(onClick = onClick).padding(start = Space.s),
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
