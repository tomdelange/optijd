package app.optijd.engine

import app.optijd.model.AlarmSet
import app.optijd.model.Destination
import app.optijd.model.Place
import app.optijd.model.PlanInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class AlarmsTest {
    private fun at(day: Int, hour: Int, minute: Int = 0) = LocalDateTime.of(2026, 12, day, hour, minute)

    @Test fun `wekker kan hooguit 24 uur vooruit`() {
        val wednesday = at(23, 7, 10)
        assertEquals(AlarmCheck.TOO_EARLY, checkAlarm(wednesday, at(21, 20))) // maandagavond: zou dinsdag afgaan
        assertEquals(AlarmCheck.TOO_EARLY, checkAlarm(wednesday, at(22, 7, 9)))
        assertEquals(AlarmCheck.OK, checkAlarm(wednesday, at(22, 7, 10)))
        assertEquals(AlarmCheck.OK, checkAlarm(wednesday, at(22, 21)))
        assertEquals(AlarmCheck.PAST, checkAlarm(wednesday, wednesday))
    }

    @Test fun `waarschuwing als het lijstje na de wekker verandert`() {
        val school = Destination(1, "School")
        val list = PlanInput(1, emptyList(), Place(1, "Thuis"), school, at(23, 9))
        val alarm = AlarmSet(at(23, 7, 10), 1, at(23, 9))
        val evening = at(22, 21)
        assertFalse(alarm.outdated(list, at(23, 7, 10), evening))
        assertTrue(alarm.outdated(list, at(23, 6, 50), evening)) // eerdere trein gekozen
        assertTrue(alarm.outdated(list.copy(arriveBy = at(23, 10)), at(23, 8, 10), evening)) // nieuw lijstje, zelfde dag
        assertFalse(alarm.outdated(list.copy(arriveBy = at(24, 9)), at(24, 7), evening)) // andere dag
        assertFalse(alarm.outdated(list.copy(dest = Destination(2, "Sport")), at(23, 6, 50), evening)) // andere bestemming
        assertFalse(alarm.outdated(list, at(23, 6, 50), at(23, 7, 10))) // al afgegaan
    }
}
