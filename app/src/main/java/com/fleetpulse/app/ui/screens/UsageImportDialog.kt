package com.fleetpulse.app.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.fleetpulse.app.data.db.Vehicle
import com.fleetpulse.app.domain.UsageImport
import com.fleetpulse.app.domain.UsageImportPreview
import com.fleetpulse.app.domain.UsageImportStatus
import com.fleetpulse.app.domain.VehicleDisplayIdentity
import com.fleetpulse.app.support.SupportActions
import com.fleetpulse.app.ui.theme.FleetAmber
import com.fleetpulse.app.ui.theme.FleetGreen
import com.fleetpulse.app.ui.theme.FleetRed
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Select vehicles → copy prompt → paste → preview → confirm import flow.
 *
 * The assistant prompt is plain text the person copies into any chat app; the
 * app never calls an AI service itself. The person picks one or more existing
 * vehicles first, so the prompt only lists them and the parser rejects rows
 * for any other vehicle. Fill-type provenance is explicit in the generated
 * prompt; guessed/unverified fill types are blocked. Nothing is stored until
 * the person presses Import, and the preview spells out exactly which rows
 * are valid, duplicates or invalid.
 */
@Composable
fun UsageImportDialog(
    vehicles: List<Vehicle>,
    onPreview: (String, Set<String>) -> Result<UsageImportPreview>,
    onCommit: (UsageImportPreview) -> Unit,
    onDismiss: () -> Unit,
    vehicleReferences: Map<String, String> = emptyMap(),
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selectedIds by remember { mutableStateOf(emptySet<String>()) }
    var vehicleQuery by remember { mutableStateOf("") }
    var json by remember { mutableStateOf("") }
    var preview by remember { mutableStateOf<UsageImportPreview?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var readingFile by remember { mutableStateOf(false) }

    val selectedVehicles = vehicles.filter { it.id in selectedIds }
    val prompt = remember(selectedVehicles) {
        if (selectedVehicles.isEmpty()) "" else UsageImport.aiPrompt(selectedVehicles)
    }
    val query = vehicleQuery.trim().lowercase()
    val matchingVehicles = vehicles.filter { v ->
        val ref = vehicleReferences[v.id] ?: VehicleDisplayIdentity.reference(v)
        query.isEmpty() ||
            v.name.lowercase().contains(query) ||
            v.id.lowercase().contains(query) ||
            v.regNo.lowercase().contains(query) ||
            v.type.lowercase().contains(query) ||
            ref.lowercase().contains(query)
    }

    fun toggleVehicle(vehicleId: String) {
        selectedIds = if (vehicleId in selectedIds) selectedIds - vehicleId else selectedIds + vehicleId
        preview = null
        error = null
    }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        readingFile = true
        scope.launch {
            val text = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                }.getOrNull()
            }
            readingFile = false
            if (text.isNullOrBlank()) {
                error = "That file could not be read or is empty."
            } else {
                json = text
                preview = null
                error = null
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .heightIn(max = 720.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text("Import usage log", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Import a JSON file created by any assistant. Existing entries are never modified; " +
                        "valid rows are appended only after you confirm.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Text("1 · Choose one or more vehicles", style = MaterialTheme.typography.titleSmall)
                Text(
                    "The prompt lists only the vehicles you select, and rows for any other vehicle are rejected. " +
                        "Importing never creates vehicles.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (vehicles.isEmpty()) {
                    Text(
                        "Add a vehicle in Garage first.",
                        style = MaterialTheme.typography.bodySmall,
                        color = FleetAmber,
                    )
                } else {
                    OutlinedTextField(
                        value = vehicleQuery,
                        onValueChange = { vehicleQuery = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Search vehicles") },
                        singleLine = true,
                    )
                    if (matchingVehicles.isEmpty()) {
                        Text(
                            "No vehicles match \"$vehicleQuery\".",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            ),
                            shape = RoundedCornerShape(16.dp),
                        ) {
                            Column(Modifier.padding(vertical = 4.dp)) {
                                matchingVehicles.forEach { vehicle ->
                                    val checked = vehicle.id in selectedIds
                                    val ref = vehicleReferences[vehicle.id]
                                        ?: VehicleDisplayIdentity.reference(vehicle)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .toggleable(
                                                value = checked,
                                                role = Role.Checkbox,
                                                onValueChange = { toggleVehicle(vehicle.id) },
                                            )
                                            .padding(horizontal = 10.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Checkbox(checked = checked, onCheckedChange = null)
                                        Spacer(Modifier.width(6.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                vehicle.name + if (vehicle.isSample) " · SAMPLE" else "",
                                                style = MaterialTheme.typography.bodyMedium,
                                            )
                                            Text(
                                                "$ref · ${vehicle.type} · " +
                                                    vehicle.regNo.ifBlank { "No registration" },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Text(
                        if (selectedIds.isEmpty()) {
                            "Select at least one vehicle to generate the prompt."
                        } else {
                            "${selectedIds.size} selected: " +
                                selectedVehicles.joinToString(", ") { it.name }
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selectedIds.isEmpty()) FleetAmber else FleetGreen,
                    )
                }

                Text("2 · Copy this prompt into an AI chat", style = MaterialTheme.typography.titleSmall)
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (selectedVehicles.isEmpty()) {
                            Text(
                                "The prompt will appear here after you select at least one vehicle.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            SelectionContainer {
                                Text(
                                    prompt,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                                    ),
                                    modifier = Modifier
                                        .heightIn(max = 180.dp)
                                        .verticalScroll(rememberScrollState()),
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                if (SupportActions.copyText(context, "FleetPulse import prompt", prompt)) {
                                    error = null
                                }
                            },
                            enabled = selectedVehicles.isNotEmpty(),
                        ) {
                            Icon(Icons.Default.ContentCopy, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Copy prompt")
                        }
                    }
                }

                Text("3 · Paste the JSON reply", style = MaterialTheme.typography.titleSmall)
                OutlinedTextField(
                    value = json,
                    onValueChange = {
                        json = it
                        preview = null
                        error = null
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp, max = 220.dp),
                    placeholder = {
                        Text(
                            "{\"schema\": \"${UsageImport.SCHEMA}\", " +
                                "\"version\": ${UsageImport.VERSION}, …}",
                        )
                    },
                    textStyle = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                    ),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(
                        onClick = { filePicker.launch(arrayOf("application/json", "text/plain", "*/*")) },
                        enabled = !readingFile,
                    ) {
                        Text(if (readingFile) "Reading…" else "Open .json file")
                    }
                    Button(
                        onClick = {
                            error = null
                            onPreview(json, selectedIds).fold(
                                onSuccess = { preview = it },
                                onFailure = {
                                    preview = null
                                    error = it.message ?: "The JSON could not be parsed."
                                },
                            )
                        },
                        enabled = json.isNotBlank() && selectedVehicles.isNotEmpty(),
                    ) {
                        Text("Preview")
                    }
                }

                error?.let {
                    // Never a partial import: the whole document is rejected
                    // with the parser's explanation.
                    Text(it, style = MaterialTheme.typography.bodySmall, color = FleetRed)
                }

                preview?.let { result -> ImportPreviewBlock(result) }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    val valid = preview?.validEntries?.size ?: 0
                    Button(
                        onClick = {
                            preview?.let {
                                onCommit(it)
                                onDismiss()
                            }
                        },
                        enabled = valid > 0,
                        modifier = Modifier.padding(start = 8.dp),
                    ) {
                        Text(if (valid > 0) "Import $valid ${if (valid == 1) "entry" else "entries"}" else "Nothing to import")
                    }
                }
            }
        }
    }
}

@Composable
private fun ImportPreviewBlock(preview: UsageImportPreview) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("4 · Review before importing", style = MaterialTheme.typography.titleSmall)
        Text(
            "${preview.totalCount} rows · ${preview.validEntries.size} will be imported · " +
                "${preview.duplicateCount} duplicate · ${preview.invalidCount} invalid",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (preview.schema == UsageImport.SCHEMA_V1) {
            Text(
                "Legacy v1 document: fill-type provenance was not part of this format. " +
                    "Only the stated fill types are imported; nothing is guessed.",
                style = MaterialTheme.typography.bodySmall,
                color = FleetAmber,
            )
        }
        if (preview.duplicateCount > 0 || preview.invalidCount > 0) {
            Text(
                "Duplicates and invalid rows are skipped, never silently merged or corrected. " +
                    "Existing records stay exactly as they are.",
                style = MaterialTheme.typography.bodySmall,
                color = FleetAmber,
            )
        }
        preview.rows.forEach { row ->
            val tint = when (row.status) {
                UsageImportStatus.VALID -> FleetGreen
                UsageImportStatus.DUPLICATE -> FleetAmber
                UsageImportStatus.INVALID -> FleetRed
            }
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, tint.copy(alpha = 0.5f)),
                shape = RoundedCornerShape(12.dp),
            ) {
                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        "Row ${row.index + 1} · ${row.status.name.lowercase().replaceFirstChar { it.uppercase() }}" +
                            (row.entry?.let { " · ${it.date} · ${it.fillType}" } ?: ""),
                        style = MaterialTheme.typography.labelMedium,
                        color = tint,
                    )
                    row.messages.take(4).forEach { message ->
                        Text(
                            message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
