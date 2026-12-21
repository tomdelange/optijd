package app.optijd.data

import app.optijd.model.Hit
import app.optijd.model.HitKind
import app.optijd.model.Step
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class StoreTest {
    @get:Rule val tmp = TemporaryFolder()
    private fun load(json: String) = Store(tmp.root.resolve("optijd.json").apply { writeText(json) }).data.value

    @Test fun `eerste start geeft je papieren lijstje als sjabloon`() {
        val store = Store(tmp.root.resolve("optijd.json"))
        assertEquals(listOf("Opstaan", "Aankleden", "Tanden / WC", "Naar beneden"), store.data.value.templates[0].steps.map { it.name })
    }

    @Test fun `wijzigingen overleven een herstart`() {
        val file = tmp.root.resolve("optijd.json")
        Store(file).update { d ->
            d.copy(templates = d.templates.map { t -> t.copy(steps = t.steps + Step(5, "Jas aan", 2)) }, settings = Settings(preferDirect = true))
        }
        val reloaded = Store(file).data.value
        assertEquals("Jas aan", reloaded.templates[0].steps.last().name)
        assertEquals(true, reloaded.settings.preferDirect)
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

    @Test fun `kapot bestand valt terug op standaard`() {
        assertEquals(AppData.seed, load("{kapot"))
    }
}
