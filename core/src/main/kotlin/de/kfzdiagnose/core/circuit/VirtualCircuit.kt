package de.kfzdiagnose.core.circuit

import de.kfzdiagnose.core.procedure.EngineType
import de.kfzdiagnose.core.procedure.TestStep

/** Punkt im Schaltbild, normiert auf 0..1 (x nach rechts, y nach unten). */
data class Pt(val x: Float, val y: Float)

/** Antastbarer Messpunkt. [highVoltage] = Zündspannung, nie bei laufendem Motor antasten. */
data class TestPoint(
    val id: String,
    val label: String,
    val short: String,
    val pos: Pt,
    val highVoltage: Boolean = false,
)

/** Stelle, an der die Stromzange angelegt werden kann. Positiver Strom = in Pfeilrichtung. */
data class ClampSpot(val id: String, val label: String, val pos: Pt)

enum class WireKind { PLUS, GROUND, CONTROL, HIGH_VOLTAGE }

/** Genormte Schaltzeichen (angelehnt an DIN EN 60617) für die Bauteile im Schaltbild. */
enum class SymbolKind(val label: String, val note: String) {
    BATTERY("Batterie", "Langer Strich = Pluspol, kurzer dicker Strich = Minuspol"),
    STARTER("Starter mit Magnetschalter", "Motor M mit Einrückrelais, Klemmen 30 und 50"),
    GENERATOR("Drehstromgenerator", "G mit 3~, Gleichrichter und Regler eingebaut"),
    IGNITION_COIL("Zündspule", "Primär- und Sekundärwicklung auf gemeinsamem Eisenkern"),
    SPARK_PLUG("Zündkerze", "Funkenstrecke zwischen Mittel- und Masseelektrode"),
    LAMP("Kontrollleuchte", "Kreis mit Kreuz"),
    RESISTOR("Verbraucher / Widerstand", "Rechteck"),
    SWITCH("Schalter", "Schließer, offen gezeichnet"),
}

/** Zeichenelemente für das Schaltbild. */
sealed interface Shape {
    data class Wire(val points: List<Pt>, val kind: WireKind) : Shape
    /** Bauteil ohne eigenes Schaltzeichen (z. B. Steuergerät, Motorblock). */
    data class Box(val topLeft: Pt, val bottomRight: Pt, val label: String, val sublabel: String = "") : Shape
    /** Masse (Klemme 31). */
    data class Ground(val pos: Pt) : Shape
    /**
     * Bauteil mit Schaltzeichen in einem gestrichelten Betriebsmittel-Rahmen.
     * [pins] sind die Anschlusspunkte, an denen die Leitungen enden, in der Reihenfolge,
     * die das jeweilige Zeichen erwartet (siehe Kommentar an der Stelle der Verwendung).
     */
    data class Symbol(
        val kind: SymbolKind,
        val topLeft: Pt,
        val bottomRight: Pt,
        val code: String,
        val label: String,
        val pins: List<Pt>,
    ) : Shape
}

enum class KeyPosition(val label: String) {
    OFF("Aus"), IGNITION("Zündung"), START("Start"), RUNNING("Motor läuft"),
}

/** Was der Nutzer am virtuellen Fahrzeug eingestellt hat. */
data class VehicleState(
    val key: KeyPosition = KeyPosition.OFF,
    val batteryConnected: Boolean = true,
    /** Zeit seit Beginn des Startvorgangs (nur bei START). */
    val crankMs: Long = 0,
    val rpm: Int = 800,
    val loadsOn: Boolean = false,
)

/** Ergebnis der Berechnung. Potenziale gegen Batteriepol −, null = Punkt hängt in der Luft. */
data class CircuitSolution(
    val potentials: Map<String, Double?>,
    /** Strom je Zangen-Stelle in A. */
    val currents: Map<String, Double> = emptyMap(),
    /** Wechselspannungsanteil (Effektivwert) je Punkt gegen Batterie −. */
    val ripple: Map<String, Double> = emptyMap(),
    val cranking: Boolean = false,
    /** Kurzer Zustandstext fürs Schaltbild, z. B. "Ladekontrollleuchte an". */
    val status: List<String> = emptyList(),
) {
    fun voltage(id: String?): Double? = id?.let { potentials[it] }
}

/** Fehlerbild. [params] ist der kreisspezifische Parametersatz. */
data class Scenario(
    val id: String,
    val title: String,
    val symptom: String,
    val explanation: String,
    val params: Any,
)

/** Welche Bedienelemente der Kreis braucht. */
data class Controls(val canCrank: Boolean = true, val rpm: Boolean = false, val loads: Boolean = false)

/**
 * Ein simulierter Stromkreis. Neue Kreise (z. B. Beleuchtung) werden einfach als weitere
 * Implementierung ergänzt und in [Circuits.all] eingetragen; App und Multimeter bleiben gleich.
 */
interface VirtualCircuit {
    val id: String
    val title: String
    val description: String
    val points: List<TestPoint>
    val clamps: List<ClampSpot>
    val shapes: List<Shape>
    /** Seitenverhältnis Breite/Höhe des Schaltbilds. */
    val aspect: Float get() = 1.25f
    val controls: Controls
    val scenarios: List<Scenario>
    /** Punkte, die auch bei abgeklemmter Batterie an der Batterie hängen. */
    val batteryPoints: Set<String>

    fun steps(engine: EngineType): List<TestStep>
    /** Prüfablaufplan mit Verzweigungen für die geführte Prüfung. */
    fun flow(engine: EngineType): de.kfzdiagnose.core.procedure.TestFlow
    fun solve(scenario: Scenario, state: VehicleState): CircuitSolution
    /** Widerstand im stromlosen Kreis, null = keine Verbindung (OL). */
    fun resistance(scenario: Scenario, a: String, b: String): Double?
    /** Springt der Motor nach einem Startvorgang an? */
    fun engineStarts(scenario: Scenario, crankMs: Long): Boolean

    fun point(id: String): TestPoint = points.first { it.id == id }
    fun clamp(id: String): ClampSpot = clamps.first { it.id == id }
}

/** Widerstandsnetz als Baum: einfache Pfadsuche genügt. */
class ResistorTree(private val edges: List<Triple<String, String, Double>>) {
    fun between(a: String, b: String): Double? {
        if (a == b) return 0.0
        fun walk(node: String, from: String?, acc: Double): Double? {
            if (node == b) return acc
            for ((x, y, r) in edges) {
                val next = when (node) { x -> y; y -> x; else -> null } ?: continue
                if (next == from || r.isInfinite()) continue
                walk(next, node, acc + r)?.let { return it }
            }
            return null
        }
        return walk(a, null, 0.0)
    }
}

object Circuits {
    val all: List<VirtualCircuit> = listOf(StarterCircuit, ChargingCircuit, IgnitionCircuit)
    fun byId(id: String) = all.first { it.id == id }
}
