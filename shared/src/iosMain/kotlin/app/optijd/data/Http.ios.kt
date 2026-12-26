package app.optijd.data

import app.optijd.lang.tr
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine
import platform.Foundation.NSData
import platform.Foundation.NSHTTPURLResponse
import platform.Foundation.NSMutableURLRequest
import platform.Foundation.NSURL
import platform.Foundation.NSURLRequestReloadIgnoringLocalCacheData
import platform.Foundation.NSURLSession
import platform.Foundation.NSURLSessionConfiguration
import platform.Foundation.dataTaskWithRequest
import platform.Foundation.setHTTPMethod
import platform.Foundation.setValue

/** Tiny HTTPS client on top of what iOS has: it keeps connections open by itself. */
class Http(private val userAgent: String) : Fetch {
    private val session = NSURLSession.sessionWithConfiguration(
        NSURLSessionConfiguration.ephemeralSessionConfiguration.apply { requestCachePolicy = NSURLRequestReloadIgnoringLocalCacheData },
    )

    override suspend fun get(url: String, service: String): String {
        val (code, body) = try {
            ask(url, 20.0)
        } catch (e: IOException) {
            throw IOException(tr.noConnection(service), e)
        }
        return when (code) {
            in 200..299 -> body?.toBytes()?.decodeToString().orEmpty()
            429 -> throw IOException(tr.busy(service))
            else -> throw HttpError(code, tr.serviceError(service, code))
        }
    }

    override suspend fun warm(url: String) {
        try {
            ask(url, 5.0, "HEAD")
        } catch (_: IOException) {
            // the real question will tell
        }
    }

    /** A small file from [url]. */
    suspend fun load(url: String): ByteArray {
        val (code, body) = ask(url, 60.0)
        return body?.takeIf { code == 200 }?.toBytes() ?: throw IOException(tr.downloadCode(code))
    }

    private suspend fun ask(url: String, seconds: Double, method: String = "GET"): Pair<Int, NSData?> = suspendCancellableCoroutine { next ->
        val address = NSURL.URLWithString(url) ?: return@suspendCancellableCoroutine next.resumeWithException(IOException(url))
        val request = NSMutableURLRequest(address).apply {
            setHTTPMethod(method)
            setTimeoutInterval(seconds)
            setValue(userAgent, "User-Agent")
            setValue("application/json", "Accept")
        }
        val task = session.dataTaskWithRequest(request) { data, response, error ->
            if (!next.isActive) return@dataTaskWithRequest
            if (error != null) next.resumeWithException(IOException(error.localizedDescription))
            else next.resume(((response as? NSHTTPURLResponse)?.statusCode?.toInt() ?: 0) to data)
        }
        next.invokeOnCancellation { task.cancel() }
        task.resume()
    }
}
