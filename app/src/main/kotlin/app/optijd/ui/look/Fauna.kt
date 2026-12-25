package app.optijd.ui.look

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * An animal of Natuur, standing still: a photo without its background, [height] dp high on the screen. [at] = where it stands in the
 * free space it gets, from 0 (left) to 1 (right); [flip] = mirrored; [floats] = it swims, so it has no shadow on the ground.
 */
internal class Beast(val photo: Int, val height: Float, val at: Float = 0.5f, val flip: Boolean = false, val floats: Boolean = false) {
    fun small(height: Float) = Beast(photo, height, at, flip, floats)
}

/** Who lives in a place: one or two on [top] of the list, the others in the free spots within the blocks, and one that wakes you. */
internal class Herd(
    val top: List<Beast>, val goal: Beast, val alarms: Beast, val trail: Beast, val from: Beast, val button: List<Beast>, val hero: Beast,
) {
    fun at(den: Den) = when (den) {
        Den.GOAL -> listOf(goal)
        Den.ALARMS -> listOf(alarms)
        Den.TRAIL -> listOf(trail)
        Den.FROM -> listOf(from)
        Den.BUTTON -> button
    }

    val all get() = top + Den.entries.flatMap(::at) + hero
}

/** Moonlight on an animal: its photo in a cooler light, and a bright edge at the side of the moon, so that it stands out from the dark. */
internal class Moonlight(moon: Color) {
    private val cool = lerp(moon, Color.White, 0.72f)
    val photo = ColorFilter.colorMatrix(ColorMatrix().apply {
        listOf(cool.red, cool.green, cool.blue).forEachIndexed { i, k ->
            this[i, i] = k * 1.12f
            this[i, 4] = 14f
        }
    })
    val edge = ColorFilter.tint(lerp(moon, Color.White, 0.6f))
}

/** The photos of the animals that are on the screen. */
internal object Fauna {
    private val pictures = mutableStateMapOf<Int, ImageBitmap>()

    operator fun get(photo: Int): ImageBitmap? = pictures[photo]

    /** Away from the screen: until it is there, there is just no animal yet. */
    suspend fun load(resources: Resources, beasts: List<Beast>) = beasts.map { it.photo }.distinct().filter { it !in pictures }.forEach { id ->
        pictures[id] = withContext(Dispatchers.IO) {
            val options = BitmapFactory.Options().apply {
                inScaled = false
                inPreferredConfig = Bitmap.Config.HARDWARE // only in the memory of the graphics chip
            }
            BitmapFactory.decodeResource(resources, id, options).apply { setHasMipMap(true) }.asImageBitmap() // also sharp when it is small
        }
    }
}

/** [beast] with its feet on [foot], [scale] times its own size; [light] = the light of the moment. */
internal fun DrawScope.stand(beast: Beast, foot: Offset, light: Moonlight? = null, scale: Float = 1f) {
    val picture = Fauna[beast.photo] ?: return
    val h = px(beast.height) * scale
    val w = h * picture.width / picture.height
    if (!beast.floats) moved(foot + Offset(0f, -px(1f)), 0f, w * 0.5f, px(3.5f)) {
        drawCircle(Brush.radialGradient(listOf(Color.Black.copy(alpha = 0.36f), Color.Transparent), Offset.Zero, 1f), 1f, Offset.Zero)
    }
    moved(foot, 0f, if (beast.flip) -1f else 1f, 1f) {
        val at = IntOffset((-w / 2).roundToInt(), -h.roundToInt())
        val size = IntSize(w.roundToInt(), h.roundToInt())
        if (light != null) translate(-px(0.6f), -px(0.8f)) { drawImage(picture, dstOffset = at, dstSize = size, alpha = 0.6f, colorFilter = light.edge) }
        drawImage(picture, dstOffset = at, dstSize = size, colorFilter = light?.photo)
    }
}

/** [beast] on the lower edge of [room], if it fits: a little smaller is fine, but not less than three quarters. */
internal fun DrawScope.fit(beast: Beast, room: Rect, light: Moonlight?) {
    val picture = Fauna[beast.photo] ?: return
    val w = px(beast.height) * picture.width / picture.height
    val scale = minOf(1f, room.width / w, room.height / px(beast.height))
    if (scale >= 0.75f) stand(beast, Offset(room.left + w * scale / 2 + (room.width - w * scale) * beast.at, room.bottom), light, scale)
}
