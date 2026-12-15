package de.kfzdiagnose.core

import de.kfzdiagnose.core.circuit.KeyPosition
import de.kfzdiagnose.core.circuit.Scenario
import de.kfzdiagnose.core.circuit.VirtualCircuit
import de.kfzdiagnose.core.model.Reading
import de.kfzdiagnose.core.procedure.StepEvaluator
import de.kfzdiagnose.core.procedure.StepMode
import de.kfzdiagnose.core.procedure.StepResult
import de.kfzdiagnose.core.procedure.TestStep
import de.kfzdiagnose.core.sim.Simulation
import kotlin.random.Random

/** Spielt einen Prüfschritt so durch, wie es ein Nutzer in der App tun würde. */
object StepRunner {
    fun run(circuit: VirtualCircuit, scenario: Scenario, step: TestStep, intervalMs: Long = 100, crank: Boolean = true): StepResult {
        val sim = Simulation(circuit, scenario, Random(42))
        var t = 0L
        val c = step.conditions
        sim.setBatteryConnected(c.batteryConnected, t)
        if (c.batteryConnected) when (c.key) {
            KeyPosition.RUNNING -> {
                sim.setKey(KeyPosition.START, t); t += 1500; sim.releaseStart(t)
            }
            KeyPosition.START -> sim.setKey(KeyPosition.IGNITION, t)
            else -> sim.setKey(c.key, t)
        }
        c.rpmMin?.let { sim.setRpm(it + 200) } ?: c.rpmMax?.let { sim.setRpm(minOf(800, it)) }
        c.loadsOn?.let { sim.setLoads(it) }
        sim.setup = step.expected
        val problems = step.setupProblems(circuit, sim.setup, sim.state)
        check(problems.isEmpty() || c.key == KeyPosition.RUNNING && problems == listOf("Motor starten")) {
            "${circuit.id}/${scenario.id}/${step.id}: $problems"
        }
        val samples = mutableListOf<Reading>()
        val start = t
        while (t <= start + 5000) {
            if (step.mode == StepMode.CRANKING && crank) {
                val rel = t - start
                if (rel in 1000L..3500L && sim.state.key != KeyPosition.START) sim.setKey(KeyPosition.START, t)
                if (rel > 3500L && sim.state.key == KeyPosition.START) sim.releaseStart(t)
            }
            samples += sim.tick(t).reading
            t += intervalMs
        }
        return StepEvaluator().evaluate(step, samples)
    }
}
