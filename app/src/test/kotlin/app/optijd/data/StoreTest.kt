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
            d.copy(templates = d.templates.map { t -> t.copy(steps = t.steps + Step(5, "Jas aan", 2)) }, nsApiKey = "abc")
        }
        val reloaded = Store(file).data.value
        assertEquals("Jas aan", reloaded.templates[0].steps.last().name)
        assertEquals("abc", reloaded.nsApiKey)
    }

    @Test fun `kapot bestand valt terug op standaard`() {
        val file = tmp.root.resolve("optijd.json").apply { writeText("{kapot") }
        assertEquals(AppData.seed, Store(file).data.value)
    }
}
