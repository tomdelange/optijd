package app.optijd.system

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import app.optijd.lang.Language
import app.optijd.lang.Texts
import app.optijd.lang.tr
import java.io.File
import java.io.IOException
import java.util.Locale

val Texts.locale: Locale get() = Locale.forLanguageTag(tag)

/**
 * The language of the app: the one of the phone, or the one you chose in Instellingen. The choice is in the storage that is open
 * before you unlock the phone, for the alarm screen.
 */
object Languages {
    private fun file(context: Context) = File(context.createDeviceProtectedStorageContext().filesDir, "taal")

    /** Your choice; null = follow the phone. */
    fun chosen(context: Context): Language? = try {
        file(context).takeIf { it.exists() }?.readText()?.let(Language::of)
    } catch (_: IOException) {
        null
    }

    /** Null = follow the phone. The screen has to be made again after this. */
    fun choose(context: Context, language: Language?) {
        try {
            if (language == null) file(context).delete() else file(context).writeText(language.code)
        } catch (_: IOException) { // disk full: then only for now
        }
        use(language)
    }

    /** At the start of the app, and when the phone gets another language. */
    fun refresh(context: Context) = use(chosen(context))

    private fun use(choice: Language?) {
        val phone = Resources.getSystem().configuration.locales
        tr = Language.pick(choice?.code, List(phone.size()) { phone[it].language }).texts
    }

    /** A screen in the language of the app, also the parts Android made (choosing a date and a time). */
    fun wrap(context: Context): Context {
        refresh(context)
        val own = Configuration().apply {
            fontScale = 0f // not ours to say: keep that of the phone
            setLocale(context.resources.configuration.locales[0].takeIf { it.language == tr.locale.language } ?: tr.locale)
        }
        return context.createConfigurationContext(own)
    }
}
