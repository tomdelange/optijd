@file:OptIn(BetaInteropApi::class, ExperimentalForeignApi::class)

package app.optijd.data

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.convert
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import platform.CoreCrypto.CC_MD5
import platform.CoreCrypto.CC_MD5_DIGEST_LENGTH
import platform.Foundation.NSBundle
import platform.Foundation.NSData
import platform.Foundation.NSDate
import platform.Foundation.NSFileManager
import platform.Foundation.NSFileModificationDate
import platform.Foundation.NSRecursiveLock
import platform.Foundation.create
import platform.Foundation.dataWithContentsOfFile
import platform.Foundation.timeIntervalSince1970
import platform.Foundation.writeToFile
import platform.posix.memcpy
import platform.zlib.Z_BUF_ERROR
import platform.zlib.Z_NO_FLUSH
import platform.zlib.Z_OK
import platform.zlib.Z_STREAM_END
import platform.zlib.inflate
import platform.zlib.inflateEnd
import platform.zlib.inflateInit2
import platform.zlib.z_stream

actual open class IOException actual constructor(message: String?, cause: Throwable?) : Exception(message, cause) {
    actual constructor(message: String?) : this(message, null)
    actual constructor() : this(null, null)
}

actual val slow: CoroutineDispatcher get() = Dispatchers.IO

actual class Lock {
    private val lock = NSRecursiveLock()
    actual fun <T> own(block: () -> T): T {
        lock.lock()
        try {
            return block()
        } finally {
            lock.unlock()
        }
    }
}

actual object Files {
    private val disk get() = NSFileManager.defaultManager

    actual fun exists(path: String): Boolean = disk.fileExistsAtPath(path)
    actual fun read(path: String): ByteArray = NSData.dataWithContentsOfFile(path)?.toBytes() ?: throw IOException(path)
    actual fun write(path: String, bytes: ByteArray) {
        if (!bytes.data().writeToFile(path, atomically = true)) throw IOException(path)
    }
    actual fun delete(path: String) {
        disk.removeItemAtPath(path, null)
    }
    actual fun changed(path: String): Long =
        ((disk.attributesOfItemAtPath(path, null)?.get(NSFileModificationDate) as? NSDate)?.timeIntervalSince1970?.times(1000))?.toLong() ?: 0

    /** In the app they are in the folder "assets", as on Android. */
    actual fun asset(name: String): ByteArray = read(NSBundle.mainBundle.bundlePath + "/assets/" + name)
}

fun NSData.toBytes(): ByteArray = ByteArray(length.toInt()).also { to -> if (to.isNotEmpty()) to.usePinned { memcpy(it.addressOf(0), bytes, length) } }
fun ByteArray.data(): NSData = if (isEmpty()) NSData() else usePinned { NSData.create(bytes = it.addressOf(0), length = size.convert()) }

actual fun gunzip(bytes: ByteArray): ByteArray = memScoped {
    val z = alloc<z_stream>()
    if (bytes.isEmpty() || inflateInit2(z.ptr, 16 + 15) != Z_OK) throw IOException("gzip") // 16 = with the head of a gzip file
    val parts = mutableListOf<ByteArray>()
    try {
        bytes.usePinned { from ->
            z.next_in = from.addressOf(0).reinterpret()
            z.avail_in = bytes.size.convert()
            while (true) {
                val part = ByteArray(1 shl 18)
                val result = part.usePinned { to ->
                    z.next_out = to.addressOf(0).reinterpret()
                    z.avail_out = part.size.convert()
                    inflate(z.ptr, Z_NO_FLUSH)
                }
                val n = part.size - z.avail_out.toInt()
                parts += if (n == part.size) part else part.copyOf(n)
                if (result == Z_STREAM_END) break
                if (result != Z_OK || n == 0 && result == Z_BUF_ERROR) throw IOException("gzip")
            }
        }
    } finally {
        inflateEnd(z.ptr)
    }
    val all = ByteArray(parts.sumOf { it.size })
    var at = 0
    for (p in parts) {
        p.copyInto(all, at)
        at += p.size
    }
    all
}

/** The same number as on Android: the first half of an MD5 id. */
actual fun nameId(text: String): Long {
    val hash = UByteArray(CC_MD5_DIGEST_LENGTH)
    val bytes = text.encodeToByteArray()
    bytes.usePinned { from -> hash.usePinned { CC_MD5(if (bytes.isEmpty()) null else from.addressOf(0), bytes.size.convert(), it.addressOf(0)) } }
    hash[6] = (hash[6].toInt() and 0x0F or 0x30).toUByte()
    return (0 until 8).fold(0L) { n, i -> (n shl 8) or hash[i].toLong() }
}
