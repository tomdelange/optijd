package app.optijd.data

import app.optijd.model.Step
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class StoreTest {
    @get:Rule val tmp = TemporaryFolder()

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

    @Test fun `gegevens van v0_4 laden nog`() {
        val old = """{"templates":[],"places":[{"id":1,"name":"Thuis","station":{"code":"","name":"Amersfoort"}}],
            "last":{"templateId":1,"steps":[],"from":{"id":1,"name":"Thuis"},"dest":{"id":1,"name":"School"},
            "arriveBy":"2026-12-22T09:00","trips":[{"depart":"2026-12-22T07:20","arrive":"2026-12-22T08:28"}]},"nsApiKey":""}"""
        val data = Store(tmp.root.resolve("optijd.json").apply { writeText(old) }).data.value
        assertEquals(false, data.places[0].station!!.picked) // typed by hand: must be picked from the list again
        assertEquals(emptyList<Any>(), data.last!!.trips[0].rides)
        assertEquals(Settings(), data.settings)
    }

    @Test fun `kapot bestand valt terug op standaard`() {
        val file = tmp.root.resolve("optijd.json").apply { writeText("{kapot") }
        assertEquals(AppData.seed, Store(file).data.value)
    }
}
