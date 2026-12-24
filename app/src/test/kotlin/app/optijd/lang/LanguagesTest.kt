package app.optijd.lang

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LanguagesTest {
    private val ways = Way.entries
    private val others = Language.entries - Language.NL

    @Test fun `de taal van de telefoon, tenzij je zelf kiest`() {
        assertEquals(Language.NL, Language.pick(null, listOf("nl", "en")))
        assertEquals(Language.DE, Language.pick(null, listOf("ja", "de"))) // de eerste die we hebben
        assertEquals(Language.EN, Language.pick(null, listOf("ja")))
        assertEquals(Language.EN, Language.pick(null, emptyList()))
        assertEquals(Language.PL, Language.pick("pl", listOf("nl")))
        assertEquals(Language.NL, Language.pick("weg", listOf("nl"))) // onleesbare keuze
    }

    /** Every fixed text of [t] by name. */
    private fun fixed(t: Texts) = Texts::class.java.methods.filter { it.returnType == String::class.java && it.parameterCount == 0 }.associate { it.name to it.invoke(t) as String }

    @Test fun `geen lege of vergeten teksten`() {
        val nl = fixed(Dutch)
        assertTrue(nl.size > 150)
        for (l in Language.entries) assertEquals("$l", emptySet<String>(), fixed(l.texts).filterValues { it.isBlank() || it != it.trim() }.keys)
        // A long text that is the same as the Dutch one was copied, not translated.
        for (l in others) assertEquals("$l", emptyMap<String, String>(), fixed(l.texts).filter { (k, v) -> v.length > 20 && v == nl[k] })
    }

    @Test fun `elke taal noemt de naam van een plek die we niet kennen precies zo`() {
        for (l in Language.entries) {
            assertTrue("$l", "Sanne" in l.texts.youAreAt("Sanne"))
            for (w in ways) {
                assertTrue("$l", l.texts.go(w, "Alkmaar Noord").endsWith("Alkmaar Noord"))
                assertTrue("$l", l.texts.go(w, "Thuis") == l.texts.go(w, l.texts.home) && "Thuis" !in l.texts.go(w, "Thuis"))
            }
        }
    }

    @Test fun `zinnen met bekende plekken`() {
        assertEquals("Cycle home", English.go(Way.CYCLE, "Home"))
        assertEquals("You are at school", English.youAreAt("School"))
        assertEquals("Zu Fuß zur Schule", German.go(Way.WALK, "Schule"))
        assertEquals("Mit dem Rad bis Alkmaar Noord", German.go(Way.CYCLE, "Alkmaar Noord"))
        assertEquals("À pied jusqu'à l'école", French.go(Way.WALK, "École"))
        assertEquals("En coche al trabajo", Spanish.go(Way.DRIVE, "Trabajo"))
        assertEquals("Rowerem do szkoły", Polish.go(Way.CYCLE, "Szkoła"))
        assertEquals("Pieszo: Alkmaar Noord", Polish.go(Way.WALK, "Alkmaar Noord"))
    }

    @Test fun `meervoud, ook de drie Poolse vormen`() {
        assertEquals(listOf("1 alarm", "2 alarmy", "5 alarmów", "12 alarmów", "22 alarmy"), listOf(1, 2, 5, 12, 22).map(Polish::alarms))
        assertEquals(listOf("bez przesiadek", "1 przesiadka", "3 przesiadki"), listOf(0, 1, 3).map(Polish::transfers))
        assertEquals(listOf("1 Wecker", "3 Wecker"), listOf(1, 3).map(German::alarms))
        assertEquals(listOf("1 reminder", "2 reminders"), listOf(1, 2).map(English::reminders))
        assertEquals("1 herinnering", Dutch.reminders(1))
        assertEquals("07:10, 07:20 und 07:30", German.and(listOf("07:10", "07:20", "07:30")))
        assertEquals("07:10", French.and(listOf("07:10")))
        assertEquals("", French.and(emptyList()))
    }
}
