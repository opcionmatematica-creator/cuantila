package app.cuantila.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** Shows HTML rendered with MathJax (WebView on Android, WKWebView on iOS). */
@Composable
expect fun MathView(html: String, modifier: Modifier)

/** System back button (Android only). */
@Composable
expect fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit)
