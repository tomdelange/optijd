package app.optijd.ui.look

import android.app.Activity
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.DelegatableNode
import kotlin.coroutines.resume
import kotlin.math.hypot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

/** Another look opens up as a circle from the place you tapped: a picture of the old screen lies on top, with a growing hole in it. */
class Reveal(private val scope: CoroutineScope?) {
    private var old by mutableStateOf<ImageBitmap?>(null)
    private var from = Offset.Zero
    private val grow = Animatable(0f)
    private var job: Job? = null

    /** Runs in the scope of the whole screen: what you tapped may be made anew in the other look. */
    fun switch(activity: Activity, at: Offset, change: () -> Unit) {
        job?.cancel()
        job = scope?.launch { run(activity, at, change) }
    }

    private suspend fun run(activity: Activity, at: Offset, change: () -> Unit) {
        val view = activity.window.decorView
        val picture = if (view.width > 0) withTimeoutOrNull(300) { photo(activity, view.width, view.height) } else null
        from = at
        grow.snapTo(0f)
        old = picture?.asImageBitmap()
        change()
        try {
            grow.animateTo(1f, tween(650, 60, FastOutSlowInEasing))
        } finally {
            old = null
        }
    }

    private suspend fun photo(activity: Activity, w: Int, h: Int): Bitmap? = suspendCancellableCoroutine { go ->
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        try {
            PixelCopy.request(activity.window, bitmap, { go.resume(if (it == PixelCopy.SUCCESS) bitmap else null) }, Handler(Looper.getMainLooper()))
        } catch (_: IllegalArgumentException) { // the window is just closing
            go.resume(null)
        }
    }

    internal fun ContentDrawScope.draw() {
        drawContent()
        val picture = old ?: return
        val far = hypot(maxOf(from.x, size.width - from.x), maxOf(from.y, size.height - from.y))
        clipPath(Path().apply { addOval(Rect(from, far * grow.value)) }, ClipOp.Difference) { drawImage(picture) }
    }
}

val LocalReveal = compositionLocalOf { Reveal(null) }

fun Modifier.reveal(reveal: Reveal) = drawWithContent { reveal.run { draw() } }

/** What rows you tap do in a look of its own: they light up, softly or ([snap]) at once. */
internal data class Flash(val color: Color, val snap: Boolean) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode = Node(interactionSource, color, snap)

    private class Node(private val source: InteractionSource, private val color: Color, private val snap: Boolean) : Modifier.Node(), DrawModifierNode {
        private val shine = Animatable(0f)

        override fun onAttach() {
            coroutineScope.launch {
                source.interactions.collect {
                    when (it) {
                        is PressInteraction.Press -> launch { if (snap) shine.snapTo(1f) else shine.animateTo(1f, tween(60)) }
                        is PressInteraction.Release, is PressInteraction.Cancel -> launch { shine.animateTo(0f, tween(if (snap) 90 else 260)) }
                    }
                }
            }
        }

        override fun ContentDrawScope.draw() {
            drawContent()
            if (shine.value > 0f) drawRect(color.copy(alpha = 0.13f * shine.value))
        }
    }
}
