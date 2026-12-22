package app.optijd.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PaceTest {
    private var time = 0L

    @Test fun `budget - je lijstje mag altijd, extra vragen laten ruimte over`() {
        val b = Budget(size = 11, refill = 3000) { time }
        repeat(5) { assertNull(b.tryTake(0)) } // 6 over
        repeat(2) { assertNull(b.tryTake(4)) } // 4 over
        assertEquals(3001L, b.tryTake(4))
        repeat(9) { assertNull(b.tryTake(0)) } // nooit wachten, ook niet onder nul
        time += 5 * 3000 // weer 5
        assertNull(b.tryTake(4))
        assertEquals(3001L, b.tryTake(4))
    }

    @Test fun `antwoord onthouden tot het te oud is`() {
        val a = Answers(1000) { time }
        a.keep("x", "1")
        time = 999
        assertEquals("1", a.find("x"))
        time = 1000
        assertNull(a.find("x"))
    }
}
