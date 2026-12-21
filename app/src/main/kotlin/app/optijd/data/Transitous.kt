package app.optijd.data

import app.optijd.engine.StationSearch
import app.optijd.engine.TrainSource
import app.optijd.model.Ride
import app.optijd.model.Station
import app.optijd.model.Trip
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.net.URLEncoder
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Trips and stations from Transitous (https://transitous.org): free, open, all public transport.
 * Their rules: open source, non-commercial, light use, a User-Agent with contact, credit in the app.
 */
class Transitous(
    private val userAgent: String,
    private val base: String = "https://api.transitous.org/api",
    private val zone: ZoneId = ZoneId.systemDefault(),
) : TrainSource, StationSearch {

    override suspend fun trips(from: Station, to: Station, arriveBy: LocalDateTime): List<Trip> {
        val time = arriveBy.atZone(zone).toOffsetDateTime().toString()
        val query = "/v6/plan?fromPlace=${enc(from.code)}&toPlace=${enc(to.code)}&time=${enc(time)}&arriveBy=true&numItineraries=5&detailedLegs=false"
        val first = parsePlan(get(query), zone)
        // One page more: trips that arrive a bit later, so ‹ › can show them. Not needed to make the list.
        val later = first.next?.let { cursor ->
            try {
                parsePlan(get("$query&pageCursor=${enc(cursor)}"), zone).trips
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                null
            }
        }.orEmpty()
        return (first.trips + later)
            .distinctBy { Triple(it.depart, it.arrive, it.rides.map(Ride::name)) }
            .sortedWith(compareBy({ it.depart }, { it.arrive }))
    }

    override suspend fun stations(query: String): List<Station> =
        parseStations(get("/v1/geocode?text=${enc(query)}&type=STOP&language=nl&numResults=10"))

    /** GET → body; every failure becomes an IOException with a message for the snackbar. */
    private suspend fun get(path: String): String = withContext(Dispatchers.IO) {
        val (code, body) = try {
            val c = URI(base + path).toURL().openConnection() as HttpURLConnection
            try {
                c.connectTimeout = 10_000
                c.readTimeout = 20_000
                c.setRequestProperty("User-Agent", userAgent)
                c.setRequestProperty("Accept", "application/json")
                c.responseCode.let { it to if (it == 200) c.inputStream.bufferedReader().use { r -> r.readText() } else "" }
            } finally {
                c.disconnect()
            }
        } catch (e: IOException) {
            throw IOException("Geen verbinding met Transitous — staat je internet aan?", e)
        }
        when (code) {
            200 -> body
            429 -> throw IOException("Transitous is even druk — probeer het zo opnieuw")
            else -> throw IOException("Transitous gaf een fout (code $code)")
        }
    }

    private companion object {
        fun enc(s: String): String = URLEncoder.encode(s, "UTF-8").replace("+", "%20")
    }
}

// ---- Parsing: plain functions, tested against a saved response (TransitousTest). ----

private val json = Json { ignoreUnknownKeys = true }

internal class Page(val trips: List<Trip>, val next: String?)

@Serializable private class PlanDto(val itineraries: List<ItineraryDto> = emptyList(), val nextPageCursor: String? = null)
@Serializable private class ItineraryDto(val legs: List<LegDto> = emptyList())
@Serializable private class StopDto(val name: String = "", val track: String? = null, val scheduledTrack: String? = null)

@Serializable
private class LegDto(
    val mode: String,
    val from: StopDto,
    val to: StopDto,
    val startTime: String,
    val endTime: String,
    val scheduledStartTime: String? = null,
    val scheduledEndTime: String? = null,
    val realTime: Boolean = false,
    val cancelled: Boolean = false,
    val displayName: String? = null,
    val routeShortName: String? = null,
    val headsign: String? = null,
)

@Serializable
private class MatchDto(
    val id: String,
    val name: String,
    val lat: Double? = null,
    val lon: Double? = null,
    val country: String? = null,
    val modes: List<String> = emptyList(),
)

/**
 * A plan response → trips in local time. Cancelled trips are dropped; walking is not a ride.
 * A trip leaves at the earliest and arrives at the latest of timetable/live, so you are never too late.
 */
internal fun parsePlan(body: String, zone: ZoneId): Page {
    val dto = json.decodeFromString<PlanDto>(body)
    fun time(s: String): LocalDateTime = Instant.parse(s).atZone(zone).toLocalDateTime()
    fun minutes(a: LocalDateTime, b: LocalDateTime) = Duration.between(a, b).toMinutes().toInt()

    val trips = dto.itineraries.mapNotNull { itinerary ->
        val legs = itinerary.legs.takeIf { it.isNotEmpty() && it.none(LegDto::cancelled) } ?: return@mapNotNull null
        val rides = legs.filter { it.mode != "WALK" }.map { l ->
            val depart = time(l.scheduledStartTime ?: l.startTime)
            val arrive = time(l.scheduledEndTime ?: l.endTime)
            Ride(
                mode = l.mode,
                name = l.displayName ?: l.routeShortName.orEmpty(),
                headsign = l.headsign.orEmpty(),
                from = l.from.name,
                to = l.to.name,
                depart = depart,
                arrive = arrive,
                track = l.from.track ?: l.from.scheduledTrack,
                arriveTrack = l.to.track ?: l.to.scheduledTrack,
                delay = minutes(depart, time(l.startTime)),
                arriveDelay = minutes(arrive, time(l.endTime)),
                live = l.realTime,
            )
        }
        if (rides.isEmpty()) return@mapNotNull null
        val first = legs.first()
        val last = legs.last()
        Trip(
            depart = minOf(time(first.startTime), time(first.scheduledStartTime ?: first.startTime)),
            arrive = maxOf(time(last.endTime), time(last.scheduledEndTime ?: last.endTime)),
            transfers = rides.size - 1,
            rides = rides,
        )
    }
    return Page(trips, dto.nextPageCursor)
}

private val nearby = setOf("NL", "BE", "DE")
private fun MatchDto.rail() = modes.any { "RAIL" in it || it == "LONG_DISTANCE" || it == "SUBURBAN" }

/** A geocode response → stops around NL, train stations first. */
internal fun parseStations(body: String): List<Station> =
    json.decodeFromString<List<MatchDto>>(body)
        .filter { it.country == null || it.country in nearby }
        .sortedByDescending { it.rail() }
        .distinctBy { it.name }
        .map { Station(it.id, it.name, it.lat, it.lon) }
