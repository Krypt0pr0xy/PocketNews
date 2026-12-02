package app.pocketnews

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.Locale

/**
 * UI translations. Keys are the German texts (as in the code); `{0}`, `{1}` are placeholders.
 * English, French and Italian live in [I18nTexts]; a missing key falls back to German (I18nTest forbids that).
 */
object I18n {
    /** Current UI language; a Compose state, so changing it redraws the app. */
    var lang by mutableStateOf("de")

    val locale: Locale get() = when (lang) { "en" -> Locale.UK; "fr" -> Locale.FRENCH; "it" -> Locale.ITALIAN; else -> Locale.GERMAN }

    fun tr(key: String, vararg args: Any): String {
        var s = if (lang == "de") key else I18nTexts.all[lang]?.get(key) ?: key
        for ((i, a) in args.withIndex()) s = s.replace("{$i}", a.toString())
        return s
    }
}

/** Short form used everywhere in the UI. */
fun tr(key: String, vararg args: Any): String = I18n.tr(key, *args)
