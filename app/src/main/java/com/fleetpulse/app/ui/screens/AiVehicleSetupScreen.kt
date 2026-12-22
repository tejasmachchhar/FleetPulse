package com.fleetpulse.app.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fleetpulse.app.data.db.SOURCE_ELECTRICITY
import com.fleetpulse.app.data.db.Vehicle
import com.fleetpulse.app.domain.VehicleConfigImport
import com.fleetpulse.app.domain.VehicleConfigImport.ConfigSource
import com.fleetpulse.app.domain.VehicleConfigImport.DuplicateMatch
import com.fleetpulse.app.domain.VehicleConfigImport.FieldStatus
import com.fleetpulse.app.domain.VehicleConfigImport.SetupInputs
import com.fleetpulse.app.domain.VehicleConfigImport.SpecField
import com.fleetpulse.app.domain.VehicleConfigImport.SpecGroup
import com.fleetpulse.app.domain.VehicleConfigImport.ValidatedVehicleConfig
import com.fleetpulse.app.domain.VehicleConfigImport.VehicleConfigDraft
import com.fleetpulse.app.support.SupportActions
import com.fleetpulse.app.ui.components.ConfirmDialog
import com.fleetpulse.app.ui.components.DecimalField
import com.fleetpulse.app.ui.components.ScreenHeader
import com.fleetpulse.app.ui.components.SectionCard
import com.fleetpulse.app.ui.theme.FleetAmber
import com.fleetpulse.app.ui.theme.FleetBlue
import com.fleetpulse.app.ui.theme.FleetGreen
import com.fleetpulse.app.ui.theme.FleetRed
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * State for the AI-assisted path, remembered by [VehicleSetupWizard] so
 * entering the manual wizard and coming back never loses the prompt inputs or
 * pasted JSON.
 */
@Stable
class AiVehicleSetupState {
    var inputs by mutableStateOf(SetupInputs())
    var jsonText by mutableStateOf("")
    var draft by mutableStateOf<VehicleConfigDraft?>(null)
    var error by mutableStateOf<String?>(null)
    var info by mutableStateOf<String?>(null)
}

/**
 * Guided offline flow:
 *
 * 1. Optional minimal vehicle facts.
 * 2. Copy a prompt generated from FleetPulse's real import metadata.
 * 3. Paste / open the assistant's JSON reply (validated locally).
 * 4. Review and edit every value with provenance labels, then save after
 *    explicit confirmation (and duplicate confirmation when applicable).
 *
 * FleetPulse never contacts an AI service, sends data automatically, or asks
 * for an API key. Untrusted JSON stays in memory until the person saves.
 */
@Composable
fun AiVehicleSetupScreen(
    state: AiVehicleSetupState,
    existingVehicles: List<Vehicle>,
    nextVehicleId: String,
    isSaving: Boolean,
    saveError: String?,
    onSave: (ValidatedVehicleConfig) -> Unit,
    onManualFallback: (SetupInputs) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var readingFile by remember { mutableStateOf(false) }
    var pendingDuplicate by remember {
        mutableStateOf<Pair<ValidatedVehicleConfig, List<DuplicateMatch>>?>(null)
    }

    val prompt = remember(state.inputs) { VehicleConfigImport.aiPrompt(state.inputs) }

    fun parseText(text: String) {
        state.error = null
        state.info = null
        VehicleConfigImport.parse(text).fold(
            onSuccess = { parsed ->
                state.draft = parsed.toDraft()
                state.info = "JSON checked on this device. Review the imported values below before saving."
            },
            onFailure = { failure ->
                state.draft = null
                state.error = failure.message ?: "That JSON could not be validated."
            },
        )
    }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        readingFile = true
        state.error = null
        state.info = null
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                VehicleConfigImport.readJsonFile {
                    context.contentResolver.openInputStream(uri)
                }
            }
            readingFile = false
            result.fold(
                onSuccess = { text ->
                    state.jsonText = text
                    parseText(text)
                },
                onFailure = { failure ->
                    state.draft = null
                    state.error = failure.message ?: "That file could not be read."
                },
            )
        }
    }

    fun requestSave() {
        val draft = state.draft ?: return
        state.error = null
        state.info = null
        VehicleConfigImport.validateDraft(draft).fold(
            onSuccess = { validated ->
                state.draft = validated.draft
                val candidate = validated.toVehicle(nextVehicleId.ifBlank { "preview" })
                val duplicates = VehicleConfigImport.findLikelyDuplicates(candidate, existingVehicles)
                if (duplicates.isNotEmpty()) {
                    pendingDuplicate = validated to duplicates
                } else {
                    onSave(validated)
                }
            },
            onFailure = { failure ->
                state.error = failure.message ?: "Check the highlighted values before saving."
            },
        )
    }

    BackHandler(enabled = !isSaving) { onBack() }

    Card(
        Modifier
            .fillMaxSize()
            .imePadding(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(Modifier.fillMaxSize()) {
            ScreenHeader(
                title = "Add vehicle with AI research",
                subtitle = "Copy a prompt, get JSON from an AI assistant, then review it here",
                onBack = { if (!isSaving) onBack() },
            )
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "ai-intro") {
                    SectionCard(title = "How this works") {
                        Text(
                            "1. Enter whatever details you know — every field is optional.\n" +
                                "2. Copy the generated prompt into a web-enabled AI chat.\n" +
                                "3. Paste or open the JSON reply. FleetPulse validates it on this device.\n" +
                                "4. Review verified, estimated and unknown values, edit if needed, then save.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Text(
                            VehicleConfigImport.recommendedAssistantText(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            "Privacy: FleetPulse does not call any AI service and sends nothing automatically. " +
                                "There is no API key, login or subscription. You decide what to copy and where. " +
                                "Pasted or picked JSON is treated as untrusted and validated locally before anything is saved.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedButton(
                            onClick = { onManualFallback(state.inputs) },
                            enabled = !isSaving,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Enter manually instead")
                        }
                    }
                }

                item(key = "ai-inputs") {
                    SectionCard(
                        title = "1 · Vehicle clues (all optional)",
                        subtitle = "At least one of name, manufacturer or model is enough to start",
                    ) {
                        OutlinedTextField(
                            value = state.inputs.nickname,
                            onValueChange = { state.inputs = state.inputs.copy(nickname = it) },
                            label = { Text("Name / nickname (optional)") },
                            placeholder = { Text("e.g. My scooter") },
                            singleLine = true,
                            enabled = !isSaving,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = state.inputs.manufacturer,
                            onValueChange = { state.inputs = state.inputs.copy(manufacturer = it) },
                            label = { Text("Manufacturer / brand (if known)") },
                            singleLine = true,
                            enabled = !isSaving,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = state.inputs.model,
                            onValueChange = { state.inputs = state.inputs.copy(model = it) },
                            label = { Text("Model (if known)") },
                            singleLine = true,
                            enabled = !isSaving,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = state.inputs.variant,
                            onValueChange = { state.inputs = state.inputs.copy(variant = it) },
                            label = { Text("Variant / trim (if known)") },
                            singleLine = true,
                            enabled = !isSaving,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = state.inputs.generation,
                            onValueChange = { state.inputs = state.inputs.copy(generation = it) },
                            label = { Text("Generation (if known)") },
                            singleLine = true,
                            enabled = !isSaving,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = state.inputs.year,
                            onValueChange = { value ->
                                if (value.isEmpty() || value.matches(Regex("^\\d{0,4}$"))) {
                                    state.inputs = state.inputs.copy(year = value)
                                }
                            },
                            label = { Text("Model year (if known)") },
                            singleLine = true,
                            enabled = !isSaving,
                            modifier = Modifier.fillMaxWidth(),
                        )

                        Text("Category (optional)", style = MaterialTheme.typography.labelMedium)
                        Row(
                            Modifier
                                .horizontalScroll(rememberScrollState())
                                .padding(vertical = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            VehicleConfigImport.CATEGORY_NAMES.forEach { (id, name) ->
                                FilterChip(
                                    selected = state.inputs.category == id,
                                    onClick = {
                                        state.inputs = state.inputs.copy(
                                            category = if (state.inputs.category == id) "" else id,
                                        )
                                    },
                                    label = { Text(name) },
                                    enabled = !isSaving,
                                )
                            }
                        }

                        Text("Fuel / energy type (optional)", style = MaterialTheme.typography.labelMedium)
                        Row(
                            Modifier
                                .horizontalScroll(rememberScrollState())
                                .padding(vertical = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            VehicleConfigImport.SUPPORTED_ENERGY_SOURCES.forEach { source ->
                                FilterChip(
                                    selected = state.inputs.energySource == source,
                                    onClick = {
                                        state.inputs = state.inputs.copy(
                                            energySource = if (state.inputs.energySource == source) "" else source,
                                        )
                                    },
                                    label = { Text(source) },
                                    enabled = !isSaving,
                                )
                            }
                        }

                        OutlinedTextField(
                            value = state.inputs.batteryCapacityKwh,
                            onValueChange = { state.inputs = state.inputs.copy(batteryCapacityKwh = it) },
                            label = { Text("Battery capacity (kWh, if known)") },
                            singleLine = true,
                            enabled = !isSaving,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = state.inputs.fuelTankLiters,
                            onValueChange = { state.inputs = state.inputs.copy(fuelTankLiters = it) },
                            label = { Text("Fuel tank capacity (L, if known)") },
                            singleLine = true,
                            enabled = !isSaving,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = state.inputs.ratedKmPerCharge,
                            onValueChange = { state.inputs = state.inputs.copy(ratedKmPerCharge = it) },
                            label = { Text("Rated range per charge (km, if known)") },
                            singleLine = true,
                            enabled = !isSaving,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = state.inputs.powerKw,
                            onValueChange = { state.inputs = state.inputs.copy(powerKw = it) },
                            label = { Text("Power (kW, if known)") },
                            singleLine = true,
                            enabled = !isSaving,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                item(key = "ai-prompt") {
                    SectionCard(
                        title = "2 · Copy this prompt",
                        subtitle = "Paste it into a web-enabled AI chat, such as ChatGPT, Gemini, Copilot or Claude",
                    ) {
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            ),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                SelectionContainer {
                                    Text(
                                        prompt,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontFamily = FontFamily.Monospace,
                                        ),
                                        modifier = Modifier
                                            .heightIn(max = 240.dp)
                                            .verticalScroll(rememberScrollState()),
                                    )
                                }
                                OutlinedButton(
                                    onClick = {
                                        val copies = SupportActions.copyText(
                                            context,
                                            "FleetPulse vehicle configuration prompt",
                                            prompt,
                                        )
                                        if (copies) {
                                            state.error = null
                                            state.info = "Prompt copied. Paste it into your AI chat, then bring its JSON reply back here."
                                        } else {
                                            state.error = "Could not copy the prompt. Select and copy it manually."
                                        }
                                    },
                                    enabled = !isSaving,
                                ) {
                                    Icon(Icons.Default.ContentCopy, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Copy prompt")
                                }
                            }
                        }
                        if (!state.inputs.hasIdentifyingInfo()) {
                            Text(
                                "Tip: add a name, manufacturer or model above for a more focused answer. You can still copy the prompt now.",
                                style = MaterialTheme.typography.labelSmall,
                                color = FleetAmber,
                            )
                        }
                    }
                }

                item(key = "ai-json") {
                    SectionCard(
                        title = "3 · Bring back the AI's JSON reply",
                        subtitle = "Paste the reply below or open a .json file saved from the chat",
                    ) {
                        OutlinedTextField(
                            value = state.jsonText,
                            onValueChange = { value ->
                                state.jsonText = value
                                state.draft = null
                                state.error = null
                                state.info = null
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 120.dp, max = 220.dp),
                            label = { Text("JSON reply") },
                            placeholder = {
                                Text("{\"schema\": \"${VehicleConfigImport.SCHEMA}\", \"version\": ${VehicleConfigImport.VERSION}, …}")
                            },
                            textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            enabled = !isSaving,
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OutlinedButton(
                                onClick = {
                                    filePicker.launch(arrayOf("application/json", "text/plain", "*/*"))
                                },
                                enabled = !isSaving && !readingFile,
                            ) {
                                Text(if (readingFile) "Reading…" else "Open .json file")
                            }
                            Button(
                                onClick = { parseText(state.jsonText) },
                                enabled = !isSaving && state.jsonText.isNotBlank() && !readingFile,
                            ) {
                                Text("Validate JSON")
                            }
                        }
                        if (readingFile) {
                            LinearProgressIndicator(Modifier.fillMaxWidth())
                        }
                        Text(
                            "Validation happens locally on this phone. Only the documented FleetPulse schema is " +
                                "accepted; unknown fields, unsupported versions and placeholder values are rejected.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                val draft = state.draft
                if (draft != null) {
                    item(key = "ai-review-identity") {
                        ReviewIdentityCard(
                            draft = draft,
                            enabled = !isSaving,
                            onChange = { state.draft = it },
                        )
                    }
                    SpecGroup.entries.forEach { group ->
                        item(key = "ai-review-${group.name}") {
                            ReviewSpecGroupCard(
                                group = group,
                                draft = draft,
                                enabled = !isSaving,
                                onChange = { state.draft = it },
                            )
                        }
                    }
                    item(key = "ai-review-verification") {
                        ReviewVerificationCard(
                            draft = draft,
                            enabled = !isSaving,
                            onChange = { state.draft = it },
                        )
                    }
                    item(key = "ai-review-ownership") {
                        ReviewOwnershipCard(
                            draft = draft,
                            enabled = !isSaving,
                            onChange = { state.draft = it },
                        )
                    }
                    item(key = "ai-save") {
                        SectionCard(
                            title = "4 · Save vehicle",
                            subtitle = "Existing vehicles and usage logs are never changed",
                        ) {
                            Text(
                                "Saving adds a new vehicle with the values shown above. It starts with no usage history; " +
                                    "log its first reading from the + button. You can edit it later.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Button(
                                onClick = { requestSave() },
                                enabled = !isSaving,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(if (isSaving) "Saving…" else "Save vehicle")
                            }
                            OutlinedButton(
                                onClick = { onManualFallback(state.inputs) },
                                enabled = !isSaving,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text("Enter manually instead")
                            }
                        }
                    }
                }

                (state.error ?: saveError)?.let { message ->
                    item(key = "ai-error") {
                        Text(
                            message,
                            style = MaterialTheme.typography.bodySmall,
                            color = FleetRed,
                        )
                    }
                }
                state.info?.let { message ->
                    item(key = "ai-info") {
                        Text(
                            message,
                            style = MaterialTheme.typography.bodySmall,
                            color = FleetGreen,
                        )
                    }
                }
                item(key = "ai-bottom-space") { Spacer(Modifier.size(24.dp)) }
            }

            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = { onManualFallback(state.inputs) },
                    enabled = !isSaving,
                ) { Text("Manual setup") }
                TextButton(
                    onClick = { if (!isSaving) onBack() },
                    enabled = !isSaving,
                ) { Text("Back to search") }
            }
        }
    }

    pendingDuplicate?.let { (validated, matches) ->
        val message = buildString {
            append("These existing vehicles look similar to the one you are adding:\n")
            matches.take(3).forEach { match ->
                append("\n• ")
                append(match.vehicle.name)
                append(" (")
                append(match.reasons.joinToString("; "))
                append(")")
            }
            if (matches.size > 3) append("\n\n…and ${matches.size - 3} more.")
            append("\n\nAdding creates a separate new vehicle. Existing vehicles and usage logs are not changed.")
        }
        ConfirmDialog(
            title = "Possible duplicate vehicle",
            message = message,
            confirmLabel = "Add anyway",
            destructive = true,
            onConfirm = {
                pendingDuplicate = null
                onSave(validated)
            },
            onDismiss = { pendingDuplicate = null },
        )
    }
}

@Composable
private fun ReviewIdentityCard(
    draft: VehicleConfigDraft,
    enabled: Boolean,
    onChange: (VehicleConfigDraft) -> Unit,
) {
    SectionCard(
        title = "Review identity",
        subtitle = "Imported values are editable; unknown values stay empty",
    ) {
        OutlinedTextField(
            value = draft.name,
            onValueChange = { value ->
                onChange(draft.updateIdentity("name") { it.copy(name = value) })
            },
            label = { Text("Vehicle name (required)") },
            singleLine = true,
            enabled = enabled,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            "Category (required)",
            style = MaterialTheme.typography.labelMedium,
        )
        Row(
            Modifier
                .horizontalScroll(rememberScrollState())
                .padding(vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            VehicleConfigImport.CATEGORY_NAMES.forEach { (id, label) ->
                FilterChip(
                    selected = draft.category == id,
                    onClick = {
                        onChange(draft.updateIdentity("category") { it.copy(category = id) })
                    },
                    label = { Text(label) },
                    enabled = enabled,
                )
            }
        }
        OutlinedTextField(
            value = draft.subcategory,
            onValueChange = { value ->
                onChange(draft.updateIdentity("subcategory") { it.copy(subcategory = value) })
            },
            label = { Text("Subcategory (optional)") },
            placeholder = { Text("e.g. electric_scooter") },
            singleLine = true,
            enabled = enabled,
            modifier = Modifier.fillMaxWidth(),
        )
        Text("Energy source (required)", style = MaterialTheme.typography.labelMedium)
        Row(
            Modifier
                .horizontalScroll(rememberScrollState())
                .padding(vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            VehicleConfigImport.SUPPORTED_ENERGY_SOURCES.forEach { source ->
                FilterChip(
                    selected = draft.energySource == source,
                    onClick = {
                        onChange(draft.updateIdentity("energySource") { it.copy(energySource = source) })
                    },
                    label = { Text(source) },
                    enabled = enabled,
                )
            }
        }
        OutlinedTextField(
            value = draft.manufacturerName,
            onValueChange = { value ->
                onChange(draft.updateIdentity("manufacturerName") { it.copy(manufacturerName = value) })
            },
            label = { Text("Manufacturer name (required)") },
            singleLine = true,
            enabled = enabled,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = draft.manufacturerBrand,
            onValueChange = { value ->
                onChange(draft.updateIdentity("manufacturerBrand") { it.copy(manufacturerBrand = value) })
            },
            label = { Text("Manufacturer brand (optional)") },
            singleLine = true,
            enabled = enabled,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = draft.modelName,
            onValueChange = { value ->
                onChange(draft.updateIdentity("modelName") { it.copy(modelName = value) })
            },
            label = { Text("Model name (required)") },
            singleLine = true,
            enabled = enabled,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = draft.variant,
            onValueChange = { value ->
                onChange(draft.updateIdentity("variant") { it.copy(variant = value) })
            },
            label = { Text("Variant / trim (optional)") },
            singleLine = true,
            enabled = enabled,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = draft.generation,
            onValueChange = { value ->
                onChange(draft.updateIdentity("generation") { it.copy(generation = value) })
            },
            label = { Text("Generation (optional)") },
            singleLine = true,
            enabled = enabled,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = draft.year,
            onValueChange = { value ->
                if (value.isEmpty() || value.matches(Regex("^\\d{0,4}$"))) {
                    onChange(draft.updateIdentity("year") { it.copy(year = value) })
                }
            },
            label = { Text("Model year (optional)") },
            supportingText = { StatusLabel(draft.identityStatus("year", draft.year)) },
            singleLine = true,
            enabled = enabled,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun ReviewSpecGroupCard(
    group: SpecGroup,
    draft: VehicleConfigDraft,
    enabled: Boolean,
    onChange: (VehicleConfigDraft) -> Unit,
) {
    SectionCard(
        title = group.title,
        subtitle = "Verified by manufacturer / estimates / your edits are labelled per field",
    ) {
        SpecField.entries.filter { it.group == group }.forEach { field ->
            val status = draft.statusOf(field)
            val unitSuffix = field.unit.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
            OutlinedTextField(
                value = draft.specText(field),
                onValueChange = { value -> onChange(draft.updateSpec(field, value)) },
                label = { Text(field.label + unitSuffix) },
                placeholder = {
                    val hint = when (field.type) {
                        VehicleConfigImport.SpecType.ENUM -> field.options.joinToString(" / ")
                        VehicleConfigImport.SpecType.URL -> "https://…"
                        else -> "Leave empty for unknown"
                    }
                    Text(hint)
                },
                supportingText = {
                    StatusLabel(status)
                },
                singleLine = field.maxLength <= 160,
                enabled = enabled,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun ReviewVerificationCard(
    draft: VehicleConfigDraft,
    enabled: Boolean,
    onChange: (VehicleConfigDraft) -> Unit,
) {
    SectionCard(
        title = "Verification & sources",
        subtitle = "What the AI found and where it came from",
    ) {
        Text("Verification status", style = MaterialTheme.typography.labelMedium)
        Row(
            Modifier
                .horizontalScroll(rememberScrollState())
                .padding(vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            VehicleConfigImport.VERIFICATION_STATUSES.forEach { status ->
                FilterChip(
                    selected = draft.verificationStatus == status,
                    onClick = {
                        onChange(draft.updateIdentity("verificationStatus") {
                            it.copy(verificationStatus = status)
                        })
                    },
                    label = { Text(status.replace('_', ' ')) },
                    enabled = enabled,
                )
            }
        }
        Text("Confidence", style = MaterialTheme.typography.labelMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            VehicleConfigImport.CONFIDENCES.forEach { confidence ->
                FilterChip(
                    selected = draft.verificationConfidence == confidence,
                    onClick = {
                        onChange(draft.updateIdentity("verificationConfidence") {
                            it.copy(verificationConfidence = confidence)
                        })
                    },
                    label = { Text(confidence) },
                    enabled = enabled,
                )
            }
        }
        OutlinedTextField(
            value = draft.lastVerified,
            onValueChange = { value ->
                onChange(draft.updateIdentity("lastVerified") { it.copy(lastVerified = value) })
            },
            label = { Text("Last verified date (optional)") },
            placeholder = { Text("yyyy-MM-dd") },
            singleLine = true,
            enabled = enabled,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = draft.verificationNotes,
            onValueChange = { value ->
                onChange(draft.updateIdentity("verificationNotes") { it.copy(verificationNotes = value) })
            },
            label = { Text("Verification notes (optional)") },
            enabled = enabled,
            modifier = Modifier.fillMaxWidth(),
        )
        Text("Sources provided by the AI", style = MaterialTheme.typography.labelMedium)
        if (draft.sources.isEmpty()) {
            Text(
                "No sources were provided. Verified statuses require at least one source; " +
                    "estimates can be saved without one when verification is estimated or unverified.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            draft.sources.forEach { source -> SourceRow(source) }
        }
    }
}

@Composable
private fun SourceRow(source: ConfigSource) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(
                MaterialTheme.colorScheme.surfaceVariant,
                RoundedCornerShape(10.dp),
            )
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            "${source.publisher} · ${source.sourceType}",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
        )
        Text(source.title, style = MaterialTheme.typography.bodySmall)
        Text(source.url, style = MaterialTheme.typography.labelSmall, color = FleetBlue)
        if (source.coversFields.isNotEmpty()) {
            Text(
                "Covers: " + source.coversFields.joinToString(", "),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ReviewOwnershipCard(
    draft: VehicleConfigDraft,
    enabled: Boolean,
    onChange: (VehicleConfigDraft) -> Unit,
) {
    SectionCard(
        title = "Ownership & running-cost inputs",
        subtitle = "Optional details saved with the vehicle",
    ) {
        OutlinedTextField(
            value = draft.regNo,
            onValueChange = { onChange(draft.copy(regNo = it)) },
            label = { Text("Registration number (optional)") },
            singleLine = true,
            enabled = enabled,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = draft.purchaseDate,
            onValueChange = { onChange(draft.copy(purchaseDate = it)) },
            label = { Text("Purchase date (optional)") },
            placeholder = { Text("yyyy-MM-dd") },
            singleLine = true,
            enabled = enabled,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = draft.odometer,
            onValueChange = { onChange(draft.copy(odometer = it)) },
            label = { Text("Current odometer (km, optional)") },
            singleLine = true,
            enabled = enabled,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = draft.operatingHours,
            onValueChange = { onChange(draft.copy(operatingHours = it)) },
            label = { Text("Current operating hours (optional)") },
            singleLine = true,
            enabled = enabled,
            modifier = Modifier.fillMaxWidth(),
        )
        if (draft.energySource == SOURCE_ELECTRICITY) {
            Text(
                "Electric planning inputs (required for an electric vehicle)",
                style = MaterialTheme.typography.labelMedium,
            )
            DecimalField(
                label = "Battery replacement rate",
                value = draft.batteryRate,
                onValueChange = { onChange(draft.copy(batteryRate = it)) },
                suffix = "₹/kWh",
                enabled = enabled,
            )
            DecimalField(
                label = "Expected battery life",
                value = draft.batteryLifeYears,
                onValueChange = { onChange(draft.copy(batteryLifeYears = it)) },
                suffix = "years",
                enabled = enabled,
            )
            DecimalField(
                label = "Expected charge cycles",
                value = draft.chargeCycles,
                onValueChange = { onChange(draft.copy(chargeCycles = it)) },
                suffix = "cycles",
                enabled = enabled,
            )
            DecimalField(
                label = "Average km per day",
                value = draft.dailyKmPlan,
                onValueChange = { onChange(draft.copy(dailyKmPlan = it)) },
                suffix = "km/day",
                enabled = enabled,
            )
            DecimalField(
                label = "Vehicle purchase price (optional)",
                value = draft.acquisitionPriceInr,
                onValueChange = { onChange(draft.copy(acquisitionPriceInr = it)) },
                suffix = "₹",
                enabled = enabled,
            )
            DecimalField(
                label = "Comparable petrol vehicle (optional)",
                value = draft.comparablePetrolKmL,
                onValueChange = { onChange(draft.copy(comparablePetrolKmL = it)) },
                suffix = "km/L",
                enabled = enabled,
            )
            DecimalField(
                label = "Break-even horizon (optional)",
                value = draft.bepHorizonMonths,
                onValueChange = { onChange(draft.copy(bepHorizonMonths = it)) },
                suffix = "months",
                enabled = enabled,
            )
        }
    }
}

@Composable
private fun StatusLabel(status: FieldStatus) {
    val (label, color) = when (status) {
        FieldStatus.UNKNOWN -> "Unknown — not imported; leave empty to save as unknown" to
            MaterialTheme.colorScheme.onSurfaceVariant
        FieldStatus.IMPORTED_VERIFIED -> "Imported · Verified" to FleetGreen
        FieldStatus.IMPORTED_ESTIMATED -> "Imported · Estimated" to FleetAmber
        FieldStatus.EDITED -> "Edited by you" to FleetBlue
    }
    Text(label, style = MaterialTheme.typography.labelSmall, color = color)
}
