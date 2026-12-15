package de.kfzdiagnose.core.procedure

import de.kfzdiagnose.core.model.Quantity
import de.kfzdiagnose.core.model.Reading
import kotlin.math.abs
import kotlin.math.sqrt

data class StepResult(
    val step: TestStep,
    val value: Double,
    val rating: Rating,
    val message: String,
    /** Zusatzinfo, z. B. Einschaltspitze beim Startstrom. */
    val detail: String? = null,
    val crankWindow: LongRange? = null,
)

/**
 * Bewertet die aufgezeichneten Messwerte eines Prüfschritts.
 *
 * Startvorgang-Erkennung: Die ersten Werte (vor dem Starten) bilden die Grundlinie. Als
 * "Startvorgang" gilt der Bereich, in dem der Wert deutlich von dieser Grundlinie abweicht.
 * Die ersten [inrushSkipMs] werden übersprungen, damit der kurze Einschaltstromstoß nicht als
 * Spannungsminimum zählt. Bei BLE-Multimetern (2–5 Werte/s) ist das Minimum nur grob erfassbar.
 */
class StepEvaluator(
    private val inrushSkipMs: Long = 200,
    private val baselineMs: Long = 800,
) {
    fun evaluate(step: TestStep, samples: List<Reading>): StepResult {
        val ofQuantity = samples.filter { it.quantity == step.quantity }
        if (ofQuantity.count { it.error } > ofQuantity.size / 2 && ofQuantity.size >= 3) {
            return StepResult(step, Double.NaN, Rating.INVALID,
                "Das Multimeter zeigt \"Err\". Aufbau und Fahrzeugzustand prüfen.")
        }
        if (step.quantity == Quantity.RESISTANCE && ofQuantity.size >= 3 &&
            ofQuantity.count { it.overload && !it.error } > ofQuantity.size * 0.8
        ) {
            return StepResult(step, Double.POSITIVE_INFINITY, Rating.FAIL,
                "OL – keine Verbindung, hier ist eine Unterbrechung. ${step.limitText}")
        }
        val valid = ofQuantity.filter { !it.overload && !it.error && !it.value.isNaN() }
        if (valid.size < 3) {
            return StepResult(step, Double.NaN, Rating.INVALID,
                "Zu wenige Messwerte. Messgröße am Multimeter prüfen (${step.meterSetting}).")
        }
        return when (step.mode) {
            StepMode.STATIC -> evaluateStatic(step, valid)
            StepMode.CRANKING -> evaluateCranking(step, valid)
        }
    }

    private fun evaluateStatic(step: TestStep, samples: List<Reading>): StepResult {
        val window = samples.takeLastWhile { samples.last().timestampMs - it.timestampMs <= 3000 }
        val values = window.map { it.value }
        val mean = values.average()
        val sd = stdDev(values)
        if (sd > maxOf(0.05, 0.01 * kotlin.math.abs(mean))) {
            return StepResult(step, mean, Rating.INVALID,
                "Wert schwankt zu stark (± ${fmt(sd)}). Messspitzen fest andrücken und erneut messen.")
        }
        val rating = step.limits.rate(mean)
        return StepResult(step, mean, rating, message(step, rating, mean))
    }

    private fun evaluateCranking(step: TestStep, samples: List<Reading>): StepResult {
        val t0 = samples.first().timestampMs
        val baseline = samples.filter { it.timestampMs - t0 <= baselineMs }.map { it.value }.average()
        val threshold = crankThreshold(step)
        val crank = samples.filter { abs(it.value - baseline) > threshold && it.timestampMs - t0 > baselineMs / 2 }
        if (crank.size < 2) {
            return StepResult(step, Double.NaN, Rating.INVALID,
                "Kein Startvorgang erkannt. Erst Messung starten, kurz warten, dann den Startknopf halten. " +
                    "Hast du das getan und es tut sich nichts, dreht der Starter wohl gar nicht.")
        }
        val start = crank.first().timestampMs
        val end = crank.last().timestampMs
        val sustained = crank.filter { it.timestampMs - start >= inrushSkipMs }.ifEmpty { crank }
        val values = sustained.map { it.value }
        val value = when (step.metric) {
            CrankMetric.MIN -> values.min()
            CrankMetric.MEAN -> values.average()
            CrankMetric.MAX -> values.max()
        }
        val rating = step.limits.rate(value)
        val detail = buildString {
            append("Startdauer ca. ${fmt((end - start) / 1000.0)} s, ${crank.size} Messwerte")
            if (step.metric != CrankMetric.MIN && step.quantity.unit == "A") {
                append(", Spitze ${fmt(crank.maxOf { it.value })} A")
            }
        }
        return StepResult(step, value, rating, message(step, rating, value), detail, start..end)
    }

    /** Ab welcher Abweichung von der Grundlinie ein Startvorgang erkannt wird. */
    private fun crankThreshold(step: TestStep): Double = when (step.quantity.unit) {
        "A" -> 20.0
        else -> if (step.metric == CrankMetric.MIN) 0.5 else 0.05
    }

    private fun message(step: TestStep, rating: Rating, value: Double): String {
        val v = "${fmt(value)} ${step.quantity.unit}".replace("k Ω", "kΩ").replace("OL Ω", "OL")
        return when (rating) {
            Rating.OK -> "$v – in Ordnung."
            Rating.WARNING -> "$v – grenzwertig. ${step.limitText}"
            Rating.FAIL -> "$v – außerhalb Sollwert. ${step.limitText}"
            Rating.INVALID -> "Messung ungültig."
        }
    }

    private fun stdDev(v: List<Double>): Double {
        val m = v.average()
        return sqrt(v.sumOf { (it - m) * (it - m) } / v.size)
    }

    companion object {
        fun fmt(v: Double): String = when {
            v.isNaN() -> "–"
            v.isInfinite() -> "OL"
            abs(v) >= 6000 -> "%.2f k".format(java.util.Locale.GERMANY, v / 1000)
            abs(v) >= 100 -> "%.0f".format(java.util.Locale.GERMANY, v)
            abs(v) >= 10 -> "%.2f".format(java.util.Locale.GERMANY, v)
            else -> "%.3f".format(java.util.Locale.GERMANY, v)
        }
    }
}
