package com.fleetpulse.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fleetpulse.app.data.db.BatteryReplacement
import com.fleetpulse.app.data.db.DEFAULT_BATTERY_GENERATION
import com.fleetpulse.app.data.db.SOURCE_ELECTRICITY
import com.fleetpulse.app.data.db.Vehicle
import com.fleetpulse.app.domain.BatteryGenerations
import com.fleetpulse.app.domain.NumberText
import com.fleetpulse.app.ui.components.EmptyState
import com.fleetpulse.app.ui.components.FormSection
import com.fleetpulse.app.ui.components.KeyboardAwareFormDialog
import com.fleetpulse.app.ui.components.ScrollableDialog
import com.fleetpulse.app.ui.components.bringIntoViewOnIme
import com.fleetpulse.app.ui.components.SectionCard
import com.fleetpulse.app.ui.components.SubpageScaffold
import com.fleetpulse.app.ui.components.VehicleFilterDropdown
import com.fleetpulse.app.ui.components.formatINR
import com.fleetpulse.app.ui.components.formatNum
import com.fleetpulse.app.ui.theme.FleetTheme
import java.time.LocalDate
import java.util.UUID

/**
 * Milestone 8: battery replacement records and generation history.
 *
 * A replacement starts a new battery generation. Earlier usage entries and
 * calibration curves stay attached to their original generation; the active
 * battery's calibration baseline resets for the new generation.
 */
@Composable
fun BatteryReplacementsScreen(
    vehicles: List<Vehicle>,
    replacements: List<BatteryReplacement>,
    selectedVehicle: String,
    onSelectVehicle: (String) -> Unit,
    onSave: (BatteryReplacement, Boolean) -> Boolean,
    onDelete: (String) -> Unit,
    canEditVehicle: (String) -> Boolean,
    onBack: () -> Unit,
) {
    val evVehicles = vehicles.filter { it.energySource == SOURCE_ELECTRICITY }
    val vehicleId = if (selectedVehicle != "ALL" && evVehicles.any { it.id == selectedVehicle }) {
        selectedVehicle
    } else {
        evVehicles.firstOrNull()?.id ?: "ALL"
    }
    val vehicle = evVehicles.firstOrNull { it.id == vehicleId }
    val history = BatteryGenerations.replacementHistory(replacements, vehicleId)
    val activeGeneration = vehicle?.let {
        BatteryGenerations.activeGeneration(it, replacements)
    } ?: DEFAULT_BATTERY_GENERATION
    val editable = vehicle?.let { canEditVehicle(it.id) } ?: false

    var adding by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<BatteryReplacement?>(null) }
    var deleteTarget by remember { mutableStateOf<BatteryReplacement?>(null) }

    SubpageScaffold(
        title = "Battery replacements",
        subtitle = "Replacement history, generations and calibration baselines",
        onBack = onBack,
        actions = {
            if (vehicle != null && editable) {
                Button(onClick = { adding = true }, shape = RoundedCornerShape(12.dp)) {
                    Icon(Icons.Default.Add, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Replacement")
                }
            }
        },
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (evVehicles.isEmpty()) {
                item {
                    EmptyState(
                        icon = Icons.Default.BatteryChargingFull,
                        title = "Battery replacements apply to electric vehicles",
                        message = "Add an electric vehicle first. Replacement records start a new battery generation without rewriting old history.",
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
                    label = "Vehicle",
                )
            }
            if (vehicle != null) {
                item {
                    SectionCard(
                        title = "Active battery",
                        subtitle = "Calibration and efficiency calculations use only the active generation",
                    ) {
                        InfoRow("Current generation", BatteryGenerations.label(activeGeneration))
                        InfoRow(
                            "Rated capacity",
                            vehicle.batteryCapacity?.let { "${formatNum(it, 2)} kWh" } ?: "Not set",
                        )
                        InfoRow(
                            "Calibration baseline (100%)",
                            vehicle.originalFullChargeVoltage?.let { "${formatNum(it, 1)} V" }
                                ?: "Not recorded for this generation",
                        )
                        InfoRow("Replacement records", history.size.toString())
                        Spacer(Modifier.height(4.dp))
                        Text(
                            if (activeGeneration > DEFAULT_BATTERY_GENERATION) {
                                "Recording a replacement reset the active calibration baseline and started a fresh curve " +
                                    "for this generation. Earlier generations keep their own logs and calibration points."
                            } else {
                                "This vehicle is on its original battery. Recording a replacement starts Gen 2, " +
                                    "resets the calibration baseline and preserves all earlier history."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (!editable) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Only the vehicle owner can add, edit or delete replacement records on a shared vehicle.",
                                style = MaterialTheme.typography.bodySmall,
                                color = FleetTheme.statusColors.warning,
                            )
                        }
                    }
                }
            }
            if (history.isEmpty()) {
                item {
                    EmptyState(
                        icon = Icons.Default.BatteryChargingFull,
                        title = "No replacements recorded",
                        message = "Still on the original battery? You can record a replacement here whenever the pack is swapped.",
                    )
                }
            } else {
                item {
                    Text(
                        "Replacement history",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                items(history, key = { it.id }) { replacement ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(Modifier.padding(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        BatteryGenerations.label(replacement.generation),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        "Replaced ${replacement.replacedOn}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (editable) {
                                    IconButton(onClick = { editing = replacement }) {
                                        Icon(Icons.Default.Edit, "Edit battery replacement")
                                    }
                                    IconButton(onClick = { deleteTarget = replacement }) {
                                        Icon(
                                            Icons.Default.Delete,
                                            "Delete battery replacement",
                                            tint = FleetTheme.statusColors.danger,
                                        )
                                    }
                                }
                            }
                            replacement.odometer?.let {
                                InfoRow("Odometer", "${formatNum(it, 1)} km")
                            }
                            replacement.previousCapacityKwh?.let {
                                InfoRow("Previous capacity", "${formatNum(it, 2)} kWh")
                            }
                            replacement.newCapacityKwh?.let {
                                InfoRow("New capacity", "${formatNum(it, 2)} kWh")
                            }
                            replacement.costInr?.let {
                                InfoRow("Replacement cost", formatINR(it, 2))
                            }
                            replacement.baselineFullChargeVoltage?.let {
                                InfoRow("New 100% baseline", "${formatNum(it, 1)} V")
                            }
                            if (replacement.notes.isNotBlank()) {
                                InfoRow("Notes", replacement.notes)
                            }
                        }
                    }
                }
            }
        }
    }

    if (adding || editing != null) {
        BatteryReplacementDialog(
            existing = editing,
            vehicleId = vehicleId,
            onDismiss = {
                adding = false
                editing = null
            },
            onSave = { replacement, isNew ->
                if (onSave(replacement, isNew)) {
                    adding = false
                    editing = null
                }
            },
        )
    }

    deleteTarget?.let { target ->
        ScrollableDialog(
            onDismissRequest = { deleteTarget = null },
            title = "Delete battery replacement?",
            actions = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = { deleteTarget = null }) { Text("Cancel") }
                    Spacer(Modifier.width(8.dp))
                    TextButton(onClick = {
                        onDelete(target.id)
                        deleteTarget = null
                    }) { Text("Delete", color = FleetTheme.statusColors.danger) }
                }
            },
        ) {
            Text(
                "Remove the ${BatteryGenerations.label(target.generation)} record from ${target.replacedOn}. " +
                    "Usage logs and calibration points stay attached to their generations; the active generation " +
                    "returns to the highest remaining replacement.",
            )
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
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

@Composable
private fun BatteryReplacementDialog(
    existing: BatteryReplacement?,
    vehicleId: String,
    onDismiss: () -> Unit,
    onSave: (BatteryReplacement, Boolean) -> Unit,
) {
    var replacedOn by remember { mutableStateOf(existing?.replacedOn ?: LocalDate.now().toString()) }
    var odometer by remember { mutableStateOf(existing?.odometer?.let { NumberText.plain(it) } ?: "") }
    var previousCapacity by remember {
        mutableStateOf(existing?.previousCapacityKwh?.let { NumberText.plain(it) } ?: "")
    }
    var newCapacity by remember {
        mutableStateOf(existing?.newCapacityKwh?.let { NumberText.plain(it) } ?: "")
    }
    var cost by remember { mutableStateOf(existing?.costInr?.let { NumberText.plain(it) } ?: "") }
    var baseline by remember {
        mutableStateOf(existing?.baselineFullChargeVoltage?.let { NumberText.plain(it) } ?: "")
    }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }

    KeyboardAwareFormDialog(
        onDismissRequest = onDismiss,
        title = if (existing == null) "Record battery replacement" else "Edit battery replacement",
        confirmLabel = "Save",
        onConfirm = {
            onSave(
                BatteryReplacement(
                    id = existing?.id ?: UUID.randomUUID().toString(),
                    vehicleId = vehicleId,
                    replacedOn = replacedOn.trim(),
                    odometer = NumberText.parse(odometer),
                    generation = existing?.generation ?: 2,
                    previousCapacityKwh = NumberText.parse(previousCapacity),
                    newCapacityKwh = NumberText.parse(newCapacity),
                    costInr = NumberText.parse(cost),
                    baselineFullChargeVoltage = NumberText.parse(baseline),
                    notes = notes.trim(),
                    isSample = false,
                    createdAt = existing?.createdAt ?: System.currentTimeMillis(),
                ),
                existing == null,
            )
        },
        confirmEnabled = replacedOn.trim().isNotBlank(),
    ) {
        FormSection("Replacement") {
            OutlinedTextField(
                value = replacedOn,
                onValueChange = { replacedOn = it },
                label = { Text("Date (yyyy-MM-dd)") },
                modifier = Modifier
                    .fillMaxWidth()
                    .bringIntoViewOnIme(),
                shape = RoundedCornerShape(14.dp),
            )
            OutlinedTextField(
                value = odometer,
                onValueChange = { odometer = it },
                label = { Text("Odometer (km, optional)") },
                modifier = Modifier
                    .fillMaxWidth()
                    .bringIntoViewOnIme(),
                shape = RoundedCornerShape(14.dp),
            )
            OutlinedTextField(
                value = previousCapacity,
                onValueChange = { previousCapacity = it },
                label = { Text("Previous battery capacity (kWh, optional)") },
                modifier = Modifier
                    .fillMaxWidth()
                    .bringIntoViewOnIme(),
                shape = RoundedCornerShape(14.dp),
            )
            OutlinedTextField(
                value = newCapacity,
                onValueChange = { newCapacity = it },
                label = { Text("New battery capacity (kWh, optional)") },
                modifier = Modifier
                    .fillMaxWidth()
                    .bringIntoViewOnIme(),
                shape = RoundedCornerShape(14.dp),
            )
            OutlinedTextField(
                value = cost,
                onValueChange = { cost = it },
                label = { Text("Replacement cost (INR, optional)") },
                modifier = Modifier
                    .fillMaxWidth()
                    .bringIntoViewOnIme(),
                shape = RoundedCornerShape(14.dp),
            )
            OutlinedTextField(
                value = baseline,
                onValueChange = { baseline = it },
                label = { Text("New 100% baseline voltage (V, optional)") },
                modifier = Modifier
                    .fillMaxWidth()
                    .bringIntoViewOnIme(),
                shape = RoundedCornerShape(14.dp),
            )
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Notes (optional)") },
                modifier = Modifier
                    .fillMaxWidth()
                    .bringIntoViewOnIme(),
                minLines = 3,
                shape = RoundedCornerShape(14.dp),
            )
            Text(
                "Recording a replacement starts the next battery generation and resets the active calibration " +
                    "baseline. Earlier usage entries and calibration points are kept in their original generation.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
