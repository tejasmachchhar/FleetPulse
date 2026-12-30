package com.fleetpulse.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.fleetpulse.app.data.db.PriceEntry
import com.fleetpulse.app.data.db.SOURCE_ELECTRICITY
import com.fleetpulse.app.data.db.SOURCE_PETROL
import com.fleetpulse.app.data.db.SOURCE_DIESEL
import com.fleetpulse.app.data.db.SOURCE_CNG
import com.fleetpulse.app.data.db.SOURCE_LPG
import com.fleetpulse.app.data.db.SOURCE_HYBRID
import com.fleetpulse.app.data.db.SettingsEntity
import com.fleetpulse.app.data.db.Vehicle
import com.fleetpulse.app.data.db.categoryList
import com.fleetpulse.app.data.prefs.AppPreferencesState
import com.fleetpulse.app.domain.CalcEngine
import com.fleetpulse.app.domain.NumberText
import com.fleetpulse.app.ui.components.AppDateField
import com.fleetpulse.app.ui.components.DecimalField
import com.fleetpulse.app.ui.components.KeyboardAwareFormDialog
import com.fleetpulse.app.ui.components.ScrollableDialog
import com.fleetpulse.app.ui.components.ScreenHeader
import com.fleetpulse.app.ui.components.SectionCard
import com.fleetpulse.app.ui.components.StatusBadge
import com.fleetpulse.app.ui.components.SubpageScaffold
import com.fleetpulse.app.ui.components.bringIntoViewOnIme
import com.fleetpulse.app.ui.components.formatDate
import com.fleetpulse.app.ui.components.formatINR
import com.fleetpulse.app.ui.components.formatNum
import java.time.LocalDate
import java.util.UUID
import com.fleetpulse.app.ui.theme.FleetTheme

@Composable
fun SettingsScreen(
    settings: SettingsEntity,
    prices: List<PriceEntry>,
    vehicles: List<Vehicle>,
    prefs: AppPreferencesState,
    onSaveSettings: (SettingsEntity) -> Unit,
    onSavePrice: (PriceEntry) -> Unit,
    onDeletePrice: (String) -> Unit,
    onTheme: (String) -> Unit,
    onNotifications: (Boolean) -> Unit,
    onBack: () -> Unit,
    onReplayOnboarding: () -> Unit = {},
) {
    var efficiency by remember(settings) { mutableStateOf(NumberText.plain(settings.chargerEfficiency)) }
    var maxDistance by remember(settings) { mutableStateOf(NumberText.plain(settings.maxPlausibleDistance)) }
    var excludeImplausible by remember(settings) { mutableStateOf(settings.excludeImplausible) }
    var warnDays by remember(settings) { mutableStateOf(settings.warnDays.toString()) }
    var warnKm by remember(settings) { mutableStateOf(settings.warnKm.toString()) }
    var chartStart by remember(settings) { mutableStateOf(settings.chartStartMonth) }
    var evMin by remember(settings) { mutableStateOf(NumberText.plain(settings.evPlausibleMin)) }
    var evMax by remember(settings) { mutableStateOf(NumberText.plain(settings.evPlausibleMax)) }
    var petrolMin by remember(settings) { mutableStateOf(NumberText.plain(settings.petrolPlausibleMin)) }
    var petrolMax by remember(settings) { mutableStateOf(NumberText.plain(settings.petrolPlausibleMax)) }
    var lowEfficiencyPct by remember(settings) { mutableStateOf(NumberText.plain(settings.lowEfficiencyWarningPct)) }
    var reservePct by remember(settings) { mutableStateOf(NumberText.plain(settings.reservePercent)) }
    var reserveError by remember { mutableStateOf<String?>(null) }
    var solarEnabled by remember(settings) { mutableStateOf(settings.solarChargingEnabled) }
    var solarPrimarily by remember(settings) { mutableStateOf(settings.solarPrimarilySolar) }
    var solarShare by remember(settings) {
        mutableStateOf(settings.solarSharePercent?.let { NumberText.plain(it) } ?: "")
    }
    var solarGridTariff by remember(settings) {
        mutableStateOf(settings.solarGridTariffInr?.let { NumberText.plain(it) } ?: "")
    }
    var solarCost by remember(settings) {
        mutableStateOf(settings.solarCostPerKwhInr?.let { NumberText.plain(it) } ?: "")
    }
    var solarError by remember { mutableStateOf<String?>(null) }
    var categories by remember(settings) { mutableStateOf(settings.categoryList()) }
    var newCategory by remember { mutableStateOf("") }
    var priceEditor by remember { mutableStateOf<PriceEntry?>(null) }
    var addingPrice by remember { mutableStateOf(false) }
    var deletePriceTarget by remember { mutableStateOf<PriceEntry?>(null) }
    var chartStartError by remember { mutableStateOf<String?>(null) }

    val today = remember { LocalDate.now().toString() }
    val activeVehicles = vehicles.filter { !it.archived }
    val currentTariffs = remember(prices, today) { CalcEngine.currentTariffs(prices, today) }
    val missingTariffSources = remember(vehicles, prices, today) {
        CalcEngine.missingTariffSources(vehicles, prices, today)
    }

    val context = LocalContext.current
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            onNotifications(true)
        } else {
            onNotifications(false)
        }
    }

    fun persist() {
        val validMonth = Regex("^\\d{4}-(0[1-9]|1[0-2])$").matches(chartStart.trim())
        if (!validMonth) {
            chartStartError = "Use YYYY-MM, for example 2026-10"
            return
        }
        chartStartError = null
        val reserveValue = reservePct.toDoubleOrNull()
        if (reserveValue == null || reserveValue !in 0.0..50.0) {
            reserveError = "Use a reserve between 0 and 50% (default 15)"
            return
        }
        reserveError = null
        val shareValue = solarShare.trim().takeIf { it.isNotEmpty() }?.toDoubleOrNull()
        val gridTariffValue = solarGridTariff.trim().takeIf { it.isNotEmpty() }?.toDoubleOrNull()
        val solarCostValue = solarCost.trim().takeIf { it.isNotEmpty() }?.toDoubleOrNull()
        if (solarEnabled && (shareValue == null || shareValue !in 0.0..100.0)) {
            solarError = "Enter the solar share of home charging between 0 and 100%"
            return
        }
        if (solarEnabled && gridTariffValue != null && gridTariffValue <= 0.0) {
            solarError = "Grid tariff must be positive, or leave blank to use the configured electricity tariff"
            return
        }
        if (solarEnabled && solarCostValue != null && solarCostValue < 0.0) {
            solarError = "Solar generation/opportunity cost cannot be negative"
            return
        }
        solarError = null
        onSaveSettings(
            settings.copy(
                chargerEfficiency = efficiency.toDoubleOrNull()?.takeIf { it > 0 } ?: settings.chargerEfficiency,
                maxPlausibleDistance = maxDistance.toDoubleOrNull()?.takeIf { it > 0 } ?: settings.maxPlausibleDistance,
                excludeImplausible = excludeImplausible,
                warnDays = warnDays.toIntOrNull()?.takeIf { it >= 0 } ?: settings.warnDays,
                warnKm = warnKm.toIntOrNull()?.takeIf { it >= 0 } ?: settings.warnKm,
                chartStartMonth = chartStart.trim(),
                evPlausibleMin = evMin.toDoubleOrNull()?.takeIf { it > 0 } ?: settings.evPlausibleMin,
                evPlausibleMax = evMax.toDoubleOrNull()?.takeIf { it > 0 } ?: settings.evPlausibleMax,
                petrolPlausibleMin = petrolMin.toDoubleOrNull()?.takeIf { it > 0 } ?: settings.petrolPlausibleMin,
                petrolPlausibleMax = petrolMax.toDoubleOrNull()?.takeIf { it > 0 } ?: settings.petrolPlausibleMax,
                lowEfficiencyWarningPct = lowEfficiencyPct.toDoubleOrNull()
                    ?.takeIf { it in 1.0..95.0 } ?: settings.lowEfficiencyWarningPct,
                maintenanceCategories = categories.joinToString("\n"),
                reservePercent = reserveValue,
                solarChargingEnabled = solarEnabled,
                solarPrimarilySolar = solarPrimarily,
                solarSharePercent = if (solarEnabled) shareValue else settings.solarSharePercent,
                solarGridTariffInr = if (solarEnabled) gridTariffValue else settings.solarGridTariffInr,
                solarCostPerKwhInr = if (solarEnabled) solarCostValue else settings.solarCostPerKwhInr,
            ),
        )
    }

    SubpageScaffold(
        title = "Settings",
        subtitle = "Calculation and validation parameters",
        onBack = onBack,
    ) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 16.dp, end = 16.dp, top = 4.dp, bottom = 40.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SectionCard(title = "Charging & validation", subtitle = "Affect every calculated efficiency") {
                DecimalField("Charger efficiency", efficiency, { efficiency = it }, suffix = "%")
                DecimalField("Max plausible km between readings", maxDistance, { maxDistance = it }, suffix = "km")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Exclude implausible efficiency", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "Flag and exclude full-to-full results outside the plausible band",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(checked = excludeImplausible, onCheckedChange = { excludeImplausible = it })
                }
                Text(
                    "Charger efficiency converts wall energy to battery energy for voltage-based estimates: " +
                        "battery % change × capacity ÷ efficiency.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            SectionCard(
                title = "Range reserve",
                subtitle = "Held back from remaining range before recommending a charge or refill",
            ) {
                DecimalField(
                    "Reserve percentage",
                    reservePct,
                    {
                        reservePct = it
                        reserveError = null
                    },
                    suffix = "%",
                )
                if (reserveError != null) {
                    Text(
                        reserveError!!,
                        style = MaterialTheme.typography.labelSmall,
                        color = FleetTheme.statusColors.danger,
                    )
                }
                Text(
                    "Reserved range = estimated remaining range × reserve %. " +
                        "Usable range = remaining range − reserved range. " +
                        "Recommended charging odometer = current odometer + usable range. " +
                        "Default 15%; valid range 0–50%. The reserve is applied once and never subtracted twice.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            SectionCard(
                title = "Rooftop solar charging (optional)",
                subtitle = "Applies to estimates only; recorded charging history is never rewritten",
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "Do you have a home rooftop solar system?",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            "Optional home-charging assumption for EV cost estimates",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(checked = solarEnabled, onCheckedChange = { solarEnabled = it })
                }
                if (solarEnabled) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "Home charging is primarily solar-powered",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Text(
                                "Label only; the configured solar share still drives the calculation",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(checked = solarPrimarily, onCheckedChange = { solarPrimarily = it })
                    }
                    DecimalField(
                        "Share of home charging from solar",
                        solarShare,
                        { solarShare = it; solarError = null },
                        suffix = "%",
                        placeholder = "0–100",
                    )
                    DecimalField(
                        "Grid electricity tariff (optional)",
                        solarGridTariff,
                        { solarGridTariff = it; solarError = null },
                        suffix = "₹/kWh",
                        placeholder = "Uses configured tariff if blank",
                    )
                    DecimalField(
                        "Solar generation/opportunity cost (optional)",
                        solarCost,
                        { solarCost = it; solarError = null },
                        suffix = "₹/kWh",
                        placeholder = "0 direct payment if blank",
                    )
                    if (solarError != null) {
                        Text(
                            solarError!!,
                            style = MaterialTheme.typography.labelSmall,
                            color = FleetTheme.statusColors.danger,
                        )
                    }
                    Text(
                        "Estimated Charging Cost = Grid-Supplied Energy × Grid Tariff + Solar Energy × Solar Cost. " +
                            "Actual energy consumed stays unchanged. Leaving solar cost blank shows ₹0 direct payment " +
                            "for solar energy, which is not the same as zero economic cost (generation/opportunity cost is excluded). " +
                            "Grid and solar shares are never double-counted.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        item {
            SectionCard(title = "Plausible efficiency band", subtitle = "Only affects CHECK flags and averages") {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    DecimalField("EV min", evMin, { evMin = it }, suffix = "km/kWh", modifier = Modifier.weight(1f))
                    DecimalField("EV max", evMax, { evMax = it }, suffix = "km/kWh", modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    DecimalField("Petrol min", petrolMin, { petrolMin = it }, suffix = "km/L", modifier = Modifier.weight(1f))
                    DecimalField("Petrol max", petrolMax, { petrolMax = it }, suffix = "km/L", modifier = Modifier.weight(1f))
                }
            }
        }

        item {
            SectionCard(
                title = "Low-mileage maintenance hint",
                subtitle = "Dashboard inspection reminder, never a diagnosis",
            ) {
                DecimalField(
                    "Shortfall below rated mileage",
                    lowEfficiencyPct,
                    { lowEfficiencyPct = it },
                    suffix = "%",
                )
                Text(
                    "When verified mileage stays this far below the vehicle's rated figure, the dashboard " +
                        "suggests checking tyre pressure, brakes, chain/drive, air filter and alignment. " +
                        "Needs at least 3 verified full-to-full stretches; rated mileage is an ideal-condition " +
                        "reference, and normal real-world mileage varies by 10–15%. Default 20%.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            SectionCard(title = "Service reminders", subtitle = "Km and day thresholds") {
                DecimalField("Warn days ahead", warnDays, { warnDays = it }, suffix = "days")
                DecimalField("Warn km ahead", warnKm, { warnKm = it }, suffix = "km")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Service notifications", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "Daily local check while the app is installed. Km reminders use your latest logged odometer.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = prefs.notificationsEnabled,
                        onCheckedChange = { enabled ->
                            if (enabled && Build.VERSION.SDK_INT >= 33 &&
                                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                                PackageManager.PERMISSION_GRANTED
                            ) {
                                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                onNotifications(enabled)
                            }
                        },
                    )
                }
                if (prefs.notificationsEnabled) {
                    Text(
                        "Notifications are on. Overdue and due-soon reminders are re-evaluated every day and also whenever the app opens.",
                        style = MaterialTheme.typography.labelSmall,
                        color = FleetTheme.statusColors.success,
                    )
                }
            }
        }

        item {
            SectionCard(title = "Charts", subtitle = "12-month window anchor") {
                OutlinedTextField(
                    value = chartStart,
                    onValueChange = { chartStart = it },
                    label = { Text("Chart start month (YYYY-MM)") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .bringIntoViewOnIme(),
                    shape = RoundedCornerShape(14.dp),
                    singleLine = true,
                    isError = chartStartError != null,
                    supportingText = chartStartError?.let { { Text(it) } },
                )
                Text(
                    "Charts display twelve consecutive months starting here, matching the reference dashboard.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            SectionCard(title = "Maintenance categories", subtitle = "Used by the maintenance form") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    categories.forEach { category ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(category, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            IconButton(onClick = {
                                if (categories.size > 1) categories = categories - category
                            }) {
                                Icon(Icons.Default.Delete, "Remove $category", tint = FleetTheme.statusColors.danger)
                            }
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = newCategory,
                        onValueChange = { newCategory = it },
                        label = { Text("Add category") },
                        modifier = Modifier
                            .weight(1f)
                            .bringIntoViewOnIme(),
                        shape = RoundedCornerShape(14.dp),
                        singleLine = true,
                    )
                    Spacer(Modifier.width(8.dp))
                    IconButton(
                        onClick = {
                            val c = newCategory.trim()
                            if (c.isNotEmpty() && c !in categories) {
                                categories = categories + c
                                newCategory = ""
                            }
                        },
                    ) { Icon(Icons.Default.Add, "Add category") }
                }
            }
        }

        item {
            SectionCard(title = "Appearance") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("system" to "System", "light" to "Light", "dark" to "Dark").forEach { (key, label) ->
                        FilterChip(
                            selected = prefs.themeMode == key,
                            onClick = { onTheme(key) },
                            label = { Text(label) },
                        )
                    }
                }
            }

            SectionCard(title = "Help & onboarding", subtitle = "Replay the getting-started tutorial") {
                Text(
                    "FleetPulse includes a short tutorial for adding vehicles, recording usage, reading mileage " +
                        "and costs, tracking maintenance, and keeping backups.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onReplayOnboarding,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(Icons.Default.Info, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Replay getting started")
                }
            }
        }

        item {
            SectionCard(
                title = "Historical energy tariffs",
                subtitle = "Applied by the transaction date, never retroactively changed",
                trailing = {
                    TextButton(onClick = { addingPrice = true }) {
                        Icon(Icons.Default.Add, null, modifier = Modifier.size(16.dp))
                        Text("Add")
                    }
                },
            ) {
                if (missingTariffSources.isNotEmpty()) {
                    val summary = missingTariffSources.joinToString("; ") { source ->
                        val names = activeVehicles.filter { it.energySource == source }.map { it.name }
                        "$source (${names.joinToString(", ")})"
                    }
                    Text(
                        "No tariff is effective today for: $summary. Entries for those vehicles will not add " +
                            "a cost until a tariff is added.",
                        style = MaterialTheme.typography.bodySmall,
                        color = FleetTheme.statusColors.warning,
                    )
                    Spacer(Modifier.height(8.dp))
                }
                if (prices.isEmpty()) {
                    Text(
                        "No tariffs configured. Add at least one price per energy source, otherwise costs cannot be calculated.",
                        style = MaterialTheme.typography.bodySmall,
                        color = FleetTheme.statusColors.warning,
                    )
                }
                prices
                    .sortedWith(
                        compareBy<PriceEntry> { it.energySource }
                            .thenByDescending { it.effectiveFrom },
                    )
                    .forEach { price ->
                        val isCurrent = currentTariffs[price.energySource]?.id == price.id
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "${price.energySource} · ${formatINR(price.price, 2)} per " +
                                        if (price.energySource == SOURCE_ELECTRICITY) "kWh" else "litre",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                if (isCurrent) {
                                    Spacer(Modifier.height(2.dp))
                                    StatusBadge("Default now")
                                }
                                Text(
                                    "Effective ${formatDate(price.effectiveFrom)}" +
                                        if (price.note.isNotBlank()) " · ${price.note}" else "",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (price.isSample) {
                                    Text("[SAMPLE]", style = MaterialTheme.typography.labelSmall, color = FleetTheme.statusColors.warning)
                                }
                            }
                            IconButton(onClick = { priceEditor = price }) {
                                Icon(Icons.Default.Edit, "Edit tariff")
                            }
                            IconButton(onClick = { deletePriceTarget = price }) {
                                Icon(Icons.Default.Delete, "Delete tariff", tint = FleetTheme.statusColors.danger)
                            }
                        }
                    }
            }
        }

        item {
            Button(
                onClick = { persist() },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
            ) { Text("Save settings") }
        }
    }
    }

    if (addingPrice || priceEditor != null) {
        PriceDialog(
            existing = priceEditor,
            onDismiss = {
                addingPrice = false
                priceEditor = null
            },
            onSave = {
                onSavePrice(it)
                addingPrice = false
                priceEditor = null
            },
        )
    }

    deletePriceTarget?.let { price ->
        ScrollableDialog(
            onDismissRequest = { deletePriceTarget = null },
            title = "Delete tariff?",
            actions = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = { deletePriceTarget = null }) { Text("Cancel") }
                    Spacer(Modifier.width(8.dp))
                    TextButton(onClick = {
                        onDeletePrice(price.id)
                        deletePriceTarget = null
                    }) { Text("Delete", color = FleetTheme.statusColors.danger) }
                }
            },
        ) {
            Text(
                "Deleting the ${price.energySource} price effective ${formatDate(price.effectiveFrom)} can change the cost " +
                    "of historical entries that used it. Entries keep their own stored unit price when set.",
            )
        }
    }
}

@Composable
private fun PriceDialog(existing: PriceEntry?, onDismiss: () -> Unit, onSave: (PriceEntry) -> Unit) {
    var source by remember { mutableStateOf(existing?.energySource ?: SOURCE_ELECTRICITY) }
    var from by remember { mutableStateOf(existing?.effectiveFrom ?: LocalDate.now().toString()) }
    var price by remember { mutableStateOf(existing?.price?.let { NumberText.plain(it) } ?: "") }
    var note by remember { mutableStateOf(existing?.note ?: "") }

    KeyboardAwareFormDialog(
        onDismissRequest = onDismiss,
        title = if (existing == null) "Add tariff" else "Edit tariff",
        confirmLabel = "Save",
        onConfirm = {
            onSave(
                PriceEntry(
                    id = existing?.id ?: UUID.randomUUID().toString(),
                    energySource = source,
                    effectiveFrom = from,
                    price = NumberText.parse(price) ?: 0.0,
                    note = note.trim(),
                    isSample = false,
                ),
            )
        },
        confirmEnabled = NumberText.parse(price)?.let { it > 0 } == true,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(SOURCE_ELECTRICITY, SOURCE_PETROL, SOURCE_DIESEL, SOURCE_CNG, SOURCE_LPG, SOURCE_HYBRID).forEach { option ->
                FilterChip(
                    selected = source == option,
                    onClick = { source = option },
                    label = { Text(option) },
                )
            }
        }
        AppDateField("Effective from", from, { from = it })
        DecimalField(
            "Price per ${if (source == SOURCE_ELECTRICITY) "kWh" else "litre"}",
            price,
            { price = it },
            suffix = "₹",
        )
        OutlinedTextField(
            value = note,
            onValueChange = { note = it },
            label = { Text("Note (optional)") },
            modifier = Modifier
                .fillMaxWidth()
                .bringIntoViewOnIme(),
            shape = RoundedCornerShape(14.dp),
        )
        Text(
            "The latest tariff effective on or before a usage date is used. Historical entries never use newer prices.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
