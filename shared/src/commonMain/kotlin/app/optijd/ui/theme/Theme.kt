package app.optijd.ui.theme

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import app.optijd.ui.Ic
import app.optijd.ui.framing
import app.optijd.ui.look.Flash
import app.optijd.ui.look.LocalReveal
import app.optijd.ui.look.LocalStage
import app.optijd.ui.look.LocalStyle
import app.optijd.ui.look.Looks
import app.optijd.ui.look.Reveal
import app.optijd.ui.look.Style
import app.optijd.ui.look.rememberCamera
import app.optijd.ui.look.rememberStage
import app.optijd.ui.look.rememberStyle
import app.optijd.ui.look.reveal

// For a phone without Material You (Android before 12, and iPhone); same blue as the icon of the app.
internal val Light = lightColorScheme(primary = Color(0xFF1F4FD1), secondary = Color(0xFF575E71))
internal val Dark = darkColorScheme(primary = Color(0xFFB4C5FF), secondary = Color(0xFFBFC6DC))

/** Yellow for "krap" (Material 3 has none): bright on dark, deep amber on light so it stays readable. A look has its own. */
val ColorScheme.warning: Color
    @Composable @ReadOnlyComposable
    get() = LocalStyle.current?.warning ?: if (surface.luminance() < 0.5f) Color(0xFFFFD54F) else Color(0xFF9A6700)

/** Material You colours from the wallpaper; dark/light follows the system setting. */
@Composable
internal expect fun phoneColors(dark: Boolean): ColorScheme

/**
 * The clock and the battery on top stay readable ([light] = white letters), and no flash of white in a look with a dark [back]. With
 * [clear] the window is see-through: behind it is the background of the phone.
 */
@Composable
internal expect fun Bars(light: Boolean, back: Color, clear: Boolean)

/** The whole screen in the look you chose in Instellingen, with what is behind and in front of it. */
@Composable
fun OptijdTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val style = rememberStyle(Looks.now, dark)
    if (style == null) SideEffect { Ic.set = null } else SideEffect { Ic.set = style.icons }
    val stage = rememberStage(style)
    val scope = rememberCoroutineScope()
    val camera = rememberCamera()
    val reveal = remember { Reveal(scope, camera) }
    val phone = style?.onWallpaper == true
    SideEffect { reveal.clear = phone }
    StyleTheme(style) {
        Bars(framing != null || style?.lightBars ?: dark, MaterialTheme.colorScheme.background, phone || reveal.closing)
        CompositionLocalProvider(LocalStage provides stage, LocalReveal provides reveal) {
            // Android does not wipe the last picture of a window that was not see-through when it opened
            val wipe = if (phone || reveal.closing) Modifier.drawBehind { drawRect(Color.Transparent, blendMode = BlendMode.Clear) } else Modifier
            Box(Modifier.fillMaxSize().then(wipe).reveal(reveal)) {
                style?.Backdrop(stage)
                content()
                style?.Front(stage)
            }
        }
    }
}

/**
 * Colours, letters and shapes of [style]; null = Standaard. One path for both: with an if around [content] everything in it
 * would start again when you choose another look, and you would be back on the first page.
 */
@Composable
internal fun StyleTheme(style: Style?, content: @Composable () -> Unit) {
    MaterialTheme(style?.colors ?: phoneColors(isSystemInDarkTheme()), shapes = style?.shapes ?: Shapes(), typography = style?.type ?: Typography()) {
        val touch = LocalIndication.current // the ripple of Material
        CompositionLocalProvider(LocalStyle provides style, LocalIndication provides remember(style) { style?.let { Flash(it.colors.primary, it.snap) } ?: touch }, content = content)
    }
}
