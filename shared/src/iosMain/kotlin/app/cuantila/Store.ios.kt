package app.cuantila.i18n

import platform.Foundation.NSUserDefaults

actual object Store {
    actual fun get(key: String): String? = NSUserDefaults.standardUserDefaults.stringForKey("cuantila.$key")
    actual fun put(key: String, value: String) = NSUserDefaults.standardUserDefaults.setObject(value, "cuantila.$key")
}
