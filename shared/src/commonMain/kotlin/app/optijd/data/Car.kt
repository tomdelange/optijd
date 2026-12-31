package app.optijd.data

import app.optijd.engine.CarSource
import app.optijd.engine.Drive
import app.optijd.engine.Jams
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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TimeZoneContext

/**
 * Driving all the way. Routes come from [Valhalla]; the usual jams are in the app
 * and the roadworks are a small file our own GitHub Action makes every day from NDW's planning.
 */
class Car(
    private val valhalla: Valhalla,
    private val roadworks: Roadworks,
    jams: () -> ByteArray,
    private val zone: TimeZone = TimeZoneContext.System.get("Europe/Amsterdam"),
) : CarSource {
    private val jams by lazy { Jams.read(gunzip(jams())) }

    override suspend fun warm() = withContext(Dispatchers.Default) {
        launch { jams }
        launch { valhalla.warm() }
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
                valhalla.routes(from, to, "auto", shut = shut)
            } catch (e: IOException) {
                if (best == null) if (e.noWay) return@withContext null else throw e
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

    private companion object {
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
