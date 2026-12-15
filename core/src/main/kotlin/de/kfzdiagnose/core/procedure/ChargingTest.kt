package de.kfzdiagnose.core.procedure

import de.kfzdiagnose.core.circuit.ChargingCircuit as G
import de.kfzdiagnose.core.circuit.KeyPosition
import de.kfzdiagnose.core.meter.DialMode
import de.kfzdiagnose.core.meter.MeterSetup

/**
 * Geführte Prüfung des Ladestromkreises (Drehstromgenerator mit Regler, 12 V).
 * ANNAHME: gängige Werkstatt-Richtwerte, Herstellerangaben haben Vorrang. Moderne Generatoren
 * mit LIN-Regler oder Batteriesensor stellen die Ladespannung variabel ein (12,5–15 V).
 */
object ChargingTest {
    private val idle = Conditions(KeyPosition.RUNNING, rpmMax = 1000, loadsOn = false)
    private val load = Conditions(KeyPosition.RUNNING, rpmMin = 1800, rpmMax = 2500, loadsOn = true)

    fun steps(): List<TestStep> = listOf(
        TestStep(
            "rest", "Batterie-Ruhespannung",
            "Motor aus, Zündung aus. Rote Spitze an Batteriepol +, schwarze an Batteriepol −.",
            "V⎓", MeterSetup(DialMode.DC_VOLT, G.BAT_PLUS, G.BAT_MINUS), Conditions(KeyPosition.OFF),
            StepMode.STATIC, CrankMetric.MEAN,
            Limits(okMin = 12.4, okMax = 13.0, warnMin = 12.2, warnMax = 13.2),
            "≥ 12,4 V gut, 12,2–12,4 V teilentladen, < 12,2 V erst laden",
        ),
        TestStep(
            "idle_voltage", "Ladespannung im Leerlauf",
            "Motor starten, Leerlauf (unter 1000 /min), alle Verbraucher aus. Spitzen an den Batteriepolen.",
            "V⎓", MeterSetup(DialMode.DC_VOLT, G.BAT_PLUS, G.BAT_MINUS), idle,
            StepMode.STATIC, CrankMetric.MEAN,
            Limits(okMin = 13.8, okMax = 14.8, warnMin = 13.5, warnMax = 15.0),
            "13,8–14,8 V in Ordnung. Darunter lädt er zu wenig, über 15 V Regler defekt (Überladung)",
        ),
        TestStep(
            "load_voltage", "Ladespannung unter Last",
            "Drehzahl auf ca. 2000 /min, Verbraucher einschalten. Spitzen an den Batteriepolen.",
            "V⎓", MeterSetup(DialMode.DC_VOLT, G.BAT_PLUS, G.BAT_MINUS), load,
            StepMode.STATIC, CrankMetric.MEAN,
            Limits(okMin = 13.5, okMax = 14.8, warnMin = 13.2, warnMax = 15.0),
            "≥ 13,5 V in Ordnung. Bricht sie ein: Riemen, Generatorleistung oder Dioden prüfen",
        ),
        TestStep(
            "plus_drop", "Spannungsfall Ladeleitung",
            "2000 /min, Verbraucher an. Rote Spitze an Generator B+, schwarze an Batteriepol +.",
            "V⎓", MeterSetup(DialMode.DC_VOLT, G.GEN_BPLUS, G.BAT_PLUS), load,
            StepMode.STATIC, CrankMetric.MEAN, Limits(okMax = 0.4, warnMax = 0.6),
            "≤ 0,4 V in Ordnung, bis 0,6 V grenzwertig, darüber Ladeleitung und Anschlüsse prüfen",
        ),
        TestStep(
            "ground_drop", "Spannungsfall Generatormasse",
            "2000 /min, Verbraucher an. Rote Spitze ans Generatorgehäuse, schwarze an Batteriepol −.",
            "V⎓", MeterSetup(DialMode.DC_VOLT, G.GEN_HOUSING, G.BAT_MINUS), load,
            StepMode.STATIC, CrankMetric.MEAN, Limits(okMax = 0.2, warnMax = 0.4),
            "≤ 0,2 V in Ordnung, bis 0,4 V grenzwertig, darüber Masseverbindung Generator/Motor prüfen",
        ),
        TestStep(
            "ripple", "Welligkeit (Diodenprüfung)",
            "2000 /min, Verbraucher an. Drehschalter auf V~. Rote Spitze an Generator B+, schwarze ans Generatorgehäuse.",
            "V~", MeterSetup(DialMode.AC_VOLT, G.GEN_BPLUS, G.GEN_HOUSING), load,
            StepMode.STATIC, CrankMetric.MEAN, Limits(okMax = 0.5, warnMax = 1.0),
            "≤ 0,5 V~ in Ordnung, darüber ist vermutlich eine Gleichrichterdiode defekt",
        ),
    )
}
