package app.optijd.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FrameTest {
    private val screen = Size(1080f, 2400f)

    @Test fun `je foto vult altijd het hele scherm, hoe je ook schuift en zoomt`() {
        val random = Random(1)
        for (photo in listOf(Size(4000f, 3000f), Size(3000f, 4000f), Size(1080f, 2400f), Size(4096f, 300f), Size(200f, 4096f), Size(50f, 50f))) {
            var f = Framed(photo, screen)
            repeat(400) {
                f = f.move(Offset(random.nextFloat() * 1080, random.nextFloat() * 2400), Offset(random.nextFloat() * 800 - 400, random.nextFloat() * 800 - 400), 0.6f + random.nextFloat())
                assertTrue("$f", f.zoom in 1f..Framed.MOST)
                f.place.run { assertTrue("$this", left <= 0.5f && top <= 0.5f && right >= 1079.5f && bottom >= 2399.5f) }
                f.part.run {
                    assertTrue("$this", left >= -0.5f && top >= -0.5f && right <= photo.width + 0.5f && bottom <= photo.height + 0.5f)
                    assertEquals(1080f / 2400f, width / height, 0.001f) // nooit uitgerekt
                }
            }
        }
    }

    @Test fun `wat onder je vingers ligt, blijft daar liggen als je zoomt`() {
        val begin = Framed(Size(4000f, 3000f), screen)
        val at = Offset(400f, 900f)
        fun Framed.under() = part.run { Offset(left + at.x / screen.width * width, top + at.y / screen.height * height) }
        val next = begin.move(at, Offset.Zero, 2f)
        assertEquals(2f, next.zoom)
        assertEquals(begin.under().x, next.under().x, 0.5f)
        assertEquals(begin.under().y, next.under().y, 0.5f)
        assertEquals(begin.zoom, next.move(at, Offset.Zero, 0.1f).zoom)
    }

    @Test fun `draai je de telefoon, dan vult hij ook het liggende scherm`() {
        val wide = Framed(Size(3000f, 4000f), screen).move(Offset.Zero, Offset(90f, 90f), 3f).on(Size(2400f, 1080f))
        wide.place.run { assertTrue(left <= 0.5f && top <= 0.5f && right >= 2399.5f && bottom >= 1079.5f) }
    }

    @Test fun `minuten gaan per vijf, en een los getal rondt af`() {
        assertEquals(listOf(5, 10, 10, 15), listOf(0, 5, 7, 10).map { it.up(5) })
        assertEquals(listOf(0, 0, 5, 5, 10), listOf(0, 5, 7, 10, 11).map { it.down(5) })
        assertEquals(listOf(4, 2), listOf(3.up(1), 3.down(1)))
    }
}
