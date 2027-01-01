package com.fleetpulse.app.ui.screens

import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsBike
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fleetpulse.app.R
import com.fleetpulse.app.data.db.ReserveEvent
import com.fleetpulse.app.data.db.SOURCE_ELECTRICITY
import com.fleetpulse.app.data.db.SettingsEntity
import com.fleetpulse.app.data.db.Vehicle
import com.fleetpulse.app.data.update.AppUpdateUiState
import com.fleetpulse.app.data.update.ReleaseInfo
import com.fleetpulse.app.data.update.UpdateDownloadState
import com.fleetpulse.app.domain.BreakEvenResult
import com.fleetpulse.app.domain.CalcEngine
import com.fleetpulse.app.domain.EvaluatedMaintenance
import com.fleetpulse.app.domain.OwnershipCost
import com.fleetpulse.app.domain.PeriodFilter
import com.fleetpulse.app.domain.PeriodStats
import com.fleetpulse.app.domain.RangeRecommendation
import com.fleetpulse.app.domain.VehicleAllTimeStats
import com.fleetpulse.app.ui.UiSnapshot
import com.fleetpulse.app.ui.components.AdaptiveActionRow
import com.fleetpulse.app.ui.components.ConfirmDialog
import com.fleetpulse.app.ui.components.AdaptiveHeaderRow
import com.fleetpulse.app.ui.components.AdaptiveKpiRow
import com.fleetpulse.app.ui.components.EmptyState
import com.fleetpulse.app.ui.components.LabelValueRow
import com.fleetpulse.app.ui.components.ScrollableDialog
import com.fleetpulse.app.ui.components.SectionCard
import com.fleetpulse.app.ui.components.StatusBadge
import com.fleetpulse.app.ui.components.UpdateAvailabilityChip
import com.fleetpulse.app.ui.components.VehicleDot
import com.fleetpulse.app.ui.components.formatDate
import com.fleetpulse.app.ui.components.formatINR
import com.fleetpulse.app.ui.components.formatNum
import com.fleetpulse.app.ui.components.parseColor
import java.time.LocalDate
import com.fleetpulse.app.ui.theme.FleetTheme

/**
 * Home dashboard.
 *
 * The screen answers five questions in order:
 * 1. Which vehicles am I tracking? (compact header + filter chips + vehicle cards)
 * 2. How are they doing? (running summary)
 * 3. What needs attention? (only real, actionable items)
 * 4. What is verified? (mileage section, clearly separated from estimates)
 * 5. Where is the detail? (links into the Analysis tabs and the usage log)
 *
 * Charts and long explanations deliberately live in Analysis. Home renders no
 * empty graph: when there is no usage history it shows one next step instead.
 */
@Composable
fun DashboardScreen(
    snapshot: UiSnapshot,
    onVehicleFilter: (String) -> Unit,
    onPeriodFilter: (String) -> Unit,
    onCustomRange: (String, String) -> Unit,
    onAddEntry: (String, String?) -> Unit,
    onEditEntry: (String) -> Unit,
    onOpenUsage: () -> Unit,
    onOpenMaintenance: () -> Unit,
    onOpenAnalysis: (String) -> Unit,
    onOpenVehicles: () -> Unit,
    onOpenVehicle: (String) -> Unit,
    onAddVehicle: () -> Unit,
    onRemoveSamples: () -> Unit,
    onSaveReserve: (ReserveEvent) -> Boolean,
    onDeleteReserve: (String, String) -> Unit,
    updateState: AppUpdateUiState = AppUpdateUiState.Idle,
    updateDownloadState: UpdateDownloadState = UpdateDownloadState.Idle,
    dismissedUpdateKey: String = "",
    onDownloadUpdate: () -> Unit = {},
    onDismissUpdate: (ReleaseInfo) -> Unit = {},
    onOpenInstallerSettings: () -> Unit = {},
    onOpenInstaller: () -> Unit = {},
) {
    val state = snapshot.state
    val eval = snapshot.evaluation
    val filter = snapshot.filter
    val activeVehicles = state.vehicles.filter { !it.archived }
    val updateAvailable = updateState as? AppUpdateUiState.UpdateAvailable
    val showUpdateChip = updateAvailable != null &&
        (updateAvailable.release.mandatory ||
            dismissedUpdateKey != updateAvailable.release.dismissKey())
    if (activeVehicles.isEmpty()) {
        DashboardEmpty(
            onAddVehicle = onAddVehicle,
            showUpdateChip = showUpdateChip,
            updateState = updateState,
            updateDownloadState = updateDownloadState,
            dismissedUpdateKey = dismissedUpdateKey,
            onDownloadUpdate = onDownloadUpdate,
            onDismissUpdate = onDismissUpdate,
            onOpenInstallerSettings = onOpenInstallerSettings,
            onOpenInstaller = onOpenInstaller,
        )
        return
    }

    val activeIds = activeVehicles.map { it.id }.toSet()
    val selectedVehicleId = filter.vehicleId.takeIf { it == "ALL" || it in activeIds } ?: "ALL"
    val targetVehicles = if (selectedVehicleId == "ALL") {
        activeVehicles
    } else {
        activeVehicles.filter { it.id == selectedVehicleId }
    }
    val targetIds = targetVehicles.map { it.id }.toSet()
    val targetStats = targetVehicles.mapNotNull { eval.periodStatsByVehicle[it.id] }
    val totals = CalcEngine.fleetTotals(targetStats)

    val sampleUsage = state.usageEntries.count { it.isSample }
    val sampleMaint = state.maintenanceEntries.count { it.isSample }
    val sampleCal = state.calibration.count { it.isSample }
    val sampleMode = sampleUsage + sampleMaint + sampleCal > 0

    val hasUsage = DashboardPresentation.hasAnyUsage(eval.evaluatedUsage, targetIds)

    val periodStart = eval.periodBounds.start
    val periodEnd = eval.periodBounds.end
    val periodLogs = eval.evaluatedUsage.filter {
        it.entry.vehicleId in targetIds &&
            it.status != "ERROR" &&
            it.entry.date >= periodStart &&
            it.entry.date <= periodEnd
    }
    val hasUsageInPeriod = periodLogs.isNotEmpty()
    val hasEnergySpendInPeriod = (totals.electricitySpend + totals.petrolSpend) > 0
    val maintenanceInPeriod = eval.evaluatedMaintenance.filter {
        it.entry.vehicleId in targetIds &&
            it.entry.date >= periodStart &&
            it.entry.date <= periodEnd
    }

    val attentionItems = DashboardPresentation.attentionItems(
        vehicles = targetVehicles,
        evaluation = eval,
    )

    var showCustomDialog by remember { mutableStateOf(false) }
    var showRemoveSamples by remember { mutableStateOf(false) }
    var showIssues by remember { mutableStateOf(false) }
    var reserveVehicleId by remember { mutableStateOf<String?>(null) }
    var showAllVehicles by remember(selectedVehicleId) { mutableStateOf(false) }
    val visibleVehicles = if (showAllVehicles) targetVehicles else targetVehicles.take(3)

    fun logVehicle(vehicle: Vehicle) {
        onAddEntry(if (vehicle.energySource == SOURCE_ELECTRICITY) "ev_charge" else "petrol_fill", vehicle.id)
    }

    Column(Modifier.fillMaxWidth()) {
        // The compact header and filters stay pinned while the figures scroll.
        Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp)) {
            DashboardHeader(onOpenVehicles = onOpenVehicles)
            DashboardFilterBar(
                vehicles = activeVehicles,
                selectedVehicleId = selectedVehicleId,
                periodKey = filter.periodKey,
                periodLabel = periodChipLabel(filter.periodKey, eval.periodBounds),
                onVehicleSelect = onVehicleFilter,
                onPeriodSelect = onPeriodFilter,
                onCustomRange = { showCustomDialog = true },
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (showUpdateChip) {
                item {
                    UpdateAvailabilityChip(
                        updateState = updateState,
                        downloadState = updateDownloadState,
                        dismissedKey = dismissedUpdateKey,
                        onDownloadUpdate = onDownloadUpdate,
                        onDismissUpdate = onDismissUpdate,
                        onOpenInstallerSettings = onOpenInstallerSettings,
                        onOpenInstaller = onOpenInstaller,
                    )
                }
            }

            if (sampleMode) {
                item {
                    SampleModeNotice(
                        sampleUsage = sampleUsage,
                        sampleMaintenance = sampleMaint,
                        sampleCalibration = sampleCal,
                        onRemove = { showRemoveSamples = true },
                    )
                }
            }

            item {
                SectionHeading(
                    title = "Your vehicles",
                    subtitle = if (selectedVehicleId != "ALL") {
                        "Selected vehicle · tap to open the Garage"
                    } else if (targetVehicles.size > 3 && !showAllVehicles) {
                        "${targetVehicles.size} active vehicles · first 3 shown"
                    } else {
                        "${targetVehicles.size} active ${if (targetVehicles.size == 1) "vehicle" else "vehicles"}"
                    },
                    trailing = {
                        TextButton(onClick = onOpenVehicles) { Text("Garage") }
                    },
                )
            }

            items(visibleVehicles, key = { it.id }) { vehicle ->
                VehicleHomeCard(
                    vehicle = vehicle,
                    stats = eval.periodStatsByVehicle[vehicle.id],
                    allTime = eval.vehicleAllTimeStats[vehicle.id],
                    range = eval.rangeByVehicle[vehicle.id],
                    reminder = eval.nearestReminderByVehicle[vehicle.id],
                    servicePlan = eval.servicePlanByVehicle[vehicle.id],
                    hasUsage = state.usageEntries.any { it.vehicleId == vehicle.id },
                    onOpen = { onOpenVehicle(vehicle.id) },
                    onLog = { logVehicle(vehicle) },
                    onService = onOpenMaintenance,
                )
            }

            if (targetVehicles.size > 3) {
                item {
                    OutlinedButton(
                        onClick = { showAllVehicles = !showAllVehicles },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text(
                            if (showAllVehicles) {
                                "Show fewer vehicles"
                            } else {
                                "Show all ${targetVehicles.size} vehicles"
                            },
                        )
                    }
                }
            }

            if (!hasUsage) {
                item {
                    FirstStepCard(
                        vehicle = targetVehicles.first(),
                        onLog = { logVehicle(targetVehicles.first()) },
                    )
                }
            }

            if (hasUsage && attentionItems.isNotEmpty()) {
                item {
                    AttentionSection(
                        items = attentionItems,
                        vehicles = targetVehicles,
                        onReviewData = { showIssues = true },
                        onOpenMaintenance = onOpenMaintenance,
                        onLogVehicle = ::logVehicle,
                        onOpenVehicle = onOpenVehicle,
                    )
                }
            }

            if (hasUsage) {
                item {
                    RunningSummaryCard(
                        totals = totals,
                        vehicleCount = targetVehicles.size,
                        hasUsageInPeriod = hasUsageInPeriod,
                        hasEnergySpendInPeriod = hasEnergySpendInPeriod,
                        hasElectricVehicle = targetVehicles.any { it.energySource == SOURCE_ELECTRICITY },
                        maintenanceCount = maintenanceInPeriod.size,
                        periodLabel = periodChipLabel(filter.periodKey, eval.periodBounds),
                        periodKey = filter.periodKey,
                        onShowAllTime = { onPeriodFilter("all") },
                        onOpenAnalysis = { onOpenAnalysis("costs") },
                    )
                }

                item {
                    MileageSection(
                        vehicles = targetVehicles,
                        evaluation = eval,
                        priceHistory = state.priceHistory,
                        settings = state.settings,
                        onRecordReserve = { reserveVehicleId = it },
                    )
                }

                val comparisonVehicles = targetVehicles.filter {
                    it.energySource == SOURCE_ELECTRICITY
                }
                if (comparisonVehicles.isNotEmpty()) {
                    item {
                        Text(
                            "Estimated ownership savings",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                        Text(
                            "Based on editable assumptions, not verified real-world savings. Recorded expenses are shown separately.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    items(comparisonVehicles, key = { "savings-" + it.id }) { vehicle ->
                        SavingsComparisonCard(
                            comparison = OwnershipCost.savingsComparison(
                                vehicle = vehicle,
                                allTime = eval.vehicleAllTimeStats[vehicle.id],
                                periodStats = eval.periodStatsByVehicle[vehicle.id],
                                priceHistory = state.priceHistory,
                                settings = state.settings,
                                referenceDate = LocalDate.now(),
                                recordedPeriodLabel = eval.periodBounds.label,
                            ),
                            compact = true,
                        )
                    }
                }

                item {
                    DetailedAnalyticsCard(
                        onOpenAnalysis = onOpenAnalysis,
                        onOpenUsage = onOpenUsage,
                    )
                }
            }
        }
    }

    if (showCustomDialog) {
        CustomRangeDialog(
            initialFrom = filter.customFrom,
            initialTo = filter.customTo,
            onDismiss = { showCustomDialog = false },
            onApply = { from, to ->
                onCustomRange(from, to)
                showCustomDialog = false
            },
        )
    }
    if (showRemoveSamples) {
        ConfirmDialog(
            title = "Remove sample records?",
            message = "This deletes only records marked [SAMPLE] (usage, service, calibration). " +
                "Your own entries and vehicles are preserved. Sample tariffs are kept while real entries depend on them.",
            confirmLabel = "Remove samples",
            destructive = true,
            onConfirm = onRemoveSamples,
            onDismiss = { showRemoveSamples = false },
        )
    }
    if (showIssues) {
        val flagged = eval.evaluatedUsage.filter {
            it.status != "OK" && (selectedVehicleId == "ALL" || it.entry.vehicleId == selectedVehicleId)
        }
        ScrollableDialog(
            onDismissRequest = { showIssues = false },
            title = "Data quality",
            contentSpacing = 8.dp,
            actions = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = { showIssues = false }) { Text("Close") }
                }
            },
        ) {
            Text("${flagged.count { it.status == "ERROR" }} ERROR · ${flagged.count { it.status == "CHECK" }} CHECK")
            Text(
                "Tap a flagged entry to open and correct it. Records are never silently discarded.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            flagged.take(6).forEach { evaluated ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    StatusBadge(evaluated.status)
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            "${evaluated.entry.date} · ${evaluated.vehicleName}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            evaluated.checkMessage,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    TextButton(onClick = {
                        showIssues = false
                        onEditEntry(evaluated.entry.id)
                    }) { Text("Fix") }
                }
            }
        }
    }
    val reserveVehicle = reserveVehicleId?.let { id -> activeVehicles.firstOrNull { it.id == id } }
    if (reserveVehicle != null) {
        ReserveEventDialog(
            vehicle = reserveVehicle,
            events = state.reserveEvents.filter { it.vehicleId == reserveVehicle.id },
            currentOdometerKm = eval.vehicleAllTimeStats[reserveVehicle.id]?.currentOdometer,
            onSave = onSaveReserve,
            onDelete = { id -> onDeleteReserve(id, reserveVehicle.name) },
            onDismiss = { reserveVehicleId = null },
        )
    }
}

// ---------------------------------------------------------------------------
// Header and filters
// ---------------------------------------------------------------------------

@Composable
private fun DashboardHeader(onOpenVehicles: (() -> Unit)?) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                "FleetPulse",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
            )
            Text(
                "Your vehicles at a glance",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (onOpenVehicles != null) {
            TextButton(onClick = onOpenVehicles, contentPadding = PaddingValues(horizontal = 8.dp)) {
                Icon(Icons.AutoMirrored.Filled.DirectionsBike, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Garage")
            }
        }
    }
}

@Composable
private fun DashboardEmpty(
    onAddVehicle: () -> Unit,
    showUpdateChip: Boolean,
    updateState: AppUpdateUiState,
    updateDownloadState: UpdateDownloadState,
    dismissedUpdateKey: String,
    onDownloadUpdate: () -> Unit,
    onDismissUpdate: (ReleaseInfo) -> Unit,
    onOpenInstallerSettings: () -> Unit,
    onOpenInstaller: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { DashboardHeader(onOpenVehicles = null) }
        if (showUpdateChip) {
            item {
                UpdateAvailabilityChip(
                    updateState = updateState,
                    downloadState = updateDownloadState,
                    dismissedKey = dismissedUpdateKey,
                    onDownloadUpdate = onDownloadUpdate,
                    onDismissUpdate = onDismissUpdate,
                    onOpenInstallerSettings = onOpenInstallerSettings,
                    onOpenInstaller = onOpenInstaller,
                )
            }
        }
        item {
            EmptyState(
                icon = Icons.AutoMirrored.Filled.DirectionsBike,
                title = stringResource(R.string.dashboard_empty_title),
                message = stringResource(R.string.dashboard_empty_message),
                actionLabel = stringResource(R.string.dashboard_empty_action),
                onAction = onAddVehicle,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DashboardFilterBar(
    vehicles: List<Vehicle>,
    selectedVehicleId: String,
    periodKey: String,
    periodLabel: String,
    onVehicleSelect: (String) -> Unit,
    onPeriodSelect: (String) -> Unit,
    onCustomRange: () -> Unit,
) {
    var showVehicleSheet by remember { mutableStateOf(false) }
    var showPeriodSheet by remember { mutableStateOf(false) }
    val selectedName = vehicles.firstOrNull { it.id == selectedVehicleId }?.name
        ?: stringResource(R.string.filter_all_vehicles)
    val periods = listOf(
        "all" to "All time",
        "current_month" to "This month",
        "last_30" to "30 days",
        "last_90" to "90 days",
        "current_fy" to "This FY",
        "prev_fy" to "Prev FY",
        "custom" to stringResource(R.string.filter_custom_range),
    )

    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AssistChip(
                onClick = { showVehicleSheet = true },
                label = {
                    Text(
                        selectedName,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelMedium,
                    )
                },
                leadingIcon = {
                    Icon(Icons.AutoMirrored.Filled.DirectionsBike, null, modifier = Modifier.size(18.dp))
                },
                trailingIcon = {
                    Icon(Icons.Default.ExpandMore, null, modifier = Modifier.size(18.dp))
                },
                modifier = Modifier.weight(1f),
            )
            AssistChip(
                onClick = { showPeriodSheet = true },
                label = {
                    Text(
                        periodLabel,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelMedium,
                    )
                },
                leadingIcon = {
                    Icon(Icons.Default.CalendarMonth, null, modifier = Modifier.size(18.dp))
                },
                trailingIcon = {
                    Icon(Icons.Default.ExpandMore, null, modifier = Modifier.size(18.dp))
                },
                modifier = Modifier.weight(1f),
            )
        }
    }

    if (showVehicleSheet) {
        ModalBottomSheet(onDismissRequest = { showVehicleSheet = false }) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    stringResource(R.string.filter_vehicle),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(8.dp))
                FilterSheetOption(
                    label = stringResource(R.string.filter_all_vehicles),
                    selected = selectedVehicleId == "ALL",
                    onClick = {
                        onVehicleSelect("ALL")
                        showVehicleSheet = false
                    },
                )
                vehicles.forEach { vehicle ->
                    FilterSheetOption(
                        label = vehicle.name,
                        caption = vehicle.type,
                        selected = vehicle.id == selectedVehicleId,
                        onClick = {
                            onVehicleSelect(vehicle.id)
                            showVehicleSheet = false
                        },
                    )
                }
            }
        }
    }

    if (showPeriodSheet) {
        ModalBottomSheet(onDismissRequest = { showPeriodSheet = false }) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    stringResource(R.string.filter_period),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(8.dp))
                periods.forEach { (key, label) ->
                    FilterSheetOption(
                        label = label,
                        selected = key == periodKey,
                        onClick = {
                            showPeriodSheet = false
                            if (key == "custom") onCustomRange() else onPeriodSelect(key)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun FilterSheetOption(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    caption: String? = null,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyLarge)
            if (caption != null) {
                Text(
                    caption,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private fun periodChipLabel(key: String, bounds: PeriodFilter): String = when (key) {
    "all" -> "All time"
    "current_month" -> "This month"
    "last_30" -> "30 days"
    "last_90" -> "90 days"
    "custom" -> "${formatDate(bounds.start)} – ${formatDate(bounds.end)}"
    else -> bounds.label
}

// ---------------------------------------------------------------------------
// Sample notice
// ---------------------------------------------------------------------------

@Composable
private fun SampleModeNotice(
    sampleUsage: Int,
    sampleMaintenance: Int,
    sampleCalibration: Int,
    onRemove: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier.padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Default.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    "Sample data is showing",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    "$sampleUsage demo usage · $sampleMaintenance demo service · " +
                        "$sampleCalibration demo calibration. Marked [SAMPLE] and kept separate from your records.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TextButton(onClick = onRemove) { Text("Remove") }
        }
    }
}

// ---------------------------------------------------------------------------
// Vehicles
// ---------------------------------------------------------------------------

@Composable
private fun VehicleHomeCard(
    vehicle: Vehicle,
    stats: PeriodStats?,
    allTime: VehicleAllTimeStats?,
    range: RangeRecommendation.Result?,
    reminder: EvaluatedMaintenance?,
    servicePlan: com.fleetpulse.app.domain.ServiceSchedule.Plan?,
    hasUsage: Boolean,
    onOpen: () -> Unit,
    onLog: () -> Unit,
    onService: () -> Unit,
) {
    val isEv = vehicle.energySource == SOURCE_ELECTRICITY
    val unit = DashboardPresentation.efficiencyUnit(vehicle)
    val serviceWarning = reminder?.takeIf {
        it.pending && (it.status == "Overdue" || it.status == "Due Soon")
    }
    // Derived schedules feed the same card when no manual reminder already
    // covers the job, so Home never hides an automatic due point.
    val coveredByManual = reminder?.pending == true &&
        reminder.entry.category.equals(servicePlan?.category ?: "", ignoreCase = true)
    val scheduleWarning = servicePlan?.takeIf {
        it.started && !coveredByManual && (it.status == "Overdue" || it.status == "Due Soon")
    }
    val entriesInPeriod = (stats?.entriesCount ?: 0) > 0
    val runningCost = stats?.takeIf { entriesInPeriod }?.totalRunningCost
    val runningCostPerKm = stats?.runningCostPerKm
    val latestEfficiency = allTime?.latestValidMileage

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpen, onClickLabel = "Open ${vehicle.name} in the Garage")
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(38.dp)
                        .background(parseColor(vehicle.color).copy(alpha = 0.14f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    VehicleDot(vehicle.color, 15.dp)
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        vehicle.name + if (vehicle.isSample) "  ·  SAMPLE" else "",
                        style = MaterialTheme.typography.titleMedium,
                        color = if (vehicle.isSample) FleetTheme.statusColors.warning else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        "${vehicle.type} · ${vehicle.energySource}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Icon(
                    Icons.Default.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }

            if (hasUsage) {
                AdaptiveKpiRow(
                    first = {
                        MiniMetric(
                            label = "Distance",
                            value = if (entriesInPeriod) "${formatNum(stats?.distance ?: 0.0, 0)} km" else "—",
                            caption = if (entriesInPeriod) "This period" else "Not in this period",
                        )
                    },
                    second = {
                        MiniMetric(
                            label = "Running cost",
                            value = runningCost?.let { formatINR(it, 0) } ?: "—",
                            caption = when {
                                !entriesInPeriod -> "Not in this period"
                                runningCostPerKm != null -> formatINR(runningCostPerKm, 2) + "/km"
                                else -> "No cost basis yet"
                            },
                        )
                    },
                )
            }

            Text(
                when {
                    !hasUsage -> "No usage logged yet — your first fill or charge unlocks distance, cost and mileage."
                    latestEfficiency != null -> "Verified efficiency: ${formatNum(latestEfficiency, 1)} $unit"
                    else -> "Verified efficiency: not available yet"
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (!hasUsage || latestEfficiency == null) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    FleetTheme.statusColors.success
                },
                fontWeight = if (latestEfficiency != null) FontWeight.SemiBold else FontWeight.Normal,
            )

            val rangeAvailable = range as? RangeRecommendation.Result.Available
            if (rangeAvailable != null) {
                val isEv = vehicle.energySource == SOURCE_ELECTRICITY
                Text(
                    "Estimated range ≈ ${formatNum(rangeAvailable.remainingRangeKm, 1)} km remaining " +
                        "of ≈ ${formatNum(rangeAvailable.fullRangeKm, 1)} km " +
                        (if (isEv) "full-battery" else "full-tank") +
                        " · usable ≈ ${formatNum(rangeAvailable.usableRangeKm, 1)} km",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "Reserve ${formatNum(rangeAvailable.reservePercent, 0)}% ≈ " +
                        "${formatNum(rangeAvailable.reservedRangeKm, 1)} km" +
                        rangeAvailable.recommendedOdometerKm?.let { odo ->
                            " · ${if (isEv) "charge" else "refuel"} by ≈ ${formatNum(odo, 0)} km"
                        }.orEmpty(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (serviceWarning != null || scheduleWarning != null) {
                val warningStatus = serviceWarning?.status ?: scheduleWarning?.status.orEmpty()
                val warningCategory = serviceWarning?.entry?.category ?: scheduleWarning?.category.orEmpty()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.Warning,
                        contentDescription = null,
                        tint = if (warningStatus == "Overdue") FleetTheme.statusColors.danger else FleetTheme.statusColors.warning,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "$warningStatus · $warningCategory",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (warningStatus == "Overdue") FleetTheme.statusColors.danger else FleetTheme.statusColors.warning,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            AdaptiveActionRow {
                Button(onClick = onLog, shape = RoundedCornerShape(12.dp)) {
                    Icon(Icons.Default.Add, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (isEv) "Log charge" else "Log fuel")
                }
                if (serviceWarning != null || scheduleWarning != null) {
                    OutlinedButton(onClick = onService, shape = RoundedCornerShape(12.dp)) {
                        Text("Service")
                    }
                }
            }
        }
    }
}

@Composable
private fun FirstStepCard(vehicle: Vehicle, onLog: () -> Unit) {
    SectionCard(title = "Your first step", subtitle = "One entry is all you need to begin") {
        Text(
            "Log a fuel fill or full charge with the odometer reading. " +
                "A second full fill gives your first verified mileage — FleetPulse only calls a result " +
                "verified when it comes from a full-to-full stretch.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Button(onClick = onLog, shape = RoundedCornerShape(12.dp)) {
            Icon(Icons.Default.Add, null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                if (vehicle.energySource == SOURCE_ELECTRICITY) {
                    "Log first charge for ${vehicle.name}"
                } else {
                    "Log first refill for ${vehicle.name}"
                },
            )
        }
    }
}

// ---------------------------------------------------------------------------
// What needs attention
// ---------------------------------------------------------------------------

@Composable
private fun AttentionSection(
    items: List<DashboardPresentation.AttentionItem>,
    vehicles: List<Vehicle>,
    onReviewData: () -> Unit,
    onOpenMaintenance: () -> Unit,
    onLogVehicle: (Vehicle) -> Unit,
    onOpenVehicle: (String) -> Unit,
) {
    SectionHeading(
        title = "What needs attention",
        subtitle = "Only the items that need a decision",
    )
    SectionCard {
        items.forEachIndexed { index, item ->
            if (index > 0) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
            AttentionRow(
                item = item,
                vehicle = item.vehicleId?.let { id -> vehicles.firstOrNull { it.id == id } },
                onReviewData = onReviewData,
                onOpenMaintenance = onOpenMaintenance,
                onLogVehicle = onLogVehicle,
                onOpenVehicle = onOpenVehicle,
            )
        }
    }
}

@Composable
private fun AttentionRow(
    item: DashboardPresentation.AttentionItem,
    vehicle: Vehicle?,
    onReviewData: () -> Unit,
    onOpenMaintenance: () -> Unit,
    onLogVehicle: (Vehicle) -> Unit,
    onOpenVehicle: (String) -> Unit,
) {
    val tint = when (item.severity) {
        DashboardPresentation.Severity.CRITICAL -> FleetTheme.statusColors.danger
        DashboardPresentation.Severity.WARNING -> FleetTheme.statusColors.warning
        DashboardPresentation.Severity.INFO -> FleetTheme.statusColors.info
    }
    val icon = when (item.action) {
        DashboardPresentation.Action.OPEN_MAINTENANCE -> Icons.Default.Build
        DashboardPresentation.Action.LOG_ENTRY -> Icons.AutoMirrored.Filled.DirectionsBike
        else -> Icons.Default.Info
    }
    val onAction: (() -> Unit)? = when (item.action) {
        DashboardPresentation.Action.REVIEW_DATA -> onReviewData
        DashboardPresentation.Action.OPEN_MAINTENANCE -> onOpenMaintenance
        DashboardPresentation.Action.LOG_ENTRY -> vehicle?.let { { onLogVehicle(it) } }
        DashboardPresentation.Action.OPEN_VEHICLE -> item.vehicleId?.let { id -> { onOpenVehicle(id) } }
        null -> null
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Box(
            Modifier
                .size(34.dp)
                .background(tint.copy(alpha = 0.13f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                item.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                item.detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (onAction != null && item.actionLabel != null) {
            TextButton(onClick = onAction, contentPadding = PaddingValues(horizontal = 8.dp)) {
                Text(item.actionLabel)
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Running summary
// ---------------------------------------------------------------------------

@Composable
private fun RunningSummaryCard(
    totals: CalcEngine.FleetTotals,
    vehicleCount: Int,
    hasUsageInPeriod: Boolean,
    hasEnergySpendInPeriod: Boolean,
    hasElectricVehicle: Boolean,
    maintenanceCount: Int,
    periodLabel: String,
    periodKey: String,
    onShowAllTime: () -> Unit,
    onOpenAnalysis: () -> Unit,
) {
    SectionCard(
        title = "Running summary",
        subtitle = "$periodLabel · $vehicleCount ${if (vehicleCount == 1) "vehicle" else "vehicles"}",
        trailing = {
            TextButton(onClick = onOpenAnalysis) {
                Text(stringResource(R.string.dashboard_view_analysis))
            }
        },
    ) {
        if (!hasUsageInPeriod) {
            Text(
                "No usage in this period. Choose All time or log an entry to see a summary.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (periodKey != "all") {
                TextButton(onClick = onShowAllTime) { Text("Show all time") }
            }
            return@SectionCard
        }

        AdaptiveKpiRow(
            first = {
                SummaryMetric(
                    label = "Distance",
                    value = "${formatNum(totals.distance, 0)} km",
                    caption = "Selected period",
                )
            },
            second = {
                SummaryMetric(
                    label = "Running cost",
                    value = totals.runningCostPerKm?.let { formatINR(it, 2) + "/km" } ?: "—",
                    caption = totals.runningCostPerKm?.let {
                        "Total ${formatINR(totals.runningCost, 0)}"
                    } ?: "No cost basis yet",
                )
            },
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        if (hasEnergySpendInPeriod) {
            SummaryLine(
                label = "Energy paid",
                value = formatINR(totals.electricitySpend + totals.petrolSpend, 0),
                caption = buildList {
                    if (hasElectricVehicle) add("Electricity ${formatINR(totals.electricitySpend, 0)}")
                    if (!hasElectricVehicle || totals.petrolSpend > 0) {
                        add("Fuel ${formatINR(totals.petrolSpend, 0)}")
                    }
                }.joinToString(" · "),
            )
        } else {
            Text(
                "No fuel or charging spend in this period.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (hasElectricVehicle && (totals.batteryWear > 0 || totals.distance > 0)) {
            SummaryLine(
                label = "Battery wear",
                value = formatINR(totals.batteryWear, 0),
                caption = "Estimated allowance for replacement cost — not money paid this period",
                valueColor = FleetTheme.statusColors.accent,
            )
        }

        if (vehicleCount > 1 && totals.mostEconomical != null) {
            SummaryLine(
                label = "Most economical",
                value = totals.mostEconomical.vehicle.name,
                caption = formatINR(totals.mostEconomical.runningCostPerKm, 2) +
                    "/km including estimated battery wear",
                valueColor = FleetTheme.statusColors.success,
            )
        }

        totals.evSavings?.let { savings ->
            SummaryLine(
                label = "EV vs petrol savings",
                value = formatINR(savings, 0),
                caption = "Across ${formatNum(totals.evDistance, 0)} electric km at actual mixed prices",
                valueColor = if (savings >= 0) FleetTheme.statusColors.success else FleetTheme.statusColors.danger,
            )
        }

        if (maintenanceCount > 0) {
            SummaryLine(
                label = "Maintenance",
                value = formatINR(totals.maintenanceSpend, 0),
                caption = "Service spend is separate and not included in running cost",
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Mileage and efficiency
// ---------------------------------------------------------------------------

@Composable
private fun MileageSection(
    vehicles: List<Vehicle>,
    evaluation: com.fleetpulse.app.domain.EvalResult,
    priceHistory: List<com.fleetpulse.app.data.db.PriceEntry>,
    settings: SettingsEntity,
    onRecordReserve: (String) -> Unit,
) {
    SectionCard(
        title = "Mileage & efficiency",
        subtitle = "Verified full-to-full results; alternative estimates are labelled",
    ) {
        vehicles.forEachIndexed { index, vehicle ->
            if (index > 0) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
            MileageVehicleBlock(
                vehicle = vehicle,
                stats = evaluation.periodStatsByVehicle[vehicle.id],
                allTime = evaluation.vehicleAllTimeStats[vehicle.id],
                bep = if (vehicle.energySource == SOURCE_ELECTRICITY) {
                    OwnershipCost.breakEvenPlan(
                        vehicle = vehicle,
                        allTime = evaluation.vehicleAllTimeStats[vehicle.id],
                        priceHistory = priceHistory,
                        referenceDate = LocalDate.now(),
                        settings = settings,
                    )
                } else {
                    null
                },
                reserve = evaluation.reserveByVehicle[vehicle.id],
                onRecordReserve = { onRecordReserve(vehicle.id) },
            )
        }
    }
}

@Composable
private fun MileageVehicleBlock(
    vehicle: Vehicle,
    stats: PeriodStats?,
    allTime: VehicleAllTimeStats?,
    bep: BreakEvenResult?,
    reserve: com.fleetpulse.app.domain.ReserveMileage.Summary?,
    onRecordReserve: () -> Unit,
) {
    val isEv = vehicle.energySource == SOURCE_ELECTRICITY
    val unit = DashboardPresentation.efficiencyUnit(vehicle)
    val latest = allTime?.latestValidMileage
    val results = allTime?.validStretchesCount ?: 0

    Row(verticalAlignment = Alignment.CenterVertically) {
        VehicleDot(vehicle.color, 12.dp)
        Spacer(Modifier.width(8.dp))
        Text(
            vehicle.name,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f),
        )
        Text(
            unit,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    if (latest != null) {
        Row(Modifier.fillMaxWidth()) {
            MetricCell("Latest verified", formatNum(latest, 1), Modifier.weight(1f))
            MetricCell(
                "All-time average",
                allTime?.allTimeAvgKmPerCharge?.let { formatNum(it, 1) } ?: "—",
                Modifier.weight(1f),
            )
            MetricCell("Results", results.toString(), Modifier.weight(1f))
        }
        stats?.verifiedEfficiency?.let { verified ->
            Text(
                "Verified this period: ${formatNum(verified, 2)} ${if (isEv) "km/kWh" else "km/L"}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    } else {
        Text(
            "No verified full-to-full result yet.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        DashboardPresentation.mileageGuidance(vehicle, allTime)?.let { guidance ->
            Text(
                guidance,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (stats?.efficiencyBasis == "Provisional" && stats.efficiencyUsed != null) {
            Text(
                "Provisional ${formatNum(stats.efficiencyUsed, 2)} ${if (isEv) "km/kWh" else "km/L"} " +
                    "— distance ÷ energy, not a full-to-full result.",
                style = MaterialTheme.typography.labelSmall,
                color = FleetTheme.statusColors.warning,
            )
        }
    }

    if (isEv && bep != null) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    "EV vs petrol payback",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    when (bep) {
                        is BreakEvenResult.Plan -> {
                            val plan = bep.plan
                            val days = if (plan.paybackDays < 1) {
                                "<1 day"
                            } else {
                                "${formatNum(plan.paybackDays, 0)} days"
                            }
                            "$days to recover · ${formatINR(plan.savingsPerKm, 2)}/km saving · " +
                                "${formatNum(plan.actualDailyAvgKm, 1)} km/day actual"
                        }
                        is BreakEvenResult.Insufficient -> "Not available yet — the info action lists what is missing"
                        is BreakEvenResult.NotViable -> "Not recovered at the current prices and efficiency"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (bep is BreakEvenResult.Plan) FleetTheme.statusColors.success else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            BreakEvenExplainerButton(result = bep, vehicle = vehicle)
        }
    }

    if (!isEv && reserve != null) {
        ReserveMileageRow(summary = reserve, onRecord = onRecordReserve)
    }
}

// ---------------------------------------------------------------------------
// Detailed analytics links
// ---------------------------------------------------------------------------

@Composable
private fun DetailedAnalyticsCard(
    onOpenAnalysis: (String) -> Unit,
    onOpenUsage: () -> Unit,
) {
    SectionCard(
        title = "Detailed analytics",
        subtitle = "Full charts and history are kept in Analysis, not repeated here",
    ) {
        AnalyticsLinkRow(
            icon = Icons.Default.Insights,
            title = "Distance & usage",
            subtitle = "Distance by vehicle, monthly trends, upcoming refuel or charge",
            onClick = { onOpenAnalysis("usage") },
        )
        AnalyticsLinkRow(
            icon = Icons.Default.AccountBalanceWallet,
            title = "Running costs",
            subtitle = "Cost per km, monthly spend, running-cost split, EV vs petrol",
            onClick = { onOpenAnalysis("costs") },
        )
        AnalyticsLinkRow(
            icon = Icons.Default.Speed,
            title = "Mileage & efficiency",
            subtitle = "Fuel mileage, EV efficiency and historical trends",
            onClick = { onOpenAnalysis("mileage") },
        )
        AnalyticsLinkRow(
            icon = Icons.Default.BatteryChargingFull,
            title = "Battery & energy",
            subtitle = "Battery wear, estimated SoH, measured vs estimated energy, tariffs",
            onClick = { onOpenAnalysis("energy") },
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        TextButton(onClick = onOpenUsage) { Text("Open the full usage log") }
    }
}

@Composable
private fun AnalyticsLinkRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick, onClickLabel = title)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(34.dp)
                .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(
                subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Icon(
            Icons.Default.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
    }
}

// ---------------------------------------------------------------------------
// Small shared pieces
// ---------------------------------------------------------------------------

@Composable
private fun SectionHeading(
    title: String,
    subtitle: String,
    trailing: (@Composable () -> Unit)? = null,
) {
    AdaptiveHeaderRow(
        primary = {
            Column {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        trailing = trailing,
    )
}

@Composable
private fun MiniMetric(
    label: String,
    value: String,
    caption: String,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            value,
            style = MaterialTheme.typography.titleMedium,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            caption,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun MetricCell(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            value,
            style = MaterialTheme.typography.titleMedium,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun SummaryMetric(
    label: String,
    value: String,
    caption: String,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            value,
            style = MaterialTheme.typography.headlineSmall,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            caption,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SummaryLine(
    label: String,
    value: String,
    caption: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    Column {
        LabelValueRow(label = label, value = value, valueColor = valueColor)
        Text(
            caption,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun CustomRangeDialog(
    initialFrom: String,
    initialTo: String,
    onDismiss: () -> Unit,
    onApply: (String, String) -> Unit,
) {
    var from by remember { mutableStateOf(initialFrom) }
    var to by remember { mutableStateOf(initialTo) }
    ScrollableDialog(
        onDismissRequest = onDismiss,
        title = "Custom date range",
        actions = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onDismiss) { Text("Cancel") }
                Spacer(Modifier.width(8.dp))
                TextButton(onClick = { onApply(from, to) }) { Text("Apply") }
            }
        },
    ) {
        com.fleetpulse.app.ui.components.AppDateField("From", from, { from = it })
        com.fleetpulse.app.ui.components.AppDateField("To", to, { to = it })
    }
}
