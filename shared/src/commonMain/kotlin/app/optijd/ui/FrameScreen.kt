package app.optijd.ui

import androidx.compose.animation.core.animate
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import app.optijd.data.IOException
import app.optijd.data.slow
import app.optijd.lang.tr
import app.optijd.ui.look.Behind
import app.optijd.ui.look.LocalReveal
import app.optijd.ui.look.Look
import app.optijd.ui.look.Looks
import app.optijd.ui.look.Own
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The photo you chose, while you give it its place; null = no photo. Over the whole app, so it stays when the screen is made again. */
internal var framing by mutableStateOf<ImageBitmap?>(null)

/**
 * Where a photo of [photo] dots is on a screen of [screen]: [zoom] times as large as it takes to fill it, moved by [shift] from the middle.
 * It always covers the whole screen.
 */
internal data class Framed(val photo: Size, val screen: Size, val zoom: Float = 1f, val shift: Offset = Offset.Zero) {
    private val scale get() = maxOf(screen.width / photo.width, screen.height / photo.height) * zoom
    private val size get() = photo * scale
    val place get() = Rect(screen.center + shift - size.center, size)

    /** The part of the photo that is on the screen, in its own dots. */
    val part get() = Rect(-place.topLeft / scale, screen / scale)

    private fun fit(): Framed {
        val room = (size - screen).run { Offset(maxOf(x, 0f), maxOf(y, 0f)) } / 2f
        return copy(shift = Offset(shift.x.coerceIn(-room.x, room.x), shift.y.coerceIn(-room.y, room.y)))
    }

    /** Your fingers move by [pan] and spread by [times]; what is under their middle [at] stays there. */
    fun move(at: Offset, pan: Offset, times: Float): Framed {
        val next = (zoom * times).coerceIn(1f, MOST)
        val from = at - screen.center
        return copy(zoom = next, shift = from + pan - (from - shift) * (next / zoom)).fit()
    }

    fun on(screen: Size) = if (screen == this.screen) this else Framed(photo, screen)

    companion object {
        const val MOST = 5f
    }
}

private operator fun Size.minus(other: Size) = Offset(width - other.width, height - other.height)

/** Your own photo over the whole screen: drag it and zoom until it is as you want it behind the app. */
@Composable
internal fun FrameScreen(photo: ImageBitmap) {
    val scope = rememberCoroutineScope()
    val reveal = LocalReveal.current
    var framed by remember(photo) { mutableStateOf<Framed?>(null) }
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val shadow = Shadow(Color.Black.copy(alpha = 0.6f), blurRadius = 16f)
    Back { if (!busy) framing = null }

    fun keep() {
        val f = framed ?: return
        busy = true
        failed = false
        scope.launch {
            val size = f.screen.run { this * minOf(1f, WIDEST / minOf(width, height)) }.run { IntSize(width.roundToInt(), height.roundToInt()) }
            val made = try {
                withContext(slow) { Own.keep(photo, f.part, size) }
            } catch (_: IOException) { // disk full
                failed = true
                busy = false
                return@launch
            }
            val before = Looks.now.photo
            reveal.switch(f.screen.center) {
                Looks.choose(Looks.now.copy(look = Look.CUSTOM, behind = Behind.PHOTO, photo = made))
                framing = null
                if (before != null) Own.delete(before)
            }
        }
    }

    Box(
        Modifier.fillMaxSize().background(Color.Black).semantics { contentDescription = tr.framePhoto }
            .onSizeChanged { framed = (framed ?: Framed(Size(photo.width.toFloat(), photo.height.toFloat()), it.toSize())).on(it.toSize()) }
            .pointerInput(photo) { detectTransformGestures { at, pan, times, _ -> if (!busy) framed = framed?.move(at, pan, times) } }
            .pointerInput(photo) {
                detectTapGestures(onDoubleTap = { at -> // closer, or back to the whole photo
                    val begin = framed
                    if (begin != null && !busy) scope.launch {
                        val to = if (begin.zoom > 1.05f) 1f else 2f
                        animate(begin.zoom, to) { zoom, _ -> framed = framed?.run { move(at, Offset.Zero, zoom / this.zoom) } }
                    }
                })
            },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val at = framed?.on(size)?.place ?: return@Canvas
            drawImage(photo, dstOffset = IntOffset(at.left.roundToInt(), at.top.roundToInt()), dstSize = IntSize(at.width.roundToInt(), at.height.roundToInt()), filterQuality = FilterQuality.Medium)
            // darker behind the status bar and the buttons, equally tall however you hold your phone
            drawRect(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.35f), Color.Transparent), 0f, 100.dp.toPx()))
            drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.75f)), size.height - 240.dp.toPx(), size.height))
        }
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp)) {
            // vaguely where the app comes: the name and the blocks
            Text("optijd", Modifier.padding(start = 2.dp, top = 12.dp), Color.White, style = MaterialTheme.typography.headlineMedium.copy(shadow = shadow))
            Canvas(Modifier.padding(top = 16.dp).fillMaxWidth().weight(1f)) {
                drawRoundRect(Color.White.copy(alpha = 0.10f), cornerRadius = CornerRadius(26.dp.toPx()))
                drawRoundRect(Color.Black.copy(alpha = 0.18f), cornerRadius = CornerRadius(26.dp.toPx()), style = Stroke(4.dp.toPx())) // for a bright photo
                drawRoundRect(Color.White.copy(alpha = 0.8f), cornerRadius = CornerRadius(26.dp.toPx()), style = Stroke(1.5.dp.toPx()))
            }
            Text(if (failed) tr.photoFailed else tr.framePhoto, Modifier.fillMaxWidth().padding(vertical = 16.dp), Color.White, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium.copy(shadow = shadow))
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                val tall = Modifier.weight(1f).height(52.dp)
                Button({ framing = null }, tall, !busy, colors = ButtonDefaults.buttonColors(Color.White.copy(alpha = 0.22f), Color.White, Color.White.copy(alpha = 0.12f), Color.White.copy(alpha = 0.5f))) { Text(tr.cancel) }
                Button(::keep, tall, !busy, colors = ButtonDefaults.buttonColors(Color.White, Color.Black, Color.White.copy(alpha = 0.6f), Color.Black)) {
                    if (busy) CircularProgressIndicator(Modifier.size(20.dp), Color.Black, strokeWidth = 2.dp) else Text(tr.done)
                }
            }
        }
    }
}

private const val WIDEST = 1440f // dots: more is not on any phone, and only costs memory
