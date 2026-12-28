package com.fleetpulse.app.domain

import com.fleetpulse.app.data.db.BASIS_ESTIMATED
import com.fleetpulse.app.data.db.BASIS_MEASURED
import com.fleetpulse.app.data.db.CalibrationPoint
import com.fleetpulse.app.data.db.FILL_FULL_CHARGE
import com.fleetpulse.app.data.db.FILL_PARTIAL_CHARGE
import com.fleetpulse.app.data.db.FILL_RIDE_ONLY
import com.fleetpulse.app.data.db.PriceEntry
import com.fleetpulse.app.data.db.SOURCE_ELECTRICITY
import com.fleetpulse.app.data.db.SettingsEntity
import com.fleetpulse.app.data.db.STATUS_CHECK
import com.fleetpulse.app.data.db.STATUS_ERROR
import com.fleetpulse.app.data.db.STATUS_OK
import com.fleetpulse.app.data.db.UsageEntry
import com.fleetpulse.app.data.db.Vehicle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/**
 * Regression coverage for ageing-aware full-charge handling and optional,
 * user-confirmed adaptive upper-voltage calibration.
 */
class AdaptiveCalibrationTest {

    private val ref = LocalDate.parse("2026-11-17")

    private fun vehicle(
        top: Double = 54.0,
        original: Double? = top,
        revision: Int = 0,
        updatedAt: Long? = null,
        lastObservedVoltage: Double? = null,
        lastObservedAt: Long? = null,
    ) = Vehicle(
        id = "E1",
        name = "Aged EV",
        type = "Scooter",
        energySource = SOURCE_ELECTRICITY,
        initialOdometer = 1000.0,
        batteryCapacity = 3.0,
        batteryRate = 20_000.0,
        batteryLifeYears = 7.0,
        chargeCycles = 2_500,
        ratedKmPerCharge = 250.0,
        dailyKmPlan = 15.0,
        originalFullChargeVoltage = original,
        calibrationRevision = revision,
        calibrationUpdatedAt = updatedAt,
        lastObservedFullChargeVoltage = lastObservedVoltage,
        lastObservedFullChargeAt = lastObservedAt,
    )

    private fun curve(
        vehicleId: String = "E1",
        top: Double = 54.0,
        midVoltage: Double = 48.0,
        midPercent: Double = 50.0,
        topPercent: Double = 100.0,
    ) = listOf(
        CalibrationPoint("c0", vehicleId, 41.5, 0.0, "empty"),
        CalibrationPoint("cMid", vehicleId, midVoltage, midPercent, "middle"),
        CalibrationPoint("cTop", vehicleId, top, topPercent, "full"),
    )

    private fun full(
        id: String,
        date: String,
        odo: Double,
        energy: Double? = 1.0,
        voltsBefore: Double? = null,
        voltsAfter: Double? = null,
        socBefore: Double? = null,
        socAfter: Double? = null,
        createdAt: Long = 1L,
    ) = UsageEntry(
        id = id,
        date = date,
        vehicleId = "E1",
        odometer = odo,
        fillType = FILL_FULL_CHARGE,
        energyAdded = energy,
        voltsBefore = voltsBefore,
        voltsAfter = voltsAfter,
        socAfter = socAfter,
        socBefore = socBefore,
        createdAt = createdAt,
    )

    private fun state(
        usage: List<UsageEntry>,
        calibration: List<CalibrationPoint> = curve(),
        vehicle: Vehicle = vehicle(),
    ) = EngineState(
        vehicles = listOf(vehicle),
        usageEntries = usage,
        maintenanceEntries = emptyList(),
        priceHistory = listOf(PriceEntry("price", SOURCE_ELECTRICITY, "2026-01-01", 8.0)),
        calibration = calibration,
        settings = SettingsEntity(),
    )

    @Test
    fun `normal full charge at original reference voltage stays accepted and 100 percent`() {
        val entry = full(
            "f1", "2026-11-01", 1100.0, energy = 2.0,
            voltsBefore = 48.0, voltsAfter = 54.0,
        )
        val row = CalcEngine.evaluate(state(listOf(entry)), EvalOptions(referenceDate = ref))
            .evaluatedUsage.single()
        assertEquals(STATUS_OK, row.status)
        assertEquals(100.0, row.pctAfter!!, 0.0)

        val status = AdaptiveCalibration.analyze(vehicle(), curve(), listOf(entry))
        assertFalse(status.adjustmentRecommended)
        assertNull(status.recommendedVoltage)
        assertNull(status.replacementPoints)
        assertEquals(54.0, status.currentConfiguredFullVoltage!!, 0.0)
        assertEquals(54.0, status.lastObservedFullChargeVoltage!!, 0.0)
    }

    @Test
    fun `lower aged full charge voltage is accepted with 100 percent state of charge`() {
        val entry = full(
            "f1", "2026-11-01", 1100.0, energy = null,
            voltsBefore = 48.0, voltsAfter = 53.2,
        )
        val row = CalcEngine.evaluate(state(listOf(entry)), EvalOptions(referenceDate = ref))
            .evaluatedUsage.single()
        assertEquals(STATUS_OK, row.status)
        assertTrue(row.errors.isEmpty())
        assertEquals(100.0, row.pctAfter!!, 0.0)
        assertEquals(BASIS_ESTIMATED, row.basis)
        // 50% -> 100% at 3.0 kWh / 0.89 charger efficiency.
        assertEquals((0.5 * 3.0) / 0.89, row.energyUsed, 1e-9)

        val status = AdaptiveCalibration.analyze(vehicle(), curve(), listOf(entry))
        assertFalse("A single low observation must not trigger an update", status.adjustmentRecommended)
        assertEquals(53.2, status.lastObservedFullChargeVoltage!!, 0.0)
    }

    @Test
    fun `single lower observation never auto-replaces calibration`() {
        val observed = listOf(full("f1", "2026-11-01", 1100.0, voltsAfter = 53.2, createdAt = 10L))
        val status = AdaptiveCalibration.analyze(vehicle(), curve(), observed)
        assertFalse(status.adjustmentRecommended)
        assertNull(status.recommendedVoltage)
        assertNull(status.replacementPoints)
        assertEquals(1, status.recentObservations.size)
        assertTrue(status.recommendationReason.contains("at least 2"))

        val meta = AdaptiveCalibration.metadataAfterCalibrationChange(
            vehicle = vehicle(),
            newPoints = curve(),
            changedAt = 100L,
            adaptive = false,
            previousFullVoltage = 54.0,
        )
        // No adaptive replacement was applied; the original reference is unchanged.
        assertEquals(54.0, meta.originalFullChargeVoltage!!, 0.0)
    }

    @Test
    fun `repeated consistent lower observations suggest one tenth floor update`() {
        val observed = listOf(
            full("f1", "2026-11-01", 1100.0, voltsAfter = 53.24, createdAt = 10L),
            full("f2", "2026-11-02", 1250.0, voltsAfter = 53.18, createdAt = 20L),
        )
        val status = AdaptiveCalibration.analyze(vehicle(), curve(), observed)
        assertTrue(status.adjustmentRecommended)
        assertEquals(53.2, status.recommendedVoltage!!, 1e-9)
        assertNotNull(status.replacementPoints)
        assertEquals(2, status.recentObservations.size)

        // Observations outside the 0.3 V consistency tolerance do not count.
        val inconsistent = listOf(
            full("f1", "2026-11-01", 1100.0, voltsAfter = 53.4, createdAt = 10L),
            full("f2", "2026-11-02", 1250.0, voltsAfter = 52.9, createdAt = 20L),
        )
        val rejected = AdaptiveCalibration.analyze(vehicle(), curve(), inconsistent)
        assertFalse(rejected.adjustmentRecommended)
        assertNull(rejected.recommendedVoltage)
        assertTrue(rejected.recommendationReason.contains("consistency tolerance"))
    }

    @Test
    fun `confirmed adaptive update replaces only the 100 percent point and preserves history`() {
        val original = curve()
        val observed = listOf(
            full("f1", "2026-11-01", 1100.0, energy = 2.0, voltsAfter = 53.2, createdAt = 10L),
            full("f2", "2026-11-02", 1300.0, energy = 2.0, voltsAfter = 53.1, createdAt = 20L),
        )
        val beforeVehicle = vehicle(original = 54.0, revision = 0, updatedAt = null)
        val status = AdaptiveCalibration.analyze(beforeVehicle, original, observed)
        assertTrue(status.adjustmentRecommended)
        val replacement = status.replacementPoints!!
        assertEquals(3, replacement.size)
        // Lower and middle points are untouched.
        assertEquals(original[0], replacement[0])
        assertEquals(original[1], replacement[1])
        assertEquals(original[2].id, replacement[2].id)
        assertEquals(original[2].note, replacement[2].note)
        assertEquals(53.2, replacement[2].voltage, 0.0)
        assertEquals(100.0, replacement[2].percent, 0.0)

        val meta = AdaptiveCalibration.metadataAfterCalibrationChange(
            vehicle = beforeVehicle,
            newPoints = replacement,
            changedAt = 100L,
            adaptive = true,
            previousFullVoltage = 54.0,
        )
        assertEquals(54.0, meta.originalFullChargeVoltage!!, 0.0)
        assertEquals(1, meta.calibrationRevision)
        assertEquals(100L, meta.calibrationUpdatedAt)

        // Historical observations predating the confirmed update do not
        // immediately re-trigger another suggestion; the latest observation
        // remains visible as an observation.
        val afterVehicle = beforeVehicle.copy(
            originalFullChargeVoltage = meta.originalFullChargeVoltage,
            calibrationRevision = meta.calibrationRevision,
            calibrationUpdatedAt = meta.calibrationUpdatedAt,
        )
        val after = AdaptiveCalibration.analyze(afterVehicle, replacement, observed)
        assertFalse(after.adjustmentRecommended)
        assertTrue(after.recentObservations.isEmpty())
        assertEquals(53.1, after.lastObservedFullChargeVoltage!!, 0.0)
        assertEquals(54.0, after.originalReferenceFullVoltage!!, 0.0)
        assertEquals(53.2, after.currentConfiguredFullVoltage!!, 0.0)

        // The usage rows themselves were never rewritten by the calibration update.
        assertEquals(listOf(53.2, 53.1), observed.map { it.voltsAfter })
    }

    @Test
    fun `conflicting calibration curves are rejected with an explanation`() {
        // Suggested 53.2 V is not above the existing middle point at 53.5 V.
        val highMid = curve(midVoltage = 53.5, midPercent = 90.0)
        val observed = listOf(
            full("f1", "2026-11-01", 1100.0, voltsAfter = 53.2, createdAt = 10L),
            full("f2", "2026-11-02", 1300.0, voltsAfter = 53.1, createdAt = 20L),
        )
        val conflict = AdaptiveCalibration.analyze(vehicle(), highMid, observed)
        assertNull(conflict.recommendedVoltage)
        assertFalse(conflict.adjustmentRecommended)
        assertNotNull(conflict.conflict)
        assertTrue(conflict.conflict!!.contains("existing 90% calibration point"))

        val direct = AdaptiveCalibration.buildUpdatedCurve("E1", highMid, 53.2)
        assertTrue(direct is AdaptiveCalibration.CurveUpdate.Conflict)
        assertTrue((direct as AdaptiveCalibration.CurveUpdate.Conflict).message.contains("explicit manual recalibration"))

        // Duplicate voltage / non-monotonic curve is also rejected, never fixed silently.
        val duplicate = listOf(
            CalibrationPoint("a", "E1", 41.5, 0.0),
            CalibrationPoint("b", "E1", 48.0, 50.0),
            CalibrationPoint("c", "E1", 48.0, 60.0),
            CalibrationPoint("d", "E1", 54.0, 100.0),
        )
        val duplicateUpdate = AdaptiveCalibration.buildUpdatedCurve("E1", duplicate, 53.2)
        assertTrue(duplicateUpdate is AdaptiveCalibration.CurveUpdate.Conflict)
        assertTrue((duplicateUpdate as AdaptiveCalibration.CurveUpdate.Conflict).message.contains("duplicate voltages"))

        // The highest-voltage point must be the 100% point.
        val notFullTop = curve(topPercent = 90.0)
        val topConflict = AdaptiveCalibration.buildUpdatedCurve("E1", notFullTop, 53.2)
        assertTrue(topConflict is AdaptiveCalibration.CurveUpdate.Conflict)
        assertTrue((topConflict as AdaptiveCalibration.CurveUpdate.Conflict).message.contains("not 100%"))

        // A non-lower proposal is rejected as well.
        val notLower = AdaptiveCalibration.buildUpdatedCurve("E1", curve(), 54.0)
        assertTrue(notLower is AdaptiveCalibration.CurveUpdate.Conflict)
    }

    @Test
    fun `partial charge below full reference remains partial and never becomes a full boundary`() {
        val entries = listOf(
            full("f1", "2026-11-01", 1100.0, energy = 2.0, voltsAfter = 53.2, createdAt = 1L),
            UsageEntry(
                id = "p1", date = "2026-11-02", vehicleId = "E1", odometer = 1150.0,
                fillType = FILL_PARTIAL_CHARGE, energyAdded = null,
                voltsBefore = 48.0, voltsAfter = 52.5, createdAt = 2L,
            ),
            UsageEntry(
                id = "p2", date = "2026-11-03", vehicleId = "E1", odometer = 1200.0,
                fillType = FILL_PARTIAL_CHARGE, energyAdded = null,
                voltsBefore = 48.0, voltsAfter = 52.4, createdAt = 3L,
            ),
        )
        val rows = CalcEngine.evaluate(state(entries), EvalOptions(referenceDate = ref)).evaluatedUsage
        val partial = rows.first { it.entry.id == "p1" }
        assertEquals(STATUS_OK, partial.status)
        assertTrue(partial.pctAfter!! < 100.0)
        assertTrue(partial.pctAfter!! > partial.pctBefore!!)
        assertNull(partial.stretchEfficiency)
        assertNull(partial.stretchDistance)

        // Partial-charge voltages are not full-charge observations.
        val status = AdaptiveCalibration.analyze(vehicle(), curve(), entries)
        assertEquals(1, status.recentObservations.size)
        assertFalse(status.adjustmentRecommended)
        assertEquals(53.2, status.lastObservedFullChargeVoltage!!, 0.0)
    }

    @Test
    fun `missing calibration curve is preserved as missing and still errors voltage-only entry`() {
        val entry = full(
            "f1", "2026-11-01", 1100.0, energy = null, voltsBefore = 48.0, voltsAfter = 53.2,
        )
        val row = CalcEngine.evaluate(
            state(listOf(entry), calibration = emptyList()),
            EvalOptions(referenceDate = ref),
        ).evaluatedUsage.single()
        assertEquals(STATUS_ERROR, row.status)
        assertTrue(row.errors.any { it.contains("Missing voltage calibration curve") })

        val status = AdaptiveCalibration.analyze(vehicle(original = null), emptyList(), listOf(entry))
        assertTrue(status.noCurve)
        assertNull(status.currentConfiguredFullVoltage)
        assertFalse(status.adjustmentRecommended)
        assertEquals(53.2, status.lastObservedFullChargeVoltage!!, 0.0)
        assertTrue(AdaptiveCalibration.buildUpdatedCurve("E1", emptyList(), 53.2)
            is AdaptiveCalibration.CurveUpdate.Conflict)
    }

    @Test
    fun `out of range starting voltage CHECK is preserved on a lower-voltage full charge`() {
        val entry = full(
            "f1", "2026-11-01", 1100.0, energy = null, voltsBefore = 40.0, voltsAfter = 53.2,
        )
        val row = CalcEngine.evaluate(state(listOf(entry)), EvalOptions(referenceDate = ref))
            .evaluatedUsage.single()
        assertEquals(STATUS_CHECK, row.status)
        assertTrue(row.checks.any { it.contains("Volts Before (40 V) is outside calibration range") })
        assertEquals(100.0, row.pctAfter!!, 0.0)
        assertTrue(row.errors.isEmpty())
    }

    @Test
    fun `metered kWh remains authoritative when full-charge voltage is lower than reference`() {
        val entry = full(
            "f1", "2026-11-01", 1100.0, energy = 2.4, voltsBefore = 48.0, voltsAfter = 53.0,
        )
        val row = CalcEngine.evaluate(state(listOf(entry)), EvalOptions(referenceDate = ref))
            .evaluatedUsage.single()
        assertEquals(STATUS_OK, row.status)
        assertEquals(2.4, row.energyUsed, 0.0)
        assertEquals(BASIS_MEASURED, row.basis)
        assertEquals(100.0, row.pctAfter!!, 0.0)
    }

    @Test
    fun `historical logs stay unchanged after an adaptive calibration update`() {
        val history = listOf(
            full(
                "f1", "2026-11-01", 1100.0, energy = 2.5,
                voltsBefore = 48.0, voltsAfter = 53.2, createdAt = 10L,
            ),
            full(
                "f2", "2026-11-02", 1250.0, energy = 2.5,
                voltsBefore = 48.0, voltsAfter = 53.1, createdAt = 20L,
            ),
        )
        val snapshot = history.toList()
        val before = CalcEngine.evaluate(state(history), EvalOptions(referenceDate = ref))

        val status = AdaptiveCalibration.analyze(vehicle(), curve(), history)
        val updatedCurve = (AdaptiveCalibration.buildUpdatedCurve(
            "E1", curve(), status.recommendedVoltage!!,
        ) as AdaptiveCalibration.CurveUpdate.Ready).points

        val after = CalcEngine.evaluate(
            state(history, calibration = updatedCurve),
            EvalOptions(referenceDate = ref),
        )
        // Stored usage records, including metered energy and voltage observations, are untouched.
        assertEquals(snapshot, history)
        assertEquals(1100.0, history[0].odometer!!, 0.0)
        assertEquals(53.2, history[0].voltsAfter!!, 0.0)
        assertEquals(2.5, history[0].energyAdded!!, 0.0)
        assertEquals(before.evaluatedUsage.map { it.energyUsed }, after.evaluatedUsage.map { it.energyUsed })
        assertEquals(0.0, after.evaluatedUsage[0].energyUsed - 2.5, 0.0)
        assertEquals(0.0, after.evaluatedUsage[1].energyUsed - 2.5, 0.0)
        // The curve update changes only the 100% reference point.
        assertEquals(curve().take(2), updatedCurve.take(2))
        assertEquals(53.2, updatedCurve.last().voltage, 0.0)
    }

    @Test
    fun `full to partial to full interval includes intervening partial and closing full only`() {
        val entries = listOf(
            full("f1", "2026-11-01", 1000.0, energy = 2.0, voltsBefore = 54.0, voltsAfter = 54.0, createdAt = 1L),
            UsageEntry(
                id = "p1", date = "2026-11-02", vehicleId = "E1", odometer = 1100.0,
                fillType = FILL_PARTIAL_CHARGE, energyAdded = 1.0, createdAt = 2L,
            ),
            full(
                "f2", "2026-11-03", 1300.0, energy = 5.0,
                voltsBefore = 45.0, voltsAfter = 53.1, createdAt = 3L,
            ),
        )
        val rows = CalcEngine.evaluate(state(entries), EvalOptions(referenceDate = ref)).evaluatedUsage
        assertNull(rows.first { it.entry.id == "f1" }.stretchEfficiency)
        assertNull(rows.first { it.entry.id == "p1" }.stretchEfficiency)
        val closing = rows.first { it.entry.id == "f2" }
        assertEquals(300.0, closing.stretchDistance!!, 0.0)
        assertEquals(6.0, closing.stretchEnergy!!, 0.0)
        assertEquals(50.0, closing.stretchEfficiency!!, 0.0)
        assertTrue(closing.isVerifiedStretch)
        assertEquals(100.0, closing.pctAfter!!, 0.0)
    }

    @Test
    fun `ride only entries remain excluded from full to full denominator`() {
        val entries = listOf(
            full("f1", "2026-11-01", 1000.0, energy = 2.0, createdAt = 1L),
            UsageEntry(
                id = "p1", date = "2026-11-02", vehicleId = "E1", odometer = 1100.0,
                fillType = FILL_PARTIAL_CHARGE, energyAdded = 1.0, createdAt = 2L,
            ),
            UsageEntry(
                id = "r1", date = "2026-11-03", vehicleId = "E1", odometer = 1200.0,
                fillType = FILL_RIDE_ONLY, energyAdded = 99.0, createdAt = 3L,
            ),
            full("f2", "2026-11-04", 1300.0, energy = 5.0, createdAt = 4L),
        )
        val rows = CalcEngine.evaluate(state(entries), EvalOptions(referenceDate = ref)).evaluatedUsage
        val ride = rows.first { it.entry.id == "r1" }
        assertEquals(0.0, ride.energyUsed, 0.0)
        assertNull(ride.basis)
        assertNull(ride.stretchEfficiency)
        val closing = rows.first { it.entry.id == "f2" }
        assertEquals(300.0, closing.stretchDistance!!, 0.0)
        assertEquals(6.0, closing.stretchEnergy!!, 0.0)
        assertEquals(50.0, closing.stretchEfficiency!!, 0.0)
    }

    @Test
    fun `genuine ERROR still invalidates the interval and the next full charge starts fresh`() {
        val entries = listOf(
            full("f1", "2026-11-01", 1000.0, energy = 2.0, createdAt = 1L),
            // Contradictory explicit full-charge dashboard reading: a genuine ERROR.
            full(
                "bad", "2026-11-02", 1100.0, energy = 2.0,
                socBefore = 20.0, socAfter = 80.0, createdAt = 2L,
            ),
            full("f2", "2026-11-03", 1200.0, energy = 2.0, createdAt = 3L),
            full("f3", "2026-11-04", 1400.0, energy = 4.0, createdAt = 4L),
        )
        val rows = CalcEngine.evaluate(state(entries), EvalOptions(referenceDate = ref)).evaluatedUsage
        val bad = rows.first { it.entry.id == "bad" }
        assertEquals(STATUS_ERROR, bad.status)
        assertTrue(bad.errors.any { it.contains("full charge ends at 100%") })
        val afterError = rows.first { it.entry.id == "f2" }
        assertNull("Next full charge opens a fresh baseline", afterError.stretchEfficiency)
        val fresh = rows.first { it.entry.id == "f3" }
        assertEquals(200.0, fresh.stretchDistance!!, 0.0)
        assertEquals(4.0, fresh.stretchEnergy!!, 0.0)
        assertTrue(fresh.isVerifiedStretch)
    }

    @Test
    fun `lower voltage check is contextual and only true below configured top`() {
        assertTrue(AdaptiveCalibration.isBelowFullReference("E1", 53.2, curve()))
        assertFalse(AdaptiveCalibration.isBelowFullReference("E1", 54.0, curve()))
        assertFalse(AdaptiveCalibration.isBelowFullReference("E1", 54.1, curve()))
        assertFalse(AdaptiveCalibration.isBelowFullReference("E1", null, curve()))
        assertFalse(AdaptiveCalibration.isBelowFullReference("E1", Double.NaN, curve()))
        assertFalse(AdaptiveCalibration.isBelowFullReference("E1", 0.0, curve()))
        assertFalse(AdaptiveCalibration.isBelowFullReference("E1", 40.0, emptyList()))
        assertFalse(AdaptiveCalibration.isBelowFullReference("other", 40.0, curve()))
    }

    @Test
    fun `manual recalibration resets original reference and observations before update do not re-suggest`() {
        val vehicle = vehicle(original = 54.0, revision = 1, updatedAt = 100L)
        val oldObservations = listOf(
            full("old1", "2026-11-01", 1100.0, voltsAfter = 53.2, createdAt = 10L),
            full("old2", "2026-11-02", 1300.0, voltsAfter = 53.1, createdAt = 20L),
        )
        val status = AdaptiveCalibration.analyze(vehicle, curve(), oldObservations)
        assertFalse(status.adjustmentRecommended)
        assertTrue(status.recentObservations.isEmpty())
        // The latest observation remains visible even though it predates calibration.
        assertEquals(53.1, status.lastObservedFullChargeVoltage!!, 0.0)
        assertEquals(54.0, status.originalReferenceFullVoltage!!, 0.0)
        assertEquals(1, status.calibrationRevision)

        // An explicit manual top-voltage change resets the original reference.
        val manualCurve = curve(top = 53.8)
        val manual = AdaptiveCalibration.metadataAfterCalibrationChange(
            vehicle = vehicle,
            newPoints = manualCurve,
            changedAt = 200L,
            adaptive = false,
            previousFullVoltage = 54.0,
        )
        assertEquals(53.8, manual.originalFullChargeVoltage!!, 0.0)
        assertEquals(2, manual.calibrationRevision)
        assertEquals(200L, manual.calibrationUpdatedAt)

        // Editing a lower point leaves the original 100% reference intact.
        val lowerEdited = curve(top = 53.8, midVoltage = 47.5)
        val lowerMeta = AdaptiveCalibration.metadataAfterCalibrationChange(
            vehicle = vehicle.copy(
                originalFullChargeVoltage = 53.8,
                calibrationRevision = 2,
                calibrationUpdatedAt = 200L,
            ),
            newPoints = lowerEdited,
            changedAt = 300L,
            adaptive = false,
            previousFullVoltage = 53.8,
        )
        assertEquals(53.8, lowerMeta.originalFullChargeVoltage!!, 0.0)
        assertEquals(3, lowerMeta.calibrationRevision)

        // A later explicitly confirmed adaptive update preserves that reference.
        val adaptiveMeta = AdaptiveCalibration.metadataAfterCalibrationChange(
            vehicle = vehicle(original = 53.8, revision = 3, updatedAt = 300L),
            newPoints = lowerEdited.map { p ->
                if (p.percent == 100.0) p.copy(voltage = 53.2) else p
            },
            changedAt = 400L,
            adaptive = true,
            previousFullVoltage = 53.8,
        )
        assertEquals(53.8, adaptiveMeta.originalFullChargeVoltage!!, 0.0)
        assertEquals(4, adaptiveMeta.calibrationRevision)
        assertEquals(400L, adaptiveMeta.calibrationUpdatedAt)

        // New consistent observations after the confirmed update suggest again.
        val newObs = listOf(
            full("new1", "2026-11-10", 1500.0, voltsAfter = 53.05, createdAt = 500L),
            full("new2", "2026-11-12", 1700.0, voltsAfter = 53.00, createdAt = 600L),
        )
        val recheck = AdaptiveCalibration.analyze(
            vehicle.copy(
                originalFullChargeVoltage = 53.8,
                calibrationRevision = 4,
                calibrationUpdatedAt = 400L,
            ),
            lowerEdited.map { p -> if (p.percent == 100.0) p.copy(voltage = 53.2) else p },
            newObs,
        )
        assertTrue(recheck.adjustmentRecommended)
        assertEquals(53.0, recheck.recommendedVoltage!!, 0.0)
        assertEquals(53.8, recheck.originalReferenceFullVoltage!!, 0.0)
    }
}
