package app.cuantila.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import app.cuantila.math.Continuous
import app.cuantila.math.Discrete
import app.cuantila.math.Fmt
import app.cuantila.math.Model
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToLong

private class Frame(val xMin: Double, val xMax: Double, val yMax: Double)

/** “Round” steps for the axis ticks. */
private fun niceTicks(lo: Double, hi: Double, target: Int = 5): List<Double> {
    if (!(hi > lo)) return listOf(lo)
    val raw = (hi - lo) / target
    val mag = 10.0.pow(floor(log10(raw)))
    val step = listOf(1.0, 2.0, 2.5, 5.0, 10.0).map { it * mag }.first { it >= raw }
    val out = mutableListOf<Double>()
    var t = ceil(lo / step) * step
    while (t <= hi + step * 1e-9) { out += if (abs(t) < step * 1e-9) 0.0 else t; t += step }
    return out
}

private fun continuousFrame(m: Continuous, extra: List<Double>): Frame {
    var qlo = m.quantile(0.002)
    var qhi = m.upperQuantile(0.002)
    val span0 = qhi - qlo
    if (m.lo.isFinite() && qlo - m.lo < 0.25 * span0) qlo = m.lo
    if (m.hi.isFinite() && m.hi - qhi < 0.25 * span0) qhi = m.hi
    val span = qhi - qlo
    for (e in extra) if (e.isFinite() && e > qlo - 1.5 * span && e < qhi + 1.5 * span) {
        qlo = min(qlo, e); qhi = max(qhi, e)
    }
    if (m.lo.isFinite()) qlo = max(qlo, m.lo)
    if (m.hi.isFinite()) qhi = min(qhi, m.hi)
    if (!(qhi > qlo)) { qlo -= 1; qhi += 1 }
    val ys = (0..200).map { m.pdf(qlo + (qhi - qlo) * it / 200.0) }.filter { it.isFinite() }.sorted()
    val p90 = ys.getOrElse((ys.size * 0.9).toInt()) { 1.0 }
    val yMax = min(ys.lastOrNull() ?: 1.0, 4 * p90).takeIf { it > 0 } ?: 1.0
    return Frame(qlo, qhi, yMax * 1.08)
}

private fun discreteFrame(m: Discrete, extra: List<Double>): Frame {
    var k0 = m.quantile(0.0005)
    var k1 = m.quantile(0.9995)
    for (e in extra) if (e.isFinite()) {
        val k = e.roundToLong()
        val span = max(5L, k1 - k0)
        if (k > k0 - span && k < k1 + span) { k0 = min(k0, k); k1 = max(k1, k) }
    }
    k0 = max(k0, m.lo)
    if (m.hi != Long.MAX_VALUE) k1 = min(k1, m.hi)
    if (k1 - k0 > 400) k1 = k0 + 400
    var yMax = 0.0
    for (k in k0..k1) yMax = max(yMax, m.pmfInt(k))
    return Frame(k0 - 0.5, k1 + 0.5, (if (yMax > 0) yMax else 1.0) * 1.08)
}

@Composable
fun DistChart(
    model: Model,
    region: Region,
    extra: List<Double>,
    cdfMode: Boolean,
    modifier: Modifier = Modifier,
) {
    val measurer = rememberTextMeasurer()
    var tapped by remember(model) { mutableStateOf<Double?>(null) }
    val frame = remember(model, extra, cdfMode) {
        val f = when (model) {
            is Continuous -> continuousFrame(model, extra)
            is Discrete -> discreteFrame(model, extra)
        }
        if (cdfMode) Frame(f.xMin, f.xMax, 1.08) else f
    }
    val labelStyle = TextStyle(fontSize = 11.sp, color = Palette.axisText)
    val tipStyle = TextStyle(fontSize = 13.sp, color = Color.White)

    Canvas(
        modifier.pointerInput(model, frame) {
            detectTapGestures { pos ->
                val left = 56.dp2px(this.density); val right = size.width - 12f
                if (pos.x < left || pos.x > right) return@detectTapGestures
                val v = frame.xMin + (pos.x - left) / (right - left) * (frame.xMax - frame.xMin)
                val picked = if (model is Discrete) kotlin.math.round(v) else v
                tapped = picked
            }
        }
    ) {
        val left = 56.dp2px(density)
        val top = 40f
        val right = size.width - 12f
        val bottom = size.height - 44f
        val w = right - left
        val h = bottom - top
        if (w <= 10 || h <= 10) return@Canvas
        fun px(x: Double) = (left + (x - frame.xMin) / (frame.xMax - frame.xMin) * w).toFloat()
        fun py(y: Double) = (bottom - min(y, frame.yMax) / frame.yMax * h).toFloat()

        // Axes
        drawLine(Palette.axis, Offset(left, top), Offset(left, bottom), 2f)
        drawLine(Palette.axis, Offset(left, bottom), Offset(right, bottom), 2f)
        for (t in niceTicks(0.0, frame.yMax, 4)) {
            val y = py(t)
            drawLine(Palette.axis, Offset(left - 8f, y), Offset(left, y), 2f)
            val txt = measurer.measure(Fmt.axis(t), labelStyle)
            rotate(-90f, Offset(left - 14f, y)) {
                drawText(txt, topLeft = Offset(left - 14f - txt.size.width / 2f, y - txt.size.height))
            }
        }
        val xTicks = if (model is Discrete) {
            niceTicks(frame.xMin + 0.5, frame.xMax - 0.5, 6).filter { it == floor(it) }
        } else niceTicks(frame.xMin, frame.xMax, 5)
        for (t in xTicks) {
            val x = px(t)
            if (x < left - 1 || x > right + 1) continue
            drawLine(Palette.axis, Offset(x, bottom), Offset(x, bottom + 8f), 2f)
            val txt = measurer.measure(Fmt.axis(t), labelStyle)
            drawText(txt, topLeft = Offset(x - txt.size.width / 2f, bottom + 10f))
        }
        val yTitle = measurer.measure(if (cdfMode) "F(x)=P(X≤x)" else if (model is Discrete) "P(X=x)" else "f(x)", labelStyle)
        rotate(-90f, Offset(14f, top + h / 2)) {
            drawText(yTitle, topLeft = Offset(14f - yTitle.size.width / 2f, top + h / 2 - yTitle.size.height / 2f))
        }

        if (cdfMode) drawCdf(model, frame, region, ::px, ::py, bottom, left)
        else when (model) {
            is Continuous -> drawContinuous(model, frame, region, ::px, ::py, bottom)
            is Discrete -> drawDiscrete(model, frame, region, ::px, ::py, bottom, w, tapped)
        }

        // Tapped value
        tapped?.let { v ->
            if (v < frame.xMin || v > frame.xMax) return@let
            val text = when {
                cdfMode && model is Discrete -> "F(${v.toLong()}) = P(X≤${v.toLong()}) = ${Fmt.num(model.cdfInt(v.toLong()))}"
                cdfMode && model is Continuous -> "x = ${Fmt.num(v, 4)}   F(x) = ${Fmt.num(model.cdf(v))}"
                model is Discrete -> "P(X=${v.toLong()}) = ${Fmt.num(model.pmfInt(v.toLong()))}"
                else -> "x = ${Fmt.num(v, 4)}   f(x) = ${Fmt.num((model as Continuous).pdf(v), 4)}"
            }
            val tl = measurer.measure(text, tipStyle)
            val bx = (px(v) - tl.size.width / 2f - 12f).coerceIn(left, right - tl.size.width - 24f)
            drawRoundRect(
                Palette.tooltip, Offset(bx, 0f), Size(tl.size.width + 24f, tl.size.height + 12f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(10f, 10f),
            )
            drawText(tl, topLeft = Offset(bx + 12f, 6f))
            val yv = when {
                cdfMode && model is Discrete -> model.cdfInt(v.toLong())
                cdfMode && model is Continuous -> model.cdf(v)
                model is Continuous -> model.pdf(v)
                else -> null
            }
            if (yv != null && yv.isFinite()) drawLine(Palette.tooltip, Offset(px(v), py(yv)), Offset(px(v), bottom), 2f)
        }
    }
}

private fun Int.dp2px(density: Float) = this * density

private fun DrawScope.drawContinuous(
    m: Continuous, f: Frame, region: Region,
    px: (Double) -> Float, py: (Double) -> Float, bottom: Float,
) {
    val n = 400
    val xs = DoubleArray(n + 1) { f.xMin + (f.xMax - f.xMin) * it / n }
    fun inRegion(x: Double) = when (region) {
        is Region.Interval -> x >= region.a && x <= region.b
        is Region.Tails -> x <= -region.c || x >= region.c
        else -> false
    }
    // Shaded area: clipped exactly at the bounds
    val cuts = when (region) {
        is Region.Interval -> listOf(region.a, region.b)
        is Region.Tails -> listOf(-region.c, region.c)
        else -> emptyList()
    }.filter { it > f.xMin && it < f.xMax }
    val all = (xs.toList() + cuts).sorted()
    var path: Path? = null
    var lastX = 0.0
    for (x in all) {
        val y = m.pdf(x).let { if (it.isFinite()) it else f.yMax }
        if (inRegion(x)) {
            if (path == null) { path = Path().apply { moveTo(px(x), bottom); lineTo(px(x), py(y)) } }
            else path.lineTo(px(x), py(y))
            lastX = x
        } else if (path != null) {
            path.lineTo(px(lastX), bottom); path.close()
            drawPath(path, Palette.shade); path = null
        }
    }
    path?.let { it.lineTo(px(lastX), bottom); it.close(); drawPath(it, Palette.shade) }

    val curve = Path()
    xs.forEachIndexed { i, x ->
        val y = m.pdf(x).let { if (it.isFinite()) it else f.yMax }
        if (i == 0) curve.moveTo(px(x), py(y)) else curve.lineTo(px(x), py(y))
    }
    drawPath(curve, Palette.curve, style = Stroke(width = 5f))
}

private fun DrawScope.drawDiscrete(
    m: Discrete, f: Frame, region: Region,
    px: (Double) -> Float, py: (Double) -> Float, bottom: Float, width: Float, tapped: Double?,
) {
    val k0 = (f.xMin + 0.5).toLong()
    val k1 = (f.xMax - 0.5).toLong()
    val count = (k1 - k0 + 1).coerceAtLeast(1)
    val barW = (width / count * 0.55f).coerceAtLeast(1.5f)
    for (k in k0..k1) {
        val p = m.pmfInt(k)
        if (p <= 0) continue
        val sel = region is Region.Ints && k >= region.k0 && k <= region.k1
        val cx = px(k.toDouble())
        val color = if (sel) Palette.shadeSolid else Palette.bar
        drawRect(color, Offset(cx - barW / 2, py(p)), Size(barW, bottom - py(p)))
        if (tapped != null && tapped.toLong() == k) {
            drawRect(Palette.tooltip, Offset(cx - barW / 2, py(p)), Size(barW, bottom - py(p)), style = Stroke(4f))
        }
    }
}

/** Cumulative distribution function F(x) = P(X ≤ x), with the event bounds marked. */
private fun DrawScope.drawCdf(
    m: Model, f: Frame, region: Region,
    px: (Double) -> Float, py: (Double) -> Float, bottom: Float, left: Float,
) {
    fun cdfAt(x: Double) = when (m) {
        is Continuous -> m.cdf(x)
        is Discrete -> m.cdf(x)
    }
    // Guide line at y = 1
    drawLine(Palette.axis.copy(alpha = 0.3f), Offset(left, py(1.0)), Offset(px(f.xMax), py(1.0)), 2f)
    when (m) {
        is Continuous -> {
            val n = 400
            val path = Path()
            for (i in 0..n) {
                val x = f.xMin + (f.xMax - f.xMin) * i / n
                if (i == 0) path.moveTo(px(x), py(m.cdf(x))) else path.lineTo(px(x), py(m.cdf(x)))
            }
            drawPath(path, Palette.curve, style = Stroke(width = 5f))
        }
        is Discrete -> {
            val k0 = (f.xMin + 0.5).toLong(); val k1 = (f.xMax - 0.5).toLong()
            for (k in k0..k1) {
                val y = py(m.cdfInt(k))
                val sel = region is Region.Ints && k >= region.k0 && k <= region.k1
                val c = if (sel) Palette.shadeSolid else Palette.bar
                drawLine(c, Offset(px(k.toDouble()), y), Offset(px(k + 1.0).coerceAtMost(px(f.xMax)), y), 5f)
                drawCircle(c, 6f, Offset(px(k.toDouble()), y))
            }
        }
    }
    // Event probability. In the CDF view a probability is a HEIGHT, not an area:
    // P(a ≤ X ≤ b) = F(b) − F(a⁻). It is shown as a bar on the y axis from F(a⁻) to F(b),
    // with dashed guides from the curve to the axis and the curve between a and b highlighted.
    val xLo = f.xMin; val xHi = f.xMax
    val dash = PathEffect.dashPathEffect(floatArrayOf(14f, 10f))
    fun guide(x: Double, y: Double) {
        val xc = x.coerceIn(xLo, xHi)
        drawLine(Palette.accent, Offset(px(xc), py(y)), Offset(left, py(y)), 3f, pathEffect = dash)
    }
    fun bar(lo: Double, hi: Double) {
        if (hi > lo) drawRect(Palette.shadeSolid, Offset(left, py(hi)), Size(18f, py(lo) - py(hi)))
    }
    fun continuousEvent(c: Continuous, a: Double, b: Double) {
        val lo = if (a.isFinite()) c.cdf(a) else 0.0
        val hi = if (b.isFinite()) c.cdf(b) else 1.0
        if (!(hi > lo)) return
        val xs = max(a, xLo); val xe = min(b, xHi)
        if (xe > xs) {
            val n = 200
            val seg = Path()
            for (i in 0..n) {
                val x = xs + (xe - xs) * i / n
                if (i == 0) seg.moveTo(px(x), py(c.cdf(x))) else seg.lineTo(px(x), py(c.cdf(x)))
            }
            drawPath(seg, Palette.accent, style = Stroke(width = 8f))
        }
        if (a.isFinite()) guide(a, lo)
        if (b.isFinite()) guide(b, hi)
        bar(lo, hi)
    }
    when (region) {
        is Region.Interval -> if (m is Continuous) continuousEvent(m, region.a, region.b)
        is Region.Tails -> if (m is Continuous) {
            continuousEvent(m, Double.NEGATIVE_INFINITY, -region.c)
            continuousEvent(m, region.c, Double.POSITIVE_INFINITY)
        }
        is Region.Ints -> if (m is Discrete) {
            val lo = if (region.k0 <= m.lo) 0.0 else m.cdfInt(region.k0 - 1)
            val hi = if (region.k1 == Long.MAX_VALUE) 1.0 else m.cdfInt(region.k1)
            if (hi > lo) {
                if (region.k0 > m.lo) guide(region.k0.toDouble(), lo)
                if (region.k1 != Long.MAX_VALUE) guide(region.k1.toDouble(), hi)
                bar(lo, hi)
            }
        }
        else -> {}
    }
    // Event bounds
    val marks = when (region) {
        is Region.Interval -> listOf(region.a, region.b)
        is Region.Tails -> listOf(-region.c, region.c)
        else -> emptyList()
    }.filter { it.isFinite() && it >= f.xMin && it <= f.xMax }
    for (x in marks) drawLine(Palette.accent, Offset(px(x), py(cdfAt(x))), Offset(px(x), bottom), 3f)
}

object Palette {
    val appBar = Color(0xFF1B2125)
    val background = Color(0xFFF6F7F7)
    val field = Color(0xFFEFEFEF)
    val fieldBorder = Color(0xFFBDBDBD)
    val input = Color(0xFF00C4C8)
    val output = Color(0xFFFA8F92)
    val bar = Color(0xFF009B96)
    val curve = Color(0xFF00807C)
    val shade = Color(0xB3FA8F92)
    val shadeSolid = Color(0xFFF07A7E)
    val axis = Color(0xFF555555)
    val axisText = Color(0xFF333333)
    val tooltip = Color(0xFF263238)
    val bottomBar = Color(0xFFEDEFF0)
    val accent = Color(0xFFE5585D)
}
