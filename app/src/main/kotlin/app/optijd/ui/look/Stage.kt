package app.optijd.ui.look

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalContext
import kotlin.math.abs
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * What happens on the screen, for everything that moves along with it: a slow clock, whether optijd is searching, and
 * the arrival of a new list. All of it is only read while drawing. Nothing in the app ever waits for this.
 */
class Stage(begin: Float = 0f) {
    /** Seconds since you opened the screen. */
    var t by mutableFloatStateOf(begin)
        private set

    /** Like [t], but runs faster while optijd searches. */
    var way by mutableFloatStateOf(begin)
        private set

    /** From 0 (quiet) to 1 (searching), with a soft change in between. */
    var energy by mutableFloatStateOf(0f)
        private set

    /** Pixels the page is scrolled, a little behind your finger. */
    var depth by mutableFloatStateOf(0f)
        private set

    var busy by mutableStateOf(false)

    /** Nothing flies past in front of the text: on the alarm screen [busy] does not end by itself. */
    var clear = false

    /** Where the background is on the screen. */
    var ground by mutableStateOf(Rect.Zero)
    var scroll: ScrollState? = null

    /** Counts the lists that came in. */
    var arrivals by mutableIntStateOf(0)
        private set
    private var since by mutableFloatStateOf(END)

    /** No battery to waste, or no animations wanted. */
    var calm by mutableStateOf(false)

    fun arrive() {
        if (calm) return
        since = 0f
        arrivals++
    }

    /** Milliseconds since the last list came in, up to [END]. */
    val arrived get() = since

    /** How far row [i] of the new list is in coming in: 0 … 1. */
    fun row(i: Int, wait: Float = 120f, each: Float = 70f, take: Float = 420f): Float =
        if (since >= END) 1f else ((since - wait - i * each) / take).coerceIn(0f, 1f)

    /** Of something that comes and goes with the arrival: 0 → 1 → 0 within [take] ms. */
    fun flash(take: Float): Float = if (since >= take) 0f else (1f - abs(2 * since / take - 1f)).coerceIn(0f, 1f)

    suspend fun run(fps: Int, rush: Float) = coroutineScope {
        launch {
            var last = 0L
            while (true) {
                val to = scroll?.value?.toFloat() ?: 0f
                val quiet = energy == 0f && !busy && since >= END && abs(to - depth) < 1f
                if (quiet) delay(1000L / fps - 6) else if (clear) delay(1000L / 30 - 6) // an alarm can ring for minutes
                withFrameNanos { now ->
                    val dt = if (last == 0L) 0f else ((now - last) / 1e9f).coerceIn(0f, 0.1f)
                    last = now
                    t += dt
                    energy = if (busy) (energy + dt * 2.5f).coerceAtMost(1f) else (energy - dt * 1.6f).coerceAtLeast(0f)
                    way += dt * (1 + energy * rush)
                    depth += (to - depth) * (dt * 10).coerceAtMost(1f)
                }
            }
        }
    }

    suspend fun play() {
        if (arrivals > 0 && since < END) animate(0f, END, animationSpec = tween(END.toInt(), easing = LinearEasing)) { v, _ -> since = v }
    }

    companion object {
        const val END = 2600f
    }
}

val LocalStage = compositionLocalOf { Stage() }

/** The stage for a screen in [style]; without a style, on battery saver or with animations off nothing runs. */
@Composable
internal fun rememberStage(style: Style?): Stage {
    val stage = remember { Stage() }
    val calm = rememberCalm()
    stage.calm = calm || style == null
    LaunchedEffect(style?.let { it::class }, calm) { if (style != null && !calm) stage.run(style.fps, style.rush) }
    LaunchedEffect(stage.arrivals) { stage.play() }
    return stage
}

/** Battery saver is on, or animations are off in Android. */
@Composable
private fun rememberCalm(): Boolean {
    val context = LocalContext.current
    fun look() = context.getSystemService(PowerManager::class.java).isPowerSaveMode ||
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    var calm by remember { mutableStateOf(look()) }
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) {
                calm = look()
            }
        }
        context.registerReceiver(receiver, IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED))
        onDispose { context.unregisterReceiver(receiver) }
    }
    return calm
}
