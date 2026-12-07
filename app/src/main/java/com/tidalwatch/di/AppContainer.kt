package com.tidalwatch.di

import android.content.Context
import com.tidalwatch.BuildConfig
import com.tidalwatch.complication.ComplicationUpdater
import com.tidalwatch.core.catalog.PortCatalog
import com.tidalwatch.core.model.DataSource
import com.tidalwatch.core.model.Port
import com.tidalwatch.core.model.TideDataSet
import com.tidalwatch.core.provider.TideDataProvider
import com.tidalwatch.core.provider.demo.DemoTideProvider
import com.tidalwatch.core.provider.worldtides.WorldTidesProvider
import com.tidalwatch.core.repository.TideRepository
import com.tidalwatch.core.repository.TideResult
import com.tidalwatch.data.local.RoomTideCache
import com.tidalwatch.data.local.TideDatabase
import com.tidalwatch.data.prefs.SettingsRepository
import com.tidalwatch.data.prefs.UserSettings
import com.tidalwatch.notifications.TideAlertScheduler
import java.time.Duration

/** Injection de dépendances manuelle (pas de framework : démarrage plus rapide sur montre). */
class AppContainer(private val context: Context) {
    val settings = SettingsRepository(context)
    private val database by lazy { TideDatabase.create(context) }
    val repository by lazy { TideRepository(RoomTideCache(database.tideDao())) }

    val apiKeyConfigured: Boolean get() = BuildConfig.WORLDTIDES_API_KEY.isNotBlank()

    private val worldTides by lazy { WorldTidesProvider(BuildConfig.WORLDTIDES_API_KEY) }
    private val demo by lazy { DemoTideProvider() }

    /** Source effective : démo si demandée OU si aucune clé n'est configurée. */
    fun sourceFor(s: UserSettings): DataSource =
        if (s.demoMode || !apiKeyConfigured) DataSource.DEMO else DataSource.WORLDTIDES

    fun provider(source: DataSource): TideDataProvider = when (source) {
        DataSource.WORLDTIDES -> worldTides
        DataSource.DEMO -> demo
    }

    /**
     * Récupère les marées du port (cache puis réseau si nécessaire) et, en cas de nouvelles
     * données, met à jour complications et alertes.
     */
    suspend fun loadTides(port: Port, force: Boolean = false): TideResult {
        val s = settings.current()
        val result = repository.get(
            port = port,
            provider = provider(sourceFor(s)),
            forceRefresh = force,
            maxAge = Duration.ofHours(s.syncHours.toLong()),
        )
        if (result is TideResult.Fresh) onNewData()
        return result
    }

    /** Données du port principal, cache uniquement (complications, alertes, démarrage). */
    suspend fun cachedForSelectedPort(): Pair<Port, TideDataSet>? {
        val s = settings.current()
        val port = PortCatalog.byId(s.portId) ?: return null
        val data = repository.cachedOnly(port.id, sourceFor(s)) ?: return null
        return port to data
    }

    suspend fun onNewData() {
        ComplicationUpdater.requestAll(context)
        TideAlertScheduler.reschedule(context, this)
    }
}
