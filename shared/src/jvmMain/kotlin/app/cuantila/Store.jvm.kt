package app.cuantila.i18n

actual object Store {
    private val map = mutableMapOf<String, String>()
    actual fun get(key: String): String? = map[key]
    actual fun put(key: String, value: String) { map[key] = value }
}

actual fun systemLanguage(): String = java.util.Locale.getDefault().language
