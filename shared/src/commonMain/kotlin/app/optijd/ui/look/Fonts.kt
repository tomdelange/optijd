package app.optijd.ui.look

import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight

/** The letters of the looks (all with the Open Font License), cut down to the characters of the six languages. */
internal object Fonts {
    /** One file that has every weight from [weights]. */
    private fun flexible(file: String, vararg weights: Int) = FontFamily(weights.map { letter(file, FontWeight(it), flexible = true) })
    private fun fixed(file: String, weight: FontWeight = FontWeight.Normal) = letter(file, weight, flexible = false)

    val inter = flexible("inter", 400, 500, 600, 700)
    val jost = flexible("jost", 300, 400, 500, 600)
    val nunito = flexible("nunito", 400, 500, 600, 700, 800)
    val fraunces = flexible("fraunces", 400, 500, 600, 700)
    val grotesk = flexible("space_grotesk", 400, 500, 600, 700)
    val jersey = FontFamily(fixed("jersey"))
    val arcade = FontFamily(fixed("press_start"))
    val rajdhani = FontFamily(
        fixed("rajdhani_medium", FontWeight.Normal), fixed("rajdhani_medium", FontWeight.Medium), fixed("rajdhani_semibold", FontWeight.SemiBold), fixed("rajdhani_bold", FontWeight.Bold),
    )
}
