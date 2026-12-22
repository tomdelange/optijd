package app.optijd.engine

import app.optijd.model.CarInfo
import app.optijd.model.Arrival
import app.optijd.model.Destination
import app.optijd.model.Kind
import app.optijd.model.Place
import app.optijd.model.Plan
import app.optijd.model.PlanInput
import app.optijd.model.Ride
import app.optijd.model.Rules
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
    private fun Plan.lines() = items.map { "${it.time.toLocalTime()} ${it.label}" }

    /** Cycle [access] min to [from], train [dep]–[rideEnd] to Utrecht, then walk [egress] min. */
    private fun trip(dep: String, rideEnd: String, access: Int = 10, egress: Int = 30, transfers: Int = 0, from: String = "Amersfoort") = Trip(
        at(dep), at(rideEnd).plusMinutes(egress.toLong()), transfers,
        listOf(Ride("REGIONAL_RAIL", "IC", from = from, to = "Utrecht", depart = at(dep), arrive = at(rideEnd))),
        access, egress,
    )

    /** Only cycling or walking, door to door. */
    private fun direct(from: LocalDateTime, to: LocalDateTime) = Trip(from, to)

    private val ochtend = listOf(Step(1, "Opstaan", 20), Step(2, "Aankleden", 25), Step(3, "Tanden / WC", 10), Step(4, "Naar beneden", 5))
    private val thuis = Place(1, "Thuis")
    private val school = Destination(1, "School")

    @Test fun `lijstje 1 - school 0900`() {
        val trips = listOf(trip("06:50", "07:58"), trip("07:20", "08:28"), trip("07:50", "08:58"))
        val plan = Planner.plan(ochtend, school, at("09:00"), trips)!!
        assertEquals(
            listOf(
                "06:10 Opstaan", "06:30 Aankleden", "06:55 Tanden / WC", "07:05 Naar beneden",
                "07:10 Fietsen naar Amersfoort", "07:20 Trein", "08:28 Lopen naar School", "09:00 School",
            ),
            plan.lines(),
        )
        assertEquals(1, plan.tripIndex)
        assertEquals(at("08:28"), plan.items.single { it.kind == Kind.TRAIN }.until)
        assertEquals(false, plan.late)
    }

    @Test fun `lijstje 2 - afspraak 1200, tijden voor die ene keer aangepast`() {
        val steps = Planner.effectiveSteps(ochtend, minutes = mapOf(1L to 25, 2L to 40, 4L to 10))
        val trips = listOf(trip("10:07", "11:21", 12, 9), trip("10:37", "11:51", 12, 9), trip("11:07", "12:21", 12, 9))
        val plan = Planner.plan(steps, Destination(2, "Zijn"), at("12:00"), trips)!!
        assertEquals(
            listOf(
                "09:00 Opstaan", "09:25 Aankleden", "10:05 Tanden / WC", "10:15 Naar beneden",
                "10:25 Fietsen naar Amersfoort", "10:37 Trein", "11:51 Lopen naar Zijn", "12:00 Zijn",
            ),
            plan.lines(),
        )
    }

    @Test fun `lijstje 3 - school 1700, opstaan overgeslagen`() {
        val steps = Planner.effectiveSteps(ochtend, skipped = setOf(1L), minutes = mapOf(2L to 30))
        val trips = listOf(trip("14:37", "15:57", 12), trip("15:07", "16:27", 12), trip("15:37", "16:57", 12))
        val plan = Planner.plan(steps, school, at("17:00"), trips)!!
        assertEquals(
            listOf(
                "14:10 Aankleden", "14:40 Tanden / WC", "14:50 Naar beneden", "14:55 Fietsen naar Amersfoort",
                "15:07 Trein", "16:27 Lopen naar School", "17:00 School",
            ),
            plan.lines(),
        )
    }

    @Test fun `extra minuten op het station komen bij het fietsen`() {
        val plan = Planner.plan(ochtend, school, at("09:00"), listOf(trip("07:20", "08:28")), bike = false, rules = Rules(extra = 3))!!
        val leave = plan.items.single { it.kind == Kind.LEAVE }
        assertEquals("07:07 Lopen naar Amersfoort", "${leave.time.toLocalTime()} ${leave.label}")
        assertEquals(13, leave.minutes)
        assertEquals(at("06:07"), plan.wakeUp)
    }

    @Test fun `kort fietsen naar een dichter station wint van ver fietsen`() {
        val far = trip("07:54", "08:30", access = 14, egress = 5, from = "Alkmaar") // weg 07:40, 19 min zelf
        val near = trip("07:37", "08:30", access = 2, egress = 5, transfers = 1, from = "Alkmaar Noord") // weg 07:35, 7 min zelf
        val plan = Planner.plan(ochtend, school, at("09:00"), listOf(near, far))!!
        assertEquals(0, plan.tripIndex) // 12 min minder fietsen is 5 min eerder weg waard
        assertEquals("07:35 Fietsen naar Alkmaar Noord", plan.lines()[4])

        // gelijkspel (12 min minder fietsen, 12 min eerder weg): minder fietsen wint
        val tie = trip("07:30", "08:30", access = 2, egress = 5, transfers = 1, from = "Alkmaar Noord")
        assertEquals(0, Planner.bestTrip(listOf(tie, far), at("09:00")))

        // ...maar niet als je er 18 min eerder voor weg moet
        val early = trip("07:24", "08:30", access = 2, egress = 5, transfers = 1, from = "Alkmaar Noord")
        assertEquals(1, Planner.bestTrip(listOf(early, far), at("09:00")))
    }

    @Test fun `marge van 5 min kiest een eerdere trein`() {
        val trips = listOf(trip("06:50", "07:58"), trip("07:20", "08:28"))
        val plan = Planner.plan(ochtend, school.copy(marginMinutes = 5), at("09:00"), trips)!!
        assertEquals(0, plan.tripIndex)
        assertEquals(at("05:40"), plan.wakeUp)
    }

    @Test fun `zelf een latere trein kiezen geeft te-laat-waarschuwing`() {
        val trips = listOf(trip("07:20", "08:28"), trip("07:50", "08:58"))
        val plan = Planner.plan(ochtend, school, at("09:00"), trips, pick = 1)!!
        assertTrue(plan.late)
        assertEquals(at("06:40"), plan.wakeUp)
    }

    @Test fun `aankomst - blauw, geel bij 5 min of minder, rood pas na de tijd`() {
        fun arrival(arrive: LocalDateTime, dest: Destination = school) =
            Planner.plan(ochtend, dest, at("09:00"), listOf(direct(at("08:30"), arrive)), pick = 0)!!.arrival
        assertEquals(Arrival.ON_TIME, arrival(at("08:54")))
        assertEquals(Arrival.TIGHT, arrival(at("08:55")))
        assertEquals(Arrival.TIGHT, arrival(at("09:00")))
        assertEquals(Arrival.LATE, arrival(at("09:01")))
        // Marge 5 min: 1 min van tevoren is krap, niet te laat.
        assertEquals(Arrival.TIGHT, arrival(at("08:59"), school.copy(marginMinutes = 5)))
        assertEquals(Arrival.TIGHT, arrival(at("08:52"), school.copy(marginMinutes = 10)))
        // Live tijd met seconden (trein 30 s later): het lijstje zegt 09:00, dus niet te laat en nog steeds te kiezen.
        assertEquals(Arrival.TIGHT, arrival(at("09:00").plusSeconds(30)))
        assertEquals(0, Planner.bestTrip(listOf(direct(at("08:30"), at("09:00").plusSeconds(30))), at("09:00")))
    }

    @Test fun `pijltjes - alleen zinnige keuzes`() {
        // Rond Alkmaar Noord (2 min fietsen) of Alkmaar (17 min); 3 min extra op het station.
        fun noord(dep: String, end: String, walk: Int) = trip(dep, end, access = 2, egress = walk, transfers = 1, from = "Alkmaar Noord")
        fun alkmaar(dep: String, end: String) = trip(dep, end, access = 17, egress = 5, transfers = 1, from = "Alkmaar")
        val trips = listOf(
            alkmaar("07:27", "08:12"), // 0: aan 08:17, maar eerder op dan 1 → valt weg
            noord("07:07", "08:02", 6), // 1: aan 08:08
            noord("07:37", "08:26", 13), // 2: zelfde trein als 3, eerder uitstappen en 13 min lopen: 1 min eerder aan → valt weg
            noord("07:37", "08:35", 5), // 3: aan 08:40 — beste
            alkmaar("08:27", "09:15"), // 4: aan 09:20, slechter dan 5 → valt weg
            noord("08:07", "09:02", 6), // 5: aan 09:08 (te laat)
        )
        val deadline = at("09:00")
        val rules = Rules(extra = 3)
        fun shift(from: Int, by: Int) = Planner.shift(trips, from, by, deadline, rules)
        assertEquals(listOf(1, 3, 5), Planner.choices(trips, deadline, rules))
        assertEquals(3, Planner.bestTrip(trips, deadline, rules))
        assertEquals(1, shift(3, -1))
        assertEquals(5, shift(3, 1))
        assertNull(shift(1, -1))
        assertNull(shift(5, 1))
        assertEquals(1, shift(0, -1)) // een oud opgeslagen keuze die geen keuze meer is: gewoon de buren
        assertEquals(3, shift(0, 1))
        // Experiment "meer keuzes": 3 is te weinig, de beste weggefilterde trein (08:27 vanaf Alkmaar) komt erbij.
        assertEquals(listOf(1, 3, 5, 4), Planner.choices(trips, deadline, rules, more = true))
    }

    @Test fun `schuif - fietsen zwaarder laten wegen kiest het dichte station`() {
        // Noord: 2 min fietsen, maar 20 min eerder weg. Alkmaar: 17 min fietsen (15 min meer).
        val near = trip("06:52", "07:50", access = 2, egress = 5, from = "Alkmaar Noord")
        val far = trip("07:27", "08:12", access = 17, egress = 5, from = "Alkmaar")
        fun best(weight: Double) = Planner.bestTrip(listOf(near, far), at("09:00"), Rules(weight = weight))
        assertEquals(1, best(0.0)) // fietsen telt niet: zo laat mogelijk weg
        assertEquals(1, best(1.0)) // 15 min meer fietsen < 20 min eerder weg
        assertEquals(0, best(1.5)) // 22½ > 20
        assertEquals(0, best(2.0))
        val input = PlanInput(1, ochtend, thuis, school, at("09:00"), listOf(near, far), weight = 200)
        assertEquals(0, input.compute()!!.tripIndex)
    }

    @Test fun `geen passende reis geeft null`() {
        assertNull(Planner.plan(ochtend, school, at("09:00"), listOf(trip("08:20", "09:28"))))
        assertNull(Planner.plan(ochtend, school, at("09:00"), emptyList()))
    }

    @Test fun `alleen fietsen als dat het snelst is`() {
        val sport = Destination(3, "Sportschool", marginMinutes = 5)
        val plan = Planner.plan(ochtend, sport, at("19:00"), listOf(trip("17:50", "18:20", egress = 10), direct(at("18:40"), at("18:55"))))!!
        assertEquals(
            listOf("17:40 Opstaan", "18:00 Aankleden", "18:25 Tanden / WC", "18:35 Naar beneden", "18:40 Fietsen naar Sportschool", "19:00 Sportschool"),
            plan.lines(),
        )
        assertEquals(1, plan.tripIndex)
        assertEquals(15, plan.items.single { it.kind == Kind.LEAVE }.minutes)
    }

    @Test fun `opgeslagen plan met eigen aanpassingen en andere trein`() {
        val trips = listOf(trip("06:50", "07:58"), trip("07:20", "08:28"))
        val input = PlanInput(1, ochtend, thuis, school, at("09:00"), trips, pick = 0, skipped = setOf(1L), minutes = mapOf(2L to 30))
        assertEquals(
            listOf(
                "05:55 Aankleden", "06:25 Tanden / WC", "06:35 Naar beneden", "06:40 Fietsen naar Amersfoort",
                "06:50 Trein", "07:58 Lopen naar School", "09:00 School",
            ),
            input.compute()!!.lines(),
        )
    }

    @Test fun `liever direct - alleen als die niet te vroeg gaat`() {
        // 06:50 direct, 07:05 en 07:20 met overstap; alle drie op tijd voor 09:00.
        val trips = listOf(trip("06:50", "07:58"), trip("07:05", "08:20", transfers = 1), trip("07:20", "08:28", transfers = 1))
        val deadline = Planner.deadline(school, at("09:00"))
        assertEquals(2, Planner.bestTrip(trips, deadline))
        assertEquals(2, Planner.bestTrip(trips, deadline, Rules(preferDirect = 15))) // direct gaat 30 min eerder: te vroeg
        assertEquals(0, Planner.bestTrip(trips, deadline, Rules(preferDirect = 30)))
        val input = PlanInput(1, ochtend, thuis, school, at("09:00"), trips, preferDirect = 30)
        assertEquals(at("05:40"), input.compute()!!.wakeUp)
    }

    @Test fun `liever direct - laatste trein is al direct`() {
        val trips = listOf(trip("06:50", "07:58", transfers = 1), trip("07:20", "08:28"))
        assertEquals(1, Planner.bestTrip(trips, Planner.deadline(school, at("09:00")), Rules(preferDirect = 60)))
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
        val plan = Planner.plan(ochtend, Destination(3, "Nacht"), at("00:30"), listOf(direct(at("00:15"), at("00:30"))))!!
        assertEquals(LocalDateTime.of(day.minusDays(1), LocalTime.of(23, 15)), plan.wakeUp)
    }

    @Test fun `te laat - de verwachte aankomsttijd komt erbij`() {
        fun plan(arrive: LocalDateTime) = Planner.plan(ochtend, school, at("09:00"), listOf(direct(at("08:30"), arrive)), pick = 0)!!
        assertEquals(at("09:08"), plan(at("09:08")).expected)
        assertEquals(at("09:00"), plan(at("09:08")).items.last().time) // de tijd die je wilde blijft ook staan
        assertEquals(null, plan(at("09:00")).expected)
    }

    @Test fun `auto - rijden tot aan de deur, zonder extra minuten op het station en niet krap`() {
        val drive = Trip(at("08:05"), at("09:00"), car = CarInfo(46, 7, 2, "A9", 52.6, 4.7))
        val plan = Planner.plan(ochtend, school, at("09:00"), listOf(drive), rules = Rules(extra = 3))!!
        val item = plan.items[plan.items.size - 2]
        assertEquals("Rijden naar School", item.label)
        assertEquals(at("08:05"), item.time)
        assertEquals(55, item.minutes)
        assertEquals(drive, item.trip)
        assertEquals(Arrival.ON_TIME, plan.arrival)
    }
}
