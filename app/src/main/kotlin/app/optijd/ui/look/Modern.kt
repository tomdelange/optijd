package app.optijd.ui.look

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Shapes
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.optijd.model.Plan
import app.optijd.ui.Ic
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Modern: glass blocks floating over slowly moving light, round corners that begin to turn early, and everything that moves is on
 * a spring. While it searches a band of light runs around the edge of the screen.
 */
class Modern(dark: Boolean) : Style(dark) {
    private val ink = if (dark) Color(0xFFF5F6FB) else Color(0xFF0B0D14)
    private val blue = if (dark) Color(0xFF7DB0FF) else Color(0xFF0A5BE6)

    override val colors = palette(
        dark, ink = ink, faint = if (dark) Color(0xFFA9AFC0) else Color(0xFF565C6E), primary = blue, onPrimary = if (dark) Color(0xFF03122E) else Color.White,
        chosen = if (dark) Color(0xFF2B3957) else Color(0xFFD9E6FF), onChosen = if (dark) Color(0xFFDCE8FF) else Color(0xFF05337F),
        back = if (dark) Color(0xFF07080E) else Color(0xFFEDF0F9), block = if (dark) Color(0xFF171A24) else Color(0xFFF9FAFE), raised = if (dark) Color(0xFF252A38) else Color(0xFFFFFFFF),
        line = ink.copy(alpha = 0.12f), error = if (dark) Color(0xFFFF7A70) else Color(0xFFC8241B), extra = if (dark) Color(0xFFC3A6FF) else Color(0xFF7440E8),
    )
    override val warning = if (dark) Color(0xFFFFC94D) else Color(0xFF9A5B00)
    override val type = letters(Fonts.inter, scale = 0.97f, headScale = 1f, tight = (-0.012).em, strong = FontWeight.SemiBold, features = "tnum")
    override val shapes = Shapes(SmoothShape(10.dp), SmoothShape(18.dp), SmoothShape(20.dp), SmoothShape(26.dp), SmoothShape(32.dp))
    override val icons = 'r'

    override val gap get() = 14.dp
    override val inner get() = 18.dp
    override val timeWidth get() = 68.dp
    override val mainHeight get() = 56.dp
    override val toggle get() = DpSize(54.dp, 32.dp)
    override val fps get() = 12 // the lights are so soft and slow that more makes no difference
    override val rush get() = 7f

    override fun slide(): AnimationSpec<Float> = spring(0.55f, 420f)
    override fun GraphicsLayerScope.pressed(press: Float) {
        scaleX = 1 - 0.045f * press
        scaleY = scaleX
    }

    override fun GraphicsLayerScope.arrive(stage: Stage, i: Int) {
        val p = stage.row(i, wait = 140f, each = 65f, take = 560f)
        val q = p.bounce()
        alpha = p.part(0f, 0.45f)
        translationY = (1 - q) * 34.dp.toPx()
        scaleX = 0.94f + 0.06f * q
        scaleY = scaleX
        transformOrigin = TransformOrigin(0.5f, 0f)
    }

    /** Like leafing through sheets: the new one comes in over the whole width, the old one steps back. */
    override fun page(way: Int): ContentTransform = (slideInHorizontally(spring(0.9f, 380f)) { way * it } + fadeIn(tween(160))) togetherWith
        (slideOutHorizontally(spring(0.9f, 380f)) { -way * it / 4 } + scaleOut(tween(300), 0.94f) + fadeOut(tween(220)))

    // Light that wanders behind the glass
    private val lights = if (dark) listOf(Color(0xFF1C4FD8), Color(0xFF6D2BD9), Color(0xFF0E7C86), Color(0xFFB0307A), Color(0xFF2742B8))
    else listOf(Color(0xFF8CC2FF), Color(0xFFC7B2FF), Color(0xFFA5EBDD), Color(0xFFFFC7D9), Color(0xFFFFE0B8))

    @Composable
    override fun Backdrop(stage: Stage) {
        Soft {
            drawRect(colors.background)
            val t = stage.way * 0.09f
            lights.forEachIndexed { i, light ->
                val a = i * 1.3f
                val at = Offset(
                    size.width * (0.5f + 0.52f * sin(t * (0.9f + 0.23f * i) + a * 2.1f)),
                    size.height * ((i + 0.5f) / lights.size + 0.17f * cos(t * (1.1f - 0.13f * i) + a)) - stage.depth * 0.06f,
                )
                val r = size.width * (0.72f + 0.1f * sin(t * 1.7f + i) + 0.12f * stage.energy)
                val strong = (if (dark) 0.42f else 0.72f) + 0.2f * stage.energy
                drawCircle(Brush.radialGradient(0f to light.copy(alpha = strong), 0.45f to light.copy(alpha = strong * 0.42f), 1f to light.copy(alpha = 0f), center = at, radius = r), r, at)
            }
        }
    }

    private val rainbow = listOf(Color(0xFF3E8BFF), Color(0xFF9A5CFF), Color(0xFFFF5CA8), Color(0xFFFF9D4D), Color(0xFF4DE0C8), Color(0xFF3E8BFF))

    /** The band of colours, turned [turn] (0 … 1). */
    private fun band(turn: Float, center: Offset) = Brush.sweepGradient(
        *Array(25) { i ->
            val x = ((i / 24f - turn).let { it - kotlin.math.floor(it) }) * (rainbow.size - 1)
            val k = x.toInt().coerceAtMost(rainbow.size - 2)
            (i / 24f) to lerp(rainbow[k], rainbow[k + 1], x - k)
        },
        center = center,
    )

    @Composable
    override fun Front(stage: Stage) {
        val shines by remember(stage) { derivedStateOf { stage.energy > 0f || stage.flash(900f) > 0f } }
        fun DrawScope.edge(i: Int) {
            val glow = maxOf(stage.energy, stage.flash(900f))
            val wide = (4 + i * 4.5f).dp.toPx() * (1f + 0.25f * wave(stage.t, 1.3f))
            drawRoundRect(band(loop(stage.t, 3.2f), center), cornerRadius = CornerRadius(44.dp.toPx()), style = Stroke(wide), alpha = glow * (if (i == 0) 0.9f else 0.13f * (1 - i / 12f)))
        }
        if (shines) {
            Soft { for (i in 1..11) edge(i) } // many thin lines over each other = a soft glow, without the price of a real blur
            Spacer(Modifier.fillMaxSize().paint { edge(0) })
        }
        val touch = LocalHapticFeedback.current
        LaunchedEffect(stage.arrivals) { if (stage.arrivals > 0) touch.performHapticFeedback(HapticFeedbackType.Confirm) } // you feel that it is there
    }

    /** Glass: a little of the light comes through, and the upper edge shines. */
    private fun DrawScope.glass(shape: Path, strong: Float, shine: Float = 1f) {
        drawPath(shape, Brush.verticalGradient(listOf(Color.White.copy(alpha = strong * if (dark) 1.35f else 1f), Color.White.copy(alpha = strong * if (dark) 0.75f else 0.82f))))
        drawPath(
            shape, Brush.linearGradient(listOf(Color.White.copy(alpha = (if (dark) 0.34f else 0.95f) * shine), Color.White.copy(alpha = if (dark) 0.05f else 0.25f), Color.White.copy(alpha = (if (dark) 0.14f else 0.6f) * shine)), Offset.Zero, Offset(size.width, size.height)),
            style = Stroke(1.dp.toPx()),
        )
    }

    override fun DrawScope.panel(at: Offset, stage: Stage) {
        val shape = smooth(size, 28.dp.toPx())
        shadow(box(), 28.dp.toPx(), if (dark) Color(0x66000000) else Color(0x1F1B2A5C), 18.dp, 8.dp, smooth = true)
        glass(shape, if (dark) 0.085f else 0.66f)
    }

    @Composable
    override fun Title(text: String, main: Boolean, modifier: Modifier) = Text(text, modifier, fontFamily = Fonts.inter, fontSize = 34.sp, lineHeight = 40.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.03).em)

    override fun DrawScope.plate(press: Float) = glass(smooth(size, size.height), (if (dark) 0.12f else 0.7f) + 0.1f * press)

    override fun DrawScope.leader(from: Float) {}

    /** The whole list as one line: every step as long as it takes, the trip in colour, and a drop where you are now. */
    @Composable
    override fun ListTop(plan: Plan, stage: Stage) {
        val track = rememberTrack(plan)
        Spacer(Modifier.padding(top = 4.dp, bottom = 10.dp).fillMaxWidth().height(14.dp).paint {
            val h = 8.dp.toPx()
            val y = size.height / 2 - h / 2
            val space = 3.dp.toPx()
            for (i in 0 until track.marks.lastIndex) {
                val p = stage.row(i, wait = 60f, each = 90f, take = 420f).soft()
                val x = track.marks[i] * size.width
                val w = (track.marks[i + 1] * size.width - x - space).coerceAtLeast(2f)
                val color = lerp(rainbow[0], rainbow[2], i / (track.marks.size - 1f))
                drawRoundRect(color.copy(alpha = if (i == track.travel) 1f else if (dark) 0.42f else 0.34f), Offset(x, y), Size(w * p, h), CornerRadius(h / 2))
            }
            val now = track.now
            if (now > 0f && now < 1f) {
                drawCircle(ink, 7.dp.toPx(), Offset(now * size.width, size.height / 2))
                drawCircle(blue, 4.5.dp.toPx(), Offset(now * size.width, size.height / 2))
            }
        })
    }

    /** Digits roll one by one, each with its own swing. */
    @Composable
    override fun Roll(text: String, modifier: Modifier, style: TextStyle, color: Color, weight: FontWeight?) {
        if (text.length > 7 || text.none(Char::isDigit)) return AnimatedContent(
            text, modifier, transitionSpec = { fadeIn(tween(220, 40)) + scaleIn(tween(260), 0.97f) togetherWith fadeOut(tween(110)) using SizeTransform(clip = false) }, label = "tekst",
        ) { Text(it, style = style, color = color, fontWeight = weight) }
        Row(modifier.clearAndSetSemantics { contentDescription = text }) {
            text.forEachIndexed { i, c ->
                AnimatedContent(
                    c, label = "cijfer",
                    transitionSpec = {
                        val up = if (targetState > initialState) 1 else -1
                        slideInVertically(spring(0.6f, 300f - i * 25)) { up * it } + fadeIn(tween(160)) togetherWith
                            slideOutVertically(spring(0.8f, 300f - i * 25)) { -up * it } + fadeOut(tween(130)) using SizeTransform(clip = false)
                    },
                ) { Text(it.toString(), style = style, color = color, fontWeight = weight) }
            }
        }
    }

    // Things you tap
    override fun DrawScope.field(press: Float) {
        val shape = smooth(size, 16.dp.toPx())
        drawPath(shape, if (dark) Color.White.copy(alpha = 0.07f + 0.07f * press) else Color(0xFF1A2A5E).copy(alpha = 0.05f + 0.05f * press))
        drawPath(shape, if (dark) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.7f), style = Stroke(1.dp.toPx()))
    }

    override fun DrawScope.chip(on: Float, press: Float) {
        val round = CornerRadius(size.height / 2)
        drawRoundRect(if (dark) Color.White.copy(alpha = 0.09f + 0.08f * press) else Color(0xFF1A2A5E).copy(alpha = 0.06f + 0.06f * press), cornerRadius = round)
        if (on > 0f) drawRoundRect(Brush.verticalGradient(listOf(lerp(blue, Color.White, 0.16f), blue)), cornerRadius = round, alpha = on)
    }

    override fun chipInk(on: Boolean) = if (on) colors.onPrimary else colors.onSurface

    override fun DrawScope.button(kind: Press, press: Float, enabled: Boolean) {
        val shape = smooth(size, size.height)
        val round = CornerRadius(size.height / 2)
        when (kind) {
            Press.MAIN, Press.SOLID -> {
                if (enabled) shadow(box(), size.height / 2, blue.copy(alpha = 0.45f), 14.dp, 6.dp)
                drawRoundRect(Brush.verticalGradient(listOf(lerp(blue, Color.White, 0.22f), blue)), cornerRadius = round, alpha = if (enabled) 1f else 0.35f)
                drawRoundRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.55f), Color.White.copy(alpha = 0.05f))), cornerRadius = round, style = Stroke(1.dp.toPx()), alpha = if (enabled) 1f else 0.35f)
            }
            Press.TONAL -> glass(shape, (if (dark) 0.14f else 0.75f) + 0.1f * press)
            Press.EDGE -> drawRoundRect(if (dark) Color.White.copy(alpha = 0.09f + 0.08f * press) else Color(0xFF1A2A5E).copy(alpha = 0.06f + 0.06f * press), cornerRadius = round)
            Press.QUIET -> drawRoundRect(blue.copy(alpha = 0.12f * press), cornerRadius = round)
        }
    }

    @Composable
    override fun RowScope.MainLabel(icon: ImageVector, text: String) {
        Icon(icon, null, Modifier.size(20.dp))
        Text(text, Modifier.padding(start = 10.dp), style = type.titleMedium)
    }

    /** Dark glass with a running band of light, and a shine that goes through the word. */
    @Composable
    override fun Busy(text: String, stage: Stage) {
        Spacer(Modifier.fillMaxSize().paint {
            val round = CornerRadius(size.height / 2)
            val brush = band(loop(stage.t, 1.8f), center)
            drawRoundRect(if (dark) Color(0xFF0D0F18) else Color(0xFF10131F), cornerRadius = round)
            val arc = CornerRadius(size.height / 2 - 1.5f) // half the height exactly leaves a seam where the two arcs meet
            repeat(6) { i -> drawRoundRect(brush, cornerRadius = arc, style = Stroke((2 + i * 5).dp.toPx()), alpha = if (i == 0) 1f else 0.16f * (1 - i / 6f)) }
        })
        Text(
            text,
            Modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
                drawContent()
                val x = (loop(stage.t, 1.6f) * 2.4f - 0.7f) * size.width
                drawRect(Brush.horizontalGradient(listOf(Color(0xFF8E96AD), Color.White, Color(0xFF8E96AD)), x - size.width * 0.35f, x + size.width * 0.35f), blendMode = BlendMode.SrcIn)
            },
            style = type.titleMedium, color = Color.White,
        )
    }

    override fun DrawScope.toggle(from: Float, to: Float, on: Float, enabled: Boolean) {
        val round = CornerRadius(size.height / 2)
        drawRoundRect(lerp(if (dark) Color(0xFF3A3F50) else Color(0xFFD5DAE6), if (dark) Color(0xFF32C771) else Color(0xFF2FBF69), on), cornerRadius = round)
        val edge = 2.5.dp.toPx()
        val d = size.height - 2 * edge
        val room = size.width - 2 * edge - d
        val x = edge + minOf(from, to) * room
        val w = d + (maxOf(from, to) - minOf(from, to)) * room
        shadow(Rect(x, edge, x + w, edge + d), d / 2, Color(0x40000000), 4.dp, 2.dp)
        drawRoundRect(Color.White, Offset(x, edge), Size(w, d), CornerRadius(d / 2))
    }

    override fun DrawScope.radio(on: Float) {
        val r = size.minDimension / 2
        drawCircle(colors.outline.copy(alpha = 0.6f * (1 - on.coerceIn(0f, 1f))), r - 1.dp.toPx(), style = Stroke(1.5.dp.toPx()))
        drawCircle(blue, r * on)
        drawCircle(Color.White, r * 0.38f * on)
    }

    override fun DrawScope.segments(n: Int, left: Float, right: Float) {
        val round = CornerRadius(size.height / 2)
        drawRoundRect(if (dark) Color.White.copy(alpha = 0.08f) else Color(0xFF1A2A5E).copy(alpha = 0.07f), cornerRadius = round)
        val edge = 3.dp.toPx()
        val w = (size.width - 2 * edge) / n
        val h = size.height - 2 * edge
        val at = Offset(edge + left * w, edge)
        val part = Size((right - left) * w, h)
        shadow(Rect(at, part), h / 2, Color(0x2E0A1440), 8.dp, 2.dp)
        drawRoundRect(if (dark) Color(0xFF4A5168) else Color.White, at, part, CornerRadius(h / 2))
    }

    override fun segmentInk(on: Boolean) = if (on) colors.onSurface else colors.onSurfaceVariant

    override fun DrawScope.slider(at: Float, stops: Int) {
        val y = size.height / 2
        val r = 13.dp.toPx()
        val x = r + at * (size.width - 2 * r)
        val h = 6.dp.toPx()
        drawRoundRect(if (dark) Color.White.copy(alpha = 0.14f) else Color(0xFF1A2A5E).copy(alpha = 0.12f), Offset(0f, y - h / 2), Size(size.width, h), CornerRadius(h))
        drawRoundRect(Brush.horizontalGradient(listOf(rainbow[0], blue)), Offset(0f, y - h / 2), Size(x, h), CornerRadius(h))
        shadow(Rect(Offset(x, y), r), r, Color(0x4D000000), 6.dp, 3.dp)
        drawCircle(Color.White, r, Offset(x, y))
    }

    override fun DrawScope.bar(progress: Float?, t: Float) {
        val round = CornerRadius(size.height / 2)
        drawRoundRect(colors.onSurface.copy(alpha = 0.1f), cornerRadius = round)
        if (progress != null) drawRoundRect(blue, size = Size(size.width * progress, size.height), cornerRadius = round)
        else {
            val x = (loop(t, 1.3f) * 1.5f - 0.5f) * size.width
            drawRect(Brush.horizontalGradient(listOf(Color.Transparent, rainbow[0], rainbow[1], rainbow[2], Color.Transparent), x, x + size.width * 0.5f))
        }
    }

    override fun frame(shape: Shape) = Modifier.border(1.dp, Color.White.copy(alpha = if (dark) 0.12f else 0.8f), shape)

    /** Rings of glass that spread out from the bell. */
    @Composable
    override fun RingArt(stage: Stage) = Box(Modifier.size(180.dp).paint {
        repeat(3) { i ->
            val p = loop(stage.t + i * 0.8f, 2.4f)
            drawCircle(blue.copy(alpha = 0.35f * (1 - p)), size.minDimension / 2 * (0.45f + 0.75f * p.soft()), style = Stroke(1.5.dp.toPx()))
        }
        val r = 48.dp.toPx()
        drawCircle(Brush.verticalGradient(listOf(lerp(blue, Color.White, 0.25f), blue), center.y - r, center.y + r), r)
    }, Alignment.Center) {
        Icon(Ic.Bell, null, Modifier.size(48.dp).graphicsLayer {
            rotationZ = 14f * sin(stage.t * 9f) * (0.5f + 0.5f * sin(stage.t * PI.toFloat()))
            transformOrigin = TransformOrigin(0.5f, 0.1f)
        }, tint = colors.onPrimary)
    }

    @Composable
    override fun RingTime(text: String, stage: Stage) = Text(text, fontFamily = Fonts.inter, fontSize = 96.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.05).em, style = TextStyle(fontFeatureSettings = "tnum"), color = ink)
}
