package app.optijd.system

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import android.os.SystemClock
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull

/** Both, so Android 12+ lets you choose "precies" or "ongeveer". */
val locationPermissions = arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)

fun hasLocation(context: Context) =
    locationPermissions.any { context.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }

/** Minutes since this fix was made. */
val Location.ageMinutes get() = (SystemClock.elapsedRealtimeNanos() - elapsedRealtimeNanos) / 60_000_000_000L

/**
 * Where the phone is: an accurate fix from the last minute if there is one, otherwise the best fix within [timeoutMs].
 * Plain LocationManager (no Google libraries). Null without permission, with location off, or when nothing comes.
 */
@SuppressLint("MissingPermission")
suspend fun currentLocation(context: Context, timeoutMs: Long = 10_000): Location? {
    if (!hasLocation(context)) return null
    val lm = context.getSystemService(LocationManager::class.java) ?: return null
    val providers = lm.getProviders(true) - LocationManager.PASSIVE_PROVIDER
    if (providers.isEmpty()) return null

    providers.mapNotNull { lm.getLastKnownLocation(it) }
        .filter { it.ageMinutes < 1 && it.accuracy <= 100f }
        .maxByOrNull { it.elapsedRealtimeNanos }
        ?.let { return it }

    var best: Location? = null
    val good = CompletableDeferred<Unit>()
    val listener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            if (best.let { it == null || location.accuracy < it.accuracy }) best = location
            if (location.accuracy <= 50f) good.complete(Unit)
        }

        // Below Android 11 these are not optional.
        override fun onProviderEnabled(provider: String) {}
        override fun onProviderDisabled(provider: String) {}

        @Deprecated("Only called below Android 10")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
    }
    try {
        providers.forEach { lm.requestLocationUpdates(it, 1_000L, 0f, listener, Looper.getMainLooper()) }
        withTimeoutOrNull(timeoutMs) { good.await() }
    } finally {
        lm.removeUpdates(listener)
    }
    return best
}
