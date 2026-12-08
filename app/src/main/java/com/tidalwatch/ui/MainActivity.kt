package com.tidalwatch.ui

import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.PowerManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.wear.ambient.AmbientLifecycleObserver
import androidx.wear.compose.material3.AppScaffold
import com.tidalwatch.appContainer
import com.tidalwatch.data.prefs.UserSettings
import com.tidalwatch.ui.navigation.TidalNavHost
import com.tidalwatch.ui.phone.PhoneHome
import com.tidalwatch.ui.phone.PhonePage
import com.tidalwatch.ui.phone.PhoneTheme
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
        val power = getSystemService(PowerManager::class.java)
        if (savedInstanceState == null) readPage(intent)

        setContent {
            val settings by appContainer.settings.settings.collectAsStateWithLifecycle(initialValue = UserSettings())
            if (isWatch) {
                TidalTheme(dark = settings.darkTheme, ambient = ambient, reduceMotion = power.isPowerSaveMode) {
                    AppScaffold {
                        TidalNavHost(tideVm)
                    }
                }
            } else {
                PhoneTheme(dark = settings.darkTheme, reduceMotion = power.isPowerSaveMode) {
                    PhoneHome(
                        tideVm.state.collectAsStateWithLifecycle().value, viewModel(), viewModel(),
                        requestedPage = requestedPage, onPageShown = { requestedPage = null },
                    )
                }
            }
        }
    }
}
