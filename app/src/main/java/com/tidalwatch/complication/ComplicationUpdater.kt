package com.tidalwatch.complication

import android.content.ComponentName
import android.content.Context
import androidx.wear.watchface.complications.datasource.ComplicationDataSourceUpdateRequester

/** Demande au cadran de relire nos complications (après une synchro ou un changement de port). */
object ComplicationUpdater {
    private val services = listOf(
        HeightComplicationService::class.java,
        NextHighComplicationService::class.java,
        NextLowComplicationService::class.java,
        CoefficientComplicationService::class.java,
    )

    fun requestAll(context: Context) {
        services.forEach {
            ComplicationDataSourceUpdateRequester.create(context, ComponentName(context, it)).requestUpdateAll()
        }
    }
}
