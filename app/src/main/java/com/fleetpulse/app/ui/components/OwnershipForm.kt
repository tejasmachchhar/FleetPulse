package com.fleetpulse.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.fleetpulse.app.data.db.BATTERY_RESPONSIBILITIES
import com.fleetpulse.app.data.db.BATTERY_RESPONSIBILITY_OWNER
import com.fleetpulse.app.data.db.BATTERY_RESPONSIBILITY_PROVIDER
import com.fleetpulse.app.data.db.BATTERY_RESPONSIBILITY_SHARED
import com.fleetpulse.app.data.db.OWNERSHIP_BAAS
import com.fleetpulse.app.data.db.OWNERSHIP_CONVENTIONAL
import com.fleetpulse.app.data.db.SUBSCRIPTION_FREQUENCIES
import com.fleetpulse.app.data.db.SUBSCRIPTION_HALF_YEARLY
import com.fleetpulse.app.data.db.SUBSCRIPTION_MONTHLY
import com.fleetpulse.app.data.db.SUBSCRIPTION_QUARTERLY
import com.fleetpulse.app.data.db.SUBSCRIPTION_YEARLY
import com.fleetpulse.app.data.db.Vehicle
import com.fleetpulse.app.domain.NumberText

private fun editable(value: Double?): String =
    value?.let { NumberText.plain(it) } ?: ""

private fun nonNegativeOrNull(text: String): Double? =
    text.trim().takeIf { it.isNotEmpty() }?.toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0.0 }

private fun positiveOrNull(text: String): Double? =
    nonNegativeOrNull(text)?.takeIf { it > 0.0 }

private fun ownerShareOrNull(text: String): Double? =
    nonNegativeOrNull(text)?.takeIf { it <= 100.0 }

/**
 * Form text for the Milestone 6 ownership/subscription and editable petrol
 * comparison inputs. Blank fields stay null so calculations label the
 * comparison incomplete instead of silently substituting arbitrary values.
 */
data class OwnershipFormState(
    val ownershipModel: String = OWNERSHIP_CONVENTIONAL,
    val batteryPurchasePrice: String = "",
    val batteryDeposit: String = "",
    val subscriptionPayment: String = "",
    val subscriptionFrequency: String = "",
    val subscriptionDurationMonths: String = "",
    val batteryResponsibility: String = "",
    val batteryOwnerSharePct: String = "",
    val petrolReferencePrice: String = "",
    val ownershipPeriodYears: String = "",
    val evElectricityPrice: String = "",
    val petrolPrice: String = "",
    val evAnnualMaintenance: String = "",
    val petrolAnnualMaintenance: String = "",
    val evOtherAnnualCost: String = "",
) {
    fun appliedTo(vehicle: Vehicle): Vehicle = vehicle.copy(
        ownershipModel = ownershipModel.takeIf { it == OWNERSHIP_BAAS } ?: OWNERSHIP_CONVENTIONAL,
        batteryPurchasePriceInr = nonNegativeOrNull(batteryPurchasePrice),
        batteryDepositInr = nonNegativeOrNull(batteryDeposit),
        subscriptionPaymentInr = positiveOrNull(subscriptionPayment),
        subscriptionFrequency = subscriptionFrequency.takeIf { it in SUBSCRIPTION_FREQUENCIES },
        subscriptionDurationMonths = positiveOrNull(subscriptionDurationMonths),
        batteryReplacementResponsibility = batteryResponsibility
            .takeIf { it in BATTERY_RESPONSIBILITIES },
        batteryReplacementOwnerSharePct = ownerShareOrNull(batteryOwnerSharePct),
        petrolReferencePriceInr = positiveOrNull(petrolReferencePrice),
        ownershipPeriodYears = positiveOrNull(ownershipPeriodYears),
        evElectricityPriceInr = positiveOrNull(evElectricityPrice),
        petrolPriceInr = positiveOrNull(petrolPrice),
        evAnnualMaintenanceInr = nonNegativeOrNull(evAnnualMaintenance),
        petrolAnnualMaintenanceInr = nonNegativeOrNull(petrolAnnualMaintenance),
        evOtherAnnualCostInr = nonNegativeOrNull(evOtherAnnualCost),
    )

    companion object {
        fun from(vehicle: Vehicle?): OwnershipFormState = if (vehicle == null) {
            OwnershipFormState()
        } else {
            OwnershipFormState(
                ownershipModel = vehicle.ownershipModel
                    .takeIf { it == OWNERSHIP_BAAS } ?: OWNERSHIP_CONVENTIONAL,
                batteryPurchasePrice = editable(vehicle.batteryPurchasePriceInr),
                batteryDeposit = editable(vehicle.batteryDepositInr),
                subscriptionPayment = editable(vehicle.subscriptionPaymentInr),
                subscriptionFrequency = vehicle.subscriptionFrequency.orEmpty(),
                subscriptionDurationMonths = editable(vehicle.subscriptionDurationMonths),
                batteryResponsibility = vehicle.batteryReplacementResponsibility.orEmpty(),
                batteryOwnerSharePct = editable(vehicle.batteryReplacementOwnerSharePct),
                petrolReferencePrice = editable(vehicle.petrolReferencePriceInr),
                ownershipPeriodYears = editable(vehicle.ownershipPeriodYears),
                evElectricityPrice = editable(vehicle.evElectricityPriceInr),
                petrolPrice = editable(vehicle.petrolPriceInr),
                evAnnualMaintenance = editable(vehicle.evAnnualMaintenanceInr),
                petrolAnnualMaintenance = editable(vehicle.petrolAnnualMaintenanceInr),
                evOtherAnnualCost = editable(vehicle.evOtherAnnualCostInr),
            )
        }
    }
}

@Composable
fun OwnershipAssumptionsFields(
    form: OwnershipFormState,
    onChange: (OwnershipFormState) -> Unit,
    enabled: Boolean = true,
) {
    val baas = form.ownershipModel == OWNERSHIP_BAAS
    Text("Ownership model", style = MaterialTheme.typography.labelMedium)
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(
            listOf(
                OWNERSHIP_CONVENTIONAL to "Conventional EV",
                OWNERSHIP_BAAS to "BaaS / battery subscription",
            ),
            key = { it.first },
        ) { (id, label) ->
            FilterChip(
                selected = form.ownershipModel == id,
                onClick = { onChange(form.copy(ownershipModel = id)) },
                label = { Text(label) },
                enabled = enabled,
            )
        }
    }
    Text(
        if (baas) {
            "BaaS: the vehicle is purchased separately and the battery is rented. The purchase price above " +
                "is the vehicle-only price; the rented battery purchase price is recorded for clarity but " +
                "excluded from initial investment. Subscription payments cover battery use."
        } else {
            "Conventional EV: vehicle and battery are purchased together. Battery wear stays in the running " +
                "cost model and battery cost is not added again."
        },
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    if (baas) {
        DecimalField(
            label = "Rented battery purchase price (excluded from upfront cost)",
            value = form.batteryPurchasePrice,
            onValueChange = { onChange(form.copy(batteryPurchasePrice = it)) },
            suffix = "₹",
            enabled = enabled,
        )
        DecimalField(
            label = "Initial battery deposit",
            value = form.batteryDeposit,
            onValueChange = { onChange(form.copy(batteryDeposit = it)) },
            suffix = "₹",
            placeholder = "0 if none",
            enabled = enabled,
        )
        DecimalField(
            label = "Subscription payment",
            value = form.subscriptionPayment,
            onValueChange = { onChange(form.copy(subscriptionPayment = it)) },
            suffix = "₹",
            enabled = enabled,
        )
        Text("Payment frequency", style = MaterialTheme.typography.labelMedium)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(SUBSCRIPTION_FREQUENCIES, key = { it }) { id ->
                val label = when (id) {
                    SUBSCRIPTION_MONTHLY -> "Monthly"
                    SUBSCRIPTION_QUARTERLY -> "Quarterly"
                    SUBSCRIPTION_HALF_YEARLY -> "Half-yearly"
                    SUBSCRIPTION_YEARLY -> "Yearly"
                    else -> id
                }
                FilterChip(
                    selected = form.subscriptionFrequency == id,
                    onClick = {
                        onChange(
                            form.copy(
                                subscriptionFrequency = if (form.subscriptionFrequency == id) "" else id,
                            ),
                        )
                    },
                    label = { Text(label) },
                    enabled = enabled,
                )
            }
        }
        DecimalField(
            label = "Subscription duration",
            value = form.subscriptionDurationMonths,
            onValueChange = { onChange(form.copy(subscriptionDurationMonths = it)) },
            suffix = "months",
            placeholder = "Blank assumes the full comparison period",
            enabled = enabled,
        )
        Text("Battery replacement responsibility", style = MaterialTheme.typography.labelMedium)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(BATTERY_RESPONSIBILITIES, key = { it }) { id ->
                val label = when (id) {
                    BATTERY_RESPONSIBILITY_OWNER -> "Owner"
                    BATTERY_RESPONSIBILITY_PROVIDER -> "Provider"
                    BATTERY_RESPONSIBILITY_SHARED -> "Shared"
                    else -> id
                }
                FilterChip(
                    selected = form.batteryResponsibility == id,
                    onClick = {
                        onChange(
                            form.copy(
                                batteryResponsibility = if (form.batteryResponsibility == id) "" else id,
                            ),
                        )
                    },
                    label = { Text(label) },
                    enabled = enabled,
                )
            }
        }
        if (form.batteryResponsibility == BATTERY_RESPONSIBILITY_SHARED) {
            DecimalField(
                label = "Owner share of shared battery replacement",
                value = form.batteryOwnerSharePct,
                onValueChange = { onChange(form.copy(batteryOwnerSharePct = it)) },
                suffix = "%",
                placeholder = "0–100",
                enabled = enabled,
            )
        }
        if (form.batteryResponsibility == BATTERY_RESPONSIBILITY_PROVIDER) {
            Text(
                "Provider replaces the battery under the subscription; owner replacement cost is ₹0.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else if (form.batteryResponsibility == BATTERY_RESPONSIBILITY_OWNER) {
            Text(
                "Owner pays for battery replacement using the battery replacement rate and battery life " +
                    "entered in Battery & running costs.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    Text("Petrol comparison & ownership period", style = MaterialTheme.typography.labelMedium)
    DecimalField(
        label = "Ownership / comparison period",
        value = form.ownershipPeriodYears,
        onValueChange = { onChange(form.copy(ownershipPeriodYears = it)) },
        suffix = "years",
        placeholder = "Blank shows a labelled 5-year default",
        enabled = enabled,
    )
    DecimalField(
        label = "Petrol reference vehicle purchase price",
        value = form.petrolReferencePrice,
        onValueChange = { onChange(form.copy(petrolReferencePrice = it)) },
        suffix = "₹",
        enabled = enabled,
    )
    DecimalField(
        label = "EV electricity cost",
        value = form.evElectricityPrice,
        onValueChange = { onChange(form.copy(evElectricityPrice = it)) },
        suffix = "₹/kWh",
        placeholder = "Blank uses configured electricity tariff",
        enabled = enabled,
    )
    DecimalField(
        label = "Petrol price",
        value = form.petrolPrice,
        onValueChange = { onChange(form.copy(petrolPrice = it)) },
        suffix = "₹/L",
        placeholder = "Blank uses configured petrol tariff",
        enabled = enabled,
    )
    DecimalField(
        label = "EV annual maintenance",
        value = form.evAnnualMaintenance,
        onValueChange = { onChange(form.copy(evAnnualMaintenance = it)) },
        suffix = "₹/year",
        placeholder = "Blank excluded from estimate as ₹0",
        enabled = enabled,
    )
    DecimalField(
        label = "Petrol annual maintenance",
        value = form.petrolAnnualMaintenance,
        onValueChange = { onChange(form.copy(petrolAnnualMaintenance = it)) },
        suffix = "₹/year",
        placeholder = "Blank excluded from estimate as ₹0",
        enabled = enabled,
    )
    DecimalField(
        label = "Other EV annual costs (insurance, etc.)",
        value = form.evOtherAnnualCost,
        onValueChange = { onChange(form.copy(evOtherAnnualCost = it)) },
        suffix = "₹/year",
        placeholder = "Blank excluded from estimate as ₹0",
        enabled = enabled,
    )
    Text(
        "Comparable petrol mileage (km/L) is set in Battery & running costs above. Blank assumptions are " +
            "shown in the estimate rather than replaced with silent defaults.",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
