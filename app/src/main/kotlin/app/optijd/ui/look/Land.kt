package app.optijd.ui.look

import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.sin

/** The shape of blocks and buttons: a leaf, a block of ice, a round pebble or a worn stone. */
internal enum class Form {
    LEAF, ICE, PEBBLE, STONE;

    fun path(size: Size, r: Float, inset: Float = 0f): Path {
        val box = Rect(inset, inset, size.width - inset, size.height - inset)
        val most = minOf(box.width, box.height) / 2
        val round = minOf(r - inset, most).coerceAtLeast(0f)
        return when (this) {
            LEAF -> Path().apply { addRoundRect(RoundRect(box, CornerRadius(round), CornerRadius(round * 0.35f), CornerRadius(round), CornerRadius(round * 0.35f))) }
            PEBBLE -> Path().apply { addRoundRect(RoundRect(box, CornerRadius(round))) }
            STONE -> smooth(size, r, inset)
            ICE -> Path().apply { // no two corners break off in the same way
                val c = round * 0.8f
                moveTo(box.left + c * 0.9f, box.top)
                lineTo(box.right - c * 0.55f, box.top)
                lineTo(box.right, box.top + c * 0.75f)
                lineTo(box.right, box.bottom - c * 0.6f)
                lineTo(box.right - c, box.bottom)
                lineTo(box.left + c * 0.6f, box.bottom)
                lineTo(box.left, box.bottom - c * 0.7f)
                lineTo(box.left, box.top + c * 0.5f)
                close()
            }
        }
    }

    fun shape(r: Dp): CornerBasedShape = when (this) {
        LEAF -> RoundedCornerShape(r, r * 0.35f, r, r * 0.35f)
        ICE -> CutCornerShape(r * 0.5f, r * 0.4f, r * 0.55f, r * 0.35f)
        PEBBLE -> RoundedCornerShape(r)
        STONE -> SmoothShape(r)
    }
}

/**
 * One of the five places of Natuur: its photo and colours, the weather, who lives there and what grows there. By day and
 * ([dark]) by night, with other animals.
 */
internal abstract class Land(val dark: Boolean) {
    abstract val photo: Int
    abstract val soft: Int // the same photo, small and blurred: what you see through the blocks

    /** At night the photo is multiplied with this colour. */
    abstract val moon: Color
    abstract val colors: ColorScheme
    abstract val warning: Color

    /** Text right on the photo, and the glow behind it. */
    abstract val air: Color
    abstract val glow: Color

    /** The animals. */
    abstract val beast: Color
    abstract val accent: Color
    abstract val form: Form

    /** The sign of this place (a leaf, a snowflake …), 2 × 2 with the middle at 0, 0; [thin] = lines instead of a shape. */
    abstract val sign: Path
    open val thin get() = false

    /** Soft light behind everything: beams of the sun, northern lights ([dot]: see [Soft]). Only when it [shines]. */
    open val shines get() = false
    open fun DrawScope.light(stage: Stage, dot: Int) {}

    /** What falls, rises or flies; [near] = close to you, only while something happens ([force] 0 … 1). */
    abstract fun DrawScope.weather(stage: Stage, near: Boolean, force: Float)

    /** Who walks on the upper edge of the list: that is y = 0. */
    abstract fun DrawScope.edge(stage: Stage)

    /** How high the ground is at [x] (dp), 0 … 1. */
    abstract fun hill(x: Float, t: Float): Float
    abstract fun DrawScope.plant(foot: Offset, h: Float, n: Int, color: Color, t: Float)

    /** The animal that walks through your day; feet on [foot]. */
    abstract fun DrawScope.walker(foot: Offset, t: Float)

    /** What happens in the main button while it searches, [time] seconds long already. */
    abstract fun DrawScope.chase(time: Float)

    /** The picture of an alarm that rings. */
    abstract fun DrawScope.wake(t: Float)

    /** A row of a new list comes in ([p] 0 … 1). */
    abstract fun GraphicsLayerScope.settle(p: Float, i: Int)

    /** Structure in the full buttons, very light. */
    abstract fun DrawScope.grain(t: Float)

    fun DrawScope.emblem(at: Offset, r: Float, color: Color, turn: Float = 0f) = moved(at, turn, r) { if (thin) drawPath(sign, color, style = Stroke(0.2f, cap = StrokeCap.Round)) else drawPath(sign, color) }

    // What more than one place uses
    /** [n] things that drift over the whole screen, [vx] and [vy] dp a second; what leaves on one side comes back on the other. */
    protected inline fun DrawScope.drift(n: Int, seed: Int, way: Float, vx: Float, vy: Float, draw: (i: Int, x: Float, y: Float) -> Unit) {
        val out = px(30f)
        val w = size.width + 2 * out
        val h = size.height + 2 * out
        repeat(n) { i ->
            val own = 0.6f + 0.8f * noise(seed + i * 3)
            draw(i, (noise(seed + i * 3 + 1) * w + way * own * px(vx)).mod(w) - out, (noise(seed + i * 3 + 2) * h + way * own * px(vy)).mod(h) - out)
        }
    }

    /** Things along the road that pass by, [gap] dp apart; n = always the same number for the same thing. */
    protected inline fun DrawScope.pass(way: Float, gap: Float, draw: (n: Int, x: Float) -> Unit) {
        val first = floor(way / gap).toInt()
        for (n in first..first + (size.width / px(gap)).toInt() + 2) draw(n, px(n * gap - way - gap * 0.5f))
    }

    /** An animal that walks: it goes up and down a little and leans with every step. */
    protected fun DrawScope.walk(name: String, foot: Offset, h: Float, gait: Float, flip: Boolean = false, color: Color = beast, lean: Float = 3f, hop: Float = 0.05f) =
        animal(Glyphs.animal(name), Offset(foot.x, foot.y - abs(sin(gait * PI.toFloat())) * h * hop), h, color, flip, sin(gait * PI.toFloat()) * lean)

    /** An animal that floats or flies, turned around its middle. */
    protected fun DrawScope.float(name: String, middle: Offset, h: Float, tilt: Float, flip: Boolean = false, squash: Float = 1f, color: Color = beast) = moved(middle, tilt) { animal(Glyphs.animal(name), Offset(0f, h / 2 * squash), h, color, flip, 0f, squash) }

    /**
     * Someone comes up from behind the edge, walks from [a] to [b] (parts of the width) and goes down again: [take] seconds long, from
     * second [begin] of every [lap].
     */
    protected fun DrawScope.visit(name: String, way: Float, lap: Float, begin: Float, take: Float, a: Float, b: Float, h: Float, step: Float = 0.45f, hop: Float = 0.05f) {
        val p = (loop(way, lap) * lap - begin) / take
        if (p !in 0f..1f) return
        val high = px(h)
        val up = minOf(p.part(0f, 0.06f), 1 - p.part(0.94f, 1f)).soft()
        val x = (a + (b - a) * p) * size.width
        clipRect(-px(20f), -high * 2, size.width + px(20f), 0f) {
            halo(Offset(x, high * (0.65f - up)), high * 1.1f)
            walk(name, Offset(x, high * 1.15f * (1 - up) + 1), high, abs(b - a) * size.width * p / (high * step), flip = b < a, hop = hop)
        }
    }

    /** Sits still, breathes, and looks up when something happens. */
    protected fun DrawScope.sit(name: String, foot: Offset, h: Float, t: Float, flip: Boolean = false, sink: Float = 0f, happy: Float = 0f) = clipRect(-px(20f), -h * 2, size.width + px(20f), 0f) {
        val nod = if (loop(t, 7f) < 0.12f) sin(loop(t, 7f) / 0.12f * PI.toFloat() * 2) * 4 else 0f
        halo(Offset(foot.x, foot.y - h * 0.4f), h * 1.1f)
        animal(Glyphs.animal(name), Offset(foot.x, foot.y + h * sink - happy * h * 0.2f), h, beast, flip, nod, 1 + 0.018f * sin(t * 2.2f))
    }

    /** Beams of light from [from], somewhere above the screen: several over each other, so that their edges are soft. */
    protected fun DrawScope.beams(from: Offset, color: Color, t: Float, strong: Float, n: Int = 5) {
        val far = size.height * 1.1f
        val light = Brush.radialGradient(0f to color, 0.3f to color.copy(alpha = 0.75f), 1f to color.copy(alpha = 0f), center = from, radius = far)
        repeat(n) { i ->
            val a = (0.3f + 0.4f * i / (n - 1f) + 0.02f * sin(t * 0.23f + i * 1.9f)) * PI.toFloat()
            val wide = 0.035f + 0.03f * noise(i + 40)
            val alpha = strong * (0.35f + 0.65f * wave(t, 6f + i, i * 0.3f)) / SOFT
            for (k in 1..SOFT) {
                val w = wide * k / SOFT
                drawPath(Path().apply {
                    moveTo(from.x, from.y)
                    lineTo(from.x + cos(a - w) * far, from.y + sin(a - w) * far)
                    lineTo(from.x + cos(a + w) * far, from.y + sin(a + w) * far)
                    close()
                }, light, alpha)
            }
        }
    }

    protected fun DrawScope.firefly(at: Offset, pulse: Float, color: Color, r: Float = 1f) {
        drawCircle(color, px(7f * r), at, 0.10f * pulse)
        drawCircle(color, px(3.4f * r), at, 0.25f * pulse)
        drawCircle(lerp(color, Color.White, 0.5f), px(1.3f * r), at, pulse)
    }

    /** The sun or the moon, with a soft edge of light. */
    protected fun DrawScope.disc(at: Offset, r: Float, color: Color) {
        drawCircle(Brush.radialGradient(listOf(color.copy(alpha = 0.55f), color.copy(alpha = 0f)), at, r * 2.4f), r * 2.4f, at)
        drawCircle(color, r, at)
        if (dark) { // craters
            drawCircle(Color.Black, r * 0.2f, at + Offset(-r * 0.35f, -r * 0.2f), 0.07f)
            drawCircle(Color.Black, r * 0.13f, at + Offset(r * 0.3f, r * 0.35f), 0.07f)
            drawCircle(Color.Black, r * 0.1f, at + Offset(r * 0.25f, -r * 0.45f), 0.07f)
        }
    }

    /** Ground up to the bottom, [high] dp of hills on top of [low] dp, moved by [way] dp. */
    protected fun DrawScope.ground(way: Float, low: Float, high: Float, color: Color, t: Float = 0f) {
        val path = Path().apply {
            moveTo(0f, size.height)
            val step = px(5f)
            var x = 0f
            while (x < size.width + step) {
                lineTo(x, size.height - px(low + high * hill(x / density + way, t)))
                x += step
            }
            lineTo(size.width + step, size.height)
            close()
        }
        drawPath(path, color)
    }

    protected fun GraphicsLayerScope.dp(n: Float) = n * density

    /** A soft spot behind an animal, so that you see it in front of any photo. */
    protected fun DrawScope.halo(at: Offset, r: Float) = drawCircle(Brush.radialGradient(listOf(glow.copy(alpha = 0.55f), glow.copy(alpha = 0f)), at, r), r, at)

    protected companion object {
        const val SOFT = 6

        /** A shape around the middle: [r] gives how far the edge is at every angle, 0 = up. */
        fun around(points: Int, r: (Float) -> Float) = Path().apply {
            repeat(points) { i ->
                val a = i * 2 * PI.toFloat() / points
                val x = sin(a) * r(a)
                val y = -cos(a) * r(a)
                if (i == 0) moveTo(x, y) else lineTo(x, y)
            }
            close()
        }

        /** A leaf from top to bottom: [wide] gives half its width at every height (0 … 1), and a stem. */
        fun leaf(wide: (Float) -> Float) = Path().apply {
            val n = 28
            moveTo(0f, -1f)
            for (i in 1..n) lineTo(wide(i / n.toFloat()), -1 + 1.7f * i / n)
            lineTo(0.05f, 1f)
            lineTo(-0.05f, 1f)
            for (i in n downTo 1) lineTo(-wide(i / n.toFloat()), -1 + 1.7f * i / n)
            close()
        }

        val drop by lazy { leaf { sin(it.toDouble().pow(0.8) * PI).toFloat() * 0.42f + 0.02f } }
    }
}

/** [n] dp in pixels. */
internal fun Density.px(n: Float) = n * density
