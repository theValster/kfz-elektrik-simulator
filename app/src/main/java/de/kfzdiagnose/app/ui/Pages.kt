package de.kfzdiagnose.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.kfzdiagnose.app.UiState
import de.kfzdiagnose.core.circuit.Scenario
import de.kfzdiagnose.core.circuit.Shape
import de.kfzdiagnose.core.circuit.SymbolKind

/** Abgabe-Seite der Fehlersuche: Diagnose auswählen, danach Auflösung. */
@Composable
fun DiagnosisPage(s: UiState, onDiagnose: (Scenario) -> Unit, onNewCase: () -> Unit, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Kundenbeschwerde: „${s.scenario.symptom}“", style = MaterialTheme.typography.titleMedium)
        val d = s.diagnosis
        if (d == null) {
            Text("Was ist die Ursache?", fontSize = 15.sp)
            s.circuit.scenarios.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { sc ->
                        OutlinedCard(onClick = { onDiagnose(sc) }, modifier = Modifier.weight(1f)) {
                            Text(sc.title, Modifier.padding(16.dp), fontWeight = FontWeight.Medium)
                        }
                    }
                    if (row.size == 1) Column(Modifier.weight(1f)) {}
                }
            }
            OutlinedButton(onClick = onBack) { Text("‹ Weiter messen") }
        } else {
            val right = d.id == s.scenario.id
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (right) "Richtig! ${s.scenario.title}" else "Leider daneben. Deine Diagnose: ${d.title}",
                        style = MaterialTheme.typography.titleLarge,
                        color = if (right) AppColors.Ok else AppColors.Fail,
                    )
                    if (!right) Text("Richtig wäre: ${s.scenario.title}", fontWeight = FontWeight.Bold)
                    Text(s.scenario.explanation)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = onNewCase) { Text("Neuer Fall") }
                OutlinedButton(onClick = onBack) { Text("Zurück zur Werkstatt") }
            }
        }
    }
}

/** Seite mit dem Prüfablaufplan als Grafik. */
@Composable
fun FlowPage(s: UiState, onBack: () -> Unit) {
    val g = s.guided
    val flow = g.flow ?: return
    Row(Modifier.fillMaxSize().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(Modifier.weight(2f).verticalScroll(rememberScrollState())) {
            FlowChart(flow, g.steps, g.visits, g.nodeId)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Prüfablaufplan ${s.circuit.title}", style = MaterialTheme.typography.titleMedium)
            Text(
                "Von oben nach unten prüfen. Nach jedem Schritt die Entscheidung: i. O. → weiter nach unten, " +
                    "nicht i. O. → rechts zur Diagnose. Grenzwertige (gelbe) Werte gelten als i. O.",
                fontSize = 13.sp,
            )
            Text("Blau = aktueller Schritt, Rot = genommener Abzweig.", fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button(onClick = onBack) { Text("‹ Zurück zur Messung") }
        }
    }
}

private fun legendPins(kind: SymbolKind, w: Float, h: Float): List<Offset> = when (kind) {
    SymbolKind.BATTERY -> listOf(Offset(w * 0.3f, 0f), Offset(w * 0.7f, 0f))
    SymbolKind.STARTER -> listOf(Offset(w * 0.25f, 0f), Offset(w * 0.8f, 0f), Offset(w * 0.5f, h))
    SymbolKind.GENERATOR -> listOf(Offset(w * 0.25f, 0f), Offset(0f, h * 0.65f), Offset(w * 0.5f, h))
    SymbolKind.IGNITION_COIL -> listOf(Offset(0f, h * 0.3f), Offset(0f, h * 0.75f), Offset(w, h * 0.5f))
    SymbolKind.SPARK_PLUG -> listOf(Offset(0f, h * 0.25f), Offset(w * 0.5f, h))
    else -> listOf(Offset(0f, h / 2), Offset(w, h / 2))
}

private val terminals = listOf(
    "30" to "Dauerplus von der Batterie",
    "31" to "Masse (Minus, Karosserie, Motor)",
    "15" to "Geschaltetes Plus (Zündung ein)",
    "50" to "Ansteuerung Starter (Magnetschalter)",
    "1" to "Zündspule, Primärseite zum Zündmodul",
    "4" to "Zündspule, Hochspannungsausgang",
    "B+" to "Generator Plusausgang",
    "D+ / L" to "Generator Erregung bzw. Ladekontrolle",
)

/** Legende: alle Schaltzeichen des Kreises plus die Klemmenbezeichnungen nach DIN 72552. */
@Composable
fun SymbolsPage(s: UiState, onBack: () -> Unit) {
    val tm = rememberTextMeasurer()
    val dc = LocalDrawColors.current
    val kinds = s.circuit.shapes.filterIsInstance<Shape.Symbol>().map { it.kind }.distinct()
    Row(Modifier.fillMaxSize().padding(20.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Schaltzeichen (DIN EN 60617)", style = MaterialTheme.typography.titleMedium)
            (kinds + SymbolKind.entries.filter { it !in kinds }).forEach { k ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Canvas(Modifier.size(110.dp, 64.dp)) {
                        drawSymbol(tm, k, Offset.Zero, Offset(size.width, size.height),
                            legendPins(k, size.width, size.height), dc.boxText, AppColors.HighVoltage)
                    }
                    Column {
                        Text(k.label + if (k in kinds) "" else " (anderer Kreis)", fontWeight = FontWeight.Bold)
                        Text(k.note, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Canvas(Modifier.size(110.dp, 40.dp)) {
                    drawGroundSymbol(Offset(size.width / 2, size.height * 0.3f), dc.groundWire)
                }
                Column {
                    Text("Masse (Klemme 31)", fontWeight = FontWeight.Bold)
                    Text("Verbindung zur Karosserie bzw. zum Motorblock", fontSize = 13.sp)
                }
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Klemmenbezeichnungen (DIN 72552)", style = MaterialTheme.typography.titleMedium)
            terminals.forEach { (k, v) ->
                Row { Text(k, fontWeight = FontWeight.Bold, modifier = Modifier.width(70.dp)); Text(v) }
            }
            Text("Leitungsfarben im Schaltbild", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 12.dp))
            Text("Rot = Plus · Grau/Schwarz = Masse · Gelb = Steuerleitung · Lila gestrichelt = Hochspannung", fontSize = 13.sp)
            Button(onClick = onBack, modifier = Modifier.padding(top = 12.dp)) { Text("‹ Zurück") }
        }
    }
}
