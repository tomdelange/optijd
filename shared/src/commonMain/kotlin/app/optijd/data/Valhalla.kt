package app.optijd.data

import app.optijd.engine.Route
import app.optijd.lang.tr
import app.optijd.model.Spot
import app.optijd.time.nowMillis
import kotlinx.coroutines.delay
import kotlinx.serialization.Serializable

/**
 * The route planner for car and bike (FOSSGIS server, OpenStreetMap roads).
 * Rules of the server: at most 1 request per second, a User-Agent, credit in the app.
 */
class Valhalla(private val http: Fetch, private val base: String = "https://valhalla1.openstreetmap.de", private val pause: Long = 1100) {
    private val answers = Answers(ttl = 3_600_000) // a route on an empty road stays the same; jams, roadworks and wind are added by us
    private var asked = 0L

    suspend fun warm() = http.warm("$base/status")

    /** The best route and at most two others. [costing] = "auto" or "bicycle", with its [options]; not through [shut]. */
    suspend fun routes(from: Spot, to: Spot, costing: String, options: String = "", shut: List<Spot> = emptyList()): List<Route> {
        fun point(s: Spot) = """{"lat":${coord(s.lat)},"lon":${coord(s.lon)}}"""
        val how = if (options.isEmpty()) "" else ""","costing_options":{"$costing":{$options}}"""
        val not = if (shut.isEmpty()) "" else ""","exclude_locations":[${shut.joinToString(",", transform = ::point)}]"""
        return parseRoutes(get("$base/route?json=" + enc("""{"locations":[${point(from)},${point(to)}],"costing":"$costing"$how,"alternates":2,"units":"kilometers"$not}""")))
    }

    /** Asks the server, with [pause] ms between two questions; the same question within an hour is answered from memory. */
    private suspend fun get(url: String): String = answers.find(url) ?: run {
        delay(asked + pause - nowMillis())
        asked = nowMillis()
        http.get(url, tr.routePlanner).also { answers.keep(url, it) }
    }
}

/** No way between the two points; every other failure is only bad luck. */
internal val IOException.noWay get() = this is HttpError && code == 400

// ---- Parsing: plain functions, tested against saved answers (CarTest, CyclingTest). ----

@Serializable private class RoutesDto(val trip: TripDto, val alternates: List<AlternateDto> = emptyList())
@Serializable private class AlternateDto(val trip: TripDto)
@Serializable private class TripDto(val legs: List<LegsDto>)
@Serializable private class LegsDto(val shape: String, val maneuvers: List<ManeuverDto>)
@Serializable private class ManeuverDto(val time: Double, val begin_shape_index: Int, val end_shape_index: Int, val type: Int = 0)

/** [ManeuverDto.type]: this piece is on a ferry. */
private const val FERRY = 28

/** [ManeuverDto.type]: a turn, from slight right to slight left, or onto a roundabout. */
private val TURNS = (9..16) + 26

/** A Valhalla answer → the best route and its alternatives. The time of each maneuver is spread over its length. */
internal fun parseRoutes(body: String): List<Route> {
    val dto = json.decodeFromString<RoutesDto>(body)
    return (listOf(dto.trip) + dto.alternates.map(AlternateDto::trip)).mapNotNull { trip ->
        val leg = trip.legs.single()
        val points = polyline(leg.shape)
        if (points.size < 2) return@mapNotNull null
        val flat = Route(points, DoubleArray(points.size)) // only for the lengths
        val seconds = DoubleArray(points.size)
        for (m in leg.maneuvers) {
            val pieces = m.begin_shape_index until m.end_shape_index
            val length = pieces.sumOf(flat::length)
            for (i in pieces) seconds[i + 1] = seconds[i] + if (length > 0) m.time * flat.length(i) / length else m.time / pieces.count()
        }
        Route(points, seconds, leg.maneuvers.filter { it.type == FERRY }.map { it.begin_shape_index until it.end_shape_index }, leg.maneuvers.count { it.type in TURNS })
    }
}

/** Google's polyline format with 6 decimals, as Valhalla uses it. */
internal fun polyline(s: String): List<Spot> {
    val out = mutableListOf<Spot>()
    var i = 0
    var lat = 0
    var lon = 0
    fun next(): Int {
        var v = 0
        var shift = 0
        do {
            val c = s[i++].code - 63
            v = v or ((c and 31) shl shift)
            shift += 5
        } while (c >= 32)
        return if (v and 1 == 1) (v shr 1).inv() else v shr 1
    }
    while (i < s.length) {
        lat += next()
        lon += next()
        out += Spot(lat / 1e6, lon / 1e6)
    }
    return out
}
