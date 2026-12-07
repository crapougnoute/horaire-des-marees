package com.tidalwatch

import android.app.Application
import com.tidalwatch.di.AppContainer
import com.tidalwatch.notifications.NotificationChannels
import com.tidalwatch.sync.SyncScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class TidalWatchApp : Application() {
    lateinit var container: AppContainer
        private set

    /** Portée applicative pour les tâches courtes hors écran. */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        NotificationChannels.create(this)
        appScope.launch {
            SyncScheduler.schedule(this@TidalWatchApp, container.settings.current().syncHours)
        }
    }
}

val android.content.Context.appContainer: AppContainer
    get() = (applicationContext as TidalWatchApp).container
