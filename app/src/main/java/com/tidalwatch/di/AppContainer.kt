package com.tidalwatch.di

import android.content.Context
import com.tidalwatch.complication.ComplicationUpdater
import com.tidalwatch.core.catalog.PortCatalog
import com.tidalwatch.core.harmonic.HarmonicTideProvider
import com.tidalwatch.core.model.Port
import com.tidalwatch.core.model.TideDataSet
import com.tidalwatch.core.provider.TideDataProvider
import com.tidalwatch.core.repository.TideRepository
import com.tidalwatch.core.repository.TideResult
import com.tidalwatch.data.local.RoomTideCache
import com.tidalwatch.data.local.TideDatabase
import com.tidalwatch.data.prefs.SettingsRepository
import com.tidalwatch.notifications.TideAlertScheduler
import com.tidalwatch.update.AppUpdater

/** Injection de dépendances manuelle (pas de framework : démarrage plus rapide sur montre). */
class AppContainer(private val context: Context) {
    val settings = SettingsRepository(context)
    private val database by lazy { TideDatabase.create(context) }
    val repository by lazy { TideRepository(RoomTideCache(database.tideDao())) }

    /** Mises à jour de l'application depuis GitHub (seul usage d'Internet). */
    val updater by lazy { AppUpdater(context) }

    /** Calcul harmonique local : aucune clé API, aucun réseau. */
    val provider: TideDataProvider by lazy { HarmonicTideProvider() }

    /**
     * Marées du port : cache Room si encore frais (< 24 h), sinon recalcul (quelques ms)
     * puis mise à jour des complications et des alertes.
     */
    suspend fun loadTides(port: Port, force: Boolean = false): TideResult {
        val result = repository.get(port = port, provider = provider, forceRefresh = force)
        if (result is TideResult.Fresh) onNewData()
        return result
    }

    /** Données du port principal pour complications et alertes (cache, recalcul si nécessaire). */
    suspend fun dataForSelectedPort(): Pair<Port, TideDataSet>? {
        val port = PortCatalog.byId(settings.current().portId) ?: return null
        val data = repository.cachedOnly(port.id, provider.source)
            ?: (repository.get(port, provider) as? TideResult.Fresh)?.data
            ?: return null
        return port to data
    }

    /** Cache seul pour les complications : jamais de recalcul ni de réseau (null si le cache est vide ou périmé). */
    suspend fun cachedDataForSelectedPort(): Pair<Port, TideDataSet>? {
        val port = PortCatalog.byId(settings.current().portId) ?: return null
        val data = repository.cachedOnly(port.id, provider.source) ?: return null
        return port to data
    }

    suspend fun onNewData() {
        ComplicationUpdater.requestAll(context)
        TideAlertScheduler.reschedule(context, this)
    }
}
