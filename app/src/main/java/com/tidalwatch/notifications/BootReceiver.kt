package com.tidalwatch.notifications

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.tidalwatch.TidalWatchApp
import com.tidalwatch.appContainer
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** Les alarmes sont effacées au redémarrage (ou si la permission d'alarme exacte change) : on les reprogramme. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED &&
            intent.action != AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED
        ) return
        val pending = goAsync()
        val app = context.applicationContext as TidalWatchApp
        app.appScope.launch {
            try {
                TideAlertScheduler.reschedule(context, context.appContainer)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("BootReceiver", "Reprogrammation des alertes impossible", e)
            } finally {
                pending.finish()
            }
        }
    }
}
