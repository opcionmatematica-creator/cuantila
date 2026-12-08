package app.cuantila.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.UIKitView
import kotlinx.cinterop.ExperimentalForeignApi
import platform.CoreGraphics.CGRectZero
import platform.WebKit.WKWebView
import platform.WebKit.WKWebViewConfiguration

@OptIn(ExperimentalForeignApi::class)
@Composable
actual fun MathView(html: String, modifier: Modifier) {
    UIKitView(
        factory = { WKWebView(frame = CGRectZero.readValue(), configuration = WKWebViewConfiguration()) },
        update = { it.loadHTMLString(html, baseURL = null) },
        modifier = modifier,
    )
}

@Composable
actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit) {
    // iOS usa el botón ← de la barra superior.
}
