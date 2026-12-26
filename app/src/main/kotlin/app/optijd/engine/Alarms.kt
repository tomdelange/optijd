package app.optijd.engine

import app.optijd.lang.tr
import app.optijd.model.AlarmSet
import app.optijd.model.Basis
import app.optijd.model.Kind
import app.optijd.model.Plan
import app.optijd.model.PlanInput
import app.optijd.model.PlanItem
import app.optijd.model.Ring
import app.optijd.model.Template
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

// Which alarms ring when. Pure Kotlin, tested in AlarmsTest; system/Ringer puts them in Android.

/** The phone was off when it had to ring: still ring if it is not longer ago than this. */
private const val LATE = 15L

/** An alarm that rang rings again when your list moves it at least this much later. */
private const val AGAIN = 10L

/** Every alarm of the list: the 🔔 steps and the extra ones after them, in order. */
fun Plan.rings(): List<Ring> = items.flatMap { i ->
    val step = i.stepId ?: return@flatMap emptyList()
    (if (i.bell) listOf(0) else emptyList<Int>()).plus(i.extra).distinct().map { Ring(i.time.plusMinutes(it.toLong()), i.label, step, it) }
}.sortedBy { it.at }

/** [Ring.after] of a chime, so it is never mistaken for the 🔔 of the same step; [LEAVING] = the step of the one at the door. */
private const val CHIME = -1
private const val LEAVING = -1L

/** A chime for every step after the first and when you leave; not where an alarm rings already. */
fun Plan.chimes(): List<Ring> = items.filterIndexed { i, it -> (it.kind == Kind.STEP && i > 0 || it.kind == Kind.LEAVE) && !it.bell }
    .map { Ring(it.time, it.label, it.stepId ?: LEAVING, CHIME) }

/** Are these the alarms of [list]? */
fun AlarmSet.belongsTo(list: PlanInput) = destId == list.dest.id && arriveBy == list.arriveBy

/** Alarms for another time at the same place on the same day, e.g. school starts later: probably not needed any more. */
fun AlarmSet.replacedBy(list: PlanInput) = destId == list.dest.id && arriveBy != list.arriveBy && arriveBy.toLocalDate() == list.arriveBy.toLocalDate()

/** The alarms for [list] switched on, as far as they are still to come. Null when there are none. */
fun alarmsFor(list: PlanInput, plan: Plan, now: LocalDateTime): AlarmSet? =
    AlarmSet(
        list.dest.id, list.dest.name, list.arriveBy, plan.rings().filter { it.at.isAfter(now) }, chimes = plan.chimes().filter { it.at.isAfter(now) },
        basis = list.basis(plan),
    ).takeIf { it.rings.isNotEmpty() || it.chimes.isNotEmpty() }

private val Plan.leave get() = items.first { it.kind == Kind.LEAVE }.time

private fun PlanInput.basis(plan: Plan) = Basis(templateId, plan.leave, skipped, minutes)

/** Something still to come? Chimes only count when they are switched on. */
fun AlarmSet.active(chimes: Boolean) = rings.isNotEmpty() || chimes && this.chimes.isNotEmpty()

/** The chimes you will hear apart from the alarms: on the same minute only the alarm rings. */
fun AlarmSet.ownChimes() = chimes.filter { c -> rings.none { it.at == c.at } }

/** With [set], instead of the one for the same place on the same day. */
fun List<AlarmSet>.with(set: AlarmSet) =
    (filterNot { it.destId == set.destId && it.arriveBy.toLocalDate() == set.arriveBy.toLocalDate() } + set).sortedBy { it.arriveBy }

/** Chimes always follow the list. One that is due this minute stays, so it is not lost just before it goes off. */
private fun AlarmSet.chimesOf(plan: Plan, now: LocalDateTime) = plan.chimes().filter { it.at.isAfter(now.minusMinutes(1)) && !hadIt(it) }

private fun AlarmSet.hadIt(r: Ring) = done[r.id]?.let { r.at.isBefore(it.plusMinutes(AGAIN)) } == true

/** You changed the list yourself: the alarms follow, earlier and later. What rang stays quiet, unless it moves well after that. */
fun AlarmSet.follow(plan: Plan, now: LocalDateTime): AlarmSet = copy(
    rings = plan.rings().filter { it.at.isAfter(now) && !hadIt(it) }, chimes = chimesOf(plan, now),
)

/** The same, and it remembers what the list is made from now. */
fun AlarmSet.follow(list: PlanInput, plan: Plan, now: LocalDateTime) = follow(plan, now).copy(basis = list.basis(plan))

/** The routine of these alarms changed from [old] to [new] while another list is on the screen: they follow that too. */
fun AlarmSet.follow(old: Template, new: Template, now: LocalDateTime): AlarmSet {
    val b = basis?.takeIf { it.template == new.id } ?: return this
    val minutes = new.keep(old, b.minutes)
    val leaving = chimes.find { it.step == LEAVING }?.label.orEmpty()
    val plan = Plan(Planner.before(b.leave, Planner.effectiveSteps(new.steps, b.skipped, minutes)) + PlanItem(b.leave, leaving, null, Kind.LEAVE))
    return follow(plan, now).copy(basis = b.copy(minutes = minutes))
}

/**
 * The train changed, maybe while you sleep: alarms only get earlier, never later (a delay can shrink again). Should you have
 * been up already, then it rings within a minute, and the extra ones keep their distance to that.
 */
fun AlarmSet.earlier(plan: Plan, now: LocalDateTime): AlarmSet {
    val soon = now.truncatedTo(ChronoUnit.MINUTES).plusMinutes(1)
    return copy(
        rings = rings.map { r ->
            val start = plan.items.find { it.stepId == r.step }?.time ?: return@map r
            val at = maxOf(start, soon).plusMinutes(r.after.toLong())
            if (r.at.isAfter(now) && at.isBefore(r.at)) r.copy(at = at) else r
        }.sortedBy { it.at },
        chimes = chimesOf(plan, now),
        basis = basis?.run { copy(leave = minOf(leave, plan.leave)) },
    )
}

/** What to tell about the alarms when the train changed: from [old] to [new], and the list now says [plan]. */
fun alarmNews(old: AlarmSet, new: AlarmSet, plan: Plan, now: LocalDateTime): String {
    val first = new.rings.firstOrNull() ?: return ""
    fun LocalDateTime.clock() = format(DateTimeFormatter.ofPattern("HH:mm"))
    return when {
        new.rings != old.rings -> " " + tr.alarmNow(first.at.clock())
        new.follow(plan, now).rings.firstOrNull()?.at?.isAfter(first.at) == true -> " " + tr.alarmStays(first.at.clock())
        else -> ""
    }
}

/** The moments to ring that are still to come, over all lists; one that was missed just now is the first. */
fun List<AlarmSet>.next(now: LocalDateTime): List<LocalDateTime> = flatMap { it.rings }.map { it.at }.filter { it.isAfter(now.minusMinutes(LATE)) }.distinct().sorted()

/** What rings now: the last one due, with its list. Two on the same minute ring once. */
fun List<AlarmSet>.due(now: LocalDateTime): Pair<AlarmSet, Ring>? =
    flatMap { s -> s.rings.map { s to it } }.filter { (_, r) -> !r.at.isAfter(now) && r.at.isAfter(now.minusMinutes(LATE)) }.maxByOrNull { it.second.at }

private fun AlarmSet.drop(gone: (Ring) -> Boolean): AlarmSet {
    val (off, on) = rings.partition(gone)
    return if (off.isEmpty()) this else copy(rings = on, done = done + off.associate { it.id to it.at })
}

/** Everything due by [now] has rung (or was missed). */
fun List<AlarmSet>.rang(now: LocalDateTime) = map { s -> s.drop { !it.at.isAfter(now) } }

/** The moments for a chime that are still to come. */
fun List<AlarmSet>.nextChimes(now: LocalDateTime): List<LocalDateTime> = flatMap { it.chimes }.map { it.at }.filter { it.isAfter(now.minusMinutes(1)) }.distinct().sorted()

/** The chime to give now. Null when it is too late for it, or when an alarm rings on the same minute. */
fun List<AlarmSet>.dueChime(now: LocalDateTime): Pair<AlarmSet, Ring>? =
    flatMap { s -> s.ownChimes().map { s to it } }.filter { (_, r) -> !r.at.isAfter(now) && r.at.isAfter(now.minusMinutes(2)) }.maxByOrNull { it.second.at }

/** Every chime due by [now] was given (or missed). */
fun List<AlarmSet>.chimed(now: LocalDateTime) = map { s ->
    val (off, on) = s.chimes.partition { !it.at.isAfter(now) }
    if (off.isEmpty()) s else s.copy(chimes = on, done = s.done + off.associate { it.id to it.at })
}

/** "Ik ben wakker": the extra alarms of [step] are not needed any more; alarms of other steps still ring. */
fun List<AlarmSet>.awake(set: AlarmSet, step: Long) =
    map { s -> if (s.destId == set.destId && s.arriveBy == set.arriveBy) s.drop { it.step == step && it.after > 0 } else s }

/** Without lists that are over. */
fun List<AlarmSet>.clean(now: LocalDateTime) = filter { s -> s.arriveBy.isAfter(now) || s.rings.any { it.at.isAfter(now.minusMinutes(LATE)) } }
