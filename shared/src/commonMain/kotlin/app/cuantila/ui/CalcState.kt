package app.cuantila.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.cuantila.math.Continuous
import app.cuantila.math.Discrete
import app.cuantila.math.Dist
import app.cuantila.math.Fmt
import app.cuantila.math.Model
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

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

class CalcState {
    var dist by mutableStateOf<Dist?>(null)
        private set
    val params = mutableStateListOf<String>()
    var x by mutableStateOf("")
        private set
    var a by mutableStateOf("")
        private set
    var b by mutableStateOf("")
        private set
    var prob by mutableStateOf("")
        private set
    var type by mutableStateOf(ProbType.LE)
        private set
    var source by mutableStateOf(Source.X)
        private set
    /** Solo discretas en el intervalo: incluir cada cota. */
    var includeA by mutableStateOf(true)
        private set
    var includeB by mutableStateOf(true)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var model by mutableStateOf<Model?>(null)
        private set
    var region by mutableStateOf<Region>(Region.None)
        private set
    /** Probabilidad exacta del suceso mostrado (útil en discretas al invertir). */
    var exactNote by mutableStateOf<String?>(null)
        private set

    fun select(d: Dist) {
        dist = d
        params.clear()
        params.addAll(d.params.map { it.default })
        x = ""; a = ""; b = ""; prob = ""
        type = ProbType.LE
        source = Source.X
        includeA = true; includeB = true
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
            val l = if (!disc || includeA) "≤" else "<"
            val r = if (!disc || includeB) "≤" else "<"
            "P(a${l}X${r}b)="
        }
    }

    /** P(X=x) no se puede invertir: la probabilidad no es editable. */
    val probEditable get() = type != ProbType.EQ

    fun onParam(i: Int, v: String) { params[i] = v; recompute() }
    fun onX(v: String) { x = v; source = Source.X; recompute() }
    fun onA(v: String) { a = v; source = Source.X; recompute() }
    fun onB(v: String) { b = v; source = Source.X; recompute() }
    fun onProb(v: String) { prob = v; source = Source.PROB; recompute() }
    fun onType(t: ProbType) {
        type = t
        if (t == ProbType.EQ) source = Source.X
        recompute()
    }
    fun toggleA() { includeA = !includeA; recompute() }
    fun toggleB() { includeB = !includeB; recompute() }

    /** Al tocar una barra o un punto de la gráfica: lo pone como x. */
    fun pickX(value: Double) {
        if (type == ProbType.BETWEEN) return
        x = if (dist?.discrete == true) value.toLong().toString() else Fmt.axis(value)
        source = Source.X
        recompute()
    }

    private fun paramValues(d: Dist): DoubleArray? {
        val out = DoubleArray(d.params.size)
        for (i in d.params.indices) out[i] = Fmt.parse(params.getOrElse(i) { "" }) ?: return null
        return out
    }

    fun recompute() {
        error = null
        exactNote = null
        region = Region.None
        val d = dist ?: return
        val p = paramValues(d)
        if (p == null) { model = null; clearOutput(); return }
        d.validate(p)?.let { error = it; model = null; clearOutput(); return }
        val m = try { d.model(p) } catch (e: Throwable) { error = "Parámetros fuera de rango."; model = null; return }
        model = m
        try {
            if (source == Source.X) forward(m) else inverse(m)
        } catch (e: Throwable) {
            error = "No se pudo calcular con estos valores."
        }
    }

    private fun clearOutput() {
        if (source == Source.X) prob = "" else if (type == ProbType.BETWEEN) { a = ""; b = "" } else x = ""
    }

    // x → probabilidad
    private fun forward(m: Model) {
        if (type == ProbType.BETWEEN) {
            val av = Fmt.parse(a); val bv = Fmt.parse(b)
            if (av == null || bv == null) { prob = ""; return }
            val (pr, reg) = between(m, av, bv)
            prob = Fmt.num(pr); region = reg
            return
        }
        val xv = Fmt.parse(x) ?: run { prob = ""; return }
        val (pr, reg) = single(m, xv)
        prob = Fmt.num(pr); region = reg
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
            val k0 = if (includeA) Discrete.ceilL(av) else Discrete.floorL(av) + 1
            val k1 = if (includeB) Discrete.floorL(bv) else Discrete.ceilL(bv) - 1
            if (k1 < k0) 0.0 to Region.None
            else max(0.0, m.cdfInt(k1) - m.cdfInt(k0 - 1)) to Region.Ints(k0, k1)
        }
    }

    // probabilidad → x
    private fun inverse(m: Model) {
        val pv = Fmt.parse(prob)
        if (pv == null || pv < 0 || pv > 1) {
            if (pv != null) error = "La probabilidad debe estar entre 0 y 1."
            if (type == ProbType.BETWEEN) { a = ""; b = "" } else x = ""
            return
        }
        if (type == ProbType.BETWEEN) {
            // Intervalo central: deja (1 − p)/2 en cada cola
            val tail = (1 - pv) / 2
            when (m) {
                is Continuous -> {
                    val av = m.quantile(tail); val bv = m.upperQuantile(tail)
                    a = Fmt.num(av); b = Fmt.num(bv); region = Region.Interval(av, bv)
                }
                is Discrete -> {
                    includeA = true; includeB = true
                    val k0 = m.upperQuantile(1 - tail).coerceAtLeast(m.lo) // mayor k con P(X ≥ k) ≥ 1 − tail
                    val k1 = m.quantile(1 - tail)
                    a = k0.toString(); b = k1.toString()
                    val (pr, reg) = between(m, k0.toDouble(), k1.toDouble())
                    region = reg
                    exactNote = "Probabilidad exacta: " + Fmt.num(pr)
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
                exactNote = "Probabilidad exacta para x = $k: " + Fmt.num(pr)
            }
        }
    }

    fun momentsText(): String? {
        val m = model ?: return null
        val sd = if (m.variance.isNaN()) Double.NaN else kotlin.math.sqrt(m.variance)
        return "μ = E(X) = ${Fmt.num(m.mean)}\nσ² = Var(X) = ${Fmt.num(m.variance)}\nσ = SD(X) = ${Fmt.num(sd)}"
    }
}
