package app.optijd.data

import app.optijd.engine.Planner
import app.optijd.engine.TrainSource
import app.optijd.lang.tr
import app.optijd.model.Hit
import app.optijd.model.HitKind
import app.optijd.model.Ride
import app.optijd.model.Rules
import app.optijd.model.Spot
import app.optijd.model.Trip
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable

/**
 * Door-to-door trips from Transitous (https://transitous.org): free, open, all Dutch public transport with live
 * data (OpenOV/NDOV). It picks the stops itself, cycling or walking to the first one.
 * Their rules: open source, non-commercial, light use, a User-Agent with contact, credit in the app.
 */
class Transitous(
    private val http: Fetch,
    private val base: String = "https://api.transitous.org/api",
    private val zone: ZoneId = ZoneId.systemDefault(),
    private val budget: Budget = Budget(),
) : TrainSource {
    private val answers = Answers(ttl = 120_000) // short: there is live info in it

    private suspend fun get(url: String, reserve: Int = 0): String = answers.find(url) ?: run {
        budget.take(reserve)
        http.get(url, NAME).also { answers.keep(url, it) }
    }

    override suspend fun trips(
        from: Spot, to: Spot, arriveBy: LocalDateTime, bike: Boolean, rules: Rules, early: suspend (List<Trip>) -> Unit,
    ): List<Trip> = withContext(Dispatchers.Default) {
        val way = if (bike) "BIKE" else "WALK"
        // Whole seconds: with a fraction (.163486) the server silently searches days earlier.
        fun query(maxPre: Int? = null, maxPost: Int? = null, until: LocalDateTime = arriveBy) =
            "$base/v6/plan?fromPlace=${point(from)}&toPlace=${point(to)}&time=${enc(until.truncatedTo(ChronoUnit.SECONDS).atZone(zone).toOffsetDateTime().toString())}" +
                "&arriveBy=true&numItineraries=5&detailedLegs=false&preTransitModes=$way&maxPreTransitTime=${maxPre ?: 1800}" +
                "&postTransitModes=WALK" + (maxPost?.let { "&maxPostTransitTime=$it" } ?: "") + "&directModes=$way"
        fun ask(url: String, reserve: Int = 0) = async { orNull { parsePlan(get(url, reserve), zone).trips } }

        val first = parsePlan(get(query()), zone)
        // Transitous only weighs leaving late and few transfers, so it drops "the same train from a closer station,
        // leaving 1 min earlier". When the best trip has a long ride or walk, ask again with less of it (all at once).
        val best = Planner.bestTrip(first.trips, arriveBy, rules)?.let(first.trips::get)
        val closer = best?.let(::followUps).orEmpty().map { (pre, post) -> ask(query(pre, post)) }.awaitAll().flatMap { it.orEmpty() }
        early(combine(first.trips + closer, arriveBy))
        // From here on only for ‹ ›: these wait when the server's budget runs low, so your next list stays quick.
        // One page more: trips that arrive a bit later.
        val later = first.next?.let { cursor -> ask("${query()}&pageCursor=${enc(cursor)}", RESERVE).await() }.orEmpty()
        // The same for the other choices of ‹ ›, each up to its own arrival, so they don't cycle far either.
        val found = first.trips + later
        val others = otherFollowUps(found, best, arriveBy, rules).map { (pre, post, until) -> ask(query(pre, post, until), RESERVE) }.awaitAll()
        combine(found + closer + others.flatMap { it.orEmpty() }, arriveBy)
    }

    /** One question per train; "refresh-itinerary" would be one for all, but is experimental and knows no cycling. */
    override suspend fun refresh(trip: Trip): Trip? = withContext(Dispatchers.Default) {
        val new = trip.rides.map { r ->
            async { if (r.tripId.isEmpty()) null else orNull { budget.take(); parseRide(http.get("$base/v6/trip?tripId=${enc(r.tripId)}", NAME), r, zone) } }
        }.awaitAll()
        if (new.all { it == null }) null else trip.withRides(trip.rides.mapIndexed { i, r -> new[i] ?: r })
    }

    override suspend fun warm() = http.warm(base.removeSuffix("api")) // not the api itself: that would count as a question

    /** Places (schools, shops), stops and addresses by name: OpenStreetMap data. */
    suspend fun geocode(query: String): List<Hit> =
        parseHits(get("$base/v1/geocode?text=${enc(query)}&language=${tr.locale.language}&numResults=10"))

    private companion object {
        const val NAME = "Transitous"
        const val RESERVE = 4
        fun point(s: Spot) = "${coord(s.lat)},${coord(s.lon)}"

        /** An extra answer that is nice to have: a failure just leaves it out. */
        suspend fun <T> orNull(block: suspend () -> T): T? = try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }
}

/**
 * Limits for extra searches, in seconds, when [minutes] cycling/walking is 6 or more: at most ½ and ¾ of it (rounded up).
 * ½ finds a station close by (2 instead of 14 min), ¾ one that is only a bit closer (10 instead of 16).
 */
internal fun limits(minutes: Int): List<Int> = when {
    minutes < 6 -> emptyList()
    minutes < 8 -> listOf((minutes + 1) / 2 * 60)
    else -> listOf((minutes + 1) / 2 * 60, (3 * minutes + 3) / 4 * 60)
}

/**
 * Extra searches for [trip] as (max cycling at the start, max walking at the end) in seconds. Each one limits only
 * one end: limiting both at once often leaves no trip at all (no stop within 3 min walking of the destination).
 */
internal fun followUps(trip: Trip): List<Pair<Int?, Int?>> =
    limits(trip.access).map { it to null } + limits(trip.egress).map { null to it }

/**
 * Extra searches for the other ‹ › choices (not [best]): for each with 6+ min cycling or walking at one end,
 * one search with at most half of it, up to its own arrival. In-time ones first, nearest [arriveBy]; at most [max].
 */
internal fun otherFollowUps(
    trips: List<Trip>, best: Trip?, arriveBy: LocalDateTime, rules: Rules = Rules(), max: Int = 3,
): List<Triple<Int?, Int?, LocalDateTime>> =
    Planner.choices(trips, arriveBy, rules).map(trips::get).filter { it != best }
        .sortedWith(compareBy({ it.arrive.isAfter(arriveBy) }, { Duration.between(it.arrive, arriveBy).abs() }))
        .flatMap { t ->
            listOfNotNull(
                limits(t.access).firstOrNull()?.let { Triple(it, null, t.arrive) },
                limits(t.egress).firstOrNull()?.let { Triple(null, it, t.arrive) },
            )
        }
        .distinct().take(max)

// ---- Parsing: plain functions, tested against saved answers (TransitousTest). ----

internal class Page(val trips: List<Trip>, val next: String?)

@Serializable
private class PlanDto(
    val itineraries: List<ItineraryDto> = emptyList(),
    val direct: List<ItineraryDto> = emptyList(),
    val nextPageCursor: String? = null,
)

@Serializable private class ItineraryDto(val legs: List<LegDto> = emptyList())
@Serializable
private class StopDto(
    val name: String = "",
    val track: String? = null,
    val scheduledTrack: String? = null,
    val arrival: String? = null,
    val departure: String? = null,
    val scheduledArrival: String? = null,
    val scheduledDeparture: String? = null,
    val cancelled: Boolean = false,
)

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
    val tripId: String? = null,
    val intermediateStops: List<StopDto> = emptyList(),
)

@Serializable private class AreaDto(val name: String = "", val default: Boolean = false)

@Serializable
private class MatchDto(
    val type: String = "",
    val id: String = "",
    val name: String,
    val lat: Double,
    val lon: Double,
    val country: String? = null,
    val modes: List<String> = emptyList(),
    val areas: List<AreaDto> = emptyList(),
)

/** Ways to reach a vehicle yourself; everything else is a ride. */
private val ownWay = setOf("WALK", "BIKE", "CAR", "CAR_PARKING", "RENTAL", "FLEX", "ODM")

/**
 * A plan response → trips in local time. Cancelled trips are dropped; cycling/walking before the first
 * vehicle is [Trip.access], after the last one [Trip.egress]. "direct" answers (only cycling/walking) have no rides.
 * Times are on the safe side: earliest departure, latest arrival of timetable/live (in whole minutes).
 */
internal fun parsePlan(body: String, zone: ZoneId): Page {
    val dto = json.decodeFromString<PlanDto>(body)
    fun time(s: String) = localTime(s, zone)
    fun LegDto.minutes() = minutes(time(startTime), time(endTime))

    fun trip(legs: List<LegDto>): Trip? {
        if (legs.isEmpty() || legs.any(LegDto::cancelled)) return null
        val first = legs.indexOfFirst { it.mode !in ownWay }
        if (first < 0) return Trip(time(legs.first().startTime), time(legs.last().endTime))
        val last = legs.indexOfLast { it.mode !in ownWay }
        val rides = (first..last).filter { legs[it].mode !in ownWay }.map { i ->
            val l = legs[i]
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
                tripId = l.tripId.orEmpty(),
                walk = if (i == first) 0 else legs.subList(first, i).takeLastWhile { it.mode in ownWay }.sumOf { it.minutes() },
            )
        }
        val ride = legs[first]
        val end = legs[last]
        val egress = legs.drop(last + 1).sumOf { it.minutes() }
        return Trip(
            depart = minOf(time(ride.startTime), time(ride.scheduledStartTime ?: ride.startTime)),
            arrive = maxOf(time(end.endTime), time(end.scheduledEndTime ?: end.endTime)).plusMinutes(egress.toLong()),
            transfers = rides.size - 1,
            rides = rides,
            access = legs.take(first).sumOf { it.minutes() },
            egress = egress,
        )
    }
    return Page((dto.itineraries + dto.direct).mapNotNull { trip(it.legs) }, dto.nextPageCursor)
}

/** Whole minutes, like the list shows them: live times can have seconds (a train 30 s late). */
private fun localTime(s: String, zone: ZoneId): LocalDateTime = Instant.parse(s).atZone(zone).toLocalDateTime().truncatedTo(ChronoUnit.MINUTES)
private fun minutes(a: LocalDateTime, b: LocalDateTime) = Duration.between(a, b).toMinutes().toInt()

/**
 * A trip response (one train with all its stops) → [ride] with its live times, tracks and whether it still stops for you.
 * Your stops are found by name and timetable: the stop's id changes with the track. Null when they are not in it.
 */
internal fun parseRide(body: String, ride: Ride, zone: ZoneId): Ride? {
    val legs = json.decodeFromString<ItineraryDto>(body).legs.filter { it.mode !in ownWay }
    val stops = legs.flatMap { l -> listOf(l.from) + l.intermediateStops + l.to }
    fun List<StopDto>.at(name: String, time: LocalDateTime, planned: (StopDto) -> String?) =
        filter { s -> planned(s)?.let { localTime(it, zone) } == time }.let { same -> same.find { it.name == name } ?: same.firstOrNull() }
    val from = stops.at(ride.from, ride.depart, StopDto::scheduledDeparture) ?: return null
    val to = stops.at(ride.to, ride.arrive, StopDto::scheduledArrival) ?: return null
    return ride.copy(
        delay = minutes(ride.depart, localTime(from.departure ?: return null, zone)),
        arriveDelay = minutes(ride.arrive, localTime(to.arrival ?: return null, zone)),
        track = from.track ?: from.scheduledTrack ?: ride.track,
        arriveTrack = to.track ?: to.scheduledTrack ?: ride.arriveTrack,
        live = legs.any { it.realTime },
        cancelled = from.cancelled || to.cancelled || legs.any { it.cancelled },
    )
}

/**
 * All answers in one list, in the order you would leave the door. Left out: doubles, trips that are there more than
 * 2 hours early (a limited search can go back to the night before) and detours (over twice the quickest + 30 min).
 */
internal fun combine(trips: List<Trip>, arriveBy: LocalDateTime): List<Trip> {
    val useful = trips.filter { it.arrive.isAfter(arriveBy.minusHours(2)) }
    val quickest = useful.minOfOrNull(Trip::doorMinutes) ?: return emptyList()
    return useful.filter { it.doorMinutes <= 2 * quickest + 30 }
        .distinctBy { Triple(it.start, it.arrive, it.rides.map(Ride::name)) }
        .sortedWith(compareBy({ it.start }, { it.arrive }))
}

private val nearby = setOf("NL", "BE", "DE")
private fun MatchDto.rail() = modes.any { "RAIL" in it || it == "LONG_DISTANCE" || it == "SUBURBAN" }

/** A geocode response → addresses, places and stops around NL, with their town. */
internal fun parseHits(body: String): List<Hit> =
    json.decodeFromString<List<MatchDto>>(body)
        .filter { it.country == null || it.country in nearby }
        .map { m ->
            val kind = when {
                m.type == "ADDRESS" -> HitKind.ADDRESS
                m.type != "STOP" -> HitKind.PLACE
                m.rail() -> HitKind.TRAIN
                else -> HitKind.STOP
            }
            Hit(m.id, m.name, m.areas.lastOrNull { it.default }?.name.orEmpty(), m.lat, m.lon, kind)
        }
