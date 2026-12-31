package app.optijd.engine

import app.optijd.model.Bike
import app.optijd.model.By
import app.optijd.model.Hit
import app.optijd.model.Place
import app.optijd.model.Rules
import app.optijd.model.Spot
import app.optijd.model.Trip
import app.optijd.time.between
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlinx.datetime.LocalDateTime

/** Where trips come from (Transitous); the rest of the app only knows this. */
interface TrainSource {
    /**
     * Door-to-door trips [from] → [to] that arrive around [arriveBy], getting to the train as [by] says (when no bus is in time, then on foot):
     * some in time, a few later (to pick with ‹ ›), sorted by when you leave. [rules] decide which ones are worth
     * an extra search with less cycling or walking. As soon as the best trip is known, [early] gets what is there: enough
     * for the list. The rest (more choices for ‹ ›) can take seconds longer.
     */
    suspend fun trips(
        from: Spot, to: Spot, arriveBy: LocalDateTime, by: By, rules: Rules, early: suspend (List<Trip>) -> Unit = {},
    ): List<Trip>

    /** Live info about this very [trip]: delays, tracks, cancelled. Null when there is none (yet); what is unknown stays as it was. */
    suspend fun refresh(trip: Trip): Trip? = null

    /** You will probably ask for trips soon. */
    suspend fun warm() {}
}

/** Driving all the way (Valhalla + jams + roadworks). */
fun interface CarSource {
    /** The quickest drive that is at the door at [arriveBy], or null when there is no road. */
    suspend fun trip(from: Spot, to: Spot, arriveBy: LocalDateTime): Trip?

    /** You will probably ask for a drive soon: load what can be loaded already. */
    suspend fun warm() {}
}

/** Cycling all the way (Valhalla + the wind of Open-Meteo). */
fun interface BikeSource {
    /** The quickest ride on [bike] that is at the door at [arriveBy], or null when there is no way. */
    suspend fun trip(from: Spot, to: Spot, arriveBy: LocalDateTime, bike: Bike): Trip?

    suspend fun warm() {}
}

/** Finds addresses, places and stops by name, and the address at a point. */
interface PlaceSearch {
    suspend fun places(query: String): List<Hit>
    suspend fun addressAt(lat: Double, lon: Double): Hit?
}

/** Metres between two points (haversine: plenty precise for "am I at home"). */
fun distanceMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
    val a = sin(radians(lat2 - lat1) / 2).pow(2) + cos(radians(lat1)) * cos(radians(lat2)) * sin(radians(lon2 - lon1) / 2).pow(2)
    return 2 * 6_371_000 * asin(sqrt(a))
}

/** The saved place you are at: the closest one with a location, within [maxMeters]. */
fun nearestPlace(places: List<Place>, lat: Double, lon: Double, maxMeters: Double = 300.0): Place? =
    places.mapNotNull { p -> if (p.lat == null || p.lon == null) null else p to distanceMeters(lat, lon, p.lat, p.lon) }
        .filter { it.second <= maxMeters }
        .minByOrNull { it.second }?.first
