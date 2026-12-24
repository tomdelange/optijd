@file:OptIn(ExperimentalTextApi::class)

package app.optijd.ui.look

import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import app.optijd.R

/** The letters of the looks (all with the Open Font License), cut down to the characters of the six languages. */
internal object Fonts {
    /** One file that has every weight from [weights]. */
    private fun flexible(file: Int, vararg weights: Int) = FontFamily(weights.map { Font(file, FontWeight(it), variationSettings = FontVariation.Settings(FontVariation.weight(it))) })

    val inter = flexible(R.font.inter, 400, 500, 600, 700)
    val jost = flexible(R.font.jost, 300, 400, 500, 600)
    val nunito = flexible(R.font.nunito, 400, 500, 600, 700, 800)
    val fraunces = flexible(R.font.fraunces, 400, 500, 600, 700)
    val jersey = FontFamily(Font(R.font.jersey))
    val arcade = FontFamily(Font(R.font.press_start))
    val rajdhani = FontFamily(
        Font(R.font.rajdhani_medium, FontWeight.Normal), Font(R.font.rajdhani_medium, FontWeight.Medium), Font(R.font.rajdhani_semibold, FontWeight.SemiBold), Font(R.font.rajdhani_bold, FontWeight.Bold),
    )
}
