package com.fleetpulse.app.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Parsing of pasted/AI calibration curves, including the guards that keep an
 * imported curve usable (percent range, positive voltages, unique voltages). */
class CalibrationImportTest {

    @Test
    fun `a JSON array is parsed and sorted by voltage`() {
        val points = parseCalibrationPoints(
            """[{"voltage": 54.0, "percent": 50.0}, {"voltage": 42.0, "percent": 5.0}, {"voltage": 48.0, "percent": 25.0}]""",
        )
        assertEquals(listOf(42.0, 48.0, 54.0), points.map { it.voltage })
        assertEquals(listOf(5.0, 25.0, 50.0), points.map { it.percent })
    }

    @Test
    fun `one object per line is accepted with trailing separators`() {
        val points = parseCalibrationPoints(
            """
            {"voltage": 54.6, "percent": 100.0}
            {"voltage": 48.36, "percent": 50.0};
            {"voltage": 41.5, "percent": 0.0},
            """.trimIndent(),
        )
        assertEquals(3, points.size)
        assertEquals(41.5, points.first().voltage, 0.0)
        assertEquals(54.6, points.last().voltage, 0.0)
    }

    @Test
    fun `percentages are clamped to the 0 to 100 range`() {
        val points = parseCalibrationPoints(
            """[{"voltage": 50.0, "percent": -8.0}, {"voltage": 60.0, "percent": 130.0}]""",
        )
        assertEquals(listOf(0.0, 100.0), points.map { it.percent })
    }

    @Test
    fun `non-positive voltages and incomplete objects are dropped`() {
        val points = parseCalibrationPoints(
            """[{"voltage": 0.0, "percent": 10.0}, {"voltage": -3.0, "percent": 10.0}, {"voltage": 51.0}, {"percent": 40.0}, {"voltage": 55.0, "percent": 70.0}]""",
        )
        assertEquals(1, points.size)
        assertEquals(55.0, points.single().voltage, 0.0)
    }

    @Test
    fun `a duplicate voltage keeps the last supplied percentage`() {
        val points = parseCalibrationPoints(
            """
            {"voltage": 60.0, "percent": 50.0}
            {"voltage": 60.0, "percent": 55.0}
            """.trimIndent(),
        )
        assertEquals(1, points.size)
        assertEquals(55.0, points.single().percent, 0.0)
    }

    @Test
    fun `malformed lines are ignored but valid lines still import`() {
        val points = parseCalibrationPoints(
            """
            Here is your curve:
            {"voltage": 51.0, "percent": 0.0}
            not json at all
            {"voltage": 67.3, "percent": 100.0}
            """.trimIndent(),
        )
        assertEquals(2, points.size)
        assertEquals(listOf(51.0, 67.3), points.map { it.voltage })
    }

    @Test
    fun `empty and unusable input yields no points`() {
        assertTrue(parseCalibrationPoints("").isEmpty())
        assertTrue(parseCalibrationPoints("   ").isEmpty())
        assertTrue(parseCalibrationPoints("[]").isEmpty())
        assertTrue(parseCalibrationPoints("no numbers here").isEmpty())
    }
}
