package com.tidalwatch.sync

import android.content.Context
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
        (listOf(s.portId) + s.favorites).distinct()
            .mapNotNull { PortCatalog.byId(it)?.takeIf { p -> p.dataAvailable } }
            .forEach { c.loadTides(it) }
        PortCatalog.byId(s.portId)?.let { OnlineAstro.sync(it) }
        c.onNewData()
        // Nouvelle version sur GitHub ? Notification (ignoré sans réseau).
        c.updater.check()?.let { UpdateNotifier.notify(applicationContext) }
        return Result.success()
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
