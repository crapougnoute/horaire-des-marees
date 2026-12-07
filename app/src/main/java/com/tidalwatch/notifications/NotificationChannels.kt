package com.tidalwatch.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import com.tidalwatch.R

object NotificationChannels {
    const val TIDE_ALERTS = "tide_alerts"
    const val UPDATES = "updates"

    fun create(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(TIDE_ALERTS, context.getString(R.string.channel_alerts), NotificationManager.IMPORTANCE_DEFAULT)
                .apply { description = context.getString(R.string.channel_alerts_desc) },
        )
        nm.createNotificationChannel(
            NotificationChannel(UPDATES, context.getString(R.string.channel_updates), NotificationManager.IMPORTANCE_LOW),
        )
    }
}
