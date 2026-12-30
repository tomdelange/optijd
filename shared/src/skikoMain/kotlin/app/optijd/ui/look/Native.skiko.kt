package app.optijd.ui.look

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.graphics.asSkiaPath
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.skiaCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font
import app.optijd.data.Files
import app.optijd.data.IOException
import kotlin.math.pow
import kotlin.math.roundToInt
import org.jetbrains.skia.BlendMode
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorFilter
import org.jetbrains.skia.ColorMatrix
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.FilterBlurMode
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageFilter
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.MaskFilter
import org.jetbrains.skia.Matrix33
import org.jetbrains.skia.Paint
import org.jetbrains.skia.SamplingMode
import org.jetbrains.skia.Surface

// Drawing with Skia: iPhone, and the computer that makes test pictures.

/** The whole photo each time; Skia makes the smaller ones it needs. */
internal actual fun photo(name: String, use: Use, step: Int): ImageBitmap = decode(photoFile(name)) ?: throw IOException(name)

internal actual fun picture(dots: Dots): ImageBitmap = Image.makeRaster(
    ImageInfo(dots.width, dots.height, ColorType.BGRA_8888, ColorAlphaType.OPAQUE), ByteArray(dots.size * 4) { i -> (dots.colors[i / 4] shr (8 * (i % 4))).toByte() }, dots.width * 4,
).toComposeImageBitmap()

internal actual fun jpeg(picture: ImageBitmap): ByteArray = Image.makeFromBitmap(picture.asSkiaBitmap()).encodeToData(EncodedImageFormat.JPEG, 93)?.bytes ?: throw IOException("jpeg")

/** null = this is not a picture. */
internal fun decode(file: ByteArray): ImageBitmap? = try {
    Image.makeFromEncoded(file).toComposeImageBitmap()
} catch (_: IllegalArgumentException) {
    null
}

/** Skia draws a small layer as sharp as a large one, so here it takes a real blur. */
internal actual fun vague(color: Color, much: Float, times: Int, blur: Float): RenderEffect? {
    val same = ByteArray(256) { it.toByte() }
    val strong = ByteArray(256) { a -> ((1 - (1 - a / 255f * much).pow(times)) * 255).roundToInt().toByte() }
    val tint = ColorFilter.makeBlend(color.toArgb(), BlendMode.SRC_IN)
    val soft = ImageFilter.makeBlur(blur, blur, FilterTileMode.DECAL)
    return ImageFilter.makeColorFilter(ColorFilter.makeComposed(tint, ColorFilter.makeTableARGB(strong, same, same, same)), soft, null).asComposeRenderEffect()
}

@Composable
internal actual fun rememberWallpaper(): Wallpaper? = null

internal actual fun letter(file: String, weight: FontWeight, flexible: Boolean): Font = Font(
    "$file ${weight.weight}", Files.asset("fonts/$file.ttf"), weight, FontStyle.Normal,
    if (flexible) FontVariation.Settings(FontVariation.weight(weight.weight)) else FontVariation.Settings(),
)

internal actual fun shade(width: Int, height: Int, shape: Path, out: Float, down: Float, blur: Float): ImageBitmap {
    val surface = Surface.makeRaster(ImageInfo.makeA8((width + 1) / 2, (height + 1) / 2))
    surface.canvas.run {
        scale(0.5f, 0.5f)
        translate(out, out)
        val soft = Paint().apply {
            isAntiAlias = true
            maskFilter = MaskFilter.makeBlur(FilterBlurMode.NORMAL, blur * 0.57735f + 0.5f) // what Android makes of the same number
        }
        save()
        translate(0f, down)
        drawPath(shape.asSkiaPath(), soft)
        restore()
        drawPath(shape.asSkiaPath(), Paint().apply { isAntiAlias = true; blendMode = BlendMode.CLEAR })
    }
    return surface.makeImageSnapshot().toComposeImageBitmap()
}

internal actual fun Canvas.withoutGrain(draw: () -> Unit) = draw() // Skia has none

internal actual class Filling actual constructor(picture: ImageBitmap, colors: FloatArray) {
    private val image = Image.makeFromBitmap(picture.asSkiaBitmap())
    private val paint = Paint().apply {
        isAntiAlias = true
        colorFilter = ColorFilter.makeMatrix(ColorMatrix(FloatArray(20) { if (it % 5 == 4) colors[it] / 255 else colors[it] })) // Skia adds 0..1, not 0..255
    }

    actual fun draw(canvas: Canvas, shape: Path, place: Rect) {
        val sx = place.width / image.width
        val sy = place.height / image.height
        paint.shader = image.makeShader(FilterTileMode.CLAMP, FilterTileMode.CLAMP, SamplingMode.LINEAR, Matrix33(sx, 0f, place.left, 0f, sy, place.top, 0f, 0f, 1f))
        canvas.skiaCanvas.drawPath(shape.asSkiaPath(), paint)
    }
}

internal actual class Camera(private val layer: GraphicsLayer) {
    actual val around = Modifier.drawWithContent {
        layer.record { this@drawWithContent.drawContent() }
        drawLayer(layer)
    }
    actual suspend fun photo(): ImageBitmap? = if (layer.size.width > 0) layer.toImageBitmap() else null
}

@Composable
internal actual fun rememberCamera(): Camera {
    val layer = rememberGraphicsLayer()
    return remember(layer) { Camera(layer) }
}
