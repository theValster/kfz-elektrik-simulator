package de.kfzdiagnose.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.kfzdiagnose.core.meter.MeterValue
import de.kfzdiagnose.core.model.Quantity
import de.kfzdiagnose.core.model.Reading
import de.kfzdiagnose.core.procedure.Limits

/** Verlauf der letzten Sekunden, optional mit Sollwert-Linien. */
@Composable
fun LiveChart(
    readings: List<Reading>,
    quantity: Quantity,
    nowMs: Long,
    windowMs: Long,
    limits: Limits? = null,
    modifier: Modifier = Modifier,
) {
    val tm = rememberTextMeasurer()
    val dc = LocalDrawColors.current
    val pts = readings.filter { it.quantity == quantity && !it.overload && !it.error && !it.value.isNaN() }
    Canvas(modifier.fillMaxWidth().height(170.dp)) {
        val left = 52.dp.toPx(); val bottom = size.height - 18.dp.toPx(); val top = 8.dp.toPx()
        val right = size.width - 8.dp.toPx()
        drawRect(dc.canvas)
        val axisStyle = TextStyle(fontSize = 10.sp, color = dc.chartText)
        if (pts.isEmpty() || quantity == Quantity.NONE) {
            val l = tm.measure("Noch keine Messwerte. Drehschalter einstellen und Spitzen setzen.", axisStyle)
            drawText(l, topLeft = Offset((size.width - l.size.width) / 2, size.height / 2 - l.size.height / 2))
            return@Canvas
        }
        val lines = listOfNotNull(limits?.okMin, limits?.okMax).filter { it.isFinite() }
        var lo = (pts.minOf { it.value }).coerceAtMost(lines.minOrNull() ?: Double.MAX_VALUE)
        var hi = (pts.maxOf { it.value }).coerceAtLeast(lines.maxOrNull() ?: -Double.MAX_VALUE)
        val minSpan = when (quantity) { Quantity.DC_CURRENT -> 10.0; Quantity.RESISTANCE -> 1.0; else -> 0.2 }
        if (hi - lo < minSpan) { val m = (hi + lo) / 2; lo = m - minSpan / 2; hi = m + minSpan / 2 }
        val pad = (hi - lo) * 0.08; lo -= pad; hi += pad
        fun x(t: Long) = right - (nowMs - t).toFloat() / windowMs * (right - left)
        fun y(v: Double) = (bottom - (v - lo) / (hi - lo) * (bottom - top)).toFloat()

        drawLine(dc.chartAxis, Offset(left, top), Offset(left, bottom), 1.dp.toPx())
        drawLine(dc.chartAxis, Offset(left, bottom), Offset(right, bottom), 1.dp.toPx())
        for (v in listOf(lo + pad, hi - pad)) {
            val l = tm.measure(MeterValue.format(v, quantity) + " " + quantity.unit, axisStyle)
            drawText(l, topLeft = Offset(left - l.size.width - 4.dp.toPx(), y(v) - l.size.height / 2))
        }
        val tl = tm.measure("−${windowMs / 1000} s", axisStyle)
        drawText(tl, topLeft = Offset(left, bottom + 2.dp.toPx()))
        val tn = tm.measure("jetzt", axisStyle)
        drawText(tn, topLeft = Offset(right - tn.size.width, bottom + 2.dp.toPx()))

        lines.forEach { v ->
            drawLine(
                AppColors.Ok, Offset(left, y(v)), Offset(right, y(v)), 1.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)),
            )
        }
        val path = Path()
        pts.forEachIndexed { i, r ->
            val px = x(r.timestampMs).coerceAtLeast(left); val py = y(r.value)
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        drawPath(path, dc.chartLine, style = Stroke(2.5.dp.toPx()))
    }
}
