package app.optijd.engine

import app.optijd.model.Arrival
import app.optijd.model.Destination
import app.optijd.model.Kind
import app.optijd.model.Plan
import app.optijd.model.PlanInput
import app.optijd.model.PlanItem
import app.optijd.model.Step
import app.optijd.model.Trip
import java.time.Duration
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

/**
 * Counts back from "moet er zijn om [arriveBy]":
 * deadline (minus margin) → best trip that is at the door in time (late, little cycling) → leave home → each step.
 * Pure Kotlin, no Android: tested against the handwritten lists in PlannerTest.
 */
object Planner {

    /** At most this many minutes to spare = tight (yellow). */
    const val TIGHT_MINUTES = 5

    /** This plan's steps: template minus skipped steps, with per-plan minute overrides. */
    fun effectiveSteps(steps: List<Step>, skipped: Set<Long> = emptySet(), minutes: Map<Long, Int> = emptyMap()) =
        steps.filter { it.id !in skipped }.map { s -> minutes[s.id]?.let { s.copy(minutes = it) } ?: s }

    /** You must be at the door by this time: arriveBy − margin. */
    fun deadline(dest: Destination, arriveBy: LocalDateTime): LocalDateTime =
        arriveBy.minusMinutes(dest.marginMinutes.toLong())

    /** When you leave the door for [trip]: with a vehicle you also need [extra] minutes on the station. */
    fun leave(trip: Trip, extra: Int = 0): LocalDateTime =
        if (trip.rides.isEmpty()) trip.start else trip.start.minusMinutes(extra.toLong())

    /**
     * Index of the trip to take, among those at the door in time. As late as possible, but every minute of cycling
     * or walking counts as leaving a minute earlier: 2 min to Alkmaar Noord beats 14 min to Alkmaar for the same
     * train, even if you leave a few minutes earlier for it (up to 12). Equal: less cycling/walking, then leave later.
     * With [preferDirect] = N, a trip without transfers wins if you leave for it at most N minutes earlier.
     */
    fun bestTrip(trips: List<Trip>, deadline: LocalDateTime, preferDirect: Int? = null, extra: Int = 0): Int? {
        val fitting = trips.indices.filter { !trips[it].due.isAfter(deadline) }
        val order = order(trips, extra)
        val best = fitting.maxWithOrNull(order) ?: return null
        if (preferDirect == null || trips[best].transfers == 0) return best
        val earliest = leave(trips[best], extra).minusMinutes(preferDirect.toLong())
        return fitting.filter { trips[it].transfers == 0 && !leave(trips[it], extra).isBefore(earliest) }.maxWithOrNull(order) ?: best
    }

    /** Worst first: [score], then more cycling/walking, then leaving earlier, then more transfers. */
    private fun order(trips: List<Trip>, extra: Int) = compareBy<Int>(
        { score(trips[it], extra) }, { -trips[it].ownMinutes }, { leave(trips[it], extra) }, { -trips[it].transfers },
    )

    /** When you leave, minus every minute you cycle or walk yourself: later = better. */
    private fun score(trip: Trip, extra: Int) = leave(trip, extra).minusMinutes(trip.ownMinutes.toLong())

    /** Arrival on whole minutes, as the list shows it: live times can have seconds (+30 s is not late). */
    private val Trip.due get() = arrive.truncatedTo(ChronoUnit.MINUTES)

    /**
     * The trips worth stepping through with ‹ ›, earliest arrival first: each next one lets you sleep longer but
     * arrives later. Per train you board only its best way counts (not: off at another station and walk 13 min).
     * A trip that arrives later AND scores worse — say a train after 17 min cycling, when one 2 min away arrives
     * earlier — is left out. With [preferDirect], the best ones without transfers stay too; [bestTrip] always does.
     */
    fun choices(trips: List<Trip>, deadline: LocalDateTime, preferDirect: Int? = null, extra: Int = 0): List<Int> {
        val order = order(trips, extra)
        val byArrival = compareBy<Int> { trips[it].due }.then(order.reversed())
        fun front(ids: List<Int>): List<Int> {
            var top: LocalDateTime? = null
            val perTrain = ids.groupBy<Int, Any> { i -> trips[i].rides.firstOrNull()?.let { Triple(it.name, it.from, it.depart) } ?: i }
            return perTrain.values.map { it.maxWith(order) }.sortedWith(byArrival).filter { i ->
                val s = score(trips[i], extra)
                (top?.let(s::isAfter) ?: true).also { if (it) top = s }
            }
        }
        val direct = if (preferDirect == null) emptyList() else front(trips.indices.filter { trips[it].transfers == 0 })
        val best = listOfNotNull(bestTrip(trips, deadline, preferDirect, extra))
        return (front(trips.indices.toList()) + direct + best).distinct().sortedWith(byArrival)
    }

    /** ‹ (−1) or › (+1) from trip [from]: the neighbouring one of [choices], or null at the end. */
    fun shift(trips: List<Trip>, from: Int, by: Int, deadline: LocalDateTime, preferDirect: Int? = null, extra: Int = 0): Int? {
        val byArrival = compareBy<Int> { trips[it].due }.then(order(trips, extra).reversed())
        val list = (choices(trips, deadline, preferDirect, extra) + from).distinct().sortedWith(byArrival)
        return list.getOrNull(list.indexOf(from) + by)
    }

    /**
     * Builds the list from the trips the route planner found. [pick] chooses a trip (default: [bestTrip]);
     * [bike] cycle or walk to the first stop, plus [extra] minutes there. Null when no trip is usable.
     */
    fun plan(
        steps: List<Step>,
        dest: Destination,
        arriveBy: LocalDateTime,
        trips: List<Trip>,
        pick: Int? = null,
        preferDirect: Int? = null,
        bike: Boolean = true,
        extra: Int = 0,
    ): Plan? {
        val deadline = deadline(dest, arriveBy)
        val index = (pick ?: bestTrip(trips, deadline, preferDirect, extra))?.takeIf { it in trips.indices } ?: return null
        val trip = trips[index]
        val way = if (bike) "Fietsen" else "Lopen"
        val tail = mutableListOf<PlanItem>()
        val door: LocalDateTime

        if (trip.rides.isEmpty()) { // just cycling/walking there
            door = leave(trip)
            tail += PlanItem(door, "$way naar ${dest.name}", trip.minutes, Kind.LEAVE)
        } else {
            val toFirst = trip.access + extra
            door = leave(trip, extra)
            tail += PlanItem(door, "$way naar ${trip.rides[0].from}", toFirst, Kind.LEAVE)
            tail += PlanItem(trip.depart, trip.label, trip.minutes, Kind.TRAIN, until = trip.rideEnd, trip = trip)
            if (trip.egress > 0) tail += PlanItem(trip.rideEnd, "Lopen naar ${dest.name}", trip.egress, Kind.LEG)
        }
        tail += PlanItem(arriveBy, dest.name, null, Kind.ARRIVE)

        var t = door
        val head = steps.asReversed().map { s ->
            t = t.minusMinutes(s.minutes.toLong())
            PlanItem(t, s.name, s.minutes, Kind.STEP, stepId = s.id)
        }.asReversed()

        // Late only after the time itself; inside the margin or with 5 min or less to spare it is tight.
        val spare = Duration.between(trip.due, arriveBy).toMinutes()
        val arrival = when {
            spare < 0 -> Arrival.LATE
            spare <= TIGHT_MINUTES || spare < dest.marginMinutes -> Arrival.TIGHT
            else -> Arrival.ON_TIME
        }
        return Plan(head + tail, index, arrival)
    }
}

/** Recomputes a saved plan, including its own tweaks. */
fun PlanInput.compute(): Plan? =
    Planner.plan(Planner.effectiveSteps(steps, skipped, minutes), dest, arriveBy, trips, pick, preferDirect, bike, extra)
