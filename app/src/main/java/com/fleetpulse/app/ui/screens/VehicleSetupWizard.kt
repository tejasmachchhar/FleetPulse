package com.fleetpulse.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.DirectionsBike
import androidx.compose.material.icons.filled.Agriculture
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.CarRental
import androidx.compose.material.icons.filled.Construction
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Motorcycle
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storage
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.layout.heightIn
import com.fleetpulse.app.data.db.SOURCE_CNG
import com.fleetpulse.app.data.db.SOURCE_DIESEL
import com.fleetpulse.app.data.db.SOURCE_ELECTRICITY
import com.fleetpulse.app.data.db.SOURCE_HYBRID
import com.fleetpulse.app.data.db.SOURCE_LPG
import com.fleetpulse.app.data.db.SOURCE_PETROL
import com.fleetpulse.app.data.db.Vehicle
import com.fleetpulse.app.data.repo.VehicleReferenceCatalogEntry
import com.fleetpulse.app.data.repo.VehicleReferenceManufacturer
import com.fleetpulse.app.data.repo.VehicleReferenceVehicleRecord
import com.fleetpulse.app.data.repo.VehicleCatalogSearch
import com.fleetpulse.app.ui.MainViewModel
import com.fleetpulse.app.ui.components.AppDateField
import com.fleetpulse.app.ui.components.LabelValueRow
import com.fleetpulse.app.ui.components.ScreenHeader
import com.fleetpulse.app.ui.components.SectionCard
import com.fleetpulse.app.ui.components.formatNum

private enum class SetupStep(val index: Int) {
    Category(0), Manufacturer(1), Model(2), Name(3)
}

private val supportedEnergySources = listOf(
    SOURCE_ELECTRICITY, SOURCE_PETROL, SOURCE_DIESEL, SOURCE_CNG, SOURCE_LPG, SOURCE_HYBRID,
)

private const val DEBOUNCE_MS = 300L
/** Default replacement-rate for electric vehicles saved from the wizard. */
private const val DEFAULT_BATTERY_RATE = 20000.0

@Composable
fun VehicleSetupWizard(
    vm: MainViewModel,
    onComplete: () -> Unit,
) {
    val context = LocalContext.current
    var step by rememberSaveable { mutableIntStateOf(SetupStep.Category.index) }
    var categoryId by rememberSaveable { mutableStateOf("") }
    var manufacturerId by rememberSaveable { mutableStateOf("") }
    var modelId by rememberSaveable { mutableStateOf("") }
    var selectedEntry by remember { mutableStateOf<VehicleReferenceCatalogEntry?>(null) }
    var isManual by rememberSaveable { mutableStateOf(false) }
    var energySource by rememberSaveable { mutableStateOf("") }
    var manualBatteryCapacity by rememberSaveable { mutableStateOf("") }
    var nickname by rememberSaveable { mutableStateOf("") }
    var regNo by rememberSaveable { mutableStateOf("") }
    var purchaseDate by rememberSaveable { mutableStateOf("") }
    var odometer by rememberSaveable { mutableStateOf("") }
    var operatingHours by rememberSaveable { mutableStateOf("") }
    var manufacturerSearch by rememberSaveable { mutableStateOf("") }
    var modelSearch by rememberSaveable { mutableStateOf("") }
    var debouncedManufacturerSearch by rememberSaveable { mutableStateOf("") }
    var debouncedModelSearch by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    var categories by remember { mutableStateOf(context.loadVehicleTaxonomy()) }
    var categoryEntries by remember { mutableStateOf(emptyList<VehicleReferenceCatalogEntry>()) }
    var manufacturers by remember { mutableStateOf(emptyList<VehicleReferenceManufacturer>()) }
    var referenceRecord by remember { mutableStateOf<VehicleReferenceVehicleRecord?>(null) }
    // Tracks the last manufacturer the effects have seen so restoration does not
    // wipe a restored model on the first composition.
    var lastManufacturerId by remember { mutableStateOf(manufacturerId) }

    fun resetDependents() {
        manufacturerId = ""
        modelId = ""
        selectedEntry = null
        referenceRecord = null
    }

    LaunchedEffect(categoryId) {
        resetDependents()
        if (categoryId.isNotBlank()) {
            val category = categories.firstOrNull { it.id == categoryId }
            categoryEntries = if (category != null) {
                try { vm.vehicleReference.loadCatalogEntries(category.slug) } catch (_: Exception) { emptyList() }
            } else emptyList()
            manufacturers = if (category != null) {
                try {
                    vm.vehicleReference.loadManufacturers().filter { category.id in it.categories }.sortedBy { it.name }
                } catch (_: Exception) { emptyList() }
            } else emptyList()
        } else {
            categoryEntries = emptyList()
            manufacturers = emptyList()
        }
    }

    LaunchedEffect(manufacturerId) {
        // Invalidate the model on *every* manufacturer change, not just when the
        // new id is blank. The first run is a no-op so restoration keeps its model.
        if (lastManufacturerId == manufacturerId) return@LaunchedEffect
        lastManufacturerId = manufacturerId
        modelId = ""
        selectedEntry = null
        referenceRecord = null
        modelSearch = ""
    }

    LaunchedEffect(modelId, categoryEntries) {
        val id = modelId
        if (id.isBlank()) {
            selectedEntry = null
            referenceRecord = null
            return@LaunchedEffect
        }
        val entry = categoryEntries.firstOrNull { it.id == id } ?: return@LaunchedEffect
        if (modelId != id) return@LaunchedEffect
        selectedEntry = entry
        referenceRecord = null
        val loaded = try { vm.vehicleReference.loadVehicleRecord(entry.recordPath) } catch (_: Exception) { null }
        // Guard against a slower load finishing after the selection moved on.
        if (modelId != id) return@LaunchedEffect
        referenceRecord = loaded
    }

    LaunchedEffect(energySource) {
        if (energySource != SOURCE_ELECTRICITY) manualBatteryCapacity = ""
    }

    LaunchedEffect(manufacturerSearch) {
        val q = manufacturerSearch.trim()
        if (q.isEmpty()) debouncedManufacturerSearch = ""
        else {
            kotlinx.coroutines.delay(DEBOUNCE_MS)
            debouncedManufacturerSearch = q
        }
    }
    LaunchedEffect(modelSearch) {
        val q = modelSearch.trim()
        if (q.isEmpty()) debouncedModelSearch = ""
        else {
            kotlinx.coroutines.delay(DEBOUNCE_MS)
            debouncedModelSearch = q
        }
    }

    val category = categories.firstOrNull { it.id == categoryId }
    val manufacturer = manufacturers.firstOrNull { it.id == manufacturerId }
    val model = selectedEntry
    val trackedStep = step.coerceIn(SetupStep.Category.index, SetupStep.Name.index)

    fun manufacturerMatches(m: VehicleReferenceManufacturer): Boolean {
        val q = debouncedManufacturerSearch
        return q.isEmpty() ||
            m.name.contains(q, ignoreCase = true) ||
            m.brand.contains(q, ignoreCase = true) ||
            (m.countryOfOrigin ?: "").contains(q, ignoreCase = true)
    }

    fun moveTo(newStep: Int) {
        step = newStep.coerceIn(SetupStep.Category.index, SetupStep.Name.index)
        error = null
    }

    fun canContinue(): Boolean = when (trackedStep) {
        SetupStep.Category.index -> categoryId.isNotBlank()
        SetupStep.Manufacturer.index -> manufacturerId.isNotBlank()
        SetupStep.Model.index -> selectedEntry != null &&
            (manufacturerId.isBlank() || selectedEntry?.manufacturerId == manufacturerId) &&
            referenceRecord != null
        SetupStep.Name.index -> nickname.isNotBlank() &&
            (isManual && categoryId.isNotBlank() && energySource.isNotBlank() &&
                !(energySource == SOURCE_ELECTRICITY && manualBatteryCapacity.isBlank()) ||
                !isManual && referenceRecord != null)
        else -> false
    }

    fun create() {
        if (isSaving) return
        isSaving = true
        error = null
        vm.startCreateVehicle(
            block = {
                if (isManual) {
                    val selectedCategory = category
                    if (selectedCategory == null) return@startCreateVehicle "Choose a category before saving."
                    if (nickname.isBlank()) return@startCreateVehicle "Enter a nickname before saving."
                    if (energySource.isBlank()) return@startCreateVehicle "Choose an energy source."
                    val vehicle = Vehicle(
                        id = vm.nextVehicleId(),
                        name = nickname.trim(),
                        type = selectedCategory.name,
                        energySource = energySource,
                        category = selectedCategory.id,
                        trackingBasis = selectedCategory.trackingBasis,
                        regNo = regNo,
                        purchaseDate = purchaseDate,
                        initialOdometer = odometer.trim().toDoubleOrNull() ?: 0.0,
                        initialOperatingHours = operatingHours.trim().toDoubleOrNull(),
                        batteryCapacity = manualBatteryCapacity.trim().toDoubleOrNull(),
                        batteryRate = if (energySource == SOURCE_ELECTRICITY) DEFAULT_BATTERY_RATE else null,
                    )
                    if (energySource == SOURCE_ELECTRICITY && vehicle.batteryCapacity == null) {
                        return@startCreateVehicle "This electric vehicle needs a battery capacity."
                    }
                    if (vm.saveVehicle(vehicle, isNew = true)) null else "Could not save vehicle."
                } else {
                    val selectedCategory = category
                    if (selectedCategory == null) return@startCreateVehicle "Choose a category before saving."
                    val record = referenceRecord
                    if (record == null) return@startCreateVehicle "Choose a model before saving."
                    if (nickname.isBlank()) return@startCreateVehicle "Enter a nickname before saving."
                    val isElectric = record.propulsion == "bev" || record.fuelType == "electric"
                    val fuelType = when {
                        isElectric -> SOURCE_ELECTRICITY
                        record.fuelType == SOURCE_DIESEL || record.fuelType == SOURCE_CNG ||
                            record.fuelType == SOURCE_LPG || record.fuelType == SOURCE_HYBRID -> record.fuelType
                        else -> SOURCE_PETROL
                    }
                    val batteryCapacity = if (isElectric) record.batteryCapacityKwh else null
                    if (isElectric && (batteryCapacity == null || batteryCapacity <= 0)) {
                        return@startCreateVehicle "This electric vehicle needs a battery capacity."
                    }
                    // Reference records don't publish a replacement rate; default to
                    // the SampleData rate so electric vehicles always save.
                    val batteryRate = if (isElectric) DEFAULT_BATTERY_RATE else null
                    val vehicle = Vehicle(
                        id = vm.nextVehicleId(),
                        name = nickname.trim().ifBlank { record.officialProductName },
                        type = selectedCategory.name,
                        energySource = fuelType,
                        category = selectedCategory.id,
                        subcategory = record.subcategory,
                        trackingBasis = selectedCategory.trackingBasis,
                        referenceRecordId = record.id,
                        regNo = regNo,
                        purchaseDate = purchaseDate,
                        initialOdometer = odometer.trim().toDoubleOrNull() ?: 0.0,
                        initialOperatingHours = operatingHours.trim().toDoubleOrNull(),
                        batteryCapacity = batteryCapacity,
                        batteryRate = batteryRate,
                        tankCapacity = record.fuelTankLiters,
                        tankCapacityLiters = record.fuelTankLiters,
                        powerKw = record.powerKw,
                        engineDisplacementCc = record.engineDisplacementCc,
                        torqueNm = record.torqueNm,
                        engineOilGrade = record.engineOilGrade,
                        cargoCapacityLiters = record.cargoCapacityLiters,
                        seatingCapacity = record.seatingCapacity,
                        wheelCount = record.wheelCount,
                        axleConfiguration = record.axleConfiguration,
                    )
                    if (vm.saveVehicle(vehicle, isNew = true)) null else "Could not save vehicle."
                }
            },
            onComplete = {
                isSaving = false
                onComplete()
            },
            onError = { message ->
                isSaving = false
                error = message
            },
        )
    }

    fun buttonLabel(stepIndex: Int): String = when (stepIndex) {
        SetupStep.Category.index -> "Next"
        SetupStep.Manufacturer.index -> "Next"
        SetupStep.Model.index -> "Next"
        else -> "Save vehicle"
    }

    Dialog(
        onDismissRequest = { if (!isSaving) { vm.setCreating(false); onComplete() } },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        BackHandler(onBack = { if (!isSaving) { vm.setCreating(false); onComplete() } })
        Card(Modifier.fillMaxSize().imePadding()) {
            Column(
                Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ScreenHeader(
                    title = "Add your vehicle",
                    subtitle = "Step ${trackedStep + 1} of ${SetupStep.entries.size}",
                    onBack = {
                        if (isSaving) return@ScreenHeader
                        if (trackedStep > SetupStep.Category.index) {
                            if (isManual && trackedStep == SetupStep.Name.index) {
                                moveTo(SetupStep.Category.index)
                            } else {
                                moveTo(trackedStep - 1)
                            }
                        } else {
                            vm.setCreating(false)
                            onComplete()
                        }
                    },
                )

                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(androidx.compose.foundation.rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    when (trackedStep) {
                        SetupStep.Category.index -> CategoryStep(
                            categories = categories,
                            selectedCategoryId = categoryId,
                            onCategory = { id ->
                                categoryId = id
                                isManual = false
                                moveTo(SetupStep.Manufacturer.index)
                            },
                            onManual = {
                                isManual = true
                                resetDependents()
                                moveTo(SetupStep.Name.index)
                            },
                        )
                        SetupStep.Manufacturer.index -> Column(Modifier.fillMaxWidth()) {
                            WizardSearchField(manufacturerSearch, { manufacturerSearch = it }, "Search manufacturers")
                            val filtered = if (categoryId.isNotBlank()) manufacturers.filter(::manufacturerMatches) else manufacturers
                            if (filtered.isEmpty()) {
                                Text("No manufacturers available for this category.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            } else {
                                filtered.forEach { m ->
                                    SelectableRow(m.name, m.brand, m.id == manufacturerId) { manufacturerId = m.id }
                                }
                            }
                        }
                        SetupStep.Model.index -> Column(Modifier.fillMaxWidth()) {
                            WizardSearchField(modelSearch, { modelSearch = it }, "Search models")
                            val filtered = categoryEntries
                                .filter { manufacturerId.isBlank() || it.manufacturerId == manufacturerId }
                                .filter { VehicleCatalogSearch.matches(it, debouncedModelSearch) }
                            if (filtered.isEmpty()) {
                                Text("No models found for this manufacturer.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            } else {
                                filtered.forEach { e ->
                                    SelectableRow(
                                        title = e.variant.ifBlank { e.model },
                                        subtitle = buildString {
                                            listOfNotNull(e.manufacturer, e.model, e.year.takeIf { it != 0 }?.toString()).forEachIndexed { i, t ->
                                                if (i > 0) append(" · ")
                                                append(t)
                                            }
                                            if (e.id == modelId && referenceRecord != null) {
                                                if (length > 0) append(" — ")
                                                append(specPreview(referenceRecord!!))
                                            }
                                        },
                                        selected = e.id == modelId,
                                    ) {
                                        selectedEntry = e
                                        modelId = e.id
                                    }
                                }
                            }
                        }
                        SetupStep.Name.index -> NameStep(
                            isManual = isManual,
                            categories = categories,
                            category = category,
                            manufacturer = manufacturer,
                            model = model,
                            record = referenceRecord,
                            energySource = energySource,
                            manualBatteryCapacity = manualBatteryCapacity,
                            nickname = nickname,
                            regNo = regNo,
                            purchaseDate = purchaseDate,
                            odometer = odometer,
                            operatingHours = operatingHours,
                            isSaving = isSaving,
                            onNickname = { nickname = it },
                            onRegNo = { regNo = it },
                            onPurchaseDate = { purchaseDate = it },
                            onOdometer = { odometer = it },
                            onOperatingHours = { operatingHours = it },
                            onCategorySelect = { id ->
                                categoryId = id
                                isManual = true
                            },
                            onEnergySelect = { energySource = it },
                            onManualBatteryCapacity = { manualBatteryCapacity = it },
                        )
                        else -> Unit
                    }
                    error?.let { message ->
                        Text(message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }

                // Footer: one primary action per step, real (non-zero) height.
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                    if (trackedStep > SetupStep.Category.index) {
                        OutlinedButton(
                            onClick = { moveTo(trackedStep - 1) },
                            enabled = !isSaving,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) { Text("Back") }
                    }
                    Button(
                        onClick = { if (trackedStep == SetupStep.Name.index) create() else moveTo(trackedStep + 1) },
                        enabled = !isSaving && canContinue(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .heightIn(min = 48.dp),
                    ) { Text(buttonLabel(trackedStep)) }
                }
            }
        }
    }
}

private fun specPreview(record: VehicleReferenceVehicleRecord): String = listOfNotNull(
    record.powerKw?.let { "Power ${formatNum(it, 1)} kW" },
    record.engineDisplacementCc?.let { "Engine ${it.toInt()} cc" },
    record.batteryCapacityKwh?.let { "Battery ${formatNum(it, 2)} kWh" },
    record.fuelTankLiters?.let { "Tank ${it.toInt()} L" },
).joinToString(" · ")

@Composable
private fun CategoryStep(
    categories: List<VehicleCategoryOption>,
    selectedCategoryId: String,
    onCategory: (String) -> Unit,
    onManual: () -> Unit,
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Choose how your vehicle is built.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Card(
            Modifier.fillMaxWidth().clickable(onClick = onManual),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
        ) {
            Row(
                Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(Icons.Default.Edit, contentDescription = "Manual entry", tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(28.dp))
                Text("I don't see my vehicle — Enter manually", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            }
        }
        Text("Or pick a category.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        categories.forEach { category ->
            SelectableCard(title = category.name, icon = iconForCategory(category), selected = category.id == selectedCategoryId, onClick = { onCategory(category.id) })
        }
    }
}

@Composable
private fun WizardSearchField(value: String, onValueChange: (String) -> Unit, label: String) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        trailingIcon = {
            if (value.isNotEmpty()) {
                IconButton(onClick = { onValueChange("") }) { Icon(Icons.Default.Search, contentDescription = "Clear search") }
            }
        },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
    )
}

@Composable
private fun NameStep(
    isManual: Boolean,
    categories: List<VehicleCategoryOption>,
    category: VehicleCategoryOption?,
    manufacturer: VehicleReferenceManufacturer?,
    model: VehicleReferenceCatalogEntry?,
    record: VehicleReferenceVehicleRecord?,
    energySource: String,
    manualBatteryCapacity: String,
    nickname: String,
    regNo: String,
    purchaseDate: String,
    odometer: String,
    operatingHours: String,
    isSaving: Boolean,
    onNickname: (String) -> Unit,
    onRegNo: (String) -> Unit,
    onPurchaseDate: (String) -> Unit,
    onOdometer: (String) -> Unit,
    onOperatingHours: (String) -> Unit,
    onCategorySelect: (String) -> Unit,
    onEnergySelect: (String) -> Unit,
    onManualBatteryCapacity: (String) -> Unit,
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
            value = nickname,
            onValueChange = onNickname,
            label = { Text("Vehicle name") },
            placeholder = { Text("e.g. My bike") },
            enabled = !isSaving,
            modifier = Modifier.fillMaxWidth(),
        )
        if (isManual) {
            Text("Choose a category and energy source.", style = MaterialTheme.typography.labelMedium)
            androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(categories, key = { it.id }) { cat ->
                    FilterChip(selected = cat.id == category?.id, onClick = { onCategorySelect(cat.id) }, label = { Text(cat.name) }, enabled = !isSaving)
                }
            }
            androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(supportedEnergySources, key = { it }) { energy ->
                    FilterChip(selected = energySource == energy, onClick = { onEnergySelect(energy) }, label = { Text(energy) }, enabled = !isSaving)
                }
            }
            if (energySource == SOURCE_ELECTRICITY) {
                OutlinedTextField(
                    value = manualBatteryCapacity,
                    onValueChange = onManualBatteryCapacity,
                    label = { Text("Battery capacity (kWh)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    enabled = !isSaving,
                )
            }
        } else if (record != null) {
            SectionCard(title = "Summary") {
                LabelValueRow("Category", category?.name ?: "")
                LabelValueRow("Manufacturer", manufacturer?.name ?: record.manufacturerName)
                LabelValueRow("Model", model?.variant?.ifBlank { model.model } ?: record.officialProductName)
                LabelValueRow("Energy", record.fuelType.replace('_', ' ').replaceFirstChar { it.uppercase() })
                if (record.powerKw != null) LabelValueRow("Power", "${formatNum(record.powerKw, 1)} kW")
                if (record.engineDisplacementCc != null) LabelValueRow("Engine", "${formatNum(record.engineDisplacementCc, 0)} cc")
                if (record.batteryCapacityKwh != null) LabelValueRow("Battery", "${formatNum(record.batteryCapacityKwh, 2)} kWh")
                if (record.fuelTankLiters != null) LabelValueRow("Tank", "${formatNum(record.fuelTankLiters, 0)} L")
                if (record.fuelType == "electric" && record.batteryCapacityKwh != null) {
                    LabelValueRow("Battery rate", "$DEFAULT_BATTERY_RATE/kWh")
                }
            }
        }
        OutlinedTextField(value = regNo, onValueChange = onRegNo, label = { Text("Registration number (optional)") }, enabled = !isSaving, modifier = Modifier.fillMaxWidth(), singleLine = true)
        AppDateField("Purchase date", purchaseDate, onPurchaseDate, Modifier.fillMaxWidth())
        OutlinedTextField(value = odometer, onValueChange = onOdometer, label = { Text("Current odometer (km)") }, enabled = !isSaving, modifier = Modifier.fillMaxWidth(), singleLine = true)
        OutlinedTextField(value = operatingHours, onValueChange = onOperatingHours, label = { Text("Current operating hours (optional)") }, enabled = !isSaving, modifier = Modifier.fillMaxWidth(), singleLine = true)
    }
}

@Composable
private fun SelectableCard(title: String, icon: ImageVector, selected: Boolean, onClick: () -> Unit) {
    Card(Modifier.fillMaxWidth().clickable(onClick = onClick), shape = RoundedCornerShape(16.dp)) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
            Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            Icon(
                if (selected) Icons.Default.Edit else Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun SelectableRow(title: String, subtitle: String = "", selected: Boolean = false, onClick: () -> Unit) {
    Card(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            if (subtitle.isNotBlank()) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

private fun iconForCategory(category: VehicleCategoryOption): ImageVector = when (category.id) {
    "two_wheeler", "three_wheeler" -> Icons.AutoMirrored.Filled.DirectionsBike
    "passenger_vehicle" -> Icons.Default.CarRental
    "commercial_vehicle" -> Icons.Default.LocalShipping
    "agricultural" -> Icons.Default.Agriculture
    "construction" -> Icons.Default.Construction
    "public_transport" -> Icons.Default.DirectionsBus
    else -> Icons.Default.Storage
}
