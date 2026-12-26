package app.optijd.system

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import app.optijd.R
import app.optijd.data.Tone
import app.optijd.phone.Listen
import app.optijd.phone.Sounding
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The sounds of the phone for the alarm or for the reminder of a step. */
class Sounds(private val what: Sounding) {
    val type = if (what == Sounding.ALARM) RingtoneManager.TYPE_ALARM else RingtoneManager.TYPE_NOTIFICATION
    val usage = if (what == Sounding.ALARM) AudioAttributes.USAGE_ALARM else AudioAttributes.USAGE_NOTIFICATION
    private val file = if (what == Sounding.ALARM) "wekker.geluid" else "herinnering.geluid"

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
            }.distinctBy { it.name }.let { all -> if (what == Sounding.REMINDER) short(all.map { it to length(context, it) }) else all }.sortedBy { it.name.lowercase() }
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
class AndroidListen(private val context: Context, private val what: Sounding) : Listen {
    private var player: MediaPlayer? = null

    override fun play(tone: Tone?) {
        stop()
        val uri = when {
            tone != null -> Uri.parse(tone.uri)
            what == Sounding.ALARM -> RingtoneManager.getActualDefaultRingtoneUri(context, Sounds(what).type) ?: return
            else -> Uri.parse("android.resource://${context.packageName}/${R.raw.seintje}")
        }
        val p = MediaPlayer()
        try {
            p.setAudioAttributes(AudioAttributes.Builder().setUsage(Sounds(what).usage).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
            p.setDataSource(context, uri)
            p.setOnPreparedListener { it.start() }
            p.prepareAsync()
            player = p
        } catch (_: Exception) {
            p.release()
        }
    }

    override fun stop() {
        player?.release()
        player = null
    }
}
