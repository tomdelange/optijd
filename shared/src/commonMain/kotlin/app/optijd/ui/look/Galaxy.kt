package app.optijd.ui.look

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Shapes
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.optijd.data.slow
import app.optijd.model.Plan
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.withContext

/**
 * Galaxy: deep space in blue, always dark. Real photos of telescopes: Arp 273 that stands still, or ([Sky.LIVE]) NGC 1232 that turns
 * around in two minutes. Your day is a constellation, an astronaut floats above your list, and while it searches you fly along the stars.
 */
class Galaxy(choice: Sky) : Style(dark = true) {
    override val colors = palette(
        true, ink = Color(0xFFEDF5FF), faint = Color(0xFFAFC5DE), primary = Color(0xFF84C5FF), onPrimary = Color(0xFF03162D), chosen = Color(0xFF1C4C7E), onChosen = Color(0xFFDDEEFF),
        back = Color(0xFF040A18), block = Color(0xFF0A1A35), raised = Color(0xFF16315B), line = Color(0x33A9D0FF), error = Color(0xFFFF9C9C), extra = Color(0xFFFFCB94),
    ).run { copy(surface = surfaceContainer) } // what fills the screen in front of the photo: searching
    override val warning = Color(0xFFFFD479)
    override val type = letters(Fonts.inter, Fonts.grotesk, strong = FontWeight.SemiBold, features = "tnum")
    override val shapes = Shapes(SmoothShape(8.dp), SmoothShape(14.dp), SmoothShape(18.dp), SmoothShape(24.dp), SmoothShape(28.dp))
    override val icons = 'r'

    override val gap get() = 16.dp
    override val sky get() = 18.dp
    override val meadow get() = 52.dp
    override val timeWidth get() = 62.dp
    override val chipHeight get() = 36.dp
    override val mainHeight get() = 60.dp
    override val toggle get() = DpSize(56.dp, 32.dp)
    override val rush get() = 5f
    override val loose: Modifier
        get() = Modifier.clip(SmoothShape(14.dp)).background(colors.surfaceContainer.copy(alpha = 0.72f)).padding(horizontal = 12.dp, vertical = 7.dp)

    override fun slide(): AnimationSpec<Float> = spring(0.78f, 380f)
    override fun fade(): AnimationSpec<Float> = tween(220)

    /** Every row comes from far away … */
    override fun GraphicsLayerScope.arrive(stage: Stage, i: Int) {
        val p = stage.row(i, wait = 160f, each = 80f, take = 640f)
        if (p >= 1f) return
        val near = p.soft()
        alpha = p.part(0.1f, 0.7f)
        scaleX = 0.9f + 0.1f * near
        scaleY = scaleX
    }

    /** … behind a falling star. */
    override fun ContentDrawScope.arriving(stage: Stage, i: Int) {
        drawContent()
        val p = stage.row(i, wait = 160f, each = 80f, take = 640f)
        if (p > 0f && p < 1f) comet(Offset(size.width * p.soft() * 1.15f, size.height / 2), Offset(-px(120f), 0f), sin(p * PI.toFloat()) * 0.9f)
    }

    // The sky
    private val live = choice == Sky.LIVE
    private val scene = if (live) Scene("galaxy_stars", "galaxy_stars_soft", colors.surfaceContainer, COVER) else Scene("galaxy_photo", "galaxy_photo_soft", colors.surfaceContainer, COVER)

    @Composable
    override fun Backdrop(stage: Stage) {
        val wide = stage.ground.width
        LaunchedEffect(wide > 0) { if (wide > 0) Fauna.load(listOf(ASTRONAUT)) }
        scene.Backdrop(stage)
        if (live) Disc(stage)
        Spacer(Modifier.fillMaxSize().paint {
            val at = scene.place(size, stage.depth)
            // the brightest stars of the photo, each in its own time
            (if (live) SPARKS_LIVE else SPARKS).forEachIndexed { i, (x, y, r) ->
                val shine = wave(stage.t, 3.4f + 3.6f * noise(i + 5), noise(i)).let { it * it * it }
                if (shine > 0.04f) shine(Offset(at.left + x * at.width, at.top + y * at.height), px(26f) * r * (0.6f + 0.4f * shine), shine * 0.9f)
            }
            if (live) near(stage)
            drawRect(Brush.verticalGradient(0f to SHADE.copy(alpha = 0.62f), 1f to SHADE.copy(alpha = 0f), endY = px(150f)), size = Size(size.width, px(150f))) // so the clock and the title stay readable
            meteor(stage.t, if (live) 11f else 17f)
        })
    }

    /** The galaxy that turns: seen at an angle, with its arms trailing behind, as in reality. */
    @Composable
    private fun Disc(stage: Stage) {
        var disc by remember { mutableStateOf<ImageBitmap?>(null) }
        val wide = stage.ground.width
        LaunchedEffect(wide > 0) { if (wide > 0) disc = withContext(slow) { Photos.get("galaxy_disc", Scene.step(wide)) } }
        Spacer(Modifier.fillMaxSize().paint {
            val picture = disc ?: return@paint
            val at = scene.place(size, stage.depth)
            val r = at.width * 0.75f
            moved(Offset(at.left + at.width * 0.52f, at.top + at.height * 0.155f), -24f, 1f, 0.62f) {
                moved(Offset.Zero, stage.way * 360 / ROUND) {
                    drawImage(picture, dstOffset = IntOffset(-r.roundToInt(), -r.roundToInt()), dstSize = IntSize((2 * r).roundToInt(), (2 * r).roundToInt()), alpha = 0.92f, blendMode = BlendMode.Screen)
                }
            }
        })
    }

    /** Stars that are closer: they slide along faster when you scroll. */
    private fun DrawScope.near(stage: Stage) = repeat(26) { i ->
        val x = (noise(i + 300) * size.width + stage.way * px(1.1f + noise(i))).mod(size.width)
        val y = (noise(i + 340) * size.height - stage.depth * (0.10f + 0.12f * noise(i + 380))).mod(size.height)
        drawCircle(Color.White, px(0.6f + 0.8f * noise(i + 420)), Offset(x, y), 0.35f + 0.5f * wave(stage.t, 4f + 3 * noise(i + 460), noise(i)))
    }

    /** Now and then a star falls, each time somewhere else, along the dark top of the sky. */
    private fun DrawScope.meteor(t: Float, every: Float) {
        val n = floor(t / every).toInt()
        val p = (t - n * every - 3f) / 1.05f
        if (p !in 0f..1f) return
        val from = Offset(size.width * (0.62f + 0.42f * noise(n + 70)), size.height * (0.025f + 0.065f * noise(n + 90)))
        val a = (168f - 16f * noise(n + 110)) * PI.toFloat() / 180
        val way = Offset(cos(a), sin(a)) * px(250f + 90f * noise(n + 130))
        comet(from + way * p, way * (-0.5f * p.part(0f, 0.4f)), sin(p * PI.toFloat()), 2.3f)
    }

    /** A bright dot at [head] with a tail to [tail] from there. */
    private fun DrawScope.comet(head: Offset, tail: Offset, alpha: Float, wide: Float = 1.7f) {
        if (tail == Offset.Zero) return
        drawLine(Brush.linearGradient(listOf(Color.White, GLOW.copy(alpha = 0.5f), GLOW.copy(alpha = 0f)), head, head + tail), head, head + tail, px(wide), StrokeCap.Round, alpha = alpha)
        drawCircle(Brush.radialGradient(listOf(Color.White, GLOW.copy(alpha = 0.45f), GLOW.copy(alpha = 0f)), head, px(wide * 3)), px(wide * 3), head, alpha)
    }

    /** A bright star of the photo lights up, with the thin beams that a telescope gives it. */
    private fun DrawScope.shine(at: Offset, r: Float, alpha: Float) {
        drawCircle(Brush.radialGradient(0f to Color.White, 0.12f to GLOW.copy(alpha = 0.7f), 0.4f to GLOW.copy(alpha = 0.16f), 1f to GLOW.copy(alpha = 0f), center = at, radius = r * 0.7f), r * 0.7f, at, alpha, blendMode = BlendMode.Plus)
        for (turn in 0..1) moved(at, 38f + turn * 90, r * 0.045f, r) { drawPath(BEAM, BEAM_LIGHT, alpha, blendMode = BlendMode.Plus) }
    }

    /** A star with four points and a glow, for what is drawn. */
    private fun DrawScope.spark(at: Offset, r: Float, alpha: Float, color: Color = Color.White) {
        drawCircle(Brush.radialGradient(listOf(GLOW.copy(alpha = 0.5f), GLOW.copy(alpha = 0f)), at, r * 0.8f), r * 0.8f, at, alpha)
        moved(at, 0f, r) { drawPath(STAR, color, alpha) }
    }

    /** You fly: stars come from the middle [from] and shoot past. [force] 0 … 1. */
    private fun DrawScope.warp(from: Offset, far: Float, way: Float, force: Float, n: Int, wide: Float = 1f) = repeat(n) { i ->
        val a = noise(i + 500) * 2 * PI.toFloat()
        val z = loop(way * (0.10f + 0.05f * noise(i + 540)) + noise(i + 580), 1f)
        val r = z * z * far + far * 0.03f
        val long = far * 0.26f * z * z * force
        val to = Offset(cos(a), sin(a))
        drawLine(
            lerp(GLOW, Color.White, noise(i + 620)), from + to * r, from + to * (r + long), px((0.5f + 1.5f * z) * wide), StrokeCap.Round,
            alpha = force * z.part(0f, 0.25f) * (0.35f + 0.5f * noise(i + 660)),
        )
    }

    @Composable
    override fun Front(stage: Stage) = Spacer(Modifier.fillMaxSize().paint {
        val force = if (stage.clear) 0f else maxOf(stage.energy, stage.flash(1500f))
        if (force > 0f) warp(Offset(size.width / 2, size.height * 0.36f), size.height * 0.75f, stage.way, force * 0.8f, 54)
    })

    // Blocks
    private fun pill(size: Size, r: Float, inset: Float = 0f) = Path().apply {
        addRoundRect(RoundRect(Rect(inset, inset, size.width - inset, size.height - inset), CornerRadius(minOf(r, size.height / 2) - inset)))
    }

    override val through get() = 1 - COVER
    override val busy get() = true

    override fun DrawScope.panel(at: Offset, stage: Stage, pane: Pane) {
        val r = 26.dp.toPx()
        scene.run { frost(smooth(size, r), at, stage, pane) }
        val edge = 0.6.dp.toPx()
        drawPath(smooth(size, r, edge), Brush.linearGradient(listOf(Color(0xA6CFE7FF), Color(0x1F9CCBFF), Color(0x4D9CCBFF)), Offset.Zero, Offset(size.width, size.height)), style = Stroke(edge * 2), alpha = pane.edge)
    }

    /** The astronaut floats above the edge of the list, on a thin line. */
    override fun DrawScope.crown(stage: Stage) {
        val t = stage.t
        val feet = Offset(size.width - px(92f) + px(3f) * sin(t * 0.31f), -px(5f) + px(2.6f) * sin(t * 0.53f))
        val belt = feet + Offset(px(2f), -px(22f))
        val hook = Offset(size.width - px(50f), px(1f))
        if (Fauna[ASTRONAUT.photo] == null) return
        val slack = px(9f + 3f * sin(t * 0.53f + 1.2f))
        drawPath(Path().apply { moveTo(belt.x, belt.y); cubicTo(belt.x + px(22f), belt.y - slack, hook.x + slack, hook.y - px(20f), hook.x, hook.y) }, Color(0xFFDCEBFA), 0.75f, Stroke(px(0.9f), cap = StrokeCap.Round))
        drawCircle(Color(0xFFDCEBFA), px(1.6f), hook)
        moved(feet + Offset(0f, -px(ASTRONAUT.height / 2)), 5f * sin(t * 0.37f)) { stand(ASTRONAUT, Offset(0f, px(ASTRONAUT.height / 2))) }
    }

    /** The point on the i is a star. */
    @Composable
    override fun Title(text: String, main: Boolean, modifier: Modifier) {
        var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
        val stage = LocalStage.current
        val big = if (main) 41.sp else 31.sp
        Text(
            text,
            modifier.paint {
                if (!main) return@paint
                val i = text.indexOf('i').takeIf { it >= 0 } ?: return@paint
                val l = layout?.takeIf { i < it.layoutInput.text.length } ?: return@paint
                val box = l.getBoundingBox(i)
                val shine = wave(stage.t, 5.5f).let { it * it }
                spark(Offset(box.center.x, l.firstBaseline - big.toPx() * 0.62f), px(10f + 5f * shine), 1f, colors.onSurface)
            },
            onTextLayout = { layout = it }, fontFamily = Fonts.grotesk, fontSize = big, lineHeight = 46.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.03).em, color = colors.onSurface,
            style = TextStyle(shadow = Shadow(SHADE, Offset.Zero, 24f)),
        )
    }

    @Composable
    override fun Heading(text: String, modifier: Modifier) = Text(
        text,
        modifier.paint {
            moved(Offset(px(7f), px(13f)), 0f, px(7f)) { drawPath(STAR, colors.primary) }
            moved(Offset(px(14f), px(7f)), 0f, px(2.8f)) { drawPath(STAR, colors.primary, 0.75f) }
        }.padding(start = 25.dp),
        fontFamily = Fonts.grotesk, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, lineHeight = 25.sp, letterSpacing = (-0.01).em,
    )

    /** Faint stars from the step to its minutes, not all as bright. */
    override fun DrawScope.leader(from: Float) {
        var x = from + px(13f)
        var n = from.roundToInt()
        while (x < size.width - px(10f)) {
            val own = noise(n)
            drawCircle(colors.primary, px(0.6f + 0.6f * own), Offset(x, size.height / 2 + px(1.4f) * (noise(n + 31) - 0.5f)), 0.28f + 0.42f * own)
            x += px(8f)
            n++
        }
    }

    override fun DrawScope.mark(late: Boolean) = drawRoundRect((if (late) colors.error else warning).copy(alpha = 0.16f), Offset(px(-7f), px(-2f)), Size(size.width - px(2f), size.height + px(4f)), CornerRadius(px(9f)))

    /** Your day as a constellation: a star for every step, dots for the trip, and a planet where you have to be. A light shows where you are now. */
    @Composable
    override fun ListTop(plan: Plan, stage: Stage) {
        val track = rememberTrack(plan)
        val spots = remember(track) { constellation(track.marks) }
        Spacer(Modifier.padding(top = 2.dp, bottom = 6.dp).fillMaxWidth().height(58.dp).paint {
            val left = px(9f)
            val wide = size.width - left - px(17f)
            fun at(i: Int) = Offset(left + spots[i].x * wide, size.height * spots[i].y)
            val drawn = stage.arrived.part(120f, 1300f) * (spots.size - 1) // so many lines are there
            val now = track.now
            for (i in 0 until spots.lastIndex) {
                val part = (drawn - i).coerceIn(0f, 1f)
                if (part == 0f) break
                val a = at(i)
                val b = at(i + 1)
                val gap = (b - a) / (b - a).getDistance().coerceAtLeast(1f) * px(8f) // the lines stay clear of the stars
                val from = a + gap
                val to = from + (b - gap - from) * part
                if (i == track.travel) drawLine(colors.tertiary, from, to, px(2f), StrokeCap.Round, PathEffect.dashPathEffect(floatArrayOf(0.01f, px(5.5f)), -stage.t * px(5f)))
                else drawLine(colors.primary, from, to, px(1f), StrokeCap.Round, alpha = if (now > track.marks[i + 1]) 0.85f else 0.5f)
            }
            for (i in 0 until spots.lastIndex) {
                val grown = (drawn - i + 0.6f).coerceIn(0f, 1f).bounce()
                if (grown > 0.02f) spark(at(i), px(8.5f + 2.5f * noise(i + 9)) * grown * (0.88f + 0.12f * wave(stage.t, 3f + noise(i) * 3, noise(i + 3))), 1f, lerp(Color.White, colors.primary, 0.35f * noise(i + 17)))
            }
            val there = (drawn - spots.lastIndex + 1).coerceIn(0f, 1f).bounce()
            if (there > 0.02f) planet(at(spots.lastIndex), px(6.4f) * there)
            if (now > 0f && now < 1f) {
                val i = track.marks.indexOfLast { it <= now }.coerceIn(0, spots.lastIndex - 1)
                val here = at(i) + (at(i + 1) - at(i)) * ((now - track.marks[i]) / (track.marks[i + 1] - track.marks[i]).coerceAtLeast(0.001f)).coerceIn(0f, 1f)
                val beat = loop(stage.t, 2.4f)
                drawCircle(Color.White, px(4f + 9f * beat), here, (1 - beat) * 0.55f, Stroke(px(1.2f)))
                drawCircle(Color.White, px(3.6f), here)
            }
        })
    }

    /** With a ring: half of it goes behind. */
    private fun DrawScope.planet(at: Offset, r: Float) = moved(at, -18f) {
        val ring = Size(r * 4.2f, r * 1.25f)
        val corner = Offset(-ring.width / 2, -ring.height / 2)
        val line = Stroke(r * 0.26f)
        drawArc(colors.tertiary, 180f, 180f, false, corner, ring, 0.75f, line)
        drawCircle(Brush.radialGradient(listOf(Color(0xFFFFE9CF), colors.tertiary, Color(0xFF9A5F3A)), Offset(-r * 0.4f, -r * 0.45f), r * 1.9f), r, Offset.Zero)
        drawArc(Color(0xFFFFE9CF), 0f, 180f, false, corner, ring, 1f, line)
    }

    // Things you tap
    private fun DrawScope.part(r: Float, fill: Color, edge: Color) {
        drawPath(pill(size, px(r)), fill)
        drawPath(pill(size, px(r), px(0.5f)), edge, style = Stroke(px(1f)))
    }

    private fun sheer(press: Float) = Color(0xFFA9D3FF).copy(alpha = 0.08f + 0.09f * press)
    private val rim = colors.primary.copy(alpha = 0.30f)
    private val lit = listOf(Color(0xFFB4DDFF), Color(0xFF6FB6FA))

    override fun DrawScope.field(press: Float) = part(16f, sheer(press), rim)

    override fun DrawScope.chip(on: Float, press: Float) {
        part(18f, sheer(press), rim)
        if (on > 0f) drawPath(pill(size, px(18f)), Brush.verticalGradient(lit), on)
    }

    override fun chipInk(on: Boolean) = if (on) colors.onPrimary else colors.onSurface

    override fun DrawScope.button(kind: Press, press: Float, enabled: Boolean) {
        val r = minOf(size.height / density / 2, 30f)
        when (kind) {
            Press.MAIN, Press.SOLID -> full(r, 0f, press, enabled)
            Press.TONAL -> part(r, colors.secondaryContainer.copy(alpha = 0.9f - 0.2f * press), rim)
            Press.EDGE -> part(r, sheer(press), rim)
            Press.QUIET -> if (press > 0f) drawPath(pill(size, px(r)), colors.primary.copy(alpha = 0.14f * press))
        }
    }

    private fun DrawScope.full(r: Float, t: Float, press: Float, enabled: Boolean) {
        val alpha = if (enabled) 1f - 0.12f * press else 0.4f
        val shape = pill(size, px(r))
        drawPath(shape, Brush.verticalGradient(lit), alpha)
        if (enabled && size.width > px(150f)) clipPath(shape) { // stars at the ends, where no text is
            repeat(10) { i ->
                val side = noise(i + 200) * 0.24f
                val x = size.width * (if (i % 2 == 0) side + 0.03f else 0.97f - side)
                moved(Offset(x, size.height * (0.16f + 0.68f * noise(i + 230))), 0f, px(2.4f + 3.4f * noise(i + 260))) { drawPath(STAR, Color.White, 0.35f + 0.6f * wave(t, 2.6f + 3 * noise(i), noise(i + 7))) }
            }
        }
        drawPath(pill(size, px(r), px(0.5f)), Color.White, alpha * 0.5f, Stroke(px(1f)))
    }

    override fun DrawScope.main(stage: Stage, press: Float, enabled: Boolean) = full(30f, stage.t, press, enabled)

    override fun DrawScope.spot(press: Float) = drawCircle(colors.primary.copy(alpha = 0.18f * press))

    override fun DrawScope.plate(press: Float) {
        drawCircle(colors.surfaceContainer.copy(alpha = 0.66f - 0.15f * press))
        drawCircle(rim, size.minDimension / 2 - px(0.5f), style = Stroke(px(1f)))
    }

    @Composable
    override fun RowScope.MainLabel(icon: ImageVector, text: String) {
        Icon(icon, null, Modifier.size(22.dp))
        Text(text, Modifier.padding(start = 10.dp), fontFamily = Fonts.grotesk, fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
    }

    /** The window of the ship: you fly until your list is there. */
    @Composable
    override fun Busy(text: String, stage: Stage) = Spacer(Modifier.fillMaxSize().paint {
        val shape = pill(size, px(30f))
        clipPath(shape) {
            drawRect(Brush.radialGradient(listOf(Color(0xFF2F7CC9), Color(0xFF0C2B55), Color(0xFF040A18)), center, size.width * 0.5f))
            warp(center, size.width * 0.62f, stage.way * 1.6f, 1f, 60, 0.9f)
            drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.9f), GLOW.copy(alpha = 0.4f), GLOW.copy(alpha = 0f)), center, px(26f)), px(26f))
        }
        drawPath(pill(size, px(30f), px(0.7f)), GLOW, 0.8f, Stroke(px(1.4f)))
    })

    /** The knob is a star that begins to shine. */
    override fun DrawScope.toggle(from: Float, to: Float, on: Float, enabled: Boolean) {
        val shape = pill(size, size.height)
        drawPath(shape, lerp(Color(0xFF22395C), Color(0xFF3F8FE0), on))
        if (on > 0.05f) clipPath(shape) { repeat(4) { i -> drawCircle(Color.White, px(0.6f + 0.6f * noise(i + 720)), Offset(size.width * (0.10f + 0.11f * i), size.height * (0.24f + 0.52f * noise(i + 700))), on * 0.8f) } }
        val edge = px(3f)
        val d = size.height - 2 * edge
        val room = size.width - 2 * edge - d
        val x = edge + minOf(from, to) * room
        val w = d + (maxOf(from, to) - minOf(from, to)) * room
        val middle = Offset(x + w / 2, size.height / 2)
        if (on > 0f) drawCircle(Brush.radialGradient(listOf(GLOW.copy(alpha = 0.7f), GLOW.copy(alpha = 0f)), middle, d), d, middle, on)
        drawRoundRect(lerp(Color(0xFF9FB4CE), Color.White, on), Offset(x, edge), Size(w, d), CornerRadius(d / 2))
        moved(middle, (from + to) * 45, d * (0.30f + 0.10f * on)) { drawPath(STAR, lerp(Color(0xFF4A6385), Color(0xFF2B77C6), on)) }
        drawPath(pill(size, size.height, px(0.5f)), rim, style = Stroke(px(1f)))
    }

    /** A star in its orbit. */
    override fun DrawScope.radio(on: Float) {
        drawCircle(lerp(colors.outline, colors.primary, on.coerceIn(0f, 1f)), size.minDimension / 2 - px(1f), style = Stroke(px(1.6f)))
        if (on > 0f) moved(center, (1 - on) * 90, size.minDimension * 0.36f * on) { drawPath(STAR, colors.primary) }
    }

    override fun DrawScope.segments(n: Int, left: Float, right: Float) {
        part(size.height / density / 2, sheer(0f), rim)
        val edge = px(3f)
        val w = (size.width - 2 * edge) / n
        val shape = pill(Size((right - left) * w, size.height - 2 * edge), size.height)
        moved(Offset(edge + left * w, edge)) { drawPath(shape, Brush.verticalGradient(lit, 0f, shape.getBounds().height)) }
    }

    override fun DrawScope.slider(at: Float, stops: Int) {
        val r = px(13f)
        val y = size.height / 2
        val x = r + at * (size.width - 2 * r)
        val h = px(4f)
        drawRoundRect(colors.primary.copy(alpha = 0.24f), Offset(0f, y - h / 2), Size(size.width, h), CornerRadius(h))
        drawRoundRect(Brush.horizontalGradient(listOf(colors.primary.copy(alpha = 0.35f), Color.White), 0f, x), Offset(0f, y - h / 2), Size(x, h), CornerRadius(h))
        drawCircle(Brush.radialGradient(listOf(GLOW.copy(alpha = 0.7f), GLOW.copy(alpha = 0f)), Offset(x, y), r * 1.7f), r * 1.7f, Offset(x, y))
        drawCircle(Color.White, r, Offset(x, y))
        moved(Offset(x, y), at * 180, r * 0.74f) { drawPath(STAR, Color(0xFF2B77C6)) }
    }

    override fun DrawScope.bar(progress: Float?, t: Float) {
        val round = CornerRadius(size.height / 2)
        drawRoundRect(colors.primary.copy(alpha = 0.2f), cornerRadius = round)
        val head = if (progress != null) size.width * progress else loop(t, 1.5f) * size.width * 1.5f
        val from = if (progress != null) 0f else head - size.width * 0.45f
        val a = from.coerceIn(0f, size.width)
        val b = head.coerceIn(0f, size.width)
        if (b > a) drawRoundRect(Brush.horizontalGradient(listOf(colors.primary.copy(alpha = if (progress == null) 0f else 0.5f), Color.White), from, head), Offset(a, 0f), Size(b - a, size.height), round)
    }

    override fun frame(shape: Shape) = Modifier.border(1.dp, rim, shape)

    /** The sun comes up behind the earth, which slowly turns under you. */
    @Composable
    override fun RingArt(stage: Stage) {
        LaunchedEffect(Unit) { Fauna.load(listOf(EARTH)) }
        Spacer(Modifier.size(300.dp, 200.dp).graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.paint {
            val t = stage.t
            val r = px(190f)
            val middle = Offset(size.width / 2, px(96f) + r)
            val up = (t / 9f).coerceIn(0f, 1f).soft()
            val sun = Offset(middle.x + px(30f) - px(18f) * up, px(112f) - px(46f) * up)
            val heat = 0.55f + 0.45f * up
            // the glow of the sun, with beams that slowly turn
            drawCircle(Brush.radialGradient(0f to Color(0xFFFFF3D9), 0.16f to Color(0xCCFFD9A0), 0.45f to Color(0x4D7FC0FF), 1f to Color(0x007FC0FF), center = sun, radius = px(120f)), px(120f), sun, heat)
            repeat(12) { i ->
                val long = px(54f + 34f * wave(t, 5f + 2 * noise(i), noise(i + 2))) * heat
                moved(sun, i * 30f + t * 2.2f, px(2.2f), long) { drawPath(STAR, Color(0xFFFFE7BD), 0.34f * up) }
            }
            drawCircle(Brush.radialGradient(0.82f to Color(0xFFFFFAEE), 1f to Color(0x00FFE3B0), center = sun, radius = px(19f)), px(19f), sun)
            // the earth, at night; only its edge is lit, and there it is mostly sea
            Fauna[EARTH.photo]?.let { moved(middle, -52f - t * 0.8f) { drawImage(it, dstOffset = IntOffset(-r.roundToInt(), -r.roundToInt()), dstSize = IntSize((2 * r).roundToInt(), (2 * r).roundToInt())) } }
            drawCircle(Brush.radialGradient(0f to Color(0x00020813), 0.10f + 0.16f * up to Color(0x59020813), 0.62f to Color(0xE6020813), 1f to Color(0xF2020813), center = Offset(sun.x, middle.y - r), radius = px(230f)), r + px(0.5f), middle)
            // the air: a thin line of light, the brightest where the sun comes up
            drawCircle(Brush.radialGradient(listOf(Color.White, Color(0xFF9AD2FF), Color(0x5C3F93E8), Color(0x003F93E8)), Offset(sun.x, middle.y - r), px(190f)), r + px(0.6f), middle, 0.65f + 0.35f * up, Stroke(px(2f)))
            val high = r + px(20f)
            drawCircle(Brush.radialGradient(r / high to Color(0x8C6DB8FF), (r + px(6f)) / high to Color(0x3D4F9FF0), 1f to Color(0x003F93E8), center = middle, radius = high), r + px(10f), middle, 0.6f + 0.4f * up, Stroke(px(20f)))
            // and all of it fades out at the edges
            drawRect(Brush.verticalGradient(0f to Color.Transparent, 0.26f to Color.Black, 0.82f to Color.Black, 1f to Color.Transparent), blendMode = BlendMode.DstIn)
            drawRect(Brush.horizontalGradient(0f to Color.Transparent, 0.2f to Color.Black, 0.8f to Color.Black, 1f to Color.Transparent), blendMode = BlendMode.DstIn)
        })
    }

    @Composable
    override fun RingTime(text: String, stage: Stage) = Text(
        text, fontFamily = Fonts.grotesk, fontSize = 92.sp, fontWeight = FontWeight.Medium, letterSpacing = (-0.05).em, color = Color.White,
        style = TextStyle(shadow = Shadow(Color(0xCC3F93E8), Offset.Zero, 40f), fontFeatureSettings = "tnum"),
    )

    private companion object {
        const val ROUND = 120f // seconds for the galaxy to turn around once
        const val COVER = 0.70f // how much of the photo the glass hides
        val SHADE = Color(0xFF020712)
        val GLOW = Color(0xFF8FCBFF)
        val ASTRONAUT = Beast("galaxy_astronaut", 50f, floats = true)
        val EARTH = Beast("galaxy_earth", 380f, floats = true)

        /** A star with four points, 2 × 2 around the middle. */
        val STAR by lazy {
            Path().apply {
                moveTo(0f, -1f)
                cubicTo(0.08f, -0.26f, 0.26f, -0.08f, 1f, 0f)
                cubicTo(0.26f, 0.08f, 0.08f, 0.26f, 0f, 1f)
                cubicTo(-0.08f, 0.26f, -0.26f, 0.08f, -1f, 0f)
                cubicTo(-0.26f, -0.08f, -0.08f, -0.26f, 0f, -1f)
                close()
            }
        }

        /** A beam from the middle to both sides, that ends in nothing. */
        val BEAM by lazy { Path().apply { moveTo(0f, -1f); lineTo(1f, 0f); lineTo(0f, 1f); lineTo(-1f, 0f); close() } }
        val BEAM_LIGHT = Brush.radialGradient(listOf(Color.White, GLOW.copy(alpha = 0.6f), GLOW.copy(alpha = 0f)), Offset.Zero, 1f)

        /** The brightest stars of the two photos: where (0 … 1), and how large. */
        private fun stars(vararg n: Float) = n.toList().chunked(3).map { (x, y, r) -> Triple(x, y, r) }
        val SPARKS = stars(
            0.604f, 0.1117f, 1.5f, 0.1065f, 0.2208f, 1.2f, 0.3056f, 0.325f, 0.9f, 0.0981f, 0.08f, 0.8f, 0.094f, 0.4446f, 1.6f, 0.3157f, 0.4479f, 1.3f, 0.6398f, 0.2458f, 0.8f,
            0.2278f, 0.8283f, 0.9f, 0.6398f, 0.6658f, 0.8f, 0.6917f, 0.9246f, 0.9f, 0.8037f, 0.5571f, 0.7f, 0.888f, 0.9121f, 0.8f,
        )
        val SPARKS_LIVE = stars(
            0.3426f, 0.0404f, 0.9f, 0.5704f, 0.0921f, 1.2f, 0.2398f, 0.1425f, 0.9f, 0.3398f, 0.2183f, 1.1f, 0.6639f, 0.2362f, 0.8f, 0.9185f, 0.0371f, 0.8f,
            0.969f, 0.3515f, 1.7f, 0.8407f, 0.7375f, 0.8f, 0.3769f, 0.8338f, 0.9f, 0.4296f, 0.575f, 0.8f, 0.6677f, 0.3415f, 1.2f,
        )
    }
}

/**
 * Where the stars of a day are, from the [marks] of its steps: from left to right in time, up and down in turn. They keep a little
 * distance, also when two steps begin right after each other.
 */
internal fun constellation(marks: List<Float>): List<Offset> {
    val least = minOf(0.08f, 0.9f / marks.lastIndex.coerceAtLeast(1))
    val x = marks.toFloatArray()
    for (i in 1..x.lastIndex) x[i] = maxOf(x[i], x[i - 1] + least)
    x[x.lastIndex] = 1f
    for (i in x.lastIndex - 1 downTo 0) x[i] = minOf(x[i], x[i + 1] - least).coerceAtLeast(0f)
    return x.mapIndexed { i, at -> Offset(at, if (i == x.lastIndex) 0.30f else (if (i % 2 == 0) 0.72f else 0.28f) + 0.24f * (noise(i * 5 + 2) - 0.5f)) }
}
