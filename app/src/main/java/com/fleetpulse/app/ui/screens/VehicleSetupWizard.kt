package com.fleetpulse.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.DirectionsBike
import androidx.compose.material.icons.filled.Agriculture
import androidx.compose.material.icons.filled.CarRental
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Construction
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fleetpulse.app.data.db.SOURCE_CNG
import com.fleetpulse.app.data.db.SOURCE_DIESEL
import com.fleetpulse.app.data.db.SOURCE_ELECTRICITY
import com.fleetpulse.app.data.db.SOURCE_HYBRID
import com.fleetpulse.app.data.db.SOURCE_LPG
import com.fleetpulse.app.data.db.SOURCE_PETROL
import com.fleetpulse.app.data.db.Vehicle
import com.fleetpulse.app.data.repo.VehicleCatalogSearch
import com.fleetpulse.app.data.repo.VehicleReferenceCatalogEntry
import com.fleetpulse.app.data.repo.VehicleReferenceManufacturer
import com.fleetpulse.app.data.repo.VehicleReferenceVehicleRecord
import com.fleetpulse.app.domain.BreakEvenResult
import com.fleetpulse.app.domain.OwnershipCost
import com.fleetpulse.app.domain.VehicleConfigImport
import com.fleetpulse.app.ui.MainViewModel
import com.fleetpulse.app.ui.components.AppDateField
import com.fleetpulse.app.ui.components.ConfirmDialog
import com.fleetpulse.app.ui.components.DecimalField
import com.fleetpulse.app.ui.components.LabelValueRow
import com.fleetpulse.app.ui.components.OwnershipAssumptionsFields
import com.fleetpulse.app.ui.components.OwnershipFormState
import com.fleetpulse.app.ui.components.ScreenHeader
import com.fleetpulse.app.ui.components.SectionCard
import com.fleetpulse.app.ui.components.bringIntoViewOnIme
import com.fleetpulse.app.ui.components.formatDate
import com.fleetpulse.app.ui.components.formatINR
import com.fleetpulse.app.ui.components.formatNum
import java.time.LocalDate

internal enum class SetupStep(val index: Int, val label: String, val shortLabel: String) {
    Find(0, "Find a vehicle", "Find"),
    Manufacturer(1, "Manufacturer", "Brand"),
    Model(2, "Model", "Model"),
    Details(3, "Details", "Details"),
}

/**
 * Which step tabs may be opened from the current selection. Steps already
 * answered stay reachable so the user can go back and change them; a step is
 * never reachable before its prerequisites exist.
 */
internal fun wizardStepReachable(
    target: Int,
    isManual: Boolean,
    hasCategory: Boolean,
    hasManufacturer: Boolean,
    hasModel: Boolean,
): Boolean = when {
    target <= SetupStep.Find.index -> true
    !hasCategory -> false
    isManual -> target == SetupStep.Details.index
    else -> when (target) {
        SetupStep.Manufacturer.index -> true
        SetupStep.Model.index -> hasManufacturer
        SetupStep.Details.index -> hasModel
        else -> false
    }
}

/**
 * Compact, non-truncating selected-options reference bar content for the setup
 * wizard. Each non-blank part becomes its own chip so long category, brand or
 * variant names remain fully readable in the horizontally scrollable bar.
 */
internal fun wizardReferenceItems(
    categoryName: String?,
    manufacturerName: String?,
    entry: VehicleReferenceCatalogEntry?,
): List<String> = buildList {
    categoryName?.takeIf { it.isNotBlank() }?.let { add(it) }
    manufacturerName?.takeIf { it.isNotBlank() }?.let { add(it) }
    entry?.let { selected ->
        val modelLabel = listOfNotNull(
            selected.model.takeIf { it.isNotBlank() },
            selected.variant.takeIf { it.isNotBlank() },
        ).joinToString(" ")
        if (modelLabel.isNotBlank()) add(modelLabel)
    }
}

private val supportedEnergySources = listOf(
    SOURCE_ELECTRICITY, SOURCE_PETROL, SOURCE_DIESEL, SOURCE_CNG, SOURCE_LPG, SOURCE_HYBRID,
)

/** Prefills only; every value is editable and validated before saving. */
private const val DEFAULT_BATTERY_RATE = 20000.0
private const val DEFAULT_BATTERY_LIFE_YEARS = 5.0
private const val DEFAULT_CHARGE_CYCLES = 800
private const val DEFAULT_DAILY_KM = 30.0
private const val GLOBAL_SEARCH_LIMIT = 40

private fun positive(value: String): Double? =
    value.trim().toDoubleOrNull()?.takeIf { it > 0.0 }

private fun editableNumber(value: Double): String =
    if (value == value.toLong().toDouble()) value.toLong().toString()
    else value.toString().trimEnd('0').trimEnd('.')

private fun fuelLabel(fuelType: String): String =
    fuelType.replace('_', ' ').trim().replaceFirstChar { it.uppercase() }

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun VehicleSetupWizard(
    vm: MainViewModel,
    onComplete: () -> Unit,
) {
    val context = LocalContext.current
    val categories = remember { context.loadVehicleTaxonomy() }
    val snapshot by vm.snapshot.collectAsStateWithLifecycle()

    var step by rememberSaveable { mutableIntStateOf(SetupStep.Find.index) }
    var categoryId by rememberSaveable { mutableStateOf("") }
    var manufacturerId by rememberSaveable { mutableStateOf("") }
    var modelId by rememberSaveable { mutableStateOf("") }
    var isManual by rememberSaveable { mutableStateOf(false) }
    var cameFromSearch by rememberSaveable { mutableStateOf(false) }
    // Non-null while a category change would discard a manufacturer/model
    // selection and the person has not confirmed it yet.
    var pendingCategoryId by rememberSaveable { mutableStateOf<String?>(null) }

    var globalQuery by rememberSaveable { mutableStateOf("") }
    var manufacturerSearch by rememberSaveable { mutableStateOf("") }
    var modelSearch by rememberSaveable { mutableStateOf("") }

    var energySource by rememberSaveable { mutableStateOf("") }
    var manualBatteryCapacity by rememberSaveable { mutableStateOf("") }
    var batteryRate by rememberSaveable { mutableStateOf(editableNumber(DEFAULT_BATTERY_RATE)) }
    var batteryLifeYears by rememberSaveable { mutableStateOf(editableNumber(DEFAULT_BATTERY_LIFE_YEARS)) }
    var chargeCycles by rememberSaveable { mutableStateOf(DEFAULT_CHARGE_CYCLES.toString()) }
    var ratedKmPerCharge by rememberSaveable { mutableStateOf("") }
    var dailyKmPlan by rememberSaveable { mutableStateOf(editableNumber(DEFAULT_DAILY_KM)) }
    var ratedPrefillModelId by rememberSaveable { mutableStateOf("") }
    var acquisitionPrice by rememberSaveable { mutableStateOf("") }
    var comparablePetrolKmL by rememberSaveable { mutableStateOf("") }
    var ownershipForm by remember { mutableStateOf(OwnershipFormState()) }

    var nickname by rememberSaveable { mutableStateOf("") }
    var regNo by rememberSaveable { mutableStateOf("") }
    var purchaseDate by rememberSaveable { mutableStateOf("") }
    var odometer by rememberSaveable { mutableStateOf("") }
    var operatingHours by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }
    var aiOpen by rememberSaveable { mutableStateOf(false) }
    val aiState = remember { AiVehicleSetupState() }

    var allEntries by remember { mutableStateOf(emptyList<VehicleReferenceCatalogEntry>()) }
    var allManufacturers by remember { mutableStateOf(emptyList<VehicleReferenceManufacturer>()) }
    var referenceVersion by remember { mutableStateOf<String?>(null) }
    var catalogLoading by remember { mutableStateOf(true) }
    var catalogLoaded by remember { mutableStateOf(false) }
    var catalogError by remember { mutableStateOf(false) }

    var selectedEntry by remember { mutableStateOf<VehicleReferenceCatalogEntry?>(null) }
    var referenceRecord by remember { mutableStateOf<VehicleReferenceVehicleRecord?>(null) }
    var recordLoading by remember { mutableStateOf(false) }
    var lastManufacturerId by remember { mutableStateOf(manufacturerId) }
    var restorationChecked by remember { mutableStateOf(false) }

    // Index data is loaded once and filtered synchronously: no debounce, no
    // stale results, no per-step loading race.
    val categoryEntries = remember(allEntries, categoryId) {
        if (categoryId.isBlank()) emptyList()
        else allEntries.filter { it.category == categoryId }
    }
    val manufacturers = remember(allManufacturers, categories, categoryId) {
        val category = categories.firstOrNull { it.id == categoryId }
        if (category == null) emptyList()
        else allManufacturers.filter { category.id in it.categories }.sortedBy { it.name }
    }

    LaunchedEffect(Unit) {
        catalogLoading = true
        allEntries = try { vm.vehicleReference.loadAllCatalogEntries() } catch (_: Exception) { emptyList() }
        allManufacturers = try {
            vm.vehicleReference.loadManufacturers().sortedBy { it.name }
        } catch (_: Exception) {
            emptyList()
        }
        referenceVersion = try {
            vm.vehicleReference.loadManifest()?.databaseVersion
        } catch (_: Exception) {
            null
        }
        catalogError = allEntries.isEmpty()
        catalogLoading = false
        catalogLoaded = true
    }

    // Validate restored saveable ids once the catalogue is available. Anything
    // inconsistent falls back to an earlier step instead of a dead end.
    LaunchedEffect(catalogLoaded) {
        if (!catalogLoaded || restorationChecked) return@LaunchedEffect
        restorationChecked = true

        if (categoryId.isNotBlank() && categories.none { it.id == categoryId }) {
            categoryId = ""
            manufacturerId = ""
            modelId = ""
            selectedEntry = null
            referenceRecord = null
            isManual = false
            cameFromSearch = false
            step = SetupStep.Find.index
            return@LaunchedEffect
        }
        if (step > SetupStep.Find.index && categoryId.isBlank()) {
            step = SetupStep.Find.index
            return@LaunchedEffect
        }
        if (manufacturerId.isNotBlank() && allManufacturers.none { it.id == manufacturerId }) {
            manufacturerId = ""
            modelId = ""
            selectedEntry = null
            referenceRecord = null
            if (step > SetupStep.Manufacturer.index) step = SetupStep.Manufacturer.index
        }
        val restoredEntry = allEntries.firstOrNull { it.id == modelId }
        if (restoredEntry == null) {
            if (modelId.isNotBlank()) {
                modelId = ""
                selectedEntry = null
                referenceRecord = null
                if (step > SetupStep.Model.index) step = SetupStep.Model.index
            }
        } else if (manufacturerId.isNotBlank() && restoredEntry.manufacturerId != manufacturerId) {
            modelId = ""
            selectedEntry = null
            referenceRecord = null
            if (step > SetupStep.Model.index) step = SetupStep.Model.index
        }
        if (step == SetupStep.Details.index && !isManual && modelId.isBlank()) {
            step = SetupStep.Find.index
        }
        if (step == SetupStep.Details.index && isManual && categoryId.isBlank()) {
            step = SetupStep.Find.index
        }
    }

    LaunchedEffect(manufacturerId) {
        // Invalidate on *every* manufacturer change, not just a blank id. The
        // first run is a no-op so a restored selection survives composition.
        if (lastManufacturerId == manufacturerId) return@LaunchedEffect
        lastManufacturerId = manufacturerId
        modelId = ""
        selectedEntry = null
        referenceRecord = null
        recordLoading = false
        modelSearch = ""
    }

    LaunchedEffect(modelId, categoryEntries) {
        val id = modelId
        if (id.isBlank()) {
            selectedEntry = null
            referenceRecord = null
            recordLoading = false
            return@LaunchedEffect
        }
        val entry = categoryEntries.firstOrNull { it.id == id }
            ?: allEntries.firstOrNull { it.id == id }
        if (entry == null) {
            selectedEntry = null
            referenceRecord = null
            recordLoading = false
            return@LaunchedEffect
        }
        if (modelId != id) return@LaunchedEffect
        selectedEntry = entry
        recordLoading = true
        referenceRecord = null
        val loaded = try {
            vm.vehicleReference.loadVehicleRecord(entry.recordPath)
        } catch (_: Exception) {
            null
        }
        // Guard against a slower load finishing after the selection moved on.
        if (modelId != id) return@LaunchedEffect
        referenceRecord = loaded
        recordLoading = false
        if (ratedPrefillModelId != id) {
            ratedPrefillModelId = id
            ratedKmPerCharge = loaded?.electricRangeKm
                ?.takeIf { it > 0.0 }
                ?.let(::editableNumber)
                ?: ""
        }
    }

    LaunchedEffect(energySource) {
        if (energySource != SOURCE_ELECTRICITY) manualBatteryCapacity = ""
    }

    val trackedStep = step.coerceIn(SetupStep.Find.index, SetupStep.Details.index)
    val category = categories.firstOrNull { it.id == categoryId }
    val manufacturer = manufacturers.firstOrNull { it.id == manufacturerId }
    val model = selectedEntry

    val searchResults = remember(allEntries, globalQuery) {
        if (globalQuery.isBlank()) emptyList()
        else VehicleCatalogSearch.search(allEntries, globalQuery, GLOBAL_SEARCH_LIMIT)
    }

    fun categoryName(id: String): String =
        categories.firstOrNull { it.id == id }?.name ?: id.replace('_', ' ')

    fun energyFor(
        record: VehicleReferenceVehicleRecord?,
        entry: VehicleReferenceCatalogEntry?,
    ): String {
        val fuel = record?.fuelType?.takeIf { it.isNotBlank() } ?: entry?.fuelType.orEmpty()
        val propulsion = record?.propulsion?.takeIf { it.isNotBlank() } ?: entry?.propulsion.orEmpty()
        return when {
            propulsion == "bev" || fuel == "electric" -> SOURCE_ELECTRICITY
            propulsion.contains("hybrid") -> SOURCE_HYBRID
            fuel.contains("cng") -> SOURCE_CNG
            fuel.contains("diesel") -> SOURCE_DIESEL
            fuel.contains("lpg") -> SOURCE_LPG
            else -> SOURCE_PETROL
        }
    }

    val catalogueEnergy = energyFor(referenceRecord, selectedEntry)
    val isElectricSelection = if (isManual) {
        energySource == SOURCE_ELECTRICITY
    } else {
        catalogueEnergy == SOURCE_ELECTRICITY
    }

    fun missingEvValues(requireRatedKm: Boolean): List<String> = buildList {
        if (positive(batteryRate) == null) add("battery replacement rate")
        if (positive(batteryLifeYears) == null) add("expected battery life")
        if (positive(chargeCycles) == null) add("expected charge cycles")
        if (requireRatedKm && positive(ratedKmPerCharge) == null) add("rated km per charge")
        if (positive(dailyKmPlan) == null) add("average km per day")
    }

    fun evValuesValid(requireRatedKm: Boolean): Boolean =
        missingEvValues(requireRatedKm).isEmpty()

    fun evValuesError(requireRatedKm: Boolean): String =
        "Enter the " + missingEvValues(requireRatedKm).joinToString(", ") + "."

    fun detailsValid(): Boolean {
        if (nickname.isBlank()) return false
        if (isManual) {
            if (categoryId.isBlank() || energySource.isBlank()) return false
            if (energySource == SOURCE_ELECTRICITY) {
                return positive(manualBatteryCapacity) != null && evValuesValid(requireRatedKm = false)
            }
            return true
        }
        if (selectedEntry == null) return false
        if (isElectricSelection) {
            val capacity = referenceRecord?.batteryCapacityKwh ?: positive(manualBatteryCapacity)
            return capacity != null && capacity > 0.0 && evValuesValid(requireRatedKm = true)
        }
        return true
    }

    fun canContinue(): Boolean = when (trackedStep) {
        SetupStep.Find.index -> categoryId.isNotBlank()
        SetupStep.Manufacturer.index -> manufacturerId.isNotBlank()
        SetupStep.Model.index -> selectedEntry != null &&
            (manufacturerId.isBlank() || selectedEntry?.manufacturerId == manufacturerId) &&
            referenceRecord != null
        SetupStep.Details.index -> detailsValid()
        else -> false
    }

    fun moveTo(newStep: Int) {
        step = newStep.coerceIn(SetupStep.Find.index, SetupStep.Details.index)
        error = null
    }

    fun reachable(target: Int): Boolean = wizardStepReachable(
        target = target,
        isManual = isManual,
        hasCategory = categoryId.isNotBlank(),
        hasManufacturer = manufacturerId.isNotBlank(),
        hasModel = selectedEntry != null && referenceRecord != null,
    )

    fun jumpTo(target: Int) {
        if (isSaving || !reachable(target)) return
        // Tab navigation is deliberate: a later Back from Details should walk
        // the normal step order instead of returning to the search result list.
        cameFromSearch = false
        moveTo(target)
    }

    fun resetDependents() {
        manufacturerId = ""
        modelId = ""
        selectedEntry = null
        referenceRecord = null
        recordLoading = false
        manufacturerSearch = ""
        modelSearch = ""
    }

    fun hasDependentSelection(): Boolean =
        manufacturerId.isNotBlank() || modelId.isNotBlank() || selectedEntry != null

    fun applyCategory(option: VehicleCategoryOption) {
        resetDependents()
        categoryId = option.id
        isManual = false
        cameFromSearch = false
        moveTo(SetupStep.Manufacturer.index)
    }

    fun startManual() {
        isManual = true
        cameFromSearch = false
        resetDependents()
        moveTo(SetupStep.Details.index)
    }

    fun applyManualFallback(inputs: VehicleConfigImport.SetupInputs) {
        if (isSaving) return
        aiOpen = false
        error = null
        isManual = true
        cameFromSearch = false
        resetDependents()
        val prefill = VehicleConfigImport.manualFallbackPrefill(inputs)
        if (categories.any { it.id == prefill.category }) categoryId = prefill.category
        if (prefill.nickname.isNotBlank()) nickname = prefill.nickname
        if (prefill.energySource.isNotBlank()) energySource = prefill.energySource
        if (prefill.batteryCapacityKwh.isNotBlank()) {
            manualBatteryCapacity = prefill.batteryCapacityKwh
        }
        if (prefill.ratedKmPerCharge.isNotBlank()) {
            ratedKmPerCharge = prefill.ratedKmPerCharge
        }
        ratedPrefillModelId = ""
        moveTo(SetupStep.Details.index)
    }

    fun goBack() {
        if (isSaving) return
        when {
            trackedStep == SetupStep.Find.index -> {
                vm.setCreating(false)
                onComplete()
            }
            trackedStep == SetupStep.Details.index && isManual -> moveTo(SetupStep.Find.index)
            trackedStep == SetupStep.Details.index && cameFromSearch -> {
                cameFromSearch = false
                moveTo(SetupStep.Find.index)
            }
            else -> moveTo(trackedStep - 1)
        }
    }

    fun saveVehicle(vehicle: Vehicle) {
        isSaving = true
        error = null
        vm.startCreateVehicle(
            block = { if (vm.saveVehicle(vehicle, isNew = true)) null else "Could not save vehicle." },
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

    fun create() {
        if (isSaving) return
        error = null
        if (nickname.isBlank()) {
            error = "Enter a vehicle name before saving."
            return
        }
        val selectedCategory = category
        if (selectedCategory == null) {
            error = "Choose a category before saving."
            return
        }

        if (isManual) {
            if (energySource.isBlank()) {
                error = "Choose an energy source."
                return
            }
            val electric = energySource == SOURCE_ELECTRICITY
            val capacity = positive(manualBatteryCapacity)
            if (electric && capacity == null) {
                error = "Enter a battery capacity for this electric vehicle."
                return
            }
            if (electric && !evValuesValid(requireRatedKm = false)) {
                error = evValuesError(requireRatedKm = false)
                return
            }
            val created = Vehicle(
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
                batteryCapacity = if (electric) capacity else null,
                batteryRate = if (electric) positive(batteryRate) else null,
                batteryLifeYears = if (electric) positive(batteryLifeYears) else null,
                chargeCycles = if (electric) positive(chargeCycles)?.toInt() else null,
                ratedKmPerCharge = if (electric) positive(ratedKmPerCharge) else null,
                dailyKmPlan = if (electric) positive(dailyKmPlan) else null,
                acquisitionPriceInr = if (electric) positive(acquisitionPrice) else null,
                comparablePetrolKmL = if (electric) positive(comparablePetrolKmL) else null,
            )
            saveVehicle(if (electric) ownershipForm.appliedTo(created) else created)
            return
        }

        val entry = selectedEntry
        if (entry == null) {
            error = "Choose a model before saving."
            return
        }
        val record = referenceRecord
        val energy = energyFor(record, entry)
        val electric = energy == SOURCE_ELECTRICITY
        val capacity = record?.batteryCapacityKwh ?: positive(manualBatteryCapacity)
        if (electric && (capacity == null || capacity <= 0.0)) {
            error = "Enter a battery capacity for this electric vehicle."
            return
        }
        if (electric && !evValuesValid(requireRatedKm = true)) {
            error = evValuesError(requireRatedKm = true)
            return
        }
        val created = Vehicle(
            id = vm.nextVehicleId(),
            name = nickname.trim(),
            type = selectedCategory.name,
            energySource = energy,
            category = selectedCategory.id,
            subcategory = record?.subcategory ?: entry.subcategory,
            trackingBasis = selectedCategory.trackingBasis,
            referenceRecordId = entry.id,
            referenceDatabaseVersion = referenceVersion,
            referenceRawJson = record?.rawJson,
            regNo = regNo,
            purchaseDate = purchaseDate,
            initialOdometer = odometer.trim().toDoubleOrNull() ?: 0.0,
            initialOperatingHours = operatingHours.trim().toDoubleOrNull(),
            batteryCapacity = if (electric) capacity else null,
            batteryRate = if (electric) positive(batteryRate) else null,
            batteryLifeYears = if (electric) positive(batteryLifeYears) else null,
            chargeCycles = if (electric) positive(chargeCycles)?.toInt() else null,
            ratedKmPerCharge = if (electric) positive(ratedKmPerCharge) else null,
            dailyKmPlan = if (electric) positive(dailyKmPlan) else null,
            acquisitionPriceInr = if (electric) positive(acquisitionPrice) else null,
            comparablePetrolKmL = if (electric) positive(comparablePetrolKmL) else null,
            tankCapacity = record?.fuelTankLiters,
            tankCapacityLiters = record?.fuelTankLiters,
            powerKw = record?.powerKw,
            engineDisplacementCc = record?.engineDisplacementCc,
            torqueNm = record?.torqueNm,
            engineOilGrade = record?.engineOilGrade,
            cargoCapacityLiters = record?.cargoCapacityLiters,
            seatingCapacity = record?.seatingCapacity,
            wheelCount = record?.wheelCount,
            axleConfiguration = record?.axleConfiguration,
        )
        saveVehicle(if (electric) ownershipForm.appliedTo(created) else created)
    }

    fun selectSearchResult(entry: VehicleReferenceCatalogEntry) {
        isManual = false
        cameFromSearch = true
        categoryId = entry.category
        // Keep the invalidation effect quiet for the selection we are applying.
        lastManufacturerId = entry.manufacturerId
        manufacturerId = entry.manufacturerId
        selectedEntry = entry
        modelId = entry.id
        moveTo(SetupStep.Details.index)
    }

    val listState = rememberLazyListState()
    LaunchedEffect(trackedStep) { listState.scrollToItem(0) }
    LaunchedEffect(error) {
        if (error != null) {
            val last = listState.layoutInfo.totalItemsCount - 1
            if (last > 0) listState.animateScrollToItem(last)
        }
    }

    Dialog(
        onDismissRequest = {
            if (!isSaving) {
                vm.setCreating(false)
                onComplete()
            }
        },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = true),
    ) {
        BackHandler(onBack = { if (!isSaving) goBack() })
        Card(
            Modifier.fillMaxSize().imePadding(),
            // Sticky headers paint in `surface`; the dialog card must match so
            // pinned headers never show a differently coloured block.
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
            if (aiOpen) {
                AiVehicleSetupScreen(
                    state = aiState,
                    existingVehicles = snapshot?.state?.vehicles.orEmpty(),
                    nextVehicleId = vm.nextVehicleId(),
                    isSaving = isSaving,
                    saveError = error,
                    onSave = { validated ->
                        saveVehicle(validated.toVehicle(vm.nextVehicleId()))
                    },
                    onManualFallback = ::applyManualFallback,
                    onBack = { if (!isSaving) aiOpen = false },
                )
            } else Column(
                Modifier
                    .fillMaxSize()
                    .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 64.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ScreenHeader(
                    title = "Add your vehicle",
                    subtitle = when (trackedStep) {
                        SetupStep.Find.index -> "Use AI research, search the database, or enter manually"
                        SetupStep.Manufacturer.index -> category?.name ?: "Choose a manufacturer"
                        SetupStep.Model.index -> manufacturer?.name ?: "Choose a model"
                        else -> if (isManual) "Enter the details manually" else "Review the details and save"
                    },
                    onBack = { goBack() },
                )

                // One pinned, horizontally scrollable reference bar so the
                // selected options stay readable even with long names and
                // after scrolling a long result list.
                WizardReferenceBar(
                    items = wizardReferenceItems(
                        categoryName = category?.name,
                        manufacturerName = manufacturer?.name,
                        entry = model,
                    ),
                )

                WizardStepTabs(
                    current = trackedStep,
                    isReachable = ::reachable,
                    onSelect = ::jumpTo,
                )

                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    state = listState,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 8.dp),
                ) {
                    when (trackedStep) {
                        SetupStep.Find.index -> {
                            item(key = "find-ai-card") {
                                AiSetupEntryCard(
                                    onClick = {
                                        error = null
                                        aiOpen = true
                                    },
                                )
                            }
                            stickyHeader(key = "find-search") {
                                WizardStickySearch(
                                    value = globalQuery,
                                    onValueChange = { globalQuery = it },
                                    label = "Search brand, model or variant",
                                )
                            }
                            if (catalogLoading) {
                                item { LoadingRow("Loading the vehicle database…") }
                            } else if (catalogError) {
                                item {
                                    WizardEmptyState(
                                        message = "The vehicle database could not be read. You can still add this vehicle manually.",
                                        primaryLabel = "Enter this vehicle manually",
                                        onPrimary = ::startManual,
                                    )
                                }
                            } else if (globalQuery.isNotBlank()) {
                                if (searchResults.isEmpty()) {
                                    item {
                                        WizardEmptyState(
                                            message = "No matches for \"${globalQuery.trim()}\".",
                                            primaryLabel = "Enter this vehicle manually",
                                            onPrimary = ::startManual,
                                        )
                                    }
                                } else {
                                    item {
                                        Text(
                                            "${searchResults.size} ${if (searchResults.size == 1) "result" else "results"}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    items(searchResults, key = { "result-${it.id}" }) { entry ->
                                        SearchResultRow(
                                            entry = entry,
                                            categoryName = categoryName(entry.category),
                                            onClick = { selectSearchResult(entry) },
                                        )
                                    }
                                }
                            } else {
                                item {
                                    Text(
                                        "Browse by category",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                items(categories, key = { "category-${it.id}" }) { option ->
                                    CategoryCard(
                                        title = option.name,
                                        icon = iconForCategory(option),
                                        onClick = {
                                            when {
                                                option.id == categoryId -> moveTo(SetupStep.Manufacturer.index)
                                                hasDependentSelection() -> pendingCategoryId = option.id
                                                else -> applyCategory(option)
                                            }
                                        },
                                    )
                                }
                            }
                            item { ManualEntryCard(onManual = ::startManual) }
                        }

                        SetupStep.Manufacturer.index -> {
                            stickyHeader(key = "manufacturer-search") {
                                WizardStickySearch(
                                    value = manufacturerSearch,
                                    onValueChange = { manufacturerSearch = it },
                                    label = "Search manufacturers",
                                )
                            }
                            if (catalogLoading) {
                                item { LoadingRow("Loading manufacturers…") }
                            } else {
                                val filtered = manufacturers.filter { matchesManufacturer(it, manufacturerSearch) }
                                if (filtered.isEmpty()) {
                                    item {
                                        WizardEmptyState(
                                            message = if (catalogError) {
                                                "The vehicle database could not be read."
                                            } else {
                                                "No manufacturers are listed for ${category?.name ?: "this category"}."
                                            },
                                            primaryLabel = "Enter this vehicle manually",
                                            onPrimary = ::startManual,
                                            secondaryLabel = "Choose another category",
                                            onSecondary = { moveTo(SetupStep.Find.index) },
                                        )
                                    }
                                } else {
                                    items(filtered, key = { it.id }) { m ->
                                        SelectableRow(
                                            title = m.name,
                                            subtitle = m.brand,
                                            selected = m.id == manufacturerId,
                                        ) {
                                            manufacturerId = m.id
                                            cameFromSearch = false
                                        }
                                    }
                                }
                            }
                        }

                        SetupStep.Model.index -> {
                            stickyHeader(key = "model-search") {
                                WizardStickySearch(
                                    value = modelSearch,
                                    onValueChange = { modelSearch = it },
                                    label = "Search models",
                                )
                            }
                            if (catalogLoading) {
                                item { LoadingRow("Loading models…") }
                            } else {
                                val filtered = categoryEntries
                                    .filter { manufacturerId.isBlank() || it.manufacturerId == manufacturerId }
                                    .filter { VehicleCatalogSearch.matches(it, modelSearch) }
                                if (filtered.isEmpty()) {
                                    item {
                                        WizardEmptyState(
                                            message = if (catalogError) {
                                                "The vehicle database could not be read."
                                            } else {
                                                "No models found for ${manufacturer?.name ?: "this manufacturer"}."
                                            },
                                            primaryLabel = "Enter this vehicle manually",
                                            onPrimary = ::startManual,
                                            secondaryLabel = "Change manufacturer",
                                            onSecondary = { moveTo(SetupStep.Manufacturer.index) },
                                        )
                                    }
                                } else {
                                    items(filtered, key = { it.id }) { entry ->
                                        val title = entry.model.ifBlank { entry.variant }
                                        val variantDetail = entry.variant.takeIf {
                                            it.isNotBlank() && it != title
                                        }
                                        SelectableRow(
                                            title = title,
                                            subtitle = buildString {
                                                listOfNotNull(
                                                    variantDetail,
                                                    entry.manufacturer,
                                                    entry.year.takeIf { it != 0 }?.toString(),
                                                ).forEachIndexed { index, text ->
                                                    if (index > 0) append(" · ")
                                                    append(text)
                                                }
                                                if (entry.id == modelId && referenceRecord != null) {
                                                    if (length > 0) append(" — ")
                                                    append(specPreview(referenceRecord!!))
                                                }
                                            },
                                            selected = entry.id == modelId,
                                        ) {
                                            selectedEntry = entry
                                            modelId = entry.id
                                            cameFromSearch = false
                                        }
                                    }
                                }
                                if (selectedEntry != null && recordLoading) {
                                    item { LoadingRow("Loading specifications…") }
                                } else if (selectedEntry != null && referenceRecord == null) {
                                    item {
                                        WizardEmptyState(
                                            message = "Could not load specifications for this model.",
                                            primaryLabel = "Enter this vehicle manually",
                                            onPrimary = ::startManual,
                                            secondaryLabel = "Change manufacturer",
                                            onSecondary = { moveTo(SetupStep.Manufacturer.index) },
                                        )
                                    }
                                }
                            }
                        }

                        SetupStep.Details.index -> {
                            // Live payback preview from the values being typed.
                            // A new vehicle has no history yet, so the actual
                            // daily average is reported as missing until
                            // distance readings are logged.
                            val bepPreview = if (!isElectricSelection) {
                                null
                            } else {
                                snapshot?.let { snap ->
                                    val previewVehicle = ownershipForm.appliedTo(
                                        Vehicle(
                                            id = "preview",
                                            name = "",
                                            type = "",
                                            energySource = SOURCE_ELECTRICITY,
                                            batteryCapacity = referenceRecord?.batteryCapacityKwh
                                                ?: positive(manualBatteryCapacity),
                                            batteryRate = positive(batteryRate),
                                            batteryLifeYears = positive(batteryLifeYears),
                                            chargeCycles = positive(chargeCycles)?.toInt(),
                                            ratedKmPerCharge = positive(ratedKmPerCharge),
                                            dailyKmPlan = positive(dailyKmPlan),
                                            acquisitionPriceInr = positive(acquisitionPrice),
                                            comparablePetrolKmL = positive(comparablePetrolKmL),
                                        ),
                                    )
                                    OwnershipCost.breakEvenPlan(
                                        vehicle = previewVehicle,
                                        allTime = null,
                                        priceHistory = snap.state.priceHistory,
                                        referenceDate = LocalDate.now(),
                                        settings = snap.state.settings,
                                    )
                                }
                            }
                            detailsStep(
                                isManual = isManual,
                                categories = categories,
                                category = category,
                                selectedEntry = selectedEntry,
                                record = referenceRecord,
                                recordLoading = recordLoading,
                                energySource = energySource,
                                manualBatteryCapacity = manualBatteryCapacity,
                                batteryRate = batteryRate,
                                batteryLifeYears = batteryLifeYears,
                                chargeCycles = chargeCycles,
                                ratedKmPerCharge = ratedKmPerCharge,
                                dailyKmPlan = dailyKmPlan,
                                acquisitionPrice = acquisitionPrice,
                                comparablePetrolKmL = comparablePetrolKmL,
                                ownershipForm = ownershipForm,
                                bepPreview = bepPreview,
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
                                onBatteryRate = { batteryRate = it },
                                onBatteryLifeYears = { batteryLifeYears = it },
                                onChargeCycles = { chargeCycles = it },
                                onRatedKmPerCharge = { ratedKmPerCharge = it },
                                onDailyKmPlan = { dailyKmPlan = it },
                                onAcquisitionPrice = { acquisitionPrice = it },
                                onComparablePetrolKmL = { comparablePetrolKmL = it },
                                onOwnershipFormChange = { ownershipForm = it },
                            )
                        }
                    }

                    error?.let { message ->
                        item {
                            Text(
                                message,
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }

                if (trackedStep != SetupStep.Find.index) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    ) {
                        OutlinedButton(
                            onClick = { goBack() },
                            enabled = !isSaving,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) { Text("Back") }
                        Button(
                            onClick = {
                                if (trackedStep == SetupStep.Details.index) create()
                                else moveTo(trackedStep + 1)
                            },
                            enabled = !isSaving &&
                                (trackedStep == SetupStep.Details.index || canContinue()),
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false)
                                .heightIn(min = 48.dp),
                        ) {
                            Text(if (trackedStep == SetupStep.Details.index) "Save vehicle" else "Next")
                        }
                    }
                }
            }
        }
    }

    val pendingOption = pendingCategoryId?.let { id -> categories.firstOrNull { it.id == id } }
    if (pendingCategoryId != null) {
        val cleared = listOfNotNull(
            manufacturer?.name?.takeIf { it.isNotBlank() },
            model?.let { entry ->
                listOfNotNull(
                    entry.model.takeIf { it.isNotBlank() },
                    entry.variant.takeIf { it.isNotBlank() },
                ).joinToString(" ").takeIf { it.isNotBlank() }
            },
        )
        ConfirmDialog(
            title = "Change category?",
            message = buildString {
                append("Change the category to ${pendingOption?.name ?: "the selected one"}?")
                if (cleared.isNotEmpty()) {
                    append(" This will clear ")
                    append(cleared.joinToString(" and "))
                    append(".")
                }
                append(" You can choose again on the next steps.")
            },
            confirmLabel = "Change category",
            destructive = true,
            onConfirm = {
                pendingOption?.let { applyCategory(it) }
                pendingCategoryId = null
            },
            onDismiss = { pendingCategoryId = null },
        )
    }
}

private fun matchesManufacturer(
    manufacturer: VehicleReferenceManufacturer,
    query: String,
): Boolean {
    val tokens = VehicleCatalogSearch.tokens(query)
    if (tokens.isEmpty()) return true
    val haystack = VehicleCatalogSearch.normalize(
        listOf(manufacturer.name, manufacturer.brand, manufacturer.countryOfOrigin.orEmpty())
            .joinToString(" "),
    )
    return tokens.all { it in haystack }
}

private fun specPreview(record: VehicleReferenceVehicleRecord): String = listOfNotNull(
    record.powerKw?.let { "Power ${formatNum(it, 1)} kW" },
    record.engineDisplacementCc?.let { "Engine ${it.toInt()} cc" },
    record.batteryCapacityKwh?.let { "Battery ${formatNum(it, 2)} kWh" },
    record.fuelTankLiters?.let { "Tank ${it.toInt()} L" },
).joinToString(" · ")

/**
 * Details is the longest step, so it is emitted as separate lazy items with
 * sticky section headers: the section context stays visible while the form
 * scrolls, and the final Summary card repeats exactly what will be saved.
 */
@OptIn(ExperimentalFoundationApi::class)
private fun LazyListScope.detailsStep(
    isManual: Boolean,
    categories: List<VehicleCategoryOption>,
    category: VehicleCategoryOption?,
    selectedEntry: VehicleReferenceCatalogEntry?,
    record: VehicleReferenceVehicleRecord?,
    recordLoading: Boolean,
    energySource: String,
    manualBatteryCapacity: String,
    batteryRate: String,
    batteryLifeYears: String,
    chargeCycles: String,
    ratedKmPerCharge: String,
    dailyKmPlan: String,
    acquisitionPrice: String,
    comparablePetrolKmL: String,
    ownershipForm: OwnershipFormState,
    bepPreview: BreakEvenResult?,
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
    onBatteryRate: (String) -> Unit,
    onBatteryLifeYears: (String) -> Unit,
    onChargeCycles: (String) -> Unit,
    onRatedKmPerCharge: (String) -> Unit,
    onDailyKmPlan: (String) -> Unit,
    onAcquisitionPrice: (String) -> Unit,
    onComparablePetrolKmL: (String) -> Unit,
    onOwnershipFormChange: (OwnershipFormState) -> Unit,
) {
    val entryEnergy = when {
        record?.propulsion == "bev" || record?.fuelType == "electric" ||
            selectedEntry?.propulsion == "bev" || selectedEntry?.fuelType == "electric" -> SOURCE_ELECTRICITY
        record?.propulsion?.contains("hybrid") == true ||
            selectedEntry?.propulsion?.contains("hybrid") == true -> SOURCE_HYBRID
        record?.fuelType?.contains("cng") == true ||
            selectedEntry?.fuelType?.contains("cng") == true -> SOURCE_CNG
        record?.fuelType?.contains("diesel") == true ||
            selectedEntry?.fuelType?.contains("diesel") == true -> SOURCE_DIESEL
        record?.fuelType?.contains("lpg") == true ||
            selectedEntry?.fuelType?.contains("lpg") == true -> SOURCE_LPG
        else -> SOURCE_PETROL
    }
    val energy = if (isManual) energySource else entryEnergy
    val isElectric = energy == SOURCE_ELECTRICITY
    val catalogueCapacity = record?.batteryCapacityKwh

    stickyHeader(key = "details-vehicle-header") {
        WizardSectionHeader("Vehicle", "Name shown across the app")
    }
    item(key = "details-vehicle") {
        SectionCard {
            OutlinedTextField(
                value = nickname,
                onValueChange = onNickname,
                label = { Text("Vehicle name") },
                placeholder = { Text("e.g. My bike") },
                singleLine = true,
                enabled = !isSaving,
                modifier = Modifier
                    .fillMaxWidth()
                    .bringIntoViewOnIme(),
            )
        }
    }

    stickyHeader(key = "details-reference-header") {
        if (isManual) {
            WizardSectionHeader("Category & energy", "Required when no catalogue record is used")
        } else {
            WizardSectionHeader("Reference data", "Read-only values from the vehicle database")
        }
    }
    item(key = "details-reference") {
        if (isManual) {
            SectionCard {
                Text("Category (required)", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(categories, key = { it.id }) { option ->
                        FilterChip(
                            selected = option.id == category?.id,
                            onClick = { onCategorySelect(option.id) },
                            label = { Text(option.name) },
                            enabled = !isSaving,
                        )
                    }
                }
                Text("Energy source (required)", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(supportedEnergySources, key = { it }) { source ->
                        FilterChip(
                            selected = energySource == source,
                            onClick = { onEnergySelect(source) },
                            label = { Text(source) },
                            enabled = !isSaving,
                        )
                    }
                }
            }
        } else if (selectedEntry != null) {
            SectionCard {
                LabelValueRow("Category", category?.name ?: selectedEntry.category.replace('_', ' '))
                LabelValueRow("Manufacturer", record?.manufacturerName ?: selectedEntry.manufacturer)
                LabelValueRow(
                    "Model",
                    listOf(selectedEntry.model, selectedEntry.variant)
                        .filter { it.isNotBlank() }
                        .distinct()
                        .joinToString(" · "),
                )
                LabelValueRow("Energy", energy)
                record?.powerKw?.let { LabelValueRow("Power", "${formatNum(it, 1)} kW") }
                record?.engineDisplacementCc?.let {
                    LabelValueRow("Engine", "${formatNum(it, 0)} cc")
                }
                catalogueCapacity?.let { LabelValueRow("Battery", "${formatNum(it, 2)} kWh") }
                record?.fuelTankLiters?.let { LabelValueRow("Tank", "${formatNum(it, 0)} L") }
                if (record == null) {
                    Text(
                        if (recordLoading) "Loading specifications…"
                        else "Specifications unavailable. You can still save this vehicle.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }

    if (isElectric) {
        stickyHeader(key = "details-electric-header") {
            WizardSectionHeader("Battery & running costs", "Used for battery wear and cost estimates")
        }
        item(key = "details-electric") {
            SectionCard {
                if (isManual || catalogueCapacity == null) {
                    DecimalField(
                        label = "Battery capacity (kWh)",
                        value = manualBatteryCapacity,
                        onValueChange = onManualBatteryCapacity,
                        suffix = "kWh",
                        enabled = !isSaving,
                    )
                }
                DecimalField(
                    label = "Battery replacement rate",
                    value = batteryRate,
                    onValueChange = onBatteryRate,
                    suffix = "₹/kWh",
                    enabled = !isSaving,
                )
                DecimalField(
                    label = "Expected battery life",
                    value = batteryLifeYears,
                    onValueChange = onBatteryLifeYears,
                    suffix = "years",
                    enabled = !isSaving,
                )
                DecimalField(
                    label = "Expected charge cycles",
                    value = chargeCycles,
                    onValueChange = onChargeCycles,
                    suffix = "cycles",
                    enabled = !isSaving,
                )
                DecimalField(
                    label = if (isManual) "Rated km per charge (optional)" else "Rated km per charge",
                    value = ratedKmPerCharge,
                    onValueChange = onRatedKmPerCharge,
                    suffix = "km",
                    enabled = !isSaving,
                )
                DecimalField(
                    label = "Average km per day",
                    value = dailyKmPlan,
                    onValueChange = onDailyKmPlan,
                    suffix = "km/day",
                    enabled = !isSaving,
                )
                DecimalField(
                    label = "EV vehicle cost / purchase price (optional)",
                    value = acquisitionPrice,
                    onValueChange = onAcquisitionPrice,
                    suffix = "₹",
                    enabled = !isSaving,
                )
                DecimalField(
                    label = "Comparable petrol vehicle mileage (optional)",
                    value = comparablePetrolKmL,
                    onValueChange = onComparablePetrolKmL,
                    suffix = "km/L",
                    enabled = !isSaving,
                )
            }
        }
        stickyHeader(key = "details-ownership-costs-header") {
            WizardSectionHeader(
                "Ownership & petrol comparison",
                "BaaS subscription, period and editable cost assumptions",
            )
        }
        item(key = "details-ownership-costs") {
            SectionCard {
                OwnershipAssumptionsFields(
                    form = ownershipForm,
                    onChange = onOwnershipFormChange,
                    enabled = !isSaving,
                )
            }
        }
        bepPreview?.let { preview ->
            item(key = "details-bep") { BreakEvenPreviewCard(preview) }
        }
    }

    stickyHeader(key = "details-ownership-header") {
        WizardSectionHeader("Ownership", "Registration and starting readings")
    }
    item(key = "details-ownership") {
        SectionCard {
            OutlinedTextField(
                value = regNo,
                onValueChange = onRegNo,
                label = { Text("Registration number (optional)") },
                singleLine = true,
                enabled = !isSaving,
                modifier = Modifier
                    .fillMaxWidth()
                    .bringIntoViewOnIme(),
            )
            AppDateField("Purchase date", purchaseDate, onPurchaseDate, Modifier.fillMaxWidth())
            OutlinedTextField(
                value = odometer,
                onValueChange = onOdometer,
                label = { Text("Current odometer (km)") },
                singleLine = true,
                enabled = !isSaving,
                modifier = Modifier
                    .fillMaxWidth()
                    .bringIntoViewOnIme(),
            )
            OutlinedTextField(
                value = operatingHours,
                onValueChange = onOperatingHours,
                label = { Text("Current operating hours (optional)") },
                singleLine = true,
                enabled = !isSaving,
                modifier = Modifier
                    .fillMaxWidth()
                    .bringIntoViewOnIme(),
            )
        }
    }

    stickyHeader(key = "details-summary-header") {
        WizardSectionHeader("Summary", "Check these values before saving")
    }
    item(key = "details-summary") {
        WizardSummaryCard(
            rows = buildList {
                add("Name" to nickname.trim().ifBlank { "—" })
                add("Category" to (category?.name ?: "—"))
                add(
                    "Model" to when {
                        isManual -> "Manual entry"
                        selectedEntry == null -> "—"
                        else -> listOf(
                            selectedEntry.brand,
                            selectedEntry.model,
                            selectedEntry.variant,
                        ).filter { it.isNotBlank() }.joinToString(" · ")
                    },
                )
                add("Energy source" to energy.ifBlank { "—" })
                add("Source" to if (isManual) "Entered manually" else "Vehicle database")
                regNo.trim().takeIf { it.isNotBlank() }?.let { add("Registration" to it) }
                purchaseDate.takeIf { it.isNotBlank() }?.let {
                    add("Purchase date" to formatDate(it))
                }
                odometer.trim().toDoubleOrNull()?.let { add("Odometer" to formatNum(it, 0) + " km") }
                operatingHours.trim().toDoubleOrNull()?.let {
                    add("Operating hours" to formatNum(it, 0) + " h")
                }
                if (isElectric) {
                    (catalogueCapacity ?: positive(manualBatteryCapacity))?.let {
                        add("Battery capacity" to formatNum(it, 2) + " kWh")
                    }
                    positive(batteryRate)?.let {
                        add("Battery replacement" to formatINR(it, 0) + "/kWh")
                    }
                    positive(batteryLifeYears)?.let {
                        add("Expected battery life" to formatNum(it, 1) + " years")
                    }
                    positive(chargeCycles)?.let { add("Charge cycles" to formatNum(it, 0)) }
                    positive(ratedKmPerCharge)?.let {
                        add("Rated range" to formatNum(it, 0) + " km")
                    }
                    positive(dailyKmPlan)?.let {
                        add("Planned daily use" to formatNum(it, 1) + " km/day")
                    }
                    positive(acquisitionPrice)?.let {
                        val label = if (ownershipForm.ownershipModel == com.fleetpulse.app.data.db.OWNERSHIP_BAAS) {
                            "EV vehicle price (battery excluded)"
                        } else {
                            "EV vehicle cost"
                        }
                        add(label to formatINR(it, 0))
                    }
                    positive(comparablePetrolKmL)?.let {
                        add("Comparable petrol" to formatNum(it, 1) + " km/L")
                    }
                    add(
                        "Ownership model" to if (
                            ownershipForm.ownershipModel == com.fleetpulse.app.data.db.OWNERSHIP_BAAS
                        ) "BaaS / battery subscription" else "Conventional EV",
                    )
                    positive(ownershipForm.petrolReferencePrice)?.let {
                        add("Petrol reference price" to formatINR(it, 0))
                    }
                    positive(ownershipForm.ownershipPeriodYears)?.let {
                        add("Comparison period" to formatNum(it, 1) + " years")
                    }
                }
            },
        )
    }
}

@Composable
private fun WizardReferenceBar(items: List<String>) {
    val scrollState = rememberScrollState()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(scrollState),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (items.isEmpty()) {
            ReferenceBarChip("New vehicle — choose a category to begin")
        } else {
            items.forEach { item -> ReferenceBarChip(item) }
        }
    }
}

@Composable
private fun ReferenceBarChip(text: String) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
    ) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun WizardStepTabs(
    current: Int,
    isReachable: (Int) -> Boolean,
    onSelect: (Int) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        SetupStep.entries.forEach { step ->
            val selected = step.index == current
            val reachable = isReachable(step.index)
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .selectable(
                        selected = selected,
                        enabled = reachable,
                        role = Role.Tab,
                        onClick = { onSelect(step.index) },
                    ),
                shape = RoundedCornerShape(10.dp),
                color = when {
                    selected -> MaterialTheme.colorScheme.primaryContainer
                    reachable -> MaterialTheme.colorScheme.surfaceVariant
                    else -> MaterialTheme.colorScheme.surface
                },
                border = if (selected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
            ) {
                Row(
                    Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (step.index < current) {
                        Icon(
                            Icons.Default.Check,
                            contentDescription = "Completed",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp),
                        )
                    } else {
                        Text(
                            "${step.index + 1}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                    Text(
                        step.shortLabel,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = when {
                            selected -> MaterialTheme.colorScheme.onPrimaryContainer
                            reachable -> MaterialTheme.colorScheme.onSurface
                            else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun WizardSectionHeader(title: String, subtitle: String? = null) {
    Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(top = 6.dp, bottom = 6.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun WizardStickySearch(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
) {
    Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(bottom = 4.dp)) {
            WizardSearchField(value, onValueChange, label)
        }
    }
}

@Composable
private fun WizardSummaryCard(rows: List<Pair<String, String>>) {
    SectionCard(
        title = "Ready to add",
        subtitle = "You can edit all of this later from Vehicles",
    ) {
        rows.forEach { (label, value) -> LabelValueRow(label, value) }
        Text(
            "Saving adds this vehicle with no usage history. Log its first reading from the + button.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun WizardSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        trailingIcon = {
            if (value.isNotEmpty()) {
                IconButton(onClick = { onValueChange("") }) {
                    Icon(Icons.Default.Close, contentDescription = "Clear search")
                }
            }
        },
        modifier = Modifier
            .fillMaxWidth()
            .bringIntoViewOnIme(),
        singleLine = true,
    )
}

@Composable
private fun CategoryCard(title: String, icon: ImageVector, onClick: () -> Unit) {
    Card(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick),
        shape = RoundedCornerShape(16.dp),
    ) {
        Row(
            Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp),
            )
            Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            Icon(
                Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun AiSetupEntryCard(onClick: () -> Unit) {
    Card(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
    ) {
        Column(
            Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                "Recommended · Add with AI research",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Text(
                "Tell us only what you know, copy a prompt into any web-enabled AI chat, " +
                    "then paste or open its JSON reply. FleetPulse checks everything locally before saving.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    "No API key · Free AI tiers work · Nothing sent automatically",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun ManualEntryCard(onManual: () -> Unit) {
    Card(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onManual),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Row(
            Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                Icons.Default.Edit,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(28.dp),
            )
            Text(
                "I don't see my vehicle — enter manually",
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f),
            )
            Icon(
                Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun SearchResultRow(
    entry: VehicleReferenceCatalogEntry,
    categoryName: String,
    onClick: () -> Unit,
) {
    Card(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                "${entry.brand} · ${entry.model}",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                entry.variant.ifBlank { entry.model },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                listOfNotNull(
                    categoryName,
                    fuelLabel(entry.fuelType),
                    entry.year.takeIf { it != 0 }?.toString(),
                ).joinToString(" · "),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SelectableRow(
    title: String,
    subtitle: String = "",
    selected: Boolean = false,
    onClick: () -> Unit,
) {
    Card(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick),
        colors = if (selected) {
            CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
        } else {
            CardDefaults.cardColors()
        },
        border = if (selected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
    ) {
        Row(
            Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                if (subtitle.isNotBlank()) {
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (selected) {
                Icon(
                    Icons.Default.Check,
                    contentDescription = "Selected",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun LoadingRow(message: String) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        LinearProgressIndicator(Modifier.fillMaxWidth())
        Text(
            message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun WizardEmptyState(
    message: String,
    primaryLabel: String,
    onPrimary: () -> Unit,
    secondaryLabel: String? = null,
    onSecondary: (() -> Unit)? = null,
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = onPrimary) { Text(primaryLabel) }
            if (secondaryLabel != null && onSecondary != null) {
                TextButton(onClick = onSecondary) { Text(secondaryLabel) }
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

@Composable
private fun BreakEvenPreviewCard(result: BreakEvenResult) {
    SectionCard(
        title = "Payback preview",
        subtitle = "Uses the actual logged daily average once distance readings exist",
    ) {
        when (result) {
            is BreakEvenResult.Plan -> {
                val p = result.plan
                LabelValueRow(
                    "Petrol running cost",
                    formatINR(p.petrolCostPerKm, 2) + "/km · " + formatNum(p.petrolKmL, 1) + " km/L",
                )
                LabelValueRow(
                    "EV running cost",
                    formatINR(p.evCostPerKm, 2) + "/km · " + p.evEfficiencyBasis,
                )
                if (p.batteryWearPerKm > 0) {
                    LabelValueRow("…of which battery wear", formatINR(p.batteryWearPerKm, 2) + "/km")
                }
                LabelValueRow(
                    "Actual daily average",
                    formatNum(p.actualDailyAvgKm, 1) + " km/day (" +
                        formatNum(p.dailyDistanceKm, 0) + " km over " + p.dailySpanDays + " days)",
                )
                LabelValueRow(
                    if (p.ownershipModel == com.fleetpulse.app.data.db.OWNERSHIP_BAAS) {
                        "EV upfront cost (incl. deposit)"
                    } else {
                        "EV vehicle cost"
                    },
                    formatINR(p.evVehicleCost, 0),
                )
                if (p.subscriptionCostPerKm > 0.0) {
                    LabelValueRow("Subscription per km", formatINR(p.subscriptionCostPerKm, 2) + "/km")
                }
                if (p.batteryReplacementCostPerKm > 0.0) {
                    LabelValueRow(
                        "Owner battery replacement",
                        formatINR(p.batteryReplacementCostPerKm, 2) + "/km",
                    )
                }
                LabelValueRow(
                    "Payback",
                    if (p.paybackDays < 1) "<1 day" else formatNum(p.paybackDays, 0) + " days",
                )
                LabelValueRow("Distance to recover", formatNum(p.bepDistanceKm, 0) + " km")
                Text(
                    "Assumes " + formatINR(p.electricityPrice, 2) + "/kWh, " + formatINR(p.petrolPrice, 2) +
                        "/L and an EV upfront cost of " + formatINR(p.evVehicleCost, 0) +
                        ". Battery wear is already in the EV running cost, so battery cost is not added again.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                p.assumptions.forEach { assumption ->
                    Text(
                        "• $assumption",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            is BreakEvenResult.Insufficient -> Text(
                "Add " + namedJoin(result.missing) +
                    ". Distance readings on at least two dates set the actual daily average; " +
                    "no payback estimate is invented while data is missing.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            is BreakEvenResult.NotViable -> Text(
                "At these inputs the electric vehicle costs " + formatINR(result.evCostPerKm, 2) +
                    "/km versus " + formatINR(result.petrolCostPerKm, 2) +
                    "/km for the comparable petrol vehicle, so the EV vehicle cost is never recovered " +
                    "through running-cost savings.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun namedJoin(items: List<String>): String = when (items.size) {
    0 -> ""
    1 -> items[0]
    2 -> items[0] + " and " + items[1]
    else -> items.dropLast(1).joinToString(", ") + " and " + items.last()
}
