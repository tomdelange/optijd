package app.optijd.system

import android.app.AlarmManager
import android.app.Application
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import app.optijd.MainActivity
import app.optijd.OptijdApp
import app.optijd.data.AlarmStore
import app.optijd.engine.chimed
import app.optijd.engine.clean
import app.optijd.engine.due
import app.optijd.engine.dueChime
import app.optijd.engine.next
import app.optijd.engine.nextChimes
import app.optijd.engine.rang
import app.optijd.model.AlarmSet
import app.optijd.phone.Ringer
import app.optijd.phone.Ringing
import app.optijd.time.at
import app.optijd.time.clock
import app.optijd.time.now
import app.optijd.time.plusSeconds
import kotlinx.datetime.LocalDateTime

/**
 * optijd's own alarm clock. The alarms are in [store], and Android knows them too. They go off as real alarms: on the
 * minute, also when the phone sleeps, with the clock icon at the top of the screen. Between the alarms it gives a chime when a
 * step starts, if [wantChimes] (a setting, so not before you unlock the phone).
 */
class AndroidRinger(private val app: Application, store: AlarmStore, private val wantChimes: () -> Boolean) : Ringer(store) {
    /** Something went off. Android knows the rest already, so that is left alone; only when there were too many to set. */
    private fun passed(f: (List<AlarmSet>) -> List<AlarmSet>) {
        val time = LocalDateTime.now()
        store.update { f(it).clean(time) }
        if (maxOf(alarms.value.next(time).size, alarms.value.nextChimes(time).size) >= MOST) schedule()
    }

    /**
     * Tells Android about every alarm and chime that is still to come. All of them at once: the extra alarms must not depend on
     * whether optijd may set a new one from the background, while the first is ringing.
     */
    override fun schedule() {
        val manager = app.getSystemService(AlarmManager::class.java) ?: return
        val time = LocalDateTime.now()
        val exact = mayRing(app)

        // Not as a real alarm: the clock on your lock screen would show every step as an alarm.
        manager.fill(CHIME, if (wantChimes()) alarms.value.nextChimes(time) else emptyList()) { at, chime ->
            if (exact) setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, chime) else setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, chime)
        }
        val open = PendingIntent.getActivity(app, 1, Intent(app, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        manager.fill(RING, alarms.value.next(time)) { at, ring ->
            if (exact) setAlarmClock(AlarmManager.AlarmClockInfo(at, open), ring)
            else setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, ring) // can be some minutes late; the screen says what to switch on
        }
    }

    /** Sets [times] for [what], each on its own number, and takes back the numbers that are left over from before. */
    private fun AlarmManager.fill(what: String, times: List<LocalDateTime>, set: AlarmManager.(Long, PendingIntent) -> Unit) {
        for (i in 0 until MOST) {
            val at = times.getOrNull(i)
            if (at != null) intent(what, i, PendingIntent.FLAG_UPDATE_CURRENT)?.let { set(at.at().toEpochMilliseconds(), it) }
            else intent(what, i, PendingIntent.FLAG_NO_CREATE)?.let { cancel(it); it.cancel() } ?: break // no gaps, so this was the last
        }
    }

    private fun intent(what: String, number: Int, flag: Int): PendingIntent? =
        PendingIntent.getBroadcast(app, number, Intent(app, RingReceiver::class.java).setAction(what), flag or PendingIntent.FLAG_IMMUTABLE)

    /** A step starts: a chime, unless an alarm is ringing. */
    internal fun chime() {
        val time = LocalDateTime.now().plusSeconds(1)
        val due = alarms.value.dueChime(time)?.takeIf { now.value == null && wantChimes() }
        passed { it.chimed(time) }
        due?.let { (set, step) -> ChimeService.start(app, step.at, step.label, "${set.dest} · ${set.arriveBy.clock()}") }
    }

    /** Android's alarm went off: ring if something is due, and get the next one ready. */
    internal fun goOff() {
        val time = LocalDateTime.now().plusSeconds(1)
        val (set, ring) = alarms.value.due(time) ?: return schedule()
        passed { it.rang(time) }
        now.value = Ringing(set, ring, alarms.value.find { it.same(set) }?.rings.orEmpty().filter { it.step == ring.step && it.after > 0 }.map { it.at })
        app.startForegroundService(Intent(app, RingService::class.java))
    }

    /** [r] rang long enough. Not when the next alarm has just taken over. */
    internal fun timeUp(r: Ringing) {
        if (now.value == r) stop()
    }

    companion object {
        const val RING = "app.optijd.RING"
        const val CHIME = "app.optijd.CHIME"

        /** More alarms than this at the same time are not set; as soon as one went off, the next one is. */
        private const val MOST = 40
    }
}

/** May optijd ring on the minute? Always, except on Android 12, where you can switch it off. */
fun mayRing(context: Context) = Build.VERSION.SDK_INT < 31 || context.getSystemService(AlarmManager::class.java)?.canScheduleExactAlarms() == true

/** An alarm goes off, or Android forgot them: after a restart (also before you unlock), an update, or a change of the clock. */
class RingReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val ringer = (context.applicationContext as OptijdApp).ringer
        when (intent.action) {
            AndroidRinger.RING -> ringer.goOff()
            AndroidRinger.CHIME -> ringer.chime()
            else -> ringer.schedule()
        }
    }
}
