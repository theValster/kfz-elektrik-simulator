package de.kfzdiagnose.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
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

/** Werkzeugwahl: welche Spitze wird beim Antippen gesetzt, plus Übersicht des Aufbaus. */
@Composable
fun ToolBar(circuit: VirtualCircuit, tool: Tool, setup: MeterSetup, onTool: (Tool) -> Unit, onRemove: () -> Unit) {
    Column {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Tool.entries.forEach { t ->
                FilterChip(selected = tool == t, onClick = { onTool(t) }, label = { Text(t.label) })
            }
            OutlinedButton(onClick = onRemove) { Text("Alles abnehmen") }
        }
        val red = setup.red?.let { circuit.point(it).label } ?: "–"
        val black = setup.black?.let { circuit.point(it).label } ?: "–"
        val clamp = setup.clamp?.let { circuit.clamp(it).label } ?: "–"
        Text("Rot: $red   ·   Schwarz: $black", fontSize = 13.sp)
        if (circuit.clamps.isNotEmpty()) Text("Zange: $clamp", fontSize = 13.sp)
        Text(
            when (tool) {
                Tool.CLAMP -> "Tippe auf einen orangen Kreis, um die Stromzange anzulegen."
                Tool.RED -> "Tippe auf einen Messpunkt, um die rote Spitze zu setzen (nochmal tippen = abnehmen)."
                Tool.BLACK -> "Tippe auf einen Messpunkt, um die schwarze Spitze zu setzen (nochmal tippen = abnehmen)."
            },
            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Zündschloss, Startknopf (gedrückt halten), Drehzahl, Verbraucher, Batterie abklemmen. */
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
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Fahrzeug", style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            FilterChip(
                selected = vehicle.key == KeyPosition.OFF, enabled = vehicle.batteryConnected,
                onClick = { onKey(KeyPosition.OFF) }, label = { Text("Aus") },
            )
            FilterChip(
                selected = vehicle.key == KeyPosition.IGNITION, enabled = vehicle.batteryConnected,
                onClick = { onKey(KeyPosition.IGNITION) }, label = { Text("Zündung") },
            )
            if (controls.canCrank) StartButton(
                enabled = vehicle.batteryConnected,
                active = vehicle.key == KeyPosition.START,
                onDown = onStartPressed, onUp = onStartReleased,
            )
        }
        status.forEach { Text("▸ $it", fontSize = 13.sp, fontWeight = FontWeight.Medium) }
        if (controls.rpm && vehicle.key == KeyPosition.RUNNING) {
            Text("Drehzahl: ${vehicle.rpm} /min", fontSize = 13.sp)
            Slider(
                value = vehicle.rpm.toFloat(), onValueChange = { onRpm((it / 50).toInt() * 50) },
                valueRange = 800f..4000f,
            )
        }
        if (controls.loads) Row(verticalAlignment = Alignment.CenterVertically) {
            Switch(checked = vehicle.loadsOn, onCheckedChange = onLoads)
            Text("  Verbraucher an (Licht, Gebläse, Heckscheibe)", fontSize = 13.sp)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Switch(checked = vehicle.batteryConnected, onCheckedChange = onBattery)
            Text("  Batterie angeklemmt", fontSize = 13.sp)
        }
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
            .clip(RoundedCornerShape(20.dp))
            .background(bg)
            .height(40.dp)
            .pointerInput(enabled) {
                if (enabled) detectTapGestures(onPress = {
                    onDown()
                    tryAwaitRelease()
                    onUp()
                })
            }
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(if (active) "STARTET …" else "START (halten)", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
    }
}
