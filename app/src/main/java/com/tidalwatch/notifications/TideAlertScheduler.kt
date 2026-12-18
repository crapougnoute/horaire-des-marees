package com.tidalwatch.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.tidalwatch.R
import com.tidalwatch.core.alerts.AlertConfig
import com.tidalwatch.core.alerts.AlertKind
import com.tidalwatch.core.alerts.AlertPlanner
import com.tidalwatch.core.alerts.PlannedAlert
import com.tidalwatch.core.format.TideFormat
import com.tidalwatch.core.model.TideEvent
import com.tidalwatch.core.model.TideType
import com.tidalwatch.di.AppContainer
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Duration
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

/**
 * Programme les alertes des ~36 prochaines heures à partir du cache (aucun réseau).
 * Alarme exacte si l'utilisateur l'a autorisée, sinon alarme « allow while idle »
 * (quelques minutes de tolérance en mode Doze, sans permission spéciale).
 */
object TideAlertScheduler {
    private const val PREFS = "alerts"
    private const val KEY_IDS = "scheduled_ids"

    /** Sérialise les reprogrammations : deux appels simultanés ne se mélangent plus (ids perdus dans KEY_IDS). */
    private val mutex = Mutex()

    suspend fun reschedule(context: Context, container: AppContainer): Unit = mutex.withLock {
        // cancelAll ne prend pas le verrou : pas d'interblocage.
        cancelAll(context)
        val s = container.settings.current()
        if (!s.alertHigh && !s.alertLow && !s.alertCoef && !s.alertDaily) return@withLock
        val (port, data) = container.dataForSelectedPort() ?: return@withLock
        val config = AlertConfig(
            high = s.alertHigh, highLead = Duration.ofMinutes(s.alertHighLeadMin.toLong()),
            low = s.alertLow, lowLead = Duration.ofMinutes(s.alertLowLeadMin.toLong()),
            coefficient = s.alertCoef && s.showCoefficients, coefThreshold = s.coefThreshold,
            coefTime = LocalTime.of(s.coefAlertHour, 0),
            daily = s.alertDaily, dailyTime = LocalTime.of(s.dailyHour, 0),
            quietNight = s.quietNight,
        )
        val alerts = AlertPlanner.plan(Instant.now(), data.events, port.timeZone, config)
        alerts.forEach {
            val summary = if (it.kind == AlertKind.DAILY) dailySummary(context, it.fireAt, data.events, port.timeZone, s.showCoefficients) else null
            schedule(context, it, port.id, port.name, summary)
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putStringSet(KEY_IDS, alerts.map { it.id.toString() }.toSet()).apply()
    }

    /** « PM 08:12 5,82 m · BM 14:30 1,20 m · … » : marées des 24 h suivant l'envoi du résumé. */
    private fun dailySummary(context: Context, from: Instant, events: List<TideEvent>, zone: ZoneId, showCoef: Boolean): String {
        val fmt = TideFormat()
        return events.filter { it.time.isAfter(from) && it.time.isBefore(from.plus(Duration.ofHours(24))) }.joinToString("\n") { e ->
            val label = context.getString(if (e.type == TideType.HIGH) R.string.high_tide else R.string.low_tide)
            val coef = if (showCoef && e.coefficient != null) " · " + context.getString(R.string.coef_value, e.coefficient) else ""
            "${fmt.time(e.time, zone)}  $label  ${fmt.height(e.heightM)}$coef"
        }
    }

    private fun schedule(context: Context, a: PlannedAlert, portId: String, portName: String, summary: String?) {
        val am = context.getSystemService(AlarmManager::class.java)
        val intent = Intent(context, TideAlertReceiver::class.java).apply {
            putExtra(TideAlertReceiver.EXTRA_KIND, a.kind.name)
            putExtra(TideAlertReceiver.EXTRA_EVENT_EPOCH, a.event.time.epochSecond)
            putExtra(TideAlertReceiver.EXTRA_HEIGHT, a.event.heightM)
            putExtra(TideAlertReceiver.EXTRA_COEF, a.event.coefficient ?: -1)
            putExtra(TideAlertReceiver.EXTRA_PORT_ID, portId)
            putExtra(TideAlertReceiver.EXTRA_PORT_NAME, portName)
            putExtra(TideAlertReceiver.EXTRA_SUMMARY, summary)
            putExtra(TideAlertReceiver.EXTRA_AT_TIME, a.fireAt == a.event.time)
        }
        val pi = PendingIntent.getBroadcast(context, a.id, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val at = a.fireAt.toEpochMilli()
        // canScheduleExactAlarms() n'existe qu'à partir d'Android 12 (API 31) ; avant, l'alarme exacte est libre.
        val exact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()
        try {
            if (exact) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            }
        } catch (e: SecurityException) {
            // Permission d'alarme exacte retirée entre-temps : repli inexact.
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
