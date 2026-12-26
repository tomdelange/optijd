package app.optijd.system

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import app.optijd.MainActivity
import app.optijd.OptijdApp
import app.optijd.R
import app.optijd.lang.tr
import app.optijd.phone.Sounding
import app.optijd.time.clock
import kotlin.coroutines.resume
import kotlin.math.pow
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.datetime.LocalDateTime

private const val CHANNEL = "seintje"

/**
 * A step starts: a short signal the way you chose it, and a notification with the step that stays for a while. A service,
 * because Android silences an app that makes a sound from the background without one.
 */
class ChimeService : Service() {
    private val scope = CoroutineScope(Dispatchers.Main.immediate)
    private var job: Job? = null
    private val audio by lazy { getSystemService(AudioManager::class.java) }

    // Android 17 only lets an alarm sound from the background. So it is one, made as loud as your notifications are.
    private val sound = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
    private val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK).setAudioAttributes(sound).build() // music goes softer

    override fun onBind(intent: Intent?) = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val step = intent?.getStringExtra(STEP).orEmpty()
        val note = notification("${intent?.getStringExtra(AT)} · $step", intent?.getStringExtra(ABOUT).orEmpty())
        if (Build.VERSION.SDK_INT >= 34) startForeground(ID, note, ServiceInfo.FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED) else startForeground(ID, note)
        job?.cancel()
        job = scope.launch {
            val awake = getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "optijd:seintje")
            awake.acquire(30_000)
            try {
                if (intent?.getBooleanExtra(WAIT, false) == true) delay(5.seconds)
                withTimeoutOrNull(20.seconds) { give(step) }
            } finally {
                if (awake.isHeld) awake.release()
            }
            stopForeground(STOP_FOREGROUND_DETACH) // the notification stays
            stopSelf()
        }
        return START_NOT_STICKY
    }

    private suspend fun give(step: String) = coroutineScope {
        val how = (application as OptijdApp).store.data.value.settings.chime
        if (how.light) light()
        if (how.shake) shake()
        val volume = volume()
        if (volume == 0f || !how.sound && !how.voice) return@coroutineScope
        val voice = if (how.voice) async { withTimeoutOrNull(10.seconds) { say(this@ChimeService, step) } } else null // gets ready during the sound
        audio.requestAudioFocus(focus)
        try {
            if (how.sound) withTimeoutOrNull(8.seconds) { // some sounds go on and on
                val own = Uri.parse("android.resource://$packageName/${R.raw.seintje}")
                play(volume) { setDataSource(this@ChimeService, Sounds(Sounding.REMINDER).chosen(this@ChimeService)?.let(Uri::fromFile) ?: own) }
            }
            voice?.await()?.let { file -> play(volume) { setDataSource(file.path) } }
        } finally {
            audio.abandonAudioFocusRequest(focus)
        }
    }

    /**
     * How loud, 0..1 of the alarm volume, to sound like a notification. 0 when a notification is silent too: on silent or
     * vibrate, on Do not disturb, and during a call.
     */
    private fun volume(): Float {
        val quiet = audio.ringerMode != AudioManager.RINGER_MODE_NORMAL || audio.mode != AudioManager.MODE_NORMAL ||
            getSystemService(NotificationManager::class.java).currentInterruptionFilter > NotificationManager.INTERRUPTION_FILTER_ALL
        val want = audio.getStreamVolume(AudioManager.STREAM_NOTIFICATION)
        val have = audio.getStreamVolume(AudioManager.STREAM_ALARM)
        if (quiet || want == 0 || have == 0) return 0f
        if (Build.VERSION.SDK_INT >= 28) {
            fun db(stream: Int, index: Int) = audio.getStreamVolumeDb(stream, index, AudioDeviceInfo.TYPE_BUILTIN_SPEAKER)
            val less = db(AudioManager.STREAM_NOTIFICATION, want) - db(AudioManager.STREAM_ALARM, have)
            if (less.isFinite()) return 10f.pow(less / 20).coerceIn(0.02f, 1f)
        }
        val part = want.toFloat() / audio.getStreamMaxVolume(AudioManager.STREAM_NOTIFICATION)
        return (part * audio.getStreamMaxVolume(AudioManager.STREAM_ALARM) / have).coerceIn(0.02f, 1f)
    }

    /** Plays to the end. A sound that does not work is no reason to stop: there is still the notification. */
    private suspend fun play(volume: Float, source: MediaPlayer.() -> Unit) {
        val p = MediaPlayer()
        try {
            p.setAudioAttributes(sound)
            p.source()
            p.setVolume(volume, volume)
            p.prepare()
            suspendCancellableCoroutine { next ->
                p.setOnCompletionListener { if (next.isActive) next.resume(Unit) }
                p.setOnErrorListener { _, _, _ -> if (next.isActive) next.resume(Unit); true }
                p.start()
            }
        } catch (_: java.io.IOException) {
        } catch (_: IllegalStateException) {
        } finally {
            p.release()
        }
    }

    /** Two short shakes. As an alarm, so also on silent: you switched it on yourself. */
    @Suppress("DEPRECATION") // the new ways are only for newer Androids
    private fun shake() {
        val v = getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        val wave = VibrationEffect.createWaveform(longArrayOf(0, 250, 150, 250), -1)
        if (Build.VERSION.SDK_INT >= 33) v.vibrate(wave, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM)) else v.vibrate(wave, sound)
    }

    /** The screen on for a moment; the lock screen shows the notification. */
    @Suppress("DEPRECATION") // the other way needs a screen of our own over the lock screen
    private fun light() {
        lit = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP, "optijd:licht").apply { acquire(8_000) }
    }

    private fun notification(title: String, text: String): Notification {
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, tr.reminders, NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = tr.channelReminderInfo
                setSound(null, null)
                enableVibration(false)
            },
        )
        val open = PendingIntent.getActivity(this, 4, Intent(this, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        return Notification.Builder(this, CHANNEL).setSmallIcon(R.drawable.ic_notify).setContentTitle(title).setContentText(text)
            .setContentIntent(open).setAutoCancel(true).setCategory(Notification.CATEGORY_REMINDER).setVisibility(Notification.VISIBILITY_PUBLIC)
            .setTimeoutAfter(10 * 60_000L)
            .apply { if (Build.VERSION.SDK_INT >= 31) setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE) }.build()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val ID = 3
        private var lit: PowerManager.WakeLock? = null // kept, or the screen goes off as soon as Android tidies up
        private const val STEP = "stap"
        private const val AT = "tijd"
        private const val ABOUT = "over"
        private const val WAIT = "wacht"

        /** [wait]: 5 seconds first, to try it with the screen off. */
        fun start(context: Context, at: LocalDateTime, step: String, about: String, wait: Boolean = false) {
            context.startForegroundService(
                Intent(context, ChimeService::class.java).putExtra(AT, at.clock()).putExtra(STEP, step).putExtra(ABOUT, about).putExtra(WAIT, wait),
            )
        }
    }
}
