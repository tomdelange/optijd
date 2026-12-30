package app.optijd.ui.look

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Shapes
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.optijd.lang.tr
import app.optijd.model.Plan
import kotlin.math.floor
import kotlinx.coroutines.delay

/**
 * Retro: an arcade cabinet from the eighties. Everything is on a grid of dots and moves in steps: a round hero eats its way
 * along your list, little alarm clocks chase it through the main button, and the stars go faster while it searches.
 */
class Retro : Style(true) {
    private val night = Color(0xFF0A0A1C)
    private val yellow = Color(0xFFFFE04A)
    private val pink = Color(0xFFFF5FA8)
    private val cyan = Color(0xFF43E3FF)
    private val green = Color(0xFF59F48C)
    private val wall = Color(0xFF4B53FF)
    private val white = Color(0xFFF7F6FF)
    private val block = Color(0xFF14142E)

    override val colors = palette(
        true, ink = white, faint = Color(0xFFB4B4DC), primary = yellow, onPrimary = night, chosen = yellow, onChosen = night,
        back = night, block = block, raised = Color(0xFF26264E), line = Color(0xFF3A3A78), error = Color(0xFFFF6B6B), extra = cyan,
    )
    override val warning = Color(0xFFFFAB45)
    override val type = letters(Fonts.jersey, scale = 1.3f, headScale = 1.2f, strong = FontWeight.Normal, tight = 0.4.sp)
    override val shapes = Shapes(PixelShape(1), PixelShape(2), PixelShape(2), PixelShape(3), PixelShape(3))
    override val icons = 'p'

    override val sky get() = 20.dp
    override val meadow get() = 12.dp
    override val gap get() = 16.dp
    override val timeWidth get() = 68.dp
    override val chipHeight get() = 34.dp
    override val mainHeight get() = 60.dp
    override val toggle get() = DpSize(54.dp, 30.dp)
    override val fps get() = 12
    override val rush get() = 9f
    override val snap get() = true

    /** Movements in [n] steps, like a game that shows few pictures a second. */
    private fun steps(n: Int) = Easing { floor(it * n + 0.0001f) / n }

    override fun slide(): AnimationSpec<Float> = tween(200, easing = steps(4))
    override fun fade(): AnimationSpec<Float> = snap()
    override fun GraphicsLayerScope.pressed(press: Float) {
        translationY = (press * DOT * density)
    }

    private val paint = { c: Char ->
        when (c) {
            'Y' -> yellow
            'R' -> pink
            'K' -> night
            'W' -> white
            'C' -> cyan
            'G' -> green
            'D' -> Color(0xFF8A5A3C)
            'A' -> pink
            else -> white
        }
    }

    private fun DrawScope.sprite(s: Sprite, at: Offset, dot: Float, flip: Boolean = false, color: (Char) -> Color = paint) = s.run { draw(at, dot, flip, color) }

    private fun eater(t: Float, fast: Float = 9f) = when ((t * fast).toInt() % 4) {
        0 -> Art.eatOpen
        2 -> Art.eatShut
        else -> Art.eatHalf
    }

    // Behind everything: stars in three depths, now and then a visitor
    @Composable
    override fun Backdrop(stage: Stage) {
        Spacer(Modifier.fillMaxSize().paint {
            drawRect(night)
            val dot = 2.dp.toPx()
            val way = floor(stage.way * 12) / 12
            val trail = floor(stage.energy * 9)
            repeat(70) { i ->
                val depth = 1 + i % 3
                val h = size.height + 40.dp.toPx()
                val y = ((noise(i) * h + way * depth * 9.dp.toPx() - stage.depth * 0.03f * depth) % h + h) % h
                val x = (noise(i + 500) * size.width).snap(dot)
                val blink = depth == 1 && (way * 2 + i).toInt() % 7 == 0
                if (!blink) drawRect(
                    when (i % 9) { 0 -> cyan; 4 -> pink; else -> white }, Offset(x, (y - 20.dp.toPx()).snap(dot)),
                    Size(if (depth == 3) dot * 1.5f else dot, dot * (1 + trail * depth / 2)), alpha = 0.2f + 0.2f * depth,
                )
            }
            // A saucer crosses the sky above the title, about twice a minute.
            val turn = loop(stage.t, 26f)
            if (turn < 0.34f && stage.energy == 0f) {
                val p = turn / 0.34f
                val dir = floor(stage.t / 26f).toInt() % 2 == 0
                val x = (if (dir) p else 1 - p) * (size.width + 60.dp.toPx()) - 40.dp.toPx()
                sprite(if ((stage.t * 5).toInt() % 2 == 0) Art.saucerA else Art.saucerB, Offset(x.snap(dot), (46.dp.toPx() + 10.dp.toPx() * wave(stage.t, 3f)).snap(dot)), dot)
            }
        })
    }

    /** The lines of an old screen, very light: you feel them more than you see them. */
    @Composable
    override fun Front(stage: Stage) {
        Spacer(Modifier.fillMaxSize().paint {
            val gap = 3.dp.toPx()
            var y = 0f
            while (y < size.height) {
                drawRect(Color.Black, Offset(0f, y), Size(size.width, 1.dp.toPx()), alpha = 0.16f)
                y += gap
            }
            // A new list: the whole screen flashes twice, as with a high score.
            val f = stage.flash(420f)
            if (f > 0f && (stage.arrived / 70).toInt() % 2 == 0) drawRect(white, alpha = 0.10f)
        })
    }

    private fun DrawScope.frame(fill: Color, edge: Color, steps: Int, dot: Float, inner: Color? = null) {
        drawPath(stairs(size, dot, steps), edge)
        drawPath(stairs(size, dot, steps, dot), fill)
        if (inner != null) {
            drawPath(stairs(size, dot, steps, dot * 2), inner)
            drawPath(stairs(size, dot, steps, dot * 3), fill)
        }
    }

    /** The double wall of a maze. */
    override fun DrawScope.panel(at: Offset, stage: Stage, pane: Pane) {
        val dot = 2.dp.toPx()
        val inner = Color(0xFF2A2E8C)
        if (pane === Pane.WHOLE) return frame(block, wall, 3, dot, inner)
        // see-through: the walls are lines now, with nothing under the ground in between
        fun line(from: Float, color: Color) = drawPath(Path().apply {
            fillType = PathFillType.EvenOdd
            addPath(stairs(size, dot, 3, from))
            addPath(stairs(size, dot, 3, from + dot))
        }, color, pane.edge)
        drawPath(stairs(size, dot, 3, dot), block, pane.body)
        line(0f, wall)
        line(2 * dot, inner)
    }

    /** The hero walks to and fro on the edge of the block, and turns around where nobody sees it. */
    override fun DrawScope.crown(stage: Stage) {
        val dot = 2.dp.toPx()
        val lap = loop(stage.way + 5, 36f)
        val there = lap < 0.5f
        val p = if (there) lap * 2 else 2 - lap * 2
        val x = (p * (size.width + 140.dp.toPx()) - 80.dp.toPx()).snap(dot)
        sprite(eater(stage.t, 5f), Offset(x, -12 * dot), dot, flip = !there)
        // what it runs after, or away from
        val step = (stage.t * 6).toInt() % 2 == 0
        sprite(if (step) Art.clockA else Art.clockB, Offset(x + 20 * dot * (if (there) -1 else 1), -12 * dot), dot, flip = !there) { if (it == 'A') cyan else paint(it) }
    }

    @Composable
    override fun Title(text: String, main: Boolean, modifier: Modifier) = Text(
        text.uppercase(), modifier, fontFamily = Fonts.arcade, fontSize = if (main) 28.sp else 18.sp, lineHeight = if (main) 36.sp else 26.sp, color = yellow,
        style = TextStyle(shadow = Shadow(pink, Offset(DOT * 1.4f * LocalDensity.current.density, DOT * 1.4f * LocalDensity.current.density), 0.01f)),
    )

    @Composable
    override fun Heading(text: String, modifier: Modifier) = Text(text.uppercase(), modifier, style = type.titleMedium, color = cyan)

    /** Pellets, as far as the minutes. */
    override fun DrawScope.leader(from: Float) {
        val dot = 2.dp.toPx()
        val step = 10.dp.toPx()
        var x = size.width - 8.dp.toPx()
        while (x > from + 8.dp.toPx()) {
            drawRect(white, Offset(x, size.height / 2 + dot), Size(dot, dot), alpha = 0.4f)
            x -= step
        }
    }

    override fun DrawScope.mark(late: Boolean) {
        if (late) drawRect(colors.error, Offset(-8.dp.toPx(), 2.dp.toPx()), Size(3.dp.toPx(), size.height - 4.dp.toPx()))
    }

    /** Your day as a corridor: the hero is where you are now, and eats the minutes until it is there. */
    @Composable
    override fun ListTop(plan: Plan, stage: Stage) {
        val track = rememberTrack(plan)
        Spacer(Modifier.padding(top = 6.dp, bottom = 8.dp).fillMaxWidth().height(36.dp).paint {
            val dot = 2.dp.toPx()
            frame(night, Color(0xFF2A2E8C), 2, dot)
            val left = 8.dp.toPx()
            val wide = size.width - left * 2 - 24 * dot
            val mid = size.height / 2
            val run = stage.arrived.part(0f, 900f)
            val now = track.now
            val hero = left + now * wide
            var x = left + 6 * dot
            var n = 0
            while (x < left + wide + 6 * dot) {
                val part = (x - left - 6 * dot) / wide
                if (x > hero + 8 * dot && part <= run) drawRect(white, Offset(x.snap(dot), mid - dot / 2), Size(dot, dot), alpha = 0.75f)
                x += 9.dp.toPx()
                n++
            }
            // Where a step begins lies a big one, that blinks.
            val on = (stage.t * 3).toInt() % 2 == 0
            track.marks.drop(1).dropLast(1).forEachIndexed { i, m ->
                if (m > now && m <= run) drawRect(if (i + 1 == track.travel) green else pink, Offset((left + 6 * dot + m * wide - 1.5f * dot).snap(dot), mid - 2 * dot), Size(4 * dot, 4 * dot), alpha = if (on) 1f else 0.6f)
            }
            sprite(Art.house, Offset(size.width - left - 12 * dot, mid - 5 * dot), dot)
            sprite(eater(stage.t, 6f), Offset(hero.snap(dot), mid - 6 * dot), dot)
        })
    }

    override fun GraphicsLayerScope.arrive(stage: Stage, i: Int) {}

    /** The hero eats its way over the row, and behind it stands your step. */
    override fun ContentDrawScope.arriving(stage: Stage, i: Int) {
        val p = stage.row(i, wait = 120f, each = 95f, take = 520f)
        if (p >= 1f) return drawContent()
        if (p <= 0f) return
        val dot = 2.dp.toPx()
        val x = (p * (size.width + 12 * dot)).snap(4 * dot)
        clipRect(right = x) { this@arriving.drawContent() }
        val y = minOf(size.height / 2, 22.dp.toPx())
        var pellet = x + 14 * dot
        while (pellet < size.width) {
            drawRect(white, Offset(pellet.snap(dot), y - dot), Size(2 * dot, 2 * dot), alpha = 0.8f)
            pellet += 14.dp.toPx()
        }
        sprite(eater(stage.arrived / 1000f, 16f), Offset(x - 6 * dot, y - 6 * dot), dot)
    }

    /** The digits of a score that is being counted. */
    @Composable
    override fun Roll(text: String, modifier: Modifier, style: TextStyle, color: Color, weight: FontWeight?) {
        var shown by remember { mutableStateOf(text) }
        LaunchedEffect(text) {
            if (shown == text) return@LaunchedEffect
            val old = shown
            repeat(7) { n ->
                shown = CharArray(text.length) { i -> if (text[i].isDigit() && text[i] != old.getOrNull(i) && n < 6) '0' + ((text[i] - '0') + n * 3 + i) % 10 else text[i] }.concatToString()
                delay(45)
            }
            shown = text
        }
        Text(shown, modifier.clearAndSetSemantics { contentDescription = text }, style = style, color = color)
    }

    // Things you tap: thick buttons that really go down
    override fun DrawScope.field(press: Float) = frame(if (press > 0f) Color(0xFF26264E) else night, if (press > 0f) yellow else Color(0xFF5A5AA8), 2, 2.dp.toPx())

    /** A key with a [side] under it, which disappears when it is [press]ed. */
    private fun DrawScope.key(fill: Color, light: Color, side: Color, press: Float, alpha: Float = 1f) {
        val dot = 2.dp.toPx()
        val deep = 2 * dot
        val face = Size(size.width, size.height - deep)
        drawContext.transform.translate(0f, deep - press * deep)
        drawPath(stairs(face, dot, 2), side, alpha)
        drawContext.transform.translate(0f, -(deep - press * deep))
        drawPath(stairs(face, dot, 2), night, alpha)
        drawPath(stairs(face, dot, 2, dot), fill, alpha)
        drawRect(light, Offset(3 * dot, dot), Size(face.width - 6 * dot, dot), alpha)
    }

    override fun DrawScope.chip(on: Float, press: Float) {
        if (on > 0.5f) key(yellow, white, Color(0xFFB88A10), press) else frame(if (press > 0f) Color(0xFF26264E) else night, Color(0xFF5A5AA8), 2, 2.dp.toPx())
    }

    override fun chipInk(on: Boolean) = if (on) night else white

    override fun DrawScope.button(kind: Press, press: Float, enabled: Boolean) = when (kind) {
        Press.MAIN, Press.SOLID -> key(yellow, white, Color(0xFFB88A10), press, if (enabled) 1f else 0.35f)
        Press.TONAL -> key(cyan, white, Color(0xFF1A7F9C), press)
        Press.EDGE -> frame(if (press > 0f) Color(0xFF26264E) else night, Color(0xFF5A5AA8), 2, 2.dp.toPx())
        Press.QUIET -> if (press > 0f) frame(Color(0xFF26264E), yellow, 2, 2.dp.toPx()) else Unit
    }

    override fun buttonInk(kind: Press, enabled: Boolean) = when (kind) {
        Press.QUIET, Press.EDGE -> if (enabled) yellow else yellow.copy(alpha = 0.4f)
        else -> night
    }

    override fun DrawScope.spot(press: Float) {
        if (press > 0f) frame(Color(0xFF26264E), yellow, 2, 2.dp.toPx())
    }

    override fun DrawScope.plate(press: Float) = frame(if (press > 0f) Color(0xFF26264E) else block, wall, 2, 2.dp.toPx())

    @Composable
    override fun RowScope.MainLabel(icon: ImageVector, text: String) {
        Icon(icon, null, Modifier.size(24.dp))
        Text(text.uppercase(), Modifier.padding(start = 10.dp, bottom = 3.dp), fontFamily = Fonts.arcade, fontSize = 13.sp)
    }

    override fun DrawScope.main(stage: Stage, press: Float, enabled: Boolean) {
        if (stage.busy) frame(night, wall, 2, 2.dp.toPx(), Color(0xFF2A2E8C)) else button(Press.MAIN, press, enabled)
    }

    /**
     * A whole game in the button: the hero eats dots, chased by three alarm clocks. At the end lies a cherry; then the clocks turn
     * blue and the hunt goes the other way.
     */
    @Composable
    override fun Busy(text: String, stage: Stage) {
        val begin = remember { stage.t }
        Spacer(Modifier.fillMaxSize().paint {
            val dot = 2.dp.toPx()
            val edge = 10.dp.toPx()
            val mid = size.height / 2
            val wide = size.width + 110.dp.toPx()
            val time = stage.t - begin
            val lap = loop(time, 4.4f)
            val there = lap < 0.5f
            val p = if (there) lap * 2 else 2 - lap * 2
            val hero = (p * wide - 60.dp.toPx() + (if (there) 40.dp.toPx() else 0f)).snap(dot)
            clipRect(3 * dot, 3 * dot, size.width - 3 * dot, size.height - 3 * dot) {
                if (there) {
                    var x = edge + 6 * dot
                    while (x < size.width - edge - 14 * dot) {
                        if (x > hero + 9 * dot) drawRect(white, Offset(x.snap(dot), mid - dot), Size(2 * dot, 2 * dot))
                        x += 16.dp.toPx()
                    }
                    if (hero < size.width - edge - 14 * dot) sprite(Art.cherry, Offset(size.width - edge - 10 * dot, mid - 5 * dot), dot)
                }
                sprite(eater(time, 12f), Offset(hero, mid - 6 * dot), dot, flip = !there)
                val step = (time * 9).toInt() % 2 == 0
                val scared = Color(0xFF5B6BFF)
                listOf(pink, cyan, green).forEachIndexed { i, c ->
                    val x = hero - (17 + i * 14) * dot - if (there) 0f else 4 * dot
                    sprite(if (step xor (i == 1)) Art.clockA else Art.clockB, Offset(x.snap(dot), mid - 6 * dot), dot, flip = !there) { if (it == 'A') (if (there) c else scared) else paint(it) }
                }
            }
        })
    }

    override fun DrawScope.toggle(from: Float, to: Float, on: Float, enabled: Boolean) {
        val dot = 2.dp.toPx()
        frame(if (on > 0.5f) Color(0xFF1C6B3E) else night, if (on > 0.5f) green else Color(0xFF5A5AA8), 2, dot)
        val knob = 11 * dot
        val x = (2 * dot + (from + to) / 2 * (size.width - knob - 4 * dot)).snap(dot)
        drawRect(if (on > 0.5f) green else Color(0xFFB4B4DC), Offset(x, 2 * dot), Size(knob, size.height - 4 * dot))
        drawRect(white, Offset(x, 2 * dot), Size(knob, dot))
        repeat(3) { drawRect(night, Offset(x + (3 + it * 2) * dot, size.height / 2 - 2 * dot), Size(dot, 4 * dot), alpha = 0.55f) }
    }

    override fun DrawScope.radio(on: Float) {
        val dot = 2.dp.toPx()
        frame(night, if (on > 0.5f) yellow else Color(0xFF5A5AA8), 2, dot)
        if (on > 0.5f) drawPath(stairs(size, dot, 1, 3 * dot), yellow)
    }

    override fun DrawScope.segments(n: Int, left: Float, right: Float) {
        val dot = 2.dp.toPx()
        frame(night, Color(0xFF5A5AA8), 2, dot)
        val w = (size.width - 4 * dot) / n
        val at = Offset((2 * dot + (left + right - 1) / 2 * w).snap(dot), 2 * dot)
        drawContext.transform.translate(at.x, at.y)
        val part = Size(w, size.height - 4 * dot)
        drawPath(stairs(part, dot, 1), yellow)
        drawRect(white, Offset(dot, 0f), Size(w - 2 * dot, dot))
        drawRect(Color(0xFFB88A10), Offset(dot, part.height - dot), Size(w - 2 * dot, dot))
        drawContext.transform.translate(-at.x, -at.y)
    }

    override fun segmentInk(on: Boolean) = if (on) night else colors.onSurfaceVariant

    /** Blocks that fill up, like the volume of an old television; the hero is the knob. */
    override fun DrawScope.slider(at: Float, stops: Int) {
        val dot = 2.dp.toPx()
        val n = 24
        val w = size.width / n
        repeat(n) { i -> drawRect(if ((i + 0.5f) / n <= at) green else Color(0xFF3A3A78), Offset(i * w, size.height / 2 - 4 * dot), Size(w - dot, 8 * dot)) }
        drawRect(yellow, Offset((at * (size.width - 6 * dot)).snap(dot), 0f), Size(6 * dot, size.height))
        drawRect(white, Offset((at * (size.width - 6 * dot)).snap(dot), 0f), Size(6 * dot, dot))
    }

    override fun DrawScope.bar(progress: Float?, t: Float) {
        val n = 20
        val w = size.width / n
        val gap = 1.dp.toPx()
        repeat(n) { i ->
            val on = if (progress != null) (i + 0.5f) / n <= progress else ((i - (t * 14).toInt()) % n + n) % n < 5
            drawRect(if (on) green else Color(0xFF2A2A58), Offset(i * w, 0f), Size(w - gap, size.height))
        }
    }

    override fun frame(shape: Shape) = Modifier.border(3.dp, wall, shape)

    /** The alarm clock jumps up and down until you stop it. */
    @Composable
    override fun RingArt(stage: Stage) = Spacer(Modifier.size(180.dp, 170.dp).paint {
        val dot = 8.dp.toPx()
        val beat = (stage.t * 8).toInt() % 2 == 0
        val up = if ((stage.t * 4).toInt() % 2 == 0) dot else 0f
        sprite(Art.alarmLeft, Offset((size.width - 16 * dot) / 2 + (if (beat) dot / 2 else 0f), size.height - 16 * dot - up), dot, flip = beat)
        val ink = if (beat) cyan else pink
        for (k in 0..2) {
            drawRect(ink, Offset(k * dot, (3 + k) * dot), Size(dot / 2, dot))
            drawRect(ink, Offset(size.width - (k + 1) * dot, (3 + k) * dot), Size(dot / 2, dot))
        }
    })

    @Composable
    override fun RingTime(text: String, stage: Stage) = Text(
        text, Modifier.padding(top = 20.dp, bottom = 10.dp), fontFamily = Fonts.arcade, fontSize = 52.sp, color = yellow,
        style = TextStyle(shadow = Shadow(pink, Offset(DOT * 2 * LocalDensity.current.density, DOT * 2 * LocalDensity.current.density), 0.01f)),
    )

    private companion object {
        const val DOT = 2f
    }
}
