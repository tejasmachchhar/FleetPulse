package com.fleetpulse.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.fleetpulse.app.PendingCompletion
import com.fleetpulse.app.data.db.MaintenanceEntry
import com.fleetpulse.app.data.db.MaintenanceSchedule
import com.fleetpulse.app.data.db.SettingsEntity
import com.fleetpulse.app.data.db.Vehicle
import com.fleetpulse.app.data.db.categoryList
import com.fleetpulse.app.domain.EvaluatedMaintenance
import com.fleetpulse.app.domain.NumberText
import com.fleetpulse.app.domain.ReferenceSpecs
import com.fleetpulse.app.domain.ServiceSchedule
import com.fleetpulse.app.ui.SharingUiState
import com.fleetpulse.app.ui.components.AppDateField
import com.fleetpulse.app.ui.components.ConfirmDialog
import com.fleetpulse.app.ui.components.DecimalField
import com.fleetpulse.app.ui.components.bringIntoViewOnIme
import com.fleetpulse.app.ui.components.EmptyState
import com.fleetpulse.app.ui.components.FormSection
import com.fleetpulse.app.ui.components.ScreenHeader
import com.fleetpulse.app.ui.components.SectionCard
import com.fleetpulse.app.ui.components.StatusBadge
import com.fleetpulse.app.ui.components.VehicleDot
import com.fleetpulse.app.ui.components.VehicleFilterDropdown
import com.fleetpulse.app.ui.components.formatDate
import com.fleetpulse.app.ui.components.formatINR
import com.fleetpulse.app.ui.components.formatNum
import java.time.LocalDate
import java.util.UUID
import com.fleetpulse.app.ui.theme.FleetTheme

@Composable
fun MaintenanceScreen(
    vehicles: List<Vehicle>,
    items: List<EvaluatedMaintenance>,
    settings: SettingsEntity,
    sharing: SharingUiState = SharingUiState(),
    selectedVehicle: String,
    onVehicleFilter: (String) -> Unit,
    currentOdometer: (String) -> Double,
    autoOpenAdd: Boolean,
    onConsumeAutoOpen: () -> Unit,
    servicePlans: Map<String, ServiceSchedule.Plan> = emptyMap(),
    schedules: List<MaintenanceSchedule> = emptyList(),
    onSaveSchedule: (MaintenanceSchedule) -> Unit = {},
    onDeleteSchedule: (String) -> Unit = {},
    autoOpenDone: PendingCompletion? = null,
    onConsumeAutoDone: () -> Unit = {},
    onSave: (MaintenanceEntry, Boolean) -> Unit,
    onDelete: (String) -> Unit,
    canModifyMaintenance: (String) -> Boolean = { true },
    onReportProblem: () -> Unit,
) {
    var editing by remember { mutableStateOf<MaintenanceEntry?>(null) }
    var creating by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<EvaluatedMaintenance?>(null) }
    var statusFilter by remember { mutableStateOf("PENDING") }
    var prefill by remember { mutableStateOf<CompletionPrefill?>(null) }
    var scheduleTarget by remember { mutableStateOf<ServiceSchedule.Plan?>(null) }

    fun vehicleWritable(vehicleId: String): Boolean {
        val shared = sharing.vehicles[vehicleId] ?: return true
        return !shared.isRevoked && (!shared.isShared || shared.canWrite)
    }

    fun vehicleOwnerWritable(vehicleId: String): Boolean {
        val shared = sharing.vehicles[vehicleId] ?: return true
        return !shared.isRevoked && (!shared.isShared || shared.isOwner)
    }

    LaunchedEffect(autoOpenAdd, vehicles.isNotEmpty()) {
        if (autoOpenAdd && vehicles.isNotEmpty()) {
            prefill = null
            creating = true
            onConsumeAutoOpen()
        }
    }

    LaunchedEffect(autoOpenDone, vehicles.isNotEmpty()) {
        val request = autoOpenDone ?: return@LaunchedEffect
        if (vehicles.isEmpty()) return@LaunchedEffect
        val vehicle = vehicles.firstOrNull { it.id == request.vehicleId } ?: vehicles.first()
        val plan = servicePlans[vehicle.id]
        val today = LocalDate.now()
        val next = plan?.nextAfter(today, currentOdometer(vehicle.id), null)
        prefill = CompletionPrefill(
            vehicleId = vehicle.id,
            category = request.category.ifBlank { plan?.category ?: ServiceSchedule.CATEGORY_OIL },
            description = plan?.interval?.summary ?: "",
            parts = ReferenceSpecs.completionParts(vehicle),
            nextDueDate = next?.date?.toString(),
            nextDueKm = next?.odometerKm,
        )
        creating = true
        onConsumeAutoDone()
    }

    val activeIds = vehicles.map { it.id }.toSet()
    val effectiveSelectedVehicle = selectedVehicle.takeIf { it == "ALL" || it in activeIds } ?: "ALL"
    val canLog = if (effectiveSelectedVehicle == "ALL") {
        vehicles.any { vehicleWritable(it.id) }
    } else {
        vehicleWritable(effectiveSelectedVehicle)
    }
    val sharedCount = vehicles.count { sharing.vehicles[it.id]?.isShared == true }
    val selected = items.filter { effectiveSelectedVehicle == "ALL" || it.entry.vehicleId == effectiveSelectedVehicle }
    val shown = selected.filter {
        when (statusFilter) {
            "PENDING" -> it.pending
            "ALL" -> true
            else -> it.status == statusFilter
        }
    }.sortedWith(compareBy({ statusRank(it.status) }, { it.daysLeft ?: 999_999L }))

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            ScreenHeader(
                title = "Maintenance",
                subtitle = "Reminders retire automatically when a newer record of the same category is logged" +
                    if (sharedCount > 0) " · shared history" else "",
                actions = {
                    IconButton(onClick = onReportProblem) {
                        Icon(
                            Icons.Default.BugReport,
                            contentDescription = "Report a problem with Maintenance",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Button(
                        onClick = { creating = true },
                        shape = RoundedCornerShape(12.dp),
                        enabled = vehicles.isNotEmpty() && canLog,
                    ) {
                        Icon(Icons.Default.Add, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Log")
                    }
                },
            )
        }
        item {
            VehicleFilterDropdown(
                vehicles = vehicles,
                selectedId = effectiveSelectedVehicle,
                onSelect = onVehicleFilter,
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SummaryPill("Overdue", selected.count { it.status == "Overdue" }, FleetTheme.statusColors.danger)
                SummaryPill("Due Soon", selected.count { it.status == "Due Soon" }, FleetTheme.statusColors.warning)
                SummaryPill("Pending", selected.count { it.pending }, FleetTheme.statusColors.success)
                SummaryPill(
                    "Total spend",
                    selected.sumOf { it.entry.amount }.toInt(),
                    MaterialTheme.colorScheme.primary,
                    isMoney = true,
                )
            }
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(
                    listOf(
                        "ALL" to "All",
                        "PENDING" to "Pending",
                        "Overdue" to "Overdue",
                        "Due Soon" to "Due Soon",
                        "OK" to "Scheduled OK",
                        "Completed" to "Completed",
                        "Logged" to "Logged",
                    ),
                ) { (key, label) ->
                    FilterChip(
                        selected = statusFilter == key,
                        onClick = { statusFilter = key },
                        label = { Text(label, style = MaterialTheme.typography.labelMedium) },
                    )
                }
            }
        }

        item {
            ServiceScheduleCard(
                vehicles = vehicles.filter { effectiveSelectedVehicle == "ALL" || it.id == effectiveSelectedVehicle },
                plans = servicePlans,
                schedules = schedules,
                canConfigure = { vehicleId -> vehicleOwnerWritable(vehicleId) },
                onConfigure = { scheduleTarget = it },
            )
        }

        if (shown.isEmpty()) {
            item {
                EmptyState(
                    icon = Icons.Default.Build,
                    title = "Nothing here",
                    message = "Log a service, repair or part replacement and optionally set the next due date or odometer.",
                )
            }
        }

        items(shown, key = { it.entry.id }) { m ->
            val vehicleSharing = sharing.vehicles[m.entry.vehicleId]
            val canModify = canModifyMaintenance(m.entry.id)
            val policyHint = when {
                canModify -> null
                vehicleSharing?.isRevoked == true -> "Shared access ended · read-only"
                vehicleSharing?.isViewer == true -> "Viewer access is read-only"
                vehicleSharing?.isShared == true ->
                    "Editors can edit or delete only records they added"
                else -> null
            }
            MaintenanceCard(
                item = m,
                attribution = sharing.maintenanceAttribution[m.entry.id]?.label,
                sharedStatus = when {
                    vehicleSharing?.isShared == true -> "Shared"
                    vehicleSharing?.isRevoked == true -> "Shared access ended"
                    else -> null
                },
                canModify = canModify,
                policyHint = policyHint,
                onEdit = { editing = m.entry },
                onDelete = { deleteTarget = m },
            )
        }

        item {
            SectionCard(title = "How reminders work") {
                Text(
                    "A record with a next-due date or odometer is a reminder. When you later log a newer record in the same " +
                        "category for the same vehicle, the older reminder becomes Completed automatically. " +
                        "Km reminders use the latest odometer you have logged — never a guessed value. " +
                        "Maintenance is reported separately and is not mixed into running cost per km.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    if (creating || editing != null) {
        MaintenanceEditorDialog(
            existing = editing,
            vehicles = vehicles,
            categories = settings.categoryList(),
            initialVehicleId = if (effectiveSelectedVehicle != "ALL") effectiveSelectedVehicle else vehicles.firstOrNull()?.id,
            currentOdometer = currentOdometer,
            prefill = prefill,
            onDismiss = {
                creating = false
                editing = null
                prefill = null
            },
            onSave = { entry, isNew ->
                onSave(entry, isNew)
                creating = false
                editing = null
                prefill = null
            },
        )
    }

    scheduleTarget?.let { plan ->
        ServiceScheduleDialog(
            plan = plan,
            categories = settings.categoryList(),
            existing = schedules.firstOrNull { it.vehicleId == plan.vehicleId },
            onDismiss = { scheduleTarget = null },
            onSave = { schedule ->
                onSaveSchedule(schedule)
                scheduleTarget = null
            },
            onReset = {
                onDeleteSchedule(plan.vehicleId)
                scheduleTarget = null
            },
        )
    }

    deleteTarget?.let { m ->
        ConfirmDialog(
            title = "Delete this maintenance record?",
            message = "${m.entry.category} on ${formatDate(m.entry.date)} for ${m.vehicleName}. " +
                "Reminder supersession will be recalculated.",
            confirmLabel = "Delete",
            destructive = true,
            onConfirm = { onDelete(m.entry.id) },
            onDismiss = { deleteTarget = null },
        )
    }
}

private fun statusRank(status: String): Int = when (status) {
    "Overdue" -> 0
    "Due Soon" -> 1
    "OK" -> 2
    "Completed" -> 3
    else -> 4
}

@Composable
private fun SummaryPill(label: String, count: Int, color: androidx.compose.ui.graphics.Color, isMoney: Boolean = false) {
    Column(
        Modifier
            .background(color.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            if (isMoney) formatINR(count.toDouble(), 0) else count.toString(),
            style = MaterialTheme.typography.titleSmall,
            color = color,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun MaintenanceCard(
    item: EvaluatedMaintenance,
    attribution: String?,
    sharedStatus: String?,
    canModify: Boolean,
    policyHint: String?,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                VehicleDot("#64748B")
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        item.entry.category + if (item.entry.isSample) "  ·  SAMPLE" else "",
                        style = MaterialTheme.typography.titleSmall,
                        color = if (item.entry.isSample) FleetTheme.statusColors.warning else MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        "${item.vehicleName} · ${formatDate(item.entry.date)} · ${formatNum(item.entry.odometer, 0)} km",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (sharedStatus != null) {
                        Text(
                            sharedStatus + if (!attribution.isNullOrBlank()) " · $attribution" else "",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (sharedStatus.startsWith("Shared access")) FleetTheme.statusColors.warning else FleetTheme.statusColors.info,
                        )
                    }
                }
                StatusBadge(item.status)
            }
            if (item.entry.description.isNotBlank()) {
                Text(item.entry.description, style = MaterialTheme.typography.bodySmall)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.weight(1f)) {
                    Text("Amount", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(formatINR(item.entry.amount, 2), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                }
                Column(Modifier.weight(1.3f)) {
                    Text("Next due", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        buildString {
                            item.entry.nextDueDate?.let { append(formatDate(it)) }
                            item.entry.nextDueKm?.let {
                                if (isNotEmpty()) append(" · ")
                                append("${formatNum(it, 0)} km")
                            }
                            if (isEmpty()) append("No reminder")
                        },
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                Column(Modifier.weight(1f)) {
                    Text("Remaining", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        buildString {
                            item.daysLeft?.let {
                                append("${it}d")
                                if (item.kmLeft != null) append(" · ")
                            }
                            item.kmLeft?.let { append("${formatNum(it, 0)} km") }
                            if (isEmpty()) append("—")
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = when (item.status) {
                            "Overdue" -> FleetTheme.statusColors.danger
                            "Due Soon" -> FleetTheme.statusColors.warning
                            else -> MaterialTheme.colorScheme.onSurface
                        },
                    )
                }
            }
            if (item.entry.remarks.isNotBlank()) {
                Text(
                    item.entry.remarks,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (canModify) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = onEdit) {
                        Icon(Icons.Default.Edit, null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Edit")
                    }
                    TextButton(onClick = onDelete) {
                        Icon(Icons.Default.Delete, null, tint = FleetTheme.statusColors.danger, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Delete", color = FleetTheme.statusColors.danger)
                    }
                }
            } else if (policyHint != null) {
                Text(
                    policyHint,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MaintenanceEditorDialog(
    existing: MaintenanceEntry?,
    vehicles: List<Vehicle>,
    categories: List<String>,
    initialVehicleId: String?,
    currentOdometer: (String) -> Double,
    prefill: CompletionPrefill? = null,
    onDismiss: () -> Unit,
    onSave: (MaintenanceEntry, Boolean) -> Unit,
) {
    val isNew = existing == null
    var vehicleId by remember {
        mutableStateOf(
            existing?.vehicleId ?: prefill?.vehicleId ?: initialVehicleId
                ?: vehicles.firstOrNull()?.id ?: "",
        )
    }
    var date by remember { mutableStateOf(existing?.date ?: LocalDate.now().toString()) }
    var odometer by remember {
        mutableStateOf(
            existing?.odometer?.let { NumberText.plain(it) }
                ?: currentOdometer(vehicleId).let { NumberText.plain(it) },
        )
    }
    var category by remember {
        mutableStateOf(existing?.category ?: prefill?.category ?: categories.firstOrNull() ?: "Other")
    }
    var description by remember { mutableStateOf(existing?.description ?: prefill?.description ?: "") }
    var amount by remember { mutableStateOf(existing?.amount?.let { NumberText.plain(it) } ?: "") }
    var parts by remember { mutableStateOf(existing?.parts ?: prefill?.parts ?: "") }
    var nextDate by remember {
        mutableStateOf(existing?.nextDueDate ?: prefill?.nextDueDate ?: "")
    }
    var hasNextDate by remember {
        mutableStateOf(existing?.nextDueDate != null || prefill?.nextDueDate != null)
    }
    var nextKm by remember {
        mutableStateOf(
            existing?.nextDueKm?.let { NumberText.plain(it) }
                ?: prefill?.nextDueKm?.let { NumberText.plain(it) } ?: "",
        )
    }
    var remarks by remember { mutableStateOf(existing?.remarks ?: "") }
    var categoryMenu by remember { mutableStateOf(false) }
    var vehicleMenu by remember { mutableStateOf(false) }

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
                    title = if (isNew) "Log maintenance" else "Edit maintenance",
                    subtitle = if (isNew) "Service, repair or part replacement" else formatDate(existing?.date),
                    onBack = onDismiss,
                    actions = {
                        TextButton(
                            onClick = {
                                onSave(
                                    MaintenanceEntry(
                                        id = existing?.id ?: UUID.randomUUID().toString(),
                                        date = date,
                                        vehicleId = vehicleId,
                                        odometer = NumberText.parse(odometer) ?: 0.0,
                                        category = category,
                                        description = description.trim(),
                                        amount = NumberText.parse(amount) ?: 0.0,
                                        nextDueDate = nextDate.takeIf { it.isNotBlank() },
                                        nextDueKm = NumberText.parse(nextKm),
                                        parts = parts.trim().takeIf { it.isNotEmpty() },
                                        remarks = remarks.trim(),
                                        isSample = false,
                                        createdAt = existing?.createdAt ?: System.currentTimeMillis(),
                                    ),
                                    isNew,
                                )
                            },
                            enabled = vehicleId.isNotBlank() && NumberText.parse(odometer) != null,
                        ) { Text("Save") }
                    },
                )
                Column(
                    Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    FormSection("Vehicle & reading") {
                        if (isNew) {
                            ExposedDropdownMenuBox(expanded = vehicleMenu, onExpandedChange = { vehicleMenu = it }) {
                                OutlinedTextField(
                                    value = vehicles.firstOrNull { it.id == vehicleId }?.name ?: "Choose vehicle",
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text("Vehicle") },
                                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(vehicleMenu) },
                                    modifier = Modifier
                                        .menuAnchor()
                                        .fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp),
                                )
                                ExposedDropdownMenu(
                                    expanded = vehicleMenu,
                                    onDismissRequest = { vehicleMenu = false },
                                ) {
                                    vehicles.forEach { v ->
                                        DropdownMenuItem(
                                            text = { Text("${v.name} · ${v.type}") },
                                            onClick = {
                                                vehicleId = v.id
                                                if (odometer.isBlank()) odometer = NumberText.plain(currentOdometer(v.id))
                                                vehicleMenu = false
                                            },
                                        )
                                    }
                                }
                            }
                        } else {
                            OutlinedTextField(
                                value = vehicles.firstOrNull { it.id == vehicleId }?.name ?: vehicleId,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Vehicle") },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                            )
                        }
                        AppDateField("Service date", date, { date = it })
                        DecimalField("Odometer", odometer, { odometer = it }, suffix = "km")
                        Text(
                            "Prefilled with the latest logged odometer. Correct it if the service record uses a different reading.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    FormSection("Work done") {
                        ExposedDropdownMenuBox(expanded = categoryMenu, onExpandedChange = { categoryMenu = it }) {
                            OutlinedTextField(
                                value = category,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Category") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(categoryMenu) },
                                modifier = Modifier
                                    .menuAnchor()
                                    .fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                            )
                            ExposedDropdownMenu(
                                expanded = categoryMenu,
                                onDismissRequest = { categoryMenu = false },
                            ) {
                                categories.forEach { c ->
                                    DropdownMenuItem(
                                        text = { Text(c) },
                                        onClick = {
                                            category = c
                                            categoryMenu = false
                                        },
                                    )
                                }
                            }
                        }
                        OutlinedTextField(
                            value = description,
                            onValueChange = { description = it },
                            label = { Text("Description") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .bringIntoViewOnIme(),
                            shape = RoundedCornerShape(14.dp),
                        )
                        DecimalField("Amount paid", amount, { amount = it }, suffix = "₹")
                        OutlinedTextField(
                            value = parts,
                            onValueChange = { parts = it },
                            label = { Text("Parts / checklist (optional)") },
                            supportingText = {
                                if (prefill?.parts != null && existing == null) {
                                    Text("Prefilled from the vehicle reference record. Edit or clear it freely.")
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .bringIntoViewOnIme(),
                            shape = RoundedCornerShape(14.dp),
                        )
                        OutlinedTextField(
                            value = remarks,
                            onValueChange = { remarks = it },
                            label = { Text("Remarks (optional)") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .bringIntoViewOnIme(),
                            shape = RoundedCornerShape(14.dp),
                        )
                    }

                    FormSection("Next service reminder (optional)") {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Date reminder", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    "Notify me when the next service date approaches",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            androidx.compose.material3.Switch(
                                checked = hasNextDate,
                                onCheckedChange = { enabled ->
                                    hasNextDate = enabled
                                    if (enabled && nextDate.isBlank()) nextDate = LocalDate.now().toString()
                                    if (!enabled) nextDate = ""
                                },
                            )
                        }
                        if (hasNextDate) {
                            AppDateField("Next due date", nextDate, { nextDate = it })
                        }
                        DecimalField("Next due odometer", nextKm, { nextKm = it }, suffix = "km")
                        if (nextKm.isNotBlank()) {
                            TextButton(onClick = { nextKm = "" }) { Text("Clear next due odometer") }
                        }
                        Text(
                            "A newer record in the same category for this vehicle retires this reminder. " +
                                "Date and odometer thresholds are configured in Settings.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Prefill for a one-tap Done action. Every value here is a suggestion: the
 * dialog keeps all fields editable and nothing is saved until the user taps
 * Save.
 */
private data class CompletionPrefill(
    val vehicleId: String,
    val category: String,
    val description: String,
    val parts: String?,
    val nextDueDate: String?,
    val nextDueKm: Double?,
)

@Composable
private fun ServiceScheduleCard(
    vehicles: List<Vehicle>,
    plans: Map<String, ServiceSchedule.Plan>,
    schedules: List<MaintenanceSchedule>,
    canConfigure: (String) -> Boolean = { true },
    onConfigure: (ServiceSchedule.Plan) -> Unit,
) {
    if (vehicles.isEmpty()) return
    SectionCard(title = "Automatic service schedule") {
        Text(
            "Each vehicle follows the service interval published for its own reference record. " +
                "The next due point is calculated from the latest record in the bound category. " +
                "Override the interval per vehicle whenever the handbook or your usage differs.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        vehicles.forEach { vehicle ->
            val plan = plans[vehicle.id] ?: return@forEach
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        "${vehicle.name} · ${plan.category}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        if (plan.interval != null) {
                            "${plan.interval.label} · ${plan.intervalSource}"
                        } else {
                            "No interval available"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (plan.started) {
                        Text(
                            buildString {
                                append("Next: ")
                                val due = buildList {
                                    plan.nextDueKm?.let { add("${formatNum(it, 0)} km") }
                                    plan.nextDueHours?.let { add("${formatNum(it, 0)} h") }
                                    plan.nextDueDate?.let { add(formatDate(it.toString())) }
                                }
                                append(due.joinToString(" · ").ifBlank { "—" })
                            },
                            style = MaterialTheme.typography.labelSmall,
                        )
                    } else if (plan.unavailableReason != null) {
                        Text(
                            plan.unavailableReason,
                            style = MaterialTheme.typography.labelSmall,
                            color = FleetTheme.statusColors.warning,
                        )
                    }
                }
                if (plan.started) StatusBadge(plan.status)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (plan.isUserSchedule) {
                    Text(
                        "Your interval",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Spacer(Modifier.weight(1f))
                if (canConfigure(vehicle.id)) {
                    TextButton(onClick = { onConfigure(plan) }) { Text("Configure") }
                } else {
                    Text(
                        "Owner-managed",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        if (schedules.isEmpty()) {
            Text(
                "No vehicle has an override yet, so every schedule follows its reference record.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ServiceScheduleDialog(
    plan: ServiceSchedule.Plan,
    categories: List<String>,
    existing: MaintenanceSchedule?,
    onDismiss: () -> Unit,
    onSave: (MaintenanceSchedule) -> Unit,
    onReset: () -> Unit,
) {
    var category by remember { mutableStateOf(existing?.category ?: plan.category) }
    var km by remember {
        mutableStateOf(
            (existing?.everyKm ?: plan.interval?.everyKm)?.let { NumberText.plain(it) } ?: "",
        )
    }
    var months by remember {
        mutableStateOf(
            (existing?.everyMonths ?: plan.interval?.everyMonths)?.toString() ?: "",
        )
    }
    var days by remember {
        mutableStateOf(existing?.everyDays?.toString() ?: "")
    }
    var baselineDate by remember {
        mutableStateOf(existing?.baselineDate ?: plan.baselineDate?.toString() ?: "")
    }
    var baselineOdo by remember {
        mutableStateOf(
            (existing?.baselineOdometer ?: plan.baselineOdometer)?.let { NumberText.plain(it) } ?: "",
        )
    }
    var categoryMenu by remember { mutableStateOf(false) }
    var showReset by remember { mutableStateOf(false) }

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
                    title = "Service schedule",
                    subtitle = plan.vehicleName,
                    onBack = onDismiss,
                    actions = {
                        TextButton(
                            onClick = {
                                onSave(
                                    MaintenanceSchedule(
                                        vehicleId = plan.vehicleId,
                                        category = category,
                                        everyKm = NumberText.parse(km)?.takeIf { it > 0 },
                                        everyDays = days.toIntOrNull()?.takeIf { it > 0 },
                                        everyMonths = months.toIntOrNull()?.takeIf { it > 0 },
                                        baselineDate = baselineDate.takeIf { it.isNotBlank() },
                                        baselineOdometer = NumberText.parse(baselineOdo)?.takeIf { it > 0 },
                                        source = "user",
                                        updatedAt = System.currentTimeMillis(),
                                    ),
                                )
                            },
                            enabled = NumberText.parse(km)?.let { it > 0 } == true ||
                                days.toIntOrNull()?.let { it > 0 } == true ||
                                months.toIntOrNull()?.let { it > 0 } == true,
                        ) { Text("Save") }
                    },
                )
                Column(
                    Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    FormSection("Interval") {
                        ExposedDropdownMenuBox(expanded = categoryMenu, onExpandedChange = { categoryMenu = it }) {
                            OutlinedTextField(
                                value = category,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Applies to category") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(categoryMenu) },
                                modifier = Modifier
                                    .menuAnchor()
                                    .fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                            )
                            ExposedDropdownMenu(
                                expanded = categoryMenu,
                                onDismissRequest = { categoryMenu = false },
                            ) {
                                categories.forEach { c ->
                                    DropdownMenuItem(
                                        text = { Text(c) },
                                        onClick = {
                                            category = c
                                            categoryMenu = false
                                        },
                                    )
                                }
                            }
                        }
                        DecimalField("Every distance", km, { km = it }, suffix = "km")
                        OutlinedTextField(
                            value = months,
                            onValueChange = { months = it.filter(Char::isDigit).take(3) },
                            label = { Text("Every months (optional)") },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                        )
                        OutlinedTextField(
                            value = days,
                            onValueChange = { days = it.filter(Char::isDigit).take(3) },
                            label = { Text("Every days (optional)") },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                        )
                        Text(
                            "Leave a field empty to drop that threshold. A distance or time interval is required.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    FormSection("Starting point") {
                        Text(
                            "Used vehicles without a saved service in the app can start from the last known service. " +
                                "When a record exists in the bound category, its date and odometer are used instead.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        AppDateField(
                            "Last service date (optional)",
                            baselineDate,
                            { baselineDate = it },
                        )
                        DecimalField(
                            "Last service odometer (optional)",
                            baselineOdo,
                            { baselineOdo = it },
                            suffix = "km",
                        )
                    }

                    if (existing != null) {
                        OutlinedButton(
                            onClick = { showReset = true },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("Use the reference interval instead") }
                        Text(
                            "Removing your override keeps every logged record and lets the reference record drive the schedule again.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }

    if (showReset) {
        ConfirmDialog(
            title = "Remove your interval?",
            message = "The schedule for ${plan.vehicleName} will follow the reference record again. " +
                "Logged maintenance records are not touched.",
            confirmLabel = "Remove",
            destructive = true,
            onConfirm = {
                showReset = false
                onReset()
            },
            onDismiss = { showReset = false },
        )
    }
}
