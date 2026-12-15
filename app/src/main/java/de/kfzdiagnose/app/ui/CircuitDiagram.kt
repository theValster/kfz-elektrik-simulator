package de.kfzdiagnose.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.kfzdiagnose.core.circuit.Pt
import de.kfzdiagnose.core.circuit.Shape
import de.kfzdiagnose.core.circuit.VirtualCircuit
import de.kfzdiagnose.core.circuit.WireKind
import de.kfzdiagnose.core.meter.MeterSetup

/**
 * Schaltbild des gewählten Kreises. Antippen eines Messpunkts setzt das gewählte Werkzeug
 * (rote/schwarze Spitze), Antippen einer orangen Zangen-Stelle legt die Stromzange an.
 */
@Composable
fun CircuitDiagram(
    circuit: VirtualCircuit,
    setup: MeterSetup,
    batteryConnected: Boolean,
    onPoint: (String) -> Unit,
    onClamp: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tm = rememberTextMeasurer()
    val dc = LocalDrawColors.current
    Canvas(
        modifier
            .aspectRatio(circuit.aspect, matchHeightConstraintsFirst = true)
            .pointerInput(circuit) {
                detectTapGestures { tap ->
                    val w = size.width.toFloat(); val h = size.height.toFloat()
                    fun Pt.px() = Offset(x * w, y * h)
                    val maxDist = 30.dp.toPx()
                    val point = circuit.points.minByOrNull { (it.pos.px() - tap).getDistance() }
                    val clamp = circuit.clamps.minByOrNull { (it.pos.px() - tap).getDistance() }
                    val dp = point?.let { (it.pos.px() - tap).getDistance() } ?: Float.MAX_VALUE
                    val dc = clamp?.let { (it.pos.px() - tap).getDistance() } ?: Float.MAX_VALUE
                    when {
                        dp <= dc && dp < maxDist -> onPoint(point!!.id)
                        dc < maxDist -> onClamp(clamp!!.id)
                    }
                }
            },
    ) {
        drawRoundRect(dc.canvas, cornerRadius = CornerRadius(16.dp.toPx()))
        fun Pt.px() = Offset(x * size.width, y * size.height)

        // Kabel zuerst, damit Bauteile und Messpunkte darüber liegen
        circuit.shapes.filterIsInstance<Shape.Wire>().forEach { wire ->
            val path = Path().apply {
                wire.points.forEachIndexed { i, p -> if (i == 0) moveTo(p.px().x, p.px().y) else lineTo(p.px().x, p.px().y) }
            }
            val disconnected = !batteryConnected
            drawPath(
                path, wireColor(wire.kind, dc).copy(alpha = if (disconnected) 0.45f else 1f),
                style = Stroke(
                    width = 4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round,
                    pathEffect = if (wire.kind == WireKind.HIGH_VOLTAGE) PathEffect.dashPathEffect(floatArrayOf(12f, 8f)) else null,
                ),
            )
        }
        circuit.shapes.forEach { s ->
            when (s) {
                is Shape.Box -> drawBox(tm, dc, s.topLeft.px(), s.bottomRight.px(), s.label, s.sublabel)
                is Shape.Ground -> {
                    drawGround(s.pos.px(), dc.groundWire)
                    drawLabel(tm, "31", s.pos.px() + Offset(20.dp.toPx(), 4.dp.toPx()), dc.boxSubText, 10)
                }
                is Shape.Symbol -> {
                    val tl = s.topLeft.px(); val br = s.bottomRight.px()
                    drawRoundRect(
                        dc.boxStroke, tl, Size(br.x - tl.x, br.y - tl.y), CornerRadius(6.dp.toPx()),
                        style = Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))),
                    )
                    drawSymbol(tm, s.kind, tl, br, s.pins.map { it.px() }, dc.boxText, AppColors.HighVoltage)
                    val caption = listOf(s.code, s.label).filter { it.isNotBlank() }.joinToString(" ")
                    val l = tm.measure(caption, TextStyle(color = dc.boxSubText, fontSize = 9.sp, fontWeight = FontWeight.Medium))
                    drawText(l, topLeft = Offset(tl.x + 4.dp.toPx(), br.y - l.size.height - 2.dp.toPx()))
                }
                is Shape.Wire -> {}
            }
        }
        if (!batteryConnected) {
            drawLabel(tm, "Batterie abgeklemmt", Pt(0.18f, 0.90f).px(), AppColors.Fail, 11)
        }

        // Zangen-Stellen
        circuit.clamps.forEach { c ->
            val p = c.pos.px()
            val attached = setup.clamp == c.id
            drawCircle(AppColors.Clamp, radius = (if (attached) 14 else 7).dp.toPx(), center = p,
                style = if (attached) Stroke(5.dp.toPx()) else Stroke(2.dp.toPx()))
            if (attached) drawLabel(tm, "A", p, AppColors.Clamp, 12, bold = true)
        }

        // Messpunkte
        circuit.points.forEach { tp ->
            val p = tp.pos.px()
            val ring = if (tp.highVoltage) (if (dc.dark) Color(0xFFCE93D8) else AppColors.HighVoltage) else dc.pointRing
            drawCircle(dc.pointFill, 8.dp.toPx(), p)
            drawCircle(ring, 8.dp.toPx(), p, style = Stroke(2.dp.toPx()))
            drawLabel(tm, (if (tp.highVoltage) "⚡" else "") + tp.short, p + Offset(0f, -17.dp.toPx()), ring, 11, bold = true)
        }

        // Messspitzen
        val red = setup.red?.let { id -> circuit.points.firstOrNull { it.id == id } }
        val black = setup.black?.let { id -> circuit.points.firstOrNull { it.id == id } }
        val shift = if (red != null && red == black) 7.dp.toPx() else 0f
        red?.let { drawProbe(it.pos.px() + Offset(-shift, 0f), AppColors.Plus) }
        black?.let { drawProbe(it.pos.px() + Offset(shift, 0f), dc.probeBlack, outline = dc.dark) }
    }
}

private fun wireColor(k: WireKind, dc: DrawColors) = when (k) {
    WireKind.PLUS -> AppColors.Plus
    WireKind.GROUND -> dc.groundWire
    WireKind.CONTROL -> AppColors.Control
    WireKind.HIGH_VOLTAGE -> AppColors.HighVoltage
}

private fun DrawScope.drawProbe(c: Offset, color: Color, outline: Boolean = false) {
    drawCircle(color, 7.dp.toPx(), c)
    if (outline) drawCircle(Color.White, 7.dp.toPx(), c, style = Stroke(1.5.dp.toPx()))
    drawCircle(Color.White, 3.dp.toPx(), c)
    drawLine(color, c, c + Offset(10.dp.toPx(), 16.dp.toPx()), strokeWidth = 4.dp.toPx(), cap = StrokeCap.Round)
}

private fun DrawScope.drawBox(tm: TextMeasurer, dc: DrawColors, tl: Offset, br: Offset, label: String, sub: String) {
    val size = Size(br.x - tl.x, br.y - tl.y)
    drawRoundRect(dc.boxFill, tl, size, CornerRadius(8.dp.toPx()))
    drawRoundRect(dc.boxStroke, tl, size, CornerRadius(8.dp.toPx()), style = Stroke(1.5.dp.toPx()))
    val center = Offset(tl.x + size.width / 2, tl.y + size.height / 2)
    if (sub.isBlank()) drawLabel(tm, label, center, dc.boxText, 11)
    else {
        drawLabel(tm, label, center + Offset(0f, -7.dp.toPx()), dc.boxText, 11)
        drawLabel(tm, sub, center + Offset(0f, 8.dp.toPx()), dc.boxSubText, 10)
    }
}

private fun DrawScope.drawGround(p: Offset, c: Color) {
    val w = 4.dp.toPx()
    drawLine(c, p + Offset(-12.dp.toPx(), 0f), p + Offset(12.dp.toPx(), 0f), w)
    drawLine(c, p + Offset(-8.dp.toPx(), 5.dp.toPx()), p + Offset(8.dp.toPx(), 5.dp.toPx()), w)
    drawLine(c, p + Offset(-4.dp.toPx(), 10.dp.toPx()), p + Offset(4.dp.toPx(), 10.dp.toPx()), w)
}

private fun DrawScope.drawLabel(tm: TextMeasurer, text: String, center: Offset, color: Color, sizeSp: Int, bold: Boolean = false) {
    val layout = tm.measure(text, TextStyle(color = color, fontSize = sizeSp.sp, fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium))
    drawText(layout, topLeft = center - Offset(layout.size.width / 2f, layout.size.height / 2f))
}

/** Massezeichen, auch für die Legende. */
fun DrawScope.drawGroundSymbol(p: Offset, c: Color) = drawGround(p, c)
