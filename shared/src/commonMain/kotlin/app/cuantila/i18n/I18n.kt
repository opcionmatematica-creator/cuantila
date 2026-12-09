package app.cuantila.i18n

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

enum class Lang(val code: String, val label: String) { ES("es", "Español"), EN("en", "English") }

/** Text in both languages. */
class L(val es: String, val en: String) {
    override fun toString() = if (Settings.lang == Lang.EN) en else es
}

/** Same text in both languages (pure formulas). */
fun same(s: String) = L(s, s)

fun tr(es: String, en: String) = if (Settings.lang == Lang.EN) en else es

/** Simple per-platform storage (SharedPreferences / NSUserDefaults). */
expect object Store {
    fun get(key: String): String?
    fun put(key: String, value: String)
}

object Settings {
    var lang by mutableStateOf(Lang.EN)
    var decimals by mutableIntStateOf(5)

    fun load() {
        // English by default; Spanish only when chosen in the menu
        lang = if (Store.get("lang") == "es") Lang.ES else Lang.EN
        decimals = Store.get("decimals")?.toIntOrNull()?.coerceIn(2, 10) ?: 5
    }

    fun chooseLanguage(l: Lang) { lang = l; Store.put("lang", l.code) }
    fun chooseDecimals(d: Int) { decimals = d; Store.put("decimals", d.toString()) }
}
