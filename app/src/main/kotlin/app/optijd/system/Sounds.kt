package app.optijd.system

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import app.optijd.R
import app.optijd.data.Tone
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** What makes a sound: the alarm, or the reminder of a step. Each with its own list of sounds that come with the phone. */
enum class Sounding(val type: Int, val usage: Int, private val file: String) {
    ALARM(RingtoneManager.TYPE_ALARM, AudioAttributes.USAGE_ALARM, "wekker.geluid"),
    REMINDER(RingtoneManager.TYPE_NOTIFICATION, AudioAttributes.USAGE_NOTIFICATION, "herinnering.geluid");

    /**
     * A copy of the chosen sound, or null for the standard one. In the storage that is open before you unlock the phone: when
     * the phone restarts at night, the sounds of the phone can't be read yet, and the alarm must still sound right.
     */
    fun chosen(context: Context): File? = copy(context).takeIf { it.length() > 0 }

    private fun copy(context: Context) = File(context.createDeviceProtectedStorageContext().filesDir, file)

    /** Keeps [tone] for later; null = the standard sound. In order, so the last one you tapped wins. */
    fun keep(context: Context, tone: Tone?) {
        val app = context.applicationContext
        line.launch {
            val to = copy(app)
            if (tone == null) to.delete() else try {
                val part = File(to.path + ".deel")
                (app.contentResolver.openInputStream(Uri.parse(tone.uri)) ?: throw IOException()).use { from -> part.outputStream().use { from.copyTo(it) } }
                if (!part.renameTo(to)) throw IOException()
            } catch (_: Exception) { // gone or not allowed: rather the standard sound than the wrong one
                to.delete()
            }
        }
    }

    /** The sounds of the phone, by name. For a reminder only the short ones: that list also has whole tunes. */
    suspend fun tones(context: Context): List<Tone> = withContext(Dispatchers.IO) {
        try {
            val manager = RingtoneManager(context.applicationContext).also { it.setType(type) }
            manager.cursor.use { c ->
                buildList {
                    while (c.moveToNext()) {
                        val name = c.getString(RingtoneManager.TITLE_COLUMN_INDEX) ?: continue
                        add(Tone(manager.getRingtoneUri(c.position).toString(), name))
                    }
                }
            }.distinctBy { it.name }.let { all -> if (this@Sounding == REMINDER) short(all.map { it to length(context, it) }) else all }.sortedBy { it.name.lowercase() }
        } catch (_: Exception) { // some phones have their own way of keeping sounds
            emptyList()
        }
    }

    /** In milliseconds; what can't be measured counts as long. */
    private fun length(context: Context, tone: Tone): Long {
        val meta = MediaMetadataRetriever()
        return try {
            meta.setDataSource(context, Uri.parse(tone.uri))
            meta.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLong() ?: Long.MAX_VALUE
        } catch (_: Exception) {
            Long.MAX_VALUE
        } finally {
            meta.release()
        }
    }

    private companion object {
        val line = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))
    }
}

/** The sounds of at most 1.5 s. A phone with hardly any of those: its shortest ones. */
internal fun short(all: List<Pair<Tone, Long>>): List<Tone> {
    val byLength = all.sortedBy { it.second }
    return byLength.take(maxOf(8, byLength.count { it.second <= 1500 })).map { it.first }
}

/** Lets you hear a sound once while you choose. */
class Listen(private val context: Context, private val what: Sounding) {
    private var player: MediaPlayer? = null

    fun play(tone: Tone?) {
        stop()
        val uri = when {
            tone != null -> Uri.parse(tone.uri)
            what == Sounding.ALARM -> RingtoneManager.getActualDefaultRingtoneUri(context, what.type) ?: return
            else -> Uri.parse("android.resource://${context.packageName}/${R.raw.seintje}")
        }
        val p = MediaPlayer()
        try {
            p.setAudioAttributes(AudioAttributes.Builder().setUsage(what.usage).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
            p.setDataSource(context, uri)
            p.setOnPreparedListener { it.start() }
            p.prepareAsync()
            player = p
        } catch (_: Exception) {
            p.release()
        }
    }

    fun stop() {
        player?.release()
        player = null
    }
}
