package app.optijd.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColor
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import app.optijd.time.between
import app.optijd.ui.look.LocalStage
import app.optijd.ui.look.LocalStyle
import kotlin.math.abs
import kotlin.math.round
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.launch

// Everything that moves. The rule: an animation only shows a change that has already happened, nothing ever
// waits for it. With "Animaties verwijderen" on in Android, all of it is off.

private const val FADE = 180

/** Old content fades out, new fades in on the same spot, and the block grows or shrinks along. */
fun AnimatedContentTransitionScope<*>.swap(): ContentTransform = fadeIn(tween(FADE, 40)) togetherWith fadeOut(tween(90)) using
    SizeTransform(clip = false) { _, _ -> spring(Spring.DampingRatioNoBouncy, 700f) }

/** Unfolds [content] while [value] is there, and folds the last one away when it becomes null. */
@Composable
fun <T : Any> Unfold(value: T?, content: @Composable (T) -> Unit) {
    val last = remember { arrayOfNulls<Any>(1) } // still needed while it folds away
    if (value != null) last[0] = value
    val size = spring<IntSize>(Spring.DampingRatioNoBouncy, 700f)
    AnimatedVisibility(
        value != null,
        enter = expandVertically(size) + fadeIn(tween(FADE)), exit = shrinkVertically(size) + fadeOut(tween(90)),
    ) {
        @Suppress("UNCHECKED_CAST")
        (last[0] as T?)?.let { content(it) }
    }
}

/** Row [i] of a new list comes in, the way the look does that. */
@Composable
fun Modifier.arrive(i: Int): Modifier {
    val s = LocalStyle.current ?: return this
    val stage = LocalStage.current
    return graphicsLayer { s.run { arrive(stage, i) } }.drawWithContent { s.run { arriving(stage, i) } }
}

/** Fades [content] in and out on its place. */
@Composable
fun Fade(visible: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) =
    AnimatedVisibility(visible, modifier, enter = fadeIn(tween(FADE)), exit = fadeOut(tween(FADE))) { content() }

/** Text that rolls to its new value, like a departure board: later comes from below, earlier from above. */
@Composable
fun RollText(
    text: String, modifier: Modifier = Modifier, style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified, fontWeight: FontWeight? = null, own: Boolean = true,
) {
    LocalStyle.current?.takeIf { own }?.let { return it.Roll(text, modifier, style, color, fontWeight) } // a look can have its own way
    AnimatedContent(
        text, modifier, label = "tekst",
        transitionSpec = {
            val up = if (targetState > initialState) 1 else -1
            val move: FiniteAnimationSpec<IntOffset> = spring(0.85f, 700f)
            slideInVertically(move) { up * it / 2 } + fadeIn(tween(FADE)) togetherWith
                slideOutVertically(move) { -up * it / 2 } + fadeOut(tween(90)) using SizeTransform(clip = false)
        },
    ) { Text(it, style = style, color = color, fontWeight = fontWeight) }
}

/**
 * One of [options]: the coloured pill slides to your choice. Its front edge is quicker than its back edge, so
 * it stretches on the way, and the label colours fade along.
 */
@Composable
fun <T> SlideSwitch(options: List<T>, selected: T, onSelect: (T) -> Unit, label: (T) -> String, icon: (T) -> ImageVector, modifier: Modifier = Modifier) {
    LocalStyle.current?.let { return StyleSwitch(it, options, selected, onSelect, label, icon, modifier) }
    val c = MaterialTheme.colorScheme
    val at = updateTransition(options.indexOf(selected).coerceAtLeast(0), "keuze")
    val left by at.animateFloat({ spring(0.9f, if (targetState > initialState) 350f else 1100f) }, "links") { it.toFloat() }
    val right by at.animateFloat({ spring(0.9f, if (targetState > initialState) 1100f else 350f) }, "rechts") { it + 1f }
    val pill = c.secondaryContainer
    Row(
        modifier.fillMaxWidth().height(48.dp).clip(CircleShape).background(c.surface)
            .border(1.dp, c.outlineVariant, CircleShape).selectableGroup().padding(4.dp)
            .drawBehind {
                val w = size.width / options.size
                val x = left.coerceIn(0f, options.size - 1f) * w
                drawRoundRect(pill, Offset(x, 0f), Size(right.coerceIn(1f, options.size.toFloat()) * w - x, size.height), CornerRadius(size.height / 2))
            },
    ) {
        options.forEachIndexed { i, option ->
            val color by at.animateColor({ tween(FADE) }, "kleur") { if (it == i) c.onSecondaryContainer else c.onSurfaceVariant }
            Row(
                Modifier.weight(1f).fillMaxHeight().clip(CircleShape).selectable(option == selected, role = Role.RadioButton) { onSelect(option) },
                Arrangement.Center, Alignment.CenterVertically,
            ) {
                Icon(icon(option), null, Modifier.padding(end = 8.dp).size(18.dp), tint = color)
                Text(label(option), style = MaterialTheme.typography.labelLarge, color = color)
            }
        }
    }
}

/**
 * Makes a scrolling screen feel like it is on springs: what is far from your finger follows a little later, so
 * the gaps open and close while you scroll. Whole pixels only: text between two pixels is blurry and slow to draw. Only moves finished drawings: no new layout, no recomposition.
 */
class Fluid(private val scroll: ScrollState) {
    private val follower = Animatable(scroll.value.toFloat())
    private var on by mutableFloatStateOf(0f)
    private var touch = Float.NaN

    /** How hard the content is pulled right now: −1 (fast towards the top) … 0 (still) … 1. */
    fun pull(full: Float): Float {
        val lag = (scroll.value - follower.value) * on
        return lag / (full + abs(lag))
    }

    /** Pixels between your finger and [y] (in the scrolled content). */
    fun distance(y: Float) = abs(y - scroll.value - if (touch.isNaN()) scroll.viewportSize / 2f else touch)

    val viewport get() = scroll.viewportSize.coerceAtLeast(1)

    /** A new touch; ignored while things still move, otherwise they would jump. */
    fun touched(y: Float) {
        if (abs(scroll.value - follower.value) < 2f) touch = y
    }

    suspend fun follow() = coroutineScope {
        on = if (currentCoroutineContext()[MotionDurationScale]?.scaleFactor == 0f) 0f else 1f
        // launch, not collectLatest: animateTo takes over the speed of the one still running.
        snapshotFlow { scroll.value }.collect { launch { follower.animateTo(it.toFloat(), spring(0.7f, 450f)) } }
    }
}

/** Where a [Section] is on the screen, for the things in it. */
class Area {
    var at: LayoutCoordinates? = null
    var top = 0f
    var height = 0f
    val middle get() = top + height / 2
}

val LocalFluid = compositionLocalOf<Fluid?> { null }
val LocalArea = compositionLocalOf<Area?> { null }

/** Remembers where you touch the screen, without taking the touch. */
fun Modifier.touches(fluid: Fluid) = pointerInput(fluid) {
    awaitPointerEventScope {
        while (true) {
            val e = awaitPointerEvent(PointerEventPass.Initial)
            if (e.type == PointerEventType.Press) fluid.touched(e.changes.first().position.y)
        }
    }
}

/** For a direct child of a [Screen]: moves at most 13 dp, so blocks never touch. */
@Composable
fun Modifier.fluidBlock(me: Area = remember { Area() }): Modifier {
    val fluid = LocalFluid.current ?: return this
    return onPlaced {
        me.at = it
        me.top = it.parentLayoutCoordinates?.localPositionOf(it)?.y ?: 0f
        me.height = it.size.height.toFloat()
    }.graphicsLayer {
        val pull = fluid.pull(100.dp.toPx())
        translationY = if (pull == 0f) 0f else round(pull * 13.dp.toPx() * (fluid.distance(me.middle) / fluid.viewport).coerceAtMost(1f))
    }
}

/** For a group of things in a [Section]: moves at most 8 dp within it, so it stays inside the edge. */
@Composable
fun Modifier.fluid(): Modifier {
    val fluid = LocalFluid.current ?: return this
    val block = LocalArea.current ?: return this
    val me = remember { Area() }
    return onPlaced {
        me.top = block.at?.takeIf { b -> b.isAttached }?.localPositionOf(it)?.y ?: 0f
        me.height = it.size.height.toFloat()
    }.graphicsLayer {
        val pull = fluid.pull(100.dp.toPx())
        translationY = if (pull == 0f || block.height == 0f) 0f
        else round(pull * 8.dp.toPx() * (fluid.distance(block.top + me.middle) - fluid.distance(block.middle)) / (block.height / 2))
    }
}
