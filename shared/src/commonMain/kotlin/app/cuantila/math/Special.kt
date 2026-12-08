package app.cuantila.math

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.sin
import kotlin.math.sqrt

/** Funciones especiales en Kotlin puro (sin dependencias de plataforma). */
object Special {
    private const val EPS = 1e-15
    private const val FPMIN = 1e-300
    private const val MAX_ITER = 10_000

    private val LANCZOS = doubleArrayOf(
        0.99999999999980993, 676.5203681218851, -1259.1392167224028,
        771.32342877765313, -176.61502916214059, 12.507343278686905,
        -0.13857109526572012, 9.9843695780195716e-6, 1.5056327351493116e-7,
    )

    /** ln Γ(x) para x > 0 (Lanczos g = 7). */
    fun lnGamma(x: Double): Double {
        if (x < 0.5) return ln(PI / abs(sin(PI * x))) - lnGamma(1.0 - x)
        val z = x - 1.0
        var a = LANCZOS[0]
        val t = z + 7.5
        for (i in 1 until 9) a += LANCZOS[i] / (z + i)
        return 0.5 * ln(2 * PI) + (z + 0.5) * ln(t) - t + ln(a)
    }

    fun gamma(x: Double): Double = exp(lnGamma(x))

    fun lnBeta(a: Double, b: Double): Double = lnGamma(a) + lnGamma(b) - lnGamma(a + b)

    /** ln C(n, k) con n y k reales (vía Γ). */
    fun lnChoose(n: Double, k: Double): Double =
        lnGamma(n + 1) - lnGamma(k + 1) - lnGamma(n - k + 1)

    /** Función gamma incompleta regularizada inferior P(a, x). */
    fun gammaP(a: Double, x: Double): Double {
        if (x <= 0) return 0.0
        if (x.isInfinite()) return 1.0
        return if (x < a + 1) gammaSeries(a, x) else 1.0 - gammaCf(a, x)
    }

    /** Función gamma incompleta regularizada superior Q(a, x) = 1 − P(a, x). */
    fun gammaQ(a: Double, x: Double): Double {
        if (x <= 0) return 1.0
        if (x.isInfinite()) return 0.0
        return if (x < a + 1) 1.0 - gammaSeries(a, x) else gammaCf(a, x)
    }

    private fun gammaSeries(a: Double, x: Double): Double {
        var ap = a
        var del = 1.0 / a
        var sum = del
        for (i in 0 until MAX_ITER) {
            ap += 1.0
            del *= x / ap
            sum += del
            if (abs(del) < abs(sum) * EPS) break
        }
        return sum * exp(-x + a * ln(x) - lnGamma(a))
    }

    private fun gammaCf(a: Double, x: Double): Double {
        var b = x + 1.0 - a
        var c = 1.0 / FPMIN
        var d = 1.0 / b
        var h = d
        for (i in 1..MAX_ITER) {
            val an = -i * (i - a)
            b += 2.0
            d = an * d + b
            if (abs(d) < FPMIN) d = FPMIN
            c = b + an / c
            if (abs(c) < FPMIN) c = FPMIN
            d = 1.0 / d
            val del = d * c
            h *= del
            if (abs(del - 1.0) < EPS) break
        }
        return exp(-x + a * ln(x) - lnGamma(a)) * h
    }

    /** Función beta incompleta regularizada I_x(a, b). */
    fun betaI(x: Double, a: Double, b: Double): Double {
        if (x <= 0) return 0.0
        if (x >= 1) return 1.0
        val bt = exp(-lnBeta(a, b) + a * ln(x) + b * ln(1.0 - x))
        return if (x < (a + 1.0) / (a + b + 2.0)) bt * betaCf(x, a, b) / a
        else 1.0 - bt * betaCf(1.0 - x, b, a) / b
    }

    private fun betaCf(x: Double, a: Double, b: Double): Double {
        val qab = a + b
        val qap = a + 1.0
        val qam = a - 1.0
        var c = 1.0
        var d = 1.0 - qab * x / qap
        if (abs(d) < FPMIN) d = FPMIN
        d = 1.0 / d
        var h = d
        for (m in 1..MAX_ITER) {
            val m2 = 2 * m
            var aa = m * (b - m) * x / ((qam + m2) * (a + m2))
            d = 1.0 + aa * d
            if (abs(d) < FPMIN) d = FPMIN
            c = 1.0 + aa / c
            if (abs(c) < FPMIN) c = FPMIN
            d = 1.0 / d
            h *= d * c
            aa = -(a + m) * (qab + m) * x / ((a + m2) * (qap + m2))
            d = 1.0 + aa * d
            if (abs(d) < FPMIN) d = FPMIN
            c = 1.0 + aa / c
            if (abs(c) < FPMIN) c = FPMIN
            d = 1.0 / d
            val del = d * c
            h *= del
            if (abs(del - 1.0) < EPS) break
        }
        return h
    }

    /** Φ(z): CDF normal estándar, precisa en ambas colas. */
    fun phi(z: Double): Double =
        if (z < 0) 0.5 * gammaQ(0.5, z * z / 2) else 1.0 - 0.5 * gammaQ(0.5, z * z / 2)

    /** 1 − Φ(z), precisa en la cola derecha. */
    fun phiC(z: Double): Double = phi(-z)

    /**
     * Raíz de una función monótona g en [lo, hi] por bisección.
     * Se asume que g(lo) y g(hi) tienen signos opuestos.
     */
    fun bisect(lo0: Double, hi0: Double, g: (Double) -> Double): Double {
        var lo = lo0
        var hi = hi0
        val glo = g(lo)
        repeat(400) {
            val mid = lo + (hi - lo) / 2
            if (mid == lo || mid == hi) return mid
            val gm = g(mid)
            if ((gm < 0) == (glo < 0)) lo = mid else hi = mid
        }
        return lo + (hi - lo) / 2
    }

    fun isInteger(x: Double): Boolean = x == floor(x) && x.isFinite()

    fun sqrtSafe(x: Double): Double = if (x <= 0) 0.0 else sqrt(x)
}
