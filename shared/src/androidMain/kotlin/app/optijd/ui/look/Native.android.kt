package app.optijd.ui.look

import android.app.Activity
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
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PaintFlagsDrawFilter
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Shader
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.view.PixelCopy
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

/** Where the photos and letters are; set at the start of the app. */
lateinit var assets: AssetManager

internal actual fun photo(name: String, use: Use, step: Int): ImageBitmap {
    val options = BitmapFactory.Options().apply {
        inScaled = false
        inSampleSize = step
        if (use != Use.FILLING && step == 1) inPreferredConfig = Bitmap.Config.HARDWARE // only in the memory of the graphics chip
    }
    val picture = assets.open("art/$name.webp").use { BitmapFactory.decodeStream(it, null, options) }!!
    if (use == Use.SMALL) picture.setHasMipMap(true) // also sharp when it is small
    return picture.asImageBitmap()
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
