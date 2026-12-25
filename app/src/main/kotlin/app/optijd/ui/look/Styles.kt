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
    val own = when (choice.look) { // what else there is to choose in this look
        Look.MODERN -> choice.blend
        Look.MINIMAL -> choice.shade
        Look.NATURE -> choice.biome
        else -> null
    }
    return remember(choice.look, own, dark, phone) {
        when (choice.look) {
            Look.STANDARD -> null
            Look.MODERN -> Modern(dark, choice.blend)
            Look.MINIMAL -> Minimal(dark, phone, choice.shade)
            Look.RETRO -> Retro()
            Look.CYBER -> Cyber()
            Look.NATURE -> Nature(choice.biome, dark, resources)
        }
    }
}
