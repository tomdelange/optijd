package app.optijd.system

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import app.optijd.model.Spot
import app.optijd.phone.mapsUrl

fun openMaps(context: Context, from: Spot, to: Spot, bike: Boolean): Boolean = try {
    context.startActivity(Intent(Intent.ACTION_VIEW, mapsUrl(from, to, bike).toUri()))
    true
} catch (_: ActivityNotFoundException) {
    false
}
