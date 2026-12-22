package app.optijd.system

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import app.optijd.model.Spot
import java.util.Locale

/** The drive in Google Maps (the app, or the browser without it), filled in and ready: one tap on Start and you go. */
fun mapsUrl(from: Spot, to: Spot): String {
    fun point(s: Spot) = String.format(Locale.ROOT, "%.6f%%2C%.6f", s.lat, s.lon)
    return "https://www.google.com/maps/dir/?api=1&origin=${point(from)}&destination=${point(to)}&travelmode=driving"
}

fun openMaps(context: Context, from: Spot, to: Spot): Boolean = try {
    context.startActivity(Intent(Intent.ACTION_VIEW, mapsUrl(from, to).toUri()))
    true
} catch (_: ActivityNotFoundException) {
    false
}
