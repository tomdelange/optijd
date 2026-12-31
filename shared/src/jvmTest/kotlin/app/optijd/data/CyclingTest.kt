package app.optijd.data

import app.optijd.model.Bike
import app.optijd.model.Spot
import app.optijd.model.Trip
import app.optijd.phone.mapsUrl
import app.optijd.time.plusDays
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CyclingTest {
    private fun file(name: String) = javaClass.getResource(name)!!.readText()
    private val zeist = file("/valhalla/utrecht_zeist_fiets.json")
    private val pont = file("/valhalla/amsterdam_pont_fiets.json")
    private val forecast = file("/openmeteo/utrecht.json") // van 31 december 2026
    private val dom = Spot(52.0907, 5.1214)
    private val slot = Spot(52.085, 5.248)
    private val nine = LocalDateTime(2027, 1, 1, 9, 0)
    private val plain = Bike(false, 18)
    private val asked = mutableListOf<String>()

    private fun trip(at: LocalDateTime = nine, bike: Bike = plain, wind: () -> String = { forecast }, route: () -> String = { zeist }): Trip? {
        val http = Fetch { url, _ -> asked += url; if ("open-meteo" in url) wind() else route() }
        return runBlocking { Cycling(Valhalla(http, pause = 0), OpenMeteo(http)).trip(dom, slot, at, bike) }
    }

    @Test fun `snelste route, op tijd aan de deur`() {
        val trip = trip()!!
        val b = trip.bike!!
        assertEquals(nine, trip.arrive)
        assertEquals(b.road + b.wind, trip.minutes)
        assertEquals(b.road + b.wind, trip.doorMinutes)
        assertTrue("$b", b.road in 35..42 && b.metres in 9_900..12_200)
        assertTrue(b.forecast)
        assertNull(b.note)
        assertEquals(dom, trip.route)
        assertFalse(b.electric)
    }

    @Test fun `vraagt met jouw snelheid, en de wind alleen voor de streek`() {
        trip(bike = Bike(true, 25))
        val route = asked.single { "valhalla" in it }
        assertTrue(route, enc(""""costing":"bicycle","costing_options":{"bicycle":{"bicycle_type":"City","cycling_speed":25}}""") in route)
        val wind = asked.single { "open-meteo" in it }
        assertTrue(wind, "latitude=52.1&longitude=5.2&" in wind)
    }

    @Test fun `zonder verwachting toch een planning, en je ziet dat de wind ontbreekt`() {
        for (t in listOf(trip(wind = { throw IOException("weg", null) }), trip(wind = { "{}" }), trip(at = nine.plusDays(30)))) t!!.bike!!.run {
            assertEquals(0, wind)
            assertFalse(forecast)
            assertEquals("Zonder wind: daarvan is nu geen verwachting", note)
        }
    }

    @Test fun `pont op de route`() {
        assertTrue(parseRoutes(pont).any { it.ferry.isNotEmpty() })
        assertTrue(parseRoutes(zeist).none { it.ferry.isNotEmpty() })
        assertEquals("Let op: met een pont. Wachten is niet meegerekend.", trip(route = { pont })!!.bike!!.note)
    }

    @Test fun `bochten tellen`() {
        // Vertrek, aankomst en rechtdoor zijn geen bocht.
        assertTrue(parseRoutes(zeist).map { it.turns }.toString(), parseRoutes(zeist).all { it.turns in 10..40 })
    }

    @Test fun `geen weg ertussen is geen reis, een storing wel een melding`() {
        assertNull(trip(route = { throw HttpError(400, "") }))
        assertTrue(runCatching { trip(route = { throw HttpError(502, "") }) }.exceptionOrNull() is IOException)
    }

    @Test fun `verwachting lezen`() {
        val wind = parseWind(forecast)
        val day = 1_798_761_600L // 1 januari 2027, 00:00 UTC
        assertNotNull(wind.at(day))
        assertTrue(wind.at(day)!!.run { speed in 0.0..30.0 && from in 0.0..360.0 })
        assertTrue(wind.at(day + 1799) === wind.at(day) && wind.at(day + 1801) === wind.at(day + 3600))
        assertNull(wind.at(day + 40 * 86_400))
    }

    @Test fun `Google Maps met de fiets of de auto`() {
        assertTrue(mapsUrl(dom, slot, bike = true).endsWith("&travelmode=bicycling"))
        assertTrue(mapsUrl(dom, slot, bike = false).endsWith("&travelmode=driving"))
    }
}
