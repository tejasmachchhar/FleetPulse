package com.fleetpulse.app.domain

import com.fleetpulse.app.data.db.PriceEntry
import com.fleetpulse.app.data.db.SOURCE_ELECTRICITY
import com.fleetpulse.app.data.db.SOURCE_PETROL
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EntryDefaultsTest {

    private fun price(
        id: String,
        source: String,
        from: String,
        value: Double,
    ) = PriceEntry(id = id, energySource = source, effectiveFrom = from, price = value)

    // Vehicle fallback --------------------------------------------------

    @Test
    fun `explicit preset wins over every remembered vehicle`() {
        val chosen = EntryDefaults.chooseVehicleId(
            presetVehicleId = "v3",
            lastVehicleId = "v2",
            filterVehicleId = "v1",
            allowedVehicleIds = listOf("v1", "v2", "v3"),
        )
        assertEquals("v3", chosen)
    }

    @Test
    fun `last saved vehicle is used when there is no preset`() {
        val chosen = EntryDefaults.chooseVehicleId(
            presetVehicleId = null,
            lastVehicleId = "v2",
            filterVehicleId = "v1",
            allowedVehicleIds = listOf("v1", "v2", "v3"),
        )
        assertEquals("v2", chosen)
    }

    @Test
    fun `filter vehicle is used when nothing was saved yet`() {
        val chosen = EntryDefaults.chooseVehicleId(
            presetVehicleId = null,
            lastVehicleId = "",
            filterVehicleId = "v1",
            allowedVehicleIds = listOf("v1", "v2"),
        )
        assertEquals("v1", chosen)
    }

    @Test
    fun `stale or disallowed ids fall back to the first allowed vehicle`() {
        val chosen = EntryDefaults.chooseVehicleId(
            presetVehicleId = "deleted",
            lastVehicleId = "archived",
            filterVehicleId = "ALL",
            allowedVehicleIds = listOf("v2", "v3"),
        )
        assertEquals("v2", chosen)
    }

    @Test
    fun `empty allowed list has no selection`() {
        assertNull(
            EntryDefaults.chooseVehicleId(
                presetVehicleId = "v1",
                lastVehicleId = "v1",
                filterVehicleId = "v1",
                allowedVehicleIds = emptyList(),
            ),
        )
    }

    // Tariff write-back -------------------------------------------------

    @Test
    fun `no price means no tariff write`() {
        assertNull(EntryDefaults.tariffWrite(null, "2026-05-01", SOURCE_ELECTRICITY, emptyList()))
        assertNull(EntryDefaults.tariffWrite(0.0, "2026-05-01", SOURCE_ELECTRICITY, emptyList()))
        assertNull(EntryDefaults.tariffWrite(-4.0, "2026-05-01", SOURCE_ELECTRICITY, emptyList()))
    }

    @Test
    fun `a new price for a date inserts a row when an older tariff is in force`() {
        val history = listOf(price("p1", SOURCE_ELECTRICITY, "2026-01-01", 8.0))
        val write = EntryDefaults.tariffWrite(9.5, "2026-05-01", SOURCE_ELECTRICITY, history)
        assertTrue(write is EntryDefaults.TariffWrite.Insert)
        assertEquals(9.5, (write as EntryDefaults.TariffWrite.Insert).price, 0.0001)
    }

    @Test
    fun `typing the price already in force is a no-op`() {
        val history = listOf(price("p1", SOURCE_ELECTRICITY, "2026-01-01", 8.0))
        assertNull(EntryDefaults.tariffWrite(8.0, "2026-05-01", SOURCE_ELECTRICITY, history))
    }

    @Test
    fun `a row already on the entry date is corrected instead of duplicated`() {
        val history = listOf(price("p1", SOURCE_ELECTRICITY, "2026-05-01", 8.0))
        val write = EntryDefaults.tariffWrite(9.0, "2026-05-01", SOURCE_ELECTRICITY, history)
        assertTrue(write is EntryDefaults.TariffWrite.Update)
        write as EntryDefaults.TariffWrite.Update
        assertEquals("p1", write.existing.id)
        assertEquals(9.0, write.price, 0.0001)
    }

    @Test
    fun `same date with the same price is a no-op`() {
        val history = listOf(price("p1", SOURCE_ELECTRICITY, "2026-05-01", 8.0))
        assertNull(EntryDefaults.tariffWrite(8.0, "2026-05-01", SOURCE_ELECTRICITY, history))
    }

    @Test
    fun `another source on the same date never affects the tariff`() {
        val history = listOf(price("petrol", SOURCE_PETROL, "2026-05-01", 105.0))
        val write = EntryDefaults.tariffWrite(9.0, "2026-05-01", SOURCE_ELECTRICITY, history)
        assertTrue(write is EntryDefaults.TariffWrite.Insert)
    }

    @Test
    fun `later rows are ignored when deciding the price for an earlier date`() {
        val history = listOf(price("p1", SOURCE_ELECTRICITY, "2026-06-01", 10.0))
        val write = EntryDefaults.tariffWrite(8.0, "2026-05-01", SOURCE_ELECTRICITY, history)
        assertTrue(write is EntryDefaults.TariffWrite.Insert)
    }

    @Test
    fun `sub-paisa differences count as the same price`() {
        val history = listOf(price("p1", SOURCE_ELECTRICITY, "2026-01-01", 8.0))
        assertNull(EntryDefaults.tariffWrite(8.004, "2026-05-01", SOURCE_ELECTRICITY, history))
    }
}
