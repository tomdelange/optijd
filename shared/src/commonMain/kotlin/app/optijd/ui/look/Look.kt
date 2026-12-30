package app.optijd.ui.look

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.optijd.data.Files
import app.optijd.data.IOException
import app.optijd.data.readText
import app.optijd.data.write
import app.optijd.lang.tr
import app.optijd.time.nowMillis
import kotlin.random.Random

/** The looks of the app, under Instellingen → Uiterlijk. Standaard is Material You; the others are a [Style]. */
enum class Look(val code: String) {
    STANDARD("standaard"), MODERN("modern"), MINIMAL("minimaal"), RETRO("retro"), CYBER("cyber"), NATURE("natuur"), GALAXY("galaxy"), CUSTOM("custom");

    val label get() = when (this) {
        STANDARD -> tr.lookStandard
        MODERN -> tr.lookModern
        MINIMAL -> tr.lookMinimal
        RETRO -> tr.lookRetro
        CYBER -> tr.lookCyber
        NATURE -> tr.lookNature
        GALAXY -> tr.lookGalaxy
        CUSTOM -> tr.lookCustom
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

/** The two backgrounds of [Look.GALAXY]: a photo, or one that moves. */
enum class Sky(val code: String) {
    PHOTO("foto"), LIVE("live");

    val label get() = if (this == PHOTO) tr.skyPhoto else tr.skyLive
}

/** What is behind [Look.CUSTOM]: the background of your phone (Android), or a photo of your own. */
enum class Behind(val code: String) {
    PHONE("telefoon"), PHOTO("eigenfoto");

    val label get() = if (this == PHONE) tr.ofPhone else tr.ownPhoto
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
 * (0) to white (100), null = light or dark like the phone; [photo] = when you made your own photo the background, null = not yet.
 */
data class LookChoice(
    val look: Look = Look.STANDARD, val biome: Biome = Biome.FOREST, val shuffle: Boolean = false, val blend: Blend = Blend.AURORA, val shade: Int? = null,
    val sky: Sky = Sky.PHOTO, val behind: Behind = Behind.PHONE, val photo: Long? = null,
) {
    fun encode() = listOfNotNull(
        look.code, biome.code, "wissel".takeIf { shuffle }, blend.code.takeIf { blend != Blend.AURORA }, shade?.let { "$TINT$it" }, sky.code.takeIf { sky != Sky.PHOTO },
        behind.code.takeIf { behind != Behind.PHONE }, photo?.let { "$MADE$it" },
    ).joinToString(" ")

    /** For the next time you open the app: with [shuffle] never twice the same place in a row. */
    fun next(random: Random = Random) = if (look == Look.NATURE && shuffle) copy(biome = (Biome.entries - biome).random(random)) else this

    companion object {
        private const val TINT = "tint"
        private const val MADE = "gemaakt"

        /** Anything it does not know (an older or newer version wrote it) falls back to the standard. */
        fun decode(text: String): LookChoice {
            val words = text.trim().split(' ')
            val base = LookChoice()
            return LookChoice(
                Look.entries.find { it.code == words[0] } ?: base.look,
                Biome.entries.find { it.code == words.getOrNull(1) } ?: base.biome,
                "wissel" in words,
                Blend.entries.find { it.code in words } ?: base.blend,
                number(words, TINT)?.toInt()?.takeIf { it in 0..100 },
                Sky.entries.find { it.code in words } ?: base.sky,
                Behind.entries.find { it.code in words } ?: base.behind,
                number(words, MADE),
            )
        }
    }
}

/** The number of the word that starts with [name]: "tint40". */
private fun number(words: List<String>, name: String) = words.firstNotNullOfOrNull { w -> w.takeIf { it.startsWith(name) }?.removePrefix(name)?.toLongOrNull() }

/** Keeps your choice, in the storage that is open before you unlock the phone: the alarm screen has the same look. */
object Looks {
    private const val AWAY = 30 * 60_000L // longer away than this = a new session

    var now by mutableStateOf(LookChoice())
        private set

    /** How see-through the blocks are in every look, 0 … 100; null = as each look has it by itself. Read it while drawing: it changes along with your finger. */
    var clear: Int? by mutableStateOf(null)
        private set
    private var loaded = false
    private var left = 0L

    private var file = ""

    /** Before the first screen is made; [folder] = where the choice is kept. */
    fun load(folder: String) {
        if (loaded) return
        loaded = true
        file = "$folder/uiterlijk"
        Own.folder = folder
        val text = try {
            if (Files.exists(file)) Files.readText(file) else ""
        } catch (_: IOException) {
            ""
        }
        now = LookChoice.decode(text)
        clear = clear(text)
        Glyphs.load()
    }

    /** Shows [choice] while your finger is still on the slider; [choose] keeps it. */
    fun show(choice: LookChoice) {
        now = choice
    }

    fun choose(choice: LookChoice) {
        now = choice
        keep()
    }

    /** All blocks this see-through, while your finger is still on the slider; [keep] keeps it. */
    fun see(clear: Int?) {
        this.clear = clear
    }

    fun keep() {
        try {
            Files.write(file, encode(now, clear))
        } catch (_: IOException) { // disk full: then only for now
        }
    }

    private const val GLASS = "glas"
    internal fun encode(choice: LookChoice, clear: Int?) = choice.encode() + (clear?.let { " $GLASS$it" } ?: "")
    internal fun clear(text: String) = number(text.split(' '), GLASS)?.toInt()?.takeIf { it in 0..100 }

    /** The app opens: with "Afwisselen" on you wake up somewhere else. */
    fun opened() {
        val next = now.next()
        if (next != now) choose(next)
    }

    fun left() {
        left = nowMillis()
    }

    fun back() {
        if (left != 0L && nowMillis() - left > AWAY) opened()
        left = 0L
    }
}
