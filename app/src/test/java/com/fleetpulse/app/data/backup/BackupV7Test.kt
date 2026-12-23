package com.fleetpulse.app.data.backup

import com.fleetpulse.app.data.db.MaintenanceSchedule
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupV7Test {

    private fun vehicleJson() = JSONObject()
        .put("id", "V1")
        .put("name", "Truck")
        .put("type", "Pickup")
        .put("energySource", "Petrol")

    private fun maintenanceJson(parts: String?) = JSONObject()
        .put("id", "M1")
        .put("date", "2026-01-10")
        .put("vehicleId", "V1")
        .put("odometer", 1000.0)
        .put("category", "Oil Change")
        .put("description", "Oil changed")
        .put("amount", 1500.0)
        .put("nextDueDate", "2026-07-10")
        .put("nextDueKm", 6000.0)
        .put("parts", parts ?: JSONObject.NULL)

    private fun scheduleJson() = JSONObject()
        .put("vehicleId", "V1")
        .put("category", "Oil Change")
        .put("everyKm", 5000.0)
        .put("everyDays", JSONObject.NULL)
        .put("everyMonths", 6)
        .put("baselineDate", "2026-01-10")
        .put("baselineOdometer", 1000.0)
        .put("source", "user")
        .put("updatedAt", 123L)

    private fun json(version: Int, withV7: Boolean): String {
        val data = JSONObject()
            .put("vehicles", JSONArray().put(vehicleJson()))
            .put("usageEntries", JSONArray())
            .put("maintenanceEntries", JSONArray().put(maintenanceJson(if (withV7) "Engine oil 3.5 L" else null)))
        if (withV7) data.put("maintenanceSchedules", JSONArray().put(scheduleJson()))
        return JSONObject()
            .put("format", BackupManager.FORMAT)
            .put("version", version)
            .put("data", data)
            .toString()
    }

    @Test
    fun `v7 backup round trips parts and schedules`() {
        val parsed = BackupManager.parse(json(7, withV7 = true)).getOrThrow()
        assertEquals("Engine oil 3.5 L", parsed.maintenance.first().parts)
        assertEquals(1, parsed.maintenanceSchedules.size)
        val schedule = parsed.maintenanceSchedules.first()
        assertEquals("Oil Change", schedule.category)
        assertEquals(5000.0, schedule.everyKm!!, 1e-9)
        assertEquals(6, schedule.everyMonths)
        assertEquals("2026-01-10", schedule.baselineDate)
    }

    @Test
    fun `v7 export carries the same data back through buildJson`() {
        val payload = BackupManager.parse(json(7, withV7 = true)).getOrThrow()
        val rebuilt = BackupManager.buildJson(
            BackupBuildInput(
                vehicles = payload.vehicles,
                usage = payload.usage,
                maintenance = payload.maintenance,
                prices = payload.prices,
                calibration = payload.calibration,
                settings = payload.settings,
                reserveEvents = payload.reserveEvents,
                maintenanceSchedules = payload.maintenanceSchedules,
            ),
        )
        val roundTrip = BackupManager.parse(rebuilt).getOrThrow()
        assertEquals(payload.maintenance.first().parts, roundTrip.maintenance.first().parts)
        assertEquals(payload.maintenanceSchedules, roundTrip.maintenanceSchedules)
        assertEquals(BackupManager.VERSION, JSONObject(rebuilt).getInt("version"))
    }

    @Test
    fun `older backup without the new arrays still restores`() {
        val parsed = BackupManager.parse(json(6, withV7 = false)).getOrThrow()
        assertNull(parsed.maintenance.first().parts)
        assertTrue(parsed.maintenanceSchedules.isEmpty())
    }

    @Test
    fun `a schedule for a missing vehicle is rejected`() {
        val root = JSONObject(json(7, withV7 = true))
        val data = root.getJSONObject("data")
        data.getJSONArray("maintenanceSchedules").getJSONObject(0).put("vehicleId", "missing")
        val result = BackupManager.parse(root.toString())
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()!!.message!!.contains("not in the backup"))
    }

    @Test
    fun `negative schedule values are dropped rather than stored`() {
        val root = JSONObject(json(7, withV7 = true))
        root.getJSONObject("data")
            .getJSONArray("maintenanceSchedules")
            .getJSONObject(0)
            .put("everyKm", -5.0)
        val schedule = BackupManager.parse(root.toString()).getOrThrow().maintenanceSchedules.first()
        assertNull(schedule.everyKm)
    }

    @Test
    fun `maintenance schedule equality survives the round trip`() {
        val original = MaintenanceSchedule(
            vehicleId = "V1",
            category = "Oil Change",
            everyKm = 7500.0,
            everyDays = null,
            everyMonths = null,
            baselineDate = null,
            baselineOdometer = null,
            source = "user",
            updatedAt = 99L,
        )
        val rebuilt = BackupManager.parse(
            BackupManager.buildJson(
                BackupBuildInput(
                    vehicles = BackupManager.parse(json(6, withV7 = false)).getOrThrow().vehicles,
                    usage = emptyList(),
                    maintenance = emptyList(),
                    prices = emptyList(),
                    calibration = emptyList(),
                    settings = BackupManager.parse(json(6, withV7 = false)).getOrThrow().settings,
                    maintenanceSchedules = listOf(original),
                ),
            ),
        ).getOrThrow()
        assertEquals(original, rebuilt.maintenanceSchedules.first())
    }
}
