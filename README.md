# Cuantila

**Probability distribution calculator for Android and iPhone** — Kotlin Multiplatform + Compose Multiplatform.
The UI, the chart and all the math live in `shared/src/commonMain` and are identical on both platforms.
The app is available in **English** and **Spanish** (it follows the device language; change it in the ⋮ menu).

*Versión en español más abajo.*

## Features
- **21 distributions.**
  Continuous: Beta, Cauchy, Chi-Square, Exponential, F, Gamma, Log-Normal, Normal, Pareto (Type I), Student's t, Uniform, Weibull.
  Discrete: Bernoulli, Binomial, Geometric (I and II), Hypergeometric, Negative Binomial (I and II), Poisson, Discrete Uniform.
- **Probabilities with equality by default:** `P(X≤x)`, `P(X≥x)`, `P(X=x)` (discrete), `P(X<x)`, `P(X>x)`, `2P(X≥|x|)` (t)
  and the **interval** `P(x₁≤X≤x₂)` between a lower and an upper bound (for discrete distributions each bound can be excluded).
- **Inverse:** enter a probability to get x (for the interval, the central interval).
- **Interactive chart:** shaded event region; tap a bar to see `P(X=k)`, or the curve to see `f(x)`.
  Switch between the density/mass function and the **CDF F(x)**.
- **Formulas** (MathJax, works offline): density, parameter conditions, mean, variance and the
  **moment generating function with its condition on t**, or a note explaining why it does not exist.
- **Moments:** mean, variance, standard deviation, skewness, excess kurtosis and raw moments `E(Xᵏ) = M⁽ᵏ⁾(0)`, k = 1…4.
- **Normal approximation with continuity correction** for the binomial and Poisson.
- Adjustable number of decimal places; responsive layout.

## Build and install (Android)
```
./gradlew :androidApp:assembleDebug
adb install -r androidApp/build/outputs/apk/debug/androidApp-debug.apk
```
Requires JDK 21 and Android SDK platform 37.1. On Xiaomi phones enable *Developer options → Install via USB*.

## Verify the math
```
./gradlew :shared:jvmTest                            # writes /tmp/cuantila-dump.csv
python3 tools/verificar.py /tmp/cuantila-dump.csv    # compares against SciPy
```
1282 values (CDF, survival, quantiles, densities, mean, variance, skewness, kurtosis) match SciPy with a worst relative error of 2·10⁻¹¹.

## iPhone
iOS does not use APK files: apps are installed from the App Store, TestFlight, or directly from Xcode.
Building for iPhone **requires a Mac with Xcode**.
```
brew install xcodegen
cd iosApp && xcodegen          # creates Cuantila.xcodeproj
open Cuantila.xcodeproj        # pick your iPhone and press ▶
```
With a free Apple ID the app runs on your own iPhone for 7 days; TestFlight and the App Store require the Apple Developer Program.

## Project layout
- `shared/src/commonMain/kotlin/app/cuantila/math/` — special functions, distributions, formulas.
- `shared/src/commonMain/kotlin/app/cuantila/ui/` — screens, chart and state. `i18n/` — languages and settings.
- `shared/src/{androidMain,iosMain}` — formula viewer (WebView / WKWebView) and settings storage.
- `androidApp/` — Android activity and icon. `iosApp/` — iOS app (SwiftUI hosting Compose).
- `diseno/logo.svg` — logo. `tools/` — numerical verification and iOS icon generator.

MathJax 3.2.2 is bundled under the Apache 2.0 license (`shared/src/commonMain/composeResources/files/MATHJAX-LICENSE.txt`).

---

## Español

Calculadora de distribuciones de probabilidad para Android e iPhone, en inglés y español.
Incluye 21 distribuciones, probabilidades con igualdad por defecto, intervalo entre cota inferior y superior,
cálculo inverso, gráfica interactiva (f(x) y F(x)), fórmulas con la función generadora de momentos y su condición sobre t,
momentos (asimetría, curtosis, E(Xᵏ)) y aproximación normal con corrección por continuidad.
Las instrucciones para compilar están arriba.
