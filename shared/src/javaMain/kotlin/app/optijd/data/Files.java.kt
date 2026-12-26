package app.optijd.data

import java.io.File
import java.util.UUID
import java.util.zip.GZIPInputStream
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

actual typealias IOException = java.io.IOException

actual val slow: CoroutineDispatcher get() = Dispatchers.IO

actual class Lock {
    actual fun <T> own(block: () -> T): T = synchronized(this, block)
}

actual object Files {
    /** Set at the start of the app: where the files are that come with it. */
    var assets: (name: String) -> ByteArray = { File("assets/$it").readBytes() }

    actual fun exists(path: String) = File(path).exists()
    actual fun read(path: String) = File(path).readBytes()
    actual fun write(path: String, bytes: ByteArray) {
        val tmp = File("$path.tmp")
        tmp.writeBytes(bytes)
        tmp.renameTo(File(path))
    }
    actual fun delete(path: String) {
        File(path).delete()
    }
    actual fun changed(path: String) = File(path).lastModified()
    actual fun asset(name: String) = assets(name)
}

actual fun gunzip(bytes: ByteArray): ByteArray = GZIPInputStream(bytes.inputStream()).use { it.readBytes() }

actual fun nameId(text: String): Long = UUID.nameUUIDFromBytes(text.toByteArray()).mostSignificantBits
