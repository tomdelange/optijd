package app.optijd.engine

import app.optijd.lang.Way
import app.optijd.lang.tr
import app.optijd.model.Arrival
import app.optijd.model.By
import app.optijd.model.Destination
import app.optijd.model.Kind
import app.optijd.model.Plan
import app.optijd.model.PlanInput
import app.optijd.model.PlanItem
import app.optijd.model.Rules
import app.optijd.model.Step
import app.optijd.model.Trip
import app.optijd.time.between
import app.optijd.time.isAfter
import app.optijd.time.isBefore
import app.optijd.time.minusMinutes
import app.optijd.time.minusSeconds
import app.optijd.time.minutesBetween
import app.optijd.time.wholeMinute
import kotlin.math.roundToLong
import kotlinx.datetime.LocalDateTime

/**
 * Counts back from "moet er zijn om [arriveBy]":
 * deadline (minus margin) → best trip that is at the door in time (late, little cycling) → leave home → each step.
 * Pure Kotlin, no Android: tested against the handwritten lists in PlannerTest.
 */
object Planner {

    /** At most this many minutes to spare = tight (yellow). */
    const val TIGHT_MINUTES = 5

    /** "Meer keuzes bij weinig treinen": fill ‹ › up to this many. */
    const val FEW_CHOICES = 4

    /** An earlier bus to the same train: at most this many minutes on the station, or you take an earlier train as well. */
    const val WAIT_MINUTES = 90L

    /**
     * This plan's steps: template minus skipped steps, with per-plan minute overrides. Skip the step that wakes you, and the
     * first one that is left wakes you: you never lose that alarm by accident.
     */
    fun effectiveSteps(steps: List<Step>, skipped: Set<Long> = emptySet(), minutes: Map<Long, Int> = emptyMap()): List<Step> {
        val left = steps.filter { it.id !in skipped }.map { s -> minutes[s.id]?.let { s.copy(minutes = it) } ?: s }
        val woke = steps.takeWhile { it.id in skipped }.any { it.bell }
        return left.mapIndexed { i, s -> if (i == 0 && woke) s.copy(bell = true) else s }
    }

    /** You must be at the door by this time: arriveBy − margin. */
    fun deadline(dest: Destination, arriveBy: LocalDateTime): LocalDateTime =
        arriveBy.minusMinutes(dest.marginMinutes.toLong())

    /** When you leave the door for [trip]: with a vehicle you also need [extra] minutes on the station. */
    fun leave(trip: Trip, extra: Int = 0): LocalDateTime =
        if (trip.rides.isEmpty()) trip.start else trip.start.minusMinutes(extra.toLong())

    /**
     * Index of the trip to take, among those at the door in time. As late as possible, but every minute of cycling
     * or walking counts as leaving [Rules.weight] minutes earlier: at 1×, 2 min to Alkmaar Noord beats 14 min to
     * Alkmaar for the same train if you leave at most 12 min earlier for it; at 2× up to 24. Equal: less
     * cycling/walking, then leave later. With [Rules.preferDirect] = N, a trip without transfers wins if you leave
     * for it at most N minutes earlier.
     */
    fun bestTrip(trips: List<Trip>, deadline: LocalDateTime, rules: Rules = Rules()): Int? {
        val fitting = trips.indices.filter { !trips[it].broken && !trips[it].due.isAfter(deadline) }
        val order = order(trips, rules)
        val best = fitting.maxWithOrNull(order) ?: return null
        val direct = rules.preferDirect ?: return best
        if (trips[best].transfers == 0) return best
        val earliest = leave(trips[best], rules.extra).minusMinutes(direct.toLong())
        return fitting.filter { trips[it].transfers == 0 && !leave(trips[it], rules.extra).isBefore(earliest) }.maxWithOrNull(order) ?: best
    }

    /** Worst first: [score], then more cycling/walking, then leaving earlier, then more transfers. */
    private fun order(trips: List<Trip>, rules: Rules) = compareBy<Int>(
        { score(trips[it], rules) }, { -trips[it].ownMinutes }, { leave(trips[it], rules.extra) }, { -trips[it].transfers },
    )

    /** When you leave, minus every minute you cycle or walk yourself (times the weight): later = better. */
    private fun score(trip: Trip, rules: Rules) =
        leave(trip, rules.extra).minusSeconds((trip.ownMinutes * rules.weight * 60).roundToLong())

    /**
     * The trips worth stepping through with ‹ ›, earliest arrival first: each next one lets you sleep longer but
     * arrives later. Per train you board only its best way counts (not: off at another station and walk 13 min).
     * A trip that arrives later AND scores worse — say a train after 17 min cycling, when one 2 min away arrives
     * earlier — is left out. With [Rules.preferDirect], the best ones without transfers stay too; [bestTrip] always
     * does. With [more] (experimental) and fewer than [FEW_CHOICES], the best of the left-out trains fill it up.
     */
    fun choices(trips: List<Trip>, deadline: LocalDateTime, rules: Rules = Rules(), more: Boolean = false): List<Int> {
        val order = order(trips, rules)
        val byArrival = compareBy<Int> { trips[it].due }.then(order.reversed())
        val running = trips.indices.filterNot { trips[it].broken }
        fun perTrain(ids: List<Int>) =
            ids.groupBy<Int, Any> { i -> trips[i].run { rides.getOrNull(main) }?.let { Triple(it.name, it.from, it.depart) } ?: i }.values.map { it.maxWith(order) }
        fun front(ids: List<Int>): List<Int> {
            var top: LocalDateTime? = null
            return perTrain(ids).sortedWith(byArrival).filter { i ->
                val s = score(trips[i], rules)
                (top?.let(s::isAfter) ?: true).also { if (it) top = s }
            }
        }
        val direct = if (rules.preferDirect == null) emptyList() else front(running.filter { trips[it].transfers == 0 })
        val best = listOfNotNull(bestTrip(trips, deadline, rules))
        val picked = (front(running) + direct + best).distinct()
        val fill = if (!more || picked.size >= FEW_CHOICES) emptyList()
        else (perTrain(running) - picked.toSet()).sortedWith(order.reversed()).take(FEW_CHOICES - picked.size)
        return (picked + fill).sortedWith(byArrival)
    }

    /** ‹ (−1) or › (+1) from trip [from]: the neighbouring one of [choices], or null at the end. */
    fun shift(trips: List<Trip>, from: Int, by: Int, deadline: LocalDateTime, rules: Rules = Rules(), more: Boolean = false): Int? {
        val byArrival = compareBy<Int> { trips[it].due }.then(order(trips, rules).reversed())
        val now = trips[from]
        // You took another bus to this train: its usual bus is not another train.
        fun same(i: Int) = now.main > 0 && trips[i].main > 0 && trips[i].run { rides[main] }.same(now.rides[now.main])
        val list = (choices(trips, deadline, rules, more).filterNot(::same) + from).distinct().sortedWith(byArrival)
        return list.getOrNull(list.indexOf(from) + by)
    }

    /**
     * ‹ (−1) or › (+1) at the bus to the train, from trip [from]: the trip with the bus before or after it, or null at the end.
     * The train stays the one of [held]. Only when you miss it with that bus (or would wait very long) it is another one: the
     * first after it, or else the last before it. The result is one of [trips], or a new one: this bus with that train.
     */
    fun otherBus(trips: List<Trip>, from: Int, by: Int, held: Int = from): Trip? {
        val now = trips[from]
        val hold = trips.getOrNull(held) ?: now
        if (now.main == 0) return null
        val best = compareBy<Trip>(
            { !it.rides[it.main].same(hold.rides[hold.main]) }, { it.due.isBefore(hold.due) }, { between(it.due, hold.due).absoluteValue }, { it.ownMinutes },
        )
        val all = trips.filter { it.main > 0 }.map { t -> t.onto(hold)?.takeIf { !it.broken } ?: t }.filter { !it.broken }
            .groupBy { t -> t.rides[0].let { Triple(it.name, it.from, it.depart) } }.values.map { it.minWith(best) }
        // Not: leave earlier and still be there later. And no stop further away for a few minutes that you walk more to get there.
        val useful = all.filter { t ->
            all.none {
                it.start.isAfter(t.start) && it.due.isBefore(t.due) ||
                    !it.due.isAfter(t.due) && between(it.start, t.start).absoluteValue.inWholeMinutes <= t.access - it.access && it.access < t.access
            }
        }
        return if (by < 0) useful.filter { it.start.isBefore(now.start) && !it.due.isAfter(now.due) }.minWithOrNull(compareByDescending<Trip> { it.start }.then(best))
        else useful.filter { it.start.isAfter(now.start) && !it.due.isBefore(now.due) }.minWithOrNull(compareBy<Trip> { it.start }.then(best))
    }

    /** The bus of this trip, and from the train on [other]. Null when it does not bring you there in time, or far too early. */
    private fun Trip.onto(other: Trip): Trip? {
        val mine = rides[main]
        val train = other.rides[other.main]
        if (mine.from != train.from || mine.depart.isAfter(train.depart) || minutes(rides[main - 1].there, train.leaves) > WAIT_MINUTES) return null
        val all = rides.take(main) + train.copy(walk = mine.walk) + other.rides.drop(other.main + 1)
        return copy(arrive = other.arrive, egress = other.egress, transfers = all.size - 1, rides = all)
    }

    /** Your [steps] at home, counted back from when you leave. */
    fun before(leave: LocalDateTime, steps: List<Step>): List<PlanItem> {
        var t = leave
        return steps.asReversed().map { s ->
            t = t.minusMinutes(s.minutes.toLong())
            PlanItem(t, s.name, s.minutes, Kind.STEP, stepId = s.id, bell = s.bell, extra = s.extra)
        }.asReversed()
    }

    /**
     * Builds the list from the trips the route planner found. [pick] chooses a trip (default: [bestTrip]);
     * [by] = how you get to the train; at the first stop you also need [Rules.extra] minutes. Null when no trip is usable.
     */
    fun plan(
        steps: List<Step>,
        dest: Destination,
        arriveBy: LocalDateTime,
        trips: List<Trip>,
        pick: Int? = null,
        by: By = By.BIKE,
        rules: Rules = Rules(),
    ): Plan? {
        val deadline = deadline(dest, arriveBy)
        val extra = rules.extra
        val index = pick?.takeIf { it in trips.indices && !trips[it].broken } ?: bestTrip(trips, deadline, rules) ?: return null
        val trip = trips[index]
        val way = if (trip.car != null) Way.DRIVE else if (trip.bike != null || by == By.BIKE) Way.CYCLE else Way.WALK
        val tail = mutableListOf<PlanItem>()
        val door: LocalDateTime

        if (trip.rides.isEmpty()) { // just cycling/walking there
            door = leave(trip)
            tail += PlanItem(door, tr.go(way, dest.name), trip.minutes, Kind.LEAVE, trip = trip.takeIf { it.route != null })
        } else {
            val toFirst = trip.access + extra
            door = leave(trip, extra)
            tail += PlanItem(door, tr.go(way, trip.rides[0].from), toFirst, Kind.LEAVE)
            // By bus to the train: the bus on its own line, so you see when the train leaves.
            val train = if (by == By.BUS) trip.main else 0
            trip.rides.take(train).forEach { r ->
                tail += PlanItem(r.leaves, r.kind, minutes(r.leaves, r.there), Kind.BUS, until = r.there, mode = r.mode)
            }
            val ride = trip.rides[train]
            val departs = if (train == 0) trip.depart else ride.leaves
            tail += PlanItem(departs, ride.kind, minutes(departs, trip.rideEnd), Kind.TRAIN, until = trip.rideEnd, mode = ride.mode, trip = trip)
            if (trip.egress > 0) tail += PlanItem(trip.rideEnd, tr.go(Way.WALK, dest.name), trip.egress, Kind.LEG)
        }
        tail += PlanItem(arriveBy, dest.name, null, Kind.ARRIVE)

        // Late only after the time itself; inside the margin or with 5 min or less to spare it is tight.
        val spare = minutesBetween(trip.due, arriveBy)
        val arrival = when {
            spare < 0 -> Arrival.LATE
            trip.route != null -> Arrival.ON_TIME // planned to be there exactly then, and already on the safe side
            spare <= TIGHT_MINUTES || spare < dest.marginMinutes -> Arrival.TIGHT
            else -> Arrival.ON_TIME
        }
        return Plan(before(door, steps) + tail, index, arrival, trip.due.takeIf { arrival == Arrival.LATE })
    }
}

private fun minutes(from: LocalDateTime, to: LocalDateTime) = minutesBetween(from, to).toInt()

/** Arrival on whole minutes, as the list shows it: live times can have seconds (+30 s is not late). */
internal val Trip.due: LocalDateTime get() = arrive.wholeMinute()

/** Recomputes a saved plan, including its own tweaks. */
fun PlanInput.compute(): Plan? =
    Planner.plan(Planner.effectiveSteps(steps, skipped, minutes), dest, arriveBy, trips, pick ?: kept, by, rules)
