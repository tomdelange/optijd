package app.optijd.ui.look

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
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import kotlin.coroutines.resume
import kotlin.math.hypot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

/** Another look opens up as a circle from the place you tapped: a picture of the old screen lies on top, with a growing hole in it. */
class Reveal internal constructor(private val scope: CoroutineScope?, internal val camera: Camera?) {
    private var old by mutableStateOf<ImageBitmap?>(null)
    private var from = Offset.Zero
    private val grow = Animatable(0f)
    private var job: Job? = null

    /** The window is see-through now: the background of the phone is not in a picture of the screen. */
    internal var clear = false

    /** The picture on top has holes in which you see the background of the phone: the window has to stay see-through until it is gone. */
    internal var closing by mutableStateOf(false)
        private set

    /** Runs in the scope of the whole screen: what you tapped may be made anew in the other look. */
    fun switch(at: Offset, change: () -> Unit) {
        job?.cancel()
        job = scope?.launch { run(at, change) }
    }

    private suspend fun run(at: Offset, change: () -> Unit) {
        val picture = withTimeoutOrNull(300) { camera?.photo() }
        from = at
        grow.snapTo(0f)
        old = picture
        closing = clear && picture != null
        change()
        try {
            grow.animateTo(1f, tween(650, 60, FastOutSlowInEasing))
        } finally {
            old = null
            closing = false
        }
    }

    internal fun ContentDrawScope.draw() {
        val picture = old ?: return drawContent()
        val far = hypot(maxOf(from.x, size.width - from.x), maxOf(from.y, size.height - from.y))
        val hole = Path().apply { addOval(Rect(from, far * grow.value)) }
        if (closing) clipPath(hole) { this@draw.drawContent() } else drawContent()
        clipPath(hole, ClipOp.Difference) { drawImage(picture) }
    }
}

val LocalReveal = compositionLocalOf { Reveal(null, null) }

fun Modifier.reveal(reveal: Reveal) = drawWithContent { reveal.run { draw() } }.then(reveal.camera?.around ?: Modifier)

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
