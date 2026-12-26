package app.optijd.data

import app.optijd.lang.tr
import java.io.File
import java.net.HttpURLConnection
import java.net.URI
import java.net.UnknownHostException
import kotlinx.coroutines.withContext

/**
 * Tiny HTTPS client. Connections are not closed after a request, so Android reuses them:
 * that saves a new secure handshake for every letter you type in a search.
 */
class Http(private val userAgent: String) : Fetch {

    override suspend fun get(url: String, service: String): String = withContext(slow) {
        val (code, body) = try {
            val c = connect(url, 20_000)
            val code = c.responseCode
            code to ((if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty())
        } catch (e: IOException) {
            throw IOException(tr.noConnection(service), e)
        }
        when (code) {
            in 200..299 -> body
            429 -> throw IOException(tr.busy(service))
            else -> throw HttpError(code, tr.serviceError(service, code))
        }
    }

    override suspend fun warm(url: String): Unit = withContext(slow) {
        try {
            val c = connect(url, 5_000, "HEAD")
            c.responseCode
            (c.errorStream ?: c.inputStream)?.close() // back in the pool of open connections
        } catch (_: IOException) {
            // the real question will tell
        }
    }

    /** A small file from [url]. */
    suspend fun load(url: String): ByteArray = withContext(slow) {
        val c = connect(url, 60_000)
        if (c.responseCode != 200) throw IOException(tr.downloadCode(c.responseCode))
        c.inputStream.use { it.readBytes() }
    }

    /** Downloads [url] (following redirects) into [file]; [progress] gets 0..1. */
    suspend fun download(url: String, file: File, progress: (Float) -> Unit) = withContext(slow) {
        val c = try {
            connect(url, 60_000).also { it.responseCode }
        } catch (e: IOException) {
            throw IOException(tr.downloadFailed, e)
        }
        if (c.responseCode != 200) throw IOException(tr.downloadCode(c.responseCode))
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
            throw IOException(tr.downloadBroken, e)
        }
    }

    /**
     * Connected, at the second try if need be: Transitous has an IPv6 address too, and on a network where IPv6 is broken the
     * first try can hang.
     */
    private fun connect(url: String, readTimeout: Int, method: String = "GET"): HttpURLConnection = try {
        open(url, readTimeout, 3_000, method).also { it.connect() }
    } catch (e: UnknownHostException) {
        throw e // no internet at all
    } catch (_: IOException) {
        open(url, readTimeout, 10_000, method).also { it.connect() }
    }

    private fun open(url: String, readTimeout: Int, connectTimeout: Int, method: String) = (URI(url).toURL().openConnection() as HttpURLConnection).apply {
        requestMethod = method
        this.connectTimeout = connectTimeout
        this.readTimeout = readTimeout
        setRequestProperty("User-Agent", userAgent)
        setRequestProperty("Accept", "application/json")
    }
}
