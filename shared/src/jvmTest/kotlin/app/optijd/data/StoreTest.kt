package app.optijd.data

import app.optijd.model.Bike
import app.optijd.model.BikeInfo
import app.optijd.model.By
import app.optijd.model.Hit
import app.optijd.model.HitKind
import app.optijd.model.PlanInput
import app.optijd.model.Repeat
import app.optijd.model.Step
import app.optijd.model.Travel
import app.optijd.model.Trip
import app.optijd.time.plusDays
import app.optijd.time.plusMinutes
import kotlinx.datetime.LocalDateTime
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class StoreTest {
    @get:Rule val tmp = TemporaryFolder()
    private fun load(json: String) = Store(tmp.root.resolve("optijd.json").apply { writeText(json) }.path).data.value

    @Test fun `eerste start geeft je papieren lijstje als sjabloon`() {
        val store = Store(tmp.root.resolve("optijd.json").path)
        assertEquals(listOf("Opstaan", "Aankleden", "Tanden / WC", "Naar beneden"), store.data.value.templates[0].steps.map { it.name })
    }

    @Test fun `wijzigingen overleven een herstart`() {
        val file = tmp.root.resolve("optijd.json")
        Store(file.path).update { d ->
            d.copy(templates = d.templates.map { t -> t.copy(steps = t.steps + Step(5, "Jas aan", 2)) }, settings = Settings(preferDirect = true))
        }
        val reloaded = Store(file.path).data.value
        assertEquals("Jas aan", reloaded.templates[0].steps.last().name)
        assertEquals(true, reloaded.settings.preferDirect)
    }

    @Test fun `bestand van voor v0_10 - de eerste stap krijgt het belletje, een keer`() {
        val file = tmp.root.resolve("optijd.json")
        file.writeText("""{"templates":[{"id":1,"name":"Ochtend","steps":[{"id":1,"name":"Opstaan","minutes":20},{"id":2,"name":"Aankleden","minutes":25}]}],
            "alarm":{"at":"2026-12-22T07:10","destId":1,"arriveBy":"2026-12-22T09:00"},
            "last":{"templateId":1,"steps":[{"id":1,"name":"Opstaan","minutes":20}],"from":{"id":1,"name":"Thuis"},"dest":{"id":1,"name":"School","lat":52.1,"lon":5.1},"arriveBy":"2026-12-22T09:00"}}""")
        val store = Store(file.path)
        assertEquals(listOf(true, false), store.data.value.template!!.steps.map { it.bell })
        assertTrue(store.data.value.last!!.steps[0].bell)
        store.update { d -> d.editTemplate(1) { t -> t.copy(steps = t.steps.map { it.copy(bell = false) }) } }
        assertFalse(Store(file.path).data.value.template!!.steps[0].bell) // zelf uitgezet blijft uit
    }

    @Test fun `stations van v0_6 worden locaties`() {
        val data = load(
            """{"places":[{"id":1,"name":"Thuis","toStationMinutes":10,"travelLabel":"Fietsen",
                "station":{"code":"nl-OpenOV_stoparea:17877","name":"Amersfoort Schothorst","lat":52.17,"lon":5.40}}],
            "destinations":[{"id":1,"name":"School","byTrain":true,"travelMinutes":30,"marginMinutes":5,
                "station":{"code":"x","name":"Utrecht Centraal","lat":52.089,"lon":5.110}}],
            "last":{"templateId":1,"steps":[],"from":{"id":1,"name":"Thuis"},"dest":{"id":1,"name":"School"},"arriveBy":"2026-12-22T09:00"},
            "settings":{"preferDirect":true,"hereExtraMinutes":5}}""",
        )
        val thuis = data.places.single()
        assertEquals(52.17, thuis.lat!!, 0.0)
        assertEquals("Amersfoort Schothorst", thuis.locationLabel)
        assertNull(thuis.station)
        val school = data.destinations.single()
        assertEquals("Utrecht Centraal", school.locationLabel)
        assertEquals(5, school.marginMinutes)
        assertNull(data.last) // made without a destination location: can't be redone
        assertEquals(true, data.settings.preferDirect)
    }

    @Test fun `gegevens van v0_4 laden nog`() {
        val data = load(
            """{"templates":[],"places":[{"id":1,"name":"Thuis","lat":52.15,"lon":5.37,"locationLabel":"Thuis","station":{"code":"","name":"Amersfoort"}}],
            "last":{"templateId":1,"steps":[],"from":{"id":1,"name":"Thuis"},"dest":{"id":1,"name":"School"},
            "arriveBy":"2026-12-22T09:00","trips":[{"depart":"2026-12-22T07:20","arrive":"2026-12-22T08:28"}]},"nsApiKey":""}""",
        )
        assertEquals(52.15, data.places[0].lat!!, 0.0) // own location wins over the old station
        assertNull(data.places[0].station)
        assertNull(data.last)
        assertEquals(Settings(), data.settings)
    }

    @Test fun `recente zoekresultaten - nieuwste eerst, max 8`() {
        var data = AppData()
        (1..10).forEach { data = data.withRecent(Hit("", "Plek $it", "", 52.0, 5.0, HitKind.PLACE)) }
        data = data.withRecent(Hit("", "Plek 5", "", 52.0, 5.0, HitKind.PLACE))
        assertEquals(listOf("Plek 5", "Plek 10", "Plek 9", "Plek 8", "Plek 7", "Plek 6", "Plek 4", "Plek 3"), data.recentHits.map { it.name })
    }

    private val withList = AppData.seed.run {
        copy(last = PlanInput(1, templates[0].steps, places[0], destinations[0], LocalDateTime(2026, 12, 22, 9, 0), minutes = mapOf(1L to 30, 2L to 40), skipped = setOf(3L)))
    }

    @Test fun `sjabloon aanpassen werkt meteen door in het lijstje`() {
        val d = withList.editTemplate(1) { t -> t.copy(steps = t.steps.dropLast(1).map { if (it.id == 1L) it.copy(minutes = 21) else it }) }
        assertEquals(listOf(21, 25, 10), d.templates[0].steps.map { it.minutes })
        assertEquals(d.templates[0].steps, d.last!!.steps)
        assertEquals(mapOf(2L to 40), d.last.minutes) // the step you just changed takes the routine's minutes
        assertEquals(setOf(3L), d.last.skipped)
    }

    @Test fun `nieuw sjabloon is een kopie en wisselen past het lijstje aan`() {
        assertEquals("Ochtend 2", withList.copyName("Ochtend"))
        val d = withList.copyTemplate("Ochtend 2")
        val copy = d.template!!
        assertEquals("Ochtend 2", copy.name)
        assertEquals(withList.templates[0].steps.map { it.name }, copy.steps.map { it.name })
        assertTrue(copy.steps.none { s -> withList.templates[0].steps.any { it.id == s.id } })
        assertEquals(copy.id, d.last!!.templateId)
        assertEquals("Ochtend 3", d.copyName("Ochtend 2"))

        val back = d.useTemplate(1)
        assertEquals(1L, back.template!!.id)
        assertEquals(1L, back.last!!.templateId)
        assertEquals(emptyMap<Long, Int>(), back.last.minutes)
        assertEquals(copy.id, back.withoutTemplate(1).last!!.templateId) // deleting the one in use switches to the next
    }

    @Test fun `instellingen werken meteen, ook in het huidige lijstje`() {
        val picked = withList.withSettings(withList.settings).editLast { it.copy(pick = 2) }
        val heavier = picked.withSettings(picked.settings.copy(ownWeight = 200, extraMinutes = 5))
        assertEquals(200, heavier.last!!.weight)
        assertEquals(5, heavier.last.extra)
        assertNull(heavier.last.pick) // regels anders: terug naar het voorstel
        val experiment = picked.withSettings(picked.settings.copy(moreChoices = true))
        assertEquals(2, experiment.last!!.pick) // alleen de pijltjes veranderen: je keuze blijft
        assertTrue(experiment.settings.moreChoices)
    }

    @Test fun `meer reizen komen erbij, je eigen keuze blijft staan`() {
        fun trip(h: Int) = LocalDateTime(2026, 12, 22, h, 0).let { Trip(it, it.plusMinutes(30)) }
        val first = withList.last!!.copy(trips = listOf(trip(7), trip(8)))
        val d = withList.copy(last = first.copy(pick = 1)).withMoreTrips(first, listOf(trip(6), trip(7), trip(8), trip(9)))
        assertEquals(4, d.last!!.trips.size)
        assertEquals(trip(8), d.last.trips[d.last.pick!!])
        assertEquals(setOf(3L), d.last.skipped)
        assertNull(withList.copy(last = first).withMoreTrips(first, listOf(trip(6))).last!!.pick)
        // Intussen een andere bus gekozen: die reis is nieuw, en blijft ook staan.
        val bus = withList.copy(last = first.withBus(trip(8), trip(5))).withMoreTrips(first, listOf(trip(6), trip(7), trip(8), trip(9))).last!!
        assertEquals(listOf(trip(5), trip(8)), listOf(bus.trips[bus.pick!!], bus.trips[bus.held!!]))
        assertEquals(5, bus.trips.size)
        assertNull(bus.unpicked().held)
        val other = withList.copy(last = first.copy(arriveBy = first.arriveBy.plusDays(1))) // intussen een ander lijstje gemaakt
        assertEquals(other, other.withMoreTrips(first, listOf(trip(6))))
    }

    @Test fun `welkomscherm zet de locatie in Thuis`() {
        assertTrue(AppData.seed.needsHome)
        val d = AppData.seed.withHome(52.087, 5.177, "Voorbeeldstraat 1, Utrecht", By.WALK)
        val thuis = d.places.single()
        assertEquals("Thuis", thuis.name)
        assertEquals("Voorbeeldstraat 1, Utrecht", thuis.locationLabel)
        assertEquals(By.WALK, thuis.by)
        assertFalse(d.needsHome)
    }

    @Test fun `fiets, lopen of bus - ook uit een bestand van voor v0_14`() {
        fun by(field: String) = load("""{"places":[{"id":1,"name":"Thuis"$field}]}""").places.single().by
        assertEquals(listOf(By.BIKE, By.BIKE, By.WALK, By.BUS), listOf("", ""","bike":true""", ""","bike":false""", ""","bike":"bus"""").map(::by))
        for (way in By.entries) {
            val file = tmp.root.resolve("$way.json")
            Store(file.path).update { it.withHome(52.0, 5.0, "Adres", way).copy(settings = Settings(hereBy = way)) }
            assertEquals(way to way, Store(file.path).data.value.run { places.single().by to settings.hereBy })
        }
    }

    @Test fun `kapot bestand valt terug op standaard`() {
        assertEquals(AppData.seed, load("{kapot"))
    }

    @Test fun `kapot bestand - reservekopie komt terug en het kapotte bestand blijft bewaard`() {
        val file = tmp.root.resolve("optijd.json")
        assertNull(Store(file.path).problem) // eerste start: niets aan de hand
        Store(file.path).update { it.copyTemplate("Middag") }
        val good = Store(file.path).also { assertNull(it.problem) }.data.value // deze start maakt de kopie

        file.writeText("{kapot")
        val store = Store(file.path)
        assertEquals(LoadProblem.RESTORED, store.problem)
        assertEquals(good, store.data.value)
        assertEquals("{kapot", tmp.root.resolve("optijd.json.kapot").readText())

        val next = Store(file.path) // volgende keer is alles weer gewoon
        assertNull(next.problem)
        assertEquals(good, next.data.value)
    }

    @Test fun `kapot bestand zonder kopie - opnieuw beginnen, maar het oude blijft bewaard`() {
        val file = tmp.root.resolve("optijd.json").apply { writeText("") }
        assertEquals(LoadProblem.LOST, Store(file.path).problem)
        assertTrue(tmp.root.resolve("optijd.json.kapot").exists())
        assertNull(Store(file.path).problem)
    }

    @Test fun `elke week - bewaren, aanpassen en stoppen`() {
        val list = withList.last!!
        val d = withList.withRepeat(list, setOf(1, 3))
        assertEquals("09:00", d.repeats.single().time)
        assertEquals(setOf(1, 3), d.repeatOf(list)!!.days)
        assertEquals(setOf(5), d.withRepeat(list, setOf(5)).repeats.single().days)
        assertTrue(d.withRepeat(list, emptySet()).repeats.isEmpty())
        val here = list.copy(from = list.from.copy(id = app.optijd.model.Place.HERE, lat = 52.0, lon = 5.0))
        assertNull(withList.withRepeat(here, setOf(1)).repeats.single().from.spot) // Hier = waar je dan bent
    }

    @Test fun `trein, auto of fiets - ook uit een bestand van voor v0_18`() {
        fun how(settings: String) = tmp.newFile().run { writeText("""{"settings":{$settings}}"""); Store(path).data.value.settings }
        assertEquals(listOf(Travel.TRAIN, Travel.TRAIN, Travel.CAR, Travel.BIKE), listOf("", """"car":false""", """"car":true""", """"car":"bike"""").map { how(it).travel })
        assertEquals(Bike(false, 18), how("").bike())
        assertEquals(Bike(true, 27), how(""""electric":true,"electricSpeed":27""").bike())
        for (t in Travel.entries) {
            val file = tmp.newFolder().resolve("optijd.json").path
            Store(file).update { it.copy(settings = it.settings.copy(travel = t, bikeSpeed = 21)) }
            assertEquals(t to 21, Store(file).data.value.settings.run { travel to bikeSpeed })
        }
        val old = """{"id":1,"dest":{"id":1,"name":"School"},"from":{"id":1,"name":"Thuis"},"time":"09:00","days":[1],"templateId":1,"bike":true,"car":true}"""
        assertEquals(Travel.CAR, Json.decodeFromString<Repeat>(old).travel)
    }

    @Test fun `elke week op de fiets - onthoudt welke fiets`() {
        val ride = Trip(withList.last!!.arriveBy.plusMinutes(-35), withList.last!!.arriveBy, bike = BikeInfo(30, 5, 9_200, true, 24, 52.0, 5.0))
        val list = withList.last!!.copy(trips = listOf(ride))
        val again = withList.withRepeat(list, setOf(1)).repeats.single()
        assertEquals(Travel.BIKE to true, again.travel to again.electric)
        assertEquals(again, Json.decodeFromString<Repeat>(Json.encodeToString(again)))
        assertEquals(Travel.TRAIN to false, withList.withRepeat(withList.last!!, setOf(1)).repeats.single().run { travel to electric })
    }

    @Test fun `los adres - kiezen zonder opslaan`() {
        val id = Store.looseId(52.37, 4.89)
        assertEquals(id, Store.looseId(52.370000001, 4.89))
        val d = AppData.seed.copy(loose = app.optijd.model.Destination(id, "Kalverstraat 1", 52.37, 4.89))
        assertEquals("Kalverstraat 1", d.destination(id)!!.name)
        assertEquals(1, d.destinations.size)
        assertEquals("Kapper", d.withDestination(d.loose!!.copy(name = "Kapper")).destination(id)!!.name) // bewaard wint
    }
}
