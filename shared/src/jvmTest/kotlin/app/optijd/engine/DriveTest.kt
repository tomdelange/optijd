package app.optijd.engine

import app.optijd.time.at
import app.optijd.withHour
import app.optijd.model.Spot
import app.optijd.time.minusHours
import app.optijd.time.minusMinutes
import app.optijd.time.plusDays
import app.optijd.time.plusHours
import app.optijd.data.gunzip
import java.io.File
import kotlin.math.roundToInt
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DriveTest {
    private val zone = TimeZone.of("Europe/Amsterdam")
    private val tuesday = LocalDateTime(2027, 1, 12, 9, 0)
    private fun minute(at: LocalDateTime) = at.at(zone).epochSeconds / 60

    /** 40 km straight to the north in 21 pieces: motorway at 100 km/h = 24 min. */
    private val north = Route(List(21) { Spot(52.0 + it * 2 / 111.32, 5.0) }, DoubleArray(21) { it * 72.0 })
    private fun block(km: Double, lat: Double = 52.09, heading: Double = 0.0) =
        Jams.Block(lat, 5.0, heading, false, "A1", ByteArray(7 * 48).also { it[1 * 48 + 17] = (km * 100).roundToInt().toByte() }) // dinsdag 08:30

    private fun line(kind: Char, value: Int, from: Double, to: Double, lon: Double = 5.0, start: LocalDateTime = tuesday.minusHours(5), end: LocalDateTime = tuesday.plusHours(5), id: String = "w") =
        "$kind|$id|$value|${minute(start)},${minute(end)}|${(from * 1e5).roundToInt()},${(lon * 1e5).roundToInt()},${(to * 1e5).roundToInt()},${(lon * 1e5).roundToInt()}"

    private fun drive(jams: List<Jams.Block> = emptyList(), vararg works: String, arrive: LocalDateTime = tuesday) =
        drive(north, arrive, Jams(jams), worksOn(north, works.asSequence()), zone)

    @Test fun `rustige weg en gewone spits`() {
        val night = drive(arrive = tuesday.withHour(23))
        assertEquals(24, night.minutes)
        assertEquals(0, night.jam)
        assertEquals(26, drive().minutes) // spits zonder file: 5% trager, naar boven afgerond
    }

    @Test fun `file telt alleen op die dag, dat halfuur en in jouw richting`() {
        val jam = drive(listOf(block(2.0), block(2.0, 52.11)))
        assertEquals(30, jam.minutes) // 24 + 1,2 spits + 4 km file x 1,08
        assertEquals("A1", jam.jamRoad)
        assertEquals(26, drive(listOf(block(2.0, heading = 180.0))).minutes) // andere kant op
        assertEquals(26, drive(listOf(block(2.0)), arrive = tuesday.plusDays(1)).minutes) // woensdag
        assertEquals(24, drive(listOf(block(2.0)), arrive = tuesday.withHour(12)).minutes)
    }

    @Test fun `werkzaamheden - snelheid, rijstroken en een keer per project`() {
        assertEquals(8 + 26, drive(works = arrayOf(line('S', 30, 52.05, 52.05 + 5.7 / 111.32))).minutes) // 5,7 km met 30: 8 min erbij
        assertEquals(2, drive(works = arrayOf(line('L', 2, 52.05, 52.06), line('L', 2, 52.07, 52.08))).works) // zelfde project
        assertEquals(4, drive(works = arrayOf(line('L', 2, 52.05, 52.06), line('L', 2, 52.07, 52.08, id = "x"))).works)
        assertEquals(0, drive(works = arrayOf(line('L', 2, 52.05, 52.06, start = tuesday.plusHours(1)))).works) // begint later
        assertEquals(0, drive(works = arrayOf(line('L', 2, 52.06, 52.05))).works) // andere rijbaan
        assertEquals(0, drive(works = arrayOf(line('L', 2, 52.05, 52.06, lon = 5.0005))).works) // parallelweg, 34 m verderop
    }

    @Test fun `afgesloten weg wordt gemeld als hij dicht is wanneer jij er rijdt`() {
        assertEquals(1, drive(works = arrayOf(line('C', 2, 52.05, 52.06))).closed.size)
        assertEquals(0, drive(works = arrayOf(line('C', 2, 52.05, 52.06, end = tuesday.minusMinutes(40)))).closed.size)
    }

    @Test fun `files in de app - Alkmaar naar Amsterdam is dinsdagochtend drukker dan zondag`() {
        val jams = Jams.read(gunzip(File("assets/jams.bin").readBytes()))
        val body = javaClass.getResource("/valhalla/alkmaar_amsterdam.json")!!.readText()
        app.optijd.data.parseRoutes(body).forEach { r ->
            val busy = drive(r, tuesday, jams, emptyList(), zone)
            val quiet = drive(r, tuesday.plusDays(5).withHour(8), jams, emptyList(), zone)
            assertTrue(busy.jam in 4..30 && busy.jamRoad != null)
            assertTrue(quiet.jam <= 1)
        }
    }

    @Test fun `index geeft dezelfde werkzaamheden als alles nalopen`() {
        val lines = listOf("kapot", line('L', 2, 52.05, 52.06), line('L', 2, 53.4, 53.5), line('C', 2, 52.31, 52.33, id = "z"), line('S', 30, 52.2, 52.21, lon = 6.5))
        val near = WorkIndex(lines).near(north).toList()
        assertEquals(listOf(lines[1], lines[3]), near)
        assertEquals(worksOn(north, lines.asSequence()).map { it.situation }, worksOn(north, near.asSequence()).map { it.situation })
    }

    @Test fun `regels die niet kloppen worden overgeslagen`() {
        assertTrue(worksOn(north, sequenceOf("optijd-works 1 123", "", "C|x|1|1,2|5200000")).isEmpty())
        assertNull(north.near(52.05, 5.01, 0.0, 100.0, 40.0))
    }
}
