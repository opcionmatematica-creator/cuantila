package app.cuantila.math

import app.cuantila.i18n.Settings
import app.cuantila.i18n.tr

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToLong

object Fmt {
    /** Número con [d] decimales fijos; notación científica si es muy pequeño o muy grande. */
    fun num(x: Double, d: Int = Settings.decimals): String {
        if (x.isNaN()) return tr("no existe", "does not exist")
        if (x == Double.POSITIVE_INFINITY) return "∞"
        if (x == Double.NEGATIVE_INFINITY) return "−∞"
        if (x == 0.0) return "0"
        val ax = abs(x)
        if (ax < 10.0.pow(-d + 1) || ax >= 1e9) return sci(x, d)
        return fixed(x, d)
    }

    fun fixed(x: Double, d: Int): String {
        val scale = 10.0.pow(d)
        val n = (abs(x) * scale).roundToLong()
        val ip = n / scale.toLong()
        val fp = (n % scale.toLong()).toString().padStart(d, '0')
        val sign = if (x < 0 && n != 0L) "-" else ""
        return if (d == 0) "$sign$ip" else "$sign$ip.$fp"
    }

    fun sci(x: Double, d: Int): String {
        var e = floor(log10(abs(x))).toInt()
        var m = x / 10.0.pow(e)
        if (abs(m) >= 9.9999999995) { m /= 10; e += 1 }
        return fixed(m, d - 1) + "e" + e
    }

    /** Valor de eje: sin ceros sobrantes. */
    fun axis(x: Double): String {
        if (x == 0.0) return "0"
        val ax = abs(x)
        if (ax >= 1e5 || ax < 1e-3) return sci(x, 2).replace(Regex("\\.?0+e"), "e")
        val s = fixed(x, 4)
        return if (s.contains('.')) s.trimEnd('0').trimEnd('.') else s
    }

    fun parse(s: String): Double? {
        val t = s.trim().replace(',', '.').replace('−', '-')
        if (t.isEmpty() || t == "-" || t == ".") return null
        return t.toDoubleOrNull()
    }
}
