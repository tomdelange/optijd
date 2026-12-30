package app.optijd.ui.look

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontWeight

// The few things a look draws with that Android and iPhone do in their own way.

/** What a photo is for: over the whole screen, much smaller than it is, or as [Filling]. */
internal enum class Use { SCREEN, SMALL, FILLING }

/**
 * Photo [name] of assets/art, or your own when it is a whole path; with [step] 4 only every fourth dot, for an example. Slow: not on the
 * main thread. @throws IOException when it can't be read
 */
internal expect fun photo(name: String, use: Use, step: Int = 1): ImageBitmap

/** These [dots] as a picture for [Filling]. */
internal expect fun picture(dots: Dots): ImageBitmap

/** This [picture] as a file. */
internal expect fun jpeg(picture: ImageBitmap): ByteArray

/** Lets you choose a photo; [done] gets it as large as a phone can handle, or null when it can't be read. Choosing nothing does nothing. */
@Composable
internal expect fun rememberGallery(done: (ImageBitmap?) -> Unit): () -> Unit

/** What is known about the background of your phone; null = an app can't show it here (iPhone). */
@Composable
internal expect fun rememberWallpaper(): Wallpaper?

/**
 * For [cloud]: everything vague (by [blur] dots) and in [color], and as strong as when it lies on top of itself [times] times, [much]
 * each time. null = on this phone it becomes vague by making it small.
 */
internal expect fun vague(color: Color, much: Float, times: Int, blur: Float): RenderEffect?

/** A letter from assets/fonts; [flexible] = the file has every weight in it. */
internal expect fun letter(file: String, weight: FontWeight, flexible: Boolean): Font

/**
 * A blurred [shape] of [width] × [height] dots, only how see-through it is and at half the size: it lies [out] dots from the edges, is
 * [down] lower and [blur] soft, and there is nothing where the shape itself is.
 */
internal expect fun shade(width: Int, height: Int, shape: Path, out: Float, down: Float, blur: Float): ImageBitmap

/** Without the fine grain that a phone may put in gradients: stretched, you would see it as a pattern. */
internal expect fun Canvas.withoutGrain(draw: () -> Unit)

/** Fills shapes with a [picture] in changed [colors] (4 × 5, as in a ColorMatrix), as if it lies at `place` behind them. */
internal expect class Filling(picture: ImageBitmap, colors: FloatArray) {
    fun draw(canvas: Canvas, shape: Path, place: Rect)
}

/** Takes a picture of the screen, for [Reveal]. */
internal expect class Camera {
    /** Goes around everything that has to be in the picture. */
    val around: Modifier
    suspend fun photo(): ImageBitmap?
}

@Composable
internal expect fun rememberCamera(): Camera

/** The battery saver is on, or you don't want things to move. */
@Composable
internal expect fun rememberCalm(): Boolean
