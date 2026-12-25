package app.optijd.ui.look

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import app.optijd.R
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.sin

internal fun landOf(biome: Biome, dark: Boolean): Land = when (biome) {
    Biome.JUNGLE -> Jungle(dark)
    Biome.POLAR -> Polar(dark)
    Biome.FOREST -> Forest(dark)
    Biome.OCEAN -> Ocean(dark)
    Biome.DESERT -> Desert(dark)
}

private const val TURN = 2 * PI.toFloat()

/** Oerwoud: falling leaves and beams of sun by day, fireflies by night; with a jaguar, a toucan and a frog. */
private class Jungle(dark: Boolean) : Land(dark) {
    override val photo = R.drawable.nature_jungle
    override val soft = R.drawable.nature_jungle_soft
    override val moon = Color(0xFF3B6470)
    override val colors = if (dark) palette(
        true, ink = Color(0xFFEDF7EC), faint = Color(0xFFAFC6B3), primary = Color(0xFF86E09A), onPrimary = Color(0xFF052E17), chosen = Color(0xFF1F6039), onChosen = Color(0xFFDDFBE2),
        back = Color(0xFF081510), block = Color(0xFF11231A), raised = Color(0xFF1E3828), line = Color(0x33CFEBD3), error = Color(0xFFFF8F7E), extra = Color(0xFFFFBE55),
    ) else palette(
        false, ink = Color(0xFF0E2217), faint = Color(0xFF43594B), primary = Color(0xFF17713D), onPrimary = Color.White, chosen = Color(0xFFCDEDD3), onChosen = Color(0xFF0A4122),
        back = Color(0xFF16301F), block = Color(0xFFF4F9F1), raised = Color(0xFFE4F0E3), line = Color(0x260E2217), error = Color(0xFFC02A22), extra = Color(0xFFD2491B), onError = Color.White,
    )
    override val warning = if (dark) Color(0xFFFFD470) else Color(0xFF875800)
    override val air = Color(0xFFF4FBEF)
    override val glow = Color(0xCC06170D)
    override val herd = if (dark) Herd(
        top = listOf(Beast(R.drawable.beast_jaguar_side, 62f, 0.62f), Beast(R.drawable.beast_frog, 30f, 1f)),
        goal = Beast(R.drawable.beast_capybara, 50f, 0.9f), alarms = Beast(R.drawable.beast_macaw, 50f, 0.8f),
        trail = Beast(R.drawable.beast_morpho, 27f, 0.7f), from = Beast(R.drawable.beast_frog_leap, 26f, 0.95f),
        button = listOf(Beast(R.drawable.beast_capybaras, 46f, 0.97f)), hero = Beast(R.drawable.beast_jaguar, 128f),
    ) else Herd(
        top = listOf(Beast(R.drawable.beast_jaguar, 76f, 0.62f), Beast(R.drawable.beast_toucan, 38f, 1f)),
        goal = Beast(R.drawable.beast_capybaras, 56f, 0.9f), alarms = Beast(R.drawable.beast_macaw, 50f, 0.8f),
        trail = Beast(R.drawable.beast_frog, 27f, 0.7f), from = Beast(R.drawable.beast_morpho, 26f, 0.95f),
        button = listOf(Beast(R.drawable.beast_capybara, 42f, 0.97f), Beast(R.drawable.beast_frog_leap, 26f, 0.12f)), hero = Beast(R.drawable.beast_toucan, 84f),
    )
    override val accent = if (dark) Color(0xFFFFB13D) else Color(0xFFFF9A2E)
    override val form = Form.LEAF

    /** A leaf with holes, like that of a monstera. */
    override val sign by lazy {
        around(120) { a ->
            val heart = 0.74f + 0.22f * cos(a) * cos(a) - 0.10f * cos(a) + 0.12f * abs(sin(a))
            val deep = cos(a * 4.5f).coerceAtLeast(0f).pow(5)
            heart * (1 - 0.5f * deep * abs(sin(a)).coerceAtLeast(0.25f)) * (if (cos(a) < -0.96f) 0.55f else 1f)
        }
    }

    private val greens = listOf(Color(0xFF7CC26A), Color(0xFF4F9E4D), Color(0xFFB9D65C), Color(0xFF3C8248))
    override val shines get() = !dark
    override fun DrawScope.light(stage: Stage, dot: Int) = beams(Offset(size.width * 0.75f, -px(260f)), Color(0xFFF6FFD0), stage.t, 0.34f)

    override fun DrawScope.weather(stage: Stage, near: Boolean, force: Float) {
        val way = stage.way
        if (near) {
            drift(7, 900, way, 34f, 46f) { i, x, y ->
                moved(Offset(x, y), way * 40 + i * 70, px(13f) * (0.35f + abs(cos(way + i))), px(20f)) { drawPath(drop, greens[i % 4], force * 0.8f) }
            }
            return
        }
        if (dark) drift(26, 30, 0f, 0f, 0f) { i, x, y ->
            firefly(Offset(x, y), wave(stage.t, 2.2f + noise(i) * 3, noise(i + 9)).pow(2), if (i % 3 == 0) accent else Color(0xFFD8FF7A), 0.8f + noise(i))
        } else drift(9, 60, way, 5f, 15f) { i, x, y ->
            moved(Offset(x + px(16f) * sin(way * 0.6f + i), y), way * 24 + i * 50, px(4.5f) * (0.3f + abs(cos(way * 0.8f + i))), px(8f)) { drawPath(drop, greens[i % 4], 0.9f) }
        }
    }

    override fun hill(x: Float, t: Float) = 0.5f + 0.3f * sin(x * 0.045f) + 0.2f * sin(x * 0.11f + 1)

    /** A palm tree. */
    override fun DrawScope.plant(foot: Offset, h: Float, n: Int, color: Color, t: Float) {
        val bend = (noise(n) - 0.5f) * h * 0.5f
        val top = Offset(foot.x + bend, foot.y - h * 0.74f)
        drawPath(Path().apply { moveTo(foot.x, foot.y); quadraticTo(foot.x + bend * 0.1f, foot.y - h * 0.4f, top.x, top.y) }, color, style = Stroke(h * 0.085f, cap = StrokeCap.Round))
        repeat(7) { i ->
            val a = (-1.3f + i * 0.43f) + 0.06f * sin(t * 1.4f + n + i)
            val tip = Offset(top.x + sin(a) * h * 0.44f, top.y - cos(a) * h * 0.24f + abs(sin(a)) * h * 0.17f)
            drawPath(Path().apply { moveTo(top.x, top.y); quadraticTo(top.x + sin(a) * h * 0.28f, top.y - h * 0.24f, tip.x, tip.y); quadraticTo(top.x + sin(a) * h * 0.24f, top.y - h * 0.08f, top.x, top.y) }, color)
        }
    }

    override fun DrawScope.travel(time: Float) {
        drawRect(Brush.verticalGradient(if (dark) listOf(Color(0xFF0B2A20), Color(0xFF17503A)) else listOf(Color(0xFFBFE8A0), Color(0xFF3F9A58))))
        disc(Offset(size.width * 0.78f, px(17f)), px(10f), if (dark) Color(0xFFF3F6D8) else Color(0xFFFFF6B8))
        val back = if (dark) Color(0xFF124232) else Color(0xFF2F8049)
        val ink = if (dark) Color(0xFF04150D) else Color(0xFF0C3A20)
        pass(time * 26, 34f) { n, x -> plant(Offset(x, size.height - px(8f)), px(30f + 16 * noise(n)), n, back, time) }
        ground(time * 26, 6f, 6f, back)
        pass(time * 95, 78f) { n, x -> plant(Offset(x, size.height - px(3f)), px(38f + 14 * noise(n + 70)), n, lerp(back, ink, 0.55f), time) }
        ground(time * 95, 3f, 5f, ink)
        // big leaves pass right in front of you
        pass(time * 210, 260f) { n, x ->
            moved(Offset(x, size.height + px(6f)), -18 + 36 * noise(n), px(20f), px(30f)) { drawPath(sign, lerp(ink, back, 0.3f)) }
        }
    }

    override fun DrawScope.wake(t: Float) {
        val middle = center + Offset(0f, -px(4f))
        disc(middle, px(62f), if (dark) Color(0xFFE9F2C8) else Color(0xFFFFE27A))
        val leaf = if (dark) Color(0xFF1E5A3A) else Color(0xFF1B6A3C)
        repeat(8) { i ->
            val a = i * 45f + 4 * sin(t * 1.6f + i)
            moved(middle, a) { moved(Offset(0f, -px(74f)), 0f, px(15f), px(26f)) { drawPath(if (i % 2 == 0) sign else drop, if (i % 2 == 0) leaf else greens[i / 2]) } }
        }
        hero(middle + Offset(0f, px(if (dark) 66f else 46f)))
    }

    /** Swings down, like a branch that lets go. */
    override fun GraphicsLayerScope.settle(p: Float, i: Int) {
        transformOrigin = TransformOrigin(0f, 0f)
        rotationZ = (1 - p.bounce()) * -7
        translationY = (1 - p) * -dp(26f)
        alpha = p.part(0f, 0.5f)
    }

    override fun DrawScope.grain(t: Float) = veins()
}

/** The nerves of a leaf over a whole button. */
private fun DrawScope.veins() {
    val y = size.height
    val line = Stroke(1.1f * density, cap = StrokeCap.Round)
    drawPath(Path().apply { moveTo(0f, y * 0.86f); quadraticTo(size.width * 0.5f, y * 0.62f, size.width, y * 0.12f) }, Color.White, 0.16f, line)
    val step = 26 * density
    var x = step * 0.6f
    while (x < size.width) {
        val s = x / size.width
        val m = y * (0.86f - 0.48f * s - 0.26f * s * s)
        drawPath(Path().apply { moveTo(x, m); quadraticTo(x + step * 0.5f, m * 0.6f, x + step * 1.2f, -2f) }, Color.White, 0.09f, line)
        drawPath(Path().apply { moveTo(x, m); quadraticTo(x + step * 0.7f, m + (y - m) * 0.4f, x + step * 1.1f, y + 2) }, Color.White, 0.09f, line)
        x += step
    }
}

/** Poolgebied: snow and penguins on the ice by day; northern lights, a polar bear and a reindeer by night. */
private class Polar(dark: Boolean) : Land(dark) {
    override val photo = R.drawable.nature_polar
    override val soft = R.drawable.nature_polar_soft
    override val moon = Color(0xFF355679)
    override val colors = if (dark) palette(
        true, ink = Color(0xFFEDF7FF), faint = Color(0xFFABC1D3), primary = Color(0xFF95D4FF), onPrimary = Color(0xFF03253E), chosen = Color(0xFF1D5073), onChosen = Color(0xFFDDF2FF),
        back = Color(0xFF07131F), block = Color(0xFF0E1E2D), raised = Color(0xFF1B3348), line = Color(0x33CBE6FA), error = Color(0xFFFF938C), extra = Color(0xFF74F2CC),
    ) else palette(
        false, ink = Color(0xFF0C2234), faint = Color(0xFF465E71), primary = Color(0xFF1262A0), onPrimary = Color.White, chosen = Color(0xFFCFE8F9), onChosen = Color(0xFF083B63),
        back = Color(0xFFE9EFF4), block = Color(0xFFF7FBFE), raised = Color(0xFFE2EDF5), line = Color(0x260C2234), error = Color(0xFFBF2B35), extra = Color(0xFF0B7F88), onError = Color.White,
    )
    override val warning = if (dark) Color(0xFFFFD98A) else Color(0xFF8A5A00)
    override val air = if (dark) Color(0xFFEDF7FF) else Color(0xFF0F3049)
    override val glow = if (dark) Color(0xCC04101C) else Color(0xCCFFFFFF)
    override val herd = if (dark) Herd(
        top = listOf(Beast(R.drawable.beast_reindeer, 92f, 0.62f), Beast(R.drawable.beast_arctic_fox, 32f, 1f)),
        goal = Beast(R.drawable.beast_bear, 56f, 0.9f), alarms = Beast(R.drawable.beast_snowy_owl, 50f, 0.8f),
        trail = Beast(R.drawable.beast_seal, 21f, 0.7f), from = Beast(R.drawable.beast_arctic_fox, 25f, 0.95f),
        button = listOf(Beast(R.drawable.beast_bear_side, 42f, 0.97f)), hero = Beast(R.drawable.beast_bear, 104f),
    ) else Herd(
        top = listOf(Beast(R.drawable.beast_king_penguin, 82f, 0.62f), Beast(R.drawable.beast_gentoo, 40f, 1f)),
        goal = Beast(R.drawable.beast_adelies, 56f, 0.9f), alarms = Beast(R.drawable.beast_adelie, 52f, 0.8f),
        trail = Beast(R.drawable.beast_adelie_slide, 20f, 0.7f), from = Beast(R.drawable.beast_gentoo, 32f, 0.95f),
        button = listOf(Beast(R.drawable.beast_seal, 40f, 0.97f), Beast(R.drawable.beast_adelie_slide, 20f, 0.1f)), hero = Beast(R.drawable.beast_king_penguin, 128f),
    )
    override val accent = if (dark) Color(0xFF74F2CC) else Color(0xFFFF9E3D)
    override val form = Form.ICE
    override val thin get() = true
    override val sign by lazy {
        Path().apply {
            repeat(6) { i ->
                val a = i * TURN / 6
                fun to(r: Float, turn: Float = 0f) = Offset(sin(a + turn) * r, -cos(a + turn) * r)
                moveTo(0f, 0f)
                to(0.95f).let { lineTo(it.x, it.y) }
                for (side in listOf(-1, 1)) {
                    to(0.5f).let { moveTo(it.x, it.y) }
                    to(0.82f, side * 0.42f).let { lineTo(it.x, it.y) }
                }
            }
        }
    }

    override fun DrawScope.weather(stage: Stage, near: Boolean, force: Float) {
        val way = stage.way
        if (near) return drift(34, 700, way, -58f, 74f) { i, x, y -> if (i % 5 == 0) emblem(Offset(x, y), px(9f), Color.White.copy(alpha = 0.75f * force), way * 50 + i * 20) else drawCircle(Color.White, px(2f + 3 * noise(i)), Offset(x, y), 0.7f * force) }
        val snow = if (dark) Color(0xFFDCEEFF) else Color.White
        drift(54, 20, way, -7f, 26f) { i, x, y ->
            val deep = i % 3
            val at = Offset(x + px(10f) * sin(way * 0.7f + i), y)
            if (!dark) drawCircle(Color(0xFF7D9DB5), px(1.7f + deep * 0.9f), at, 0.3f) // white on a white sky needs an edge
            drawCircle(snow, px(1.2f + deep * 0.9f), at, 0.55f + 0.2f * deep)
        }
    }

    private val curtain = listOf(Color(0xFF4DFFB8), Color(0xFF38D9F5), Color(0xFF9A7BFF)).map { Brush.verticalGradient(0f to it.copy(alpha = 0f), 0.62f to it, 0.8f to it.copy(alpha = 0.7f), 1f to it.copy(alpha = 0f), startY = 0f, endY = 1f) }

    /** Northern lights: curtains of narrow strips, each with its own height and brightness. */
    override val shines get() = dark
    override fun DrawScope.light(stage: Stage, dot: Int) = curtain.forEachIndexed { b, light ->
        val t = stage.way * 0.22f + b * 2.1f
        val w = ceil(px(4f) / dot) * dot // whole dots, or you see the seams
        for (i in 0..(size.width / w).toInt()) {
            val x = i * w / size.width
            val foot = size.height * (0.17f + 0.07f * b + 0.035f * sin(x * 4.2f + t) + 0.022f * sin(x * 9.5f - t * 1.4f))
            val high = size.height * (0.13f + 0.07f * wave(x * 7 + t, 2.1f, b * 0.4f) + 0.03f * wave(x * 23 - t * 2, 1.3f))
            val shine = (0.10f + 0.30f * wave(x * 5 - t * 0.8f, 2.7f, b * 0.37f) * (0.7f + 0.3f * wave(x * 31 + t, 1f))) * (1 + 0.7f * stage.energy)
            moved(Offset(i * w, foot - high), 0f, w, high) { drawRect(light, Offset.Zero, Size(1f, 1f), shine.coerceAtMost(1f)) }
        }
    }

    /** Broken ice: flat pieces at different heights. */
    override fun hill(x: Float, t: Float): Float {
        val n = floor(x / 34)
        val s = x / 34 - n
        val a = noise(n.toInt())
        val b = noise(n.toInt() + 1)
        return 0.25f + 0.55f * (if (s < 0.72f) a else a + (b - a) * ((s - 0.72f) / 0.28f))
    }

    /** By day a piece of ice, by night a snowy fir. */
    override fun DrawScope.plant(foot: Offset, h: Float, n: Int, color: Color, t: Float) {
        if (dark) repeat(3) { i ->
            val y = foot.y - h * (0.12f + 0.27f * i)
            val w = h * (0.34f - 0.08f * i)
            drawPath(Path().apply { moveTo(foot.x - w, y); lineTo(foot.x + w, y); lineTo(foot.x, y - h * 0.42f); close() }, color)
        } else {
            val w = h * (0.45f + 0.2f * noise(n))
            drawPath(Path().apply { moveTo(foot.x - w, foot.y + 2); lineTo(foot.x - w * 0.55f, foot.y - h * 0.55f); lineTo(foot.x - w * 0.1f, foot.y - h * 0.9f); lineTo(foot.x + w * 0.35f, foot.y - h * 0.5f); lineTo(foot.x + w, foot.y + 2); close() }, color)
            drawPath(Path().apply { moveTo(foot.x - w * 0.1f, foot.y - h * 0.9f); lineTo(foot.x + w * 0.35f, foot.y - h * 0.5f); lineTo(foot.x + w * 0.1f, foot.y + 2); lineTo(foot.x - w * 0.05f, foot.y - h * 0.4f); close() }, Color.White, 0.35f)
        }
    }

    override fun DrawScope.travel(time: Float) {
        if (dark) {
            drawRect(Brush.verticalGradient(listOf(Color(0xFF061425), Color(0xFF123556))))
            repeat(2) { b ->
                val c = listOf(Color(0xFF4DFFB8), Color(0xFF7A8BFF))[b]
                val path = Path().apply {
                    moveTo(0f, 0f)
                    for (i in 0..24) lineTo(size.width * i / 24, px(6f + 10 * b) + px(6f) * sin(i * 0.5f + time * 1.6f + b))
                    for (i in 24 downTo 0) lineTo(size.width * i / 24, px(30f + 8 * b) + px(8f) * sin(i * 0.6f - time * 1.2f + b))
                    close()
                }
                drawPath(path, Brush.verticalGradient(listOf(c.copy(alpha = 0f), c.copy(alpha = 0.6f), c.copy(alpha = 0f)), 0f, px(44f)))
            }
            pass(time * 30, 30f) { n, x -> plant(Offset(x, size.height - px(8f)), px(20f + 12 * noise(n)), n, Color(0xFF1C4A6E), time) }
            pass(time * 100, 90f) { n, x -> plant(Offset(x, size.height - px(4f)), px(34f + 12 * noise(n + 5)), n, Color(0xFF0C2A44), time) }
            ground(time * 100, 3f, 5f, Color(0xFFDCEEFC))
        } else {
            drawRect(Brush.verticalGradient(listOf(Color(0xFF9CD0F2), Color(0xFFE9F6FD))))
            pass(time * 24, 62f) { n, x -> plant(Offset(x, size.height - px(8f)), px(22f + 18 * noise(n)), n, Color(0xFF79B4DB), time) }
            fun slope(x: Float) = size.height - px(13f) - px(5f) * sin(x / px(70f) + time * 2.6f) // the ice goes up and down
            drawPath(Path().apply { moveTo(0f, size.height); for (i in 0..40) (size.width * i / 40).let { lineTo(it, slope(it)) }; lineTo(size.width, size.height); close() }, Color.White)
        }
        repeat(24) { i -> drawCircle(Color.White, px(1f + noise(i)), Offset((noise(i + 5) * size.width - time * px(70f) * (0.6f + noise(i))).mod(size.width), (noise(i + 60) * size.height + time * px(28f)).mod(size.height)), 0.85f) }
    }

    override fun DrawScope.wake(t: Float) {
        val middle = center + Offset(0f, -px(6f))
        disc(middle, px(62f), if (dark) Color(0xFFE6F3FF) else Color(0xFFFFFFFF))
        repeat(6) { i -> emblem(middle + Offset(sin(i * TURN / 6 + t * 0.25f), -cos(i * TURN / 6 + t * 0.25f)) * px(86f), px(10f), if (dark) Color(0xFFBFE4FF) else Color(0xFF3E8FC7), t * 40) }
        val y = middle.y + px(56f)
        drawPath(Path().apply { moveTo(middle.x - px(84f), y); lineTo(middle.x + px(80f), y - 2); lineTo(middle.x + px(56f), y + px(18f)); lineTo(middle.x + px(10f), y + px(12f)); lineTo(middle.x - px(40f), y + px(22f)); close() }, if (dark) Color(0xFFBFE0F5) else Color(0xFFDDF1FC))
        hero(Offset(middle.x, y + px(6f)))
    }

    /** Slides in over the ice, a little too far. */
    override fun GraphicsLayerScope.settle(p: Float, i: Int) {
        translationX = (1 - p.bounce()) * dp(52f)
        alpha = p.part(0.1f, 0.5f)
    }

    /** Light that breaks in the ice. */
    override fun DrawScope.grain(t: Float) {
        val w = size.width
        val h = size.height
        fun facet(alpha: Float, vararg xy: Float) = drawPath(Path().apply { moveTo(xy[0] * w, xy[1] * h); for (i in 2 until xy.size step 2) lineTo(xy[i] * w, xy[i + 1] * h); close() }, Color.White, alpha)
        facet(0.16f, 0f, 0f, 0.34f, 0f, 0.2f, 0.55f, 0f, 0.8f)
        facet(0.08f, 0.34f, 0f, 0.62f, 0f, 0.5f, 1f, 0.2f, 0.55f)
        facet(0.13f, 0.62f, 0f, 0.86f, 0f, 0.74f, 0.7f)
        facet(0.07f, 0.74f, 0.7f, 1f, 0.3f, 1f, 1f, 0.66f, 1f)
    }
}

/** Bos: falling leaves in the morning sun by day, moonlight and fireflies by night; with deer, a fox, a hare and an owl. */
private class Forest(dark: Boolean) : Land(dark) {
    override val photo = R.drawable.nature_forest
    override val soft = R.drawable.nature_forest_soft
    override val moon = Color(0xFF4F4A5E)
    override val colors = if (dark) palette(
        true, ink = Color(0xFFFCF1E4), faint = Color(0xFFCDB9A6), primary = Color(0xFFFFB56E), onPrimary = Color(0xFF3A1900), chosen = Color(0xFF713F18), onChosen = Color(0xFFFFE6CC),
        back = Color(0xFF14100D), block = Color(0xFF231911), raised = Color(0xFF38281C), line = Color(0x33F5DFC8), error = Color(0xFFFF9080), extra = Color(0xFFBCD873),
    ) else palette(
        false, ink = Color(0xFF29180C), faint = Color(0xFF654F3E), primary = Color(0xFFA0430C), onPrimary = Color.White, chosen = Color(0xFFFAE0C4), onChosen = Color(0xFF652904),
        back = Color(0xFFE9C68F), block = Color(0xFFFDF8F0), raised = Color(0xFFF4E8D8), line = Color(0x2629180C), error = Color(0xFFB3261E), extra = Color(0xFF56741B), onError = Color.White,
    )
    override val warning = if (dark) Color(0xFFFFE07A) else Color(0xFF7E5A00)
    override val air = if (dark) Color(0xFFFCF1E4) else Color(0xFF2B1608)
    override val glow = if (dark) Color(0xCC120B06) else Color(0xE6FFF3DC)
    override val herd = if (dark) Herd(
        top = listOf(Beast(R.drawable.beast_stag, 94f, 0.62f), Beast(R.drawable.beast_owl, 46f, 1f)),
        goal = Beast(R.drawable.beast_fox, 56f, 0.95f), alarms = Beast(R.drawable.beast_hare, 50f, 0.8f),
        trail = Beast(R.drawable.beast_hedgehog, 26f, 0.7f), from = Beast(R.drawable.beast_squirrel, 30f, 0.95f),
        button = listOf(Beast(R.drawable.beast_fawn, 46f, 0.97f)), hero = Beast(R.drawable.beast_owl, 122f),
    ) else Herd(
        top = listOf(Beast(R.drawable.beast_stag, 94f, 0.62f), Beast(R.drawable.beast_squirrel, 40f, 1f)),
        goal = Beast(R.drawable.beast_fox, 56f, 0.95f), alarms = Beast(R.drawable.beast_hare, 50f, 0.8f),
        trail = Beast(R.drawable.beast_robin_side, 30f, 0.7f), from = Beast(R.drawable.beast_hedgehog, 26f, 0.95f),
        button = listOf(Beast(R.drawable.beast_fawn, 46f, 0.97f), Beast(R.drawable.beast_robin, 28f, 0.1f)), hero = Beast(R.drawable.beast_fox, 108f),
    )
    override val accent = if (dark) Color(0xFFBCD873) else Color(0xFFE0701C)
    override val form = Form.LEAF

    /** An oak leaf. */
    override val sign by lazy { leaf { s -> (sin(s.toDouble().pow(0.85) * PI).toFloat() * 0.62f) * (1 + 0.3f * cos(s * 6.2f * PI.toFloat())) + 0.04f } }

    private val autumn = listOf(Color(0xFFE08A1E), Color(0xFFC4501A), Color(0xFFF2B632), Color(0xFF9C3B12), Color(0xFFD9A441))

    private fun DrawScope.fall(i: Int, x: Float, y: Float, way: Float, r: Float, alpha: Float = 1f) = moved(Offset(x + r * 3 * sin(way * 0.8f + i), y), way * 34 + i * 63, r * (0.25f + 0.75f * abs(cos(way * 1.1f + i))), r) { drawPath(if (i % 2 == 0) sign else drop, autumn[i % 5].let { if (dark) lerp(it, Color(0xFF3B2A35), 0.35f) else it }, alpha) }

    override val shines get() = !dark
    override fun DrawScope.light(stage: Stage, dot: Int) = beams(Offset(size.width * 0.8f, -px(240f)), Color(0xFFFFF1C2), stage.t, 0.55f, 6)

    override fun DrawScope.weather(stage: Stage, near: Boolean, force: Float) {
        val way = stage.way
        if (near) return drift(15, 800, way, 40f, 52f) { i, x, y -> fall(i, x, y, way, px(12f + 9 * noise(i)), force * 0.92f) }
        drift(20, 40, way, 7f, 19f) { i, x, y -> fall(i, x, y, way, px(5f + 3.5f * noise(i + 3))) }
        if (dark) {
            drift(12, 300, 0f, 0f, 0f) { i, x, y -> firefly(Offset(x, y), wave(stage.t, 2.6f + noise(i) * 3, noise(i)).pow(2), Color(0xFFFFE08A)) }
        }
    }

    override fun hill(x: Float, t: Float) = 0.5f + 0.34f * sin(x * 0.03f) + 0.14f * sin(x * 0.083f + 2)

    /** A tree with a round top. */
    override fun DrawScope.plant(foot: Offset, h: Float, n: Int, color: Color, t: Float) {
        drawLine(color, foot + Offset(0f, 2f), Offset(foot.x, foot.y - h * 0.5f), h * 0.1f, StrokeCap.Round)
        val sway = h * 0.015f * sin(t * 1.3f + n)
        val r = h * (0.24f + 0.04f * noise(n))
        for ((x, y, k) in CROWN) drawCircle(color, r * k, Offset(foot.x + x * h + sway, foot.y - y * h))
    }

    override fun DrawScope.travel(time: Float) {
        drawRect(Brush.verticalGradient(if (dark) listOf(Color(0xFF1B1626), Color(0xFF4A3140)) else listOf(Color(0xFFFFE9B0), Color(0xFFF3A84A))))
        disc(Offset(size.width * 0.8f, px(18f)), px(10f), if (dark) Color(0xFFFFF3D6) else Color(0xFFFFFBE6))
        val far = if (dark) Color(0xFF3A2A38) else Color(0xFFDC8428)
        val mid = if (dark) Color(0xFF251A22) else Color(0xFFB9581A)
        val ink = if (dark) Color(0xFF0C0708) else Color(0xFF45200A)
        pass(time * 24, 22f) { n, x -> plant(Offset(x, size.height - px(9f)), px(26f + 14 * noise(n)), n, far, time) }
        ground(time * 24, 7f, 6f, far)
        pass(time * 90, 66f) { n, x -> plant(Offset(x, size.height - px(5f)), px(40f + 14 * noise(n + 9)), n, mid, time) }
        ground(time * 90, 3f, 5f, ink)
        repeat(9) { i -> fall(i, (noise(i) * size.width - time * px(110f) * (0.7f + noise(i + 4))).mod(size.width), (noise(i + 20) * size.height + time * px(26f)).mod(size.height), time * 2, px(5f)) }
    }

    override fun DrawScope.wake(t: Float) {
        val middle = center + Offset(0f, -px(6f))
        disc(middle, px(64f), if (dark) Color(0xFFFFF1D0) else Color(0xFFFFD87A))
        val y = middle.y + px(56f)
        repeat(7) { i -> // a wreath of leaves, in the wind
            val turn = i * TURN / 7 + 0.08f * sin(t * 1.3f + i)
            moved(middle + Offset(sin(turn), -cos(turn)) * px(88f), i * 360f / 7 + 24 * sin(t * 1.1f + i * 2), px(13f + 4 * noise(i))) { drawPath(sign, autumn[i % autumn.size]) }
        }
        repeat(8) { i -> fall(i, middle.x + px(150f) * (noise(i) - 0.5f), middle.y - px(80f) + px(150f) * loop(t + i * 0.7f, 5f), t, px(7f)) }
        drawOval(Color(0xFF2B1508), Offset(middle.x - px(86f), y - px(4f)), Size(px(172f), px(16f)))
        hero(Offset(middle.x, y + px(5f)))
    }

    /** Comes down like a leaf: to and fro, and lands. */
    override fun GraphicsLayerScope.settle(p: Float, i: Int) {
        val q = 1 - p.soft()
        translationY = -dp(46f) * q
        translationX = dp(26f) * q * sin(p * 7 + i)
        rotationZ = 5 * q * cos(p * 7 + i)
        alpha = p.part(0f, 0.45f)
    }

    override fun DrawScope.grain(t: Float) = veins()

    private companion object {
        val CROWN = listOf(Triple(0f, 0.72f, 1.15f), Triple(-0.17f, 0.56f, 0.9f), Triple(0.17f, 0.57f, 0.9f), Triple(-0.1f, 0.78f, 0.8f), Triple(0.12f, 0.8f, 0.75f))
    }
}

/** Oceaan: light through the water and bubbles; with turtles, a dolphin, an octopus and fish. */
private class Ocean(dark: Boolean) : Land(dark) {
    override val photo = R.drawable.nature_ocean
    override val soft = R.drawable.nature_ocean_soft
    override val moon = Color(0xFF2B6184)
    override val colors = if (dark) palette(
        true, ink = Color(0xFFE9FBFF), faint = Color(0xFFA5C5D1), primary = Color(0xFF77E4EA), onPrimary = Color(0xFF003338), chosen = Color(0xFF0F5B68), onChosen = Color(0xFFD3FAFC),
        back = Color(0xFF041521), block = Color(0xFF09202E), raised = Color(0xFF143849), line = Color(0x33C5EEF5), error = Color(0xFFFF958A), extra = Color(0xFFFFA184),
    ) else palette(
        false, ink = Color(0xFF052636), faint = Color(0xFF3E5C6A), primary = Color(0xFF006F80), onPrimary = Color.White, chosen = Color(0xFFC2ECEE), onChosen = Color(0xFF00414B),
        back = Color(0xFF1E86A0), block = Color(0xFFF4FBFC), raised = Color(0xFFDFF1F3), line = Color(0x26052636), error = Color(0xFFBF2B25), extra = Color(0xFFCB4722), onError = Color.White,
    )
    override val warning = if (dark) Color(0xFFFFD98A) else Color(0xFF835800)
    override val air = Color(0xFFF2FCFF)
    override val glow = if (dark) Color(0xCC021019) else Color(0xCC053A5C)
    override val herd = if (dark) Herd(
        top = listOf(Beast(R.drawable.beast_dolphin, 44f, 0.55f, floats = true), Beast(R.drawable.beast_octopus, 40f, 1f)),
        goal = Beast(R.drawable.beast_sea_turtle, 56f, 0.9f, floats = true), alarms = Beast(R.drawable.beast_seahorse, 54f, 0.8f, floats = true),
        trail = Beast(R.drawable.beast_tang, 27f, 0.7f, floats = true), from = Beast(R.drawable.beast_crab, 24f, 0.95f),
        button = listOf(Beast(R.drawable.beast_turtle, 46f, 0.97f, floats = true)), hero = Beast(R.drawable.beast_sea_turtle, 112f, floats = true),
    ) else Herd(
        top = listOf(Beast(R.drawable.beast_turtle, 70f, 0.62f, floats = true), Beast(R.drawable.beast_crab, 32f, 1f)),
        goal = Beast(R.drawable.beast_clownfish, 44f, 0.9f, floats = true), alarms = Beast(R.drawable.beast_seahorse, 54f, 0.8f, floats = true),
        trail = Beast(R.drawable.beast_tang, 27f, 0.7f, floats = true), from = Beast(R.drawable.beast_octopus, 28f, 0.95f),
        button = listOf(Beast(R.drawable.beast_sea_turtle, 46f, 0.97f, floats = true), Beast(R.drawable.beast_crab, 24f, 0.1f)), hero = Beast(R.drawable.beast_dolphin, 64f, floats = true),
    )
    override val accent = if (dark) Color(0xFFFFA184) else Color(0xFFFF7A52)
    override val form = Form.PEBBLE

    /** A starfish. */
    override val sign by lazy { around(80) { a -> 0.62f + 0.34f * cos(a * 5) } }

    private fun DrawScope.bubble(at: Offset, r: Float, alpha: Float) {
        drawCircle(Color.White, r, at, alpha * 0.22f)
        drawCircle(Color.White, r, at, alpha * 0.8f, Stroke(px(0.9f)))
        drawCircle(Color.White, r * 0.22f, at + Offset(-r * 0.38f, -r * 0.38f), alpha)
    }

    override val shines get() = true
    override fun DrawScope.light(stage: Stage, dot: Int) = beams(Offset(size.width * 0.47f, -px(330f)), if (dark) Color(0xFF9FD8FF) else Color.White, stage.t, if (dark) 0.3f else 0.5f, 7)

    override fun DrawScope.weather(stage: Stage, near: Boolean, force: Float) {
        val way = stage.way
        if (near) return drift(22, 650, way, 4f, -78f) { i, x, y -> bubble(Offset(x + px(9f) * sin(way * 2 + i), y), px(4f + 11 * noise(i)), force) }
        drift(20, 90, way, 0f, -24f) { i, x, y -> bubble(Offset(x + px(7f) * sin(way * 1.4f + i), y), px(1.8f + 4 * noise(i + 2)), 0.75f) }
        if (dark) drift(20, 500, 0f, 0f, 0f) { i, x, y -> firefly(Offset(x, y), wave(stage.t, 2f + noise(i) * 3, noise(i)).pow(2), Color(0xFF6CF7FF), 0.7f) }
    }

    override fun hill(x: Float, t: Float) = 0.5f + 0.32f * sin(x * 0.06f + t * 1.6f) + 0.18f * sin(x * 0.13f - t * 1.1f)

    /** Sea grass that moves with the water. */
    override fun DrawScope.plant(foot: Offset, h: Float, n: Int, color: Color, t: Float) = repeat(4) { i ->
        val x = foot.x + (i - 1.5f) * h * 0.17f
        val high = h * (0.65f + 0.35f * noise(n + i * 7))
        val bend = h * 0.2f * sin(t * 1.5f + n + i * 0.7f)
        drawPath(Path().apply { moveTo(x, foot.y + 2); cubicTo(x - bend, foot.y - high * 0.35f, x + bend, foot.y - high * 0.7f, x + bend * 0.6f, foot.y - high) }, color, style = Stroke(h * 0.11f, cap = StrokeCap.Round))
    }


    override fun DrawScope.travel(time: Float) {
        drawRect(Brush.verticalGradient(if (dark) listOf(Color(0xFF0B2B45), Color(0xFF2B5F86)) else listOf(Color(0xFF8FD8F0), Color(0xFFFFE9C9))))
        disc(Offset(size.width * 0.8f, px(20f)), px(11f), if (dark) Color(0xFFF0FAFF) else Color(0xFFFFFBE0))
        ground(time * 20, 17f, 7f, if (dark) Color(0xFF12496B) else Color(0xFF3FB3C7), time)
        ground(time * 60, 11f, 7f, if (dark) Color(0xFF0B3450) else Color(0xFF1590A8), time * 1.4f)
        ground(time * 95, 4f, 7f, if (dark) Color(0xFF06223A) else Color(0xFF066F88), time * 1.8f)
    }

    override fun DrawScope.wake(t: Float) {
        val middle = center + Offset(0f, -px(8f))
        disc(middle, px(62f), if (dark) Color(0xFFDDF6FF) else Color(0xFFFFF0B0))
        repeat(9) { i -> val s = loop(t * 0.5f + noise(i), 1f); bubble(Offset(middle.x + px(170f) * (noise(i + 3) - 0.5f), middle.y + px(70f) - s * px(160f)), px(3f + 6 * noise(i)), 1 - s) }
        val sea = middle.y + px(48f)
        for (k in 0..1) {
            val path = Path().apply {
                moveTo(middle.x - px(104f), sea + px(26f))
                for (i in 0..40) lineTo(middle.x - px(104f) + px(208f) * i / 40, sea + px(6f * k) + px(4f) * sin(i * 0.55f + t * (3 + k) + k))
                lineTo(middle.x + px(104f), sea + px(26f))
                quadraticTo(middle.x, sea + px(44f), middle.x - px(104f), sea + px(26f))
                close()
            }
            drawPath(path, if (k == 0) Color(0xFF2FB3C4) else Color(0xFF0B7E93), if (k == 0) 0.9f else 1f)
        }
        hero(Offset(middle.x, sea + px(4f)))
    }

    /** Floats up, and sways a little on the water. */
    override fun GraphicsLayerScope.settle(p: Float, i: Int) {
        val q = 1 - p.soft()
        translationY = dp(64f) * q
        translationX = dp(12f) * q * sin(p * 9 + i * 0.8f)
        alpha = p.part(0f, 0.5f)
    }

    /** Light on the bottom of shallow water. */
    override fun DrawScope.grain(t: Float) = repeat(4) { k ->
        val path = Path().apply {
            for (i in 0..30) {
                val x = size.width * i / 30
                val y = size.height * (0.2f + 0.24f * k) + px(4f) * sin(i * 0.8f + k * 2 + t * 0.9f) + px(2f) * sin(i * 1.7f - t * 0.6f + k)
                if (i == 0) moveTo(x, y) else lineTo(x, y)
            }
        }
        drawPath(path, Color.White, 0.13f, Stroke(px(1.6f), cap = StrokeCap.Round))
    }
}

/** Woestijn: sand in the wind by day, stars by night; with camels, an oryx, a desert fox and a scorpion. */
private class Desert(dark: Boolean) : Land(dark) {
    override val photo = R.drawable.nature_desert
    override val soft = R.drawable.nature_desert_soft
    override val moon = Color(0xFF5C4482)
    override val colors = if (dark) palette(
        true, ink = Color(0xFFFEF2E6), faint = Color(0xFFD0BAB4), primary = Color(0xFFFFB68B), onPrimary = Color(0xFF431800), chosen = Color(0xFF733722), onChosen = Color(0xFFFFE4D3),
        back = Color(0xFF140D1C), block = Color(0xFF231729), raised = Color(0xFF38273C), line = Color(0x33F5DAD0), error = Color(0xFFFF9088), extra = Color(0xFFDDB0FF),
    ) else palette(
        false, ink = Color(0xFF2D190A), faint = Color(0xFF69503C), primary = Color(0xFFA94812), onPrimary = Color.White, chosen = Color(0xFFFCDFC2), onChosen = Color(0xFF692804),
        back = Color(0xFFFFE3A8), block = Color(0xFFFFFAF1), raised = Color(0xFFF8E9D5), line = Color(0x262D190A), error = Color(0xFFB3261E), extra = Color(0xFF7D3A66), onError = Color.White,
    )
    override val warning = if (dark) Color(0xFFFFE07A) else Color(0xFF7E5A00)
    override val air = if (dark) Color(0xFFFEF2E6) else Color(0xFF43200A)
    override val glow = if (dark) Color(0xCC150B20) else Color(0xCCFFF1CC)
    override val herd = if (dark) Herd(
        top = listOf(Beast(R.drawable.beast_camels, 90f, 0.62f), Beast(R.drawable.beast_desert_owl, 42f, 1f)),
        goal = Beast(R.drawable.beast_kit_fox, 56f, 0.95f), alarms = Beast(R.drawable.beast_scorpion_glow, 42f, 0.8f),
        trail = Beast(R.drawable.beast_devil, 24f, 0.7f), from = Beast(R.drawable.beast_scorpion_glow, 24f, 0.95f),
        button = listOf(Beast(R.drawable.beast_oryx, 50f, 0.97f)), hero = Beast(R.drawable.beast_kit_fox, 112f),
    ) else Herd(
        top = listOf(Beast(R.drawable.beast_camel, 90f, 0.62f), Beast(R.drawable.beast_meerkat, 34f, 1f)),
        goal = Beast(R.drawable.beast_oryx, 58f, 0.95f), alarms = Beast(R.drawable.beast_desert_owl, 50f, 0.8f),
        trail = Beast(R.drawable.beast_devil, 24f, 0.7f), from = Beast(R.drawable.beast_scorpion, 25f, 0.95f),
        button = listOf(Beast(R.drawable.beast_camels, 50f, 0.97f), Beast(R.drawable.beast_kit_fox, 34f, 0.1f)), hero = Beast(R.drawable.beast_camel, 108f),
    )
    override val accent = if (dark) Color(0xFFDDB0FF) else Color(0xFFE8721C)
    override val form = Form.STONE
    override val sign by lazy {
        Path().apply {
            addOval(androidx.compose.ui.geometry.Rect(Offset.Zero, 0.52f))
            repeat(8) { i ->
                val a = i * TURN / 8
                moveTo(sin(a - 0.24f) * 0.66f, -cos(a - 0.24f) * 0.66f)
                lineTo(sin(a) * 1f, -cos(a) * 1f)
                lineTo(sin(a + 0.24f) * 0.66f, -cos(a + 0.24f) * 0.66f)
                close()
            }
        }
    }

    private val sand = if (dark) Color(0xFFFFD9B0) else Color(0xFFB9691F)

    private fun DrawScope.grains(n: Int, seed: Int, way: Float, v: Float, long: Float, alpha: Float) = drift(n, seed, way, v, v * 0.06f) { i, x, y ->
        val at = Offset(x, y + px(6f) * sin(way * 1.3f + i))
        val l = px(long * (0.5f + noise(i)))
        drawLine(Brush.horizontalGradient(listOf(sand.copy(alpha = 0f), sand), at.x - l, at.x), Offset(at.x - l, at.y), at, px(1.1f + noise(i + 8)), StrokeCap.Round, alpha = alpha)
    }

    override fun DrawScope.weather(stage: Stage, near: Boolean, force: Float) {
        val way = stage.way
        if (near) return grains(60, 700, way, 190f, 70f, force * 0.8f)
        if (dark) {
            repeat(60) { i -> drawCircle(Color.White, px(0.7f + noise(i + 70)), Offset(noise(i) * size.width, noise(i + 200) * size.height * 0.62f), 0.25f + 0.75f * wave(stage.t, 2f + noise(i) * 4, noise(i + 1))) }
            val p = loop(way + 5, 13f) / 0.07f // a shooting star
            if (p < 1f) {
                val head = Offset(size.width * (0.15f + 0.6f * p), px(30f) + px(80f) * p)
                drawLine(Brush.linearGradient(listOf(Color.Transparent, Color.White), head - Offset(px(80f), px(18f)), head), head - Offset(px(80f), px(18f)), head, px(1.8f), StrokeCap.Round, alpha = sin(p * PI.toFloat()))
            }
        } else {
            val sun = Offset(size.width / 2, size.height * 0.34f)
            repeat(4) { i -> loop(stage.t + i * 2, 8f).let { s -> drawCircle(Color.White, size.width * (0.2f + 0.5f * s), sun, 0.16f * (1 - s), Stroke(px(14f))) } } // the air trembles
        }
        grains(22, 80, way, 26f, 16f, if (dark) 0.35f else 0.5f)
    }

    /** Dunes: slowly up, steeply down. */
    override fun hill(x: Float, t: Float): Float {
        fun dune(s: Float) = (s - floor(s)).let { if (it < 0.72f) sin(it / 0.72f * PI.toFloat() / 2) else cos((it - 0.72f) / 0.28f * PI.toFloat() / 2).pow(1.4f) }
        return 0.1f + 0.62f * dune(x / 120) + 0.24f * dune(x / 47 + 0.4f)
    }

    /** A cactus. */
    override fun DrawScope.plant(foot: Offset, h: Float, n: Int, color: Color, t: Float) {
        val thick = h * 0.17f
        drawLine(color, foot + Offset(0f, 2f), Offset(foot.x, foot.y - h + thick / 2), thick, StrokeCap.Round)
        val low = 0.36f + 0.12f * noise(n)
        for ((side, y, up) in listOf(Triple(-1, low, 0.3f), Triple(1, low + 0.14f, 0.26f))) {
            drawPath(Path().apply { moveTo(foot.x, foot.y - h * y); lineTo(foot.x + side * h * 0.16f, foot.y - h * y); quadraticTo(foot.x + side * h * 0.27f, foot.y - h * y, foot.x + side * h * 0.27f, foot.y - h * (y + 0.1f)); lineTo(foot.x + side * h * 0.27f, foot.y - h * (y + up)) }, color, style = Stroke(thick * 0.75f, cap = StrokeCap.Round))
        }
    }

    override fun DrawScope.travel(time: Float) {
        drawRect(Brush.verticalGradient(if (dark) listOf(Color(0xFF1C1030), Color(0xFF7A3F5E)) else listOf(Color(0xFFFFE08A), Color(0xFFFF9E54))))
        disc(Offset(size.width * 0.72f, px(24f)), px(14f), if (dark) Color(0xFFFFF0DC) else Color(0xFFFFFBE0))
        if (dark) repeat(16) { i -> drawCircle(Color.White, px(0.8f), Offset(noise(i) * size.width, noise(i + 90) * size.height * 0.5f), wave(time, 1.4f, noise(i))) }
        val far = if (dark) Color(0xFF57304F) else Color(0xFFE88A3E)
        val mid = if (dark) Color(0xFF3B2040) else Color(0xFFC9652A)
        val ink = if (dark) Color(0xFF180C1E) else Color(0xFF6B2D0C)
        ground(time * 14, 12f, 14f, far)
        ground(time * 38 + 60, 7f, 12f, mid)
        pass(time * 38, 130f) { n, x -> plant(Offset(x, size.height - px(10f)), px(17f + 8 * noise(n)), n, mid, time) }
        val way = time * 62
        ground(way, 3f, 7f, ink)
        repeat(16) { i ->
            val x = (noise(i) * size.width - time * px(230f) * (0.7f + noise(i + 6))).mod(size.width + px(40f))
            drawLine(Color(0xFFFFE9C4), Offset(x, size.height * noise(i + 33)), Offset(x + px(16f), size.height * noise(i + 33)), px(1f), StrokeCap.Round, alpha = 0.55f)
        }
    }

    override fun DrawScope.wake(t: Float) {
        val middle = center + Offset(0f, -px(6f))
        if (dark) disc(middle, px(62f), Color(0xFFFFF0DC)) else {
            emblem(middle, px(98f), Color(0xFFFFB43A).copy(alpha = 0.85f), t * 14)
            disc(middle, px(60f), Color(0xFFFFE27E))
        }
        val y = middle.y + px(52f)
        drawPath(Path().apply { moveTo(middle.x - px(100f), y + px(16f)); quadraticTo(middle.x - px(30f), y - px(14f), middle.x + px(30f), y); quadraticTo(middle.x + px(70f), y + px(2f), middle.x + px(104f), y + px(16f)); close() }, if (dark) Color(0xFF6B3F5C) else Color(0xFFD9803A))
        hero(Offset(middle.x, y + px(7f)))
    }

    /** Blown in by the wind, one after the other from the same side. */
    override fun GraphicsLayerScope.settle(p: Float, i: Int) {
        val q = 1 - p.soft()
        translationX = -dp(90f) * q
        transformOrigin = TransformOrigin(0f, 0.5f)
        scaleX = 1 + 0.12f * q
        alpha = p.part(0f, 0.6f)
    }

    /** Ripples in the sand. */
    override fun DrawScope.grain(t: Float) = repeat(3) { k ->
        val path = Path().apply {
            val y = size.height * (0.36f + 0.27f * k)
            moveTo(0f, y)
            cubicTo(size.width * 0.25f, y - px(12f), size.width * (0.45f + 0.1f * k), y + px(9f), size.width, y - px(7f))
            lineTo(size.width, size.height)
            lineTo(0f, size.height)
            close()
        }
        drawPath(path, Color.Black, 0.055f)
    }
}
