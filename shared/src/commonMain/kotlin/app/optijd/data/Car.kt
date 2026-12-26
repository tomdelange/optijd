package app.optijd.data

import app.optijd.engine.CarSource
import app.optijd.engine.Drive
import app.optijd.engine.Jams
import app.optijd.engine.Route
import app.optijd.engine.Work
import app.optijd.engine.WorkIndex
import app.optijd.engine.drive
import app.optijd.engine.worksOn
import app.optijd.lang.tr
import app.optijd.model.CarInfo
import app.optijd.model.Spot
import app.optijd.model.Trip
import app.optijd.time.minusMinutes
import app.optijd.time.nowMillis
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TimeZoneContext
import kotlinx.serialization.Serializable

/**
 * Driving all the way. Routes come from Valhalla (FOSSGIS server, OpenStreetMap roads); the usual jams are in the app
 * and the roadworks are a small file our own GitHub Action makes every day from NDW's planning.
 * Rules of the server: at most 1 request per second, a User-Agent, credit in the app.
 */
class Car(
    private val http: Fetch,
    private val roadworks: Roadworks,
    jams: () -> ByteArray,
    private val base: String = "https://valhalla1.openstreetmap.de",
    private val zone: TimeZone = TimeZoneContext.System.get("Europe/Amsterdam"),
    private val pause: Long = 1100,
) : CarSource {
    private val jams by lazy { Jams.read(gunzip(jams())) }
    private val answers = Answers(ttl = 3_600_000) // a route on an empty road stays the same; jams and roadworks are added here
    private var asked = 0L

    override suspend fun warm() = withContext(Dispatchers.Default) {
        launch { jams }
        launch { http.warm("$base/status") }
        roadworks.refresh()
    }

    override suspend fun trip(from: Spot, to: Spot, arriveBy: LocalDateTime): Trip? = withContext(Dispatchers.Default) {
        val loading = async { roadworks.index() } // while the server looks for a route
        launch { jams }
        val shut = mutableListOf<Spot>()
        var best: Drive? = null
        // Look at the routes; is the quickest one closed at that time, then ask again without that road (at most 4 times).
        for (round in 0..3) {
            val routes = try {
                parseRoutes(get(url(from, to, shut)))
            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {
                if (best == null) if (e is HttpError && e.code == 400) return@withContext null else throw e // 400 = no road between them
                break // no way around it (say your own street is dug up): keep what we have
            }
            val works = loading.await()
            val drives = routes.map { async { drive(it, arriveBy, jams, works?.let { w -> worksOn(it, w.near(it)) }.orEmpty(), zone) } }.awaitAll()
            val quickest = drives.minByOrNull(Drive::minutes) ?: break
            best = (drives + listOfNotNull(best)).minWith(compareBy({ it.closed.isNotEmpty() }, { it.minutes }))
            if (quickest.closed.isEmpty()) break
            shut += quickest.closed.map(Work::spot)
            if (shut.size > MAX_SHUT) break
        }
        val works = loading.await()
        best?.let {
            val note = when {
                it.closed.isNotEmpty() -> tr.roadClosed
                works == null -> tr.noWorks
                else -> null
            }
            Trip(
                depart = arriveBy.minusMinutes(it.minutes.toLong()), arrive = arriveBy,
                car = CarInfo(it.road, it.jam, it.works, it.jamRoad, from.lat, from.lon, note),
            )
        }
    }

    /** Asks the server, with [pause] ms between two questions; the same question within an hour is answered from memory. */
    private suspend fun get(url: String): String = answers.find(url) ?: run {
        delay(asked + pause - nowMillis())
        asked = nowMillis()
        http.get(url, NAME).also { answers.keep(url, it) }
    }

    private fun url(from: Spot, to: Spot, shut: List<Spot>): String {
        fun point(s: Spot) = """{"lat":${coord(s.lat)},"lon":${coord(s.lon)}}"""
        val not = if (shut.isEmpty()) "" else ""","exclude_locations":[${shut.joinToString(",", transform = ::point)}]"""
        return "$base/route?json=" + enc("""{"locations":[${point(from)},${point(to)}],"costing":"auto","alternates":2,"units":"kilometers"$not}""")
    }

    private companion object {
        val NAME get() = tr.routePlanner
        const val MAX_SHUT = 50 // the server's limit
    }
}

/**
 * The roadworks, kept on the phone and in memory. A list of at most 3 days old is used straight away; [refresh] gets a new
 * one in the background when it is older than 20 hours.
 */
class Roadworks(private val file: String, private val load: suspend () -> ByteArray, private val now: () -> Long = ::nowMillis) {
    private class Kept(val stamp: Long, val made: Long, val index: WorkIndex)

    private val scope = CoroutineScope(SupervisorJob() + slow)
    private val reading = Mutex()
    private val lock = Lock()
    private var loading: Deferred<Unit>? = null
    private var kept: Kept? = null
    private var missed = 0L

    /**
     * Null when there is no list of the last 3 days and getting one fails or takes over [PATIENCE] ms. After that it only
     * tries in the background for a while: you wait for it once, not for every list.
     */
    suspend fun index(): WorkIndex? {
        current()?.let { return it }
        val job = download()
        if (now() - missed < 5 * 60_000) return null
        return withTimeoutOrNull(PATIENCE) { job.await(); current() }.also { if (it == null) missed = now() }
    }

    suspend fun refresh() {
        if (now() - Files.changed(file) > 20 * HOUR) download().await()
        current()
    }

    /** One download at a time; whoever needs it waits for the same one. */
    private fun download(): Deferred<Unit> = lock.own { loading?.takeIf { it.isActive } ?: begin().also { loading = it } }

    private fun begin(): Deferred<Unit> = scope.async {
        try {
            val new = load()
            if (read(new) != null) Files.write(file, new)
        } catch (_: IOException) {
            // no internet: keep the old one
        }
    }

    private suspend fun current(): WorkIndex? = withContext(slow) {
        reading.withLock {
            val stamp = Files.changed(file)
            if (kept?.stamp != stamp) kept = runCatching { read(Files.read(file)) }.getOrNull()?.let { (made, lines) -> Kept(stamp, made, WorkIndex(lines)) }
            kept?.takeIf { now() - it.made <= 72 * HOUR }?.index
        }
    }

    private fun read(packed: ByteArray): Pair<Long, List<String>>? = runCatching {
        val lines = lines(gunzip(packed))
        val made = Regex("optijd-works 1 (\\d+)").matchEntire(lines.first())!!.groupValues[1].toLong() * 60_000
        if (now() - made > 72 * HOUR) null else made to lines.drop(1)
    }.getOrNull()

    /** Line by line, so that the 4.6 MB of text is not in the memory twice. */
    private fun lines(text: ByteArray): List<String> = buildList {
        var from = 0
        for (i in text.indices) if (text[i] == '\n'.code.toByte()) {
            add(text.decodeToString(from, i))
            from = i + 1
        }
        if (from < text.size) add(text.decodeToString(from, text.size))
    }

    companion object {
        private const val HOUR = 3_600_000L
        private const val PATIENCE = 4_000L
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
