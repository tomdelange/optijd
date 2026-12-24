package app.optijd.engine

import app.optijd.model.PlanInput
import java.time.LocalDateTime

/** Finds the trips for a list: from the form, for a weekly list, and again when your train does not run. */
class Maker(private val trains: TrainSource, private val car: CarSource) {
    /**
     * [list] with its trips, all by car or by public transport. [early] gets the list as soon as the best trip is known;
     * the rest (more choices for ‹ ›) can take seconds longer. Needs a location at both ends.
     */
    suspend fun search(list: PlanInput, byCar: Boolean, early: suspend (PlanInput) -> Unit = {}): PlanInput {
        val from = requireNotNull(list.from.spot)
        val to = requireNotNull(list.dest.spot)
        val deadline = Planner.deadline(list.dest, list.arriveBy)
        val trips = if (byCar) listOfNotNull(car.trip(from, to, deadline))
        else trains.trips(from, to, deadline, list.bike, list.rules) { early(list.copy(trips = it)) }
        return list.copy(trips = trips)
    }

    /** Other trips instead of one that does not run: the usual ones, or later ones when it is too late for those ([until]). */
    suspend fun others(list: PlanInput, until: LocalDateTime): PlanInput {
        val from = requireNotNull(list.from.spot)
        val to = requireNotNull(list.dest.spot)
        return list.copy(trips = trains.trips(from, to, until, list.bike, list.rules), pick = null, kept = null)
    }
}
