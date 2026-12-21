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
 * deadline (minus margin) → latest trip that is at the door in time → leave home → each step of the routine.
 * Pure Kotlin, no Android: tested against the handwritten lists in PlannerTest.
 */
object Planner {

    /** This plan's steps: template minus skipped steps, with per-plan minute overrides. */
    fun effectiveSteps(steps: List<Step>, skipped: Set<Long> = emptySet(), minutes: Map<Long, Int> = emptyMap()) =
        steps.filter { it.id !in skipped }.map { s -> minutes[s.id]?.let { s.copy(minutes = it) } ?: s }

    /** You must be at the door by this time: arriveBy − margin. */
    fun deadline(dest: Destination, arriveBy: LocalDateTime): LocalDateTime =
        arriveBy.minusMinutes(dest.marginMinutes.toLong())

    /**
     * Index of the trip to take ([trips] sorted by when you leave): the latest one that is at the door in time.
     * With [preferDirect] = N, a trip without transfers wins if you leave for it at most N minutes earlier.
     */
    fun bestTrip(trips: List<Trip>, deadline: LocalDateTime, preferDirect: Int? = null): Int? {
        fun fits(i: Int) = !trips[i].arrive.isAfter(deadline)
        val latest = trips.indices.lastOrNull(::fits) ?: return null
        if (preferDirect == null || trips[latest].transfers == 0) return latest
        val earliest = trips[latest].start.minusMinutes(preferDirect.toLong())
        return (latest downTo 0).firstOrNull { fits(it) && trips[it].transfers == 0 && !trips[it].start.isBefore(earliest) } ?: latest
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
        val index = (pick ?: bestTrip(trips, deadline, preferDirect))?.takeIf { it in trips.indices } ?: return null
        val trip = trips[index]
        val way = if (bike) "Fietsen" else "Lopen"
        val tail = mutableListOf<PlanItem>()
        val leave: LocalDateTime

        if (trip.rides.isEmpty()) { // just cycling/walking there
            leave = trip.depart
            tail += PlanItem(leave, "$way naar ${dest.name}", trip.minutes, Kind.LEAVE)
        } else {
            val toFirst = trip.access + extra
            leave = trip.depart.minusMinutes(toFirst.toLong())
            tail += PlanItem(leave, "$way naar ${trip.rides[0].from}", toFirst, Kind.LEAVE)
            tail += PlanItem(trip.depart, trip.label, trip.minutes, Kind.TRAIN, until = trip.rideEnd, trip = trip)
            if (trip.egress > 0) tail += PlanItem(trip.rideEnd, "Lopen naar ${dest.name}", trip.egress, Kind.LEG)
        }
        tail += PlanItem(arriveBy, dest.name, null, Kind.ARRIVE)

        var t = leave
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
