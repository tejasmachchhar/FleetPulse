package com.fleetpulse.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fleetpulse.app.data.db.BatteryReplacement
import com.fleetpulse.app.data.db.CalibrationPoint
import com.fleetpulse.app.data.db.DEFAULT_BATTERY_GENERATION
import com.fleetpulse.app.data.db.SOURCE_ELECTRICITY
import com.fleetpulse.app.data.db.UsageEntry
import com.fleetpulse.app.data.db.Vehicle
import com.fleetpulse.app.data.repo.VehicleReferenceVehicleRecord
import com.fleetpulse.app.domain.AdaptiveCalibration
import com.fleetpulse.app.domain.BatteryGenerations
import com.fleetpulse.app.domain.CalcEngine
import com.fleetpulse.app.domain.EvalResult
import com.fleetpulse.app.domain.NumberText
import com.fleetpulse.app.support.SupportActions
import com.fleetpulse.app.ui.MainViewModel
import com.fleetpulse.app.ui.components.ChartSeries
import com.fleetpulse.app.ui.components.DecimalField
import com.fleetpulse.app.ui.components.EmptyState
import com.fleetpulse.app.ui.components.FormSection
import com.fleetpulse.app.ui.components.KeyboardAwareFormDialog
import com.fleetpulse.app.ui.components.LineChart
import com.fleetpulse.app.ui.components.ScrollableDialog
import com.fleetpulse.app.ui.components.ScreenHeader
import com.fleetpulse.app.ui.components.SectionCard
import com.fleetpulse.app.ui.components.StatusBadge
import com.fleetpulse.app.ui.components.SubpageScaffold
import com.fleetpulse.app.ui.components.VehicleFilterDropdown
import com.fleetpulse.app.ui.components.bringIntoViewOnIme
import com.fleetpulse.app.ui.components.formatNum
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject
import com.fleetpulse.app.ui.theme.FleetTheme

@Composable
fun CalibrationScreen(
    vehicles: List<Vehicle>,
    calibration: List<CalibrationPoint>,
    evaluation: EvalResult,
    usageEntries: List<UsageEntry>,
    batteryReplacements: List<BatteryReplacement> = emptyList(),
    selectedVehicle: String,
    onSelectVehicle: (String) -> Unit,
    onSave: (CalibrationPoint) -> Unit,
    onDelete: (String) -> Unit,
    onApplyTemplate: (String, List<CalibrationPoint>) -> Unit,
    onImportCurve: (String, List<CalibrationPoint>) -> Unit,
    onApplyAdaptive: (String, Double) -> Unit,
    onClearCurve: (String) -> Unit,
    onBack: () -> Unit,
    vm: MainViewModel,
) {
    val evVehicles = vehicles.filter { it.energySource == SOURCE_ELECTRICITY }
    var editingPoint by remember { mutableStateOf<CalibrationPoint?>(null) }
    var adding by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<CalibrationPoint?>(null) }
    var testVoltage by remember { mutableStateOf("") }
    var selectedTemplate by remember { mutableStateOf(DEFAULT_CALIBRATION_TEMPLATE) }
    var pasteText by remember { mutableStateOf("") }
    var confirmTemplate by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    var confirmAdaptive by remember { mutableStateOf(false) }
    var pendingImport by remember { mutableStateOf<List<CalibrationPoint>?>(null) }

    val vehicleId = if (selectedVehicle != "ALL" && evVehicles.any { it.id == selectedVehicle }) {
        selectedVehicle
    } else {
        evVehicles.firstOrNull()?.id ?: "ALL"
    }
    val selectedEvVehicle = evVehicles.firstOrNull { it.id == vehicleId }
    val activeGeneration = selectedEvVehicle?.let {
        BatteryGenerations.activeGeneration(it, batteryReplacements)
    } ?: DEFAULT_BATTERY_GENERATION
    val points = calibration.filter {
        it.vehicleId == vehicleId &&
            BatteryGenerations.normalize(it.batteryGeneration) == activeGeneration
    }.sortedBy { it.voltage }
    val adaptiveStatus = selectedEvVehicle?.let { vehicle ->
        remember(vehicle, points, calibration, usageEntries, batteryReplacements) {
            AdaptiveCalibration.analyze(
                vehicle,
                calibration.filter { it.vehicleId == vehicle.id },
                usageEntries,
                batteryGeneration = BatteryGenerations.activeGeneration(vehicle, batteryReplacements),
            )
        }
    }
    val vehicleName = evVehicles.firstOrNull { it.id == vehicleId }?.name ?: vehicleId
    val checks = evaluation.calibrationChecks.filter { it.point.vehicleId == vehicleId }
        .associateBy { it.point.id }

    // Nominal battery voltage from the reference database, when it exists.
    val context = LocalContext.current
    val taxonomy = remember { context.loadVehicleTaxonomy() }
    var vehicleRecord by remember { mutableStateOf<VehicleReferenceVehicleRecord?>(null) }
    LaunchedEffect(vehicleId) {
        vehicleRecord = null
        val v = vehicles.firstOrNull { it.id == vehicleId } ?: return@LaunchedEffect
        vehicleRecord = try {
            val slug = taxonomy.firstOrNull { it.id == v.category }?.slug ?: return@LaunchedEffect
            val entry = vm.vehicleReference.loadCatalogEntries(slug).firstOrNull { it.id == v.referenceRecordId }
            entry?.let { vm.vehicleReference.loadVehicleRecord(it.recordPath) }
        } catch (_: Exception) { null }
    }
    val nominalVoltage = vehicleRecord?.batteryVoltageV
    // Editable so a manual vehicle (no reference record) can still generate a
    // prompt; prefilled from the reference database when available.
    var promptVoltage by remember(vehicleId) {
        mutableStateOf(nominalVoltage?.let { formatNum(it, 1) } ?: "")
    }
    LaunchedEffect(nominalVoltage) {
        if (promptVoltage.isBlank() && nominalVoltage != null) promptVoltage = formatNum(nominalVoltage, 1)
    }

    SubpageScaffold(
        title = "Calibration",
        subtitle = "Voltage → battery % curve per electric vehicle",
        onBack = onBack,
        actions = {
            if (evVehicles.isNotEmpty()) {
                Button(onClick = { adding = true }, shape = RoundedCornerShape(12.dp)) {
                    Icon(Icons.Default.Add, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Point")
                }
            }
        },
    ) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 16.dp, end = 16.dp, top = 4.dp, bottom = 32.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (evVehicles.isEmpty()) {
            item {
                EmptyState(
                    icon = Icons.Default.Tune,
                    title = "Calibration applies to electric vehicles",
                    message = "Add an electric vehicle first. Petrol vehicles use full-tank mileage and do not need a voltage curve.",
                )
            }
            return@LazyColumn
        }

        item {
            VehicleFilterDropdown(
                vehicles = evVehicles,
                selectedId = vehicleId,
                onSelect = onSelectVehicle,
                includeAll = false,
            )
        }

        val status = adaptiveStatus
        if (status != null) {
            item {
                SectionCard(
                    title = "Battery Calibration Status",
                    subtitle = "Configured curve vs observed full-charge voltage",
                ) {
                    CalibrationStatusRow(
                        label = "Active battery",
                        value = BatteryGenerations.label(activeGeneration) +
                            if (activeGeneration > DEFAULT_BATTERY_GENERATION) {
                                " · baseline reset at replacement"
                            } else {
                                ""
                            },
                    )
                    CalibrationStatusRow(
                        label = "Original calibration reference (100%)",
                        value = status.originalReferenceFullVoltage
                            ?.let { "${formatNum(it, 1)} V" }
                            ?: "Not recorded",
                    )
                    CalibrationStatusRow(
                        label = "Current configured 100% voltage",
                        value = status.currentConfiguredFullVoltage
                            ?.let { "${formatNum(it, 1)} V" }
                            ?: "No calibration curve configured",
                    )
                    CalibrationStatusRow(
                        label = "Latest confirmed full-charge observation",
                        value = status.lastObservedFullChargeVoltage?.let { voltage ->
                            "${formatNum(voltage, 1)} V" +
                                (status.lastObservedFullChargeAt?.let { " · ${formatCalibrationTime(it)}" } ?: "")
                        } ?: "No confirmed full-charge voltage recorded",
                    )
                    CalibrationStatusRow(
                        label = "Adjustment suggested",
                        value = if (status.adjustmentRecommended && status.recommendedVoltage != null) {
                            "Yes — ${formatNum(status.recommendedVoltage, 1)} V (needs your confirmation)"
                        } else {
                            "No"
                        },
                    )
                    CalibrationStatusRow(
                        label = "Last calibration update",
                        value = status.lastCalibrationUpdatedAt?.let {
                            "${formatCalibrationTime(it)} · revision ${status.calibrationRevision}"
                        } ?: "Not updated in this app yet",
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        status.recommendationReason,
                        style = MaterialTheme.typography.bodySmall,
                        color = when {
                            status.conflict != null -> FleetTheme.statusColors.danger
                            status.adjustmentRecommended -> FleetTheme.statusColors.warning
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                    if (status.conflict != null) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Automatic replacement was not applied: ${status.conflict}",
                            style = MaterialTheme.typography.bodySmall,
                            color = FleetTheme.statusColors.danger,
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "A full-charge voltage is an observation, not a verified calibration change. " +
                            "Nothing here updates the curve until you explicitly confirm it. " +
                            "Your historical logs and full-to-full calculations are never rewritten.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    val replacement = status.replacementPoints
                    val suggested = status.recommendedVoltage
                    if (status.adjustmentRecommended && replacement != null && suggested != null) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Proposed update: set the 100% point to ${formatNum(suggested, 1)} V and keep " +
                                "${pointCount((replacement.size - 1).coerceAtLeast(0))} unchanged. " +
                                "Existing usage entries stay exactly as recorded.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = { confirmAdaptive = true },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Text("Review & update 100% calibration")
                        }
                    }
                }
            }
        }

        item {
            SectionCard(title = "Standard calibration templates") {
                Text(
                    "Apply replaces every point of the selected vehicle with the chosen standard curve. " +
                        "Tables are the rest-voltage pairs for a full range of 0% to 100%; verify them against a multimeter.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = selectedTemplate == TEMPLATE_60V_16S_NMC,
                        onClick = { selectedTemplate = TEMPLATE_60V_16S_NMC },
                        label = { Text("60V Li-ion (16S NMC)") },
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    FilterChip(
                        selected = selectedTemplate == TEMPLATE_48V_13S_NMC,
                        onClick = { selectedTemplate = TEMPLATE_48V_13S_NMC },
                        label = { Text("48V Li-ion (13S NMC)") },
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    TEMPLATE_60V_16S_NMC.table,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    TEMPLATE_48V_13S_NMC.table,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = { confirmTemplate = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text("Apply template")
                }
            }
        }

        item {
            SectionCard(title = "Need a calibration curve?") {
                Text(
                    "Generate a copyable prompt for any external AI chatbot, then paste its JSON " +
                        "output into the section below. Values are only as good as the source; check " +
                        "them against the manufacturer's specification.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                DecimalField(
                    label = "Nominal battery voltage (V)",
                    value = promptVoltage,
                    onValueChange = { promptVoltage = it },
                    suffix = "V",
                    placeholder = "e.g. 60",
                )
                val promptPackVoltage = promptVoltage.trim().toDoubleOrNull()
                if (promptPackVoltage == null || promptPackVoltage <= 0.0) {
                    Text(
                        "Enter the nominal pack voltage to generate the prompt.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    val prompt = aiCalibrationPrompt(promptPackVoltage)
                    SelectionContainer {
                        Text(
                            prompt,
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            if (SupportActions.copyText(context, "Calibration prompt", prompt)) {
                                vm.toast("Calibration prompt copied.")
                            } else {
                                vm.toast("Could not copy the prompt.")
                            }
                        },
                    ) { Text("Copy prompt") }
                    Text(
                        "Suggested AI model & settings: OpenAI's latest flagship (GPT-5 family) or Anthropic's Claude — " +
                            "set temperature 0, reasoning/thinking disabled; ask for plain JSON output only.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        item {
            SectionCard(title = "Paste calibration data") {
                Text(
                    "Paste the curve the AI produced below: one JSON object per line " +
                        "({\"voltage\": 54.5, \"percent\": 80.0}) or a JSON array of such objects. " +
                        "Importing replaces this vehicle's current curve.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = pasteText,
                    onValueChange = { pasteText = it },
                    label = { Text("Pasted calibration data") },
                    placeholder = { Text("""{"voltage": 54.5, "percent": 80.0}""") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 6,
                    shape = RoundedCornerShape(14.dp),
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        val parsed = parseCalibrationPoints(pasteText)
                        if (parsed.isEmpty()) {
                            vm.toast(
                                "No valid calibration points found. Use {\"voltage\": 54.5, \"percent\": 80.0} objects.",
                            )
                        } else {
                            pendingImport = parsed
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = pasteText.isNotBlank(),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text("Import")
                }
            }
        }

        val sampleCount = points.count { it.isSample }
        if (sampleCount > 0) {
            item {
                SectionCard(title = "Reference curve in use") {
                    Text(
                        "$sampleCount sample calibration points for this vehicle are pre-loaded from the reference workbook. " +
                            "Replace them with your own measured readings: they are only as accurate as the curve.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        item {
            SectionCard(
                title = "Check a voltage",
                subtitle = "Uses the same interpolation as usage entries",
            ) {
                DecimalField("Battery voltage", testVoltage, { testVoltage = it }, suffix = "V", placeholder = "e.g. 60.0")
                val result = remember(testVoltage, points, activeGeneration) {
                    testVoltage.toDoubleOrNull()?.let { v ->
                        CalcEngine.interpolateVoltage(vehicleId, v, calibration, activeGeneration)
                    }
                }
                if (testVoltage.isNotBlank()) {
                    if (result == null) {
                        Text("Enter a valid voltage.", style = MaterialTheme.typography.bodySmall, color = FleetTheme.statusColors.danger)
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "Estimated state of charge: ${result.percent?.let { formatNum(it, 1) + "%" } ?: "no curve"}",
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.weight(1f),
                            )
                            StatusBadge(
                                when {
                                    result.missingCurve -> "ERROR"
                                    result.outOfRange -> "CHECK"
                                    else -> "OK"
                                },
                            )
                        }
                        Text(
                            when {
                                result.missingCurve -> "No calibration points for this vehicle. Add points before using voltage-based entries."
                                result.outOfRange -> "This voltage is outside the calibrated range, so the result is clamped to the nearest point and flagged."
                                else -> "Within the calibrated range."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = when {
                                result.missingCurve -> FleetTheme.statusColors.danger
                                result.outOfRange -> FleetTheme.statusColors.warning
                                else -> FleetTheme.statusColors.success
                            },
                        )
                    }
                }
            }
        }

        if (points.isNotEmpty()) {
            item {
                SectionCard(title = "Voltage curve", subtitle = "Sorted by voltage · linear interpolation between points") {
                    LineChart(
                        labels = points.map { formatNum(it.voltage, 1) },
                        series = listOf(
                            ChartSeries(
                                "Battery %",
                                MaterialTheme.colorScheme.primary,
                                points.map { it.percent },
                            ),
                        ),
                    )
                }
            }
        }

        item {
            SectionCard(title = "Calibration points", subtitle = pointCount(points.size)) {
                Text(
                    "A rising voltage must map to a rising percentage. Duplicate voltages are flagged ERROR; " +
                        "a percentage that does not rise is flagged CHECK.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (points.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { confirmClear = true },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(Icons.Default.Delete, null, modifier = Modifier.size(16.dp), tint = FleetTheme.statusColors.danger)
                        Spacer(Modifier.width(6.dp))
                        Text("Clear this vehicle's curve", color = FleetTheme.statusColors.danger)
                    }
                }
            }
        }

        items(points, key = { it.id }) { point ->
            val check = checks[point.id]?.check ?: "OK"
            Card(
                Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Row(
                    Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(0.9f)) {
                        Text("${formatNum(point.voltage, 2)} V", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "${formatNum(point.percent, 1)}%",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Column(Modifier.weight(1.4f)) {
                        StatusBadge(
                            when {
                                check.startsWith("ERROR") -> "ERROR"
                                check.startsWith("CHECK") -> "CHECK"
                                else -> "OK"
                            },
                        )
                        if (point.isSample) {
                            Text("[SAMPLE]", style = MaterialTheme.typography.labelSmall, color = FleetTheme.statusColors.warning)
                        }
                    }
                    IconButton(onClick = { editingPoint = point }) {
                        Icon(Icons.Default.Edit, "Edit calibration point")
                    }
                    IconButton(onClick = { deleteTarget = point }) {
                        Icon(Icons.Default.Delete, "Delete calibration point", tint = FleetTheme.statusColors.danger)
                    }
                }
            }
        }

        if (points.isEmpty()) {
            item {
                EmptyState(
                    icon = Icons.Default.Tune,
                    title = "No calibration points",
                    message = "Add measured voltage/% pairs from your battery. Without a curve, voltage-based entries are rejected.",
                )
            }
        }

        item {
            SectionCard(title = "How to calibrate") {
                Text(
                    "Measure pack voltage with a multimeter at rest (no charger connected, 30+ minutes after riding) and " +
                        "note the battery percentage from the display at the same moment. Repeat at several states of charge, " +
                        "especially near empty and full. The app interpolates linearly between points and clamps outside the range with a warning. " +
                        "For standard packs, the 60V (16S NMC) and 48V (13S NMC) template cards above jump-start the curve; " +
                        "or paste AI output into the section below to import a curve.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
    }

    if (adding || editingPoint != null) {
        CalibrationPointDialog(
            existing = editingPoint,
            vehicleId = vehicleId,
            activeGeneration = activeGeneration,
            onDismiss = {
                adding = false
                editingPoint = null
            },
            onSave = { point ->
                onSave(point)
                adding = false
                editingPoint = null
            },
        )
    }

    deleteTarget?.let { p ->
        ScrollableDialog(
            onDismissRequest = { deleteTarget = null },
            title = "Delete calibration point?",
            actions = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = { deleteTarget = null }) { Text("Cancel") }
                    Spacer(Modifier.width(8.dp))
                    TextButton(onClick = {
                        onDelete(p.id)
                        deleteTarget = null
                    }) { Text("Delete", color = FleetTheme.statusColors.danger) }
                }
            },
        ) {
            Text("${formatNum(p.voltage, 2)} V → ${formatNum(p.percent, 1)}% will be removed from the curve.")
        }
    }

    if (confirmTemplate) {
        ScrollableDialog(
            onDismissRequest = { confirmTemplate = false },
            title = "Apply ${selectedTemplate.label} template?",
            actions = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = { confirmTemplate = false }) { Text("Cancel") }
                    Spacer(Modifier.width(8.dp))
                    TextButton(onClick = {
                        onApplyTemplate(
                            vehicleId,
                            selectedTemplate.points.map { (voltage, percent) ->
                                CalibrationPoint(
                                    id = UUID.randomUUID().toString(),
                                    vehicleId = vehicleId,
                                    voltage = voltage,
                                    percent = percent,
                                    batteryGeneration = activeGeneration,
                                )
                            },
                        )
                        confirmTemplate = false
                    }) { Text("Apply") }
                }
            },
        ) {
            Text(
                if (points.isEmpty()) {
                    "This adds ${pointCount(selectedTemplate.points.size)} to $vehicleName."
                } else {
                    "This replaces ${pointCount(points.size)} for $vehicleName with " +
                        "${pointCount(selectedTemplate.points.size)} from the template. " +
                        "Existing measurements for this vehicle are discarded."
                },
            )
        }
    }

    if (confirmClear) {
        ScrollableDialog(
            onDismissRequest = { confirmClear = false },
            title = "Clear calibration curve?",
            actions = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = { confirmClear = false }) { Text("Cancel") }
                    Spacer(Modifier.width(8.dp))
                    TextButton(onClick = {
                        onClearCurve(vehicleId)
                        confirmClear = false
                    }) { Text("Clear", color = FleetTheme.statusColors.danger) }
                }
            },
        ) {
            Text(
                "Delete ${pointCount(points.size)} for $vehicleName. Voltage-based entries are rejected " +
                    "until a new curve is added.",
            )
        }
    }

    pendingImport?.let { imported ->
        ScrollableDialog(
            onDismissRequest = { pendingImport = null },
            title = "Import calibration curve?",
            actions = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = { pendingImport = null }) { Text("Cancel") }
                    Spacer(Modifier.width(8.dp))
                    TextButton(onClick = {
                        onImportCurve(vehicleId, imported)
                        pasteText = ""
                        pendingImport = null
                    }) { Text("Import") }
                }
            },
        ) {
            Text(
                if (points.isEmpty()) {
                    "Add ${pointCount(imported.size)} to $vehicleName from the pasted data."
                } else {
                    "Replace ${pointCount(points.size)} for $vehicleName with " +
                        "${pointCount(imported.size)} from the pasted data. " +
                        "Existing measurements for this vehicle are discarded."
                },
            )
        }
    }

    val adaptive = adaptiveStatus
    if (confirmAdaptive && adaptive?.recommendedVoltage != null &&
        adaptive.adjustmentRecommended && adaptive.replacementPoints != null
    ) {
        ScrollableDialog(
            onDismissRequest = { confirmAdaptive = false },
            title = "Update 100% battery calibration?",
            actions = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = { confirmAdaptive = false }) { Text("Cancel") }
                    Spacer(Modifier.width(8.dp))
                    TextButton(onClick = {
                        onApplyAdaptive(vehicleId, adaptive.recommendedVoltage)
                        confirmAdaptive = false
                    }) { Text("Update calibration") }
                }
            },
        ) {
            Text(
                "Set the 100% voltage for $vehicleName from " +
                    "${adaptive.currentConfiguredFullVoltage?.let { "${formatNum(it, 1)} V" } ?: "unset"} " +
                    "to ${formatNum(adaptive.recommendedVoltage, 1)} V.\n\n" +
                    "Only the 100% point changes; lower/middle points and all historical entries " +
                    "remain unchanged. This is based on " +
                    "${adaptive.recentObservations.size} consistent lower full-charge observations " +
                    "and is applied only because you confirmed it.",
            )
        }
    }
}

@Composable
private fun CalibrationStatusRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1.1f),
        )
        Text(
            value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f),
        )
    }
}

private fun formatCalibrationTime(at: Long): String =
    SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(at))

private fun pointCount(count: Int): String = "$count point${if (count == 1) "" else "s"}"

@Composable
private fun CalibrationPointDialog(
    existing: CalibrationPoint?,
    vehicleId: String,
    activeGeneration: Int,
    onDismiss: () -> Unit,
    onSave: (CalibrationPoint) -> Unit,
) {
    var voltage by remember { mutableStateOf(existing?.voltage?.let { NumberText.plain(it) } ?: "") }
    var percent by remember { mutableStateOf(existing?.percent?.let { NumberText.plain(it) } ?: "") }
    var note by remember { mutableStateOf(existing?.note ?: "") }

    KeyboardAwareFormDialog(
        onDismissRequest = onDismiss,
        title = if (existing == null) "Add calibration point" else "Edit calibration point",
        confirmLabel = "Save",
        onConfirm = {
            onSave(
                CalibrationPoint(
                    id = existing?.id ?: UUID.randomUUID().toString(),
                    vehicleId = vehicleId,
                    voltage = NumberText.parse(voltage) ?: 0.0,
                    percent = (NumberText.parse(percent) ?: 0.0).coerceIn(0.0, 100.0),
                    note = note.trim(),
                    isSample = false,
                    batteryGeneration = existing?.batteryGeneration ?: activeGeneration,
                ),
            )
        },
        confirmEnabled = NumberText.parse(voltage) != null && NumberText.parse(percent) != null,
    ) {
        FormSection("Measured pair") {
            DecimalField("Voltage", voltage, { voltage = it }, suffix = "V")
            DecimalField("Battery percentage", percent, { percent = it }, suffix = "%")
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Note (optional)") },
                modifier = Modifier
                    .fillMaxWidth()
                    .bringIntoViewOnIme(),
                shape = RoundedCornerShape(14.dp),
            )
        }
    }
}

/**
 * Prompt for an external AI that embeds the pack's nominal voltage and keeps
 * the output contract identical to [parseCalibrationPoints]. The voltage range
 * is derived and explicitly labelled approximate: the user is told to check it
 * against the manufacturer's specification rather than trusting invented data.
 */
internal fun aiCalibrationPrompt(nominalVoltage: Double): String {
    val nominal = formatNum(nominalVoltage, 1)
    val empty = formatNum(nominalVoltage * 0.85, 1)
    val full = formatNum(nominalVoltage * 1.13, 1)
    return """I need a rest-voltage calibration curve for an electric vehicle in a fleet-tracking app ("FleetPulse").

Pack nominal voltage: $nominal V (approximate rest range $empty-$full V; treat this as a starting point and confirm against the manufacturer's specification).

Output format: output ONLY a JSON array of objects, one per line, in this exact format and nothing else:
{"voltage": $full, "percent": 90.0}

Rules:
- Output 12-16 points from 0% to 100%, covering the full pack range.
- Voltage values strictly increasing, rounded to 0.1 V, inside the $empty-$full V range.
- Percent values strictly increasing from 0 to 100, rounded to 1 decimal.
- Values are "rest" voltages (battery at rest, no charge or discharge), rounded to 1 decimal.
- Do not invent chemistry-specific limits beyond the range above; state assumptions only if asked.

Suggested settings: temperature 0, reasoning/thinking disabled, plain JSON output only."""
}

internal data class CalibrationTemplate(
    val label: String,
    val points: List<Pair<Double, Double>>,
) {
    val table: String
        get() = points.joinToString(", ") { (voltage, percent) -> "${formatNum(voltage, 1)}→${formatNum(percent, 0)}" }
}

/** 60V nominal pack, 16S Li-ion NMC: rest-voltage → SoC, 100% down to 0% in 5% steps. */
internal val TEMPLATE_60V_16S_NMC = CalibrationTemplate(
    label = "60V Li-ion (16S NMC)",
    points = listOf(
        67.3 to 100.0, 66.08 to 95.0, 65.12 to 90.0, 64.32 to 85.0, 63.52 to 80.0, 62.72 to 75.0,
        61.92 to 70.0, 61.28 to 65.0, 60.64 to 60.0, 60.0 to 55.0, 59.52 to 50.0, 59.04 to 45.0,
        58.56 to 40.0, 58.08 to 35.0, 57.6 to 30.0, 57.12 to 25.0, 56.48 to 20.0, 55.2 to 15.0,
        53.76 to 10.0, 52.32 to 5.0, 51.0 to 0.0,
    ),
)

/** 48V nominal pack, 13S Li-ion NMC: rest-voltage → SoC, 100% down to 0% in 5% steps. */
internal val TEMPLATE_48V_13S_NMC = CalibrationTemplate(
    label = "48V Li-ion (13S NMC)",
    points = listOf(
        54.6 to 100.0, 53.69 to 95.0, 52.91 to 90.0, 52.26 to 85.0, 51.61 to 80.0, 50.96 to 75.0,
        50.31 to 70.0, 49.79 to 65.0, 49.27 to 60.0, 48.81 to 55.0, 48.36 to 50.0, 47.97 to 45.0,
        47.58 to 40.0, 47.19 to 35.0, 46.8 to 30.0, 46.34 to 25.0, 45.89 to 20.0, 44.85 to 15.0,
        43.68 to 10.0, 42.51 to 5.0, 41.5 to 0.0,
    ),
)

/** The template pre-selected when the calibration screen opens. */
internal val DEFAULT_CALIBRATION_TEMPLATE = TEMPLATE_60V_16S_NMC

/**
 * Parses pasted AI output into calibration points: a JSON array of
 * `{"voltage": x, "percent": y}` objects, or one JSON object per line.
 * Returns the points sorted by voltage, with an empty vehicleId.
 */
internal fun parseCalibrationPoints(text: String): List<CalibrationPoint> {
    val points = mutableListOf<CalibrationPoint>()

    fun doubleOrNull(obj: JSONObject, key: String): Double? =
        if (obj.has(key) && !obj.isNull(key)) runCatching { obj.getDouble(key) }.getOrNull() else null

    fun addPair(obj: JSONObject) {
        val voltage = doubleOrNull(obj, "voltage")
        val percent = doubleOrNull(obj, "percent")
        if (voltage != null && percent != null && voltage > 0.0) {
            points.add(
                CalibrationPoint(
                    id = UUID.randomUUID().toString(),
                    vehicleId = "",
                    voltage = voltage,
                    percent = percent.coerceIn(0.0, 100.0),
                ),
            )
        }
    }

    fun addFromArray(array: JSONArray) {
        for (i in 0 until array.length()) {
            array.optJSONObject(i)?.let(::addPair)
        }
    }

    try {
        val trimmed = text.trim()
        if (trimmed.startsWith("[")) {
            addFromArray(JSONArray(trimmed))
        } else {
            trimmed.lineSequence().forEach { line ->
                val lineText = line.trim().trimEnd(',', ';').trim()
                if (lineText.isEmpty()) return@forEach
                try {
                    addPair(JSONObject(lineText))
                } catch (_: Exception) {
                    // Not a JSON object line: ignore it.
                }
            }
        }
    } catch (_: Exception) {
        // Malformed input: keep whatever parsed cleanly so far.
    }
    // A curve cannot contain two readings at one voltage: keep the last value
    // supplied for a duplicate so a copied table never imports as ERROR points.
    return points.associateBy { it.voltage }.values.sortedBy { it.voltage }
}
