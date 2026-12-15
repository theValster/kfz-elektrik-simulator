package de.kfzdiagnose.core.circuit

import de.kfzdiagnose.core.circuit.WireKind.CONTROL
import de.kfzdiagnose.core.circuit.WireKind.GROUND
import de.kfzdiagnose.core.circuit.WireKind.PLUS
import de.kfzdiagnose.core.procedure.ChargingTest
import de.kfzdiagnose.core.procedure.EngineType
import de.kfzdiagnose.core.procedure.TestStep
import kotlin.math.min
import kotlin.math.sqrt

/** Ersatzmodell Ladestromkreis: Drehstromgenerator mit Regler, Batterie, Verbraucher. */
data class ChargingParams(
    val emfVolt: Double = 12.6,
    val internalOhm: Double = 0.011,        // Entladen
    val chargeOhm: Double = 0.10,           // Ladeaufnahme der Batterie (vereinfacht)
    val regulatorVolt: Double = 14.3,
    val nominalAmp: Double = 90.0,
    val outputFactor: Double = 1.0,         // < 1 bei Diodenschaden, 0 = lädt gar nicht
    val beltLimitAmp: Double = Double.POSITIVE_INFINITY, // rutschender Riemen begrenzt die Leistung
    val rippleVolt: Double = 0.15,          // V~ an B+ bei Volllast
    val chargeCableOhm: Double = 0.003,     // Generator B+ → Batterie +
    val genGroundOhm: Double = 0.001,       // Generatorgehäuse → Motorblock
    val strapOhm: Double = 0.0008,          // Motorblock → Batterie −
    val baseLoadAmp: Double = 15.0,         // Steuergeräte, Pumpe, Zündung bei laufendem Motor
    val extraLoadAmp: Double = 45.0,        // Licht, Gebläse, Heckscheibe
    val ignitionAmp: Double = 4.0,
    val quiescentAmp: Double = 0.03,
    val crankAmp: Double = 170.0,
)

object ChargingCircuit : VirtualCircuit {
    const val BAT_PLUS = "bat_plus"
    const val BAT_MINUS = "bat_minus"
    const val GEN_BPLUS = "gen_bplus"
    const val GEN_DPLUS = "gen_dplus"
    const val GEN_HOUSING = "gen_housing"
    const val ENGINE = "engine_block"

    const val C_CHARGE = "charge_cable"
    const val C_BATTERY = "battery_cable"

    override val id = "charging"
    override val title = "Generator / Ladestromkreis"
    override val description = "Generator, Regler, Ladeleitung, Batterie, Verbraucher"

    override val points = listOf(
        TestPoint(BAT_PLUS, "Batteriepol +", "B+", Pt(0.10f, 0.62f)),
        TestPoint(BAT_MINUS, "Batteriepol −", "B−", Pt(0.26f, 0.62f)),
        TestPoint(GEN_BPLUS, "Generator B+", "G+", Pt(0.66f, 0.12f)),
        TestPoint(GEN_DPLUS, "Generator D+ / L", "D+", Pt(0.58f, 0.30f)),
        TestPoint(GEN_HOUSING, "Generatorgehäuse", "GG", Pt(0.76f, 0.40f)),
        TestPoint(ENGINE, "Motorblock", "MB", Pt(0.56f, 0.68f)),
    )

    override val clamps = listOf(
        ClampSpot(C_CHARGE, "Ladeleitung (Generator → Batterie)", Pt(0.40f, 0.05f)),
        ClampSpot(C_BATTERY, "Batteriekabel + (+ = Batterie wird geladen)", Pt(0.10f, 0.53f)),
    )

    override val shapes = listOf(
        Shape.Symbol(SymbolKind.BATTERY, Pt(0.03f, 0.62f), Pt(0.33f, 0.85f), "G1", "Batterie 12 V",
            listOf(Pt(0.10f, 0.62f), Pt(0.26f, 0.62f))),
        // Pins Generator: B+, D+, Gehäuse (31)
        Shape.Symbol(SymbolKind.GENERATOR, Pt(0.58f, 0.12f), Pt(0.95f, 0.40f), "G2", "Generator",
            listOf(Pt(0.66f, 0.12f), Pt(0.58f, 0.30f), Pt(0.76f, 0.40f))),
        Shape.Box(Pt(0.56f, 0.50f), Pt(0.97f, 0.86f), "Motorblock", "Masse 31"),
        Shape.Symbol(SymbolKind.LAMP, Pt(0.26f, 0.18f), Pt(0.46f, 0.30f), "H1", "Ladekontrolle",
            listOf(Pt(0.26f, 0.24f), Pt(0.46f, 0.24f))),
        Shape.Symbol(SymbolKind.RESISTOR, Pt(0.26f, 0.37f), Pt(0.46f, 0.48f), "E1", "Verbraucher",
            listOf(Pt(0.26f, 0.425f), Pt(0.46f, 0.425f))),
        Shape.Wire(listOf(Pt(0.10f, 0.62f), Pt(0.10f, 0.05f), Pt(0.66f, 0.05f), Pt(0.66f, 0.12f)), PLUS),
        Shape.Wire(listOf(Pt(0.10f, 0.24f), Pt(0.26f, 0.24f)), PLUS),
        Shape.Wire(listOf(Pt(0.46f, 0.24f), Pt(0.52f, 0.24f), Pt(0.52f, 0.30f), Pt(0.58f, 0.30f)), CONTROL),
        Shape.Wire(listOf(Pt(0.10f, 0.425f), Pt(0.26f, 0.425f)), PLUS),
        Shape.Wire(listOf(Pt(0.46f, 0.425f), Pt(0.50f, 0.425f), Pt(0.50f, 0.55f)), GROUND),
        Shape.Wire(listOf(Pt(0.26f, 0.62f), Pt(0.26f, 0.55f), Pt(0.42f, 0.55f), Pt(0.42f, 0.68f), Pt(0.56f, 0.68f)), GROUND),
        Shape.Wire(listOf(Pt(0.42f, 0.55f), Pt(0.50f, 0.55f)), GROUND),
        Shape.Wire(listOf(Pt(0.76f, 0.40f), Pt(0.76f, 0.50f)), GROUND),
        Shape.Ground(Pt(0.42f, 0.93f)),
        Shape.Wire(listOf(Pt(0.42f, 0.68f), Pt(0.42f, 0.93f)), GROUND),
    )

    override val controls = Controls(canCrank = true, rpm = true, loads = true)
    override val batteryPoints = setOf(BAT_PLUS, BAT_MINUS)

    private val base = ChargingParams()
    val OK = Scenario("ok", "Alles in Ordnung", "Ladekontrolle geht nach dem Start aus.", "Alle Werte im Sollbereich.", base)
    val OVERCHARGE = Scenario(
        "overcharge", "Regler defekt (Überladung)", "Glühlampen brennen oft durch, Batterie gast.",
        "Ladespannung deutlich über 15 V: Regler regelt nicht ab. Regler bzw. Generator tauschen.",
        base.copy(regulatorVolt = 15.6),
    )
    val NO_CHARGE = Scenario(
        "no_charge", "Generator lädt nicht", "Ladekontrolle bleibt an, Batterie wird immer leerer.",
        "Ladespannung bei laufendem Motor gleich oder unter Ruhespannung, Ladekontrolle an: " +
            "Regler, Kohlebürsten oder Erregung (D+) prüfen.",
        base.copy(outputFactor = 0.0),
    )
    val DIODE = Scenario(
        "diode", "Gleichrichterdiode defekt", "Batterie wird bei Kurzstrecke nicht voll, Radio brummt.",
        "Hohe Welligkeit (V~) an B+ und zu wenig Leistung unter Last: Gleichrichter defekt.",
        base.copy(outputFactor = 0.66, rippleVolt = 1.6),
    )
    val BELT = Scenario(
        "belt", "Keilrippenriemen rutscht", "Quietschen beim Gasgeben, Licht flackert.",
        "Im Leerlauf ohne Last in Ordnung, unter Last bricht die Ladespannung ein: " +
            "Riemen und Spanner prüfen.",
        base.copy(beltLimitAmp = 32.0),
    )
    val BAD_CABLE = Scenario(
        "bad_cable", "Ladeleitung mit Übergangswiderstand", "Batterie wird nicht richtig voll.",
        "Großer Spannungsfall zwischen Generator B+ und Batterie +: Ladeleitung, Sicherung " +
            "und Anschlüsse prüfen.",
        base.copy(chargeCableOhm = 0.012),
    )
    val BAD_GROUND = Scenario(
        "bad_ground", "Generatormasse schlecht", "Ladespannung schwankt, Batterie wird nicht voll.",
        "Großer Spannungsfall zwischen Generatorgehäuse und Batterie −: Befestigung und Masseband reinigen.",
        base.copy(genGroundOhm = 0.008),
    )
    override val scenarios = listOf(OK, OVERCHARGE, NO_CHARGE, DIODE, BELT, BAD_CABLE, BAD_GROUND)

    override fun steps(engine: EngineType): List<TestStep> = ChargingTest.steps()
    override fun flow(engine: EngineType) = de.kfzdiagnose.core.procedure.TestFlows.charging

    override fun engineStarts(scenario: Scenario, crankMs: Long) = crankMs >= 600

    /** Maximaler Generatorstrom bei Motordrehzahl n (Übersetzung ca. 1:3 bereits enthalten). */
    fun maxAmp(p: ChargingParams, rpm: Int): Double {
        val f = ((rpm - 500) / 1500.0).coerceIn(0.0, 1.0)
        return min(p.nominalAmp * sqrt(f) * p.outputFactor, p.beltLimitAmp)
    }

    override fun solve(scenario: Scenario, state: VehicleState): CircuitSolution {
        val p = scenario.params as ChargingParams
        if (!state.batteryConnected) {
            return CircuitSolution(
                points.associate { it.id to null } + mapOf(BAT_PLUS to p.emfVolt, BAT_MINUS to 0.0),
                status = listOf("Batterie abgeklemmt"),
            )
        }
        val running = state.key == KeyPosition.RUNNING
        val status = mutableListOf<String>()
        val vBat: Double
        val iGen: Double
        val iLoad: Double
        when {
            running -> {
                iLoad = p.baseLoadAmp + if (state.loadsOn) p.extraLoadAmp else 0.0
                val rt = p.chargeCableOhm + p.genGroundOhm + p.strapOhm
                // Regler hält seine Spannung am Generator; Batterie nimmt Ladestrom über chargeOhm auf
                val regulated = (p.regulatorVolt - iLoad * rt + p.emfVolt * rt / p.chargeOhm) / (1 + rt / p.chargeOhm)
                val wanted = iLoad + (regulated - p.emfVolt) / p.chargeOhm
                val iMax = maxAmp(p, state.rpm)
                if (wanted <= iMax) {
                    iGen = wanted; vBat = regulated
                } else {
                    iGen = iMax
                    val iBat = iMax - iLoad
                    vBat = p.emfVolt + iBat * (if (iBat > 0) p.chargeOhm else p.internalOhm)
                }
                status += "Motor läuft, ${state.rpm} /min"
            }
            state.key == KeyPosition.START -> {
                iGen = 0.0; iLoad = p.crankAmp + p.ignitionAmp
                vBat = p.emfVolt - iLoad * p.internalOhm
                status += "Starter dreht …"
            }
            else -> {
                iGen = 0.0
                iLoad = if (state.key == KeyPosition.IGNITION) p.ignitionAmp else p.quiescentAmp
                vBat = p.emfVolt - iLoad * p.internalOhm
            }
        }
        val lampOn = (state.key == KeyPosition.IGNITION) || (running && iGen < 1.0)
        if (lampOn) status += "Ladekontrollleuchte AN" else if (running) status += "Ladekontrollleuchte aus"

        val vEngine = iGen * p.strapOhm
        val vHousing = vEngine + iGen * p.genGroundOhm
        val vGenB = vBat + iGen * p.chargeCableOhm
        val vD = when {
            running && iGen >= 1.0 -> vGenB
            state.key == KeyPosition.IGNITION || state.key == KeyPosition.START || running -> vHousing + 1.5 // Vorerregung
            else -> vHousing
        }
        val iMaxNow = maxAmp(p, state.rpm).coerceAtLeast(1.0)
        val ripple = if (running && iGen > 0) p.rippleVolt * (0.3 + 0.7 * (iGen / iMaxNow).coerceAtMost(1.0)) else 0.0

        return CircuitSolution(
            potentials = mapOf(
                BAT_PLUS to vBat, BAT_MINUS to 0.0, GEN_BPLUS to vGenB, GEN_DPLUS to vD,
                GEN_HOUSING to vHousing, ENGINE to vEngine,
            ),
            currents = mapOf(C_CHARGE to iGen, C_BATTERY to iGen - iLoad),
            ripple = mapOf(GEN_BPLUS to ripple, BAT_PLUS to ripple * 0.5),
            cranking = state.key == KeyPosition.START,
            status = status,
        )
    }

    override fun resistance(scenario: Scenario, a: String, b: String): Double? {
        val p = scenario.params as ChargingParams
        return ResistorTree(listOf(
            Triple(GEN_BPLUS, "bat_plus_clamp", p.chargeCableOhm), // Batterie ist abgeklemmt: endet an der Klemme
            Triple(GEN_DPLUS, GEN_HOUSING, 4.0),                    // Erregerwicklung über Regler
            Triple(GEN_HOUSING, ENGINE, p.genGroundOhm),
        )).between(a, b)
    }
}
