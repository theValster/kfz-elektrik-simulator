package de.kfzdiagnose.core.meter

import de.kfzdiagnose.core.circuit.CircuitSolution
import de.kfzdiagnose.core.circuit.KeyPosition
import de.kfzdiagnose.core.circuit.Scenario
import de.kfzdiagnose.core.circuit.VehicleState
import de.kfzdiagnose.core.circuit.VirtualCircuit
import de.kfzdiagnose.core.model.Quantity
import kotlin.math.abs
import kotlin.random.Random

/** Stellungen des Drehschalters. */
enum class DialMode(val label: String, val quantity: Quantity) {
    OFF("OFF", Quantity.NONE),
    DC_VOLT("V⎓", Quantity.DC_VOLTAGE),
    AC_VOLT("V~", Quantity.AC_VOLTAGE),
    RESISTANCE("Ω", Quantity.RESISTANCE),
    CLAMP_AMP("A⎓ Zange", Quantity.DC_CURRENT),
}

/** Aufbau: Drehschalter, Messpunkte der Spitzen (IDs), Stelle der Zange. */
data class MeterSetup(
    val mode: DialMode = DialMode.OFF,
    val red: String? = null,
    val black: String? = null,
    val clamp: String? = null,
)

data class MeterValue(
    val value: Double,
    val quantity: Quantity,
    val overload: Boolean = false,
    /** Fehlermeldung statt Zahl, z. B. Ohm-Messung unter Spannung oder Hochspannung. */
    val error: String? = null,
) {
    /** Anzeigetext wie auf einem 6000-Count-Multimeter (Autorange). */
    val display: String get() = when {
        quantity == Quantity.NONE -> ""
        error != null -> "Err"
        overload -> "OL"
        else -> format(value, quantity)
    }

    /** Einheit passend zur Anzeige (Ω oder kΩ). */
    val displayUnit: String get() =
        if (quantity == Quantity.RESISTANCE && !overload && error == null && abs(value) >= 6000) "kΩ" else quantity.unit

    companion object {
        fun format(v: Double, q: Quantity): String {
            val a = abs(v)
            val s = when (q) {
                Quantity.RESISTANCE -> when {
                    a < 600 -> "%.1f".format(v)
                    a < 6000 -> "%.0f".format(v)
                    else -> "%.2f".format(v / 1000)
                }
                Quantity.DC_CURRENT -> if (a < 600) "%.1f".format(v) else "%.0f".format(v)
                else -> when { a < 6 -> "%.3f"; a < 60 -> "%.2f"; else -> "%.1f" }.format(v)
            }
            return s.replace('.', ',')
        }
    }
}

/**
 * Virtuelles Multimeter. Verhält sich wie ein echtes: Verpolung zeigt negative Werte,
 * Ohm-Messung nur am stromlosen Kreis, im Ohmbereich ca. 0,2 Ω Messleitungen,
 * Stromzange mit kleinem Nullpunktfehler, Warnung an Hochspannungspunkten.
 */
class Multimeter(private val random: Random = Random.Default) {

    fun read(
        setup: MeterSetup,
        sol: CircuitSolution,
        circuit: VirtualCircuit,
        scenario: Scenario,
        state: VehicleState,
    ): MeterValue {
        val hv = listOfNotNull(setup.red, setup.black).any { id -> circuit.points.firstOrNull { it.id == id }?.highVoltage == true }
        val engineTurning = state.batteryConnected && (state.key == KeyPosition.START || state.key == KeyPosition.RUNNING)
        if (hv && engineTurning && setup.mode != DialMode.OFF && setup.mode != DialMode.CLAMP_AMP) {
            return MeterValue(Double.NaN, setup.mode.quantity,
                error = "Hochspannung! An Kl. 4 entstehen bis zu 30 000 V. Nie bei drehendem Motor antasten, " +
                    "das zerstört das Multimeter und ist lebensgefährlich.")
        }
        return when (setup.mode) {
            DialMode.OFF -> MeterValue(0.0, Quantity.NONE)
            DialMode.DC_VOLT -> volts(setup, sol)
            DialMode.AC_VOLT -> acVolts(setup, sol)
            DialMode.RESISTANCE -> ohms(setup, sol, circuit, scenario, state.batteryConnected)
            DialMode.CLAMP_AMP -> MeterValue((setup.clamp?.let { sol.currents[it] } ?: 0.0) + noise(0.4), Quantity.DC_CURRENT)
        }
    }

    private fun volts(s: MeterSetup, sol: CircuitSolution): MeterValue {
        val r = sol.voltage(s.red)
        val b = sol.voltage(s.black)
        val v = if (r == null || b == null) noise(0.002) else r - b + noise(0.0015)
        return MeterValue(v, Quantity.DC_VOLTAGE)
    }

    /** Vereinfachung: alle Wechselanteile sind gleichphasig. */
    private fun acVolts(s: MeterSetup, sol: CircuitSolution): MeterValue {
        if (s.red == null || s.black == null) return MeterValue(abs(noise(0.003)), Quantity.AC_VOLTAGE)
        val v = abs((sol.ripple[s.red] ?: 0.0) - (sol.ripple[s.black] ?: 0.0))
        return MeterValue(v * (1 + noise(0.03)) + abs(noise(0.002)), Quantity.AC_VOLTAGE)
    }

    private fun ohms(s: MeterSetup, sol: CircuitSolution, c: VirtualCircuit, sc: Scenario, connected: Boolean): MeterValue {
        val red = s.red; val black = s.black
        if (red == null || black == null) return MeterValue(Double.NaN, Quantity.RESISTANCE, overload = true)
        val battery = c.batteryPoints
        if (red in battery && black in battery && red != black) {
            return MeterValue(Double.NaN, Quantity.RESISTANCE,
                error = "Fremdspannung! Den Widerstand einer Batterie kann man so nicht messen.")
        }
        if (connected) {
            return MeterValue(Double.NaN, Quantity.RESISTANCE,
                error = "Kreis steht unter Spannung. Ohm nur am stromlosen Kreis messen, erst die Batterie abklemmen.")
        }
        if (red in battery || black in battery) return MeterValue(Double.NaN, Quantity.RESISTANCE, overload = true)
        val ohm = c.resistance(sc, red, black)
        if (ohm == null || ohm > 60_000_000) return MeterValue(Double.NaN, Quantity.RESISTANCE, overload = true)
        return MeterValue(ohm + 0.2 + noise(0.05), Quantity.RESISTANCE)
    }

    private fun noise(a: Double) = (random.nextDouble() * 2 - 1) * a
}
