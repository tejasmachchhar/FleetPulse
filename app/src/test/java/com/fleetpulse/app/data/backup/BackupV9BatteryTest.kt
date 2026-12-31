package com.fleetpulse.app.data.backup

import com.fleetpulse.app.data.db.BatteryReplacement
import com.fleetpulse.app.data.db.CalibrationPoint
import com.fleetpulse.app.data.db.DEFAULT_BATTERY_GENERATION
import com.fleetpulse.app.data.db.SOURCE_ELECTRICITY
import com.fleetpulse.app.data.db.FILL_FULL_CHARGE
import com.fleetpulse.app.data.db.SettingsEntity
import com.fleetpulse.app.data.db.UsageEntry
import com.fleetpulse.app.data.db.Vehicle
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Milestone 8: backup v9 carries battery generations and replacement history. */
class BackupV9BatteryTest {

    private fun vehicle() = Vehicle(
        id = "V1",
        name = "EV",
        type = "Scooter",
        energySource = SOURCE_ELECTRICITY,
        purchaseDate = "2025-01-01",
        initialOdometer = 100.0,
        batteryCapacity = 3.5,
        currentBatteryGeneration = 2,
    )

    private fun replacement() = BatteryReplacement(
        id = "BR1",
        vehicleId = "V1",
        replacedOn = "2026-10-15",
        odometer = 12_345.0,
        generation = 2,
        previousCapacityKwh = 3.0,
        newCapacityKwh = 3.5,
        costInr = 42_000.0,
        baselineFullChargeVoltage = 54.2,
        notes = "New LiFePO4 pack",
        createdAt = 999L,
    )

    private fun input() = BackupBuildInput(
        vehicles = listOf(vehicle()),
        usage = listOf(
            UsageEntry(
                id = "U1",
                date = "2026-09-01",
                vehicleId = "V1",
                odometer = 12_000.0,
                fillType = FILL_FULL_CHARGE,
                energyAdded = 1.25,
                batteryGeneration = 1,
            ),
            UsageEntry(
                id = "U2",
                date = "2026-10-20",
                vehicleId = "V1",
                odometer = 12_500.0,
                fillType = FILL_FULL_CHARGE,
                energyAdded = 1.4,
                batteryGeneration = 2,
            ),
        ),
        maintenance = emptyList(),
        prices = emptyList(),
        calibration = listOf(
            CalibrationPoint("C1", "V1", 54.0, 100.0, "old", batteryGeneration = 1),
            CalibrationPoint("C2", "V1", 55.0, 100.0, "new", batteryGeneration = 2),
        ),
        settings = SettingsEntity(),
        batteryReplacements = listOf(replacement()),
    )

    @Test
    fun `v9 backup round trips replacements and generation fields`() {
        val json = BackupManager.buildJson(input())
        assertEquals(9, BackupManager.VERSION)
        assertEquals(9, JSONObject(json).getInt("version"))

        val parsed = BackupManager.parse(json).getOrThrow()
        val parsedVehicle = parsed.vehicles.single()
        assertEquals(2, parsedVehicle.currentBatteryGeneration)
        assertEquals(listOf(1, 2), parsed.usage.map { it.batteryGeneration })
        assertEquals(listOf(1, 2), parsed.calibration.map { it.batteryGeneration })

        val parsedReplacement = parsed.batteryReplacements.single()
        assertEquals("BR1", parsedReplacement.id)
        assertEquals("V1", parsedReplacement.vehicleId)
        assertEquals("2026-10-15", parsedReplacement.replacedOn)
        assertEquals(12_345.0, parsedReplacement.odometer!!, 0.0)
        assertEquals(2, parsedReplacement.generation)
        assertEquals(3.0, parsedReplacement.previousCapacityKwh!!, 0.0)
        assertEquals(3.5, parsedReplacement.newCapacityKwh!!, 0.0)
        assertEquals(42_000.0, parsedReplacement.costInr!!, 0.0)
        assertEquals(54.2, parsedReplacement.baselineFullChargeVoltage!!, 0.0)
        assertEquals("New LiFePO4 pack", parsedReplacement.notes)
        assertEquals(999L, parsedReplacement.createdAt)
    }

    @Test
    fun `v8 and older backups without generations or replacements load with legacy defaults`() {
        val root = JSONObject(BackupManager.buildJson(input()))
        root.put("version", 8)
        val data = root.getJSONObject("data")
        data.remove("batteryReplacements")
        val vehicleJson = data.getJSONArray("vehicles").getJSONObject(0)
        vehicleJson.remove("currentBatteryGeneration")
        for (i in 0 until data.getJSONArray("usageEntries").length()) {
            data.getJSONArray("usageEntries").getJSONObject(i).remove("batteryGeneration")
        }
        for (i in 0 until data.getJSONArray("calibration").length()) {
            data.getJSONArray("calibration").getJSONObject(i).remove("batteryGeneration")
        }

        val parsed = BackupManager.parse(root.toString()).getOrThrow()
        assertTrue(parsed.batteryReplacements.isEmpty())
        assertEquals(DEFAULT_BATTERY_GENERATION, parsed.vehicles.single().currentBatteryGeneration)
        assertTrue(parsed.usage.all { it.batteryGeneration == DEFAULT_BATTERY_GENERATION })
        assertTrue(parsed.calibration.all { it.batteryGeneration == DEFAULT_BATTERY_GENERATION })
    }

    @Test
    fun `invalid replacement references and duplicate or nonsensical values are rejected`() {
        val unknownVehicle = JSONObject(BackupManager.buildJson(input()))
        unknownVehicle.getJSONObject("data").getJSONArray("batteryReplacements")
            .getJSONObject(0).put("vehicleId", "missing")
        assertTrue(BackupManager.parse(unknownVehicle.toString()).isFailure)

        val duplicate = JSONObject(BackupManager.buildJson(input()))
        val replacements = duplicate.getJSONObject("data").getJSONArray("batteryReplacements")
        replacements.put(replacements.getJSONObject(0).toString().let { JSONObject(it) })
        assertTrue(BackupManager.parse(duplicate.toString()).isFailure)

        val badDate = JSONObject(BackupManager.buildJson(input()))
        badDate.getJSONObject("data").getJSONArray("batteryReplacements")
            .getJSONObject(0).put("replacedOn", "2026-99-99")
        assertTrue(BackupManager.parse(badDate.toString()).isFailure)

        val badCapacity = JSONObject(BackupManager.buildJson(input()))
        badCapacity.getJSONObject("data").getJSONArray("batteryReplacements")
            .getJSONObject(0).put("newCapacityKwh", 0.0)
        assertTrue(BackupManager.parse(badCapacity.toString()).isFailure)
    }

    @Test
    fun `replacement with missing optional fields round trips with nulls`() {
        val minimal = replacement().copy(
            odometer = null,
            previousCapacityKwh = null,
            newCapacityKwh = null,
            costInr = null,
            baselineFullChargeVoltage = null,
            notes = "",
        )
        val parsed = BackupManager.parse(
            BackupManager.buildJson(input().copy(batteryReplacements = listOf(minimal))),
        ).getOrThrow().batteryReplacements.single()
        assertNull(parsed.odometer)
        assertNull(parsed.previousCapacityKwh)
        assertNull(parsed.newCapacityKwh)
        assertNull(parsed.costInr)
        assertNull(parsed.baselineFullChargeVoltage)
        assertEquals("", parsed.notes)
    }
}
