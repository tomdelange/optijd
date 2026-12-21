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

    /**
     * Index of the trip to take ([trips] sorted by departure): the latest one that still arrives in time.
     * With [preferDirect] = N, a trip without transfers wins if it leaves at most N minutes earlier.
     */
    fun bestTrip(trips: List<Trip>, deadline: LocalDateTime, preferDirect: Int? = null): Int? {
        fun fits(i: Int) = !trips[i].arrive.isAfter(deadline)
        val latest = trips.indices.lastOrNull(::fits) ?: return null
        if (preferDirect == null || trips[latest].transfers == 0) return latest
        val earliest = trips[latest].depart.minusMinutes(preferDirect.toLong())
        return (latest downTo 0).firstOrNull { fits(it) && trips[it].transfers == 0 && !trips[it].depart.isBefore(earliest) } ?: latest
    }

    /**
     * Builds the list. For a train destination, [pick] chooses a trip (default: [bestTrip]);
     * returns null when there is no usable train.
     */
    fun plan(
        steps: List<Step>,
        from: Place,
        dest: Destination,
        arriveBy: LocalDateTime,
        trips: List<Trip> = emptyList(),
        pick: Int? = null,
        preferDirect: Int? = null,
    ): Plan? {
        val tail = mutableListOf<PlanItem>()
        val leave: LocalDateTime
        var index: Int? = null
        var late = false

        if (dest.byTrain) {
            val deadline = trainDeadline(dest, arriveBy)
            index = (pick ?: bestTrip(trips, deadline, preferDirect))?.takeIf { it in trips.indices } ?: return null
            val trip = trips[index]
            late = trip.arrive.isAfter(deadline)
            // From a saved place: your own minutes to your station. From GPS: Transitous' bike/walk + extra on the station.
            val toTrain = from.toStationMinutes + trip.access
            leave = trip.depart.minusMinutes(toTrain.toLong())
            val label = if (from.station == null && trip.rides.isNotEmpty()) "${from.travelLabel} naar ${trip.rides[0].from}" else from.travelLabel
            tail += PlanItem(leave, label, toTrain, Kind.LEAVE)
            tail += PlanItem(trip.depart, trip.label, trip.minutes, Kind.TRAIN, until = trip.arrive, trip = trip)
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
    Planner.plan(Planner.effectiveSteps(steps, skipped, minutes), from, dest, arriveBy, trips, pick, preferDirect)
