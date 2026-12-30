package app.optijd.ui.look

import android.app.Activity
import android.app.WallpaperColors
import android.app.WallpaperManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.BlurMaskFilter
import android.graphics.ColorMatrixColorFilter
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PaintFlagsDrawFilter
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Shader
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.view.PixelCopy
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import app.optijd.data.slow
import app.optijd.ui.theme.phoneColors
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import kotlin.coroutines.resume
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

/** Where the photos and letters are; set at the start of the app. */
lateinit var assets: AssetManager

internal actual fun photo(name: String, use: Use, step: Int): ImageBitmap {
    val options = BitmapFactory.Options().apply {
        inScaled = false
        inSampleSize = step
        if (use != Use.FILLING && step == 1) inPreferredConfig = Bitmap.Config.HARDWARE // only in the memory of the graphics chip
    }
    val picture = (if (name[0] == '/') File(name).inputStream() else assets.open("art/$name.webp")).use { BitmapFactory.decodeStream(it, null, options) } ?: throw IOException(name)
    if (use == Use.SMALL) picture.setHasMipMap(true) // also sharp when it is small
    return picture.asImageBitmap()
}

internal actual fun picture(dots: Dots) = Bitmap.createBitmap(dots.colors, dots.width, dots.height, Bitmap.Config.ARGB_8888).asImageBitmap()

internal actual fun jpeg(picture: ImageBitmap): ByteArray = ByteArrayOutputStream().also { picture.asAndroidBitmap().compress(Bitmap.CompressFormat.JPEG, 93, it) }.toByteArray()

private const val MOST = 4096 // dots wide or high: more does not fit on the graphics chip of every phone

private fun decode(context: Context, uri: Uri): ImageBitmap? = try {
    if (Build.VERSION.SDK_INT >= 28) ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { d, info, _ ->
        d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        val k = MOST / maxOf(info.size.width, info.size.height).toFloat()
        if (k < 1) d.setTargetSize((info.size.width * k).toInt().coerceAtLeast(1), (info.size.height * k).toInt().coerceAtLeast(1))
    } else {
        fun <T> read(use: (InputStream) -> T): T = context.contentResolver.openInputStream(uri)?.use(use) ?: throw IOException()
        val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        read { BitmapFactory.decodeStream(it, null, size) }
        val part = generateSequence(1) { it * 2 }.first { maxOf(size.outWidth, size.outHeight) / it <= MOST }
        val picture = read { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = part }) } ?: throw IOException()
        val turn = when (read { ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, 0) }) { // how you held the camera
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        if (turn == 0f) picture else Bitmap.createBitmap(picture, 0, 0, picture.width, picture.height, Matrix().apply { setRotate(turn) }, true)
    }.asImageBitmap()
} catch (_: IOException) {
    null
} catch (_: SecurityException) { // it is not yours to see
    null
}

internal actual fun vague(color: Color, much: Float, times: Int, blur: Float): RenderEffect? = null // not every Android can blur

@Composable
internal actual fun rememberGallery(done: (ImageBitmap?) -> Unit): () -> Unit {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val open = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch { done(withContext(slow) { decode(context, uri) }) }
    }
    return { open.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
}

@Composable
internal actual fun rememberWallpaper(): Wallpaper? {
    val context = LocalContext.current
    val own = phoneColors(false) // before Android 8.1 nothing is known: the colours of the app
    fun look(): Wallpaper {
        val c = if (Build.VERSION.SDK_INT >= 27) WallpaperManager.getInstance(context).getWallpaperColors(WallpaperManager.FLAG_SYSTEM) else null
        if (c == null) return Wallpaper(listOf(lerp(own.primary, Color.Black, 0.5f)), false)
        val all = listOfNotNull(c.primaryColor, c.secondaryColor, c.tertiaryColor).map { Color(it.toArgb()) }
        return Wallpaper(all, if (Build.VERSION.SDK_INT >= 31) c.colorHints and WallpaperColors.HINT_SUPPORTS_DARK_TEXT != 0 else all[0].luminance() > 0.45f)
    }
    var now by remember { mutableStateOf(look()) }
    if (Build.VERSION.SDK_INT >= 27) DisposableEffect(context) {
        val manager = WallpaperManager.getInstance(context)
        val hears = WallpaperManager.OnColorsChangedListener { _, _ -> now = look() }
        manager.addOnColorsChangedListener(hears, Handler(Looper.getMainLooper()))
        onDispose { manager.removeOnColorsChangedListener(hears) }
    }
    return now
}

@OptIn(ExperimentalTextApi::class)
internal actual fun letter(file: String, weight: FontWeight, flexible: Boolean): Font =
    if (flexible) Font("fonts/$file.ttf", assets, weight, variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)))
    else Font("fonts/$file.ttf", assets, weight)

internal actual fun shade(width: Int, height: Int, shape: Path, out: Float, down: Float, blur: Float): ImageBitmap {
    val picture = Bitmap.createBitmap((width + 1) / 2, (height + 1) / 2, Bitmap.Config.ALPHA_8)
    android.graphics.Canvas(picture).run {
        scale(0.5f, 0.5f)
        translate(out, out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.maskFilter = BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL)
        save()
        translate(0f, down)
        drawPath(shape.asAndroidPath(), paint)
        restore()
        drawPath(shape.asAndroidPath(), Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR) })
    }
    return picture.asImageBitmap()
}

private val plain = PaintFlagsDrawFilter(Paint.DITHER_FLAG, 0)

internal actual fun Canvas.withoutGrain(draw: () -> Unit) {
    nativeCanvas.drawFilter = plain
    draw()
    nativeCanvas.drawFilter = null
}

internal actual class Filling actual constructor(picture: ImageBitmap, colors: FloatArray) {
    private val wide = picture.width
    private val high = picture.height
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        shader = BitmapShader(picture.asAndroidBitmap(), Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        colorFilter = ColorMatrixColorFilter(colors)
    }

    actual fun draw(canvas: Canvas, shape: Path, place: Rect) {
        paint.shader.setLocalMatrix(Matrix().apply {
            setScale(place.width / wide, place.height / high)
            postTranslate(place.left, place.top)
        })
        canvas.nativeCanvas.drawPath(shape.asAndroidPath(), paint)
    }
}

/** Copies the window as it is: photos in the memory of the graphics chip can't be drawn again. */
internal actual class Camera(private val activity: Activity?) {
    actual val around: Modifier get() = Modifier

    actual suspend fun photo(): ImageBitmap? {
        val view = activity?.window?.decorView?.takeIf { it.width > 0 } ?: return null
        return suspendCancellableCoroutine<Bitmap?> { go ->
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            try {
                PixelCopy.request(activity.window, bitmap, { go.resume(if (it == PixelCopy.SUCCESS) bitmap else null) }, Handler(Looper.getMainLooper()))
            } catch (_: IllegalArgumentException) { // the window is just closing
                go.resume(null)
            }
        }?.asImageBitmap()
    }
}

@Composable
internal actual fun rememberCamera(): Camera {
    val activity = LocalActivity.current
    return remember(activity) { Camera(activity) }
}

@Composable
internal actual fun rememberCalm(): Boolean {
    val context = LocalContext.current
    fun look() = context.getSystemService(PowerManager::class.java).isPowerSaveMode ||
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    var calm by remember { mutableStateOf(look()) }
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) {
                calm = look()
            }
        }
        context.registerReceiver(receiver, IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED))
        onDispose { context.unregisterReceiver(receiver) }
    }
    return calm
}
