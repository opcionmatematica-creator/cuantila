"""Compares Cuantila's results (dumped by DumpTest) against SciPy.
Usage: ./gradlew :shared:jvmTest && python3 tools/verify.py /tmp/cuantila-dump.csv"""
import csv, math, sys
from scipy import stats

def frozen(d, p):
    if d == "beta": return stats.beta(p[0], p[1])
    if d == "cauchy": return stats.cauchy(p[0], p[1])
    if d == "unif": return stats.uniform(p[0], p[1] - p[0])
    if d == "bern": return stats.bernoulli(p[0])
    if d == "dunif": return stats.randint(int(p[0]), int(p[1]) + 1)
    if d == "chisq": return stats.chi2(p[0])
    if d == "exp": return stats.expon(scale=1 / p[0])
    if d == "f": return stats.f(p[0], p[1])
    if d == "gamma": return stats.gamma(p[0], scale=1 / p[1])
    if d == "lognormal": return stats.lognorm(p[1], scale=math.exp(p[0]))
    if d == "normal": return stats.norm(p[0], p[1])
    if d == "pareto": return stats.pareto(p[1], scale=p[0])
    if d == "t": return stats.t(p[0])
    if d == "weibull": return stats.weibull_min(p[0], scale=p[1])
    if d == "binom": return stats.binom(int(p[0]), p[1])
    if d == "geo1": return stats.geom(p[0], loc=-1)
    if d == "geo2": return stats.geom(p[0])
    if d == "hg": return stats.hypergeom(int(p[1]), int(p[2]), int(p[0]))
    if d == "nb1": return stats.nbinom(p[0], p[1])
    if d == "nb2": return stats.nbinom(p[0], p[1], loc=p[0])
    if d == "pois": return stats.poisson(p[0])

worst, bad, n = 0.0, [], 0
for r in csv.DictReader(open(sys.argv[1])):
    p = [float(v) for v in r["params"].split(";")]
    D, f, a, v = frozen(r["dist"], p), r["func"], float(r["arg"]), float(r["value"])
    disc = r["dist"] in ("bern", "dunif", "binom", "geo1", "geo2", "hg", "nb1", "nb2", "pois")
    ref = {
        "mean": lambda: D.mean(), "var": lambda: D.var(),
        "skew": lambda: float(D.stats(moments="s")), "kurt": lambda: float(D.stats(moments="k")),
        "ppf": lambda: D.ppf(a), "isf": lambda: D.isf(a), "ppfd": lambda: D.ppf(a),
        "cdf": lambda: D.cdf(a),
        "sf": lambda: (D.sf(a - 1) if disc else D.sf(a)),  # Cuantila: sf(x) = P(X ≥ x)
        "pdf": lambda: D.pdf(a), "pmf": lambda: D.pmf(a),
    }[f]()
    n += 1
    if math.isinf(ref) and math.isinf(v): continue
    if math.isnan(ref) and math.isnan(v): continue
    err = abs(v - ref) / max(abs(ref), 1e-12) if abs(ref) > 1e-12 else abs(v - ref)
    worst = max(worst, err)
    if err > 1e-8: bad.append((r["dist"], r["params"], f, a, v, ref, err))
print(f"{n} values compared; worst relative error {worst:.2e}")
for b in bad: print("MISMATCH", b)
sys.exit(1 if bad else 0)
