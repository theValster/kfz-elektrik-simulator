package de.kfzdiagnose.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.kfzdiagnose.app.MinMax
import de.kfzdiagnose.core.meter.DialMode
import de.kfzdiagnose.core.meter.MeterValue
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

private val dialAngles = listOf(-72.0, -36.0, 0.0, 36.0, 72.0) // Grad, 0 = oben, im Uhrzeigersinn

/** Virtuelles Multimeter: LCD-Anzeige, Tasten MIN/MAX und HOLD, Drehschalter. */
@Composable
fun MultimeterView(
    mode: DialMode,
    value: MeterValue,
    minMax: MinMax,
    minValue: Double,
    maxValue: Double,
    hold: Boolean,
    onDial: (DialMode) -> Unit,
    onMinMax: () -> Unit,
    onHold: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(AppColors.MeterBody)
            .padding(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // LCD
        val shown = when {
            mode == DialMode.OFF -> null
            minMax == MinMax.MAX && !maxValue.isNaN() -> value.copy(value = maxValue, overload = false, error = null)
            minMax == MinMax.MIN && !minValue.isNaN() -> value.copy(value = minValue, overload = false, error = null)
            else -> value
        }
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(AppColors.MeterDark)
                .padding(6.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(if (mode == DialMode.OFF) Color(0xFF8E9A7E) else AppColors.Lcd)
                .padding(horizontal = 12.dp, vertical = 6.dp),
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val small = TextStyle(color = AppColors.LcdText, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                if (shown != null) {
                    Text("AUTO", style = small)
                    Text(if (mode == DialMode.AC_VOLT) "AC" else "DC", style = small)
                    if (minMax != MinMax.OFF) Text(minMax.label, style = small)
                    if (hold) Text("HOLD", style = small)
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                Text(
                    shown?.display ?: "",
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.End,
                    style = TextStyle(
                        color = AppColors.LcdText, fontSize = 52.sp,
                        fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold,
                    ),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    shown?.displayUnit ?: "",
                    modifier = Modifier.padding(bottom = 10.dp).width(36.dp),
                    style = TextStyle(color = AppColors.LcdText, fontSize = 20.sp, fontWeight = FontWeight.Bold),
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MeterButton("MIN/MAX", onMinMax)
            MeterButton("HOLD", onHold)
        }
        Dial(mode, onDial)
        Text(
            "Drehschalter antippen zum Umschalten",
            style = TextStyle(fontSize = 11.sp, color = AppColors.MeterDark),
        )
    }
}

@Composable
private fun MeterButton(label: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(containerColor = AppColors.MeterDark, contentColor = Color.White),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp, vertical = 4.dp),
    ) { Text(label, fontSize = 12.sp) }
}

@Composable
private fun Dial(mode: DialMode, onDial: (DialMode) -> Unit) {
    val tm = rememberTextMeasurer()
    val modes = DialMode.entries
    Box(Modifier.fillMaxWidth().height(170.dp)) {
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(170.dp)
                .pointerInput(Unit) {
                    detectTapGestures { tap ->
                        val c = Offset(size.width / 2f, size.height * 0.62f)
                        val d = tap - c
                        val deg = atan2(d.x.toDouble(), -d.y.toDouble()) * 180 / PI
                        val i = dialAngles.indices.minBy { kotlin.math.abs(dialAngles[it] - deg) }
                        onDial(modes[i])
                    }
                },
        ) {
            val c = Offset(size.width / 2f, size.height * 0.62f)
            val r = 48.dp.toPx()
            fun at(deg: Double, radius: Float) = c + Offset(
                (sin(deg * PI / 180) * radius).toFloat(), (-cos(deg * PI / 180) * radius).toFloat(),
            )
            modes.forEachIndexed { i, m ->
                val selected = m == mode
                val layout = tm.measure(
                    m.label,
                    TextStyle(
                        fontSize = if (selected) 15.sp else 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (selected) AppColors.Plus else AppColors.MeterDark,
                    ),
                )
                val p = at(dialAngles[i], r + 34.dp.toPx())
                drawText(layout, topLeft = p - Offset(layout.size.width / 2f, layout.size.height / 2f))
                drawCircle(AppColors.MeterDark, 2.5.dp.toPx(), at(dialAngles[i], r + 12.dp.toPx()))
            }
            drawCircle(Color(0xFF37474F), r, c)
            drawCircle(Color(0xFF546E7A), r * 0.78f, c)
            drawCircle(Color.Black, r, c, style = Stroke(2.dp.toPx()))
            val angle = dialAngles[modes.indexOf(mode)]
            drawLine(Color.White, at(angle, r * 0.2f), at(angle, r * 0.95f), 7.dp.toPx(), StrokeCap.Round)
        }
    }
}
