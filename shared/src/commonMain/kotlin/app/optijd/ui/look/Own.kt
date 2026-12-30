package app.optijd.ui.look

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import app.optijd.data.Files
import app.optijd.data.IOException
import app.optijd.time.nowMillis
import kotlin.math.abs
import kotlin.math.roundToInt

/** A small picture as numbers, 0xFFrrggbb each. */
internal class Dots(val width: Int, val height: Int, val colors: IntArray) {
    val size get() = colors.size
    operator fun get(i: Int) = Color(colors[i])

    /** The size, and three bytes for each dot. */
    fun encode() = ByteArray(4 + colors.size * 3).also { to ->
        listOf(width shr 8, width, height shr 8, height).forEachIndexed { i, n -> to[i] = n.toByte() }
        colors.forEachIndexed { i, c -> for (k in 0..2) to[4 + i * 3 + k] = (c shr (16 - 8 * k)).toByte() }
    }

    companion object {
        /** null = this is something else. */
        fun decode(bytes: ByteArray): Dots? {
            fun at(i: Int) = bytes[i].toInt() and 255
            if (bytes.size < 4) return null
            val width = at(0) * 256 + at(1)
            val height = at(2) * 256 + at(3)
            if (width == 0 || height == 0 || bytes.size != 4 + width * height * 3) return null
            return Dots(width, height, IntArray(width * height) { i -> (255 shl 24) or (at(4 + i * 3) shl 16) or (at(5 + i * 3) shl 8) or at(6 + i * 3) })
        }
    }
}

/**
 * Your own photo, in the storage of the app and nowhere else: as large as the screen, and once more very small and blurred for the glass.
 * Each has the time it was made in its name.
 */
internal object Own {
    /** Where the photos are kept; also open before you unlock the phone, because an alarm has this background too. */
    var folder = ""

    fun sharp(made: Long) = "$folder/achtergrond-$made.jpg"
    private fun soft(made: Long) = "$folder/achtergrond-$made.zacht"

    /** The blurred one; null = the photo is gone. */
    fun dots(made: Long): Dots? = try {
        if (Files.exists(sharp(made)) && Files.exists(soft(made))) Dots.decode(Files.read(soft(made))) else null
    } catch (_: IOException) {
        null
    }

    /** Keeps [part] of [photo], [size] large. Slow: not on the main thread. @throws IOException when the disk is full */
    fun keep(photo: ImageBitmap, part: Rect, size: IntSize): Long {
        val made = nowMillis()
        val sharp = photo.cut(part, size)
        Files.write(soft(made), sharp.blurred().encode())
        Files.write(sharp(made), jpeg(sharp))
        return made
    }

    fun delete(made: Long) {
        Files.delete(sharp(made))
        Files.delete(soft(made))
    }
}

/** [part] of this photo as a new one of [size]; much smaller goes by halves, so that no detail begins to flicker. */
internal fun ImageBitmap.cut(part: Rect, size: IntSize): ImageBitmap {
    var from = this
    var at = IntOffset(part.left.roundToInt().coerceIn(0, width - 1), part.top.roundToInt().coerceIn(0, height - 1))
    var area = IntSize(part.width.roundToInt().coerceIn(1, width - at.x), part.height.roundToInt().coerceIn(1, height - at.y))
    while (true) {
        val last = area.width < size.width * 2 || area.height < size.height * 2
        val to = if (last) size else IntSize(area.width / 2, area.height / 2)
        val next = ImageBitmap(to.width, to.height)
        Canvas(next).drawImageRect(from, at, area, IntOffset.Zero, to, Paint().apply { filterQuality = FilterQuality.Medium })
        if (last) return next
        from = next
        at = IntOffset.Zero
        area = to
    }
}

private const val SMALL = 90 // dots wide

/** As small and vague as the glass needs it. */
internal fun ImageBitmap.blurred(): Dots {
    val w = SMALL
    val h = (SMALL * height / width.toFloat()).roundToInt().coerceIn(1, SMALL * 4)
    val all = IntArray(w * h)
    cut(Rect(0f, 0f, width.toFloat(), height.toFloat()), IntSize(w, h)).readPixels(all)
    val parts = Array(3) { k -> FloatArray(w * h) { i -> (all[i] shr (16 - 8 * k) and 255).toFloat() } }
    for (part in parts) repeat(3) { // three times a plain average is as good as a real blur
        average(part, h, w, 1, w)
        average(part, w, h, w, 1)
    }
    return Dots(w, h, IntArray(w * h) { i -> parts.fold(255) { n, p -> (n shl 8) or p[i].roundToInt().coerceIn(0, 255) } })
}

/** Every number becomes the average of itself and [REACH] on both sides, in [lines] lines of [n], [step] apart; the next line is [next] further. */
private fun average(all: FloatArray, lines: Int, n: Int, step: Int, next: Int) {
    val line = FloatArray(n)
    for (l in 0 until lines) {
        val begin = l * next
        fun at(i: Int) = all[begin + i.coerceIn(0, n - 1) * step]
        var sum = 0f
        for (i in -REACH..REACH) sum += at(i)
        for (i in 0 until n) {
            line[i] = sum / (2 * REACH + 1)
            sum += at(i + REACH + 1) - at(i - REACH)
        }
        for (i in 0 until n) all[begin + i * step] = line[i]
    }
}

private const val REACH = 3

/**
 * What goes well with a background: light or dark blocks, two colours that are in it, and how much of it the glass has to hide to keep
 * every word readable: at least [least], and more until the faintest words have contrast [clear]. [night] = the phone is dark: then a
 * bright photo is dimmed.
 */
internal class Mood(all: List<Color>, night: Boolean, least: Float, clear: Float, bright: Boolean? = null) {
    /** How much of its light the background keeps. */
    val dim: Float

    /** White letters on dark blocks. */
    val dark: Boolean
    val hues: Hues

    /** How much of the background the glass hides, 0 … 1. */
    val cover: Float

    /** White letters on the upper part of the background, where there is no block. */
    val darkTop: Boolean

    init {
        val light = all.map { it.level() }.average().toFloat()
        dim = if (night) (0.34f / light.coerceAtLeast(0.01f)).coerceIn(0.4f, 1f) else 1f
        dark = if (bright != null) !bright || night else light * dim < 0.56f
        darkTop = if (bright != null) dark else all.take(all.size / 7 + 1).map { it.level() * dim }.average() < 0.6
        val (one, two) = strongest(all)
        hues = hues(one, two, dark)
        val ends = all.sortedBy { it.level() }.let { if (dark) it.takeLast(it.size / 25 + 1) else it.take(it.size / 25 + 1) }.map { Color(it.red * dim, it.green * dim, it.blue * dim) }
        val style = Modern(dark, hues).colors
        val worst = ends.run { Color(map { it.red }.average().toFloat(), map { it.green }.average().toFloat(), map { it.blue }.average().toFloat()) }
        cover = generateSequence(least) { it + 0.02f }.takeWhile { it < 0.9f }.firstOrNull { c ->
            val glass = style.surfaceContainer.over(worst, c)
            listOf(style.onSurfaceVariant, style.primary, style.error).all { contrast(it, glass) >= clear }
        } ?: 0.9f
    }

    companion object {
        private fun Color.level() = 0.299f * red + 0.587f * green + 0.114f * blue
        private fun Color.over(back: Color, c: Float) = Color(red * c + back.red * (1 - c), green * c + back.green * (1 - c), blue * c + back.blue * (1 - c))

        /** The two hues (0 … 360) that you see most, and how strong they are (0 … 1). */
        private fun strongest(all: List<Color>): Pair<Hue, Hue> {
            val much = FloatArray(24)
            var strong = 0f
            for (c in all) {
                val high = maxOf(c.red, c.green, c.blue)
                val chroma = high - minOf(c.red, c.green, c.blue)
                if (chroma < 0.02f) continue
                val hue = 60 * when (high) {
                    c.red -> ((c.green - c.blue) / chroma).mod(6f)
                    c.green -> (c.blue - c.red) / chroma + 2
                    else -> (c.red - c.green) / chroma + 4
                }
                much[(hue / 15).toInt().coerceIn(0, 23)] += chroma * chroma
                strong += chroma
            }
            fun around(i: Int) = much[i] + 0.6f * (much[(i + 1) % 24] + much[(i + 23) % 24])
            fun apart(a: Int, b: Int) = abs(a - b).let { minOf(it, 24 - it) }
            val one = much.indices.maxBy(::around)
            val two = much.indices.filter { apart(it, one) >= 3 }.maxBy(::around).takeIf { around(it) > around(one) * 0.06f } ?: ((one + 3) % 24)
            val vivid = (strong / all.size * 3.2f).coerceIn(0f, 1f)
            return Hue(one * 15 + 7.5f, vivid) to Hue(two * 15 + 7.5f, vivid)
        }

        private class Hue(val turn: Float, val vivid: Float) {
            fun color(light: Float, strong: Float = 0.8f, by: Float = 0f) = Color.hsl((turn + by).mod(360f), (strong * (0.12f + 0.88f * vivid)).coerceIn(0f, 1f), light)

            /** As it is best to read on [back]. */
            fun on(back: Color, dark: Boolean) = generateSequence(if (dark) 0.74f else 0.40f) { it + if (dark) 0.02f else -0.02f }.takeWhile { it in 0.12f..0.96f }
                .map { color(it) }.firstOrNull { contrast(it, back) >= 7f } ?: if (dark) Color.White else Color.Black
        }

        private fun hues(one: Hue, two: Hue, dark: Boolean): Hues {
            val block = one.color(if (dark) 0.105f else 0.98f, if (dark) 0.26f else 0.6f)
            val band = listOf(one.color(0.62f), two.color(0.64f), one.color(0.70f, by = 24f), two.color(0.58f, by = -18f), one.color(0.66f, by = -24f), one.color(0.62f))
            return Hues(
                band.dropLast(1), one.on(block, dark), two.on(block, dark), one.color(if (dark) 0.05f else 0.95f, 0.4f), band,
                lit = if (dark) one.color(0.52f, 0.7f) else one.color(0.42f, 0.7f),
                knob = one.color(0.36f, 0.35f), block = block, faint = one.color(if (dark) 0.80f else 0.28f, 0.2f),
            )
        }
    }
}
