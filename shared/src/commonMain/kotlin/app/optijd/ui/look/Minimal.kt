package app.optijd.ui.look

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Minimalistisch: one colour (that of your wallpaper) from light to dark, and nothing that can be left out: no edges, no icons
 * where there is a word. You choose how light the background is; everything else follows, and stays easy to read. What matters is bigger or
 * darker. The only things that move are a line, a dot and the light.
 */
class Minimal(phoneDark: Boolean, private val hue: Color, private val shade: Int? = null) :
    Style(if (shade == null) phoneDark else paper(hue, shade).luminance() < EVEN) {
    private val base = lerp(hue, if (dark) Color.White else Color.Black, 0.1f)
    private val pole = if (dark) Color.White else Color.Black
    private val far = if (dark) Color.Black else Color.White // the other end

    /** [k] from the paper (0) to the ink (1): all one colour. */
    private fun tint(k: Float): Color = when {
        shade != null -> lerp(paper(hue, shade), lerp(pole, hue, 0.14f * room), k)
        dark -> if (k < 0.5f) lerp(lerp(Color.Black, base, 0.09f), base, k * 1.1f) else lerp(base, Color.White, (k - 0.5f) * 1.7f)
        else -> if (k < 0.5f) lerp(lerp(Color.White, base, 0.11f), base, k * 1.5f) else lerp(base, Color.Black, (k - 0.5f) * 1.35f)
    }

    /** How much contrast there is to spare: 0 on a middle grey, where only pure black or white can be read, to 1. */
    private val room: Float = if (shade == null) 1f else ((contrast(paper(hue, shade), pole) - 5) / 7).coerceIn(0f, 1f)

    private val paper: Color = tint(0f)

    /** How light the background is, 0 … 100. */
    val level = paper.run { (100 * (red + green + blue) / 3).roundToInt() }
    private val ink = tint(1f)
    private val line = tint(0.17f)

    /**
     * The ground of a block: just as far from the paper as it takes to see where the list stops and the form begins. Away from the ink, so
     * what is on it is even easier to read; on (almost) white and black that is not possible, and it goes the other way.
     */
    private val sheet: Color = (listOf(0.4f, 0.55f, 0.7f, 0.85f, 1f).map { lerp(paper, far, it) } + List(40) { tint(0.04f + 0.01f * it) })
        .let { all -> all.firstOrNull { contrast(it, paper) >= if (dark) 1.22f else 1.14f } ?: all.last() }

    /** Tint [k], or as much darker (or lighter) as it takes to read it on a block. */
    private fun clear(k: Float): Color = generateSequence(k) { it + 0.02f }.takeWhile { it < 1f }.map(::tint).firstOrNull { contrast(it, sheet) >= 4.6f && contrast(it, paper) >= 4.6f } ?: ink

    private val full = clear(if (dark) 0.78f else 0.7f) // what is full: a button, what you chose
    private val onFull = lerp(paper, far, 0.85f)

    override val colors = palette(
        dark, ink = ink, faint = clear(if (dark) 0.62f else 0.56f), primary = full, onPrimary = onFull, chosen = tint(0.12f), onChosen = ink,
        back = paper, block = sheet, raised = tint(0.12f), line = line, error = ink, extra = clear(0.6f),
    )
    override val warning = ink
    override val type = letters(Fonts.jost, scale = 1.05f, headScale = 1.05f, tight = 0.1.sp, strong = FontWeight.Medium, normal = FontWeight.Normal)
    override val shapes = Shapes(RoundedCornerShape(4.dp), RoundedCornerShape(6.dp), RoundedCornerShape(8.dp), RoundedCornerShape(10.dp), RoundedCornerShape(12.dp))
    override val icons = 'm'

    override val side get() = 26.dp
    override val gap get() = TOP * 2 + 14.dp
    override val inner get() = 0.dp
    override val timeWidth get() = 66.dp
    override val chipHeight get() = 32.dp
    override val mainHeight get() = 58.dp
    override val toggle get() = DpSize(40.dp, 24.dp)
    override val chipIcons get() = false
    override val actionPad get() = 2.dp
    override val outdent get() = 12.dp
    override val fps get() = 12
    override val rush get() = 2f

    override fun slide(): AnimationSpec<Float> = spring(1f, 500f)
    override fun GraphicsLayerScope.pressed(press: Float) {
        alpha = 1 - 0.45f * press
    }

    override fun GraphicsLayerScope.arrive(stage: Stage, i: Int) {}

    /** A line is drawn, and the words come up from it. */
    override fun ContentDrawScope.arriving(stage: Stage, i: Int) {
        val p = stage.row(i, wait = 100f, each = 80f, take = 700f)
        if (p >= 1f) return drawContent()
        val y = size.height - 1.dp.toPx()
        val drawn = p.part(0f, 0.55f).soft()
        drawLine(tint(0.5f), Offset(0f, y), Offset(size.width * drawn, y), HAIR.toPx(), alpha = 1 - p.part(0.6f, 1f))
        val words = p.part(0.25f, 0.85f)
        if (words > 0f) {
            drawContext.canvas.saveLayer(Rect(0f, 0f, size.width, size.height), Paint().apply { alpha = words })
            drawContext.transform.translate(0f, (1 - words.soft()) * 6.dp.toPx())
            drawContent()
            drawContext.transform.translate(0f, -(1 - words.soft()) * 6.dp.toPx())
            drawContext.canvas.restore()
        }
    }

    override fun GraphicsLayerScope.aside(side: Float) {
        alpha = 1 - 0.7f * abs(side)
    }

    /** One soft light that goes over the paper, as if the sun moves past a window. */
    @Composable
    override fun Backdrop(stage: Stage) {
        Spacer(Modifier.fillMaxSize().paint {
            drawRect(paper)
            val at = Offset(size.width * (0.2f + 0.7f * wave(stage.way, 46f)), size.height * (0.18f + 0.5f * wave(stage.way, 61f, 0.3f)))
            val light = if (dark) tint(0.2f) else Color.White
            drawRect(Brush.radialGradient(listOf(light.copy(alpha = 0.3f * room), light.copy(alpha = 0f)), at, size.width * 0.95f))
        })
    }

    /** A sheet in almost the same tint: you see where the list stops and the form begins, and nothing more than that. */
    override fun DrawScope.panel(at: Offset, stage: Stage, pane: Pane) {
        val x = SIDE.toPx()
        val y = TOP.toPx()
        drawRoundRect(sheet, Offset(-x, -y), Size(size.width + 2 * x, size.height + 2 * y), CornerRadius(20.dp.toPx()), alpha = pane.body)
    }

    /** The name with a dot that breathes; it is the only thing that moves by itself. */
    @Composable
    override fun Title(text: String, main: Boolean, modifier: Modifier) {
        val stage = LocalStage.current
        var end by remember { mutableFloatStateOf(0f) }
        var low by remember { mutableFloatStateOf(0f) }
        Text(
            text,
            modifier.paint {
                if (main && end > 0f) drawCircle(tint(0.7f), 3.dp.toPx() * (1f + 0.45f * wave(stage.t, if (stage.busy) 0.9f else 4.5f)), Offset(end + 7.dp.toPx(), low - 3.dp.toPx()), alpha = 0.45f + 0.55f * wave(stage.t, if (stage.busy) 0.9f else 4.5f))
            },
            fontFamily = Fonts.jost, fontWeight = FontWeight.Light, fontSize = 34.sp, lineHeight = 42.sp, letterSpacing = 0.sp,
            onTextLayout = {
                end = it.getLineRight(0)
                low = it.getLineBaseline(0)
            },
        )
    }

    /** Only just in time: a thin line under the time; too late: the time in a full block. */
    override fun DrawScope.mark(late: Boolean) {
        val w = 44.dp.toPx()
        if (late) drawRoundRect(tint(0.16f), Offset(-6.dp.toPx(), -2.dp.toPx()), Size(w + 12.dp.toPx(), size.height + 4.dp.toPx()), CornerRadius(4.dp.toPx()))
        else drawLine(ink, Offset(0f, size.height + 2.dp.toPx()), Offset(w, size.height + 2.dp.toPx()), 1.5.dp.toPx())
    }

    @Composable
    override fun Roll(text: String, modifier: Modifier, style: TextStyle, color: Color, weight: FontWeight?) =
        AnimatedContent(text, modifier, transitionSpec = { fadeIn(tween(260, 60)) togetherWith fadeOut(tween(120)) using SizeTransform(clip = false) }, label = "tekst") {
            Text(it, style = style, color = color, fontWeight = weight)
        }

    override fun DrawScope.field(press: Float) {
        if (press > 0f) drawRect(tint(0.12f).copy(alpha = press))
        drawLine(lerp(tint(0.3f), ink, press), Offset(0f, size.height), Offset(size.width, size.height), HAIR.toPx())
    }

    override fun DrawScope.chip(on: Float, press: Float) {
        if (on > 0f) drawRoundRect(full, cornerRadius = CornerRadius(size.height / 2), alpha = on)
    }

    /** Only a line under the word says that you can tap it. */
    override fun DrawScope.action(press: Float) = drawLine(tint(0.4f), Offset(2.dp.toPx(), size.height - 6.dp.toPx()), Offset(size.width - 2.dp.toPx(), size.height - 6.dp.toPx()), HAIR.toPx())

    override fun chipInk(on: Boolean) = if (on) onFull else colors.onSurfaceVariant

    override fun DrawScope.button(kind: Press, press: Float, enabled: Boolean) {
        val round = CornerRadius(8.dp.toPx())
        when (kind) {
            Press.SOLID -> drawRoundRect(if (enabled) full else tint(0.2f), cornerRadius = round)
            Press.TONAL -> drawRoundRect(tint(0.14f), cornerRadius = round)
            Press.EDGE -> drawRoundRect(tint(0.3f), cornerRadius = round, style = Stroke(HAIR.toPx()))
            else -> {}
        }
    }

    override fun buttonInk(kind: Press, enabled: Boolean) = when (kind) {
        Press.MAIN, Press.SOLID -> onFull
        else -> clear(0.82f)
    }.let { if (enabled) it else it.copy(alpha = 0.4f) }

    @Composable
    override fun RowScope.MainLabel(icon: ImageVector, text: String) {
        Text(text, style = type.titleMedium)
    }

    /** While it searches the button sinks into one line, along which a light runs. */
    override fun DrawScope.main(stage: Stage, press: Float, enabled: Boolean) {
        val sunk = stage.energy.part(0f, 0.8f).soft()
        val thin = 2.dp.toPx()
        val top = (size.height - thin) * sunk
        drawRoundRect(lerp(if (enabled) full else tint(0.3f), tint(0.2f), sunk), Offset(0f, top), Size(size.width, size.height - top), CornerRadius(8.dp.toPx() * (1 - sunk)))
        if (sunk <= 0f) return
        val x = size.width * (loop(stage.t, 1.7f) * 1.6f - 0.5f)
        drawRect(Brush.horizontalGradient(listOf(Color.Transparent, ink, Color.Transparent), x, x + size.width * 0.45f), Offset(0f, size.height - thin), Size(size.width, thin), alpha = sunk)
    }

    @Composable
    override fun Busy(text: String, stage: Stage) = Text(text, style = type.titleMedium, color = ink)

    /** A line with a dot on it: hollow = off, full = on. */
    override fun DrawScope.toggle(from: Float, to: Float, on: Float, enabled: Boolean) {
        val y = size.height / 2
        val r = 7.dp.toPx()
        val x = r + (from + to) / 2 * (size.width - 2 * r)
        val edge = 1.5.dp.toPx()
        drawLine(tint(0.3f), Offset(0f, y), Offset(x - r, y), edge)
        drawLine(tint(0.3f), Offset(x + r, y), Offset(size.width, y), edge)
        drawLine(tint(0.8f), Offset(0f, y), Offset((x - r) * on, y), edge)
        drawCircle(tint(0.4f + 0.4f * on), r - edge / 2, Offset(x, y), style = Stroke(edge))
        drawCircle(tint(0.8f), r * on, Offset(x, y))
    }

    override fun DrawScope.radio(on: Float) {
        val r = size.minDimension / 2 - 3.dp.toPx()
        drawCircle(tint(0.5f), r, style = Stroke(1.dp.toPx()))
        drawCircle(tint(0.8f), r * on)
    }

    override fun DrawScope.segments(n: Int, left: Float, right: Float) {
        val w = size.width / n
        drawLine(line, Offset(0f, size.height), Offset(size.width, size.height), HAIR.toPx())
        drawLine(ink, Offset(left * w, size.height), Offset(right * w, size.height), 2.dp.toPx())
    }

    override fun segmentInk(on: Boolean) = if (on) ink else colors.onSurfaceVariant

    override fun DrawScope.slider(at: Float, stops: Int) {
        val y = size.height / 2
        val x = at * size.width
        drawLine(tint(0.25f), Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
        repeat(stops + 2) { i -> drawCircle(tint(0.4f), 1.5.dp.toPx(), Offset(size.width * i / (stops + 1f), y)) }
        drawLine(tint(0.8f), Offset(0f, y), Offset(x, y), 2.dp.toPx())
        drawCircle(tint(0.8f), 7.dp.toPx(), Offset(x, y))
    }

    override fun DrawScope.bar(progress: Float?, t: Float) {
        val h = 1.5.dp.toPx()
        drawRect(tint(0.15f), size = Size(size.width, h))
        if (progress != null) drawRect(tint(0.8f), size = Size(size.width * progress, h))
        else {
            val x = (loop(t, 1.7f) * 1.5f - 0.5f) * size.width
            drawRect(Brush.horizontalGradient(listOf(Color.Transparent, ink, Color.Transparent), x, x + size.width * 0.4f), size = Size(size.width, h))
        }
    }

    /** One circle that breathes. */
    @Composable
    override fun RingArt(stage: Stage) = Spacer(Modifier.size(120.dp).paint {
        val p = wave(stage.t, 2.6f)
        drawCircle(tint(0.12f), size.minDimension / 2 * (0.7f + 0.3f * p))
        drawCircle(tint(0.7f), size.minDimension / 2 * (0.12f + 0.05f * p))
    })

    @Composable
    override fun RingTime(text: String, stage: Stage) = Text(text, fontFamily = Fonts.jost, fontSize = 104.sp, fontWeight = FontWeight.Light, color = ink)

    internal companion object {
        private val SIDE = 14.dp // how far the sheet sticks out
        private val TOP = 12.dp
        private const val EVEN = 0.179f // as light as this, and black and white are equally easy to read

        /** The background at [shade]: grey with a touch of your colour, but the ends are really black and white. */
        fun paper(hue: Color, shade: Int): Color {
            val k = shade / 100f
            return lerp(Color(k, k, k), hue, 0.32f * k * (1 - k))
        }
    }
}
