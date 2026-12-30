package app.optijd.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color

@Composable
internal actual fun phoneColors(dark: Boolean): ColorScheme = if (dark) Dark else Light

/** Hears whether the clock and the battery on top have to be white. */
var onBars: (light: Boolean) -> Unit = {}

@Composable
internal actual fun Bars(light: Boolean, back: Color, clear: Boolean) = SideEffect { onBars(light) }
