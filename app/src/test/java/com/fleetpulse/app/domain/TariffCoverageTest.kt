package com.fleetpulse.app.domain

import com.fleetpulse.app.data.db.PriceEntry
import com.fleetpulse.app.data.db.SOURCE_CNG
import com.fleetpulse.app.data.db.SOURCE_ELECTRICITY
import com.fleetpulse.app.data.db.SOURCE_PETROL
import com.fleetpulse.app.data.db.Vehicle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tariff coverage: the tariff in force per source on a date, and the sources
 * used by active vehicles that have none. Both helpers must agree with the
 * per-entry [CalcEngine.getEffectivePrice] rule exactly.
 */
class TariffCoverageTest {

    private fun price(id: String, source: String, from: String, value: Double) =
        PriceEntry(id = id, energySource = source, effectiveFrom = from, price = value)

    private fun vehicle(id: String, source: String, archived: Boolean = false) = Vehicle(
        id = id,
        name = id,
        type = "Two-Wheeler",
        energySource = source,
        archived = archived,
    )

    @Test
    fun `current tariffs pick the latest row on or before the reference date`() {
        val prices = listOf(
            price("e1", SOURCE_ELECTRICITY, "2026-01-01", 7.0),
            price("e2", SOURCE_ELECTRICITY, "2026-10-01", 7.5),
            price("p1", SOURCE_PETROL, "2026-01-01", 94.5),
        )
        val current = CalcEngine.currentTariffs(prices, "2026-11-30")
        assertEquals(7.5, current[SOURCE_ELECTRICITY]!!.price, 0.0)
        assertEquals(94.5, current[SOURCE_PETROL]!!.price, 0.0)
    }

    @Test
    fun `future tariffs are ignored until their effective date`() {
        val prices = listOf(
            price("e1", SOURCE_ELECTRICITY, "2026-01-01", 7.0),
            price("e2", SOURCE_ELECTRICITY, "2027-01-01", 9.0),
        )
        assertEquals(7.0, CalcEngine.currentTariffs(prices, "2026-11-30")[SOURCE_ELECTRICITY]!!.price, 0.0)
        assertEquals(7.0, CalcEngine.currentTariffs(prices, "2026-12-31")[SOURCE_ELECTRICITY]!!.price, 0.0)
        assertEquals(9.0, CalcEngine.currentTariffs(prices, "2027-01-01")[SOURCE_ELECTRICITY]!!.price, 0.0)
    }

    @Test
    fun `current tariff always agrees with the per-entry effective price`() {
        val prices = listOf(
            price("e1", SOURCE_ELECTRICITY, "2026-01-01", 7.0),
            price("e2", SOURCE_ELECTRICITY, "2026-06-01", 7.2),
            price("e3", SOURCE_ELECTRICITY, "2027-01-01", 8.0),
            price("p1", SOURCE_PETROL, "2026-03-01", 94.5),
            price("p2", SOURCE_PETROL, "2026-08-01", 95.2),
        )
        listOf("2026-01-15", "2026-06-01", "2026-12-31", "2027-02-01").forEach { date ->
            val current = CalcEngine.currentTariffs(prices, date)
            listOf(SOURCE_ELECTRICITY, SOURCE_PETROL).forEach { source ->
                assertEquals(
                    "currentTariffs must mirror getEffectivePrice for $source on $date",
                    CalcEngine.getEffectivePrice(source, date, prices),
                    current[source]?.price,
                )
            }
        }
    }

    @Test
    fun `same-day rows resolve to the last one supplied, exactly like the entry engine`() {
        val prices = listOf(
            price("revised", SOURCE_ELECTRICITY, "2026-10-01", 7.5),
            price("earlier", SOURCE_ELECTRICITY, "2026-10-01", 6.9),
        )
        val current = CalcEngine.currentTariffs(prices, "2026-11-30")
        assertEquals("earlier", current[SOURCE_ELECTRICITY]!!.id)
        assertEquals(
            CalcEngine.getEffectivePrice(SOURCE_ELECTRICITY, "2026-11-30", prices)!!,
            current[SOURCE_ELECTRICITY]!!.price,
            0.0,
        )
    }

    @Test
    fun `missing sources list each uncovered active source once, sorted`() {
        val prices = listOf(
            price("e1", SOURCE_ELECTRICITY, "2026-01-01", 7.0),
        )
        val vehicles = listOf(
            vehicle("Vh2", SOURCE_ELECTRICITY),
            vehicle("Vh4", SOURCE_PETROL),
            vehicle("Vh5", SOURCE_PETROL),
            vehicle("Vh6", SOURCE_CNG),
        )
        assertEquals(
            listOf(SOURCE_CNG, SOURCE_PETROL),
            CalcEngine.missingTariffSources(vehicles, prices, "2026-11-30"),
        )
    }

    @Test
    fun `archived vehicles are excluded from the missing-tariff list`() {
        val vehicles = listOf(
            vehicle("Vh1", SOURCE_ELECTRICITY, archived = false),
            vehicle("Vh9", SOURCE_PETROL, archived = true),
        )
        assertTrue(
            CalcEngine.missingTariffSources(vehicles, emptyList(), "2026-11-30")
                .none { it == SOURCE_PETROL },
        )
    }

    @Test
    fun `a source stays covered when its only tariff took effect before the reference date`() {
        val prices = listOf(price("e1", SOURCE_ELECTRICITY, "2020-01-01", 5.0))
        val vehicles = listOf(vehicle("Vh1", SOURCE_ELECTRICITY))
        assertTrue(CalcEngine.missingTariffSources(vehicles, prices, "2026-11-30").isEmpty())
        assertEquals(
            listOf(SOURCE_ELECTRICITY),
            CalcEngine.missingTariffSources(vehicles, emptyList(), "2026-11-30"),
        )
    }
}
