package app.optijd.data

import app.optijd.withHour
import app.optijd.withMinute
import app.optijd.engine.Planner
import app.optijd.engine.compute
import app.optijd.model.By
import app.optijd.model.Destination
import app.optijd.model.HitKind
import app.optijd.model.Kind
import app.optijd.model.Place
import app.optijd.model.Plan
import app.optijd.model.PlanInput
import app.optijd.model.Ride
import app.optijd.model.Rules
import app.optijd.model.Spot
import app.optijd.model.Step
import app.optijd.model.Trip
import app.optijd.time.isAfter
import app.optijd.time.plusMinutes
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Real Transitous answers (22 dec), saved in test/resources/transitous. */
class TransitousTest {
    private val zone = TimeZone.of("Europe/Amsterdam")
    private fun read(name: String) = javaClass.getResource("/transitous/$name")!!.readText()
    private fun at(hhmm: String) = LocalDateTime(LocalDate(2026, 12, 22), LocalTime.parse(hhmm))
    private fun Plan.lines() = items.map { "${it.time.time} ${it.label}" }

    /** Station to station: Amersfoort C → Amsterdam Zuid. */
    private val trips by lazy { parsePlan(read("plan.json"), zone).trips }

    @Test fun `reizen in nederlandse tijd, uitgevallen reis eruit`() {
        assertEquals(
            listOf("06:41-07:13", "06:49-07:35", "07:19-08:05", "07:41-08:13"),
            trips.map { "${it.depart.time}-${it.arrive.time}" },
        )
        assertNotNull(parsePlan(read("plan.json"), zone).next)
    }

    @Test fun `ritten met spoor, richting en overstap`() {
        val trip = trips[1]
        assertEquals(1, trip.transfers)
        assertEquals("Trein", trip.rides[0].kind)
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

    @Test fun `live info over een rit - jouw haltes, met vertraging`() {
        val nl = zone
        val day = LocalDateTime(2026, 12, 24, 0, 0)
        val bus = Ride("BUS", "167", from = "Alkmaar, Metiusgracht", to = "Heiloo, Stationsweg", depart = day.withHour(14).withMinute(50), arrive = day.withHour(15).withMinute(1), tripId = "x")
        val now = parseRide(read("trip_bus.json"), bus, nl)!!
        assertEquals(2, now.delay)
        assertEquals(8, now.arriveDelay)
        assertTrue(now.live)
        assertEquals(false, now.cancelled)
        assertEquals(null, parseRide(read("trip_bus.json"), bus.copy(depart = bus.depart.plusMinutes(1)), nl)) // niet jouw rit
        val gone = read("trip_bus.json").replace("\"cancelled\": false", "\"cancelled\": true")
        assertTrue(parseRide(gone, bus, nl)!!.cancelled)
    }

    @Test fun `echte reizen geven een lijstje`() {
        val steps = listOf(Step(1, "Opstaan", 20), Step(2, "Aankleden", 25))
        val dest = Destination(1, "College", marginMinutes = 10)
        val plan = PlanInput(1, steps, Place(1, "Thuis"), dest, at("08:30"), trips, extra = 3).compute()!!
        assertEquals(3, plan.tripIndex) // 07:41 → 08:13, before 08:20
        assertEquals(listOf("06:53", "07:13", "07:38", "07:41", "08:30"), plan.items.map { it.time.time.toString() })
    }

    @Test fun `vanaf gps - fietsen is geen rit maar aanlooptijd`() {
        val trip = parsePlan(read("plan_bike.json"), zone).trips[0]
        assertEquals(5, trip.access) // 5 min cycling to Amersfoort Schothorst
        assertEquals(at("07:04"), trip.depart) // the train, not the start of the bike ride
        assertEquals(listOf("REGIONAL_RAIL"), trip.rides.map { it.mode })

        // With 3 min extra on the station: leave 8 min before the train.
        val here = Place(Place.HERE, "Hier")
        val plan = PlanInput(1, emptyList(), here, Destination(1, "College"), at("08:00"), listOf(trip), pick = 0, extra = 3).compute()!!
        val leave = plan.items.first { it.kind == Kind.LEAVE }
        assertEquals(at("06:56"), leave.time)
        assertEquals("Fietsen naar Amersfoort Schothorst", leave.label)
        assertEquals(8, leave.minutes)
    }

    /** Address to address: a street in Amersfoort → Padualaan 99, Utrecht. */
    @Test fun `deur tot deur - met de bus via een tussenhalte`() {
        val all = combine(parsePlan(read("plan_addr.json"), zone).trips, at("08:40"))
        val bus = all[0]
        assertEquals(listOf("203"), bus.rides.map { it.name })
        assertEquals("Bus", bus.rides[0].kind)
        assertEquals(5, bus.access)
        assertEquals(2, bus.egress)
        assertEquals(at("07:58"), bus.start)
        assertEquals(at("08:35"), bus.rideEnd)
        assertEquals(at("08:37"), bus.arrive)

        val train = all[1] // train, train, tram: leaves 1 min later, there 6 min later
        assertEquals(listOf("REGIONAL_RAIL", "REGIONAL_RAIL", "TRAM"), train.rides.map { it.mode })
        assertEquals(2, train.transfers)
        assertEquals(3, train.egress)
        assertEquals(at("08:43"), train.arrive)

        val plan = PlanInput(1, listOf(Step(1, "Opstaan", 30)), Place(1, "Thuis"), Destination(1, "Universiteit"), at("08:40"), all).compute()!!
        assertEquals(0, plan.tripIndex)
        assertEquals(
            listOf("07:28 Opstaan", "07:58 Fietsen naar ${bus.rides[0].from}", "08:03 Bus", "08:35 Lopen naar Universiteit", "08:40 Universiteit"),
            plan.lines(),
        )
    }

    @Test fun `dichtbij - gewoon fietsen is het laatst vertrekken`() {
        val all = combine(parsePlan(read("plan_near.json"), zone).trips, at("09:00"))
        assertEquals(7, all.size)
        val bike = all.last()
        assertTrue(bike.rides.isEmpty())
        assertEquals(at("08:45"), bike.start)
        val plan = PlanInput(1, emptyList(), Place(1, "Thuis"), Destination(1, "Station"), at("09:00"), all).compute()!!
        assertEquals(listOf("08:45 Fietsen naar Station", "09:00 Station"), plan.lines())
        assertEquals(15, plan.items[0].minutes)
    }

    /**
     * 600 m from Alkmaar Noord → Amsterdam C at 07:00. Transitous's own answer: cycle 9 min to Alkmaar for the IC28,
     * because you leave 1 min later. Asked again with at most 5 min cycling: the same IC28 from Alkmaar Noord.
     */
    @Test fun `dichter station - zelfde trein, minder fietsen`() {
        val normal = parsePlan(read("plan_alkmaar.json"), zone).trips
        val first = normal[Planner.bestTrip(normal, at("07:00"))!!]
        assertEquals("Alkmaar", first.rides[0].from)
        assertEquals(9, first.access)
        assertEquals(listOf(300, 420), limits(first.access)) // extra searches: at most 5 and 7 min cycling
        assertEquals(emptyList<Int>(), limits(5)) // short already: no extra search

        val all = combine(normal + parsePlan(read("plan_alkmaar_kort.json"), zone).trips, at("07:00"))
        assertTrue(all.all { it.arrive.isAfter(at("05:00")) }) // nothing from the night before
        assertTrue(all.none { it.doorMinutes > 120 }) // no 4 hours waiting in Alkmaar
        val plan = PlanInput(1, emptyList(), Place(1, "Thuis"), Destination(1, "Amsterdam"), at("07:00"), all, extra = 3).compute()!!
        assertEquals(listOf("06:00 Fietsen naar Alkmaar Noord", "06:07 Trein", "06:51 Lopen naar Amsterdam", "07:00 Amsterdam"), plan.lines())
        assertEquals("IC28", plan.items[1].trip!!.rides.single().name)
    }

    @Test fun `extra zoekvragen beperken fietsen en lopen nooit tegelijk`() {
        val trip = Trip(at("07:20"), at("08:28"), access = 12, egress = 14)
        assertEquals(listOf(360 to null, 540 to null, null to 420, null to 660), followUps(trip))
        assertEquals(emptyList<Pair<Int?, Int?>>(), followUps(Trip(at("07:20"), at("08:28"), access = 4, egress = 3)))
    }

    /** The whole search as the app does it, with saved answers instead of the internet. */
    @Test fun `hele zoektocht - vindt alkmaar noord zelf`() = runBlocking {
        val asked = mutableListOf<String>()
        val web = Fetch { url, _ ->
            asked += url
            when {
                "pageCursor" in url -> "{}"
                "maxPreTransitTime=1800" in url && "maxPostTransitTime" !in url -> read("plan_alkmaar.json")
                "maxPreTransitTime=300&" in url -> read("plan_alkmaar_kort.json")
                else -> "{}"
            }
        }
        val trips = Transitous(web, zone = zone).trips(Spot(52.6438, 4.7550), Spot(52.3789, 4.9003), at("07:00"), By.BIKE, Rules())
        // First answer, next page, at most 5 and 7 min cycling, and 3 more for the other choices of ‹ ›.
        assertEquals(7, asked.size)
        assertTrue(asked.none { "maxPreTransitTime=1800" !in it && "maxPostTransitTime" in it })
        val deadline = enc("2026-12-22T07:00+01:00")
        assertEquals(3, asked.count { "time=$deadline" !in it }) // each up to its own arrival
        val plan = PlanInput(1, emptyList(), Place(1, "Thuis"), Destination(1, "Amsterdam"), at("07:00"), trips, extra = 3).compute()!!
        assertEquals("06:00 Fietsen naar Alkmaar Noord", plan.lines()[0])
    }

    private val nine = LocalDateTime(2027, 1, 5, 9, 0)

    /** By bus from the Dom tower to Amsterdam; [answer] by how many seconds you may walk to the first stop. Returns the trips and those limits. */
    private fun byBus(answer: (Int) -> String): Pair<List<Trip>, List<Int>> = runBlocking {
        val asked = mutableListOf<Int>()
        val web = Fetch { url, _ ->
            assertTrue("preTransitModes=WALK" in url && "directModes=WALK" in url)
            val limit = url.substringAfter("maxPreTransitTime=").substringBefore("&").toInt()
            if ("pageCursor" in url || "maxPostTransitTime" in url) "{}" else answer(limit).also { asked += limit }
        }
        Transitous(web, zone = zone).trips(Spot(52.0907, 5.1214), Spot(52.3791, 4.9003), nine, By.BUS, Rules()) to asked
    }

    @Test fun `bus naar de trein - minder ver lopen dan het station, dan blijft de bus over`() {
        val (trips, asked) = byBus { if (it == 900) read("plan_bus_ver.json") else if (it == 840) read("plan_bus.json") else "{}" }
        assertEquals(listOf(900, 840), asked.take(2)) // 15 min lopen naar het station, dus hooguit 14
        assertTrue(trips.size >= 5 && trips.all { it.busFirst && it.rides.last().mode == "REGIONAL_RAIL" })
        val list = PlanInput(1, emptyList(), Place(1, "Dom"), Destination(1, "Amsterdam"), nine, trips, by = By.BUS, extra = 3)
        val rows = list.compute()!!.items.map { "${it.time.time} ${it.label}" }
        assertEquals(listOf("08:09 Lopen naar Utrecht, Janskerkhof", "08:19 Bus", "08:29 Trein", "08:55 Lopen naar Amsterdam", "09:00 Amsterdam"), rows)
    }

    @Test fun `eerdere bussen naar dezelfde trein - elk met meer tijd om over te stappen`() {
        val trips = parsePlan(read("plan_bus_eerder.json"), zone).trips
        fun Trip.short() = "${start.time} ${rides[0].name} ${rides[0].depart.time} ${rides.last().depart.time}"
        // Lijn 7 en tram 20 vallen weg: eerder van huis en toch niet eerder op het station.
        assertEquals(
            listOf("08:01 73 08:08 08:19", "07:57 350 08:04 08:19"), trips.filter { it.rides.last().depart == nine.withHour(8).withMinute(19) }.map { it.short() },
        )
        assertEquals(1, trips.count { it.rides.last().depart == nine.withHour(8).withMinute(9) }) // lopend naar de trein: geen bus, dus ook geen andere
        var list = PlanInput(1, emptyList(), Place(1, "Dom"), Destination(1, "Amsterdam"), nine, combine(trips, nine), by = By.BUS)
        val seen = mutableListOf(list.compute()!!.let { list.trips[it.tripIndex!!] })
        repeat(6) {
            val i = list.compute()!!.tripIndex!!
            list = list.withBus(list.trips[i], Planner.otherBus(list.trips, i, -1, list.held ?: i) ?: return@repeat)
            seen += list.trips[list.compute()!!.tripIndex!!]
        }
        assertEquals(7, seen.size)
        assertEquals(setOf("08:29"), seen.map { it.rides.last().depart.time.toString() }.toSet()) // steeds dezelfde trein
        assertTrue(seen.zipWithNext().all { (a, b) -> b.start < a.start && b.arrive == a.arrive && !b.broken })
    }

    @Test fun `alleen met de bus vragen naar eerdere bussen`() = runBlocking {
        fun asked(by: By) = mutableListOf<String>().also { all ->
            runBlocking { Transitous(Fetch { url, _ -> "{}".also { all += url } }, zone = zone).trips(Spot(52.0907, 5.1214), Spot(52.3791, 4.9003), nine, by, Rules()) }
        }
        assertTrue(asked(By.BUS).let { all -> all.isNotEmpty() && all.all { "&numLegAlternatives=4" in it } })
        assertTrue((asked(By.WALK) + asked(By.BIKE)).none { "numLegAlternatives" in it })
    }

    @Test fun `geen bus die op tijd is - dan gewoon lopen`() {
        val foot = read("plan_bus_ver.json").replace("\"BUS\"", "\"REGIONAL_RAIL\"") // alles begint met een trein
        val (trips, asked) = byBus { if (it == 1800) foot else "{}" }
        assertEquals(listOf(900, 1800), asked.take(2))
        assertTrue(trips.isNotEmpty() && trips.none { it.busFirst })
        assertTrue(byBus { "{}" }.first.isEmpty())
    }

    @Test fun `met de bus - liever naar de trein dan drie keer overstappen`() {
        fun trip(dep: String, arr: String, vararg modes: String) = Trip(at(dep), at(arr), modes.size - 1, modes.map { Ride(it, it, from = "a", to = "b", depart = at(dep), arrive = at(arr)) })
        val train = trip("07:00", "08:30", "BUS", "REGIONAL_RAIL")
        val buses = trip("07:20", "08:40", "BUS", "BUS", "BUS")
        val one = trip("07:30", "08:50", "BUS")
        val foot = trip("07:40", "08:45", "REGIONAL_RAIL")
        assertEquals(listOf(train, one), byBus(listOf(train, buses, one, foot), at("09:00")))
        assertEquals(listOf(buses), byBus(listOf(buses, foot), at("09:00")))
        assertEquals(listOf(train, foot), byBus(listOf(train, foot).map { if (it == train) it.copy(arrive = at("09:10")) else it }, at("09:00")).map { if (it.busFirst) train else it })
    }

    @Test fun `tijd gaat op hele seconden naar de server`() = runBlocking {
        val asked = mutableListOf<String>()
        val web = Fetch { url, _ -> "{}".also { asked += url } }
        Transitous(web, zone = zone).trips(Spot(52.6438, 4.7550), Spot(52.3789, 4.9003), LocalDateTime(2026, 12, 22, 7, 0, 0, 163_486_000), By.BIKE, Rules())
        assertTrue(asked.isNotEmpty() && asked.none { "." in it.substringAfter("&time=").substringBefore("&") })
    }

    @Test fun `extra zoekvragen voor de andere keuzes van de pijltjes`() {
        fun trip(dep: String, end: String, access: Int, egress: Int, from: String) = Trip(
            at(dep), at(end).plusMinutes(egress.toLong()), 1,
            listOf(Ride("RAIL", "IC", from = from, to = "Amsterdam Centraal", depart = at(dep), arrive = at(end))), access, egress,
        )
        val ic27 = trip("07:27", "08:12", 12, 5, "Alkmaar") // aan 08:17, op tijd
        val best = trip("07:37", "08:35", 2, 5, "Alkmaar Noord") // aan 08:40
        val late = trip("08:27", "09:14", 11, 6, "Alkmaar") // aan 09:20
        assertEquals(
            listOf(Triple(360, null, at("08:17")), Triple(360, null, at("09:20")), Triple(null, 180, at("09:20"))),
            otherFollowUps(listOf(late, best, ic27), best, at("09:00")),
        )
        assertEquals(1, otherFollowUps(listOf(late, best, ic27), best, at("09:00"), max = 1).size)
    }

    @Test fun `seconden in live-tijden - hele minuten, zoals het lijstje ze toont`() {
        val body = """{"itineraries":[{"legs":[
            {"mode":"BIKE","from":{"name":"Thuis"},"to":{"name":"Alkmaar Noord"},"startTime":"2026-12-22T07:00:20Z","endTime":"2026-12-22T07:02:40Z"},
            {"mode":"RAIL","from":{"name":"Alkmaar Noord"},"to":{"name":"Amsterdam Centraal"},"startTime":"2026-12-22T07:07:00Z","endTime":"2026-12-22T07:53:30Z",
             "scheduledStartTime":"2026-12-22T07:07:00Z","scheduledEndTime":"2026-12-22T07:53:00Z","realTime":true},
            {"mode":"WALK","from":{"name":"Amsterdam Centraal"},"to":{"name":"UvA"},"startTime":"2026-12-22T07:53:30Z","endTime":"2026-12-22T08:00:30Z"}]}]}"""
        val trip = parsePlan(body, TimeZone.of("UTC")).trips.single()
        assertEquals(at("07:53"), trip.rideEnd)
        assertEquals(at("08:00"), trip.arrive) // 08:00:30 zou "te laat" zijn voor 08:00
        assertEquals(7, trip.egress)
    }

    @Test fun `plekken zoeken - soort en plaats, buitenland eruit`() {
        val found = parseHits(read("geocode.json"))
        assertEquals(listOf("Amersfoort Centraal", "Amersfoort Vathorst", "Amersfoort Schothorst"), found.take(3).map { it.name })
        assertEquals(HitKind.TRAIN, found[0].kind)
        assertEquals(HitKind.STOP, found[3].kind)
        assertEquals("Amersfoort", found[0].area)
        assertTrue(found.none { it.name == "Amersfoort Road" })

        val school = parseHits("""[{"type":"PLACE","name":"Universiteit Utrecht","lat":52.08,"lon":5.17,"country":"NL","areas":[{"name":"Utrecht","default":true}]}]""").single()
        assertEquals(HitKind.PLACE, school.kind)
        assertEquals("Universiteit Utrecht", school.label)
    }
}
