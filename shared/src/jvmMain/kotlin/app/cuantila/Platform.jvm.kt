package app.cuantila.ui

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

// The JVM target only exists to test the math on a desktop machine.
@Composable
actual fun MathView(html: String, modifier: Modifier) = Text("Formulas (HTML view)", modifier)

@Composable
actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit) {}
