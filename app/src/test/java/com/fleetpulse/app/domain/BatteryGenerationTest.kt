package com.fleetpulse.app.domain

import com.fleetpulse.app.data.db.BatteryReplacement
import com.fleetpulse.app.data.db.CalibrationPoint
import com.fleetpulse.app.data.db.DEFAULT_BATTERY_GENERATION
import com.fleetpulse.app.data.db.FILL_FULL_CHARGE
import com.fleetpulse.app.data.db.PriceEntry
import com.fleetpulse.app.data.db.SOURCE_ELECTRICITY
import com.fleetpulse.app.data.db.SettingsEntity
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

/** Milestone 8: battery generation isolation across all pure domain calculations. */
class BatteryGenerationTest {

    private val ref = LocalDate.parse("2026-11-20")

    private fun vehicle(
        capacity: Double = 4.0,
        generation: Int = 2,
        lifeYears: Double = 7.0,
        cycles: Int = 2_500,
    ) = Vehicle(
        id = "E1",
        name = "Battery EV",
        type = "Scooter",
        energySource = SOURCE_ELECTRICITY,
        initialOdometer = 0.0,
        batteryCapacity = capacity,
        batteryRate = 20_000.0,
        batteryLifeYears = lifeYears,
        chargeCycles = cycles,
        currentBatteryGeneration = generation,
    )

    private fun replacement(
        generation: Int = 2,
        previousCapacity: Double = 2.0,
        newCapacity: Double = 4.0,
        date: String = "2026-11-02",
    ) = BatteryReplacement(
        id = "BR$generation",
        vehicleId = "E1",
        replacedOn = date,
        generation = generation,
        previousCapacityKwh = previousCapacity,
        newCapacityKwh = newCapacity,
        createdAt = 10L,
    )

    private fun point(
        id: String,
        voltage: Double,
        percent: Double,
        generation: Int = 1,
    ) = CalibrationPoint(
        id = id,
        vehicleId = "E1",
        voltage = voltage,
        percent = percent,
        batteryGeneration = generation,
    )

    private fun curve() = listOf(
        point("g1-empty", 40.0, 0.0, 1),
        point("g1-full", 50.0, 100.0, 1),
        point("g2-empty", 42.0, 0.0, 2),
        point("g2-full", 54.0, 100.0, 2),
    )

    private fun fullEntry(
        id: String,
        date: String,
        odometer: Double,
        generation: Int,
        voltsBefore: Double? = null,
        energyAdded: Double? = null,
        createdAt: Long = 100L,
    ) = UsageEntry(
        id = id,
        date = date,
        vehicleId = "E1",
        odometer = odometer,
        fillType = FILL_FULL_CHARGE,
        energyAdded = energyAdded,
        voltsBefore = voltsBefore,
        batteryGeneration = generation,
        createdAt = createdAt,
    )

    private fun baseState(
        vehicle: Vehicle = vehicle(),
        usage: List<UsageEntry> = emptyList(),
        calibration: List<CalibrationPoint> = curve(),
        replacements: List<BatteryReplacement> = listOf(replacement()),
    ) = EngineState(
        vehicles = listOf(vehicle),
        usageEntries = usage,
        maintenanceEntries = emptyList(),
        priceHistory = listOf(PriceEntry("p", SOURCE_ELECTRICITY, "2026-01-01", 10.0)),
        calibration = calibration,
        settings = SettingsEntity(
            chargerEfficiency = 100.0,
            maxPlausibleDistance = 1000.0,
            excludeImplausible = false,
            evPlausibleMin = 0.0,
            evPlausibleMax = 1000.0,
        ),
        batteryReplacements = replacements,
    )

    @Test
    fun `generation helpers default legacy rows and isolate active curve and capacity`() {
        assertEquals(DEFAULT_BATTERY_GENERATION, BatteryGenerations.normalize(null))
        assertEquals(DEFAULT_BATTERY_GENERATION, BatteryGenerations.normalize(0))
        assertEquals(3, BatteryGenerations.normalize(3))

        val legacy = vehicle(generation = 1)
        assertEquals(1, BatteryGenerations.activeGeneration(legacy))
        assertTrue(BatteryGenerations.activeGeneration(legacy, listOf(replacement(generation = 2))) == 2)
        assertTrue(BatteryGenerations.activeGeneration(legacy, listOf(replacement(generation = 3))) == 3)

        val active = BatteryGenerations.activePoints(curve(), "E1", 2)
        assertEquals(listOf("g2-empty", "g2-full"), active.map { it.id })
        assertEquals(2.0, BatteryGenerations.capacityForGeneration(vehicle(), 1, listOf(replacement()))!!, 0.0)
        assertEquals(4.0, BatteryGenerations.capacityForGeneration(vehicle(), 2, listOf(replacement()))!!, 0.0)

        val history = BatteryGenerations.replacementHistory(
            listOf(replacement(generation = 2, date = "2026-11-02"), replacement(generation = 3, date = "2026-10-01")),
            "E1",
        )
        assertEquals(listOf(3, 2), history.map { it.generation })

        val gens = BatteryGenerations.allGenerations(
            vehicle(),
            curve(),
            listOf(fullEntry("u1", "2026-11-01", 1000.0, 1)),
            listOf(replacement()),
        )
        assertEquals(listOf(1, 2), gens)
        assertEquals("Battery Gen 3", BatteryGenerations.label(3))
        assertTrue(BatteryGenerations.label(1).contains("Gen 1"))

        assertNull(BatteryGenerations.validateReplacement(replacement()))
        assertNotNull(BatteryGenerations.validateReplacement(replacement(generation = 1)))
        assertNotNull(BatteryGenerations.validateReplacement(replacement(date = "bad-date")))
        assertNotNull(BatteryGenerations.validateReplacement(replacement(newCapacity = 0.0)))
        assertNotNull(BatteryGenerations.validateReplacement(replacement(previousCapacity = -1.0)))
    }

    @Test
    fun `full-to-full intervals do not bridge a battery replacement and use each generation curve and capacity`() {
        val state = baseState(
            usage = listOf(
                fullEntry("g1", "2026-11-01", 1000.0, generation = 1, voltsBefore = 45.0, createdAt = 1L),
                fullEntry("g2-first", "2026-11-03", 1100.0, generation = 2, voltsBefore = 48.0, createdAt = 2L),
                fullEntry("g2-second", "2026-11-04", 1200.0, generation = 2, voltsBefore = 48.0, createdAt = 3L),
            ),
        )
        val evaluation = CalcEngine.evaluate(state, EvalOptions(referenceDate = ref))
        val rows = evaluation.evaluatedUsage.associateBy { it.entry.id }

        val g1 = rows.getValue("g1")
        assertEquals(STATUS_OK, g1.status)
        assertEquals(50.0, g1.pctBefore!!, 0.0)
        assertEquals(100.0, g1.pctAfter!!, 0.0)
        assertEquals(1.0, g1.energyUsed, 1e-9)
        assertNull("first entry cannot form a stretch", g1.stretchDistance)

        val firstGen2 = rows.getValue("g2-first")
        assertEquals(STATUS_OK, firstGen2.status)
        assertEquals(50.0, firstGen2.pctBefore!!, 0.0)
        assertEquals(2.0, firstGen2.energyUsed, 1e-9)
        assertNull("a full-charge interval must not bridge the old battery", firstGen2.stretchDistance)

        val secondGen2 = rows.getValue("g2-second")
        assertEquals(STATUS_OK, secondGen2.status)
        assertEquals(2.0, secondGen2.energyUsed, 1e-9)
        assertEquals(100.0, secondGen2.stretchDistance!!, 1e-9)
        assertEquals(2.0, secondGen2.stretchEnergy!!, 1e-9)
        assertEquals(200.0, secondGen2.kmPerCharge!!, 1e-9)
        assertTrue(secondGen2.isValidForAverage)
    }

    @Test
    fun `history analytics filters by generation and applies historical capacity without active-battery wear`() {
        val state = baseState(
            usage = listOf(
                fullEntry("g1", "2026-11-01", 1000.0, generation = 1, energyAdded = 1.0, createdAt = 1L),
                fullEntry("g2", "2026-11-05", 1200.0, generation = 2, energyAdded = 2.0, createdAt = 2L),
            ),
        )
        val evaluation = CalcEngine.evaluate(state, EvalOptions(referenceDate = ref))

        fun analytics(generation: Int?) = HistoryAnalyticsEngine.compute(
            state = state,
            evaluation = evaluation,
            vehicleId = "E1",
            range = AnalyticsDateRange.ALL_TIME,
            referenceDate = ref,
            batteryGeneration = generation,
        )!!

        val gen1 = analytics(1)
        assertEquals(1, gen1.batteryGeneration)
        assertEquals(1, gen1.summary.additionSessions)
        assertEquals(1.0, gen1.summary.totalAdded, 1e-9)
        assertEquals(0.5, gen1.summary.equivalentFullCycles!!, 1e-9)
        assertNull(gen1.summary.batteryHealth)
        assertNull(gen1.summary.batteryWearAllowance)

        val gen2 = analytics(2)
        assertEquals(2, gen2.batteryGeneration)
        assertEquals(1, gen2.summary.additionSessions)
        assertEquals(2.0, gen2.summary.totalAdded, 1e-9)
        assertEquals(0.5, gen2.summary.equivalentFullCycles!!, 1e-9)
        assertNotNull(gen2.summary.batteryHealth)

        val all = analytics(null)
        assertNull(all.batteryGeneration)
        assertEquals(2, all.summary.additionSessions)
        assertEquals(3.0, all.summary.totalAdded, 1e-9)
        assertEquals(0.75, all.summary.equivalentFullCycles!!, 1e-9)
        assertNotNull(all.summary.batteryHealth)
    }

    @Test
    fun `adaptive calibration scopes curve and observations to a single generation`() {
        val calibration = curve()
        val entries = listOf(
            fullEntry("g1", "2026-10-01", 1000.0, generation = 1, voltsBefore = 45.0, createdAt = 100L)
                .copy(voltsAfter = 49.2),
            fullEntry("g2", "2026-11-03", 1200.0, generation = 2, voltsBefore = 48.0, createdAt = 200L)
                .copy(voltsAfter = 53.0),
        )

        assertEquals(50.0, AdaptiveCalibration.currentFullVoltage("E1", calibration, 1)!!, 0.0)
        assertEquals(54.0, AdaptiveCalibration.currentFullVoltage("E1", calibration, 2)!!, 0.0)
        assertTrue(AdaptiveCalibration.isBelowFullReference("E1", 53.0, calibration, 2))
        assertFalse(AdaptiveCalibration.isBelowFullReference("E1", 53.0, calibration, 1))

        val gen1 = AdaptiveCalibration.analyze(vehicle(), calibration, entries, batteryGeneration = 1)
        assertEquals(50.0, gen1.currentConfiguredFullVoltage!!, 0.0)
        assertEquals(49.2, gen1.lastObservedFullChargeVoltage!!, 0.0)
        assertEquals(100L, gen1.lastObservedFullChargeAt)

        val gen2 = AdaptiveCalibration.analyze(vehicle(), calibration, entries, batteryGeneration = 2)
        assertEquals(54.0, gen2.currentConfiguredFullVoltage!!, 0.0)
        assertEquals(53.0, gen2.lastObservedFullChargeVoltage!!, 0.0)
        assertEquals(200L, gen2.lastObservedFullChargeAt)

        val updated = AdaptiveCalibration.buildUpdatedCurve("E1", calibration, 53.0, batteryGeneration = 2)
        assertTrue(updated is AdaptiveCalibration.CurveUpdate.Ready)
        val ready = updated as AdaptiveCalibration.CurveUpdate.Ready
        assertEquals(listOf("g2-empty", "g2-full"), ready.points.map { it.id })
        assertEquals(53.0, ready.points.last().voltage, 0.0)
        assertEquals(2, ready.points.last().batteryGeneration)
        // Only the requested generation point was moved; the gen 1 curve is untouched.
        assertEquals(50.0, calibration.first { it.id == "g1-full" }.voltage, 0.0)
    }
}
