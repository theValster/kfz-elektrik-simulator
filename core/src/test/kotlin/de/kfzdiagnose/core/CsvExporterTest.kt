package de.kfzdiagnose.core

import de.kfzdiagnose.core.export.CsvExporter
import de.kfzdiagnose.core.model.Quantity
import de.kfzdiagnose.core.model.Reading
import org.junit.Assert.assertEquals
import org.junit.Test

class CsvExporterTest {
    @Test fun germanFormat() {
        val csv = CsvExporter.readings(listOf(Reading(1000, 12.6, Quantity.DC_VOLTAGE), Reading(1500, 10.25, Quantity.DC_VOLTAGE)), "Test")
        val lines = csv.trim().lines()
        assertEquals("0,000;12,6000;V;Gleichspannung;nein", lines[2])
        assertEquals("0,500;10,2500;V;Gleichspannung;nein", lines[3])
    }
}
