package com.fleetpulse.app.domain

import com.fleetpulse.app.data.db.BASIS_ESTIMATED
import com.fleetpulse.app.data.db.BASIS_MEASURED
import com.fleetpulse.app.data.db.FILL_FULL_CHARGE
import com.fleetpulse.app.data.db.FILL_FULL_TANK
import com.fleetpulse.app.data.db.FILL_RIDE_ONLY
import com.fleetpulse.app.data.db.STATUS_ERROR
import com.fleetpulse.app.data.db.UsageEntry
import com.fleetpulse.app.data.db.Vehicle
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Milestone 7 refill and charging history analytics.
 *
 * Pure-Kotlin projection of the errors/approvals already applied by
 * [CalcEngine]. It never mutates historical rows and never invents missing
 * timestamps, odometer readings, charging power or temperatures.
 *
 * Consumption is only estimated for closed, verified full-to-full intervals
 * using the stretch energy/distance computed by [CalcEngine]. That interval
 * energy is allocated to the days of the interval by each entry's eligible
 * mileage distance. A partial charge/refill never becomes a standalone
 * consumption or cycle figure, and an open interval is reported separately as
 * added-only rather than treated as consumed.
 */
enum class AnalyticsDateRange(val key: String, val label: String) {
    LAST_10_DAYS("10d", "Last 10 days"),
    LAST_30_DAYS("30d", "Last 30 days"),
    LAST_6_MONTHS("6m", "Last 6 months"),
    ALL_TIME("all", "All time");

    companion object {
        val default: AnalyticsDateRange = ALL_TIME
        val keys: Set<String> = entries.map { it.key }.toSet()
        fun fromKey(key: String?): AnalyticsDateRange =
            entries.firstOrNull { it.key == key } ?: default
    }
}

/** Session-card detail groups the person can hide from the feed. */
enum class AnalyticsSessionField(val key: String, val label: String) {
    TIMESTAMP("timestamp", "Logged timestamp"),
    ODOMETER("odometer", "Odometer & distance"),
    NOTES("notes", "Notes"),
    COST("cost", "Price & cost"),
    BASIS("basis", "Measured / estimated details");

    companion object {
        val defaults: Set<AnalyticsSessionField> = entries.toSet()

        /** Null (key absent) means the full default set; an explicit empty string means none. */
        fun parse(encoded: String?): Set<AnalyticsSessionField> {
            if (encoded == null) return defaults
            if (encoded.isBlank()) return emptySet()
            val keys = encoded.split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet()
            return entries.filter { it.key in keys }.toSet()
        }

        fun encode(fields: Set<AnalyticsSessionField>): String =
            entries.filter { it in fields }.joinToString(",") { it.key }
    }
}

enum class AnalyticsSessionKind { ADDITION, USAGE }

data class AnalyticsBounds(
    val range: AnalyticsDateRange,
    /** Inclusive date filter bounds; all-time is intentionally wide. */
    val filterStart: String,
    val filterEnd: String,
    val chartStart: String,
    val chartEnd: String,
)

data class AnalyticsSession(
    val id: String,
    val date: String,
    val kind: AnalyticsSessionKind,
    val fillType: String,
    val status: String,
    val incomplete: Boolean,
    /** Only a plausible record-creation timestamp; never a fabricated session time. */
    val recordedAtMillis: Long?,
    val odometerKm: Double?,
    val previousOdometerKm: Double?,
    val distanceKm: Double?,
    val trackingHours: Double?,
    val energyAdded: Double?,
    val energyBasis: String?,
    val socBeforePct: Double?,
    val socAfterPct: Double?,
    val addedPercent: Double?,
    val socEstimatedFromVoltage: Boolean,
    val effectivePrice: Double?,
    val entryPrice: Double?,
    val totalCost: Double?,
    val verifiedEfficiency: Double?,
    val efficiencyBasis: String?,
    val kmPerCharge: Double?,
    val notes: String,
    val errors: List<String>,
    val checks: List<String>,
    val isSample: Boolean,
)

data class DailyEnergyPoint(
    val date: String,
    val addedMeasured: Double?,
    val addedEstimated: Double?,
    val consumed: Double?,
    /** Measured/estimated basis of the interval energy; allocation itself is an estimate. */
    val consumedBasis: String?,
    val hasAddition: Boolean,
    val hasUsage: Boolean,
    val hasIncomplete: Boolean,
) {
    val added: Double?
        get() = if (addedMeasured == null && addedEstimated == null) {
            null
        } else {
            (addedMeasured ?: 0.0) + (addedEstimated ?: 0.0)
        }

    val hasRecordedActivity: Boolean
        get() = hasAddition || hasUsage || hasIncomplete || consumed != null

    /** Explicit no-data day (no recorded session or verified consumption allocation). */
    val isNoDataDay: Boolean get() = !hasRecordedActivity
}

data class AnalyticsSummary(
    val additionSessions: Int,
    val usageSessions: Int,
    val incompleteSessions: Int,
    val totalAdded: Double,
    val addedMeasured: Double,
    val addedEstimated: Double,
    val totalEnergyConsumed: Double?,
    val hasConsumptionData: Boolean,
    val totalSpend: Double,
    val averagePricePaid: Double?,
    val additionsMissingPrice: Int,
    val verifiedEfficiency: Double?,
    val provisionalEfficiency: Double?,
    val efficiencyUsed: Double?,
    val efficiencyBasis: String,
    val equivalentFullCycles: Double?,
    val batteryWearAllowance: Double?,
    val distanceKm: Double,
    val mileageDistanceKm: Double,
    val usageHours: Double,
    val openIntervalAdded: Double,
    val openIntervalStartDate: String?,
    val batteryHealth: BatteryHealth.Estimate?,
)

data class HistoryAnalytics(
    val vehicle: Vehicle,
    val bounds: AnalyticsBounds,
    val summary: AnalyticsSummary,
    val dailyPoints: List<DailyEnergyPoint>,
    val sessions: List<AnalyticsSession>,
    /** Null means all battery generations; a positive value is one battery generation. */
    val batteryGeneration: Int? = null,
)

object HistoryAnalyticsEngine {

    /** Epoch values before 2000 are legacy placeholders (e.g. sample rows 1..23), not timestamps. */
    const val MIN_PLAUSIBLE_RECORDED_AT_MILLIS: Long = 946_684_800_000L

    fun bounds(
        state: EngineState,
        vehicleId: String,
        range: AnalyticsDateRange,
        referenceDate: LocalDate,
        batteryGeneration: Int? = null,
    ): AnalyticsBounds {
        fun iso(d: LocalDate) = d.toString()
        val vehicleDates = state.usageEntries
            .asSequence()
            .filter {
                it.vehicleId == vehicleId &&
                    (batteryGeneration == null ||
                        BatteryGenerations.normalize(it.batteryGeneration) ==
                        BatteryGenerations.normalize(batteryGeneration))
            }
            .mapNotNull { entry -> runCatching { LocalDate.parse(entry.date) }.getOrNull() }
            .toList()
        val earliest = vehicleDates.minOrNull()
        val latest = vehicleDates.maxOrNull()
        return when (range) {
            AnalyticsDateRange.LAST_10_DAYS -> {
                val start = referenceDate.minusDays(9)
                AnalyticsBounds(range, iso(start), iso(referenceDate), iso(start), iso(referenceDate))
            }
            AnalyticsDateRange.LAST_30_DAYS -> {
                val start = referenceDate.minusDays(29)
                AnalyticsBounds(range, iso(start), iso(referenceDate), iso(start), iso(referenceDate))
            }
            AnalyticsDateRange.LAST_6_MONTHS -> {
                val start = referenceDate.minusMonths(6)
                AnalyticsBounds(range, iso(start), iso(referenceDate), iso(start), iso(referenceDate))
            }
            AnalyticsDateRange.ALL_TIME -> {
                val start = if (earliest != null) minOf(earliest, referenceDate) else referenceDate
                val end = if (latest != null) maxOf(latest, referenceDate) else referenceDate
                AnalyticsBounds(
                    range = range,
                    filterStart = "0000-01-01",
                    filterEnd = "9999-12-31",
                    chartStart = iso(start),
                    chartEnd = iso(end),
                )
            }
        }
    }

    fun compute(
        state: EngineState,
        evaluation: EvalResult,
        vehicleId: String,
        range: AnalyticsDateRange,
        referenceDate: LocalDate,
        batteryGeneration: Int? = null,
    ): HistoryAnalytics? {
        val vehicle = state.vehicles.firstOrNull { it.id == vehicleId } ?: return null
        val generation = batteryGeneration?.let { BatteryGenerations.normalize(it) }
        val activeGen = BatteryGenerations.activeGeneration(vehicle, state.batteryReplacements)
        val bounds = bounds(state, vehicleId, range, referenceDate, generation)

        val stateIndex = state.usageEntries.withIndex().associate { (i, e) -> e.id to i }
        val uniqueEvaluated = LinkedHashMap<String, EvaluatedUsage>()
        evaluation.evaluatedUsage.forEach { row ->
            if (row.entry.vehicleId == vehicleId &&
                !uniqueEvaluated.containsKey(row.entry.id) &&
                (generation == null ||
                    BatteryGenerations.normalize(row.entry.batteryGeneration) == generation)
            ) {
                uniqueEvaluated[row.entry.id] = row
            }
        }
        val sorted = uniqueEvaluated.values.sortedWith(
            compareBy({ it.entry.date }, { stateIndex[it.entry.id] ?: Int.MAX_VALUE }),
        )

        val sessions = buildSessions(vehicle, sorted)
        val filteredSessions = sessions.filter {
            it.date >= bounds.filterStart && it.date <= bounds.filterEnd
        }

        val dailyBuckets = LinkedHashMap<String, DayBucket>()
        dateRange(bounds.chartStart, bounds.chartEnd).forEach { date ->
            dailyBuckets[date.toString()] = DayBucket()
        }

        // Daily additions and explicit usage markers.
        sorted.forEach { row ->
            val bucket = dailyBuckets[row.entry.date] ?: return@forEach
            if (row.status == STATUS_ERROR) {
                bucket.hasIncomplete = true
                return@forEach
            }
            when (sessionKind(row.entry)) {
                AnalyticsSessionKind.USAGE -> bucket.hasUsage = true
                AnalyticsSessionKind.ADDITION -> {
                    bucket.hasAddition = true
                    val energy = row.energyUsed.takeIf { it > 0 } ?: 0.0
                    if (energy > 0) {
                        when (row.basis) {
                            BASIS_MEASURED -> {
                                bucket.addedMeasured += energy
                                bucket.hasMeasured = true
                            }
                            BASIS_ESTIMATED -> {
                                bucket.addedEstimated += energy
                                bucket.hasEstimated = true
                            }
                        }
                    }
                }
            }
        }

        // Allocate only closed, verified full-to-full interval energy across the
        // days of that interval (by eligible mileage distance, falling back to
        // the interval's recorded dates if distances are unavailable).
        allocateConsumption(sorted, dailyBuckets)

        val dailyPoints = dailyBuckets.map { (date, b) ->
            DailyEnergyPoint(
                date = date,
                addedMeasured = if (b.hasMeasured) b.addedMeasured else null,
                addedEstimated = if (b.hasEstimated) b.addedEstimated else null,
                consumed = if (b.hasConsumed) b.consumed else null,
                consumedBasis = when {
                    b.consumedMeasured && b.consumedEstimated -> "Mixed"
                    b.consumedMeasured -> BASIS_MEASURED
                    b.consumedEstimated -> BASIS_ESTIMATED
                    else -> null
                },
                hasAddition = b.hasAddition,
                hasUsage = b.hasUsage,
                hasIncomplete = b.hasIncomplete,
            )
        }

        val additions = filteredSessions.filter {
            it.kind == AnalyticsSessionKind.ADDITION && !it.incomplete
        }
        val usageSessions = filteredSessions.count {
            it.kind == AnalyticsSessionKind.USAGE && !it.incomplete
        }
        val incompleteSessions = filteredSessions.count { it.incomplete }
        val addedMeasured = additions
            .filter { it.energyBasis == BASIS_MEASURED }
            .sumOf { it.energyAdded ?: 0.0 }
        val addedEstimated = additions
            .filter { it.energyBasis == BASIS_ESTIMATED }
            .sumOf { it.energyAdded ?: 0.0 }
        val totalAdded = addedMeasured + addedEstimated
        val totalSpend = additions.sumOf { it.totalCost ?: 0.0 }
        val pricedAdditions = additions.filter {
            it.totalCost != null && (it.energyAdded ?: 0.0) > 0
        }
        val pricedEnergy = pricedAdditions.sumOf { it.energyAdded ?: 0.0 }
        val averagePricePaid = if (pricedEnergy > 0) totalSpend / pricedEnergy else null
        val additionsMissingPrice = additions.count {
            (it.energyAdded ?: 0.0) > 0 && it.effectivePrice == null
        }

        val consumedPoints = dailyPoints.filter { it.consumed != null }
        val totalEnergyConsumed = if (consumedPoints.isEmpty()) {
            null
        } else {
            consumedPoints.sumOf { it.consumed ?: 0.0 }
        }

        val rangeRows = sorted.filter {
            it.entry.date >= bounds.filterStart &&
                it.entry.date <= bounds.filterEnd &&
                it.status != STATUS_ERROR
        }
        val distanceKm = rangeRows.sumOf { it.distance }
        val mileageDistanceKm = rangeRows.sumOf { it.mileageDistance }
        val usageHours = rangeRows.sumOf { it.trackingHours }
        val verifiedRows = rangeRows.filter { it.isValidForAverage }
        val verifiedDistance = verifiedRows.sumOf { it.stretchDistance ?: 0.0 }
        val verifiedEnergy = verifiedRows.sumOf { it.stretchEnergy ?: 0.0 }
        val verifiedEfficiency = if (verifiedEnergy > 0) verifiedDistance / verifiedEnergy else null
        val eligibleEnergy = rangeRows
            .filter { it.entry.includeInMileage }
            .sumOf { it.energyUsed }
        val provisionalEfficiency = if (mileageDistanceKm > 0 && eligibleEnergy > 0) {
            mileageDistanceKm / eligibleEnergy
        } else {
            null
        }
        val efficiencyUsed = verifiedEfficiency ?: provisionalEfficiency
        val efficiencyBasis = when {
            verifiedEfficiency != null -> "Verified"
            provisionalEfficiency != null -> "Provisional"
            else -> "Not enough data"
        }

        val efficiency = (state.settings.chargerEfficiency.takeIf { it > 0 } ?: 89.0) / 100.0
        val capacity = if (generation == null || generation == activeGen) {
            vehicle.batteryCapacity
        } else {
            BatteryGenerations.capacityForGeneration(vehicle, generation, state.batteryReplacements)
        }?.takeIf { it > 0 }
        val equivalentFullCycles = if (vehicle.isElectric && capacity != null && totalAdded > 0) {
            totalAdded * efficiency / capacity
        } else {
            null
        }
        val allTime = evaluation.vehicleAllTimeStats[vehicle.id]
        val wearPerKm = allTime?.batteryWearCostPerKm ?: 0.0
        val activeScope = generation == null || generation == activeGen
        val batteryWearAllowance = if (vehicle.isElectric && activeScope && wearPerKm > 0) {
            mileageDistanceKm * wearPerKm
        } else {
            null
        }

        val openInterval = openInterval(state, sorted, bounds)

        val summary = AnalyticsSummary(
            additionSessions = additions.size,
            usageSessions = usageSessions,
            incompleteSessions = incompleteSessions,
            totalAdded = totalAdded,
            addedMeasured = addedMeasured,
            addedEstimated = addedEstimated,
            totalEnergyConsumed = totalEnergyConsumed,
            hasConsumptionData = totalEnergyConsumed != null,
            totalSpend = totalSpend,
            averagePricePaid = averagePricePaid,
            additionsMissingPrice = additionsMissingPrice,
            verifiedEfficiency = verifiedEfficiency,
            provisionalEfficiency = provisionalEfficiency,
            efficiencyUsed = efficiencyUsed,
            efficiencyBasis = efficiencyBasis,
            equivalentFullCycles = equivalentFullCycles,
            batteryWearAllowance = batteryWearAllowance,
            distanceKm = distanceKm,
            mileageDistanceKm = mileageDistanceKm,
            usageHours = usageHours,
            openIntervalAdded = openInterval.added,
            openIntervalStartDate = openInterval.startDate,
            batteryHealth = if (vehicle.isElectric && activeScope) {
                evaluation.batteryHealthByVehicle[vehicle.id]
            } else {
                null
            },
        )

        return HistoryAnalytics(
            vehicle = vehicle,
            bounds = bounds,
            summary = summary,
            dailyPoints = dailyPoints,
            sessions = filteredSessions,
            batteryGeneration = generation,
        )
    }

    private data class OpenIntervalInfo(val added: Double, val startDate: String?)

    private fun openInterval(
        state: EngineState,
        sorted: List<EvaluatedUsage>,
        bounds: AnalyticsBounds,
    ): OpenIntervalInfo {
        var lastFullPos = -1
        sorted.forEachIndexed { idx, row ->
            if (row.status != STATUS_ERROR &&
                row.entry.date <= bounds.filterEnd &&
                isEligibleFull(row.entry)
            ) {
                lastFullPos = idx
            }
        }
        var added = 0.0
        sorted.forEachIndexed { idx, row ->
            if (idx <= lastFullPos || row.status == STATUS_ERROR) return@forEachIndexed
            if (row.entry.date < bounds.filterStart || row.entry.date > bounds.filterEnd) {
                return@forEachIndexed
            }
            if (sessionKind(row.entry) == AnalyticsSessionKind.ADDITION) {
                added += row.energyUsed.takeIf { it > 0 } ?: 0.0
            }
        }
        return OpenIntervalInfo(
            added = added,
            startDate = if (lastFullPos >= 0) sorted[lastFullPos].entry.date else null,
        )
    }

    private fun allocateConsumption(
        sorted: List<EvaluatedUsage>,
        buckets: Map<String, DayBucket>,
    ) {
        var lastFull: EvaluatedUsage? = null
        val sinceFull = mutableListOf<EvaluatedUsage>()
        for (row in sorted) {
            val fullEligible = isEligibleFull(row.entry)
            if (lastFull == null) {
                if (row.status != STATUS_ERROR && fullEligible) {
                    lastFull = row
                    sinceFull.clear()
                }
                continue
            }
            if (row.status != STATUS_ERROR) {
                sinceFull.add(row)
            }
            if (row.status != STATUS_ERROR && fullEligible) {
                val energy = row.stretchEnergy
                val distance = row.stretchDistance
                if (row.isValidForAverage && energy != null && energy > 0 &&
                    distance != null && distance > 0
                ) {
                    distribute(row.stretchEnergy, row.stretchBasis, sinceFull, buckets)
                }
                lastFull = row
                sinceFull.clear()
            }
        }
    }

    private fun distribute(
        energy: Double,
        basis: String?,
        members: List<EvaluatedUsage>,
        buckets: Map<String, DayBucket>,
    ) {
        if (energy <= 0 || members.isEmpty()) return
        val weights = LinkedHashMap<String, Double>()
        var total = 0.0
        members.forEach { member ->
            val weight = member.mileageDistance.takeIf { it > 0 } ?: 0.0
            if (weight > 0) {
                weights[member.entry.date] = (weights[member.entry.date] ?: 0.0) + weight
                total += weight
            }
        }
        if (total > 0) {
            weights.forEach { (date, weight) ->
                buckets[date]?.addConsumed(energy * weight / total, basis)
            }
        } else {
            val dates = members.map { it.entry.date }.distinct()
            if (dates.isEmpty()) return
            val share = energy / dates.size
            dates.forEach { date -> buckets[date]?.addConsumed(share, basis) }
        }
    }

    private fun buildSessions(
        vehicle: Vehicle,
        sorted: List<EvaluatedUsage>,
    ): List<AnalyticsSession> {
        val sessions = mutableListOf<AnalyticsSession>()
        var previousOdometer: Double? = null
        sorted.forEach { row ->
            val entry = row.entry
            val kind = sessionKind(entry)
            val incomplete = row.status == STATUS_ERROR
            val isElectricAddition = vehicle.isElectric && kind == AnalyticsSessionKind.ADDITION
            val isFullCharge = entry.fillType == FILL_FULL_CHARGE
            val pctBefore = if (isElectricAddition) row.pctBefore else null
            val pctAfter = if (isElectricAddition) row.pctAfter else null
            val addedPercent = if (
                pctBefore != null && pctAfter != null && pctAfter >= pctBefore
            ) {
                pctAfter - pctBefore
            } else {
                null
            }
            val socFromVoltage = isElectricAddition && (
                (entry.socBefore == null && entry.voltsBefore != null && pctBefore != null) ||
                    (!isFullCharge && entry.socAfter == null && entry.voltsAfter != null && pctAfter != null)
                )
            val energyDisplay = if (incomplete) {
                entry.energyAdded?.takeIf { it > 0 }
            } else {
                row.energyUsed.takeIf { it > 0 }
            }
            val totalCost = if (
                !incomplete && row.energyUsed > 0 && row.applicablePrice != null
            ) {
                row.totalCost
            } else {
                null
            }
            val odometer = entry.odometer?.takeIf { it.isFinite() }
            val session = AnalyticsSession(
                id = entry.id,
                date = entry.date,
                kind = kind,
                fillType = entry.fillType,
                status = row.status,
                incomplete = incomplete,
                recordedAtMillis = entry.createdAt.takeIf { it >= MIN_PLAUSIBLE_RECORDED_AT_MILLIS },
                odometerKm = odometer,
                previousOdometerKm = previousOdometer,
                distanceKm = row.distance.takeIf { !incomplete && it > 0 },
                trackingHours = row.trackingHours.takeIf { !incomplete && it > 0 },
                energyAdded = energyDisplay,
                energyBasis = if (incomplete) null else row.basis,
                socBeforePct = pctBefore,
                socAfterPct = pctAfter,
                addedPercent = addedPercent,
                socEstimatedFromVoltage = socFromVoltage,
                effectivePrice = row.applicablePrice,
                entryPrice = entry.unitPrice?.takeIf { it > 0 },
                totalCost = totalCost,
                verifiedEfficiency = row.stretchEfficiency.takeIf { row.isValidForAverage },
                efficiencyBasis = row.stretchBasis.takeIf { row.isValidForAverage },
                kmPerCharge = row.kmPerCharge.takeIf { row.isValidForAverage },
                notes = entry.remarks,
                errors = row.errors,
                checks = row.checks,
                isSample = entry.isSample,
            )
            sessions.add(session)
            if (!incomplete && odometer != null) previousOdometer = odometer
        }
        return sessions.sortedWith(
            compareByDescending<AnalyticsSession> { it.date }
                .thenByDescending { it.recordedAtMillis ?: Long.MIN_VALUE }
                .thenByDescending { it.id },
        )
    }

    /** Applies the personal session-type display filters without touching stored rows. */
    fun visibleSessions(
        sessions: List<AnalyticsSession>,
        showAdditions: Boolean,
        showUsage: Boolean,
    ): List<AnalyticsSession> = sessions.filter { session ->
        when (session.kind) {
            AnalyticsSessionKind.ADDITION -> showAdditions
            AnalyticsSessionKind.USAGE -> showUsage
        }
    }

    private fun sessionKind(entry: UsageEntry): AnalyticsSessionKind =
        if (entry.fillType == FILL_RIDE_ONLY) {
            AnalyticsSessionKind.USAGE
        } else {
            AnalyticsSessionKind.ADDITION
        }

    private fun isEligibleFull(entry: UsageEntry): Boolean =
        (entry.fillType == FILL_FULL_CHARGE || entry.fillType == FILL_FULL_TANK) &&
            entry.includeInMileage

    private fun dateRange(startIso: String, endIso: String): List<LocalDate> {
        val start = runCatching { LocalDate.parse(startIso) }.getOrNull() ?: return emptyList()
        val end = runCatching { LocalDate.parse(endIso) }.getOrNull() ?: return emptyList()
        if (end.isBefore(start)) return listOf(start)
        val days = ChronoUnit.DAYS.between(start, end).toInt().coerceAtMost(20_000)
        return (0..days).map { start.plusDays(it.toLong()) }
    }

    private class DayBucket {
        var addedMeasured = 0.0
        var addedEstimated = 0.0
        var hasMeasured = false
        var hasEstimated = false
        var consumed = 0.0
        var hasConsumed = false
        var consumedMeasured = false
        var consumedEstimated = false
        var hasAddition = false
        var hasUsage = false
        var hasIncomplete = false

        fun addConsumed(amount: Double, basis: String?) {
            if (amount <= 0) return
            hasConsumed = true
            consumed += amount
            when (basis) {
                BASIS_MEASURED -> consumedMeasured = true
                BASIS_ESTIMATED -> consumedEstimated = true
            }
        }
    }
}
