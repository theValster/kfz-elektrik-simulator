package de.kfzdiagnose.app

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.kfzdiagnose.core.circuit.Circuits
import de.kfzdiagnose.core.circuit.KeyPosition
import de.kfzdiagnose.core.circuit.Scenario
import de.kfzdiagnose.core.circuit.StarterCircuit
import de.kfzdiagnose.core.circuit.VehicleState
import de.kfzdiagnose.core.circuit.VirtualCircuit
import de.kfzdiagnose.core.meter.DialMode
import de.kfzdiagnose.core.meter.MeterSetup
import de.kfzdiagnose.core.meter.MeterValue
import de.kfzdiagnose.core.model.Quantity
import de.kfzdiagnose.core.model.Reading
import de.kfzdiagnose.core.procedure.EngineType
import de.kfzdiagnose.core.procedure.StepEvaluator
import de.kfzdiagnose.core.procedure.StepResult
import de.kfzdiagnose.core.procedure.TestStep
import de.kfzdiagnose.core.sim.Simulation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class AppMode(val label: String) {
    HOME("Start"), FREE("Freies Messen"), GUIDED("Geführte Prüfung"), QUIZ("Fehlersuche"),
}
enum class Tool(val label: String) { RED("Rote Spitze"), BLACK("Schwarze Spitze"), CLAMP("Stromzange") }
enum class MinMax(val label: String) { OFF(""), MAX("MAX"), MIN("MIN") }
enum class ThemeMode(val label: String) { SYSTEM("System"), LIGHT("Hell"), DARK("Dunkel") }

data class GuidedState(
    val steps: List<TestStep> = emptyList(),
    val index: Int = 0,
    val recording: Boolean = false,
    val samples: List<Reading> = emptyList(),
    val current: StepResult? = null,
    val results: List<StepResult> = emptyList(),
    val finished: Boolean = false,
) {
    val step: TestStep? get() = steps.getOrNull(index)
}

data class UiState(
    val mode: AppMode = AppMode.HOME,
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val circuit: VirtualCircuit = StarterCircuit,
    val engine: EngineType = EngineType.PETROL,
    val scenario: Scenario = StarterCircuit.OK,
    /** Bei Zufallsfehler und in der Fehlersuche bleibt das Fehlerbild verborgen. */
    val scenarioHidden: Boolean = false,
    /** Wurde das Fehlerbild zufällig gewählt? */
    val randomFault: Boolean = false,
    val setup: MeterSetup = MeterSetup(),
    val tool: Tool = Tool.RED,
    val vehicle: VehicleState = VehicleState(),
    val status: List<String> = emptyList(),
    val meter: MeterValue = MeterValue(0.0, Quantity.NONE),
    val minMax: MinMax = MinMax.OFF,
    val minValue: Double = Double.NaN,
    val maxValue: Double = Double.NaN,
    val hold: Boolean = false,
    val history: List<Reading> = emptyList(),
    val nowMs: Long = 0,
    val freeRecording: Boolean = false,
    val freeRecord: List<Reading> = emptyList(),
    val guided: GuidedState = GuidedState(),
    /** Fehlersuche: die abgegebene Diagnose (null = noch offen). */
    val diagnosis: Scenario? = null,
)

/**
 * Hält die Simulation und taktet sie mit 10 Hz. Plattformneutral (keine Android-Klassen),
 * damit sich die Oberfläche auch auf dem Desktop testen lässt.
 */
class SimViewModel(autoTick: Boolean = true) : ViewModel() {
    private var sim = Simulation(StarterCircuit)
    private val evaluator = StepEvaluator()
    private val _ui = MutableStateFlow(UiState())
    val ui: StateFlow<UiState> = _ui.asStateFlow()

    init {
        if (autoTick) viewModelScope.launch {
            while (isActive) {
                tick(now())
                delay(TICK_MS)
            }
        }
    }

    private fun now() = System.nanoTime() / 1_000_000

    fun tick(t: Long) {
        val frame = sim.tick(t)
        val m = frame.meter
        val reading = frame.reading
        _ui.update { s ->
            val valid = m.quantity != Quantity.NONE && !reading.overload && !reading.error
            val g = s.guided
            s.copy(
                nowMs = t,
                meter = if (s.hold) s.meter else m,
                vehicle = sim.state,
                status = frame.solution.status,
                history = (s.history + reading).dropWhile { t - it.timestampMs > HISTORY_MS },
                minValue = if (s.minMax != MinMax.OFF && valid) minOf(s.minValue.orInf(true), m.value) else s.minValue,
                maxValue = if (s.minMax != MinMax.OFF && valid) maxOf(s.maxValue.orInf(false), m.value) else s.maxValue,
                freeRecord = if (s.freeRecording) s.freeRecord + reading else s.freeRecord,
                guided = if (g.recording) g.copy(samples = g.samples + reading) else g,
            )
        }
    }

    private fun Double.orInf(forMin: Boolean) =
        if (isNaN()) (if (forMin) Double.POSITIVE_INFINITY else Double.NEGATIVE_INFINITY) else this

    // ---------- Start / Modi ----------

    fun selectCircuit(c: VirtualCircuit) = _ui.update { it.copy(circuit = c) }
    fun setEngine(e: EngineType) = _ui.update { it.copy(engine = e) }
    fun setTheme(t: ThemeMode) = _ui.update { it.copy(theme = t) }

    fun openFree() = enter(AppMode.FREE, randomFault = false)
    fun openGuided(randomFault: Boolean) = enter(AppMode.GUIDED, randomFault)
    fun openQuiz() = enter(AppMode.QUIZ, randomFault = true)
    fun goHome() = _ui.update { it.copy(mode = AppMode.HOME) }

    private fun enter(mode: AppMode, randomFault: Boolean) {
        val s = _ui.value
        val circuit = s.circuit
        val scenario = if (randomFault) circuit.scenarios.random() else circuit.scenarios.first()
        sim = Simulation(circuit, scenario)
        _ui.value = UiState(
            mode = mode, theme = s.theme, circuit = circuit, engine = s.engine, scenario = scenario,
            scenarioHidden = randomFault, randomFault = randomFault, vehicle = sim.state,
            guided = GuidedState(steps = circuit.steps(s.engine)),
        )
        tick(now())
    }

    fun selectScenario(s: Scenario) {
        sim.scenario = s
        _ui.update { it.copy(scenario = s, scenarioHidden = false) }
    }

    // ---------- Messaufbau ----------

    fun selectTool(tool: Tool) = _ui.update { it.copy(tool = tool) }

    fun tapTestPoint(id: String) = updateSetup {
        when (_ui.value.tool) {
            Tool.RED -> it.copy(red = if (it.red == id) null else id)
            Tool.BLACK -> it.copy(black = if (it.black == id) null else id)
            Tool.CLAMP -> it
        }
    }

    fun tapClamp(id: String) {
        updateSetup { it.copy(clamp = if (it.clamp == id) null else id) }
        _ui.update { it.copy(tool = Tool.CLAMP) }
    }

    fun removeProbes() = updateSetup { MeterSetup(mode = it.mode) }

    fun setDial(mode: DialMode) {
        updateSetup { it.copy(mode = mode) }
        _ui.update { it.copy(hold = false, minMax = MinMax.OFF, minValue = Double.NaN, maxValue = Double.NaN) }
    }

    private fun updateSetup(f: (MeterSetup) -> MeterSetup) {
        val next = f(_ui.value.setup)
        sim.setup = next
        _ui.update { it.copy(setup = next) }
    }

    // ---------- Multimeter-Tasten ----------

    fun cycleMinMax() = _ui.update {
        when (it.minMax) {
            MinMax.OFF -> it.copy(minMax = MinMax.MAX, minValue = Double.NaN, maxValue = Double.NaN)
            MinMax.MAX -> it.copy(minMax = MinMax.MIN)
            MinMax.MIN -> it.copy(minMax = MinMax.OFF)
        }
    }

    fun toggleHold() = _ui.update { it.copy(hold = !it.hold) }

    // ---------- Fahrzeug ----------

    fun setKey(k: KeyPosition) { sim.setKey(k, now()); tick(now()) }
    fun startPressed() { sim.setKey(KeyPosition.START, now()); tick(now()) }
    /** Wie beim echten Zündschloss federt der Schlüssel zurück: Motor läuft oder Zündung. */
    fun startReleased() { sim.releaseStart(now()); tick(now()) }
    fun setBatteryConnected(c: Boolean) { sim.setBatteryConnected(c, now()); tick(now()) }
    fun setRpm(rpm: Int) { sim.setRpm(rpm); tick(now()) }
    fun setLoads(on: Boolean) { sim.setLoads(on); tick(now()) }

    // ---------- Freies Messen ----------

    fun toggleFreeRecording() = _ui.update {
        if (it.freeRecording) it.copy(freeRecording = false) else it.copy(freeRecording = true, freeRecord = emptyList())
    }

    // ---------- Geführte Prüfung ----------

    fun startStepRecording() = _ui.update {
        it.copy(guided = it.guided.copy(recording = true, samples = emptyList(), current = null))
    }

    fun finishStepRecording() = _ui.update {
        val g = it.guided
        val step = g.step ?: return@update it
        it.copy(guided = g.copy(recording = false, current = evaluator.evaluate(step, g.samples)))
    }

    fun repeatStep() = _ui.update { it.copy(guided = it.guided.copy(current = null, samples = emptyList())) }

    fun nextStep() = _ui.update {
        val g = it.guided
        val results = g.results + listOfNotNull(g.current)
        if (g.index + 1 >= g.steps.size) {
            it.copy(guided = g.copy(results = results, current = null, finished = true), scenarioHidden = false)
        }
        else it.copy(guided = g.copy(index = g.index + 1, results = results, current = null, samples = emptyList()))
    }

    fun revealScenario() = _ui.update { it.copy(scenarioHidden = false) }

    // ---------- Fehlersuche ----------

    fun submitDiagnosis(s: Scenario) = _ui.update { it.copy(diagnosis = s, scenarioHidden = false) }
    fun newQuizCase() = openQuiz()

    companion object {
        const val TICK_MS = 100L
        const val HISTORY_MS = 15_000L
        val circuits get() = Circuits.all
    }
}
