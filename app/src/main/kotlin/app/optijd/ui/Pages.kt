package app.optijd.ui

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import app.optijd.ui.look.LocalStyle
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Whether you are looking at this page; the other one of [Pages] is there too, beside the screen. */
val LocalFront = compositionLocalOf { true }

private const val ENOUGH = 0.33f // swiped this far: go on

/**
 * Two pages next to each other: swipe to the left for the one on the [right], and to the right to go back. They follow your finger, so
 * on the way you see a part of both; let go after a third and it goes on by itself, before that it goes back. [open] = the right one is
 * in front. What scrolls or slides sideways itself keeps its own swipes. The right page is only made when the first one has
 * been on the screen for a moment, or when you go there.
 */
@Composable
fun Pages(open: Boolean, onOpen: (Boolean) -> Unit, swipe: Boolean, right: @Composable () -> Unit, main: @Composable () -> Unit) {
    val at = remember { Animatable(if (open) 1f else 0f) } // 0 = main in front, 1 = right
    var wide by remember { mutableIntStateOf(1) }
    var ready by remember { mutableStateOf(open) }
    val scope = rememberCoroutineScope()
    val style = LocalStyle.current
    val flick = with(LocalDensity.current) { 400.dp.toPx() } // a second: faster than this and it goes that way

    suspend fun go(open: Boolean, speed: Float = at.velocity) {
        ready = true
        at.animateTo(if (open) 1f else 0f, spring(Spring.DampingRatioNoBouncy, 330f, 0.0005f), speed)
    }
    LaunchedEffect(open) { if (at.targetValue != (if (open) 1f else 0f)) go(open) }
    LaunchedEffect(Unit) {
        delay(700)
        ready = true
    }

    val drag = rememberDraggableState { by ->
        ready = true
        // at once, so that the page never lags behind your finger
        scope.launch(start = CoroutineStart.UNDISPATCHED) { at.snapTo((at.value - by / wide).coerceIn(0f, 1f)) }
    }
    Layout(
        {
            Box { CompositionLocalProvider(LocalFront provides !open, content = main) }
            if (ready || open) Box { CompositionLocalProvider(LocalFront provides open, content = right) }
        },
        Modifier.draggable(
            drag, Orientation.Horizontal, enabled = swipe, startDragImmediately = at.isRunning,
            onDragStopped = { speed ->
                val to = if (speed < -flick) true else if (speed > flick) false else at.value > if (open) 1 - ENOUGH else ENOUGH
                onOpen(to)
                go(to, -speed / wide)
            },
        ),
    ) { pages, room ->
        wide = room.maxWidth.coerceAtLeast(1)
        val placed = pages.map { it.measure(Constraints.fixed(room.maxWidth, room.maxHeight)) }
        layout(room.maxWidth, room.maxHeight) {
            val p = at.value
            // [side]: −1 = all the way to the left, 0 = in front, 1 = to the right
            fun put(i: Int, side: Float) {
                if (side > -1f && side < 1f) placed.getOrNull(i)?.placeWithLayer((side * room.maxWidth).roundToInt(), 0) { style?.run { aside(side) } }
            }
            put(0, -p)
            put(1, 1 - p)
        }
    }

    // The back gesture of Android pulls the page along too.
    PredictiveBackHandler(open) { gesture ->
        try {
            gesture.collect { at.snapTo(1 - 0.3f * it.progress) }
            onOpen(false)
        } catch (e: CancellationException) {
            scope.launch { go(true) }
            throw e
        }
    }
}
