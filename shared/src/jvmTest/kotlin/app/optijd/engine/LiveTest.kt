package app.optijd.engine

import app.optijd.model.By
import app.optijd.model.Destination
import app.optijd.model.Hit
import app.optijd.model.HitKind
import app.optijd.model.Place
import app.optijd.model.PlanInput
import app.optijd.model.Repeat
import app.optijd.model.Ride
import app.optijd.model.Step
import app.optijd.model.Travel
import app.optijd.model.Trip
import app.optijd.time.isAfter
import app.optijd.time.plusMinutes
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveTest {
    private fun at(hhmm: String, day: Int = 28) = LocalDateTime(LocalDate(2026, 12, day), LocalTime.parse(hhmm)) // 28 = maandag
    private fun ride(from: String, depart: String, to: String, arrive: String, walk: Int = 0) =
        Ride("RAIL", "IC", from = from, to = to, depart = at(depart), arrive = at(arrive), live = true, tripId = "$from $depart", walk = walk)
    private fun trip(vararg rides: Ride) = Trip(rides.first().depart, rides.last().arrive.plusMinutes(5), rides.size - 1, rides.toList(), access = 5, egress = 5)
    private fun Trip.late(i: Int, depart: Int, arrive: Int) = withRides(rides.mapIndexed { n, r -> if (n == i) r.copy(delay = depart, arriveDelay = arrive) else r })
    private fun Trip.cancelled(i: Int = 0) = withRides(rides.mapIndexed { n, r -> if (n == i) r.copy(cancelled = true) else r })

    private val early = trip(ride("Alkmaar", "07:43", "Utrecht", "08:20"))
    private val usual = trip(ride("Alkmaar", "08:13", "Utrecht", "08:50"))
    private val next = trip(ride("Alkmaar", "08:28", "Utrecht", "09:05"))
    private val steps = listOf(Step(1, "Opstaan", 40), Step(2, "Aankleden", 20)) // 1 uur
    private val school = Destination(1, "School", 52.0, 5.0)
    private val list = PlanInput(1, steps, Place(1, "Thuis", 52.6, 4.7), school, at("09:00"), listOf(early, usual, next))

    @Test fun `vertraging - je trein blijft staan, ook als je te laat komt`() {
        assertEquals(usual, list.trip())
        val late = usual.late(0, 10, 10)
        val after = list.withLive(usual, late)
        assertEquals(late, after.trip()) // niet stiekem de trein van 07:43
        assertEquals(at("09:05"), after.compute()!!.expected)
        assertEquals(at("08:13"), late.depart) // de vertraging kan inlopen
        assertEquals("Trein van 08:13 rijdt +10 min. Je bent er om 09:05, te laat.", list.delayNews(null, usual, late)!!.text)
    }

    @Test fun `zelfde trein met een andere bus - het nieuws geldt daar ook`() {
        fun bus(at: String, to: String) = ride("Thuis", at, "Alkmaar", to).copy(mode = "BUS")
        val train = ride("Alkmaar", "08:13", "Utrecht", "08:50", walk = 2)
        val a = trip(bus("07:55", "08:05"), train)
        val b = trip(bus("07:25", "07:35"), train.copy(walk = 6))
        val l = list.copy(trips = listOf(a, b, next))
        val after = l.withLive(a, a.late(1, 10, 10))
        assertEquals(listOf(10, 10, 0), after.trips.map { it.delay })
        assertEquals(6, after.trips[1].rides[1].walk)
        assertEquals(at("09:05"), after.trips[1].arrive)
        assertTrue(l.withLive(a, a.cancelled(1)).trips[1].broken) // en rijdt hij niet, dan met geen enkele bus
        assertFalse(l.withLive(a, a.cancelled(0)).trips[1].broken)
    }

    @Test fun `alleen een bericht als er echt iets verandert`() {
        val on = trip(ride("Alkmaar", "08:03", "Utrecht", "08:40"))
        val l = list.copy(trips = listOf(on))
        assertNull(l.delayNews(null, on, on.late(0, 3, 4)))
        val first = l.delayNews(null, on, on.late(0, 6, 6))!!
        assertEquals("Trein van 08:03 rijdt +6 min. Je bent nog op tijd.", first.text)
        assertNull(l.delayNews(first.told, on.late(0, 6, 6), on.late(0, 8, 8))) // 2 min erbij: niet nog een keer
        assertTrue(l.delayNews(first.told, on.late(0, 8, 8), on.late(0, 16, 16))!!.told.late)
        assertEquals("Trein van 08:03 rijdt weer op tijd.", l.delayNews(first.told, on.late(0, 6, 6), on)!!.text)
    }

    @Test fun `trein rijdt niet - op tijd een andere als je nog slaapt`() {
        val broken = usual.cancelled()
        assertTrue(broken.broken)
        val known = list.withLive(usual, broken)
        val after = known.rescued(broken, at("06:00"))!!
        assertEquals(early, after.trip())
        assertEquals("Trein van 08:13 rijdt niet. Nieuwe reis: trein van 07:43, je bent er om 08:25. Opstaan om 06:38.", list.brokenNews(broken, after, at("06:00")).text)
    }

    @Test fun `trein rijdt niet - onderweg naar de eerste die je nog haalt`() {
        val broken = usual.cancelled()
        val now = at("08:00")
        val after = list.withLive(usual, broken).rescued(broken, now)!!
        assertEquals(next, after.trip()) // 07:43 is al weg
        assertEquals("Trein van 08:13 rijdt niet. Nieuwe reis: trein van 08:28, je bent er om 09:10 (te laat).", list.brokenNews(broken, after, now).text)
        assertTrue(list.searchUntil(broken, now).isAfter(at("09:00")))
        assertNull(list.copy(trips = listOf(broken)).rescued(broken, now))
        assertEquals("Trein van 08:13 rijdt niet. Geen andere reis gevonden.", list.brokenNews(broken, null, now).text)
        assertEquals(
            "Trein van 08:13 rijdt niet. Zoeken naar een andere reis lukt nu niet, optijd probeert het zo weer.",
            list.brokenNews(broken, null, now, searched = false).text,
        )
    }

    @Test fun `overstap gemist telt als niet rijden`() {
        val t = trip(ride("Heiloo", "08:00", "Amsterdam", "08:20"), ride("Amsterdam", "08:27", "Utrecht", "08:50", walk = 4))
        assertNull(t.late(0, 3, 3).missed)
        assertEquals("Amsterdam", t.late(0, 5, 5).missed!!.from) // 08:25 + 4 min lopen
        assertNull(t.late(0, 5, 5).late(1, 5, 5).missed) // de volgende wacht ook
        assertEquals("Je haalt de overstap in Amsterdam niet. Geen andere reis gevonden.", list.brokenNews(t.late(0, 5, 5), null, at("08:10")).text)
        val tight = trip(ride("A", "08:00", "B", "08:20"), ride("B", "08:20", "C", "08:50"))
        assertFalse(tight.broken) // zo krap was hij al
    }

    @Test fun `kapotte reis is geen keuze meer`() {
        val trips = listOf(early, usual.cancelled(), next)
        assertEquals(0, Planner.bestTrip(trips, at("09:00")))
        assertFalse(1 in Planner.choices(trips, at("09:00")))
        assertEquals(0, list.copy(trips = trips, pick = 1).compute()!!.tripIndex)
    }

    private fun weekly(time: String, vararg days: Int, id: Long = 1) = Repeat(id, school, Place(1, "Thuis"), time, days.toSet(), 1, By.BIKE, Travel.TRAIN)

    @Test fun `weeklijstje - de avond ervoor, en nooit over je eigen lijstje heen`() {
        val r = weekly("09:00", 1, 3)
        assertEquals(at("09:00"), r.next(at("20:00", 27)))
        assertEquals(at("09:00", 30), r.next(at("09:00")))
        assertEquals(at("09:00"), dueRepeat(listOf(r), null, at("08:00", 27))!!.second)
        assertNull(dueRepeat(listOf(r), null, at("20:00", 24))) // donderdag: maandag is nog ver weg
        assertNull(dueRepeat(listOf(r), list.copy(arriveBy = at("22:00", 27)), at("20:00", 27)))
        assertNotNull(dueRepeat(listOf(r), list.copy(arriveBy = at("18:00", 27)), at("20:00", 27)))
        assertEquals(at("08:00", 28), dueRepeat(listOf(r, weekly("08:00", 1, id = 2)), null, at("20:00", 27))!!.second)
    }

    @Test fun `wanneer weer kijken`() {
        val r = listOf(weekly("09:00", 1, 3))
        assertNull(nextCheck(null, emptyList(), true, at("12:00")))
        assertEquals(at("18:00", 27), nextCheck(null, r, true, at("12:00", 26)))
        assertEquals(at("18:00", 29), nextCheck(list, r, false, at("20:00", 27))) // maandag staat al klaar
        assertEquals(at("05:08"), nextCheck(list, emptyList(), true, at("20:00", 27))) // 3 uur voor 08:08
        assertEquals(at("07:15"), nextCheck(list, emptyList(), true, at("07:00")))
        assertNull(nextCheck(list, emptyList(), true, at("08:10"))) // trein vertrekt zo
        assertNull(nextCheck(list.copy(trips = listOf(usual.withRides(usual.rides.map { it.copy(tripId = "") }))), emptyList(), true, at("07:00")))
    }

    @Test fun `afspraak uit de agenda`() {
        val at = at("10:30")
        fun a(title: String, place: String) = Appointment(title, at, place)
        assertEquals("Kalverstraat 1, 1012 NX Amsterdam", a("Tandarts", "Kalverstraat 1\n1012 NX Amsterdam, Nederland").query())
        assertEquals("", a("Overleg", "https://meet.google.com/abc").query())
        assertEquals("", a("Overleg", "Microsoft Teams-vergadering").query())
        assertEquals("", a("College", "Lokaal 3.12").query())
        assertEquals("Science Park 904", a("College", "Science Park 904, zaal C1.112").query())
        assertEquals("Gebouw De Schelp", a("College", "Gebouw De Schelp").query())
        assertEquals(school, a("Toets op school", "Lokaal 3.12").saved(listOf(school)))
        assertEquals(school, a("Toets op school", "").saved(listOf(school)))
        assertEquals(school, a("Toets", "School").saved(listOf(school)))
        assertNull(a("Scholing", "").saved(listOf(school)))
        val hit = Hit("", "Kalverstraat 1, 1012NX Amsterdam", "", 52.0, 4.9, HitKind.ADDRESS)
        assertTrue(a("Tandarts", "Kalverstraat 1, Amsterdam").fits(hit))
        assertFalse(a("Tandarts", "Kalverstraat 12, Amsterdam").fits(hit))
        assertFalse(a("College", "Lokaal 3.12").fits(hit))
        assertFalse(a("College", "Lokaal 3.12").fits(Hit("", "Lokaal 12, 5046AA Tilburg", "", 51.6, 5.0, HitKind.ADDRESS))) // een echte straat
        assertFalse(a("College", "Zaal 12").fits(Hit("", "Zaal 12, 5700AA Helmond", "", 51.5, 5.7, HitKind.ADDRESS)))
        assertTrue(a("College", "Science Park 904, zaal C1.112").fits(Hit("", "Science Park 904, 1098XH Amsterdam", "", 52.3, 4.9, HitKind.ADDRESS)))
    }
}
