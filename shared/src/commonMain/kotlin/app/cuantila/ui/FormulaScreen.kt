package app.cuantila.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.cuantila.math.Dist
import app.cuantila.resources.Res

/** Se carga una sola vez: MathJax (tex-svg) empaquetado, sin internet. */
private var mathJaxCache: String? = null

private suspend fun mathJax(): String =
    mathJaxCache ?: Res.readBytes("files/mathjax-tex-svg.js").decodeToString().also { mathJaxCache = it }

fun formulaHtml(d: Dist, mathJax: String): String {
    val f = d.formulas
    val conds = f.conditions.joinToString("\n") { "<li>§$it§</li>" }
    fun note(n: String?) = if (n == null) "" else "<div class=\"note\">$n</div>"
    val mgf = if (f.mgf != null) "\$\$${f.mgf}\$\$<div class=\"cond\">${f.mgfCondition}</div>"
    else "<div class=\"none\">${f.mgfCondition}</div>"
    val pdfName = if (d.discrete) "Función de probabilidad" else "Función de densidad"
    return """
<!DOCTYPE html><html><head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1, user-scalable=yes">
<style>
body { font-family: sans-serif; font-size: 90%; color: #212121; background: #F6F7F7; margin: 12px 14px 40px; }
h3 { margin-bottom: 22px; text-align: center; }
ol > li { margin-top: 18px; }
ul > li { margin-top: 8px; margin-left: -12px; }
.note { color: #555; margin-top: -6px; }
.cond { background: #E0F4F3; border-left: 4px solid #00807C; padding: 8px 10px; border-radius: 4px; }
.none { background: #FDECEC; border-left: 4px solid #E5585D; padding: 8px 10px; border-radius: 4px; }
mjx-container[display="true"] { overflow-x: auto; overflow-y: hidden; padding: 4px 0; }
</style>
<script>window.MathJax = { tex: { inlineMath: [['§','§'], ['\\(','\\)']] }, svg: { fontCache: 'global' } };</script>
<script>$mathJax</script>
</head><body>
<h3>$$${f.header}$$</h3>
<ol>
<li>$pdfName:
$$${f.density}$$
donde
<ul>
$conds
</ul>
</li>
<li>Media:
$$${f.mean}$$${note(f.meanNote)}</li>
<li>Varianza:
$$${f.variance}$$${note(f.varianceNote)}</li>
<li>Función generadora de momentos, §M(t)=E\left(e^{tX}\right)§:
$mgf
</li>
</ol>
</body></html>
""".trimIndent()
}

@Composable
fun FormulaScreen(d: Dist, modifier: Modifier) {
    val html by produceState<String?>(null, d) { value = formulaHtml(d, mathJax()) }
    val h = html
    if (h == null) {
        Box(modifier, contentAlignment = Alignment.Center) { CircularProgressIndicator() }
    } else {
        MathView(h, modifier)
    }
}
