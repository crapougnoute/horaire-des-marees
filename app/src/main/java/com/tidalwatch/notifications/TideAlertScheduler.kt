package com.tidalwatch.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.tidalwatch.core.alerts.AlertConfig
import com.tidalwatch.core.alerts.AlertPlanner
import com.tidalwatch.core.alerts.PlannedAlert
import com.tidalwatch.di.AppContainer
import java.time.Duration
import java.time.Instant

/**
 * Programme les alertes des ~36 prochaines heures à partir du cache (aucun réseau).
 * Alarme exacte si l'utilisateur l'a autorisée, sinon alarme « allow while idle »
 * (quelques minutes de tolérance en mode Doze, sans permission spéciale).
 */
object TideAlertScheduler {
    private const val PREFS = "alerts"
    private const val KEY_IDS = "scheduled_ids"

    suspend fun reschedule(context: Context, container: AppContainer) {
        cancelAll(context)
        val s = container.settings.current()
        if (!s.alertHigh && !s.alertLow && !s.alertCoef) return
        val (port, data) = container.cachedForSelectedPort() ?: return
        val config = AlertConfig(
            high = s.alertHigh, highLead = Duration.ofMinutes(s.alertHighLeadMin.toLong()),
            low = s.alertLow, lowLead = Duration.ofMinutes(s.alertLowLeadMin.toLong()),
            coefficient = s.alertCoef && s.showCoefficients, coefThreshold = s.coefThreshold,
        )
        val alerts = AlertPlanner.plan(Instant.now(), data.events, port.timeZone, config)
        alerts.forEach { schedule(context, it, port.id, port.name, isDemo = !data.source.isReal) }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putStringSet(KEY_IDS, alerts.map { it.id.toString() }.toSet()).apply()
    }

    private fun schedule(context: Context, a: PlannedAlert, portId: String, portName: String, isDemo: Boolean) {
        val am = context.getSystemService(AlarmManager::class.java)
        val intent = Intent(context, TideAlertReceiver::class.java).apply {
            putExtra(TideAlertReceiver.EXTRA_KIND, a.kind.name)
            putExtra(TideAlertReceiver.EXTRA_EVENT_EPOCH, a.event.time.epochSecond)
            putExtra(TideAlertReceiver.EXTRA_HEIGHT, a.event.heightM)
            putExtra(TideAlertReceiver.EXTRA_COEF, a.event.coefficient ?: -1)
            putExtra(TideAlertReceiver.EXTRA_PORT_ID, portId)
            putExtra(TideAlertReceiver.EXTRA_PORT_NAME, portName)
            putExtra(TideAlertReceiver.EXTRA_DEMO, isDemo)
        }
        val pi = PendingIntent.getBroadcast(context, a.id, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val at = a.fireAt.toEpochMilli()
        if (am.canScheduleExactAlarms()) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        } else {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }

    fun cancelAll(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val am = context.getSystemService(AlarmManager::class.java)
        prefs.getStringSet(KEY_IDS, emptySet())!!.forEach { id ->
            val pi = PendingIntent.getBroadcast(
                context, id.toInt(), Intent(context, TideAlertReceiver::class.java),
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
            )
            if (pi != null) { am.cancel(pi); pi.cancel() }
        }
        prefs.edit().remove(KEY_IDS).apply()
    }
}
