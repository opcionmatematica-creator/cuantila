package app.cuantila.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cuantila.i18n.Lang
import app.cuantila.i18n.Settings
import app.cuantila.i18n.tr
import app.cuantila.math.ALL_DISTS
import app.cuantila.math.Dist
import app.cuantila.math.Fmt

const val APP_VERSION = "1.2"

private enum class Screen { MAIN, FORMULAS }
private enum class Dialog { HELP, ABOUT, MOMENTS, LANGUAGE, DECIMALS }

@Composable
fun App() {
    MaterialTheme(colorScheme = lightColorScheme(primary = Palette.curve, secondary = Palette.accent)) {
        val state = remember { CalcState() }
        var screen by remember { mutableStateOf(Screen.MAIN) }
        var dialog by remember { mutableStateOf<Dialog?>(null) }
        // Re-read texts when the language or decimals change
        @Suppress("UNUSED_VARIABLE") val lang = Settings.lang
        @Suppress("UNUSED_VARIABLE") val dec = Settings.decimals

        PlatformBackHandler(enabled = screen == Screen.FORMULAS) { screen = Screen.MAIN }

        Column(Modifier.fillMaxSize().background(Palette.background)) {
            TopBar(
                title = if (screen == Screen.FORMULAS) tr("Fórmulas", "Formulas") else "Cuantila",
                onBack = if (screen == Screen.FORMULAS) ({ screen = Screen.MAIN }) else null,
                onMenu = { dialog = it },
            )
            when (screen) {
                Screen.FORMULAS -> state.dist?.let { FormulaScreen(it, Modifier.weight(1f).fillMaxWidth()) }
                Screen.MAIN -> {
                    if (state.dist == null) Column(Modifier.weight(1f).fillMaxWidth()) {
                        DistSelector(state)
                        Home(Modifier.weight(1f))
                    } else Calculator(state, Modifier.weight(1f))
                    if (state.dist != null) BottomBar(
                        listOf(
                            tr("Ayuda", "Help") to { dialog = Dialog.HELP },
                            tr("Fórmulas", "Formulas") to { screen = Screen.FORMULAS },
                            tr("Momentos", "Moments") to { dialog = Dialog.MOMENTS },
                        )
                    )
                }
            }
        }

        val close = { dialog = null }
        when (dialog) {
            Dialog.HELP -> InfoDialog(tr("Ayuda", "Help"), tr(HELP_ES, HELP_EN), close)
            Dialog.ABOUT -> InfoDialog(tr("Acerca de", "About"), tr(ABOUT_ES, ABOUT_EN), close)
            Dialog.MOMENTS -> {
                val d = state.dist
                val names = d?.params?.joinToString(tr(" y ", " and ")) { "'${it.symbol}'" } ?: ""
                val txt = state.momentsText()
                    ?: tr("Escribe $names antes de calcular los momentos.", "Enter $names before computing the moments.")
                InfoDialog(tr("Momentos", "Moments"), txt, close)
            }
            Dialog.LANGUAGE -> ChoiceDialog(
                tr("Idioma", "Language"), Lang.entries.map { it.label }, Lang.entries.indexOf(Settings.lang),
            ) { Settings.chooseLanguage(Lang.entries[it]); close() }
            Dialog.DECIMALS -> {
                val opts = (2..10).toList()
                ChoiceDialog(
                    tr("Decimales", "Decimal places"), opts.map { it.toString() }, opts.indexOf(Settings.decimals),
                ) { Settings.chooseDecimals(opts[it]); state.recompute(); close() }
            }
            null -> {}
        }
    }
}

@Composable
private fun TopBar(title: String, onBack: (() -> Unit)?, onMenu: (Dialog) -> Unit) {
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
                DropdownMenuItem(text = { Text(tr("Idioma / Language", "Language / Idioma")) }, onClick = { menu = false; onMenu(Dialog.LANGUAGE) })
                DropdownMenuItem(text = { Text(tr("Decimales", "Decimal places")) }, onClick = { menu = false; onMenu(Dialog.DECIMALS) })
                DropdownMenuItem(text = { Text(tr("Acerca de", "About")) }, onClick = { menu = false; onMenu(Dialog.ABOUT) })
            }
        }
    }
}

@Composable
private fun DistSelector(state: CalcState) {
    var open by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth().padding(top = 18.dp, start = 12.dp, end = 12.dp), contentAlignment = Alignment.Center) {
        Box {
            Row(
                Modifier.widthIn(min = 260.dp).clickable { open = true }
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
                BasicText(
                    d?.notation ?: tr("Elige una distribución", "Select a distribution"),
                    style = TextStyle(color = if (d == null) Palette.accent else Color(0xFF616161), textAlign = TextAlign.Center),
                    maxLines = 1,
                    autoSize = TextAutoSize.StepBased(minFontSize = 14.sp, maxFontSize = 24.sp),
                    modifier = Modifier.weight(1f, fill = false),
                )
                Spacer(Modifier.width(16.dp))
                Text("▾", fontSize = 22.sp, color = Color(0xFF9E9E9E))
            }
            DropdownMenu(open, onDismissRequest = { open = false }) {
                Text(tr("Elige una distribución", "Select a distribution"), Modifier.padding(16.dp, 8.dp), color = Palette.accent, fontSize = 15.sp)
                SectionTitle(tr("Continuas", "Continuous"))
                ALL_DISTS.filter { !it.discrete }.forEach { DistItem(it) { state.select(it); open = false } }
                SectionTitle(tr("Discretas", "Discrete"))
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
    DropdownMenuItem(text = { Text(d.menuName.toString(), fontSize = 18.sp) }, onClick = onClick)
}

@Composable
private fun Home(modifier: Modifier) = BoxWithConstraints(modifier.fillMaxWidth()) {
    val tall = maxHeight > 420.dp
    Column(Modifier.fillMaxSize().padding(if (tall) 24.dp else 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.weight(1f))
        if (tall) {
            LogoMark(Modifier.width(120.dp).height(120.dp))
            Spacer(Modifier.height(16.dp))
        }
        Text("Cuantila", fontSize = 40.sp, color = Color(0xFF212121))
        Text(tr("Distribuciones de probabilidad", "Probability distributions"), fontSize = 17.sp, color = Color(0xFF616161))
        Spacer(Modifier.height(if (tall) 28.dp else 8.dp))
        Text(tr("Versión", "Version") + " $APP_VERSION", fontSize = 18.sp, color = Color(0xFF333333))
        Spacer(Modifier.weight(1.3f))
        Text(tr("Toca el selector de arriba para empezar", "Tap the selector above to start"), fontSize = 15.sp, color = Color(0xFF757575))
    }
}

/** Logo: bell curve with the area between two bounds. */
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

/**
 * Calculator: in portrait, controls above and chart below; in landscape (little height),
 * controls on the left (scrollable) and chart on the right.
 */
@Composable
private fun Calculator(state: CalcState, modifier: Modifier) {
    val d = state.dist ?: return
    var cdfMode by remember(d) { mutableStateOf(false) }
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val wide = maxWidth > maxHeight && maxHeight < 560.dp
        if (wide) {
            Row(Modifier.fillMaxSize().padding(horizontal = 10.dp)) {
                Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(end = 12.dp)) {
                    DistSelector(state)
                    Controls(state, d)
                    Spacer(Modifier.height(12.dp))
                }
                Column(Modifier.weight(1f).fillMaxHeight()) {
                    ChartArea(state, d, cdfMode, { cdfMode = it }, Modifier.weight(1f))
                }
            }
        } else {
            Column(Modifier.fillMaxSize().padding(horizontal = 10.dp)) {
                DistSelector(state)
                Controls(state, d)
                ChartArea(state, d, cdfMode, { cdfMode = it }, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun Controls(state: CalcState, d: Dist) {
    Column(Modifier.fillMaxWidth()) {
        Spacer(Modifier.height(18.dp))
        // Parameters: two per row (hypergeometric: n on top; N and M below)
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
                LabeledField("x₁=", state.x1, xColor, Modifier.weight(1f)) { state.onX1(it) }
                Spacer(Modifier.weight(0.35f))
                LabeledField("x₂=", state.x2, xColor, Modifier.weight(1f)) { state.onX2(it) }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(tr("cota inferior", "lower bound"), fontSize = 13.sp, color = Color(0xFF757575))
                Text(tr("cota superior", "upper bound"), fontSize = 13.sp, color = Color(0xFF757575))
            }
            if (d.discrete) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    BoundToggle(tr("incluir x₁", "include x₁"), state.includeLower) { state.toggleLower() }
                    BoundToggle(tr("incluir x₂", "include x₂"), state.includeUpper) { state.toggleUpper() }
                }
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                ProbTypeSelector(state, Modifier.weight(1.35f).padding(end = 8.dp))
                Box(Modifier.weight(1f)) {
                    NumberBox(state.prob, pColor, state.probEditable) { state.onProb(it) }
                }
            }
        } else {
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                LabeledField("x=", state.x, xColor, Modifier.weight(1f)) { state.onX(it) }
                ProbTypeSelector(state, Modifier.weight(0.75f).padding(horizontal = 6.dp))
                Box(Modifier.weight(0.75f)) {
                    NumberBox(state.prob, pColor, state.probEditable) { state.onProb(it) }
                }
            }
        }

        state.error?.let { Text(it, color = Color(0xFFC62828), fontSize = 14.sp, modifier = Modifier.padding(8.dp)) }
        state.noteLines.forEach { Text(it, color = Color(0xFF555555), fontSize = 13.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 1.dp)) }
    }
}

@Composable
private fun ChartArea(state: CalcState, d: Dist, cdfMode: Boolean, onMode: (Boolean) -> Unit, modifier: Modifier) {
    val m = state.model
    if (m == null) { Spacer(modifier); return }
    Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.End) {
        ModeChip(if (d.discrete) "P(X=x)" else "f(x)", !cdfMode) { onMode(false) }
        Spacer(Modifier.width(8.dp))
        ModeChip("F(x)", cdfMode) { onMode(true) }
    }
    val extra = if (state.type == ProbType.BETWEEN) listOfNotNull(Fmt.parse(state.x1), Fmt.parse(state.x2))
    else listOfNotNull(Fmt.parse(state.x)).map { if (state.type == ProbType.TWO_SIDED) kotlin.math.abs(it) else it }
    DistChart(
        model = m, region = state.region, extra = extra, cdfMode = cdfMode,
        modifier = modifier.fillMaxWidth().padding(bottom = 4.dp),
    )
}

@Composable
private fun ModeChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        label,
        fontSize = 14.sp,
        color = if (selected) Color.White else Palette.curve,
        modifier = Modifier
            .background(if (selected) Palette.curve else Color.Transparent, RoundedCornerShape(14.dp))
            .border(1.dp, Palette.curve, RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 4.dp),
    )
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
                    val t = 14.dp.toPx()
                    val p = Path().apply {
                        moveTo(size.width, size.height - t); lineTo(size.width, size.height); lineTo(size.width - t, size.height); close()
                    }
                    drawPath(p, Color(0xFF8A8A8A))
                }
                .padding(top = 12.dp, bottom = 12.dp, start = 2.dp, end = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            BasicText(
                state.label(state.type),
                style = TextStyle(color = Color(0xFF212121), textAlign = TextAlign.Center),
                maxLines = 1,
                autoSize = TextAutoSize.StepBased(minFontSize = 11.sp, maxFontSize = 19.sp),
            )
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
        Text(label, fontSize = 22.sp, color = Color(0xFF212121), maxLines = 1)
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
        textStyle = TextStyle(fontSize = 20.sp, color = Color(0xFF212121)),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
        modifier = Modifier.fillMaxWidth().height(48.dp)
            .background(color, RoundedCornerShape(4.dp))
            .border(1.dp, Palette.fieldBorder, RoundedCornerShape(4.dp))
            .padding(horizontal = 8.dp, vertical = 11.dp),
    )
}

/**
 * Responsive bottom bar: picks a single font size so all three labels
 * fit on one line at any screen width.
 */
@Composable
private fun BottomBar(items: List<Pair<String, () -> Unit>>) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxWidth().background(Palette.bottomBar).navigationBarsPadding().height(56.dp)) {
        val slotPx = with(density) { (maxWidth / items.size - 24.dp).toPx() }
        var size = 21
        while (size > 11 && items.any { (t, _) -> measurer.measure(t, TextStyle(fontSize = size.sp)).size.width > slotPx }) size--
        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            items.forEachIndexed { i, (t, f) ->
                Box(
                    Modifier.weight(1f).fillMaxSize().clickable { f() },
                    contentAlignment = when (i) {
                        0 -> Alignment.CenterStart
                        items.lastIndex -> Alignment.CenterEnd
                        else -> Alignment.Center
                    },
                ) {
                    Text(t, fontSize = size.sp, maxLines = 1, softWrap = false, color = Color(0xFF212121), modifier = Modifier.padding(horizontal = 12.dp))
                }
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
        text = { Text(text, fontSize = 16.sp, lineHeight = 24.sp, modifier = Modifier.verticalScroll(rememberScrollState())) },
    )
}

@Composable
private fun ChoiceDialog(title: String, options: List<String>, selected: Int, onPick: (Int) -> Unit) {
    AlertDialog(
        onDismissRequest = { onPick(selected) },
        confirmButton = {},
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                options.forEachIndexed { i, o ->
                    Row(Modifier.fillMaxWidth().clickable { onPick(i) }.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = i == selected, onClick = { onPick(i) })
                        Text(o, fontSize = 18.sp)
                    }
                }
            }
        },
    )
}

private val HELP_ES = """
1. Elige una distribución en el selector de arriba y escribe sus parámetros.

2. Escribe x para obtener la probabilidad, o escribe la probabilidad para obtener x (el campo que escribes se pone azul; el resultado, rosado).

3. Toca la etiqueta P(X≤x)= para cambiar el tipo: ≤, ≥, = (discretas), < y >, o un intervalo entre una cota inferior x₁ y una cota superior x₂.

4. En el intervalo, si escribes la probabilidad, se calcula el intervalo central (la misma probabilidad en cada cola). En las discretas puedes incluir o excluir cada cota.

5. Toca una barra de la gráfica para ver su probabilidad P(X=k); en las continuas, toca la curva para ver f(x). Con «F(x)» ves la función de distribución acumulada.

6. En la binomial y la Poisson se muestra además la aproximación normal con corrección por continuidad.

7. «Fórmulas» muestra la densidad, la media, la varianza y la función generadora de momentos con su condición sobre t. «Momentos» calcula media, varianza, desviación estándar, asimetría, curtosis y E(Xᵏ).

8. En el menú ⋮ puedes cambiar el idioma y el número de decimales.
""".trimIndent()

private val HELP_EN = """
1. Select a distribution in the selector at the top and enter its parameters.

2. Enter x to get the probability, or enter the probability to get x (the field you type in turns blue; the result, pink).

3. Tap the P(X≤x)= label to change the type: ≤, ≥, = (discrete), < and >, or an interval between a lower bound x₁ and an upper bound x₂.

4. In the interval, if you enter the probability, the central interval is computed (the same probability in each tail). For discrete distributions you can include or exclude each bound.

5. Tap a bar of the chart to see its probability P(X=k); for continuous distributions, tap the curve to see f(x). "F(x)" shows the cumulative distribution function.

6. For the binomial and Poisson the normal approximation with continuity correction is also shown.

7. "Formulas" shows the density, mean, variance and the moment generating function with its condition on t. "Moments" computes the mean, variance, standard deviation, skewness, kurtosis and E(Xᵏ).

8. In the ⋮ menu you can change the language and the number of decimal places.
""".trimIndent()

private val ABOUT_ES = """
Cuantila $APP_VERSION
Calculadora de distribuciones de probabilidad.

Las fórmulas se muestran con MathJax (licencia Apache 2.0).
""".trimIndent()

private val ABOUT_EN = """
Cuantila $APP_VERSION
Probability distribution calculator.

Formulas are rendered with MathJax (Apache 2.0 license).
""".trimIndent()
