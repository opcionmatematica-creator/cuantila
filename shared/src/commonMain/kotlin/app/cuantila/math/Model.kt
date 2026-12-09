package app.cuantila.math

import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/** Una distribución con sus parámetros ya fijados. */
sealed class Model {
    abstract val mean: Double
    abstract val variance: Double
    /** Coeficiente de asimetría γ₁ (NaN si no existe, ∞ si es infinito). */
    open val skewness: Double = Double.NaN
    /** Curtosis en exceso γ₂ = μ₄/σ⁴ − 3. */
    open val exKurtosis: Double = Double.NaN
}

/**
 * Distribución continua. cdf(x) = P(X ≤ x), sf(x) = P(X ≥ x).
 * Las subclases sobrescriben sf cuando hay forma más precisa en la cola.
 */
abstract class Continuous : Model() {
    abstract val lo: Double
    abstract val hi: Double
    abstract fun pdf(x: Double): Double
    abstract fun cdf(x: Double): Double
    open fun sf(x: Double): Double = 1.0 - cdf(x)

    /**
     * Intervalo [a, b] que contiene la raíz: se amplía solo hasta cruzar el objetivo,
     * así las colas pesadas (Cauchy, F, Pareto) no generan intervalos enormes.
     * [below] indica si en x la función todavía está por debajo del objetivo.
     */
    private fun bracket(below: (Double) -> Boolean): Pair<Double, Double> {
        var a = if (lo.isFinite()) lo else -1.0
        var b = if (hi.isFinite()) hi else (if (lo.isFinite()) lo + 1.0 else 1.0)
        if (!lo.isFinite()) {
            var step = 1.0
            while (!below(a) && a > -1e300) { b = a; a -= step; step *= 2 }
        }
        if (!hi.isFinite()) {
            var step = max(1.0, b - a)
            while (below(b) && b < 1e300) { a = b; b += step; step *= 2 }
        }
        return a to b
    }

    /** x tal que P(X ≤ x) = p. */
    open fun quantile(p: Double): Double {
        if (p <= 0) return lo
        if (p >= 1) return hi
        val (a, b) = bracket { cdf(it) < p }
        return Special.bisect(a, b) { cdf(it) - p }
    }

    /** x tal que P(X ≥ x) = p (preciso en la cola derecha). */
    open fun upperQuantile(p: Double): Double {
        if (p >= 1) return lo
        if (p <= 0) return hi
        if (p > 0.5) return quantile(1 - p)
        val (a, b) = bracket { sf(it) > p }
        return Special.bisect(a, b) { p - sf(it) }
    }
}

/** Distribución discreta sobre los enteros. cdf(k) = P(X ≤ k), sf(k) = P(X ≥ k). */
abstract class Discrete : Model() {
    abstract val lo: Long
    /** Long.MAX_VALUE si el soporte no está acotado. */
    abstract val hi: Long
    abstract fun pmfInt(k: Long): Double
    open fun cdfInt(k: Long): Double {
        if (k < lo) return 0.0
        if (k >= hi) return 1.0
        var s = 0.0
        for (i in lo..k) s += pmfInt(i)
        return min(1.0, s)
    }
    open fun sfInt(k: Long): Double = if (k <= lo) 1.0 else 1.0 - cdfInt(k - 1)

    fun pmf(x: Double): Double = if (Special.isInteger(x)) pmfInt(x.toLong()) else 0.0
    fun cdf(x: Double): Double = cdfInt(floorL(x))
    fun sf(x: Double): Double = sfInt(ceilL(x))

    /** Menor k con P(X ≤ k) ≥ p. */
    fun quantile(p: Double): Long {
        if (p <= 0) return lo
        var a = lo
        var b = if (hi != Long.MAX_VALUE) hi else {
            var t = max(lo + 1, (mean * 2).toLong() + 1)
            while (cdfInt(t) < p - 1e-12 && t < Long.MAX_VALUE / 4) t *= 2
            t
        }
        if (cdfInt(a) >= p - 1e-12) return a
        while (b - a > 1) {
            val m = a + (b - a) / 2
            if (cdfInt(m) >= p - 1e-12) b = m else a = m
        }
        return b
    }

    /** Mayor k con P(X ≥ k) ≥ p. */
    fun upperQuantile(p: Double): Long {
        if (p <= 0) return hi
        // P(X ≥ k) ≥ p  ⇔  P(X ≤ k−1) ≤ 1 − p
        var a = lo
        if (sfInt(a + 1) < p - 1e-12) return a
        var b = if (hi != Long.MAX_VALUE) hi else {
            var t = max(lo + 1, (mean * 2).toLong() + 1)
            while (sfInt(t) >= p - 1e-12 && t < Long.MAX_VALUE / 4) t *= 2
            t
        }
        if (sfInt(b) >= p - 1e-12) return b
        while (b - a > 1) {
            val m = a + (b - a) / 2
            if (sfInt(m) >= p - 1e-12) a = m else b = m
        }
        return a
    }

    companion object {
        fun floorL(x: Double): Long = when {
            x >= 9.0e18 -> Long.MAX_VALUE
            x <= -9.0e18 -> Long.MIN_VALUE / 2
            else -> floor(x).toLong()
        }
        fun ceilL(x: Double): Long = when {
            x >= 9.0e18 -> Long.MAX_VALUE
            x <= -9.0e18 -> Long.MIN_VALUE / 2
            else -> ceil(x).toLong()
        }
    }
}
