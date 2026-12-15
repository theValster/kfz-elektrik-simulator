package de.kfzdiagnose.core.circuit

import de.kfzdiagnose.core.circuit.WireKind.CONTROL
import de.kfzdiagnose.core.circuit.WireKind.GROUND
import de.kfzdiagnose.core.circuit.WireKind.HIGH_VOLTAGE
import de.kfzdiagnose.core.circuit.WireKind.PLUS
import de.kfzdiagnose.core.procedure.EngineType
import de.kfzdiagnose.core.procedure.IgnitionTest
import de.kfzdiagnose.core.procedure.TestStep
import kotlin.math.min

/** Ersatzmodell Transistor-Spulenzündung: Zündspule (Kl. 15, 1, 4), Zündmodul, Versorgung über Kl. 15. */
data class IgnitionParams(
    val emfVolt: Double = 12.65,
    val internalOhm: Double = 0.011,
    val runningVolt: Double = 14.1,       // Bordnetz bei laufendem Motor (Generator lädt)
    val crankAmp: Double = 170.0,
    val switchOhm: Double = 0.01,         // Batterie → Zündschloss → Sicherung
    val supplyOhm: Double = 0.08,         // Sicherung → Stecker Kl. 15 Zündspule
    val primaryOhm: Double = 0.75,        // Infinity = unterbrochen
    val secondaryOhm: Double = 9500.0,    // Infinity = unterbrochen
    val moduleGroundOhm: Double = 0.01,
    val strapOhm: Double = 0.0008,
    val otherLoadAmp: Double = 3.0,       // weitere Verbraucher an Kl. 15
    val currentLimitAmp: Double = 7.0,    // Primärstrombegrenzung im Zündmodul
    val dwell: Double = 0.45,             // Schließzeit-Anteil
    val moduleDropVolt: Double = 1.2,
)

object IgnitionCircuit : VirtualCircuit {
    const val BAT_PLUS = "bat_plus"
    const val BAT_MINUS = "bat_minus"
    const val FUSE_15 = "fuse_15"
    const val COIL_15 = "coil_15"
    const val COIL_1 = "coil_1"
    const val COIL_4 = "coil_4"
    const val MODULE_GND = "module_gnd"
    const val ENGINE = "engine_block"

    const val C_15 = "wire_15"

    override val id = "ignition"
    override val title = "Zündanlage"
    override val description = "Zündspule, Zündmodul, Versorgung Kl. 15, Zündkerze"

    override val points = listOf(
        TestPoint(BAT_PLUS, "Batteriepol +", "B+", Pt(0.10f, 0.62f)),
        TestPoint(BAT_MINUS, "Batteriepol −", "B−", Pt(0.26f, 0.62f)),
        TestPoint(FUSE_15, "Sicherungsausgang 15", "S15", Pt(0.24f, 0.16f)),
        TestPoint(COIL_15, "Zündspule Kl. 15", "15", Pt(0.50f, 0.14f)),
        TestPoint(COIL_1, "Zündspule Kl. 1", "1", Pt(0.50f, 0.28f)),
        TestPoint(COIL_4, "Zündspule Kl. 4 (Hochspannung)", "4", Pt(0.75f, 0.21f), highVoltage = true),
        TestPoint(MODULE_GND, "Masse Zündmodul", "ZM−", Pt(0.35f, 0.48f)),
        TestPoint(ENGINE, "Motorblock", "MB", Pt(0.56f, 0.66f)),
    )

    override val clamps = listOf(ClampSpot(C_15, "Leitung 15 zur Zündspule", Pt(0.37f, 0.16f)))

    override val shapes = listOf(
        Shape.Symbol(SymbolKind.BATTERY, Pt(0.03f, 0.62f), Pt(0.33f, 0.85f), "G1", "Batterie 12 V",
            listOf(Pt(0.10f, 0.62f), Pt(0.26f, 0.62f))),
        Shape.Symbol(SymbolKind.SWITCH, Pt(0.02f, 0.08f), Pt(0.24f, 0.24f), "S1", "Zündschloss + Sicherung",
            listOf(Pt(0.10f, 0.24f), Pt(0.24f, 0.16f))),
        // Pins Zündspule: 15, 1, 4
        Shape.Symbol(SymbolKind.IGNITION_COIL, Pt(0.50f, 0.06f), Pt(0.75f, 0.33f), "T1", "Zündspule",
            listOf(Pt(0.50f, 0.14f), Pt(0.50f, 0.28f), Pt(0.75f, 0.21f))),
        Shape.Box(Pt(0.26f, 0.36f), Pt(0.44f, 0.48f), "A1 Zündmodul"),
        // Pins Zündkerze: Mittelelektrode (oben), Masse (unten)
        Shape.Symbol(SymbolKind.SPARK_PLUG, Pt(0.80f, 0.12f), Pt(0.96f, 0.46f), "", "Zündkerze",
            listOf(Pt(0.80f, 0.21f), Pt(0.88f, 0.46f))),
        Shape.Box(Pt(0.56f, 0.48f), Pt(0.97f, 0.86f), "Motorblock", "Masse 31"),
        Shape.Wire(listOf(Pt(0.10f, 0.62f), Pt(0.10f, 0.24f)), PLUS),
        Shape.Wire(listOf(Pt(0.24f, 0.16f), Pt(0.40f, 0.16f), Pt(0.40f, 0.14f), Pt(0.50f, 0.14f)), PLUS),
        Shape.Wire(listOf(Pt(0.50f, 0.28f), Pt(0.35f, 0.28f), Pt(0.35f, 0.36f)), CONTROL),
        Shape.Wire(listOf(Pt(0.75f, 0.21f), Pt(0.80f, 0.21f)), HIGH_VOLTAGE),
        Shape.Wire(listOf(Pt(0.35f, 0.48f), Pt(0.35f, 0.58f), Pt(0.56f, 0.58f)), GROUND),
        Shape.Wire(listOf(Pt(0.26f, 0.62f), Pt(0.26f, 0.55f), Pt(0.30f, 0.55f), Pt(0.30f, 0.76f), Pt(0.56f, 0.76f)), GROUND),
        Shape.Wire(listOf(Pt(0.88f, 0.46f), Pt(0.88f, 0.48f)), GROUND),
    )

    override val controls = Controls(canCrank = true, rpm = true, loads = false)
    override val batteryPoints = setOf(BAT_PLUS, BAT_MINUS)

    private val base = IgnitionParams()
    val OK = Scenario("ok", "Alles in Ordnung", "Motor springt an und läuft rund.", "Alle Werte im Sollbereich.", base)
    val BAD_SUPPLY = Scenario(
        "bad_supply", "Stecker Kl. 15 korrodiert", "Motor läuft unruhig, Aussetzer unter Last.",
        "Ohne Last ist Kl. 15 in Ordnung, im Betrieb fällt an Stecker/Leitung 15 zu viel Spannung ab: " +
            "Stecker reinigen, Leitung prüfen.",
        base.copy(supplyOhm = 0.9),
    )
    val PRIMARY_OPEN = Scenario(
        "primary_open", "Primärwicklung unterbrochen", "Motor dreht, springt aber nicht an.",
        "Kl. 1 hat bei Zündung ein keine Spannung, Primärwiderstand OL: Zündspule tauschen.",
        base.copy(primaryOhm = Double.POSITIVE_INFINITY),
    )
    val SECONDARY_OPEN = Scenario(
        "secondary_open", "Sekundärwicklung unterbrochen", "Motor dreht, springt aber nicht an.",
        "Versorgung und Primärseite in Ordnung, Sekundärwiderstand OL: Zündspule tauschen.",
        base.copy(secondaryOhm = Double.POSITIVE_INFINITY),
    )
    val SHORTED_TURNS = Scenario(
        "shorted_turns", "Windungsschluss Primärwicklung", "Zündspule wird heiß, Aussetzer bei warmem Motor.",
        "Primärwiderstand deutlich zu klein: Windungsschluss, Zündspule tauschen.",
        base.copy(primaryOhm = 0.12),
    )
    val BAD_MODULE_GROUND = Scenario(
        "bad_module_ground", "Masse Zündmodul schlecht", "Schwacher Zündfunke, Startprobleme.",
        "Großer Spannungsfall an der Masse des Zündmoduls: Masseanschluss reinigen und festziehen.",
        base.copy(moduleGroundOhm = 0.5),
    )
    override val scenarios = listOf(OK, BAD_SUPPLY, PRIMARY_OPEN, SECONDARY_OPEN, SHORTED_TURNS, BAD_MODULE_GROUND)

    override fun steps(engine: EngineType): List<TestStep> = IgnitionTest.steps()
    override fun flow(engine: EngineType) = de.kfzdiagnose.core.procedure.TestFlows.ignition

    private fun sparkOk(p: IgnitionParams) = p.primaryOhm.isFinite() && p.secondaryOhm.isFinite()

    override fun engineStarts(scenario: Scenario, crankMs: Long) =
        crankMs >= 700 && sparkOk(scenario.params as IgnitionParams)

    override fun solve(scenario: Scenario, state: VehicleState): CircuitSolution {
        val p = scenario.params as IgnitionParams
        if (!state.batteryConnected) {
            return CircuitSolution(
                points.associate { it.id to null } + mapOf(BAT_PLUS to p.emfVolt, BAT_MINUS to 0.0),
                status = listOf("Batterie abgeklemmt"),
            )
        }
        val key = state.key
        val vBat = when (key) {
            KeyPosition.RUNNING -> p.runningVolt
            KeyPosition.START -> p.emfVolt - p.crankAmp * p.internalOhm
            else -> p.emfVolt - 0.5 * p.internalOhm
        }
        val on15 = key != KeyPosition.OFF
        // Ruhestromabschaltung: bei stehendem Motor schaltet das Zündmodul den Primärstrom ab
        val switching = key == KeyPosition.START || key == KeyPosition.RUNNING
        var iOn = 0.0
        var vFuse = vBat; var v15 = vBat; var vEngine = 0.0; var vMod = 0.0
        if (on15) repeat(5) {
            val iPrim = iOn * p.dwell
            vEngine = (iPrim + p.otherLoadAmp) * p.strapOhm
            vMod = vEngine + iPrim * p.moduleGroundOhm
            vFuse = vBat - (iPrim + p.otherLoadAmp) * p.switchOhm
            v15 = vFuse - iPrim * p.supplyOhm
            iOn = if (switching && p.primaryOhm.isFinite()) {
                min((vFuse - vEngine - p.moduleDropVolt) / (p.supplyOhm + p.primaryOhm + p.moduleGroundOhm), p.currentLimitAmp)
            } else 0.0
        }
        val iPrim = iOn * p.dwell
        val v1 = when {
            !on15 -> 0.0
            !p.primaryOhm.isFinite() -> vMod          // keine Verbindung zu 15, Modul zieht Kl. 1 auf Masse
            switching -> p.dwell * (vMod + p.moduleDropVolt) + (1 - p.dwell) * v15 // Mittelwert der Schaltvorgänge
            else -> v15
        }
        val status = buildList {
            when (key) {
                KeyPosition.START -> add(if (sparkOk(p)) "Starter dreht, Zündfunke da" else "Starter dreht, kein Zündfunke")
                KeyPosition.RUNNING -> {
                    add("Motor läuft, ${state.rpm} /min")
                    if (v15 < vBat - 1.0 || vMod - vEngine > 0.5) add("Motor läuft unruhig (Aussetzer)")
                    if (p.primaryOhm < 0.4) add("Zündspule wird heiß")
                }
                KeyPosition.IGNITION -> add("Zündung ein (Primärstrom abgeschaltet)")
                else -> {}
            }
        }
        return CircuitSolution(
            potentials = mapOf(
                BAT_PLUS to vBat, BAT_MINUS to 0.0, FUSE_15 to vFuse, COIL_15 to v15, COIL_1 to v1,
                COIL_4 to v1, MODULE_GND to vMod, ENGINE to vEngine,
            ),
            currents = mapOf(C_15 to iPrim),
            ripple = if (switching) mapOf(COIL_1 to 0.45 * v15) else emptyMap(),
            cranking = key == KeyPosition.START,
            status = status,
        )
    }

    override fun resistance(scenario: Scenario, a: String, b: String): Double? {
        val p = scenario.params as IgnitionParams
        return ResistorTree(listOf(
            Triple(FUSE_15, COIL_15, p.supplyOhm),
            Triple(COIL_15, COIL_1, p.primaryOhm),
            Triple(COIL_1, COIL_4, p.secondaryOhm),
            Triple(MODULE_GND, ENGINE, p.moduleGroundOhm),
        )).between(a, b)
    }
}
