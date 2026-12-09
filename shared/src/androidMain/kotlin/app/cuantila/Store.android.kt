package app.cuantila.i18n

import android.content.Context
import android.content.SharedPreferences
import java.util.Locale

actual object Store {
    private var prefs: SharedPreferences? = null
    fun init(context: Context) {
        prefs = context.getSharedPreferences("cuantila", Context.MODE_PRIVATE)
    }
    actual fun get(key: String): String? = prefs?.getString(key, null)
    actual fun put(key: String, value: String) { prefs?.edit()?.putString(key, value)?.apply() }
}

actual fun systemLanguage(): String = Locale.getDefault().language
