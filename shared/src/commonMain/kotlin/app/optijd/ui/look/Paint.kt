package app.optijd.ui.look

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.CompositingStrategy as LayerStrategy
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.optijd.model.Kind
import app.optijd.model.Plan
import app.optijd.time.between
import app.optijd.time.minutesBetween
import app.optijd.time.now
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.datetime.LocalDateTime

// Small tools that more than one look draws with.

/** Repeats 0 … 1 with [t], one round in [length] seconds. */
internal fun loop(t: Float, length: Float) = (t / length).let { it - floor(it) }

/** Up and down between 0 and 1, once in [length] seconds. */
internal fun wave(t: Float, length: Float, shift: Float = 0f) = 0.5f + 0.5f * sin((t / length + shift) * 6.2831855f)

/** Always the same "random" number (0 … 1) for [n]: things in the background keep their place. */
internal fun noise(n: Int): Float {
    val x = sin(n * 127.1f + 311.7f) * 43758.547f
    return x - floor(x)
}

/** Part [a] … [b] of a movement, as 0 … 1. */
internal fun Float.part(a: Float, b: Float) = ((this - a) / (b - a)).coerceIn(0f, 1f)

/** Starts fast and lands softly. */
internal fun Float.soft() = 1 - (1 - this) * (1 - this) * (1 - this)

/** Goes a little too far and comes back. */
internal fun Float.bounce(): Float {
    val x = this - 1
    return 1 + 2.2f * x * x * x + 1.2f * x * x
}

/** A corner that slowly begins to turn, like the edge of a phone: rounder to the eye than a piece of a circle. */
internal class SmoothShape(private val corner: CornerSize) : CornerBasedShape(corner, corner, corner, corner) {
    constructor(radius: Dp) : this(CornerSize(radius))

    override fun createOutline(size: Size, topStart: Float, topEnd: Float, bottomEnd: Float, bottomStart: Float, layoutDirection: LayoutDirection): Outline =
        Outline.Generic(smooth(size, topStart))

    override fun copy(topStart: CornerSize, topEnd: CornerSize, bottomEnd: CornerSize, bottomStart: CornerSize) = SmoothShape(topStart)
}

internal fun smooth(size: Size, radius: Float, inset: Float = 0f): Path {
    val w = size.width - inset * 2
    val h = size.height - inset * 2
    val r = min(radius - inset, min(w, h) / 2 / 1.528665f).coerceAtLeast(0f)
    val path = Path()
    // One corner, turned four times. (x, y) counts from the corner, in radii.
    fun corner(ox: Float, oy: Float, sx: Float, sy: Float, back: Boolean) {
        val p = floatArrayOf(1.528665f, 0f, 1.088493f, 0f, 0.868407f, 0f, 0.631494f, 0.074911f, 0.372824f, 0.169060f, 0.169060f, 0.372824f, 0.074911f, 0.631494f, 0f, 0.868407f, 0f, 1.088493f, 0f, 1.528665f)
        fun x(i: Int) = inset + ox + sx * r * p[if (back) 18 - i * 2 else i * 2]
        fun y(i: Int) = inset + oy + sy * r * p[if (back) 19 - i * 2 else i * 2 + 1]
        if (path.isEmpty) path.moveTo(x(0), y(0)) else path.lineTo(x(0), y(0))
        for (i in listOf(1, 4, 7)) path.cubicTo(x(i), y(i), x(i + 1), y(i + 1), x(i + 2), y(i + 2))
    }
    corner(w, 0f, -1f, 1f, false)
    corner(w, h, -1f, -1f, true)
    corner(0f, h, 1f, -1f, false)
    corner(0f, 0f, 1f, 1f, true)
    path.close()
    return path
}

/** What a [shadow] looks like; the same one fits every block that is wide and high enough. */
private data class Shade(val w: Int, val h: Int, val radius: Int, val blur: Int, val down: Int, val smooth: Boolean)

/** The last ones that were used, the oldest first. */
private val shades = LinkedHashMap<Shade, ImageBitmap>()

/**
 * A soft shadow around the block [on] with round corners, not under it (a see-through block would show it). Blurring costs a lot,
 * so it happens once, on a small picture; its corners stay as they are and the parts in between are stretched.
 */
internal fun DrawScope.shadow(on: Rect, radius: Float, color: Color, blur: Dp, down: Dp, smooth: Boolean = false) {
    val soft = blur.toPx()
    val out = (soft + down.toPx() / 2).roundToInt() * 2 // even, because the picture is half as large
    val corner = out + (radius * (if (smooth) 1.53f else 1f) / 2).roundToInt() * 2 + 2
    fun side(length: Float) = length.roundToInt().let { if (it > 2 * corner + 2) 2 * corner + 2 else it }
    val key = Shade(side(on.width), side(on.height), radius.roundToInt(), soft.roundToInt(), down.toPx().roundToInt(), smooth)
    val picture = shades.remove(key) ?: run {
        val whole = Size(key.w.toFloat(), key.h.toFloat())
        val shape = if (smooth) smooth(whole, radius) else Path().apply { addRoundRect(RoundRect(Rect(Offset.Zero, whole), CornerRadius(radius))) }
        shade(key.w + 2 * out, key.h + 2 * out, shape, out.toFloat(), down.toPx(), soft)
    }
    shades[key] = picture
    if (shades.size > 24) shades.remove(shades.keys.first())
    // From [0, end] of the picture to the block: whole, or in three parts.
    fun parts(length: Float, small: Int): List<IntArray> {
        val end = length.roundToInt() + 2 * out
        val a = out + corner
        return if (length.roundToInt() == small) listOf(intArrayOf(0, small + 2 * out, 0, end))
        else listOf(intArrayOf(0, a, 0, a), intArrayOf(a, a + 2, a, end - a), intArrayOf(a + 2, 2 * a + 2, end - a, end))
    }
    val x = on.left.roundToInt() - out
    val y = on.top.roundToInt() - out
    val rows = parts(on.height, key.h)
    val columns = parts(on.width, key.w)
    val paint = Paint()
    paint.color = color
    drawIntoCanvas { canvas ->
        rows.forEachIndexed { r, (top, bottom, toTop, toBottom) ->
            columns.forEachIndexed { c, (left, right, toLeft, toRight) ->
                val middle = rows.size == 3 && columns.size == 3 && r == 1 && c == 1 // nothing there
                if (!middle) canvas.drawImageRect(
                    picture, IntOffset(left / 2, top / 2), IntSize(right / 2 - left / 2, bottom / 2 - top / 2),
                    IntOffset(x + toLeft, y + toTop), IntSize(toRight - toLeft, toBottom - toTop), paint,
                )
            }
        }
    }
}

/**
 * For light without sharp edges, over the whole screen: drawn about 100 dots wide, and stretched while it is put on the screen. That
 * costs a fraction of the work, and nobody sees it. In [draw] everything is as large as on the screen; `dot` is one dot of the picture.
 */
@Composable
internal fun Soft(draw: DrawScope.(dot: Int) -> Unit) {
    var dot by remember { mutableIntStateOf(1) }
    Spacer(
        Modifier.layout { item, room ->
            dot = (room.maxWidth / 108).coerceAtLeast(1)
            val small = item.measure(Constraints.fixed((room.maxWidth + dot - 1) / dot, (room.maxHeight + dot - 1) / dot))
            layout(room.maxWidth, room.maxHeight) {
                small.placeWithLayer(0, 0) {
                    scaleX = dot.toFloat()
                    scaleY = scaleX
                    transformOrigin = TransformOrigin(0f, 0f)
                    compositingStrategy = CompositingStrategy.Offscreen
                }
            }
        }.drawBehind {
            val whole = size * dot.toFloat()
            scale(1f / dot, Offset.Zero) {
                drawContext.size = whole
                drawContext.canvas.withoutGrain { draw(dot) }
            }
        },
    )
}

/** Draws around [at] as 0, 0, turned and made larger. */
internal inline fun DrawScope.moved(at: Offset, turn: Float = 0f, sx: Float = 1f, sy: Float = sx, draw: DrawScope.() -> Unit) = withTransform({
    translate(at.x, at.y)
    if (turn != 0f) rotate(turn, Offset.Zero)
    if (sx != 1f || sy != 1f) scale(sx, sy, Offset.Zero)
}, draw)

/** What a list looks like as one line from getting up to being there. */
internal class Track(plan: Plan) {
    private val start = plan.items.first().time
    private val total = minutesBetween(start, plan.expected ?: plan.items.last().time).coerceAtLeast(1)

    /** Where each step begins (0 … 1), and the end. */
    val marks = plan.items.map { at(it.time).coerceIn(0f, 1f) }.dropLast(1) + 1f

    /** Which part is the trip: the train, or else the way there by car, bike or on foot. */
    val travel = plan.items.run { indexOfFirst { it.kind == Kind.TRAIN }.takeIf { it >= 0 } ?: indexOfFirst { it.kind == Kind.LEAVE } }

    private fun at(time: LocalDateTime) = minutesBetween(start, time).toFloat() / total

    /** Where you are now: 0 before you get up, 1 when you are there. */
    val now get() = at(LocalDateTime.now()).coerceIn(0f, 1f)
}

@Composable
internal fun rememberTrack(plan: Plan) = remember(plan) { Track(plan) }

/** Draws behind, redrawn for every tick of the stage it reads; on its own layer, so that nothing around it is redrawn with it. */
internal fun Modifier.paint(draw: DrawScope.() -> Unit) = graphicsLayer().drawBehind(draw)

/**
 * Behind everything in a block that you can see through: the same once more, vague and in [color], for [much] (0 … 1). On a photo words stay
 * readable that way. An iPhone blurs it; Android makes all of it small and puts it on the screen large, once: that makes it soft too and
 * costs next to nothing. It is on its own layer, so that scrolling does not make it again.
 */
@Composable
internal fun Modifier.cloud(color: Color, much: () -> Float): Modifier {
    val whole = rememberGraphicsLayer()
    val small = rememberGraphicsLayer()
    val glow = rememberGraphicsLayer()
    return graphicsLayer().drawWithContent {
        val k = much()
        if (k <= 0f) return@drawWithContent drawContent()
        val dot = 3.dp.toPx()
        whole.record { this@drawWithContent.drawContent() }
        vague(color, k, 2 * TIMES, dot * 0.65f)?.let {
            glow.record { drawLayer(whole) }
            glow.renderEffect = it
            drawLayer(glow)
            return@drawWithContent drawLayer(whole)
        }
        val room = IntSize((size.width / dot).roundToInt() + 2, (size.height / dot).roundToInt() + 2) // one dot around it, for the edges
        small.record(size = room) { translate(1f, 1f) { scale(1 / dot, Offset.Zero) { drawLayer(whole) } } }
        small.colorFilter = ColorFilter.tint(color)
        small.compositingStrategy = LayerStrategy.Offscreen
        small.alpha = k
        glow.record(size = room) {
            repeat(TIMES) { i -> // each a little beside the last one: together one smooth glow
                val turn = i * 0.785f
                translate(cos(turn) * 0.6f, sin(turn) * 0.6f) { drawLayer(small) }
            }
        }
        glow.compositingStrategy = LayerStrategy.Offscreen
        glow.pivotOffset = Offset.Zero
        glow.scaleX = dot
        glow.scaleY = dot
        translate(-dot, -dot) { drawLayer(glow) }
        drawLayer(whole)
    }
}

private const val TIMES = 8

internal val HAIR = 0.75.dp

internal fun Density.dot(n: Float) = (n * density).coerceAtLeast(1f)

/** The rectangle of this scope, [by] smaller on every side. */
internal fun DrawScope.box(by: Float = 0f) = Rect(by, by, size.width - by, size.height - by)
