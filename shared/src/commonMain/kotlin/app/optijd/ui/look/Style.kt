package app.optijd.ui.look

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.optijd.model.Plan
import app.optijd.time.between
import app.optijd.ui.Ic
import app.optijd.ui.RollText

/** What kind of button: the one thing to do, a full one, a soft one, one with an edge, or only text. */
enum class Press { MAIN, SOLID, TONAL, EDGE, QUIET }

/**
 * A spot in a block where nothing else is, and a look can put something: next to where you are going, next to the extra alarms,
 * between a step and its minutes, on the field with where you leave from, and on the main button.
 */
enum class Den { GOAL, ALARMS, TRAIL, FROM, BUTTON }

/**
 * What is left of a block when you want to see more or less through it than its look has by itself: how much of its plain colour comes
 * on top ([solid]), and how much of the block itself ([body]) and of its edge, shadow and marks ([edge]) is still there.
 */
data class Pane(val solid: Float, val body: Float, val edge: Float) {
    /** What becomes of glass that hides [cover] of what is behind it. */
    fun of(cover: Float) = if (solid > 0f) cover + (1 - cover) * solid else cover * body

    companion object {
        /** As the look has it. */
        val WHOLE = Pane(0f, 1f, 1f)

        /** [clear] = what you chose, 0 (nothing comes through) … 100 (the block is gone); [through] = how see-through the look has it by itself. */
        fun of(clear: Int?, through: Float): Pane {
            val see = (clear ?: return WHOLE) / 100f
            return when {
                see == through -> WHOLE
                see < through -> Pane(1 - see / through, 1f, 1f)
                else -> Pane(0f, (1 - see) / (1 - through), ((1 - see) / minOf(0.25f, 1 - through)).coerceAtMost(1f)) // the edge stays longest: you see where a block is
            }
        }
    }
}

/** The style of this screen; null = Standaard: plain Material You, as Android draws it. */
val LocalStyle = compositionLocalOf<Style?> { null }

/**
 * A look of its own. What something does, where it is and how you use it is the same for every look and lives in
 * Controls.kt and the screens; a style says how it is drawn and how it moves. Every `paint` draws behind the content of
 * the thing itself, in its size. Values from 0 to 1 are animated: how far something is pressed ([press]) or chosen ([on]).
 */
abstract class Style(val dark: Boolean) {
    abstract val colors: ColorScheme
    abstract val warning: Color
    abstract val type: Typography
    abstract val shapes: Shapes

    /** Which icons, see res/raw/icons.txt. */
    abstract val icons: Char

    // Measures
    open val side: Dp get() = 16.dp // left and right of the page
    open val gap: Dp get() = 12.dp // between blocks
    open val inner: Dp get() = 16.dp // within a block
    open val sky: Dp get() = 0.dp // free space above the title of the main screen, to see the background
    open val meadow: Dp get() = 0.dp // free space between that title and the list
    open val timeWidth: Dp get() = 60.dp
    open val chipHeight: Dp get() = 34.dp
    open val mainHeight: Dp get() = 52.dp
    open val toggle: DpSize get() = DpSize(52.dp, 30.dp)
    open val chipIcons: Boolean get() = true
    open val chipPad: Dp get() = 12.dp // left and right of the word
    open val actionPad: Dp get() = chipPad
    open val outdent: Dp get() = 0.dp // how far the content of a field sticks out to the left, so it lines up

    /** For text that is not in a block. */
    open val loose: Modifier get() = Modifier

    /** The clock and the battery on top are white. */
    open val lightBars: Boolean get() = dark

    /** The background of the phone is behind this look: its window is see-through. */
    open val onWallpaper: Boolean get() = false

    // Movement
    open val fps: Int get() = 24 // on a screen of 60 pictures a second this becomes 20
    open val rush: Float get() = 5f // how much faster the background goes while searching
    open fun slide(): AnimationSpec<Float> = spring(0.85f, 600f)
    open fun fade(): AnimationSpec<Float> = tween(180)
    open val snap: Boolean get() = false // touches light up at once instead of fading
    open fun GraphicsLayerScope.pressed(press: Float) {
        scaleX = 1 - 0.03f * press
        scaleY = scaleX
    }

    /** Row [i] of a new list comes in. */
    open fun GraphicsLayerScope.arrive(stage: Stage, i: Int) {
        val p = stage.row(i)
        alpha = p
        translationY = (1 - p) * 16.dp.toPx()
    }

    /** Draws row [i] while it comes in, and what goes over it. */
    open fun ContentDrawScope.arriving(stage: Stage, i: Int) = drawContent()

    /** A page that is (partly) beside the screen: [side] from −1 (to the left) over 0 (in front) to 1 (to the right). */
    open fun GraphicsLayerScope.aside(side: Float) {}

    // Behind and in front of everything
    @Composable
    open fun Backdrop(stage: Stage) {
    }

    @Composable
    open fun Front(stage: Stage) {
    }

    // Blocks and what is in them
    /** How much you see through a block of this look, 0 … 1. */
    open val through: Float get() = 0f

    /** There is a photo behind the blocks: without them, the words need a [cloud] to stand out. */
    open val busy: Boolean get() = false
    abstract fun DrawScope.panel(at: Offset, stage: Stage, pane: Pane)

    /** On the top edge of the block with your list; may draw above it. */
    open fun DrawScope.crown(stage: Stage) {}

    @Composable
    open fun Title(text: String, main: Boolean, modifier: Modifier) =
        Text(text, modifier.semantics { heading() }, style = MaterialTheme.typography.headlineMedium)

    @Composable
    open fun Heading(text: String, modifier: Modifier) = Text(text, modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)

    /** Between the name of a step (which ends at [from]) and its minutes. */
    open fun DrawScope.leader(from: Float) {}

    /** Something in [den]; [room] is the free space, its lower edge the ground. */
    open fun DrawScope.guest(den: Den, room: Rect) {}

    /** How much higher [den] is made for that. */
    open fun space(den: Den): Dp = 0.dp

    /** Behind the time you arrive, when that is [late] or only just in time. */
    open fun DrawScope.mark(late: Boolean) {}

    /** A small picture of the whole list, above it. */
    @Composable
    open fun ListTop(plan: Plan, stage: Stage) {
    }

    /** A text that changes. */
    @Composable
    open fun Roll(text: String, modifier: Modifier, style: TextStyle, color: Color, weight: FontWeight?) = RollText(text, modifier, style, color, weight, own = false)

    // Things you tap
    abstract fun DrawScope.field(press: Float)
    abstract fun DrawScope.chip(on: Float, press: Float)

    /** A chip that does something instead of being chosen. */
    open fun DrawScope.action(press: Float) = chip(0f, press)
    open fun chipInk(on: Boolean): Color = if (on) colors.onSecondaryContainer else colors.onSurfaceVariant
    abstract fun DrawScope.button(kind: Press, press: Float, enabled: Boolean)

    /** The main button, which can also show how busy it is. */
    open fun DrawScope.main(stage: Stage, press: Float, enabled: Boolean) = button(Press.MAIN, press, enabled)
    open fun buttonInk(kind: Press, enabled: Boolean): Color = when (kind) {
        Press.MAIN, Press.SOLID -> colors.onPrimary
        Press.TONAL -> colors.onSecondaryContainer
        else -> colors.primary
    }.let { if (enabled) it else it.copy(alpha = 0.4f) }

    /** The round spot behind an icon you tap. */
    open fun DrawScope.spot(press: Float) = drawCircle(colors.onSurface.copy(alpha = 0.12f * press))

    /** Behind the icons next to the title. */
    open fun DrawScope.plate(press: Float) = spot(press)

    /** What is in the main button while it searches; the whole button is yours. */
    @Composable
    abstract fun Busy(text: String, stage: Stage)

    @Composable
    open fun RowScope.MainLabel(icon: ImageVector, text: String) {
        Icon(icon, null)
        Text("  $text", style = MaterialTheme.typography.titleMedium)
    }

    /** A switch: [from] and [to] are the edges of the knob, 0 … 1; [on] the colour. */
    abstract fun DrawScope.toggle(from: Float, to: Float, on: Float, enabled: Boolean)
    abstract fun DrawScope.radio(on: Float)

    /** One of [n]: the chosen part goes from [left] to [right], in parts. */
    abstract fun DrawScope.segments(n: Int, left: Float, right: Float)
    open fun segmentInk(on: Boolean): Color = chipInk(on)

    /** A slider with the knob at [at] (0 … 1) and [stops] places to stop in between. */
    abstract fun DrawScope.slider(at: Float, stops: Int)

    /** Progress 0 … 1; null = busy, no idea how far. */
    abstract fun DrawScope.bar(progress: Float?, t: Float)

    /** The edge of dialogs and menus, which have this [shape]. */
    open fun frame(shape: Shape): Modifier = Modifier

    /** The picture above the time when an alarm rings. */
    @Composable
    open fun RingArt(stage: Stage) = Icon(Ic.Bell, null)

    @Composable
    open fun RingTime(text: String, stage: Stage) = Text(text, fontSize = 88.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
}

/** How well you see [a] on [b]: 1 is not at all, 21 is black on white (WCAG). */
internal fun contrast(a: Color, b: Color): Float {
    val (low, high) = listOf(a.luminance() + 0.05f, b.luminance() + 0.05f).sorted()
    return high / low
}

/** Is a word in this colour easy to read on [back] (WCAG AA)? */
private fun Color.stands(back: Color) = contrast(this, back) >= 4.5f

/** All 45 colours of Material from the few that matter. */
internal fun palette(
    dark: Boolean, ink: Color, faint: Color, primary: Color, onPrimary: Color, chosen: Color, onChosen: Color,
    back: Color, block: Color, raised: Color, line: Color, error: Color, extra: Color = primary, onError: Color = back,
): ColorScheme {
    val pale = if (back.stands(ink)) back else block // the bar with a message is the other way around: this is its text
    return (if (dark) darkColorScheme() else lightColorScheme()).copy(
        primary = primary, onPrimary = onPrimary, primaryContainer = chosen, onPrimaryContainer = onChosen,
        inversePrimary = listOf(primary, extra, lerp(primary, pale, 0.5f)).firstOrNull { it.stands(ink) } ?: pale,
        secondary = primary, onSecondary = onPrimary, secondaryContainer = chosen, onSecondaryContainer = onChosen,
        tertiary = extra, onTertiary = onPrimary, tertiaryContainer = chosen, onTertiaryContainer = onChosen,
        background = back, onBackground = ink, surface = back, onSurface = ink, surfaceVariant = raised, onSurfaceVariant = faint, surfaceTint = primary,
        inverseSurface = ink, inverseOnSurface = pale, error = error, onError = onError, errorContainer = error, onErrorContainer = onError,
        outline = faint, outlineVariant = line, scrim = Color.Black, surfaceBright = raised, surfaceDim = back,
        surfaceContainerLowest = back, surfaceContainerLow = block, surfaceContainer = block, surfaceContainerHigh = block, surfaceContainerHighest = raised,
    )
}

/** The text sizes of Material in another letter: [body] for text, [head] for titles; [scale] for letters that are wide or small. */
internal fun letters(
    body: FontFamily, head: FontFamily = body, scale: Float = 1f, headScale: Float = scale, strong: FontWeight = FontWeight.SemiBold,
    normal: FontWeight = FontWeight.Normal, tight: TextUnit = 0.sp, features: String? = null,
): Typography {
    fun TextStyle.own(family: FontFamily, k: Float, w: FontWeight) =
        copy(fontFamily = family, fontSize = fontSize * k, lineHeight = lineHeight * maxOf(k, 1f), letterSpacing = tight, fontWeight = w, fontFeatureSettings = features)
    val m = Typography()
    return Typography(
        m.displayLarge.own(head, headScale, strong), m.displayMedium.own(head, headScale, strong), m.displaySmall.own(head, headScale, strong),
        m.headlineLarge.own(head, headScale, strong), m.headlineMedium.own(head, headScale, strong), m.headlineSmall.own(head, headScale, strong),
        m.titleLarge.own(head, headScale, strong), m.titleMedium.own(body, scale, strong), m.titleSmall.own(body, scale, strong),
        m.bodyLarge.own(body, scale, normal), m.bodyMedium.own(body, scale, normal), m.bodySmall.own(body, scale, normal),
        m.labelLarge.own(body, scale, strong), m.labelMedium.own(body, scale, strong), m.labelSmall.own(body, scale, strong),
    )
}
