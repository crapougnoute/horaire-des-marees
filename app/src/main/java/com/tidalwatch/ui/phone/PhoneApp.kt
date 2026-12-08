package com.tidalwatch.ui.phone

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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

/** Thème téléphone « Liquid Glass » : couleurs système d'Apple, Material 3 en dessous. */
@Composable
fun PhoneTheme(dark: Boolean, reduceMotion: Boolean, content: @Composable () -> Unit) {
    val c = if (dark) DarkGlassColors else LightGlassColors
    val scheme = if (dark) {
        darkColorScheme(
            primary = c.accent, onPrimary = Color.Black, secondary = c.accentBright, tertiary = c.alert,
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

/** Rubriques principales : un onglet chacune dans la barre du bas. Les ports s'ouvrent par le bouton loupe. */
enum class PhonePage(val title: Int, val tab: Int, val icon: Int) {
    HOME(R.string.menu_home, R.string.menu_home, R.drawable.ic_home),
    TIDES(R.string.menu_tides, R.string.menu_tides, R.drawable.ic_wave),
    PHOTO(R.string.menu_photo, R.string.tab_photo, R.drawable.ic_camera),
    MOON(R.string.menu_moon_only, R.string.menu_moon_only, R.drawable.ic_moon),
    SETTINGS(R.string.tab_settings, R.string.tab_settings, R.drawable.ic_settings),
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
 * Téléphone : scène défilante sous une couche de navigation en verre liquide
 * (barre d'onglets flottante en bas, bouton de recherche de port en haut à droite).
 * Chaque onglet garde sa position de défilement et l'état de ses cartes.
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
    var pickPort by rememberSaveable { mutableStateOf(false) }
    var page by rememberSaveable { mutableStateOf(startPage) }
    var organize by rememberSaveable { mutableStateOf(startOrganizing) }
    val scope = rememberCoroutineScope()
    val settings by settingsVm.settings.collectAsStateWithLifecycle()
    val lists = PhonePage.entries.map { rememberLazyListState() }
    val list = lists[page.ordinal]
    val pages = rememberSaveableStateHolder()
    val backdrop = rememberBackdrop()
    backdrop.scene = { list.firstVisibleItemIndex; list.firstVisibleItemScrollOffset }

    // Défilement cumulé, pour la parallaxe du fond (remis à zéro en haut de liste).
    var sceneScroll by remember { mutableFloatStateOf(0f) }
    val parallax = remember {
        object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                sceneScroll = (sceneScroll - consumed.y).coerceAtLeast(0f)
                return Offset.Zero
            }
        }
    }
    LaunchedEffect(page, organize) {
        sceneScroll = 0f
        delay(800) // fin de l'apparition des cartes : le verre se met à jour
        backdrop.touch()
    }

    // Appui sur un widget : ouvre directement l'onglet correspondant.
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

    fun select(p: PhonePage) {
        if (p == page) scope.launch { list.animateScrollToItem(0) } // comme sur iPhone : retour en haut
        else { page = p; organize = false }
    }

    val bars = WindowInsets.systemBars.asPaddingValues()
    val top = bars.calculateTopPadding()
    val bottom = bars.calculateBottomPadding()
    val density = LocalDensity.current
    val collapse = remember(list) {
        derivedStateOf {
            if (list.firstVisibleItemIndex > 0) 1f
            else (list.firstVisibleItemScrollOffset / with(density) { 56.dp.toPx() }).coerceIn(0f, 1f)
        }
    }
    val fmt = remember { TideFormat() }
    val title = if (page == PhonePage.HOME) state?.port?.name ?: stringResource(R.string.menu_home) else stringResource(page.title)
    val caption = state?.let { fmt.dayLong(it.now, it.port.timeZone) } ?: ""

    Box(Modifier.fillMaxSize().background(c.backgroundBottom)) {
        Box(Modifier.fillMaxSize().backdropSource(backdrop), contentAlignment = Alignment.TopCenter) {
            GlassScene(scroll = { sceneScroll })
            key(page) {
                pages.SaveableStateProvider(page.name) {
                    LazyColumn(
                        Modifier.widthIn(max = 600.dp).fillMaxSize().nestedScroll(parallax),
                        state = list,
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = top + 56.dp, bottom = bottom + 104.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        item(key = "title") {
                            LargeTitle(caption, title, onClick = if (page == PhonePage.HOME) ({ pickPort = true }) else null)
                        }
                        item(key = "update") { UpdateBanner(showIdle = false) }
                        fun card(key: String, index: Int, content: @Composable () -> Unit) =
                            item(key = key) { Box(Modifier.animateItem().enterAnimation(index)) { content() } }
                        if (state == null && page != PhonePage.SETTINGS) card("loading", 0) { LoadingCard() }
                        when (page) {
                            PhonePage.HOME -> {
                                val blocks = HomeBlock.ordered(settings.homeOrder)
                                val hidden = HomeBlock.hidden(settings.homeHidden)
                                if (organize) {
                                    card("organize", 0) {
                                        OrganizeCard(
                                            blocks, hidden, onDone = { organize = false },
                                            onChange = { order, h -> settingsVm.setHomeLayout(order.map(HomeBlock::name), h.map(HomeBlock::name).toSet()) },
                                        )
                                    }
                                } else if (state != null) {
                                    val visible = blocks.filter { it !in hidden }
                                    if (visible.isEmpty()) card("empty", 0) { PhoneCard { Text(stringResource(R.string.home_empty), color = c.textMuted, fontSize = 15.sp) } }
                                    visible.forEachIndexed { i, b -> card(b.name, i) { HomeBlockContent(b, state) } }
                                    item(key = "organize_button") {
                                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                            GlassPill(R.drawable.ic_list, stringResource(R.string.organize), onClick = { organize = true })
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
                            PhonePage.SETTINGS -> card("settings", 0) { SettingsCards(state, settingsVm, onPickPort = { pickPort = true }) }
                        }
                    }
                }
            }
        }
        TopBar(title, collapse::value, top, backdrop, onPickPort = { pickPort = true })
        GlassTabBar(
            page, ::select, backdrop,
            Modifier.align(Alignment.BottomCenter).padding(start = 16.dp, end = 16.dp, bottom = bottom + 10.dp),
        )
    }
    if (pickPort) PortPicker(portsVm, onDismiss = { pickPort = false })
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

/** Grand titre à la façon iOS (date en surtitre). Sur l'accueil, le titre est le port : un appui en change. */
@Composable
private fun LargeTitle(caption: String, title: String, onClick: (() -> Unit)?) {
    val c = LocalTidalColors.current
    Column(Modifier.fillMaxWidth().padding(start = 4.dp, top = 4.dp, bottom = 2.dp)) {
        Text(caption.uppercase(), color = c.textMuted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.4.sp)
        Row(
            Modifier.then(if (onClick != null) Modifier.clip(RoundedCornerShape(10.dp)).clickable(onClickLabel = stringResource(R.string.change_port), onClick = onClick) else Modifier),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                title, color = c.text, fontSize = 34.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.6).sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false).semantics { heading() },
            )
            if (onClick != null) {
                Spacer(Modifier.width(6.dp))
                Icon(painterResource(R.drawable.ic_arrow_down), null, Modifier.size(22.dp), tint = c.accent)
            }
        }
    }
}

/** Haut d'écran : effet de bord de défilement (fondu de la scène) et titre compact qui apparaît en défilant. */
@Composable
private fun TopBar(title: String, collapse: () -> Float, top: Dp, backdrop: Backdrop, onPickPort: () -> Unit) {
    val c = LocalTidalColors.current
    Box(Modifier.fillMaxWidth().height(top + 60.dp)) {
        Box(
            Modifier.matchParentSize().graphicsLayer { alpha = collapse() }.background(
                Brush.verticalGradient(
                    0f to c.backgroundTop.copy(alpha = 0.94f), 0.6f to c.backgroundTop.copy(alpha = 0.6f), 1f to c.backgroundTop.copy(alpha = 0f),
                ),
            ),
        )
        Text(
            title, color = c.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.BottomCenter).padding(start = 72.dp, end = 72.dp, bottom = 19.dp)
                .graphicsLayer { alpha = collapse(); translationY = (1f - collapse()) * 6.dp.toPx() },
        )
        GlassIconButton(
            R.drawable.ic_search, stringResource(R.string.change_port), backdrop, onPickPort,
            Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 8.dp),
        )
    }
}

/**
 * Barre d'onglets flottante en verre liquide. L'onglet actif est marqué par une goutte de verre
 * qui glisse avec un ressort, s'étire pendant le mouvement et grossit ce qu'elle survole.
 */
@Composable
private fun GlassTabBar(page: PhonePage, onSelect: (PhonePage) -> Unit, backdrop: Backdrop, modifier: Modifier) {
    val c = LocalTidalColors.current
    val reduce = LocalReduceMotion.current
    val tabs = PhonePage.entries
    val x = remember { Animatable(page.ordinal.toFloat()) }
    LaunchedEffect(page) {
        if (reduce) x.snapTo(page.ordinal.toFloat())
        else x.animateTo(page.ordinal.toFloat(), spring(dampingRatio = 0.68f, stiffness = 320f))
    }
    val shape = RoundedCornerShape(50)
    BoxWithConstraints(
        modifier.widthIn(max = 520.dp).fillMaxWidth().height(64.dp)
            .shadow(20.dp, shape, ambientColor = Color.Black.copy(alpha = 0.25f), spotColor = Color.Black.copy(alpha = 0.35f))
            .liquidGlass(backdrop, 32.dp, c.glassTint, blur = 7.dp) // flou plus fort : libellés lisibles sur du texte
            .selectableGroup(),
    ) {
        val tabW = maxWidth / tabs.size
        // Vitesse normalisée de la goutte : sert à l'étirer et la gonfler pendant le trajet.
        val v = (abs(x.velocity) / 8f).coerceIn(0f, 1f)
        Box(
            Modifier
                .offset { IntOffset((x.value * tabW.toPx() + 4.dp.toPx() - v * 10.dp.toPx()).roundToInt(), 0) }
                .width(tabW - 8.dp + 20.dp * v).fillMaxHeight().padding(vertical = 5.dp)
                .graphicsLayer { scaleY = 1f + 0.10f * v; scaleX = 1f + 0.04f * v }
                .liquidGlass(
                    backdrop, 28.dp, c.accent.copy(alpha = if (c.isDark) 0.16f else 0.12f),
                    refraction = 12.dp, depth = 16.dp, zoom = 1.06f + 0.10f * v, dispersion = 0.2f, highlight = 1.2f, press = v,
                ),
        )
        Row(Modifier.fillMaxSize()) {
            tabs.forEach { p -> TabItem(p, p == page, Modifier.weight(1f)) { onSelect(p) } }
        }
    }
}

@Composable
private fun TabItem(p: PhonePage, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = LocalTidalColors.current
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.86f else 1f, spring(dampingRatio = 0.5f, stiffness = 600f), label = "tab")
    val tint by animateColorAsState(if (selected) c.accent else c.text.copy(alpha = 0.78f), label = "tabTint")
    Column(
        modifier.fillMaxHeight()
            .selectable(selected, interactionSource = source, indication = null, role = Role.Tab, onClick = onClick)
            .graphicsLayer { scaleX = scale; scaleY = scale },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(painterResource(p.icon), null, Modifier.size(24.dp), tint = tint)
        Spacer(Modifier.height(2.dp))
        Text(
            stringResource(p.tab), color = tint, fontSize = 10.sp, maxLines = 1,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
        )
    }
}

/** Bouton rond en verre (flottant si [backdrop] est donné, sinon posé sur une carte). Il gonfle sous le doigt. */
@Composable
internal fun GlassIconButton(
    icon: Int,
    description: String,
    backdrop: Backdrop?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    enabled: Boolean = true,
) {
    val c = LocalTidalColors.current
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val k by animateFloatAsState(if (pressed) 1f else 0f, spring(dampingRatio = 0.55f, stiffness = 500f), label = "press")
    Box(
        modifier.size(size)
            .graphicsLayer { scaleX = 1f + 0.12f * k; scaleY = 1f + 0.12f * k }
            .then(if (backdrop != null) Modifier.shadow(10.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.2f), spotColor = Color.Black.copy(alpha = 0.3f)) else Modifier)
            .liquidGlass(
                backdrop, size / 2, if (backdrop != null) c.glassTint else c.accent.copy(alpha = 0.10f),
                refraction = 9.dp, depth = 12.dp, zoom = 1.08f, press = k,
            )
            .clickable(source, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(icon), null, Modifier.size(size * 0.46f), tint = if (enabled) (if (backdrop != null) c.text else c.accent) else c.grid)
    }
}

/** Bouton capsule en verre posé sur la scène (ex. « Organiser »). */
@Composable
private fun GlassPill(icon: Int, label: String, onClick: () -> Unit) {
    val c = LocalTidalColors.current
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val k by animateFloatAsState(if (pressed) 1f else 0f, spring(dampingRatio = 0.55f, stiffness = 500f), label = "pill")
    Row(
        Modifier.graphicsLayer { scaleX = 1f + 0.06f * k; scaleY = 1f + 0.06f * k }
            .liquidGlass(null, 22.dp, c.cardFill, highlight = 1f + k)
            .clickable(source, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(icon), null, Modifier.size(18.dp), tint = c.accent)
        Spacer(Modifier.width(8.dp))
        Text(label, color = c.accent, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun LoadingCard() {
    val c = LocalTidalColors.current
    PhoneCard {
        Row(Modifier.fillMaxWidth().padding(vertical = 24.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(Modifier.size(22.dp), color = c.accent, strokeWidth = 2.5.dp)
            Spacer(Modifier.width(12.dp))
            Text(stringResource(R.string.loading), color = c.textMuted, fontSize = 15.sp)
        }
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
        SectionTitle(stringResource(R.string.menu_photo))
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
            GlassIconButton(R.drawable.ic_chevron_left, stringResource(R.string.previous_day), null, { offset-- }, size = 38.dp)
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
            GlassIconButton(R.drawable.ic_chevron_right, stringResource(R.string.next_day), null, { offset++ }, size = 38.dp)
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

/**
 * Carte de contenu : matériau « standard » translucide SOUS la couche de navigation (comme chez Apple,
 * le verre liquide est réservé aux commandes flottantes). Liseré lumineux en biais, voile clair en haut.
 */
@Composable
internal fun PhoneCard(content: @Composable ColumnScope.() -> Unit) {
    val c = LocalTidalColors.current
    val shape = RoundedCornerShape(28.dp)
    Column(
        Modifier.fillMaxWidth()
            .then(if (c.isDark) Modifier else Modifier.shadow(6.dp, shape, ambientColor = Color(0xFF0B2A4A).copy(alpha = 0.10f), spotColor = Color(0xFF0B2A4A).copy(alpha = 0.14f)))
            .clip(shape)
            .background(c.cardFill)
            .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = if (c.isDark) 0.06f else 0.30f), Color.Transparent), endY = 260f))
            .border(
                1.dp,
                Brush.linearGradient(
                    if (c.isDark) listOf(Color.White.copy(alpha = 0.30f), Color.White.copy(alpha = 0.04f), Color.White.copy(alpha = 0.12f))
                    else listOf(Color.White, Color.White.copy(alpha = 0.35f), Color.White.copy(alpha = 0.8f)),
                ),
                shape,
            )
            .animateContentSize()
            .padding(20.dp),
        content = content,
    )
}

@Composable
internal fun SectionTitle(text: String) {
    Text(text, color = LocalTidalColors.current.text, fontSize = 20.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp)
    Spacer(Modifier.height(12.dp))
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
            GlassIconButton(R.drawable.ic_chevron_left, stringResource(R.string.previous_day), null, { offset-- }, size = 38.dp, enabled = days.any { it < day })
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
            GlassIconButton(R.drawable.ic_chevron_right, stringResource(R.string.next_day), null, { offset++ }, size = 38.dp, enabled = days.any { it > day })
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

@Composable
internal fun InfoLine(label: String, value: String, highlight: Boolean = false) {
    val c = LocalTidalColors.current
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(label, color = c.textMuted, fontSize = 15.sp)
        Spacer(Modifier.width(12.dp))
        Text(value, color = if (highlight) c.accentBright else c.text, fontSize = 15.sp, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun SettingsCards(state: TideUiState?, vm: SettingsViewModel, onPickPort: () -> Unit) {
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
    // Réglages groupés à la façon iOS : une carte par thème.
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
    PhoneCard {
        SectionTitle(stringResource(R.string.current_port))
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onPickPort).padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(state?.port?.name ?: "—", color = c.text, fontSize = 17.sp, fontWeight = FontWeight.Medium)
                state?.port?.zone?.let { Text(it, color = c.textMuted, fontSize = 14.sp) }
            }
            Text(stringResource(R.string.change_port), color = c.accent, fontSize = 15.sp)
            Icon(painterResource(R.drawable.ic_chevron_right), null, Modifier.size(18.dp), tint = c.accent)
        }
    }
    PhoneCard {
        SectionTitle(stringResource(R.string.section_display))
        SwitchLine(stringResource(R.string.dark_theme), s.darkTheme, vm::setDarkTheme)
        SwitchLine(stringResource(R.string.show_coefficients), s.showCoefficients, vm::setShowCoefficients)
    }
    PhoneCard {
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
    }
    PhoneCard {
        SectionTitle(stringResource(R.string.section_about))
        state?.load?.data?.sourceStationName?.let { InfoLine(stringResource(R.string.station), it) }
        InfoLine(stringResource(R.string.version), BuildConfig.VERSION_NAME)
        UpdateBanner(showIdle = true)
        val uri = LocalUriHandler.current
        TextButton(onClick = { runCatching { uri.openUri(RELEASES_URL) } }) {
            Text(stringResource(R.string.version_history), color = c.accent)
        }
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
    val source = remember { MutableInteractionSource() }
    Row(
        Modifier.fillMaxWidth().toggleable(checked, interactionSource = source, indication = null, role = Role.Switch, onValueChange = onChange)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = c.text, fontSize = 16.sp, modifier = Modifier.weight(1f))
        GlassSwitch(checked, source)
    }
}

/** Interrupteur façon iOS : piste verte, pastille qui s'étire sous le doigt et glisse avec un ressort. */
@Composable
private fun GlassSwitch(checked: Boolean, source: MutableInteractionSource) {
    val c = LocalTidalColors.current
    val pressed by source.collectIsPressedAsState()
    val t by animateFloatAsState(if (checked) 1f else 0f, spring(dampingRatio = 0.72f, stiffness = 420f), label = "switch")
    val k by animateFloatAsState(if (pressed) 1f else 0f, spring(dampingRatio = 0.6f, stiffness = 500f), label = "switchPress")
    val off = if (c.isDark) Color.White.copy(alpha = 0.16f) else Color(0x29787880)
    val on = if (c.isDark) Color(0xFF30D158) else Color(0xFF34C759)
    Canvas(Modifier.size(51.dp, 31.dp)) {
        drawRoundRect(lerp(off, on, t), cornerRadius = CornerRadius(size.height / 2))
        val pad = 2.dp.toPx()
        val d = size.height - 2 * pad
        val w = d + 7.dp.toPx() * k
        val x = pad + (size.width - 2 * pad - w) * t
        drawRoundRect(Color.Black.copy(alpha = 0.14f), Offset(x, pad + 1.5.dp.toPx()), Size(w, d), CornerRadius(d / 2))
        drawRoundRect(Color.White, Offset(x, pad), Size(w, d), CornerRadius(d / 2))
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
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = c.accent.copy(alpha = 0.18f)),
            border = androidx.compose.foundation.BorderStroke(1.dp, c.accent.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth(),
        ) { Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), content = body) }
    } else {
        Column(Modifier.padding(top = 4.dp), content = body)
    }
}

/** Choix du port : feuille en verre (recherche, liste) qui monte du bas, comme sur iPhone. */
@OptIn(ExperimentalMaterial3Api::class)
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
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = 34.dp, topEnd = 34.dp),
        containerColor = if (c.isDark) Color(0xFF121D2E).copy(alpha = 0.97f) else Color(0xFFF6F9FC).copy(alpha = 0.98f),
        scrimColor = Color.Black.copy(alpha = 0.35f),
    ) {
        Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 16.dp)) {
            Text(stringResource(R.string.menu_ports), color = c.text, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 4.dp))
            Spacer(Modifier.height(12.dp))
            TextField(
                value = query,
                onValueChange = { query = it; vm.setQuery(it) },
                placeholder = { Text(stringResource(R.string.search_hint), color = c.textMuted) },
                leadingIcon = { Icon(painterResource(R.drawable.ic_search), null, Modifier.size(20.dp), tint = c.textMuted) },
                singleLine = true,
                shape = RoundedCornerShape(50),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = c.grid, unfocusedContainerColor = c.grid,
                    focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                    focusedTextColor = c.text, unfocusedTextColor = c.text, cursorColor = c.accent,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            LazyColumn(Modifier.heightIn(max = 520.dp)) {
                items(ui.results, key = { it.id }) { p ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { pick(p) }.padding(vertical = 11.dp, horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(p.name, color = if (p.dataAvailable) c.text else c.textMuted, fontSize = 17.sp)
                            Text(
                                if (p.dataAvailable) p.zone
                                else p.alternativeId?.let { PortCatalog.byId(it) }?.let { stringResource(R.string.use_alternative, it.name) } ?: stringResource(R.string.no_station_short),
                                color = c.textMuted, fontSize = 13.sp,
                            )
                        }
                        if (p.id == ui.selectedId) Icon(painterResource(R.drawable.ic_pin), null, Modifier.size(18.dp), tint = c.accent)
                    }
                }
                if (ui.results.isEmpty()) item { Text(stringResource(R.string.no_result), color = c.textMuted, modifier = Modifier.padding(8.dp)) }
            }
        }
    }
}
