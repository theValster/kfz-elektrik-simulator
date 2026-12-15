package de.kfzdiagnose.core.model

/** Messgröße des virtuellen Multimeters. */
enum class Quantity(val unit: String, val label: String) {
    DC_VOLTAGE("V", "Gleichspannung"),
    AC_VOLTAGE("V~", "Wechselspannung"),
    DC_CURRENT("A", "Gleichstrom"),
    RESISTANCE("Ω", "Widerstand"),
    NONE("", "–"),
}

/** Ein Messwert, so wie ihn das virtuelle Multimeter anzeigt. [error] = Anzeige "Err". */
data class Reading(
    val timestampMs: Long,
    val value: Double,
    val quantity: Quantity,
    val overload: Boolean = false,
    val error: Boolean = false,
)
