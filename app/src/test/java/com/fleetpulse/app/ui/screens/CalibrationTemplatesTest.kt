package com.fleetpulse.app.ui.screens

import com.fleetpulse.app.data.backup.BackupBuildInput
import com.fleetpulse.app.data.backup.BackupManager
import com.fleetpulse.app.data.db.CalibrationPoint
import com.fleetpulse.app.domain.CalcEngine
import com.fleetpulse.app.domain.SampleData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Regression coverage for the default voltage → SoC calibration lookup tables
 * (60V 16S NMC and 48V 13S NMC): exact stored data, SoC lookup at the supplied
 * reference points, linear interpolation between points, clamping outside the
 * range, and protection of sample/user calibration data.
 */
class CalibrationTemplatesTest {

    /** The authoritative 60V (16S NMC) table, stored 100% → 0%. */
    private val expected60v16s = listOf(
        67.3 to 100.0, 66.08 to 95.0, 65.12 to 90.0, 64.32 to 85.0, 63.52 to 80.0, 62.72 to 75.0,
        61.92 to 70.0, 61.28 to 65.0, 60.64 to 60.0, 60.0 to 55.0, 59.52 to 50.0, 59.04 to 45.0,
        58.56 to 40.0, 58.08 to 35.0, 57.6 to 30.0, 57.12 to 25.0, 56.48 to 20.0, 55.2 to 15.0,
        53.76 to 10.0, 52.32 to 5.0, 51.0 to 0.0,
    )

    /** The authoritative 48V (13S NMC) table, stored 100% → 0%. */
    private val expected48v13s = listOf(
        54.6 to 100.0, 53.69 to 95.0, 52.91 to 90.0, 52.26 to 85.0, 51.61 to 80.0, 50.96 to 75.0,
        50.31 to 70.0, 49.79 to 65.0, 49.27 to 60.0, 48.81 to 55.0, 48.36 to 50.0, 47.97 to 45.0,
        47.58 to 40.0, 47.19 to 35.0, 46.8 to 30.0, 46.34 to 25.0, 45.89 to 20.0, 44.85 to 15.0,
        43.68 to 10.0, 42.51 to 5.0, 41.5 to 0.0,
    )

    private fun asPoints(vehicleId: String, points: List<Pair<Double, Double>>): List<CalibrationPoint> =
        points.mapIndexed { index, (voltage, percent) ->
            CalibrationPoint(
                id = "cal_${vehicleId}_$index",
                vehicleId = vehicleId,
                voltage = voltage,
                percent = percent,
            )
        }

    private fun soc(vehicleId: String, points: List<Pair<Double, Double>>, voltage: Double) =
        CalcEngine.interpolateVoltage(vehicleId, voltage, asPoints(vehicleId, points))

    private fun assertValidTable(name: String, points: List<Pair<Double, Double>>) {
        assertEquals("$name must contain exactly 21 points", 21, points.size)
        points.forEach { (voltage, percent) ->
            assertTrue("$name voltages must be finite", voltage.isFinite())
            assertTrue("$name percentages must be finite", percent.isFinite())
        }
        for (i in 1 until points.size) {
            assertTrue(
                "$name voltages must descend monotonically",
                points[i].first < points[i - 1].first,
            )
            assertEquals(
                "$name percentages must step by 5",
                points[i - 1].second,
                points[i].second + 5.0,
                0.0,
            )
        }
        assertEquals("$name starts at 100%", 100.0, points.first().second, 0.0)
        assertEquals("$name ends at 0%", 0.0, points.last().second, 0.0)
    }

    // --- Stored data -------------------------------------------------------

    @Test
    fun `60V 16S NMC default table contains exactly the supplied 21 points`() {
        val points = TEMPLATE_60V_16S_NMC.points
        assertValidTable("60V 16S NMC", points)
        assertEquals(expected60v16s, points)
        assertEquals(67.3, points.first().first, 0.0)
        assertEquals(51.0, points.last().first, 0.0)
    }

    @Test
    fun `48V 13S NMC default table contains exactly the supplied 21 points`() {
        val points = TEMPLATE_48V_13S_NMC.points
        assertValidTable("48V 13S NMC", points)
        assertEquals(expected48v13s, points)
        assertEquals(54.6, points.first().first, 0.0)
        assertEquals(41.5, points.last().first, 0.0)
    }

    @Test
    fun `profile labels identify the correct chemistry and series`() {
        val label60 = TEMPLATE_60V_16S_NMC.label
        assertTrue(label60.contains("60V"))
        assertTrue(label60.contains("16S"))
        assertTrue(label60.contains("NMC"))

        val label48 = TEMPLATE_48V_13S_NMC.label
        assertTrue(label48.contains("48V"))
        assertTrue(label48.contains("13S"))
        assertTrue(label48.contains("NMC"))
        assertFalse("48V profile must not be labelled 16S", label48.contains("16S"))
        assertFalse("48V profile must not be labelled LiFePO4", label48.contains("LiFePO4"))
    }

    @Test
    fun `default template selection is the 60V profile`() {
        assertSame(TEMPLATE_60V_16S_NMC, DEFAULT_CALIBRATION_TEMPLATE)
        assertEquals(21, DEFAULT_CALIBRATION_TEMPLATE.points.size)
    }

    // --- SoC lookup at the reference points -------------------------------

    @Test
    fun `60V 16S NMC SoC lookup matches the required reference points`() {
        listOf(
            67.3 to 100.0, 66.08 to 95.0, 60.0 to 55.0,
            57.6 to 30.0, 53.76 to 10.0, 51.0 to 0.0,
        ).forEach { (voltage, expected) ->
            val result = soc("profileA", TEMPLATE_60V_16S_NMC.points, voltage)
            assertEquals("SoC at ${voltage}V", expected, result.percent!!, 1e-9)
            assertFalse("SoC at ${voltage}V is inside the range", result.outOfRange)
            assertFalse(result.missingCurve)
        }
    }

    @Test
    fun `48V 13S NMC SoC lookup matches the required reference points`() {
        listOf(
            54.6 to 100.0, 53.69 to 95.0, 48.36 to 50.0,
            46.8 to 30.0, 43.68 to 10.0, 41.5 to 0.0,
        ).forEach { (voltage, expected) ->
            val result = soc("profileB", TEMPLATE_48V_13S_NMC.points, voltage)
            assertEquals("SoC at ${voltage}V", expected, result.percent!!, 1e-9)
            assertFalse("SoC at ${voltage}V is inside the range", result.outOfRange)
            assertFalse(result.missingCurve)
        }
    }

    @Test
    fun `SoC is linearly interpolated between adjacent calibration points`() {
        // 60V: halfway between 60.0V (55%) and 60.64V (60%).
        val midA = soc("profileA", TEMPLATE_60V_16S_NMC.points, 60.32)
        assertEquals(57.5, midA.percent!!, 1e-6)
        assertFalse(midA.outOfRange)

        // 48V: halfway between 47.97V (45%) and 48.36V (50%).
        val midB = soc("profileB", TEMPLATE_48V_13S_NMC.points, 48.165)
        assertEquals(47.5, midB.percent!!, 1e-6)
        assertFalse(midB.outOfRange)
    }

    @Test
    fun `voltages outside the calibration range clamp to the range ends`() {
        val belowA = soc("profileA", TEMPLATE_60V_16S_NMC.points, 45.0)
        assertEquals(0.0, belowA.percent!!, 0.0)
        assertTrue(belowA.outOfRange)

        val aboveA = soc("profileA", TEMPLATE_60V_16S_NMC.points, 70.0)
        assertEquals(100.0, aboveA.percent!!, 0.0)
        assertTrue(aboveA.outOfRange)

        val belowB = soc("profileB", TEMPLATE_48V_13S_NMC.points, 40.0)
        assertEquals(0.0, belowB.percent!!, 0.0)
        assertTrue(belowB.outOfRange)

        val aboveB = soc("profileB", TEMPLATE_48V_13S_NMC.points, 60.0)
        assertEquals(100.0, aboveB.percent!!, 0.0)
        assertTrue(aboveB.outOfRange)

        val missing = CalcEngine.interpolateVoltage(
            "vehicle_without_curve",
            60.0,
            asPoints("profileA", TEMPLATE_60V_16S_NMC.points),
        )
        assertNull(missing.percent)
        assertTrue(missing.missingCurve)
    }

    // --- Regression: other data stays untouched ----------------------------

    @Test
    fun `sample reference curves remain unchanged`() {
        val sample = SampleData.calibration()

        val vh1 = sample.filter { it.vehicleId == "Vh1" }
        assertEquals(21, vh1.size)
        assertEquals(expected60v16s.reversed(), vh1.map { it.voltage to it.percent })
        assertTrue(vh1.all { it.isSample })

        val vh2 = sample.filter { it.vehicleId == "Vh2" }
        assertEquals(21, vh2.size)
        assertEquals(expected48v13s, vh2.map { it.voltage to it.percent })
        assertTrue(vh2.all { it.isSample })
        assertTrue("13S curve must not be labelled 16S", vh2.none { it.note.contains("16S") })
    }

    @Test
    fun `user customized calibration curves are unaffected by the default templates`() {
        val custom = listOf(
            CalibrationPoint("u1", "user_ev", 49.0, 0.0),
            CalibrationPoint("u2", "user_ev", 52.0, 40.0),
            CalibrationPoint("u3", "user_ev", 55.0, 75.0),
            CalibrationPoint("u4", "user_ev", 58.0, 100.0),
        )

        val mid = CalcEngine.interpolateVoltage("user_ev", 53.5, custom)
        assertEquals(57.5, mid.percent!!, 1e-9)
        assertFalse(mid.outOfRange)

        // No default-template point leaked into the user's curve.
        assertTrue(custom.none { it.voltage == 67.3 || it.voltage == 54.6 })
        // Another vehicle without points still reports a missing curve.
        assertNull(CalcEngine.interpolateVoltage("other_vehicle", 53.5, custom).percent)
    }

    @Test
    fun `saved battery configurations with the new default tables remain readable`() {
        val original =
            asPoints("Vh1", TEMPLATE_60V_16S_NMC.points) + asPoints("Vh2", TEMPLATE_48V_13S_NMC.points)
        val input = BackupBuildInput(
            vehicles = SampleData.vehicles(),
            usage = SampleData.usageEntries(),
            maintenance = SampleData.maintenanceEntries(),
            prices = SampleData.priceHistory(),
            calibration = original,
            settings = SampleData.settings(),
        )

        val parsed = BackupManager.parse(BackupManager.buildJson(input)).getOrThrow()
        assertEquals(original.size, parsed.calibration.size)
        val restoredById = parsed.calibration.associateBy { it.id }
        original.forEach { point ->
            val restored = restoredById[point.id]!!
            assertEquals(point.vehicleId, restored.vehicleId)
            assertEquals(point.voltage, restored.voltage, 0.0)
            assertEquals(point.percent, restored.percent, 0.0)
        }
    }
}
