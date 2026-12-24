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
import app.optijd.engine.alarmNews
import app.optijd.engine.awake
import app.optijd.engine.belongsTo
import app.optijd.engine.chimed
import app.optijd.engine.chimes
import app.optijd.engine.clean
import app.optijd.engine.compute
import app.optijd.engine.due
import app.optijd.engine.dueChime
import app.optijd.engine.earlier
import app.optijd.engine.follow
import app.optijd.engine.next
import app.optijd.engine.nextChime
import app.optijd.engine.rang
import app.optijd.engine.rings
import app.optijd.engine.with
import app.optijd.lang.tr
import app.optijd.model.AlarmSet
import app.optijd.model.PlanInput
import app.optijd.model.Ring
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** What rings now: [ring] of the list [set]; [more] = extra alarms of the same step that still come. */
data class Ringing(val set: AlarmSet, val ring: Ring, val more: List<LocalDateTime>)

/**
 * optijd's own alarm clock. The alarms are in [store]; Android only knows the next one. It goes off as a real alarm: on the
 * minute, also when the phone sleeps, with the clock icon at the top of the screen. Between the alarms it gives a chime when a
 * step starts, if [wantChimes] (a setting, so not before you unlock the phone).
 */
class Ringer(private val app: Application, private val store: AlarmStore, private val wantChimes: () -> Boolean) {
    val alarms = store.data
    private val now = MutableStateFlow<Ringing?>(null)
    val ringing: StateFlow<Ringing?> = now.asStateFlow()

    private fun change(f: (List<AlarmSet>) -> List<AlarmSet>) {
        store.update { f(it).clean(LocalDateTime.now()) }
        schedule()
    }

    fun switchOn(set: AlarmSet) = change { it.with(set) }
    fun switchOff(set: AlarmSet) = change { all -> all.filterNot { it.same(set) } }

    private fun AlarmSet.same(o: AlarmSet) = destId == o.destId && arriveBy == o.arriveBy

    /** You changed the list from [before] to [after]: its alarms follow. */
    fun listChanged(before: PlanInput?, after: PlanInput?) {
        if (after == null || before == after) return
        val set = alarms.value.find { it.belongsTo(after) } ?: return
        val plan = after.compute() ?: return
        if (before?.key == after.key && before.compute()?.let { it.rings() + it.chimes() } == plan.rings() + plan.chimes()) return
        change { all -> all.map { if (it.same(set)) it.follow(plan, LocalDateTime.now()) else it } }
    }

    /** The list as the shown one says: after "Meeschuiven". */
    fun follow(list: PlanInput) = listChanged(null, list)

    /** The train of [list] changed by itself: alarms only get earlier. Returns what to tell about it, or "". */
    fun trainChanged(list: PlanInput?): String {
        val old = alarms.value.find { list != null && it.belongsTo(list) } ?: return ""
        val plan = list?.compute() ?: return ""
        val time = LocalDateTime.now()
        val new = old.earlier(plan, time)
        if (new != old) change { all -> all.map { if (it.same(old)) it.earlier(plan, time) else it } }
        return alarmNews(old, new, plan, time)
    }

    /** Tells Android when to wake optijd for the next alarm and the next chime. */
    fun schedule() {
        val manager = app.getSystemService(AlarmManager::class.java) ?: return
        val time = LocalDateTime.now()
        fun Ring.millis() = at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

        // Not as a real alarm: the clock on your lock screen would show every step as an alarm.
        val chime = intent(CHIME)
        val next = alarms.value.nextChime(time)?.takeIf { wantChimes() }?.millis()
        if (next == null) manager.cancel(chime)
        else if (mayRing(app)) manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, chime)
        else manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, chime)

        val ring = intent(RING)
        val at = alarms.value.next(time)?.millis() ?: return manager.cancel(ring)
        val open = PendingIntent.getActivity(app, 1, Intent(app, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        if (mayRing(app)) manager.setAlarmClock(AlarmManager.AlarmClockInfo(at, open), ring)
        else manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, ring) // can be some minutes late; the screen says what to switch on
    }

    private fun intent(what: String) = PendingIntent.getBroadcast(
        app, 0, Intent(app, RingReceiver::class.java).setAction(what), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    /** A step starts: a chime, unless an alarm is ringing. */
    internal fun chime() {
        val time = LocalDateTime.now().plusSeconds(1)
        val due = alarms.value.dueChime(time)?.takeIf { now.value == null && wantChimes() }
        change { it.chimed(time) }
        due?.let { (set, step) -> ChimeService.start(app, step.at, step.label, "${set.dest} · ${set.arriveBy.format(clock)}") }
    }

    /** Android's alarm went off: ring if something is due, and get the next one ready. */
    internal fun goOff() {
        val time = LocalDateTime.now().plusSeconds(1)
        val (set, ring) = alarms.value.due(time) ?: return schedule()
        change { it.rang(time) }
        now.value = Ringing(set, ring, alarms.value.find { it.same(set) }?.rings.orEmpty().filter { it.step == ring.step && it.after > 0 }.map { it.at })
        app.startForegroundService(Intent(app, RingService::class.java))
    }

    /** Stop this one. With [awake] the extra alarms of this step don't ring either. */
    fun stop(awake: Boolean = false) {
        val r = now.value ?: return
        now.value = null // the sound and the screen follow
        if (awake) change { it.awake(r.set, r.ring.step) }
    }

    /** Try it: rings in 10 seconds, with one extra alarm a minute later. */
    fun test() {
        val at = LocalDateTime.now().plusSeconds(10)
        switchOn(AlarmSet(TEST, tr.exampleAlarm, at.plusMinutes(2), listOf(Ring(at, tr.test, 0), Ring(at.plusMinutes(1), tr.test, 0, 1))))
    }

    companion object {
        const val TEST = -2L
        const val RING = "app.optijd.RING"
        const val CHIME = "app.optijd.CHIME"
    }
}

/** May optijd ring on the minute? Always, except on Android 12, where you can switch it off. */
fun mayRing(context: Context) = Build.VERSION.SDK_INT < 31 || context.getSystemService(AlarmManager::class.java)?.canScheduleExactAlarms() == true

/** An alarm goes off, or Android forgot them: after a restart (also before you unlock), an update, or a change of the clock. */
class RingReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val ringer = (context.applicationContext as OptijdApp).ringer
        when (intent.action) {
            Ringer.RING -> ringer.goOff()
            Ringer.CHIME -> ringer.chime()
            else -> ringer.schedule()
        }
    }
}
