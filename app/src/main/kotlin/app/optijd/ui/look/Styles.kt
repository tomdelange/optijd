package app.optijd.ui.look

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalResources
import app.optijd.ui.theme.phoneColors

/** The style that goes with [choice]; null = Standaard. [dark] = how the phone is set; Retro and Cyberpunk are always dark. */
@Composable
internal fun rememberStyle(choice: LookChoice, dark: Boolean): Style? {
    val phone = phoneColors(dark).primary // the one colour of Minimalistisch: that of your wallpaper
    val resources = LocalResources.current
    return remember(choice.look, choice.biome.takeIf { choice.look == Look.NATURE }, dark, phone) {
        when (choice.look) {
            Look.STANDARD -> null
            Look.MODERN -> Modern(dark)
            Look.MINIMAL -> Minimal(dark, phone)
            Look.RETRO -> Retro()
            Look.CYBER -> Cyber()
            Look.NATURE -> Nature(choice.biome, dark, resources)
        }
    }
}
