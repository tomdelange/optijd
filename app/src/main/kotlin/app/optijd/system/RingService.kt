package app.optijd.system

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.media.ToneGenerator
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.provider.Settings
import app.optijd.OptijdApp
import app.optijd.R
import app.optijd.RingActivity
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val CHANNEL = "wekker"

/** Nobody there: it stops by itself after this long. The extra alarms still come. */
private val MAX = 10.minutes

internal val clock: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

/** "07:20 en 07:30" */
fun List<LocalDateTime>.clocks() = map { it.format(clock) }.distinct().let { t ->
    if (t.size < 2) t.joinToString() else t.dropLast(1).joinToString() + " en " + t.last()
}

/** Makes the sound, shakes and shows the alarm screen, until [Ringer.ringing] is null. A service, so Android lets it go on. */
class RingService : Service() {
    private val ringer get() = (application as OptijdApp).ringer
    private val scope = CoroutineScope(Dispatchers.Main.immediate)
    private var player: MediaPlayer? = null
    private var tone: ToneGenerator? = null
    private var limit: Job? = null
    private var watch: Job? = null
    private val sound = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
    private val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT).setAudioAttributes(sound).build() // music pauses
    private val awake by lazy { getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "optijd:wekker") }

    override fun onBind(intent: Intent?) = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            STOP -> ringer.stop()
            AWAKE -> ringer.stop(awake = true)
        }
        val r = ringer.ringing.value
        val note = notification(r)
        if (Build.VERSION.SDK_INT >= 34) startForeground(ID, note, ServiceInfo.FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED) else startForeground(ID, note)
        if (watch == null) watch = scope.launch { ringer.ringing.collect { if (it == null) stopSelf() } } // only now: first in the foreground
        if (r != null && intent?.action == null) start()
        return START_NOT_STICKY
    }

    /** Also when the next alarm goes off while this one still rings: then the 10 minutes start again. */
    private fun start() {
        awake.acquire(MAX.inWholeMilliseconds + 60_000)
        limit?.cancel()
        limit = scope.launch {
            delay(MAX)
            ringer.stop()
        }
        if (player != null || tone != null) return
        getSystemService(AudioManager::class.java).requestAudioFocus(focus)
        player = sounds().firstNotNullOfOrNull(::play)
        if (player == null) tone = runCatching { ToneGenerator(AudioManager.STREAM_ALARM, 100).apply { startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD) } }.getOrNull()
        shake()
    }

    /** The sound you chose, else the alarm sound of Android, or another one when that can't be read (say a file on a locked phone). */
    private fun sounds() = listOfNotNull(
        Sounding.ALARM.chosen(this)?.let(Uri::fromFile),
        RingtoneManager.getActualDefaultRingtoneUri(this, RingtoneManager.TYPE_ALARM), Settings.System.DEFAULT_ALARM_ALERT_URI, Settings.System.DEFAULT_RINGTONE_URI,
    )

    private fun play(uri: Uri): MediaPlayer? {
        val p = MediaPlayer()
        return try {
            p.setAudioAttributes(sound)
            p.setDataSource(this, uri)
            p.isLooping = true
            p.prepare()
            p.start()
            p
        } catch (_: Exception) {
            p.release()
            null
        }
    }

    @Suppress("DEPRECATION") // the new way is only for Android 12 and newer
    private val vibrator get() = getSystemService(Context.VIBRATOR_SERVICE) as Vibrator

    @Suppress("DEPRECATION")
    private fun shake() {
        val wave = VibrationEffect.createWaveform(longArrayOf(0, 600, 600), 0)
        if (Build.VERSION.SDK_INT >= 33) vibrator.vibrate(wave, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM)) else vibrator.vibrate(wave, sound)
    }

    private fun notification(r: Ringing?): Notification {
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, "Wekker", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Je wekkers uit optijd"
                setSound(null, null) // the service makes the sound, louder and longer
                setBypassDnd(true)
            },
        )
        val b = Notification.Builder(this, CHANNEL).setSmallIcon(R.drawable.ic_notify).setCategory(Notification.CATEGORY_ALARM)
            .setVisibility(Notification.VISIBILITY_PUBLIC).setOngoing(true)
        if (r == null) return b.build()
        val screen = PendingIntent.getActivity(
            this, 2, Intent(this, RingActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        b.setContentTitle("${r.ring.at.format(clock)} · ${r.ring.label}").setContentText(r.about())
            .setContentIntent(screen).setFullScreenIntent(screen, true)
            .setDeleteIntent(action(SHOW)) // swiped away by accident: it still rings, so it comes back
            .addAction(button("Stop", STOP))
        if (r.more.isNotEmpty()) b.addAction(button("Ik ben wakker", AWAKE))
        if (Build.VERSION.SDK_INT >= 31) b.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
        return b.build()
    }

    private fun action(what: String) =
        PendingIntent.getService(this, 3, Intent(this, RingService::class.java).setAction(what), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    private fun button(text: String, what: String) = Notification.Action.Builder(Icon.createWithResource(this, R.drawable.ic_notify), text, action(what)).build()

    override fun onDestroy() {
        scope.cancel()
        player?.release()
        tone?.release()
        getSystemService(AudioManager::class.java).abandonAudioFocusRequest(focus)
        vibrator.cancel()
        if (awake.isHeld) awake.release()
        super.onDestroy()
    }

    private companion object {
        const val ID = 2
        const val STOP = "stop"
        const val AWAKE = "wakker"
        const val SHOW = "toon"
    }
}

/** "School · 09:00" */
fun Ringing.about() = if (set.destId == Ringer.TEST) set.dest else "${set.dest} · ${set.arriveBy.format(clock)}"
