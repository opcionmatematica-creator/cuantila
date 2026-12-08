package app.cuantila.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** Muestra HTML con MathJax (WebView en Android, WKWebView en iOS). */
@Composable
expect fun MathView(html: String, modifier: Modifier)

/** Botón atrás del sistema (solo Android). */
@Composable
expect fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit)
