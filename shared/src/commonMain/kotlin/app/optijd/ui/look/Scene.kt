package app.optijd.ui.look

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import app.optijd.data.Files
import app.optijd.data.IOException
import app.optijd.data.slow
import kotlin.math.roundToInt
import kotlinx.coroutines.withContext

/**
 * A photo behind the whole page, with the blocks as frosted glass in front of it: Natuur, Galaxy and your own photo. [blurred] = the same
 * photo, small and vague: what you see through the glass, for [cover] (0 … 1) hidden by the colour of the [block]; [light] shines on it.
 * [whole] = the size of the photo, or something with the same shape; with [slides] it moves a little slower than the page.
 */
internal class Scene private constructor(
    private val photo: String, private val blurred: ImageBitmap, private val block: Color, private val cover: Float, private val light: Color,
    private val tint: ColorFilter?, private val whole: Size, private val slides: Boolean,
) {
    /** A photo of the app. */
    constructor(photo: String, soft: String, block: Color, cover: Float, light: Color = Color.White, tint: ColorFilter? = null) :
        this(photo, photo(soft, Use.FILLING), block, cover, light, tint, PHOTO, true)

    /** Your own. */
    constructor(photo: String, blurred: ImageBitmap, block: Color, cover: Float, light: Color, whole: Size) :
        this(photo, blurred, block, cover, light, if (light == Color.White) null else ColorFilter.tint(light, BlendMode.Modulate), whole, false)

    private val glass = glass(cover, 1f)
    private var other: Pair<Pane, Filling>? = null

    /** For [cover] hidden by the colour of the block, which is already in it, so that every block is drawn once and not twice. */
    private fun glass(cover: Float, alpha: Float): Filling {
        fun mix(light: Float, block: Float) = floatArrayOf(light * (1 - cover), block * cover * 255)
        val (r, g, b) = listOf(mix(light.red, block.red), mix(light.green, block.green), mix(light.blue, block.blue))
        return Filling(blurred, floatArrayOf(r[0], 0f, 0f, 0f, r[1], 0f, g[0], 0f, 0f, g[1], 0f, 0f, b[0], 0f, b[1], 0f, 0f, 0f, alpha, 0f))
    }

    private fun glass(pane: Pane): Filling = if (pane === Pane.WHOLE) glass else other?.takeIf { it.first == pane }?.second
        ?: glass(pane.of(cover), (pane.edge * 2).coerceAtMost(1f)).also { other = pane to it }

    /** Where the photo is on a screen of [all]: it fills it, and moves a little slower than the page. */
    fun place(all: Size, depth: Float): Rect {
        val full = whole * maxOf(all.width / whole.width, all.height * (if (slides) 1.04f else 1f) / whole.height)
        val left = (all.width - full.width) / 2
        return Rect(Offset(left, if (slides) -(depth * 0.05f).coerceIn(0f, full.height - all.height) else (all.height - full.height) / 2), full)
    }

    /** The photo itself, with [over] on it; that stands still. */
    @Composable
    fun Backdrop(stage: Stage, over: DrawScope.() -> Unit = {}) {
        var sharp by remember(photo) { mutableStateOf<ImageBitmap?>(null) }
        val clear = remember(photo) { Animatable(0f) }
        val wide = stage.ground.width
        LaunchedEffect(photo, wide > 0) {
            if (wide <= 0) return@LaunchedEffect
            sharp = try {
                withContext(slow) { Photos.get(photo, step(wide)) }
            } catch (_: IOException) { // your own photo is damaged: then only the blurred one
                return@LaunchedEffect
            }
            clear.animateTo(1f, tween(240))
        }
        Spacer(Modifier.fillMaxSize().onGloballyPositioned { stage.ground = it.boundsInRoot() }.paint {
            val at = place(size, stage.depth)
            fun picture(p: ImageBitmap, alpha: Float) = drawImage(p, dstOffset = IntOffset(at.left.roundToInt(), at.top.roundToInt()), dstSize = IntSize(at.width.roundToInt(), at.height.roundToInt()), alpha = alpha, colorFilter = tint)
            if (clear.value < 1f) picture(blurred, 1f)
            sharp?.let { picture(it, clear.value) }
            over()
        })
    }

    /** Frosted glass in this [shape]: the photo behind it, but blurred and with the colour of the block. [at] = where this is on the screen. */
    fun DrawScope.frost(shape: Path, at: Offset, stage: Stage, pane: Pane) {
        val ground = stage.ground
        if (ground.width > 0) {
            val photo = place(ground.size, stage.depth)
            drawIntoCanvas { glass(pane).draw(it, shape, photo.translate(ground.topLeft - at)) }
        } else drawPath(shape, block, pane.of(cover))
    }

    companion object {
        val PHOTO = Size(1080f, 2400f)

        /** On a small example of a screen, this [wide], not every dot of a photo is needed. */
        fun step(wide: Float) = if (small(wide)) 4 else 1
        fun small(wide: Float) = wide < PHOTO.width / 3
    }
}

/** Reads a photo of the app or, when [name] is a whole path, one of your own. */
internal fun photoFile(name: String): ByteArray = if (name[0] == '/') Files.read(name) else Files.asset("art/$name.webp")

/** Keeps the last photos, so that turning the phone or coming back does not load them again. */
internal object Photos {
    private val last = LinkedHashMap<String, ImageBitmap>()

    fun get(name: String, step: Int): ImageBitmap = last[name]?.takeIf { step == 1 } ?: photo(name, Use.SCREEN, step).also {
        if (step == 1) {
            last[name] = it
            if (last.size > 2) last.remove(last.keys.first()) // Galaxy has two at the same time
        }
    }
}
