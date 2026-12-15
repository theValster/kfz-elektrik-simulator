package de.kfzdiagnose.core.procedure

import de.kfzdiagnose.core.circuit.IgnitionCircuit as Z
import de.kfzdiagnose.core.circuit.KeyPosition
import de.kfzdiagnose.core.meter.DialMode
import de.kfzdiagnose.core.meter.MeterSetup

/**
 * Geführte Prüfung einer Transistor-Spulenzündung (Zündspule mit Kl. 15, 1, 4 und Zündmodul).
 * ANNAHME: typische Richtwerte, die Widerstände hängen stark vom Spulentyp ab, Herstellerangaben gehen vor.
 */
object IgnitionTest {
    private val idle = Conditions(KeyPosition.RUNNING, rpmMax = 1200)
    private val off = Conditions(KeyPosition.OFF, batteryConnected = false)

    fun steps(): List<TestStep> = listOf(
        TestStep(
            "supply_15", "Versorgung Klemme 15",
            "Zündung ein, Motor aus. Rote Spitze an Kl. 15 der Zündspule, schwarze an den Motorblock.",
            "V⎓", MeterSetup(DialMode.DC_VOLT, Z.COIL_15, Z.ENGINE), Conditions(KeyPosition.IGNITION),
            StepMode.STATIC, CrankMetric.MEAN, Limits(okMin = 12.0, warnMin = 11.5),
            "≥ 12 V in Ordnung (fast Batteriespannung). Achtung: ohne Last sagt das wenig über Übergangswiderstände",
        ),
        TestStep(
            "terminal_1", "Spannung an Klemme 1",
            "Zündung ein, Motor aus. Rote Spitze an Kl. 1 der Zündspule, schwarze an den Motorblock.",
            "V⎓", MeterSetup(DialMode.DC_VOLT, Z.COIL_1, Z.ENGINE), Conditions(KeyPosition.IGNITION),
            StepMode.STATIC, CrankMetric.MEAN, Limits(okMin = 12.0, warnMin = 11.5),
            "≈ Batteriespannung in Ordnung (Primärwicklung durchgängig). 0 V = Primärwicklung unterbrochen",
        ),
        TestStep(
            "drop_15", "Spannungsfall Leitung 15 im Betrieb",
            "Motor im Leerlauf. Rote Spitze an den Sicherungsausgang 15, schwarze an Kl. 15 der Zündspule.",
            "V⎓", MeterSetup(DialMode.DC_VOLT, Z.FUSE_15, Z.COIL_15), idle,
            StepMode.STATIC, CrankMetric.MEAN, Limits(okMax = 0.5, warnMax = 1.0),
            "≤ 0,5 V in Ordnung, darüber Stecker, Sicherung und Leitung 15 prüfen",
        ),
        TestStep(
            "module_ground", "Spannungsfall Masse Zündmodul",
            "Motor im Leerlauf. Rote Spitze an die Masse des Zündmoduls, schwarze an Batteriepol −.",
            "V⎓", MeterSetup(DialMode.DC_VOLT, Z.MODULE_GND, Z.BAT_MINUS), idle,
            StepMode.STATIC, CrankMetric.MEAN, Limits(okMax = 0.2, warnMax = 0.4),
            "≤ 0,2 V in Ordnung, darüber Masseanschluss des Zündmoduls reinigen",
        ),
        TestStep(
            "primary_ohm", "Widerstand Primärwicklung",
            "Batterie abklemmen. Drehschalter auf Ω. Spitzen an Kl. 15 und Kl. 1 der Zündspule.",
            "Ω", MeterSetup(DialMode.RESISTANCE, Z.COIL_15, Z.COIL_1), off,
            StepMode.STATIC, CrankMetric.MEAN,
            Limits(okMin = 0.5, okMax = 2.0, warnMin = 0.4, warnMax = 3.0),
            "ca. 0,5–2 Ω (inkl. ca. 0,2 Ω Messleitungen). Kleiner = Windungsschluss, OL = Unterbrechung",
        ),
        TestStep(
            "secondary_ohm", "Widerstand Sekundärwicklung",
            "Batterie abgeklemmt lassen. Spitzen an Kl. 1 und Kl. 4 (Hochspannungsausgang) der Zündspule.",
            "Ω", MeterSetup(DialMode.RESISTANCE, Z.COIL_1, Z.COIL_4), off,
            StepMode.STATIC, CrankMetric.MEAN,
            Limits(okMin = 6000.0, okMax = 16000.0, warnMin = 5000.0, warnMax = 20000.0),
            "ca. 6–16 kΩ in Ordnung, OL = Sekundärwicklung unterbrochen",
        ),
    )
}
