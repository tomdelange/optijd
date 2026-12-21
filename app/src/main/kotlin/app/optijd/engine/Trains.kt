package app.optijd.engine

import app.optijd.model.Hit
import app.optijd.model.Place
import app.optijd.model.Station
import app.optijd.model.Trip
import java.time.LocalDateTime
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** Where a trip starts: your own station, or a GPS point you cycle/walk from (then the source picks the station). */
sealed interface From {
    data class Stop(val station: Station) : From
    data class Point(val lat: Double, val lon: Double, val bike: Boolean) : From
}

/** Where trips come from (Transitous now); the rest of the app only knows this. */
fun interface TrainSource {
    /** Trips [from] → [to] that arrive around [arriveBy]: some in time, a few later (to pick with ‹ ›), sorted by departure. */
    suspend fun trips(from: From, to: Station, arriveBy: LocalDateTime): List<Trip>
}

/** Finds stations and addresses by name, and the address at a point. */
interface PlaceSearch {
    suspend fun stations(query: String): List<Hit>
    suspend fun addresses(query: String): List<Hit>
    suspend fun addressAt(lat: Double, lon: Double): Hit?
}

/** Metres between two points (haversine: plenty precise for "am I at home"). */
fun distanceMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
    fun rad(d: Double) = Math.toRadians(d)
    val a = sin(rad(lat2 - lat1) / 2).pow(2) + cos(rad(lat1)) * cos(rad(lat2)) * sin(rad(lon2 - lon1) / 2).pow(2)
    return 2 * 6_371_000 * asin(sqrt(a))
}

/** The saved place you are at: the closest one with a location, within [maxMeters]. */
fun nearestPlace(places: List<Place>, lat: Double, lon: Double, maxMeters: Double = 300.0): Place? =
    places.mapNotNull { p -> if (p.lat == null || p.lon == null) null else p to distanceMeters(lat, lon, p.lat, p.lon) }
        .filter { it.second <= maxMeters }
        .minByOrNull { it.second }?.first
