package app.cuantila.math

import app.cuantila.math.Special.betaI
import app.cuantila.math.Special.gammaP
import app.cuantila.math.Special.gammaQ
import app.cuantila.math.Special.lnBeta
import app.cuantila.math.Special.lnChoose
import app.cuantila.math.Special.lnGamma
import app.cuantila.math.Special.phi
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

class Param(val symbol: String, val default: String, val integer: Boolean = false)

/** Contenido de la pantalla de fórmulas (LaTeX para MathJax). */
class Formulas(
    val header: String,
    val density: String,
    val conditions: List<String>,
    val mean: String,
    val meanNote: String? = null,
    val variance: String,
    val varianceNote: String? = null,
    /** Función generadora de momentos; null si no existe. */
    val mgf: String?,
    /** Condición sobre t para que exista, o la nota cuando no existe. */
    val mgfCondition: String,
)

enum class Kind { CONTINUOUS, DISCRETE }

abstract class Dist(
    val id: String,
    val menuName: String,
    val kind: Kind,
    val params: List<Param>,
) {
    /** Etiqueta del selector, p. ej. "X~N(μ,σ)". */
    abstract val notation: String
    abstract val formulas: Formulas
    /** Devuelve un mensaje si los parámetros no son válidos. */
    abstract fun validate(p: DoubleArray): String?
    abstract fun model(p: DoubleArray): Model
    open val symmetricAboutZero: Boolean = false
    val discrete get() = kind == Kind.DISCRETE
}

private fun req(cond: Boolean, msg: String): String? = if (cond) null else msg
private fun int(x: Double) = Special.isInteger(x)

// ───────────────────────────── Continuas ─────────────────────────────

object BetaDist : Dist("beta", "Beta", Kind.CONTINUOUS, listOf(Param("α", "2"), Param("β", "3"))) {
    override val notation = "X~Beta(α,β)"
    override fun validate(p: DoubleArray) = req(p[0] > 0 && p[1] > 0, "α y β deben ser mayores que 0.")
    override fun model(p: DoubleArray) = object : Continuous() {
        val a = p[0]; val b = p[1]
        override val lo = 0.0
        override val hi = 1.0
        override fun pdf(x: Double) = if (x < 0 || x > 1) 0.0 else
            exp((a - 1) * ln(x) + (b - 1) * ln(1 - x) - lnBeta(a, b))
        override fun cdf(x: Double) = betaI(x, a, b)
        override fun sf(x: Double) = if (x <= 0) 1.0 else if (x >= 1) 0.0 else betaI(1 - x, b, a)
        override val mean = a / (a + b)
        override val variance = a * b / ((a + b) * (a + b) * (a + b + 1))
    }
    override val formulas = Formulas(
        header = "X \\sim Beta(\\alpha, \\beta)",
        density = "f(x)=\\frac{\\Gamma(\\alpha+\\beta)}{\\Gamma(\\alpha)\\,\\Gamma(\\beta)}\\,x^{\\alpha-1}(1-x)^{\\beta-1}",
        conditions = listOf("\\alpha > 0", "\\beta > 0", "0 \\le x \\le 1"),
        mean = "\\mu=E(X)=\\frac{\\alpha}{\\alpha+\\beta}",
        variance = "\\sigma^2=Var(X)=\\frac{\\alpha\\beta}{(\\alpha+\\beta)^2(\\alpha+\\beta+1)}",
        mgf = "M(t)=1+\\sum_{k=1}^{\\infty}\\left(\\prod_{r=0}^{k-1}\\frac{\\alpha+r}{\\alpha+\\beta+r}\\right)\\frac{t^k}{k!}={}_1F_1(\\alpha;\\,\\alpha+\\beta;\\,t)",
        mgfCondition = "Existe para todo §t \\in \\mathbb{R}§. No tiene forma cerrada elemental: es la función hipergeométrica confluente §{}_1F_1§.",
    )
}

object ChiSqDist : Dist("chisq", "Chi-cuadrado", Kind.CONTINUOUS, listOf(Param("ν", "5"))) {
    override val notation = "X~χ²(ν)"
    override fun validate(p: DoubleArray) = req(p[0] > 0, "ν debe ser mayor que 0.")
    override fun model(p: DoubleArray) = GammaDist.gammaModel(p[0] / 2, 0.5)
    override val formulas = Formulas(
        header = "X \\sim \\chi^2_{(\\nu)}",
        density = "f(x)=\\frac{1}{2^{\\nu/2}\\,\\Gamma(\\nu/2)}\\,x^{\\nu/2-1}\\,e^{-x/2}",
        conditions = listOf("\\nu > 0", "x > 0"),
        mean = "\\mu=E(X)=\\nu",
        variance = "\\sigma^2=Var(X)=2\\nu",
        mgf = "M(t)=(1-2t)^{-\\nu/2}",
        mgfCondition = "Existe para §t < \\tfrac{1}{2}§.",
    )
}

object ExpDist : Dist("exp", "Exponencial", Kind.CONTINUOUS, listOf(Param("λ", "1"))) {
    override val notation = "X~Exp(λ)"
    override fun validate(p: DoubleArray) = req(p[0] > 0, "λ debe ser mayor que 0.")
    override fun model(p: DoubleArray) = object : Continuous() {
        val l = p[0]
        override val lo = 0.0
        override val hi = Double.POSITIVE_INFINITY
        override fun pdf(x: Double) = if (x < 0) 0.0 else l * exp(-l * x)
        override fun cdf(x: Double) = if (x <= 0) 0.0 else -kotlin.math.expm1(-l * x)
        override fun sf(x: Double) = if (x <= 0) 1.0 else exp(-l * x)
        override fun quantile(p: Double) = if (p >= 1) hi else -kotlin.math.ln1p(-p) / l
        override fun upperQuantile(p: Double) = if (p <= 0) hi else if (p >= 1) 0.0 else -ln(p) / l
        override val mean = 1 / l
        override val variance = 1 / (l * l)
    }
    override val formulas = Formulas(
        header = "X \\sim Exp(\\lambda)",
        density = "f(x)=\\lambda\\, e^{-\\lambda x}",
        conditions = listOf("\\lambda > 0", "x \\ge 0"),
        mean = "\\mu=E(X)=\\frac{1}{\\lambda}",
        variance = "\\sigma^2=Var(X)=\\frac{1}{\\lambda^2}",
        mgf = "M(t)=\\frac{\\lambda}{\\lambda-t}",
        mgfCondition = "Existe para §t < \\lambda§.",
    )
}

object FDist : Dist("f", "F", Kind.CONTINUOUS, listOf(Param("ν₁", "5"), Param("ν₂", "10"))) {
    override val notation = "X~F(ν₁,ν₂)"
    override fun validate(p: DoubleArray) = req(p[0] > 0 && p[1] > 0, "ν₁ y ν₂ deben ser mayores que 0.")
    override fun model(p: DoubleArray) = object : Continuous() {
        val d1 = p[0]; val d2 = p[1]
        override val lo = 0.0
        override val hi = Double.POSITIVE_INFINITY
        override fun pdf(x: Double): Double {
            if (x < 0) return 0.0
            if (x == 0.0) return if (d1 < 2) Double.POSITIVE_INFINITY else if (d1 == 2.0) 1.0 else 0.0
            return exp(
                (d1 / 2) * ln(d1 / d2) + (d1 / 2 - 1) * ln(x) -
                    ((d1 + d2) / 2) * ln(1 + d1 * x / d2) - lnBeta(d1 / 2, d2 / 2)
            )
        }
        override fun cdf(x: Double) = if (x <= 0) 0.0 else betaI(d1 * x / (d1 * x + d2), d1 / 2, d2 / 2)
        override fun sf(x: Double) = if (x <= 0) 1.0 else betaI(d2 / (d2 + d1 * x), d2 / 2, d1 / 2)
        override val mean = if (d2 > 2) d2 / (d2 - 2) else Double.NaN
        override val variance = when {
            d2 > 4 -> 2 * d2 * d2 * (d1 + d2 - 2) / (d1 * (d2 - 2) * (d2 - 2) * (d2 - 4))
            d2 > 2 -> Double.POSITIVE_INFINITY
            else -> Double.NaN
        }
    }
    override val formulas = Formulas(
        header = "X \\sim F_{(\\nu_1,\\,\\nu_2)}",
        density = "f(x)=\\frac{\\Gamma\\left(\\frac{\\nu_1+\\nu_2}{2}\\right)}{\\Gamma\\left(\\frac{\\nu_1}{2}\\right)\\Gamma\\left(\\frac{\\nu_2}{2}\\right)}\\left(\\frac{\\nu_1}{\\nu_2}\\right)^{\\nu_1/2}x^{\\nu_1/2-1}\\left(1+\\frac{\\nu_1}{\\nu_2}x\\right)^{-\\frac{\\nu_1+\\nu_2}{2}}",
        conditions = listOf("\\nu_1 > 0", "\\nu_2 > 0", "x > 0"),
        mean = "\\mu=E(X)=\\frac{\\nu_2}{\\nu_2-2}",
        meanNote = "para §\\nu_2 > 2§",
        variance = "\\sigma^2=Var(X)=\\frac{2\\nu_2^2(\\nu_1+\\nu_2-2)}{\\nu_1(\\nu_2-2)^2(\\nu_2-4)}",
        varianceNote = "para §\\nu_2 > 4§",
        mgf = null,
        mgfCondition = "La función generadora de momentos <b>no existe</b>: §E(e^{tX})§ diverge para todo §t>0§. Solo existen los momentos §E(X^k)§ con §k < \\nu_2/2§.",
    )
}

object GammaDist : Dist("gamma", "Gamma", Kind.CONTINUOUS, listOf(Param("α", "2"), Param("β", "1"))) {
    override val notation = "X~Gamma(α,β)"
    override fun validate(p: DoubleArray) = req(p[0] > 0 && p[1] > 0, "α y β deben ser mayores que 0.")
    override fun model(p: DoubleArray) = gammaModel(p[0], p[1])
    fun gammaModel(a: Double, b: Double) = object : Continuous() {
        override val lo = 0.0
        override val hi = Double.POSITIVE_INFINITY
        override fun pdf(x: Double): Double {
            if (x < 0) return 0.0
            if (x == 0.0) return if (a < 1) Double.POSITIVE_INFINITY else if (a == 1.0) b else 0.0
            return exp(a * ln(b) + (a - 1) * ln(x) - b * x - lnGamma(a))
        }
        override fun cdf(x: Double) = gammaP(a, b * x)
        override fun sf(x: Double) = gammaQ(a, b * x)
        override val mean = a / b
        override val variance = a / (b * b)
    }
    override val formulas = Formulas(
        header = "X \\sim Gamma(\\alpha, \\beta)",
        density = "f(x)=\\frac{\\beta^\\alpha}{\\Gamma(\\alpha)}\\,x^{\\alpha-1}e^{-\\beta x}",
        conditions = listOf("\\alpha > 0", "\\beta > 0", "x > 0"),
        mean = "\\mu=E(X)=\\frac{\\alpha}{\\beta}",
        variance = "\\sigma^2=Var(X)=\\frac{\\alpha}{\\beta^2}",
        mgf = "M(t)=\\left(\\frac{\\beta}{\\beta-t}\\right)^{\\alpha}",
        mgfCondition = "Existe para §t < \\beta§.",
    )
}

object LogNormalDist : Dist("lognormal", "Log-normal", Kind.CONTINUOUS, listOf(Param("μ", "0"), Param("σ", "1"))) {
    override val notation = "X~LogN(μ,σ)"
    override fun validate(p: DoubleArray) = req(p[1] > 0, "σ debe ser mayor que 0.")
    override fun model(p: DoubleArray) = object : Continuous() {
        val m = p[0]; val s = p[1]
        override val lo = 0.0
        override val hi = Double.POSITIVE_INFINITY
        override fun pdf(x: Double) = if (x <= 0) 0.0 else
            exp(-(ln(x) - m).let { it * it } / (2 * s * s)) / (x * s * sqrt(2 * PI))
        override fun cdf(x: Double) = if (x <= 0) 0.0 else phi((ln(x) - m) / s)
        override fun sf(x: Double) = if (x <= 0) 1.0 else phi(-(ln(x) - m) / s)
        override val mean = exp(m + s * s / 2)
        override val variance = kotlin.math.expm1(s * s) * exp(2 * m + s * s)
    }
    override val formulas = Formulas(
        header = "X \\sim LogN(\\mu, \\sigma)",
        density = "f(x)=\\frac{1}{x\\,\\sigma\\sqrt{2\\pi}}\\,e^{-\\frac{(\\ln x-\\mu)^2}{2\\sigma^2}}",
        conditions = listOf("-\\infty < \\mu < \\infty", "\\sigma > 0", "x > 0"),
        mean = "\\mu_X=E(X)=e^{\\mu+\\sigma^2/2}",
        variance = "\\sigma_X^2=Var(X)=\\left(e^{\\sigma^2}-1\\right)e^{2\\mu+\\sigma^2}",
        mgf = null,
        mgfCondition = "La función generadora de momentos <b>no existe</b>: §E(e^{tX})=\\infty§ para todo §t>0§. Aun así existen todos los momentos: §E(X^k)=e^{k\\mu+k^2\\sigma^2/2}§.",
    )
}

object NormalDist : Dist("normal", "Normal", Kind.CONTINUOUS, listOf(Param("μ", "0"), Param("σ", "1"))) {
    override val notation = "X~N(μ,σ)"
    override fun validate(p: DoubleArray) = req(p[1] > 0, "σ debe ser mayor que 0.")
    override fun model(p: DoubleArray) = object : Continuous() {
        val m = p[0]; val s = p[1]
        override val lo = Double.NEGATIVE_INFINITY
        override val hi = Double.POSITIVE_INFINITY
        override fun pdf(x: Double) = exp(-((x - m) / s).let { it * it } / 2) / (s * sqrt(2 * PI))
        override fun cdf(x: Double) = phi((x - m) / s)
        override fun sf(x: Double) = phi(-(x - m) / s)
        override fun quantile(p: Double): Double {
            if (p <= 0) return lo
            if (p >= 1) return hi
            return m + s * Special.bisect(-40.0, 40.0) { phi(it) - p }
        }
        override fun upperQuantile(p: Double): Double {
            if (p <= 0) return hi
            if (p >= 1) return lo
            return m + s * Special.bisect(-40.0, 40.0) { p - phi(-it) }
        }
        override val mean = m
        override val variance = s * s
    }
    override val formulas = Formulas(
        header = "X \\sim N(\\mu, \\sigma)",
        density = "f(x)=\\frac{1}{\\sqrt{2\\pi\\sigma^2}}\\,e^{-\\frac{1}{2}\\left(\\frac{x-\\mu}{\\sigma}\\right)^2}",
        conditions = listOf("-\\infty < \\mu < \\infty", "\\sigma > 0", "-\\infty < x < \\infty"),
        mean = "\\mu=E(X)",
        variance = "\\sigma^2=Var(X)",
        mgf = "M(t)=e^{\\mu t+\\frac{1}{2}\\sigma^2t^2}",
        mgfCondition = "Existe para todo §t \\in \\mathbb{R}§.",
    )
}

object ParetoDist : Dist("pareto", "Pareto (tipo I)", Kind.CONTINUOUS, listOf(Param("m", "1"), Param("α", "3"))) {
    override val notation = "X~Pareto(m,α)"
    override fun validate(p: DoubleArray) = req(p[0] > 0 && p[1] > 0, "m y α deben ser mayores que 0.")
    override fun model(p: DoubleArray) = object : Continuous() {
        val xm = p[0]; val a = p[1]
        override val lo = xm
        override val hi = Double.POSITIVE_INFINITY
        override fun pdf(x: Double) = if (x < xm) 0.0 else a * xm.pow(a) / x.pow(a + 1)
        override fun cdf(x: Double) = if (x <= xm) 0.0 else -kotlin.math.expm1(a * ln(xm / x))
        override fun sf(x: Double) = if (x <= xm) 1.0 else (xm / x).pow(a)
        override fun quantile(p: Double) = if (p >= 1) hi else xm / (1 - p).pow(1 / a)
        override fun upperQuantile(p: Double) = if (p <= 0) hi else if (p >= 1) xm else xm / p.pow(1 / a)
        override val mean = if (a > 1) a * xm / (a - 1) else Double.POSITIVE_INFINITY
        override val variance = if (a > 2) xm * xm * a / ((a - 1) * (a - 1) * (a - 2)) else Double.POSITIVE_INFINITY
    }
    override val formulas = Formulas(
        header = "X \\sim Pareto(m, \\alpha)",
        density = "f(x)=\\frac{\\alpha\\, m^\\alpha}{x^{\\alpha+1}}",
        conditions = listOf("m > 0", "\\alpha > 0", "x \\ge m"),
        mean = "\\mu=E(X)=\\frac{\\alpha\\, m}{\\alpha-1}",
        meanNote = "para §\\alpha > 1§",
        variance = "\\sigma^2=Var(X)=\\frac{m^2\\alpha}{(\\alpha-1)^2(\\alpha-2)}",
        varianceNote = "para §\\alpha > 2§",
        mgf = null,
        mgfCondition = "La función generadora de momentos <b>no existe</b>: §E(e^{tX})§ diverge para todo §t>0§. Solo existen los momentos §E(X^k)§ con §k < \\alpha§.",
    )
}

object TDist : Dist("t", "t de Student", Kind.CONTINUOUS, listOf(Param("ν", "5"))) {
    override val notation = "X~t(ν)"
    override val symmetricAboutZero = true
    override fun validate(p: DoubleArray) = req(p[0] > 0, "ν debe ser mayor que 0.")
    override fun model(p: DoubleArray) = object : Continuous() {
        val v = p[0]
        override val lo = Double.NEGATIVE_INFINITY
        override val hi = Double.POSITIVE_INFINITY
        override fun pdf(x: Double) = exp(
            lnGamma((v + 1) / 2) - lnGamma(v / 2) - 0.5 * ln(v * PI) - ((v + 1) / 2) * ln(1 + x * x / v)
        )
        // P(X ≥ |x|); cerca de 0 se usa la forma complementaria para no perder precisión
        private fun tail(x: Double) = if (x * x < v) 0.5 * (1 - betaI(x * x / (v + x * x), 0.5, v / 2))
        else 0.5 * betaI(v / (v + x * x), v / 2, 0.5)
        override fun cdf(x: Double) = if (x < 0) tail(x) else 1 - tail(x)
        override fun sf(x: Double) = if (x > 0) tail(x) else 1 - tail(x)
        override val mean = if (v > 1) 0.0 else Double.NaN
        override val variance = when {
            v > 2 -> v / (v - 2)
            v > 1 -> Double.POSITIVE_INFINITY
            else -> Double.NaN
        }
    }
    override val formulas = Formulas(
        header = "X \\sim t_{(\\nu)}",
        density = "f(x)=\\frac{\\Gamma\\left(\\frac{\\nu+1}{2}\\right)}{\\sqrt{\\nu\\pi}\\;\\Gamma\\left(\\frac{\\nu}{2}\\right)}\\left(1+\\frac{x^2}{\\nu}\\right)^{-\\frac{\\nu+1}{2}}",
        conditions = listOf("\\nu > 0", "-\\infty < x < \\infty"),
        mean = "\\mu=E(X)=0",
        meanNote = "para §\\nu > 1§",
        variance = "\\sigma^2=Var(X)=\\frac{\\nu}{\\nu-2}",
        varianceNote = "para §\\nu > 2§",
        mgf = null,
        mgfCondition = "La función generadora de momentos <b>no existe</b>: §E(e^{tX})§ diverge para todo §t \\neq 0§. Solo existen los momentos §E(X^k)§ con §k < \\nu§.",
    )
}

object WeibullDist : Dist("weibull", "Weibull", Kind.CONTINUOUS, listOf(Param("α", "2"), Param("β", "1"))) {
    override val notation = "X~Weibull(α,β)"
    override fun validate(p: DoubleArray) = req(p[0] > 0 && p[1] > 0, "α y β deben ser mayores que 0.")
    override fun model(p: DoubleArray) = object : Continuous() {
        val k = p[0]; val l = p[1]
        override val lo = 0.0
        override val hi = Double.POSITIVE_INFINITY
        override fun pdf(x: Double): Double {
            if (x < 0) return 0.0
            if (x == 0.0) return if (k < 1) Double.POSITIVE_INFINITY else if (k == 1.0) 1 / l else 0.0
            return (k / l) * (x / l).pow(k - 1) * exp(-(x / l).pow(k))
        }
        override fun cdf(x: Double) = if (x <= 0) 0.0 else -kotlin.math.expm1(-(x / l).pow(k))
        override fun sf(x: Double) = if (x <= 0) 1.0 else exp(-(x / l).pow(k))
        override fun quantile(p: Double) = if (p >= 1) hi else l * (-kotlin.math.ln1p(-p)).pow(1 / k)
        override fun upperQuantile(p: Double) = if (p <= 0) hi else if (p >= 1) 0.0 else l * (-ln(p)).pow(1 / k)
        override val mean = l * Special.gamma(1 + 1 / k)
        override val variance = l * l * (Special.gamma(1 + 2 / k) - Special.gamma(1 + 1 / k).let { it * it })
    }
    override val formulas = Formulas(
        header = "X \\sim Weibull(\\alpha, \\beta)",
        density = "f(x)=\\frac{\\alpha}{\\beta}\\left(\\frac{x}{\\beta}\\right)^{\\alpha-1}e^{-(x/\\beta)^\\alpha}",
        conditions = listOf("\\alpha > 0", "\\beta > 0", "x \\ge 0"),
        mean = "\\mu=E(X)=\\beta\\,\\Gamma\\left(1+\\frac{1}{\\alpha}\\right)",
        variance = "\\sigma^2=Var(X)=\\beta^2\\left[\\Gamma\\left(1+\\frac{2}{\\alpha}\\right)-\\Gamma^2\\left(1+\\frac{1}{\\alpha}\\right)\\right]",
        mgf = "M(t)=\\sum_{n=0}^{\\infty}\\frac{t^n\\beta^n}{n!}\\,\\Gamma\\left(1+\\frac{n}{\\alpha}\\right)",
        mgfCondition = "Si §\\alpha > 1§ existe para todo §t§; si §\\alpha = 1§ (exponencial) existe para §t < 1/\\beta§ y vale §\\frac{1}{1-\\beta t}§. Si §\\alpha < 1§ <b>no existe</b> para §t>0§. No tiene forma cerrada elemental.",
    )
}

// ───────────────────────────── Discretas ─────────────────────────────

object BinomialDist : Dist("binom", "Binomial", Kind.DISCRETE, listOf(Param("n", "10", true), Param("p", "0.5"))) {
    override val notation = "X~Bin(n,p)"
    override fun validate(p: DoubleArray) =
        req(int(p[0]) && p[0] >= 1, "n debe ser un entero ≥ 1.") ?: req(p[1] in 0.0..1.0, "p debe estar entre 0 y 1.")
    override fun model(p: DoubleArray) = object : Discrete() {
        val n = p[0].toLong(); val pr = p[1]
        override val lo = 0L
        override val hi = n
        override fun pmfInt(k: Long): Double {
            if (k < 0 || k > n) return 0.0
            if (pr == 0.0) return if (k == 0L) 1.0 else 0.0
            if (pr == 1.0) return if (k == n) 1.0 else 0.0
            return exp(lnChoose(n.toDouble(), k.toDouble()) + k * ln(pr) + (n - k) * kotlin.math.ln1p(-pr))
        }
        override fun cdfInt(k: Long) = when {
            k < 0 -> 0.0
            k >= n -> 1.0
            pr == 0.0 -> 1.0
            pr == 1.0 -> 0.0
            else -> betaI(1 - pr, (n - k).toDouble(), k + 1.0)
        }
        override fun sfInt(k: Long) = when {
            k <= 0 -> 1.0
            k > n -> 0.0
            pr == 0.0 -> 0.0
            pr == 1.0 -> 1.0
            else -> betaI(pr, k.toDouble(), (n - k + 1).toDouble())
        }
        override val mean = n * pr
        override val variance = n * pr * (1 - pr)
    }
    override val formulas = Formulas(
        header = "X \\sim Bin(n, p)",
        density = "f(x)=P(X=x)={n \\choose x}p^x(1-p)^{n-x}",
        conditions = listOf("n \\in \\{1, 2, 3, \\dots\\}", "0 \\le p \\le 1", "x \\in \\{0, 1, \\dots, n\\}"),
        mean = "\\mu=E(X)=np",
        variance = "\\sigma^2=Var(X)=np(1-p)",
        mgf = "M(t)=\\left(1-p+p\\,e^t\\right)^n",
        mgfCondition = "Existe para todo §t \\in \\mathbb{R}§.",
    )
}

private fun geoCondition() = "Existe para §t < -\\ln(1-p)§."

object Geo1Dist : Dist("geo1", "Geométrica (I)", Kind.DISCRETE, listOf(Param("p", "0.3"))) {
    override val notation = "X~Geo(p) (I)"
    override fun validate(p: DoubleArray) = req(p[0] > 0 && p[0] <= 1, "p debe estar en (0, 1].")
    override fun model(p: DoubleArray) = NegBin1Dist.nb1Model(1.0, p[0])
    override val formulas = Formulas(
        header = "X \\sim Geo(p)\\ \\text{(I)}",
        density = "f(x)=P(X=x)=p\\,(1-p)^x",
        conditions = listOf("0 < p \\le 1", "x \\in \\{0, 1, 2, \\dots\\}", "X = \\text{fracasos antes del primer éxito}"),
        mean = "\\mu=E(X)=\\frac{1-p}{p}",
        variance = "\\sigma^2=Var(X)=\\frac{1-p}{p^2}",
        mgf = "M(t)=\\frac{p}{1-(1-p)\\,e^t}",
        mgfCondition = geoCondition(),
    )
}

object Geo2Dist : Dist("geo2", "Geométrica (II)", Kind.DISCRETE, listOf(Param("p", "0.3"))) {
    override val notation = "X~Geo(p) (II)"
    override fun validate(p: DoubleArray) = req(p[0] > 0 && p[0] <= 1, "p debe estar en (0, 1].")
    override fun model(p: DoubleArray) = NegBin2Dist.nb2Model(1L, p[0])
    override val formulas = Formulas(
        header = "X \\sim Geo(p)\\ \\text{(II)}",
        density = "f(x)=P(X=x)=p\\,(1-p)^{x-1}",
        conditions = listOf("0 < p \\le 1", "x \\in \\{1, 2, 3, \\dots\\}", "X = \\text{ensayo del primer éxito}"),
        mean = "\\mu=E(X)=\\frac{1}{p}",
        variance = "\\sigma^2=Var(X)=\\frac{1-p}{p^2}",
        mgf = "M(t)=\\frac{p\\,e^t}{1-(1-p)\\,e^t}",
        mgfCondition = geoCondition(),
    )
}

object HyperGeoDist : Dist(
    "hg", "Hipergeométrica", Kind.DISCRETE,
    listOf(Param("n", "7", true), Param("N", "50", true), Param("M", "10", true)),
) {
    override val notation = "X~HG(n,N,M)"
    override fun validate(p: DoubleArray): String? {
        if (!p.all { int(it) }) return "n, N y M deben ser enteros."
        val (n, nn, m) = Triple(p[0], p[1], p[2])
        return req(nn >= 1, "N debe ser ≥ 1.")
            ?: req(n in 1.0..nn, "n debe cumplir 1 ≤ n ≤ N.")
            ?: req(m in 0.0..nn, "M debe cumplir 0 ≤ M ≤ N.")
    }
    override fun model(p: DoubleArray) = object : Discrete() {
        val n = p[0].toLong(); val nn = p[1].toLong(); val m = p[2].toLong()
        override val lo = max(0L, n - (nn - m))
        override val hi = min(n, m)
        private val lnDen = lnChoose(nn.toDouble(), n.toDouble())
        override fun pmfInt(k: Long) = if (k < lo || k > hi) 0.0 else
            exp(lnChoose(m.toDouble(), k.toDouble()) + lnChoose((nn - m).toDouble(), (n - k).toDouble()) - lnDen)
        override fun sfInt(k: Long): Double {
            if (k <= lo) return 1.0
            if (k > hi) return 0.0
            var s = 0.0
            for (i in k..hi) s += pmfInt(i)
            return min(1.0, s)
        }
        override val mean = n.toDouble() * m / nn
        override val variance = if (nn <= 1) 0.0 else
            n.toDouble() * m / nn * (1 - m.toDouble() / nn) * (nn - n) / (nn - 1)
    }
    override val formulas = Formulas(
        header = "X \\sim HG(n, N, M)",
        density = "f(x)=P(X=x)=\\frac{{M \\choose x}{N-M \\choose n-x}}{{N \\choose n}}",
        conditions = listOf(
            "N \\in \\{1, 2, 3, \\dots\\}", "M \\in \\{0, 1, \\dots, N\\}", "n \\in \\{1, 2, \\dots, N\\}",
            "\\max(0,\\, n-N+M) \\le x \\le \\min(n,\\, M)",
        ),
        mean = "\\mu=E(X)=n\\,\\frac{M}{N}",
        variance = "\\sigma^2=Var(X)=n\\,\\frac{M}{N}\\left(1-\\frac{M}{N}\\right)\\frac{N-n}{N-1}",
        mgf = "M(t)=\\sum_{x} e^{tx}\\,\\frac{{M \\choose x}{N-M \\choose n-x}}{{N \\choose n}}",
        mgfCondition = "Existe para todo §t \\in \\mathbb{R}§ (el soporte es finito). No tiene forma cerrada elemental; si §n \\le N-M§ se escribe §M(t)=\\frac{{N-M \\choose n}}{{N \\choose n}}\\;{}_2F_1(-n,\\,-M;\\,N-M-n+1;\\,e^t)§.",
    )
}

object NegBin1Dist : Dist("nb1", "Binomial negativa (I)", Kind.DISCRETE, listOf(Param("r", "3", true), Param("p", "0.4"))) {
    override val notation = "X~NB(r,p) (I)"
    override fun validate(p: DoubleArray) =
        req(int(p[0]) && p[0] >= 1, "r debe ser un entero ≥ 1.") ?: req(p[1] > 0 && p[1] <= 1, "p debe estar en (0, 1].")
    override fun model(p: DoubleArray) = nb1Model(p[0], p[1])

    /** Número de fracasos antes del r-ésimo éxito (x = 0, 1, 2, …). */
    fun nb1Model(r: Double, pr: Double) = object : Discrete() {
        override val lo = 0L
        override val hi = if (pr == 1.0) 0L else Long.MAX_VALUE
        override fun pmfInt(k: Long): Double {
            if (k < 0) return 0.0
            if (pr == 1.0) return if (k == 0L) 1.0 else 0.0
            return exp(lnChoose(k + r - 1, r - 1) + r * ln(pr) + k * kotlin.math.ln1p(-pr))
        }
        override fun cdfInt(k: Long) = if (k < 0) 0.0 else if (pr == 1.0) 1.0 else betaI(pr, r, k + 1.0)
        override fun sfInt(k: Long) = if (k <= 0) 1.0 else if (pr == 1.0) 0.0 else betaI(1 - pr, k.toDouble(), r)
        override val mean = r * (1 - pr) / pr
        override val variance = r * (1 - pr) / (pr * pr)
    }
    override val formulas = Formulas(
        header = "X \\sim NB(r, p)\\ \\text{(I)}",
        density = "f(x)=P(X=x)={x+r-1 \\choose r-1}p^r(1-p)^x",
        conditions = listOf("r \\in \\{1, 2, 3, \\dots\\}", "0 < p \\le 1", "x \\in \\{0, 1, 2, \\dots\\}", "X = \\text{fracasos antes del } r\\text{-ésimo éxito}"),
        mean = "\\mu=E(X)=\\frac{r(1-p)}{p}",
        variance = "\\sigma^2=Var(X)=\\frac{r(1-p)}{p^2}",
        mgf = "M(t)=\\left(\\frac{p}{1-(1-p)\\,e^t}\\right)^r",
        mgfCondition = geoCondition(),
    )
}

object NegBin2Dist : Dist("nb2", "Binomial negativa (II)", Kind.DISCRETE, listOf(Param("r", "3", true), Param("p", "0.4"))) {
    override val notation = "X~NB(r,p) (II)"
    override fun validate(p: DoubleArray) =
        req(int(p[0]) && p[0] >= 1, "r debe ser un entero ≥ 1.") ?: req(p[1] > 0 && p[1] <= 1, "p debe estar en (0, 1].")
    override fun model(p: DoubleArray) = nb2Model(p[0].toLong(), p[1])

    /** Ensayo en que ocurre el r-ésimo éxito (x = r, r+1, …): X = Y + r con Y ~ NB(I). */
    fun nb2Model(r: Long, pr: Double) = object : Discrete() {
        val y = NegBin1Dist.nb1Model(r.toDouble(), pr)
        override val lo = r
        override val hi = if (pr == 1.0) r else Long.MAX_VALUE
        override fun pmfInt(k: Long) = y.pmfInt(k - r)
        override fun cdfInt(k: Long) = y.cdfInt(k - r)
        override fun sfInt(k: Long) = y.sfInt(k - r)
        override val mean = r / pr
        override val variance = r * (1 - pr) / (pr * pr)
    }
    override val formulas = Formulas(
        header = "X \\sim NB(r, p)\\ \\text{(II)}",
        density = "f(x)=P(X=x)={x-1 \\choose r-1}p^r(1-p)^{x-r}",
        conditions = listOf("r \\in \\{1, 2, 3, \\dots\\}", "0 < p \\le 1", "x \\in \\{r, r+1, r+2, \\dots\\}", "X = \\text{ensayo del } r\\text{-ésimo éxito}"),
        mean = "\\mu=E(X)=\\frac{r}{p}",
        variance = "\\sigma^2=Var(X)=\\frac{r(1-p)}{p^2}",
        mgf = "M(t)=\\left(\\frac{p\\,e^t}{1-(1-p)\\,e^t}\\right)^r",
        mgfCondition = geoCondition(),
    )
}

object PoissonDist : Dist("pois", "Poisson", Kind.DISCRETE, listOf(Param("λ", "4"))) {
    override val notation = "X~Pois(λ)"
    override fun validate(p: DoubleArray) = req(p[0] > 0, "λ debe ser mayor que 0.")
    override fun model(p: DoubleArray) = object : Discrete() {
        val l = p[0]
        override val lo = 0L
        override val hi = Long.MAX_VALUE
        override fun pmfInt(k: Long) = if (k < 0) 0.0 else exp(k * ln(l) - l - lnGamma(k + 1.0))
        override fun cdfInt(k: Long) = if (k < 0) 0.0 else gammaQ(k + 1.0, l)
        override fun sfInt(k: Long) = if (k <= 0) 1.0 else gammaP(k.toDouble(), l)
        override val mean = l
        override val variance = l
    }
    override val formulas = Formulas(
        header = "X \\sim Pois(\\lambda)",
        density = "f(x)=P(X=x)=\\frac{e^{-\\lambda}\\lambda^x}{x!}",
        conditions = listOf("\\lambda > 0", "x \\in \\{0, 1, 2, \\dots\\}"),
        mean = "\\mu=E(X)=\\lambda",
        variance = "\\sigma^2=Var(X)=\\lambda",
        mgf = "M(t)=e^{\\lambda\\left(e^t-1\\right)}",
        mgfCondition = "Existe para todo §t \\in \\mathbb{R}§.",
    )
}

/** Mismo orden que el menú: continuas (alfabético) y luego discretas. */
val ALL_DISTS: List<Dist> = listOf(
    BetaDist, ChiSqDist, ExpDist, FDist, GammaDist, LogNormalDist, NormalDist, ParetoDist, TDist, WeibullDist,
    BinomialDist, Geo1Dist, Geo2Dist, HyperGeoDist, NegBin1Dist, NegBin2Dist, PoissonDist,
)

@Suppress("unused")
private fun silence() = abs(0.0)
