package com.tidalwatch.ui

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.PowerManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.tidalwatch.core.catalog.PortCatalog
import com.tidalwatch.data.weather.WeatherRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChangedBy
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.wear.ambient.AmbientLifecycleObserver
import androidx.wear.compose.material3.AppScaffold
import com.tidalwatch.appContainer
import com.tidalwatch.ui.navigation.TidalNavHost
import com.tidalwatch.ui.phone.PhoneHome
import com.tidalwatch.ui.phone.PhonePage
import com.tidalwatch.ui.phone.PhoneTheme
import com.tidalwatch.ui.theme.AppTheme
import com.tidalwatch.ui.theme.TidalTheme
import com.tidalwatch.ui.viewmodel.TideViewModel
import com.tidalwatch.widget.TideWidgets

class MainActivity : ComponentActivity() {

    override fun onResume() {
        super.onResume()
        // Vérifie les mises à jour au plus deux fois par jour (silencieux sans réseau).
        appContainer.updater.onPermissionReturned()
        lifecycleScope.launch { appContainer.updater.check() }
    }

    private val tideVm: TideViewModel by viewModels()
    private var ambient by mutableStateOf(false)

    /** Rubrique demandée par un widget (appui), consommée par l'interface téléphone. */
    private var requestedPage by mutableStateOf<PhonePage?>(null)

    private fun readPage(intent: Intent?) {
        val name = intent?.getStringExtra(TideWidgets.EXTRA_PAGE) ?: return
        requestedPage = PhonePage.entries.firstOrNull { it.name == name }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        readPage(intent)
    }

    /** Mode ambiant : affichage simplifié noir, sans animation, rafraîchi une fois par minute. */
    private val ambientObserver by lazy {
        AmbientLifecycleObserver(
            this,
            object : AmbientLifecycleObserver.AmbientLifecycleCallback {
                override fun onEnterAmbient(ambientDetails: AmbientLifecycleObserver.AmbientDetails) { ambient = true }
                override fun onExitAmbient() { ambient = false }
                override fun onUpdateAmbient() = Unit
            },
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Même APK sur montre et téléphone : interface Wear OS ou interface mobile.
        val isWatch = packageManager.hasSystemFeature(PackageManager.FEATURE_WATCH)
        if (isWatch) lifecycle.addObserver(ambientObserver) else enableEdgeToEdge()
        if (savedInstanceState == null) readPage(intent)

        // Météo : rafraîchie à l'ouverture, au changement de lieu, puis toutes les 15 min tant que l'appli est visible.
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                appContainer.settings.settings
                    .distinctUntilChangedBy { Triple(it.portId, it.weatherMode, it.weatherCity) }
                    .collectLatest { s ->
                        while (true) {
                            try {
                                val port = withContext(Dispatchers.Default) { PortCatalog.byId(s.portId) }
                                if (port != null) WeatherRepository.refresh(this@MainActivity, s, port)
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                // Météo facultative : on réessaiera au tour suivant.
                            }
                            delay(15 * 60 * 1000L)
                        }
                    }
            }
        }

        setContent {
            // Économiseur de batterie : lu au départ puis suivi en direct (null possible sur certains appareils).
            val powerSave = rememberPowerSave()
            // null tant que les réglages ne sont pas lus (quelques ms) : évite un premier écran dans le mauvais thème.
            val settings = appContainer.settings.settings.collectAsStateWithLifecycle(initialValue = null).value
                ?: return@setContent
            if (isWatch) {
                TidalTheme(dark = settings.darkTheme, ambient = ambient, reduceMotion = powerSave, theme = AppTheme.of(settings.theme)) {
                    AppScaffold {
                        TidalNavHost(tideVm)
                    }
                }
            } else {
                PhoneTheme(dark = settings.darkTheme, reduceMotion = powerSave, theme = AppTheme.of(settings.theme)) {
                    PhoneHome(
                        tideVm.state.collectAsStateWithLifecycle().value, viewModel(), viewModel(),
                        requestedPage = requestedPage, onPageShown = { requestedPage = null },
                    )
                }
            }
        }
    }
}

/** Vrai quand l'économiseur de batterie est actif ; suit les changements en direct (récepteur retiré à la sortie). */
@Composable
private fun rememberPowerSave(): Boolean {
    val context = LocalContext.current
    val pm = remember(context) { context.getSystemService(PowerManager::class.java) }
    var saving by remember { mutableStateOf(pm?.isPowerSaveMode ?: false) }
    DisposableEffect(context, pm) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, intent: Intent?) {
                saving = pm?.isPowerSaveMode ?: false
            }
        }
        ContextCompat.registerReceiver(
            context, receiver, IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        saving = pm?.isPowerSaveMode ?: false
        onDispose { context.unregisterReceiver(receiver) }
    }
    return saving
}
