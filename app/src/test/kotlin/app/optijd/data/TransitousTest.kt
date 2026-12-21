package app.optijd.data

import app.optijd.engine.compute
import app.optijd.model.Destination
import app.optijd.model.HitKind
import app.optijd.model.Kind
import app.optijd.model.Place
import app.optijd.model.PlanInput
import app.optijd.model.Step
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/** Real Transitous answers (Amersfoort C → Amsterdam Zuid, 22 dec), saved in test/resources/transitous. */
class TransitousTest {
    private val zone = ZoneId.of("Europe/Amsterdam")
    private fun read(name: String) = javaClass.getResource("/transitous/$name")!!.readText()
    private fun at(hhmm: String) = LocalDateTime.of(2026, 12, 22, 0, 0).with(LocalTime.parse(hhmm))
    private val trips by lazy { parsePlan(read("plan.json"), zone).trips }

    @Test fun `reizen in nederlandse tijd, uitgevallen reis eruit`() {
        assertEquals(
            listOf("06:41-07:13", "06:49-07:35", "07:19-08:05", "07:41-08:13"),
            trips.map { "${it.depart.toLocalTime()}-${it.arrive.toLocalTime()}" },
        )
        assertNotNull(parsePlan(read("plan.json"), zone).next)
    }

    @Test fun `ritten met spoor, richting en overstap`() {
        val trip = trips[1]
        assertEquals(1, trip.transfers)
        assertEquals("Trein", trip.label)
        val (s56, ic) = trip.rides
        assertEquals(listOf("S56", "IC31"), trip.rides.map { it.name })
        assertEquals("Amersfoort Centraal", s56.from)
        assertEquals("6", s56.track)
        assertEquals("Utrecht Centraal", s56.to)
        assertEquals(at("07:10"), s56.arrive)
        assertEquals(at("07:12"), ic.depart)
        assertEquals("7", ic.track)
        assertEquals("Dordrecht", ic.headsign)
    }

    @Test fun `vertraging - toch vertrekken volgens dienstregeling`() {
        val late = trips[3]
        assertEquals(3, late.rides[0].delay)
        assertEquals(3, late.delay)
        assertTrue(late.live)
        assertEquals(at("07:41"), late.depart) // the delay may shrink: never plan to leave later
    }

    @Test fun `echte reizen geven een lijstje`() {
        val steps = listOf(Step(1, "Opstaan", 20), Step(2, "Aankleden", 25))
        val dest = Destination(1, "College", travelMinutes = 10)
        val plan = PlanInput(1, steps, Place(1, "Thuis", toStationMinutes = 10), dest, at("08:30"), trips).compute()!!
        assertEquals(3, plan.tripIndex) // 07:41 → 08:13, then 10 min walking: 08:23 there
        assertEquals(listOf("06:46", "07:06", "07:31", "07:41", "08:13", "08:30"), plan.items.map { it.time.toLocalTime().toString() })
    }

    @Test fun `stations zoeken - treinstations eerst, buitenland eruit`() {
        val found = parseStations(read("geocode.json"))
        assertEquals(listOf("Amersfoort Centraal", "Amersfoort Vathorst", "Amersfoort Schothorst"), found.take(3).map { it.name })
        assertEquals("de-DELFI_000008400055", found[0].id)
        assertEquals(HitKind.TRAIN, found[0].kind)
        assertEquals(HitKind.STOP, found[3].kind)
        assertEquals("Amersfoort", found[0].area)
        assertTrue(found[0].station().picked)
        assertTrue(found.none { it.name == "Amersfoort Road" })
    }

    @Test fun `adres bij je locatie`() {
        val address = parseHits(read("reverse.json")).first { it.kind == HitKind.ADDRESS }
        assertEquals("Stationsplein 1A, Amersfoort", address.label)
    }

    @Test fun `vanaf gps - fietsen is geen rit maar aanlooptijd`() {
        val trip = parsePlan(read("plan_bike.json"), zone).trips[0]
        assertEquals(5, trip.access) // 5 min cycling to Amersfoort Schothorst
        assertEquals(at("07:04"), trip.depart) // the train, not the start of the bike ride
        assertEquals(listOf("REGIONAL_RAIL"), trip.rides.map { it.mode })

        // From "Hier" with 3 min extra on the station: leave 8 min before the train.
        val here = Place(Place.HERE, "Hier", toStationMinutes = 3, travelLabel = "Fietsen")
        val plan = PlanInput(1, emptyList(), here, Destination(1, "College"), at("08:00"), listOf(trip), pick = 0).compute()!!
        val leave = plan.items.first { it.kind == Kind.LEAVE }
        assertEquals(at("06:56"), leave.time)
        assertEquals("Fietsen naar Amersfoort Schothorst", leave.label)
        assertEquals(8, leave.minutes)
    }
}
