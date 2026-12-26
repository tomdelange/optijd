package app.optijd.ui.look

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp
import app.optijd.data.Files

/** The drawings of the looks, from a text file: an icon set for each look. */
internal object Glyphs {
    private var icons = emptyMap<String, String>()
    private val built = HashMap<String, ImageVector>()

    fun load() {
        icons = parseIcons(Files.asset("icons.txt").decodeToString().lines())
    }

    /** "p Train m…" → "p Train" to its path. */
    fun parseIcons(lines: List<String>) = lines.filter(String::isNotBlank).associate { it.substringBeforeLast(' ') to it.substringAfterLast(' ') }

    /** Icon [name] of a look's [set]; null = use the normal one. */
    fun icon(set: Char, name: String): ImageVector? = built["$set $name"] ?: icons["$set $name"]?.let { path ->
        ImageVector.Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
            .addPath(addPathNodes(path), fill = SolidColor(Color.Black)).build().also { built["$set $name"] = it }
    }
}
