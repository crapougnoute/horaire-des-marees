package com.tidalwatch.sync

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.tidalwatch.appContainer
import com.tidalwatch.core.catalog.PortCatalog
import com.tidalwatch.core.repository.TideResult
import java.util.concurrent.TimeUnit

/**
 * Synchronisation en arrière-plan du port principal et des favoris.
 * Contraintes : réseau disponible, batterie non faible. WorkManager regroupe les exécutions
 * selon les règles Doze/App Standby de Wear OS (aucun réveil forcé).
 */
class TideSyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val c = applicationContext.appContainer
        val s = c.settings.current()
        val ids = (listOf(s.portId) + s.favorites).distinct().take(MAX_PORTS)
        var anyNetworkError = false
        for (id in ids) {
            val port = PortCatalog.byId(id)?.takeIf { it.dataAvailable } ?: continue
            when (val r = c.loadTides(port)) {
                is TideResult.Cached -> if (r.error != null) anyNetworkError = true
                is TideResult.Failure -> anyNetworkError = true
                is TideResult.Fresh -> Unit
            }
        }
        // Les complications se recalculent même sans réseau (nouvelle heure = nouvelles valeurs).
        c.onNewData()
        return if (anyNetworkError && runAttemptCount < 2) Result.retry() else Result.success()
    }

    companion object {
        /** Limite les crédits API consommés : port principal + 2 favoris. */
        const val MAX_PORTS = 3
    }
}

object SyncScheduler {
    private const val WORK_NAME = "tide-sync"

    fun schedule(context: Context, hours: Int) {
        val request = PeriodicWorkRequestBuilder<TideSyncWorker>(hours.coerceIn(6, 72).toLong(), TimeUnit.HOURS)
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .setRequiresBatteryNotLow(true)
                    .build(),
            )
            .build()
        WorkManager.getInstance(context)
            .enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
    }
}
