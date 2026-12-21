package app.optijd.engine

import app.optijd.model.Destination
import app.optijd.model.Kind
import app.optijd.model.Place
import app.optijd.model.Plan
import app.optijd.model.PlanInput
import app.optijd.model.Step
import app.optijd.model.Trip
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** The three handwritten lists must come out exactly as written on paper. */
class PlannerTest {
    private val day = LocalDate.of(2026, 12, 22)
    private fun at(hhmm: String): LocalDateTime = LocalDateTime.of(day, LocalTime.parse(hhmm))
    private fun trip(dep: String, arr: String) = Trip(at(dep), at(arr))
    private fun Plan.lines() = items.map { "${it.time.toLocalTime()} ${it.label}" }

    private val ochtend = listOf(Step(1, "Opstaan", 20), Step(2, "Aankleden", 25), Step(3, "Tanden / WC", 10), Step(4, "Naar beneden", 5))
    private val thuis = Place(1, "Thuis", toStationMinutes = 10)
    private val school = Destination(1, "School", travelMinutes = 30)

    @Test fun `lijstje 1 - school 0900`() {
        val trips = listOf(trip("06:50", "07:58"), trip("07:20", "08:28"), trip("07:50", "08:58"))
        val plan = Planner.plan(ochtend, thuis, school, at("09:00"), trips)!!
        assertEquals(
            listOf("06:10 Opstaan", "06:30 Aankleden", "06:55 Tanden / WC", "07:05 Naar beneden", "07:10 Fietsen", "07:20 Trein", "08:28 Naar School", "09:00 School"),
            plan.lines(),
        )
        assertEquals(1, plan.tripIndex)
        assertEquals(at("08:28"), plan.items.single { it.kind == Kind.TRAIN }.until)
        assertEquals(false, plan.late)
    }

    @Test fun `lijstje 2 - afspraak 1200, tijden voor die ene keer aangepast`() {
        val steps = Planner.effectiveSteps(ochtend, minutes = mapOf(1L to 25, 2L to 40, 4L to 10))
        val plan = Planner.plan(
            steps, thuis.copy(toStationMinutes = 12), Destination(2, "Zijn", travelMinutes = 9), at("12:00"),
            listOf(trip("10:07", "11:21"), trip("10:37", "11:51"), trip("11:07", "12:21")),
        )!!
        assertEquals(
            listOf("09:00 Opstaan", "09:25 Aankleden", "10:05 Tanden / WC", "10:15 Naar beneden", "10:25 Fietsen", "10:37 Trein", "11:51 Naar Zijn", "12:00 Zijn"),
            plan.lines(),
        )
    }

    @Test fun `lijstje 3 - school 1700, opstaan overgeslagen`() {
        val steps = Planner.effectiveSteps(ochtend, skipped = setOf(1L), minutes = mapOf(2L to 30))
        val plan = Planner.plan(
            steps, thuis.copy(toStationMinutes = 12), school, at("17:00"),
            listOf(trip("14:37", "15:57"), trip("15:07", "16:27"), trip("15:37", "16:57")),
        )!!
        assertEquals(
            listOf("14:10 Aankleden", "14:40 Tanden / WC", "14:50 Naar beneden", "14:55 Fietsen", "15:07 Trein", "16:27 Naar School", "17:00 School"),
            plan.lines(),
        )
    }

    @Test fun `marge van 5 min kiest een eerdere trein`() {
        val trips = listOf(trip("06:50", "07:58"), trip("07:20", "08:28"))
        val plan = Planner.plan(ochtend, thuis, school.copy(marginMinutes = 5), at("09:00"), trips)!!
        assertEquals(0, plan.tripIndex)
        assertEquals(at("05:40"), plan.wakeUp)
    }

    @Test fun `zelf een latere trein kiezen geeft te-laat-waarschuwing`() {
        val trips = listOf(trip("07:20", "08:28"), trip("07:50", "08:58"))
        val plan = Planner.plan(ochtend, thuis, school, at("09:00"), trips, pick = 1)!!
        assertTrue(plan.late)
        assertEquals(at("06:40"), plan.wakeUp)
    }

    @Test fun `geen passende trein geeft null`() {
        assertNull(Planner.plan(ochtend, thuis, school, at("09:00"), listOf(trip("08:20", "09:28"))))
        assertNull(Planner.plan(ochtend, thuis, school, at("09:00"), emptyList()))
    }

    @Test fun `bestemming zonder trein`() {
        val sport = Destination(3, "Sportschool", byTrain = false, travelMinutes = 15, marginMinutes = 5)
        val plan = Planner.plan(ochtend, thuis, sport, at("19:00"))!!
        assertEquals(
            listOf("17:40 Opstaan", "18:00 Aankleden", "18:25 Tanden / WC", "18:35 Naar beneden", "18:40 Fietsen", "19:00 Sportschool"),
            plan.lines(),
        )
        assertNull(plan.tripIndex)
    }

    @Test fun `opgeslagen plan met eigen aanpassingen en andere trein`() {
        val trips = listOf(trip("06:50", "07:58"), trip("07:20", "08:28"))
        val input = PlanInput(1, ochtend, thuis, school, at("09:00"), trips, pick = 0, skipped = setOf(1L), minutes = mapOf(2L to 30))
        assertEquals(
            listOf("05:55 Aankleden", "06:25 Tanden / WC", "06:35 Naar beneden", "06:40 Fietsen", "06:50 Trein", "07:58 Naar School", "09:00 School"),
            input.compute()!!.lines(),
        )
    }

    @Test fun `liever direct - alleen als die niet te vroeg gaat`() {
        // 06:50 direct, 07:05 en 07:20 met overstap; alle drie op tijd voor 08:30.
        val trips = listOf(trip("06:50", "07:58"), Trip(at("07:05"), at("08:20"), transfers = 1), Trip(at("07:20"), at("08:28"), transfers = 1))
        val deadline = Planner.trainDeadline(school, at("09:00"))
        assertEquals(2, Planner.bestTrip(trips, deadline))
        assertEquals(2, Planner.bestTrip(trips, deadline, preferDirect = 15)) // direct gaat 30 min eerder: te vroeg
        assertEquals(0, Planner.bestTrip(trips, deadline, preferDirect = 30))
        val input = PlanInput(1, ochtend, thuis, school, at("09:00"), trips, preferDirect = 30)
        assertEquals(at("05:40"), input.compute()!!.wakeUp)
    }

    @Test fun `liever direct - laatste trein is al direct`() {
        val trips = listOf(Trip(at("06:50"), at("07:58"), transfers = 1), trip("07:20", "08:28"))
        assertEquals(1, Planner.bestTrip(trips, Planner.trainDeadline(school, at("09:00")), preferDirect = 60))
    }

    @Test fun `automatisch de plek kiezen waar je bent`() {
        val home = thuis.copy(lat = 52.1532, lon = 5.3762)
        val club = Place(2, "Sportclub", lat = 52.1600, lon = 5.3900)
        val places = listOf(home, club, Place(3, "Zonder locatie"))
        assertEquals(home, nearestPlace(places, 52.1540, 5.3770)) // ~100 m from home
        assertEquals(club, nearestPlace(places, 52.1598, 5.3897))
        assertNull(nearestPlace(places, 52.1700, 5.4100)) // a few km away: "Hier"
        assertEquals(1112.0, distanceMeters(52.0, 5.0, 52.01, 5.0), 2.0)
    }

    @Test fun `over middernacht terugrekenen`() {
        val sport = Destination(3, "Nacht", byTrain = false, travelMinutes = 15)
        val plan = Planner.plan(ochtend, thuis, sport, at("00:30"))!!
        assertEquals(LocalDateTime.of(day.minusDays(1), LocalTime.of(23, 15)), plan.wakeUp)
    }
}
