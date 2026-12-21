package app.optijd.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

// Fallback for Android < 12 (no Material You); same blue as the launcher icon.
private val Light = lightColorScheme(primary = Color(0xFF1F4FD1), secondary = Color(0xFF575E71))
private val Dark = darkColorScheme(primary = Color(0xFFB4C5FF), secondary = Color(0xFFBFC6DC))

/** Material You colours from the wallpaper; dark/light follows the system setting. */
@Composable
fun OptijdTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val colors = when {
        Build.VERSION.SDK_INT >= 31 -> LocalContext.current.let {
            if (dark) dynamicDarkColorScheme(it) else dynamicLightColorScheme(it)
        }
        dark -> Dark
        else -> Light
    }
    MaterialTheme(colorScheme = colors, content = content)
}
