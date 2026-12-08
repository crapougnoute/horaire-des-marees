package com.tidalwatch.update

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.provider.Settings
import com.tidalwatch.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** État de la mise à jour, affiché par l'interface. */
sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Available(val versionCode: Int) : UpdateState
    data class Downloading(val percent: Int) : UpdateState
    /** Android demande l'autorisation d'installer des applications depuis Horaire des Marées. */
    data object NeedsPermission : UpdateState
    data object Installing : UpdateState
    data object Failed : UpdateState
}

/**
 * Mise à jour depuis la dernière version publiée sur GitHub par la CI :
 * `version.txt` (numéro de version) et `horaire-des-marees.apk`.
 * Android impose une confirmation de l'utilisateur pour installer : un seul appui.
 */
class AppUpdater(private val context: Context) {
    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    private val prefs = context.getSharedPreferences("update", Context.MODE_PRIVATE)

    /** Vérifie s'il existe une version plus récente. Silencieux en cas d'absence de réseau. */
    suspend fun check(force: Boolean = false): Int? {
        // Version d'essai : la release publiée est l'application normale (autre identifiant), rien à proposer.
        if (BuildConfig.BETA) { if (force) _state.value = UpdateState.UpToDate; return null }
        val now = System.currentTimeMillis()
        if (!force && now - prefs.getLong("lastCheck", 0) < CHECK_INTERVAL_MS) {
            return prefs.getInt("latest", 0).takeIf { it > BuildConfig.VERSION_CODE }
                ?.also { _state.value = UpdateState.Available(it) }
        }
        if (force) _state.value = UpdateState.Checking
        val latest = withContext(Dispatchers.IO) {
            runCatching { get("$BASE/version.txt").use { it.bufferedReader().readText().trim().toInt() } }.getOrNull()
        }
        if (latest == null) {
            if (force) _state.value = UpdateState.Failed
            return null
        }
        prefs.edit().putLong("lastCheck", now).putInt("latest", latest).apply()
        return if (latest > BuildConfig.VERSION_CODE) {
            _state.value = UpdateState.Available(latest); latest
        } else {
            if (force) _state.value = UpdateState.UpToDate
            null
        }
    }

    /** Télécharge puis lance l'installation (Android affiche sa fenêtre de confirmation). */
    suspend fun downloadAndInstall() {
        if (!context.packageManager.canRequestPackageInstalls()) {
            _state.value = UpdateState.NeedsPermission
            return
        }
        val apk = File(context.cacheDir, "update.apk")
        val ok = withContext(Dispatchers.IO) {
            runCatching {
                val conn = open("$BASE/horaire-des-marees.apk")
                val total = conn.contentLengthLong.coerceAtLeast(1)
                conn.inputStream.use { input ->
                    apk.outputStream().use { out ->
                        val buf = ByteArray(64 * 1024)
                        var done = 0L
                        while (true) {
                            val n = input.read(buf)
                            if (n < 0) break
                            out.write(buf, 0, n)
                            done += n
                            _state.value = UpdateState.Downloading((done * 100 / total).toInt().coerceIn(0, 100))
                        }
                    }
                }
                install(apk)
            }.isSuccess
        }
        _state.value = if (ok) UpdateState.Installing else UpdateState.Failed
    }

    /** Ouvre le réglage « Installer des applis inconnues » pour cette application. */
    fun permissionIntent(): Intent =
        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun onPermissionReturned() {
        if (_state.value == UpdateState.NeedsPermission) {
            _state.value = prefs.getInt("latest", 0).let { UpdateState.Available(it) }
        }
    }

    private fun install(apk: File) {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
            .apply { setAppPackageName(context.packageName) }
        val id = installer.createSession(params)
        installer.openSession(id).use { session ->
            session.openWrite("app.apk", 0, apk.length()).use { out ->
                apk.inputStream().use { it.copyTo(out) }
                session.fsync(out)
            }
            val callback = PendingIntent.getBroadcast(
                context, id, Intent(context, InstallResultReceiver::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
            )
            session.commit(callback.intentSender)
        }
    }

    private fun open(url: String): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
            instanceFollowRedirects = true // GitHub redirige vers son stockage de fichiers
            if (responseCode !in 200..299) error("HTTP $responseCode")
        }

    private fun get(url: String) = open(url).inputStream

    companion object {
        const val BASE = "https://github.com/crapougnoute/horaire-des-marees/releases/latest/download"
        private const val CHECK_INTERVAL_MS = 12 * 3600 * 1000L
    }
}

/** Reçoit le résultat de l'installation ; affiche la confirmation système si elle est demandée. */
class InstallResultReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, -1) == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            @Suppress("DEPRECATION")
            val confirm = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT) ?: return
            context.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}

/** Notification « mise à jour disponible » ; un appui ouvre l'application. */
object UpdateNotifier {
    fun notify(context: Context) {
        if (androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) !=
            android.content.pm.PackageManager.PERMISSION_GRANTED
        ) return
        val open = PendingIntent.getActivity(
            context, 0,
            context.packageManager.getLaunchIntentForPackage(context.packageName),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = androidx.core.app.NotificationCompat.Builder(context, com.tidalwatch.notifications.NotificationChannels.UPDATES)
            .setSmallIcon(com.tidalwatch.R.drawable.ic_wave)
            .setContentTitle(context.getString(com.tidalwatch.R.string.update_available))
            .setContentText(context.getString(com.tidalwatch.R.string.update_notif_text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        androidx.core.app.NotificationManagerCompat.from(context).notify(4242, n)
    }
}
