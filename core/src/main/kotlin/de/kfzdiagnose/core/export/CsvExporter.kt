package de.kfzdiagnose.core.export

import de.kfzdiagnose.core.model.Reading
import de.kfzdiagnose.core.procedure.StepResult
import java.util.Locale

/** CSV im deutschen Excel-Format: Semikolon als Trenner, Komma als Dezimalzeichen. */
object CsvExporter {

    fun readings(samples: List<Reading>, label: String = ""): String = buildString {
        appendLine("Messung;$label")
        appendLine("Zeit_s;Wert;Einheit;Messgroesse;Ueberlauf")
        val t0 = samples.firstOrNull()?.timestampMs ?: 0
        for (r in samples) {
            append(num((r.timestampMs - t0) / 1000.0, 3)).append(';')
            append(if (r.overload) "OL" else num(r.value, 4)).append(';')
            append(r.quantity.unit).append(';')
            append(r.quantity.label).append(';')
            appendLine(if (r.overload) "ja" else "nein")
        }
    }

    fun summary(results: List<StepResult>): String = buildString {
        appendLine("Schritt;Wert;Einheit;Bewertung;Sollwert;Hinweis")
        for (r in results) {
            append(r.step.title).append(';')
            append(num(r.value, 3)).append(';')
            append(r.step.quantity.unit).append(';')
            append(r.rating.label).append(';')
            append(r.step.limitText.replace(';', ',')).append(';')
            appendLine((r.detail ?: "").replace(';', ','))
        }
    }

    private fun num(v: Double, decimals: Int) =
        if (v.isNaN()) "" else "%.${decimals}f".format(Locale.GERMANY, v)
}
