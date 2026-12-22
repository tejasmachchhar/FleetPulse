package com.fleetpulse.app.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QuickEntryDialTest {

    @Test
    fun `last used action is primary and closest to the thumb`() {
        val items = quickEntryDialItems(
            lastEntryMode = "ride_only",
            hasActiveVehicle = true,
            hasElectricVehicle = true,
            hasFuelVehicle = true,
        )

        assertEquals(4, items.size)
        assertEquals(QuickEntryKind.RIDE_ONLY, items.last().kind)
        assertTrue(items.last().isPrimary)
        assertTrue(items.last().isLastUsed)
        assertEquals(1, items.count { it.isPrimary })
        assertTrue(items.dropLast(1).none { it.isPrimary })
    }

    @Test
    fun `unavailable last used action falls back to first available primary`() {
        val items = quickEntryDialItems(
            lastEntryMode = "ev_charge",
            hasActiveVehicle = true,
            hasElectricVehicle = false,
            hasFuelVehicle = true,
        )

        val ev = items.first { it.kind == QuickEntryKind.EV_CHARGE }
        assertFalse(ev.enabled)
        assertFalse(ev.isPrimary)
        assertFalse(ev.isLastUsed)

        val primary = items.last()
        assertEquals(QuickEntryKind.PETROL_FILL, primary.kind)
        assertTrue(primary.enabled)
        assertTrue(primary.isPrimary)
        assertFalse(primary.isLastUsed)
    }

    @Test
    fun `all four actions stay visible with unavailable energy types disabled`() {
        val items = quickEntryDialItems(
            lastEntryMode = "quick",
            hasActiveVehicle = true,
            hasElectricVehicle = false,
            hasFuelVehicle = false,
        )

        assertEquals(4, items.size)
        assertEquals(
            setOf(
                QuickEntryKind.EV_CHARGE,
                QuickEntryKind.PETROL_FILL,
                QuickEntryKind.RIDE_ONLY,
                QuickEntryKind.MAINTENANCE,
            ),
            items.map { it.kind }.toSet(),
        )
        assertFalse(items.first { it.kind == QuickEntryKind.EV_CHARGE }.enabled)
        assertFalse(items.first { it.kind == QuickEntryKind.PETROL_FILL }.enabled)
        assertTrue(items.first { it.kind == QuickEntryKind.RIDE_ONLY }.enabled)
        assertTrue(items.first { it.kind == QuickEntryKind.MAINTENANCE }.enabled)
        assertEquals(QuickEntryKind.RIDE_ONLY, items.last().kind)
        assertTrue(items.last().isPrimary)
    }

    @Test
    fun `maintenance can be the remembered primary action`() {
        val items = quickEntryDialItems(
            lastEntryMode = "maintenance",
            hasActiveVehicle = true,
            hasElectricVehicle = true,
            hasFuelVehicle = false,
        )

        val primary = items.last()
        assertEquals(QuickEntryKind.MAINTENANCE, primary.kind)
        assertTrue(primary.isPrimary)
        assertTrue(primary.isLastUsed)
        assertTrue(primary.enabled)
    }

    @Test
    fun `empty fleet shows only the add vehicle fallback`() {
        val items = quickEntryDialItems(
            lastEntryMode = "ev_charge",
            hasActiveVehicle = false,
            hasElectricVehicle = false,
            hasFuelVehicle = false,
        )

        assertEquals(1, items.size)
        assertEquals(QuickEntryKind.ADD_VEHICLE, items.single().kind)
        assertTrue(items.single().enabled)
        assertTrue(items.single().isPrimary)
    }
}
