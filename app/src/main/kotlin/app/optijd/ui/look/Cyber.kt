package app.optijd.ui.look

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Shapes
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.optijd.lang.tr
import app.optijd.model.Plan
import app.optijd.ui.Ic
import kotlin.math.floor
import kotlinx.coroutines.delay

/**
 * Cyberpunk: a screen in a wet neon city at night. Yellow, cyan and red on black, corners cut off, small technical marks, and a
 * signal that is not always clean. While it searches it breaks in: rows of codes with a cursor that hunts through them.
 */
class Cyber : Style(true) {
    private val night = Color(0xFF08080D)
    private val yellow = Color(0xFFFCEE0A)
    private val cyan = Color(0xFF22E4F5)
    private val red = Color(0xFFFF2A55)
    private val white = Color(0xFFEAF8FA)
    private val plate = Color(0xFF0E1016)

    override val colors = palette(
        true, ink = white, faint = Color(0xFF93B4BC), primary = cyan, onPrimary = night, chosen = yellow, onChosen = night,
        back = night, block = plate, raised = Color(0xFF1C2630), line = Color(0xFF27404A), error = Color(0xFFFF4D6D), extra = yellow,
    )
    override val warning = Color(0xFFFFB020)
    override val type = letters(Fonts.rajdhani, scale = 1.12f, headScale = 1.08f, strong = FontWeight.SemiBold, normal = FontWeight.Medium, tight = 0.2.sp)
    override val shapes = Shapes(cut(4.dp), cut(6.dp), cut(8.dp), cut(12.dp), cut(16.dp))
    override val icons = 's'

    override val sky get() = 54.dp
    override val gap get() = 18.dp
    override val timeWidth get() = 62.dp
    override val mainHeight get() = 58.dp
    override val toggle get() = DpSize(56.dp, 26.dp)
    override val rush get() = 6f
    override val snap get() = true
    override val loose get() = Modifier.background(night.copy(alpha = 0.72f), cut(8.dp)).padding(horizontal = 10.dp, vertical = 6.dp)

    private fun cut(by: Dp) = CutCornerShape(topStart = 0.dp, topEnd = by, bottomEnd = 0.dp, bottomStart = by)
    private val jerk = Easing { floor(it * 5 + 0.0001f) / 5 }

    override fun slide(): AnimationSpec<Float> = tween(140)
    override fun fade(): AnimationSpec<Float> = tween(80)
    override fun GraphicsLayerScope.pressed(press: Float) {
        translationX = 3.dp.toPx() * press
    }

    override fun page(way: Int): ContentTransform = (slideInHorizontally(tween(220, easing = jerk)) { way * it / 3 } + fadeIn(tween(120, easing = jerk))) togetherWith
        (slideOutHorizontally(tween(160, easing = jerk)) { -way * it / 5 } + fadeOut(tween(90)))

    /** A plate with its top right and bottom left corner cut off. */
    private fun plate(size: Size, by: Float, inset: Float = 0f) = Path().apply {
        val r = size.width - inset
        val b = size.height - inset
        val c = minOf(by, size.minDimension / 2)
        moveTo(inset, inset)
        lineTo(r - c, inset)
        lineTo(r, inset + c)
        lineTo(r, b)
        lineTo(inset + c, b)
        lineTo(inset, b - c)
        close()
    }

    // The city
    private class House(val x: Float, val w: Float, val h: Float, val far: Boolean, val i: Int)

    private val city = buildList {
        for (far in listOf(true, false)) {
            var x = -0.03f
            var i = if (far) 100 else 200
            while (x < 1.03f) {
                val w = (if (far) 0.05f else 0.09f) + noise(i) * (if (far) 0.07f else 0.11f)
                add(House(x, w, (if (far) 0.13f else 0.05f) + noise(i + 50) * (if (far) 0.15f else 0.13f), far, i))
                x += w + noise(i + 90) * 0.012f
                i++
            }
        }
    }

    @Composable
    override fun Backdrop(stage: Stage) {
        val pen = rememberTextMeasurer()
        Spacer(Modifier.fillMaxSize().graphicsLayer().drawWithCache {
            val street = 330.dp.toPx() // where the houses stand; under it is only the wet dark
            val picture = ImageBitmap((size.width / 2).toInt().coerceAtLeast(1), (size.height / 2).toInt().coerceAtLeast(1), hasAlpha = false)
            val all = size
            CanvasDrawScope().draw(this, layoutDirection, Canvas(picture), Size(picture.width.toFloat(), picture.height.toFloat())) {
                drawContext.transform.scale(0.5f, 0.5f, Offset.Zero)
                drawRect(night, size = all)
                skyline(all, street)
            }
            onDrawBehind {
                val shift = -stage.depth * 0.05f
                if (shift < 0) drawRect(night, Offset(0f, size.height + shift - 1), Size(size.width, 1 - shift))
                drawImage(picture, dstOffset = IntOffset(0, shift.toInt()), dstSize = IntSize(size.width.toInt(), size.height.toInt()))
                // neon that hangs loose
                val sick = noise((stage.t * 9).toInt()) > 0.82f && loop(stage.t, 7f) < 0.35f
                sign(pen, "OPTIJD", Offset(size.width * 0.09f, street + shift - 74.dp.toPx()), red, if (sick) 0.25f else 0.85f)
                sign(pen, "24/7", Offset(size.width * 0.79f, street + shift - 58.dp.toPx()), cyan, 0.55f + 0.3f * wave(stage.t, 2.2f))
                // flying traffic
                repeat(4) { i ->
                    val p = loop(stage.way + i * 5.3f, 9f + i * 3.1f)
                    val right = i % 2 == 0
                    val x = (if (right) p else 1 - p) * (size.width * 1.3f) - size.width * 0.15f
                    val y = street + shift - (150 + i * 34).dp.toPx() + 4.dp.toPx() * wave(stage.t, 3f, i * 0.3f)
                    val tail = 34.dp.toPx() * (if (right) -1 else 1)
                    drawLine(Brush.linearGradient(listOf((if (right) red else yellow), Color.Transparent), Offset(x, y), Offset(x + tail, y)), Offset(x, y), Offset(x + tail, y), 1.5.dp.toPx())
                    drawCircle(if (right) red else white, 1.6.dp.toPx(), Offset(x, y))
                }
                // rain
                repeat(46) { i ->
                    val speed = 0.8f + noise(i) * 0.7f
                    val p = loop(stage.way * speed + noise(i + 30) * 9, 1.1f)
                    val x = noise(i + 60) * size.width * 1.2f - p * 40.dp.toPx()
                    val y = p * (size.height + 80.dp.toPx()) - 40.dp.toPx()
                    val long = (14 + 16 * noise(i + 9)).dp.toPx()
                    drawLine(cyan, Offset(x, y), Offset(x - long * 0.16f, y + long), 0.8.dp.toPx(), alpha = 0.10f + 0.12f * noise(i + 3))
                }
            }
        })
    }

    private fun DrawScope.skyline(all: Size, street: Float) {
        drawRect(Brush.verticalGradient(0f to Color(0xFF120A1E), 0.5f to Color(0xFF3A0E2E), 0.86f to Color(0xFF8A1B3C), 1f to Color(0xFF2A0C22), endY = street), size = Size(all.width, street))
        drawCircle(Brush.radialGradient(listOf(Color(0x66FF5A3C), Color.Transparent), Offset(all.width * 0.62f, street * 0.92f), all.width * 0.6f), all.width * 0.6f, Offset(all.width * 0.62f, street * 0.92f))
        city.forEach { h ->
            val top = street - h.h * 1000.dp.toPx()
            val x = h.x * all.width
            val w = h.w * all.width
            drawRect(if (h.far) Color(0xFF241026) else Color(0xFF0B0A12), Offset(x, top), Size(w, street - top + 2))
            if (noise(h.i + 7) > 0.6f) drawLine(if (h.far) Color(0xFF241026) else Color(0xFF0B0A12), Offset(x + w * 0.5f, top), Offset(x + w * 0.5f, top - 22.dp.toPx()), 1.5.dp.toPx())
            // windows
            val cell = 5.dp.toPx()
            var n = h.i * 1000
            var y = top + cell
            while (y < street - cell) {
                var wx = x + cell * 0.8f
                while (wx < x + w - cell) {
                    if (noise(n) > (if (h.far) 0.8f else 0.72f)) drawRect(
                        when { noise(n + 1) > 0.75f -> cyan; noise(n + 1) > 0.6f -> red; else -> Color(0xFFFFD27A) }, Offset(wx, y), Size(cell * 0.45f, cell * 0.6f), alpha = if (h.far) 0.35f else 0.7f,
                    )
                    n++
                    wx += cell
                }
                y += cell * 1.5f
            }
        }
        // the street: everything above comes back in the water, vaguely
        drawRect(Brush.verticalGradient(listOf(Color(0xFF4A1230), night), street, street + 220.dp.toPx()), Offset(0f, street), Size(all.width, 220.dp.toPx()))
        repeat(26) { i ->
            val x = noise(i + 700) * all.width
            val color = when (i % 3) { 0 -> red; 1 -> cyan; else -> yellow }
            drawRect(Brush.verticalGradient(listOf(color.copy(alpha = 0.32f), Color.Transparent), street, street + (60 + 130 * noise(i + 20)).dp.toPx()), Offset(x, street), Size((2 + 8 * noise(i + 5)).dp.toPx(), 200.dp.toPx()))
        }
    }

    private fun DrawScope.sign(pen: TextMeasurer, text: String, at: Offset, color: Color, light: Float) {
        val style = TextStyle(fontFamily = Fonts.rajdhani, fontWeight = FontWeight.Bold, fontSize = 13.sp, letterSpacing = 3.sp)
        val word = pen.measure(text, style)
        val box = Size(word.size.width + 12.dp.toPx(), word.size.height + 4.dp.toPx())
        drawRect(Brush.radialGradient(listOf(color.copy(alpha = 0.35f * light), Color.Transparent), at + Offset(box.width / 2, box.height / 2), box.width), at - Offset(box.width / 2, box.width / 2), Size(box.width * 2, box.width + box.height))
        drawRect(Color(0xCC08080D), at, box)
        drawRect(color.copy(alpha = light), at, box, style = Stroke(1.2.dp.toPx()))
        drawText(word, color, at + Offset(6.dp.toPx(), 2.dp.toPx()), alpha = light) // the colour not in the style: then the word would be measured again and again
    }

    /** Interference: strips of the screen that jump aside for a moment, when a list comes in and while it searches. */
    @Composable
    override fun Front(stage: Stage) {
        Spacer(Modifier.fillMaxSize().paint {
            val burst = maxOf(stage.flash(520f), if (stage.energy > 0f && noise((stage.t * 8).toInt()) > 0.72f) stage.energy * 0.5f else 0f)
            if (burst <= 0f) return@paint
            val beat = (stage.t * 24).toInt()
            repeat(5) { i ->
                val y = noise(beat + i * 17) * size.height
                val h = (2 + 26 * noise(beat + i * 31)).dp.toPx()
                drawRect(if (i % 2 == 0) cyan else red, Offset(0f, y), Size(size.width, h), alpha = 0.11f * burst)
                drawRect(white, Offset(noise(beat + i) * size.width * 0.7f, y), Size(size.width * 0.3f * noise(beat + i * 5), 1.5.dp.toPx()), alpha = 0.6f * burst)
            }
        })
    }

    override fun DrawScope.panel(at: Offset, stage: Stage) {
        val by = 20.dp.toPx()
        val shape = plate(size, by)
        drawPath(shape, Brush.verticalGradient(listOf(Color(0xF0111620), Color(0xF00A0B11))))
        // lines of a scan, hardly visible
        clipPath(shape) {
            var y = 0f
            while (y < size.height) {
                drawRect(cyan, Offset(0f, y), Size(size.width, 1.dp.toPx()), alpha = 0.022f)
                y += 4.dp.toPx()
            }
        }
        drawPath(plate(size, by, 0.5.dp.toPx()), cyan.copy(alpha = 0.38f), style = Stroke(1.dp.toPx()))
        // the marks: a yellow bar on the left top, red in the cut corner, brackets below
        drawRect(yellow, Offset(0f, 0f), Size(46.dp.toPx(), 3.dp.toPx()))
        drawRect(yellow, Offset(50.dp.toPx(), 0f), Size(6.dp.toPx(), 3.dp.toPx()))
        drawLine(red, Offset(size.width - by, 0f), Offset(size.width, by), 2.5.dp.toPx())
        drawLine(cyan, Offset(size.width - 18.dp.toPx(), size.height), Offset(size.width, size.height), 2.5.dp.toPx())
        drawLine(cyan, Offset(size.width, size.height - 18.dp.toPx()), Offset(size.width, size.height), 2.5.dp.toPx())
        repeat(9) { i -> drawRect(red, Offset(size.width - (28 + i * 5).dp.toPx(), size.height - 5.dp.toPx()), Size((1 + 2 * noise(i + size.height.toInt())).dp.toPx(), 3.dp.toPx()), alpha = 0.7f) }
    }

    /** A drone scans the upper edge. */
    override fun DrawScope.crown(stage: Stage) {
        val x = (0.15f + 0.7f * wave(stage.t, 11f)) * size.width
        drawRect(Brush.verticalGradient(listOf(cyan.copy(alpha = 0.16f), Color.Transparent), 0f, 120.dp.toPx()), Offset(x - 20.dp.toPx(), 1.dp.toPx()), Size(40.dp.toPx(), 120.dp.toPx()))
        drawRect(cyan, Offset(x - 20.dp.toPx(), -1.dp.toPx()), Size(40.dp.toPx(), 2.dp.toPx()))
        val y = -13.dp.toPx() + 2.dp.toPx() * wave(stage.t, 1.1f)
        drawRect(Color(0xFF1C2630), Offset(x - 9.dp.toPx(), y), Size(18.dp.toPx(), 5.dp.toPx()))
        drawLine(Color(0xFF6E8A92), Offset(x - 15.dp.toPx(), y), Offset(x + 15.dp.toPx(), y), 1.5.dp.toPx())
        val blur = if ((stage.t * 24).toInt() % 2 == 0) 7 else 4
        for (d in listOf(-15, 15)) drawLine(white, Offset(x + (d - blur).dp.toPx(), y - 2.dp.toPx()), Offset(x + (d + blur).dp.toPx(), y - 2.dp.toPx()), 1.dp.toPx(), alpha = 0.6f)
        drawCircle(if (loop(stage.t, 1f) < 0.5f) red else Color(0xFF5A1020), 1.7.dp.toPx(), Offset(x, y + 3.dp.toPx()))
    }

    /** The name, of which the colours come loose now and then. */
    @Composable
    override fun Title(text: String, main: Boolean, modifier: Modifier) {
        val stage = LocalStage.current
        val word = text.uppercase(tr.locale)
        fun off(): Float { // most of the time the picture is clean
            val beat = (stage.t * 14).toInt()
            return if (stage.energy > 0f || loop(stage.t, 5.5f) < 0.09f) (noise(beat) - 0.5f) * 2 else 0f
        }
        val style = TextStyle(fontFamily = Fonts.rajdhani, fontWeight = FontWeight.Bold, fontSize = if (main) 44.sp else 32.sp, lineHeight = 46.sp, letterSpacing = 1.sp)
        Box(modifier) {
            Text(word, Modifier.clearAndSetSemantics {}.graphicsLayer { translationX = (1.6f + 7 * off()).dp.toPx(); translationY = off().dp.toPx(); blendMode = BlendMode.Screen }, color = red, style = style)
            Text(word, Modifier.clearAndSetSemantics {}.graphicsLayer { translationX = (-1.6f - 6 * off()).dp.toPx(); blendMode = BlendMode.Screen }, color = cyan, style = style)
            Text(word, Modifier.graphicsLayer { translationX = (3 * off()).dp.toPx() }, color = if (main) yellow else white, style = style)
        }
    }

    @Composable
    override fun Heading(text: String, modifier: Modifier) = Text(
        text.uppercase(tr.locale),
        modifier.paint { drawRect(yellow, Offset(0f, 4.dp.toPx()), Size(3.dp.toPx(), 16.dp.toPx())) }.padding(start = 10.dp),
        style = type.titleMedium.copy(letterSpacing = 1.2.sp), color = yellow,
    )

    /** A measuring line. */
    override fun DrawScope.leader(from: Float) {
        val y = size.height / 2
        val a = from + 10.dp.toPx()
        val b = size.width - 8.dp.toPx()
        if (b - a < 12.dp.toPx()) return
        drawLine(cyan, Offset(a, y), Offset(b, y), HAIR.toPx(), alpha = 0.35f)
        drawLine(cyan, Offset(b, y - 3.dp.toPx()), Offset(b, y + 3.dp.toPx()), 1.dp.toPx(), alpha = 0.6f)
        drawRect(cyan, Offset(a, y - 1.dp.toPx()), Size(2.dp.toPx(), 2.dp.toPx()), alpha = 0.7f)
    }

    override fun DrawScope.mark(late: Boolean) {
        drawRect(if (late) red else warning, Offset(-8.dp.toPx(), 0f), Size(2.5.dp.toPx(), size.height))
    }

    /** Your day as a signal: a block for every step, the trip in yellow, and a cursor on now. */
    @Composable
    override fun ListTop(plan: Plan, stage: Stage) {
        val track = rememberTrack(plan)
        Spacer(Modifier.padding(top = 4.dp, bottom = 8.dp).fillMaxWidth().height(22.dp).paint {
            val run = stage.arrived.part(60f, 700f)
            val h = 9.dp.toPx()
            val y = 6.dp.toPx()
            val step = 4.dp.toPx()
            var x = 0f
            var n = 0
            while (x < size.width * run) {
                val part = x / size.width
                val at = track.marks.indexOfLast { it <= part }.coerceAtLeast(0)
                val edge = track.marks.any { it * size.width in x..(x + step) }
                val color = if (at == track.travel) yellow else cyan
                val tall = h * (0.55f + 0.45f * noise(n + 40))
                drawRect(color, Offset(x, y + (h - tall) / 2), Size(step * 0.55f, tall), alpha = if (at == track.travel) 0.95f else 0.5f)
                if (edge) drawRect(white, Offset(x, y - 3.dp.toPx()), Size(1.5.dp.toPx(), h + 6.dp.toPx()))
                x += step
                n++
            }
            drawLine(cyan, Offset(0f, size.height - 1.dp.toPx()), Offset(size.width * run, size.height - 1.dp.toPx()), HAIR.toPx(), alpha = 0.4f)
            val now = track.now
            if (now > 0f && now < 1f) drawRect(red, Offset(now * size.width - 1.dp.toPx(), 0f), Size(2.dp.toPx(), size.height))
        })
    }

    override fun GraphicsLayerScope.arrive(stage: Stage, i: Int) {}

    /** The row is decoded: first loose strips of colour, then the text behind a bright line. */
    override fun ContentDrawScope.arriving(stage: Stage, i: Int) {
        val p = stage.row(i, wait = 90f, each = 75f, take = 460f)
        if (p >= 1f) return drawContent()
        if (p <= 0f) return
        val line = size.width * p
        val beat = (stage.arrived / 40).toInt()
        clipRect(right = line) { this@arriving.drawContent() }
        clipRect(left = line) {
            val cell = 7.dp.toPx()
            var x = floor(line / cell) * cell
            while (x < size.width) {
                val n = noise((x / cell).toInt() * 7 + beat + i * 13)
                if (n > 0.45f) drawRect(if (n > 0.85f) yellow else cyan, Offset(x, size.height / 2 - 6.dp.toPx()), Size(cell * 0.6f, 12.dp.toPx() * n), alpha = 0.5f * n)
                x += cell
            }
        }
        drawRect(white, Offset(line - 1.dp.toPx(), 0f), Size(2.dp.toPx(), size.height), alpha = 0.9f)
        drawRect(Brush.horizontalGradient(listOf(Color.Transparent, cyan.copy(alpha = 0.35f)), line - 40.dp.toPx(), line), Offset(line - 40.dp.toPx(), 0f), Size(40.dp.toPx(), size.height))
    }

    /** Text that has to be cracked first. */
    @Composable
    override fun Roll(text: String, modifier: Modifier, style: TextStyle, color: Color, weight: FontWeight?) {
        var shown by remember { mutableStateOf(text) }
        LaunchedEffect(text) {
            if (shown == text) return@LaunchedEffect
            val old = shown
            repeat(8) { n ->
                shown = String(CharArray(text.length) { i ->
                    val c = text[i]
                    if (!c.isLetterOrDigit() || c == old.getOrNull(i) || i < text.length * n / 8f) c else if (c.isDigit()) '0' + (noise(n * 31 + i) * 10).toInt() else CODE[(noise(n * 17 + i) * CODE.length).toInt()]
                })
                delay(34)
            }
            shown = text
        }
        Text(shown, modifier.clearAndSetSemantics { contentDescription = text }, style = style, color = color, fontWeight = weight)
    }

    // Things you tap
    override fun DrawScope.field(press: Float) {
        val by = 9.dp.toPx()
        drawPath(plate(size, by), if (press > 0f) cyan.copy(alpha = 0.22f) else Color(0xFF0B1118))
        drawPath(plate(size, by, 0.5.dp.toPx()), cyan.copy(alpha = if (press > 0f) 1f else 0.45f), style = Stroke(1.dp.toPx()))
        drawRect(cyan, Offset(0f, 0f), Size(2.5.dp.toPx(), size.height - by))
    }

    override fun DrawScope.chip(on: Float, press: Float) {
        val by = 8.dp.toPx()
        drawPath(plate(size, by), if (press > 0f) cyan.copy(alpha = 0.22f) else Color(0xFF0B1118))
        drawPath(plate(size, by, 0.5.dp.toPx()), cyan.copy(alpha = if (press > 0f) 1f else 0.45f), style = Stroke(1.dp.toPx()))
        if (on > 0f) drawPath(plate(size, by), yellow, alpha = on)
    }

    override fun chipInk(on: Boolean) = if (on) night else Color(0xFFBFEFF5)

    override fun DrawScope.button(kind: Press, press: Float, enabled: Boolean) {
        val by = (if (size.height > 50.dp.toPx()) 16 else 10).dp.toPx()
        when (kind) {
            Press.MAIN, Press.SOLID -> {
                if (enabled) {
                    drawContext.transform.translate(4.dp.toPx(), 4.dp.toPx())
                    drawPath(plate(size, by), red, alpha = 0.85f * (1 - press))
                    drawContext.transform.translate(-4.dp.toPx(), -4.dp.toPx())
                }
                val shape = plate(size, by)
                drawPath(shape, if (press > 0f) cyan else yellow, alpha = if (enabled) 1f else 0.35f)
                if (kind == Press.MAIN) clipPath(shape) { stripes(Offset(size.width - 58.dp.toPx(), size.height - 7.dp.toPx()), Size(58.dp.toPx(), 7.dp.toPx()), 0f) }
            }
            Press.TONAL -> {
                drawPath(plate(size, by), Color(0xFF0B1118))
                drawPath(plate(size, by, 0.75.dp.toPx()), if (press > 0f) yellow else cyan, style = Stroke(1.5.dp.toPx()))
            }
            Press.EDGE -> field(press)
            Press.QUIET -> if (press > 0f) drawPath(plate(size, 6.dp.toPx()), cyan.copy(alpha = 0.22f))
        }
    }

    /** Black slanted stripes: careful. */
    private fun DrawScope.stripes(at: Offset, box: Size, shift: Float) = clipRect(at.x, at.y, at.x + box.width, at.y + box.height) {
        val w = 8.dp.toPx()
        var x = at.x - box.height - w * 2 + (shift % (w * 2))
        while (x < at.x + box.width) {
            drawPath(Path().apply {
                moveTo(x, at.y + box.height)
                lineTo(x + box.height, at.y)
                lineTo(x + box.height + w, at.y)
                lineTo(x + w, at.y + box.height)
                close()
            }, night)
            x += w * 2
        }
    }

    override fun buttonInk(kind: Press, enabled: Boolean) = when (kind) {
        Press.MAIN, Press.SOLID -> night
        else -> cyan
    }.let { if (enabled) it else it.copy(alpha = 0.4f) }

    override fun DrawScope.spot(press: Float) {
        if (press > 0f) drawPath(plate(size, 8.dp.toPx()), cyan.copy(alpha = 0.25f))
    }

    override fun DrawScope.plate(press: Float) {
        drawPath(plate(size, 10.dp.toPx()), if (press > 0f) Color(0xFF123640) else Color(0xE60B1118))
        drawPath(plate(size, 10.dp.toPx(), 0.5.dp.toPx()), cyan.copy(alpha = 0.7f), style = Stroke(1.dp.toPx()))
    }

    @Composable
    override fun RowScope.MainLabel(icon: ImageVector, text: String) {
        Icon(icon, null, Modifier.size(22.dp))
        Text(text.uppercase(tr.locale), Modifier.padding(start = 10.dp), fontFamily = Fonts.rajdhani, fontWeight = FontWeight.Bold, fontSize = 19.sp, letterSpacing = 1.5.sp)
    }

    override fun DrawScope.main(stage: Stage, press: Float, enabled: Boolean) {
        if (!stage.busy) return button(Press.MAIN, press, enabled)
        val by = 16.dp.toPx()
        drawPath(plate(size, by), Color(0xFF07140F))
        drawPath(plate(size, by, 0.75.dp.toPx()), yellow, style = Stroke(1.5.dp.toPx()))
    }

    /** Breaking in: a table of codes. The cursor jumps from row to column and leaves the found ones lit; under it the progress. */
    @Composable
    override fun Busy(text: String, stage: Stage) {
        val pen = rememberTextMeasurer(64)
        val begin = remember { stage.t }
        val code = TextStyle(fontFamily = Fonts.rajdhani, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        Spacer(Modifier.fillMaxSize().paint {
            val time = stage.t - begin
            val beat = (time * 7).toInt()
            clipPath(plate(size, 16.dp.toPx(), 2.dp.toPx())) {
                val cols = 13
                val rows = 3
                val w = (size.width - 24.dp.toPx()) / cols
                val h = 15.dp.toPx()
                val row = (noise(beat / 2) * rows).toInt()
                val col = (noise(beat * 3 + 5) * cols).toInt()
                drawRect(yellow, Offset(0f, 5.dp.toPx() + row * h), Size(size.width, h), alpha = 0.10f)
                drawRect(yellow, Offset(12.dp.toPx() + col * w, 0f), Size(w, size.height), alpha = 0.10f)
                for (y in 0 until rows) for (x in 0 until cols) {
                    val here = x == col && y == row
                    val old = (1..4).any { b -> (noise((beat - b) * 3 + 5) * cols).toInt() == x && (noise((beat - b) / 2) * rows).toInt() == y }
                    val word = pen.measure(HEX[(noise(x * 7 + y * 31 + beat / 9 * 13) * HEX.size).toInt()], code)
                    val at = Offset(12.dp.toPx() + x * w + (w - word.size.width) / 2, 5.dp.toPx() + y * h + (h - word.size.height) / 2)
                    if (here) drawRect(yellow, Offset(12.dp.toPx() + x * w, 5.dp.toPx() + y * h), Size(w, h))
                    drawText(word, if (here) night else if (old) yellow else Color(0xFF7FA65A), at, alpha = if (here || old) 1f else 0.55f)
                }
                val bar = loop(time, 2.6f)
                drawRect(cyan, Offset(0f, size.height - 5.dp.toPx()), Size(size.width * (floor(bar * 26) / 26), 3.dp.toPx()))
            }
        })
    }

    override fun DrawScope.toggle(from: Float, to: Float, on: Float, enabled: Boolean) {
        val slant = 8.dp.toPx()
        fun bar(x: Float, w: Float, inset: Float) = Path().apply {
            val k = slant * (1 - 2 * inset / size.height)
            moveTo(x + k, inset)
            lineTo(x + w, inset)
            lineTo(x + w - k, size.height - inset)
            lineTo(x, size.height - inset)
            close()
        }
        val color = lerp(Color(0xFF5A6E76), cyan, on)
        drawPath(bar(0f, size.width, 0f), color.copy(alpha = 0.14f + 0.12f * on))
        drawPath(bar(0.75.dp.toPx(), size.width - 1.5.dp.toPx(), 0.75.dp.toPx()), color, style = Stroke(1.5.dp.toPx()))
        val w = size.width * 0.5f
        val edge = 4.dp.toPx()
        val room = size.width - w - edge * 2
        val a = edge + minOf(from, to) * room
        drawPath(bar(a, w + (maxOf(from, to) - minOf(from, to)) * room, edge), lerp(Color(0xFF8AA0A8), yellow, on))
    }

    override fun DrawScope.radio(on: Float) {
        val r = size.minDimension / 2 - 2.dp.toPx()
        fun diamond(k: Float) = Path().apply {
            moveTo(center.x, center.y - k)
            lineTo(center.x + k, center.y)
            lineTo(center.x, center.y + k)
            lineTo(center.x - k, center.y)
            close()
        }
        drawPath(diamond(r), if (on > 0.5f) yellow else cyan.copy(alpha = 0.6f), style = Stroke(1.5.dp.toPx()))
        if (on > 0f) drawPath(diamond(r * 0.55f * on), yellow)
    }

    override fun DrawScope.segments(n: Int, left: Float, right: Float) {
        val by = 12.dp.toPx()
        drawPath(plate(size, by), Color(0xFF0B1118))
        val w = size.width / n
        clipPath(plate(size, by)) {
            val slant = 10.dp.toPx()
            drawPath(Path().apply {
                moveTo(left * w + (if (left > 0.01f) slant else 0f), 0f)
                lineTo(right * w + (if (right < n - 0.01f) slant else 0f), 0f)
                lineTo(right * w - (if (right < n - 0.01f) slant else 0f), size.height)
                lineTo(left * w - (if (left > 0.01f) slant else 0f), size.height)
                close()
            }, yellow)
        }
        drawPath(plate(size, by, 0.5.dp.toPx()), cyan.copy(alpha = 0.6f), style = Stroke(1.dp.toPx()))
    }

    override fun segmentInk(on: Boolean) = if (on) night else colors.onSurfaceVariant

    override fun DrawScope.slider(at: Float, stops: Int) {
        val y = size.height / 2
        val n = 36
        val w = size.width / n
        repeat(n) { i ->
            val lit = (i + 0.5f) / n <= at
            drawLine(if (lit) yellow else cyan.copy(alpha = 0.3f), Offset(i * w + 5.dp.toPx(), y - 6.dp.toPx()), Offset(i * w + 1.dp.toPx(), y + 6.dp.toPx()), 2.dp.toPx())
        }
        val x = at * (size.width - 8.dp.toPx()) + 4.dp.toPx()
        drawRect(night, Offset(x - 5.dp.toPx(), 2.dp.toPx()), Size(10.dp.toPx(), size.height - 4.dp.toPx()))
        drawRect(red, Offset(x - 3.dp.toPx(), 3.dp.toPx()), Size(6.dp.toPx(), size.height - 6.dp.toPx()))
    }

    override fun DrawScope.bar(progress: Float?, t: Float) {
        drawRect(cyan, alpha = 0.18f)
        if (progress != null) drawRect(yellow, size = Size(size.width * progress, size.height))
        else {
            val x = (loop(t, 1.1f) * 1.3f - 0.3f) * size.width
            drawRect(yellow, Offset(x, 0f), Size(size.width * 0.22f, size.height))
            drawRect(red, Offset(x - size.width * 0.06f, 0f), Size(size.width * 0.04f, size.height))
        }
    }

    override fun frame(shape: Shape) = Modifier.border(1.5.dp, cyan, shape)

    /** A warning that fills the width: stripes that run, and the bell in a triangle of red. */
    @Composable
    override fun RingArt(stage: Stage) = Box(Modifier.fillMaxWidth().height(150.dp).paint {
        val run = stage.t * 40.dp.toPx()
        for (y in listOf(0f, size.height - 16.dp.toPx())) {
            drawRect(yellow, Offset(0f, y), Size(size.width, 16.dp.toPx()))
            stripes(Offset(0f, y), Size(size.width, 16.dp.toPx()), if (y == 0f) run else run * 0.6f)
        }
        val on = loop(stage.t, 0.8f) < 0.6f
        if (on) drawRect(Brush.radialGradient(listOf(red.copy(alpha = 0.55f), Color.Transparent), center, 110.dp.toPx()))
    }, Alignment.Center) {
        Icon(Ic.Bell, null, Modifier.size(76.dp).graphicsLayer { translationX = if (loop(stage.t, 1.3f) < 0.15f) (noise((stage.t * 20).toInt()) - 0.5f) * 16.dp.toPx() else 0f }, tint = red)
    }

    @Composable
    override fun RingTime(text: String, stage: Stage) {
        val style = TextStyle(fontFamily = Fonts.rajdhani, fontWeight = FontWeight.Bold, fontSize = 112.sp, letterSpacing = 0.sp)
        fun off() = if (loop(stage.t, 1.9f) < 0.16f) (noise((stage.t * 18).toInt()) - 0.5f) * 2 else 0.18f
        Box {
            Text(text, Modifier.clearAndSetSemantics {}.graphicsLayer { translationX = (14 * off()).dp.toPx(); blendMode = BlendMode.Screen }, color = red, style = style)
            Text(text, Modifier.clearAndSetSemantics {}.graphicsLayer { translationX = (-14 * off()).dp.toPx(); blendMode = BlendMode.Screen }, color = cyan, style = style)
            Text(text, color = yellow, style = style)
        }
    }

    private companion object {
        const val CODE = "ABCDEFGHKLMNPRSTVXYZ0123456789#%"
        val HEX = listOf("1C", "E9", "55", "BD", "7A", "FF", "A3", "0F", "C8", "4E")
    }
}
