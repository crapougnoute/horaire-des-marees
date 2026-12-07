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
        // Alerte périmée (montre éteinte au moment prévu) : on n'affiche rien plutôt qu'une info fausse.
        if (eventTime.isBefore(Instant.now())) return
        val port = PortCatalog.byId(intent.getStringExtra(EXTRA_PORT_ID)) ?: return
        val fmt = TideFormat()
        val time = fmt.time(eventTime, port.timeZone)
        val height = fmt.height(intent.getDoubleExtra(EXTRA_HEIGHT, 0.0))
        val coef = intent.getIntExtra(EXTRA_COEF, -1)
        val title = when (kind) {
            AlertKind.HIGH -> context.getString(R.string.alert_high_title, time)
            AlertKind.LOW -> context.getString(R.string.alert_low_title, time)
            AlertKind.COEFFICIENT -> context.getString(R.string.alert_coef_title, coef)
        }
        var text = when (kind) {
            AlertKind.COEFFICIENT -> context.getString(R.string.alert_coef_text, port.name, time, height)
            else -> context.getString(R.string.alert_text, port.name, height)
        }
        if (intent.getBooleanExtra(EXTRA_DEMO, false)) text = context.getString(R.string.demo_prefix) + " " + text

        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(context, NotificationChannels.TIDE_ALERTS)
            .setSmallIcon(R.drawable.ic_wave)
            .setContentTitle(title)
            .setContentText(text)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(open)
            .setTimeoutAfter(java.time.Duration.between(Instant.now(), eventTime).toMillis().coerceAtLeast(60_000))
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
        const val EXTRA_DEMO = "demo"
    }
}
