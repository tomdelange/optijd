package app.optijd.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.net.URLEncoder
import java.util.Locale

internal val json = Json { ignoreUnknownKeys = true }

internal fun enc(s: String): String = URLEncoder.encode(s, "UTF-8").replace("+", "%20")
internal fun coord(d: Double) = String.format(Locale.ROOT, "%.6f", d)

/** The server answered, but with an error [code]. */
class HttpError(val code: Int, message: String) : IOException(message)

/** GET → body; a test can answer with saved files instead of the internet. */
fun interface Fetch {
    suspend fun get(url: String, service: String): String
}

/**
 * Tiny HTTPS client. Connections are not closed after a request, so Android reuses them:
 * that saves a new secure handshake for every letter you type in a search.
 */
class Http(private val userAgent: String) : Fetch {

    /** GET → body. Every failure becomes an IOException with a message for the screen; [service] says who failed. */
    override suspend fun get(url: String, service: String): String = withContext(Dispatchers.IO) {
        val (code, body) = try {
            val c = open(url, 20_000)
            val code = c.responseCode
            code to ((if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty())
        } catch (e: IOException) {
            throw IOException("Geen verbinding met $service — staat je internet aan?", e)
        }
        when (code) {
            in 200..299 -> body
            429 -> throw IOException("$service is even druk — probeer het zo opnieuw")
            else -> throw HttpError(code, "$service gaf een fout (code $code)")
        }
    }

    /** Downloads [url] (following redirects) into [file]; [progress] gets 0..1. */
    suspend fun download(url: String, file: File, progress: (Float) -> Unit) = withContext(Dispatchers.IO) {
        val c = try {
            open(url, 60_000).also { it.responseCode }
        } catch (e: IOException) {
            throw IOException("Downloaden lukt niet — staat je internet aan?", e)
        }
        if (c.responseCode != 200) throw IOException("Downloaden lukt niet (code ${c.responseCode})")
        val total = c.contentLengthLong
        try {
            c.inputStream.use { input ->
                file.outputStream().use { out ->
                    val buffer = ByteArray(64 * 1024)
                    var done = 0L
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        out.write(buffer, 0, n)
                        done += n
                        if (total > 0) progress(done.toFloat() / total)
                    }
                }
            }
        } catch (e: IOException) {
            throw IOException("Downloaden onderbroken — probeer het opnieuw", e)
        }
    }

    private fun open(url: String, readTimeout: Int) = (URI(url).toURL().openConnection() as HttpURLConnection).apply {
        connectTimeout = 10_000
        this.readTimeout = readTimeout
        setRequestProperty("User-Agent", userAgent)
        setRequestProperty("Accept", "application/json")
    }
}
