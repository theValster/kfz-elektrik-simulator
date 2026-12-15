package de.kfzdiagnose.core.sim

import de.kfzdiagnose.core.circuit.CircuitSolution
import de.kfzdiagnose.core.circuit.KeyPosition
import de.kfzdiagnose.core.circuit.Scenario
import de.kfzdiagnose.core.circuit.VehicleState
import de.kfzdiagnose.core.circuit.VirtualCircuit
import de.kfzdiagnose.core.meter.MeterSetup
import de.kfzdiagnose.core.meter.MeterValue
import de.kfzdiagnose.core.meter.Multimeter
import de.kfzdiagnose.core.model.Reading
import kotlin.random.Random

/**
 * Zustand des virtuellen Fahrzeugs plus Multimeter. Bei jedem [tick] wird der Kreis neu
 * berechnet. Rein und ohne Threads, damit Tests mit beliebiger Zeitbasis laufen.
 */
class Simulation(
    val circuit: VirtualCircuit,
    var scenario: Scenario = circuit.scenarios.first(),
    random: Random = Random.Default,
) {
    private val meter = Multimeter(random)

    var state = VehicleState()
        private set
    var setup = MeterSetup()
    private var crankStartMs: Long? = null

    fun setKey(position: KeyPosition, nowMs: Long) {
        crankStartMs = if (position == KeyPosition.START) (crankStartMs ?: nowMs) else null
        state = state.copy(key = position)
    }

    /** Startknopf losgelassen: Motor läuft, wenn er angesprungen ist, sonst zurück auf Zündung. */
    fun releaseStart(nowMs: Long) {
        val cranked = crankStartMs?.let { nowMs - it } ?: 0
        val runs = state.key == KeyPosition.START && circuit.engineStarts(scenario, cranked)
        setKey(if (runs) KeyPosition.RUNNING else KeyPosition.IGNITION, nowMs)
    }

    fun setBatteryConnected(connected: Boolean, nowMs: Long) {
        if (!connected) setKey(KeyPosition.OFF, nowMs)
        state = state.copy(batteryConnected = connected)
    }

    fun setRpm(rpm: Int) { state = state.copy(rpm = rpm) }
    fun setLoads(on: Boolean) { state = state.copy(loadsOn = on) }

    data class Frame(val timeMs: Long, val solution: CircuitSolution, val meter: MeterValue) {
        val reading: Reading get() = Reading(timeMs, meter.value, meter.quantity, meter.overload, meter.error != null)
    }

    fun tick(nowMs: Long): Frame {
        val crankMs = crankStartMs?.let { nowMs - it } ?: 0
        val s = state.copy(crankMs = crankMs)
        val sol = circuit.solve(scenario, s)
        return Frame(nowMs, sol, meter.read(setup, sol, circuit, scenario, s))
    }
}
