package com.tidalwatch

import android.app.Application
import android.net.ConnectivityManager
import android.net.Network
import com.tidalwatch.core.catalog.PortCatalog
import com.tidalwatch.data.astro.OnlineAstro
import com.tidalwatch.widget.TideWidgets
import kotlinx.coroutines.launch
import com.tidalwatch.di.AppContainer
import com.tidalwatch.notifications.NotificationChannels
import com.tidalwatch.sync.SyncScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

open class TidalWatchApp : Application() {
    lateinit var container: AppContainer
        private set

    /** Portée applicative pour les tâches courtes hors écran. */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        NotificationChannels.create(this)
        SyncScheduler.schedule(this)
        OnlineAstro.init(this)
        // Retour du réseau : on resynchronise lever / coucher en ligne (au plus toutes les 6 h).
        runCatching {
            getSystemService(ConnectivityManager::class.java).registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    appScope.launch {
                        val port = PortCatalog.byId(container.settings.current().portId) ?: return@launch
                        if (OnlineAstro.sync(port)) TideWidgets.updateAll(this@TidalWatchApp)
                    }
                }
            })
        }
    }
}

val android.content.Context.appContainer: AppContainer
    get() = (applicationContext as TidalWatchApp).container
