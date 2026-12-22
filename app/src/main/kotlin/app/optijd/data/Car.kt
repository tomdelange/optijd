package app.optijd.data

import app.optijd.engine.CarSource
import app.optijd.engine.Drive
import app.optijd.engine.Jams
import app.optijd.engine.Route
import app.optijd.engine.Work
import app.optijd.engine.drive
import app.optijd.engine.worksOn
import app.optijd.model.CarInfo
import app.optijd.model.Spot
import app.optijd.model.Trip
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.zip.GZIPInputStream

/**
 * Driving all the way. Routes come from Valhalla (FOSSGIS server, OpenStreetMap roads); the usual jams are in the app
 * and the roadworks are a small file our own GitHub Action makes every day from NDW's planning.
 * Rules of the server: at most 1 request per second, a User-Agent, credit in the app.
 */
class Car(
    private val http: Fetch,
    private val roadworks: Roadworks,
    jams: () -> InputStream,
    private val base: String = "https://valhalla1.openstreetmap.de",
    private val zone: ZoneId = ZoneId.of("Europe/Amsterdam"),
    private val pause: Long = 1100,
) : CarSource {
    private val jams by lazy { Jams.read(jams()) }

    override suspend fun trip(from: Spot, to: Spot, arriveBy: LocalDateTime): Trip? = withContext(Dispatchers.Default) {
        val works = roadworks.lines()
        val shut = mutableListOf<Spot>()
        var best: Drive? = null
        // Look at the routes; is the quickest one closed at that time, then ask again without that road (at most 4 times).
        for (round in 0..3) {
            if (round > 0) delay(pause)
            val routes = try {
                parseRoutes(http.get(url(from, to, shut), NAME))
            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {
                if (best == null) if (e is HttpError && e.code == 400) return@withContext null else throw e // 400 = no road between them
                break // no way around it (say your own street is dug up): keep what we have
            }
            val drives = routes.map { drive(it, arriveBy, jams, works?.let { w -> worksOn(it, w.asSequence()) }.orEmpty(), zone) }
            val quickest = drives.minByOrNull(Drive::minutes) ?: break
            best = (drives + listOfNotNull(best)).minWith(compareBy({ it.closed.isNotEmpty() }, { it.minutes }))
            if (quickest.closed.isEmpty()) break
            shut += quickest.closed.map(Work::spot)
            if (shut.size > MAX_SHUT) break
        }
        best?.let {
            val note = when {
                it.closed.isNotEmpty() -> "Let op: er is een weg dicht op deze route"
                works == null -> "Zonder werkzaamheden: die lijst laden lukte niet"
                else -> null
            }
            Trip(
                depart = arriveBy.minusMinutes(it.minutes.toLong()), arrive = arriveBy,
                car = CarInfo(it.road, it.jam, it.works, it.jamRoad, from.lat, from.lon, note),
            )
        }
    }

    private fun url(from: Spot, to: Spot, shut: List<Spot>): String {
        fun point(s: Spot) = """{"lat":${coord(s.lat)},"lon":${coord(s.lon)}}"""
        val not = if (shut.isEmpty()) "" else ""","exclude_locations":[${shut.joinToString(",", transform = ::point)}]"""
        return "$base/route?json=" + enc("""{"locations":[${point(from)},${point(to)}],"costing":"auto","alternates":2,"units":"kilometers"$not}""")
    }

    private companion object {
        const val NAME = "De routeplanner"
        const val MAX_SHUT = 50 // the server's limit
    }
}

/** Today's roadworks, kept on the phone: loaded at most once per 20 hours, an older list is better than none. */
class Roadworks(private val file: File, private val load: suspend (File) -> Unit, private val now: () -> Long = System::currentTimeMillis) {

    /** The lines of works.txt, or null when there is no list of the last 3 days. */
    suspend fun lines(): List<String>? = withContext(Dispatchers.IO) {
        if (now() - file.lastModified() > 20 * HOUR) try {
            val tmp = File(file.path + ".tmp")
            load(tmp)
            if (read(tmp) != null) tmp.renameTo(file) else tmp.delete()
        } catch (e: CancellationException) {
            throw e
        } catch (_: IOException) {
            // no internet: use the old one
        }
        read(file)
    }

    private fun read(f: File): List<String>? = runCatching {
        GZIPInputStream(f.inputStream()).bufferedReader().useLines { all ->
            val lines = all.iterator()
            val made = Regex("optijd-works 1 (\\d+)").matchEntire(lines.next())!!.groupValues[1].toLong() * 60_000
            if (now() - made > 72 * HOUR) null else lines.asSequence().toList()
        }
    }.getOrNull()

    companion object {
        private const val HOUR = 3_600_000L
        const val URL = "https://raw.githubusercontent.com/tomdelange/optijd/data/works.txt.gz"
    }
}

// ---- Parsing: plain functions, tested against a saved answer (CarTest). ----

@Serializable private class RoutesDto(val trip: TripDto, val alternates: List<AlternateDto> = emptyList())
@Serializable private class AlternateDto(val trip: TripDto)
@Serializable private class TripDto(val legs: List<LegsDto>)
@Serializable private class LegsDto(val shape: String, val maneuvers: List<ManeuverDto>)
@Serializable private class ManeuverDto(val time: Double, val begin_shape_index: Int, val end_shape_index: Int)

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
        Route(points, seconds)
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
