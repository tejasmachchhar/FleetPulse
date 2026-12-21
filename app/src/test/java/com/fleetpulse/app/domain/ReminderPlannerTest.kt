package com.fleetpulse.app.domain

import com.fleetpulse.app.data.db.MaintenanceEntry
import com.fleetpulse.app.data.db.SOURCE_PETROL
import com.fleetpulse.app.data.db.Vehicle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ReminderPlannerTest {

    private fun vehicle(id: String = "V1", archived: Boolean = false) = Vehicle(
        id = id,
        name = "Car $id",
        type = "Car",
        energySource = SOURCE_PETROL,
        archived = archived,
    )

    private fun entry(id: String = "M1", category: String = "Oil Change") = MaintenanceEntry(
        id = id,
        date = "2026-01-01",
        vehicleId = "V1",
        odometer = 1000.0,
        category = category,
        description = "Service",
        amount = 0.0,
        nextDueDate = "2026-03-01",
        nextDueKm = 6000.0,
    )

    private fun manual(
        status: String = "Overdue",
        category: String = "Oil Change",
        daysLeft: Long? = -5,
        kmLeft: Double? = -100.0,
    ) = EvaluatedMaintenance(
        entry = entry(category = category),
        vehicleName = "Car V1",
        currentOdo = 6100.0,
        daysLeft = daysLeft,
        kmLeft = kmLeft,
        status = status,
        pending = true,
    )

    private fun plan(
        vehicleId: String = "V1",
        category: String = "Oil Change",
        status: String = "Overdue",
        started: Boolean = true,
    ) = ServiceSchedule.Plan(
        vehicleId = vehicleId,
        vehicleName = "Car $vehicleId",
        category = category,
        interval = ServiceInterval(everyKm = 5000.0, everyMonths = 6),
        intervalSource = "Reference database",
        baselineDate = LocalDate.parse("2026-01-01"),
        baselineOdometer = 1000.0,
        nextDueDate = LocalDate.parse("2026-07-01"),
        nextDueKm = 6000.0,
        nextDueHours = null,
        daysLeft = 120,
        kmLeft = -100.0,
        hoursLeft = null,
        status = status,
        started = started,
        unavailableReason = null,
        isUserSchedule = false,
    )

    @Test
    fun `manual pending reminders are included with a stable key`() {
        val reminders = MaintenanceReminderPlanner.plan(
            vehicles = listOf(vehicle()),
            evaluatedMaintenance = listOf(manual()),
            plans = emptyMap(),
        )
        assertEquals(1, reminders.size)
        assertEquals("manual:M1", reminders.first().key)
        assertEquals("Overdue", reminders.first().status)
    }

    @Test
    fun `derived reminder is suppressed when a manual reminder covers the job`() {
        val reminders = MaintenanceReminderPlanner.plan(
            vehicles = listOf(vehicle()),
            evaluatedMaintenance = listOf(manual()),
            plans = mapOf("V1" to plan()),
        )
        assertEquals(1, reminders.size)
        assertEquals(MaintenanceReminderPlanner.KIND_MANUAL, reminders.first().kind)
    }

    @Test
    fun `derived reminder survives when the manual reminder is another category`() {
        val reminders = MaintenanceReminderPlanner.plan(
            vehicles = listOf(vehicle()),
            evaluatedMaintenance = listOf(manual(category = "Tyres")),
            plans = mapOf("V1" to plan(category = "Oil Change")),
        )
        assertEquals(2, reminders.size)
        assertTrue(reminders.any { it.kind == MaintenanceReminderPlanner.KIND_SCHEDULE })
    }

    @Test
    fun `archived vehicles and OK schedules never notify`() {
        val archived = MaintenanceReminderPlanner.plan(
            vehicles = listOf(vehicle(archived = true)),
            evaluatedMaintenance = listOf(manual()),
            plans = mapOf("V1" to plan()),
        )
        assertTrue(archived.isEmpty())

        val ok = MaintenanceReminderPlanner.plan(
            vehicles = listOf(vehicle()),
            evaluatedMaintenance = emptyList(),
            plans = mapOf("V1" to plan(status = "OK")),
        )
        assertTrue(ok.isEmpty())
    }

    @Test
    fun `same signature is not notified twice and a resolved key is cancelled`() {
        val reminder = MaintenanceReminderPlanner.plan(
            vehicles = listOf(vehicle()),
            evaluatedMaintenance = listOf(manual()),
            plans = emptyMap(),
        ).first()

        val first = MaintenanceReminderPlanner.dispatch(listOf(reminder), emptyMap())
        assertEquals(1, first.toNotify.size)
        assertTrue(first.toCancel.isEmpty())

        val second = MaintenanceReminderPlanner.dispatch(
            listOf(reminder),
            first.signatures,
        )
        assertTrue(second.toNotify.isEmpty())
        assertEquals(1, second.unchanged.size)

        val resolved = MaintenanceReminderPlanner.dispatch(emptyList(), second.signatures)
        assertEquals(listOf("manual:M1"), resolved.toCancel)
        assertTrue(resolved.signatures.isEmpty())
    }

    @Test
    fun `day counter changes do not create a new notification`() {
        val reminder = MaintenanceReminderPlanner.plan(
            vehicles = listOf(vehicle()),
            evaluatedMaintenance = listOf(manual(daysLeft = -1, kmLeft = -10.0)),
            plans = emptyMap(),
        ).first()
        val later = MaintenanceReminderPlanner.plan(
            vehicles = listOf(vehicle()),
            evaluatedMaintenance = listOf(manual(daysLeft = -9, kmLeft = -10.0)),
            plans = emptyMap(),
        ).first()
        assertEquals(reminder.signature, later.signature)
    }

    @Test
    fun `a status change produces a new signature`() {
        val overdue = MaintenanceReminderPlanner.plan(
            vehicles = listOf(vehicle()),
            evaluatedMaintenance = listOf(manual(status = "Overdue")),
            plans = emptyMap(),
        ).first()
        val dueSoon = MaintenanceReminderPlanner.plan(
            vehicles = listOf(vehicle()),
            evaluatedMaintenance = listOf(manual(status = "Due Soon")),
            plans = emptyMap(),
        ).first()
        assertFalse(overdue.signature == dueSoon.signature)
    }

    @Test
    fun `signature encoding round trips keys containing separators`() {
        val encoded = MaintenanceReminderPlanner.encodeSignatures(
            mapOf("schedule:V1" to "Overdue|2026-01-01|6000"),
        )
        assertEquals(
            mapOf("schedule:V1" to "Overdue|2026-01-01|6000"),
            MaintenanceReminderPlanner.decodeSignatures(encoded),
        )
    }
}
