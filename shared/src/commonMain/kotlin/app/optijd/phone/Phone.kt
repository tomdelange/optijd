package app.optijd.phone

import androidx.compose.runtime.staticCompositionLocalOf
import app.optijd.data.Tone
import app.optijd.engine.Appointment
import app.optijd.lang.Language
import app.optijd.model.Spot
import app.optijd.time.nowMillis

/** What optijd asks you before it uses it. [ALARM] = what it takes to wake you; on Android those are the notifications. */
enum class Permit { ALARM, NOTIFY, LOCATION, AGENDA }

/** Where the phone was [at] (ms), right to [accuracy] metres. */
class Fix(val lat: Double, val lon: Double, val accuracy: Float, private val at: Long) {
    val ageMinutes get() = (nowMillis() - at) / 60_000
}

/** What makes a sound: the alarm, or the reminder of a step. Each with its own list of sounds that come with the phone. */
enum class Sounding { ALARM, REMINDER }

/** Lets you hear a sound once while you choose; null = the standard one. */
interface Listen {
    fun play(tone: Tone?)
    fun stop()
}

/** Why an alarm that is on may not ring right, and what you can do about it (null = you have to do that yourself). */
class Trouble(val text: String, val fix: (() -> Unit)?)

/** What the app asks of the phone it runs on; Android and iPhone each do it their own way. */
interface Phone {
    /** Null on Android. On an iPhone optijd tells you what it takes to set alarms by itself. */
    val iphone: IPhone? get() = null

    /** Can optijd set alarms at all? If not (an iPhone before iOS 26, or one where you refused it) you see the times to set yourself. */
    val alarms: Boolean get() = true

    /** What a reminder can do here. On an iPhone a notification can sound, and the phone decides the rest. */
    val reminds: Reminds

    fun may(what: Permit): Boolean

    /** The phone's own screen for [what]: once refused, only you can allow it there. */
    fun openSettings(what: Permit)

    /** After an alarm was switched on: is there something that keeps it from ringing right? */
    fun trouble(): Trouble?

    /** Where the phone is now. Null without permission, with location off, or when nothing comes. */
    suspend fun here(): Fix?

    /** Your first appointments of the coming week: with a time, not cancelled or declined. Only read, never sent anywhere. */
    suspend fun appointments(): List<Appointment>

    /** The way there by car or by [bike] in Google Maps, filled in and ready. False when that does not open. */
    fun openMaps(from: Spot, to: Spot, bike: Boolean): Boolean

    /** The sounds of the phone, by name; empty when an app can't choose from them. */
    suspend fun tones(what: Sounding): List<Tone>

    /** Keeps [tone] for later; null = the standard sound. */
    fun keep(what: Sounding, tone: Tone?)
    fun listen(what: Sounding): Listen

    /** A reminder to try it, 5 seconds from now with [wait]. */
    fun remind(step: String, about: String, wait: Boolean)

    /** Has the phone a voice in the language of the app? */
    suspend fun hasVoice(): Boolean
    fun installVoice()

    /** The language you chose; null = follow the phone. */
    var language: Language?
}

/** Which of these a reminder can do on this phone. */
class Reminds(val shake: Boolean, val light: Boolean, val voice: Boolean)

/**
 * What makes the difference on an iPhone. [system]: "26.2". [recent]: iOS 26 or newer, from then on an app can set alarms.
 * [store]: "SideStore" or "AltStore", which installed optijd and can renew it every week; null = neither, then it stops opening.
 */
class IPhone(val system: String, val recent: Boolean, val store: String?)

val LocalPhone = staticCompositionLocalOf<Phone> { error("no phone") }

/** Makes the whole screen again, in another language. */
val LocalRestart = staticCompositionLocalOf<() -> Unit> { {} }

/** The way there in Google Maps (the app, or the browser without it): one tap on Start and you go. */
fun mapsUrl(from: Spot, to: Spot, bike: Boolean): String {
    fun point(s: Spot) = "${app.optijd.data.fixed(s.lat, 6)}%2C${app.optijd.data.fixed(s.lon, 6)}"
    return "https://www.google.com/maps/dir/?api=1&origin=${point(from)}&destination=${point(to)}&travelmode=${if (bike) "bicycling" else "driving"}"
}
