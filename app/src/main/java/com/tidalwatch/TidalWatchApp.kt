package com.tidalwatch

import android.app.Application
import android.net.ConnectivityManager
import android.net.Network
import android.util.Log
import com.tidalwatch.core.catalog.PortCatalog
import com.tidalwatch.data.astro.OnlineAstro
import com.tidalwatch.widget.TideWidgets
import kotlinx.coroutines.launch
import com.tidalwatch.di.AppContainer
import com.tidalwatch.notifications.NotificationChannels
import com.tidalwatch.sync.SyncScheduler
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

open class TidalWatchApp : Application() {
    lateinit var container: AppContainer
        private set

    /** Portée applicative pour les tâches courtes hors écran (une exception est journalisée, jamais fatale). */
    val appScope = CoroutineScope(
        SupervisorJob() + Dispatchers.Default +
            CoroutineExceptionHandler { _, e -> Log.w("TidalWatchApp", "Exception ignorée dans appScope", e) },
    )

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        NotificationChannels.create(this)
        OnlineAstro.init(this)
        com.tidalwatch.data.weather.WeatherRepository.init(this)
        // Hors du thread principal : WorkManager (base SQLite) et lecture de la météo en cache retardaient le premier écran.
        appScope.launch {
            SyncScheduler.schedule(this@TidalWatchApp)
            com.tidalwatch.data.weather.WeatherRepository.loadCache()
        }
        // Retour du réseau : on resynchronise lever / coucher en ligne (au plus toutes les 6 h).
        runCatching {
            getSystemService(ConnectivityManager::class.java).registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    appScope.launch {
                        try {
                            val port = PortCatalog.byId(container.settings.current().portId) ?: return@launch
                            if (OnlineAstro.sync(port)) TideWidgets.updateAll(this@TidalWatchApp)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            Log.w("TidalWatchApp", "Synchronisation au retour du réseau impossible", e)
                        }
                    }
                }
            })
        }
    }
}

val android.content.Context.appContainer: AppContainer
    get() = (applicationContext as TidalWatchApp).container
