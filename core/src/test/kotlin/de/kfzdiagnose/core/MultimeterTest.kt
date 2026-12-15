package de.kfzdiagnose.core

import de.kfzdiagnose.core.circuit.IgnitionCircuit
import de.kfzdiagnose.core.circuit.KeyPosition
import de.kfzdiagnose.core.circuit.StarterCircuit
import de.kfzdiagnose.core.meter.DialMode
import de.kfzdiagnose.core.meter.MeterSetup
import de.kfzdiagnose.core.sim.Simulation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class MultimeterTest {
    @Test fun voltagesAroundStarterLoopAddUp() {
        val sim = Simulation(StarterCircuit, StarterCircuit.OK, Random(1))
        sim.setKey(KeyPosition.START, 0)
        val v = sim.tick(1000).solution.potentials.mapValues { it.value!! }
        val bat = v.getValue(StarterCircuit.BAT_PLUS)
        val sum = (bat - v.getValue(StarterCircuit.S30)) +
            (v.getValue(StarterCircuit.S30) - v.getValue(StarterCircuit.HOUSING)) + v.getValue(StarterCircuit.HOUSING)
        assertEquals(bat, sum, 1e-9)
    }

    @Test fun reversedLeadsShowNegative() {
        val sim = Simulation(StarterCircuit, random = Random(1))
        sim.setup = MeterSetup(DialMode.DC_VOLT, StarterCircuit.BAT_MINUS, StarterCircuit.BAT_PLUS)
        assertTrue(sim.tick(0).meter.value < -12)
        assertTrue(sim.tick(0).meter.display.startsWith("-12,"))
    }

    @Test fun ohmOnlyWhenDisconnected() {
        val sim = Simulation(StarterCircuit, random = Random(1))
        sim.setup = MeterSetup(DialMode.RESISTANCE, StarterCircuit.S50, StarterCircuit.HOUSING)
        assertNotNull(sim.tick(0).meter.error)
        sim.setBatteryConnected(false, 0)
        val m = sim.tick(0).meter
        assertNull(m.error)
        assertEquals(1.4, m.value, 0.06)
    }

    @Test fun solenoidContactsOpenAtRest() {
        assertNull(StarterCircuit.resistance(StarterCircuit.OK, StarterCircuit.S30, StarterCircuit.HOUSING))
    }

    @Test fun highVoltageWarning() {
        val sim = Simulation(IgnitionCircuit, random = Random(1))
        sim.setup = MeterSetup(DialMode.DC_VOLT, IgnitionCircuit.COIL_4, IgnitionCircuit.ENGINE)
        sim.setKey(KeyPosition.START, 0)
        assertNotNull(sim.tick(100).meter.error)
    }

    @Test fun kiloOhmDisplay() {
        val sim = Simulation(IgnitionCircuit, random = Random(1))
        sim.setBatteryConnected(false, 0)
        sim.setup = MeterSetup(DialMode.RESISTANCE, IgnitionCircuit.COIL_1, IgnitionCircuit.COIL_4)
        val m = sim.tick(0).meter
        assertEquals("kΩ", m.displayUnit)
        assertEquals("9,50", m.display)
    }
}
