package app.optijd.engine

import app.optijd.model.Bike
import app.optijd.model.PlanInput
import app.optijd.model.Travel
import kotlinx.datetime.LocalDateTime

/** Finds the trips for a list: from the form, for a weekly list, and again when your train does not run. */
class Maker(private val trains: TrainSource, private val car: CarSource, private val cycling: BikeSource) {
    /** You will probably ask for trips soon: load what can be loaded already. */
    suspend fun warm(travel: Travel) = when (travel) {
        Travel.TRAIN -> trains.warm()
        Travel.CAR -> car.warm()
        Travel.BIKE -> cycling.warm()
    }

    /**
     * [list] with its trips, all by public transport, by car or on [bike]. [early] gets the list as soon as the best trip is known;
     * the rest (more choices for ‹ ›) can take seconds longer. Needs a location at both ends.
     */
    suspend fun search(list: PlanInput, travel: Travel, bike: Bike, early: suspend (PlanInput) -> Unit = {}): PlanInput {
        val from = requireNotNull(list.from.spot)
        val to = requireNotNull(list.dest.spot)
        val deadline = Planner.deadline(list.dest, list.arriveBy)
        val trips = when (travel) {
            Travel.TRAIN -> trains.trips(from, to, deadline, list.by, list.rules) { early(list.copy(trips = it)) }
            Travel.CAR -> listOfNotNull(car.trip(from, to, deadline))
            Travel.BIKE -> listOfNotNull(cycling.trip(from, to, deadline, bike))
        }
        return list.copy(trips = trips)
    }

    /** Other trips instead of one that does not run: the usual ones, or later ones when it is too late for those ([until]). */
    suspend fun others(list: PlanInput, until: LocalDateTime): PlanInput {
        val from = requireNotNull(list.from.spot)
        val to = requireNotNull(list.dest.spot)
        return list.copy(trips = trains.trips(from, to, until, list.by, list.rules)).unpicked()
    }
}
