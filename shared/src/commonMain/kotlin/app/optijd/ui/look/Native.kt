package app.optijd.ui.look

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontWeight

// The few things a look draws with that Android and iPhone do in their own way.

/** What a photo is for: over the whole screen, much smaller than it is, or as [Filling]. */
internal enum class Use { SCREEN, SMALL, FILLING }

/** Photo [name] of assets/art; with [step] 4 only every fourth dot, for an example. Slow: not on the main thread. */
internal expect fun photo(name: String, use: Use, step: Int = 1): ImageBitmap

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
