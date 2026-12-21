package app.optijd.system

import android.app.Application
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import androidx.core.content.IntentCompat
import app.optijd.OptijdApp
import app.optijd.data.Release
import app.optijd.data.Releases
import app.optijd.data.isNewer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** What the Updates part of Instellingen shows. */
sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Available(val release: Release) : UpdateState
    data class Downloading(val release: Release, val progress: Float) : UpdateState
    data class Installing(val release: Release) : UpdateState
    data class Failed(val message: String, val release: Release?) : UpdateState
}

/**
 * Updates optijd from GitHub Releases: check → download the APK → hand it to Android's installer.
 * The first time Android asks you to confirm (and to allow "installeren van onbekende apps");
 * after that it may install without asking. Android closes the app when the update is in.
 */
class Updater(private val app: Application, private val releases: Releases, val version: String) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val file = File(app.cacheDir, "optijd-update.apk")
    private val mutable = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = mutable.asStateFlow()
    private var job: Job? = null

    init {
        scope.launch(Dispatchers.IO) { file.delete() } // left over from the last update
    }

    /** Look for a newer version. [quiet] = the daily check: no "busy" and no error on screen. */
    fun check(quiet: Boolean = false) {
        if (job?.isActive == true) return
        job = scope.launch {
            val before = state.value
            if (!quiet) mutable.value = UpdateState.Checking
            mutable.value = try {
                val release = releases.latest()
                when {
                    release != null && isNewer(release.version, version) -> UpdateState.Available(release)
                    quiet -> before
                    else -> UpdateState.UpToDate
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (quiet) before else UpdateState.Failed(e.message ?: "Zoeken naar een update lukt niet", null)
            }
        }
    }

    /** May optijd install apps? (Android: Instellingen → Apps → Installeren van onbekende apps.) */
    val canInstall get() = app.packageManager.canRequestPackageInstalls()

    fun update(release: Release) {
        if (job?.isActive == true) return
        job = scope.launch {
            try {
                mutable.value = UpdateState.Downloading(release, 0f)
                releases.download(release, file) { mutable.value = UpdateState.Downloading(release, it) }
                mutable.value = UpdateState.Installing(release)
                withContext(Dispatchers.IO) { install() }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                mutable.value = UpdateState.Failed(e.message ?: "Bijwerken lukt niet", release)
            }
        }
    }

    /** Android's answer came back without success (from [InstallReceiver]). */
    internal fun failed(message: String) {
        val release = (state.value as? UpdateState.Installing)?.release
        mutable.value = UpdateState.Failed(message, release)
    }

    private fun install() {
        val installer = app.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(app.packageName)
            if (Build.VERSION.SDK_INT >= 31) setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        val id = installer.createSession(params)
        installer.openSession(id).use { session ->
            session.openWrite("optijd.apk", 0, file.length()).use { out ->
                file.inputStream().use { it.copyTo(out) }
                session.fsync(out)
            }
            val mutableFlag = if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0
            val done = PendingIntent.getBroadcast(app, id, Intent(app, InstallReceiver::class.java), PendingIntent.FLAG_UPDATE_CURRENT or mutableFlag)
            session.commit(done.intentSender)
        }
    }
}

/** Hears back from Android's installer: show its confirm screen, or report why it did not work. */
class InstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val updater = (context.applicationContext as OptijdApp).updater
        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirm = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_INTENT, Intent::class.java) ?: return
                context.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            PackageInstaller.STATUS_SUCCESS -> Unit // Android restarts optijd's process with the new version
            PackageInstaller.STATUS_FAILURE_ABORTED -> updater.failed("Bijwerken geannuleerd")
            else -> updater.failed("Installeren mislukt: " + (intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE) ?: "onbekende fout"))
        }
    }
}
