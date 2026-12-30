package app.loba.keyboard

import android.content.Context
import java.util.Locale

/** A language the mic key can listen in. */
data class Lang(val tag: String, val name: String, val short: String)

/** Offered in the same order as the Mac app; each named in its own language. */
val LANGS = listOf(
    Lang("en-US", "English", "EN"),
    Lang("fr-FR", "Français", "FR"),
    Lang("zh-CN", "中文", "中"),
    Lang("es-ES", "Español", "ES"),
    Lang("de-DE", "Deutsch", "DE"),
    Lang("it-IT", "Italiano", "IT"),
    Lang("pt-BR", "Português", "PT"),
    Lang("ja-JP", "日本語", "日"),
    Lang("ko-KR", "한국어", "한"),
    Lang("sw-KE", "Kiswahili", "SW"),
)

fun langOf(tag: String): Lang = LANGS.firstOrNull { it.tag == tag } ?: LANGS[0]

/** The keyboard's few settings, shared by the setup screen and the keyboard. */
class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("loba", Context.MODE_PRIVATE)

    /** The languages picked, in order. Defaults to the phone's language. */
    var languages: List<String>
        get() {
            val saved = sp.getString("languages", null)
            if (saved.isNullOrBlank()) {
                val phone = Locale.getDefault().language
                return listOf(LANGS.firstOrNull { it.tag.startsWith(phone) }?.tag ?: "en-US")
            }
            return saved.split(",").filter { tag -> LANGS.any { it.tag == tag } }
                .ifEmpty { listOf("en-US") }
        }
        set(value) {
            sp.edit().putString("languages", value.joinToString(",")).apply()
            if (current !in value) current = value.firstOrNull() ?: "en-US"
        }

    /** The language the mic key listens in right now. */
    var current: String
        get() = sp.getString("current", null)?.takeIf { it in languages } ?: languages.first()
        set(value) = sp.edit().putString("current", value).apply()

    /** Key vibration: 0 off, 1 (faint) to 5 (strong). */
    var haptics: Int
        get() = sp.getInt("haptics", 2).coerceIn(0, 5)
        set(value) = sp.edit().putInt("haptics", value.coerceIn(0, 5)).apply()

    /** The emoji bar above the keys. */
    var emojiBar: Boolean
        get() = sp.getBoolean("emoji_bar", true)
        set(value) = sp.edit().putBoolean("emoji_bar", value).apply()

    /** A row of digits above the letters. */
    var numberRow: Boolean
        get() = sp.getBoolean("number_row", false)
        set(value) = sp.edit().putBoolean("number_row", value).apply()

    /** Glass: a see-through board. Off means opaque. */
    var glass: Boolean
        get() = sp.getBoolean("glass", false)
        set(value) = sp.edit().putBoolean("glass", value).apply()

    /** The last day a sponsor was shown (YYYY-MM-DD). */
    var sponsorDay: String?
        get() = sp.getString("sponsor_day", null)
        set(value) = sp.edit().putString("sponsor_day", value).apply()

    /** Move to the next picked language; returns it. */
    fun nextLanguage(): String {
        val list = languages
        val next = list[(list.indexOf(current) + 1) % list.size]
        current = next
        return next
    }
}
