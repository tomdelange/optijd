package app.optijd.engine

import app.optijd.model.Station
import app.optijd.model.Trip
import java.time.LocalDateTime

/** Where trips come from (Transitous now); the rest of the app only knows this. */
fun interface TrainSource {
    /** Trips [from] → [to] that arrive around [arriveBy]: some in time, a few later (to pick with ‹ ›), sorted by departure. */
    suspend fun trips(from: Station, to: Station, arriveBy: LocalDateTime): List<Trip>
}

/** Finds stations/stops by name while you type. */
fun interface StationSearch {
    suspend fun stations(query: String): List<Station>
}
