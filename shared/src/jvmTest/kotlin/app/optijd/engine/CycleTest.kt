package app.optijd.engine

import app.optijd.model.Spot
import app.optijd.time.at
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CycleTest {
    private val zone = TimeZone.of("Europe/Amsterdam")
    private val nine = LocalDateTime(2027, 1, 12, 9, 0)

    /** 9 km recht naar het noorden in 30 stukken: 30 minuten met 18 km/u. */
    private val north = Route(List(31) { Spot(52.0 + it * 0.3 / 111.32, 5.0) }, DoubleArray(31) { it * 60.0 })

    /** De hele dag dezelfde wind, in km/u. */
    private fun wind(kmh: Double, from: Double) = nine.at(zone).epochSeconds.let { nine -> Wind((-9L..9L).associate { nine + it * 3600 to Blow(kmh / 3.6, from) }) }
    private fun ride(wind: Wind?, speed: Int = 18, route: Route = north) = cycle(route, nine, speed, wind, zone)

    @Test fun `zonder wind de tijd van de route`() {
        val r = ride(wind(0.0, 0.0))
        assertEquals(30 to 0, r.road to r.wind)
        assertEquals(9000.0, r.metres.toDouble(), 20.0)
        assertTrue(r.known)
        assertFalse(r.ferry)
    }

    @Test fun `elke bocht kost een paar tellen`() {
        val town = Route(north.points, north.seconds, turns = 20)
        assertEquals(32 to 0, ride(wind(0.0, 0.0), route = town).run { road to this.wind }) // 20 × 6 tellen
        assertEquals(ride(wind(30.0, 0.0)).wind, ride(wind(30.0, 0.0), route = town).wind) // de wind telt alleen als je rijdt
    }

    @Test fun `tegenwind kost tijd, harde wind meer`() {
        assertEquals(listOf(35, 40, 44), listOf(15.0, 30.0, 40.0).map { ride(wind(it, 0.0)).minutes })
        assertTrue((0..80 step 5).map { ride(wind(it.toDouble(), 0.0)).minutes }.zipWithNext().all { (a, b) -> b >= a })
    }

    @Test fun `wind mee telt niet als winst, wind opzij een beetje`() {
        assertEquals(0, ride(wind(30.0, 180.0)).wind)
        assertTrue(ride(wind(30.0, 90.0)).wind in 1..10)
        assertEquals(ride(wind(30.0, 90.0)).wind, ride(wind(30.0, 270.0)).wind)
    }

    @Test fun `een e-bike heeft minder last van de wind`() {
        val quick = Route(north.points, DoubleArray(31) { it * 45.0 }) // dezelfde weg met 24 km/u
        val gone = ride(wind(30.0, 0.0), 24, quick)
        assertEquals(23, gone.road)
        assertTrue("${gone.wind}", gone.wind in 1..<ride(wind(30.0, 0.0)).wind)
    }

    @Test fun `zoals gemeten - je verliest een kwart van de wind die je raakt, en liever iets meer`() {
        for (speed in listOf(16, 18, 20, 24)) for (hits in 1..5) {
            val still = speed / 3.6
            val lost = still - still / longer(speed, Blow(hits / 0.5, 0.0), 0.0) // op 10 meter hoogte waait het twee keer zo hard
            assertTrue("$speed km/u, $hits m/s: $lost", lost / hits in 0.24..0.36)
        }
    }

    @Test fun `in een orkaan kun je nog lopen`() = assertEquals(18 / 3.6 / 1.4, longer(18, Blow(60.0, 0.0), 0.0), .01)

    @Test fun `heen tegen de wind in, terug niet`() {
        val back = Route(north.points.reversed(), north.seconds)
        val there = Route(north.points + back.points.drop(1), DoubleArray(61) { it * 60.0 })
        assertEquals(ride(wind(30.0, 0.0)).wind.toDouble(), ride(wind(30.0, 0.0), route = there).wind.toDouble(), 1.0)
    }

    @Test fun `de wind van het uur waarin je fietst`() {
        val at = nine.at(zone).epochSeconds
        val later = Wind(mapOf(at to Blow(0.0, 0.0), at - 3600 to Blow(0.0, 0.0), at + 3600 to Blow(20.0, 0.0)))
        assertEquals(0, ride(later).wind)
        assertEquals(30, ride(later).minutes)
    }

    @Test fun `geen verwachting - dan zonder wind, en dat weet je`() {
        for (none in listOf(null, Wind(emptyMap()))) ride(none).run {
            assertEquals(30 to 0, road to wind)
            assertFalse(known)
        }
    }

    @Test fun `op de pont waait het niet harder`() {
        val ferry = Route(north.points, north.seconds, listOf(0 until 30))
        assertEquals(30, ride(wind(40.0, 0.0), route = ferry).minutes)
        assertTrue(ride(null, route = ferry).run { this.ferry && known })
    }
}
