package com.tidalwatch.sync

import android.content.Context
import android.util.Log
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.tidalwatch.appContainer
import com.tidalwatch.core.catalog.PortCatalog
import com.tidalwatch.data.astro.OnlineAstro
import com.tidalwatch.update.UpdateNotifier
import kotlinx.coroutines.CancellationException
import java.util.concurrent.TimeUnit

/**
 * Recalcul quotidien (aucun réseau) du port principal et des favoris, puis rafraîchissement
 * des complications et des alertes. Exécuté par WorkManager quand la batterie n'est pas faible :
 * aucun réveil forcé, compatible Doze / App Standby.
 */
class TideSyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val c = applicationContext.appContainer
        val s = c.settings.current()
        // Une erreur sur un port ne doit pas empêcher les suivants ni la synchro en ligne.
        (listOf(s.portId) + s.favorites).distinct()
            .mapNotNull { PortCatalog.byId(it)?.takeIf { p -> p.dataAvailable } }
            .forEach { safely("Marées de ${it.id}") { c.loadTides(it) } }
        PortCatalog.byId(s.portId)?.let { safely("Astro en ligne") { OnlineAstro.sync(it) } }
        safely("Nouvelles données") { c.onNewData() }
        // Nouvelle version sur GitHub ? Notification (ignoré sans réseau).
        safely("Mise à jour") { c.updater.check()?.let { UpdateNotifier.notify(applicationContext) } }
        return Result.success()
    }

    /** Exécute [block] en journalisant toute erreur (sauf l'annulation, relancée). */
    private suspend fun safely(what: String, block: suspend () -> Unit) {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("TideSyncWorker", "$what : $e")
        }
    }
}

object SyncScheduler {
    private const val WORK_NAME = "tide-refresh"

    fun schedule(context: Context) {
        val request = PeriodicWorkRequestBuilder<TideSyncWorker>(24, TimeUnit.HOURS)
            .setConstraints(Constraints.Builder().setRequiresBatteryNotLow(true).build())
            .build()
        WorkManager.getInstance(context)
            .enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
    }
}
