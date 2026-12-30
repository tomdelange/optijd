package app.optijd.ui.look

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import app.optijd.engine.Planner
import app.optijd.model.Destination
import app.optijd.model.Kind
import app.optijd.model.PlanItem
import app.optijd.model.Step
import app.optijd.model.Trip
import app.optijd.time.plusMinutes
import app.optijd.ui.Ic
import app.optijd.ui.secondGuest
import java.io.File
import kotlin.math.roundToInt
import kotlin.random.Random
import kotlinx.datetime.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LookTest {
    @Test fun `je keuze wordt bewaard en teruggelezen`() {
        for (look in Look.entries) for (biome in Biome.entries) for (shuffle in listOf(true, false)) for (blend in Blend.entries) for (shade in listOf(null, 0, 37, 100)) {
            val choice = LookChoice(look, biome, shuffle, blend, shade)
            for (sky in Sky.entries) assertEquals(choice.copy(sky = sky), LookChoice.decode(choice.copy(sky = sky).encode()))
            for (behind in Behind.entries) for (photo in listOf(null, 1798647700485)) for (clear in listOf(null, 0, 60, 100)) {
                val custom = choice.copy(behind = behind, photo = photo)
                val text = Looks.encode(custom, clear)
                assertEquals(custom, LookChoice.decode(text))
                assertEquals(clear, Looks.clear(text))
            }
        }
        assertEquals(LookChoice(Look.NATURE, Biome.OCEAN, shuffle = true), LookChoice.decode("natuur oceaan wissel")) // zoals v0.12 het bewaarde
        assertEquals(null, LookChoice.decode("minimaal bos tint900").shade)
        assertEquals(LookChoice(), LookChoice.decode("")) // leeg of van een andere versie: Standaard
        assertEquals(LookChoice(), LookChoice.decode("hologram maan"))
    }

    @Test fun `transparantie - van dicht tot helemaal weg, en onaangeraakt zoals het uiterlijk is ontworpen`() {
        for (through in listOf(0f, 0.05f, 0.16f, 0.26f, 0.3f, 0.35f, 0.85f)) {
            assertTrue(Pane.of(null, through) === Pane.WHOLE)
            assertEquals(Pane.WHOLE, Pane.of((through * 100).roundToInt(), through)) // de stand waarop de schuifbalk begint
            if (through > 0) assertEquals(1f, Pane.of(0, through).solid)
            assertEquals(0f to 0f, Pane.of(100, through).run { body to edge })
            val seen = (0..100).map { Pane.of(it, through).run { 1 - of(1 - through) } } // hoeveel je erdoor ziet
            for ((a, b) in seen.zipWithNext()) assertTrue("$through: $a $b", b > a)
            seen.forEachIndexed { i, x -> assertEquals("$through", i / 100f, x, 0.001f) } // 40% is ook echt 40%
        }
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
        val icons = Glyphs.parseIcons(File("assets/icons.txt").readLines())
        val names = Ic::class.java.methods.filter { it.returnType == ImageVector::class.java }.map { it.name.removePrefix("get") }
        assertTrue(names.size >= 30)
        for (set in "rmpsf") for (name in names) assertTrue("$set $name", !icons["$set $name"].isNullOrBlank())
    }

    @Test fun `elk dier heeft een foto, en elke foto een dier`() {
        val photos = File("assets/art").list()!!.filter { it.startsWith("beast_") }.map { it.substringBefore('.') }.toSet()
        val used = Regex(""""(beast_\w+)"""").findAll(File("src/commonMain/kotlin/app/optijd/ui/look/Lands.kt").readText()).map { it.groupValues[1] }.toSet()
        assertEquals(photos, used)
    }

    @Test fun `Galaxy - elke foto is er, en wordt gebruikt`() {
        val photos = File("assets/art").list()!!.filter { it.startsWith("galaxy_") }.map { it.substringBefore('.') }.toSet()
        val used = Regex(""""(galaxy_\w+)"""").findAll(File("src/commonMain/kotlin/app/optijd/ui/look/Galaxy.kt").readText()).map { it.groupValues[1] }.toSet()
        assertEquals(photos, used)
    }

    @Test fun `Galaxy - elke ster van je dag op zijn beurt, en nooit op elkaar`() {
        val random = Random(2)
        val days = listOf(listOf(0f, 1f), listOf(0f, 0f, 0f, 1f), listOf(0f, 0.97f, 0.98f, 0.99f, 1f), List(30) { it / 29f }) + List(200) { n -> listOf(0f) + List(n % 14) { random.nextFloat() }.sorted() + 1f }
        for (marks in days) {
            val spots = constellation(marks)
            assertEquals(marks.size, spots.size)
            assertEquals("$marks", 0f, spots.first().x, 0.001f)
            assertEquals("$marks", 1f, spots.last().x, 0.001f)
            for ((a, b) in spots.zipWithNext()) assertTrue("$marks", b.x - a.x >= minOf(0.08f, 0.9f / (marks.size - 1)) - 0.001f)
            for (s in spots) assertTrue("$marks", s.y in 0.1f..0.9f)
        }
    }

    @Test fun `Natuur - hooguit twee dieren op de lijst, en naast elkaar geen twee dezelfde`() {
        for (b in Biome.entries) for (dark in listOf(true, false)) landOf(b, dark).herd.run {
            assertTrue("$b $dark", top.size in 1..2 && button.size in 1..2)
            val list = (top + goal + alarms + trail).map { it.photo } // samen in beeld als je de app opent
            assertEquals("$b $dark", list.distinct(), list)
            val form = (button + from).map { it.photo }
            assertEquals("$b $dark", form.distinct(), form)
        }
    }

    @Test fun `Natuur - nooit meer dan twee dieren in de planning`() {
        val at = LocalDateTime(2026, 9, 7, 7, 0)
        fun step(vararg extra: Int) = PlanItem(at, "Stap", 10, Kind.STEP, extra = extra.toList())
        // één staat er altijd bij je doel; dit is de plek van de tweede, en dat is er precies één
        assertEquals(2 to Den.TRAIL, secondGuest(listOf(step(), step(), step(), step())))
        assertEquals(2 to Den.TRAIL, secondGuest(listOf(step(10), step(), step(), step()))) // naast één extra wekker past geen dier
        assertEquals(0 to Den.ALARMS, secondGuest(listOf(step(10, 20), step(5, 10), step(), step(5, 10)))) // bij de eerste, niet bij alle drie
        assertEquals(1 to Den.ALARMS, secondGuest(listOf(step(10, 10), step(5, 10), step(), step())))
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
        val styles = listOf(Retro(), Cyber(), Galaxy(Sky.PHOTO), Galaxy(Sky.LIVE)) + day + night
        for (s in styles) readable("${s::class.simpleName} ${if (s.dark) "donker" else "licht"}", s.colors, s.warning)
        for (blend in Blend.entries) for (dark in listOf(true, false)) Modern(dark, blend).let { readable("$blend ${if (dark) "donker" else "licht"}", it.colors, it.warning) }
        for (b in Biome.entries) for (dark in listOf(true, false)) landOf(b, dark).let { readable("$b ${if (dark) "donker" else "licht"}", it.colors.run { copy(surface = surfaceContainer) }, it.warning) }
        assertEquals(emptyList<String>(), dull)
    }

    /** Een verzonnen foto: een paar vlakken, elk in een kleur met wat variatie; vaag, zoals hij achter het glas ligt. */
    private fun madeUp(random: Random): List<Color> {
        val grey = random.nextInt(6) == 0
        val parts = List(1 + random.nextInt(4)) { Triple(random.nextFloat() * 360, if (grey) 0f else random.nextFloat(), random.nextFloat()) }
        return List(400) { i -> parts[i * parts.size / 400].let { (h, s, l) -> Color.hsl((h + random.nextFloat() * 20) % 360, s, (l + (random.nextFloat() - 0.5f) * 0.2f).coerceIn(0f, 1f)) } }
    }

    @Test fun `Custom - bij elke foto leesbaar, ook door het glas heen`() {
        val random = Random(3)
        repeat(600) { n ->
            val photo = madeUp(random)
            for (night in listOf(true, false)) {
                val mood = Mood(photo, night, least = 0.62f, clear = 4.5f)
                val style = Modern(mood.dark, mood.hues)
                readable("foto $n $night", style.colors, style.warning)
                assertTrue(mood.cover in 0.6f..0.91f && mood.dim in 0.4f..1f)
                if (night) assertTrue("$n: 's avonds een licht scherm", mood.dark)
                val c = style.colors
                val behind = photo.map { Color(it.red * mood.dim, it.green * mood.dim, it.blue * mood.dim) }
                val hard = behind.count { p -> c.onSurface.on(c.surfaceContainer.copy(alpha = mood.cover).compositeOver(p)) < 4.5f }
                if (hard > 0) dull += "foto $n $night: $hard plekken"
            }
        }
        for (one in listOf(Color.Black, Color.White, Color.Gray)) for (bright in listOf(true, false)) for (night in listOf(true, false)) // de achtergrond van je telefoon
            Mood(listOf(one), night, least = 0.64f, clear = 3f, bright = bright).let { m -> Modern(m.dark, m.hues).let { readable("telefoon $one $bright $night", it.colors, it.warning) } }
        assertEquals(emptyList<String>(), dull.take(12))
    }

    @Test fun `Custom - de kleine foto komt terug zoals hij is bewaard`() {
        val random = Random(4)
        val dots = Dots(90, 200, IntArray(90 * 200) { random.nextInt() or (255 shl 24) })
        val back = Dots.decode(dots.encode())!!
        assertEquals(90 to 200, back.width to back.height)
        assertTrue(dots.colors.contentEquals(back.colors))
        for (bad in listOf(ByteArray(0), ByteArray(3), ByteArray(9), dots.encode().copyOf(500))) assertEquals(null, Dots.decode(bad))
    }

    @Test fun `Minimalistisch - op elke tint van zwart tot wit leesbaar, en het blok goed te zien`() {
        for (hue in listOf(0xFF4B5C92, 0xFFFFB1C8, 0xFFDBC66E, 0xFF000000)) for (shade in listOf(null) + (0..100)) for (night in listOf(true, false)) {
            if (shade == null && hue == 0xFF000000) continue // zwart kan alleen bij een eigen tint, niet als kleur van je achtergrond
            val style = Minimal(night, Color(hue), shade)
            val c = style.colors
            // op middengrijs kan zelfs zwart of wit maar net 5 halen: daar is alles gewoon zo zwart of wit als het kan
            for (back in listOf(c.surface, c.surfaceContainer)) for (front in listOf(c.onSurface, c.onSurfaceVariant, c.primary, c.error))
                if (front.on(back) < 4.5f) dull += "$shade: ${front.on(back)}"
            if (c.onPrimary.on(c.primary) < 4.5f) dull += "$shade: knop ${c.onPrimary.on(c.primary)}"
            if (c.surfaceContainer.on(c.surface) < 1.13f) dull += "$shade: blok ${c.surfaceContainer.on(c.surface)}"
            if (shade != null) assertEquals(shade.toFloat(), style.level.toFloat(), 6f)
        }
        assertEquals(emptyList<String>(), dull)
    }

    @Test fun `de lijn van je dag - elke stap op zijn plek`() {
        val begin = LocalDateTime(2026, 9, 7, 7, 0)
        val steps = listOf(Step(1, "Opstaan", 30), Step(2, "Tanden", 10))
        val trip = Trip(begin.plusMinutes(40), begin.plusMinutes(80))
        val track = Track(Planner.plan(steps, Destination(1, "School", 52.0, 4.0), begin.plusMinutes(80), listOf(trip))!!)
        assertEquals(0f, track.marks.first())
        assertEquals(1f, track.marks.last())
        assertEquals(track.marks.sorted(), track.marks)
        assertEquals(0.5f, track.marks[track.travel], 0.05f)
    }
}
