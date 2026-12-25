package app.optijd.ui.look

import android.content.Context
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.optijd.lang.tr
import java.io.File
import java.io.IOException
import kotlin.random.Random

/** The looks of the app, under Instellingen → Uiterlijk. Standaard is Material You; the others are a [Style]. */
enum class Look(val code: String) {
    STANDARD("standaard"), MODERN("modern"), MINIMAL("minimaal"), RETRO("retro"), CYBER("cyber"), NATURE("natuur");

    val label get() = when (this) {
        STANDARD -> tr.lookStandard
        MODERN -> tr.lookModern
        MINIMAL -> tr.lookMinimal
        RETRO -> tr.lookRetro
        CYBER -> tr.lookCyber
        NATURE -> tr.lookNature
    }
}

/** The five places of [Look.NATURE]. */
enum class Biome(val code: String) {
    JUNGLE("oerwoud"), POLAR("pool"), FOREST("bos"), OCEAN("oceaan"), DESERT("woestijn");

    val label get() = when (this) {
        JUNGLE -> tr.jungle
        POLAR -> tr.polar
        FOREST -> tr.forest
        OCEAN -> tr.ocean
        DESERT -> tr.desert
    }
}

/** The colour combinations of [Look.MODERN]. */
enum class Blend(val code: String) {
    AURORA("aurora"), SUNSET("avondrood"), LAGOON("lagune"), BLOSSOM("bloesem"), CITRUS("citrus"), GRAPHITE("grafiet");

    val label get() = when (this) {
        AURORA -> tr.aurora
        SUNSET -> tr.sunset
        LAGOON -> tr.lagoon
        BLOSSOM -> tr.blossom
        CITRUS -> tr.citrus
        GRAPHITE -> tr.graphite
    }
}

/**
 * What you chose. [shuffle] = another [biome] each time you open the app; [shade] = the background of Minimalistisch from black
 * (0) to white (100), null = light or dark like the phone.
 */
data class LookChoice(
    val look: Look = Look.STANDARD, val biome: Biome = Biome.FOREST, val shuffle: Boolean = false, val blend: Blend = Blend.AURORA, val shade: Int? = null,
) {
    fun encode() = listOfNotNull(look.code, biome.code, "wissel".takeIf { shuffle }, blend.code.takeIf { blend != Blend.AURORA }, shade?.let { "$TINT$it" }).joinToString(" ")

    /** For the next time you open the app: with [shuffle] never twice the same place in a row. */
    fun next(random: Random = Random) = if (look == Look.NATURE && shuffle) copy(biome = (Biome.entries - biome).random(random)) else this

    companion object {
        private const val TINT = "tint"

        /** Anything it does not know (an older or newer version wrote it) falls back to the standard. */
        fun decode(text: String): LookChoice {
            val words = text.trim().split(' ')
            val base = LookChoice()
            return LookChoice(
                Look.entries.find { it.code == words[0] } ?: base.look,
                Biome.entries.find { it.code == words.getOrNull(1) } ?: base.biome,
                "wissel" in words,
                Blend.entries.find { it.code in words } ?: base.blend,
                words.firstNotNullOfOrNull { w -> w.takeIf { it.startsWith(TINT) }?.removePrefix(TINT)?.toIntOrNull()?.takeIf { it in 0..100 } },
            )
        }
    }
}

/** Keeps your choice, in the storage that is open before you unlock the phone: the alarm screen has the same look. */
object Looks {
    private const val AWAY = 30 * 60_000L // longer away than this = a new session

    var now by mutableStateOf(LookChoice())
        private set
    private var loaded = false
    private var left = 0L

    private fun file(context: Context) = File(context.createDeviceProtectedStorageContext().filesDir, "uiterlijk")

    /** Before the first screen is made. */
    fun load(context: Context) {
        if (loaded) return
        loaded = true
        now = try {
            file(context).takeIf { it.exists() }?.readText()?.let(LookChoice::decode) ?: LookChoice()
        } catch (_: IOException) {
            LookChoice()
        }
        Glyphs.load(context)
    }

    /** Shows [choice] while your finger is still on the slider; [choose] keeps it. */
    fun show(choice: LookChoice) {
        now = choice
    }

    fun choose(context: Context, choice: LookChoice) {
        now = choice
        try {
            file(context).writeText(choice.encode())
        } catch (_: IOException) { // disk full: then only for now
        }
    }

    /** The app opens: with "Afwisselen" on you wake up somewhere else. */
    fun opened(context: Context) {
        val next = now.next()
        if (next != now) choose(context, next)
    }

    fun left() {
        left = SystemClock.elapsedRealtime()
    }

    fun back(context: Context) {
        if (left != 0L && SystemClock.elapsedRealtime() - left > AWAY) opened(context)
        left = 0L
    }
}
