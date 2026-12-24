package app.optijd.ui.look

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.optijd.model.Plan
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * Natuur: a photo of the place over the whole screen, blocks of frosted glass in front of it, and the animals that live there.
 * What is different per place is in [Land]; this is what they share.
 */
class Nature(biome: Biome, dark: Boolean, private val resources: Resources) : Style(dark) {
    private val land = landOf(biome, dark)
    override val colors = land.colors.run { copy(surface = surfaceContainer) } // what fills the screen in front of the photo: searching
    override val warning = land.warning
    override val type = letters(Fonts.nunito, Fonts.fraunces, scale = 1f, strong = FontWeight.Bold, normal = FontWeight.Medium, features = "tnum")
    override val shapes = land.form.run { Shapes(shape(10.dp), shape(16.dp), shape(20.dp), shape(26.dp), shape(30.dp)) }
    override val icons = 'f'

    override val gap get() = 16.dp
    override val sky get() = 18.dp
    override val meadow get() = 44.dp
    override val timeWidth get() = 65.dp
    override val chipHeight get() = 36.dp
    override val mainHeight get() = 64.dp
    override val toggle get() = DpSize(56.dp, 32.dp)
    override val rush get() = 3.5f
    override val lightBars get() = land.air.red > 0.6f
    override val loose: Modifier
        get() = Modifier.clip(land.form.shape(14.dp)).background(colors.surfaceContainer.copy(alpha = if (dark) 0.72f else 0.8f)).padding(horizontal = 12.dp, vertical = 7.dp)

    override fun slide(): AnimationSpec<Float> = spring(0.62f, 420f)
    override fun fade(): AnimationSpec<Float> = tween(240)
    override fun GraphicsLayerScope.pressed(press: Float) {
        scaleX = 1 - 0.035f * press
        scaleY = 1 - 0.06f * press
    }

    override fun GraphicsLayerScope.arrive(stage: Stage, i: Int) {
        val p = stage.row(i, wait = 140f, each = 80f, take = 700f)
        if (p < 1f) land.run { settle(p, i) }
    }

    /** One step further into the landscape, or back. */
    override fun page(way: Int): ContentTransform = (fadeIn(tween(260, 60)) + scaleIn(tween(360), 1 - 0.07f * way)) togetherWith (fadeOut(tween(160)) + scaleOut(tween(300), 1 + 0.07f * way))

    // The photo
    private val blurred: Bitmap = BitmapFactory.decodeResource(resources, land.soft)
    private val glass = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        shader = BitmapShader(blurred, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        // the colour of the block is already in it, so that every block is drawn once and not twice
        val cover = if (dark) 0.74f else 0.84f
        fun mix(moon: Float, block: Float) = floatArrayOf(moon * (1 - cover), block * cover * 255)
        val (r, g, b) = land.colors.surfaceContainer.let { c -> (if (dark) land.moon else Color.White).let { m -> listOf(mix(m.red, c.red), mix(m.green, c.green), mix(m.blue, c.blue)) } }
        colorFilter = ColorMatrixColorFilter(floatArrayOf(r[0], 0f, 0f, 0f, r[1], 0f, g[0], 0f, 0f, g[1], 0f, 0f, b[0], 0f, b[1], 0f, 0f, 0f, 1f, 0f))
    }
    private val night = if (dark) ColorFilter.tint(land.moon, BlendMode.Modulate) else null

    /** Where the photo is on a screen of [all]: it fills it, and moves a little slower than the page. */
    private fun place(all: Size, depth: Float): Rect {
        val k = maxOf(all.width / PHOTO.width, all.height * 1.04f / PHOTO.height)
        val full = PHOTO * k
        return Rect(Offset((all.width - full.width) / 2, -(depth * 0.05f).coerceIn(0f, full.height - all.height)), full)
    }

    @Composable
    override fun Backdrop(stage: Stage) {
        val small = remember { blurred.asImageBitmap() }
        var sharp by remember { mutableStateOf<ImageBitmap?>(null) }
        val clear = remember { Animatable(0f) }
        val wide = stage.ground.width
        LaunchedEffect(land.photo, wide > 0) {
            if (wide <= 0) return@LaunchedEffect
            val step = if (wide < PHOTO.width / 3) 4 else 1 // a small example does not need the whole photo
            sharp = withContext(Dispatchers.IO) { Photos.get(resources, land.photo, step) }
            clear.animateTo(1f, tween(240))
        }
        Spacer(Modifier.fillMaxSize().onGloballyPositioned { stage.ground = it.boundsInRoot() }.paint { // this stands still
            val at = place(size, stage.depth)
            fun picture(p: ImageBitmap, alpha: Float) = drawImage(p, dstOffset = IntOffset(at.left.roundToInt(), at.top.roundToInt()), dstSize = IntSize(at.width.roundToInt(), at.height.roundToInt()), alpha = alpha, colorFilter = night)
            if (clear.value < 1f) picture(small, 1f)
            sharp?.let { picture(it, clear.value) }
            if (dark) drawRect(Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.32f), 0.3f to Color.Black.copy(alpha = 0.05f), 1f to Color.Black.copy(alpha = 0.3f)))
        })
        if (land.shines) Soft { dot -> land.run { light(stage, dot) } }
        Spacer(Modifier.fillMaxSize().paint {
            land.run { weather(stage, false, 0f) }
            if (!dark) px(170f).let { drawRect(Brush.verticalGradient(listOf(land.glow.copy(alpha = 0.6f), land.glow.copy(alpha = 0f)), 0f, it), size = Size(size.width, it)) } // so the clock and the title stay readable
        })
    }

    /** What comes past right in front of you while it searches and when a new list lands. */
    @Composable
    override fun Front(stage: Stage) {
        Spacer(Modifier.fillMaxSize().paint {
            val force = if (stage.clear) 0f else maxOf(stage.energy, stage.flash(1700f))
            if (force > 0f) land.run { weather(stage, true, force) }
        })
    }

    /** Frosted glass: the photo behind it, but blurred and with the colour of the block. */
    private fun DrawScope.frost(shape: Path, at: Offset, stage: Stage) {
        val ground = stage.ground
        if (ground.width > 0) {
            val photo = place(ground.size, stage.depth)
            glass.shader.setLocalMatrix(Matrix().apply {
                setScale(photo.width / blurred.width, photo.height / blurred.height)
                postTranslate(photo.left + ground.left - at.x, photo.top + ground.top - at.y)
            })
            drawIntoCanvas { it.nativeCanvas.drawPath(shape.asAndroidPath(), glass) }
        } else drawPath(shape, colors.surfaceContainer)
    }

    override fun DrawScope.panel(at: Offset, stage: Stage) {
        val r = 26.dp.toPx()
        frost(land.form.path(size, r), at, stage)
        val edge = 0.6.dp.toPx()
        drawPath(
            land.form.path(size, r, edge), Brush.verticalGradient(listOf(Color.White.copy(alpha = if (dark) 0.30f else 0.95f), Color.White.copy(alpha = if (dark) 0.07f else 0.35f))),
            style = Stroke(edge * 2),
        )
    }

    override fun DrawScope.crown(stage: Stage) = land.run { edge(stage) }

    @Composable
    override fun Title(text: String, main: Boolean, modifier: Modifier) = Text(
        text, modifier, fontFamily = Fonts.fraunces, fontSize = if (main) 42.sp else 32.sp, lineHeight = 46.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.015).em,
        color = land.air, style = TextStyle(shadow = Shadow(land.glow, Offset.Zero, 22f)),
    )

    @Composable
    override fun Heading(text: String, modifier: Modifier) = Text(
        text, modifier.paint { land.run { emblem(Offset(px(7f), px(12.5f)), px(7.5f), colors.primary, 12f) } }.padding(start = 24.dp),
        fontFamily = Fonts.fraunces, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, lineHeight = 25.sp,
    )

    /** A trail of prints from the step to its minutes. */
    override fun DrawScope.leader(from: Float) {
        var x = from + px(13f)
        var n = 0
        while (x < size.width - px(11f)) {
            drawOval(colors.primary, Offset(x, size.height / 2 + px(if (n % 2 == 0) -1.8f else 1.4f)), Size(px(3.4f), px(2.1f)), alpha = 0.42f)
            x += px(9f)
            n++
        }
    }

    override fun DrawScope.mark(late: Boolean) = drawRoundRect((if (late) colors.error else warning).copy(alpha = 0.16f), Offset(px(-7f), px(-2f)), Size(size.width - px(2f), size.height + px(4f)), CornerRadius(px(9f)))

    /** Your day as a walk through the landscape: something grows at every step, and the animal is where you are now. */
    @Composable
    override fun ListTop(plan: Plan, stage: Stage) {
        val track = rememberTrack(plan)
        Spacer(Modifier.padding(top = 2.dp, bottom = 6.dp).fillMaxWidth().height(54.dp).paint {
            val run = stage.arrived.part(80f, 900f).soft()
            val left = px(12f)
            val wide = size.width - 2 * left
            fun x(p: Float) = left + p * wide
            fun y(x: Float) = size.height - px(5f + 11f * land.run { hill(x / density, stage.t) })
            val now = track.now
            fun stretch(a: Float, b: Float): Path = Path().apply {
                val n = 60
                for (i in 0..n) (a + (b - a) * i / n).let { if (i == 0) moveTo(it, y(it)) else lineTo(it, y(it)) }
            }
            val end = size.width * run
            if (end <= 1f) return@paint
            val hills = stretch(0f, end).apply { lineTo(end, size.height); lineTo(0f, size.height); close() }
            drawPath(hills, Brush.verticalGradient(listOf(colors.primary.copy(alpha = 0.34f), colors.primary.copy(alpha = 0.04f)), size.height - px(16f), size.height))
            drawPath(stretch(0f, end), colors.primary.copy(alpha = 0.55f), style = Stroke(px(1.5f), cap = StrokeCap.Round))
            // the trip is a road in the second colour
            track.travel.takeIf { it in 0 until track.marks.lastIndex }?.let { drawPath(stretch(minOf(x(track.marks[it]), end), minOf(x(track.marks[it + 1]), end)), colors.tertiary, style = Stroke(px(3f), cap = StrokeCap.Round)) }
            land.run {
                track.marks.dropLast(1).forEachIndexed { i, m ->
                    val grown = stage.row(i, wait = 260f, each = 110f, take = 620f).bounce()
                    val near = i > 0 && (m - track.marks[i - 1] < 0.045f || 1 - m < 0.07f) // too close to the one before, or to the end
                    if (grown > 0.02f && !near) plant(Offset(x(m), y(x(m))), px(21f) * grown, i + 2, colors.primary.copy(alpha = 1f), stage.t)
                }
                emblem(Offset(x(1f) - px(2f), y(x(1f)) - px(12f)), px(9.5f) * stage.row(track.marks.size, wait = 260f, each = 110f, take = 620f).bounce(), colors.tertiary, stage.t * 7)
                val at = x(now * 0.94f + 0.03f)
                if (now > 0f && now < 1f) walker(Offset(at, y(at)), stage.t)
            }
        })
    }

    // Things you tap
    private fun DrawScope.part(r: Float, fill: Color, edge: Color, inset: Float = 0f) {
        drawPath(land.form.path(size, px(r), inset), fill)
        drawPath(land.form.path(size, px(r), inset + px(0.6f)), edge, style = Stroke(px(1.2f)))
    }

    private val clearing = if (dark) Color.White else Color.White // light parts of the glass
    private fun sheer(press: Float) = clearing.copy(alpha = if (dark) 0.07f + 0.07f * press else 0.62f - 0.25f * press)
    private val rim = colors.primary.copy(alpha = if (dark) 0.32f else 0.28f)

    override fun DrawScope.field(press: Float) = part(16f, sheer(press), rim)

    override fun DrawScope.chip(on: Float, press: Float) {
        part(18f, sheer(press), rim)
        if (on > 0f) drawPath(land.form.path(size, px(18f)), Brush.verticalGradient(listOf(lerp(colors.primary, Color.White, 0.14f), colors.primary)), on)
    }

    override fun chipInk(on: Boolean) = if (on) colors.onPrimary else colors.onSurface

    override fun DrawScope.button(kind: Press, press: Float, enabled: Boolean) {
        val r = minOf(size.height / density / 2, 28f)
        when (kind) {
            Press.MAIN, Press.SOLID -> full(land.form.path(size, px(r)), 0f, enabled)
            Press.TONAL -> part(r, colors.secondaryContainer.copy(alpha = 1 - 0.2f * press), rim)
            Press.EDGE -> part(r, sheer(press), rim)
            Press.QUIET -> if (press > 0f) drawPath(land.form.path(size, px(r)), colors.primary.copy(alpha = 0.14f * press))
        }
    }

    private fun DrawScope.full(shape: Path, t: Float, enabled: Boolean) {
        val alpha = if (enabled) 1f else 0.4f
        drawPath(shape, Brush.verticalGradient(listOf(lerp(colors.primary, Color.White, 0.2f), colors.primary, lerp(colors.primary, Color.Black, 0.1f))), alpha)
        if (enabled) clipPath(shape) { land.run { grain(t) } }
        drawPath(shape, Color.White, alpha * 0.28f, Stroke(px(1f)))
    }

    override fun DrawScope.main(stage: Stage, press: Float, enabled: Boolean) = full(land.form.path(size, px(28f)), stage.t, enabled)

    override fun DrawScope.spot(press: Float) = drawCircle(colors.primary.copy(alpha = 0.16f * press))

    override fun DrawScope.plate(press: Float) = part(20f, colors.surfaceContainer.copy(alpha = (if (dark) 0.66f else 0.8f) - 0.15f * press), Color.White.copy(alpha = if (dark) 0.2f else 0.8f))

    @Composable
    override fun RowScope.MainLabel(icon: ImageVector, text: String) {
        Icon(icon, null, Modifier.size(22.dp))
        Text(text, Modifier.padding(start = 10.dp, bottom = 1.dp), fontFamily = Fonts.fraunces, fontWeight = FontWeight.SemiBold, fontSize = 19.sp)
    }

    /** A window on the landscape, in which the animals travel along until your list is there. */
    @Composable
    override fun Busy(text: String, stage: Stage) {
        val begin = remember { stage.t }
        Spacer(Modifier.fillMaxSize().paint {
            val shape = land.form.path(size, px(28f))
            clipPath(shape) { land.run { chase(stage.t - begin + 3f) } }
            drawPath(land.form.path(size, px(28f), px(0.8f)), Color.White, 0.55f, Stroke(px(1.6f)))
        })
    }

    /** The knob rolls to the other side, with the sign of the place on it. */
    override fun DrawScope.toggle(from: Float, to: Float, on: Float, enabled: Boolean) {
        val all = Size(size.width, size.height)
        drawPath(land.form.path(all, size.height / 2), lerp(if (dark) Color(0x40FFFFFF) else colors.onSurface.copy(alpha = 0.22f), colors.primary, on))
        val edge = px(3f)
        val d = size.height - 2 * edge
        val room = size.width - 2 * edge - d
        val x = edge + minOf(from, to) * room
        val w = d + (maxOf(from, to) - minOf(from, to)) * room
        drawRoundRect(if (dark) lerp(Color(0xFFD9DEDA), Color.White, on) else Color.White, Offset(x, edge), Size(w, d), CornerRadius(d / 2))
        land.run { emblem(Offset(x + w / 2, size.height / 2), d * 0.36f, lerp(Color(0xFF8B938E), if (dark) colors.secondaryContainer else colors.primary, on), (from + to) * 90) }
    }

    override fun DrawScope.radio(on: Float) {
        drawCircle(lerp(colors.outline, colors.primary, on.coerceIn(0f, 1f)), size.minDimension / 2 - px(1f), style = Stroke(px(1.7f)))
        if (on > 0f) land.run { emblem(center, size.minDimension * 0.34f * on, colors.primary, (1 - on) * 90) }
    }

    override fun DrawScope.segments(n: Int, left: Float, right: Float) {
        part(size.height / density / 2, sheer(0f), rim)
        val edge = px(3f)
        val w = (size.width - 2 * edge) / n
        val shape = land.form.path(Size((right - left) * w, size.height - 2 * edge), size.height / 2 - edge)
        withTransform({ translate(edge + left * w, edge) }) { drawPath(shape, Brush.verticalGradient(listOf(lerp(colors.primary, Color.White, 0.14f), colors.primary), 0f, size.height)) }
    }

    override fun DrawScope.slider(at: Float, stops: Int) {
        val r = px(13f)
        val y = size.height / 2
        val x = r + at * (size.width - 2 * r)
        val h = px(5f)
        drawRoundRect(colors.primary.copy(alpha = 0.22f), Offset(0f, y - h / 2), Size(size.width, h), CornerRadius(h))
        drawRoundRect(colors.primary, Offset(0f, y - h / 2), Size(x, h), CornerRadius(h))
        drawCircle(Color.Black, r + px(1.5f), Offset(x, y + px(1f)), 0.12f)
        drawCircle(Color.White, r, Offset(x, y))
        land.run { emblem(Offset(x, y), r * 0.7f, if (dark) colors.secondaryContainer else colors.primary, at * 360) }
    }

    override fun DrawScope.bar(progress: Float?, t: Float) {
        val round = CornerRadius(size.height / 2)
        drawRoundRect(colors.primary.copy(alpha = 0.2f), cornerRadius = round)
        val w = size.width * (progress ?: 0.32f)
        val x = if (progress != null) 0f else loop(t, 1.7f) * (size.width + w) - w
        val from = x.coerceAtLeast(0f)
        val to = (x + w).coerceAtMost(size.width)
        if (to > from) drawRoundRect(colors.primary, Offset(from, 0f), Size(to - from, size.height), round)
    }

    override fun frame(shape: Shape) = Modifier.border(1.dp, rim, shape)

    @Composable
    override fun RingArt(stage: Stage) = Spacer(Modifier.size(250.dp, 200.dp).paint { land.run { wake(stage.t) } })

    @Composable
    override fun RingTime(text: String, stage: Stage) = Text(
        text, fontFamily = Fonts.fraunces, fontSize = 92.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.03).em, color = land.air,
        style = TextStyle(shadow = Shadow(land.glow, Offset.Zero, 34f), fontFeatureSettings = "lnum"),
    )

    private companion object {
        val PHOTO = Size(1080f, 2400f)
    }
}

/** Keeps the last photo, so that turning the phone or coming back does not load it again. */
private object Photos {
    private var last: Triple<Int, Int, ImageBitmap>? = null

    fun get(resources: Resources, id: Int, step: Int): ImageBitmap {
        last?.takeIf { it.first == id && it.second == step }?.let { return it.third }
        val options = BitmapFactory.Options().apply {
            inScaled = false
            inSampleSize = step
            if (step == 1) inPreferredConfig = Bitmap.Config.HARDWARE // only in the memory of the graphics chip
        }
        return BitmapFactory.decodeResource(resources, id, options).asImageBitmap().also { if (step == 1) last = Triple(id, step, it) }
    }
}
