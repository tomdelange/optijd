package app.optijd.engine

import app.optijd.data.AlarmStore
import app.optijd.model.AlarmSet
import app.optijd.model.Destination
import app.optijd.model.Place
import app.optijd.model.PlanInput
import app.optijd.model.Step
import app.optijd.model.Template
import app.optijd.model.Trip
import app.optijd.time.minusMinutes
import app.optijd.time.plusSeconds
import java.io.File
import kotlinx.datetime.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AlarmsTest {
    private fun at(hour: Int, minute: Int = 0, day: Int = 23) = LocalDateTime(2026, 12, day, hour, minute)
    private val evening = at(21, day = 22)

    // 1 uur van opstaan tot weg; 2 extra wekkers, steeds 10 min later; ook een belletje bij Tanden.
    private val steps = listOf(Step(1, "Opstaan", 20, true, listOf(10, 20)), Step(2, "Aankleden", 30), Step(3, "Tanden", 10, true))
    private fun list(leave: LocalDateTime, by: LocalDateTime = at(9)) =
        PlanInput(1, steps, Place(1, "Thuis"), Destination(1, "School"), by, listOf(Trip(leave, by)))
    private fun plan(leave: LocalDateTime) = list(leave).compute()!!
    private fun AlarmSet.times() = rings.map { "%02d:%02d".format(it.at.hour, it.at.minute) }
    private val usual = list(at(8, 10))
    private val on = alarmsFor(usual, usual.compute()!!, evening)!!

    @Test fun `belletjes en extra wekkers uit het sjabloon`() {
        assertEquals(listOf("07:10", "07:20", "07:30", "08:00"), on.times())
        assertEquals(listOf("Opstaan", "Opstaan", "Opstaan", "Tanden"), on.rings.map { it.label })
        assertEquals(listOf("08:00"), alarmsFor(usual, usual.compute()!!, at(7, 40))!!.times()) // de rest is geweest
        assertNull(alarmsFor(usual, usual.compute()!!, at(8, 10)))
        assertEquals(at(8, 10), usual.compute()!!.items[3].time) // extra wekkers kosten geen tijd
    }

    @Test fun `opstaan overslaan - de eerste stap die overblijft maakt je wakker`() {
        assertEquals(listOf(at(7, 30), at(8)), usual.copy(skipped = setOf(1)).compute()!!.rings().map { it.at })
        assertEquals(listOf(at(7, 10), at(7, 20), at(7, 30)), usual.copy(skipped = setOf(3)).compute()!!.rings().map { it.at.minusMinutes(10) })
    }

    @Test fun `zelf een andere trein kiezen - wekkers gaan mee, ook later`() {
        assertEquals(listOf("06:40", "06:50", "07:00", "07:30"), on.follow(plan(at(7, 40)), evening).times())
        assertEquals(listOf("07:40", "07:50", "08:00", "08:30"), on.follow(plan(at(8, 40)), evening).times())
    }

    @Test fun `trein valt uit - wekkers alleen eerder, nooit later`() {
        assertEquals(listOf("06:40", "06:50", "07:00", "07:30"), on.earlier(plan(at(7, 40)), evening).times())
        assertEquals(on.rings, on.earlier(plan(at(8, 40)), evening).rings)
        assertEquals(on, on.earlier(plan(at(8, 10)), at(7, 5))) // niets veranderd
        assertEquals(" Je wekker gaat nu om 06:40.", alarmNews(on, on.earlier(plan(at(7, 40)), evening), plan(at(7, 40)), evening))
        assertEquals(" Je wekker blijft op 07:10.", alarmNews(on, on, plan(at(8, 40)), evening))
        assertEquals("", alarmNews(on, on, plan(at(8, 10)), evening))
    }

    @Test fun `had je al op moeten zijn, dan gaat hij meteen`() {
        val now = at(6, 45).plusSeconds(20)
        val new = on.earlier(plan(at(7, 30)), now) // opstaan had om 06:30 gemoeten
        assertEquals(listOf("06:46", "06:56", "07:06", "07:20"), new.times())
        assertEquals(new, new.earlier(plan(at(7, 30)), now.plusSeconds(30))) // en schuift daarna niet door
    }

    @Test fun `stop, en ik ben wakker`() {
        val now = at(7, 10)
        val (set, ring) = listOf(on).due(now)!!
        assertEquals("1+0", ring.id)
        val stopped = listOf(on).rang(now)
        assertEquals(listOf("07:20", "07:30", "08:00"), stopped.single().times())
        assertEquals(at(7, 20), stopped.next(now).first())
        val awake = stopped.awake(set, ring.step)
        assertEquals(listOf("08:00"), awake.single().times()) // Tanden gaat nog wel

        // Iets aan de lijst veranderen maakt ze niet weer wakker, een veel latere trein kiezen wel.
        assertEquals(listOf("08:05"), awake.single().follow(plan(at(8, 15)), at(7, 11)).times())
        assertEquals(listOf("07:40", "07:50", "08:00", "08:30"), awake.single().follow(plan(at(8, 40)), at(7, 11)).times())
    }

    @Test fun `Android krijgt alle wekkers tegelijk, elk moment een keer`() {
        assertEquals(listOf(at(7, 10), at(7, 20), at(7, 30), at(8)), listOf(on, on.copy(destId = 2)).next(evening))
        assertEquals(listOf(at(7, 20), at(7, 30), at(8)), listOf(on).rang(at(7, 10)).next(at(7, 10)))
        assertEquals(on.chimes.map { it.at }, listOf(on).nextChimes(evening))
    }

    @Test fun `losse wekker toevoegen terwijl er een andere planning staat - de wekkers van morgen krijgen hem ook`() {
        val old = Template(1, "Ochtend", steps)
        val extra = old.copy(steps = steps.map { if (it.id == 1L) it.copy(extra = it.extra + 25) else it })
        val new = on.follow(old, extra, evening)
        assertEquals(listOf("07:10", "07:20", "07:30", "07:35", "08:00"), new.times())
        assertEquals(on.chimes, new.chimes)
        assertEquals(new.rings, on.follow(usual.copy(steps = extra.steps).compute()!!, evening).rings) // hetzelfde als met de planning op het scherm
        assertEquals(on, on.follow(old.copy(id = 9), extra.copy(id = 9), evening)) // ander sjabloon
        assertEquals(on.copy(basis = null), on.copy(basis = null).follow(old, extra, evening)) // wekkers van voor v0.14

        // Wat je voor die ene keer had aangepast blijft, tot je diezelfde stap in het sjabloon verandert.
        val once = usual.copy(minutes = mapOf(2L to 40), skipped = setOf(3))
        val set = alarmsFor(once, once.compute()!!, evening)!!
        assertEquals(listOf("07:10", "07:20", "07:30"), set.times())
        assertEquals(listOf("07:10", "07:20", "07:30", "07:35"), set.follow(old, extra, evening).times())
        val quick = old.copy(steps = steps.map { if (it.id == 2L) it.copy(minutes = 10) else it })
        assertEquals(listOf("07:40", "07:50", "08:00"), set.follow(old, quick, evening).times())
        // De trein ging intussen eerder: daar blijft het bij.
        assertEquals(listOf("06:40", "06:50", "07:00", "07:05", "07:30"), on.earlier(plan(at(7, 40)), evening).follow(old, extra, evening).times())
        assertEquals(on.basis, on.earlier(plan(at(8, 40)), evening).basis)
    }

    @Test fun `telefoon stond uit - tot een kwartier later gaat hij alsnog`() {
        assertEquals("1+10", listOf(on).due(at(7, 25))!!.second.id)
        assertEquals(at(7, 10), listOf(on).next(at(7, 15)).first())
        assertEquals(at(8), listOf(on).next(at(7, 50)).first())
        assertNull(listOf(on).due(at(7, 55)))
        assertNull(listOf(on).due(at(7, 9)))
    }

    @Test fun `ander lijstje`() {
        val later = list(at(9, 10), at(10))
        assertTrue(on.belongsTo(usual) && !on.belongsTo(later) && on.replacedBy(later))
        val new = alarmsFor(later, later.compute()!!, evening)!!
        assertEquals(listOf(new), listOf(on).with(new)) // zelfde plek, zelfde dag: in plaats van
        val sport = new.copy(destId = 2)
        assertEquals(listOf(on, sport), listOf(sport).with(on))
        assertEquals(listOf(2L), listOf(on, sport).rang(at(9, 30)).clean(at(9, 30)).map { it.destId }) // School van 09:00 is voorbij
        assertTrue(listOf(on).rang(at(9, 1)).clean(at(9, 1)).isEmpty())
    }

    private fun AlarmSet.dings() = ownChimes().map { "%02d:%02d %s".format(it.at.hour, it.at.minute, it.label) }

    @Test fun `seintjes bij tussenstappen en vertrekken`() {
        // Niet bij opstaan, niet bij Tanden (die heeft zelf een wekker), wel als je weg moet, niet onderweg of bij aankomst.
        assertEquals(listOf("07:30 Aankleden", "08:10 Fietsen naar School"), on.copy(rings = emptyList()).dings())
        assertEquals(listOf("08:10 Fietsen naar School"), on.dings()) // om 07:30 gaat al een extra wekker
        val awake = listOf(on).rang(at(7, 10)).awake(on, 1).single()
        assertEquals(listOf("07:30 Aankleden", "08:10 Fietsen naar School"), awake.dings()) // die gaat niet meer: dan toch een seintje
        assertNull(alarmsFor(usual, usual.compute()!!, at(8, 30)))
        assertTrue(!on.copy(rings = emptyList()).active(chimes = false) && on.copy(rings = emptyList()).active(chimes = true))
    }

    @Test fun `seintjes gaan een keer, en volgen altijd het lijstje`() {
        val set = listOf(on.copy(rings = emptyList()))
        assertEquals(at(7, 30), set.nextChimes(evening).first())
        assertNull(set.dueChime(at(7, 29)))
        assertEquals("Aankleden", set.dueChime(at(7, 30))!!.second.label)
        assertNull(set.dueChime(at(7, 33))) // te laat om nog iets aan te hebben
        val after = set.chimed(at(7, 30)).single()
        assertEquals(at(8, 10), listOf(after).nextChimes(at(7, 30)).first())
        val now = at(7, 30).plusSeconds(20)
        assertEquals(after, after.earlier(plan(at(8, 10)), now)) // de trein bekijken geeft hem niet nog een keer
        assertEquals(listOf(at(8, 40)), after.earlier(plan(at(8, 40)), at(8, 5)).chimes.map { it.at }) // trein later: seintje ook
        assertEquals(on.chimes, on.earlier(plan(at(8, 10)), now).chimes) // net op dit moment: raakt niet kwijt
    }

    @Test fun `wekkers bewaren, en een kapot bestand is geen ramp`() {
        val file = File.createTempFile("wekkers", ".json").apply { deleteOnExit() }
        assertTrue(AlarmStore(file.path).data.value.isEmpty()) // leeg = kapot
        AlarmStore(file.path).update { it + on }
        assertEquals(listOf(on), AlarmStore(file.path).data.value)
    }
}
