package app.optijd.system

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import app.optijd.lang.tr
import java.io.File
import java.util.Locale
import java.util.MissingResourceException
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * The voice of the phone, with a voice in the language of the app that works on the phone itself. Android has online voices too, but those would
 * send the names of your steps to their maker.
 */
private suspend fun <T> withVoice(context: Context, use: suspend (TextToSpeech) -> T): T? {
    var tts: TextToSpeech? = null
    return try {
        val ready = suspendCancellableCoroutine { next ->
            tts = TextToSpeech(context.applicationContext) { if (next.isActive) next.resume(it == TextToSpeech.SUCCESS) }
        }
        val t = tts?.takeIf { ready } ?: return null
        fun Locale.both() = isoOrNull { isO3Language } to isoOrNull { isO3Country } // voices say "nl" or "nld"
        val (language, country) = (Locale.getDefault().takeIf { it.both().first == tr.locale.both().first } ?: tr.locale).both() // American English on an American phone
        val best = t.voices.orEmpty()
            .filter { it.locale.both().first == language && !it.isNetworkConnectionRequired && TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in it.features }
            .maxWithOrNull(compareBy({ it.locale.both().second == country }, Voice::getQuality)) ?: return null
        if (t.setVoice(best) == TextToSpeech.SUCCESS) use(t) else null
    } finally {
        tts?.shutdown()
    }
}

private inline fun Locale.isoOrNull(code: Locale.() -> String) = try {
    code()
} catch (_: MissingResourceException) {
    null
}

suspend fun hasVoice(context: Context) = withVoice(context) { true } == true

/** [text] as a sound file. Null when the phone has no such voice. */
suspend fun say(context: Context, text: String): File? = withVoice(context) { tts ->
    val file = File(context.cacheDir, "stem.wav")
    val done = suspendCancellableCoroutine { next ->
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) = Unit
            override fun onDone(id: String?) { if (next.isActive) next.resume(true) }
            @Deprecated("Android still asks for it") override fun onError(id: String?) { if (next.isActive) next.resume(false) }
        })
        if (tts.synthesizeToFile(text.spoken(), null, file, "stap") != TextToSpeech.SUCCESS && next.isActive) next.resume(false)
    }
    file.takeIf { done }
}

/** The screen where you download voices; when the phone hides that, the settings of the voice. */
fun installVoice(context: Context) {
    for (screen in listOf(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA, "com.android.settings.TTS_SETTINGS")) {
        try {
            return context.startActivity(Intent(screen))
        } catch (_: ActivityNotFoundException) {
        } catch (_: SecurityException) {
        }
    }
}

/** "Tanden / WC" is read as "Tanden, WC", not "Tanden slash WC". */
internal fun String.spoken() = replace(Regex("\\s*[/&+|]\\s*"), ", ")
