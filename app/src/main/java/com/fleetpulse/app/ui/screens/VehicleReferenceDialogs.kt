package com.fleetpulse.app.ui.screens

import com.fleetpulse.app.ui.components.AdaptiveActionRow
import com.fleetpulse.app.ui.components.AdaptiveTwoColumn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.fleetpulse.app.data.db.Vehicle
import com.fleetpulse.app.data.repo.VehicleCatalogSearch
import com.fleetpulse.app.data.repo.VehicleReferenceCatalogEntry
import com.fleetpulse.app.data.repo.VehicleReferenceVehicleRecord
import com.fleetpulse.app.domain.ReferenceRelink
import com.fleetpulse.app.domain.ReferenceSpecs
import com.fleetpulse.app.ui.components.FormSection
import com.fleetpulse.app.ui.components.LabelValueRow
import com.fleetpulse.app.ui.components.ScreenHeader
import com.fleetpulse.app.ui.components.SectionCard
import kotlinx.coroutines.launch

/**
 * Read-only reference specifications for one vehicle. Values come from that
 * vehicle's own stored record; a missing section says so instead of borrowing
 * another variant's numbers.
 */
@Composable
fun VehicleSpecsDialog(vehicle: Vehicle, onDismiss: () -> Unit) {
    val sheet = remember(vehicle) { ReferenceSpecs.sheet(vehicle) }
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
                    title = "Specifications",
                    subtitle = sheet.modelLabel ?: vehicle.name,
                    onBack = onDismiss,
                )
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 8.dp,
                        bottom = 32.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        SectionCard(title = "Source") {
                            if (!sheet.linked) {
                                Text(
                                    "This vehicle is not linked to a reference record. Add a catalogue vehicle to see " +
                                        "published specifications, or keep entering your own values.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            } else {
                                LabelValueRow(
                                    "Verification",
                                    sheet.verificationStatus ?: "Not stated",
                                )
                                LabelValueRow(
                                    "Publisher",
                                    sheet.publisher ?: "Not published in this record",
                                )
                                LabelValueRow(
                                    "Interval",
                                    sheet.interval?.label ?: "Not published",
                                )
                                Text(
                                    "Only fields present in this vehicle's record are shown. A missing value is " +
                                        "never filled from another variant.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    if (sheet.userValues.isNotEmpty()) {
                        item {
                            SectionCard(title = "Your values") {
                                sheet.userValues.forEach { LabelValueRow(it.label, "${it.value}  ·  ${it.note}") }
                            }
                        }
                    }
                    items(sheet.sections.filter { it.items.isNotEmpty() }) { section ->
                        SectionCard(title = section.title) {
                            section.items.forEach { item ->
                                LabelValueRow(item.label, buildString {
                                    append(item.value)
                                    item.note?.let { append("  ·  "); append(it) }
                                })
                            }
                        }
                    }
                    items(sheet.sections.filter { it.items.isEmpty() }) { section ->
                        SectionCard(title = section.title) {
                            Text(
                                section.unavailableReason ?: "Not published for this variant.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Re-link workflow: search the reference catalogue, compare the new record
 * with the current values, and apply only after confirmation. History, IDs and
 * relationships are never touched.
 */
@Composable
fun ReferenceRelinkDialog(
    vehicle: Vehicle,
    databaseVersion: String,
    onSearch: suspend (String) -> List<VehicleReferenceCatalogEntry>,
    onLoadRecord: suspend (String) -> VehicleReferenceVehicleRecord?,
    onDismiss: () -> Unit,
    onApply: (Vehicle) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf<List<VehicleReferenceCatalogEntry>>(emptyList()) }
    var searched by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf<ReferenceRelink.Draft?>(null) }
    var applyReference by remember { mutableStateOf<Set<ReferenceRelink.Field>>(emptySet()) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    fun runSearch() {
        if (query.isBlank()) return
        searching = true
        error = null
        scope.launch {
            runCatching { onSearch(query) }
                .onSuccess {
                    results = VehicleCatalogSearch.search(it, query, 20)
                    searched = true
                }
                .onFailure { error = it.message ?: "Search failed" }
            searching = false
        }
    }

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
                    title = "Reference record",
                    subtitle = vehicle.name,
                    onBack = onDismiss,
                )
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 8.dp,
                        bottom = 32.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        SectionCard(title = "Current link") {
                            LabelValueRow(
                                "Record",
                                vehicle.referenceRecordId ?: "No reference record linked",
                            )
                            LabelValueRow(
                                "Database",
                                vehicle.referenceDatabaseVersion ?: "—",
                            )
                            Text(
                                "Relinking updates specifications only. Vehicle ID, name, registration, odometer, " +
                                    "usage, maintenance, calibration and reserve readings are kept.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    if (draft == null) {
                        item {
                            OutlinedTextField(
                                value = query,
                                onValueChange = { query = it },
                                label = { Text("Search manufacturer, model or variant") },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                            )
                            TextButton(onClick = { runSearch() }, enabled = !searching && query.isNotBlank()) {
                                Text(if (searching) "Searching…" else "Search")
                            }
                        }
                        if (searched && results.isEmpty()) {
                            item {
                                Text(
                                    "No matching record. Your current link and all history stay unchanged.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        items(results, key = { it.id }) { entry ->
                            SectionCard(title = "${entry.brand} ${entry.model}".trim()) {
                                Text(
                                    listOfNotNull(
                                        entry.variant.takeIf { it.isNotBlank() },
                                        entry.year.takeIf { it > 0 }?.toString(),
                                        entry.category.replace('_', ' '),
                                    ).joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Button(
                                    onClick = {
                                        loading = true
                                        error = null
                                        scope.launch {
                                            runCatching { onLoadRecord(entry.recordPath) }
                                                .onSuccess { record ->
                                                    if (record == null) {
                                                        error = "This record could not be loaded."
                                                    } else {
                                                        val created = ReferenceRelink.draft(
                                                            vehicle,
                                                            record,
                                                            databaseVersion,
                                                        )
                                                        draft = created
                                                        applyReference = created.changes
                                                            .filter { !it.conflict && !it.removed }
                                                            .map { it.field }
                                                            .toSet()
                                                    }
                                                }
                                                .onFailure { error = it.message ?: "Record failed to load" }
                                            loading = false
                                        }
                                    },
                                    enabled = !loading,
                                ) { Text(if (loading) "Loading…" else "Compare") }
                            }
                        }
                        error?.let { message ->
                            item {
                                Text(
                                    message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    } else {
                        val currentDraft = draft!!
                        item {
                            SectionCard(title = "New record") {
                                Text(currentDraft.recordLabel, style = MaterialTheme.typography.titleSmall)
                                LabelValueRow("Verification", currentDraft.verificationStatus ?: "Not stated")
                                LabelValueRow("Database", currentDraft.databaseVersion)
                            }
                        }
                        if (currentDraft.unchanged.isNotEmpty()) {
                            item {
                                SectionCard(title = "Will be updated") {
                                    currentDraft.unchanged.forEach {
                                        LabelValueRow(
                                            it.field.label,
                                            "${it.current ?: "—"}  →  ${it.reference ?: "—"}",
                                        )
                                    }
                                }
                            }
                        }
                        if (currentDraft.conflicts.isNotEmpty()) {
                            item {
                                SectionCard(title = "Your values — choose per field") {
                                    Text(
                                        "These differ from the previous reference record, so they are treated as your " +
                                            "own values. Keeping them is the default.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    currentDraft.conflicts.forEach { change ->
                                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(
                                                change.field.label,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                            Text(
                                                "Mine: ${change.current ?: "—"} · Reference: ${change.reference ?: "—"}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            AdaptiveActionRow {
                                                FilterChip(
                                                    selected = change.field !in applyReference,
                                                    onClick = {
                                                        applyReference = applyReference - change.field
                                                    },
                                                    label = { Text("Keep mine") },
                                                )
                                                FilterChip(
                                                    selected = change.field in applyReference,
                                                    onClick = {
                                                        applyReference = applyReference + change.field
                                                    },
                                                    label = { Text("Use reference") },
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        if (currentDraft.removedFields.isNotEmpty()) {
                            item {
                                SectionCard(title = "No longer published") {
                                    Text(
                                        currentDraft.removedFields.joinToString(", ") { it.field.label } +
                                            " — the new record does not publish these, so your values are kept.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                        item {
                            AdaptiveTwoColumn(
                                first = {
                                    Button(
                                        onClick = {
                                            onApply(ReferenceRelink.apply(currentDraft, applyReference))
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                    ) { Text("Apply relink") }
                                },
                                second = {
                                    TextButton(
                                        onClick = {
                                            draft = null
                                            results = emptyList()
                                            searched = false
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                    ) { Text("Cancel") }
                                },
                            )
                            Text(
                                "Cancel keeps the current link; nothing is saved.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}
