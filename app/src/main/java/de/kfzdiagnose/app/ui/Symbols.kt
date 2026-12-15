package de.kfzdiagnose.app.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.kfzdiagnose.core.circuit.SymbolKind
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Zeichnet ein Schaltzeichen (angelehnt an DIN EN 60617) in das Rechteck [tl]..[br].
 * [pins] sind die Anschlusspunkte auf dem Rahmen; von dort werden Zuleitungen zum Zeichen gezogen.
 */
fun DrawScope.drawSymbol(
    tm: TextMeasurer,
    kind: SymbolKind,
    tl: Offset,
    br: Offset,
    pins: List<Offset>,
    color: Color,
    accent: Color,
) {
    val w = br.x - tl.x
    val h = br.y - tl.y
    val c = Offset(tl.x + w / 2, tl.y + h / 2)
    val sw = 2.dp.toPx()
    fun line(a: Offset, b: Offset, width: Float = sw) = drawLine(color, a, b, width, StrokeCap.Round)
    fun poly(p: List<Offset>) { for (i in 0 until p.size - 1) line(p[i], p[i + 1]) }
    fun onTopOrBottom(p: Offset) = abs(p.y - tl.y) < 2f || abs(p.y - br.y) < 2f
    /** Zuleitung vom Anschluss zum Zielpunkt: zuerst senkrecht (oben/unten) bzw. waagerecht (links/rechts). */
    fun lead(pin: Offset, target: Offset) =
        if (onTopOrBottom(pin)) poly(listOf(pin, Offset(pin.x, target.y), target)) else poly(listOf(pin, Offset(target.x, pin.y), target))
    /** Zuleitung bis zur Kreislinie. */
    fun leadToCircle(pin: Offset, center: Offset, r: Float) {
        if (onTopOrBottom(pin)) {
            val dx = pin.x - center.x
            if (abs(dx) < r * 0.9f) {
                val y = center.y + (if (pin.y < center.y) -1 else 1) * sqrt(r * r - dx * dx)
                line(pin, Offset(pin.x, y))
            } else poly(listOf(pin, Offset(pin.x, center.y), Offset(center.x + (if (dx < 0) -r else r), center.y)))
        } else {
            val dy = pin.y - center.y
            if (abs(dy) < r * 0.9f) {
                val x = center.x + (if (pin.x < center.x) -1 else 1) * sqrt(r * r - dy * dy)
                line(pin, Offset(x, pin.y))
            } else poly(listOf(pin, Offset(center.x, pin.y), Offset(center.x, center.y + (if (dy < 0) -r else r))))
        }
    }
    fun text(s: String, at: Offset, size: Int, col: Color = color) {
        val l = tm.measure(s, TextStyle(color = col, fontSize = size.sp, fontWeight = FontWeight.Bold))
        drawText(l, topLeft = at - Offset(l.size.width / 2f, l.size.height / 2f))
    }

    when (kind) {
        SymbolKind.BATTERY -> {
            val gap = 7.dp.toPx()
            val plus = Offset(c.x - gap, c.y); val minus = Offset(c.x + gap, c.y)
            pins.getOrNull(0)?.let { lead(it, plus) }
            pins.getOrNull(1)?.let { lead(it, minus) }
            line(Offset(plus.x, c.y - h * 0.28f), Offset(plus.x, c.y + h * 0.28f), 2.5.dp.toPx())
            line(Offset(minus.x, c.y - h * 0.14f), Offset(minus.x, c.y + h * 0.14f), 6.dp.toPx())
            text("+", Offset(plus.x - 9.dp.toPx(), c.y - h * 0.3f), 11)
            text("−", Offset(minus.x + 9.dp.toPx(), c.y - h * 0.3f), 11)
        }
        SymbolKind.STARTER -> {
            val p30 = pins[0]; val p50 = pins[1]; val p31 = pins[2]
            val r = min(w * 0.16f, h * 0.30f)
            val m = Offset(tl.x + w * 0.42f, c.y + h * 0.05f)
            val coilTop = Offset(p50.x, c.y - h * 0.22f); val coilBottom = Offset(p50.x, c.y + h * 0.18f)
            val rail = br.y - 5.dp.toPx()
            // Hauptstrom: 30 über den Schaltkontakt des Magnetschalters zum Motor
            val contactTop = Offset(p30.x, c.y - h * 0.18f)
            line(p30, contactTop)
            line(contactTop, Offset(p30.x + 7.dp.toPx(), c.y - h * 0.02f)) // offener Kontakt
            poly(listOf(Offset(p30.x, c.y + h * 0.02f), Offset(p30.x, m.y), Offset(m.x - r, m.y)))
            drawCircle(color, r, m, style = Stroke(sw))
            text("M", m, 13)
            // Magnetschalter-Wicklung an 50
            line(p50, coilTop)
            drawRect(color, Offset(p50.x - 5.dp.toPx(), coilTop.y), Size(10.dp.toPx(), coilBottom.y - coilTop.y))
            // Wirkverbindung Wicklung ↔ Kontakt
            drawLine(color, Offset(p50.x - 5.dp.toPx(), c.y - h * 0.02f), Offset(p30.x + 8.dp.toPx(), c.y - h * 0.08f),
                1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)))
            // Rückleitung über das Gehäuse (31)
            poly(listOf(coilBottom, Offset(p50.x, rail), Offset(p31.x, rail)))
            poly(listOf(Offset(m.x, m.y + r), Offset(m.x, rail), Offset(p31.x, rail), p31))
        }
        SymbolKind.GENERATOR -> {
            val r = min(w, h) * 0.30f
            pins.forEach { leadToCircle(it, c, r) }
            drawCircle(color, r, c, style = Stroke(sw))
            text("G", Offset(c.x, c.y - r * 0.25f), 14)
            text("3~", Offset(c.x, c.y + r * 0.42f), 10)
            // Gleichrichter-Diode rechts neben dem Generator
            val d = Offset(c.x + r + 12.dp.toPx(), c.y)
            val s = 6.dp.toPx()
            val tri = Path().apply { moveTo(d.x - s, d.y - s); lineTo(d.x - s, d.y + s); lineTo(d.x + s * 0.6f, d.y); close() }
            drawPath(tri, color)
            line(Offset(d.x + s * 0.6f, d.y - s), Offset(d.x + s * 0.6f, d.y + s))
            line(Offset(c.x + r, c.y), Offset(d.x - s, d.y), 1.5.dp.toPx())
        }
        SymbolKind.IGNITION_COIL -> {
            val p15 = pins[0]; val p1 = pins[1]; val p4 = pins[2]
            val px = tl.x + w * 0.34f; val sx = tl.x + w * 0.64f
            val bar = 7.dp.toPx()
            lead(p15, Offset(px, p15.y)); lead(p1, Offset(px, p1.y))
            drawRect(color, Offset(px - bar / 2, p15.y), Size(bar, p1.y - p15.y))
            val top = p15.y - h * 0.08f
            drawRect(color, Offset(sx - bar / 2, top), Size(bar, p1.y - top))
            // Eisenkern
            line(Offset(tl.x + w * 0.47f, top), Offset(tl.x + w * 0.47f, p1.y), 1.5.dp.toPx())
            line(Offset(tl.x + w * 0.51f, top), Offset(tl.x + w * 0.51f, p1.y), 1.5.dp.toPx())
            // Sekundär: oben zu Kl. 4, unten an Kl. 1 (Sparschaltung)
            poly(listOf(Offset(sx, top), Offset(tl.x + w * 0.84f, top), Offset(tl.x + w * 0.84f, p4.y), p4))
            poly(listOf(Offset(sx, p1.y), Offset(sx, p1.y + h * 0.08f), Offset(px, p1.y + h * 0.08f), Offset(px, p1.y)))
        }
        SymbolKind.SPARK_PLUG -> {
            val pin = pins[0]; val gnd = pins[1]
            val gap = 4.dp.toPx()
            poly(listOf(pin, Offset(c.x, pin.y), Offset(c.x, c.y - gap)))
            line(Offset(c.x - 6.dp.toPx(), c.y - gap), Offset(c.x + 6.dp.toPx(), c.y - gap), 3.dp.toPx())
            line(Offset(c.x - 6.dp.toPx(), c.y + gap), Offset(c.x + 6.dp.toPx(), c.y + gap), 3.dp.toPx())
            line(Offset(c.x, c.y + gap), gnd)
            text("⚡", Offset(c.x + 13.dp.toPx(), c.y), 10, accent)
        }
        SymbolKind.LAMP -> {
            val r = min(w, h) * 0.32f
            pins.forEach { leadToCircle(it, c, r) }
            drawCircle(color, r, c, style = Stroke(sw))
            val k = r * 0.7071f
            line(Offset(c.x - k, c.y - k), Offset(c.x + k, c.y + k))
            line(Offset(c.x - k, c.y + k), Offset(c.x + k, c.y - k))
        }
        SymbolKind.RESISTOR -> {
            val rw = w * 0.5f; val rh = min(h * 0.4f, 16.dp.toPx())
            pins.forEach { lead(it, Offset(if (it.x < c.x) c.x - rw / 2 else c.x + rw / 2, c.y)) }
            drawRect(color, Offset(c.x - rw / 2, c.y - rh / 2), Size(rw, rh), style = Stroke(sw))
        }
        SymbolKind.SWITCH -> {
            val a = Offset(c.x - w * 0.18f, c.y); val b = Offset(c.x + w * 0.18f, c.y)
            pins.getOrNull(0)?.let { lead(it, a) }
            pins.getOrNull(1)?.let { lead(it, b) }
            drawCircle(color, 2.5.dp.toPx(), a); drawCircle(color, 2.5.dp.toPx(), b)
            line(a, Offset(b.x - 3.dp.toPx(), c.y - min(h * 0.35f, 12.dp.toPx())))
        }
    }
}
