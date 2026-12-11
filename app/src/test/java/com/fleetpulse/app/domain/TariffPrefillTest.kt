package com.fleetpulse.app.domain

import com.fleetpulse.app.data.db.FILL_FULL_CHARGE
import com.fleetpulse.app.data.db.PriceEntry
import com.fleetpulse.app.data.db.SOURCE_ELECTRICITY
import com.fleetpulse.app.data.db.SettingsEntity
import com.fleetpulse.app.data.db.UsageEntry
import com.fleetpulse.app.data.db.Vehicle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/**
 * The entry screen prefills the tariff effective on the entry date. These
 * tests pin the history lookup, the override rule and the "missing stays
 * missing" rule so no price is ever invented.
 */
class TariffPrefillTest {

    private val ref = LocalDate.parse("2026-11-17")

    private val vehicle = Vehicle(
        id = "E1", name = "EV", type = "Electric Bike", energySource = SOURCE_ELECTRICITY,
        initialOdometer = 0.0, batteryCapacity = 3.0,
    )

    private fun eval(entry: UsageEntry, prices: List<PriceEntry>) = CalcEngine.evaluate(
        EngineState(
            vehicles = listOf(vehicle),
            usageEntries = listOf(entry),
            maintenanceEntries = emptyList(),
            priceHistory = prices,
            calibration = emptyList(),
            settings = SettingsEntity(),
        ),
        EvalOptions(referenceDate = ref),
    ).evaluatedUsage.single()

    @Test
    fun `existing tariff history is resolved for the entry date`() {
        val prices = listOf(
            PriceEntry("old", SOURCE_ELECTRICITY, "2026-01-01", 7.0),
            PriceEntry("new", SOURCE_ELECTRICITY, "2026-11-01", 9.0),
        )
        assertEquals(9.0, CalcEngine.getEffectivePrice(SOURCE_ELECTRICITY, "2026-11-05", prices)!!, 1e-9)
        assertEquals(7.0, CalcEngine.getEffectivePrice(SOURCE_ELECTRICITY, "2026-10-31", prices)!!, 1e-9)
    }

    @Test
    fun `missing tariff history stays empty and is never fabricated`() {
        assertNull(CalcEngine.getEffectivePrice(SOURCE_ELECTRICITY, "2026-11-05", emptyList()))
        val row = eval(
            UsageEntry("a", "2026-11-01", "E1", 0.0, FILL_FULL_CHARGE, 2.0),
            emptyList(),
        )
        assertNull(row.applicablePrice)
        assertEquals(0.0, row.totalCost, 1e-9)
        assertTrue(row.checks.any { it.contains("Missing energy price") })
    }

    @Test
    fun `an entry override wins without rewriting history`() {
        val prices = listOf(PriceEntry("hist", SOURCE_ELECTRICITY, "2026-11-01", 9.0))
        val snapshot = prices.toList()
        val row = eval(
            UsageEntry("a", "2026-11-05", "E1", 0.0, FILL_FULL_CHARGE, 2.0, unitPrice = 12.5),
            prices,
        )
        assertEquals(12.5, row.applicablePrice!!, 1e-9)
        assertEquals(25.0, row.totalCost, 1e-9)
        assertEquals(snapshot, prices)
    }

    @Test
    fun `a price entered on the log does not leak into earlier rows`() {
        val entries = listOf(
            UsageEntry("old", "2026-11-01", "E1", 0.0, FILL_FULL_CHARGE, 2.0),
            UsageEntry("new", "2026-11-10", "E1", 100.0, FILL_FULL_CHARGE, 2.0, unitPrice = 12.5),
        )
        val result = CalcEngine.evaluate(
            EngineState(
                vehicles = listOf(vehicle),
                usageEntries = entries,
                maintenanceEntries = emptyList(),
                priceHistory = listOf(PriceEntry("hist", SOURCE_ELECTRICITY, "2026-11-01", 9.0)),
                calibration = emptyList(),
                settings = SettingsEntity(),
            ),
            EvalOptions(referenceDate = ref),
        )
        val rows = result.evaluatedUsage.associateBy { it.entry.id }
        assertEquals(9.0, rows.getValue("old").applicablePrice!!, 1e-9)
        assertEquals(12.5, rows.getValue("new").applicablePrice!!, 1e-9)
    }
}
