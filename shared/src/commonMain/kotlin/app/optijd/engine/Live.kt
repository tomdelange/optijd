package app.optijd.engine

import app.optijd.lang.tr
import app.optijd.model.PlanInput
import app.optijd.model.Repeat
import app.optijd.model.Ride
import app.optijd.model.Told
import app.optijd.model.Trip
import app.optijd.time.clock
import app.optijd.time.isAfter
import app.optijd.time.isBefore
import app.optijd.time.minusDays
import app.optijd.time.minusHours
import app.optijd.time.minutesBetween
import app.optijd.time.plusDays
import app.optijd.time.plusHours
import app.optijd.time.plusMinutes
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.atTime

// What to do with live info and weekly lists. Pure Kotlin, tested in LiveTest; system/Keeper does the work.

/** From this long before you leave, optijd also looks in the background… */
private const val WATCH_HOURS = 3L

/** …every so many minutes. */
private const val EVERY = 15L

/** Smaller changes than this are not worth a message. */
private const val WORTH = 5

/** Weekly lists are made at this time the evening before. */
private val EVENING = LocalTime(18, 0)


/** The trip the list is about. */
fun PlanInput.trip(): Trip? = compute()?.tripIndex?.let(trips::get)

private val Trip.id get() = rides.firstOrNull()?.run { "$tripId $depart" }.orEmpty()

/** Can there be live news about this trip? From 12 hours ahead until the last train of it has left. */
fun Trip.watchable(now: LocalDateTime) = rides.any { it.tripId.isNotEmpty() } && now.isBefore(rides.last().departLive) && now.plusHours(12).isAfter(start)

/** New live info in the list. The list stays with its trip, also when that is now late: you see it, and ‹ gives an earlier one. */
fun PlanInput.withLive(old: Trip, new: Trip): PlanInput {
    val i = trips.indexOf(old)
    if (i < 0 || old == new) return this
    return copy(trips = trips.mapIndexed { n, t -> if (n == i) new else t.withNews(new.rides) }, kept = if (pick == null && compute()?.tripIndex == i) i else kept)
}

/** Another trip with some of the same [rides] (say the same train, another bus): then the news about those counts here too. */
private fun Trip.withNews(news: List<Ride>): Trip {
    val all = rides.map { r -> news.find { it.tripId.isNotEmpty() && it.same(r) && it.from == r.from && it.to == r.to && it.depart == r.depart }?.copy(walk = r.walk) ?: r }
    return if (all == rides) this else withRides(all)
}

/**
 * How much of your steps is still to do at [now] when you were to leave at [leave]: all of it when you are still asleep,
 * nothing when you are on your way.
 */
private fun PlanInput.toDo(leave: LocalDateTime, now: LocalDateTime): Long {
    val all = Planner.effectiveSteps(steps, skipped, minutes).sumOf { it.minutes }.toLong()
    return minutesBetween(now, leave).coerceIn(0, all)
}

/** The latest arrival to search for when [broken] does not run: in time if you can still make that, otherwise as soon as possible. */
fun PlanInput.searchUntil(broken: Trip, now: LocalDateTime): LocalDateTime = maxOf(
    Planner.deadline(dest, arriveBy),
    now.plusMinutes(toDo(Planner.leave(broken, extra), now) + broken.doorMinutes + 30),
)

/**
 * This list (with fresh trips) after [broken] turned out not to run: the best trip you can still catch from [now], in time
 * if possible, otherwise the first one there. Null when there is nothing.
 */
fun PlanInput.rescued(broken: Trip, now: LocalDateTime): PlanInput? {
    fun after(t: LocalDateTime) = trips.filter { !it.broken && !Planner.leave(it, extra).isBefore(t) }
    val ready = now.plusMinutes(toDo(Planner.leave(broken, extra), now))
    val catch = after(ready).ifEmpty { after(now) }
    val best = Planner.bestTrip(catch, Planner.deadline(dest, arriveBy), rules)?.let(catch::get)
        ?: catch.minWithOrNull(compareBy({ it.due }, { it.ownMinutes })) ?: return null
    return unpicked(kept = trips.indexOf(best))
}

/** "Trein van 08:13" */
private fun Ride.called() = tr.ride(vehicle, depart.clock())

/** Something to tell, and what to remember about it. */
data class News(val told: Told, val text: String)

/**
 * Is [new] (the same trip as [old], with new live info) worth a message? Only if the delay changed by 5 minutes or more, or
 * you are now too late, or in time again; compared with what you were [told] before.
 */
fun PlanInput.delayNews(told: Told?, old: Trip, new: Trip): News? {
    fun late(t: Trip) = t.due.isAfter(arriveBy)
    val before = told?.takeIf { it.list == key && it.trip == old.id } ?: Told(key, old.id, old.delay, late(old))
    if (kotlin.math.abs(new.delay - before.delay) < WORTH && late(new) == before.late) return null
    val worst = new.rides.maxBy { maxOf(it.delay, it.arriveDelay) }
    val text = when {
        late(new) -> tr.delayedLate(worst.called(), new.delay, new.due.clock())
        new.delay > 0 -> tr.delayedInTime(worst.called(), new.delay)
        else -> tr.onTimeAgain(new.rides.first().called())
    }
    return News(Told(key, new.id, new.delay, late(new), before.text), text)
}

/**
 * [broken] does not run (any more); [after] = the list with another trip, or null when there is none, or when we don't know
 * because the search got no answer ([searched] = false).
 */
fun PlanInput.brokenNews(broken: Trip, after: PlanInput?, now: LocalDateTime, searched: Boolean = true): News {
    val why = broken.rides.firstOrNull { it.cancelled }?.let { tr.cancelled(it.called()) }
        ?: broken.missed?.let { tr.missedChange(it.from) } ?: tr.tripGone
    val plan = after?.compute()
    val trip = after?.trip()
    val text = if (plan == null || trip == null) "$why ${if (searched) tr.noOtherTrip else tr.searchLater}" else {
        val how = tr.newTrip(trip.rides.firstOrNull()?.called(), trip.start.clock(), trip.due.clock(), plan.late)
        val wake = if (plan.wakeUp.isAfter(now)) " " + tr.stepAt(plan.items.first().label, plan.wakeUp.clock()) else ""
        "$why $how$wake"
    }
    return News(Told(key, trip?.id.orEmpty(), trip?.delay ?: 0, plan?.late == true, text), text)
}

/**
 * The weekly list to get ready now, with its moment: the first one of today or tomorrow. Null while [last] is still to come:
 * a list you made yourself is never replaced.
 */
fun dueRepeat(repeats: List<Repeat>, last: PlanInput?, now: LocalDateTime): Pair<Repeat, LocalDateTime>? {
    if (last != null && last.arriveBy.plusHours(1).isAfter(now)) return null
    return repeats.mapNotNull { r -> r.next(now)?.let { r to it } }.minByOrNull { it.second }
        ?.takeIf { !it.second.date.isAfter(now.date.plusDays(1)) }
}

/** When to look again in the background, or null when there is nothing to look for. [watch] = follow the train: to tell about delays or for the alarm. */
fun nextCheck(last: PlanInput?, repeats: List<Repeat>, watch: Boolean, now: LocalDateTime): LocalDateTime? {
    val trip = last?.trip()?.takeIf { watch && !it.rides.none { r -> r.tripId.isNotEmpty() } && now.isBefore(it.rides.last().departLive) }
    val live = trip?.let { maxOf(Planner.leave(it, last.extra).minusHours(WATCH_HOURS), now.plusMinutes(EVERY)) }
        ?.takeIf { it.isBefore(trip.rides.last().departLive) }
    val weekly = repeats.mapNotNull { r ->
        // The evening before; when that has passed (no internet, or the last list was still busy), try once an hour.
        r.next(now)?.let { if (it == last?.arriveBy) r.next(it) else it }?.let { maxOf(it.date.minusDays(1).atTime(EVENING), now.plusHours(1)) to it }
    }.filter { (check, at) -> check.isBefore(at) }.minOfOrNull { it.first }
    return listOfNotNull(live, weekly).minOrNull()
}
