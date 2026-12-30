package com.fleetpulse.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AssistChip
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fleetpulse.app.data.db.OWNERSHIP_BAAS
import com.fleetpulse.app.data.db.ReserveEvent
import com.fleetpulse.app.data.db.Vehicle
import com.fleetpulse.app.domain.BatteryHealth
import com.fleetpulse.app.domain.BreakEvenResult
import com.fleetpulse.app.domain.EfficiencyAlert
import com.fleetpulse.app.domain.NextEventPrediction
import com.fleetpulse.app.domain.OwnershipCost
import com.fleetpulse.app.domain.RangeRecommendation
import com.fleetpulse.app.domain.ReserveMileage
import com.fleetpulse.app.ui.components.AppDateField
import com.fleetpulse.app.ui.components.DecimalField
import com.fleetpulse.app.ui.components.FleetTooltip
import com.fleetpulse.app.ui.components.HelpTooltipIcon
import com.fleetpulse.app.ui.components.LabelValueRow
import com.fleetpulse.app.ui.components.ScrollableDialog
import com.fleetpulse.app.ui.components.SectionCard
import com.fleetpulse.app.ui.components.VehicleDot
import com.fleetpulse.app.ui.components.formatDate
import com.fleetpulse.app.ui.components.formatINR
import com.fleetpulse.app.ui.components.formatNum
import com.fleetpulse.app.ui.theme.FleetTheme
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/* ------------------------------------------------------------------------- */
/* Battery health (SoH)                                                      */
/* ------------------------------------------------------------------------- */

@Composable
fun BatteryHealthCard(vehicle: Vehicle, estimate: BatteryHealth.Estimate) {
    SectionCard(
        title = "Battery health · ${vehicle.name}",
        subtitle = "Estimated state of health (SoH), not a verified measurement",
        trailing = {
            HelpTooltipIcon(
                contentDescription = "About battery state of health",
                tooltip = "SoH estimates remaining battery capacity from metered wall energy and " +
                    "dashboard Battery % over wide charges. It is an estimate, not a verified measurement.",
            )
        },
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                estimate.sohPercent?.let { "${formatNum(it, 1)}%" } ?: "Not available",
                style = MaterialTheme.typography.headlineSmall,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                color = if (estimate.hasEstimate) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.weight(1f),
            )
            AssistChip(
                onClick = {},
                label = {
                    Text(
                        BatteryHealth.confidenceLabel(estimate.confidence),
                        style = MaterialTheme.typography.labelSmall,
                    )
                },
            )
        }
        Text(
            BatteryHealth.confidenceDetail(estimate.confidence),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        LabelValueRow("Basis", estimate.basisLabel)
        if (estimate.hasEstimate) {
            estimate.capacityKwh?.let { capacity ->
                LabelValueRow(
                    "Estimated capacity",
                    "${formatNum(capacity, 2)} kWh" + (estimate.ratedCapacityKwh?.let { rated ->
                        " of ${formatNum(rated, 2)} kWh rated"
                    } ?: ""),
                )
            }
            LabelValueRow("Charges used", "${estimate.sessionsUsed} wide metered")
            estimate.spreadPercentagePoints?.let {
                LabelValueRow("Spread between estimates", "${formatNum(it, 1)} points")
            }
        }
        estimate.rangeRetentionPercent?.let {
            LabelValueRow("Range retention (calculated)", "${formatNum(it, 1)}% of rated")
        }
        LabelValueRow(
            "Last calibrated",
            estimate.lastCalibratedAt?.let { millis ->
                runCatching {
                    Instant.ofEpochMilli(millis)
                        .atZone(ZoneId.systemDefault())
                        .toLocalDate()
                        .toString()
                }.getOrNull()?.let { formatDate(it) }
            } ?: "Not recorded",
        )

        Text(
            estimate.explanation,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            "SoH is estimated from metered wall kWh and dashboard Battery % over wide charges. " +
                "Charger loss, temperature, charge taper and BMS rounding all affect the result. " +
                "Range retention is a calculated comparison with rated range and is not battery health.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/* ------------------------------------------------------------------------- */
/* Low-efficiency maintenance hint                                           */
/* ------------------------------------------------------------------------- */

@Composable
fun EfficiencyAlertCard(
    vehicle: Vehicle,
    result: EfficiencyAlert.Result,
    onOpenMaintenance: () -> Unit,
) {
    val statusColors = FleetTheme.statusColors
    SectionCard(
        title = "Mileage below rated · ${vehicle.name}",
        subtitle = "A hint to inspect the vehicle, not a maintenance diagnosis",
        trailing = {
            TextButton(onClick = onOpenMaintenance) { Text("Maintenance") }
        },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Default.Warning,
                contentDescription = null,
                tint = statusColors.warning,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                "${formatNum(result.actualEfficiency ?: 0.0, 1)} ${result.unit} verified vs " +
                    "${formatNum(result.ratedEfficiency ?: 0.0, 1)} ${result.unit} rated",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Text(
            result.message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        LabelValueRow("Shortfall", "${formatNum(result.shortfallPercent ?: 0.0, 1)}%")
        LabelValueRow("Inspection threshold", "${formatNum(result.thresholdPercent, 0)}%")
        LabelValueRow("Verified stretches", "${result.recordsUsed}")
    }
}

/* ------------------------------------------------------------------------- */
/* Reserve-to-reserve                                                        */
/* ------------------------------------------------------------------------- */

@Composable
fun ReserveMileageRow(
    summary: ReserveMileage.Summary,
    onRecord: () -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Reserve-to-reserve (alternative estimate)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            HelpTooltipIcon(
                contentDescription = "About reserve-to-reserve estimate",
                tooltip = "Reserve-to-reserve estimates mileage between two reserve readings. " +
                    "Refills logged between them are used once and never counted in full-to-full mileage.",
            )
            TextButton(onClick = onRecord) {
                Text(if (summary.events.isEmpty()) "Record" else "Readings")
            }
        }
        if (summary.hasEstimate) {
            Text(
                "${formatNum(summary.efficiencyKmL ?: 0.0, 1)} km/L · " +
                    "${summary.validIntervals} interval${if (summary.validIntervals == 1) "" else "s"} · " +
                    "${formatNum(summary.distanceKm, 0)} km on ${formatNum(summary.fuelLiters, 1)} L",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                summary.message,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Text(
                summary.message,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun ReserveEventDialog(
    vehicle: Vehicle,
    events: List<ReserveEvent>,
    currentOdometerKm: Double?,
    onSave: (ReserveEvent) -> Boolean,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var date by remember { mutableStateOf(LocalDate.now().toString()) }
    var odometer by remember {
        mutableStateOf(currentOdometerKm?.takeIf { it > 0 }?.let { formatNum(it, 1) } ?: "")
    }
    var remarks by remember { mutableStateOf("") }

    ScrollableDialog(
        onDismissRequest = onDismiss,
        title = "Reserve readings · ${vehicle.name}",
        actions = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onDismiss) { Text("Close") }
                Spacer(Modifier.width(8.dp))
                TextButton(
                    onClick = {
                        val km = odometer.toDoubleOrNull() ?: return@TextButton
                        val saved = onSave(
                            ReserveEvent(
                                id = "res_${System.currentTimeMillis()}",
                                vehicleId = vehicle.id,
                                date = date,
                                odometer = km,
                                remarks = remarks.trim(),
                            ),
                        )
                        if (saved) onDismiss()
                    },
                ) { Text("Save") }
            }
        },
    ) {
        Text(
            "Record the odometer each time this vehicle reaches reserve. Two readings " +
                "make one alternative estimate. Refills logged between them are used once, " +
                "and never counted in full-to-full mileage.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        AppDateField(label = "Reserve date", value = date, onValueChange = { date = it })
        DecimalField(
            label = "Odometer at reserve",
            value = odometer,
            onValueChange = { odometer = it },
            suffix = "km",
        )
        OutlinedTextField(
            value = remarks,
            onValueChange = { remarks = it },
            label = { Text("Remarks (optional)") },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            singleLine = true,
        )
        if (events.isNotEmpty()) {
            Text(
                "Recorded readings",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
            )
            events.sortedBy { it.date }.forEach { event ->
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "${formatDate(event.date)} · ${formatNum(event.odometer, 0)} km",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { onDelete(event.id) }) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = "Delete reserve reading",
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}

/* ------------------------------------------------------------------------- */
/* Range, reserve and recommended charge/refuel odometer                      */
/* ------------------------------------------------------------------------- */

/**
 * The shared range model rendered identically everywhere it appears. Every
 * number comes from [RangeRecommendation]; the UI never recalculates reserve.
 */
@Composable
fun RangeEstimateCard(
    vehicle: Vehicle,
    range: RangeRecommendation.Result?,
) {
    val isEv = vehicle.isElectric
    SectionCard(
        title = "Range & reserve · ${vehicle.name}",
        subtitle = "Estimated range, not a guarantee",
        trailing = {
            HelpTooltipIcon(
                contentDescription = "About range and reserve",
                tooltip = "Full-battery (or full-tank) range is at 100%. Remaining range is " +
                    "that range at the current charge or fuel level. Reserve is the configured " +
                    "percentage of remaining range held back; usable range is remaining minus reserve.",
            )
        },
    ) {
        when (range) {
            is RangeRecommendation.Result.Available -> {
                LabelValueRow(
                    if (isEv) "Full-battery range" else "Full-tank range",
                    "≈ ${formatNum(range.fullRangeKm, 1)} km",
                )
                LabelValueRow(
                    "Estimated remaining range",
                    "≈ ${formatNum(range.remainingRangeKm, 1)} km" +
                        if (range.estimatedLevel) " (calibrated estimate)" else "",
                )
                LabelValueRow(
                    "Reserve (${formatNum(range.reservePercent, 0)}%)",
                    "≈ ${formatNum(range.reservedRangeKm, 1)} km",
                )
                LabelValueRow(
                    "Usable range after reserve",
                    "≈ ${formatNum(range.usableRangeKm, 1)} km",
                )
                range.recommendedOdometerKm?.let { odo ->
                    LabelValueRow(
                        if (isEv) "Recommended charging odometer" else "Recommended refuel odometer",
                        "${formatNum(odo, 0)} km" +
                            (range.currentOdometerKm?.let { " (now ${formatNum(it, 0)} km)" } ?: ""),
                    )
                }
                Text(
                    range.basis,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (range.usedRatedEfficiency) {
                    Text(
                        "Efficiency basis is rated range because no verified full-to-full result exists yet; " +
                            "treat this recommendation as rough.",
                        style = MaterialTheme.typography.labelSmall,
                        color = FleetTheme.statusColors.warning,
                    )
                }
                Text(
                    "Reserve is applied once to estimated remaining range and is never subtracted twice. " +
                        "Next-event dates use usable range directly.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            is RangeRecommendation.Result.Unavailable -> {
                Text(
                    "Range recommendation not available: ${range.reason}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "No range or recommended odometer is invented when the inputs are missing.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            null -> {
                Text(
                    "Range recommendation is not available yet. Log current charge/fuel data first.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/* ------------------------------------------------------------------------- */
/* Expected next refuel / charge                                             */
/* ------------------------------------------------------------------------- */

@Composable
fun NextEventCard(
    vehicles: List<Vehicle>,
    predictions: Map<String, NextEventPrediction.Prediction>,
) {
    val available = vehicles.mapNotNull { vehicle ->
        predictions[vehicle.id]?.takeIf { it.available }?.let { vehicle to it }
    }
    val unavailableCount = vehicles.size - available.size

    val statusColors = FleetTheme.statusColors
    SectionCard(
        title = "Expected next refuel or charge",
        subtitle = "Estimate from recent distance, remaining range and efficiency",
    ) {
        if (available.isEmpty()) {
            val single = vehicles.singleOrNull()?.let { predictions[it.id] }
            Text(
                if (single != null && vehicles.size == 1) {
                    "No estimate yet. ${single.detail}"
                } else {
                    "No vehicle has enough recent, regular usage for an estimate. " +
                        "Each one needs at least 3 distance readings in the last 60 days."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            available.forEach { (vehicle, prediction) ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                    VehicleDot(vehicle.color, 10.dp)
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            vehicle.name,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            nextEventHeadline(prediction),
                            style = MaterialTheme.typography.bodySmall,
                            color = when (prediction.status) {
                                NextEventPrediction.Status.RELIABLE -> statusColors.success
                                NextEventPrediction.Status.ROUGH -> statusColors.warning
                                NextEventPrediction.Status.UNAVAILABLE -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                        val range = prediction.range as? RangeRecommendation.Result.Available
                        if (range != null) {
                            Text(
                                "Remaining ≈ ${formatNum(range.remainingRangeKm, 1)} km · " +
                                    "reserve ${formatNum(range.reservePercent, 0)}% ≈ " +
                                    "${formatNum(range.reservedRangeKm, 1)} km · usable ≈ " +
                                    "${formatNum(range.usableRangeKm, 1)} km",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            range.recommendedOdometerKm?.let { odo ->
                                Text(
                                    "Recommended ${if (prediction.kind == NextEventPrediction.Kind.CHARGE) "charging" else "refuel"} " +
                                        "odometer ≈ ${formatNum(odo, 0)} km (now ${formatNum(range.currentOdometerKm ?: 0.0, 0)} km) · " +
                                        "recent use ${formatNum(prediction.avgDailyKm ?: 0.0, 1)} km/day",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        } else {
                            prediction.remainingRangeKm?.let {
                                Text(
                                    "Remaining range ≈ ${formatNum(it, 0)} km · " +
                                        "recent use ${formatNum(prediction.avgDailyKm ?: 0.0, 1)} km/day",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Text(
                            prediction.detail,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            if (unavailableCount > 0) {
                Text(
                    "$unavailableCount ${if (unavailableCount == 1) "vehicle needs" else "vehicles need"} " +
                        "newer, more regular readings before an estimate is shown.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Text(
            "Dates are estimates only. They are hidden when recent usage is too irregular, " +
                "too sparse or too old to support one.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun nextEventHeadline(prediction: NextEventPrediction.Prediction): String {
    val noun = if (prediction.kind == NextEventPrediction.Kind.CHARGE) "charge" else "refuel"
    return when (prediction.status) {
        NextEventPrediction.Status.UNAVAILABLE -> "Next $noun: not enough reliable data"
        NextEventPrediction.Status.ROUGH -> {
            val early = prediction.earliestDays ?: 0
            val late = prediction.latestDays ?: 0
            "Next $noun in about $early–$late days (rough estimate)"
        }
        NextEventPrediction.Status.RELIABLE -> {
            val date = prediction.date?.let { formatDate(it.toString()) } ?: "—"
            "Next $noun ≈ $date (${prediction.days} days)"
        }
    }
}

/* ------------------------------------------------------------------------- */
/* Payback explainer                                                         */
/* ------------------------------------------------------------------------- */

@Composable
fun BreakEvenExplainerButton(
    result: BreakEvenResult,
    vehicle: Vehicle,
) {
    var show by remember { mutableStateOf(false) }
    FleetTooltip(text = "Explain EV payback calculation") {
        IconButton(onClick = { show = true }) {
            Icon(
                Icons.Default.Info,
                contentDescription = "How payback is calculated",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
    if (show) {
        BreakEvenExplainerDialog(result = result, vehicle = vehicle, onDismiss = { show = false })
    }
}

@Composable
fun BreakEvenExplainerDialog(
    result: BreakEvenResult,
    vehicle: Vehicle,
    onDismiss: () -> Unit,
) {
    val statusColors = FleetTheme.statusColors
    ScrollableDialog(
        onDismissRequest = onDismiss,
        title = "How payback is calculated",
        contentSpacing = 10.dp,
        actions = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(onClick = onDismiss) { Text("Got it") }
            }
        },
    ) {
        Text(
            "Payback estimates how many days of lower running cost it takes the ${vehicle.name} " +
                "to recover its EV vehicle cost compared with a comparable petrol vehicle.",
            style = MaterialTheme.typography.bodySmall,
        )
        val planModel = (result as? BreakEvenResult.Plan)?.plan?.ownershipModel
        Text("What is included", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        Text(
            "• EV running cost: electricity cost per km + battery wear per km\n" +
                "• Petrol running cost: petrol price ÷ petrol km/L\n" +
                "• Daily saving: (petrol ₹/km − EV ₹/km) × actual daily average km\n" +
                "• EV vehicle cost: purchase price. Battery wear is already in running cost, " +
                "so battery cost is not added again.\n" +
                if (planModel == OWNERSHIP_BAAS) {
                    "• BaaS: rented battery purchase price is excluded from upfront cost; the battery " +
                        "deposit and subscription are included, and battery replacement is charged only " +
                        "to the owner's agreed share.\n"
                } else {
                    ""
                } +
                "Maintenance, insurance, resale value and charging losses are not included.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text("Formula", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        Text(
            "payback days = EV vehicle cost ÷ (saving ₹/km × actual km/day)",
            style = MaterialTheme.typography.bodySmall,
            fontFamily = FontFamily.Monospace,
        )
        when (result) {
            is BreakEvenResult.Plan -> {
                val plan = result.plan
                LabelValueRow("EV running cost", "${formatINR(plan.evCostPerKm, 2)}/km")
                LabelValueRow("Petrol running cost", "${formatINR(plan.petrolCostPerKm, 2)}/km")
                LabelValueRow("Saving per km", "${formatINR(plan.savingsPerKm, 2)}/km")
                LabelValueRow(
                    "Actual daily average",
                    "${formatNum(plan.actualDailyAvgKm, 1)} km/day " +
                        "(${formatNum(plan.dailyDistanceKm, 0)} km over ${plan.dailySpanDays} days)",
                )
                LabelValueRow(
                    "Saving per day",
                    formatINR(plan.savingsPerKm * plan.actualDailyAvgKm, 2) + "/day",
                )
                LabelValueRow(
                    if (plan.ownershipModel == OWNERSHIP_BAAS) "EV upfront cost (incl. deposit)" else "EV vehicle cost",
                    formatINR(plan.evVehicleCost, 0),
                )
                if (plan.subscriptionCostPerKm > 0.0) {
                    LabelValueRow("Subscription per km", formatINR(plan.subscriptionCostPerKm, 2) + "/km")
                }
                if (plan.batteryReplacementCostPerKm > 0.0) {
                    LabelValueRow("Owner battery replacement", formatINR(plan.batteryReplacementCostPerKm, 2) + "/km")
                }
                LabelValueRow(
                    "Payback",
                    if (plan.paybackDays < 1) "<1 day" else "${formatNum(plan.paybackDays, 0)} days",
                )
                LabelValueRow("Distance to recover", "${formatNum(plan.bepDistanceKm, 0)} km")
                Text("Assumptions", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    "• EV electricity: ${formatINR(plan.electricityCostPerKm, 2)}/km " +
                        "(${formatNum(plan.evEfficiencyKmPerKwh, 2)} km/kWh, ${plan.evEfficiencyBasis})\n" +
                        "• Battery wear / owner replacement: ${formatINR(plan.batteryWearPerKm, 2)}/km\n" +
                        "• Electricity price: ${formatINR(plan.electricityPrice, 2)}/kWh" +
                        if (plan.solarApplied) " (solar/grid blend)\n" else "\n" +
                        "• Petrol price: ${formatINR(plan.petrolPrice, 2)}/L at " +
                        "${formatNum(plan.petrolKmL, 1)} km/L",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                plan.assumptions.forEach { assumption ->
                    Text(
                        "• $assumption",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            is BreakEvenResult.Insufficient -> {
                Text(
                    "Not available yet",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = statusColors.warning,
                )
                Text(
                    "Every input is required before an estimate is shown. Missing:",
                    style = MaterialTheme.typography.bodySmall,
                )
                result.missing.forEach { item ->
                    Text(
                        "• $item",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    "The actual daily average uses eligible logged distance between the first and " +
                        "last dated readings. Verified charges or the rated range set the EV efficiency, " +
                        "and the effective electricity and petrol tariffs come from the dated tariff list.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            is BreakEvenResult.NotViable -> {
                Text(
                    "The EV vehicle cost is not recovered",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = statusColors.warning,
                )
                LabelValueRow("EV running cost", "${formatINR(result.evCostPerKm, 2)}/km")
                LabelValueRow("Petrol running cost", "${formatINR(result.petrolCostPerKm, 2)}/km")
                Text(
                    "At these prices and efficiencies the EV does not save money per kilometre, so " +
                        "there is no payback time. No figure is invented.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        Text(
            "The result changes whenever logged use, tariffs, efficiency or the EV vehicle cost changes. " +
                "It is only shown when every input is available; missing data yields no estimate " +
                "rather than a guessed one.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/* ------------------------------------------------------------------------- */
/* Estimated ownership and petrol comparison                                 */
/* ------------------------------------------------------------------------- */

@Composable
fun SavingsComparisonCard(
    comparison: OwnershipCost.SavingsComparison,
    compact: Boolean = false,
) {
    val periodText = "${formatNum(comparison.periodYears, 1)} years" +
        if (comparison.usedDefaultPeriod) " (default — edit in vehicle)" else " (entered assumption)"
    val savings = comparison.estimatedTotalSavingsInr
    SectionCard(
        title = "Estimated savings · ${comparison.vehicleName}",
        subtitle = "${comparison.ownershipModelLabel} · $periodText · estimate, not verified real-world savings",
    ) {
        if (comparison.isIncomplete) {
            Text(
                "Incomplete estimate — missing: ${comparison.missingInputs.joinToString("; ")}",
                style = MaterialTheme.typography.bodySmall,
                color = FleetTheme.statusColors.warning,
            )
        }
        SavingsRow(
            label = "Estimated total savings / loss over the period",
            value = savings?.let { formatINR(it, 0) } ?: "Not available",
            valueColor = savings?.let {
                if (it >= 0) FleetTheme.statusColors.success else FleetTheme.statusColors.danger
            } ?: MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            "Includes purchase-cost difference and estimated running costs over ${formatNum(comparison.periodYears, 1)} years. " +
                "It is a comparison estimate only, not verified real-world savings.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        LabelValueRow(
            "Purchase-cost difference (EV − petrol)",
            comparison.purchaseCostDifferenceInr?.let { formatINR(it, 0) } ?: "—",
        )
        LabelValueRow(
            "EV recurring expenses over period",
            comparison.evRecurringCostInr?.let { formatINR(it, 0) } ?: "—",
        )
        LabelValueRow(
            "EV total ownership cost",
            comparison.evTotalOwnershipCostInr?.let { formatINR(it, 0) } ?: "—",
        )
        LabelValueRow(
            "Estimated petrol alternative expenses",
            comparison.petrolAlternativeCostInr?.let { formatINR(it, 0) } ?: "—",
        )
        LabelValueRow(
            "EV energy consumed (estimate)",
            comparison.energyKwh?.let { formatNum(it, 1) + " kWh" } ?: "—",
        )
        if (comparison.solarEnabled) {
            val gridKwh = comparison.gridEnergyKwh
            val solarKwh = comparison.solarEnergyKwh
            LabelValueRow(
                "Grid / solar energy split",
                if (gridKwh != null && solarKwh != null) {
                    "${formatNum(gridKwh, 1)} kWh grid · ${formatNum(solarKwh, 1)} kWh solar"
                } else {
                    "—"
                },
            )
            Text(
                "Estimated Charging Cost = Grid-Supplied Energy × Grid Tariff + Solar Energy × Solar Cost. " +
                    "Solar share: ${comparison.solarSharePercent?.let { formatNum(it, 0) + "%" } ?: "not set"}. " +
                    if (comparison.solarZeroDirectPayment) {
                        "Solar energy is ₹0 direct payment only; generation/opportunity cost is not zero economic cost unless you enter it. "
                    } else {
                        ""
                    } +
                    "Changing solar settings never rewrites recorded charging entries.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        LabelValueRow(
            "EV charging cost (estimate)",
            comparison.evChargingCostInr?.let { formatINR(it, 0) } ?: "—",
        )
        LabelValueRow(
            "EV maintenance / other (estimated)",
            formatINR(comparison.evMaintenanceCostInr + comparison.evOtherCostInr, 0),
        )
        if (comparison.ownershipModel == OWNERSHIP_BAAS) {
            LabelValueRow(
                "Subscription total (estimated)",
                comparison.subscriptionTotalInr?.let { formatINR(it, 0) } ?: "—",
            )
            LabelValueRow(
                "Rented battery purchase (excluded)",
                comparison.rentedBatteryPurchasePriceInr?.let { formatINR(it, 0) + " excluded" }
                    ?: "Not added to upfront cost",
            )
            LabelValueRow(
                "Owner battery replacement (estimated)",
                comparison.batteryReplacementOwnerCostInr?.let { formatINR(it, 0) } ?: "—",
            )
        } else {
            LabelValueRow(
                "Battery wear / replacement allowance",
                comparison.batteryReplacementOwnerCostInr?.let { formatINR(it, 0) } ?: "—",
            )
        }
        LabelValueRow(
            "Petrol fuel (estimated)",
            comparison.petrolFuelCostInr?.let { formatINR(it, 0) } ?: "—",
        )
        LabelValueRow(
            "Petrol maintenance (estimated)",
            comparison.petrolMaintenanceCostInr?.let { formatINR(it, 0) } ?: "₹0 excluded (not provided)",
        )

        Text(
            "Recorded actual expenses · ${comparison.recordedPeriodLabel} (separate from estimates)",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
        )
        LabelValueRow(
            "Recorded EV operating expenses",
            comparison.recordedEvOperatingExpenseInr?.let { formatINR(it, 0) } ?: "—",
        )
        LabelValueRow(
            "· Recorded energy / charging spend",
            formatINR(comparison.recordedEvEnergySpendInr, 0),
        )
        LabelValueRow(
            "· Recorded maintenance spend",
            formatINR(comparison.recordedEvMaintenanceSpendInr, 0),
        )
        LabelValueRow(
            "· Recorded electric distance",
            formatNum(comparison.recordedDistanceKm, 0) + " km",
        )

        if (!compact && comparison.assumptions.isNotEmpty()) {
            Text(
                "Assumptions and excluded costs",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
            )
            comparison.assumptions.forEach { assumption ->
                Text(
                    "• $assumption",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (compact) {
            Text(
                "Open Costs in Analysis or edit the vehicle to change petrol mileage/price, purchase prices, " +
                    "electricity cost, ownership period and maintenance assumptions.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SavingsRow(
    label: String,
    value: String,
    valueColor: Color,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = valueColor,
        )
    }
}
