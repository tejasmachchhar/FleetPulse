package com.fleetpulse.app.domain

import com.fleetpulse.app.data.db.MaintenanceEntry
import com.fleetpulse.app.data.db.MaintenanceSchedule
import com.fleetpulse.app.data.db.SOURCE_PETROL
import com.fleetpulse.app.data.db.SettingsEntity
import com.fleetpulse.app.data.db.Vehicle
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ServiceScheduleTest {

    private val today = LocalDate.parse("2026-03-01")

    private fun vehicle(raw: String? = reference()) = Vehicle(
        id = "V1",
        name = "Test Car",
        type = "Car",
        energySource = SOURCE_PETROL,
        referenceRawJson = raw,
    )

    private fun reference(
        km: Any? = 5000,
        unit: String? = "km",
        months: Int? = 6,
        oilGrade: String? = "SAE 10W-30",
        summary: String? = "5,000 km engine oil change interval",
    ): String {
        val maintenance = JSONObject()
        if (km != null) maintenance.put("service_interval_value", km)
        if (unit != null) maintenance.put("service_interval_unit", unit)
        if (months != null) maintenance.put("service_interval_months", months)
        if (oilGrade != null) maintenance.put("engine_oil_grade", oilGrade)
        if (summary != null) maintenance.put("service_schedule_summary", summary)
        return JSONObject().put("maintenance", maintenance).toString()
    }

    private fun service(
        date: String,
        odo: Double,
        category: String = "Oil Change",
    ) = MaintenanceEntry(
        id = "M-$date",
        date = date,
        vehicleId = "V1",
        odometer = odo,
        category = category,
        description = "Service",
        amount = 0.0,
    )

    @Test
    fun `reference interval derives both a distance and a time due point`() {
        val plan = ServiceSchedule.plan(
            vehicle = vehicle(),
            schedule = null,
            entries = listOf(service("2026-01-01", 1000.0)),
            currentOdometer = 3000.0,
            settings = SettingsEntity(),
            today = today,
        )
        assertTrue(plan.started)
        assertEquals("Oil Change", plan.category)
        assertEquals("Reference database", plan.intervalSource)
        assertEquals(6000.0, plan.nextDueKm!!, 1e-9)
        assertEquals(LocalDate.parse("2026-07-01"), plan.nextDueDate)
        assertEquals(3000.0, plan.kmLeft!!, 1e-9)
        assertEquals(122L, plan.daysLeft)
        assertEquals(ServiceSchedule.STATUS_OK, plan.status)
    }

    @Test
    fun `distance past the threshold is overdue and close is due soon`() {
        val dueSoon = ServiceSchedule.plan(
            vehicle = vehicle(),
            schedule = null,
            entries = listOf(service("2026-01-01", 1000.0)),
            currentOdometer = 5850.0,
            settings = SettingsEntity(warnKm = 200, warnDays = 14),
            today = today,
        )
        assertEquals(ServiceSchedule.STATUS_DUE_SOON, dueSoon.status)

        val overdue = ServiceSchedule.plan(
            vehicle = vehicle(),
            schedule = null,
            entries = listOf(service("2026-01-01", 1000.0)),
            currentOdometer = 6500.0,
            settings = SettingsEntity(),
            today = today,
        )
        assertEquals(ServiceSchedule.STATUS_OVERDUE, overdue.status)
        assertEquals(-500.0, overdue.kmLeft!!, 1e-9)
    }

    @Test
    fun `time-only interval does not invent a km reminder`() {
        val raw = JSONObject()
            .put(
                "maintenance",
                JSONObject()
                    .put("service_interval_months", 12)
                    .put("service_schedule_summary", "Annual inspection"),
            )
            .toString()
        val plan = ServiceSchedule.plan(
            vehicle = vehicle(raw),
            schedule = null,
            entries = listOf(service("2025-03-01", 9000.0, category = "Routine service")),
            currentOdometer = 9000.0,
            settings = SettingsEntity(),
            today = today,
        )
        assertEquals(LocalDate.parse("2026-03-01"), plan.nextDueDate)
        assertNull(plan.nextDueKm)
        assertTrue(plan.daysLeft != null && plan.daysLeft!! <= 0)
    }

    @Test
    fun `missing reference interval explains itself instead of guessing`() {
        val plan = ServiceSchedule.plan(
            vehicle = vehicle(JSONObject().put("maintenance", JSONObject()).toString()),
            schedule = null,
            entries = emptyList(),
            currentOdometer = 5000.0,
            settings = SettingsEntity(),
            today = today,
        )
        assertFalse(plan.started)
        assertNull(plan.nextDueDate)
        assertNull(plan.nextDueKm)
        assertTrue(plan.unavailableReason!!.contains("no service interval"))
    }

    @Test
    fun `interval without any baseline is not started`() {
        val plan = ServiceSchedule.plan(
            vehicle = vehicle(),
            schedule = null,
            entries = emptyList(),
            currentOdometer = 1000.0,
            settings = SettingsEntity(),
            today = today,
        )
        assertFalse(plan.started)
        assertNull(plan.nextDueKm)
        assertTrue(plan.unavailableReason!!.contains("No service odometer"))
    }

    @Test
    fun `user schedule overrides the reference interval and can clear time`() {
        val schedule = MaintenanceSchedule(
            vehicleId = "V1",
            category = "Oil Change",
            everyKm = 10_000.0,
            everyMonths = null,
            baselineDate = "2026-02-01",
            baselineOdometer = 2000.0,
        )
        val plan = ServiceSchedule.plan(
            vehicle = vehicle(),
            schedule = schedule,
            entries = emptyList(),
            currentOdometer = 4000.0,
            settings = SettingsEntity(),
            today = today,
        )
        assertEquals(12_000.0, plan.nextDueKm!!, 1e-9)
        assertNull(plan.nextDueDate)
        assertEquals("Your interval", plan.intervalSource)
        assertTrue(plan.isUserSchedule)
    }

    @Test
    fun `day interval uses calendar days`() {
        val schedule = MaintenanceSchedule(
            vehicleId = "V1",
            category = "Oil Change",
            everyDays = 30,
            baselineDate = "2026-02-01",
        )
        val plan = ServiceSchedule.plan(
            vehicle = vehicle(JSONObject().put("maintenance", JSONObject()).toString()),
            schedule = schedule,
            entries = emptyList(),
            currentOdometer = null,
            settings = SettingsEntity(),
            today = today,
        )
        assertEquals(LocalDate.parse("2026-03-03"), plan.nextDueDate)
        assertEquals(2L, plan.daysLeft)
    }

    @Test
    fun `hours interval tracks operating hours`() {
        val raw = JSONObject()
            .put(
                "maintenance",
                JSONObject()
                    .put("service_interval_value", 250)
                    .put("service_interval_unit", "hours"),
            )
            .toString()
        val plan = ServiceSchedule.plan(
            vehicle = vehicle(raw),
            schedule = null,
            entries = listOf(service("2026-01-01", 100.0, category = "Routine service")),
            currentOdometer = 100.0,
            currentHours = 300.0,
            settings = SettingsEntity(),
            today = today,
        )
        assertEquals(350.0, plan.nextDueHours!!, 1e-9)
        assertEquals(50.0, plan.hoursLeft!!, 1e-9)
        assertNull(plan.nextDueKm)
    }

    @Test
    fun `an unknown interval unit is never treated as kilometres`() {
        val raw = reference(km = 5000, unit = "parsecs", months = null, summary = null)
        val interval = ReferenceSpecs.interval(vehicle(raw))
        assertNull(interval)
    }

    @Test
    fun `next after completion mirrors the interval`() {
        val plan = ServiceSchedule.plan(
            vehicle = vehicle(),
            schedule = null,
            entries = listOf(service("2026-01-01", 1000.0)),
            currentOdometer = 3000.0,
            settings = SettingsEntity(),
            today = today,
        )
        val next = plan.nextAfter(LocalDate.parse("2026-03-10"), 3000.0, null)
        assertEquals(8000.0, next.odometerKm!!, 1e-9)
        assertEquals(LocalDate.parse("2026-09-10"), next.date)
    }
}
