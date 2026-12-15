package de.kfzdiagnose.core

import de.kfzdiagnose.core.circuit.ChargingCircuit
import de.kfzdiagnose.core.circuit.Circuits
import de.kfzdiagnose.core.circuit.IgnitionCircuit
import de.kfzdiagnose.core.circuit.Scenario
import de.kfzdiagnose.core.circuit.StarterCircuit
import de.kfzdiagnose.core.circuit.VirtualCircuit
import de.kfzdiagnose.core.procedure.EngineType
import de.kfzdiagnose.core.procedure.Rating
import de.kfzdiagnose.core.procedure.Rating.FAIL
import de.kfzdiagnose.core.procedure.Rating.INVALID
import de.kfzdiagnose.core.procedure.Rating.OK
import de.kfzdiagnose.core.procedure.Rating.WARNING
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProceduresTest {

    private fun rate(c: VirtualCircuit, s: Scenario, stepId: String, intervalMs: Long = 100): Rating {
        val step = c.steps(EngineType.PETROL).first { it.id == stepId }
        return StepRunner.run(c, s, step, intervalMs).rating
    }

    /** Ergebnisübersicht für alle Kreise und Fehlerbilder (in der Testausgabe sichtbar). */
    @Test fun printMatrix() {
        for (c in Circuits.all) for (s in c.scenarios) {
            println("== ${c.title} / ${s.title}")
            for (step in c.steps(EngineType.PETROL)) {
                val r = StepRunner.run(c, s, step)
                println("       ${step.id.padEnd(15)} ${r.rating.name.padEnd(8)} ${r.message}")
            }
        }
    }

    @Test fun healthyVehiclePassesEverything() {
        for (c in Circuits.all) for (step in c.steps(EngineType.PETROL)) {
            val r = StepRunner.run(c, c.scenarios.first { it.id == "ok" }, step)
            assertEquals("${c.id}/${step.id}: ${r.message}", OK, r.rating)
        }
    }

    @Test fun healthyStarterPassesAtSlowSampleRate() {
        for (step in StarterCircuit.steps(EngineType.PETROL))
            assertEquals(step.id, OK, rate(StarterCircuit, StarterCircuit.OK, step.id, intervalMs = 333))
    }

    /** Jedes Fehlerbild muss in mindestens einem Prüfschritt auffallen. */
    @Test fun everyFaultIsDetectable() {
        for (c in Circuits.all) for (s in c.scenarios.filter { it.id != "ok" }) {
            val ratings = c.steps(EngineType.PETROL).map { StepRunner.run(c, s, it).rating }
            assertTrue("${c.id}/${s.id}: $ratings", ratings.any { it == FAIL || it == WARNING || it == INVALID })
        }
    }

    @Test fun starterFaults() {
        val c = StarterCircuit
        assertEquals(FAIL, rate(c, c.WEAK_BATTERY, "rest"))
        assertEquals(FAIL, rate(c, c.WEAK_BATTERY, "crank_voltage"))
        assertEquals(FAIL, rate(c, c.BAD_GROUND, "ground_drop"))
        assertEquals(OK, rate(c, c.BAD_GROUND, "plus_drop"))
        assertEquals(FAIL, rate(c, c.BAD_PLUS, "plus_drop"))
        assertEquals(FAIL, rate(c, c.HEAVY_STARTER, "crank_current"))
        assertEquals(FAIL, rate(c, c.BAD_50, "control_50"))
    }

    @Test fun chargingFaults() {
        val c = ChargingCircuit
        assertEquals(FAIL, rate(c, c.OVERCHARGE, "idle_voltage"))
        assertEquals(FAIL, rate(c, c.NO_CHARGE, "idle_voltage"))
        assertEquals(FAIL, rate(c, c.DIODE, "ripple"))
        assertEquals(OK, rate(c, c.BELT, "idle_voltage"))
        assertEquals(FAIL, rate(c, c.BELT, "load_voltage"))
        assertEquals(FAIL, rate(c, c.BAD_CABLE, "plus_drop"))
        assertEquals(FAIL, rate(c, c.BAD_GROUND, "ground_drop"))
    }

    @Test fun ignitionFaults() {
        val c = IgnitionCircuit
        assertEquals(OK, rate(c, c.BAD_SUPPLY, "supply_15")) // ohne Last unauffällig
        assertEquals(FAIL, rate(c, c.BAD_SUPPLY, "drop_15"))
        assertEquals(FAIL, rate(c, c.PRIMARY_OPEN, "terminal_1"))
        assertEquals(FAIL, rate(c, c.PRIMARY_OPEN, "primary_ohm"))
        assertEquals(FAIL, rate(c, c.SECONDARY_OPEN, "secondary_ohm"))
        assertEquals(FAIL, rate(c, c.SHORTED_TURNS, "primary_ohm"))
        assertEquals(FAIL, rate(c, c.BAD_MODULE_GROUND, "module_ground"))
    }

    @Test fun noCrankIsInvalid() {
        val step = StarterCircuit.steps(EngineType.PETROL).first { it.id == "crank_voltage" }
        assertEquals(INVALID, StepRunner.run(StarterCircuit, StarterCircuit.OK, step, crank = false).rating)
    }

    @Test fun inrushSpikeIsNotCountedAsMinimum() {
        val step = StarterCircuit.steps(EngineType.PETROL).first { it.id == "crank_voltage" }
        val r = StepRunner.run(StarterCircuit, StarterCircuit.OK, step, intervalMs = 20)
        assertTrue("min=${r.value}", r.value > 9.6)
    }
}
