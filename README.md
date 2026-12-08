# Cuantila

Calculadora de distribuciones de probabilidad para Android e iPhone (Kotlin Multiplatform + Compose Multiplatform).
La interfaz, la gráfica y todos los cálculos están en `shared/src/commonMain` y son los mismos en las dos plataformas.

## Qué hace
- 17 distribuciones: Beta, Chi-cuadrado, Exponencial, F, Gamma, Log-normal, Normal, Pareto (I), t, Weibull,
  Binomial, Geométrica (I y II), Hipergeométrica, Binomial negativa (I y II) y Poisson.
- Probabilidades con igualdad por defecto: `P(X≤x)`, `P(X≥x)`, `P(X=x)` (discretas), `P(X<x)`, `P(X>x)`,
  `2P(X≥|x|)` (t) y el intervalo `P(a≤X≤b)` entre una cota inferior y una superior
  (en las discretas se puede excluir cada cota).
- Inversa: si se escribe la probabilidad, calcula x (en el intervalo, el intervalo central).
- Gráfica con la región sombreada; al tocar una barra muestra `P(X=k)`, y en las continuas `f(x)`.
- Fórmulas (MathJax, sin internet): densidad, condiciones, media, varianza y **función generadora de momentos
  con su condición sobre t**, o una nota cuando no existe.
- Momentos: media, varianza y desviación estándar.

## Compilar e instalar en Android
```
./gradlew :androidApp:assembleDebug
adb install -r androidApp/build/outputs/apk/debug/androidApp-debug.apk
```
En Xiaomi hay que activar *Opciones de desarrollador → Instalar vía USB*.

## Verificar los cálculos
```
./gradlew :shared:jvmTest            # escribe /tmp/cuantila-dump.csv
python3 tools/verificar.py /tmp/cuantila-dump.csv   # compara con SciPy
```

## iPhone
iOS no usa APK: las apps se instalan desde la App Store, TestFlight o directamente desde Xcode.
Compilar para iPhone **requiere un Mac con Xcode** (Apple no permite hacerlo desde Linux).
```
brew install xcodegen
cd iosApp && xcodegen          # crea Cuantila.xcodeproj
open Cuantila.xcodeproj        # elegir el iPhone conectado y pulsar ▶
```
- Con una Apple ID gratuita la app se instala en tu iPhone, pero caduca a los 7 días.
- Para que no caduque, o para TestFlight y la App Store, se necesita el Apple Developer Program (99 USD/año).

## Estructura
- `shared/src/commonMain/kotlin/app/cuantila/math/` — funciones especiales, distribuciones y fórmulas.
- `shared/src/commonMain/kotlin/app/cuantila/ui/` — pantallas, gráfica y estado.
- `shared/src/{androidMain,iosMain}` — visor de fórmulas (WebView / WKWebView).
- `androidApp/` — actividad e ícono de Android. `iosApp/` — app de iOS (SwiftUI que envuelve Compose).
- `diseno/logo.svg` — logo. `tools/` — verificación numérica e ícono de iOS.

MathJax 3.2.2 se distribuye con licencia Apache 2.0 (`shared/src/commonMain/composeResources/files/MATHJAX-LICENSE.txt`).
