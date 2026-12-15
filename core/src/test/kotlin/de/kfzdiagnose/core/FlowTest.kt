package de.kfzdiagnose.core

import de.kfzdiagnose.core.circuit.ChargingCircuit
import de.kfzdiagnose.core.circuit.Circuits
import de.kfzdiagnose.core.circuit.IgnitionCircuit
import de.kfzdiagnose.core.circuit.Scenario
import de.kfzdiagnose.core.circuit.StarterCircuit
import de.kfzdiagnose.core.circuit.VirtualCircuit
import de.kfzdiagnose.core.procedure.EngineType
import de.kfzdiagnose.core.procedure.FlowNode
import de.kfzdiagnose.core.procedure.QuestionNode
import de.kfzdiagnose.core.procedure.ResultNode
import de.kfzdiagnose.core.procedure.StepNode
import org.junit.Assert.assertEquals
import org.junit.Test

/** Jedes Fehlerbild muss über den Prüfablaufplan bei der passenden Diagnose landen. */
class FlowTest {
    private fun walk(c: VirtualCircuit, s: Scenario): String {
        val flow = c.flow(EngineType.PETROL)
        val steps = c.steps(EngineType.PETROL).associateBy { it.id }
        var node: FlowNode = flow.first
        repeat(30) {
            node = when (val n = node) {
                is ResultNode -> return n.id
                is QuestionNode -> flow.next(n, yes = s != ChargingCircuit.NO_CHARGE)
                is StepNode -> {
                    val r = StepRunner.run(c, s, steps.getValue(n.stepId))
                    flow.next(n, r) ?: error("${c.id}/${s.id}/${n.id}: ungültig – ${r.message}")
                }
            }
        }
        error("Endlosschleife")
    }

    @Test fun flowsReferenceExistingSteps() {
        for (c in Circuits.all) {
            val ids = c.steps(EngineType.PETROL).map { it.id }.toSet()
            c.flow(EngineType.PETROL).main.filterIsInstance<StepNode>().forEach { assert(it.stepId in ids) { it.stepId } }
        }
    }

    @Test fun starterDiagnoses() {
        val c = StarterCircuit
        mapOf(c.OK to "r_ok", c.WEAK_BATTERY to "r_battery", c.BAD_50 to "r_50", c.HEAVY_STARTER to "r_starter",
            c.BAD_PLUS to "r_plus", c.BAD_GROUND to "r_ground")
            .forEach { (s, expected) -> assertEquals(s.id, expected, walk(c, s)) }
    }

    @Test fun chargingDiagnoses() {
        val c = ChargingCircuit
        mapOf(c.OK to "r_ok", c.OVERCHARGE to "r_regulator", c.NO_CHARGE to "r_no_charge", c.DIODE to "r_diode",
            c.BELT to "r_belt", c.BAD_CABLE to "r_plus", c.BAD_GROUND to "r_ground")
            .forEach { (s, expected) -> assertEquals(s.id, expected, walk(c, s)) }
    }

    @Test fun ignitionDiagnoses() {
        val c = IgnitionCircuit
        mapOf(c.OK to "r_ok", c.BAD_SUPPLY to "r_supply", c.PRIMARY_OPEN to "r_primary_open",
            c.SECONDARY_OPEN to "r_secondary_open", c.SHORTED_TURNS to "r_shorted", c.BAD_MODULE_GROUND to "r_module_ground")
            .forEach { (s, expected) -> assertEquals(s.id, expected, walk(c, s)) }
    }
}
