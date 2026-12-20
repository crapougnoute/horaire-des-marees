package com.tidalwatch

import com.tidalwatch.core.weather.MarineNow
import com.tidalwatch.core.weather.WeatherDay
import com.tidalwatch.core.weather.WeatherHour
import com.tidalwatch.core.weather.WeatherNow
import com.tidalwatch.core.weather.WeatherReport
import com.tidalwatch.data.weather.WeatherRepository
import com.tidalwatch.ui.screens.OrganizeScreen
import com.tidalwatch.ui.screens.WeatherScreen
import com.tidalwatch.ui.theme.AppTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.TimeSource
import androidx.wear.compose.material3.TimeText
import androidx.work.Configuration
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import com.github.takahirom.roborazzi.captureRoboImage
import com.tidalwatch.core.astro.MoonCalculator
import com.tidalwatch.core.astro.SunCalculator
import com.tidalwatch.core.catalog.PortCatalog
import com.tidalwatch.core.harmonic.HarmonicTideProvider
import com.tidalwatch.core.repository.TideRepository
import com.tidalwatch.core.tide.TideCalculator
import com.tidalwatch.data.prefs.UserSettings
import com.tidalwatch.ui.phone.PhoneHome
import com.tidalwatch.ui.phone.PhonePage
import com.tidalwatch.ui.phone.PhoneTheme
import com.tidalwatch.ui.screens.ChartScreen
import com.tidalwatch.ui.screens.DashboardScreen
import com.tidalwatch.ui.screens.MoonScreen
import com.tidalwatch.ui.screens.PhotoScreen
import com.tidalwatch.ui.screens.PortsScreen
import com.tidalwatch.ui.screens.SettingsScreen
import com.tidalwatch.ui.screens.UpcomingScreen
import com.tidalwatch.ui.theme.TidalTheme
import com.tidalwatch.ui.viewmodel.PortsViewModel
import com.tidalwatch.ui.viewmodel.SettingsViewModel
import com.tidalwatch.ui.viewmodel.SyncStatus
import com.tidalwatch.ui.viewmodel.TideLoadState
import com.tidalwatch.ui.viewmodel.TideUiState
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

/** Application de test : WorkManager en mode test avant l'initialisation normale. */
class ScreenshotApp : TidalWatchApp() {
    override fun onCreate() {
        runCatching {
            WorkManagerTestInitHelper.initializeTestWorkManager(
                this, Configuration.Builder().setExecutor(SynchronousExecutor()).build(),
            )
        }
        super.onCreate()
    }
}

/**
 * Captures d'écran de chaque écran, rendues sur une montre ronde 454 px (Robolectric + Roborazzi),
 * avec de vraies prédictions harmoniques pour Brest. Images : app/screenshots/.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "fr-rFR-w227dp-h227dp-small-notlong-round-watch-xhdpi", application = ScreenshotApp::class)
class ScreenshotTest {
    internal val now = Instant.parse("2026-12-07T09:40:00Z")

    internal fun state(): TideUiState {
        val port = PortCatalog.require("brest")
        val data = runBlocking {
            HarmonicTideProvider(Clock.fixed(now, ZoneOffset.UTC)).fetch(port, TideRepository.fetchStart(now, port), TideRepository.FETCH_SPAN)
        }
        return TideUiState(
            load = TideLoadState(port = port, data = data, status = SyncStatus.UP_TO_DATE),
            settings = UserSettings(),
            now = now,
            snapshot = TideCalculator.snapshot(now, data),
            moon = MoonCalculator.info(now),
            sun = SunCalculator.times(now.atZone(port.timeZone).toLocalDate(), port.latitude, port.longitude),
        )
    }

    private fun shot(name: String, dark: Boolean = true, ambient: Boolean = false, theme: AppTheme = AppTheme.OCEAN, content: @Composable () -> Unit) {
        captureRoboImage("screenshots/$name.png") {
            TidalTheme(dark = dark, ambient = ambient, reduceMotion = true, theme = theme) {
                Box(Modifier.fillMaxSize().clip(CircleShape).background(Color.Black)) {
                    // Heure système figée sur l'instant des prédictions (10:40 à Brest).
                    AppScaffold(timeText = { TimeText(timeSource = FixedTime) }) { content() }
                }
            }
        }
    }

    @Test fun dashboard() { val s = state(); shot("1_tableau_de_bord") { DashboardScreen(s, {}, {}) } }
    @Test fun dashboardLight() { val s = state(); shot("1b_tableau_de_bord_clair", dark = false) { DashboardScreen(s, {}, {}) } }
    @Test fun dashboardAmbient() { val s = state(); shot("1c_mode_ambiant", ambient = true) { DashboardScreen(s, {}, {}) } }
    @Test fun chart() { val s = state(); shot("2_courbe") { ChartScreen(s) } }
    @Test fun upcoming() { val s = state(); shot("3_prochaines_marees") { UpcomingScreen(s) } }
    @Test fun moon() { val s = state(); shot("4_lune_soleil") { MoonScreen(s) } }
    @Test fun photo() { val s = state(); shot("8_photo") { PhotoScreen(s) } }

    @Test fun weather() {
        val s = state()
        WeatherRepository.showForPreview(sampleWeather(now))
        shot("9_meteo") { WeatherScreen(s, {}) }
    }

    @Test fun dashboardCustom() {
        val s = state().let { it.copy(settings = it.settings.copy(dialCenter = listOf("HEIGHT", "NEXT_TIDE", "WEATHER_LINE"), dialTiles = listOf("WIND", "SEA", "SUN"))) }
        WeatherRepository.showForPreview(sampleWeather(now))
        shot("1d_cadran_personnalise", theme = AppTheme.SUNSET) { DashboardScreen(s, {}, {}) }
    }

    @Test fun organize() {
        val vm = SettingsViewModel(RuntimeEnvironment.getApplication())
        shot("10_personnaliser") { OrganizeScreen(vm, state()) }
    }

    @Test fun ports() {
        val vm = PortsViewModel(RuntimeEnvironment.getApplication())
        shot("5_ports") { PortsScreen(vm, {}) }
    }

    @Test fun settings() {
        val s = state()
        val vm = SettingsViewModel(RuntimeEnvironment.getApplication())
        shot("6_parametres") { SettingsScreen(vm, s, {}) }
    }
}

/** Météo d'exemple (Brest, vent d'ouest, pluie) pour les captures. */
internal fun sampleWeather(now: Instant) = WeatherReport(
    place = "Brest",
    fetchedAt = now,
    current = WeatherNow(now, 9.4, 6.1, 87.0, 61, 31.5, 245.0, 58.3, 0.4),
    hours = (0 until 24).map { WeatherHour(now.plusSeconds(it * 3600L), 9.0 + (it % 6) * 0.5, listOf(61, 80, 3, 2, 1, 3)[it % 6], if (it % 3 == 0) 0.6 else 0.0, 30.0) },
    days = (0 until 4).map { WeatherDay(now.plusSeconds(it * 86_400L), listOf(63, 3, 2, 80)[it], 10.5 + it, 6.0 + it * 0.5, 4.0, 40.0) },
    marine = MarineNow(2.4, 270.0, 9.8, 12.9),
)

private object FixedTime : TimeSource {
    @Composable override fun currentTime(): String = "10:40"
}

/** Interface téléphone (même APK), sur un écran de smartphone 411 × 891 dp. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp-normal-long-notround-port-xxhdpi", application = ScreenshotApp::class)
class PhoneScreenshotTest {
    private fun shot(name: String, dark: Boolean, page: PhonePage = PhonePage.HOME, organize: Boolean = false, theme: AppTheme = AppTheme.OCEAN) {
        val s = ScreenshotTest().state()
        WeatherRepository.showForPreview(sampleWeather(s.now))
        val app = RuntimeEnvironment.getApplication()
        val settingsVm = SettingsViewModel(app)
        val portsVm = PortsViewModel(app)
        captureRoboImage("screenshots/$name.png") {
            PhoneTheme(dark = dark, reduceMotion = true, theme = theme) { PhoneHome(s, settingsVm, portsVm, startPage = page, startOrganizing = organize) }
        }
    }

    @Test fun phone() = shot("7_telephone", dark = true)
    @Test fun phoneLight() = shot("7b_telephone_clair", dark = false)

    // Page entière (écran très haut) pour voir toutes les sections d'un coup.
    @Config(qualifiers = "fr-rFR-w411dp-h2400dp-normal-long-notround-port-xxhdpi")
    @Test fun phoneFull() = shot("7c_telephone_page_entiere", dark = true)

    // Réglages groupés (port, affichage, alertes, à propos) : remplacent les entrées de l'ancien menu.
    @Config(qualifiers = "fr-rFR-w411dp-h1500dp-normal-long-notround-port-xxhdpi")
    @Test fun phoneSettings() = shot("7d_telephone_reglages", dark = true, page = PhonePage.SETTINGS)

    @Config(qualifiers = "fr-rFR-w411dp-h2400dp-normal-long-notround-port-xxhdpi")
    @Test fun phoneTheme() = shot("7i_telephone_theme_aurore", dark = true, theme = AppTheme.AURORA)

    @Test fun phoneMoonLight() = shot("7h_telephone_lune_clair", dark = false, page = PhonePage.MOON)

    @Config(qualifiers = "fr-rFR-w411dp-h1500dp-normal-long-notround-port-xxhdpi")
    @Test fun phonePhoto() = shot("7e_telephone_photo", dark = true, page = PhonePage.PHOTO)

    @Config(qualifiers = "fr-rFR-w411dp-h1500dp-normal-long-notround-port-xxhdpi")
    @Test fun phoneOrganize() = shot("7f_telephone_organiser", dark = true, organize = true)

    @Config(qualifiers = "fr-rFR-w411dp-h2400dp-normal-long-notround-port-xxhdpi")
    @Test fun phoneTides() = shot("7g_telephone_marees", dark = false, page = PhonePage.TIDES)
}

/** Widgets d'écran d'accueil du téléphone, posés sur un fond d'écran neutre (une planche par série). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp-normal-long-notround-port-xxhdpi", application = ScreenshotApp::class)
class WidgetScreenshotTest {
    private val ctx get() = RuntimeEnvironment.getApplication()

    private fun data(): com.tidalwatch.widget.WidgetData {
        val s = ScreenshotTest().state()
        return com.tidalwatch.widget.WidgetData(s.port, s.load.data!!, s.now, showCoef = true)
    }

    /** Rendu d'un widget à sa taille en dp, comme le ferait l'écran d'accueil. */
    private fun render(w: com.tidalwatch.widget.BaseTideWidget, wDp: Int, hDp: Int): android.view.View {
        val d = ctx.resources.displayMetrics.density
        val options = android.os.Bundle().apply {
            putInt(android.appwidget.AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, wDp)
            putInt(android.appwidget.AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, hDp)
        }
        // Le remplissage ne doit jamais échouer silencieusement (sinon le widget afficherait « Ouvrez l'application »).
        org.junit.Assert.assertTrue(w.javaClass.simpleName, w.fill(android.widget.RemoteViews(ctx.packageName, w.layout), ctx, data(), options))
        val views = com.tidalwatch.widget.TideWidgets.views(ctx, w, data(), options)
        val v = views.apply(ctx, android.widget.FrameLayout(ctx))
        v.measure(
            android.view.View.MeasureSpec.makeMeasureSpec((wDp * d).toInt(), android.view.View.MeasureSpec.EXACTLY),
            android.view.View.MeasureSpec.makeMeasureSpec((hDp * d).toInt(), android.view.View.MeasureSpec.EXACTLY),
        )
        v.layout(0, 0, v.measuredWidth, v.measuredHeight)
        return v
    }

    /** Planche : lignes de widgets (chaque ligne = liste de paires widget / taille). */
    private fun board(name: String, rows: List<List<Triple<com.tidalwatch.widget.BaseTideWidget, Int, Int>>>) {
        val d = ctx.resources.displayMetrics.density
        val m = (16 * d).toInt()
        val views = rows.map { row -> row.map { (w, wDp, hDp) -> render(w, wDp, hDp) } }
        val width = views.maxOf { row -> row.sumOf { it.width } + m * (row.size + 1) }
        val height = views.sumOf { row -> row.maxOf { it.height } } + m * (views.size + 1)
        val bmp = android.graphics.Bitmap.createBitmap(width, height, android.graphics.Bitmap.Config.ARGB_8888)
        val cv = android.graphics.Canvas(bmp)
        cv.drawColor(0xFF4A5A6A.toInt())
        var y = m
        views.forEach { row ->
            var x = m
            row.forEach { v -> cv.save(); cv.translate(x.toFloat(), y.toFloat()); v.draw(cv); cv.restore(); x += v.width + m }
            y += row.maxOf { it.height } + m
        }
        bmp.captureRoboImage("screenshots/$name.png")
    }

    @Test fun widgets() = board("8_widgets", listOf(
        listOf(Triple(com.tidalwatch.widget.TideNowWidget(), 170, 170), Triple(com.tidalwatch.widget.TideClockWidget(), 170, 170)),
        listOf(Triple(com.tidalwatch.widget.TideCurveWidget(), 356, 180)),
        listOf(Triple(com.tidalwatch.widget.NextTidesWidget(), 220, 180), Triple(com.tidalwatch.widget.CoefficientsWidget(), 120, 180)),
        listOf(Triple(com.tidalwatch.widget.CountdownWidget(), 170, 170), Triple(com.tidalwatch.widget.WeekTidesWidget(), 260, 220)),
    ))

    @Test fun skyWidgets() = board("9_widgets_ciel", listOf(
        listOf(Triple(com.tidalwatch.widget.PhotoLightWidget(), 356, 190)),
        listOf(Triple(com.tidalwatch.widget.NightSkyWidget(), 356, 180)),
        listOf(Triple(com.tidalwatch.widget.MoonWidget(), 170, 200), Triple(com.tidalwatch.widget.SunWidget(), 170, 200)),
    ))
}
