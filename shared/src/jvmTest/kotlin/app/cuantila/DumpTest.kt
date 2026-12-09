package app.cuantila

import app.cuantila.math.ALL_DISTS
import app.cuantila.math.Continuous
import app.cuantila.math.Discrete
import java.io.File
import kotlin.test.Test

/** Escribe valores calculados para compararlos con SciPy (tools/verificar.py). */
class DumpTest {
    private val cases = mapOf(
        "beta" to listOf(doubleArrayOf(2.0, 3.0), doubleArrayOf(0.5, 0.5)),
        "cauchy" to listOf(doubleArrayOf(0.0, 1.0), doubleArrayOf(3.0, 0.5)),
        "unif" to listOf(doubleArrayOf(0.0, 1.0), doubleArrayOf(-2.0, 5.0)),
        "bern" to listOf(doubleArrayOf(0.3)),
        "dunif" to listOf(doubleArrayOf(1.0, 6.0), doubleArrayOf(-3.0, 10.0)),
        "chisq" to listOf(doubleArrayOf(5.0), doubleArrayOf(1.0)),
        "exp" to listOf(doubleArrayOf(1.0), doubleArrayOf(0.2)),
        "f" to listOf(doubleArrayOf(5.0, 10.0), doubleArrayOf(1.0, 3.0), doubleArrayOf(4.0, 12.0)),
        "gamma" to listOf(doubleArrayOf(2.0, 1.0), doubleArrayOf(0.5, 3.0)),
        "lognormal" to listOf(doubleArrayOf(0.0, 1.0), doubleArrayOf(1.0, 0.5)),
        "normal" to listOf(doubleArrayOf(0.0, 1.0), doubleArrayOf(10.0, 3.0)),
        "pareto" to listOf(doubleArrayOf(1.0, 3.0), doubleArrayOf(2.0, 1.5), doubleArrayOf(1.0, 5.0)),
        "t" to listOf(doubleArrayOf(5.0), doubleArrayOf(1.0), doubleArrayOf(30.0)),
        "weibull" to listOf(doubleArrayOf(2.0, 1.0), doubleArrayOf(0.7, 3.0)),
        "binom" to listOf(doubleArrayOf(10.0, 0.5), doubleArrayOf(40.0, 0.1)),
        "geo1" to listOf(doubleArrayOf(0.3)),
        "geo2" to listOf(doubleArrayOf(0.3)),
        "hg" to listOf(doubleArrayOf(7.0, 50.0, 10.0), doubleArrayOf(20.0, 30.0, 25.0)),
        "nb1" to listOf(doubleArrayOf(3.0, 0.4)),
        "nb2" to listOf(doubleArrayOf(3.0, 0.4)),
        "pois" to listOf(doubleArrayOf(4.0), doubleArrayOf(50.0)),
    )

    @Test
    fun dump() {
        val out = StringBuilder("dist,params,func,arg,value\n")
        for (d in ALL_DISTS) for (p in cases.getValue(d.id)) {
            val m = d.model(p)
            val ps = p.joinToString(";")
            fun row(f: String, a: Double, v: Double) = out.append("${d.id},$ps,$f,$a,$v\n")
            row("mean", 0.0, m.mean); row("var", 0.0, m.variance)
            row("skew", 0.0, m.skewness); row("kurt", 0.0, m.exKurtosis)
            when (m) {
                is Continuous -> {
                    for (q in listOf(0.01, 0.05, 0.3, 0.5, 0.9, 0.999)) {
                        val x = m.quantile(q)
                        row("ppf", q, x); row("isf", q, m.upperQuantile(q))
                        row("cdf", x, m.cdf(x)); row("sf", x, m.sf(x)); row("pdf", x, m.pdf(x))
                    }
                }
                is Discrete -> {
                    for (q in listOf(0.01, 0.05, 0.3, 0.5, 0.9, 0.999)) {
                        val k = m.quantile(q)
                        row("ppfd", q, k.toDouble())
                        row("cdf", k.toDouble(), m.cdfInt(k)); row("sf", k.toDouble(), m.sfInt(k)); row("pmf", k.toDouble(), m.pmfInt(k))
                    }
                }
            }
        }
        File(System.getProperty("java.io.tmpdir"), "cuantila-dump.csv").writeText(out.toString())
    }
}
