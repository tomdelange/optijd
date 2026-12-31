package app.optijd.data

import app.optijd.withHour
import app.optijd.model.Spot
import app.optijd.time.nowMillis
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.GZIPOutputStream
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.datetime.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class CarTest {
    @get:Rule val tmp = TemporaryFolder()
    private val body = javaClass.getResource("/valhalla/alkmaar_amsterdam.json")!!.readText()
    private val alkmaar = Spot(52.6379, 4.7397)
    private val amsterdam = Spot(52.3791, 4.9003)
    private val nine = LocalDateTime(2027, 1, 12, 9, 0)
    private val now = 1_800_000_000_000L

    private fun gz(vararg lines: String, made: Long = now) = ByteArrayOutputStream().also { out ->
        GZIPOutputStream(out).bufferedWriter().use { it.write((listOf("optijd-works 1 ${made / 60_000}") + lines).joinToString("\n")) }
    }.toByteArray()

    private fun car(works: List<String>?, answer: (String) -> String): Car {
        val store = Roadworks(tmp.newFolder().resolve("w.gz").path, { if (works == null) throw IOException() else gz(*works.toTypedArray()) }, { now })
        return Car(Valhalla({ url, _ -> answer(url) }, pause = 0), store, { File("assets/jams.bin").readBytes() })
    }

    @Test fun `antwoord van de routeplanner lezen`() {
        val routes = parseRoutes(body)
        assertTrue(routes.size > 1)
        routes.forEach { r ->
            assertEquals(alkmaar.lat, r.points.first().lat, .01)
            assertEquals(amsterdam.lat, r.points.last().lat, .01)
            assertTrue(r.seconds.last() / 60 in 40.0..55.0)
            assertTrue(r.seconds.toList().zipWithNext().all { (a, b) -> b >= a })
            assertTrue((0 until r.size).sumOf(r::length) / 1000 in 40.0..60.0)
        }
    }

    @Test fun `snelste route, op tijd aan de deur`() = runBlocking {
        val trip = car(emptyList()) { body }.trip(alkmaar, amsterdam, nine)!!
        assertEquals(nine, trip.arrive)
        val c = trip.car!!
        assertEquals(c.road + c.jam + c.works, trip.minutes)
        assertNull(c.note)
        assertEquals("Zonder werkzaamheden: die lijst laden lukte niet", car(null) { body }.trip(alkmaar, amsterdam, nine)!!.car!!.note)
    }

    @Test fun `weg dicht - vraagt een route eromheen, en waarschuwt als die er niet is`() = runBlocking {
        val shut = parseRoutes(body).mapIndexed { i, r ->
            val m = r.size / 2
            val p = (m..m + 12).joinToString(",") { "${(r.points[it].lat * 1e5).toInt()},${(r.points[it].lon * 1e5).toInt()}" }
            "C|dicht$i|10|0,99999999|$p"
        }
        val asked = mutableListOf<String>()
        val stuck = car(shut) { asked += it; if ("exclude_locations" in it) throw IOException("geen route") else body }.trip(alkmaar, amsterdam, nine)!!
        assertEquals(2, asked.size)
        assertEquals("Let op: er is een weg dicht op deze route", stuck.car!!.note)
    }

    @Test fun `geen weg ertussen is geen reis, een storing wel een melding`() = runBlocking {
        assertNull(car(emptyList()) { throw HttpError(400, "") }.trip(alkmaar, amsterdam, nine))
        assertTrue(runCatching { car(emptyList()) { throw HttpError(502, "") }.trip(alkmaar, amsterdam, nine) }.exceptionOrNull() is IOException)
    }

    @Test fun `trage lijst met werkzaamheden - een keer wachten, daarna op de achtergrond`() = runBlocking {
        val file = tmp.root.resolve("traag.gz")
        val go = CompletableDeferred<Unit>()
        val time = nowMillis()
        val r = Roadworks(file.path, { go.await(); gz("a", made = time) }, { time })
        assertNull(r.index())
        assertNull(withTimeout(1000) { r.index() }) // niet nog eens 4 seconden
        go.complete(Unit)
        r.refresh()
        assertNotNull(r.index())
    }

    @Test fun `zelfde rit op een andere tijd vraagt de server niets`() = runBlocking {
        var asked = 0
        val car = car(emptyList()) { asked++; body }
        val busy = car.trip(alkmaar, amsterdam, nine)!!.minutes
        val quiet = car.trip(alkmaar, amsterdam, nine.withHour(23))!!.minutes
        assertEquals(1, asked)
        assertTrue(quiet < busy) // de files worden wel opnieuw berekend
    }

    @Test fun `werkzaamheden - een keer laden, oude lijst meteen gebruiken, niet ouder dan 3 dagen`() = runBlocking {
        val file = tmp.root.resolve("w.gz")
        var time = nowMillis()
        var online = true
        var loads = 0
        val r = Roadworks(file.path, { loads++; if (online) gz("a", "b", made = time) else throw IOException() }, { time })
        assertNotNull(r.index())
        r.refresh()
        assertTrue(r.index() === r.index()) // uit het geheugen
        assertEquals(1, loads)
        online = false
        time += 30 * 3_600_000L
        assertNotNull(r.index())
        assertEquals(1, loads) // een lijst van gisteren is goed genoeg: niet op wachten
        r.refresh()
        assertEquals(2, loads)
        time += 50 * 3_600_000L
        assertNull(r.index())
    }
}
