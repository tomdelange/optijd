package app.optijd.engine

import app.optijd.model.Destination
import app.optijd.model.Kind
import app.optijd.model.Place
import app.optijd.model.Plan
import app.optijd.model.PlanInput
import app.optijd.model.PlanItem
import app.optijd.model.Step
import app.optijd.model.Trip
import java.time.LocalDateTime

/**
 * Counts back from "moet er zijn om [arriveBy]":
 * deadline for the train → latest train that makes it → leave home → each step of the routine.
 * Pure Kotlin, no Android: tested against the handwritten lists in PlannerTest.
 */
object Planner {

    /** This plan's steps: template minus skipped steps, with per-plan minute overrides. */
    fun effectiveSteps(steps: List<Step>, skipped: Set<Long> = emptySet(), minutes: Map<Long, Int> = emptyMap()) =
        steps.filter { it.id !in skipped }.map { s -> minutes[s.id]?.let { s.copy(minutes = it) } ?: s }

    /** The train must arrive by this time: arriveBy − last leg − margin. */
    fun trainDeadline(dest: Destination, arriveBy: LocalDateTime): LocalDateTime =
        arriveBy.minusMinutes((dest.travelMinutes + dest.marginMinutes).toLong())

    /** Index of the latest-departing trip that still arrives in time ([trips] sorted by departure). */
    fun latestFitting(trips: List<Trip>, deadline: LocalDateTime): Int? =
        trips.indexOfLast { !it.arrive.isAfter(deadline) }.takeIf { it >= 0 }

    /**
     * Builds the list. For a train destination, [pick] chooses a trip (default: latest that fits);
     * returns null when there is no usable train.
     */
    fun plan(
        steps: List<Step>,
        from: Place,
        dest: Destination,
        arriveBy: LocalDateTime,
        trips: List<Trip> = emptyList(),
        pick: Int? = null,
    ): Plan? {
        val tail = mutableListOf<PlanItem>()
        val leave: LocalDateTime
        var index: Int? = null
        var late = false

        if (dest.byTrain) {
            val deadline = trainDeadline(dest, arriveBy)
            index = (pick ?: latestFitting(trips, deadline))?.takeIf { it in trips.indices } ?: return null
            val trip = trips[index]
            late = trip.arrive.isAfter(deadline)
            leave = trip.depart.minusMinutes(from.toStationMinutes.toLong())
            tail += PlanItem(leave, from.travelLabel, from.toStationMinutes, Kind.LEAVE)
            tail += PlanItem(trip.depart, "Trein", trip.minutes, Kind.TRAIN, until = trip.arrive)
            if (dest.travelMinutes > 0) tail += PlanItem(trip.arrive, "Naar ${dest.name}", dest.travelMinutes, Kind.LEG)
        } else {
            leave = arriveBy.minusMinutes((dest.travelMinutes + dest.marginMinutes).toLong())
            tail += PlanItem(leave, from.travelLabel, dest.travelMinutes, Kind.LEAVE)
        }
        tail += PlanItem(arriveBy, dest.name, null, Kind.ARRIVE)

        var t = leave
        val head = steps.asReversed().map { s ->
            t = t.minusMinutes(s.minutes.toLong())
            PlanItem(t, s.name, s.minutes, Kind.STEP, stepId = s.id)
        }.asReversed()

        return Plan(head + tail, index, late)
    }
}

/** Recomputes a saved plan, including its own tweaks. */
fun PlanInput.compute(): Plan? =
    Planner.plan(Planner.effectiveSteps(steps, skipped, minutes), from, dest, arriveBy, trips, pick)
