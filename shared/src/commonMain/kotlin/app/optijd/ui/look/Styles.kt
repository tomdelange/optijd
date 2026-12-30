package app.optijd.ui.look

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import app.optijd.ui.theme.phoneColors

/** The style that goes with [choice]; null = Standaard. [dark] = how the phone is set; Retro, Cyberpunk and Galaxy are always dark, Custom looks at the photo. */
@Composable
internal fun rememberStyle(choice: LookChoice, dark: Boolean): Style? {
    val phone = phoneColors(dark).primary // the one colour of Minimalistisch: that of your wallpaper
    val own = when (choice.look) { // what else there is to choose in this look
        Look.MODERN -> choice.blend
        Look.MINIMAL -> choice.shade
        Look.NATURE -> choice.biome
        Look.GALAXY -> choice.sky
        Look.CUSTOM -> (if (choice.behind == Behind.PHONE) rememberWallpaper() else null) ?: choice.photo
        else -> null
    }
    return remember(choice.look, own, dark, phone) {
        when (choice.look) {
            Look.STANDARD -> null
            Look.MODERN -> Modern(dark, choice.blend)
            Look.MINIMAL -> Minimal(dark, phone, choice.shade)
            Look.RETRO -> Retro()
            Look.CYBER -> Cyber()
            Look.NATURE -> Nature(choice.biome, dark)
            Look.GALAXY -> Galaxy(choice.sky)
            Look.CUSTOM -> when (own) {
                is Wallpaper -> OverPhone(own, dark)
                is Long -> Own.dots(own)?.let { OwnPhoto(own, it, dark) }
                else -> null
            } ?: Modern(dark, Blend.GRAPHITE) // no photo yet
        }
    }
}
