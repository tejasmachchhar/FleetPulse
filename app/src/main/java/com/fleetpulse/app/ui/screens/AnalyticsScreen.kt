package com.fleetpulse.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fleetpulse.app.data.db.BASIS_ESTIMATED
import com.fleetpulse.app.data.db.BASIS_MEASURED
import com.fleetpulse.app.data.db.FILL_FULL_CHARGE
import com.fleetpulse.app.data.db.FILL_FULL_TANK
import com.fleetpulse.app.data.db.FILL_PARTIAL_CHARGE
import com.fleetpulse.app.data.db.FILL_PARTIAL_REFILL
import com.fleetpulse.app.data.db.FILL_RIDE_ONLY
import com.fleetpulse.app.data.db.STATUS_CHECK
import com.fleetpulse.app.data.db.STATUS_ERROR
import com.fleetpulse.app.data.db.Vehicle
import com.fleetpulse.app.data.prefs.AppPreferencesState
import com.fleetpulse.app.domain.AnalyticsDateRange
import com.fleetpulse.app.domain.AnalyticsSession
import com.fleetpulse.app.domain.AnalyticsSessionField
import com.fleetpulse.app.domain.AnalyticsSessionKind
import com.fleetpulse.app.domain.AnalyticsSummary
import com.fleetpulse.app.domain.BatteryGenerations
import com.fleetpulse.app.domain.DailyEnergyPoint
import com.fleetpulse.app.domain.HistoryAnalytics
import com.fleetpulse.app.domain.HistoryAnalyticsEngine
import com.fleetpulse.app.ui.UiSnapshot
import com.fleetpulse.app.ui.components.AdaptiveKpiRow
import com.fleetpulse.app.ui.components.EmptyState
import com.fleetpulse.app.ui.components.KpiCard
import com.fleetpulse.app.ui.components.LabelValueRow
import com.fleetpulse.app.ui.components.SectionCard
import com.fleetpulse.app.ui.components.StatusBadge
import com.fleetpulse.app.ui.components.SubpageScaffold
import com.fleetpulse.app.ui.components.VehicleFilterDropdown
import com.fleetpulse.app.ui.components.chooseChartLabelStep
import com.fleetpulse.app.ui.components.formatDate
import com.fleetpulse.app.ui.components.formatINR
import com.fleetpulse.app.ui.components.formatNum
import com.fleetpulse.app.ui.theme.ElectricColor
import com.fleetpulse.app.ui.theme.PetrolColor
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnalyticsScreen(
    snapshot: UiSnapshot,
    prefs: AppPreferencesState,
    onSelectVehicle: (String) -> Unit,
    onSelectRange: (String) -> Unit,
    onSelectGeneration: (String) -> Unit = {},
    onShowAdditionsChange: (Boolean) -> Unit,
    onShowUsageChange: (Boolean) -> Unit,
    onVisibleFieldsChange: (String) -> Unit,
    onReportProblem: (String) -> Unit,
    onBack: () -> Unit,
) {
    val state = snapshot.state
    val activeVehicles = state.vehicles.filter { !it.archived }
    val persistedVehicleId = prefs.analyticsVehicleId.takeIf { id ->
        activeVehicles.any { it.id == id }
    }
    val globalFilterId = snapshot.filter.vehicleId.takeIf { id ->
        activeVehicles.any { it.id == id }
    }
    val selectedVehicleId = persistedVehicleId ?: globalFilterId ?: activeVehicles.firstOrNull()?.id

    val range = AnalyticsDateRange.fromKey(prefs.analyticsRangeKey)
    val visibleFields = AnalyticsSessionField.parse(prefs.analyticsVisibleFields)
    val selectedVehicle = selectedVehicleId?.let { id -> activeVehicles.firstOrNull { it.id == id } }
    val availableGenerations = selectedVehicle?.let { vehicle ->
        BatteryGenerations.allGenerations(
            vehicle,
            state.calibration,
            state.usageEntries,
            state.batteryReplacements,
        )
    }.orEmpty()
    val generationFilter = prefs.analyticsBatteryGeneration.toIntOrNull()
        ?.takeIf { it in availableGenerations }
    val analytics = selectedVehicleId?.let { id ->
        HistoryAnalyticsEngine.compute(
            state = state,
            evaluation = snapshot.evaluation,
            vehicleId = id,
            range = range,
            referenceDate = LocalDate.now(),
            batteryGeneration = generationFilter,
        )
    }
    var showFilterSheet by remember { mutableStateOf(false) }

    SubpageScaffold(
        title = "History analytics",
        subtitle = analytics?.let { a ->
            "${a.vehicle.name} · ${if (a.vehicle.isElectric) "EV charging & energy" else "Fuel refilling & usage"}"
        } ?: "Refill, charging and usage history",
        onBack = onBack,
        actions = {
            IconButton(onClick = { showFilterSheet = true }) {
                Icon(
                    Icons.Default.Tune,
                    contentDescription = "Filter and customize history analytics",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
            IconButton(onClick = { onReportProblem("History analytics") }) {
                Icon(
                    Icons.Default.BugReport,
                    contentDescription = "Report a problem with History analytics",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        },
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (activeVehicles.isEmpty() || analytics == null) {
                item {
                    EmptyState(
                        icon = Icons.Default.History,
                        title = "No active vehicle",
                        message = "Add a vehicle to view refill, charging and usage history analytics.",
                    )
                }
            } else {
                item {
                    VehicleFilterDropdown(
                        vehicles = activeVehicles,
                        selectedId = analytics.vehicle.id,
                        onSelect = onSelectVehicle,
                        includeAll = false,
                        label = "Vehicle (EV and fuel are analysed separately)",
                    )
                }
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(AnalyticsDateRange.entries) { option ->
                            FilterChip(
                                selected = range == option,
                                onClick = { onSelectRange(option.key) },
                                label = { Text(option.label, style = MaterialTheme.typography.labelMedium) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                            )
                        }
                    }
                }
                if (analytics.vehicle.isElectric && availableGenerations.size > 1) {
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "Battery generation",
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                if (generationFilter == null) {
                                    "Combined view"
                                } else {
                                    BatteryGenerations.shortLabel(generationFilter)
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                FilterChip(
                                    selected = generationFilter == null,
                                    onClick = { onSelectGeneration("ALL") },
                                    label = { Text("All batteries") },
                                )
                            }
                            items(availableGenerations) { generation ->
                                FilterChip(
                                    selected = generationFilter == generation,
                                    onClick = { onSelectGeneration(generation.toString()) },
                                    label = { Text(BatteryGenerations.shortLabel(generation)) },
                                )
                            }
                        }
                    }
                    item {
                        Text(
                            if (generationFilter == null) {
                                "Showing combined history across all battery generations. " +
                                    "Select one generation to inspect its usage, efficiency and capacity separately."
                            } else {
                                "Showing ${BatteryGenerations.label(generationFilter)} only. " +
                                    "Earlier/later battery history stays attached to its own generation."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                item {
                    Text(
                        text = rangeSummary(analytics),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                val summary = analytics.summary
                if (analytics.vehicle.isElectric) {
                    item { EvSummaryCards(summary) }
                } else {
                    item { IceSummaryCards(summary) }
                }
                if (analytics.vehicle.isElectric) {
                    item { BatteryHealthSection(analytics.vehicle, summary) }
                }
                item {
                    DailyChartSection(analytics)
                }
                item {
                    Text(
                        "Session history",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                val shown = HistoryAnalyticsEngine.visibleSessions(
                    sessions = analytics.sessions,
                    showAdditions = prefs.analyticsShowAdditions,
                    showUsage = prefs.analyticsShowUsage,
                )
                if (shown.isEmpty()) {
                    item {
                        EmptyState(
                            icon = Icons.Default.History,
                            title = "No sessions in this view",
                            message = when {
                                analytics.sessions.isEmpty() ->
                                    "No entries recorded for ${analytics.vehicle.name} in ${range.label.lowercase(Locale.US)}."
                                !prefs.analyticsShowAdditions && !prefs.analyticsShowUsage ->
                                    "Both session types are hidden. Enable charging/refuelling or usage in the filter sheet."
                                !prefs.analyticsShowAdditions ->
                                    "Charging/refuelling sessions are hidden. Enable them in the filter sheet."
                                else ->
                                    "Usage/discharging sessions are hidden. Enable them in the filter sheet."
                            },
                        )
                    }
                } else {
                    val grouped = shown.groupBy { it.date }
                    grouped.forEach { (date, daySessions) ->
                        item(key = "date_$date") {
                            Text(
                                formatDate(date),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        val additions = daySessions.filter { it.kind == AnalyticsSessionKind.ADDITION }
                        val usages = daySessions.filter { it.kind == AnalyticsSessionKind.USAGE }
                        if (additions.isNotEmpty()) {
                            item(key = "add_head_$date") {
                                Text(
                                    if (analytics.vehicle.isElectric) "Charging sessions" else "Refuelling sessions",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            additions.forEach { session ->
                                item(key = "session_${session.id}") {
                                    SessionCard(
                                        session = session,
                                        vehicle = analytics.vehicle,
                                        visibleFields = visibleFields,
                                    )
                                }
                            }
                        }
                        if (usages.isNotEmpty()) {
                            item(key = "use_head_$date") {
                                Text(
                                    if (analytics.vehicle.isElectric) "Usage / discharging sessions" else "Usage sessions",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            usages.forEach { session ->
                                item(key = "session_${session.id}") {
                                    SessionCard(
                                        session = session,
                                        vehicle = analytics.vehicle,
                                        visibleFields = visibleFields,
                                    )
                                }
                            }
                        }
                    }
                }
                item {
                    SectionCard(
                        title = "Recording limits & integrity",
                        subtitle = "What this history can and cannot tell you",
                    ) {
                        Text(
                            "FleetPulse stores one date and one log-creation timestamp per entry, not separate " +
                                "session start/end times. Session duration, charging power, peak temperature and " +
                                "charging quality are not recorded, so no values are invented for them. " +
                                "Incomplete entries remain visible but are excluded from totals. " +
                                "Filters and display choices never rewrite stored records.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }

    if (showFilterSheet) {
        ModalBottomSheet(onDismissRequest = { showFilterSheet = false }) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    "Filters & display",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    "Saved on this device only; display preferences are not synced to the cloud.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(4.dp))
                Text("Date range", style = MaterialTheme.typography.titleSmall)
                AnalyticsDateRange.entries.forEach { option ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { onSelectRange(option.key) }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = range == option,
                            onClick = { onSelectRange(option.key) },
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(option.label, style = MaterialTheme.typography.bodyLarge)
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text("Session types", style = MaterialTheme.typography.titleSmall)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { onShowAdditionsChange(!prefs.analyticsShowAdditions) }
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = prefs.analyticsShowAdditions,
                        onCheckedChange = onShowAdditionsChange,
                    )
                    Column(Modifier.padding(start = 6.dp)) {
                        Text(
                            if (analytics?.vehicle?.isElectric == true) "Charging sessions" else "Refuelling sessions",
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        Text(
                            "Energy or fuel additions",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { onShowUsageChange(!prefs.analyticsShowUsage) }
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = prefs.analyticsShowUsage,
                        onCheckedChange = onShowUsageChange,
                    )
                    Column(Modifier.padding(start = 6.dp)) {
                        Text(
                            if (analytics?.vehicle?.isElectric == true) "Usage / discharging sessions" else "Usage sessions",
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        Text(
                            "Ride-only logs without a fill",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text("Visible session-card details", style = MaterialTheme.typography.titleSmall)
                AnalyticsSessionField.entries.forEach { field ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable {
                                val next = if (field in visibleFields) {
                                    visibleFields - field
                                } else {
                                    visibleFields + field
                                }
                                onVisibleFieldsChange(AnalyticsSessionField.encode(next))
                            }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = field in visibleFields,
                            onCheckedChange = { checked ->
                                val next = if (checked) visibleFields + field else visibleFields - field
                                onVisibleFieldsChange(AnalyticsSessionField.encode(next))
                            },
                        )
                        Text(
                            field.label,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.padding(start = 6.dp),
                        )
                    }
                }
                Text(
                    "Session type, date and status badges always stay visible so a record can never be mistaken for something else.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(
                    onClick = { showFilterSheet = false },
                    modifier = Modifier.align(Alignment.End),
                ) {
                    Text("Done")
                }
            }
        }
    }
}

private fun rangeSummary(analytics: HistoryAnalytics): String {
    val start = formatDate(analytics.bounds.chartStart)
    val end = formatDate(analytics.bounds.chartEnd)
    val total = analytics.sessions.size
    val incomplete = analytics.summary.incompleteSessions
    val base = when (analytics.bounds.range) {
        AnalyticsDateRange.ALL_TIME -> "All recorded history · $start – $end"
        else -> "${analytics.bounds.range.label} · $start – $end"
    }
    val incompleteText = if (incomplete > 0) " · $incomplete incomplete" else ""
    return "$base · $total session${if (total == 1) "" else "s"}$incompleteText"
}

@Composable
private fun EvSummaryCards(summary: AnalyticsSummary) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        AdaptiveKpiRow(
            first = {
                KpiCard(
                    label = "Charging sessions",
                    value = summary.additionSessions.toString(),
                    caption = "Valid additions in this range",
                )
            },
            second = {
                KpiCard(
                    label = "Usage / discharge",
                    value = summary.usageSessions.toString(),
                    caption = "Ride-only logs",
                )
            },
        )
        AdaptiveKpiRow(
            first = {
                KpiCard(
                    label = "Energy added",
                    value = "${formatNum(summary.totalAdded, 1)} kWh",
                    caption = "Measured ${formatNum(summary.addedMeasured, 1)} · " +
                        "Estimated ${formatNum(summary.addedEstimated, 1)} kWh",
                )
            },
            second = {
                KpiCard(
                    label = "Energy consumed",
                    value = summary.totalEnergyConsumed?.let { "${formatNum(it, 1)} kWh" } ?: "—",
                    caption = if (summary.hasConsumptionData) {
                        "Allocated from verified full-to-full intervals"
                    } else {
                        "No closed verified full-to-full interval"
                    },
                )
            },
        )
        AdaptiveKpiRow(
            first = {
                KpiCard(
                    label = "Equivalent full cycles",
                    value = summary.equivalentFullCycles?.let { formatNum(it, 2) } ?: "—",
                    caption = if (summary.equivalentFullCycles != null) {
                        "Estimated from added energy ÷ battery capacity; partial charges count proportionally"
                    } else {
                        "Needs battery capacity and valid charging data"
                    },
                )
            },
            second = {
                KpiCard(
                    label = "Charging spend",
                    value = formatINR(summary.totalSpend),
                    caption = summary.averagePricePaid?.let {
                        "Avg paid ${formatINR(it, 2)}/kWh" +
                            if (summary.additionsMissingPrice > 0) " · ${summary.additionsMissingPrice} unpriced" else ""
                    } ?: "No priced charging sessions",
                )
            },
        )
        if (summary.openIntervalAdded > 0) {
            OpenIntervalNotice(summary, unit = "kWh")
        }
    }
}

@Composable
private fun IceSummaryCards(summary: AnalyticsSummary) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        AdaptiveKpiRow(
            first = {
                KpiCard(
                    label = "Refuelling sessions",
                    value = summary.additionSessions.toString(),
                    caption = "Valid additions in this range",
                )
            },
            second = {
                KpiCard(
                    label = "Usage sessions",
                    value = summary.usageSessions.toString(),
                    caption = "Ride-only logs",
                )
            },
        )
        AdaptiveKpiRow(
            first = {
                KpiCard(
                    label = "Fuel volume added",
                    value = "${formatNum(summary.totalAdded, 1)} L",
                    caption = "Measured ${formatNum(summary.addedMeasured, 1)} · " +
                        "Estimated ${formatNum(summary.addedEstimated, 1)} L",
                )
            },
            second = {
                KpiCard(
                    label = "Fuel expenditure",
                    value = formatINR(summary.totalSpend),
                    caption = summary.averagePricePaid?.let {
                        "Avg paid ${formatINR(it, 2)}/L" +
                            if (summary.additionsMissingPrice > 0) " · ${summary.additionsMissingPrice} unpriced" else ""
                    } ?: "No priced refuelling sessions",
                )
            },
        )
        AdaptiveKpiRow(
            first = {
                KpiCard(
                    label = "Average fuel efficiency",
                    value = summary.efficiencyUsed?.let { "${formatNum(it, 1)} km/L" } ?: "—",
                    caption = summary.efficiencyBasis.replaceFirstChar { it.uppercase(Locale.US) } +
                        if (summary.efficiencyBasis == "Verified") " full-to-full" else "",
                )
            },
            second = {
                KpiCard(
                    label = "Fuel consumed",
                    value = summary.totalEnergyConsumed?.let { "${formatNum(it, 1)} L" } ?: "—",
                    caption = if (summary.hasConsumptionData) {
                        "Estimated allocation from verified full-to-full intervals"
                    } else {
                        "No closed verified full-to-full interval"
                    },
                )
            },
        )
        if (summary.openIntervalAdded > 0) {
            OpenIntervalNotice(summary, unit = "L")
        }
    }
}

@Composable
private fun OpenIntervalNotice(summary: AnalyticsSummary, unit: String) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            "Open full-to-full interval" +
                (summary.openIntervalStartDate?.let { " since ${formatDate(it)}" } ?: "") +
                ": ${formatNum(summary.openIntervalAdded, 2)} $unit added after the last full " +
                "reading is not counted as consumed until a closing full reading is recorded.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(12.dp),
        )
    }
}

@Composable
private fun BatteryHealthSection(vehicle: Vehicle, summary: AnalyticsSummary) {
    SectionCard(
        title = "Battery health & wear impact",
        subtitle = "Estimated from the existing capacity/calibration model, not from charging quantity alone",
    ) {
        val health = summary.batteryHealth
        if (health == null) {
            LabelValueRow("Health estimate", "Not available")
        } else {
            LabelValueRow(
                "Estimated SoH",
                health.sohPercent?.let { "${formatNum(it, 1)}%" } ?: "Not enough calibrated data",
            )
            LabelValueRow("Basis", health.basisLabel)
            LabelValueRow("Calibrated sessions used", health.sessionsUsed.toString())
            LabelValueRow("Confidence", health.confidence.name.lowercase(Locale.US))
            if (health.explanation.isNotBlank()) {
                Text(
                    health.explanation,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        LabelValueRow(
            "Wear cost allowance in range",
            summary.batteryWearAllowance?.let { formatINR(it, 2) } ?: "—",
        )
        LabelValueRow(
            "Range distance used",
            "${formatNum(summary.mileageDistanceKm, 0)} km of ${formatNum(summary.distanceKm, 0)} km",
        )
        Text(
            "Wear allowance = range mileage × the all-time battery wear cost per km from the existing model. " +
                "It is a cost estimate, not a state-of-health measurement. Battery capacity: " +
                (vehicle.batteryCapacity?.let { "${formatNum(it, 2)} kWh" } ?: "not recorded") + ".",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

@Composable
private fun DailyChartSection(analytics: HistoryAnalytics) {
    val isElectric = analytics.vehicle.isElectric
    val unit = if (isElectric) "kWh" else "L"
    val activityDays = analytics.dailyPoints.count { it.hasRecordedActivity }
    val noDataDays = analytics.dailyPoints.size - activityDays
    SectionCard(
        title = if (isElectric) "Daily energy: added vs consumed" else "Daily fuel: added vs consumed",
        subtitle = "Unit: $unit · added is dated when recorded; consumed is allocated from verified full-to-full intervals",
    ) {
        if (activityDays == 0) {
            EmptyState(
                icon = Icons.Default.History,
                title = "No data in this range",
                message = "${analytics.dailyPoints.size} day${if (analytics.dailyPoints.size == 1) "" else "s"} " +
                    "with no recorded addition, usage or verified consumption allocation.",
            )
        } else {
            DailyEnergyChart(
                points = analytics.dailyPoints,
                unit = unit,
                addedColor = if (isElectric) ElectricColor else PetrolColor,
                consumedColor = MaterialTheme.colorScheme.tertiary,
            )
            Text(
                "Added is never treated as same-day consumption. Incomplete entries are excluded from totals. " +
                    "$noDataDays day${if (noDataDays == 1) "" else "s"} in this range have no recorded activity.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DailyEnergyChart(
    points: List<DailyEnergyPoint>,
    unit: String,
    addedColor: Color,
    consumedColor: Color,
) {
    val estimatedColor = addedColor.copy(alpha = 0.45f)
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val noDataColor = MaterialTheme.colorScheme.outline
    val highlightColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
    val dangerColor = MaterialTheme.colorScheme.error
    val textMeasurer = rememberTextMeasurer()
    val labelStyle = TextStyle(fontSize = 9.sp, color = onSurfaceVariant)
    val density = LocalDensity.current
    var widthPx by remember { mutableStateOf(0) }
    var selectedIndex by remember(points) { mutableStateOf<Int?>(null) }

    val maxValue = maxOf(
        points.maxOfOrNull { it.added ?: 0.0 } ?: 0.0,
        points.maxOfOrNull { it.consumed ?: 0.0 } ?: 0.0,
    )
    val axisMax = chartAxisMax(maxValue * 1.05)
    val includeYear = points.firstOrNull()?.date?.take(4) != points.lastOrNull()?.date?.take(4)
    val labels = points.map { chartDateLabel(it.date, includeYear) }
    val steps = 4
    val axisLayouts = (0..steps).map { step ->
        val value = axisMax * step / steps
        val text = if (value >= 1000) {
            "${(value / 1000).toInt()}k"
        } else if (axisMax < 10) {
            "%.1f".format(Locale.US, value)
        } else {
            "%.0f".format(Locale.US, value)
        }
        textMeasurer.measure(AnnotatedString(text), labelStyle)
    }
    val axisLabelWidth = axisLayouts.maxOfOrNull { it.size.width } ?: 0
    val axisLabelHeight = axisLayouts.first().size.height
    val leftPx = max(with(density) { 42.dp.toPx() }, axisLabelWidth + with(density) { 8.dp.toPx() })
    val rightPx = with(density) { 6.dp.toPx() }
    val topPx = max(with(density) { 8.dp.toPx() }, axisLabelHeight / 2f + with(density) { 2.dp.toPx() })
    val bottomPx = max(with(density) { 22.dp.toPx() }, axisLabelHeight + with(density) { 9.dp.toPx() })

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            ChartLegendItem("Added · measured", addedColor)
            ChartLegendItem("Added · estimated", estimatedColor)
            ChartLegendItem("Consumed · estimated allocation", consumedColor)
        }
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(210.dp)
                .onSizeChanged { widthPx = it.width }
                .pointerInput(points, widthPx, leftPx, rightPx) {
                    detectTapGestures { offset ->
                        val plotW = widthPx - leftPx - rightPx
                        if (points.isEmpty() || plotW <= 0f) return@detectTapGestures
                        if (offset.x < leftPx || offset.x > widthPx - rightPx) {
                            selectedIndex = null
                            return@detectTapGestures
                        }
                        val groupW = plotW / points.size
                        val idx = ((offset.x - leftPx) / groupW).toInt().coerceIn(0, points.size - 1)
                        selectedIndex = idx
                    }
                },
        ) {
            if (points.isEmpty()) return@Canvas
            val left = leftPx
            val right = rightPx
            val top = topPx
            val bottom = bottomPx
            val plotW = size.width - left - right
            val plotH = size.height - top - bottom
            if (plotW <= 0f || plotH <= 0f) return@Canvas

            for (step in 0..steps) {
                val y = top + plotH - (plotH * step / steps)
                drawLine(gridColor, Offset(left, y), Offset(size.width - right, y), strokeWidth = 1f)
                val layout = axisLayouts[step]
                drawText(
                    layout,
                    topLeft = Offset(left - layout.size.width - 4.dp.toPx(), y - layout.size.height / 2f),
                )
            }

            val groupW = plotW / points.size
            val barW = ((groupW * 0.56f) / 2f).coerceAtMost(12.dp.toPx()).coerceAtLeast(1.5.dp.toPx())
            val gap = 1.5.dp.toPx()
            val baseY = top + plotH
            val selected = selectedIndex

            points.forEachIndexed { index, point ->
                val center = left + groupW * index + groupW / 2f
                if (selected == index) {
                    drawRect(
                        color = highlightColor,
                        topLeft = Offset(left + groupW * index, top),
                        size = Size(groupW, plotH),
                    )
                }
                val addedTotal = point.added ?: 0.0
                val addedHeight = (addedTotal / axisMax * plotH).toFloat()
                if (addedHeight > 0f) {
                    val addedX = center - barW - gap / 2f
                    val measuredPart = point.addedMeasured ?: 0.0
                    val estimatedPart = point.addedEstimated ?: 0.0
                    val measuredHeight = (measuredPart / addedTotal * addedHeight).toFloat()
                    drawRect(
                        color = addedColor,
                        topLeft = Offset(addedX, baseY - measuredHeight),
                        size = Size(barW, measuredHeight),
                    )
                    if (estimatedPart > 0.0) {
                        drawRect(
                            color = estimatedColor,
                            topLeft = Offset(addedX, baseY - addedHeight),
                            size = Size(barW, addedHeight - measuredHeight),
                        )
                    }
                }
                val consumedValue = point.consumed
                if (consumedValue != null && consumedValue > 0.0) {
                    val consumedHeight = (consumedValue / axisMax * plotH).toFloat()
                    val consumedX = center + gap / 2f
                    drawRect(
                        color = consumedColor,
                        topLeft = Offset(consumedX, baseY - consumedHeight),
                        size = Size(barW, consumedHeight),
                    )
                }
                if (point.isNoDataDay) {
                    drawLine(
                        color = noDataColor,
                        start = Offset(center - barW, baseY + 2.dp.toPx()),
                        end = Offset(center + barW, baseY + 2.dp.toPx()),
                        strokeWidth = 1.dp.toPx(),
                    )
                }
                if (point.hasIncomplete) {
                    drawCircle(
                        color = dangerColor,
                        radius = 2.dp.toPx(),
                        center = Offset(center, top + 3.dp.toPx()),
                    )
                }
            }

            val labelWidths = labels.map {
                textMeasurer.measure(
                    AnnotatedString(it),
                    labelStyle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                ).size.width.toFloat().coerceAtMost(plotW)
            }
            val labelStep = chooseChartLabelStep(
                labelCount = labels.size,
                labelWidths = labelWidths,
                plotWidth = plotW,
                gap = 8.dp.toPx(),
                lineChart = false,
            )
            labels.forEachIndexed { index, label ->
                if (index % labelStep == 0) {
                    val center = left + groupW * index + groupW / 2f
                    val slotWidth = (groupW * labelStep - 4.dp.toPx()).toInt().coerceAtLeast(1)
                    val layout = textMeasurer.measure(
                        AnnotatedString(label),
                        labelStyle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        constraints = androidx.compose.ui.unit.Constraints(maxWidth = slotWidth),
                    )
                    val x = (center - layout.size.width / 2f)
                        .coerceAtLeast(0f)
                        .coerceAtMost((size.width - layout.size.width).coerceAtLeast(0f))
                    drawText(layout, topLeft = Offset(x, baseY + 4.dp.toPx()))
                }
            }
        }
        val selected = selectedIndex?.let { points.getOrNull(it) }
        if (selected == null) {
            Text(
                "Tap a day to inspect added, consumed and incomplete-entry status. " +
                    "Red dot = incomplete entry; baseline tick = explicit no-data day.",
                style = MaterialTheme.typography.bodySmall,
                color = onSurfaceVariant,
            )
        } else {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        formatDate(selected.date),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (selected.isNoDataDay) {
                        Text(
                            "No recorded activity on this day.",
                            style = MaterialTheme.typography.bodySmall,
                            color = onSurfaceVariant,
                        )
                    } else {
                        if (selected.addedMeasured != null) {
                            Text(
                                "Added · measured: ${formatNum(selected.addedMeasured, 2)} $unit",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        if (selected.addedEstimated != null) {
                            Text(
                                "Added · estimated: ${formatNum(selected.addedEstimated, 2)} $unit",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        if (selected.added == null) {
                            Text(
                                "Added: not recorded",
                                style = MaterialTheme.typography.bodySmall,
                                color = onSurfaceVariant,
                            )
                        }
                        if (selected.consumed != null) {
                            val basis = when (selected.consumedBasis) {
                                BASIS_MEASURED -> "measured intervals"
                                BASIS_ESTIMATED -> "estimated intervals"
                                else -> "mixed intervals"
                            }
                            Text(
                                "Consumed · estimated allocation: ${formatNum(selected.consumed, 2)} $unit ($basis)",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        } else {
                            Text(
                                "Consumed: no verified full-to-full allocation",
                                style = MaterialTheme.typography.bodySmall,
                                color = onSurfaceVariant,
                            )
                        }
                        if (selected.hasUsage) {
                            Text(
                                "Usage-only log recorded on this day.",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        if (selected.hasIncomplete) {
                            Text(
                                "Incomplete entry present; excluded from summary totals.",
                                style = MaterialTheme.typography.bodySmall,
                                color = dangerColor,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChartLegendItem(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(9.dp)
                .background(color, RoundedCornerShape(3.dp)),
        )
        Spacer(Modifier.width(4.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SessionCard(
    session: AnalyticsSession,
    vehicle: Vehicle,
    visibleFields: Set<AnalyticsSessionField>,
) {
    val isElectric = vehicle.isElectric
    val isAddition = session.kind == AnalyticsSessionKind.ADDITION
    val cardColor = if (session.incomplete) {
        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f)
    } else {
        MaterialTheme.colorScheme.surface
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = cardColor),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (session.status == STATUS_ERROR) {
                MaterialTheme.colorScheme.error
            } else {
                MaterialTheme.colorScheme.outlineVariant
            },
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(
            Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        sessionTypeLabel(session.fillType, isElectric, isAddition),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        sessionKindLabel(session.kind, isElectric),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (session.isSample) {
                    Text(
                        "SAMPLE",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(end = 6.dp),
                    )
                }
                StatusBadge(session.status)
            }

            if (isAddition) {
                if (isElectric) {
                    ChargingSummaryBlock(session, vehicle)
                } else {
                    RefuelSummaryBlock(session, vehicle)
                }
            } else {
                Text(
                    if (isElectric) {
                        "No energy added recorded — usage/discharging log only."
                    } else {
                        "No fuel added recorded — usage log only."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (AnalyticsSessionField.TIMESTAMP in visibleFields) {
                SessionDetailRow(
                    label = "Logged at",
                    value = session.recordedAtMillis?.let { formatRecordedAt(it) } ?: "Not recorded",
                )
            }
            if (AnalyticsSessionField.ODOMETER in visibleFields) {
                val odo = session.odometerKm
                SessionDetailRow(
                    label = "Odometer",
                    value = when {
                        odo == null -> "Not recorded"
                        session.previousOdometerKm != null -> {
                            val dist = session.distanceKm?.let {
                                " · ${formatNum(it, 0)} km since previous log"
                            } ?: ""
                            "${formatNum(session.previousOdometerKm, 0)} → ${formatNum(odo, 0)} km$dist"
                        }
                        else -> "${formatNum(odo, 0)} km (no previous log)"
                    },
                )
                if (session.trackingHours != null) {
                    SessionDetailRow(
                        label = "Operating hours",
                        value = "${formatNum(session.trackingHours, 1)} h",
                    )
                }
            }
            if (AnalyticsSessionField.COST in visibleFields && isAddition) {
                val unit = if (isElectric) "kWh" else "L"
                SessionDetailRow(
                    label = "Price",
                    value = session.effectivePrice?.let { "${formatINR(it, 2)}/$unit" } ?: "Not recorded",
                )
                if ((session.energyAdded ?: 0.0) > 0.0) {
                    SessionDetailRow(
                        label = "Cost",
                        value = session.totalCost?.let { formatINR(it, 2) }
                            ?: "Not calculated (incomplete entry)",
                    )
                }
            }
            if (AnalyticsSessionField.BASIS in visibleFields) {
                session.energyBasis?.let { basis ->
                    SessionDetailRow(
                        label = "Energy basis",
                        value = when (basis) {
                            BASIS_MEASURED -> "Measured"
                            BASIS_ESTIMATED -> "Estimated from voltage / battery %"
                            else -> basis
                        },
                    )
                }
                if (session.socEstimatedFromVoltage) {
                    SessionDetailRow(
                        label = "SoC source",
                        value = "Estimated from voltage calibration",
                    )
                }
                if (session.verifiedEfficiency != null) {
                    val effUnit = if (isElectric) "km/kWh" else "km/L"
                    val basis = session.efficiencyBasis?.let {
                        if (it == BASIS_ESTIMATED) "estimated" else "measured"
                    } ?: "verified"
                    SessionDetailRow(
                        label = "Verified efficiency",
                        value = "${formatNum(session.verifiedEfficiency, 2)} $effUnit ($basis interval)",
                    )
                }
            }
            if (AnalyticsSessionField.NOTES in visibleFields) {
                SessionDetailRow(
                    label = "Notes",
                    value = session.notes.ifBlank { "None recorded" },
                )
            }
            if (session.incomplete) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        "Incomplete entry — excluded from summary totals. " +
                            session.errors.joinToString(" "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }
            if (session.checks.isNotEmpty() && session.status == STATUS_CHECK) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        session.checks.joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ChargingSummaryBlock(session: AnalyticsSession, vehicle: Vehicle) {
    val addedText = buildList {
        session.addedPercent?.let { add("+${formatNum(it, 0)}%") }
        session.energyAdded?.let { add("${formatNum(it, 2)} kWh") }
    }.joinToString(" · ").ifBlank { "Energy added not recorded" }
    Text(
        addedText,
        style = MaterialTheme.typography.titleMedium,
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Bold,
    )
    val socText = when {
        session.socBeforePct != null && session.socAfterPct != null ->
            "${formatNum(session.socBeforePct, 0)}% → ${formatNum(session.socAfterPct, 0)}%"
        session.socBeforePct != null -> "${formatNum(session.socBeforePct, 0)}% → not recorded"
        session.socAfterPct != null -> "not recorded → ${formatNum(session.socAfterPct, 0)}%"
        else -> "SoC not recorded"
    }
    Text(
        socText + if (session.socEstimatedFromVoltage) " · estimated from voltage" else "",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    if (session.socBeforePct != null && session.socAfterPct != null) {
        SocProgressBar(session.socBeforePct, session.socAfterPct)
    }
    Text(
        "Battery capacity: " + (vehicle.batteryCapacity?.let { "${formatNum(it, 2)} kWh" } ?: "not recorded"),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun RefuelSummaryBlock(session: AnalyticsSession, vehicle: Vehicle) {
    val volumeText = session.energyAdded?.let { "${formatNum(it, 2)} L added" } ?: "Volume added not recorded"
    Text(
        volumeText,
        style = MaterialTheme.typography.titleMedium,
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Bold,
    )
    Text(
        "Fuel type: ${vehicle.energySource}" +
            if (session.energyBasis == BASIS_ESTIMATED) " · volume estimated" else "",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun SocProgressBar(beforePct: Double, afterPct: Double) {
    val b = beforePct.coerceIn(0.0, 100.0)
    val a = afterPct.coerceIn(0.0, 100.0).coerceAtLeast(b)
    val track = MaterialTheme.colorScheme.outlineVariant
    val prior = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
    val added = ElectricColor
    Row(
        Modifier
            .fillMaxWidth()
            .height(10.dp)
            .clip(RoundedCornerShape(5.dp))
            .background(track),
    ) {
        if (b > 0.0) {
            Box(
                Modifier
                    .weight(b.toFloat())
                    .fillMaxHeight()
                    .background(prior),
            )
        }
        if (a > b) {
            Box(
                Modifier
                    .weight((a - b).toFloat())
                    .fillMaxHeight()
                    .background(added),
            )
        }
        if (a < 100.0) {
            Box(
                Modifier
                    .weight((100.0 - a).toFloat())
                    .fillMaxHeight(),
            )
        }
    }
}

@Composable
private fun SessionDetailRow(label: String, value: String) {
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val stacked = maxWidth < 280.dp || fontScale > 1.25f
        if (stacked) {
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(value, style = MaterialTheme.typography.bodySmall)
            }
        } else {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(92.dp),
                )
                Text(
                    value,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

private fun sessionKindLabel(kind: AnalyticsSessionKind, isElectric: Boolean): String = when (kind) {
    AnalyticsSessionKind.ADDITION -> if (isElectric) "Charging" else "Refuelling"
    AnalyticsSessionKind.USAGE -> if (isElectric) "Usage / discharging" else "Usage"
}

private fun sessionTypeLabel(fillType: String, isElectric: Boolean, isAddition: Boolean): String = when (fillType) {
    FILL_FULL_CHARGE -> "Full charge"
    FILL_PARTIAL_CHARGE -> "Partial charge"
    FILL_FULL_TANK -> "Full tank"
    FILL_PARTIAL_REFILL -> "Partial refill"
    FILL_RIDE_ONLY -> if (isElectric) "Ride only (usage/discharge)" else "Ride only (usage)"
    else -> if (isAddition) {
        if (isElectric) "Charging session" else "Refuelling session"
    } else {
        "Usage session"
    }
}

private fun formatRecordedAt(millis: Long): String {
    val formatter = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", Locale.US)
    return runCatching {
        Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(formatter)
    }.getOrDefault(millis.toString())
}

private fun chartDateLabel(iso: String, includeYear: Boolean): String {
    val date = runCatching { LocalDate.parse(iso) }.getOrNull() ?: return iso
    val formatter = DateTimeFormatter.ofPattern(if (includeYear) "MMM yy" else "d MMM", Locale.US)
    return date.format(formatter)
}

private fun chartAxisMax(raw: Double): Double {
    if (raw <= 0.0 || raw.isNaN() || raw.isInfinite()) return 1.0
    val exponent = floor(log10(raw))
    val fraction = raw / 10.0.pow(exponent)
    val nice = when {
        fraction <= 1.0 -> 1.0
        fraction <= 2.0 -> 2.0
        fraction <= 2.5 -> 2.5
        fraction <= 5.0 -> 5.0
        else -> 10.0
    }
    return nice * 10.0.pow(exponent)
}
