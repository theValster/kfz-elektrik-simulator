package de.kfzdiagnose.core.circuit

import de.kfzdiagnose.core.circuit.WireKind.CONTROL
import de.kfzdiagnose.core.circuit.WireKind.GROUND
import de.kfzdiagnose.core.circuit.WireKind.PLUS
import de.kfzdiagnose.core.procedure.EngineType
import de.kfzdiagnose.core.procedure.StarterTest
import de.kfzdiagnose.core.procedure.TestStep
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Ersatzschaltbild des Starterkreises (Widerstände in Ohm).
 * Batterie = Quellspannung + Innenwiderstand, Kabel/Klemmen = Widerstände,
 * Starter = Widerstand, der beim Hochlaufen durch die Gegen-EMK effektiv größer wird.
 */
data class StarterParams(
    val emfVolt: Double = 12.65,
    val internalOhm: Double = 0.011,
    val clampPlusOhm: Double = 0.0002,
    val cablePlusOhm: Double = 0.0012,
    val motorStallOhm: Double = 0.014,
    val motorRunOhm: Double = 0.055,
    val mountOhm: Double = 0.0001,
    val strapOhm: Double = 0.0008,
    val clampMinusOhm: Double = 0.0002,
    val bodyCableOhm: Double = 0.002,
    val switch50Ohm: Double = 0.08,
    val solenoidOhm: Double = 1.2,
    val solenoidPullInVolt: Double = 7.5,
    val solenoidHoldVolt: Double = 4.0,
    val ignitionLoadAmp: Double = 4.0,
    val quiescentAmp: Double = 0.03,
)

object StarterCircuit : VirtualCircuit {
    const val BAT_PLUS = "bat_plus"
    const val CLAMP_PLUS = "clamp_plus"
    const val S30 = "starter_30"
    const val S50 = "starter_50"
    const val HOUSING = "starter_housing"
    const val ENGINE = "engine_block"
    const val BODY = "body"
    const val CLAMP_MINUS = "clamp_minus"
    const val BAT_MINUS = "bat_minus"

    const val C_PLUS = "plus_cable"
    const val C_STRAP = "ground_strap"
    const val C_50 = "wire_50"

    override val id = "starter"
    override val title = "Starterstromkreis"
    override val description = "Batterie, Starterkabel, Magnetschalter, Masseband"

    override val points = listOf(
        TestPoint(BAT_PLUS, "Batteriepol +", "B+", Pt(0.10f, 0.62f)),
        TestPoint(CLAMP_PLUS, "Polklemme +", "K+", Pt(0.10f, 0.50f)),
        TestPoint(S30, "Starter Klemme 30", "30", Pt(0.68f, 0.24f)),
        TestPoint(S50, "Starter Klemme 50", "50", Pt(0.86f, 0.24f)),
        TestPoint(HOUSING, "Startergehäuse", "SG", Pt(0.78f, 0.42f)),
        TestPoint(ENGINE, "Motorblock", "MB", Pt(0.56f, 0.68f)),
        TestPoint(BODY, "Karosserie", "KA", Pt(0.48f, 0.93f)),
        TestPoint(CLAMP_MINUS, "Polklemme −", "K−", Pt(0.26f, 0.50f)),
        TestPoint(BAT_MINUS, "Batteriepol −", "B−", Pt(0.26f, 0.62f)),
    )

    override val clamps = listOf(
        ClampSpot(C_PLUS, "Pluskabel (Batterie → Starter)", Pt(0.42f, 0.14f)),
        ClampSpot(C_STRAP, "Masseband (Motor → Batterie)", Pt(0.42f, 0.60f)),
        ClampSpot(C_50, "Steuerleitung Klemme 50", Pt(0.70f, 0.035f)),
    )

    override val shapes = listOf(
        // Pins Batterie: Plus, Minus
        Shape.Symbol(SymbolKind.BATTERY, Pt(0.03f, 0.62f), Pt(0.33f, 0.85f), "G1", "Batterie 12 V",
            listOf(Pt(0.10f, 0.62f), Pt(0.26f, 0.62f))),
        // Pins Starter: 30, 50, Gehäuse (31)
        Shape.Symbol(SymbolKind.STARTER, Pt(0.60f, 0.24f), Pt(0.95f, 0.42f), "M1", "Starter",
            listOf(Pt(0.68f, 0.24f), Pt(0.86f, 0.24f), Pt(0.78f, 0.42f))),
        Shape.Box(Pt(0.56f, 0.50f), Pt(0.97f, 0.86f), "Motorblock", "Masse 31"),
        // Pins Schalter: Eingang, Ausgang
        Shape.Symbol(SymbolKind.SWITCH, Pt(0.24f, 0.00f), Pt(0.40f, 0.07f), "S1", "Zündschloss",
            listOf(Pt(0.24f, 0.035f), Pt(0.40f, 0.035f))),
        Shape.Wire(listOf(Pt(0.10f, 0.62f), Pt(0.10f, 0.50f)), PLUS),
        Shape.Wire(listOf(Pt(0.10f, 0.50f), Pt(0.10f, 0.14f), Pt(0.68f, 0.14f), Pt(0.68f, 0.24f)), PLUS),
        Shape.Wire(listOf(Pt(0.10f, 0.14f), Pt(0.16f, 0.14f), Pt(0.16f, 0.035f), Pt(0.24f, 0.035f)), PLUS),
        Shape.Wire(listOf(Pt(0.40f, 0.035f), Pt(0.86f, 0.035f), Pt(0.86f, 0.24f)), CONTROL),
        Shape.Wire(listOf(Pt(0.26f, 0.62f), Pt(0.26f, 0.50f)), GROUND),
        Shape.Wire(listOf(Pt(0.26f, 0.50f), Pt(0.42f, 0.50f), Pt(0.42f, 0.68f), Pt(0.56f, 0.68f)), GROUND),
        Shape.Wire(listOf(Pt(0.34f, 0.50f), Pt(0.34f, 0.93f), Pt(0.48f, 0.93f)), GROUND),
        Shape.Wire(listOf(Pt(0.78f, 0.42f), Pt(0.78f, 0.50f)), GROUND),
        Shape.Ground(Pt(0.48f, 0.93f)),
    )

    override val controls = Controls(canCrank = true)
    override val batteryPoints = setOf(BAT_PLUS, BAT_MINUS)

    private val base = StarterParams()
    val OK = Scenario("ok", "Alles in Ordnung", "Motor dreht normal durch.", "Alle Werte im Sollbereich.", base)
    val WEAK_BATTERY = Scenario(
        "weak_battery", "Batterie schwach", "Motor dreht sehr langsam durch.",
        "Ruhespannung zu niedrig und starker Einbruch beim Starten: hoher Innenwiderstand, " +
            "Batterie laden und Belastungstest machen bzw. tauschen.",
        base.copy(emfVolt = 12.15, internalOhm = 0.030),
    )
    val BAD_GROUND = Scenario(
        "bad_ground", "Masseband korrodiert", "Motor dreht langsam, Batterie ist aber voll.",
        "Großer Spannungsfall zwischen Startergehäuse und Batterie −: Masseband bzw. dessen " +
            "Anschlüsse reinigen oder tauschen.",
        base.copy(strapOhm = 0.0040),
    )
    val BAD_PLUS = Scenario(
        "bad_plus", "Polklemme + oxidiert", "Motor dreht langsam, manchmal nur ein Klacken.",
        "Spannungsfall zwischen Batteriepol + und Klemme 30 zu groß. Der Großteil fällt zwischen " +
            "Pol und Polklemme ab: Klemme reinigen und fest anziehen.",
        base.copy(clampPlusOhm = 0.0045),
    )
    val HEAVY_STARTER = Scenario(
        "heavy_starter", "Starter schwergängig", "Motor dreht schwer, Kabel werden warm.",
        "Startstrom deutlich zu hoch bei guten Leitungen: Starter (Lager, Anker, Kohlen) prüfen.",
        base.copy(motorRunOhm = 0.026),
    )
    val BAD_50 = Scenario(
        "bad_50", "Steuerleitung 50 / Zündschloss defekt", "Beim Starten passiert nichts.",
        "An Klemme 50 kommt beim Starten zu wenig Spannung an, der Magnetschalter zieht nicht an: " +
            "Zündschloss, Startrelais und Leitung 50 prüfen.",
        base.copy(switch50Ohm = 1.6),
    )
    override val scenarios = listOf(OK, WEAK_BATTERY, BAD_GROUND, BAD_PLUS, HEAVY_STARTER, BAD_50)

    override fun steps(engine: EngineType): List<TestStep> = StarterTest.steps(engine)
    override fun flow(engine: EngineType) = de.kfzdiagnose.core.procedure.TestFlows.starter

    /** In dieser Übung ist die Einspritzung abgeklemmt: der Motor dreht nur durch. */
    override fun engineStarts(scenario: Scenario, crankMs: Long) = false

    private const val INRUSH_TAU_S = 0.08
    private const val RIPPLE_HZ = 3.0
    private const val RIPPLE = 0.12

    override fun solve(scenario: Scenario, state: VehicleState): CircuitSolution {
        val p = scenario.params as StarterParams
        if (!state.batteryConnected) {
            return CircuitSolution(
                points.associate { it.id to null } + mapOf(BAT_PLUS to p.emfVolt, BAT_MINUS to 0.0),
                status = listOf("Batterie abgeklemmt"),
            )
        }
        val key = state.key
        val iIgn = if (key == KeyPosition.OFF) p.quiescentAmp else p.ignitionLoadAmp
        var iMain = 0.0
        var i50 = 0.0
        var engaged = false

        if (key == KeyPosition.START) {
            fun control(iMainNow: Double): Double {
                val iBat = iMainNow + iIgn + i50
                val vClampPlus = p.emfVolt - iBat * (p.internalOhm + p.clampPlusOhm)
                val vBody = iBat * p.clampMinusOhm + (iIgn + i50) * p.bodyCableOhm
                return (vClampPlus - vBody) / (p.switch50Ohm + p.solenoidOhm)
            }
            // Anziehen entscheidet sich, solange noch kein Hauptstrom fließt
            repeat(3) { i50 = control(0.0) }
            engaged = i50 * p.solenoidOhm >= p.solenoidPullInVolt
            // Halten: Steuer- und Hauptstrom beeinflussen sich über die Batteriespannung
            if (engaged) repeat(6) {
                val t = state.crankMs / 1000.0
                val rMotor = p.motorStallOhm + (p.motorRunOhm - p.motorStallOhm) * (1 - exp(-t / INRUSH_TAU_S))
                val rLoop = p.internalOhm + p.clampPlusOhm + p.cablePlusOhm + rMotor +
                    p.mountOhm + p.strapOhm + p.clampMinusOhm
                val ripple = if (t > 3 * INRUSH_TAU_S) 1 + RIPPLE * sin(2 * PI * RIPPLE_HZ * t) else 1.0
                iMain = (p.emfVolt - (iIgn + i50) * p.internalOhm) / rLoop * ripple
                i50 = control(iMain)
            }
            if (engaged && i50 * p.solenoidOhm < p.solenoidHoldVolt) {
                engaged = false; iMain = 0.0; i50 = control(0.0)
            }
        }

        val iBat = iMain + iIgn + i50
        val vBatPlus = p.emfVolt - iBat * p.internalOhm
        val vClampPlus = vBatPlus - iBat * p.clampPlusOhm
        val v30 = vClampPlus - iMain * p.cablePlusOhm
        val vClampMinus = iBat * p.clampMinusOhm
        val vBody = vClampMinus + (iIgn + i50) * p.bodyCableOhm
        val vEngine = vClampMinus + iMain * p.strapOhm
        val vHousing = vEngine + iMain * p.mountOhm
        val v50 = if (key == KeyPosition.START) vBody + i50 * p.solenoidOhm else vBody

        val status = when {
            key != KeyPosition.START -> emptyList()
            engaged -> listOf("Starter dreht den Motor durch")
            i50 > 1 -> listOf("Klack … Starter dreht nicht")
            else -> listOf("Nichts passiert")
        }
        return CircuitSolution(
            potentials = mapOf(
                BAT_PLUS to vBatPlus, CLAMP_PLUS to vClampPlus, S30 to v30, S50 to v50,
                HOUSING to vHousing, ENGINE to vEngine, BODY to vBody, CLAMP_MINUS to vClampMinus, BAT_MINUS to 0.0,
            ),
            currents = mapOf(C_PLUS to iMain, C_STRAP to iMain, C_50 to i50),
            cranking = engaged,
            status = status,
        )
    }

    /** Magnetschalter ist im Ruhezustand offen: zwischen 30 und Startergehäuse keine Verbindung. */
    override fun resistance(scenario: Scenario, a: String, b: String): Double? {
        val p = scenario.params as StarterParams
        return ResistorTree(listOf(
            Triple(CLAMP_PLUS, S30, p.cablePlusOhm),
            Triple(S50, HOUSING, p.solenoidOhm),
            Triple(HOUSING, ENGINE, p.mountOhm),
            Triple(ENGINE, CLAMP_MINUS, p.strapOhm),
            Triple(CLAMP_MINUS, BODY, p.bodyCableOhm),
        )).between(a, b)
    }
}
