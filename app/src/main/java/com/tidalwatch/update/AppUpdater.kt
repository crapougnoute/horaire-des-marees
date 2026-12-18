package com.tidalwatch.update

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.provider.Settings
import com.tidalwatch.BuildConfig
import com.tidalwatch.appContainer
import kotlinx.coroutines.CancellationException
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

    init {
        // Reste d'un téléchargement précédent (interrompu, ou déjà copié dans la session d'installation).
        runCatching { File(context.cacheDir, "update.apk").delete() }
    }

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
            try {
                val conn = open("$BASE/version.txt")
                try {
                    conn.inputStream.use { it.bufferedReader().readText().trim().toInt() }
                } finally {
                    conn.disconnect()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
        }
        if (latest == null) {
            // Échec (hors ligne…) : on note la tentative pour ne pas relancer une requête à chaque reprise ;
            // nouveau contrôle possible RETRY_AFTER_FAILURE_MS plus tard (et non après 12 h).
            prefs.edit().putLong("lastCheck", now - CHECK_INTERVAL_MS + RETRY_AFTER_FAILURE_MS).apply()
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
            try {
                val conn = open("$BASE/horaire-des-marees.apk")
                try {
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
                } finally {
                    conn.disconnect()
                }
                install(apk)
                true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                false
            } finally {
                // Le fichier est déjà copié dans la session d'installation (ou inutile en cas d'échec).
                runCatching { apk.delete() }
            }
        }
        _state.value = if (ok) UpdateState.Installing else UpdateState.Failed
    }

    /** Résultat final de l'installation (reçu par [InstallResultReceiver]) : sort l'interface de « Installing ». */
    internal fun onInstallResult(status: Int) {
        runCatching { File(context.cacheDir, "update.apk").delete() }
        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> Unit // confirmation système en cours
            PackageInstaller.STATUS_SUCCESS -> _state.value = UpdateState.Idle // l'application est remplacée
            else -> _state.value = UpdateState.Failed // échec, annulation, conflit, stockage, etc.
        }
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
        try {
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
        } catch (e: Exception) {
            // Session ouverte mais jamais validée : on la libère pour ne pas laisser de session orpheline.
            runCatching { installer.abandonSession(id) }
            throw e
        }
    }

    /** Ouvre la connexion ; en cas de code HTTP non 2xx ou d'erreur, la ferme avant de lever. */
    private fun open(url: String): HttpURLConnection {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 15_000
            conn.readTimeout = 30_000
            conn.instanceFollowRedirects = true // GitHub redirige vers son stockage de fichiers
            if (conn.responseCode !in 200..299) error("HTTP ${conn.responseCode}")
        } catch (e: Exception) {
            conn.disconnect()
            throw e
        }
        return conn
    }

    companion object {
        const val BASE = "https://github.com/crapougnoute/horaire-des-marees/releases/latest/download"
        private const val CHECK_INTERVAL_MS = 12 * 3600 * 1000L
        /** Après un échec réseau, on retente au plus tôt après ce délai. */
        private const val RETRY_AFTER_FAILURE_MS = 3600 * 1000L
    }
}

/** Reçoit le résultat de l'installation ; affiche la confirmation système si elle est demandée. */
class InstallResultReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, -1)
        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            @Suppress("DEPRECATION")
            val confirm = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT) ?: return
            context.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
        if (status != -1) runCatching { context.appContainer.updater.onInstallResult(status) }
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
