package de.kfzdiagnose.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.kfzdiagnose.app.UiState
import de.kfzdiagnose.core.circuit.Scenario
import de.kfzdiagnose.core.procedure.StepMode
import de.kfzdiagnose.core.procedure.StepResult

@Composable
private fun PanelCard(content: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { content() }
    }
}

/** Freies Messen: Fehlerbild frei wählbar, Aufzeichnung als CSV. */
@Composable
fun FreePanel(
    s: UiState,
    onScenario: (Scenario) -> Unit,
    onToggleRecord: () -> Unit,
    onExport: () -> Unit,
) = PanelCard {
    Text("Fehlerbild einstellen", style = MaterialTheme.typography.titleMedium)
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        s.circuit.scenarios.forEach { sc ->
            FilterChip(selected = sc == s.scenario, onClick = { onScenario(sc) }, label = { Text(sc.title) })
        }
    }
    Text("Symptom: ${s.scenario.symptom}", fontSize = 13.sp)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = onToggleRecord) { Text(if (s.freeRecording) "■ Aufzeichnung stoppen" else "● Aufzeichnen") }
        OutlinedButton(onClick = onExport, enabled = s.freeRecord.isNotEmpty() && !s.freeRecording) { Text("CSV teilen") }
    }
    if (s.freeRecord.isNotEmpty()) Text("${s.freeRecord.size} Messwerte aufgezeichnet", fontSize = 12.sp)
}

/** Geführte Prüfung: Schritt für Schritt mit Aufbau-Check, Aufzeichnung und Bewertung. */
@Composable
fun GuidedPanel(
    s: UiState,
    onStart: () -> Unit,
    onFinish: () -> Unit,
    onRepeat: () -> Unit,
    onNext: () -> Unit,
    onExport: () -> Unit,
    onRestart: () -> Unit,
) = PanelCard {
    val g = s.guided
    if (g.finished) {
        Text("Prüfung abgeschlossen", style = MaterialTheme.typography.titleMedium)
        g.results.forEach { ResultRow(it) }
        if (s.randomFault) {
            Text("Versteckter Fehler war: ${s.scenario.title}", fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Text(s.scenario.explanation, fontSize = 13.sp)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onExport) { Text("Protokoll als CSV") }
            Button(onClick = onRestart) { Text("Neue Prüfung") }
        }
        return@PanelCard
    }
    val step = g.step ?: return@PanelCard
    Text("Schritt ${g.index + 1} von ${g.steps.size}: ${step.title}", style = MaterialTheme.typography.titleMedium)
    if (s.randomFault) Text("Ein zufälliger Fehler ist versteckt. Findest du ihn?", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(step.instruction, fontSize = 14.sp)
    Text("Messgerät: ${step.meterSetting}", fontSize = 13.sp)
    Text("Soll: ${step.limitText}", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    val problems = step.setupProblems(s.circuit, s.setup, s.vehicle)
    if (problems.isEmpty()) Text("✓ Aufbau stimmt", color = AppColors.Ok, fontWeight = FontWeight.Bold)
    else problems.forEach { Text("• $it", color = AppColors.Warn, fontSize = 13.sp) }

    val result = g.current
    when {
        result != null -> {
            ResultBox(result)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onRepeat) { Text("Wiederholen") }
                Button(onClick = onNext) { Text(if (g.index + 1 == g.steps.size) "Abschließen" else "Weiter") }
            }
        }
        g.recording -> {
            Text(
                if (step.mode == StepMode.CRANKING) "● Messung läuft (${g.samples.size} Werte). Jetzt START gedrückt halten, " +
                    "danach loslassen und beenden."
                else "● Messung läuft (${g.samples.size} Werte). Ca. 3 Sekunden ruhig messen.",
                color = AppColors.Fail, fontSize = 13.sp,
            )
            Button(onClick = onFinish, enabled = g.samples.size >= 5) { Text("Messung beenden und bewerten") }
        }
        else -> Button(onClick = onStart) { Text("Messung starten") }
    }
}

@Composable
private fun ResultBox(r: StepResult) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(AppColors.of(r.rating).copy(alpha = 0.12f))
            .padding(10.dp),
    ) {
        Text(r.rating.label, color = AppColors.of(r.rating), fontWeight = FontWeight.Bold)
        Text(r.message, fontSize = 13.sp)
        r.detail?.let { Text(it, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

@Composable
private fun ResultRow(r: StepResult) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(r.step.title, fontSize = 13.sp, modifier = Modifier.weight(1f))
        Text(r.rating.label, fontSize = 13.sp, color = AppColors.of(r.rating), fontWeight = FontWeight.Bold)
    }
}

/** Fehlersuche: ein zufälliger Fehler ist versteckt, du misst und gibst eine Diagnose ab. */
@Composable
fun QuizPanel(s: UiState, onDiagnose: (Scenario) -> Unit, onNewCase: () -> Unit) = PanelCard {
    var choosing by remember(s.scenario) { mutableStateOf(false) }
    Text("Kundenbeschwerde", style = MaterialTheme.typography.titleMedium)
    Text("„${s.scenario.symptom}“", fontSize = 14.sp, fontWeight = FontWeight.Medium)
    val d = s.diagnosis
    if (d == null) {
        Text("Miss so lange, bis du weißt, was kaputt ist. Dann gib deine Diagnose ab.", fontSize = 13.sp)
        if (!choosing) Button(onClick = { choosing = true }) { Text("Diagnose abgeben") }
        else s.circuit.scenarios.forEach { sc ->
            OutlinedButton(onClick = { onDiagnose(sc) }, modifier = Modifier.fillMaxWidth()) { Text(sc.title) }
        }
    } else {
        val right = d.id == s.scenario.id
        Text(
            if (right) "Richtig! ${s.scenario.title}" else "Leider daneben. Es war: ${s.scenario.title}",
            color = if (right) AppColors.Ok else AppColors.Fail, fontWeight = FontWeight.Bold,
        )
        Text(s.scenario.explanation, fontSize = 13.sp)
        Button(onClick = onNewCase) { Text("Neuer Fall") }
    }
}
