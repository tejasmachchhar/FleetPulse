package com.fleetpulse.app.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The trip-estimate chip row must keep the saved selection when revisitng the
 * screen, fall back to the first eligible vehicle when the saved vehicle is no
 * longer active, and only show the multi-vehicle overflow cue when needed.
 */
class TripVehicleChipsTest {

    @Test
    fun `saved eligible selection keeps its chip index`() {
        val ids = listOf("v1", "v2", "v3", "v4", "v5")
        assertEquals(0, tripVehicleChipIndex(ids, "v1"))
        assertEquals(2, tripVehicleChipIndex(ids, "v3"))
        assertEquals(4, tripVehicleChipIndex(ids, "v5"))
    }

    @Test
    fun `stale or blank selection falls back to the first eligible chip`() {
        val ids = listOf("v1", "v2", "v3")
        assertEquals(0, tripVehicleChipIndex(ids, "archived-id"))
        assertEquals(0, tripVehicleChipIndex(ids, null))
        assertEquals(0, tripVehicleChipIndex(ids, ""))
    }

    @Test
    fun `no eligible vehicles yields no selected index`() {
        assertEquals(-1, tripVehicleChipIndex(emptyList(), "v1"))
        assertEquals(-1, tripVehicleChipIndex(emptyList(), null))
    }

    @Test
    fun `overflow summary appears only when there is more than one vehicle`() {
        assertNull(tripVehicleOverflowSummary(0))
        assertNull(tripVehicleOverflowSummary(1))
        assertEquals("2 vehicles · swipe to switch", tripVehicleOverflowSummary(2))
        assertEquals("12 vehicles · swipe to switch", tripVehicleOverflowSummary(12))
    }
}
