package app.cuantila.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cuantila.math.ALL_DISTS
import app.cuantila.math.Dist

const val APP_VERSION = "1.0"

private enum class Screen { MAIN, FORMULAS }

@Composable
fun App() {
    MaterialTheme(colorScheme = lightColorScheme(primary = Palette.curve, secondary = Palette.accent)) {
        val state = remember { CalcState() }
        var screen by remember { mutableStateOf(Screen.MAIN) }
        var dialog by remember { mutableStateOf<String?>(null) }

        PlatformBackHandler(enabled = screen == Screen.FORMULAS) { screen = Screen.MAIN }

        Column(Modifier.fillMaxSize().background(Palette.background)) {
            TopBar(
                title = if (screen == Screen.FORMULAS) "Fórmulas" else "Cuantila",
                onBack = if (screen == Screen.FORMULAS) ({ screen = Screen.MAIN }) else null,
                onAbout = { dialog = "about" },
            )
            when (screen) {
                Screen.FORMULAS -> state.dist?.let { FormulaScreen(it, Modifier.weight(1f).fillMaxWidth()) }
                Screen.MAIN -> {
                    Column(Modifier.weight(1f).fillMaxWidth()) {
                        DistSelector(state)
                        if (state.dist == null) Home(Modifier.weight(1f))
                        else Calculator(state, Modifier.weight(1f))
                    }
                    if (state.dist != null) BottomBar(
                        onHelp = { dialog = "help" },
                        onFormulas = { screen = Screen.FORMULAS },
                        onMoments = { dialog = "moments" },
                    )
                }
            }
        }

        when (dialog) {
            "help" -> InfoDialog("Ayuda", HELP_TEXT) { dialog = null }
            "about" -> InfoDialog("Acerca de", ABOUT_TEXT) { dialog = null }
            "moments" -> {
                val d = state.dist
                val txt = state.momentsText()
                    ?: "Escribe ${d?.params?.joinToString(" y ") { "'${it.symbol}'" } ?: "los parámetros"} antes de calcular los momentos."
                InfoDialog("Momentos", txt) { dialog = null }
            }
        }
    }
}

@Composable
private fun TopBar(title: String, onBack: (() -> Unit)?, onAbout: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().background(Palette.appBar).statusBarsPadding().height(64.dp).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            Text("←", color = Color.White, fontSize = 26.sp, modifier = Modifier.clickable { onBack() }.padding(12.dp))
        } else Spacer(Modifier.width(12.dp))
        Text(title, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
        Box {
            Text("⋮", color = Color.White, fontSize = 26.sp, modifier = Modifier.clickable { menu = true }.padding(12.dp))
            DropdownMenu(menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text("Acerca de") }, onClick = { menu = false; onAbout() })
            }
        }
    }
}

@Composable
private fun DistSelector(state: CalcState) {
    var open by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth().padding(top = 18.dp), contentAlignment = Alignment.Center) {
        Box {
            Row(
                Modifier.widthIn(min = 280.dp).clickable { open = true }
                    .drawBehind {
                        drawLine(
                            if (state.dist == null) Palette.input else Color(0xFFBDBDBD),
                            Offset(0f, size.height), Offset(size.width, size.height), 4f,
                        )
                    }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                val d = state.dist
                Text(
                    d?.notation ?: "Elige una distribución",
                    fontSize = 24.sp,
                    color = if (d == null) Palette.accent else Color(0xFF616161),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Spacer(Modifier.width(16.dp))
                Text("▾", fontSize = 22.sp, color = Color(0xFF9E9E9E))
            }
            DropdownMenu(open, onDismissRequest = { open = false }) {
                Text("Elige una distribución", Modifier.padding(16.dp, 8.dp), color = Palette.accent, fontSize = 15.sp)
                SectionTitle("Continuas")
                ALL_DISTS.filter { !it.discrete }.forEach { DistItem(it) { state.select(it); open = false } }
                SectionTitle("Discretas")
                ALL_DISTS.filter { it.discrete }.forEach { DistItem(it) { state.select(it); open = false } }
            }
        }
    }
}

@Composable
private fun SectionTitle(t: String) {
    HorizontalDivider()
    Text(t.uppercase(), Modifier.padding(16.dp, 8.dp, 16.dp, 2.dp), fontSize = 12.sp, color = Color(0xFF8A8A8A))
}

@Composable
private fun DistItem(d: Dist, onClick: () -> Unit) {
    DropdownMenuItem(text = { Text(d.menuName, fontSize = 18.sp) }, onClick = onClick)
}

@Composable
private fun Home(modifier: Modifier) {
    Column(modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.weight(1f))
        LogoMark(Modifier.width(120.dp).height(120.dp))
        Spacer(Modifier.height(16.dp))
        Text("Cuantila", fontSize = 40.sp, color = Color(0xFF212121))
        Text("Distribuciones de probabilidad", fontSize = 17.sp, color = Color(0xFF616161))
        Spacer(Modifier.height(28.dp))
        Text("Versión $APP_VERSION", fontSize = 18.sp, color = Color(0xFF333333))
        Spacer(Modifier.weight(1.3f))
        Text("Toca el selector de arriba para empezar", fontSize = 15.sp, color = Color(0xFF757575))
    }
}

/** Logo: campana con el área entre dos cotas. */
@Composable
fun LogoMark(modifier: Modifier) {
    androidx.compose.foundation.Canvas(modifier) {
        val s = size.minDimension / 108f
        fun o(x: Float, y: Float) = Offset(x * s, y * s)
        drawRoundRect(Color(0xFF0E7C7B), size = size, cornerRadius = androidx.compose.ui.geometry.CornerRadius(24 * s))
        val band = Path().apply {
            moveTo(46 * s, 72 * s); lineTo(46 * s, 41 * s)
            cubicTo(49 * s, 35.5f * s, 51 * s, 34 * s, 54 * s, 34 * s)
            cubicTo(57 * s, 34 * s, 59 * s, 35.5f * s, 62 * s, 41 * s)
            lineTo(62 * s, 72 * s); close()
        }
        drawPath(band, Color(0xFFFF8A80))
        val curve = Path().apply {
            moveTo(22 * s, 72 * s)
            cubicTo(38 * s, 72 * s, 42 * s, 34 * s, 54 * s, 34 * s)
            cubicTo(66 * s, 34 * s, 70 * s, 72 * s, 86 * s, 72 * s)
        }
        drawPath(curve, Color.White, style = androidx.compose.ui.graphics.drawscope.Stroke(4.5f * s))
        drawLine(Color.White, o(20f, 73.5f), o(88f, 73.5f), 3f * s)
    }
}

@Composable
private fun Calculator(state: CalcState, modifier: Modifier) {
    val d = state.dist ?: return
    Column(modifier.fillMaxWidth().padding(horizontal = 10.dp)) {
        Spacer(Modifier.height(18.dp))
        // Parámetros: dos por fila (la hipergeométrica: n arriba; N y M abajo)
        val idx = d.params.indices.toList()
        val rows = if (idx.size == 3) listOf(listOf(0), listOf(1, 2)) else idx.chunked(2)
        rows.forEach { row ->
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                LabeledField(d.params[row[0]].symbol + "=", state.params[row[0]], Palette.field, Modifier.weight(1f)) {
                    state.onParam(row[0], it)
                }
                Spacer(Modifier.weight(0.35f))
                if (row.size > 1) {
                    LabeledField(d.params[row[1]].symbol + "=", state.params[row[1]], Palette.field, Modifier.weight(1f)) {
                        state.onParam(row[1], it)
                    }
                } else Spacer(Modifier.weight(1f))
            }
        }
        Spacer(Modifier.height(10.dp))

        val fromX = state.source == Source.X
        val xColor = if (fromX) Palette.input else Palette.output
        val pColor = if (fromX) Palette.output else Palette.input
        if (state.type == ProbType.BETWEEN) {
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                LabeledField("a=", state.a, xColor, Modifier.weight(1f)) { state.onA(it) }
                Spacer(Modifier.weight(0.35f))
                LabeledField("b=", state.b, xColor, Modifier.weight(1f)) { state.onB(it) }
            }
            if (d.discrete) {
                Row(Modifier.fillMaxWidth().padding(start = 8.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    BoundToggle("incluir a", state.includeA) { state.toggleA() }
                    BoundToggle("incluir b", state.includeB) { state.toggleB() }
                }
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("cota inferior a, cota superior b", fontSize = 13.sp, color = Color(0xFF757575), modifier = Modifier.weight(1.35f).padding(start = 6.dp))
                ProbTypeSelector(state, Modifier.weight(1f))
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.weight(1.35f))
                Box(Modifier.weight(1f)) {
                    NumberBox(state.prob, pColor, state.probEditable) { state.onProb(it) }
                }
            }
        } else {
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                LabeledField("x=", state.x, xColor, Modifier.weight(1f)) { state.onX(it) }
                ProbTypeSelector(state, Modifier.weight(0.75f).padding(start = 8.dp))
                Box(Modifier.weight(0.6f)) {
                    NumberBox(state.prob, pColor, state.probEditable) { state.onProb(it) }
                }
            }
        }

        state.error?.let { Text(it, color = Color(0xFFC62828), fontSize = 14.sp, modifier = Modifier.padding(8.dp)) }
        state.exactNote?.let { Text(it, color = Color(0xFF555555), fontSize = 13.sp, modifier = Modifier.padding(horizontal = 8.dp)) }

        val m = state.model
        if (m != null) {
            val parse = app.cuantila.math.Fmt::parse
            val extra = if (state.type == ProbType.BETWEEN) listOfNotNull(parse(state.a), parse(state.b))
            else listOfNotNull(parse(state.x)).map { if (state.type == ProbType.TWO_SIDED) kotlin.math.abs(it) else it }
            DistChart(
                model = m, region = state.region, extra = extra, onPick = {},
                modifier = Modifier.fillMaxWidth().weight(1f).padding(top = 8.dp, bottom = 4.dp),
            )
        } else Spacer(Modifier.weight(1f))
    }
}

@Composable
private fun BoundToggle(label: String, on: Boolean, onClick: () -> Unit) {
    Row(Modifier.clickable { onClick() }.padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(if (on) "☑" else "☐", fontSize = 20.sp, color = Palette.curve)
        Spacer(Modifier.width(4.dp))
        Text(label, fontSize = 14.sp, color = Color(0xFF424242))
    }
}

@Composable
private fun ProbTypeSelector(state: CalcState, modifier: Modifier) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        Box(
            Modifier.fillMaxWidth().clickable { open = true }
                .drawBehind {
                    val c = Color(0xFFBDBDBD)
                    drawLine(c, Offset(0f, size.height), Offset(size.width, size.height), 2f)
                    val t = 16.dp.toPx()
                    val p = Path().apply {
                        moveTo(size.width, size.height - t); lineTo(size.width, size.height); lineTo(size.width - t, size.height); close()
                    }
                    drawPath(p, Color(0xFF8A8A8A))
                }
                .padding(vertical = 12.dp, horizontal = 4.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(state.label(state.type), fontSize = 19.sp, color = Color(0xFF212121), maxLines = 1)
        }
        DropdownMenu(open, onDismissRequest = { open = false }) {
            state.types().forEach { t ->
                DropdownMenuItem(text = { Text(state.label(t), fontSize = 18.sp) }, onClick = { state.onType(t); open = false })
            }
        }
    }
}

@Composable
private fun LabeledField(label: String, value: String, color: Color, modifier: Modifier, onChange: (String) -> Unit) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 22.sp, color = Color(0xFF212121))
        Spacer(Modifier.width(2.dp))
        NumberBox(value, color, true, onChange)
    }
}

@Composable
private fun NumberBox(value: String, color: Color, editable: Boolean, onChange: (String) -> Unit) {
    BasicTextField(
        value = value,
        onValueChange = { s -> onChange(s.filter { it.isDigit() || it in ".,-−eE" }) },
        readOnly = !editable,
        singleLine = true,
        textStyle = TextStyle(fontSize = 21.sp, color = Color(0xFF212121)),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
        modifier = Modifier.fillMaxWidth().height(48.dp)
            .background(color, RoundedCornerShape(4.dp))
            .border(1.dp, Palette.fieldBorder, RoundedCornerShape(4.dp))
            .padding(horizontal = 8.dp, vertical = 10.dp),
    )
}

@Composable
private fun BottomBar(onHelp: () -> Unit, onFormulas: () -> Unit, onMoments: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(Palette.bottomBar).navigationBarsPadding().height(56.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        listOf("Ayuda" to onHelp, "Fórmulas" to onFormulas, "Momentos" to onMoments).forEachIndexed { i, (t, f) ->
            Box(
                Modifier.weight(1f).fillMaxSize().clickable { f() },
                contentAlignment = when (i) { 0 -> Alignment.CenterStart; 1 -> Alignment.Center; else -> Alignment.CenterEnd },
            ) {
                Text(t, fontSize = 21.sp, color = Color(0xFF212121), modifier = Modifier.padding(horizontal = 18.dp))
            }
        }
    }
}

@Composable
private fun InfoDialog(title: String, text: String, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("OK") } },
        title = { Text(title) },
        text = { Text(text, fontSize = 16.sp, lineHeight = 24.sp) },
    )
}

private val HELP_TEXT = """
1. Elige una distribución en el selector de arriba y escribe sus parámetros.

2. Escribe x para obtener la probabilidad, o escribe la probabilidad para obtener x (el campo que escribes se pone azul; el resultado, rosado).

3. Toca la etiqueta P(X≤x)= para cambiar el tipo: ≤, ≥, = (discretas), < y >, o un intervalo entre una cota inferior a y una cota superior b.

4. En el intervalo, si escribes la probabilidad, se calcula el intervalo central (la misma probabilidad en cada cola). En las discretas puedes incluir o excluir cada cota.

5. Toca una barra de la gráfica para ver su probabilidad P(X=k); en las continuas, toca la curva para ver f(x).

6. «Fórmulas» muestra la densidad, la media, la varianza y la función generadora de momentos con su condición sobre t. «Momentos» calcula la media, la varianza y la desviación estándar.
""".trimIndent()

private val ABOUT_TEXT = """
Cuantila $APP_VERSION
Calculadora de distribuciones de probabilidad.

Las fórmulas se muestran con MathJax (licencia Apache 2.0).
""".trimIndent()
