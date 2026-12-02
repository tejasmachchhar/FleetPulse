package com.fleetpulse.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Route
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fleetpulse.app.data.db.SOURCE_ELECTRICITY
import com.fleetpulse.app.domain.EngineState
import com.fleetpulse.app.domain.EvalResult
import com.fleetpulse.app.domain.NumberText
import com.fleetpulse.app.domain.TripEstimateInputs
import com.fleetpulse.app.domain.TripEstimateResult
import com.fleetpulse.app.domain.TripEstimator
import com.fleetpulse.app.domain.TripStatus
import com.fleetpulse.app.ui.components.DecimalField
import com.fleetpulse.app.ui.components.EmptyState
import com.fleetpulse.app.ui.components.LabelValueRow
import com.fleetpulse.app.ui.components.ScreenHeader
import com.fleetpulse.app.ui.components.SectionCard
import com.fleetpulse.app.ui.components.formatINR
import com.fleetpulse.app.ui.components.formatNum
import com.fleetpulse.app.ui.theme.FleetAmber
import com.fleetpulse.app.ui.theme.FleetGreen
import java.time.LocalDate

/**
 * Pre-trip planning: distance in, energy/cost/charge-left out. The numbers
 * come from the same verified stretches and date-scoped tariffs as the rest of
 * the app, and every figure is labelled with its basis.
 */
@Composable
fun TripPlanScreen(
    state: EngineState,
    evaluation: EvalResult,
    onBack: () -> Unit,
) {
    val vehicles = state.vehicles.filter { !it.archived }
    if (vehicles.isEmpty()) {
        Column(Modifier.fillMaxSize()) {
            ScreenHeader(
                title = "Trip estimate",
                subtitle = "Distance, energy and cost before you ride",
                onBack = onBack,
            )
            EmptyState(
                icon = Icons.Default.Route,
                title = "No active vehicle",
                message = "Add a vehicle first, then plan a trip against its real efficiency.",
            )
        }
        return
    }

    var selectedId by rememberSaveable { mutableStateOf(vehicles.first().id) }
    val vehicle = vehicles.firstOrNull { it.id == selectedId } ?: vehicles.first()
    var distance by rememberSaveable { mutableStateOf("") }
    val lastVoltage = remember(state.usageEntries, vehicle.id) {
        state.usageEntries
            .asSequence()
            .filter { it.vehicleId == vehicle.id && it.date <= LocalDate.now().toString() }
            .sortedByDescending { it.date }
            .firstNotNullOfOrNull { entry ->
                entry.voltsAfter?.takeIf { it > 0.0 } ?: entry.voltsBefore?.takeIf { it > 0.0 }
            }
    }
    var voltage by rememberSaveable(vehicle.id) {
        mutableStateOf(lastVoltage?.let { NumberText.plain(it) } ?: "")
    }
    // Data can arrive after the first composition; fill the field once it does
    // without ever overwriting something the person typed.
    LaunchedEffect(vehicle.id, lastVoltage) {
        if (voltage.isBlank() && lastVoltage != null) voltage = NumberText.plain(lastVoltage)
    }

    val distanceKm = NumberText.parse(distance)
    val result = remember(
        vehicle.id,
        distanceKm,
        voltage,
        state.priceHistory,
        state.calibration,
        evaluation,
        state.settings.chargerEfficiency,
    ) {
        TripEstimator.estimate(
            TripEstimateInputs(
                vehicle = vehicle,
                distanceKm = distanceKm ?: 0.0,
                currentVoltage = NumberText.parse(voltage),
                calibration = state.calibration,
                allTimeStats = evaluation.vehicleAllTimeStats[vehicle.id],
                priceHistory = state.priceHistory,
                date = LocalDate.now().toString(),
                chargerEfficiencyPercent = state.settings.chargerEfficiency,
            ),
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            ScreenHeader(
                title = "Trip estimate",
                subtitle = "Distance, energy and cost before you ride",
                onBack = onBack,
            )
        }

        item {
            SectionCard(title = "Vehicle & distance") {
                if (vehicles.size > 1) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(vehicles, key = { it.id }) { option ->
                            FilterChip(
                                selected = option.id == vehicle.id,
                                onClick = { selectedId = option.id },
                                label = { Text(option.name) },
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
                Text(
                    vehicle.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                DecimalField(
                    label = "Trip distance (km)",
                    value = distance,
                    onValueChange = { distance = it },
                    suffix = "km",
                    placeholder = "e.g. 24",
                )
                if (vehicle.energySource == SOURCE_ELECTRICITY) {
                    DecimalField(
                        label = "Current pack voltage (optional)",
                        value = voltage,
                        onValueChange = { voltage = it },
                        suffix = "V",
                        placeholder = lastVoltage?.let { formatNum(it, 1) } ?: "e.g. 48.6",
                    )
                    Text(
                        if (lastVoltage != null) {
                            "Prefilled from your latest reading; change it for the voltage right now."
                        } else {
                            "Enter the voltage shown on the battery or app for a charge-left estimate."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        when (val estimate = result) {
            is TripEstimateResult.Insufficient -> item {
                SectionCard(title = "More data needed") {
                    Text(
                        "The estimate needs:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    estimate.missing.forEach { missing ->
                        Text("• $missing", style = MaterialTheme.typography.bodyMedium)
                    }
                    Text(
                        "Nothing is assumed or zero-filled: add the missing record, then come back.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            is TripEstimateResult.Estimate -> {
                item {
                    SectionCard(title = "Estimate for ${formatNum(estimate.distanceKm, 1)} km") {
                        LabelValueRow(
                            if (vehicle.isElectric) "Energy needed at the plug" else "Energy needed",
                            "${formatNum(estimate.energyNeeded, 2)} ${estimate.energyUnit}",
                        )
                        LabelValueRow(
                            "Estimated cost",
                            estimate.cost?.let { formatINR(it, 2) } ?: "—",
                        )
                        LabelValueRow(
                            "Efficiency used",
                            "${formatNum(estimate.efficiency, if (vehicle.isElectric) 2 else 1)} " +
                                "${if (vehicle.isElectric) "km/kWh" else "km/L"} · ${estimate.efficiencyBasis}",
                        )
                        if (vehicle.isElectric) {
                            estimate.packEnergyNeeded?.let { energy ->
                                LabelValueRow("Energy needed from the battery", "${formatNum(energy, 2)} kWh")
                            }
                            estimate.startSocPercent?.let { soc ->
                                LabelValueRow("Charge before trip", "${formatNum(soc, 1)}%")
                            }
                            estimate.remainingEnergy?.let { energy ->
                                LabelValueRow("Energy left in the battery", "${formatNum(energy, 2)} kWh")
                            }
                        }
                    }
                }

                if (vehicle.isElectric) {
                    item {
                        val (label, color) = when (estimate.status) {
                            TripStatus.ENOUGH_CHARGE -> "Enough charge for this trip" to FleetGreen
                            TripStatus.CHARGE_NEEDED -> "Charge needed before this trip" to FleetAmber
                            TripStatus.UNKNOWN -> "Charge left not estimated" to MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        SectionCard {
                            Text(label, style = MaterialTheme.typography.titleSmall, color = color)
                            if (estimate.status == TripStatus.UNKNOWN) {
                                Text(
                                    "Enter the current pack voltage and keep a calibration curve for this " +
                                        "vehicle to see whether the trip fits in the remaining charge.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                item {
                    SectionCard(title = "Assumptions") {
                        estimate.assumptions.forEach { line ->
                            Row(verticalAlignment = Alignment.Top) {
                                Text("• ", style = MaterialTheme.typography.bodySmall)
                                Text(
                                    line,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Text(
                            "Planning estimate only. Your real consumption varies with speed, load, " +
                                "terrain, temperature and riding style.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
