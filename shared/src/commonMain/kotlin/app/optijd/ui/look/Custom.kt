package app.optijd.ui.look

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp

/** Custom: Modern with a background of your own, and the colours that go with it. */
internal abstract class Custom(private val mood: Mood) : Modern(mood.dark, mood.hues) {
    override val through get() = 1 - mood.cover
    override val busy get() = true
    override val loose: Modifier
        get() = Modifier.clip(SmoothShape(14.dp)).background(colors.surfaceContainer.copy(alpha = 0.72f)).padding(horizontal = 12.dp, vertical = 7.dp)

    override val lightBars get() = mood.darkTop

    @Composable
    override fun Title(text: String, main: Boolean, modifier: Modifier) =
        CompositionLocalProvider(LocalContentColor provides if (mood.darkTop) Color.White else Color(0xFF0B0D14)) { super.Title(text, main, modifier) }

    override fun DrawScope.plate(press: Float) {
        val shape = smooth(size, size.height)
        drawPath(shape, lerp(colors.surfaceContainer, colors.onSurface, 0.2f * press), 0.7f)
        rim(shape, 1f, 1f)
    }

    /** So the clock and the title stay readable. */
    protected fun DrawScope.top() = 160.dp.toPx().let {
        val color = if (mood.darkTop) Color.Black else Color.White
        drawRect(Brush.verticalGradient(listOf(color.copy(alpha = 0.45f), color.copy(alpha = 0f)), 0f, it), size = Size(size.width, it))
    }
}

/** Photo [made], of which [dots] is the small blurred one, with the blocks as frosted glass in front of it. */
internal class OwnPhoto private constructor(mood: Mood, made: Long, dots: Dots) : Custom(mood) {
    constructor(made: Long, dots: Dots, night: Boolean) : this(Mood(List(dots.size) { dots[it] }, night, least = 0.62f, clear = 4.5f), made, dots)

    private val scene = Scene(Own.sharp(made), picture(dots), colors.surfaceContainer, mood.cover, Color(mood.dim, mood.dim, mood.dim), Size(dots.width.toFloat(), dots.height.toFloat()))

    @Composable
    override fun Backdrop(stage: Stage) = scene.Backdrop(stage) { top() }

    override fun DrawScope.body(shape: Path, at: Offset, stage: Stage, pane: Pane) = scene.run { frost(shape, at, stage, pane) }
}

/** What Android tells about the background of your phone: at most three [colors] of it, and whether black letters stand out on it. */
internal data class Wallpaper(val colors: List<Color>, val bright: Boolean)

/** The background of your [phone]. Android shows it behind the app, but the app can't look at it: this is clear glass. */
internal class OverPhone private constructor(private val phone: Wallpaper, private val mood: Mood) : Custom(mood) {
    constructor(phone: Wallpaper, night: Boolean) : this(phone, Mood(phone.colors, night, least = 0.64f, clear = 3f, bright = phone.bright))

    override val onWallpaper get() = true

    @Composable
    override fun Backdrop(stage: Stage) = Spacer(Modifier.fillMaxSize().paint {
        if (stage.example) { // in a small example there is nothing behind: something like it
            val (one, two, three) = List(3) { phone.colors[minOf(it, phone.colors.lastIndex)] }
            drawRect(Brush.verticalGradient(listOf(one, two)))
            drawRect(Brush.radialGradient(listOf(three, three.copy(alpha = 0f)), Offset(size.width * 0.9f, size.height * 0.75f), size.width))
        }
        if (mood.dim < 1f) drawRect(Color.Black, alpha = 1 - mood.dim)
        top()
    })

    override fun DrawScope.body(shape: Path, at: Offset, stage: Stage, pane: Pane) = drawPath(shape, colors.surfaceContainer, pane.of(mood.cover))
}
