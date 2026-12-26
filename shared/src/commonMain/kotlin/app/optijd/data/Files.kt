package app.optijd.data

import kotlinx.coroutines.CoroutineDispatcher

/** No internet, a full disk, a file that is gone: something outside the app that can go wrong. */
expect open class IOException(message: String?, cause: Throwable?) : Exception {
    constructor(message: String?)
    constructor()
}

/** Where slow things happen that wait for the disk or the internet. */
expect val slow: CoroutineDispatcher

/** One at a time: the background check writes too. */
expect class Lock() {
    fun <T> own(block: () -> T): T
}

/** The files of the app, by their whole path. */
expect object Files {
    fun exists(path: String): Boolean

    /** @throws IOException when it is not there or can't be read */
    fun read(path: String): ByteArray

    /** First a temporary file, then swap: a crash halfway never leaves half a file. */
    fun write(path: String, bytes: ByteArray)
    fun delete(path: String)

    /** When it was last changed, in ms; 0 = not there. */
    fun changed(path: String): Long

    /** Something that comes with the app: "jams.bin". */
    fun asset(name: String): ByteArray
}

fun Files.readText(path: String) = read(path).decodeToString()
fun Files.write(path: String, text: String) = write(path, text.encodeToByteArray())

expect fun gunzip(bytes: ByteArray): ByteArray

/** Always the same number for the same [text]. */
expect fun nameId(text: String): Long
