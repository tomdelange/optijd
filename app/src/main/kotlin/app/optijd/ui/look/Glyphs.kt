package app.optijd.ui.look

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Paint
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp
import androidx.core.graphics.applyCanvas
import androidx.core.graphics.createBitmap
import app.optijd.R
import kotlin.math.ceil

/** The drawings of the looks, from two text files: an icon set for each look and the animals of Natuur. */
internal object Glyphs {
    private var icons = emptyMap<String, String>()
    private var animals = emptyMap<String, Animal>()
    private val built = HashMap<String, ImageVector>()

    fun load(context: Context) {
        fun lines(id: Int) = context.resources.openRawResource(id).bufferedReader().useLines { it.toList() }
        icons = parseIcons(lines(R.raw.icons))
        animals = parseAnimals(lines(R.raw.animals))
    }

    /** "p Train m…" → "p Train" to its path. */
    fun parseIcons(lines: List<String>) = lines.filter(String::isNotBlank).associate { it.substringBeforeLast(' ') to it.substringAfterLast(' ') }

    /** "fox 433 m…": name, width (all are 200 high and look to the right), path. */
    fun parseAnimals(lines: List<String>) = lines.filter(String::isNotBlank).map { it.split(' ', limit = 3) }.associate { (name, width, path) -> name to Animal(width.toFloat(), path) }

    /** Icon [name] of a look's [set]; null = use the normal one. */
    fun icon(set: Char, name: String): ImageVector? = built["$set $name"] ?: icons["$set $name"]?.let { path ->
        ImageVector.Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
            .addPath(addPathNodes(path), fill = SolidColor(Color.Black)).build().also { built["$set $name"] = it }
    }

    fun animal(name: String) = animals[name] ?: Animal(200f, "")
}

/** A silhouette: [HEIGHT] high, [width] wide, looking to the right. */
internal class Animal(val width: Float, private val data: String) {
    private val path: Path by lazy { PathParser().parsePathString(data).toPath() }
    private val pictures = HashMap<Int, Bitmap>()

    /** The silhouette as a picture for [height] on the screen, a little larger so that it stays sharp. Made once: a shape of hundreds of points costs a lot more on every tick. */
    fun picture(height: Float): Bitmap {
        val high = (ceil(height * 1.5f / 16).toInt() * 16).coerceIn(16, 1024)
        return pictures.getOrPut(high) {
            val k = high / (HEIGHT + 2 * EDGE)
            createBitmap(ceil((width + 2 * EDGE) * k).toInt(), high, Bitmap.Config.ALPHA_8).applyCanvas {
                scale(this.width / (this@Animal.width + 2 * EDGE), k)
                translate(EDGE, EDGE)
                drawPath(path.asAndroidPath(), Paint(Paint.ANTI_ALIAS_FLAG))
            }
        }
    }

    companion object {
        const val HEIGHT = 200f
        const val EDGE = 6f // empty space around it in the picture
    }
}
