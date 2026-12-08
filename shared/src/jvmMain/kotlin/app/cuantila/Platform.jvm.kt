package app.cuantila.ui

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

// El destino JVM solo existe para probar los cálculos en el PC.
@Composable
actual fun MathView(html: String, modifier: Modifier) = Text("Fórmulas (vista HTML)", modifier)

@Composable
actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit) {}
