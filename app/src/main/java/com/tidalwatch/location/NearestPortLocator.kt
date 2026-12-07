package com.tidalwatch.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.CancellationSignal
import androidx.core.content.ContextCompat
import com.tidalwatch.core.catalog.PortCatalog
import com.tidalwatch.core.model.Port
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/**
 * Localisation facultative : position approximative (réseau/fused, à défaut GPS) puis port le plus proche.
 * Aucune dépendance Google Play Services : API LocationManager du système (Wear OS 3+).
 */
class NearestPortLocator(private val context: Context) {

    fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    suspend fun locate(): Pair<Port, Double>? {
        if (!hasPermission()) return null
        val lm = context.getSystemService(LocationManager::class.java) ?: return null
        val enabled = lm.getProviders(true)
        val provider = listOf("fused", LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER)
            .firstOrNull { it in enabled } ?: return null
        val location: Location = withTimeoutOrNull(20_000) {
            suspendCancellableCoroutine<Location?> { cont ->
                val signal = CancellationSignal()
                cont.invokeOnCancellation { signal.cancel() }
                lm.getCurrentLocation(provider, signal, context.mainExecutor) { loc -> cont.resume(loc) }
            }
        } ?: enabled.firstNotNullOfOrNull { lm.getLastKnownLocation(it) } ?: return null
        return PortCatalog.nearest(location.latitude, location.longitude)
    }
}
