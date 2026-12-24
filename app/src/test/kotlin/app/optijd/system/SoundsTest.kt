package app.optijd.system

import app.optijd.data.Tone
import org.junit.Assert.assertEquals
import org.junit.Test

class SoundsTest {
    private fun tones(vararg ms: Long) = ms.map { Tone("uri$it", "$it") to it }
    private fun names(vararg ms: Long) = short(tones(*ms)).map { it.name }

    @Test fun `alleen korte tonen`() =
        assertEquals((100L..900L step 100).map { "$it" } + "1500", names(4000, 1501, 1500, *(100L..900L step 100).toList().toLongArray()))

    @Test fun `bijna geen korte tonen - dan de kortste`() =
        assertEquals(listOf("500", "2000", "2100", "2200", "2300", "2400", "2500", "2600"), names(9000, 2600, 2500, 2400, 2300, 2200, 2100, 2000, 500, Long.MAX_VALUE))
}
