package app.optijd.phone

import app.optijd.data.AlarmStore
import app.optijd.engine.alarmNews
import app.optijd.engine.awake
import app.optijd.engine.belongsTo
import app.optijd.engine.chimes
import app.optijd.engine.clean
import app.optijd.engine.compute
import app.optijd.engine.earlier
import app.optijd.engine.follow
import app.optijd.engine.rings
import app.optijd.engine.with
import app.optijd.lang.tr
import app.optijd.model.AlarmSet
import app.optijd.model.PlanInput
import app.optijd.model.Ring
import app.optijd.model.Template
import app.optijd.time.clock
import app.optijd.time.now
import app.optijd.time.plusMinutes
import app.optijd.time.plusSeconds
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.datetime.LocalDateTime

/** What rings now: [ring] of the list [set]; [more] = extra alarms of the same step that still come. */
data class Ringing(val set: AlarmSet, val ring: Ring, val more: List<LocalDateTime>)

/** "School · 09:00" */
fun Ringing.about() = if (set.destId == Ringer.TEST) set.dest else "${set.dest} · ${set.arriveBy.clock()}"

/** "07:20 en 07:30" */
fun List<LocalDateTime>.clocks() = tr.and(map { it.clock() }.distinct())

/**
 * optijd's alarms. Which ones there are is in [store]; the phone gets them in [schedule] and makes them ring, each phone in its own way.
 */
abstract class Ringer(protected val store: AlarmStore) {
    val alarms = store.data
    protected val now = MutableStateFlow<Ringing?>(null)

    /** Rings now, on the alarm screen of optijd. Always null on an iPhone: that has its own alarm screen. */
    val ringing: StateFlow<Ringing?> = now.asStateFlow()

    /** Tells the phone about every alarm and reminder that is still to come. */
    abstract fun schedule()

    protected fun change(f: (List<AlarmSet>) -> List<AlarmSet>) {
        store.update { f(it).clean(LocalDateTime.now()) }
        schedule()
    }

    fun switchOn(set: AlarmSet) = change { it.with(set) }
    fun switchOff(set: AlarmSet) = change { all -> all.filterNot { it.same(set) } }

    protected fun AlarmSet.same(o: AlarmSet) = destId == o.destId && arriveBy == o.arriveBy

    /** You changed the list from [before] to [after]: its alarms follow. */
    fun listChanged(before: PlanInput?, after: PlanInput?) {
        if (after == null || before == after) return
        val set = alarms.value.find { it.belongsTo(after) } ?: return
        val plan = after.compute() ?: return
        if (before?.key == after.key && before.compute()?.let { it.rings() + it.chimes() } == plan.rings() + plan.chimes()) return
        change { all -> all.map { if (it.same(set)) it.follow(after, plan, LocalDateTime.now()) else it } }
    }

    /**
     * Routines changed from [before] to [after]: the alarms of other lists made with them follow too. Those of the list on the
     * screen, [shown], do that by [listChanged].
     */
    fun routinesChanged(before: List<Template>, after: List<Template>, shown: PlanInput?) {
        if (before === after) return
        val changed = before.mapNotNull { old -> after.find { it.id == old.id && it.steps != old.steps }?.let { old to it } }.ifEmpty { return }
        val time = LocalDateTime.now()
        change { all -> all.map { set -> if (shown != null && set.belongsTo(shown)) set else changed.fold(set) { s, (old, new) -> s.follow(old, new, time) } } }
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
    }
}
