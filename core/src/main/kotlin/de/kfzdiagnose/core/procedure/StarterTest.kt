package de.kfzdiagnose.core.procedure

import de.kfzdiagnose.core.circuit.KeyPosition
import de.kfzdiagnose.core.circuit.StarterCircuit as S
import de.kfzdiagnose.core.meter.DialMode
import de.kfzdiagnose.core.meter.MeterSetup

/**
 * Geführte Prüfung des Starterstromkreises (12-V-Bordnetz).
 * ANNAHME: gängige Werkstatt-Richtwerte bei ca. 20 °C, Herstellerangaben haben Vorrang.
 */
object StarterTest {
    private val crank = Conditions(KeyPosition.START)

    fun steps(engine: EngineType): List<TestStep> = listOf(
        TestStep(
            "rest", "Batterie-Ruhespannung",
            "Zündung aus, alle Verbraucher aus. Rote Spitze an Batteriepol +, schwarze an Batteriepol −. " +
                "In echt: Fahrzeug mehrere Stunden stehen lassen (Oberflächenladung).",
            "V⎓", MeterSetup(DialMode.DC_VOLT, S.BAT_PLUS, S.BAT_MINUS), Conditions(KeyPosition.OFF),
            StepMode.STATIC, CrankMetric.MEAN,
            Limits(okMin = 12.4, okMax = 13.0, warnMin = 12.2, warnMax = 13.2),
            "≥ 12,4 V gut (12,6 V ≈ voll), 12,2–12,4 V teilentladen, < 12,2 V laden/prüfen",
        ),
        TestStep(
            "crank_voltage", "Spannungseinbruch beim Starten",
            "Spitzen bleiben an den Batteriepolen. Messung starten, kurz warten, dann den Startknopf " +
                "ca. 3 s gedrückt halten. In echt: Einspritzung deaktivieren, damit der Motor nicht anspringt.",
            "V⎓ (MIN/MAX hilft, den tiefsten Wert festzuhalten)",
            MeterSetup(DialMode.DC_VOLT, S.BAT_PLUS, S.BAT_MINUS), crank,
            StepMode.CRANKING, CrankMetric.MIN, Limits(okMin = 9.6, warnMin = 9.0),
            "≥ 9,6 V in Ordnung, 9,0–9,6 V grenzwertig, < 9,0 V Batterie oder Starter prüfen",
        ),
        TestStep(
            "plus_drop", "Spannungsfall Plusleitung",
            "Rote Spitze direkt auf den Batteriepol + (nicht die Klemme), schwarze auf Klemme 30 am Starter. " +
                "Messung starten, dann Startknopf halten.",
            "V⎓", MeterSetup(DialMode.DC_VOLT, S.BAT_PLUS, S.S30), crank,
            StepMode.CRANKING, CrankMetric.MEAN, Limits(okMax = 0.5, warnMax = 0.7),
            "≤ 0,5 V in Ordnung, bis 0,7 V grenzwertig, darüber Kabel und Klemmen prüfen",
        ),
        TestStep(
            "ground_drop", "Spannungsfall Masseleitung",
            "Rote Spitze aufs Startergehäuse, schwarze direkt auf den Batteriepol −. " +
                "Messung starten, dann Startknopf halten.",
            "V⎓", MeterSetup(DialMode.DC_VOLT, S.HOUSING, S.BAT_MINUS), crank,
            StepMode.CRANKING, CrankMetric.MEAN, Limits(okMax = 0.3, warnMax = 0.5),
            "≤ 0,3 V in Ordnung, bis 0,5 V grenzwertig, darüber Masseband und Klemmen prüfen",
        ),
        TestStep(
            "control_50", "Ansteuerung Klemme 50",
            "Rote Spitze an Klemme 50 am Magnetschalter, schwarze ans Startergehäuse. " +
                "Messung starten, dann Startknopf halten.",
            "V⎓", MeterSetup(DialMode.DC_VOLT, S.S50, S.HOUSING), crank,
            StepMode.CRANKING, CrankMetric.MEAN, Limits(okMin = 9.0, warnMin = 8.0),
            "≥ 9 V in Ordnung, 8–9 V grenzwertig, darunter zieht der Magnetschalter evtl. nicht an",
        ),
        TestStep(
            "crank_current", "Startstrom",
            "Stromzange um das Pluskabel legen, Pfeil in Stromrichtung. In echt die Zange vorher nullen. " +
                "Messung starten, dann Startknopf halten.",
            "A⎓ Zange", MeterSetup(DialMode.CLAMP_AMP, clamp = S.C_PLUS), crank,
            StepMode.CRANKING, CrankMetric.MEAN,
            when (engine) {
                EngineType.PETROL -> Limits(okMin = 80.0, okMax = 200.0, warnMin = 60.0, warnMax = 250.0)
                EngineType.DIESEL -> Limits(okMin = 150.0, okMax = 350.0, warnMin = 120.0, warnMax = 420.0)
            },
            when (engine) {
                EngineType.PETROL -> "Benziner: ca. 80–200 A beim Durchdrehen (ohne Einschaltspitze)"
                EngineType.DIESEL -> "Diesel: ca. 150–350 A beim Durchdrehen (ohne Einschaltspitze)"
            },
        ),
    )
}
