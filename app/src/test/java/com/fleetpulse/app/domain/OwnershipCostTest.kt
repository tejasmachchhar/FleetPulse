package com.fleetpulse.app.domain

import com.fleetpulse.app.data.db.BATTERY_RESPONSIBILITY_OWNER
import com.fleetpulse.app.data.db.BATTERY_RESPONSIBILITY_PROVIDER
import com.fleetpulse.app.data.db.BATTERY_RESPONSIBILITY_SHARED
import com.fleetpulse.app.data.db.OWNERSHIP_BAAS
import com.fleetpulse.app.data.db.OWNERSHIP_CONVENTIONAL
import com.fleetpulse.app.data.db.PriceEntry
import com.fleetpulse.app.data.db.SOURCE_ELECTRICITY
import com.fleetpulse.app.data.db.SOURCE_PETROL
import com.fleetpulse.app.data.db.SUBSCRIPTION_MONTHLY
import com.fleetpulse.app.data.db.SUBSCRIPTION_QUARTERLY
import com.fleetpulse.app.data.db.SettingsEntity
import com.fleetpulse.app.data.db.Vehicle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class OwnershipCostTest {

    private val refDate = LocalDate.of(2026, 11, 20)
    private val prices = listOf(
        PriceEntry("e", SOURCE_ELECTRICITY, "2026-01-01", 10.0),
        PriceEntry("p", SOURCE_PETROL, "2026-01-01", 100.0),
    )

    private fun ev(
        vehicleCost: Double? = 120_000.0,
        kmL: Double? = 40.0,
        capacity: Double? = 4.0,
        rated: Double? = 100.0,
        periodYears: Double? = 5.0,
        petrolReference: Double? = 100_000.0,
        evMaintenance: Double? = 2_000.0,
        petrolMaintenance: Double? = 3_000.0,
        otherAnnual: Double? = 500.0,
    ) = Vehicle(
        id = "v1",
        name = "Test EV",
        type = "Electric Bike",
        energySource = SOURCE_ELECTRICITY,
        batteryCapacity = capacity,
        ratedKmPerCharge = rated,
        dailyKmPlan = 20.0,
        acquisitionPriceInr = vehicleCost,
        comparablePetrolKmL = kmL,
        ownershipModel = OWNERSHIP_CONVENTIONAL,
        petrolReferencePriceInr = petrolReference,
        ownershipPeriodYears = periodYears,
        evAnnualMaintenanceInr = evMaintenance,
        petrolAnnualMaintenanceInr = petrolMaintenance,
        evOtherAnnualCostInr = otherAnnual,
    )

    private fun baas(
        vehicleCost: Double? = 80_000.0,
        batteryPurchase: Double? = 60_000.0,
        deposit: Double? = 5_000.0,
        payment: Double? = 500.0,
        frequency: String? = SUBSCRIPTION_MONTHLY,
        durationMonths: Double? = 60.0,
        responsibility: String? = BATTERY_RESPONSIBILITY_PROVIDER,
        ownerSharePct: Double? = null,
    ) = ev(vehicleCost = vehicleCost).copy(
        ownershipModel = OWNERSHIP_BAAS,
        batteryPurchasePriceInr = batteryPurchase,
        batteryDepositInr = deposit,
        subscriptionPaymentInr = payment,
        subscriptionFrequency = frequency,
        subscriptionDurationMonths = durationMonths,
        batteryReplacementResponsibility = responsibility,
        batteryReplacementOwnerSharePct = ownerSharePct,
    )

    private fun allTime(
        vehicle: Vehicle,
        wear: Double = 0.5,
        kmPerChargeUsed: Double = 0.0,
        actualDailyAvgKm: Double? = 20.0,
    ) = VehicleAllTimeStats(
        vehicle = vehicle,
        currentOdometer = 0.0,
        validStretchesCount = 0,
        latestValidMileage = null,
        latestValidEfficiency = null,
        latestValidBasis = null,
        avgLast5Mileage = null,
        last5Count = 0,
        allTimeAvgKmPerCharge = null,
        batteryPrice = 0.0,
        kmPerChargeUsed = kmPerChargeUsed,
        kmPerChargeSource = if (kmPerChargeUsed > 0) "Actual" else "",
        maxRunningCapacityKm = 0.0,
        distanceOverBatteryLifeKm = 0.0,
        distanceConsideredKm = 0.0,
        batteryWearCostPerKm = wear,
        actualDailyAvgKm = actualDailyAvgKm,
        actualDailyDistanceKm = 200.0,
        actualDailySpanDays = 10,
    )

    private fun periodStats(vehicle: Vehicle) = PeriodStats(
        vehicle = vehicle,
        entriesCount = 3,
        distance = 800.0,
        mileageDistance = 800.0,
        energyAdded = 32.0,
        measuredEnergy = 32.0,
        estimatedEnergy = 0.0,
        energySpend = 1_234.0,
        avgPricePaid = 38.5625,
        verifiedDistance = 800.0,
        verifiedEnergy = 32.0,
        verifiedEnergyCost = 1_234.0,
        verifiedEfficiency = 25.0,
        avgConsumptionPer100Km = 4.0,
        shareMeasuredVerifiedKm = 1.0,
        measuredOnlyEfficiency = 25.0,
        estimatedOnlyEfficiency = null,
        bestEfficiency = 25.0,
        worstEfficiency = 25.0,
        latestStretchEff = 25.0,
        provisionalEfficiency = null,
        efficiencyUsed = 25.0,
        efficiencyBasis = "Measured",
        simpleEnergyCostPerKm = 1.5425,
        verifiedEnergyCostPerKm = 1.5425,
        energyCostPerKmUsed = 1.5425,
        energyCostBasis = "Measured",
        batteryWearCostPerKm = 0.5,
        batteryWearInPeriod = 400.0,
        runningCostPerKm = 2.0425,
        totalRunningCost = 1_634.0,
        maintenanceSpend = 500.0,
        maintenanceCostPerKm = 0.625,
        allInCostPerKm = 2.6675,
    )

    @Test
    fun `conventional savings comparison calculates TCO petrol alternative and purchase difference`() {
        val vehicle = ev()
        val result = OwnershipCost.savingsComparison(
            vehicle = vehicle,
            allTime = allTime(vehicle, wear = 0.5),
            periodStats = periodStats(vehicle),
            priceHistory = prices,
            settings = SettingsEntity(),
            referenceDate = refDate,
            recordedPeriodLabel = "All recorded data",
        )

        assertFalse(result.isIncomplete)
        assertEquals(OWNERSHIP_CONVENTIONAL, result.ownershipModel)
        assertEquals(5.0, result.periodYears, 0.0)
        assertFalse(result.usedDefaultPeriod)
        // 20 km/day × 365 × 5 = 36,500 km; 100 km / 4 kWh = 25 km/kWh.
        assertEquals(36_500.0, result.distanceKm!!, 1e-9)
        assertEquals(25.0, result.evEfficiencyKmPerKwh!!, 1e-9)
        assertEquals(1_460.0, result.energyKwh!!, 1e-9)
        assertEquals(14_600.0, result.evChargingCostInr!!, 1e-9)
        assertEquals(18_250.0, result.batteryReplacementOwnerCostInr!!, 1e-9)
        assertEquals(120_000.0, result.evUpfrontCostInr!!, 1e-9)
        // 14,600 charging + 10,000 EV maintenance + 2,500 other + 18,250 battery wear.
        assertEquals(45_350.0, result.evRecurringCostInr!!, 1e-9)
        assertEquals(165_350.0, result.evTotalOwnershipCostInr!!, 1e-9)
        // Petrol: 36,500 / 40 × 100 = 91,250 fuel + 15,000 maintenance + 100,000 purchase.
        assertEquals(91_250.0, result.petrolFuelCostInr!!, 1e-9)
        assertEquals(15_000.0, result.petrolMaintenanceCostInr!!, 1e-9)
        assertEquals(206_250.0, result.petrolAlternativeCostInr!!, 1e-9)
        assertEquals(20_000.0, result.purchaseCostDifferenceInr!!, 1e-9)
        assertEquals(60_900.0, result.operatingSavingsInr!!, 1e-9)
        assertEquals(40_900.0, result.estimatedTotalSavingsInr!!, 1e-9)

        // Recorded expenses remain separate actuals.
        assertEquals(1_234.0, result.recordedEvEnergySpendInr, 1e-9)
        assertEquals(500.0, result.recordedEvMaintenanceSpendInr, 1e-9)
        assertEquals(1_734.0, result.recordedEvOperatingExpenseInr!!, 1e-9)
        assertEquals(800.0, result.recordedDistanceKm, 1e-9)
        assertEquals("All recorded data", result.recordedPeriodLabel)
    }

    @Test
    fun `baas excludes rented battery purchase from upfront cost and includes deposit and subscription`() {
        val vehicle = baas()
        val result = OwnershipCost.savingsComparison(
            vehicle = vehicle,
            allTime = allTime(vehicle, wear = 1.0),
            periodStats = periodStats(vehicle),
            priceHistory = prices,
            settings = SettingsEntity(),
            referenceDate = refDate,
            recordedPeriodLabel = "All recorded data",
        )

        assertFalse(result.isIncomplete)
        assertEquals(OWNERSHIP_BAAS, result.ownershipModel)
        // Vehicle 80,000 + deposit 5,000; admitted battery purchase 60,000 excluded.
        assertEquals(85_000.0, result.evUpfrontCostInr!!, 1e-9)
        assertEquals(5_000.0, result.batteryDepositInr, 1e-9)
        assertEquals(60_000.0, result.rentedBatteryPurchasePriceInr!!, 1e-9)
        assertTrue(result.rentedBatteryExcluded)
        // 500 × 60 months = 30,000 subscription; provider owns replacement.
        assertEquals(30_000.0, result.subscriptionTotalInr!!, 1e-9)
        assertEquals(0.0, result.batteryReplacementOwnerCostInr!!, 1e-9)
        // 14,600 charging + 10,000 maintenance + 2,500 other + 0 replacement + 30,000 subscription.
        assertEquals(57_100.0, result.evRecurringCostInr!!, 1e-9)
        assertEquals(142_100.0, result.evTotalOwnershipCostInr!!, 1e-9)
        assertEquals(206_250.0, result.petrolAlternativeCostInr!!, 1e-9)
        assertEquals(64_150.0, result.estimatedTotalSavingsInr!!, 1e-9)
        assertTrue(result.assumptions.any { it.contains("excluded from initial investment") })
    }

    @Test
    fun `baas rented battery purchase price never changes upfront cost or payback`() {
        val withBatteryPrice = baas(batteryPurchase = 60_000.0)
        val withoutBatteryPrice = baas(batteryPurchase = 0.0)
        val a = OwnershipCost.savingsComparison(
            withBatteryPrice,
            allTime(withBatteryPrice),
            periodStats(withBatteryPrice),
            prices,
            SettingsEntity(),
            refDate,
            "All",
        )
        val b = OwnershipCost.savingsComparison(
            withoutBatteryPrice,
            allTime(withoutBatteryPrice),
            periodStats(withoutBatteryPrice),
            prices,
            SettingsEntity(),
            refDate,
            "All",
        )
        assertEquals(a.evUpfrontCostInr!!, b.evUpfrontCostInr!!, 1e-9)
        assertEquals(a.evTotalOwnershipCostInr!!, b.evTotalOwnershipCostInr!!, 1e-9)
        assertEquals(a.estimatedTotalSavingsInr!!, b.estimatedTotalSavingsInr!!, 1e-9)

        val planA = OwnershipCost.breakEvenPlan(withBatteryPrice, allTime(withBatteryPrice, wear = 0.5), prices, refDate)
        val planB = OwnershipCost.breakEvenPlan(withoutBatteryPrice, allTime(withoutBatteryPrice, wear = 0.5), prices, refDate)
        assertTrue(planA is BreakEvenResult.Plan)
        assertTrue(planB is BreakEvenResult.Plan)
        assertEquals((planA as BreakEvenResult.Plan).plan.evVehicleCost, (planB as BreakEvenResult.Plan).plan.evVehicleCost, 1e-9)
        assertEquals(planA.plan.paybackDays, planB.plan.paybackDays, 1e-9)
    }

    @Test
    fun `baas subscription frequency conversion and duration cap`() {
        val vehicle = baas(
            payment = 1_500.0,
            frequency = SUBSCRIPTION_QUARTERLY,
            durationMonths = 24.0,
            responsibility = BATTERY_RESPONSIBILITY_PROVIDER,
        )
        val result = OwnershipCost.savingsComparison(
            vehicle,
            allTime(vehicle),
            periodStats(vehicle),
            prices,
            SettingsEntity(),
            refDate,
            "All",
        )
        // 1,500 quarterly = 500/month = 6,000/year. Duration 24 months caps at ₹12,000 over 5 years.
        assertEquals(500.0, result.subscriptionMonthlyInr!!, 1e-9)
        assertEquals(24.0, result.subscriptionDurationMonths!!, 1e-9)
        assertEquals(12_000.0, result.subscriptionTotalInr!!, 1e-9)
        assertTrue(result.assumptions.any { it.contains("Subscription ends after 24 months") })
    }

    @Test
    fun `baas missing subscription duration is estimated over the full period and labelled`() {
        val vehicle = baas(durationMonths = null)
        val result = OwnershipCost.savingsComparison(
            vehicle,
            allTime(vehicle),
            periodStats(vehicle),
            prices,
            SettingsEntity(),
            refDate,
            "All",
        )
        assertEquals(30_000.0, result.subscriptionTotalInr!!, 1e-9)
        assertTrue(result.assumptions.any { it.contains("Subscription duration not provided") })
        assertFalse(result.isIncomplete)
    }

    @Test
    fun `baas replacement responsibility applies owner provider and shared shares`() {
        val baseWear = 1.0
        fun replacementFor(responsibility: String, share: Double? = null): Double {
            val vehicle = baas(responsibility = responsibility, ownerSharePct = share)
            val result = OwnershipCost.savingsComparison(
                vehicle,
                allTime(vehicle, wear = baseWear),
                periodStats(vehicle),
                prices,
                SettingsEntity(),
                refDate,
                "All",
            )
            assertFalse(result.isIncomplete)
            return result.batteryReplacementOwnerCostInr!!
        }
        assertEquals(0.0, replacementFor(BATTERY_RESPONSIBILITY_PROVIDER), 1e-9)
        assertEquals(36_500.0, replacementFor(BATTERY_RESPONSIBILITY_OWNER), 1e-9)
        assertEquals(18_250.0, replacementFor(BATTERY_RESPONSIBILITY_SHARED, 50.0), 1e-9)
    }

    @Test
    fun `baas missing inputs are labelled incomplete rather than guessed`() {
        val vehicle = ev().copy(
            ownershipModel = OWNERSHIP_BAAS,
            subscriptionPaymentInr = null,
            subscriptionFrequency = null,
            subscriptionDurationMonths = null,
            batteryReplacementResponsibility = null,
        )
        val result = OwnershipCost.savingsComparison(
            vehicle,
            allTime(vehicle),
            periodStats(vehicle),
            prices,
            SettingsEntity(),
            refDate,
            "All",
        )
        assertTrue(result.isIncomplete)
        assertEquals("Incomplete estimate", result.statusLabel)
        assertTrue(result.missingInputs.any { it.contains("subscription payment amount") })
        assertTrue(result.missingInputs.any { it.contains("subscription payment frequency") })
        assertTrue(result.missingInputs.any { it.contains("battery replacement responsibility") })
        assertNull(result.evRecurringCostInr)
        assertNull(result.estimatedTotalSavingsInr)
    }

    @Test
    fun `missing explicit assumptions are named and default period is visibly labelled`() {
        val vehicle = ev(periodYears = null, petrolReference = null)
        val result = OwnershipCost.savingsComparison(
            vehicle,
            allTime(vehicle),
            periodStats(vehicle),
            prices,
            SettingsEntity(),
            refDate,
            "All",
        )
        assertTrue(result.isIncomplete)
        assertEquals(5.0, result.periodYears, 0.0)
        assertTrue(result.usedDefaultPeriod)
        assertTrue(result.assumptions.any { it.contains("defaulted to 5 years") })
        assertTrue(result.missingInputs.any { it.contains("petrol reference vehicle purchase price") })
        assertNull(result.estimatedTotalSavingsInr)
    }

    @Test
    fun `editable assumptions recalculate totals when changed`() {
        val baseVehicle = ev()
        val base = OwnershipCost.savingsComparison(
            baseVehicle,
            allTime(baseVehicle),
            periodStats(baseVehicle),
            prices,
            SettingsEntity(),
            refDate,
            "All",
        )
        val changedVehicle = baseVehicle.copy(
            ownershipPeriodYears = 3.0,
            evElectricityPriceInr = 15.0,
            petrolPriceInr = 120.0,
            petrolReferencePriceInr = 90_000.0,
            evAnnualMaintenanceInr = 4_000.0,
            petrolAnnualMaintenanceInr = 5_000.0,
            evOtherAnnualCostInr = 1_000.0,
        )
        val changed = OwnershipCost.savingsComparison(
            changedVehicle,
            allTime(changedVehicle),
            periodStats(changedVehicle),
            prices,
            SettingsEntity(),
            refDate,
            "All",
        )
        assertEquals(3.0, changed.periodYears, 0.0)
        assertEquals(21_900.0, changed.distanceKm!!, 1e-9)
        // 21,900 / 25 = 876 kWh × ₹15 = 13,140.
        assertEquals(13_140.0, changed.evChargingCostInr!!, 1e-9)
        // Petrol: 21,900 / 40 × 120 = 65,700 fuel.
        assertEquals(65_700.0, changed.petrolFuelCostInr!!, 1e-9)
        assertEquals(90_000.0, changed.petrolReferencePriceInr!!, 1e-9)
        assertTrue(changed.assumptions.any { it.contains("editable EV assumption") })
        assertTrue(changed.assumptions.any { it.contains("Petrol price uses the editable assumption") })
        assertTrue(base.estimatedTotalSavingsInr != changed.estimatedTotalSavingsInr)
    }

    @Test
    fun `solar estimate splits grid and solar energy without double counting`() {
        val settings = SettingsEntity(
            solarChargingEnabled = true,
            solarPrimarilySolar = true,
            solarSharePercent = 40.0,
            solarGridTariffInr = 10.0,
            solarCostPerKwhInr = 2.0,
        )
        val solar = OwnershipCost.solarEstimate(
            settings = settings,
            priceHistory = prices,
            referenceDate = refDate,
            energyKwh = 1_000.0,
        )
        assertTrue(solar.enabled)
        assertTrue(solar.primarilySolar)
        assertEquals(1_000.0, solar.energyKwh!!, 1e-9)
        assertEquals(600.0, solar.gridEnergyKwh!!, 1e-9)
        assertEquals(400.0, solar.solarEnergyKwh!!, 1e-9)
        assertEquals(6.8, solar.effectiveCostPerKwhInr!!, 1e-9)
        // 600 grid kWh × 10 + 400 solar kWh × 2 = 6,800.
        assertEquals(6_800.0, solar.estimatedChargingCostInr!!, 1e-9)
        assertFalse(solar.zeroDirectSolarPayment)
        assertTrue(solar.missingInputs.isEmpty())
    }

    @Test
    fun `solar without configured cost is zero direct payment not zero economic cost`() {
        val settings = SettingsEntity(
            solarChargingEnabled = true,
            solarSharePercent = 50.0,
            solarGridTariffInr = 10.0,
            solarCostPerKwhInr = null,
        )
        val solar = OwnershipCost.solarEstimate(
            settings = settings,
            priceHistory = prices,
            referenceDate = refDate,
            energyKwh = 1_000.0,
        )
        assertEquals(500.0, solar.gridEnergyKwh!!, 1e-9)
        assertEquals(500.0, solar.solarEnergyKwh!!, 1e-9)
        // 500 grid kWh × 10 + 500 solar kWh × 0 direct payment = 5,000.
        assertEquals(5_000.0, solar.estimatedChargingCostInr!!, 1e-9)
        assertTrue(solar.zeroDirectSolarPayment)
        assertFalse(solar.solarCostProvided)
        assertTrue(solar.assumptions.any { it.contains("not zero economic cost") || it.contains("not treated as zero economic cost") })
    }

    @Test
    fun `solar settings feed charging cost and preserve recorded expenses and energy`() {
        val vehicle = ev()
        val settings = SettingsEntity(
            solarChargingEnabled = true,
            solarSharePercent = 40.0,
            solarGridTariffInr = 10.0,
            solarCostPerKwhInr = 2.0,
        )
        val result = OwnershipCost.savingsComparison(
            vehicle,
            allTime(vehicle),
            periodStats(vehicle),
            prices,
            settings,
            refDate,
            "All",
        )
        assertFalse(result.isIncomplete)
        assertTrue(result.solarEnabled)
        assertEquals(1_460.0, result.energyKwh!!, 1e-9)
        assertEquals(876.0, result.gridEnergyKwh!!, 1e-9)
        assertEquals(584.0, result.solarEnergyKwh!!, 1e-9)
        // 876 × 10 + 584 × 2 = 9,928.
        assertEquals(9_928.0, result.evChargingCostInr!!, 1e-9)
        assertEquals(6.8, result.evElectricityPricePerKwh!!, 1e-9)
        // Recorded charging spend is untouched and reported separately.
        assertEquals(1_234.0, result.recordedEvEnergySpendInr, 1e-9)
        assertEquals(1_734.0, result.recordedEvOperatingExpenseInr!!, 1e-9)
        assertEquals("All", result.recordedPeriodLabel)
        // Maintenance and battery wear remain in the total.
        assertEquals(10_000.0, result.evMaintenanceCostInr, 1e-9)
        assertEquals(18_250.0, result.batteryReplacementOwnerCostInr!!, 1e-9)
    }

    @Test
    fun `solar missing share is incomplete and all-solar without cost cannot produce a free-charging payback`() {
        val missingShare = SettingsEntity(solarChargingEnabled = true)
        val solar = OwnershipCost.solarEstimate(missingShare, prices, refDate, energyKwh = 500.0)
        assertTrue(solar.missingInputs.any { it.contains("solar share") })
        assertNull(solar.estimatedChargingCostInr)

        val freeSolarSettings = SettingsEntity(
            solarChargingEnabled = true,
            solarSharePercent = 100.0,
            solarCostPerKwhInr = null,
        )
        val plan = OwnershipCost.breakEvenPlan(
            vehicle = ev(),
            allTime = allTime(ev()),
            priceHistory = prices,
            referenceDate = refDate,
            settings = freeSolarSettings,
        )
        assertTrue(plan is BreakEvenResult.Insufficient)
        assertTrue(
            (plan as BreakEvenResult.Insufficient).missing.any {
                it.contains("solar generation/opportunity cost")
            },
        )
    }

    @Test
    fun `conventional legacy break even plan remains identical when no new assumptions are set`() {
        val vehicle = ev()
        val stats = allTime(vehicle, wear = 0.10)
        val legacy = CalcEngine.breakEvenPlan(
            vehicle = vehicle,
            allTime = stats,
            priceHistory = prices,
            referenceDate = refDate,
        )
        val ownership = OwnershipCost.breakEvenPlan(
            vehicle = vehicle,
            allTime = stats,
            priceHistory = prices,
            referenceDate = refDate,
            settings = SettingsEntity(),
        )
        assertTrue(legacy is BreakEvenResult.Plan)
        assertTrue(ownership is BreakEvenResult.Plan)
        assertEquals(legacy, ownership)
        assertEquals(OWNERSHIP_CONVENTIONAL, (ownership as BreakEvenResult.Plan).plan.ownershipModel)
    }

    @Test
    fun `baas break even includes subscription and deposit but excludes rented battery cost`() {
        val vehicle = baas(
            payment = 500.0,
            frequency = SUBSCRIPTION_MONTHLY,
            durationMonths = 60.0,
            responsibility = BATTERY_RESPONSIBILITY_PROVIDER,
        )
        val stats = allTime(vehicle, wear = 0.5)
        val result = OwnershipCost.breakEvenPlan(
            vehicle = vehicle,
            allTime = stats,
            priceHistory = prices,
            referenceDate = refDate,
            settings = SettingsEntity(),
        )
        assertTrue(result is BreakEvenResult.Plan)
        val plan = (result as BreakEvenResult.Plan).plan
        // Period distance 20 × 365 × 5 = 36,500 km; subscription ₹30,000 over period.
        val subscriptionPerKm = 30_000.0 / 36_500.0
        assertEquals(OWNERSHIP_BAAS, plan.ownershipModel)
        assertEquals(85_000.0, plan.evVehicleCost, 1e-9)
        assertEquals(85_000.0, plan.upfrontCostInr, 1e-9)
        assertEquals(0.40, plan.electricityCostPerKm, 1e-9)
        assertEquals(0.0, plan.batteryWearPerKm, 1e-9)
        assertEquals(subscriptionPerKm, plan.subscriptionCostPerKm, 1e-9)
        assertEquals(0.40 + subscriptionPerKm, plan.evCostPerKm, 1e-9)
        assertEquals(2.50, plan.petrolCostPerKm, 1e-9)
        val expectedSavings = 2.50 - (0.40 + subscriptionPerKm)
        assertEquals(expectedSavings, plan.savingsPerKm, 1e-9)
        assertEquals(85_000.0 / expectedSavings, plan.bepDistanceKm, 1e-6)
        assertEquals(85_000.0 / (expectedSavings * 20.0), plan.paybackDays, 1e-6)
        assertTrue(plan.assumptions.any { it.contains("excluded from initial investment") })
        assertTrue(plan.assumptions.any { it.contains("Provider") || it.contains("provider") })
    }

    @Test
    fun `baas owner replacement and shared replacement are priced per kilometre`() {
        fun planFor(responsibility: String, share: Double? = null): BreakEvenPlan {
            val vehicle = baas(responsibility = responsibility, ownerSharePct = share)
            val result = OwnershipCost.breakEvenPlan(
                vehicle = vehicle,
                allTime = allTime(vehicle, wear = 0.8),
                priceHistory = prices,
                referenceDate = refDate,
            )
            assertTrue(result is BreakEvenResult.Plan)
            return (result as BreakEvenResult.Plan).plan
        }
        assertEquals(0.0, planFor(BATTERY_RESPONSIBILITY_PROVIDER).batteryWearPerKm, 1e-9)
        assertEquals(0.8, planFor(BATTERY_RESPONSIBILITY_OWNER).batteryWearPerKm, 1e-9)
        assertEquals(0.4, planFor(BATTERY_RESPONSIBILITY_SHARED, 50.0).batteryWearPerKm, 1e-9)
    }

    @Test
    fun `conventional with solar uses blended charging price in payback`() {
        val vehicle = ev()
        val stats = allTime(vehicle, wear = 0.10)
        val settings = SettingsEntity(
            solarChargingEnabled = true,
            solarSharePercent = 50.0,
            solarGridTariffInr = 10.0,
            solarCostPerKwhInr = 2.0,
        )
        val result = OwnershipCost.breakEvenPlan(
            vehicle = vehicle,
            allTime = stats,
            priceHistory = prices,
            referenceDate = refDate,
            settings = settings,
        )
        assertTrue(result is BreakEvenResult.Plan)
        val plan = (result as BreakEvenResult.Plan).plan
        // Effective ₹6/kWh / 25 km/kWh = ₹0.24 + ₹0.10 wear = ₹0.34/km.
        assertEquals(6.0, plan.electricityPrice, 1e-9)
        assertEquals(0.24, plan.electricityCostPerKm, 1e-9)
        assertEquals(0.34, plan.evCostPerKm, 1e-9)
        assertTrue(plan.solarApplied)
        assertTrue(plan.assumptions.any { it.contains("Solar") || it.contains("solar") })
    }

    @Test
    fun `baas missing responsibility or owner share is reported`() {
        val noResponsibility = baas(responsibility = null)
        val r1 = OwnershipCost.breakEvenPlan(noResponsibility, allTime(noResponsibility), prices, refDate)
        assertTrue(r1 is BreakEvenResult.Insufficient)
        assertTrue((r1 as BreakEvenResult.Insufficient).missing.any { it.contains("battery replacement responsibility") })

        val sharedNoPct = baas(
            responsibility = BATTERY_RESPONSIBILITY_SHARED,
            ownerSharePct = null,
        )
        val r2 = OwnershipCost.breakEvenPlan(sharedNoPct, allTime(sharedNoPct), prices, refDate)
        assertTrue(r2 is BreakEvenResult.Insufficient)
        assertTrue((r2 as BreakEvenResult.Insufficient).missing.any { it.contains("owner share") })
    }

    @Test
    fun `savings comparison incomplete when distance or petrol reference missing`() {
        val vehicle = ev(petrolReference = null)
        val result = OwnershipCost.savingsComparison(
            vehicle = vehicle,
            allTime = allTime(vehicle, actualDailyAvgKm = null),
            periodStats = null,
            priceHistory = prices,
            settings = SettingsEntity(),
            referenceDate = refDate,
            recordedPeriodLabel = "All",
        )
        // planned daily km supplies distance, but reference price is still missing.
        assertNotNull(result.distanceKm)
        assertTrue(result.isIncomplete)
        assertTrue(result.missingInputs.any { it.contains("petrol reference vehicle purchase price") })
        assertNull(result.recordedEvOperatingExpenseInr)
        assertTrue(result.assumptions.any { it.contains("planned daily km") })
    }
}
