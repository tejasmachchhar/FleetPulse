package com.fleetpulse.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fleetpulse.app.data.db.FILL_RIDE_ONLY
import com.fleetpulse.app.data.db.SOURCE_ELECTRICITY
import com.fleetpulse.app.ui.UiSnapshot
import com.fleetpulse.app.ui.components.AdaptiveKpiRow
import com.fleetpulse.app.ui.components.ChartSeries
import com.fleetpulse.app.ui.components.DonutChart
import com.fleetpulse.app.ui.components.DonutSlice
import com.fleetpulse.app.ui.components.GroupedBarChart
import com.fleetpulse.app.ui.components.KpiCard
import com.fleetpulse.app.ui.components.LabelValueRow
import com.fleetpulse.app.ui.components.LineChart
import com.fleetpulse.app.ui.components.ScreenHeader
import com.fleetpulse.app.ui.components.SectionCard
import com.fleetpulse.app.ui.components.SubpageScaffold
import com.fleetpulse.app.ui.components.TrendChart
import com.fleetpulse.app.ui.components.VehicleDot
import com.fleetpulse.app.ui.components.VehicleFilterDropdown
import com.fleetpulse.app.ui.components.formatINR
import com.fleetpulse.app.ui.components.formatNum
import com.fleetpulse.app.ui.components.parseColor
import com.fleetpulse.app.domain.CalcEngine
import com.fleetpulse.app.domain.OwnershipCost
import java.time.LocalDate
import com.fleetpulse.app.ui.theme.ElectricColor
import com.fleetpulse.app.ui.theme.PetrolColor
import com.fleetpulse.app.ui.theme.FleetTheme

@Composable
fun AnalysisScreen(
    snapshot: UiSnapshot,
    initialTab: String = "mileage",
    onVehicleFilter: (String) -> Unit,
    onPeriodFilter: (String) -> Unit,
    onOpenHistoryAnalytics: () -> Unit = {},
    onReportProblem: (String) -> Unit,
    onBack: () -> Unit,
) {
    val state = snapshot.state
    val eval = snapshot.evaluation
    val filter = snapshot.filter
    var tab by remember(initialTab) { mutableStateOf(initialTab) }

    val activeVehicles = state.vehicles.filter { !it.archived }
    val selectedVehicleId = filter.vehicleId.takeIf {
        it == "ALL" || activeVehicles.any { v -> v.id == it }
    } ?: "ALL"
    val vehicles = if (selectedVehicleId == "ALL") {
        activeVehicles
    } else {
        activeVehicles.filter { it.id == selectedVehicleId }
    }
    val stats = vehicles.mapNotNull { eval.periodStatsByVehicle[it.id] }
    val totals = CalcEngine.fleetTotals(stats)
    val months = CalcEngine.monthWindow(state.settings.chartStartMonth)
    // Charts use the full 12-month window, independent of the KPI period.
    val chartLogs = eval.evaluatedUsage.filter {
        it.status != "ERROR" &&
            (selectedVehicleId == "ALL" || it.entry.vehicleId == selectedVehicleId)
    }
    val chartHasDistance = chartLogs.any { it.distance > 0 && months.any { m -> it.entry.date.startsWith(m.ym) } }
    val chartHasCost = chartLogs.any { it.totalCost > 0 && months.any { m -> it.entry.date.startsWith(m.ym) } }

    SubpageScaffold(
        title = "Analysis",
        subtitle = "Verified figures first, provisional clearly labelled",
        onBack = onBack,
        actions = {
            IconButton(onClick = { onReportProblem("Analysis · $tab") }) {
                Icon(
                    Icons.Default.BugReport,
                    contentDescription = "Report a problem with Analysis",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        },
    ) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            VehicleFilterDropdown(
                vehicles = activeVehicles,
                selectedId = selectedVehicleId,
                onSelect = onVehicleFilter,
            )
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(
                    listOf(
                        "all" to "All time",
                        "current_month" to "This month",
                        "last_30" to "30 days",
                        "last_90" to "90 days",
                        "current_fy" to "This FY",
                        "prev_fy" to "Prev FY",
                    ),
                ) { (key, label) ->
                    FilterChip(
                        selected = filter.periodKey == key,
                        onClick = { onPeriodFilter(key) },
                        label = { Text(label, style = MaterialTheme.typography.labelMedium) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                    )
                }
            }
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(
                    listOf(
                        "usage" to "Distance & usage",
                        "mileage" to "Mileage",
                        "costs" to "Costs",
                        "energy" to "Energy & battery",
                    ),
                ) { (key, label) ->
                    FilterChip(
                        selected = tab == key,
                        onClick = { tab = key },
                        label = { Text(label, style = MaterialTheme.typography.labelMedium) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                    )
                }
            }
        }
        item {
            Text(
                "Period: ${eval.periodBounds.label} · ${vehicles.size} vehicles",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        item {
            OutlinedButton(
                onClick = onOpenHistoryAnalytics,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    Icons.Default.History,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text("Refill & charging history analytics")
            }
        }

        if (vehicles.isEmpty()) {
            item {
                com.fleetpulse.app.ui.components.EmptyState(
                    icon = Icons.Default.BarChart,
                    title = "No data in this filter",
                    message = "Add usage entries or choose another period.",
                )
            }
        }

        if (tab == "usage") {
            val periodDistance = stats.sumOf { it.distance }
            val windowDistance = chartLogs
                .filter { log -> months.any { m -> log.entry.date.startsWith(m.ym) } }
                .sumOf { it.distance }
            val activeMonths = months.count { m ->
                chartLogs.any { it.entry.date.startsWith(m.ym) && it.distance > 0 }
            }
            item {
                AdaptiveKpiRow(
                    first = {
                    KpiCard(
                            "Period distance",
                            "${formatNum(periodDistance, 0)} km",
                            eval.periodBounds.label,
                        )
                    },
                    second = {
                    KpiCard(
                            "Monthly average",
                            if (activeMonths > 0) {
                                "${formatNum(windowDistance / activeMonths, 0)} km"
                            } else {
                                "—"
                            },
                            if (activeMonths > 0) {
                                "Across $activeMonths ${if (activeMonths == 1) "month" else "months"} with data"
                            } else {
                                "No distance in the chart window"
                            },
                        )
                    },
                )
            }

            item {
                SectionCard(title = "Total distance by vehicle", subtitle = "Selected period") {
                    if (periodDistance > 0) {
                        val rows = stats.filter { it.distance > 0 }.sortedByDescending { it.distance }
                        val maxDistance = rows.maxOfOrNull { it.distance } ?: 0.0
                        rows.forEach { stat ->
                            val vehicle = vehicles.firstOrNull { it.id == stat.vehicle.id }
                                ?: stat.vehicle
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    VehicleDot(vehicle.color, 9.dp)
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        vehicle.name,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        "${formatNum(stat.distance, 0)} km",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(MaterialTheme.colorScheme.outlineVariant),
                                ) {
                                    Box(
                                        Modifier
                                            .fillMaxWidth(
                                                if (maxDistance > 0) {
                                                    (stat.distance / maxDistance).toFloat().coerceIn(0f, 1f)
                                                } else {
                                                    0f
                                                },
                                            )
                                            .fillMaxHeight()
                                            .background(parseColor(vehicle.color)),
                                    )
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                        }
                        val withoutDistance = stats.size - rows.size
                        if (withoutDistance > 0) {
                            Text(
                                "$withoutDistance ${if (withoutDistance == 1) "vehicle had" else "vehicles had"} " +
                                    "no distance in this period.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        Text(
                            "No distance recorded in this period. Log an odometer reading or choose another period.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            item {
                SectionCard(title = "Monthly distance travelled", subtitle = "12-month window") {
                    if (chartHasDistance) {
                        GroupedBarChart(
                            labels = months.map { it.label },
                            series = vehicles.map { v ->
                                ChartSeries(
                                    v.name,
                                    parseColor(v.color),
                                    months.map { m ->
                                        chartLogs.filter {
                                            it.entry.vehicleId == v.id && it.entry.date.startsWith(m.ym)
                                        }.sumOf { it.distance }
                                    },
                                )
                            },
                        )
                    } else {
                        Text(
                            "No distance in the 12-month chart window yet. The chart appears after your first usage entry.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            item {
                val selected = vehicles.singleOrNull()
                SectionCard(
                    title = if (selected != null) "Vehicle monthly trend" else "Fleet monthly trend",
                    subtitle = if (selected != null) {
                        "${selected.name} · distance (bars) and running cost (line)"
                    } else {
                        "Distance (bars) and running cost (line)"
                    },
                ) {
                    if (chartHasDistance || chartHasCost) {
                        val distanceValues = months.map { m ->
                            chartLogs.filter { it.entry.date.startsWith(m.ym) }.sumOf { it.distance }
                        }
                        val costValues = months.map { m ->
                            val logsForMonth = chartLogs.filter { it.entry.date.startsWith(m.ym) }
                            logsForMonth.sumOf { it.totalCost } + logsForMonth.sumOf { log ->
                                val wear = eval.periodStatsByVehicle[log.entry.vehicleId]?.batteryWearCostPerKm ?: 0.0
                                log.mileageDistance * wear
                            }
                        }
                        TrendChart(
                            labels = months.map { it.label },
                            distance = ChartSeries(
                                "Distance km",
                                selected?.let { parseColor(it.color) } ?: MaterialTheme.colorScheme.primary,
                                distanceValues,
                            ),
                            cost = ChartSeries(
                                "Cost ₹",
                                FleetTheme.statusColors.accent,
                                costValues,
                            ),
                        )
                    } else {
                        Text(
                            "No distance or running cost in the chart window yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            item {
                NextEventCard(vehicles = vehicles, predictions = eval.nextEventByVehicle)
            }
        }

        if (tab == "mileage") {
            item {
                AdaptiveKpiRow(
                    first = {
                    KpiCard(
                            "Verified distance",
                            "${formatNum(totals.distance, 0)} km",
                            "Period distance",
                        )
                    },
                    second = {
                    KpiCard(
                            "Fleet avg",
                            totals.runningCostPerKm?.let { formatINR(it, 2) + "/km" } ?: "—",
                            "Running cost incl. battery wear",
                        )
                    },
                )
            }

            val petrolVehicles = vehicles.filter { it.energySource != SOURCE_ELECTRICITY }
            if (petrolVehicles.isNotEmpty()) {
                item {
                    SectionCard(
                        title = "Fuel mileage (km/L)",
                        subtitle = "Measured from eligible full-to-full refills; never mixed with EV efficiency",
                    ) {
                        petrolVehicles.forEach { v ->
                            val p = eval.periodStatsByVehicle[v.id]
                            val a = eval.vehicleAllTimeStats[v.id]
                            val eligibleRefills = eval.evaluatedUsage.count {
                                it.entry.vehicleId == v.id &&
                                    it.entry.includeInMileage &&
                                    it.entry.fillType != FILL_RIDE_ONLY &&
                                    it.status != "ERROR" &&
                                    it.entry.date >= eval.periodBounds.start &&
                                    it.entry.date <= eval.periodBounds.end
                            }
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                VehicleDot(v.color, 12.dp)
                                Spacer(Modifier.width(8.dp))
                                Text(v.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            }
                            LabelValueRow(
                                "Latest measured",
                                a?.latestValidMileage?.let { "${formatNum(it, 1)} km/L" }
                                    ?: "No eligible full-to-full stretch",
                            )
                            LabelValueRow(
                                "All-time average",
                                a?.allTimeAvgKmPerCharge?.let { "${formatNum(it, 1)} km/L" }
                                    ?: "Not enough eligible stretches",
                            )
                            LabelValueRow(
                                "Period verified",
                                p?.verifiedEfficiency?.let { "${formatNum(it, 2)} km/L" }
                                    ?: "No verified interval in period",
                            )
                            if (p?.efficiencyBasis == "Provisional" && p.efficiencyUsed != null) {
                                LabelValueRow(
                                    "Provisional (not full-to-full)",
                                    "${formatNum(p.efficiencyUsed, 2)} km/L",
                                    FleetTheme.statusColors.warning,
                                )
                            }
                            LabelValueRow(
                                "Eligible refills in period",
                                eligibleRefills.toString(),
                            )
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(
                            "Checked refills participate in full-to-full intervals. Unchecked refills stay in history and " +
                                "expenses but contribute no fuel to the mileage denominator.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            items(vehicles, key = { it.id }) { v ->
                val p = eval.periodStatsByVehicle[v.id]
                val a = eval.vehicleAllTimeStats[v.id]
                val isEv = v.energySource == SOURCE_ELECTRICITY
                SectionCard(
                    title = "${v.name} · ${if (isEv) "electric" else "petrol"}",
                    subtitle = v.type,
                    trailing = { VehicleDot(v.color, 14.dp) },
                ) {
                    LabelValueRow(
                        "Verified efficiency",
                        p?.verifiedEfficiency?.let {
                            "${formatNum(it, 2)} ${if (isEv) "km/kWh" else "km/L"}"
                        } ?: "No verified full-to-full stretch",
                    )
                    LabelValueRow(
                        "Efficiency used",
                        (p?.efficiencyUsed?.let { formatNum(it, 2) } ?: "—") +
                            " ${if (isEv) "km/kWh" else "km/L"} (${p?.efficiencyBasis ?: "—"})",
                        if (p?.efficiencyBasis == "Provisional") FleetTheme.statusColors.warning else MaterialTheme.colorScheme.onSurface,
                    )
                    LabelValueRow(
                        if (isEv) "Latest verified km per charge" else "Latest verified km per litre",
                        a?.latestValidMileage?.let { formatNum(it, 1) } ?: "No verified stretch yet",
                    )
                    LabelValueRow(
                        "All-time average",
                        a?.allTimeAvgKmPerCharge?.let {
                            "${formatNum(it, 1)} ${if (isEv) "km/charge" else "km/L"}"
                        } ?: "Not enough verified stretches",
                    )
                    LabelValueRow(
                        "Latest / last 5 average",
                        "${a?.latestValidMileage?.let { formatNum(it, 1) } ?: "—"} / " +
                            (a?.avgLast5Mileage?.let { formatNum(it, 1) } ?: "—"),
                    )
                    LabelValueRow(
                        "Best / worst verified",
                        "${p?.bestEfficiency?.let { formatNum(it, 2) } ?: "—"} / " +
                            (p?.worstEfficiency?.let { formatNum(it, 2) } ?: "—"),
                    )
                    LabelValueRow(
                        "Verified energy",
                        "${formatNum(p?.verifiedEnergy, 2)} ${if (isEv) "kWh" else "L"} over " +
                            "${formatNum(p?.verifiedDistance, 0)} km",
                    )
                    LabelValueRow(
                        "Measured share of verified km",
                        "${formatNum(p?.shareMeasuredVerifiedKm, 1)}% " +
                            if (isEv) "metered · remainder voltage-estimated" else "metered · remainder estimated",
                    )
                    LabelValueRow("Valid stretches in period", "${eval.evaluatedUsage.count { it.entry.vehicleId == v.id && it.isValidForAverage && it.entry.date >= eval.periodBounds.start && it.entry.date <= eval.periodBounds.end }}")
                }
            }

            val electricVehicles = vehicles.filter { it.energySource == SOURCE_ELECTRICITY }
            val petrolVehiclesForChart = vehicles.filter { it.energySource != SOURCE_ELECTRICITY }
            if (electricVehicles.isNotEmpty()) {
                item {
                    SectionCard(title = "EV km per charge trend", subtitle = "12-month window · eligible verified stretches only") {
                        LineChart(
                            labels = months.map { it.label },
                            series = electricVehicles.map { v ->
                                ChartSeries(
                                    v.name,
                                    parseColor(v.color),
                                    months.map { m ->
                                        val values = chartLogs.filter {
                                            it.entry.vehicleId == v.id &&
                                                it.entry.date.startsWith(m.ym) &&
                                                it.isValidForAverage
                                        }.mapNotNull { it.kmPerCharge }
                                        if (values.isEmpty()) null else values.average()
                                    },
                                )
                            },
                        )
                    }
                }
            }
            if (petrolVehiclesForChart.isNotEmpty()) {
                item {
                    SectionCard(title = "Fuel mileage trend (km/L)", subtitle = "12-month window · eligible verified stretches only") {
                        LineChart(
                            labels = months.map { it.label },
                            series = petrolVehiclesForChart.map { v ->
                                ChartSeries(
                                    v.name,
                                    parseColor(v.color),
                                    months.map { m ->
                                        val stretches = chartLogs.filter {
                                            it.entry.vehicleId == v.id &&
                                                it.entry.date.startsWith(m.ym) &&
                                                it.isValidForAverage
                                        }
                                        val d = stretches.sumOf { it.stretchDistance ?: 0.0 }
                                        val e = stretches.sumOf { it.stretchEnergy ?: 0.0 }
                                        if (d > 0 && e > 0) d / e else null
                                    },
                                )
                            },
                        )
                    }
                }
            }

            item {
                SectionCard(title = "How efficiency is chosen") {
                    Text(
                        "1. Only full-to-full stretches are used for verified mileage — never a partial charge or refill on its own.\n" +
                            "2. Verified efficiency is total verified distance ÷ total verified energy across the period (a weighted result, not an average of averages).\n" +
                            "3. If no verified stretch exists, a provisional distance ÷ energy figure is shown and labelled Provisional.\n" +
                            "4. Entries unchecked for mileage estimation contribute no fuel/energy to the denominator and cannot start or end an interval. Their distance, history and costs remain.\n" +
                            "5. Implausible stretches (outside the configured plausible-efficiency band) are flagged CHECK and excluded from averages.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        if (tab == "costs") {
            item {
                SectionCard(title = "Cost per kilometre", subtitle = "Energy and battery wear are separated; maintenance is reported apart") {
                    GroupedBarChart(
                        labels = vehicles.map { it.name },
                        series = listOf(
                            ChartSeries(
                                "Energy ₹/km",
                                ElectricColor,
                                stats.map { it.energyCostPerKmUsed ?: 0.0 },
                            ),
                            ChartSeries(
                                "Battery wear ₹/km",
                                FleetTheme.statusColors.accent,
                                stats.map { it.batteryWearCostPerKm },
                            ),
                            ChartSeries(
                                "Maintenance ₹/km",
                                PetrolColor,
                                stats.map { it.maintenanceCostPerKm ?: 0.0 },
                            ),
                        ),
                        stacked = true,
                    )
                }
            }
            item {
                SectionCard(title = "Monthly running cost", subtitle = "12-month window · energy spend + battery wear") {
                    if (chartHasCost) {
                        GroupedBarChart(
                            labels = months.map { it.label },
                            series = vehicles.map { v ->
                                val wear = eval.periodStatsByVehicle[v.id]?.batteryWearCostPerKm ?: 0.0
                                ChartSeries(
                                    v.name,
                                    parseColor(v.color),
                                    months.map { m ->
                                        val logsForMonth = chartLogs.filter {
                                            it.entry.vehicleId == v.id && it.entry.date.startsWith(m.ym)
                                        }
                                        logsForMonth.sumOf { it.totalCost } +
                                            logsForMonth.sumOf { it.mileageDistance } * wear
                                    },
                                )
                            },
                            valuePrefix = "₹",
                        )
                    } else {
                        Text(
                            "No running cost in the 12-month chart window yet. Costs appear after you log fuel or charging.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            items(vehicles, key = { "cost-" + it.id }) { v ->
                val p = eval.periodStatsByVehicle[v.id]
                SectionCard(title = v.name, subtitle = "Period: ${eval.periodBounds.label}") {
                    LabelValueRow("Energy spend", formatINR(p?.energySpend, 2))
                    LabelValueRow(
                        "Energy cost basis",
                        "${p?.energyCostBasis ?: "—"} · ${formatINR(p?.energyCostPerKmUsed, 2)}/km",
                    )
                    LabelValueRow("Battery wear (estimated)", formatINR(p?.batteryWearInPeriod, 2))
                    LabelValueRow("Battery wear per km", formatINR(p?.batteryWearCostPerKm, 2) + "/km")
                    LabelValueRow(
                        "Running cost total",
                        "${formatINR(p?.totalRunningCost, 2)} · ${formatINR(p?.runningCostPerKm, 2)}/km",
                    )
                    LabelValueRow("Maintenance (separate)", formatINR(p?.maintenanceSpend, 2))
                    LabelValueRow("All-in cost per km", p?.allInCostPerKm?.let { formatINR(it, 2) + "/km" } ?: "—")
                    Text(
                        "Battery wear is not money you paid this month. It is an allowance for the replacement cost spread " +
                            "over estimated battery life, so running cost reflects true wear.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            item {
                SectionCard(title = "Running cost split", subtitle = "Period · excludes maintenance") {
                    DonutChart(
                        slices = listOf(
                            DonutSlice("Electricity", totals.electricitySpend, ElectricColor),
                            DonutSlice("Fuel", totals.petrolSpend, PetrolColor),
                            DonutSlice("Battery wear (est.)", totals.batteryWear, FleetTheme.statusColors.accent),
                        ),
                        centerLabel = "Running cost",
                        centerValue = formatINR(totals.runningCost, 0),
                    )
                }
            }
            items(
                vehicles.filter { it.energySource == SOURCE_ELECTRICITY },
                key = { "estimated-savings-" + it.id },
            ) { v ->
                SavingsComparisonCard(
                    comparison = OwnershipCost.savingsComparison(
                        vehicle = v,
                        allTime = eval.vehicleAllTimeStats[v.id],
                        periodStats = eval.periodStatsByVehicle[v.id],
                        priceHistory = state.priceHistory,
                        settings = state.settings,
                        referenceDate = LocalDate.now(),
                        recordedPeriodLabel = eval.periodBounds.label,
                    ),
                    compact = false,
                )
            }
            item {
                SectionCard(title = "EV vs petrol savings", subtitle = "Distance-weighted, actual mixed prices") {
                    if (totals.evSavings == null) {
                        Text(
                            "Savings need both electric and petrol vehicles with a cost basis in this period. " +
                                "No estimate is invented when data is missing.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        LabelValueRow("Electric cost", formatINR(totals.evCostPerKm, 2) + "/km")
                        LabelValueRow("Fuel cost", formatINR(totals.petrolCostPerKm, 2) + "/km")
                        LabelValueRow("Electric km", "${formatNum(totals.evDistance, 0)} km")
                        LabelValueRow(
                            "Estimated savings",
                            formatINR(totals.evSavings, 0),
                            if (totals.evSavings >= 0) FleetTheme.statusColors.success else MaterialTheme.colorScheme.error,
                        )
                        Text(
                            "Savings = (petrol cost/km − electric cost/km) × electric distance. " +
                                "Costs include battery wear for EVs and actual tariff-effective energy prices for both.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        if (tab == "energy") {
            items(vehicles, key = { "range-" + it.id }) { v ->
                RangeEstimateCard(
                    vehicle = v,
                    range = eval.rangeByVehicle[v.id],
                )
            }
            vehicles.filter { it.energySource == SOURCE_ELECTRICITY }.forEach { v ->
                val health = eval.batteryHealthByVehicle[v.id]
                if (health != null) {
                    item(key = "soh-" + v.id) {
                        BatteryHealthCard(vehicle = v, estimate = health)
                    }
                }
            }
            items(vehicles.filter { it.energySource == SOURCE_ELECTRICITY }, key = { "battery-" + it.id }) { v ->
                val p = eval.periodStatsByVehicle[v.id]
                val a = eval.vehicleAllTimeStats[v.id]
                SectionCard(title = "${v.name} battery wear estimator", subtitle = "Transparent breakdown") {
                    LabelValueRow("Usable capacity", "${formatNum(v.batteryCapacity, 2)} kWh")
                    LabelValueRow("Replacement rate", formatINR(v.batteryRate, 0) + " per kWh")
                    LabelValueRow("Battery price", formatINR(a?.batteryPrice, 0))
                    LabelValueRow("Expected cycles", "${v.chargeCycles ?: 0}")
                    LabelValueRow("Expected life", "${formatNum(v.batteryLifeYears, 0)} years")
                    LabelValueRow("Plan distance", "${formatNum(v.dailyKmPlan, 0)} km/day")
                    LabelValueRow(
                        "Km per charge used",
                        "${formatNum(a?.kmPerChargeUsed, 1)} (${a?.kmPerChargeSource ?: "—"})",
                    )
                    LabelValueRow("Cycles capacity", "${formatNum(a?.maxRunningCapacityKm, 0)} km")
                    LabelValueRow("Age capacity", "${formatNum(a?.distanceOverBatteryLifeKm, 0)} km")
                    LabelValueRow("Distance considered", "${formatNum(a?.distanceConsideredKm, 0)} km (smaller of the two)")
                    LabelValueRow(
                        "Wear cost",
                        formatINR(a?.batteryWearCostPerKm, 2) + "/km",
                        FleetTheme.statusColors.accent,
                    )
                    LabelValueRow("Charging efficiency", "${formatNum(state.settings.chargerEfficiency, 0)}%")
                    Text(
                        "A full charge is treated as 100%. Voltage → % conversion uses this vehicle's calibration points " +
                            "and linear interpolation; readings outside the calibrated range are flagged rather than trusted blindly.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            item {
                SectionCard(title = "Energy accounting", subtitle = "Measured vs voltage-estimated") {
                    GroupedBarChart(
                        labels = vehicles.map { it.name },
                        series = listOf(
                            ChartSeries("Measured", FleetTheme.statusColors.success, stats.map { it.measuredEnergy }),
                            ChartSeries("Estimated from voltage", FleetTheme.statusColors.warning, stats.map { it.estimatedEnergy }),
                        ),
                        stacked = true,
                    )
                    stats.forEach { p ->
                        LabelValueRow(
                            "${p.vehicle.name} average paid price",
                            formatINR(p.avgPricePaid, 2) + " per ${if (p.isElectric) "kWh" else "L"}",
                        )
                    }
                    Text(
                        "Estimated energy = (battery % after − % before) ÷ 100 × capacity ÷ charger efficiency. " +
                            "Metered kWh is always preferred and is labelled Measured.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            item {
                SectionCard(title = "Period energy totals", subtitle = eval.periodBounds.label) {
                    LabelValueRow("Electricity spend", formatINR(totals.electricitySpend, 2))
                    LabelValueRow("Fuel spend", formatINR(totals.petrolSpend, 2))
                    LabelValueRow("Battery wear allowance", formatINR(totals.batteryWear, 2))
                    LabelValueRow("Running cost", formatINR(totals.runningCost, 2))
                    LabelValueRow("Maintenance (separate)", formatINR(totals.maintenanceSpend, 2))
                }
            }

            item {
                SectionCard(title = "Tariff history", subtitle = "Applied by transaction date, not today's price") {
                    state.priceHistory.sortedByDescending { it.effectiveFrom }.forEach { price ->
                        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        price.energySource,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        "from ${price.effectiveFrom}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Text(
                                    "${formatINR(price.price, 2)}/${if (price.energySource == "Electricity") "kWh" else "L"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    modifier = Modifier.padding(start = 8.dp),
                                )
                            }
                        }
                        if (price.isSample) {
                            Text("[SAMPLE]", style = MaterialTheme.typography.labelSmall, color = PetrolColor)
                        }
                    }
                    if (state.priceHistory.isEmpty()) {
                        Text(
                            "No tariffs configured. Add them in Settings so costs can be calculated.",
                            style = MaterialTheme.typography.bodySmall,
                            color = FleetTheme.statusColors.warning,
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.width(1.dp)) }
    }
    }
}
