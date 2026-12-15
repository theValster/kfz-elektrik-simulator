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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.kfzdiagnose.app.UiState
import de.kfzdiagnose.core.circuit.Scenario
import de.kfzdiagnose.core.procedure.QuestionNode
import de.kfzdiagnose.core.procedure.ResultNode
import de.kfzdiagnose.core.procedure.StepMode
import de.kfzdiagnose.core.procedure.StepResult

@Composable
private fun PanelCard(modifier: Modifier, content: @Composable () -> Unit) {
    Card(modifier.fillMaxWidth()) {
        // Scrollen nur als Notlösung bei sehr kleinen Fenstern
        Column(
            Modifier.padding(12.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) { content() }
    }
}

@Composable
private fun Hint(text: String) =
    Text(text, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)

/** Freies Messen: Fehlerbild frei wählbar, Aufzeichnung als CSV. */
@Composable
fun FreePanel(
    s: UiState,
    onScenario: (Scenario) -> Unit,
    onToggleRecord: () -> Unit,
    onExport: () -> Unit,
    modifier: Modifier = Modifier,
) = PanelCard(modifier) {
    Text("Fehlerbild", style = MaterialTheme.typography.titleSmall)
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        s.circuit.scenarios.forEach { sc ->
            FilterChip(selected = sc == s.scenario, onClick = { onScenario(sc) }, label = { Text(sc.title, fontSize = 12.sp) })
        }
    }
    Hint("Symptom: ${s.scenario.symptom}")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = onToggleRecord) { Text(if (s.freeRecording) "■ Stopp" else "● Aufzeichnen", fontSize = 13.sp) }
        OutlinedButton(onClick = onExport, enabled = s.freeRecord.isNotEmpty() && !s.freeRecording) { Text("CSV", fontSize = 13.sp) }
        if (s.freeRecord.isNotEmpty()) Hint("${s.freeRecord.size} Werte")
    }
}

/** Geführte Prüfung entlang des Prüfablaufplans. */
@Composable
fun GuidedPanel(
    s: UiState,
    onStart: () -> Unit,
    onFinish: () -> Unit,
    onRepeat: () -> Unit,
    onNext: () -> Unit,
    onAnswer: (Boolean) -> Unit,
    onExport: () -> Unit,
    onRestart: () -> Unit,
    onShowFlow: () -> Unit,
    modifier: Modifier = Modifier,
) = PanelCard(modifier) {
    val g = s.guided
    val flow = g.flow ?: return@PanelCard
    when (val node = g.node) {
        is ResultNode -> {
            Text(if (node.ok) "✓ ${node.title}" else "Diagnose: ${node.title}",
                style = MaterialTheme.typography.titleMedium,
                color = if (node.ok) AppColors.Ok else AppColors.Fail)
            Text(node.action, fontSize = 13.sp)
            if (s.randomFault) {
                val right = (node.ok && s.scenario.id == "ok") || (!node.ok && s.scenario.id != "ok")
                Hint("Eingebauter Fehler war: ${s.scenario.title}" + if (right) "" else " (Ablauf prüfen!)")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onShowFlow) { Text("Ablaufplan", fontSize = 13.sp) }
                OutlinedButton(onClick = onExport) { Text("Protokoll CSV", fontSize = 13.sp) }
                Button(onClick = onRestart) { Text("Neue Prüfung", fontSize = 13.sp) }
            }
        }
        is QuestionNode -> {
            Header(g.position, flow.main.size, "Frage", onShowFlow)
            Text(node.question, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Hint(node.hint)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { onAnswer(true) }) { Text("Ja") }
                Button(onClick = { onAnswer(false) }) { Text("Nein") }
            }
        }
        else -> {
            val step = g.step ?: return@PanelCard
            Header(g.position, flow.main.size, step.title, onShowFlow)
            Text(step.instruction, fontSize = 13.sp)
            Hint("Messgerät: ${step.meterSetting}   ·   Soll: ${step.limitText}")
            val problems = step.setupProblems(s.circuit, s.setup, s.vehicle)
            if (problems.isEmpty()) Text("✓ Aufbau stimmt", color = AppColors.Ok, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            else Text(problems.joinToString("\n") { "• $it" }, color = AppColors.Warn, fontSize = 12.sp)
            val result = g.current
            when {
                result != null -> {
                    ResultBox(result)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onRepeat) { Text("Wiederholen", fontSize = 13.sp) }
                        Button(onClick = onNext) { Text("Weiter im Ablauf", fontSize = 13.sp) }
                    }
                }
                g.recording -> {
                    Text(
                        if (step.mode == StepMode.CRANKING) "● Messung läuft (${g.samples.size} Werte). Jetzt START halten, dann loslassen."
                        else "● Messung läuft (${g.samples.size} Werte). Ca. 3 Sekunden ruhig messen.",
                        color = AppColors.Fail, fontSize = 12.sp,
                    )
                    Button(onClick = onFinish, enabled = g.samples.size >= 5) { Text("Beenden und bewerten", fontSize = 13.sp) }
                }
                else -> Button(onClick = onStart) { Text("Messung starten", fontSize = 13.sp) }
            }
        }
    }
}

@Composable
private fun Header(pos: Int, total: Int, title: String, onShowFlow: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text("Schritt $pos/$total: $title", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
        Text("Ablaufplan ›", fontSize = 12.sp, color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.clickableNoRipple(onShowFlow).padding(2.dp))
    }
}

@Composable
private fun ResultBox(r: StepResult) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(AppColors.of(r.rating).copy(alpha = 0.14f))
            .padding(8.dp),
    ) {
        Text(r.rating.label, color = AppColors.of(r.rating), fontWeight = FontWeight.Bold, fontSize = 13.sp)
        Text(r.message, fontSize = 12.sp)
        r.detail?.let { Hint(it) }
    }
}

/** Fehlersuche: Kundenbeschwerde, messen, dann über den Button zur Abgabe-Seite. */
@Composable
fun QuizPanel(s: UiState, onOpenDiagnosis: () -> Unit, modifier: Modifier = Modifier) = PanelCard(modifier) {
    Text("Kundenbeschwerde", style = MaterialTheme.typography.titleSmall)
    Text("„${s.scenario.symptom}“", fontSize = 14.sp, fontWeight = FontWeight.Medium)
    Hint("Miss so lange, bis du weißt, was kaputt ist. Dann gib deine Diagnose ab.")
    Button(onClick = onOpenDiagnosis) { Text("Diagnose abgeben ›") }
}
