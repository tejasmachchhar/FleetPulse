package com.fleetpulse.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsBike
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.fleetpulse.app.R
import com.fleetpulse.app.data.db.SOURCE_ELECTRICITY
import com.fleetpulse.app.data.db.SOURCE_PETROL
import com.fleetpulse.app.data.db.SOURCE_DIESEL
import com.fleetpulse.app.data.db.SOURCE_CNG
import com.fleetpulse.app.data.db.SOURCE_LPG
import com.fleetpulse.app.data.db.SOURCE_HYBRID
import com.fleetpulse.app.data.db.UsageEntry
import com.fleetpulse.app.data.db.Vehicle
import com.fleetpulse.app.data.sync.ShareInvite
import com.fleetpulse.app.domain.EvalResult
import com.fleetpulse.app.domain.NumberText
import com.fleetpulse.app.domain.ReferenceSpecs
import com.fleetpulse.app.ui.components.AppDateField
import com.fleetpulse.app.ui.components.ConfirmDialog
import com.fleetpulse.app.ui.components.DecimalField
import com.fleetpulse.app.ui.components.bringIntoViewOnIme
import com.fleetpulse.app.ui.components.EmptyState
import com.fleetpulse.app.ui.components.FormSection
import com.fleetpulse.app.ui.components.LabelValueRow
import com.fleetpulse.app.ui.components.OwnershipAssumptionsFields
import com.fleetpulse.app.ui.components.OwnershipFormState
import com.fleetpulse.app.ui.components.ScrollableDialog
import com.fleetpulse.app.ui.components.ScreenHeader
import com.fleetpulse.app.ui.components.SectionCard
import com.fleetpulse.app.ui.MainViewModel
import com.fleetpulse.app.ui.SharingUiState
import com.fleetpulse.app.ui.referenceFor
import com.fleetpulse.app.ui.VehicleSharingUi
import com.fleetpulse.app.ui.components.VehicleDot
import com.fleetpulse.app.ui.components.formatDate
import com.fleetpulse.app.ui.components.formatINR
import com.fleetpulse.app.ui.components.formatNum
import com.fleetpulse.app.ui.components.parseColor
import java.time.LocalDate
import com.fleetpulse.app.ui.theme.FleetTheme

@Composable
fun VehiclesScreen(
    vm: MainViewModel,
    vehicles: List<Vehicle>,
    sharing: SharingUiState,
    focusVehicleId: String? = null,
    evaluation: EvalResult,
    nextId: () -> String,
    onSave: (Vehicle, Boolean) -> Boolean,
    onArchive: (String, Boolean) -> Unit,
    onDelete: (String, String) -> Unit,
    onAddEntry: (String) -> Unit,
    onShareVehicle: (String, String) -> Unit,
    onRefreshSharing: (String) -> Unit,
    onCreateInvitation: (String, String, String, (ShareInvite) -> Unit) -> Unit,
    onRevokeInvitation: (String, String) -> Unit,
    onRemoveMember: (String, String, String) -> Unit,
    onChangeRole: (String, String, String, String) -> Unit,
    onTransferOwnership: (String, String, String) -> Unit,
    onStopSharing: (String, String) -> Unit,
    onOpenInvitation: (String) -> Unit,
) {
    var editing by remember { mutableStateOf<Vehicle?>(null) }
    var archiveTarget by remember { mutableStateOf<Vehicle?>(null) }
    var deleteTarget by remember { mutableStateOf<Vehicle?>(null) }
    var showArchived by remember { mutableStateOf(false) }
    var showArchiveInfo by remember { mutableStateOf(false) }
    var specsTarget by remember { mutableStateOf<Vehicle?>(null) }
    var relinkTarget by remember { mutableStateOf<Vehicle?>(null) }
    var manageTarget by remember { mutableStateOf<Vehicle?>(null) }
    var joinShared by remember { mutableStateOf(false) }

    val active = vehicles.filter { !it.archived }
    val archived = vehicles.filter { it.archived }
    val listState = rememberLazyListState()

    // Home can open a specific vehicle: scroll to its card so the tap has an
    // obvious result instead of landing at the top of the list.
    LaunchedEffect(focusVehicleId, active) {
        val target = focusVehicleId ?: return@LaunchedEffect
        val index = active.indexOfFirst { it.id == target }
        if (index >= 0) listState.animateScrollToItem(index + 1)
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            ScreenHeader(
                title = stringResource(R.string.vehicles_title),
                subtitle = stringResource(R.string.vehicles_count, active.size, archived.size),
                actions = {
                    TextButton(onClick = { joinShared = true }) {
                        Text("Join shared")
                    }
                    // One primary add affordance per screen: the header button is
                    // the only one here (the global quick-entry FAB is hidden on
                    // this destination).
                    if (active.isNotEmpty()) {
                        Button(
                            onClick = { vm.setCreating(true) },
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(Icons.Default.Add, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(stringResource(R.string.vehicles_add))
                        }
                    }
                },
            )
        }

        if (active.isEmpty()) {
            item {
                EmptyState(
                    icon = Icons.Default.DirectionsBike,
                    title = stringResource(R.string.vehicles_empty_title),
                    message = stringResource(R.string.vehicles_empty_message),
                    actionLabel = stringResource(R.string.vehicles_empty_action),
                    onAction = { vm.setCreating(true) },
                )
            }
        }

        items(active, key = { it.id }) { v ->
            VehicleCard(
                vehicle = v,
                vehicleReference = sharing.referenceFor(v),
                sharing = sharing.vehicles[v.id],
                canWriteLogs = vm.canWriteVehicleLogs(v.id),
                canEditSetup = vm.canEditVehicleSetup(v.id),
                evaluation = evaluation,
                onEdit = { editing = v },
                onAddEntry = { onAddEntry(v.id) },
                onArchive = { archiveTarget = v },
                onSpecs = { specsTarget = v },
                onRelink = { relinkTarget = v },
                onManageSharing = { manageTarget = v },
            )
        }

        if (archived.isNotEmpty()) {
            item {
                TextButton(onClick = { showArchived = !showArchived }) {
                    Text(if (showArchived) "Hide archived vehicles" else "Show archived vehicles (${archived.size})")
                }
            }
            if (showArchived) {
                items(archived, key = { "arch-" + it.id }) { v ->
                    ArchivedVehicleCard(
                        vehicle = v,
                        vehicleReference = sharing.referenceFor(v),
                        canRestore = vm.canEditVehicleSetup(v.id),
                        canDelete = vm.canDeleteVehicle(v.id),
                        onRestore = { onArchive(v.id, false) },
                        onDelete = { deleteTarget = v },
                    )
                }
            }
        }

        if (active.isNotEmpty()) {
            item {
                TextButton(onClick = { showArchiveInfo = true }) {
                    Text(stringResource(R.string.vehicles_archive_help))
                }
            }
        }
    }

    if (editing != null) {
        val target = editing
        val targetSharing = target?.let { sharing.vehicles[it.id] }
        VehicleEditorDialog(
            existing = target,
            suggestedId = remember { nextId() },
            canDelete = vehicles.size > 1 &&
                (targetSharing == null ||
                    (!targetSharing.isShared && !targetSharing.isRevoked &&
                        !targetSharing.isUnverified)),
            onDismiss = {
                editing = null
            },
            onSave = { v, isNew ->
                if (onSave(v, isNew)) {
                    editing = null
                    true
                } else {
                    false
                }
            },
            onDelete = {
                editing = null
                deleteTarget = target
            },
        )
    }

    specsTarget?.let { vehicle ->
        VehicleSpecsDialog(vehicle = vehicle, onDismiss = { specsTarget = null })
    }

    relinkTarget?.let { vehicle ->
        ReferenceRelinkDialog(
            vehicle = vehicle,
            databaseVersion = vm.referenceDatabaseVersion.value
                ?: vehicle.referenceDatabaseVersion
                ?: "bundled",
            onSearch = { query -> vm.vehicleReference.loadAllCatalogEntries() },
            onLoadRecord = { vm.vehicleReference.loadVehicleRecord(it) },
            onDismiss = { relinkTarget = null },
            onApply = { updated ->
                if (onSave(updated, false)) relinkTarget = null
            },
        )
    }

    archiveTarget?.let { v ->
        ConfirmDialog(
            title = "Archive ${v.name}?",
            message = "The vehicle disappears from active dashboards but all its history is preserved. " +
                "You can restore it any time from the archived list.",
            confirmLabel = if (v.archived) "Restore" else "Archive",
            onConfirm = { onArchive(v.id, !v.archived) },
            onDismiss = { archiveTarget = null },
        )
    }

    deleteTarget?.let { v ->
        val endedSharing = sharing.vehicles[v.id]?.isRevoked == true
        val unverifiedSharing = sharing.vehicles[v.id]?.isUnverified == true
        ConfirmDialog(
            title = "Delete ${v.name} permanently?",
            message = if (endedSharing) {
                "Access to this shared vehicle ended. Any changes saved on this device that were " +
                    "not uploaded will be lost permanently. Export a backup from Data management " +
                    "first if you need them. Deleting also removes this vehicle's local usage, " +
                    "service and calibration history."
            } else if (unverifiedSharing) {
                "This restored shared vehicle hasn't been verified by cloud sync yet. " +
                    "Export a backup from More → Data management before deleting anything. " +
                    "Deleting also removes this vehicle's local history."
            } else {
                "This deletes the vehicle AND its ${evaluation.evaluatedUsage.count { it.entry.vehicleId == v.id }} usage entries, " +
                    "${evaluation.evaluatedMaintenance.count { it.entry.vehicleId == v.id }} service records and calibration points. " +
                    "This cannot be undone. Export a backup first if you need the history."
            },
            confirmLabel = "Delete permanently",
            destructive = true,
            onConfirm = {
                onDelete(v.id, v.name)
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null },
        )
    }

    manageTarget?.let { vehicle ->
        VehicleSharingDialog(
            vehicle = vehicle,
            sharing = sharing.vehicles[vehicle.id],
            state = sharing,
            onDismiss = { manageTarget = null },
            onShareVehicle = onShareVehicle,
            onRefresh = onRefreshSharing,
            onCreateInvitation = onCreateInvitation,
            onRevokeInvitation = onRevokeInvitation,
            onRemoveMember = onRemoveMember,
            onChangeRole = onChangeRole,
            onTransferOwnership = onTransferOwnership,
            onStopSharing = onStopSharing,
        )
    }

    if (joinShared) {
        var code by remember { mutableStateOf("") }
        ScrollableDialog(
            onDismissRequest = { joinShared = false },
            title = "Join a shared vehicle",
            contentSpacing = 10.dp,
            actions = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = { joinShared = false }) { Text("Cancel") }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val raw = code.trim()
                            joinShared = false
                            onOpenInvitation(raw)
                        },
                        enabled = code.isNotBlank(),
                        shape = RoundedCornerShape(12.dp),
                    ) { Text("Continue") }
                }
            },
        ) {
            Text(
                "Paste the invitation link or code the owner sent you. " +
                    "You need to be signed in with cloud sync enabled.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(
                value = code,
                onValueChange = { code = it },
                label = { Text("Invitation link or code") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
            )
        }
    }

    if (showArchiveInfo) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showArchiveInfo = false },
            title = { Text(stringResource(R.string.vehicles_archive_help)) },
            text = { Text(stringResource(R.string.vehicles_archive_help_body)) },
            confirmButton = {
                TextButton(onClick = { showArchiveInfo = false }) { Text("Got it") }
            },
        )
    }
}

@Composable
private fun VehicleCard(
    vehicle: Vehicle,
    vehicleReference: String,
    sharing: VehicleSharingUi?,
    canWriteLogs: Boolean,
    canEditSetup: Boolean,
    evaluation: EvalResult,
    onEdit: () -> Unit,
    onAddEntry: () -> Unit,
    onArchive: () -> Unit,
    onSpecs: () -> Unit,
    onRelink: () -> Unit,
    onManageSharing: () -> Unit,
) {
    val allTime = evaluation.vehicleAllTimeStats[vehicle.id]
    val period = evaluation.periodStatsByVehicle[vehicle.id]
    val isEv = vehicle.energySource == SOURCE_ELECTRICITY
    val lastEntry: UsageEntry? = evaluation.evaluatedUsage
        .filter { it.entry.vehicleId == vehicle.id }
        .maxByOrNull { it.entry.date }
        ?.entry

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(42.dp)
                        .background(parseColor(vehicle.color).copy(alpha = 0.14f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    VehicleDot(vehicle.color, 16.dp)
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        vehicle.name + if (vehicle.isSample) "  ·  SAMPLE" else "",
                        style = MaterialTheme.typography.titleMedium,
                        color = if (vehicle.isSample) FleetTheme.statusColors.warning else MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        "$vehicleReference · ${vehicle.type} · ${vehicle.regNo.ifBlank { "No registration" }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (sharing != null && sharing.isShared) {
                        Text(
                            "Shared · " + if (sharing.isOwner) {
                                "owner · ${sharing.members.size} member(s)"
                            } else {
                                "${roleLabel(sharing.role)} · shared by ${sharing.ownerLabel} · " +
                                    "${sharing.members.size} member(s)"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = FleetTheme.statusColors.info,
                        )
                    } else if (sharing != null && sharing.isUnverified) {
                        Text(
                            "Restored shared vehicle · sync to verify access (read-only)",
                            style = MaterialTheme.typography.labelSmall,
                            color = FleetTheme.statusColors.warning,
                        )
                    } else if (sharing != null && sharing.isRevoked) {
                        Text(
                            "Shared access ended · local copy preserved for review/export",
                            style = MaterialTheme.typography.labelSmall,
                            color = FleetTheme.statusColors.warning,
                        )
                    }
                    if (sharing != null && sharing.hasUnsyncedChanges) {
                        val pending = sharing.pendingCount
                        val failed = sharing.failedCount
                        Text(
                            buildString {
                                if (pending > 0) append("$pending waiting to sync")
                                if (failed > 0) {
                                    if (isNotEmpty()) append(" · ")
                                    append("$failed couldn't upload")
                                }
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (failed > 0) FleetTheme.statusColors.danger else FleetTheme.statusColors.warning,
                        )
                    }
                }
                IconButton(onClick = onEdit, enabled = canEditSetup) {
                    Icon(Icons.Default.Edit, "Edit ${vehicle.name}")
                }
                IconButton(onClick = onArchive, enabled = canEditSetup) {
                    Icon(Icons.Default.Archive, "Archive ${vehicle.name}")
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                MiniMetric("Odometer", "${formatNum(allTime?.currentOdometer ?: vehicle.initialOdometer, 0)} km", Modifier.weight(1f))
                MiniMetric(
                    "Running cost",
                    period?.runningCostPerKm?.let { formatINR(it, 2) + "/km" } ?: "—",
                    Modifier.weight(1f),
                )
                MiniMetric(
                    "Period distance",
                    "${formatNum(period?.distance ?: 0.0, 0)} km",
                    Modifier.weight(1f),
                )
            }

            if (isEv) {
                LabelValueRow(
                    "Battery",
                    "${formatNum(vehicle.batteryCapacity, 2)} kWh · ${vehicle.chargeCycles ?: 0} cycles · " +
                        "${formatNum(vehicle.batteryLifeYears, 0)} yr",
                )
                LabelValueRow(
                    "Wear estimate",
                    "${formatINR(allTime?.batteryWearCostPerKm ?: 0.0, 2)}/km · " +
                        "${allTime?.kmPerChargeSource ?: "rated"}",
                )
                LabelValueRow(
                    "Latest verified",
                    allTime?.latestValidMileage?.let { "${formatNum(it, 1)} km/charge" } ?: "No verified stretch yet",
                )
                LabelValueRow(
                    "All-time average",
                    allTime?.allTimeAvgKmPerCharge?.let { "${formatNum(it, 1)} km/charge" } ?: "Not enough verified stretches",
                )
                if (period?.efficiencyBasis == "Provisional" && period.efficiencyUsed != null) {
                    LabelValueRow(
                        "Provisional period",
                        "${formatNum(period.efficiencyUsed, 1)} km/kWh",
                        FleetTheme.statusColors.warning,
                    )
                }
            } else {
                LabelValueRow("Tank", "${formatNum(vehicle.tankCapacity, 1)} L")
                LabelValueRow(
                    "Latest verified",
                    allTime?.latestValidMileage?.let { "${formatNum(it, 1)} km/L" } ?: "No verified stretch yet",
                )
                LabelValueRow(
                    "All-time average",
                    allTime?.allTimeAvgKmPerCharge?.let { "${formatNum(it, 1)} km/L" } ?: "Not enough verified stretches",
                )
                if (period?.efficiencyBasis == "Provisional" && period.efficiencyUsed != null) {
                    LabelValueRow(
                        "Provisional period",
                        "${formatNum(period.efficiencyUsed, 2)} km/L",
                        FleetTheme.statusColors.warning,
                    )
                }
            }
            LabelValueRow(
                "Last entry",
                lastEntry?.let { "${formatDate(it.date)} · ${it.fillType}" } ?: "No usage logged yet",
            )
            ReferenceSpecs.compactLine(vehicle)?.let { specs ->
                LabelValueRow("Reference", specs)
            }

            if (sharing?.isViewer == true) {
                Text(
                    "Viewer access · read-only. Ask the owner for editor access to log entries.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else if (sharing?.isShared == true && !sharing.isOwner) {
                Text(
                    "Editor access · you can add entries and edit or delete your own entries.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onAddEntry,
                    enabled = canWriteLogs,
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(Icons.Default.Add, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Log usage")
                }
                OutlinedButton(
                    onClick = onEdit,
                    enabled = canEditSetup,
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text("Edit setup")
                }
                OutlinedButton(onClick = onSpecs, shape = RoundedCornerShape(12.dp)) {
                    Text("Specs")
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onRelink,
                    enabled = canEditSetup,
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text("Reference")
                }
                OutlinedButton(onClick = onManageSharing, shape = RoundedCornerShape(12.dp)) {
                    Text(
                        when {
                            sharing == null || sharing.isStopped -> "Share vehicle"
                            sharing.isShared -> "Manage sharing"
                            else -> "Sharing details"
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniMetric(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun ArchivedVehicleCard(
    vehicle: Vehicle,
    vehicleReference: String,
    canRestore: Boolean,
    canDelete: Boolean,
    onRestore: () -> Unit,
    onDelete: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(16.dp),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            VehicleDot(vehicle.color)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    vehicle.name + if (vehicle.isSample) "  ·  SAMPLE" else "",
                    style = MaterialTheme.typography.titleSmall,
                    color = if (vehicle.isSample) FleetTheme.statusColors.warning else MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    "$vehicleReference · archived",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onRestore, enabled = canRestore) {
                Icon(Icons.Default.Unarchive, "Restore ${vehicle.name}")
            }
            IconButton(onClick = onDelete, enabled = canDelete) {
                Icon(Icons.Default.Delete, "Delete ${vehicle.name}", tint = FleetTheme.statusColors.danger)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VehicleEditorDialog(
    existing: Vehicle?,
    suggestedId: String,
    canDelete: Boolean,
    onDismiss: () -> Unit,
    onSave: (Vehicle, Boolean) -> Boolean,
    onDelete: () -> Unit,
) {
    val isNew = existing == null
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var id by remember { mutableStateOf(existing?.id ?: suggestedId) }
    var type by remember { mutableStateOf(existing?.type ?: "Electric Bike") }
    var source by remember { mutableStateOf(existing?.energySource ?: SOURCE_ELECTRICITY) }
    var regNo by remember { mutableStateOf(existing?.regNo ?: "") }
    var purchaseDate by remember { mutableStateOf(existing?.purchaseDate ?: LocalDate.now().toString()) }
    var initialOdo by remember { mutableStateOf(existing?.initialOdometer?.let { NumberText.plain(it) } ?: "0") }
    var batteryCapacity by remember { mutableStateOf(existing?.batteryCapacity?.let { NumberText.plain(it) } ?: "") }
    var batteryRate by remember { mutableStateOf(existing?.batteryRate?.let { NumberText.plain(it) } ?: "") }
    var batteryLife by remember { mutableStateOf(existing?.batteryLifeYears?.let { NumberText.plain(it) } ?: "") }
    var cycles by remember { mutableStateOf(existing?.chargeCycles?.toString() ?: "") }
    var ratedKm by remember { mutableStateOf(existing?.ratedKmPerCharge?.let { NumberText.plain(it) } ?: "") }
    var dailyKm by remember { mutableStateOf(existing?.dailyKmPlan?.let { NumberText.plain(it) } ?: "") }
    var acquisitionPrice by remember { mutableStateOf(existing?.acquisitionPriceInr?.let { NumberText.plain(it) } ?: "") }
    var comparableKmL by remember { mutableStateOf(existing?.comparablePetrolKmL?.let { NumberText.plain(it) } ?: "") }
    var ownershipForm by remember(existing?.id) { mutableStateOf(OwnershipFormState.from(existing)) }
    var tank by remember { mutableStateOf(existing?.tankCapacity?.let { NumberText.plain(it) } ?: "") }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }
    var color by remember { mutableStateOf(existing?.color ?: "#2563EB") }
    var showDelete by remember { mutableStateOf(false) }
    var category by remember { mutableStateOf(existing?.category ?: "two_wheeler") }
    var subcategory by remember { mutableStateOf(existing?.subcategory ?: "") }
    var trackingBasis by remember { mutableStateOf(existing?.trackingBasis ?: "distance_km") }
    var referenceRecordId by remember { mutableStateOf(existing?.referenceRecordId ?: "") }
    var referenceDatabaseVersion by remember { mutableStateOf(existing?.referenceDatabaseVersion ?: "") }
    var referenceRawJson by remember { mutableStateOf(existing?.referenceRawJson ?: "") }
    var referenceOverridesJson by remember { mutableStateOf(existing?.referenceOverridesJson ?: "") }
    var tankCapacityLiters by remember { mutableStateOf(existing?.tankCapacityLiters?.let { NumberText.plain(it) } ?: "") }
    var cargoCapacityLiters by remember { mutableStateOf(existing?.cargoCapacityLiters?.let { NumberText.plain(it) } ?: "") }
    var seatingCapacity by remember { mutableStateOf(existing?.seatingCapacity?.toString() ?: "") }
    var wheelCount by remember { mutableStateOf(existing?.wheelCount?.toString() ?: "") }
    var axleConfiguration by remember { mutableStateOf(existing?.axleConfiguration ?: "") }
    var powerKw by remember { mutableStateOf(existing?.powerKw?.let { NumberText.plain(it) } ?: "") }
    var engineDisplacementCc by remember { mutableStateOf(existing?.engineDisplacementCc?.let { NumberText.plain(it) } ?: "") }
    var torqueNm by remember { mutableStateOf(existing?.torqueNm?.let { NumberText.plain(it) } ?: "") }
    var engineOilGrade by remember { mutableStateOf(existing?.engineOilGrade ?: "") }
    var initialOperatingHours by remember { mutableStateOf(existing?.initialOperatingHours?.let { NumberText.plain(it) } ?: "") }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
            color = MaterialTheme.colorScheme.background,
        ) {
            Column(Modifier.fillMaxSize()) {
                ScreenHeader(
                    title = if (isNew) "Add vehicle" else "Edit ${existing?.name}",
                    subtitle = if (isNew) "Set up the vehicle once; costs update from usage logs" else existing?.id,
                    onBack = onDismiss,
                    actions = {
                        TextButton(
                            onClick = {
                                val vehicle = existing?.copy(
                                    id = id.trim(),
                                    name = name.trim(),
                                    type = type.trim().ifBlank { "Vehicle" },
                                    energySource = source,
                                    category = category,
                                    subcategory = subcategory,
                                    trackingBasis = trackingBasis,
                                    referenceRecordId = referenceRecordId,
                                    referenceDatabaseVersion = referenceDatabaseVersion,
                                    referenceRawJson = referenceRawJson,
                                    referenceOverridesJson = referenceOverridesJson,
                                    regNo = regNo.trim(),
                                    purchaseDate = purchaseDate,
                                    initialOdometer = NumberText.parse(initialOdo) ?: 0.0,
                                    batteryCapacity = if (source == SOURCE_ELECTRICITY) NumberText.parse(batteryCapacity) else existing?.batteryCapacity,
                                    batteryRate = if (source == SOURCE_ELECTRICITY) NumberText.parse(batteryRate) else existing?.batteryRate,
                                    batteryLifeYears = if (source == SOURCE_ELECTRICITY) NumberText.parse(batteryLife) else existing?.batteryLifeYears,
                                    chargeCycles = if (source == SOURCE_ELECTRICITY) cycles.toIntOrNull() else existing?.chargeCycles,
                                    ratedKmPerCharge = if (source == SOURCE_ELECTRICITY) NumberText.parse(ratedKm) else existing?.ratedKmPerCharge,
                                    dailyKmPlan = if (source == SOURCE_ELECTRICITY) NumberText.parse(dailyKm) else existing?.dailyKmPlan,
                                    acquisitionPriceInr = if (source == SOURCE_ELECTRICITY) NumberText.parse(acquisitionPrice) else existing?.acquisitionPriceInr,
                                    comparablePetrolKmL = if (source == SOURCE_ELECTRICITY) NumberText.parse(comparableKmL) else existing?.comparablePetrolKmL,
                                    tankCapacity = if (source == SOURCE_PETROL) NumberText.parse(tank) else existing?.tankCapacity,
                                    tankCapacityLiters = NumberText.parse(tankCapacityLiters),
                                    cargoCapacityLiters = NumberText.parse(cargoCapacityLiters),
                                    seatingCapacity = seatingCapacity.toIntOrNull(),
                                    wheelCount = wheelCount.toIntOrNull(),
                                    axleConfiguration = axleConfiguration.takeIf { it.isNotBlank() },
                                    powerKw = NumberText.parse(powerKw),
                                    engineDisplacementCc = NumberText.parse(engineDisplacementCc),
                                    torqueNm = NumberText.parse(torqueNm),
                                    engineOilGrade = engineOilGrade.takeIf { it.isNotBlank() },
                                    initialOperatingHours = NumberText.parse(initialOperatingHours),
                                    color = color,
                                    notes = notes.trim(),
                                    archived = existing?.archived ?: false,
                                    isSample = existing?.isSample ?: false,
                                ) ?: Vehicle(
                                    id = id.trim(),
                                    name = name.trim(),
                                    type = type.trim().ifBlank { "Vehicle" },
                                    energySource = source,
                                    category = category,
                                    subcategory = subcategory,
                                    trackingBasis = trackingBasis,
                                    regNo = regNo.trim(),
                                    purchaseDate = purchaseDate,
                                    initialOdometer = NumberText.parse(initialOdo) ?: 0.0,
                                    batteryCapacity = if (source == SOURCE_ELECTRICITY) NumberText.parse(batteryCapacity) else null,
                                    batteryRate = if (source == SOURCE_ELECTRICITY) NumberText.parse(batteryRate) else null,
                                    batteryLifeYears = if (source == SOURCE_ELECTRICITY) NumberText.parse(batteryLife) else null,
                                    chargeCycles = if (source == SOURCE_ELECTRICITY) cycles.toIntOrNull() else null,
                                    ratedKmPerCharge = if (source == SOURCE_ELECTRICITY) NumberText.parse(ratedKm) else null,
                                    dailyKmPlan = if (source == SOURCE_ELECTRICITY) NumberText.parse(dailyKm) else null,
                                    acquisitionPriceInr = if (source == SOURCE_ELECTRICITY) NumberText.parse(acquisitionPrice) else null,
                                    comparablePetrolKmL = if (source == SOURCE_ELECTRICITY) NumberText.parse(comparableKmL) else null,
                                    tankCapacity = if (source == SOURCE_PETROL) NumberText.parse(tank) else null,
                                    tankCapacityLiters = NumberText.parse(tankCapacityLiters),
                                    cargoCapacityLiters = NumberText.parse(cargoCapacityLiters),
                                    seatingCapacity = seatingCapacity.toIntOrNull(),
                                    wheelCount = wheelCount.toIntOrNull(),
                                    axleConfiguration = axleConfiguration.takeIf { it.isNotBlank() },
                                    powerKw = NumberText.parse(powerKw),
                                    engineDisplacementCc = NumberText.parse(engineDisplacementCc),
                                    torqueNm = NumberText.parse(torqueNm),
                                    engineOilGrade = engineOilGrade.takeIf { it.isNotBlank() },
                                    initialOperatingHours = NumberText.parse(initialOperatingHours),
                                    color = color,
                                    notes = notes.trim(),
                                )
                                val withOwnership = if (source == SOURCE_ELECTRICITY) {
                                    ownershipForm.appliedTo(vehicle)
                                } else {
                                    vehicle
                                }
                                onSave(withOwnership, isNew)
                            },
                            enabled = name.isNotBlank() && id.isNotBlank(),
                        ) { Text("Save") }
                    },
                )
                Column(
                    Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    FormSection("Identity") {
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it },
                            label = { Text("Vehicle name (required)") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .bringIntoViewOnIme(),
                            shape = RoundedCornerShape(14.dp),
                            singleLine = true,
                        )
                        OutlinedTextField(
                            value = id,
                            onValueChange = { if (isNew) id = it },
                            label = { Text("Vehicle ID") },
                            readOnly = !isNew,
                            modifier = Modifier
                                .fillMaxWidth()
                                .bringIntoViewOnIme(),
                            shape = RoundedCornerShape(14.dp),
                            singleLine = true,
                        )
                        OutlinedTextField(
                            value = type,
                            onValueChange = { type = it },
                            label = { Text("Type (e.g. Electric Bike, Diesel Tractor)") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .bringIntoViewOnIme(),
                            shape = RoundedCornerShape(14.dp),
                            singleLine = true,
                        )
                        OutlinedTextField(
                            value = regNo,
                            onValueChange = { regNo = it },
                            label = { Text("Registration number (optional)") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .bringIntoViewOnIme(),
                            shape = RoundedCornerShape(14.dp),
                            singleLine = true,
                        )
                    }

                    FormSection("Energy source") {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(SOURCE_ELECTRICITY, SOURCE_PETROL, SOURCE_DIESEL, SOURCE_CNG, SOURCE_LPG, SOURCE_HYBRID).forEach { option ->
                                if (option == source) {
                                    Button(onClick = { source = option }, shape = RoundedCornerShape(12.dp)) {
                                        Text(option)
                                    }
                                } else {
                                    OutlinedButton(onClick = { source = option }, shape = RoundedCornerShape(12.dp)) {
                                        Text(option)
                                    }
                                }
                            }
                        }
                        Text(
                            "Electric vehicles use the voltage calibration curve and battery wear model. " +
                                "Non-electric vehicles use full-tank mileage and fuel prices.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    FormSection("Odometer") {
                        AppDateField("Purchase date", purchaseDate, { purchaseDate = it })
                        DecimalField(
                            label = "Initial odometer (km)",
                            value = initialOdo,
                            onValueChange = { initialOdo = it },
                            suffix = "km",
                        )
                        Text(
                            "Set this to the odometer reading when tracking began. The first reading far above " +
                                "this value is used as the starting point with a CHECK note.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    if (source == SOURCE_ELECTRICITY) {
                        FormSection("Battery & wear model") {
                            DecimalField(
                                "Usable battery capacity", batteryCapacity,
                                { batteryCapacity = it }, suffix = "kWh",
                            )
                            DecimalField(
                                "Battery replacement cost per kWh", batteryRate,
                                { batteryRate = it }, suffix = "₹",
                            )
                            DecimalField(
                                "Expected battery life", batteryLife,
                                { batteryLife = it }, suffix = "years",
                            )
                            OutlinedTextField(
                                value = cycles,
                                onValueChange = { new -> if (new.all { it.isDigit() }) cycles = new },
                                label = { Text("Expected charge cycles") },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .bringIntoViewOnIme(),
                                shape = RoundedCornerShape(14.dp),
                                singleLine = true,
                            )
                            DecimalField(
                                "Rated km per full charge", ratedKm,
                                { ratedKm = it }, suffix = "km",
                            )
                            DecimalField(
                                "Average km ridden per day", dailyKm,
                                { dailyKm = it }, suffix = "km",
                            )
                            Text(
                                "Battery wear cost = battery replacement cost ÷ the smaller of " +
                                    "(cycles × km/charge) and (years × 365 × km/day).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        FormSection("Payback planning (optional)") {
                            DecimalField(
                                "EV vehicle purchase price", acquisitionPrice,
                                { acquisitionPrice = it }, suffix = "₹",
                            )
                            DecimalField(
                                "Comparable petrol mileage", comparableKmL,
                                { comparableKmL = it }, suffix = "km/L",
                            )
                            Text(
                                "Payback uses the EV-vs-petrol running-cost saving and the actual daily " +
                                    "average from logged distance readings. For conventional ownership the " +
                                    "price includes the battery and battery wear stays in running cost; for " +
                                    "BaaS enter the vehicle-only price and the rented battery is excluded.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        FormSection("Ownership model & comparisons") {
                            OwnershipAssumptionsFields(
                                form = ownershipForm,
                                onChange = { ownershipForm = it },
                            )
                        }
                    } else {
                        FormSection("Tank") {
                            DecimalField("Tank capacity", tank, { tank = it }, suffix = "L")
                        }
                    }

                    FormSection("Appearance") {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            listOf(
                                "#2563EB" to "Blue",
                                "#16A34A" to "Green",
                                "#EA580C" to "Orange",
                                "#7C3AED" to "Violet",
                                "#0D9488" to "Teal",
                                "#DC2626" to "Red",
                            ).forEach { (hex, label) ->
                                Box(
                                    Modifier
                                        .size(48.dp)
                                        .clickable { color = hex },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    val swatch = parseColor(hex)
                                    Box(
                                        Modifier
                                            .size(34.dp)
                                            .background(swatch, RoundedCornerShape(10.dp)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (color == hex) {
                                            Text(
                                                "✓",
                                                color = if (swatch.luminance() < 0.5f) Color.White else Color.Black,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        Text(
                            "Used for charts and dashboard accents.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    FormSection("Notes") {
                        OutlinedTextField(
                            value = notes,
                            onValueChange = { notes = it },
                            label = { Text("Notes (optional)") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(96.dp)
                                .bringIntoViewOnIme(),
                            shape = RoundedCornerShape(14.dp),
                        )
                    }

                    if (!isNew && canDelete) {
                        OutlinedButton(
                            onClick = { showDelete = true },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(Icons.Default.Delete, null, tint = FleetTheme.statusColors.danger, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Delete vehicle permanently", color = FleetTheme.statusColors.danger)
                        }
                    }
                    Spacer(Modifier.height(20.dp))
                }
            }
        }
    }

    if (showDelete) {
        ConfirmDialog(
            title = "Delete ${existing?.name}?",
            message = "The vehicle and all of its historical records will be deleted. " +
                "Archive it instead if you only want it out of the way.",
            confirmLabel = "Delete permanently",
            destructive = true,
            onConfirm = onDelete,
            onDismiss = { showDelete = false },
        )
    }
}
