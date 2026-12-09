package app.cuantila.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.cuantila.i18n.L
import app.cuantila.i18n.tr
import app.cuantila.math.Continuous
import app.cuantila.math.Discrete
import app.cuantila.math.Dist
import app.cuantila.math.Fmt
import app.cuantila.math.Model
import app.cuantila.math.Special
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** Tipo de probabilidad que se calcula. Por defecto, con igualdad (≤). */
enum class ProbType { LE, GE, LT, GT, EQ, TWO_SIDED, BETWEEN }

enum class Source { X, PROB }

/** Región que se colorea en la gráfica. */
sealed class Region {
    data object None : Region()
    /** Continua: intervalo [a, b] (pueden ser ±∞). */
    data class Interval(val a: Double, val b: Double) : Region()
    /** Continua: dos colas (−∞, −c] ∪ [c, ∞). */
    data class Tails(val c: Double) : Region()
    /** Discreta: enteros k0..k1. */
    data class Ints(val k0: Long, val k1: Long) : Region()
}

/** Nota bajo el resultado; se traduce al mostrarla. */
private class Note(val es: String, val en: String, val value: Double) {
    override fun toString() = tr(es, en) + Fmt.num(value)
}

class CalcState {
    var dist by mutableStateOf<Dist?>(null)
        private set
    val params = mutableStateListOf<String>()
    /** Valores de entrada. En el intervalo, x1 = cota inferior y x2 = cota superior. */
    var x by mutableStateOf("")
        private set
    var x1 by mutableStateOf("")
        private set
    var x2 by mutableStateOf("")
        private set
    /** Probabilidad que escribe el usuario (si source = PROB). */
    var probInput by mutableStateOf("")
        private set
    private var probValue by mutableStateOf<Double?>(null)
    var type by mutableStateOf(ProbType.LE)
        private set
    var source by mutableStateOf(Source.X)
        private set
    /** Solo discretas en el intervalo: incluir cada cota. */
    var includeLower by mutableStateOf(true)
        private set
    var includeUpper by mutableStateOf(true)
        private set
    private var errorL by mutableStateOf<L?>(null)
    val error: String? get() = errorL?.toString()
    var model by mutableStateOf<Model?>(null)
        private set
    var region by mutableStateOf<Region>(Region.None)
        private set
    private var notes by mutableStateOf<List<Note>>(emptyList())
    /** Notas: probabilidad exacta (discretas al invertir) y aproximación normal. */
    val noteLines: List<String> get() = notes.map { it.toString() }

    /** Texto del campo de probabilidad: lo escrito, o el resultado con los decimales actuales. */
    val prob: String get() = if (source == Source.PROB) probInput else probValue?.let { Fmt.num(it) } ?: ""

    fun select(d: Dist) {
        dist = d
        params.clear()
        params.addAll(d.params.map { it.default })
        x = ""; x1 = ""; x2 = ""; probInput = ""; probValue = null
        type = ProbType.LE
        source = Source.X
        includeLower = true; includeUpper = true
        recompute()
    }

    fun types(): List<ProbType> {
        val d = dist ?: return emptyList()
        return when {
            d.discrete -> listOf(ProbType.LE, ProbType.GE, ProbType.EQ, ProbType.LT, ProbType.GT, ProbType.BETWEEN)
            d.symmetricAboutZero -> listOf(ProbType.LE, ProbType.GE, ProbType.TWO_SIDED, ProbType.BETWEEN)
            else -> listOf(ProbType.LE, ProbType.GE, ProbType.BETWEEN)
        }
    }

    fun label(t: ProbType): String = when (t) {
        ProbType.LE -> "P(X≤x)="
        ProbType.GE -> "P(X≥x)="
        ProbType.LT -> "P(X<x)="
        ProbType.GT -> "P(X>x)="
        ProbType.EQ -> "P(X=x)="
        ProbType.TWO_SIDED -> "2P(X≥|x|)="
        ProbType.BETWEEN -> {
            val disc = dist?.discrete == true
            val l = if (!disc || includeLower) "≤" else "<"
            val r = if (!disc || includeUpper) "≤" else "<"
            "P(x₁${l}X${r}x₂)="
        }
    }

    /** P(X=x) no se puede invertir: la probabilidad no es editable. */
    val probEditable get() = type != ProbType.EQ

    fun onParam(i: Int, v: String) { params[i] = v; recompute() }
    fun onX(v: String) { x = v; source = Source.X; recompute() }
    fun onX1(v: String) { x1 = v; source = Source.X; recompute() }
    fun onX2(v: String) { x2 = v; source = Source.X; recompute() }
    fun onProb(v: String) { probInput = v; source = Source.PROB; recompute() }
    fun onType(t: ProbType) {
        if (source == Source.PROB && (t == ProbType.EQ)) source = Source.X
        type = t
        recompute()
    }
    fun toggleLower() { includeLower = !includeLower; source = Source.X; recompute() }
    fun toggleUpper() { includeUpper = !includeUpper; source = Source.X; recompute() }

    private fun paramValues(d: Dist): DoubleArray? {
        val out = DoubleArray(d.params.size)
        for (i in d.params.indices) out[i] = Fmt.parse(params.getOrElse(i) { "" }) ?: return null
        return out
    }

    fun recompute() {
        errorL = null
        notes = emptyList()
        region = Region.None
        val d = dist ?: return
        val p = paramValues(d)
        if (p == null) { model = null; clearOutput(); return }
        d.validate(p)?.let { errorL = it; model = null; clearOutput(); return }
        val m = try { d.model(p) } catch (e: Throwable) {
            errorL = L("Parámetros fuera de rango.", "Parameters out of range."); model = null; return
        }
        model = m
        try {
            if (source == Source.X) forward(m) else inverse(m)
            if (d.normalApprox && m is Discrete) addNormalApprox(m)
        } catch (e: Throwable) {
            errorL = L("No se pudo calcular con estos valores.", "Could not compute with these values.")
        }
    }

    private fun clearOutput() {
        if (source == Source.X) probValue = null
        else if (type == ProbType.BETWEEN) { x1 = ""; x2 = "" } else x = ""
    }

    // x → probabilidad
    private fun forward(m: Model) {
        if (type == ProbType.BETWEEN) {
            val av = Fmt.parse(x1); val bv = Fmt.parse(x2)
            if (av == null || bv == null) { probValue = null; return }
            val (pr, reg) = between(m, av, bv)
            probValue = pr; region = reg
            return
        }
        val xv = Fmt.parse(x) ?: run { probValue = null; return }
        val (pr, reg) = single(m, xv)
        probValue = pr; region = reg
    }

    private fun single(m: Model, xv: Double): Pair<Double, Region> = when (m) {
        is Continuous -> when (type) {
            ProbType.LE, ProbType.LT -> m.cdf(xv) to Region.Interval(Double.NEGATIVE_INFINITY, xv)
            ProbType.GE, ProbType.GT -> m.sf(xv) to Region.Interval(xv, Double.POSITIVE_INFINITY)
            ProbType.TWO_SIDED -> min(1.0, 2 * m.sf(abs(xv))) to Region.Tails(abs(xv))
            ProbType.EQ -> 0.0 to Region.None
            ProbType.BETWEEN -> error("no aplica")
        }
        is Discrete -> {
            val fl = Discrete.floorL(xv); val ce = Discrete.ceilL(xv)
            when (type) {
                ProbType.LE -> m.cdfInt(fl) to Region.Ints(m.lo, fl)
                ProbType.LT -> m.cdfInt(ce - 1) to Region.Ints(m.lo, ce - 1)
                ProbType.GE -> m.sfInt(ce) to Region.Ints(ce, m.hi)
                ProbType.GT -> m.sfInt(fl + 1) to Region.Ints(fl + 1, m.hi)
                ProbType.EQ -> m.pmf(xv) to (if (fl == ce) Region.Ints(fl, fl) else Region.None)
                else -> error("no aplica")
            }
        }
    }

    private fun between(m: Model, av: Double, bv: Double): Pair<Double, Region> = when (m) {
        is Continuous -> {
            if (bv < av) 0.0 to Region.None
            else {
                // Restar en la cola más precisa
                val pr = if (av > m.quantile(0.5)) m.sf(av) - m.sf(bv) else m.cdf(bv) - m.cdf(av)
                max(0.0, pr) to Region.Interval(av, bv)
            }
        }
        is Discrete -> {
            val k0 = if (includeLower) Discrete.ceilL(av) else Discrete.floorL(av) + 1
            val k1 = if (includeUpper) Discrete.floorL(bv) else Discrete.ceilL(bv) - 1
            if (k1 < k0) 0.0 to Region.None
            else max(0.0, m.cdfInt(k1) - m.cdfInt(k0 - 1)) to Region.Ints(k0, k1)
        }
    }

    // probabilidad → x
    private fun inverse(m: Model) {
        val pv = Fmt.parse(probInput)
        if (pv == null || pv < 0 || pv > 1) {
            if (pv != null) errorL = L("La probabilidad debe estar entre 0 y 1.", "The probability must be between 0 and 1.")
            if (type == ProbType.BETWEEN) { x1 = ""; x2 = "" } else x = ""
            return
        }
        if (type == ProbType.BETWEEN) {
            // Intervalo central: deja (1 − p)/2 en cada cola
            val tail = (1 - pv) / 2
            when (m) {
                is Continuous -> {
                    val av = m.quantile(tail); val bv = m.upperQuantile(tail)
                    x1 = Fmt.num(av); x2 = Fmt.num(bv); region = Region.Interval(av, bv)
                }
                is Discrete -> {
                    includeLower = true; includeUpper = true
                    val k0 = m.upperQuantile(1 - tail).coerceAtLeast(m.lo)
                    val k1 = m.quantile(1 - tail)
                    x1 = k0.toString(); x2 = k1.toString()
                    val (pr, reg) = between(m, k0.toDouble(), k1.toDouble())
                    region = reg
                    notes = listOf(Note("Probabilidad exacta: ", "Exact probability: ", pr))
                }
            }
            return
        }
        when (m) {
            is Continuous -> {
                val xv = when (type) {
                    ProbType.LE, ProbType.LT -> m.quantile(pv)
                    ProbType.GE, ProbType.GT -> m.upperQuantile(pv)
                    ProbType.TWO_SIDED -> m.upperQuantile(pv / 2)
                    else -> Double.NaN
                }
                x = Fmt.num(xv)
                region = single(m, xv).second
            }
            is Discrete -> {
                val k = when (type) {
                    ProbType.LE -> m.quantile(pv)
                    ProbType.LT -> m.quantile(pv) + 1
                    ProbType.GE -> m.upperQuantile(pv)
                    ProbType.GT -> m.upperQuantile(pv) - 1
                    else -> return
                }
                x = k.toString()
                val (pr, reg) = single(m, k.toDouble())
                region = reg
                notes = listOf(Note("Probabilidad exacta para x = $k: ", "Exact probability for x = $k: ", pr))
            }
        }
    }

    /** Aproximación normal con corrección por continuidad para el suceso k0..k1. */
    private fun addNormalApprox(m: Discrete) {
        val r = region as? Region.Ints ?: return
        val sd = sqrt(m.variance)
        if (!(sd > 0)) return
        val lower = if (r.k0 <= m.lo) 0.0 else Special.phi((r.k0 - 0.5 - m.mean) / sd)
        val upper = if (r.k1 == Long.MAX_VALUE || r.k1 >= m.hi) 1.0 else Special.phi((r.k1 + 0.5 - m.mean) / sd)
        notes = notes + Note(
            "Aproximación normal (corrección por continuidad): ",
            "Normal approximation (continuity correction): ",
            max(0.0, upper - lower),
        )
    }

    fun momentsText(): String? {
        val m = model ?: return null
        val sd = if (m.variance.isNaN()) Double.NaN else sqrt(m.variance)
        val mu = m.mean; val v = m.variance
        val m3 = m.skewness * sd * sd * sd
        val m4 = (m.exKurtosis + 3) * v * v
        // Momentos respecto al origen: E(X^k) = M^(k)(0)
        val e2 = v + mu * mu
        val e3 = m3 + 3 * mu * v + mu * mu * mu
        val e4 = m4 + 4 * mu * m3 + 6 * mu * mu * v + mu * mu * mu * mu
        fun f(x: Double) = Fmt.num(x)
        return buildString {
            appendLine("μ = E(X) = ${f(mu)}")
            appendLine("σ² = Var(X) = ${f(v)}")
            appendLine("σ = SD(X) = ${f(sd)}")
            appendLine(tr("γ₁ = asimetría = ", "γ₁ = skewness = ") + f(m.skewness))
            appendLine(tr("γ₂ = curtosis (exceso) = ", "γ₂ = excess kurtosis = ") + f(m.exKurtosis))
            appendLine()
            appendLine(tr("Momentos respecto al origen, E(Xᵏ) = M⁽ᵏ⁾(0):", "Raw moments, E(Xᵏ) = M⁽ᵏ⁾(0):"))
            appendLine("E(X) = ${f(mu)}")
            appendLine("E(X²) = ${f(e2)}")
            appendLine("E(X³) = ${f(e3)}")
            append("E(X⁴) = ${f(e4)}")
        }
    }
}
