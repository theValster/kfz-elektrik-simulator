package de.kfzdiagnose.core.procedure

import de.kfzdiagnose.core.circuit.KeyPosition
import de.kfzdiagnose.core.circuit.VehicleState
import de.kfzdiagnose.core.circuit.VirtualCircuit
import de.kfzdiagnose.core.meter.DialMode
import de.kfzdiagnose.core.meter.MeterSetup
import de.kfzdiagnose.core.model.Quantity

enum class EngineType(val label: String) { PETROL("Benziner"), DIESEL("Diesel") }

enum class Rating(val label: String) {
    OK("In Ordnung"),
    WARNING("Grenzwertig"),
    FAIL("Fehler"),
    INVALID("Ungültig"),
}

enum class StepMode {
    /** Ruhige Messung, Mittelwert über die letzten Sekunden. */
    STATIC,
    /** Messung während des Startens, der Startvorgang wird automatisch erkannt. */
    CRANKING,
}

enum class CrankMetric(val label: String) { MIN("Minimum"), MEAN("Mittelwert"), MAX("Maximum") }

/** Bewertungsgrenzen: in [okMin, okMax] = OK, in [warnMin, warnMax] = Warnung, sonst Fehler. */
data class Limits(
    val okMin: Double = Double.NEGATIVE_INFINITY,
    val okMax: Double = Double.POSITIVE_INFINITY,
    val warnMin: Double = okMin,
    val warnMax: Double = okMax,
) {
    fun rate(value: Double): Rating = when {
        value.isNaN() -> Rating.INVALID
        value in okMin..okMax -> Rating.OK
        value in warnMin..warnMax -> Rating.WARNING
        else -> Rating.FAIL
    }
}

/** Fahrzeugzustand, der für einen Prüfschritt hergestellt sein muss. */
data class Conditions(
    val key: KeyPosition,
    val rpmMin: Int? = null,
    val rpmMax: Int? = null,
    val loadsOn: Boolean? = null,
    val batteryConnected: Boolean = true,
)

data class TestStep(
    val id: String,
    val title: String,
    val instruction: String,
    val meterSetting: String,
    /** Erwarteter Aufbau; bei Zangenmessung zählen die Spitzen nicht. */
    val expected: MeterSetup,
    val conditions: Conditions,
    val mode: StepMode,
    val metric: CrankMetric,
    val limits: Limits,
    val limitText: String,
) {
    val quantity: Quantity get() = expected.mode.quantity

    /** Hinweise, was am Aufbau oder Fahrzeugzustand noch nicht stimmt (leer = alles richtig). */
    fun setupProblems(circuit: VirtualCircuit, actual: MeterSetup, state: VehicleState): List<String> = buildList {
        val c = conditions
        if (state.batteryConnected != c.batteryConnected) {
            add(if (c.batteryConnected) "Batterie wieder anklemmen" else "Batterie abklemmen (Ohm-Messung nur stromlos)")
        }
        if (c.batteryConnected) when (c.key) {
            KeyPosition.START -> if (state.key == KeyPosition.RUNNING) add("Motor abstellen")
            KeyPosition.RUNNING -> if (state.key != KeyPosition.RUNNING) add("Motor starten")
            else -> if (state.key != c.key) add("Schlüssel auf \"${c.key.label}\" stellen")
        }
        if (c.key == KeyPosition.RUNNING) {
            if (c.rpmMin != null && state.rpm < c.rpmMin) add("Drehzahl auf mindestens ${c.rpmMin} /min erhöhen")
            if (c.rpmMax != null && state.rpm > c.rpmMax) add("Drehzahl auf höchstens ${c.rpmMax} /min senken")
        }
        if (c.loadsOn != null && state.loadsOn != c.loadsOn) {
            add(if (c.loadsOn) "Verbraucher einschalten (Licht, Gebläse, Heckscheibe)" else "Verbraucher ausschalten")
        }
        if (actual.mode != expected.mode) add("Drehschalter auf ${expected.mode.label} stellen")
        if (expected.mode == DialMode.CLAMP_AMP) {
            if (actual.clamp != expected.clamp) add("Stromzange an ${expected.clamp?.let { circuit.clamp(it).label }} anlegen")
        } else {
            if (actual.red != expected.red) add("Rote Spitze an ${expected.red?.let { circuit.point(it).label }}")
            if (actual.black != expected.black) add("Schwarze Spitze an ${expected.black?.let { circuit.point(it).label }}")
        }
    }
}
