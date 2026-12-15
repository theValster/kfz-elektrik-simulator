package de.kfzdiagnose.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.kfzdiagnose.app.Tool
import de.kfzdiagnose.core.circuit.Controls
import de.kfzdiagnose.core.circuit.KeyPosition
import de.kfzdiagnose.core.circuit.VehicleState
import de.kfzdiagnose.core.circuit.VirtualCircuit
import de.kfzdiagnose.core.meter.MeterSetup

/** Werkzeugwahl in einer Zeile plus Übersicht, wo Spitzen und Zange sitzen. */
@Composable
fun ToolBar(circuit: VirtualCircuit, tool: Tool, setup: MeterSetup, onTool: (Tool) -> Unit, onRemove: () -> Unit) {
    Column {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Tool.entries.forEach { t ->
                FilterChip(selected = tool == t, onClick = { onTool(t) }, label = { Text(t.label, fontSize = 12.sp) })
            }
            OutlinedButton(onClick = onRemove, modifier = Modifier.height(32.dp)) { Text("Alles abnehmen", fontSize = 12.sp) }
        }
        val red = setup.red?.let { circuit.point(it).label } ?: "–"
        val black = setup.black?.let { circuit.point(it).label } ?: "–"
        val clamp = setup.clamp?.let { circuit.clamp(it).label } ?: "–"
        Text(
            "Rot: $red  ·  Schwarz: $black  ·  Zange: $clamp",
            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Zündschloss, START (gedrückt halten), Drehzahl, Verbraucher, Batterie – alles in einer Zeile. */
@Composable
fun VehicleControls(
    controls: Controls,
    vehicle: VehicleState,
    status: List<String>,
    onKey: (KeyPosition) -> Unit,
    onStartPressed: () -> Unit,
    onStartReleased: () -> Unit,
    onRpm: (Int) -> Unit,
    onLoads: (Boolean) -> Unit,
    onBattery: (Boolean) -> Unit,
) {
    Column {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            FilterChip(
                selected = vehicle.key == KeyPosition.OFF, enabled = vehicle.batteryConnected,
                onClick = { onKey(KeyPosition.OFF) }, label = { Text("Aus", fontSize = 12.sp) },
            )
            FilterChip(
                selected = vehicle.key == KeyPosition.IGNITION, enabled = vehicle.batteryConnected,
                onClick = { onKey(KeyPosition.IGNITION) }, label = { Text("Zündung", fontSize = 12.sp) },
            )
            if (controls.canCrank) StartButton(
                enabled = vehicle.batteryConnected,
                active = vehicle.key == KeyPosition.START,
                onDown = onStartPressed, onUp = onStartReleased,
            )
            if (controls.rpm && vehicle.key == KeyPosition.RUNNING) {
                Text("${vehicle.rpm} /min", fontSize = 12.sp, modifier = Modifier.width(64.dp))
                Slider(
                    value = vehicle.rpm.toFloat(), onValueChange = { onRpm((it / 50).toInt() * 50) },
                    valueRange = 800f..4000f, modifier = Modifier.width(150.dp),
                )
            }
            if (controls.loads) {
                Switch(checked = vehicle.loadsOn, onCheckedChange = onLoads, modifier = Modifier.scale(0.8f))
                Text("Verbraucher", fontSize = 12.sp)
            }
            Switch(checked = vehicle.batteryConnected, onCheckedChange = onBattery, modifier = Modifier.scale(0.8f))
            Text("Batterie angeklemmt", fontSize = 12.sp)
        }
        Text(
            status.joinToString("  ·  ").ifEmpty { "Zündung aus" },
            fontSize = 12.sp, fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun StartButton(enabled: Boolean, active: Boolean, onDown: () -> Unit, onUp: () -> Unit) {
    val bg = when {
        !enabled -> Color(0xFFBDBDBD)
        active -> Color(0xFFB71C1C)
        else -> Color(0xFFD32F2F)
    }
    Box(
        Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(bg)
            .height(32.dp)
            .pointerInput(enabled) {
                if (enabled) detectTapGestures(onPress = {
                    onDown()
                    tryAwaitRelease()
                    onUp()
                })
            }
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(if (active) "STARTET …" else "START (halten)", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
    }
}
