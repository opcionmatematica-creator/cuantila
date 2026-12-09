package app.cuantila.i18n

import platform.Foundation.NSLocale
import platform.Foundation.NSUserDefaults
import platform.Foundation.preferredLanguages

actual object Store {
    actual fun get(key: String): String? = NSUserDefaults.standardUserDefaults.stringForKey("cuantila.$key")
    actual fun put(key: String, value: String) = NSUserDefaults.standardUserDefaults.setObject(value, "cuantila.$key")
}

actual fun systemLanguage(): String =
    (NSLocale.preferredLanguages.firstOrNull() as? String)?.substringBefore('-') ?: "en"
