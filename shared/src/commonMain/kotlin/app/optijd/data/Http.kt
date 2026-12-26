package app.optijd.data

import kotlin.math.abs
import kotlin.math.roundToLong
import kotlinx.serialization.json.Json

internal val json = Json { ignoreUnknownKeys = true }

/** For in a url: "Station Zuid & co" → "Station%20Zuid%20%26%20co". */
internal fun enc(s: String): String = buildString {
    for (b in s.encodeToByteArray()) {
        val c = b.toInt().toChar()
        if (c in 'a'..'z' || c in 'A'..'Z' || c in '0'..'9' || c in "-_.*") append(c)
        else append('%').append((b.toInt() and 0xFF).toString(16).uppercase().padStart(2, '0'))
    }
}

/** [d] with exactly [digits] decimals and a point, in every language. */
fun fixed(d: Double, digits: Int): String {
    var ten = 1L
    repeat(digits) { ten *= 10 }
    val n = (abs(d) * ten).roundToLong()
    return (if (d < 0 && n > 0) "-" else "") + "${n / ten}.${(n % ten).toString().padStart(digits, '0')}"
}

internal fun coord(d: Double) = fixed(d, 6)

/** The server answered, but with an error [code]. */
class HttpError(val code: Int, message: String) : IOException(message)

/** GET → body; a test can answer with saved files instead of the internet. */
fun interface Fetch {
    /** Every failure is an [IOException] with a message for the screen; [service] says who failed. */
    suspend fun get(url: String, service: String): String

    /** Opens a connection to use soon: the first real question then doesn't have to wait for it. Sends nothing about you. */
    suspend fun warm(url: String) {}
}
