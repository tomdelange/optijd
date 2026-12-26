package app.optijd.ui

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import app.optijd.phone.Permit
import kotlinx.coroutines.CancellationException

/** What Android calls it; empty = nothing to ask on this phone. */
val Permit.names: Array<String> get() = when (this) {
    // Android 13+ asks you; before that it is always allowed (unless you switched it off).
    Permit.ALARM, Permit.NOTIFY -> if (Build.VERSION.SDK_INT >= 33) arrayOf(Manifest.permission.POST_NOTIFICATIONS) else emptyArray()
    // Both, so Android 12+ lets you choose "precies" or "ongeveer".
    Permit.LOCATION -> arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
    Permit.AGENDA -> arrayOf(Manifest.permission.READ_CALENDAR)
}

@Composable
actual fun rememberAsk(what: Permit, done: (Boolean) -> Unit): () -> Unit {
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted -> done(granted.values.any { it }) }
    return { what.names.let { if (it.isEmpty()) done(false) else ask.launch(it) } }
}

@Composable
actual fun rememberInstall(done: () -> Unit): () -> Unit {
    val context = LocalContext.current
    val allow = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { done() }
    return { allow.launch(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, android.net.Uri.parse("package:${context.packageName}"))) }
}

@Composable
actual fun Back(on: Boolean, action: () -> Unit) = BackHandler(on, action)

@Composable
actual fun BackSwipe(on: Boolean, move: suspend (Float) -> Unit, cancel: () -> Unit, action: () -> Unit) = PredictiveBackHandler(on) { gesture ->
    try {
        gesture.collect { move(it.progress) }
        action()
    } catch (e: CancellationException) {
        cancel()
        throw e
    }
}
