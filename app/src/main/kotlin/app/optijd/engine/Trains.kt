package app.optijd.engine

import app.optijd.model.Destination
import app.optijd.model.Place
import app.optijd.model.Trip
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

/** Where trains come from. Swapped for NS in fase 3; the rest of the app does not change. */
fun interface TrainSource {
    suspend fun trips(from: Place, dest: Destination, arriveBy: LocalDateTime): List<Trip>
}

/** Placeholder until NS: a train at :20 and :50 of every hour, 68 min ride (like the 07:20 → 08:28). */
object ExampleTrains : TrainSource {
    override suspend fun trips(from: Place, dest: Destination, arriveBy: LocalDateTime): List<Trip> {
        val first = arriveBy.minusHours(4).truncatedTo(ChronoUnit.HOURS).plusMinutes(20)
        return (0 until 10).map { first.plusMinutes(30L * it).let { d -> Trip(d, d.plusMinutes(68)) } }
    }
}
