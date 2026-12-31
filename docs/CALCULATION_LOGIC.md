# Calculation Logic

This document describes the behaviour implemented by `domain/CalcEngine.kt`, `domain/PetrolPricing.kt`, `domain/NumberText.kt`, and the pure sibling modules (`RangeRecommendation`, `TripEstimator`, `BatteryHealth`, `ReserveMileage`, `EfficiencyAlert`, `NextEventPrediction`, `ServiceSchedule`, `MaintenanceReminderPlanner`, and `VerificationSuite`). It is intentionally more precise than the summary in [README.md](../README.md). Companion documents: [DEVELOPMENT.md](DEVELOPMENT.md) (build/toolchain), [VERIFICATION.md](VERIFICATION.md) (what is tested and what remains device-only), [ARCHITECTURE.md](ARCHITECTURE.md), [DATABASE_SCHEMA.md](DATABASE_SCHEMA.md), and [FEATURE_REGISTRY.md](FEATURE_REGISTRY.md).

**Release scope (2026-12-31):** the current **v5.14.0** release (Milestone 7) adds read-only history analytics (`domain/HistoryAnalytics.kt`, `ui/screens/AnalyticsScreen.kt`): a pure projection over existing `EvalResult` rows for one active vehicle at a time, EV/ICE-specific summary cards, daily added-vs-consumed points with consumption allocated only across closed verified full-to-full intervals by mileage distance (open intervals reported added-only), explicit no-data/incomplete markers, a date-grouped session feed, and local-only display preferences; it neither rewrites history nor changes the calculation engine, Room schema, backup or sync. It builds on **v5.13.0** (Milestone 6), which added advanced cost calculations in `domain/OwnershipCost.kt`: conventional EV and BaaS/battery-subscription ownership inputs, editable petrol comparison assumptions and estimated ownership savings cards on Dashboard/Analysis (estimate-only, kept separate from recorded actual spend), and optional rooftop solar charging assumptions producing blended grid/solar charging estimates without rewriting recorded entries; conventional payback delegates unchanged to the existing `CalcEngine.breakEvenPlan` formula unless new assumptions are entered. That builds on **v5.12.0**, which added the shared `RangeRecommendation` model and configurable reserve (default 15%, valid 0–50%) across Dashboard, forecasts, Trip estimate and Vehicle analytics, on top of **v5.11.0**'s UI/usability polish and manifest-driven app updates, **v5.10.0**'s actual-use payback redesign (EV-vs-petrol break-even in days using the actual logged daily average distance and running-cost difference; battery wear remains in running cost; legacy `bepHorizonMonths` is preserved but ignored), and **v5.9.0**/**v5.8.0**/**v5.7.2**/**v5.7.1**/**v5.7.0** with the engine through Chunk 1–2, the guided Home redesign, derived reference-driven service schedules (Chunk 3), adaptive calibration metadata, usage import/provenance and shared-vehicle basics. See [VERIFICATION.md](VERIFICATION.md) for release/verification status.

The engine is pure Kotlin. It has no Android dependencies and is exercised by JVM tests and by the in-app Calculation Verification screen.

## Inputs and ordering

The engine receives an `EngineState` containing vehicles, usage entries, maintenance entries, price history, calibration points, reserve readings, and settings. It also receives `EvalOptions` with a reference date and a period filter.

Usage entries are grouped by vehicle and sorted by:

1. `date` ascending (ISO `yyyy-MM-dd`)
2. original insertion order for equal dates

Maintenance entries are evaluated in their supplied order, but the latest record per vehicle/category is selected by date and then insertion order. The latest record wins.

Dates are local calendar dates stored as ISO strings. They are never converted through UTC, so a late-evening entry cannot move to the previous or next day.

## Odometer and distance

For each vehicle, the previous odometer starts at `vehicle.initialOdometer`.

- **First entry** (`i == 0`):
  - If `odometer < initialOdometer`, the entry is ERROR.
  - If `odometer - initialOdometer` exceeds the vehicle's plausible range, the entry is CHECK, its distance is forced to `0`, and it is treated as the starting reading. The message asks the user to set the initial odometer correctly.
  - Otherwise, distance is `odometer - initialOdometer`.
- **Later entries**:
  - If `odometer < previousValidOdometer`, the entry is ERROR (rollback).
  - Otherwise, distance is `odometer - previousValidOdometer`.
  - A zero difference adds a CHECK note ("Duplicate odometer reading").
  - A gap larger than the vehicle's plausible range adds a CHECK note naming the actual limit and its basis.

`previousValidOdometer` and the vehicle's current odometer are updated only for entries with no ERROR. A bad rollback therefore does not corrupt the next comparison. The current odometer is the maximum valid reading seen for that vehicle.

The first reading being far above the initial odometer is deliberately treated as a zero-distance baseline rather than a huge fake trip. This is common when a user starts tracking long after buying the vehicle.

### Vehicle-specific plausible range

The old global 250 km cap is no longer applied to every vehicle. `domain/VehicleSpecs.kt` derives the limit from the vehicle itself:

```text
electric: rated km per charge (wizard field, or reference efficiency metric)
liquid:   tank capacity (wizard field, or reference fuel_tank_liters)
          × rated km/L (reference fuel_economy / km_per_liter)
limit   = base range × 1.3 allowance × (1 + partial fills since the last full fill)
```

The 1.3 factor allows reserve fuel, optimistic ratings, and rounding. Each partial refill or partial charge since the last full fill adds one more tank range to the allowance, so **5–10 consecutive partial refills never look like a distance error** on a small tank. The multiplier is capped at 12 to keep a pathological series from disabling the guard entirely.

When the vehicle has neither wizard fields nor reference data for the needed values, the configured `settings.maxPlausibleDistance` is used and the CHECK message says that the configured fallback applied. No specification is invented. A CHECK note never discards or rewrites the record: the distance stays visible and can still feed the full-to-full stretch.

## Ride-only participation

`fillType == "Ride only"` is an odometer observation, not an efficiency input.

- It stays visible in the usage log, keeps its display distance, and still contributes to physical total distance.
- Its energy is `0`, its basis is `null`, and its **mileage-eligible distance is `0`**.
- It never opens or closes a full-to-full interval and never creates a verified or provisional efficiency by itself.
- The odometer gap it represents is absorbed by the next non-Ride-only reading, so a full-to-full stretch that contains a Ride-only row keeps the physically correct distance. The row simply does not add an independent ratio point.
- Km/L, km/kWh, full-to-full mileage, running cost per km, payback efficiency, and measured EV-vs-petrol savings all use the mileage-eligible distance, not the displayed total.
- The actual daily average distance used by payback uses eligible dated non-Ride-only readings; Ride-only rows neither contribute distance nor widen the date span.

## Energy or fuel per entry

### Electric vehicle, ride only

`fillType == "Ride only"` stores the odometer reading and display distance but no energy. Energy is `0`, the basis is `null`, and the row never participates in an efficiency or cost-per-km denominator itself. The next non-Ride-only reading absorbs its odometer gap; see [Ride-only participation](#ride-only-participation).

### Electric vehicle, metered

If `energyAdded > 0`:

```text
energyUsed = energyAdded
basis      = Measured
```

If the metered value exceeds the approximate wall capacity (`batteryCapacity / chargerEfficiency * 1.15`), the entry gets a CHECK note. The factor 1.15 allows for charging losses and rounding; it is not a hard validation.

### Electric vehicle, voltage-derived

If `energyAdded` is absent and either `voltsBefore` or `socBefore` is present:

1. Interpolate `voltsBefore` to a battery percentage when provided.
2. If dashboard `socBefore` is present, it overrides the voltage estimate for that side. A disagreement over 15 percentage points adds a CHECK note but does not reject the entry.
3. If neither side has a usable input, the entry is ERROR.
4. For a full charge, `percentAfter = 100`; an explicitly entered `socAfter` below 99 is contradictory and ERROR. The stored `socAfter` stays `null` when the person did not enter it — the engine applies the 100% rule without fabricating a stored reading.
5. For a partial charge, `voltsAfter` or `socAfter` is required; otherwise ERROR.
6. If `percentAfter < percentBefore`, the entry is ERROR.
7. Otherwise:

```text
wall energy = (percentAfter - percentBefore) / 100
              * batteryCapacity / (chargerEfficiency / 100)
basis       = Estimated
```

Dashboard percentages are optional and are offered only when the vehicle's reference record advertises a battery-electric / plug-in powertrain. A petrol vehicle never gets the fields. Values must be finite and within 0–100. When the reference record does not identify a powertrain, the app allows the optional fields for electric vehicles and still relies on the 0–100 / transition checks.

The charger efficiency is clamped to the fallback `89%` only when the configured value is not greater than zero.

Out-of-range voltages are clamped by the interpolation step and add a CHECK note.

### Electric vehicle, missing input

If there is no metered energy and no usable `voltsBefore` / `socBefore`, the entry is ERROR: enter metered kWh, Battery % before, or Volts Before.

### Petrol vehicle

- Ride only: energy `0`, basis `null`.
- `energyAdded > 0`: energy is litres, basis `Measured`. If quantity exceeds `tankCapacity * 1.05`, add a CHECK note.
- Otherwise ERROR: enter petrol quantity in litres.

### Petrol quantity/price/amount helper

`PetrolPricing` implements:

```text
amount     = quantity * unitPrice
unitPrice  = amount / quantity
quantity   = amount / unitPrice
```

All helpers reject null, non-finite, zero, or negative inputs. The saved usage entry stores quantity and the effective unit price; the amount is always their consistent product.

## Price and entry cost

For each entry, the applicable price is selected as follows:

1. If the entry has a positive `unitPrice`, use it.
2. Otherwise, use the latest tariff for the vehicle's energy source whose `effectiveFrom <= entry.date`.
3. If no price exists, `applicablePrice` is `null`, a CHECK note is added, and cost is zero.

```text
raw cost   = energyUsed * applicablePrice
entry cost = floor(raw cost * 100 + 0.5) / 100
```

The rounding matches JavaScript `Math.round(x * 100) / 100` for non-negative costs. Costs are rounded per entry before period sums, so the displayed totals match the stored cost of each record.

A tariff is historical: editing or adding a future tariff does not rewrite an older entry's cost. An entry with an explicit unit price remains pinned to that price.

## Full-to-full interval state machine

A verified stretch requires:

- an eligible full charge/full tank to open the interval;
- a later eligible full charge/full tank to close it;
- no ERROR in the interval;
- positive accumulated distance;
- positive accumulated energy/fuel.

For each vehicle, the engine maintains:

```text
hasPrevFull          // an eligible full fill opened the interval
accDistSinceFull     // distance accumulated while the interval is open
accEnergySinceFull   // eligible energy/fuel accumulated
accCostSinceFull     // entry costs accumulated
stretchHasEstimated  // any eligible energy was estimated
stretchValidPossible // no ERROR occurred in the interval
```

### Opening

If no interval is open, only a full charge/full tank with `includeInMileage = true` opens one. The opening entry is a baseline: its own distance is not a completed stretch.

### Accumulating

For each later entry while an interval is open:

```text
accDistSinceFull += distance
if (includeInMileage) {
    accEnergySinceFull += energyUsed
    if (basis == Estimated) stretchHasEstimated = true
}
accCostSinceFull += entryCost
```

The odometer distance is real travel regardless of the eligibility checkbox. The checkbox excludes the entry's **energy/fuel** from the mileage denominator and removes its ability to be a boundary. An excluded entry still keeps its distance, cost, and history.

### Closing

If the entry is a full fill with `includeInMileage = true` and the interval is valid:

```text
stretch distance = accDistSinceFull
stretch energy   = accEnergySinceFull
stretch cost     = accCostSinceFull
stretch basis    = Estimated if any eligible energy was estimated, else Measured
stretch efficiency = stretch distance / stretch energy
```

For an EV:

```text
km per charge = stretch distance
                * (batteryCapacity / chargerEfficiencyFraction)
                / stretch energy
```

For petrol, `km per charge` is the same as `stretch efficiency` in km/L.

After closing, all accumulators reset. A closing full fill with `includeInMileage = false` does not close the interval; it is treated like any other entry.

### Confirmed Full Charge and ageing observations

A user-recorded **Full Charge** (`Full charge` fill type on an EV) is authoritative for state of charge: its ending SoC is always `100%` when the entry is otherwise valid. An optional `voltsAfter` reading on that entry is stored as an **observation** and is never rejected merely because it is below the curve's configured 100% voltage point. In particular:

- A lower `voltsAfter` does not change `pctAfter` from 100%, does not invalidate the entry, and the entry remains eligible as a full-to-full boundary. Metered `kWh` stays authoritative when provided; voltage-derived energy still uses the existing capacity/charger-efficiency formula and is labelled `Estimated`.
- A voltage outside the curve range still produces the existing calibration-range `CHECK`, and genuine validation errors still produce `ERROR` and invalidate the interval. Missing curves still fail voltage-only entries where energy cannot be derived.
- **Partial charge** keeps its existing semantics. Reaching the top of the calibration voltage range never turns a partial entry into a full boundary.
- Observations never update calibration automatically. `AdaptiveCalibration.analyze` suggests a lower 100% voltage only after at least **2** non-sample confirmed full-charge observations recorded after the last calibration change, all below the configured 100% point and consistent within `0.3 V`; the suggested value is the maximum observed voltage rounded down to `0.1 V`. Applying it requires explicit user confirmation and replaces the curve transactionally, keeping every lower/middle point unchanged. Conflicting curves (duplicate/flat/falling points, top point not 100%, or a proposal at/below the next point) are rejected with an explanation rather than silently modified.
- Historical usage entries, metered energy and existing curve calculations are never rewritten by a calibration update. Vehicle metadata (`lastObservedFullChargeVoltage`, `lastObservedFullChargeAt`, `calibrationRevision`, `calibrationUpdatedAt`, `originalFullChargeVoltage`) records the observation and calibration revision for status display.

### ERROR handling

If any entry in the interval is ERROR, `stretchValidPossible` becomes false. A later full fill resets the accumulators but does not produce a verified stretch. The next eligible full fill can open a fresh baseline. This prevents a rollback or missing calibration from contaminating a later result.

### Plausibility

If the configured plausibility band exists for the energy source, a stretch outside the band is marked implausible and gets a CHECK note. If `excludeImplausible` is on, implausible stretches are excluded from averages; otherwise they are included and flagged.

## Verified, provisional, and unavailable

For a period:

- **Verified** uses only completed, valid, eligible full-to-full stretches whose **closing entry date** falls inside the period.
- A verified stretch may have started before the period; its full stretch distance/energy/cost are included when it closes inside the period.
- **Provisional** uses all non-error **mileage-eligible** distance in the period divided by all eligible energy in the period. Ride-only rows contribute zero to both sides of this ratio.
- If no verified denominator exists, the provisional value is used and labelled `Provisional`.
- If neither exists, the metric is `null` and shown as unavailable, never as zero.

This means a period can show a verified stretch that began before the selected date range. That is intentional: the closing full fill is the observation that makes the stretch measurable.

## All-time statistics

For each vehicle:

```text
valid stretches       = verified stretches that pass plausibility policy
latest valid          = last valid stretch by date
last 5 valid          = last five valid stretches
avg last 5 km/charge  = average of their kmPerCharge values
all-time avg km/charge = average of all valid stretches' kmPerCharge values
```

The all-time average is an average of stretch values, not a distance-weighted total. For an EV, `kmPerCharge` is the per-stretch km/charge. For petrol, it is km/L. Battery wear is only calculated for EVs.

## Battery wear

Battery wear is an allowance per kilometre, not a cash transaction. For an EV with all required fields:

```text
battery price       = batteryCapacity * batteryRatePerKWh
cycles capacity     = chargeCycles * kmPerChargeUsed
age capacity        = batteryLifeYears * 365 * dailyKmPlan
distance considered = min(cycles capacity, age capacity)
wear cost per km    = battery price / distance considered
```

`kmPerChargeUsed` is:

1. the all-time average of valid EV stretches when one exists and is positive;
2. otherwise the vehicle's rated km/charge.

The source is recorded as `Actual (N valid charges)` or `Rated (no valid charge yet)` so the UI can explain the figure.

If battery capacity, replacement rate, charge cycles, expected life, or daily km plan is missing or non-positive, battery price and wear are zero and the source is `N/A`. If the rated km/charge is zero and no verified average exists, the cycle capacity, distance considered, and wear are zero, while the source remains `Rated (no valid charge yet)`. The engine does not invent a battery price from a partial configuration.

`maxRunningCapacityKm` is the cycles capacity. `distanceOverBatteryLifeKm` is the age capacity. `distanceConsideredKm` is their minimum. The UI can therefore explain which limit drives the wear rate.

## Break-even / payback planning

The payback estimate answers one question: at actual logged use, how many days
does the EV's lower running cost take to recover its EV vehicle cost compared
with a comparable petrol vehicle? It is a planning estimate built from the
vehicle's configured inputs, the effective tariffs and the actual logged daily
distance. It is deliberately distinct from the dashboard's measured
EV-vs-petrol savings, which use actual logged costs.

Inputs (all required; nothing is invented):

- EV vehicle cost / purchase price (`acquisitionPriceInr`);
- the comparable petrol vehicle's economy (`comparablePetrolKmL`);
- battery capacity and an efficiency figure — the engine's `kmPerChargeUsed`
  (verified all-time average when valid stretches exist, rated otherwise) over
  the pack capacity;
- an effective electricity tariff and petrol price
  (`getEffectivePrice` at the reference date);
- the actual daily average distance (`actualDailyAvgKm`): eligible logged
  mileage distance ÷ the day span between the first and last dated,
  non-Ride-only usage readings. Ride-only rows contribute no distance and do
  not widen the span. At least two distinct dates with a positive span and
  positive distance are required; otherwise the average is unavailable.

Formulas:

```text
efficiency km/kWh        = kmPerChargeUsed / batteryCapacity
EV electricity cost/km   = electricity price / efficiency
EV running cost/km       = EV electricity cost/km + battery wear cost/km
petrol running cost/km   = petrol price / comparablePetrolKmL
saving per km            = petrol running cost/km - EV running cost/km
saving per day           = saving per km × actual daily average km
payback days             = EV vehicle cost / (saving per km × actual daily average km)
distance to recover      = EV vehicle cost / saving per km
```

The EV vehicle cost is the purchase price. Battery wear is already included in
the EV running cost through the shared wear model, so battery cost is not added
again to the EV vehicle cost. The same battery-wear model as the running-cost
calculation feeds the EV term, so the estimate never disagrees with the dashboard
about what a kilometre costs.

If the saving per km is zero or negative, the result is "not viable": the EV
vehicle cost is never recovered through running cost. If any input is missing,
the UI names every missing item instead of showing a number. When a valid
all-time average exists, the result labels the efficiency basis as
`Actual (N valid charges)`; otherwise `Rated (no valid charge yet)`. Payback is
displayed in days only, with no year/month horizon display.

The legacy schema v5 field `bepHorizonMonths` remains nullable and is preserved
through Room, backups and sync for compatibility, but the formula, wizard,
vehicle editor, AI setup and dashboard no longer read, request or display it.

The dashboard shows the same plan and an **info** action. That dialog restates
the meaning, the included EV and petrol terms, the formula above, the exact
efficiency basis, tariff, petrol reference, actual daily average and
battery-wear figures used, and the assumptions (maintenance, insurance, resale
and charging losses are excluded). It is explanatory only: the numbers come
from `breakEvenPlan`, so the dialog can never drift from the calculation.

## Advanced ownership, petrol comparison and solar estimates (Milestone 6, v5.13.0)

`domain/OwnershipCost.kt` extends ownership estimates without changing the
legacy conventional payback path. `OwnershipCost.breakEvenPlan` delegates to
`CalcEngine.breakEvenPlan` unchanged when ownership is conventional and no new
editable price/solar assumption is set. BaaS/subscription and the savings
comparison are clearly labelled estimates derived from entered assumptions;
missing required inputs are named, never silently defaulted.

### Ownership and BaaS inputs

- Ownership model: `conventional` (default) or `baas`.
- Vehicle purchase price (`acquisitionPriceInr`); for BaaS this is the
  vehicle-only price and the rented `batteryPurchasePriceInr` is admitted (for
  disclosure) but **excluded** from initial investment and payback denominator.
- Initial battery deposit (`batteryDepositInr`, BaaS only) is added to upfront
  cash outlay. No end-of-period refund is assumed (labelled). A missing deposit
  is labelled as ₹0 assumed.
- Subscription: `subscriptionPaymentInr`, `subscriptionFrequency` (`monthly`,
  `quarterly`, `half_yearly`, `yearly`), `subscriptionDurationMonths`.
  `monthly = payment × paymentsPerYear / 12`. Blank duration is labelled and
  assumed to run for the full comparison period; a shorter duration is capped
  at the active months and labelled.
- Battery replacement responsibility (`owner` = 100% of wear allowance,
  `provider` = 0% owner replacement, `shared` = entered owner share 0–100%).
  Owner/shared replacement costs come from the existing battery wear model
  (`₹/km` × distance); provider replacement is ₹0. Missing responsibility or a
  missing shared share is reported instead of guessed.
- Conventional ownership keeps the existing battery wear allowance in running
  cost and does not add it to the purchase price again.

BaaS payback:

```text
upfront cost             = vehicle purchase price + battery deposit
subscription total       = monthly subscription × min(period months, duration months)
owner replacement ₹/km   = wear ₹/km × owner share (provider = 0)
EV cost/km               = electricity ₹/km + owner replacement ₹/km + subscription total / period distance
payback days             = upfront cost / (saving ₹/km × actual daily average km)
```

### Editable petrol comparison and savings

Vehicle inputs: petrol reference purchase price, ownership/comparison period
(years; blank uses an explicitly labelled 5-year default), EV electricity
₹/kWh (blank uses the effective electricity tariff), petrol ₹/L (blank uses the
effective petrol tariff), comparable petrol km/L (existing field), and EV/petrol
annual maintenance plus other EV annual costs (blank is labelled ₹0 excluded).

```text
period distance          = logged daily average km × 365 × period years
                           (planned daily km may substitute, labelled)
EV energy                = period distance / EV km/kWh
EV charging cost         = energy × grid tariff (or solar/grid blend)
EV battery replacement   = period distance × owner replacement ₹/km
EV recurring cost        = charging + maintenance + other + replacement + subscription
EV total ownership cost  = EV upfront cost + EV recurring cost
petrol fuel cost         = period distance / petrol km/L × petrol price
petrol alternative cost  = petrol reference purchase price + petrol fuel + petrol maintenance
purchase-cost difference = EV upfront cost − petrol reference purchase price
operating savings        = (petrol fuel + petrol maintenance) − EV recurring cost
estimated total savings  = petrol alternative cost − EV total ownership cost
```

The savings card is an estimate, not verified real-world savings. Recorded
actual EV energy and maintenance spend/distance for the selected analysis
period are reported separately from these projected estimates and are never
mixed into the assumed TCO. Changing assumptions recalculates estimates without
modifying historical records.

### Rooftop solar charging assumptions

Settings store an optional solar switch, a primarily-solar label, solar share
of home charging (0–100%), grid tariff, and optional solar
generation/opportunity cost. When solar is enabled:

```text
grid energy             = total energy × (1 − solar share)
solar energy            = total energy × solar share
effective ₹/kWh         = grid share × grid tariff + solar share × solar cost
estimated charging cost = grid energy × grid tariff + solar energy × solar cost
```

The total consumed energy is preserved. A blank solar cost is treated as ₹0
**direct payment** and explicitly labelled as not zero economic cost
(generation/opportunity cost excluded); a 100%-solar setup with no grid and no
solar cost cannot produce a conventional payback and is reported as
insufficient. Solar settings affect only estimates; recorded charging rows and
their costs are never rewritten.

## History analytics (Milestone 7, v5.14.0)

`domain/HistoryAnalytics.kt` is a pure-Kotlin projection of the existing
`CalcEngine` evaluation for one selected vehicle at a time. It never mutates
rows and never invents missing timestamps, power, temperatures or sessions.

- **Ranges:** Last 10 days includes the reference date and 9 prior days; Last
  30 days includes the reference date and 29 prior days; Last 6 months uses
  `referenceDate.minusMonths(6)`; All time runs from the earliest recorded date
  (or today) to the later of the latest recorded date and today.
- **Deduplication:** rows are keyed by entry id and only the first evaluated
  row for an id/vehicle is used; ERROR rows remain visible as incomplete but
  are excluded from totals, distance, spend and allocation.
- **Additions:** measured additions sum `energyUsed` where the engine basis is
  `Measured`; estimated additions (voltage/battery-% derived) are kept separate.
  Missing energy is not zero-filled in the feed. Price/cost are used only where
  the engine produced an applicable price and valid energy.
- **Consumption allocation:** only closed verified full-to-full stretches
  (`isValidForAverage`, with positive `stretchEnergy` and `stretchDistance`)
  contribute. The stretch's interval energy (wall kWh for EV, litres for ICE) is
  allocated across the days of its member entries in proportion to each entry's
  eligible `mileageDistance`; if no positive distance exists, it is split evenly
  across the distinct recorded dates in the stretch. The basis of the stretch
  is carried to the day; mixed days are labelled mixed. Added energy is never
  treated as same-day consumed energy. Entries after the last eligible full
  reading form an **open interval**; their additions are reported separately as
  `openIntervalAdded` and excluded from consumption until a closing full
  reading exists.
- **Efficiency:** verified efficiency = sum of verified stretch distance ÷ sum
  of verified stretch energy; provisional efficiency = eligible range mileage
  distance ÷ eligible range energy when no verified figure exists. Both are
  labelled; missing denominators yield **Not enough data**.
- **EV equivalent full cycles:** `totalAdded × (chargerEfficiency / 100) ÷
  batteryCapacity`, using the existing configured charger efficiency (default
  89%) and vehicle battery capacity. Partial charges contribute proportionally
  rather than being rounded to full cycles; the value is unavailable without
  capacity or valid added energy. Battery health reuses the existing
  `BatteryHealth` estimate (never derived from charging quantity alone); wear
  allowance uses the existing all-time `batteryWearCostPerKm` × eligible range
  mileage distance.
- **Session feed:** sessions are sorted newest date first, then by plausible
  log-creation timestamp (epoch values before 2000-01-01 are treated as legacy
  placeholders and shown as not recorded) and id. EV addition cards display
  added %, SoC before/after, energy added (or incomplete raw value), capacity
  and a segmented SoC progress bar; ICE cards show volume, fuel type implied by
  the vehicle fuel field, price/cost and verified efficiency where available.
  Duration is not shown because usage rows store one date, not start/end times.
- **Display preferences:** date range, selected analytics vehicle, addition and
  usage visibility, and visible card metadata groups are local DataStore keys
  only; they are never synced, backed up or written to Room.

## Battery health (estimated SoH)

`domain/BatteryHealth.kt` estimates electric-vehicle battery state of health
from **metered wide charge cycles** only:

```text
battery-side energy = metered wall kWh × (chargerEfficiency / 100)
capacity estimate   = battery-side energy ÷ (ΔBattery% / 100)
SoH                 = capacity estimate ÷ rated battery capacity × 100
```

Eligibility rules:

- the entry is valid and its energy basis is `Measured` (metered kWh), not a
  voltage-derived estimate;
- `socBefore` is present and either `socAfter` is present or the entry is a
  full charge (treated as 100%);
- the SoC span is at least **40 points** — narrow top-ups amplify charger loss
  and BMS rounding, so they are ignored;
- the resulting capacity is within 40–130% of the rated capacity; anything
  outside is treated as bad data rather than health.

The estimate is the **median** of qualifying capacity values, so one outlier
cannot move it. Confidence is derived from the number of cycles and their
spread:

| Condition | Confidence |
|---|---|
| SoH outside 20–120%, or spread > 25 points | Insufficient — no percentage shown |
| ≥ 5 cycles and spread ≤ 6 points | High |
| ≥ 3 cycles and spread ≤ 12 points | Medium |
| otherwise | Low |

**Voltage cannot measure capacity.** OCV and a calibration curve indicate the
state of charge, not how many kWh the pack holds. A voltage-only charge is
counted and named in the unavailable explanation, but it never produces a SoH
percentage. Range retention (verified km/charge ÷ rated km/charge, shown as a
percentage of rated) is a separate **calculated** comparison and is never
labelled battery health: riding style, terrain and load move it far more than
degradation.

Every result states its basis (`Estimated · metered wide charges` or
`Estimated · insufficient data`), the number of charges used, the estimate
spread, and the last calibration time. Calibration rows created before schema
v7 have no timestamp, so the card says **Not recorded** rather than inventing
one.

## Reserve-to-reserve mileage

`domain/ReserveMileage.kt` supports riders who always refuel at reserve and
therefore rarely complete a literal full-to-full interval.

```text
interval distance = odometer at next reserve − odometer at reserve
interval fuel     = eligible refills whose date is after the first reading
                    and on or before the second reading
reserve efficiency = total valid interval distance ÷ total interval fuel
```

Design rules:

- Reserve readings are a separate table, never a synthetic full-tank fill.
  They cannot open, close or contribute to a full-to-full stretch, so the same
  fuel is never counted in both metrics.
- Consecutive intervals use disjoint half-open date windows
  (`from.date < refill.date ≤ to.date`), so one refill cannot be counted twice.
- Only refills with `includeInMileage = true` are denominators, matching the
  full-to-full eligibility rule.
- An interval is ignored when the dates do not advance, the odometer does not
  increase, no eligible refill falls in the window, or the implied efficiency
  is more than 3× or less than 25% of the rated km/L.
- Two readings are the minimum. With none or one, the UI explains what is
  missing instead of showing a number.
- The figure is always labelled an **alternative estimate**, not verified
  full-to-full mileage.

For per-km energy cost the fallback order is:

```text
verified full-to-full cost per km
  → reserve-to-reserve cost per km (only when no verified interval exists)
  → provisional cost per km
```

Reserve data therefore affects `energyCostPerKmUsed` only when the verified
basis is absent; it never replaces or adds to a verified total.

## Low-efficiency maintenance hint

`domain/EfficiencyAlert.kt` compares the average of the **last three verified
full-to-full stretches** with the vehicle's rated efficiency:

- petrol: `VehicleSpecs.ratedKmL` (reference `fuel_economy`);
- electric: rated electric range ÷ rated battery capacity (km/kWh).

The hint is raised only when:

- at least 3 verified stretches exist (provisional data never qualifies);
- the average shortfall is at least `settings.lowEfficiencyWarningPct`
  (default **20%**);
- the latest verified stretch is also below the threshold.

Requiring the latest stretch as well prevents a single bad tank, traffic day or
soft tyre from raising a warning. The message explicitly says rated mileage is
an ideal-condition reference, that real-world mileage varies by 10–15%, and
that this is a reason to **inspect** tyre pressure, brakes, chain/drive, air
filter and alignment — not proof that maintenance is required. The card links
to the Maintenance screen.

## Next refuel or charge estimate

`domain/NextEventPrediction.kt` projects when the vehicle will next need
refuelling or charging. EV and ICE paths are separate and never share a
formula.

Reliability gates (returned as `Unavailable` with the reason shown):

- at least 3 distance readings in the last 60 days;
- the readings span at least 14 days;
- at least 50 km of recent distance;
- the latest usable reading is at most 21 days old;
- average use is at least 1 km/day.

```text
average daily km = recent distance ÷ calendar span
remaining range (EV)  = latest Battery% × full range (RangeRecommendation)
remaining range (ICE) = estimated fuel × efficiency (RangeRecommendation)
usable range          = remaining range − reserved range
estimated days        = usable range ÷ average daily km
```

EV and ICE remaining range come from the shared
[`RangeRecommendation`](#range-and-reserve-recommendations-milestone-5-v5120)
model, which uses the engine's verified km/charge when available (and a
reliable measured battery health ratio once) or the rated range otherwise
(labelled); ICE remaining fuel is estimated from tank capacity minus fuel
consumed since the last full tank plus eligible litres added since then,
clamped to the tank, because the app has no fuel-level sensor. The forecast
divides **usable range** by average daily km, so the configured reserve is
subtracted once and never a second time. The estimate is marked **Rough** —
and shows a day range instead of a date — when day-to-day usage is irregular
(coefficient of variation > 0.9), when rated efficiency or an estimated
voltage-derived charge level was used, or when the horizon exceeds 60 days.
Beyond 60 days no precise date is shown. Adding a valid entry changes the
inputs and the card recomputes on the next Room emission.

## Range and reserve recommendations (Milestone 5, v5.12.0)

`domain/RangeRecommendation.kt` is the single source of truth for estimated
full/remaining range, reserved range, usable range and the recommended
charge/refuel odometer. `CalcEngine.evaluate` exposes its result as
`rangeByVehicle`; Dashboard cards, the attention list, Analysis, Next
refuel/charge forecasts and the Trip estimate screen all consume that model
rather than recomputing range independently.

### Reserve setting

```text
reservePercent = finite input ? clamp(input, 0%, 50%) : 15%
reserved range = remaining range × reservePercent / 100
usable range   = remaining range − reserved range
recommended odometer = current odometer + usable range
```

The default **15%** is stored in `app_settings.reservePercent` (Room schema
v13), backup v8 `settings.reservePercent`, and sync settings payload; older
payloads/backups default to 15% and out-of-range or non-numeric values fall
back to 15%. The reserve is percentage-based only.

### EV range inputs

- **Full range** uses the latest verified full-to-full `km/charge`; if none,
  the all-time average of verified stretches; if none, the rated range
  (labelled as a rated fallback). A reliable measured `BatteryHealth` estimate
  (not `INSUFFICIENT`, estimated SoH clamped to 40–100%) is applied **once** to
  the rated-capacity-normalised km/charge basis, never multiplied into an
  already-adjusted range twice. Voltage cannot measure capacity, so
  voltage-only charges never create a health ratio.
- **Current charge (SoC)** uses the latest eligible evaluated row with a
  battery percentage. A confirmed `Full Charge` is 100% and not estimated; a
  supported dashboard `socAfter` reading is not estimated; other percentages
  (voltage-derived, or the latest voltage plus calibration curve when no row
  carries a percentage) are marked `estimatedLevel = true` and named
  `calibrated ... V ≈ ...%` in the basis.
- **Remaining range** = full range × SoC / 100. The basis states the full
  range, the charge-level source, and that the result is an estimate, not a
  guarantee. The dashboard distinction between full-battery range and
  remaining range at the current charge level is therefore explicit.

### ICE range inputs

```text
full range      = tank capacity × efficiency
remaining fuel  = clamp(tank − km since last full tank ÷ efficiency
                        + eligible partial refills, 0, tank)
remaining range = remaining fuel × efficiency
```

Efficiency uses the latest verified full-to-full refill (km/L), then the
all-time average, then rated km/L. Partial refills count only when eligible
(`includeInMileage`) and dated after the last full tank. A current odometer
reading at or above the last full-tank odometer is required; otherwise the
model returns an explicit unavailable reason instead of a made-up range.

### Unavailable states and shared use

`Result.Unavailable` carries the reserve percentage and a plain-language
reason when a vehicle uses operating hours, no eligible SoC/calibration curve
exists, no efficiency or tank/full-tank data exists, numbers are non-finite,
or the current odometer is missing/inconsistent. `compute` also rejects
non-positive full range or negative remaining range. No caller invents a zero
range for missing data.

- **Next charge/refuel forecast:** uses `usableRangeKm` directly for
  `estimated days`; `remainingRangeKm` stays available for display. The card
  detail reports both the reserve amount/percent and usable range.
- **Trip estimate:** EV full range scales capacity by the reliable measured
  battery health estimate when available; the status compares the trip's pack
  energy with reserve-adjusted usable remaining energy, and the shared range
  card appears when voltage and a calibration curve estimate SoC (outside-curve
  readings show an unavailable range reason). Petrol trips show full-tank range
  but no remaining range/refuel odometer because fuel level is not tracked.
- **Dashboard/Analysis/Vehicle cards:** show remaining, reserved, usable and
  recommended odometer from the same result, with rated/estimated labels.

## Trip estimate

The trip estimate answers: "for this distance, how much energy and money does
the trip need, and does the current charge cover it?" It is a planning
estimate, not a second efficiency engine: it reads `VehicleAllTimeStats`,
`interpolateVoltage` and `getEffectivePrice` exactly as the rest of the app
does, and never re-derives a stretch.

Electric vehicles pick the first available efficiency basis:

1. the latest verified stretch (`latestValidEfficiency`, km per wall kWh);
2. the all-time average km/charge converted with the charger efficiency
   (`allTimeAvgKmPerCharge × chargerEfficiency ÷ batteryCapacity`);
3. the rated range converted the same way (`ratedKmPerCharge`).

Petrol vehicles use the latest verified refill efficiency (km/L), then the
all-time average. If no basis exists, the result names the missing record
("a rated range or a verified charge", "a verified full-to-full refill") and
shows no number.

```text
energy needed (wall kWh) = distance / efficiency
pack energy needed       = energy needed × charger efficiency
effective capacity       = reliable measured battery-health capacity, else rated capacity
full range               = effective capacity × efficiency / charger efficiency
remaining pack energy    = effective capacity × SoC% / 100
reserved pack energy     = remaining pack energy × reservePercent / 100
usable pack energy       = remaining pack energy − reserved pack energy
cost                     = energy needed × effective tariff
```

`SoC%` comes from `interpolateVoltage` when a voltage and calibration curve
exist. The status is **Enough charge** when the pack energy needed is at most
the **usable** pack energy (after the configured reserve is held back),
**Charge needed before this trip** otherwise, and **Charge left not estimated**
when the voltage or curve is missing. When SoC is known and inside the curve,
the screen also shows the shared `RangeRecommendation` remaining/reserved/usable
range card; the full-battery range (scaled by reliable measured battery health
when available) is shown for both EV and petrol. A missing tariff leaves cost
empty rather than zero. Battery wear, maintenance, traffic, temperature and
charging time are explicitly excluded from the estimate.

## Period metrics

The period bounds are inclusive on both ends. Supported keys:

| Key | Bounds |
|---|---|
| `all` | `1900-01-01` to `9999-12-31` |
| `current_month` | First to last day of the reference month |
| `last_30` | `referenceDate - 30 days` to `referenceDate` |
| `last_90` | `referenceDate - 90 days` to `referenceDate` |
| `current_fy` | 1 April to 31 March containing the reference date |
| `prev_fy` | Previous 1 April to 31 March |
| `custom` | Supplied dates; blank values fall back to `2026-01-01` / `2027-12-31` |

The `last_30` label is the UI label; the implementation includes both the start date (`referenceDate - 30`) and the end date, which is 31 calendar dates. The same inclusive behaviour applies to `last_90`. This matches the reference implementation and its tests.

For each vehicle, with `pLogs` = non-error entries whose date is in the period:

```text
distance        = sum of entry distances
energyAdded     = sum of all entry energy/fuel
eligibleEnergy  = sum of energy/fuel where includeInMileage = true
measuredEnergy  = sum where basis = Measured
estimatedEnergy = sum where basis = Estimated
energySpend     = sum of rounded entry costs
```

Verified aggregates use only valid stretches whose closing entry is in `pLogs`:

```text
verifiedDistance   = sum of their stretchDistance
verifiedEnergy     = sum of their stretchEnergy
verifiedEnergyCost = sum of their stretchCost
verifiedEfficiency = verifiedDistance / verifiedEnergy, or null
```

Then:

```text
mileageDistance = sum of distance where fillType != Ride only
provisionalEfficiency = mileageDistance / eligibleEnergy, or null
efficiencyUsed        = verifiedEfficiency ?: provisionalEfficiency
efficiencyBasis       = Verified / Provisional / Not enough data

simpleEnergyCostPerKm   = energySpend / mileageDistance, or null
verifiedEnergyCostPerKm = verifiedEnergyCost / verifiedDistance, or null
energyCostPerKmUsed     = verifiedEnergyCostPerKm ?: simpleEnergyCostPerKm
energyCostBasis         = Verified / Provisional / Not enough data

batteryWearInPeriod = mileageDistance * batteryWearCostPerKm
runningCostPerKm    = energyCostPerKmUsed + batteryWearCostPerKm
totalRunningCost    = energySpend + batteryWearInPeriod
```

Fleet totals, EV-vs-petrol savings, maintenance-per-km, and the weighted average cost per km use the same mileage-eligible distance for their denominators. Displayed total distance still includes Ride-only rows, so history and odometer totals remain complete.

`totalRunningCost` and `runningCostPerKm` answer different questions. The per-km rate uses verified energy cost, while the total includes every saved entry's energy/fuel cost, including a baseline or partial fill whose cost is not part of a verified stretch. This is why the reference total is ₹477.75 while the rate is ₹1.79/km.

Maintenance:

```text
maintenanceSpend      = sum of maintenance amounts in the period
maintenanceCostPerKm  = maintenanceSpend / distance, or null
allInCostPerKm        = runningCostPerKm + maintenanceCostPerKm, or null
```

Maintenance is not folded into `runningCostPerKm`; it is reported separately unless the all-in view is explicitly requested.

Other period fields:

- `avgPricePaid = energySpend / energyAdded` (per vehicle, so units are consistent).
- `avgConsumptionPer100Km = 100 / verifiedEfficiency`, or null.
- `shareMeasuredVerifiedKm = measured verified km / verified km * 100`.
- `measuredOnlyEfficiency` and `estimatedOnlyEfficiency` split verified stretches by basis.
- `bestEfficiency`, `worstEfficiency`, and `latestStretchEff` use verified stretch efficiency values.

## Fleet totals and savings

`CalcEngine.fleetTotals(stats)` aggregates the selected period stats:

```text
fleet distance       = sum of vehicle distance
electricity spend    = sum of EV energy spend
petrol spend         = sum of petrol energy spend
battery wear         = sum of vehicle wear in period
running cost         = electricity + petrol + battery wear
maintenance spend    = sum of maintenance spend
fleet running ₹/km   = distance-weighted average of each vehicle's runningCostPerKm
```

Only vehicles with a non-null `runningCostPerKm` and positive distance participate in the weighted average. The most economical vehicle is the one with the lowest `runningCostPerKm` among those with a basis.

EV-vs-petrol savings:

```text
evCostPerKm     = distance-weighted EV running cost per km
petrolCostPerKm = distance-weighted petrol running cost per km
savings         = (petrolCostPerKm - evCostPerKm) * evDistance
```

`evCostPerKm` and `petrolCostPerKm` are `null` when no qualifying distance exists. Savings are `null` if either side lacks a basis or EV distance is zero; the UI does not invent a comparison. A negative result is possible and is shown honestly.

The comparison uses **running cost** (energy/fuel plus battery wear), not fuel price alone. Battery wear is relevant to the EV total and is not hidden to make the comparison look better.

## Maintenance reminders

For each maintenance record:

```text
hasReminder = nextDueDate != null || nextDueKm != null
daysLeft    = days between referenceDate and nextDueDate, or null
kmLeft      = nextDueKm - currentOdometer, or null
```

The latest record per `(vehicleId, category)` is selected by date then insertion order. A record with a reminder that is not the latest in its category is marked **Completed**. This automatically retires older reminders when a newer service record is logged.

For the latest pending record:

- **Overdue** if `daysLeft < 0` or `kmLeft < 0`.
- **Due Soon** if not overdue and `daysLeft <= warnDays` or `kmLeft <= warnKm`.
- **OK** otherwise.
- **Logged** if it has no reminder. Logged records are not pending.

The nearest reminder per vehicle sorts pending records by status rank (Overdue, Due Soon, OK) and then by `daysLeft`, with date-less reminders after date-based ones. The worker only notifies for Overdue and Due Soon, and skips archived vehicles.

### Derived service schedules (Chunk 3, v5.7.0)

A vehicle without a manual next-due value can still have a reminder derived from its own reference record:

```text
reference/maintenance/service_interval_value + service_interval_unit
    km        -> everyKm (as published)
    miles     -> everyKm = value x 1.609344 (conversion stated in the UI)
    hours     -> everyHours
    anything else -> ignored; never treated as km
service_interval_months -> everyMonths (calendar months, not fixed days)
```

- A saved `maintenance_schedules` row replaces the reference interval for that vehicle. It may set `everyKm`, `everyDays`, `everyMonths`, or any combination; an empty field drops that threshold. Removing the row returns the vehicle to its reference interval.
- The category defaults from the reference record: an interval summary or oil grade that mentions oil binds to **Oil Change**, otherwise **Routine service**. The binding is shown and editable.
- Baseline = the latest maintenance record for that vehicle in the bound category, unless the user saved an explicit start date/odometer in the schedule row.
- `nextDueKm = baselineOdometer + everyKm`; `nextDueDate = baselineDate + months/days`; `nextDueHours = baselineOdometer + everyHours`.
- Status uses the existing Overdue/Due Soon/OK rule with `settings.warnKm` and `settings.warnDays`. For hour-based service the same numeric `warnKm` threshold is used as an hours allowance.
- Without an interval, or without the baseline that interval needs, the plan reports `started = false` with a specific reason. It never invents a due date or odometer.
- Derived reminders feed the Maintenance schedule card, the Home attention list and vehicle card warning, and the notification worker. A derived reminder is suppressed when a manual pending reminder already covers the same vehicle and category.

The notification worker builds both reminder sources through `MaintenanceReminderPlanner`, keys each reminder (`manual:<entryId>` or `schedule:<vehicleId>`) and stores a signature (`status | dueDate | dueKm`) in DataStore. A notification is posted only when the signature is new, and cancelled when the key disappears or resolves. Day counters are excluded from the signature so an overdue job is not re-notified every morning. Tapping the notification body opens Maintenance; the Done action opens a prefilled, fully editable completion form and writes nothing until Save. Prefill uses the schedule interval and the reference record's published oil/filter fields only; amount stays empty.

Km-based reminders use the latest odometer in a non-error usage entry. The app does not estimate today's odometer from the calendar or a daily plan.

## Calibration curve

Calibration points are filtered by vehicle and sorted by voltage. For a voltage `V`:

- No points: percentage `null`, `missingCurve = true`, `outOfRange = true`.
- `V <= first.voltage`: return first percentage; `outOfRange = V < first.voltage`.
- `V >= last.voltage`: return last percentage; `outOfRange = V > last.voltage`.
- Between two points: linear interpolation.
- Duplicate voltage pair: interpolation returns the lower point's percentage; the calibration check flags `ERROR: Duplicate voltage for vehicle`.
- A flat or falling percentage curve: flagged `CHECK: Battery % does not rise with voltage`.
- Out-of-range voltage on a usage entry: CHECK; the clamped value is still used.

A missing curve for a voltage-derived entry is ERROR. A missing curve for a metered entry does not matter because no interpolation is needed.

## Data quality model

| Status | Meaning | Calculation participation |
|---|---|---|
| `OK` | Complete and within plausibility bands | Included |
| `CHECK` | Calculated but unusual; message explains why | Included and flagged |
| `ERROR` | Missing mandatory data, impossible value, rollback, or missing calibration | Excluded from calculations; retained in history |

The UI blocks saving a new entry whose preview would be ERROR. Existing ERROR records can be edited or deleted. The Usage Log lists ERROR records so the user can fix them.

## Number handling and formatting

- Dates are ISO `yyyy-MM-dd`.
- Numeric text parsing rejects NaN, infinities, and locale-dependent grouping. The editable number field accepts a decimal dot and treats blank as null.
- Calculations use full `Double` precision.
- Per-entry costs are rounded to two decimals with the JS-compatible `jsRound2`.
- Display precision varies by field: quantities to three decimals, prices and money to two, distances and efficiencies as appropriate. Display rounding never feeds back into stored data.

## Verification reference values

The synthetic demo dataset produces the following values in the `all` period. These are asserted by `CalcEngineTest` and `VerificationSuiteTest`.

| Metric | Value |
|---|---:|
| Demo EV 1 verified distance | 254.0 km |
| Demo EV 1 verified wall energy | 5.43 kWh |
| Demo EV 1 verified efficiency | 46.7 km/kWh |
| Demo EV 1 all-time average km/charge | 163.5 km |
| Demo EV 1 max running capacity | 408,742 km |
| Demo EV 1 age capacity | 38,325 km |
| Demo EV 1 distance considered | 38,325 km |
| Demo EV 1 battery price | ₹62,400 |
| Demo EV 1 battery wear | ₹1.63/km |
| Demo EV 1 verified energy cost | ₹0.16/km |
| Demo EV 1 running cost | ₹1.79/km |
| Demo EV 1 total running cost | ₹477.75 |
| Demo EV 2 fallback km/charge | 70 km |
| Demo EV 2 battery wear | ₹0.70/km |
| Petrol partial-refill stretch | 62.0 km/L |
| Voltage interpolation at 60.0 V | 55.0% |

### Why ₹477.75 is not ₹1.79 × 254

₹477.75 is the **period total**:

```text
all energy spend in the period (₹64.19) + battery wear for period distance (₹413.56)
```

₹1.79/km is the **unit rate**:

```text
verified energy cost per km (₹0.16) + battery wear per km (₹1.63)
```

The period total includes the baseline full-charge cost, which is not part of a verified stretch. The unit rate uses only verified stretch costs. Both figures are correct for their definitions, and the UI labels them separately.

## Preserved edge cases

The engine intentionally preserves these reference behaviours:

- A partial charge/refill never produces its own mileage result.
- A full fill with `includeInMileage = false` is not a boundary and contributes no energy to the denominator.
- A rollback is ERROR and breaks the current interval; the next full fill starts fresh.
- A first reading far above the initial odometer is a zero-distance baseline with a CHECK note.
- A missing price is a CHECK with zero cost, not an ERROR.
- An implausible stretch is flagged and excluded from averages only when the setting says so.
- The latest service record in a category retires older reminders as Completed.
- Reminders use only the latest logged odometer.
- Historical tariffs are date-effective and do not rewrite past costs.
- The `last_30` and `last_90` windows include both endpoints.


## Battery generations and replacements (Milestone 8, unreleased)

- **Generation model.** Legacy vehicles, usage entries and calibration points
  are generation 1. A battery replacement record (stored with `generation >= 2`)
  starts the next generation on the vehicle, updates the active battery capacity
  and baseline full-charge metadata, and clears the active-generation
  full-charge observation without rewriting any old usage or calibration rows.
- **Historical isolation.** `CalcEngine`, `BatteryHealth`, `AdaptiveCalibration`
  and `HistoryAnalytics` filter usage/calibration observations by the requested
  generation. Earlier generations keep their recorded capacity (via replacement
  `previousCapacityKwh`, falling back to vehicle capacity for legacy rows) and
  their original curves/observations; the active generation drives current
  dashboard, quick-entry, calibration and range calculations.
- **History analytics filter.** Analytics can show **All generations** or one
  generation. The selected filter is a local-only DataStore preference; it does
  not alter stored records, backups, sync, or calculations. Inventory/summary
  calculations remain generation-scoped rather than blending old and replacement
  batteries.
- **Validation and compatibility.** Replacement dates, capacity > 0, baseline
  voltage > 0, non-negative odometer/cost, notes <= 2000 characters and
  `generation >= 2` are validated; owner-only shared replacement writes are
  enforced. Backup v9 and sync payload schema 1 carry optional replacements and
  generation fields; missing legacy values default to Gen 1/empty.
