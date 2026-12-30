package com.fleetpulse.app.domain

import com.fleetpulse.app.data.db.BATTERY_RESPONSIBILITY_OWNER
import com.fleetpulse.app.data.db.BATTERY_RESPONSIBILITY_PROVIDER
import com.fleetpulse.app.data.db.BATTERY_RESPONSIBILITY_SHARED
import com.fleetpulse.app.data.db.BATTERY_RESPONSIBILITIES
import com.fleetpulse.app.data.db.OWNERSHIP_BAAS
import com.fleetpulse.app.data.db.OWNERSHIP_CONVENTIONAL
import com.fleetpulse.app.data.db.PriceEntry
import com.fleetpulse.app.data.db.SOURCE_ELECTRICITY
import com.fleetpulse.app.data.db.SOURCE_PETROL
import com.fleetpulse.app.data.db.SettingsEntity
import com.fleetpulse.app.data.db.Vehicle
import com.fleetpulse.app.data.db.paymentsPerYear
import java.time.LocalDate

/**
 * Milestone 6 advanced ownership cost calculations.
 *
 * Keeps the existing conventional EV payback formula in [CalcEngine] intact:
 * conventional plans delegate to it unless the user has supplied new editable
 * assumptions (solar or an electricity-price override). BaaS/subscription
 * ownership and the editable petrol comparison are estimated from transparent
 * inputs; missing inputs are named rather than guessed.
 */
object OwnershipCost {

    const val DEFAULT_OWNERSHIP_PERIOD_YEARS = 5.0

    data class PriceResolution(
        val price: Double?,
        val source: String?,
        val missingLabel: String?,
    )

    data class SolarEstimate(
        val enabled: Boolean,
        val primarilySolar: Boolean,
        val solarSharePercent: Double?,
        val gridSharePercent: Double?,
        val gridTariffInr: Double?,
        val solarCostPerKwhInr: Double?,
        val solarCostProvided: Boolean,
        val effectiveCostPerKwhInr: Double?,
        val energyKwh: Double? = null,
        val gridEnergyKwh: Double? = null,
        val solarEnergyKwh: Double? = null,
        val estimatedChargingCostInr: Double? = null,
        val zeroDirectSolarPayment: Boolean = false,
        val missingInputs: List<String> = emptyList(),
        val assumptions: List<String> = emptyList(),
    )

    data class SavingsComparison(
        val vehicleId: String,
        val vehicleName: String,
        val ownershipModel: String,
        val ownershipModelLabel: String,
        val periodYears: Double,
        val usedDefaultPeriod: Boolean,
        val distanceKm: Double?,
        val distanceSource: String?,
        val evEfficiencyKmPerKwh: Double?,
        val evEfficiencyBasis: String,
        val energyKwh: Double?,
        val gridEnergyKwh: Double?,
        val solarEnergyKwh: Double?,
        val evElectricityPricePerKwh: Double?,
        val electricityPriceSource: String?,
        val petrolPricePerLitre: Double?,
        val petrolPriceSource: String?,
        val petrolKmL: Double?,
        val evUpfrontCostInr: Double?,
        val evVehiclePurchasePriceInr: Double?,
        val batteryDepositInr: Double,
        val rentedBatteryPurchasePriceInr: Double?,
        val rentedBatteryExcluded: Boolean,
        val subscriptionMonthlyInr: Double?,
        val subscriptionDurationMonths: Double?,
        val subscriptionTotalInr: Double?,
        val batteryReplacementResponsibility: String?,
        val batteryReplacementOwnerSharePct: Double?,
        val batteryReplacementOwnerCostInr: Double?,
        val evChargingCostInr: Double?,
        val evMaintenanceCostInr: Double,
        val evOtherCostInr: Double,
        val evRecurringCostInr: Double?,
        val evTotalOwnershipCostInr: Double?,
        val evCostPerKmInr: Double?,
        val petrolReferencePriceInr: Double?,
        val petrolFuelCostInr: Double?,
        val petrolMaintenanceCostInr: Double?,
        val petrolAlternativeCostInr: Double?,
        val purchaseCostDifferenceInr: Double?,
        val operatingSavingsInr: Double?,
        val estimatedTotalSavingsInr: Double?,
        val recordedPeriodLabel: String,
        val recordedDistanceKm: Double,
        val recordedEvEnergySpendInr: Double,
        val recordedEvMaintenanceSpendInr: Double,
        val recordedEvOperatingExpenseInr: Double?,
        val solarEnabled: Boolean,
        val solarPrimarilySolar: Boolean,
        val solarSharePercent: Double?,
        val solarCostProvided: Boolean,
        val solarZeroDirectPayment: Boolean,
        val effectiveChargingPricePerKwh: Double?,
        val missingInputs: List<String>,
        val assumptions: List<String>,
    ) {
        val isIncomplete: Boolean get() = missingInputs.isNotEmpty()
        val isEstimated: Boolean get() = assumptions.isNotEmpty()
        val statusLabel: String get() = if (isIncomplete) "Incomplete estimate" else "Estimated"
    }

    fun isBaas(vehicle: Vehicle): Boolean = vehicle.ownershipModel == OWNERSHIP_BAAS

    fun ownershipModelLabel(vehicle: Vehicle): String =
        if (isBaas(vehicle)) "BaaS / battery subscription" else "Conventional EV"

    /** Editable ownership period with an explicit, UI-labelled 5-year default. */
    fun ownershipPeriod(vehicle: Vehicle): Pair<Double, Boolean> {
        val entered = vehicle.ownershipPeriodYears?.takeIf { it.isFinite() && it > 0.0 }
        return if (entered != null) entered to false else DEFAULT_OWNERSHIP_PERIOD_YEARS to true
    }

    fun resolveElectricityPrice(
        vehicle: Vehicle,
        priceHistory: List<PriceEntry>,
        referenceDate: LocalDate,
    ): PriceResolution {
        val override = vehicle.evElectricityPriceInr?.takeIf { it.isFinite() && it > 0.0 }
        if (override != null) {
            return PriceResolution(override, "EV electricity assumption", null)
        }
        val tariff = CalcEngine.getEffectivePrice(
            SOURCE_ELECTRICITY,
            referenceDate.toString(),
            priceHistory,
        )?.takeIf { it.isFinite() && it > 0.0 }
        return if (tariff != null) {
            PriceResolution(tariff, "Effective electricity tariff", null)
        } else {
            PriceResolution(null, null, "an effective electricity tariff (or enter EV ₹/kWh)")
        }
    }

    fun resolvePetrolPrice(
        vehicle: Vehicle,
        priceHistory: List<PriceEntry>,
        referenceDate: LocalDate,
    ): PriceResolution {
        val override = vehicle.petrolPriceInr?.takeIf { it.isFinite() && it > 0.0 }
        if (override != null) {
            return PriceResolution(override, "Petrol price assumption", null)
        }
        val tariff = CalcEngine.getEffectivePrice(
            SOURCE_PETROL,
            referenceDate.toString(),
            priceHistory,
        )?.takeIf { it.isFinite() && it > 0.0 }
        return if (tariff != null) {
            PriceResolution(tariff, "Effective petrol tariff", null)
        } else {
            PriceResolution(null, null, "an effective petrol price (or enter ₹/L)")
        }
    }

    /**
     * Rooftop solar charging assumptions. Actual consumed energy is kept
     * separate from financial cost. Formula:
     *   Estimated Charging Cost =
     *       Grid-Supplied Energy × Grid Tariff + Solar Energy × Solar Cost
     *
     * When no solar generation/opportunity cost is configured, solar energy is
     * costed at ₹0 direct payment and explicitly labelled as such — never as
     * zero economic cost. Recorded usage rows are never modified.
     */
    fun solarEstimate(
        settings: SettingsEntity,
        priceHistory: List<PriceEntry>,
        referenceDate: LocalDate,
        energyKwh: Double? = null,
        electricityOverride: Double? = null,
    ): SolarEstimate {
        val tariff = settings.solarGridTariffInr?.takeIf { it.isFinite() && it > 0.0 }
            ?: electricityOverride?.takeIf { it.isFinite() && it > 0.0 }
            ?: CalcEngine.getEffectivePrice(
                SOURCE_ELECTRICITY,
                referenceDate.toString(),
                priceHistory,
            )?.takeIf { it.isFinite() && it > 0.0 }

        if (!settings.solarChargingEnabled) {
            val cost = if (energyKwh != null && tariff != null) energyKwh * tariff else null
            return SolarEstimate(
                enabled = false,
                primarilySolar = false,
                solarSharePercent = 0.0,
                gridSharePercent = 100.0,
                gridTariffInr = tariff,
                solarCostPerKwhInr = null,
                solarCostProvided = false,
                effectiveCostPerKwhInr = tariff,
                energyKwh = energyKwh,
                gridEnergyKwh = energyKwh,
                solarEnergyKwh = if (energyKwh != null) 0.0 else null,
                estimatedChargingCostInr = cost,
                zeroDirectSolarPayment = false,
                missingInputs = emptyList(),
                assumptions = emptyList(),
            )
        }

        val missing = mutableListOf<String>()
        val assumptions = mutableListOf<String>()
        val share = settings.solarSharePercent?.takeIf { it.isFinite() && it in 0.0..100.0 }
        if (share == null) {
            missing += "the solar share of home charging (%)"
        }
        val solarCostProvided = settings.solarCostPerKwhInr?.let { it.isFinite() && it >= 0.0 } == true
        val solarCost = settings.solarCostPerKwhInr?.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
        if (!solarCostProvided) {
            assumptions += "Solar generation/opportunity cost not configured: solar energy is costed at " +
                "₹0 direct payment. This is not zero economic cost."
        }
        val gridTariffForCalc = when {
            tariff != null -> tariff
            share == 100.0 -> 0.0
            else -> null
        }
        if (share != null && share < 100.0 && gridTariffForCalc == null) {
            missing += "the applicable grid electricity tariff"
        }
        if (share != null && share >= 100.0 && gridTariffForCalc == 0.0 && tariff == null) {
            assumptions += "No grid electricity is used; no grid tariff is required."
        }
        if (settings.solarPrimarilySolar) {
            assumptions += "Home charging is marked as primarily solar-powered; the configured solar share is still applied."
        }

        val effective = if (share != null && gridTariffForCalc != null) {
            val gridFraction = (100.0 - share) / 100.0
            val solarFraction = share / 100.0
            gridFraction * gridTariffForCalc + solarFraction * solarCost
        } else {
            null
        }
        val gridKwh = if (energyKwh != null && share != null) energyKwh * ((100.0 - share) / 100.0) else null
        val solarKwh = if (energyKwh != null && share != null) energyKwh * (share / 100.0) else null
        val cost = if (energyKwh != null && effective != null) {
            val g = gridKwh ?: 0.0
            val s = solarKwh ?: 0.0
            g * (gridTariffForCalc ?: 0.0) + s * solarCost
        } else {
            null
        }
        val zeroDirectSolar = share != null && share > 0.0 && solarCost == 0.0
        if (zeroDirectSolar) {
            assumptions += "Solar energy has ₹0 direct payment; generation or opportunity cost is not treated as zero economic cost."
        }

        return SolarEstimate(
            enabled = true,
            primarilySolar = settings.solarPrimarilySolar,
            solarSharePercent = share,
            gridSharePercent = share?.let { 100.0 - it },
            gridTariffInr = tariff,
            solarCostPerKwhInr = solarCost,
            solarCostProvided = solarCostProvided,
            effectiveCostPerKwhInr = effective,
            energyKwh = energyKwh,
            gridEnergyKwh = gridKwh,
            solarEnergyKwh = solarKwh,
            estimatedChargingCostInr = cost,
            zeroDirectSolarPayment = zeroDirectSolar,
            missingInputs = missing.distinct(),
            assumptions = assumptions.distinct(),
        )
    }

    private data class BatteryReplacement(
        val ownerSharePct: Double?,
        val costPerKm: Double?,
        val missing: List<String>,
        val assumptions: List<String>,
    )

    private fun batteryReplacementOwnerShare(
        vehicle: Vehicle,
        baseWearPerKm: Double,
    ): BatteryReplacement {
        if (!isBaas(vehicle)) {
            return BatteryReplacement(
                ownerSharePct = 100.0,
                costPerKm = baseWearPerKm,
                missing = emptyList(),
                assumptions = listOf(
                    "Conventional ownership: battery wear uses the existing wear allowance and is not added to the purchase price again.",
                ),
            )
        }
        val responsibility = vehicle.batteryReplacementResponsibility
            ?.takeIf { it in BATTERY_RESPONSIBILITIES }
        if (responsibility == null) {
            return BatteryReplacement(
                ownerSharePct = null,
                costPerKm = null,
                missing = listOf("battery replacement responsibility"),
                assumptions = emptyList(),
            )
        }
        val sharePct: Double? = when (responsibility) {
            BATTERY_RESPONSIBILITY_PROVIDER -> 0.0
            BATTERY_RESPONSIBILITY_OWNER -> 100.0
            BATTERY_RESPONSIBILITY_SHARED -> vehicle.batteryReplacementOwnerSharePct
                ?.takeIf { it.isFinite() && it in 0.0..100.0 }
            else -> null
        }
        if (sharePct == null) {
            return BatteryReplacement(
                ownerSharePct = null,
                costPerKm = null,
                missing = listOf("owner share of shared battery replacement (%)"),
                assumptions = emptyList(),
            )
        }
        val assumptions = when (responsibility) {
            BATTERY_RESPONSIBILITY_PROVIDER ->
                listOf("Battery replacement is the provider's responsibility; owner replacement cost is ₹0 and the rented battery purchase price is excluded.")
            BATTERY_RESPONSIBILITY_OWNER ->
                listOf("Owner is responsible for battery replacement; the existing battery wear allowance is applied to the owner.")
            else ->
                listOf("Shared battery replacement: owner pays ${"%.0f".format(java.util.Locale.US, sharePct)}% of the wear allowance.")
        }
        if (sharePct > 0.0 && baseWearPerKm <= 0.0) {
            return BatteryReplacement(
                ownerSharePct = sharePct,
                costPerKm = null,
                missing = listOf("a battery replacement/wear cost model (replacement rate, life or cycles)"),
                assumptions = assumptions,
            )
        }
        return BatteryReplacement(
            ownerSharePct = sharePct,
            costPerKm = baseWearPerKm * (sharePct / 100.0),
            missing = emptyList(),
            assumptions = assumptions,
        )
    }

    private data class Subscription(
        val monthly: Double?,
        val durationMonths: Double?,
        val total: Double?,
        val missing: List<String>,
        val assumptions: List<String>,
    )

    private fun subscriptionCost(vehicle: Vehicle, periodYears: Double): Subscription {
        if (!isBaas(vehicle)) {
            return Subscription(0.0, null, 0.0, emptyList(), emptyList())
        }
        val payment = vehicle.subscriptionPaymentInr?.takeIf { it.isFinite() && it > 0.0 }
        val perYear = paymentsPerYear(vehicle.subscriptionFrequency)
        val missing = mutableListOf<String>()
        val assumptions = mutableListOf<String>()
        if (payment == null) missing += "the subscription payment amount"
        if (perYear == null) missing += "the subscription payment frequency"
        val duration = vehicle.subscriptionDurationMonths
            ?.takeIf { it.isFinite() && it > 0.0 }
        val periodMonths = periodYears * 12.0
        if (duration == null) {
            assumptions += "Subscription duration not provided; assumed to run for the full " +
                "${"%.1f".format(java.util.Locale.US, periodYears)}-year comparison period."
        }
        if (payment == null || perYear == null) {
            return Subscription(null, duration ?: periodMonths, null, missing, assumptions)
        }
        val monthly = payment * perYear / 12.0
        val activeMonths = if (duration != null) minOf(periodMonths, duration) else periodMonths
        if (duration != null && duration < periodMonths) {
            assumptions += "Subscription ends after ${"%.0f".format(java.util.Locale.US, duration)} months; no subscription is charged afterwards."
        }
        val total = monthly * activeMonths
        return Subscription(monthly, duration ?: periodMonths, total, missing, assumptions)
    }

    /**
     * Ownership-aware payback. Conventional vehicles without new assumptions
     * delegate to the unchanged [CalcEngine.breakEvenPlan] formula. BaaS plans
     * exclude the rented battery purchase from upfront cost, include the
     * battery deposit and subscription in payback, and only charge battery
     * replacement to the owner when the agreement assigns it to them.
     */
    fun breakEvenPlan(
        vehicle: Vehicle,
        allTime: VehicleAllTimeStats?,
        priceHistory: List<PriceEntry>,
        referenceDate: LocalDate,
        settings: SettingsEntity = SettingsEntity(),
    ): BreakEvenResult {
        val elec = resolveElectricityPrice(vehicle, priceHistory, referenceDate)
        val petrol = resolvePetrolPrice(vehicle, priceHistory, referenceDate)
        val solar = if (settings.solarChargingEnabled) {
            solarEstimate(
                settings = settings,
                priceHistory = priceHistory,
                referenceDate = referenceDate,
                energyKwh = null,
                electricityOverride = vehicle.evElectricityPriceInr,
            )
        } else {
            null
        }

        if (!isBaas(vehicle)) {
            val effectiveElec = if (solar != null) {
                solar.effectiveCostPerKwhInr
            } else {
                elec.price
            }
            if (solar != null && solar.missingInputs.isNotEmpty()) {
                return BreakEvenResult.Insufficient(solar.missingInputs.map { "solar: $it" })
            }
            if (solar != null && (effectiveElec == null || effectiveElec <= 0.0)) {
                return BreakEvenResult.Insufficient(
                    listOf("a solar generation/opportunity cost (₹0 direct payment is not zero economic cost)"),
                )
            }
            val base = CalcEngine.breakEvenPlan(
                vehicle = vehicle,
                allTime = allTime,
                electricityPrice = effectiveElec,
                petrolPrice = petrol.price,
            )
            if (base !is BreakEvenResult.Plan) return base
            if (solar == null && elec.source == "Effective electricity tariff" &&
                petrol.source == "Effective petrol tariff"
            ) {
                // Legacy path: keep the conventional result identical.
                return base
            }
            val assumptions = buildList {
                if (vehicle.evElectricityPriceInr != null) add("EV electricity price uses the editable vehicle assumption.")
                if (vehicle.petrolPriceInr != null) add("Petrol price uses the editable vehicle assumption.")
                if (solar != null) {
                    addAll(solar.assumptions)
                    add("Solar/grid blended charging price: ₹${"%.2f".format(java.util.Locale.US, solar.effectiveCostPerKwhInr ?: 0.0)}/kWh.")
                }
            }
            return BreakEvenResult.Plan(
                base.plan.copy(
                    solarApplied = solar != null,
                    assumptions = assumptions,
                ),
            )
        }

        val missing = mutableListOf<String>()
        val assumptions = mutableListOf<String>()
        val vehicleCost = vehicle.acquisitionPriceInr?.takeIf { it.isFinite() && it > 0.0 }
        if (vehicleCost == null) missing += "the EV vehicle purchase price (excluding the rented battery)"
        val deposit = vehicle.batteryDepositInr?.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
        if (vehicle.batteryDepositInr == null) {
            assumptions += "No battery deposit entered; ₹0 deposit assumed."
        }
        val batteryPurchase = vehicle.batteryPurchasePriceInr?.takeIf { it.isFinite() && it >= 0.0 }
        if (batteryPurchase != null) {
            assumptions += "Rented battery purchase price ₹${"%.0f".format(java.util.Locale.US, batteryPurchase)} excluded from initial investment."
        }
        if (vehicle.comparablePetrolKmL == null || vehicle.comparablePetrolKmL <= 0.0) {
            missing += "the comparable petrol vehicle's km/L"
        }
        if (vehicle.batteryCapacity == null || vehicle.batteryCapacity <= 0.0) {
            missing += "the battery capacity"
        }
        val effectiveElec = if (solar != null) solar.effectiveCostPerKwhInr else elec.price
        if (solar != null && solar.missingInputs.isNotEmpty()) {
            missing += solar.missingInputs.map { "solar: $it" }
        } else if (effectiveElec == null || effectiveElec <= 0.0) {
            missing += elec.missingLabel ?: "an effective electricity price"
        }
        if (petrol.price == null || petrol.price <= 0.0) {
            missing += petrol.missingLabel ?: "an effective petrol price"
        }
        val dailyAverage = allTime?.actualDailyAvgKm?.takeIf { it.isFinite() && it > 0.0 }
        if (dailyAverage == null) {
            missing += "logged distance readings on at least two dates for the actual daily average"
        }
        val (periodYears, defaultPeriod) = ownershipPeriod(vehicle)
        if (defaultPeriod) assumptions += "Ownership period defaulted to 5 years."
        val subscription = subscriptionCost(vehicle, periodYears)
        missing += subscription.missing
        val baseWear = allTime?.batteryWearCostPerKm?.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
        val replacement = batteryReplacementOwnerShare(vehicle, baseWear)
        missing += replacement.missing
        assumptions += replacement.assumptions
        assumptions += subscription.assumptions

        val kmPerChargeUsed = allTime?.kmPerChargeUsed?.takeIf { it > 0.0 }
        val kmPerCharge = kmPerChargeUsed ?: vehicle.ratedKmPerCharge?.takeIf { it > 0.0 }
        if (kmPerCharge == null) {
            missing += "an efficiency figure (valid charge history or rated km per charge)"
        }
        if (missing.isNotEmpty()) {
            return BreakEvenResult.Insufficient(missing.distinct())
        }
        val efficiencyKmPerKwh = kmPerCharge!! / vehicle.batteryCapacity!!
        if (efficiencyKmPerKwh <= 0.0) {
            return BreakEvenResult.Insufficient(listOf("a positive efficiency figure"))
        }
        val dailyKm = dailyAverage!!
        val periodDistance = dailyKm * 365.0 * periodYears
        if (periodDistance <= 0.0) {
            return BreakEvenResult.Insufficient(listOf("a positive daily distance"))
        }
        val subscriptionPerKm = (subscription.total ?: 0.0) / periodDistance
        val replacementPerKm = replacement.costPerKm ?: 0.0
        if (vehicle.batteryDepositInr != null && vehicle.batteryDepositInr > 0.0) {
            assumptions += "Battery deposit included in upfront cost; no refund at the end of the period is assumed."
        }
        val electricityCostPerKm = effectiveElec!! / efficiencyKmPerKwh
        val evCostPerKm = electricityCostPerKm + replacementPerKm + subscriptionPerKm
        val petrolCostPerKm = petrol.price!! / vehicle.comparablePetrolKmL!!
        val savingsPerKm = petrolCostPerKm - evCostPerKm
        if (savingsPerKm <= 0.0) return BreakEvenResult.NotViable(evCostPerKm, petrolCostPerKm)
        val upfront = vehicleCost!! + deposit
        val bepDistanceKm = upfront / savingsPerKm
        val paybackDays = upfront / (savingsPerKm * dailyKm)
        val kmPerChargeUsedForBasis = kmPerChargeUsed
        val basis = kmPerChargeUsedForBasis
            ?.let { allTime?.kmPerChargeSource?.takeIf { s -> s.isNotBlank() } }
            ?: "Rated (no valid charge yet)"
        if (solar != null) {
            assumptions += solar.assumptions
            assumptions += "Solar/grid blended charging price used for the payback estimate."
        }
        if (subscription.monthly != null) {
            assumptions += "Subscription ₹${"%.2f".format(java.util.Locale.US, subscription.monthly!!)}/month included in running cost and payback."
        }
        return BreakEvenResult.Plan(
            BreakEvenPlan(
                evCostPerKm = evCostPerKm,
                petrolCostPerKm = petrolCostPerKm,
                savingsPerKm = savingsPerKm,
                evVehicleCost = upfront,
                bepDistanceKm = bepDistanceKm,
                paybackDays = paybackDays,
                actualDailyAvgKm = dailyKm,
                dailyDistanceKm = allTime?.actualDailyDistanceKm ?: 0.0,
                dailySpanDays = allTime?.actualDailySpanDays ?: 0L,
                electricityCostPerKm = electricityCostPerKm,
                evEfficiencyKmPerKwh = efficiencyKmPerKwh,
                evEfficiencyBasis = basis,
                electricityPrice = effectiveElec,
                petrolPrice = petrol.price,
                batteryWearPerKm = replacementPerKm,
                petrolKmL = vehicle.comparablePetrolKmL,
                ownershipModel = OWNERSHIP_BAAS,
                upfrontCostInr = upfront,
                subscriptionCostPerKm = subscriptionPerKm,
                batteryReplacementCostPerKm = replacementPerKm,
                solarApplied = solar != null,
                assumptions = assumptions.distinct(),
            ),
        )
    }

    /**
     * Full editable petrol comparison and EV ownership TCO over the selected
     * ownership period. Recorded actual expenses are reported separately from
     * estimated comparison assumptions.
     */
    fun savingsComparison(
        vehicle: Vehicle,
        allTime: VehicleAllTimeStats?,
        periodStats: PeriodStats?,
        priceHistory: List<PriceEntry>,
        settings: SettingsEntity,
        referenceDate: LocalDate,
        recordedPeriodLabel: String,
    ): SavingsComparison {
        val missing = mutableListOf<String>()
        val assumptions = mutableListOf<String>()
        val baas = isBaas(vehicle)
        val (periodYears, defaultPeriod) = ownershipPeriod(vehicle)
        if (defaultPeriod) {
            assumptions += "Ownership period not entered; defaulted to ${DEFAULT_OWNERSHIP_PERIOD_YEARS.toInt()} years (editable)."
        }

        // Distance over the ownership period.
        val actualDaily = allTime?.actualDailyAvgKm?.takeIf { it.isFinite() && it > 0.0 }
        val plannedDaily = vehicle.dailyKmPlan?.takeIf { it.isFinite() && it > 0.0 }
        val annualKm: Double?
        val distanceSource: String?
        when {
            actualDaily != null -> {
                annualKm = actualDaily * 365.0
                distanceSource = "Actual logged daily average ${"%.1f".format(java.util.Locale.US, actualDaily)} km/day"
            }
            plannedDaily != null -> {
                annualKm = plannedDaily * 365.0
                distanceSource = "Planned ${"%.1f".format(java.util.Locale.US, plannedDaily)} km/day"
                assumptions += "Distance uses the planned daily km because logged use is not sufficient yet."
            }
            else -> {
                annualKm = null
                distanceSource = null
                missing += "logged daily average distance or planned km/day"
            }
        }
        val distanceKm = annualKm?.let { it * periodYears }

        // EV efficiency and energy consumption (actual energy is preserved separately from cost).
        val capacity = vehicle.batteryCapacity?.takeIf { it.isFinite() && it > 0.0 }
        val kmPerChargeUsed = allTime?.kmPerChargeUsed?.takeIf { it > 0.0 }
        val kmPerCharge = kmPerChargeUsed ?: vehicle.ratedKmPerCharge?.takeIf { it > 0.0 }
        val efficiency: Double?
        val efficiencyBasis: String
        if (capacity != null && kmPerCharge != null) {
            efficiency = kmPerCharge / capacity
            efficiencyBasis = if (kmPerChargeUsed != null) {
                allTime?.kmPerChargeSource?.takeIf { it.isNotBlank() } ?: "Actual"
            } else {
                "Rated (no valid charge yet)"
            }
        } else {
            efficiency = null
            efficiencyBasis = "Unavailable"
            if (capacity == null) missing += "the battery capacity"
            if (kmPerCharge == null) missing += "rated km per charge or valid charge history"
        }
        val energyKwh = if (distanceKm != null && efficiency != null && efficiency > 0.0) {
            distanceKm / efficiency
        } else {
            null
        }

        // Prices.
        val petrolPriceRes = resolvePetrolPrice(vehicle, priceHistory, referenceDate)
        val gridPriceRes = resolveElectricityPrice(vehicle, priceHistory, referenceDate)
        val solar = solarEstimate(
            settings = settings,
            priceHistory = priceHistory,
            referenceDate = referenceDate,
            energyKwh = energyKwh,
            electricityOverride = vehicle.evElectricityPriceInr,
        )
        if (solar.enabled) {
            missing += solar.missingInputs
            assumptions += solar.assumptions
        } else if (gridPriceRes.price == null) {
            missing += gridPriceRes.missingLabel ?: "an effective electricity price"
        }
        val petrolPrice = petrolPriceRes.price
        if (petrolPrice == null) missing += petrolPriceRes.missingLabel ?: "an effective petrol price"
        val petrolKmL = vehicle.comparablePetrolKmL?.takeIf { it.isFinite() && it > 0.0 }
        if (petrolKmL == null) missing += "comparable petrol mileage (km/L)"

        // Upfront EV cost.
        val vehiclePrice = vehicle.acquisitionPriceInr?.takeIf { it.isFinite() && it > 0.0 }
        if (vehiclePrice == null) {
            missing += if (baas) "the EV vehicle purchase price (excluding the rented battery)"
            else "the EV vehicle purchase price"
        }
        val deposit = vehicle.batteryDepositInr?.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
        if (baas && vehicle.batteryDepositInr == null) {
            assumptions += "No battery deposit entered; ₹0 deposit assumed."
        }
        if (baas && deposit > 0.0) {
            assumptions += "Battery deposit is included in upfront cash outlay; no end-of-period refund is assumed."
        }
        val rentedBattery = vehicle.batteryPurchasePriceInr?.takeIf { it.isFinite() && it >= 0.0 }
        if (baas) {
            if (rentedBattery != null) {
                assumptions += "Rented battery purchase price ₹${"%.0f".format(java.util.Locale.US, rentedBattery)} is excluded from initial investment; subscription payments cover battery use."
            }
        } else if (rentedBattery != null) {
            assumptions += "Battery purchase price is not added separately for conventional ownership; the vehicle purchase price already includes the battery."
        }
        val upfront = if (vehiclePrice != null) vehiclePrice + (if (baas) deposit else 0.0) else null

        // Subscription costs (BaaS only).
        val subscription = subscriptionCost(vehicle, periodYears)
        missing += subscription.missing
        assumptions += subscription.assumptions

        // Battery replacement according to ownership agreement.
        val baseWearPerKm = allTime?.batteryWearCostPerKm
            ?.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
        val replacement = batteryReplacementOwnerShare(vehicle, baseWearPerKm)
        missing += replacement.missing
        assumptions += replacement.assumptions
        val batteryReplacementCost = if (distanceKm != null && replacement.costPerKm != null) {
            distanceKm * replacement.costPerKm
        } else {
            null
        }

        // Charging cost estimate (grid/solar split; energy stays above).
        val effectiveChargingPrice = if (solar.enabled) solar.effectiveCostPerKwhInr else gridPriceRes.price
        val chargingCost = when {
            energyKwh == null -> null
            solar.enabled -> solar.estimatedChargingCostInr
            effectiveChargingPrice != null -> energyKwh * effectiveChargingPrice
            else -> null
        }
        if (solar.enabled && !solar.solarCostProvided) {
            assumptions += "Solar cost is shown as ₹0 direct payment only; generation/opportunity cost is excluded."
        }
        if (vehicle.evElectricityPriceInr != null && !solar.enabled) {
            assumptions += "Grid electricity price uses the editable EV assumption."
        }
        if (vehicle.petrolPriceInr != null) {
            assumptions += "Petrol price uses the editable assumption."
        }
        if (vehicle.petrolReferencePriceInr == null) {
            missing += "the petrol reference vehicle purchase price"
        }

        // Maintenance and other recurring assumptions.
        val evAnnualMaintenance = vehicle.evAnnualMaintenanceInr?.takeIf { it.isFinite() && it >= 0.0 }
        if (evAnnualMaintenance == null) {
            assumptions += "EV annual maintenance not provided; ₹0 excluded from the estimate."
        }
        val petrolAnnualMaintenance = vehicle.petrolAnnualMaintenanceInr?.takeIf { it.isFinite() && it >= 0.0 }
        if (petrolAnnualMaintenance == null) {
            assumptions += "Petrol annual maintenance not provided; ₹0 excluded from the estimate."
        }
        val evOtherAnnual = vehicle.evOtherAnnualCostInr?.takeIf { it.isFinite() && it >= 0.0 }
        if (evOtherAnnual == null) {
            assumptions += "Other EV recurring costs not provided; ₹0 excluded from the estimate."
        }
        val evMaintenanceCost = (evAnnualMaintenance ?: 0.0) * periodYears
        val evOtherCost = (evOtherAnnual ?: 0.0) * periodYears
        val petrolMaintenanceCost = (petrolAnnualMaintenance ?: 0.0) * periodYears

        val recurringCost: Double? = if (
            chargingCost != null &&
            batteryReplacementCost != null &&
            subscription.total != null &&
            (distanceKm != null || (chargingCost == 0.0 && batteryReplacementCost == 0.0))
        ) {
            chargingCost + evMaintenanceCost + evOtherCost + batteryReplacementCost + subscription.total
        } else {
            null
        }
        val totalEv: Double? = if (upfront != null && recurringCost != null) {
            upfront + recurringCost
        } else {
            null
        }
        val evCostPerKm = if (totalEv != null && distanceKm != null && distanceKm > 0.0) {
            totalEv / distanceKm
        } else {
            null
        }

        val petrolFuelCost = if (distanceKm != null && petrolKmL != null && petrolPrice != null) {
            distanceKm / petrolKmL * petrolPrice
        } else {
            null
        }
        val petrolReference = vehicle.petrolReferencePriceInr?.takeIf { it.isFinite() && it > 0.0 }
        val petrolAlternative = if (petrolFuelCost != null && petrolReference != null) {
            petrolReference + petrolFuelCost + petrolMaintenanceCost
        } else {
            null
        }
        val purchaseDifference = if (upfront != null && petrolReference != null) {
            upfront - petrolReference
        } else {
            null
        }
        val operatingSavings = if (
            petrolFuelCost != null &&
            recurringCost != null &&
            chargingCost != null &&
            batteryReplacementCost != null &&
            subscription.total != null
        ) {
            (petrolFuelCost + petrolMaintenanceCost) - recurringCost
        } else {
            null
        }
        val totalSavings = if (petrolAlternative != null && totalEv != null) {
            petrolAlternative - totalEv
        } else {
            null
        }

        val recordedEnergy = periodStats?.energySpend ?: 0.0
        val recordedMaintenance = periodStats?.maintenanceSpend ?: 0.0
        val recordedOperating = if (periodStats != null) recordedEnergy + recordedMaintenance else null

        return SavingsComparison(
            vehicleId = vehicle.id,
            vehicleName = vehicle.name,
            ownershipModel = if (baas) OWNERSHIP_BAAS else OWNERSHIP_CONVENTIONAL,
            ownershipModelLabel = if (baas) "BaaS / battery subscription" else "Conventional EV",
            periodYears = periodYears,
            usedDefaultPeriod = defaultPeriod,
            distanceKm = distanceKm,
            distanceSource = distanceSource,
            evEfficiencyKmPerKwh = efficiency,
            evEfficiencyBasis = efficiencyBasis,
            energyKwh = energyKwh,
            gridEnergyKwh = if (solar.enabled) solar.gridEnergyKwh else energyKwh,
            solarEnergyKwh = if (solar.enabled) solar.solarEnergyKwh else 0.0,
            evElectricityPricePerKwh = effectiveChargingPrice,
            electricityPriceSource = when {
                solar.enabled -> "Solar/grid blend"
                gridPriceRes.source != null -> gridPriceRes.source
                else -> null
            },
            petrolPricePerLitre = petrolPrice,
            petrolPriceSource = petrolPriceRes.source,
            petrolKmL = petrolKmL,
            evUpfrontCostInr = upfront,
            evVehiclePurchasePriceInr = vehiclePrice,
            batteryDepositInr = if (baas) deposit else 0.0,
            rentedBatteryPurchasePriceInr = if (baas) rentedBattery else null,
            rentedBatteryExcluded = baas && rentedBattery != null,
            subscriptionMonthlyInr = if (baas) subscription.monthly else 0.0,
            subscriptionDurationMonths = if (baas) subscription.durationMonths else null,
            subscriptionTotalInr = if (baas) subscription.total else 0.0,
            batteryReplacementResponsibility = if (baas) vehicle.batteryReplacementResponsibility else null,
            batteryReplacementOwnerSharePct = replacement.ownerSharePct,
            batteryReplacementOwnerCostInr = batteryReplacementCost,
            evChargingCostInr = chargingCost,
            evMaintenanceCostInr = evMaintenanceCost,
            evOtherCostInr = evOtherCost,
            evRecurringCostInr = recurringCost,
            evTotalOwnershipCostInr = totalEv,
            evCostPerKmInr = evCostPerKm,
            petrolReferencePriceInr = petrolReference,
            petrolFuelCostInr = petrolFuelCost,
            petrolMaintenanceCostInr = petrolMaintenanceCostOrNull(petrolAnnualMaintenance, periodYears),
            petrolAlternativeCostInr = petrolAlternative,
            purchaseCostDifferenceInr = purchaseDifference,
            operatingSavingsInr = operatingSavings,
            estimatedTotalSavingsInr = totalSavings,
            recordedPeriodLabel = recordedPeriodLabel,
            recordedDistanceKm = periodStats?.mileageDistance ?: 0.0,
            recordedEvEnergySpendInr = recordedEnergy,
            recordedEvMaintenanceSpendInr = recordedMaintenance,
            recordedEvOperatingExpenseInr = recordedOperating,
            solarEnabled = solar.enabled,
            solarPrimarilySolar = settings.solarPrimarilySolar,
            solarSharePercent = if (solar.enabled) solar.solarSharePercent else null,
            solarCostProvided = solar.solarCostProvided,
            solarZeroDirectPayment = solar.zeroDirectSolarPayment,
            effectiveChargingPricePerKwh = effectiveChargingPrice,
            missingInputs = missing.distinct(),
            assumptions = assumptions.distinct(),
        )
    }

    private fun petrolMaintenanceCostOrNull(
        annual: Double?,
        periodYears: Double,
    ): Double? = if (annual != null) annual * periodYears else null
}
