package de.kfzdiagnose.core.procedure

/**
 * Prüfablaufplan wie in der Berufsschule: Prüfschritte und Fragen untereinander, nach jedem
 * Schritt die Entscheidung "i. O.?". Bei "nein" geht es zu einer Diagnose (Ende), bei "ja"
 * zum nächsten Schritt. Am Ende des Hauptpfads steht "Kreis in Ordnung".
 */
sealed interface FlowNode {
    val id: String
}

/**
 * Führt den Prüfschritt [stepId] aus. Bei Fehler geht es je nach Richtung zu [onLow]
 * (Wert zu klein) bzw. [onHigh] (zu groß), sonst zu [onFail]. Ist kein Ziel gesetzt, geht es
 * trotz Fehler weiter. Grenzwertige Ergebnisse (gelb) zählen als "i. O." und werden nur markiert.
 */
data class StepNode(
    override val id: String,
    val stepId: String,
    val onFail: String? = null,
    val onLow: String? = null,
    val onHigh: String? = null,
) : FlowNode {
    val targets: List<Pair<String, String>> get() = buildList {
        onLow?.let { add("zu niedrig" to it) }
        onHigh?.let { add("zu hoch" to it) }
        onFail?.let { add("nein" to it) }
    }
}

/** Beobachtungsfrage, die der Prüfer selbst mit Ja/Nein beantwortet. Bei "nein" geht es zu [onNo]. */
data class QuestionNode(
    override val id: String,
    val question: String,
    val hint: String,
    val onNo: String,
) : FlowNode

/** Ende des Ablaufs mit Diagnose und Maßnahme. */
data class ResultNode(
    override val id: String,
    val title: String,
    val action: String,
    val ok: Boolean = false,
) : FlowNode

data class TestFlow(
    /** Hauptpfad von oben nach unten. */
    val main: List<FlowNode>,
    val results: List<ResultNode>,
    val okResult: ResultNode,
) {
    val first: FlowNode get() = main.first()

    fun node(id: String): FlowNode =
        main.firstOrNull { it.id == id } ?: results.firstOrNull { it.id == id }
        ?: if (okResult.id == id) okResult else error("Unbekannter Knoten $id")

    private fun after(node: FlowNode): FlowNode {
        val i = main.indexOf(node)
        return main.getOrNull(i + 1) ?: okResult
    }

    /** Nächster Knoten nach einem bewerteten Prüfschritt. INVALID = Schritt wiederholen (null). */
    fun next(node: StepNode, result: StepResult): FlowNode? = when (result.rating) {
        Rating.INVALID -> null
        Rating.OK, Rating.WARNING -> after(node)
        Rating.FAIL -> {
            val l = result.step.limits
            val target = when {
                result.value > l.okMax && node.onHigh != null -> node.onHigh
                result.value < l.okMin && node.onLow != null -> node.onLow
                else -> node.onFail
            }
            target?.let { node(it) } ?: after(node)
        }
    }

    fun next(node: QuestionNode, yes: Boolean): FlowNode = if (yes) after(node) else node(node.onNo)
}

object TestFlows {
    val starter = TestFlow(
        main = listOf(
            StepNode("rest", "rest", onFail = "r_battery"),
            StepNode("control_50", "control_50", onFail = "r_50"),
            StepNode("crank_current", "crank_current", onHigh = "r_starter"),
            StepNode("crank_voltage", "crank_voltage", onFail = "r_battery_weak"),
            StepNode("plus_drop", "plus_drop", onFail = "r_plus"),
            StepNode("ground_drop", "ground_drop", onFail = "r_ground"),
        ),
        results = listOf(
            ResultNode("r_battery", "Batterie entladen oder defekt",
                "Batterie laden, nach einigen Stunden Ruhespannung erneut messen. Bleibt sie unter 12,4 V: Batterie tauschen."),
            ResultNode("r_50", "Ansteuerung Klemme 50 fehlerhaft",
                "Zündschloss, Startrelais, Wegfahrsperre und Leitung 50 prüfen (Spannungsfall messen)."),
            ResultNode("r_starter", "Starter schwergängig oder defekt",
                "Startstrom zu hoch bei intakter Batterie: Starter ausbauen und prüfen (Lager, Anker, Kohlen) bzw. tauschen."),
            ResultNode("r_battery_weak", "Batterie nicht belastbar",
                "Startstrom normal, aber die Spannung bricht ein: hoher Innenwiderstand. Belastungstest, Batterie tauschen."),
            ResultNode("r_plus", "Übergangswiderstand Plusleitung",
                "Polklemme, Kabelschuhe und Pluskabel reinigen, festziehen oder tauschen. Danach erneut messen."),
            ResultNode("r_ground", "Übergangswiderstand Masse",
                "Masseband und Masseanschlüsse am Motor und an der Batterie reinigen bzw. tauschen."),
        ),
        okResult = ResultNode("r_ok", "Starterkreis in Ordnung", "Alle Prüfschritte im Sollbereich.", ok = true),
    )

    val charging = TestFlow(
        main = listOf(
            StepNode("rest", "rest", onFail = "r_battery"),
            QuestionNode("lamp", "Motor starten: Geht die Ladekontrollleuchte aus?",
                "Den Zustand siehst du unter „Fahrzeug“.", onNo = "r_no_charge"),
            StepNode("idle_voltage", "idle_voltage", onHigh = "r_regulator", onLow = "r_low_output"),
            StepNode("plus_drop", "plus_drop", onFail = "r_plus"),
            StepNode("ground_drop", "ground_drop", onFail = "r_ground"),
            StepNode("ripple", "ripple", onFail = "r_diode"),
            StepNode("load_voltage", "load_voltage", onLow = "r_belt", onHigh = "r_regulator"),
        ),
        results = listOf(
            ResultNode("r_battery", "Batterie entladen", "Batterie zuerst laden, sonst sind die Ladewerte nicht aussagekräftig."),
            ResultNode("r_no_charge", "Generator lädt nicht",
                "Ladekontrolle bleibt an: Erregung (D+), Regler und Kohlebürsten prüfen, ggf. Generator tauschen."),
            ResultNode("r_regulator", "Regler defekt (Überladung)", "Ladespannung über 15 V: Regler bzw. Generator tauschen."),
            ResultNode("r_low_output", "Generator bringt zu wenig Leistung",
                "Ladespannung im Leerlauf zu niedrig: Welligkeit messen (Dioden), Regler und Riemen prüfen."),
            ResultNode("r_plus", "Übergangswiderstand Ladeleitung", "Ladeleitung, Sicherung und Anschluss B+ reinigen bzw. tauschen."),
            ResultNode("r_ground", "Übergangswiderstand Generatormasse", "Generatorbefestigung und Masseband reinigen und festziehen."),
            ResultNode("r_diode", "Gleichrichterdiode defekt", "Hohe Welligkeit an B+: Gleichrichter bzw. Generator tauschen."),
            ResultNode("r_belt", "Generatorantrieb rutscht",
                "Leitungen und Dioden in Ordnung, aber die Spannung bricht unter Last ein: Keilrippenriemen und Spanner prüfen."),
        ),
        okResult = ResultNode("r_ok", "Ladestromkreis in Ordnung", "Alle Prüfschritte im Sollbereich.", ok = true),
    )

    val ignition = TestFlow(
        main = listOf(
            StepNode("supply_15", "supply_15", onFail = "r_no_15"),
            StepNode("terminal_1", "terminal_1", onFail = "r_primary_open"),
            StepNode("primary_ohm", "primary_ohm", onLow = "r_shorted", onHigh = "r_primary_open"),
            StepNode("secondary_ohm", "secondary_ohm", onFail = "r_secondary_open"),
            StepNode("drop_15", "drop_15", onFail = "r_supply"),
            StepNode("module_ground", "module_ground", onFail = "r_module_ground"),
        ),
        results = listOf(
            ResultNode("r_no_15", "Keine Versorgung an Klemme 15", "Sicherung, Zündschloss und Leitung 15 prüfen."),
            ResultNode("r_primary_open", "Primärwicklung unterbrochen", "Zündspule tauschen."),
            ResultNode("r_shorted", "Windungsschluss in der Primärwicklung", "Zündspule tauschen, Zündmodul auf Überlastung prüfen."),
            ResultNode("r_secondary_open", "Sekundärwicklung unterbrochen", "Zündspule tauschen."),
            ResultNode("r_supply", "Übergangswiderstand Versorgung 15", "Stecker an der Zündspule und Leitung 15 reinigen bzw. instand setzen."),
            ResultNode("r_module_ground", "Masse Zündmodul schlecht", "Masseanschluss des Zündmoduls reinigen und festziehen."),
        ),
        okResult = ResultNode("r_ok", "Zündanlage in Ordnung", "Alle Prüfschritte im Sollbereich.", ok = true),
    )
}
