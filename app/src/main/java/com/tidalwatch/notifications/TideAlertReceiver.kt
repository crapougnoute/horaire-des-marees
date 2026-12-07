package com.tidalwatch.notifications

import android.Manifest
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.tidalwatch.R
import com.tidalwatch.core.alerts.AlertKind
import com.tidalwatch.core.catalog.PortCatalog
import com.tidalwatch.core.format.TideFormat
import com.tidalwatch.ui.MainActivity
import java.time.Instant

/** Affiche une alerte de marée. */
class TideAlertReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val kind = intent.getStringExtra(EXTRA_KIND)?.let { runCatching { AlertKind.valueOf(it) }.getOrNull() } ?: return
        val eventTime = Instant.ofEpochSecond(intent.getLongExtra(EXTRA_EVENT_EPOCH, 0))
        // Alerte périmée (appareil éteint au moment prévu) : on n'affiche rien plutôt qu'une info fausse.
        // Marge d'1 min pour l'alerte « à l'heure de la marée ».
        if (eventTime.plusSeconds(60).isBefore(Instant.now())) return
        val port = PortCatalog.byId(intent.getStringExtra(EXTRA_PORT_ID)) ?: return
        val fmt = TideFormat()
        val time = fmt.time(eventTime, port.timeZone)
        val height = fmt.height(intent.getDoubleExtra(EXTRA_HEIGHT, 0.0))
        val coef = intent.getIntExtra(EXTRA_COEF, -1)
        val summary = intent.getStringExtra(EXTRA_SUMMARY)
        val atTime = intent.getBooleanExtra(EXTRA_AT_TIME, false)
        val title = when (kind) {
            AlertKind.HIGH -> context.getString(if (atTime) R.string.alert_high_now else R.string.alert_high_title, time)
            AlertKind.LOW -> context.getString(if (atTime) R.string.alert_low_now else R.string.alert_low_title, time)
            AlertKind.COEFFICIENT -> context.getString(R.string.alert_coef_title, coef)
            AlertKind.DAILY -> context.getString(R.string.alert_daily_title, port.name)
        }
        val text = when (kind) {
            AlertKind.COEFFICIENT -> context.getString(R.string.alert_coef_text, port.name, time, height)
            AlertKind.DAILY -> summary ?: return
            else -> context.getString(R.string.alert_text, port.name, height)
        }
        // Le résumé reste affiché 12 h, l'alerte « c'est l'heure » 30 min ; les autres disparaissent à l'heure de la marée.
        val timeout = if (kind == AlertKind.DAILY) java.time.Duration.ofHours(12).toMillis()
        else if (atTime) java.time.Duration.ofMinutes(30).toMillis()
        else java.time.Duration.between(Instant.now(), eventTime).toMillis().coerceAtLeast(60_000)

        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(context, NotificationChannels.TIDE_ALERTS)
            .setSmallIcon(R.drawable.ic_wave)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(open)
            .setTimeoutAfter(timeout)
            .build()
        NotificationManagerCompat.from(context).notify(eventTime.epochSecond.toInt() + kind.ordinal, n)
    }

    companion object {
        const val EXTRA_KIND = "kind"
        const val EXTRA_EVENT_EPOCH = "event_epoch"
        const val EXTRA_HEIGHT = "height"
        const val EXTRA_COEF = "coef"
        const val EXTRA_PORT_ID = "port_id"
        const val EXTRA_PORT_NAME = "port_name"
        const val EXTRA_SUMMARY = "summary"
        const val EXTRA_AT_TIME = "at_time"
    }
}
