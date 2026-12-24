package app.optijd.ui.look

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import app.optijd.engine.Planner
import app.optijd.model.Destination
import app.optijd.model.Step
import app.optijd.model.Trip
import app.optijd.ui.Ic
import java.io.File
import java.time.LocalDateTime
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LookTest {
    @Test fun `je keuze wordt bewaard en teruggelezen`() {
        for (look in Look.entries) for (biome in Biome.entries) for (shuffle in listOf(true, false)) {
            val choice = LookChoice(look, biome, shuffle)
            assertEquals(choice, LookChoice.decode(choice.encode()))
        }
        assertEquals(LookChoice(), LookChoice.decode("")) // leeg of van een andere versie: Standaard
        assertEquals(LookChoice(), LookChoice.decode("hologram maan"))
    }

    @Test fun `afwisselen - elke keer een ander gebied, en alleen bij Natuur`() {
        val random = Random(1)
        var now = LookChoice(Look.NATURE, Biome.OCEAN, shuffle = true)
        val seen = mutableSetOf<Biome>()
        repeat(200) {
            val next = now.next(random)
            assertTrue(next.biome != now.biome && next.look == Look.NATURE && next.shuffle)
            seen += next.biome
            now = next
        }
        assertEquals(Biome.entries.toSet(), seen)
        for (still in listOf(LookChoice(Look.NATURE, Biome.OCEAN), LookChoice(Look.RETRO, Biome.OCEAN, shuffle = true))) assertEquals(still, still.next(random))
    }

    @Test fun `elke stijl heeft alle iconen`() {
        val icons = Glyphs.parseIcons(File("src/main/res/raw/icons.txt").readLines())
        val names = Ic::class.java.methods.filter { it.returnType == ImageVector::class.java }.map { it.name.removePrefix("get") }
        assertTrue(names.size >= 30)
        for (set in "rmpsf") for (name in names) assertTrue("$set $name", !icons["$set $name"].isNullOrBlank())
    }

    @Test fun `elk dier dat ergens loopt, bestaat`() {
        val animals = Glyphs.parseAnimals(File("src/main/res/raw/animals.txt").readLines())
        val code = File("src/main/kotlin/app/optijd/ui/look/Lands.kt").readText()
        val used = animals.keys.filter { "\"$it\"" in code }
        assertEquals(animals.keys, used.toSet()) // en geen dieren die alleen ruimte innemen
        val asked = Regex("""(?:walk|visit|sit|float|animal)\("(\w+)"""").findAll(code).map { it.groupValues[1] }.toSet()
        assertEquals(emptySet<String>(), asked - animals.keys)
        assertTrue(animals.values.all { it.width > 50 })
    }

    /** Hoe goed je [this] op [back] ziet: 4,5 is de grens voor gewone tekst (WCAG AA), 21 is zwart op wit. */
    private fun Color.on(back: Color): Float {
        val a = compositeOver(back).luminance() + 0.05f
        val b = back.luminance() + 0.05f
        return maxOf(a, b) / minOf(a, b)
    }

    private val dull = mutableListOf<String>()

    private fun readable(name: String, c: ColorScheme, warning: Color) {
        fun check(what: String, front: Color, back: Color, least: Float) = front.on(back).let { if (it < least) dull += "$name: $what $it" }
        for (back in listOf(c.surfaceContainer, c.surface)) {
            check("tekst", c.onSurface, back, 7f)
            check("kleine tekst", c.onSurfaceVariant, back, 4.5f)
            check("kleur", c.primary, back, 4.5f)
            check("te laat", c.error, back, 4.5f)
            check("krap", warning, back, 4.5f)
        }
        check("knop", c.onPrimary, c.primary, 4.5f)
        check("melding", c.inverseOnSurface, c.inverseSurface, 7f)
        check("knop in melding", c.inversePrimary, c.inverseSurface, 4.5f)
        check("gekozen", c.onSecondaryContainer, c.secondaryContainer, 4.5f)
    }

    @Test fun `alle tekst is goed te lezen`() {
        // Minimalistisch neemt de kleur van je achtergrond over: donkere tinten overdag, lichte 's avonds, zoals Android ze geeft
        val day = listOf(0xFF4B5C92, 0xFF8B4A62, 0xFF4C662B, 0xFF904A43, 0xFF6D5E0F).map { Minimal(false, Color(it)) }
        val night = listOf(0xFFB4C5FF, 0xFFFFB1C8, 0xFFB1D18A, 0xFFFFB4AB, 0xFFDBC66E).map { Minimal(true, Color(it)) }
        val styles = listOf(Modern(true), Modern(false), Retro(), Cyber()) + day + night
        for (s in styles) readable("${s::class.simpleName} ${if (s.dark) "donker" else "licht"}", s.colors, s.warning)
        for (b in Biome.entries) for (dark in listOf(true, false)) landOf(b, dark).let { readable("$b ${if (dark) "donker" else "licht"}", it.colors.run { copy(surface = surfaceContainer) }, it.warning) }
        assertEquals(emptyList<String>(), dull)
    }

    @Test fun `de lijn van je dag - elke stap op zijn plek`() {
        val begin = LocalDateTime.of(2026, 9, 7, 7, 0)
        val steps = listOf(Step(1, "Opstaan", 30), Step(2, "Tanden", 10))
        val trip = Trip(begin.plusMinutes(40), begin.plusMinutes(80))
        val track = Track(Planner.plan(steps, Destination(1, "School", 52.0, 4.0), begin.plusMinutes(80), listOf(trip))!!)
        assertEquals(0f, track.marks.first())
        assertEquals(1f, track.marks.last())
        assertEquals(track.marks.sorted(), track.marks)
        assertEquals(0.5f, track.marks[track.travel], 0.05f)
    }
}
