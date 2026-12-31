package com.fleetpulse.app.domain

import com.fleetpulse.app.data.db.FILL_FULL_CHARGE
import com.fleetpulse.app.data.db.FILL_FULL_TANK
import com.fleetpulse.app.data.db.FILL_PARTIAL_CHARGE
import com.fleetpulse.app.data.db.FILL_RIDE_ONLY
import com.fleetpulse.app.data.db.PriceEntry
import com.fleetpulse.app.data.db.SOURCE_ELECTRICITY
import com.fleetpulse.app.data.db.SOURCE_PETROL
import com.fleetpulse.app.data.db.SettingsEntity
import com.fleetpulse.app.data.db.UsageEntry
import com.fleetpulse.app.data.db.Vehicle
import com.fleetpulse.app.data.prefs.AppPreferencesState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class HistoryAnalyticsTest {

    private val sampleRef = LocalDate.parse("2026-11-17")
    private val sample = SampleData.demoState()
    private val sampleEval = CalcEngine.evaluate(sample, EvalOptions(referenceDate = sampleRef))

    private fun computeSample(
        vehicleId: String,
        range: AnalyticsDateRange = AnalyticsDateRange.ALL_TIME,
        eval: EvalResult = sampleEval,
        state: EngineState = sample,
    ): HistoryAnalytics =
        HistoryAnalyticsEngine.compute(
            state = state,
            evaluation = eval,
            vehicleId = vehicleId,
            range = range,
            referenceDate = sampleRef,
        )!!

    private fun evState(entries: List<UsageEntry>): EngineState = EngineState(
        vehicles = listOf(
            Vehicle(
                id = "E1",
                name = "Test EV",
                type = "Electric Bike",
                energySource = SOURCE_ELECTRICITY,
                initialOdometer = 0.0,
                batteryCapacity = 2.0,
                color = "#0EA5E9",
            ),
        ),
        usageEntries = entries,
        maintenanceEntries = emptyList(),
        priceHistory = listOf(
            PriceEntry(id = "p1", energySource = SOURCE_ELECTRICITY, effectiveFrom = "2026-01-01", price = 10.0),
        ),
        calibration = emptyList(),
        settings = SettingsEntity(
            chargerEfficiency = 100.0,
            maxPlausibleDistance = 1000.0,
            excludeImplausible = false,
            evPlausibleMin = 0.5,
            evPlausibleMax = 100.0,
        ),
    )

    // EV summary & integrity -------------------------------------------

    @Test
    fun `sample EV analytics separates measured energy, allocated consumption and missing timestamps`() {
        val analytics = computeSample("Vh1")

        assertEquals(3, analytics.summary.additionSessions)
        assertEquals(0, analytics.summary.usageSessions)
        assertEquals(0, analytics.summary.incompleteSessions)
        assertTrue(analytics.summary.totalAdded > 0.0)
        assertTrue(analytics.summary.totalEnergyConsumed != null)
        assertTrue(analytics.summary.totalEnergyConsumed!! > 0.0)

        val validStretchEnergy = sampleEval.evaluatedUsage
            .filter { it.entry.vehicleId == "Vh1" && it.isValidForAverage }
            .sumOf { it.stretchEnergy ?: 0.0 }
        assertEquals(validStretchEnergy, analytics.summary.totalEnergyConsumed!!, 0.0001)

        val expectedCycles = analytics.summary.totalAdded *
            (sample.settings.chargerEfficiency / 100.0) / 3.12
        assertEquals(expectedCycles, analytics.summary.equivalentFullCycles!!, 0.0001)
        assertNotNull(analytics.summary.batteryHealth)
        assertTrue(analytics.dailyPoints.any { it.isNoDataDay })
        assertTrue(analytics.dailyPoints.any { it.added != null })

        // Sample timestamps are tiny placeholder markers, so they must not
        // appear as real 1970 clock times.
        assertTrue(analytics.sessions.isNotEmpty())
        analytics.sessions.forEach { assertNull(it.recordedAtMillis) }
        // No fabricated power/temperature/duration fields exist in the model.
        assertTrue(analytics.sessions.all { it.energyAdded != null || it.fillType == FILL_RIDE_ONLY })
    }

    @Test
    fun `duplicate evaluated rows are counted once and history is not mutated`() {
        val before = sample
        val duplicatedEval = sampleEval.copy(
            evaluatedUsage = sampleEval.evaluatedUsage +
                sampleEval.evaluatedUsage.filter { it.entry.vehicleId == "Vh1" },
        )
        val analytics = computeSample("Vh1", eval = duplicatedEval, state = sample)

        assertEquals(3, analytics.summary.additionSessions)
        assertEquals(3, analytics.sessions.size)
        assertEquals(sample, before)
    }

    @Test
    fun `range filters apply to sessions and chart window inclusive bounds`() {
        val tenDays = computeSample("Vh4", AnalyticsDateRange.LAST_10_DAYS)
        assertEquals(1, tenDays.summary.additionSessions)
        assertEquals(11.5, tenDays.summary.totalAdded, 0.0001)
        assertEquals(1, tenDays.sessions.size)
        assertEquals(10, tenDays.dailyPoints.size)
        assertEquals("2026-11-08", tenDays.bounds.filterStart)
        assertEquals("2026-11-17", tenDays.bounds.filterEnd)

        val thirtyDays = computeSample("Vh4", AnalyticsDateRange.LAST_30_DAYS)
        assertEquals(3, thirtyDays.summary.additionSessions)
        assertEquals(43.0, thirtyDays.summary.totalAdded, 0.0001)
        assertEquals(3, thirtyDays.sessions.count { it.kind == AnalyticsSessionKind.ADDITION })
    }

    // ICE summary, intervals and partials ---------------------------------

    @Test
    fun `sample ICE analytics accumulates partial refill into verified interval without treating it as consumed same day`() {
        val analytics = computeSample("Vh4")

        assertEquals(4, analytics.summary.additionSessions)
        assertEquals(0, analytics.summary.usageSessions)
        assertEquals(85.0, analytics.summary.totalAdded, 0.0001)
        assertEquals(85.0, analytics.summary.addedMeasured, 0.0001)
        assertEquals(0.0, analytics.summary.addedEstimated, 0.0001)
        assertEquals(43.0, analytics.summary.totalEnergyConsumed!!, 0.0001)
        assertTrue(analytics.summary.totalSpend > 0.0)

        val validStretches = sampleEval.evaluatedUsage
            .filter { it.entry.vehicleId == "Vh4" && it.isValidForAverage }
        val expectedEff = validStretches.sumOf { it.stretchDistance ?: 0.0 } /
            validStretches.sumOf { it.stretchEnergy ?: 0.0 }
        assertEquals(expectedEff, analytics.summary.verifiedEfficiency!!, 0.0001)
        assertEquals(expectedEff, analytics.summary.efficiencyUsed!!, 0.0001)

        val partialDay = analytics.dailyPoints.first { it.date == "2026-11-03" }
        assertEquals(10.0, partialDay.added!!, 0.0001)
        assertNotNull(partialDay.consumed)
        // Added 10 L that day, but the interval's fuel is allocated by distance,
        // so same-day consumption is not the added quantity.
        assertTrue(partialDay.consumed!! < 10.0)
        assertEquals(0.0, analytics.summary.openIntervalAdded, 0.0001)
        assertTrue(analytics.summary.batteryHealth == null)
        assertNull(analytics.summary.equivalentFullCycles)
    }

    @Test
    fun `ICE provisional efficiency is labelled when no verified stretch exists`() {
        val state = EngineState(
            vehicles = listOf(
                Vehicle(
                    id = "P1",
                    name = "Single fill",
                    type = "Bike",
                    energySource = SOURCE_PETROL,
                    initialOdometer = 1000.0,
                    tankCapacity = 10.0,
                ),
            ),
            usageEntries = listOf(
                UsageEntry(
                    id = "p1",
                    date = "2026-12-01",
                    vehicleId = "P1",
                    odometer = 1120.0,
                    fillType = FILL_FULL_TANK,
                    energyAdded = 4.0,
                ),
            ),
            maintenanceEntries = emptyList(),
            priceHistory = listOf(
                PriceEntry(id = "pp", energySource = SOURCE_PETROL, effectiveFrom = "2026-01-01", price = 100.0),
            ),
            calibration = emptyList(),
            settings = SettingsEntity(),
        )
        val eval = CalcEngine.evaluate(state, EvalOptions(referenceDate = LocalDate.parse("2026-12-02")))
        val analytics = HistoryAnalyticsEngine.compute(
            state,
            eval,
            "P1",
            AnalyticsDateRange.ALL_TIME,
            LocalDate.parse("2026-12-02"),
        )!!
        assertNull(analytics.summary.verifiedEfficiency)
        assertEquals("Provisional", analytics.summary.efficiencyBasis)
        assertEquals(120.0 / 4.0, analytics.summary.provisionalEfficiency!!, 0.0001)
        assertNull(analytics.summary.totalEnergyConsumed)
        assertFalse(analytics.summary.hasConsumptionData)
    }

    // Equivalent full cycles & open interval ------------------------------

    @Test
    fun `partial charges contribute proportionally to equivalent cycles and open interval is not consumed`() {
        val state = evState(
            listOf(
                UsageEntry(
                    id = "e1",
                    date = "2026-12-01",
                    vehicleId = "E1",
                    odometer = 100.0,
                    fillType = FILL_FULL_CHARGE,
                    energyAdded = 1.0,
                ),
                UsageEntry(
                    id = "e2",
                    date = "2026-12-02",
                    vehicleId = "E1",
                    odometer = 120.0,
                    fillType = FILL_PARTIAL_CHARGE,
                    energyAdded = 0.5,
                ),
                UsageEntry(
                    id = "e3",
                    date = "2026-12-03",
                    vehicleId = "E1",
                    odometer = 160.0,
                    fillType = FILL_PARTIAL_CHARGE,
                    energyAdded = 0.5,
                ),
                UsageEntry(
                    id = "e4",
                    date = "2026-12-04",
                    vehicleId = "E1",
                    odometer = 200.0,
                    fillType = FILL_FULL_CHARGE,
                    energyAdded = 1.0,
                ),
                UsageEntry(
                    id = "e5",
                    date = "2026-12-05",
                    vehicleId = "E1",
                    odometer = 230.0,
                    fillType = FILL_PARTIAL_CHARGE,
                    energyAdded = 0.25,
                    createdAt = 1_700_000_000_000L,
                ),
            ),
        )
        val ref = LocalDate.parse("2026-12-05")
        val eval = CalcEngine.evaluate(state, EvalOptions(referenceDate = ref))
        val analytics = HistoryAnalyticsEngine.compute(
            state,
            eval,
            "E1",
            AnalyticsDateRange.ALL_TIME,
            ref,
        )!!

        assertEquals(5, analytics.summary.additionSessions)
        assertEquals(3.25, analytics.summary.totalAdded, 0.0001)
        assertEquals(2.0, analytics.summary.totalEnergyConsumed!!, 0.0001)
        // Equivalent cycles = 3.25 kWh ÷ 2.0 kWh capacity at 100% efficiency,
        // not one cycle per partial-charge session.
        assertEquals(1.625, analytics.summary.equivalentFullCycles!!, 0.0001)
        assertEquals(0.25, analytics.summary.openIntervalAdded, 0.0001)
        assertEquals("2026-12-04", analytics.summary.openIntervalStartDate)

        val dec2 = analytics.dailyPoints.first { it.date == "2026-12-02" }
        val dec3 = analytics.dailyPoints.first { it.date == "2026-12-03" }
        val dec4 = analytics.dailyPoints.first { it.date == "2026-12-04" }
        val dec5 = analytics.dailyPoints.first { it.date == "2026-12-05" }
        assertEquals(0.4, dec2.consumed!!, 0.0001)
        assertEquals(0.8, dec3.consumed!!, 0.0001)
        assertEquals(0.8, dec4.consumed!!, 0.0001)
        assertNull(dec5.consumed)
        assertEquals(0.25, dec5.added!!, 0.0001)
        // The open-interval partial is not treated as same-day consumption.
        assertTrue(dec5.consumed != dec5.added)

        val last = analytics.sessions.first { it.id == "e5" }
        assertEquals(1_700_000_000_000L, last.recordedAtMillis)
        assertNotNull(last.effectivePrice)
    }

    // Incomplete sessions & missing values --------------------------------

    @Test
    fun `incomplete entries are visible but excluded from totals and preserve missing values`() {
        val state = evState(
            listOf(
                UsageEntry(
                    id = "bad",
                    date = "2026-12-01",
                    vehicleId = "E1",
                    odometer = 100.0,
                    fillType = FILL_FULL_CHARGE,
                    energyAdded = null,
                    createdAt = 0L,
                ),
                UsageEntry(
                    id = "ride",
                    date = "2026-12-02",
                    vehicleId = "E1",
                    odometer = 120.0,
                    fillType = FILL_RIDE_ONLY,
                    energyAdded = null,
                ),
            ),
        )
        val ref = LocalDate.parse("2026-12-02")
        val eval = CalcEngine.evaluate(state, EvalOptions(referenceDate = ref))
        val analytics = HistoryAnalyticsEngine.compute(
            state,
            eval,
            "E1",
            AnalyticsDateRange.ALL_TIME,
            ref,
        )!!

        assertEquals(0, analytics.summary.additionSessions)
        assertEquals(1, analytics.summary.usageSessions)
        assertEquals(1, analytics.summary.incompleteSessions)
        assertEquals(0.0, analytics.summary.totalAdded, 0.0001)
        assertNull(analytics.summary.totalEnergyConsumed)

        val bad = analytics.sessions.first { it.id == "bad" }
        assertTrue(bad.incomplete)
        assertNull(bad.energyAdded)
        assertNull(bad.recordedAtMillis)
        assertNull(bad.socBeforePct)
        // A full charge is 100% by definition in the existing engine; the
        // missing before-side SoC and energy remain null and the row stays
        // marked incomplete instead of being silently repaired.
        assertEquals(100.0, bad.socAfterPct!!, 0.0001)
        assertTrue(bad.errors.isNotEmpty())

        val dec1 = analytics.dailyPoints.first { it.date == "2026-12-01" }
        assertTrue(dec1.hasIncomplete)
        assertFalse(dec1.isNoDataDay)
        assertNull(dec1.added)
        val dec2 = analytics.dailyPoints.first { it.date == "2026-12-02" }
        assertTrue(dec2.hasUsage)
        assertFalse(dec2.isNoDataDay)
    }

    // Session-type display filters & field prefs ---------------------------

    @Test
    fun `session type filters separate additions from usage without duplicates`() {
        val analytics = computeSample("Vh4")
        val additions = HistoryAnalyticsEngine.visibleSessions(analytics.sessions, true, false)
        val usage = HistoryAnalyticsEngine.visibleSessions(analytics.sessions, false, true)
        val none = HistoryAnalyticsEngine.visibleSessions(analytics.sessions, false, false)
        val both = HistoryAnalyticsEngine.visibleSessions(analytics.sessions, true, true)

        assertEquals(4, additions.size)
        assertTrue(additions.all { it.kind == AnalyticsSessionKind.ADDITION })
        assertEquals(0, usage.size)
        assertTrue(none.isEmpty())
        assertEquals(analytics.sessions, both)
        assertEquals(analytics.sessions.size, analytics.sessions.map { it.id }.distinct().size)
    }

    @Test
    fun `visible metadata parsing preserves defaults, explicit empty and unknown keys`() {
        assertEquals(AnalyticsSessionField.entries.toSet(), AnalyticsSessionField.parse(null))
        assertTrue(AnalyticsSessionField.parse("").isEmpty())
        val onlyTimestamp = AnalyticsSessionField.parse("timestamp, unknown,event")
        assertEquals(setOf(AnalyticsSessionField.TIMESTAMP), onlyTimestamp)
        val encoded = AnalyticsSessionField.encode(
            setOf(AnalyticsSessionField.COST, AnalyticsSessionField.TIMESTAMP),
        )
        assertEquals("timestamp,cost", encoded)
        assertEquals(
            setOf(AnalyticsSessionField.TIMESTAMP, AnalyticsSessionField.COST),
            AnalyticsSessionField.parse(encoded),
        )
        // Keep the DataStore default encoding aligned with the analytics enum.
        assertEquals(
            AnalyticsSessionField.entries.toSet(),
            AnalyticsSessionField.parse(AppPreferencesState.DEFAULT_ANALYTICS_FIELDS),
        )
    }

    @Test
    fun `date range key parsing falls back to all time for unknown or null keys`() {
        assertEquals(AnalyticsDateRange.LAST_10_DAYS, AnalyticsDateRange.fromKey("10d"))
        assertEquals(AnalyticsDateRange.LAST_30_DAYS, AnalyticsDateRange.fromKey("30d"))
        assertEquals(AnalyticsDateRange.LAST_6_MONTHS, AnalyticsDateRange.fromKey("6m"))
        assertEquals(AnalyticsDateRange.ALL_TIME, AnalyticsDateRange.fromKey("all"))
        assertEquals(AnalyticsDateRange.ALL_TIME, AnalyticsDateRange.fromKey(null))
        assertEquals(AnalyticsDateRange.ALL_TIME, AnalyticsDateRange.fromKey("bogus"))
        assertEquals("all", AnalyticsDateRange.default.key)
    }
}
