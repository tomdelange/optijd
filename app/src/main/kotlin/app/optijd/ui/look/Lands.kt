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
import androidx.compose.ui.graphics.drawscope.clipRect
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

/** Oerwoud: butterflies and falling leaves by day, fireflies by night; a toucan, a jaguar and a frog. */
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
    override val beast = if (dark) Color(0xFFCDEFD0) else Color(0xFFF1F8EC)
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
    private val wings = listOf(Color(0xFF38A3FF), Color(0xFFFF8A3C), Color(0xFFFFD94A), Color(0xFFFF5D73))
    private val wing by lazy {
        Path().apply {
            moveTo(0f, 0f)
            cubicTo(0.3f, -1.1f, 1.2f, -1.15f, 1.05f, -0.3f)
            cubicTo(0.95f, 0.02f, 0.4f, 0.06f, 0f, 0f)
            cubicTo(0.4f, 0.05f, 0.95f, 0.15f, 0.75f, 0.7f)
            cubicTo(0.6f, 1.05f, 0.1f, 0.6f, 0f, 0f)
            close()
        }
    }

    private fun DrawScope.butterfly(at: Offset, r: Float, flap: Float, color: Color, turn: Float, alpha: Float = 1f) = moved(at, turn) {
        for (side in listOf(-1f, 1f)) moved(Offset.Zero, 0f, side * r * flap, r) {
            drawPath(wing, color, alpha)
            drawPath(wing, Color(0xFF10160F), alpha * 0.75f, Stroke(0.12f))
            drawCircle(Color.White, 0.13f, Offset(0.75f, -0.55f), alpha * 0.8f)
        }
        drawLine(Color(0xFF10160F), Offset(0f, -r * 0.45f), Offset(0f, r * 0.5f), r * 0.18f, StrokeCap.Round, alpha = alpha)
    }

    override val shines get() = !dark
    override fun DrawScope.light(stage: Stage, dot: Int) = beams(Offset(size.width * 0.75f, -px(260f)), Color(0xFFF6FFD0), stage.t, 0.34f)

    override fun DrawScope.weather(stage: Stage, near: Boolean, force: Float) {
        val way = stage.way
        if (near) {
            drift(7, 900, way, 34f, 46f) { i, x, y ->
                moved(Offset(x, y), way * 40 + i * 70, px(13f) * (0.35f + abs(cos(way + i))), px(20f)) { drawPath(drop, greens[i % 4], force * 0.8f) }
            }
            repeat(3) { i ->
                val p = loop(way * 0.4f + i * 1.7f, 5f)
                val at = Offset((p * 1.3f - 0.15f) * size.width, size.height * (0.25f + 0.27f * i) + px(44f) * sin(p * 9 + i))
                butterfly(at, px(15f), 0.25f + 0.75f * abs(sin(stage.t * 11 + i)), wings[(i + 1) % 4], 55f + 25 * cos(p * 9 + i), force)
            }
            return
        }
        if (dark) drift(26, 30, way, 3f, -4f) { i, x, y ->
            firefly(Offset(x + px(14f) * sin(way * 0.5f + i), y), wave(stage.t, 2.2f + noise(i) * 3, noise(i + 9)).pow(2), if (i % 3 == 0) accent else Color(0xFFD8FF7A), 0.8f + noise(i))
        } else {
            drift(9, 60, way, 5f, 15f) { i, x, y ->
                moved(Offset(x + px(16f) * sin(way * 0.6f + i), y), way * 24 + i * 50, px(4.5f) * (0.3f + abs(cos(way * 0.8f + i))), px(8f)) { drawPath(drop, greens[i % 4], 0.9f) }
            }
            repeat(2) { i ->
                val p = loop(way + i * 13, 26f)
                val at = Offset((if (i == 0) p else 1 - p) * (size.width + px(80f)) - px(40f), px(54f) + px(24f) * sin(p * 21 + i) + size.height * 0.45f * i)
                butterfly(at, px(9f), 0.25f + 0.75f * abs(sin(stage.t * 8 + i)), wings[i], (if (i == 0) 1 else -1) * (60f + 25 * cos(p * 21 + i)))
            }
        }
    }

    /** The bill of the toucan has its own colour. */
    private fun DrawScope.toucan(foot: Offset, h: Float, tilt: Float, flip: Boolean) {
        val bird = Glyphs.animal("toucan")
        animal(bird, foot, h, beast, flip, tilt)
        val k = h / Animal.HEIGHT
        moved(foot, tilt, if (flip) -k else k, k) {
            drawContext.transform.translate(-bird.width / 2, -Animal.HEIGHT)
            clipRect(112f, -5f, 185f, 32f) { silhouette(bird, accent, h) }
        }
    }

    override fun DrawScope.edge(stage: Stage) {
        val h = px(46f)
        val nod = if (loop(stage.t, 6f) < 0.14f) sin(loop(stage.t, 6f) / 0.14f * TURN) * 6 else 0f
        clipRect(0f, -h * 2, size.width, 0f) {
            halo(Offset(size.width - px(58f), -h * 0.4f), h)
            toucan(Offset(size.width - px(58f), h * 0.29f - stage.flash(700f) * h * 0.25f), h, nod, true)
        }
        visit("jaguar", stage.way, 44f, 4f, 15f, 0.12f, 0.7f, 31f)
        frog(stage.way)
    }

    /** Jumps over the edge in four leaps, and rests in between. */
    private fun DrawScope.frog(way: Float) {
        val p = (loop(way, 44f) * 44 - 25) / 13
        if (p !in 0f..1f) return
        val leap = p * 5
        val q = loop(leap, 1f).part(0.6f, 1f)
        val h = px(19f)
        val x = size.width * (0.72f - 0.12f * (floor(leap) + q))
        val up = minOf(p.part(0f, 0.04f), 1 - p.part(0.95f, 1f))
        clipRect(0f, -h * 4, size.width, 0f) { animal(Glyphs.animal("frog"), Offset(x, h * (1 - up) - 4 * q * (1 - q) * px(20f)), h, if (dark) Color(0xFFB7F36B) else Color(0xFFC9F27A), true, (0.5f - q) * 26 * (if (q > 0f && q < 1f) 1 else 0)) }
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

    override fun DrawScope.walker(foot: Offset, t: Float) = walk("jaguar", foot, px(19f), t * 1.1f, color = colors.primary)

    override fun DrawScope.chase(time: Float) {
        drawRect(Brush.verticalGradient(if (dark) listOf(Color(0xFF0B2A20), Color(0xFF17503A)) else listOf(Color(0xFFBFE8A0), Color(0xFF3F9A58))))
        disc(Offset(size.width * 0.78f, px(17f)), px(10f), if (dark) Color(0xFFF3F6D8) else Color(0xFFFFF6B8))
        val back = if (dark) Color(0xFF124232) else Color(0xFF2F8049)
        val ink = if (dark) Color(0xFF04150D) else Color(0xFF0C3A20)
        pass(time * 26, 34f) { n, x -> plant(Offset(x, size.height - px(8f)), px(30f + 16 * noise(n)), n, back, time) }
        ground(time * 26, 6f, 6f, back)
        pass(time * 95, 78f) { n, x -> plant(Offset(x, size.height - px(3f)), px(38f + 14 * noise(n + 70)), n, lerp(back, ink, 0.55f), time) }
        ground(time * 95, 3f, 5f, ink)
        val y = size.height - px(7f)
        walk("jaguar", Offset(size.width * 0.36f + px(8f) * sin(time * 0.9f), y), px(30f), time * 4.2f, color = if (dark) Color(0xFFFFC46B) else ink, lean = 5f, hop = 0.12f)
        val q = loop(time, 0.62f)
        animal(Glyphs.animal("frog"), Offset(size.width * 0.66f + px(10f) * sin(time * 0.9f + 0.8f), y - 4 * q * (1 - q) * px(19f)), px(16f), if (dark) Color(0xFFB7F36B) else Color(0xFFE9FF9B), false, (q - 0.5f) * 44)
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
        val bird = Glyphs.animal("toucan")
        val shake = sin(t * 26) * 5 * wave(t, 1.4f)
        val k = px(108f) / Animal.HEIGHT
        moved(middle + Offset(0f, px(58f)), shake, k) {
            drawContext.transform.translate(-bird.width / 2 - 8, -Animal.HEIGHT)
            silhouette(bird, Color(0xFF0D2016), px(108f))
            clipRect(112f, -5f, 185f, 32f) { silhouette(bird, Color(0xFFFF8F1F), px(108f)) }
        }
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

/** Poolgebied: snow and penguins on the ice by day; northern lights, a polar bear and reindeer by night. */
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
    override val beast = if (dark) Color(0xFFDCEEFC) else Color(0xFF14304A)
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

    override fun DrawScope.edge(stage: Stage) {
        if (dark) {
            sit("reindeer", Offset(size.width - px(46f), 1f), px(44f), stage.t, flip = true, happy = stage.flash(700f))
            visit("polarbear", stage.way, 40f, 5f, 21f, 0.14f, 0.66f, 32f, step = 0.7f)
            return
        }
        // Two penguins and a small one: a walk to the other side, a rest, and back.
        val q = loop(stage.way, 48f) * 4
        val leg = floor(q).toInt()
        val p = (q - leg).let { it * it * (3 - 2 * it) }
        val at = when (leg) { 0 -> 1f; 1 -> 1 - p; 2 -> 0f; else -> p }
        val back = leg < 2
        val gait = if (leg % 2 == 1) p * 26 else 0f
        val joy = stage.flash(900f) * abs(sin(stage.arrived * 0.012f)) * px(10f)
        listOf(Triple("penguin2", 37f, 0f), Triple("penguin", 35f, 26f), Triple("penguin", 20f, 47f)).forEachIndexed { i, (name, h, far) ->
            val x = px(58f) + at * (size.width * 0.42f) + size.width * 0.12f + px(if (back) far else -far)
            clipRect(0f, -px(80f), size.width, 0f) {
                animal(Glyphs.animal(name), Offset(x, 1 - abs(sin(gait * PI.toFloat() + i)) * px(1.6f) * (if (gait > 0) 1 else 0) - joy), px(h), beast, back, sin(gait * PI.toFloat() + i) * (if (gait > 0) 8 else 0), 1 + 0.015f * sin(stage.t * 2 + i))
            }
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

    override fun DrawScope.walker(foot: Offset, t: Float) = if (dark) walk("polarbear", foot, px(17f), t, color = colors.primary) else walk("penguin", foot, px(22f), t * 1.4f, color = colors.primary, lean = 8f)

    override fun DrawScope.chase(time: Float) {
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
            repeat(3) { i -> walk("reindeer", Offset(size.width * (0.62f - 0.17f * i) + px(5f) * sin(time + i), size.height - px(6f)), px(33f - i), time * 3.6f + i * 0.4f, color = Color(0xFF04101C), lean = 5f, hop = 0.16f) }
        } else {
            drawRect(Brush.verticalGradient(listOf(Color(0xFF9CD0F2), Color(0xFFE9F6FD))))
            pass(time * 24, 62f) { n, x -> plant(Offset(x, size.height - px(8f)), px(22f + 18 * noise(n)), n, Color(0xFF79B4DB), time) }
            fun slope(x: Float) = size.height - px(13f) - px(5f) * sin(x / px(70f) + time * 2.6f) // the ice goes up and down under them
            drawPath(Path().apply { moveTo(0f, size.height); for (i in 0..40) (size.width * i / 40).let { lineTo(it, slope(it)) }; lineTo(size.width, size.height); close() }, Color.White)
            repeat(3) { i ->
                val x = size.width * (0.72f - 0.23f * i) + px(16f) * sin(time * 0.8f + i * 1.7f)
                val turn = loop(time + i * 1.3f, 4f)
                val down = if (turn < 0.7f) 1f else 1 - sin((turn - 0.7f) / 0.3f * PI.toFloat()) // mostly on the belly, now and then on the feet
                val lean = cos(x / px(70f) + time * 2.6f) * 8
                moved(Offset(x, slope(x) - px(6.5f) * down), lean) {
                    animal(Glyphs.animal("penguin"), Offset(-px(13f) * down, px(1f)), px(28f - i * 2), Color(0xFF14304A), false, 84 * down)
                }
                repeat(4) { k ->
                    val s = loop(time * 1.4f + k * 0.25f + i * 0.4f, 1f)
                    drawCircle(Color.White, px(2.6f) * (1 - s), Offset(x - px(16f) - s * px(30f), slope(x) - px(3f) - px(12f) * s * (1 - s) * 4 * noise(k + i)), 0.95f)
                }
            }
        }
        repeat(24) { i -> drawCircle(Color.White, px(1f + noise(i)), Offset((noise(i + 5) * size.width - time * px(70f) * (0.6f + noise(i))).mod(size.width), (noise(i + 60) * size.height + time * px(28f)).mod(size.height)), 0.85f) }
    }

    override fun DrawScope.wake(t: Float) {
        val middle = center + Offset(0f, -px(6f))
        disc(middle, px(62f), if (dark) Color(0xFFE6F3FF) else Color(0xFFFFFFFF))
        repeat(6) { i -> emblem(middle + Offset(sin(i * TURN / 6 + t * 0.25f), -cos(i * TURN / 6 + t * 0.25f)) * px(86f), px(10f), if (dark) Color(0xFFBFE4FF) else Color(0xFF3E8FC7), t * 40) }
        val ink = Color(0xFF10283C)
        val y = middle.y + px(56f)
        if (dark) animal(Glyphs.animal("polarbear"), Offset(middle.x, y), px(66f), ink, false, sin(t * 22) * 3 * wave(t, 1.4f))
        else for (i in 0..2) {
            val up = abs(sin(t * 5.2f + i * 0.9f)) * px(16f)
            animal(Glyphs.animal(if (i == 1) "penguin2" else "penguin"), Offset(middle.x + px((i - 1) * 40f), y - up), px(if (i == 1) 70f else 56f), ink, i == 2, sin(t * 10.4f + i) * 7)
        }
        drawPath(Path().apply { moveTo(middle.x - px(84f), y); lineTo(middle.x + px(80f), y - 2); lineTo(middle.x + px(56f), y + px(18f)); lineTo(middle.x + px(10f), y + px(12f)); lineTo(middle.x - px(40f), y + px(22f)); close() }, if (dark) Color(0xFFBFE0F5) else Color(0xFFDDF1FC))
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

/** Bos: falling leaves in the morning sun with a fox, a hare and a squirrel; an owl and deer by moonlight. */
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
    override val beast = if (dark) Color(0xFFF7DDBD) else Color(0xFF3B1E0B)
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
            drift(12, 300, way, 3f, -3f) { i, x, y -> firefly(Offset(x, y), wave(stage.t, 2.6f + noise(i) * 3, noise(i)).pow(2), Color(0xFFFFE08A)) }
            // the owl crosses the sky
            val p = loop(way + 6, 38f) / 0.3f
            if (p < 1f) float("owlfly", Offset(p * (size.width + px(120f)) - px(60f), px(70f) - px(26f) * sin(p * PI.toFloat())), px(38f), -4f, squash = 0.72f + 0.28f * sin(stage.t * 5.5f), color = Color(0xFF0D0806))
        }
    }

    override fun DrawScope.edge(stage: Stage) {
        val joy = stage.flash(800f)
        if (dark) {
            val h = px(46f)
            clipRect(0f, -h * 2, size.width, 0f) { sit("owl", Offset(size.width - px(50f), 0f), h, stage.t, sink = 0.1f, happy = joy) }
            visit("deer", stage.way, 52f, 3f, 17f, 0.12f, 0.68f, 48f, step = 0.5f)
            visit("doe", stage.way, 52f, 5.4f, 17f, 0.10f, 0.62f, 38f, step = 0.5f)
            visit("fox", stage.way, 52f, 31f, 13f, 0.7f, 0.12f, 25f)
            return
        }
        sit("squirrel", Offset(size.width - px(48f), 1f), px(33f), stage.t * 1.6f, flip = true, happy = joy)
        visit("fox", stage.way, 46f, 3f, 14f, 0.14f, 0.68f, 27f)
        hare(stage.way)
        visit("deer", stage.way, 46f, 35f, 9f, 0.66f, 0.2f, 47f, step = 0.5f)
    }

    /** Hops, and sits up straight in between. */
    private fun DrawScope.hare(way: Float) {
        val p = (loop(way, 46f) * 46 - 20) / 12
        if (p !in 0f..1f) return
        val leap = p * 7
        val q = loop(leap, 1f).part(0.5f, 1f)
        val h = px(28f)
        val up = minOf(p.part(0f, 0.04f), 1 - p.part(0.95f, 1f))
        clipRect(0f, -h * 4, size.width, 0f) { animal(Glyphs.animal("hare"), Offset(size.width * (0.14f + 0.075f * (floor(leap) + q)), h * (1 - up) + 1 - 4 * q * (1 - q) * px(15f)), h, beast, false, if (q > 0f && q < 1f) (q - 0.3f) * 34 else 0f) }
    }

    override fun hill(x: Float, t: Float) = 0.5f + 0.34f * sin(x * 0.03f) + 0.14f * sin(x * 0.083f + 2)

    /** A tree with a round top. */
    override fun DrawScope.plant(foot: Offset, h: Float, n: Int, color: Color, t: Float) {
        drawLine(color, foot + Offset(0f, 2f), Offset(foot.x, foot.y - h * 0.5f), h * 0.1f, StrokeCap.Round)
        val sway = h * 0.015f * sin(t * 1.3f + n)
        val r = h * (0.24f + 0.04f * noise(n))
        for ((x, y, k) in CROWN) drawCircle(color, r * k, Offset(foot.x + x * h + sway, foot.y - y * h))
    }

    override fun DrawScope.walker(foot: Offset, t: Float) = if (dark) walk("deer", foot, px(27f), t, color = colors.primary) else walk("fox", foot, px(17f), t * 1.2f, color = colors.primary)

    override fun DrawScope.chase(time: Float) {
        drawRect(Brush.verticalGradient(if (dark) listOf(Color(0xFF1B1626), Color(0xFF4A3140)) else listOf(Color(0xFFFFE9B0), Color(0xFFF3A84A))))
        disc(Offset(size.width * 0.8f, px(18f)), px(10f), if (dark) Color(0xFFFFF3D6) else Color(0xFFFFFBE6))
        val far = if (dark) Color(0xFF3A2A38) else Color(0xFFDC8428)
        val mid = if (dark) Color(0xFF251A22) else Color(0xFFB9581A)
        val ink = if (dark) Color(0xFF0C0708) else Color(0xFF45200A)
        pass(time * 24, 22f) { n, x -> plant(Offset(x, size.height - px(9f)), px(26f + 14 * noise(n)), n, far, time) }
        ground(time * 24, 7f, 6f, far)
        pass(time * 90, 66f) { n, x -> plant(Offset(x, size.height - px(5f)), px(40f + 14 * noise(n + 9)), n, mid, time) }
        ground(time * 90, 3f, 5f, ink)
        val y = size.height - px(6f)
        if (dark) float("owlfly", Offset(size.width * 0.5f + px(60f) * sin(time * 0.7f), px(17f) + px(3f) * sin(time * 2)), px(22f), 0f, flip = cos(time * 0.7f) < 0, squash = 0.7f + 0.3f * sin(time * 9), color = Color(0xFFFFE3C2))
        walk("fox", Offset(size.width * 0.34f + px(9f) * sin(time * 0.8f), y), px(25f), time * 4.6f, color = if (dark) Color(0xFFFF9A4D) else Color(0xFF7A2C06), lean = 5f, hop = 0.12f)
        val q = loop(time, 0.55f)
        animal(Glyphs.animal("hare"), Offset(size.width * 0.66f + px(12f) * sin(time * 0.8f + 0.9f), y - 4 * q * (1 - q) * px(15f)), px(23f), if (dark) Color(0xFFFFE3C2) else ink, false, 18 + (q - 0.5f) * 40)
        repeat(9) { i -> fall(i, (noise(i) * size.width - time * px(110f) * (0.7f + noise(i + 4))).mod(size.width), (noise(i + 20) * size.height + time * px(26f)).mod(size.height), time * 2, px(5f)) }
    }

    override fun DrawScope.wake(t: Float) {
        val middle = center + Offset(0f, -px(6f))
        disc(middle, px(64f), if (dark) Color(0xFFFFF1D0) else Color(0xFFFFD87A))
        val ink = Color(0xFF2B1508)
        val y = middle.y + px(56f)
        for (side in listOf(-1, 1)) plant(Offset(middle.x + side * px(80f), y + px(4f)), px(92f), side + 3, autumn[if (side < 0) 1 else 0], t)
        repeat(8) { i -> fall(i, middle.x + px(150f) * (noise(i) - 0.5f), middle.y - px(80f) + px(150f) * loop(t + i * 0.7f, 5f), t, px(7f)) }
        if (dark) animal(Glyphs.animal("owl"), Offset(middle.x, y + px(8f)), px(112f), ink, false, sin(t * 26) * 5 * wave(t, 1.4f), 1 + 0.03f * sin(t * 13))
        else animal(Glyphs.animal("deer"), Offset(middle.x, y), px(104f), ink, false, sin(t * 26) * 2.5f * wave(t, 1.4f))
        drawOval(ink, Offset(middle.x - px(86f), y - px(4f)), Size(px(172f), px(16f)))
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

/** Oceaan: light through the water, bubbles and a school of fish; a turtle and dolphins. */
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
    override val beast = if (dark) Color(0xFFC9F3F6) else Color(0xFF06394F)
    override val accent = if (dark) Color(0xFFFFA184) else Color(0xFFFF7A52)
    override val form = Form.PEBBLE

    /** A starfish. */
    override val sign by lazy { around(80) { a -> 0.62f + 0.34f * cos(a * 5) } }

    private val fish by lazy {
        Path().apply {
            moveTo(1f, 0f)
            cubicTo(0.6f, -0.55f, -0.2f, -0.5f, -0.6f, -0.05f)
            lineTo(-1f, -0.4f)
            lineTo(-0.88f, 0f)
            lineTo(-1f, 0.4f)
            lineTo(-0.6f, 0.05f)
            cubicTo(-0.2f, 0.5f, 0.6f, 0.55f, 1f, 0f)
            close()
        }
    }

    private fun DrawScope.bubble(at: Offset, r: Float, alpha: Float) {
        drawCircle(Color.White, r, at, alpha * 0.22f)
        drawCircle(Color.White, r, at, alpha * 0.8f, Stroke(px(0.9f)))
        drawCircle(Color.White, r * 0.22f, at + Offset(-r * 0.38f, -r * 0.38f), alpha)
    }

    private fun DrawScope.school(t: Float, at: Offset, n: Int, r: Float, color: Color, back: Boolean = false) = repeat(n) { i ->
        val x = at.x + (noise(i) - 0.5f) * r * 16 + sin(t * 1.3f + i) * r
        val y = at.y + (noise(i + 30) - 0.5f) * r * 9 + sin(t * 1.7f + i * 2) * r * 0.6f
        moved(Offset(x, y), 5 * sin(t * 2 + i), r * (if (back) -1 else 1) * (1 + 0.08f * sin(t * 12 + i)), r) { drawPath(fish, color) }
    }

    override val shines get() = true
    override fun DrawScope.light(stage: Stage, dot: Int) = beams(Offset(size.width * 0.47f, -px(330f)), if (dark) Color(0xFF9FD8FF) else Color.White, stage.t, if (dark) 0.3f else 0.5f, 7)

    override fun DrawScope.weather(stage: Stage, near: Boolean, force: Float) {
        val way = stage.way
        if (near) return drift(22, 650, way, 4f, -78f) { i, x, y -> bubble(Offset(x + px(9f) * sin(way * 2 + i), y), px(4f + 11 * noise(i)), force) }
        drift(20, 90, way, 0f, -24f) { i, x, y -> bubble(Offset(x + px(7f) * sin(way * 1.4f + i), y), px(1.8f + 4 * noise(i + 2)), 0.75f) }
        val p = loop(way + 4, 34f)
        school(stage.t, Offset(p * (size.width + px(260f)) - px(130f), px(78f) + px(20f) * sin(p * 9)), 13, px(5.5f), if (dark) Color(0xFF9BE8F0) else Color(0xFF0A5876))
        school(stage.t, Offset(size.width + px(130f) - loop(way, 47f) * (size.width + px(260f)), size.height * 0.93f), 9, px(6.5f), accent, back = true)
        if (dark) drift(20, 500, way, 2f, -2f) { i, x, y -> firefly(Offset(x, y), wave(stage.t, 2f + noise(i) * 3, noise(i)).pow(2), Color(0xFF6CF7FF), 0.7f) }
    }

    override fun DrawScope.edge(stage: Stage) {
        // the turtle swims to and fro above the edge
        val lap = loop(stage.way + 9, 50f)
        val there = lap < 0.5f
        val p = if (there) lap * 2 else 2 - lap * 2
        val stroke = sin(stage.way * 1.8f)
        float("turtle", Offset(size.width * (0.16f + 0.66f * p), -px(27f) + px(4f) * sin(stage.way * 0.9f)), px(36f), (if (there) 1 else -1) * (14 + 5 * stroke), flip = !there, squash = 0.95f + 0.05f * stroke)
        // now and then a dolphin jumps over it
        val q = (loop(stage.way, 17f) * 17 - 9) / 1.9f
        val jump = if (stage.arrived < 1500f) stage.arrived / 1500f else q
        if (jump in 0f..1f) clipRect(-px(16f), -px(120f), size.width + px(16f), 0f) { leap(jump, size.width * 0.28f, size.width * 0.72f, px(20f), px(62f), px(30f)) }
    }

    private fun DrawScope.leap(p: Float, a: Float, b: Float, base: Float, high: Float, h: Float, color: Color = beast) =
        float("dolphin", Offset(a + (b - a) * p, base - high * 4 * p * (1 - p)), h, -58 + 104 * p, color = color)

    override fun hill(x: Float, t: Float) = 0.5f + 0.32f * sin(x * 0.06f + t * 1.6f) + 0.18f * sin(x * 0.13f - t * 1.1f)

    /** Sea grass that moves with the water. */
    override fun DrawScope.plant(foot: Offset, h: Float, n: Int, color: Color, t: Float) = repeat(4) { i ->
        val x = foot.x + (i - 1.5f) * h * 0.17f
        val high = h * (0.65f + 0.35f * noise(n + i * 7))
        val bend = h * 0.2f * sin(t * 1.5f + n + i * 0.7f)
        drawPath(Path().apply { moveTo(x, foot.y + 2); cubicTo(x - bend, foot.y - high * 0.35f, x + bend, foot.y - high * 0.7f, x + bend * 0.6f, foot.y - high) }, color, style = Stroke(h * 0.11f, cap = StrokeCap.Round))
    }

    override fun DrawScope.walker(foot: Offset, t: Float) = float("turtle", Offset(foot.x, foot.y - px(12f) + px(1.5f) * sin(t * 2)), px(22f), 16 + 5 * sin(t * 2.4f), color = colors.primary)

    override fun DrawScope.chase(time: Float) {
        drawRect(Brush.verticalGradient(if (dark) listOf(Color(0xFF0B2B45), Color(0xFF2B5F86)) else listOf(Color(0xFF8FD8F0), Color(0xFFFFE9C9))))
        disc(Offset(size.width * 0.8f, px(20f)), px(11f), if (dark) Color(0xFFF0FAFF) else Color(0xFFFFFBE0))
        ground(time * 20, 17f, 7f, if (dark) Color(0xFF12496B) else Color(0xFF3FB3C7), time)
        val ink = if (dark) Color(0xFFBDEFF5) else Color(0xFF063F58)
        repeat(3) { i ->
            val turn = time / 1.5f + i * 0.36f
            val p = loop(turn, 1f).part(0f, 0.72f)
            val a = size.width * (0.02f + 0.27f * i + 0.05f * noise(floor(turn).toInt()))
            if (p > 0f && p < 1f) {
                leap(p, a, a + px(116f), size.height + px(4f), px(46f), px(24f), ink)
                for ((at, q) in listOf(a + px(14f) to p.part(0f, 0.35f), a + px(102f) to p.part(0.78f, 1f))) if (q > 0f && q < 1f) repeat(6) { k ->
                    drawCircle(Color.White, px(2.2f) * (1 - q), Offset(at + px((k - 2.5f) * 6f) * q, size.height - px(16f) - px(18f + 9 * noise(k)) * 4 * q * (1 - q)))
                }
            }
        }
        ground(time * 60, 11f, 7f, if (dark) Color(0xFF0B3450) else Color(0xFF1590A8), time * 1.4f)
        ground(time * 95, 4f, 7f, if (dark) Color(0xFF06223A) else Color(0xFF066F88), time * 1.8f)
    }

    override fun DrawScope.wake(t: Float) {
        val middle = center + Offset(0f, -px(8f))
        disc(middle, px(62f), if (dark) Color(0xFFDDF6FF) else Color(0xFFFFF0B0))
        repeat(9) { i -> val s = loop(t * 0.5f + noise(i), 1f); bubble(Offset(middle.x + px(170f) * (noise(i + 3) - 0.5f), middle.y + px(70f) - s * px(160f)), px(3f + 6 * noise(i)), 1 - s) }
        val sea = middle.y + px(48f)
        clipRect(middle.x - px(110f), -px(40f), middle.x + px(110f), sea) { leap(loop(t, 1.7f), middle.x - px(76f), middle.x + px(76f), sea + px(26f), px(104f), px(62f), Color(0xFF05303F)) }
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

/** Woestijn: sand in the wind and a caravan by day; stars, a desert fox and a scorpion by night. */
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
    override val beast = if (dark) Color(0xFFFCDDBE) else Color(0xFF4A2309)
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

    override fun DrawScope.edge(stage: Stage) {
        val joy = stage.flash(800f)
        if (dark) {
            sit("foxsit", Offset(size.width - px(60f), 1f), px(34f), stage.t, flip = true, happy = joy)
            visit("scorpion", stage.way, 46f, 4f, 16f, 0.16f, 0.62f, 21f, step = 0.25f, hop = 0.02f)
            visit("camel2", stage.way, 46f, 26f, 17f, 0.16f, 0.64f, 40f)
            return
        }
        // a caravan: three camels come by, one after the other
        listOf("camel2" to 42f, "camel" to 39f, "camel2" to 30f).forEachIndexed { i, (name, h) -> visit(name, stage.way, 48f, 2 + i * 2.6f, 24f, 0.13f, 0.86f, h) }
        val x = size.width * 0.72f
        val look = (loop(stage.way, 48f) * 48 - 34) / 9 // the fox looks over the edge
        if (look in 0f..1f || joy > 0f) clipRect(0f, -px(70f), size.width, 0f) {
            val up = maxOf(minOf(look.part(0f, 0.1f), 1 - look.part(0.9f, 1f)) * (if (look in 0f..1f) 1 else 0), joy)
            animal(Glyphs.animal("foxsit"), Offset(x, px(36f) * (1 - up.soft())), px(34f), beast, sin(stage.t * 0.8f) > 0)
        }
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

    override fun DrawScope.walker(foot: Offset, t: Float) = walk("camel2", foot, px(24f), t * 0.9f, color = colors.primary)

    override fun DrawScope.chase(time: Float) {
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
        fun top(x: Float) = size.height - px(3f + 7 * hill(x / density + way, 0f))
        repeat(4) { i ->
            val x = size.width * (0.78f - 0.2f * i)
            walk(if (i % 2 == 0) "camel2" else "camel", Offset(x, (top(x - px(8f)) + top(x + px(8f))) / 2 + px(1.5f)), px(if (i == 3) 21f else 29f), time * 2.2f + i * 0.5f, color = if (dark) Color(0xFFF9CFA6) else Color(0xFF4A1E07), lean = 4f)
        }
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
        val ink = Color(0xFF3A1905)
        val y = middle.y + px(52f)
        if (dark) animal(Glyphs.animal("foxsit"), Offset(middle.x, y), px(80f), ink, false, sin(t * 26) * 4 * wave(t, 1.4f))
        else animal(Glyphs.animal("camel"), Offset(middle.x, y), px(88f), ink, false, sin(t * 26) * 3 * wave(t, 1.4f))
        drawPath(Path().apply { moveTo(middle.x - px(100f), y + px(16f)); quadraticTo(middle.x - px(30f), y - px(14f), middle.x + px(30f), y); quadraticTo(middle.x + px(70f), y + px(2f), middle.x + px(104f), y + px(16f)); close() }, if (dark) Color(0xFF6B3F5C) else Color(0xFFD9803A))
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
