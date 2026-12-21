package app.optijd.engine

import app.optijd.model.Destination
import app.optijd.model.Kind
import app.optijd.model.Plan
import app.optijd.model.PlanInput
import app.optijd.model.PlanItem
import app.optijd.model.Step
import app.optijd.model.Trip
import java.time.LocalDateTime

/**
 * Counts back from "moet er zijn om [arriveBy]":
 * deadline (minus margin) → best trip that is at the door in time (late, little cycling) → leave home → each step.
 * Pure Kotlin, no Android: tested against the handwritten lists in PlannerTest.
 */
object Planner {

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
        val fitting = trips.indices.filter { !trips[it].arrive.isAfter(deadline) }
        fun at(i: Int) = leave(trips[i], extra)
        val order = compareBy<Int>({ at(it).minusMinutes(trips[it].ownMinutes.toLong()) }, { -trips[it].ownMinutes }, ::at, { -trips[it].transfers })
        val best = fitting.maxWithOrNull(order) ?: return null
        if (preferDirect == null || trips[best].transfers == 0) return best
        val earliest = at(best).minusMinutes(preferDirect.toLong())
        return fitting.filter { trips[it].transfers == 0 && !at(it).isBefore(earliest) }.maxWithOrNull(order) ?: best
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

        return Plan(head + tail, index, trip.arrive.isAfter(deadline))
    }
}

/** Recomputes a saved plan, including its own tweaks. */
fun PlanInput.compute(): Plan? =
    Planner.plan(Planner.effectiveSteps(steps, skipped, minutes), dest, arriveBy, trips, pick, preferDirect, bike, extra)
