@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package de.kfzdiagnose.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.kfzdiagnose.app.AppMode
import de.kfzdiagnose.app.SimViewModel
import de.kfzdiagnose.app.ThemeMode
import de.kfzdiagnose.app.UiState
import de.kfzdiagnose.core.circuit.StarterCircuit
import de.kfzdiagnose.core.export.CsvExporter
import de.kfzdiagnose.core.procedure.EngineType

/** Einstieg der App. [onShare] bekommt Dateiname und CSV-Inhalt (Android: Teilen-Dialog). */
@Composable
fun AppRoot(vm: SimViewModel, onShare: (String, String) -> Unit) {
    val s by vm.ui.collectAsState()
    AppTheme(s.theme) {
        if (s.mode == AppMode.HOME) HomeScreen(s, vm) else WorkshopScreen(s, vm, onShare)
    }
}

@Composable
fun HomeScreen(s: UiState, vm: SimViewModel) {
    Scaffold(topBar = { TopAppBar(title = { Text("KFZ-Elektrik Simulator") }) }) { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                "Üben mit virtuellem Multimeter am virtuellen Fahrzeug. Kein echtes Messgerät, kein Auto nötig.",
                fontSize = 14.sp,
            )
            Text("1. Stromkreis wählen", style = MaterialTheme.typography.titleMedium)
            SimViewModel.circuits.forEach { c ->
                val selected = c == s.circuit
                Card(
                    onClick = { vm.selectCircuit(c) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                    ),
                ) {
                    Column(Modifier.padding(14.dp)) {
                        Text((if (selected) "● " else "○ ") + c.title, fontWeight = FontWeight.Bold)
                        Text(c.description, fontSize = 13.sp)
                        Text("${c.scenarios.size - 1} Fehlerbilder, ${c.steps(s.engine).size} Prüfschritte", fontSize = 12.sp)
                    }
                }
            }
            if (s.circuit == StarterCircuit) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    EngineType.entries.forEach { e ->
                        FilterChip(selected = s.engine == e, onClick = { vm.setEngine(e) }, label = { Text(e.label) })
                    }
                }
            }
            Text("2. Modus wählen", style = MaterialTheme.typography.titleMedium)
            Button(onClick = vm::openFree, modifier = Modifier.fillMaxWidth()) { Text("Freies Messen") }
            Button(onClick = { vm.openGuided(randomFault = false) }, modifier = Modifier.fillMaxWidth()) {
                Text("Geführte Prüfung")
            }
            OutlinedButton(onClick = { vm.openGuided(randomFault = true) }, modifier = Modifier.fillMaxWidth()) {
                Text("Geführte Prüfung mit verstecktem Fehler")
            }
            OutlinedButton(onClick = vm::openQuiz, modifier = Modifier.fillMaxWidth()) { Text("Fehlersuche (Fehler finden)") }
            Text("Design", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeMode.entries.forEach { t ->
                    FilterChip(selected = s.theme == t, onClick = { vm.setTheme(t) }, label = { Text(t.label) })
                }
            }
            Text(
                "Sollwerte sind Werkstatt-Richtwerte für 12-V-Pkw. Im echten Auto gelten die Herstellerangaben.",
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun WorkshopScreen(s: UiState, vm: SimViewModel, onShare: (String, String) -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("${s.circuit.title} · ${s.mode.label}", fontSize = 17.sp) },
                navigationIcon = { TextButton(onClick = vm::goHome) { Text("‹ Zurück") } },
            )
        },
    ) { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (s.mode) {
                AppMode.FREE -> FreePanel(
                    s, vm::selectScenario, vm::toggleFreeRecording,
                    onExport = { onShare("messung_${s.circuit.id}.csv", CsvExporter.readings(s.freeRecord, s.circuit.title)) },
                )
                AppMode.GUIDED -> GuidedPanel(
                    s, vm::startStepRecording, vm::finishStepRecording, vm::repeatStep, vm::nextStep,
                    onExport = { onShare("pruefung_${s.circuit.id}.csv", CsvExporter.summary(s.guided.results)) },
                    onRestart = { vm.openGuided(randomFault = s.randomFault) },
                )
                AppMode.QUIZ -> QuizPanel(s, vm::submitDiagnosis, vm::newQuizCase)
                AppMode.HOME -> {}
            }
            CircuitDiagram(s.circuit, s.setup, s.vehicle.batteryConnected, vm::tapTestPoint, vm::tapClamp)
            ToolBar(s.circuit, s.tool, s.setup, vm::selectTool, vm::removeProbes)
            MultimeterView(
                s.setup.mode, s.meter, s.minMax, s.minValue, s.maxValue, s.hold,
                vm::setDial, vm::cycleMinMax, vm::toggleHold,
            )
            s.meter.error?.let { Text("⚠ $it", color = AppColors.Fail, fontWeight = FontWeight.Bold, fontSize = 13.sp) }
            VehicleControls(
                s.circuit.controls, s.vehicle, s.status,
                vm::setKey, vm::startPressed, vm::startReleased, vm::setRpm, vm::setLoads, vm::setBatteryConnected,
            )
            Text("Verlauf", style = MaterialTheme.typography.titleMedium)
            val limits = s.guided.step?.takeIf { s.mode == AppMode.GUIDED && it.quantity == s.meter.quantity }?.limits
            LiveChart(s.history, s.meter.quantity, s.nowMs, SimViewModel.HISTORY_MS, limits)
        }
    }
}
