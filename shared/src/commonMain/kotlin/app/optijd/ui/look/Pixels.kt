package app.optijd.ui.look

import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.optijd.time.between
import kotlin.math.floor
import kotlin.math.min

/** A drawing of dots: every letter is a colour, a full stop is nothing. Drawn as strips, so it stays sharp at any size. */
internal class Sprite(vararg rows: String) {
    val width = rows.maxOf { it.length }
    val height = rows.size

    private class Strip(val x: Int, val y: Int, val n: Int, val color: Char)

    private val strips = rows.flatMapIndexed { y, row ->
        buildList {
            var x = 0
            while (x < row.length) {
                val c = row[x]
                var n = 1
                while (x + n < row.length && row[x + n] == c) n++
                if (c != '.' && c != ' ') add(Strip(x, y, n, c))
                x += n
            }
        }
    }

    /** With its left top at [at]; [dot] = the size of one dot. */
    fun DrawScope.draw(at: Offset, dot: Float, flip: Boolean = false, color: (Char) -> Color) = strips.forEach {
        val x = if (flip) width - it.x - it.n else it.x
        drawRect(color(it.color), Offset(at.x + x * dot, at.y + it.y * dot), Size(it.n * dot, dot))
    }
}

/** On the grid of dots: nothing in Retro is ever in between two dots. */
internal fun Float.snap(dot: Float) = floor(this / dot) * dot

/** A rectangle with [steps] steps of one [dot] at every corner. */
internal fun stairs(size: Size, dot: Float, steps: Int, inset: Float = 0f): Path {
    val l = inset
    val t = inset
    val r = size.width - inset
    val b = size.height - inset
    val n = min(steps, floor(min(r - l, b - t) / 2 / dot).toInt()).coerceAtLeast(0)
    return Path().apply {
        moveTo(l + n * dot, t)
        lineTo(r - n * dot, t)
        for (i in n downTo 1) {
            lineTo(r - i * dot, t + (n - i + 1) * dot)
            lineTo(r - (i - 1) * dot, t + (n - i + 1) * dot)
        }
        lineTo(r, b - n * dot)
        for (i in 1..n) {
            lineTo(r - i * dot, b - (n - i + 1) * dot)
            lineTo(r - i * dot, b - (n - i) * dot)
        }
        lineTo(l + n * dot, b)
        for (i in n downTo 1) {
            lineTo(l + i * dot, b - (n - i + 1) * dot)
            lineTo(l + (i - 1) * dot, b - (n - i + 1) * dot)
        }
        lineTo(l, t + n * dot)
        for (i in 1..n) {
            lineTo(l + i * dot, t + (n - i + 1) * dot)
            lineTo(l + i * dot, t + (n - i) * dot)
        }
        close()
    }
}

/** A corner of steps, for the parts of Material (dialogs, fields, menus). */
internal class PixelShape(private val steps: Int, private val dot: Dp = 3.dp) : CornerBasedShape(CornerSize(dot), CornerSize(dot), CornerSize(dot), CornerSize(dot)) {
    override fun createOutline(size: Size, topStart: Float, topEnd: Float, bottomEnd: Float, bottomStart: Float, layoutDirection: LayoutDirection): Outline =
        Outline.Generic(stairs(size, topStart, steps))

    override fun copy(topStart: CornerSize, topEnd: CornerSize, bottomEnd: CornerSize, bottomStart: CornerSize) = PixelShape(steps, dot)
}

internal object Art {
    // An own hero: a round eater with an eye and a cap, not that of any game.
    val eatOpen = Sprite(
        "....RRRR....",
        "..RRRRRRR...",
        ".RRRRRRRRRR.",
        ".YYYYKYY....",
        "YYYYYYY.....",
        "YYYYYY......",
        "YYYYYY......",
        "YYYYYYY.....",
        ".YYYYYYY....",
        ".YYYYYYYY...",
        "..YYYYYYYY..",
        "....YYYY....",
    )
    val eatHalf = Sprite(
        "....RRRR....",
        "..RRRRRRR...",
        ".RRRRRRRRRR.",
        ".YYYYKYYYYY.",
        "YYYYYYYYYYY.",
        "YYYYYYYY....",
        "YYYYYYYY....",
        "YYYYYYYYYYY.",
        ".YYYYYYYYYY.",
        ".YYYYYYYYYY.",
        "..YYYYYYYY..",
        "....YYYY....",
    )
    val eatShut = Sprite(
        "....RRRR....",
        "..RRRRRRR...",
        ".RRRRRRRRRR.",
        ".YYYYKYYYYY.",
        "YYYYYYYYYYYY",
        "YYYYYYYYYYYY",
        "YYYYYYKKKKKK",
        "YYYYYYYYYYYY",
        ".YYYYYYYYYY.",
        ".YYYYYYYYYY.",
        "..YYYYYYYY..",
        "....YYYY....",
    )

    // The ones that chase it: little alarm clocks on legs. A = the colour of the clock.
    private val clockTop = arrayOf(
        ".AA......AA.",
        "AAAA.AA.AAAA",
        "AA.AAAAAA.AA",
        "..AAWWWWAA..",
        ".AAWWKWWWAA.",
        ".AWWWKWWWWA.",
        ".AWWWKKKWWA.",
        ".AAWWWWWWAA.",
        "..AAWWWWAA..",
        "...AAAAAA...",
    )
    val clockA = Sprite(*clockTop, "...A....A...", "..AA....AA..")
    val clockB = Sprite(*clockTop, "....A..A....", "....AA.AA...")

    val ship = Sprite(
        "....GG....",
        "...GWWG...",
        "...GCCG...",
        "..GGCCGG..",
        ".GGGGGGGG.",
        "GGRGGGGRGG",
        "G..R..R..G",
    )
    val saucerA = Sprite(
        "...GGGGGG...",
        "..GGGGGGGG..",
        ".GGKGGGGKGG.",
        ".GGGGGGGGGG.",
        "..G.GGGG.G..",
        ".G........G.",
        "..G......G..",
    )
    val saucerB = Sprite(
        "...GGGGGG...",
        "..GGGGGGGG..",
        ".GGKGGGGKGG.",
        ".GGGGGGGGGG.",
        "..G.GGGG.G..",
        "..G......G..",
        ".G........G.",
    )
    val house = Sprite(
        ".....RR.....",
        "....RRRR....",
        "...RRRRRR...",
        "..RRRRRRRR..",
        ".RRRRRRRRRR.",
        "..WWWWWWWW..",
        "..WCCWWDDW..",
        "..WCCWWDDW..",
        "..WWWWWDDW..",
        "..WWWWWDDW..",
    )
    val cherry = Sprite(
        ".......GG.",
        "......G.G.",
        ".....G..G.",
        "....G...G.",
        "..RR...RRR",
        ".RRRR.RWRR",
        ".RWRR.RRRR",
        ".RRRR..RR.",
        "..RR......",
    )
    val heart = Sprite(
        ".RR.RR.",
        "RWRRRRR",
        "RRRRRRR",
        ".RRRRR.",
        "..RRR..",
        "...R...",
    )

    /** The big alarm clock of the alarm screen, in two positions. */
    val alarmLeft = Sprite(
        "..YYY......YYY..",
        ".YYYYY....YYYYY.",
        "YYYYY.RRRR.YYYYY",
        "YYY.RRRRRRRR.YYY",
        "YY.RRWWWWWWRR.YY",
        "..RRWWWKWWWWRR..",
        "..RWWWWKWWWWWR..",
        ".RRWWWWKWWWWWRR.",
        ".RRWWWWKKKKWWRR.",
        ".RRWWWWWWWWWWRR.",
        "..RWWWWWWWWWWR..",
        "..RRWWWWWWWWRR..",
        "...RRWWWWWWRR...",
        "....RRRRRRRR....",
        "...RR.RRRR.RR...",
        "..RR........RR..",
    )
}
