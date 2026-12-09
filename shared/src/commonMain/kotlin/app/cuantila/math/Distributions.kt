package app.cuantila.math

import app.cuantila.i18n.L
import app.cuantila.i18n.same
import app.cuantila.math.Special.betaI
import app.cuantila.math.Special.gammaP
import app.cuantila.math.Special.gammaQ
import app.cuantila.math.Special.lnBeta
import app.cuantila.math.Special.lnChoose
import app.cuantila.math.Special.lnGamma
import app.cuantila.math.Special.phi
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.exp
import kotlin.math.expm1
import kotlin.math.ln
import kotlin.math.ln1p
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt
import kotlin.math.tan

class Param(val symbol: String, val default: String, val integer: Boolean = false)

/** Contenido de la pantalla de fórmulas (LaTeX para MathJax; § delimita fórmulas en línea). */
class Formulas(
    val header: String,
    val density: String,
    val conditions: List<L>,
    val mean: String,
    val meanNote: L? = null,
    val variance: String,
    val varianceNote: L? = null,
    /** Función generadora de momentos; null si no existe. */
    val mgf: String?,
    /** Condición sobre t para que exista, o la nota cuando no existe. */
    val mgfCondition: L,
)

enum class Kind { CONTINUOUS, DISCRETE }

abstract class Dist(
    val id: String,
    val menuName: L,
    val kind: Kind,
    val params: List<Param>,
) {
    /** Etiqueta del selector, p. ej. "X~N(μ,σ)". */
    abstract val notation: String
    abstract val formulas: Formulas
    /** Devuelve un mensaje si los parámetros no son válidos. */
    abstract fun validate(p: DoubleArray): L?
    abstract fun model(p: DoubleArray): Model
    open val symmetricAboutZero: Boolean = false
    /** Muestra la aproximación normal con corrección por continuidad. */
    open val normalApprox: Boolean = false
    val discrete get() = kind == Kind.DISCRETE
}

private fun req(cond: Boolean, es: String, en: String): L? = if (cond) null else L(es, en)
private fun int(x: Double) = Special.isInteger(x)
private val INF = Double.POSITIVE_INFINITY
private val NAN = Double.NaN

private val ALL_T = L("Existe para todo §t \\in \\mathbb{R}§.", "Exists for all §t \\in \\mathbb{R}§.")

// ───────────────────────────── Continuas ─────────────────────────────

object BetaDist : Dist("beta", same("Beta"), Kind.CONTINUOUS, listOf(Param("α", "2"), Param("β", "3"))) {
    override val notation = "X~Beta(α,β)"
    override fun validate(p: DoubleArray) = req(p[0] > 0 && p[1] > 0, "α y β deben ser mayores que 0.", "α and β must be greater than 0.")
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
        override val skewness = 2 * (b - a) * sqrt(a + b + 1) / ((a + b + 2) * sqrt(a * b))
        override val exKurtosis = 6 * ((a - b) * (a - b) * (a + b + 1) - a * b * (a + b + 2)) / (a * b * (a + b + 2) * (a + b + 3))
    }
    override val formulas = Formulas(
        header = "X \\sim Beta(\\alpha, \\beta)",
        density = "f(x)=\\frac{\\Gamma(\\alpha+\\beta)}{\\Gamma(\\alpha)\\,\\Gamma(\\beta)}\\,x^{\\alpha-1}(1-x)^{\\beta-1}",
        conditions = listOf(same("\\alpha > 0"), same("\\beta > 0"), same("0 \\le x \\le 1")),
        mean = "\\mu=E(X)=\\frac{\\alpha}{\\alpha+\\beta}",
        variance = "\\sigma^2=Var(X)=\\frac{\\alpha\\beta}{(\\alpha+\\beta)^2(\\alpha+\\beta+1)}",
        mgf = "M(t)=1+\\sum_{k=1}^{\\infty}\\left(\\prod_{r=0}^{k-1}\\frac{\\alpha+r}{\\alpha+\\beta+r}\\right)\\frac{t^k}{k!}={}_1F_1(\\alpha;\\,\\alpha+\\beta;\\,t)",
        mgfCondition = L(
            "Existe para todo §t \\in \\mathbb{R}§. No tiene forma cerrada elemental: es la función hipergeométrica confluente §{}_1F_1§.",
            "Exists for all §t \\in \\mathbb{R}§. It has no elementary closed form: it is the confluent hypergeometric function §{}_1F_1§.",
        ),
    )
}

object CauchyDist : Dist("cauchy", same("Cauchy"), Kind.CONTINUOUS, listOf(Param("x₀", "0"), Param("γ", "1"))) {
    override val notation = "X~Cauchy(x₀,γ)"
    override fun validate(p: DoubleArray) = req(p[1] > 0, "γ debe ser mayor que 0.", "γ must be greater than 0.")
    override fun model(p: DoubleArray) = object : Continuous() {
        val x0 = p[0]; val g = p[1]
        override val lo = Double.NEGATIVE_INFINITY
        override val hi = INF
        override fun pdf(x: Double) = 1 / (PI * g * (1 + ((x - x0) / g).let { it * it }))
        // Cada cola con arctan directo, para no perder precisión
        override fun cdf(x: Double): Double = if (x == x0) 0.5 else if (x < x0) atan(g / (x0 - x)) / PI else 1 - atan(g / (x - x0)) / PI
        override fun sf(x: Double): Double = if (x == x0) 0.5 else if (x > x0) atan(g / (x - x0)) / PI else 1 - atan(g / (x0 - x)) / PI
        override fun quantile(p: Double) = if (p <= 0) lo else if (p >= 1) hi else x0 + g * tan(PI * (p - 0.5))
        override fun upperQuantile(p: Double) = if (p <= 0) hi else if (p >= 1) lo else x0 + g * tan(PI * (0.5 - p))
        override val mean = NAN
        override val variance = NAN
    }
    override val formulas = Formulas(
        header = "X \\sim Cauchy(x_0, \\gamma)",
        density = "f(x)=\\frac{1}{\\pi\\gamma\\left[1+\\left(\\frac{x-x_0}{\\gamma}\\right)^2\\right]}",
        conditions = listOf(same("-\\infty < x_0 < \\infty"), same("\\gamma > 0"), same("-\\infty < x < \\infty")),
        mean = "E(X)\\ \\text{no existe}",
        meanNote = L("§x_0§ es la mediana y la moda.", "§x_0§ is the median and the mode."),
        variance = "Var(X)\\ \\text{no existe}",
        mgf = null,
        mgfCondition = L(
            "La función generadora de momentos <b>no existe</b>: §E(e^{tX})§ diverge para todo §t \\neq 0§, y no existe ningún momento §E(X^k)§ con §k \\ge 1§. Su función característica sí existe: §\\varphi(t)=e^{ix_0t-\\gamma|t|}§.",
            "The moment generating function <b>does not exist</b>: §E(e^{tX})§ diverges for every §t \\neq 0§, and no moment §E(X^k)§ with §k \\ge 1§ exists. Its characteristic function does exist: §\\varphi(t)=e^{ix_0t-\\gamma|t|}§.",
        ),
    )
}

object ChiSqDist : Dist("chisq", L("Chi-cuadrado", "Chi-Square"), Kind.CONTINUOUS, listOf(Param("ν", "5"))) {
    override val notation = "X~χ²(ν)"
    override fun validate(p: DoubleArray) = req(p[0] > 0, "ν debe ser mayor que 0.", "ν must be greater than 0.")
    override fun model(p: DoubleArray) = GammaDist.gammaModel(p[0] / 2, 0.5)
    override val formulas = Formulas(
        header = "X \\sim \\chi^2_{(\\nu)}",
        density = "f(x)=\\frac{1}{2^{\\nu/2}\\,\\Gamma(\\nu/2)}\\,x^{\\nu/2-1}\\,e^{-x/2}",
        conditions = listOf(same("\\nu > 0"), same("x > 0")),
        mean = "\\mu=E(X)=\\nu",
        variance = "\\sigma^2=Var(X)=2\\nu",
        mgf = "M(t)=(1-2t)^{-\\nu/2}",
        mgfCondition = L("Existe para §t < \\tfrac{1}{2}§.", "Exists for §t < \\tfrac{1}{2}§."),
    )
}

object ExpDist : Dist("exp", L("Exponencial", "Exponential"), Kind.CONTINUOUS, listOf(Param("λ", "1"))) {
    override val notation = "X~Exp(λ)"
    override fun validate(p: DoubleArray) = req(p[0] > 0, "λ debe ser mayor que 0.", "λ must be greater than 0.")
    override fun model(p: DoubleArray) = object : Continuous() {
        val l = p[0]
        override val lo = 0.0
        override val hi = INF
        override fun pdf(x: Double) = if (x < 0) 0.0 else l * exp(-l * x)
        override fun cdf(x: Double) = if (x <= 0) 0.0 else -expm1(-l * x)
        override fun sf(x: Double) = if (x <= 0) 1.0 else exp(-l * x)
        override fun quantile(p: Double) = if (p >= 1) hi else -ln1p(-p) / l
        override fun upperQuantile(p: Double) = if (p <= 0) hi else if (p >= 1) 0.0 else -ln(p) / l
        override val mean = 1 / l
        override val variance = 1 / (l * l)
        override val skewness = 2.0
        override val exKurtosis = 6.0
    }
    override val formulas = Formulas(
        header = "X \\sim Exp(\\lambda)",
        density = "f(x)=\\lambda\\, e^{-\\lambda x}",
        conditions = listOf(same("\\lambda > 0"), same("x \\ge 0")),
        mean = "\\mu=E(X)=\\frac{1}{\\lambda}",
        variance = "\\sigma^2=Var(X)=\\frac{1}{\\lambda^2}",
        mgf = "M(t)=\\frac{\\lambda}{\\lambda-t}",
        mgfCondition = L("Existe para §t < \\lambda§.", "Exists for §t < \\lambda§."),
    )
}

object FDist : Dist("f", same("F"), Kind.CONTINUOUS, listOf(Param("ν₁", "5"), Param("ν₂", "10"))) {
    override val notation = "X~F(ν₁,ν₂)"
    override fun validate(p: DoubleArray) = req(p[0] > 0 && p[1] > 0, "ν₁ y ν₂ deben ser mayores que 0.", "ν₁ and ν₂ must be greater than 0.")
    override fun model(p: DoubleArray) = object : Continuous() {
        val d1 = p[0]; val d2 = p[1]
        override val lo = 0.0
        override val hi = INF
        override fun pdf(x: Double): Double {
            if (x < 0) return 0.0
            if (x == 0.0) return if (d1 < 2) INF else if (d1 == 2.0) 1.0 else 0.0
            return exp(
                (d1 / 2) * ln(d1 / d2) + (d1 / 2 - 1) * ln(x) -
                    ((d1 + d2) / 2) * ln(1 + d1 * x / d2) - lnBeta(d1 / 2, d2 / 2)
            )
        }
        override fun cdf(x: Double) = if (x <= 0) 0.0 else betaI(d1 * x / (d1 * x + d2), d1 / 2, d2 / 2)
        override fun sf(x: Double) = if (x <= 0) 1.0 else betaI(d2 / (d2 + d1 * x), d2 / 2, d1 / 2)
        override val mean = if (d2 > 2) d2 / (d2 - 2) else NAN
        override val variance = when {
            d2 > 4 -> 2 * d2 * d2 * (d1 + d2 - 2) / (d1 * (d2 - 2) * (d2 - 2) * (d2 - 4))
            d2 > 2 -> INF
            else -> NAN
        }
        override val skewness = if (d2 > 6)
            (2 * d1 + d2 - 2) * sqrt(8 * (d2 - 4)) / ((d2 - 6) * sqrt(d1 * (d1 + d2 - 2))) else NAN
        override val exKurtosis = if (d2 > 8)
            12 * (d1 * (5 * d2 - 22) * (d1 + d2 - 2) + (d2 - 4) * (d2 - 2) * (d2 - 2)) /
                (d1 * (d2 - 6) * (d2 - 8) * (d1 + d2 - 2)) else NAN
    }
    override val formulas = Formulas(
        header = "X \\sim F_{(\\nu_1,\\,\\nu_2)}",
        density = "f(x)=\\frac{\\Gamma\\left(\\frac{\\nu_1+\\nu_2}{2}\\right)}{\\Gamma\\left(\\frac{\\nu_1}{2}\\right)\\Gamma\\left(\\frac{\\nu_2}{2}\\right)}\\left(\\frac{\\nu_1}{\\nu_2}\\right)^{\\nu_1/2}x^{\\nu_1/2-1}\\left(1+\\frac{\\nu_1}{\\nu_2}x\\right)^{-\\frac{\\nu_1+\\nu_2}{2}}",
        conditions = listOf(same("\\nu_1 > 0"), same("\\nu_2 > 0"), same("x > 0")),
        mean = "\\mu=E(X)=\\frac{\\nu_2}{\\nu_2-2}",
        meanNote = L("para §\\nu_2 > 2§", "for §\\nu_2 > 2§"),
        variance = "\\sigma^2=Var(X)=\\frac{2\\nu_2^2(\\nu_1+\\nu_2-2)}{\\nu_1(\\nu_2-2)^2(\\nu_2-4)}",
        varianceNote = L("para §\\nu_2 > 4§", "for §\\nu_2 > 4§"),
        mgf = null,
        mgfCondition = L(
            "La función generadora de momentos <b>no existe</b>: §E(e^{tX})§ diverge para todo §t>0§. Solo existen los momentos §E(X^k)§ con §k < \\nu_2/2§.",
            "The moment generating function <b>does not exist</b>: §E(e^{tX})§ diverges for every §t>0§. Only the moments §E(X^k)§ with §k < \\nu_2/2§ exist.",
        ),
    )
}

object GammaDist : Dist("gamma", same("Gamma"), Kind.CONTINUOUS, listOf(Param("α", "2"), Param("β", "1"))) {
    override val notation = "X~Gamma(α,β)"
    override fun validate(p: DoubleArray) = req(p[0] > 0 && p[1] > 0, "α y β deben ser mayores que 0.", "α and β must be greater than 0.")
    override fun model(p: DoubleArray) = gammaModel(p[0], p[1])
    fun gammaModel(a: Double, b: Double) = object : Continuous() {
        override val lo = 0.0
        override val hi = INF
        override fun pdf(x: Double): Double {
            if (x < 0) return 0.0
            if (x == 0.0) return if (a < 1) INF else if (a == 1.0) b else 0.0
            return exp(a * ln(b) + (a - 1) * ln(x) - b * x - lnGamma(a))
        }
        override fun cdf(x: Double) = gammaP(a, b * x)
        override fun sf(x: Double) = gammaQ(a, b * x)
        override val mean = a / b
        override val variance = a / (b * b)
        override val skewness = 2 / sqrt(a)
        override val exKurtosis = 6 / a
    }
    override val formulas = Formulas(
        header = "X \\sim Gamma(\\alpha, \\beta)",
        density = "f(x)=\\frac{\\beta^\\alpha}{\\Gamma(\\alpha)}\\,x^{\\alpha-1}e^{-\\beta x}",
        conditions = listOf(same("\\alpha > 0"), same("\\beta > 0"), same("x > 0")),
        mean = "\\mu=E(X)=\\frac{\\alpha}{\\beta}",
        variance = "\\sigma^2=Var(X)=\\frac{\\alpha}{\\beta^2}",
        mgf = "M(t)=\\left(\\frac{\\beta}{\\beta-t}\\right)^{\\alpha}",
        mgfCondition = L("Existe para §t < \\beta§.", "Exists for §t < \\beta§."),
    )
}

object LogNormalDist : Dist("lognormal", L("Log-normal", "Log-Normal"), Kind.CONTINUOUS, listOf(Param("μ", "0"), Param("σ", "1"))) {
    override val notation = "X~LogN(μ,σ)"
    override fun validate(p: DoubleArray) = req(p[1] > 0, "σ debe ser mayor que 0.", "σ must be greater than 0.")
    override fun model(p: DoubleArray) = object : Continuous() {
        val m = p[0]; val s = p[1]
        override val lo = 0.0
        override val hi = INF
        override fun pdf(x: Double) = if (x <= 0) 0.0 else
            exp(-(ln(x) - m).let { it * it } / (2 * s * s)) / (x * s * sqrt(2 * PI))
        override fun cdf(x: Double) = if (x <= 0) 0.0 else phi((ln(x) - m) / s)
        override fun sf(x: Double) = if (x <= 0) 1.0 else phi(-(ln(x) - m) / s)
        override val mean = exp(m + s * s / 2)
        override val variance = expm1(s * s) * exp(2 * m + s * s)
        override val skewness = (exp(s * s) + 2) * sqrt(expm1(s * s))
        override val exKurtosis = exp(4 * s * s) + 2 * exp(3 * s * s) + 3 * exp(2 * s * s) - 6
    }
    override val formulas = Formulas(
        header = "X \\sim LogN(\\mu, \\sigma)",
        density = "f(x)=\\frac{1}{x\\,\\sigma\\sqrt{2\\pi}}\\,e^{-\\frac{(\\ln x-\\mu)^2}{2\\sigma^2}}",
        conditions = listOf(same("-\\infty < \\mu < \\infty"), same("\\sigma > 0"), same("x > 0")),
        mean = "\\mu_X=E(X)=e^{\\mu+\\sigma^2/2}",
        variance = "\\sigma_X^2=Var(X)=\\left(e^{\\sigma^2}-1\\right)e^{2\\mu+\\sigma^2}",
        mgf = null,
        mgfCondition = L(
            "La función generadora de momentos <b>no existe</b>: §E(e^{tX})=\\infty§ para todo §t>0§. Aun así existen todos los momentos: §E(X^k)=e^{k\\mu+k^2\\sigma^2/2}§.",
            "The moment generating function <b>does not exist</b>: §E(e^{tX})=\\infty§ for every §t>0§. Even so, all moments exist: §E(X^k)=e^{k\\mu+k^2\\sigma^2/2}§.",
        ),
    )
}

object NormalDist : Dist("normal", same("Normal"), Kind.CONTINUOUS, listOf(Param("μ", "0"), Param("σ", "1"))) {
    override val notation = "X~N(μ,σ)"
    override fun validate(p: DoubleArray) = req(p[1] > 0, "σ debe ser mayor que 0.", "σ must be greater than 0.")
    override fun model(p: DoubleArray) = normalModel(p[0], p[1])
    fun normalModel(m: Double, s: Double) = object : Continuous() {
        override val lo = Double.NEGATIVE_INFINITY
        override val hi = INF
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
        override val skewness = 0.0
        override val exKurtosis = 0.0
    }
    override val formulas = Formulas(
        header = "X \\sim N(\\mu, \\sigma)",
        density = "f(x)=\\frac{1}{\\sqrt{2\\pi\\sigma^2}}\\,e^{-\\frac{1}{2}\\left(\\frac{x-\\mu}{\\sigma}\\right)^2}",
        conditions = listOf(same("-\\infty < \\mu < \\infty"), same("\\sigma > 0"), same("-\\infty < x < \\infty")),
        mean = "\\mu=E(X)",
        variance = "\\sigma^2=Var(X)",
        mgf = "M(t)=e^{\\mu t+\\frac{1}{2}\\sigma^2t^2}",
        mgfCondition = ALL_T,
    )
}

object ParetoDist : Dist("pareto", L("Pareto (tipo I)", "Pareto (Type I)"), Kind.CONTINUOUS, listOf(Param("m", "1"), Param("α", "3"))) {
    override val notation = "X~Pareto(m,α)"
    override fun validate(p: DoubleArray) = req(p[0] > 0 && p[1] > 0, "m y α deben ser mayores que 0.", "m and α must be greater than 0.")
    override fun model(p: DoubleArray) = object : Continuous() {
        val xm = p[0]; val a = p[1]
        override val lo = xm
        override val hi = INF
        override fun pdf(x: Double) = if (x < xm) 0.0 else a * xm.pow(a) / x.pow(a + 1)
        override fun cdf(x: Double) = if (x <= xm) 0.0 else -expm1(a * ln(xm / x))
        override fun sf(x: Double) = if (x <= xm) 1.0 else (xm / x).pow(a)
        override fun quantile(p: Double) = if (p >= 1) hi else xm / (1 - p).pow(1 / a)
        override fun upperQuantile(p: Double) = if (p <= 0) hi else if (p >= 1) xm else xm / p.pow(1 / a)
        override val mean = if (a > 1) a * xm / (a - 1) else INF
        override val variance = if (a > 2) xm * xm * a / ((a - 1) * (a - 1) * (a - 2)) else INF
        override val skewness = if (a > 3) 2 * (1 + a) / (a - 3) * sqrt((a - 2) / a) else NAN
        override val exKurtosis = if (a > 4) 6 * (a * a * a + a * a - 6 * a - 2) / (a * (a - 3) * (a - 4)) else NAN
    }
    override val formulas = Formulas(
        header = "X \\sim Pareto(m, \\alpha)",
        density = "f(x)=\\frac{\\alpha\\, m^\\alpha}{x^{\\alpha+1}}",
        conditions = listOf(same("m > 0"), same("\\alpha > 0"), same("x \\ge m")),
        mean = "\\mu=E(X)=\\frac{\\alpha\\, m}{\\alpha-1}",
        meanNote = L("para §\\alpha > 1§", "for §\\alpha > 1§"),
        variance = "\\sigma^2=Var(X)=\\frac{m^2\\alpha}{(\\alpha-1)^2(\\alpha-2)}",
        varianceNote = L("para §\\alpha > 2§", "for §\\alpha > 2§"),
        mgf = null,
        mgfCondition = L(
            "La función generadora de momentos <b>no existe</b>: §E(e^{tX})§ diverge para todo §t>0§. Solo existen los momentos §E(X^k)§ con §k < \\alpha§.",
            "The moment generating function <b>does not exist</b>: §E(e^{tX})§ diverges for every §t>0§. Only the moments §E(X^k)§ with §k < \\alpha§ exist.",
        ),
    )
}

object TDist : Dist("t", L("t de Student", "Student's t"), Kind.CONTINUOUS, listOf(Param("ν", "5"))) {
    override val notation = "X~t(ν)"
    override val symmetricAboutZero = true
    override fun validate(p: DoubleArray) = req(p[0] > 0, "ν debe ser mayor que 0.", "ν must be greater than 0.")
    override fun model(p: DoubleArray) = object : Continuous() {
        val v = p[0]
        override val lo = Double.NEGATIVE_INFINITY
        override val hi = INF
        override fun pdf(x: Double) = exp(
            lnGamma((v + 1) / 2) - lnGamma(v / 2) - 0.5 * ln(v * PI) - ((v + 1) / 2) * ln(1 + x * x / v)
        )
        // P(X ≥ |x|); cerca de 0 se usa la forma complementaria para no perder precisión
        private fun tail(x: Double) = if (x * x < v) 0.5 * (1 - betaI(x * x / (v + x * x), 0.5, v / 2))
        else 0.5 * betaI(v / (v + x * x), v / 2, 0.5)
        override fun cdf(x: Double) = if (x < 0) tail(x) else 1 - tail(x)
        override fun sf(x: Double) = if (x > 0) tail(x) else 1 - tail(x)
        override val mean = if (v > 1) 0.0 else NAN
        override val variance = when {
            v > 2 -> v / (v - 2)
            v > 1 -> INF
            else -> NAN
        }
        override val skewness = if (v > 3) 0.0 else NAN
        override val exKurtosis = when {
            v > 4 -> 6 / (v - 4)
            v > 2 -> INF
            else -> NAN
        }
    }
    override val formulas = Formulas(
        header = "X \\sim t_{(\\nu)}",
        density = "f(x)=\\frac{\\Gamma\\left(\\frac{\\nu+1}{2}\\right)}{\\sqrt{\\nu\\pi}\\;\\Gamma\\left(\\frac{\\nu}{2}\\right)}\\left(1+\\frac{x^2}{\\nu}\\right)^{-\\frac{\\nu+1}{2}}",
        conditions = listOf(same("\\nu > 0"), same("-\\infty < x < \\infty")),
        mean = "\\mu=E(X)=0",
        meanNote = L("para §\\nu > 1§", "for §\\nu > 1§"),
        variance = "\\sigma^2=Var(X)=\\frac{\\nu}{\\nu-2}",
        varianceNote = L("para §\\nu > 2§", "for §\\nu > 2§"),
        mgf = null,
        mgfCondition = L(
            "La función generadora de momentos <b>no existe</b>: §E(e^{tX})§ diverge para todo §t \\neq 0§. Solo existen los momentos §E(X^k)§ con §k < \\nu§.",
            "The moment generating function <b>does not exist</b>: §E(e^{tX})§ diverges for every §t \\neq 0§. Only the moments §E(X^k)§ with §k < \\nu§ exist.",
        ),
    )
}

object UniformDist : Dist("unif", L("Uniforme", "Uniform"), Kind.CONTINUOUS, listOf(Param("a", "0"), Param("b", "1"))) {
    override val notation = "X~U(a,b)"
    override fun validate(p: DoubleArray) = req(p[0] < p[1], "Debe cumplirse a < b.", "It must hold that a < b.")
    override fun model(p: DoubleArray) = object : Continuous() {
        val a = p[0]; val b = p[1]
        override val lo = a
        override val hi = b
        override fun pdf(x: Double) = if (x < a || x > b) 0.0 else 1 / (b - a)
        override fun cdf(x: Double) = ((x - a) / (b - a)).coerceIn(0.0, 1.0)
        override fun sf(x: Double) = ((b - x) / (b - a)).coerceIn(0.0, 1.0)
        override fun quantile(p: Double) = a + p.coerceIn(0.0, 1.0) * (b - a)
        override fun upperQuantile(p: Double) = b - p.coerceIn(0.0, 1.0) * (b - a)
        override val mean = (a + b) / 2
        override val variance = (b - a) * (b - a) / 12
        override val skewness = 0.0
        override val exKurtosis = -1.2
    }
    override val formulas = Formulas(
        header = "X \\sim U(a, b)",
        density = "f(x)=\\frac{1}{b-a}",
        conditions = listOf(same("-\\infty < a < b < \\infty"), same("a \\le x \\le b")),
        mean = "\\mu=E(X)=\\frac{a+b}{2}",
        variance = "\\sigma^2=Var(X)=\\frac{(b-a)^2}{12}",
        mgf = "M(t)=\\begin{cases}\\dfrac{e^{tb}-e^{ta}}{t\\,(b-a)} & t \\neq 0\\\\[4pt] 1 & t = 0\\end{cases}",
        mgfCondition = ALL_T,
    )
}

object WeibullDist : Dist("weibull", same("Weibull"), Kind.CONTINUOUS, listOf(Param("α", "2"), Param("β", "1"))) {
    override val notation = "X~Weibull(α,β)"
    override fun validate(p: DoubleArray) = req(p[0] > 0 && p[1] > 0, "α y β deben ser mayores que 0.", "α and β must be greater than 0.")
    override fun model(p: DoubleArray) = object : Continuous() {
        val k = p[0]; val l = p[1]
        private fun g(i: Int) = Special.gamma(1 + i / k)
        override val lo = 0.0
        override val hi = INF
        override fun pdf(x: Double): Double {
            if (x < 0) return 0.0
            if (x == 0.0) return if (k < 1) INF else if (k == 1.0) 1 / l else 0.0
            return (k / l) * (x / l).pow(k - 1) * exp(-(x / l).pow(k))
        }
        override fun cdf(x: Double) = if (x <= 0) 0.0 else -expm1(-(x / l).pow(k))
        override fun sf(x: Double) = if (x <= 0) 1.0 else exp(-(x / l).pow(k))
        override fun quantile(p: Double) = if (p >= 1) hi else l * (-ln1p(-p)).pow(1 / k)
        override fun upperQuantile(p: Double) = if (p <= 0) hi else if (p >= 1) 0.0 else l * (-ln(p)).pow(1 / k)
        override val mean = l * g(1)
        override val variance = l * l * (g(2) - g(1) * g(1))
        override val skewness = (g(3) - 3 * g(1) * g(2) + 2 * g(1).pow(3)) / (g(2) - g(1) * g(1)).pow(1.5)
        override val exKurtosis = (g(4) - 4 * g(1) * g(3) + 6 * g(1) * g(1) * g(2) - 3 * g(1).pow(4)) /
            (g(2) - g(1) * g(1)).pow(2) - 3
    }
    override val formulas = Formulas(
        header = "X \\sim Weibull(\\alpha, \\beta)",
        density = "f(x)=\\frac{\\alpha}{\\beta}\\left(\\frac{x}{\\beta}\\right)^{\\alpha-1}e^{-(x/\\beta)^\\alpha}",
        conditions = listOf(same("\\alpha > 0"), same("\\beta > 0"), same("x \\ge 0")),
        mean = "\\mu=E(X)=\\beta\\,\\Gamma\\left(1+\\frac{1}{\\alpha}\\right)",
        variance = "\\sigma^2=Var(X)=\\beta^2\\left[\\Gamma\\left(1+\\frac{2}{\\alpha}\\right)-\\Gamma^2\\left(1+\\frac{1}{\\alpha}\\right)\\right]",
        mgf = "M(t)=\\sum_{n=0}^{\\infty}\\frac{t^n\\beta^n}{n!}\\,\\Gamma\\left(1+\\frac{n}{\\alpha}\\right)",
        mgfCondition = L(
            "Si §\\alpha > 1§ existe para todo §t§; si §\\alpha = 1§ (exponencial) existe para §t < 1/\\beta§ y vale §\\frac{1}{1-\\beta t}§. Si §\\alpha < 1§ <b>no existe</b> para §t>0§. No tiene forma cerrada elemental.",
            "If §\\alpha > 1§ it exists for all §t§; if §\\alpha = 1§ (exponential) it exists for §t < 1/\\beta§ and equals §\\frac{1}{1-\\beta t}§. If §\\alpha < 1§ it <b>does not exist</b> for §t>0§. It has no elementary closed form.",
        ),
    )
}

// ───────────────────────────── Discretas ─────────────────────────────

object BernoulliDist : Dist("bern", same("Bernoulli"), Kind.DISCRETE, listOf(Param("p", "0.5"))) {
    override val notation = "X~Bern(p)"
    override fun validate(p: DoubleArray) = req(p[0] in 0.0..1.0, "p debe estar entre 0 y 1.", "p must be between 0 and 1.")
    override fun model(p: DoubleArray) = BinomialDist.binomModel(1L, p[0])
    override val formulas = Formulas(
        header = "X \\sim Bern(p)",
        density = "f(x)=P(X=x)=p^x(1-p)^{1-x}",
        conditions = listOf(same("0 \\le p \\le 1"), same("x \\in \\{0, 1\\}")),
        mean = "\\mu=E(X)=p",
        variance = "\\sigma^2=Var(X)=p(1-p)",
        mgf = "M(t)=1-p+p\\,e^t",
        mgfCondition = ALL_T,
    )
}

object BinomialDist : Dist("binom", same("Binomial"), Kind.DISCRETE, listOf(Param("n", "10", true), Param("p", "0.5"))) {
    override val notation = "X~Bin(n,p)"
    override val normalApprox = true
    override fun validate(p: DoubleArray) =
        req(int(p[0]) && p[0] >= 1, "n debe ser un entero ≥ 1.", "n must be an integer ≥ 1.")
            ?: req(p[1] in 0.0..1.0, "p debe estar entre 0 y 1.", "p must be between 0 and 1.")
    override fun model(p: DoubleArray) = binomModel(p[0].toLong(), p[1])
    fun binomModel(n: Long, pr: Double) = object : Discrete() {
        override val lo = 0L
        override val hi = n
        override fun pmfInt(k: Long): Double {
            if (k < 0 || k > n) return 0.0
            if (pr == 0.0) return if (k == 0L) 1.0 else 0.0
            if (pr == 1.0) return if (k == n) 1.0 else 0.0
            return exp(lnChoose(n.toDouble(), k.toDouble()) + k * ln(pr) + (n - k) * ln1p(-pr))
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
        val q = 1 - pr
        override val mean = n * pr
        override val variance = n * pr * q
        override val skewness = if (pr * q > 0) (q - pr) / sqrt(n * pr * q) else NAN
        override val exKurtosis = if (pr * q > 0) (1 - 6 * pr * q) / (n * pr * q) else NAN
    }
    override val formulas = Formulas(
        header = "X \\sim Bin(n, p)",
        density = "f(x)=P(X=x)={n \\choose x}p^x(1-p)^{n-x}",
        conditions = listOf(same("n \\in \\{1, 2, 3, \\dots\\}"), same("0 \\le p \\le 1"), same("x \\in \\{0, 1, \\dots, n\\}")),
        mean = "\\mu=E(X)=np",
        variance = "\\sigma^2=Var(X)=np(1-p)",
        mgf = "M(t)=\\left(1-p+p\\,e^t\\right)^n",
        mgfCondition = ALL_T,
    )
}

private val GEO_COND = L("Existe para §t < -\\ln(1-p)§.", "Exists for §t < -\\ln(1-p)§.")

private fun nbSkew(r: Double, p: Double) = (2 - p) / sqrt(r * (1 - p))
private fun nbKurt(r: Double, p: Double) = 6 / r + p * p / (r * (1 - p))

object Geo1Dist : Dist("geo1", L("Geométrica (I)", "Geometric (I)"), Kind.DISCRETE, listOf(Param("p", "0.3"))) {
    override val notation = "X~Geo(p) (I)"
    override fun validate(p: DoubleArray) = req(p[0] > 0 && p[0] <= 1, "p debe estar en (0, 1].", "p must be in (0, 1].")
    override fun model(p: DoubleArray) = NegBin1Dist.nb1Model(1.0, p[0])
    override val formulas = Formulas(
        header = "X \\sim Geo(p)\\ \\text{(I)}",
        density = "f(x)=P(X=x)=p\\,(1-p)^x",
        conditions = listOf(
            same("0 < p \\le 1"), same("x \\in \\{0, 1, 2, \\dots\\}"),
            L("X = \\text{fracasos antes del primer éxito}", "X = \\text{failures before the first success}"),
        ),
        mean = "\\mu=E(X)=\\frac{1-p}{p}",
        variance = "\\sigma^2=Var(X)=\\frac{1-p}{p^2}",
        mgf = "M(t)=\\frac{p}{1-(1-p)\\,e^t}",
        mgfCondition = GEO_COND,
    )
}

object Geo2Dist : Dist("geo2", L("Geométrica (II)", "Geometric (II)"), Kind.DISCRETE, listOf(Param("p", "0.3"))) {
    override val notation = "X~Geo(p) (II)"
    override fun validate(p: DoubleArray) = req(p[0] > 0 && p[0] <= 1, "p debe estar en (0, 1].", "p must be in (0, 1].")
    override fun model(p: DoubleArray) = NegBin2Dist.nb2Model(1L, p[0])
    override val formulas = Formulas(
        header = "X \\sim Geo(p)\\ \\text{(II)}",
        density = "f(x)=P(X=x)=p\\,(1-p)^{x-1}",
        conditions = listOf(
            same("0 < p \\le 1"), same("x \\in \\{1, 2, 3, \\dots\\}"),
            L("X = \\text{ensayo del primer éxito}", "X = \\text{trial of the first success}"),
        ),
        mean = "\\mu=E(X)=\\frac{1}{p}",
        variance = "\\sigma^2=Var(X)=\\frac{1-p}{p^2}",
        mgf = "M(t)=\\frac{p\\,e^t}{1-(1-p)\\,e^t}",
        mgfCondition = GEO_COND,
    )
}

object HyperGeoDist : Dist(
    "hg", L("Hipergeométrica", "Hypergeometric"), Kind.DISCRETE,
    listOf(Param("n", "7", true), Param("N", "50", true), Param("M", "10", true)),
) {
    override val notation = "X~HG(n,N,M)"
    override fun validate(p: DoubleArray): L? {
        if (!p.all { int(it) }) return L("n, N y M deben ser enteros.", "n, N and M must be integers.")
        val (n, nn, m) = Triple(p[0], p[1], p[2])
        return req(nn >= 1, "N debe ser ≥ 1.", "N must be ≥ 1.")
            ?: req(n in 1.0..nn, "n debe cumplir 1 ≤ n ≤ N.", "n must satisfy 1 ≤ n ≤ N.")
            ?: req(m in 0.0..nn, "M debe cumplir 0 ≤ M ≤ N.", "M must satisfy 0 ≤ M ≤ N.")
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
        private val nd = n.toDouble(); private val nN = nn.toDouble(); private val md = m.toDouble()
        override val mean = nd * md / nN
        override val variance = if (nn <= 1) 0.0 else nd * md / nN * (1 - md / nN) * (nN - nd) / (nN - 1)
        override val skewness = if (variance > 0 && nn > 2)
            (nN - 2 * md) * sqrt(nN - 1) * (nN - 2 * nd) / (sqrt(nd * md * (nN - md) * (nN - nd)) * (nN - 2)) else NAN
        override val exKurtosis = if (variance > 0 && nn > 3)
            ((nN - 1) * nN * nN * (nN * (nN + 1) - 6 * md * (nN - md) - 6 * nd * (nN - nd)) +
                6 * nd * md * (nN - md) * (nN - nd) * (5 * nN - 6)) /
                (nd * md * (nN - md) * (nN - nd) * (nN - 2) * (nN - 3)) else NAN
    }
    override val formulas = Formulas(
        header = "X \\sim HG(n, N, M)",
        density = "f(x)=P(X=x)=\\frac{{M \\choose x}{N-M \\choose n-x}}{{N \\choose n}}",
        conditions = listOf(
            same("N \\in \\{1, 2, 3, \\dots\\}"), same("M \\in \\{0, 1, \\dots, N\\}"), same("n \\in \\{1, 2, \\dots, N\\}"),
            same("\\max(0,\\, n-N+M) \\le x \\le \\min(n,\\, M)"),
        ),
        mean = "\\mu=E(X)=n\\,\\frac{M}{N}",
        variance = "\\sigma^2=Var(X)=n\\,\\frac{M}{N}\\left(1-\\frac{M}{N}\\right)\\frac{N-n}{N-1}",
        mgf = "M(t)=\\sum_{x} e^{tx}\\,\\frac{{M \\choose x}{N-M \\choose n-x}}{{N \\choose n}}",
        mgfCondition = L(
            "Existe para todo §t \\in \\mathbb{R}§ (el soporte es finito). No tiene forma cerrada elemental; si §n \\le N-M§ se escribe §M(t)=\\frac{{N-M \\choose n}}{{N \\choose n}}\\;{}_2F_1(-n,\\,-M;\\,N-M-n+1;\\,e^t)§.",
            "Exists for all §t \\in \\mathbb{R}§ (the support is finite). It has no elementary closed form; if §n \\le N-M§ it can be written §M(t)=\\frac{{N-M \\choose n}}{{N \\choose n}}\\;{}_2F_1(-n,\\,-M;\\,N-M-n+1;\\,e^t)§.",
        ),
    )
}

object NegBin1Dist : Dist("nb1", L("Binomial negativa (I)", "Negative Binomial (I)"), Kind.DISCRETE, listOf(Param("r", "3", true), Param("p", "0.4"))) {
    override val notation = "X~NB(r,p) (I)"
    override fun validate(p: DoubleArray) =
        req(int(p[0]) && p[0] >= 1, "r debe ser un entero ≥ 1.", "r must be an integer ≥ 1.")
            ?: req(p[1] > 0 && p[1] <= 1, "p debe estar en (0, 1].", "p must be in (0, 1].")
    override fun model(p: DoubleArray) = nb1Model(p[0], p[1])

    /** Número de fracasos antes del r-ésimo éxito (x = 0, 1, 2, …). */
    fun nb1Model(r: Double, pr: Double) = object : Discrete() {
        override val lo = 0L
        override val hi = if (pr == 1.0) 0L else Long.MAX_VALUE
        override fun pmfInt(k: Long): Double {
            if (k < 0) return 0.0
            if (pr == 1.0) return if (k == 0L) 1.0 else 0.0
            return exp(lnChoose(k + r - 1, r - 1) + r * ln(pr) + k * ln1p(-pr))
        }
        override fun cdfInt(k: Long) = if (k < 0) 0.0 else if (pr == 1.0) 1.0 else betaI(pr, r, k + 1.0)
        override fun sfInt(k: Long) = if (k <= 0) 1.0 else if (pr == 1.0) 0.0 else betaI(1 - pr, k.toDouble(), r)
        override val mean = r * (1 - pr) / pr
        override val variance = r * (1 - pr) / (pr * pr)
        override val skewness = if (pr < 1) nbSkew(r, pr) else NAN
        override val exKurtosis = if (pr < 1) nbKurt(r, pr) else NAN
    }
    override val formulas = Formulas(
        header = "X \\sim NB(r, p)\\ \\text{(I)}",
        density = "f(x)=P(X=x)={x+r-1 \\choose r-1}p^r(1-p)^x",
        conditions = listOf(
            same("r \\in \\{1, 2, 3, \\dots\\}"), same("0 < p \\le 1"), same("x \\in \\{0, 1, 2, \\dots\\}"),
            L("X = \\text{fracasos antes del } r\\text{-ésimo éxito}", "X = \\text{failures before the } r\\text{-th success}"),
        ),
        mean = "\\mu=E(X)=\\frac{r(1-p)}{p}",
        variance = "\\sigma^2=Var(X)=\\frac{r(1-p)}{p^2}",
        mgf = "M(t)=\\left(\\frac{p}{1-(1-p)\\,e^t}\\right)^r",
        mgfCondition = GEO_COND,
    )
}

object NegBin2Dist : Dist("nb2", L("Binomial negativa (II)", "Negative Binomial (II)"), Kind.DISCRETE, listOf(Param("r", "3", true), Param("p", "0.4"))) {
    override val notation = "X~NB(r,p) (II)"
    override fun validate(p: DoubleArray) =
        req(int(p[0]) && p[0] >= 1, "r debe ser un entero ≥ 1.", "r must be an integer ≥ 1.")
            ?: req(p[1] > 0 && p[1] <= 1, "p debe estar en (0, 1].", "p must be in (0, 1].")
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
        override val skewness = y.skewness
        override val exKurtosis = y.exKurtosis
    }
    override val formulas = Formulas(
        header = "X \\sim NB(r, p)\\ \\text{(II)}",
        density = "f(x)=P(X=x)={x-1 \\choose r-1}p^r(1-p)^{x-r}",
        conditions = listOf(
            same("r \\in \\{1, 2, 3, \\dots\\}"), same("0 < p \\le 1"), same("x \\in \\{r, r+1, r+2, \\dots\\}"),
            L("X = \\text{ensayo del } r\\text{-ésimo éxito}", "X = \\text{trial of the } r\\text{-th success}"),
        ),
        mean = "\\mu=E(X)=\\frac{r}{p}",
        variance = "\\sigma^2=Var(X)=\\frac{r(1-p)}{p^2}",
        mgf = "M(t)=\\left(\\frac{p\\,e^t}{1-(1-p)\\,e^t}\\right)^r",
        mgfCondition = GEO_COND,
    )
}

object PoissonDist : Dist("pois", same("Poisson"), Kind.DISCRETE, listOf(Param("λ", "4"))) {
    override val notation = "X~Pois(λ)"
    override val normalApprox = true
    override fun validate(p: DoubleArray) = req(p[0] > 0, "λ debe ser mayor que 0.", "λ must be greater than 0.")
    override fun model(p: DoubleArray) = object : Discrete() {
        val l = p[0]
        override val lo = 0L
        override val hi = Long.MAX_VALUE
        override fun pmfInt(k: Long) = if (k < 0) 0.0 else exp(k * ln(l) - l - lnGamma(k + 1.0))
        override fun cdfInt(k: Long) = if (k < 0) 0.0 else gammaQ(k + 1.0, l)
        override fun sfInt(k: Long) = if (k <= 0) 1.0 else gammaP(k.toDouble(), l)
        override val mean = l
        override val variance = l
        override val skewness = 1 / sqrt(l)
        override val exKurtosis = 1 / l
    }
    override val formulas = Formulas(
        header = "X \\sim Pois(\\lambda)",
        density = "f(x)=P(X=x)=\\frac{e^{-\\lambda}\\lambda^x}{x!}",
        conditions = listOf(same("\\lambda > 0"), same("x \\in \\{0, 1, 2, \\dots\\}")),
        mean = "\\mu=E(X)=\\lambda",
        variance = "\\sigma^2=Var(X)=\\lambda",
        mgf = "M(t)=e^{\\lambda\\left(e^t-1\\right)}",
        mgfCondition = ALL_T,
    )
}

object DUniformDist : Dist("dunif", L("Uniforme discreta", "Discrete Uniform"), Kind.DISCRETE, listOf(Param("a", "1", true), Param("b", "6", true))) {
    override val notation = "X~U{a,…,b}"
    override fun validate(p: DoubleArray) =
        req(int(p[0]) && int(p[1]), "a y b deben ser enteros.", "a and b must be integers.")
            ?: req(p[0] <= p[1], "Debe cumplirse a ≤ b.", "It must hold that a ≤ b.")
    override fun model(p: DoubleArray) = object : Discrete() {
        val a = p[0].toLong(); val b = p[1].toLong()
        val n = (b - a + 1).toDouble()
        override val lo = a
        override val hi = b
        override fun pmfInt(k: Long) = if (k < a || k > b) 0.0 else 1 / n
        override fun cdfInt(k: Long) = if (k < a) 0.0 else if (k >= b) 1.0 else (k - a + 1) / n
        override fun sfInt(k: Long) = if (k <= a) 1.0 else if (k > b) 0.0 else (b - k + 1) / n
        override val mean = (a + b) / 2.0
        override val variance = (n * n - 1) / 12
        override val skewness = if (n > 1) 0.0 else NAN
        override val exKurtosis = if (n > 1) -6 * (n * n + 1) / (5 * (n * n - 1)) else NAN
    }
    override val formulas = Formulas(
        header = "X \\sim U\\{a, \\dots, b\\}",
        density = "f(x)=P(X=x)=\\frac{1}{n},\\qquad n=b-a+1",
        conditions = listOf(same("a, b \\in \\mathbb{Z},\\ a \\le b"), same("x \\in \\{a, a+1, \\dots, b\\}")),
        mean = "\\mu=E(X)=\\frac{a+b}{2}",
        variance = "\\sigma^2=Var(X)=\\frac{n^2-1}{12}",
        mgf = "M(t)=\\begin{cases}\\dfrac{e^{at}-e^{(b+1)t}}{n\\,(1-e^t)} & t \\neq 0\\\\[4pt] 1 & t = 0\\end{cases}",
        mgfCondition = ALL_T,
    )
}

/** Mismo orden que el menú: continuas y luego discretas, alfabético. */
val ALL_DISTS: List<Dist> = listOf(
    BetaDist, CauchyDist, ChiSqDist, ExpDist, FDist, GammaDist, LogNormalDist, NormalDist, ParetoDist, TDist,
    UniformDist, WeibullDist,
    BernoulliDist, BinomialDist, Geo1Dist, Geo2Dist, HyperGeoDist, NegBin1Dist, NegBin2Dist, PoissonDist, DUniformDist,
)

