# Database Schema

FleetPulse stores its authoritative data in a local Room database named `fleetpulse.db`. Small UI/onboarding preferences are stored separately in DataStore Preferences. Room remains the local source of truth; the optional Release 2 personal Firestore sync layer mirrors selected user records to `/users/{uid}/...` and is documented in [CLOUD_SYNC.md](CLOUD_SYNC.md), while Release 3 shared vehicles use the canonical `/sharedVehicles/{vehicleId}/...` route documented in [SHARING.md](SHARING.md). There is no FleetPulse server database or automatic Android cloud backup.

## Room database

- Database class: `com.fleetpulse.app.data.db.FleetDatabase`
- Database name: `fleetpulse.db`
- Current version: **15** in the Milestone 8 working tree (schema v14 shipped in FleetPulse 5.13.0/5.14.0; v5.14.0 Milestone 7 made no schema change; Milestone 8 adds v15 additively)
- Schema export: enabled (`exportSchema = true`)
- Exported schemas: `app/schemas/com.fleetpulse.app.data.db.FleetDatabase/1.json` … `15.json`
- KSP schema location: `app/schemas`
- Foreign keys: enabled by Room for declared relations
- Destructive migration on **downgrade** only: `fallbackToDestructiveMigrationOnDowngrade()`
- Upgrade migrations: `MIGRATION_1_2`, `MIGRATION_2_3`, `MIGRATION_3_4`, `MIGRATION_4_5`, `MIGRATION_5_6`, `MIGRATION_6_7`, `MIGRATION_7_8`, `MIGRATION_8_9`, `MIGRATION_9_10`, `MIGRATION_10_11`, `MIGRATION_11_12`, `MIGRATION_12_13`, `MIGRATION_13_14`, `MIGRATION_14_15`

`app/schemas/` is versioned source. It must remain tracked so schema changes can be reviewed. The build writes new schema JSON files through the KSP argument:

```kotlin
ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}
```

## Entity relationship overview

```text
vehicles (1) ──< usage_entries
    │
    ├──< maintenance_entries
    │
    ├──< calibration_points
    │
    ├──< reserve_events
    └──< maintenance_schedules (1 per vehicle)

price_history       (independent, matched by energySource + date)
app_settings        (single row, id = 1)
app_meta            (independent key/value metadata)
sync_records        (device-independent sync identity/tombstones; v9, sharedVehicleId v10)
shared_vehicles     (per-account shared vehicle mirror/cache; v10, composite PK v11)
shared_members      (cached active members per shared vehicle; v10)
shared_invitations  (cached invitations for shared vehicles; v10)
shared_sync_cursors (per shared vehicle/collection incremental cursors; v10)
```

`usage_entries`, `maintenance_entries`, `calibration_points`, and
`reserve_events` reference `vehicles.id` with `ON DELETE CASCADE`. Deleting a
vehicle therefore removes its dependent records. The UI protects this operation
by requiring confirmation and by keeping at least one vehicle in the fleet.

## Tables

### `vehicles`

| Column | SQLite type | Null | Notes |
|---|---|---:|---|
| `id` | `TEXT` | no | Primary key; user-visible stable ID such as `Vh1`; new IDs are suggested in sequence |
| `name` | `TEXT` | no | Display name |
| `type` | `TEXT` | no | Free-text type, such as `Electric Bike` or `Petrol Bike` |
| `energySource` | `TEXT` | no | `Electricity` or `Petrol` |
| `category` | `TEXT` | no | Broad class such as `two_wheeler`, `passenger`, `commercial`, `agricultural` |
| `subcategory` | `TEXT` | no | Refinement within the category, may be blank |
| `trackingBasis` | `TEXT` | no | `distance_km` or `operating_hours` |
| `referenceRecordId` | `TEXT` | yes | Bundled reference-database record ID, if chosen from the catalogue |
| `referenceDatabaseVersion` | `TEXT` | yes | Reference database version of that record |
| `referenceRawJson` | `TEXT` | yes | Raw catalogue record as JSON |
| `referenceOverridesJson` | `TEXT` | yes | User overrides applied to the catalogue record |
| `regNo` | `TEXT` | no | Registration or blank; demo uses `DEMO-0001` |
| `purchaseDate` | `TEXT` | no | ISO `yyyy-MM-dd`, or blank |
| `initialOdometer` | `REAL` | no | Odometer when tracking began |
| `initialOperatingHours` | `REAL` | yes | Starting operating hours for hours-tracked vehicles |
| `batteryCapacity` | `REAL` | yes | Usable kWh for an EV |
| `batteryRate` | `REAL` | yes | Replacement rate per kWh |
| `batteryLifeYears` | `REAL` | yes | Expected battery life in years |
| `chargeCycles` | `INTEGER` | yes | Expected full-charge cycles |
| `ratedKmPerCharge` | `REAL` | yes | Manufacturer/rated km per charge |
| `dailyKmPlan` | `REAL` | yes | Planned daily km for age-capacity modelling |
| `acquisitionPriceInr` | `REAL` | yes | EV vehicle cost (purchase price) for payback planning |
| `comparablePetrolKmL` | `REAL` | yes | km/L of the petrol vehicle used for payback comparison |
| `bepHorizonMonths` | `REAL` | yes | Legacy break-even horizon; persisted for compatibility but unused by payback |
| `ownershipModel` | `TEXT` | no | `conventional` or `baas`; default `conventional` (v14) |
| `batteryPurchasePriceInr` | `REAL` | yes | Rented battery purchase price (disclosed, excluded from BaaS upfront cost) (v14) |
| `batteryDepositInr` | `REAL` | yes | Initial BaaS battery deposit (v14) |
| `subscriptionPaymentInr` | `REAL` | yes | BaaS recurring payment amount (v14) |
| `subscriptionFrequency` | `TEXT` | yes | `monthly` / `quarterly` / `half_yearly` / `yearly` (v14) |
| `subscriptionDurationMonths` | `REAL` | yes | BaaS active duration; blank assumes full comparison period (v14) |
| `batteryReplacementResponsibility` | `TEXT` | yes | `owner` / `provider` / `shared` (v14) |
| `batteryReplacementOwnerSharePct` | `REAL` | yes | Owner share 0–100 for shared battery replacement (v14) |
| `petrolReferencePriceInr` | `REAL` | yes | Petrol alternative purchase price (v14) |
| `ownershipPeriodYears` | `REAL` | yes | Comparison/ownership period; blank uses labelled 5-year default (v14) |
| `evElectricityPriceInr` | `REAL` | yes | Editable EV electricity assumption (v14) |
| `petrolPriceInr` | `REAL` | yes | Editable petrol price assumption (v14) |
| `evAnnualMaintenanceInr` | `REAL` | yes | Estimated EV annual maintenance (v14) |
| `petrolAnnualMaintenanceInr` | `REAL` | yes | Estimated petrol annual maintenance (v14) |
| `evOtherAnnualCostInr` | `REAL` | yes | Other estimated EV annual running costs (v14) |
| `tankCapacity` | `REAL` | yes | Petrol tank capacity in litres (legacy field) |
| `tankCapacityLiters` | `REAL` | yes | Petrol/CNG tank capacity in litres |
| `cargoCapacityLiters` | `REAL` | yes | Cargo volume for commercial vehicles |
| `seatingCapacity` | `INTEGER` | yes | Seats |
| `wheelCount` | `INTEGER` | yes | Wheels |
| `axleConfiguration` | `TEXT` | yes | Free text such as `4x2`, may be blank |
| `powerKw` | `REAL` | yes | Engine/motor power in kW |
| `engineDisplacementCc` | `REAL` | yes | Engine displacement in cc |
| `torqueNm` | `REAL` | yes | Torque in Nm |
| `engineOilGrade` | `TEXT` | yes | Free text oil grade, may be blank |
| `color` | `TEXT` | no | Hex colour used in the UI |
| `notes` | `TEXT` | no | Free-text notes |
| `archived` | `INTEGER` | no | Boolean stored as 0/1 |
| `lastObservedFullChargeVoltage` | `REAL` | yes | Latest non-sample confirmed full-charge `voltsAfter` observation (v12) |
| `lastObservedFullChargeAt` | `INTEGER` | yes | Epoch millis of that observation; inferred when the source log has no timestamp (v12) |
| `calibrationRevision` | `INTEGER` | no | Increments on every explicit calibration curve change; default `0` (v12) |
| `calibrationUpdatedAt` | `INTEGER` | yes | Epoch millis of the last explicit calibration change (v12) |
| `originalFullChargeVoltage` | `REAL` | yes | Original/manual 100% reference; preserved across confirmed adaptive updates and reset by manual top-point changes (v12) |
| `isSample` | `INTEGER` | no | Boolean stored as 0/1; sample separation |

No secondary indices are declared. Queries order by `id`.

`Vehicle.isElectric` is a computed Kotlin property comparing `energySource` with `Electricity`; it is not a database column.

### `usage_entries`

| Column | SQLite type | Null | Default | Notes |
|---|---|---:|---|---|
| `id` | `TEXT` | no | — | Primary key; new entries use a UUID |
| `date` | `TEXT` | no | — | Local ISO `yyyy-MM-dd`; never UTC-converted |
| `vehicleId` | `TEXT` | no | — | FK to `vehicles.id`, cascade delete |
| `odometer` | `REAL` | yes | — | Reading in km; missing is ERROR |
| `fillType` | `TEXT` | no | — | `Full charge`, `Partial charge`, `Full tank`, `Partial refill`, `Ride only` |
| `energyAdded` | `REAL` | yes | — | Metered wall kWh or petrol litres |
| `voltsBefore` | `REAL` | yes | — | EV voltage before charging |
| `voltsAfter` | `REAL` | yes | — | EV voltage after a partial charge |
| `socBefore` | `REAL` | yes | — | Optional dashboard battery % before charging (0–100) |
| `socAfter` | `REAL` | yes | — | Optional dashboard battery % after a partial charge (0–100); `null` on a full charge means the engine applies 100% |
| `unitPrice` | `REAL` | yes | — | Explicit ₹/kWh or ₹/L; overrides tariff |
| `remarks` | `TEXT` | no | — | Free text; demo rows carry `[SAMPLE]` |
| `isSample` | `INTEGER` | no | — | Boolean 0/1 |
| `createdAt` | `INTEGER` | no | — | Epoch millis; tie-breaker for same-date ordering |
| `includeInMileage` | `INTEGER` | no | `1` | Boolean 0/1; eligibility for full-to-full mileage |
| `distanceKm` | `REAL` | yes | — | Explicit distance override in km; `null` = derive from odometer deltas |
| `hoursUsed` | `REAL` | yes | — | Operating hours for this entry; `null` = not an hours-tracked record |

Indices:

- `index_usage_entries_vehicleId` on `vehicleId`
- `index_usage_entries_date` on `date`

Foreign key: `vehicleId` → `vehicles.id` on delete cascade.

The `includeInMileage` column is the v1→v2 addition. It controls energy/fuel participation and boundary eligibility in the full-to-full calculation, not deletion or expense inclusion. The odometer distance between readings remains real travel and contributes to a stretch.

`distanceKm` and `hoursUsed` are the v2→v3 additions. Both are nullable and **null is meaningful**: `distanceKm = null` tells `CalcEngine` to derive distance from odometer deltas, and `hoursUsed = null` tells the usage log to show the odometer rather than operating hours. Backup restore preserves absent/null values exactly — it never coerces them to `0.0`, because `distanceKm = 0.0` would be read as an explicit zero-kilometre distance and `hoursUsed = 0.0` would replace the odometer with zero operating hours.

`socBefore` and `socAfter` are the v5→v6 additions. Both are nullable and optional. A missing value means "not recorded", never zero: a full charge with `socAfter = null` still evaluates as 100%, but the stored row is not rewritten to claim the person entered a reading.

### `maintenance_entries`

| Column | SQLite type | Null | Notes |
|---|---|---:|---|
| `id` | `TEXT` | no | Primary key; new entries use a UUID |
| `date` | `TEXT` | no | ISO `yyyy-MM-dd` |
| `vehicleId` | `TEXT` | no | FK to `vehicles.id`, cascade delete |
| `odometer` | `REAL` | no | Odometer at service |
| `category` | `TEXT` | no | Category used for reminder retirement |
| `description` | `TEXT` | no | Work performed |
| `amount` | `REAL` | no | Cost in ₹ |
| `nextDueDate` | `TEXT` | yes | Next due date |
| `nextDueKm` | `REAL` | yes | Next due odometer |
| `remarks` | `TEXT` | no | Free text |
| `isSample` | `INTEGER` | no | Boolean 0/1 |
| `createdAt` | `INTEGER` | no | Epoch millis; tie-breaker |

| `parts` | `TEXT` | yes | Free-text parts/checklist (v8); null until recorded |

Indices:

- `index_maintenance_entries_vehicleId`
- `index_maintenance_entries_date`

Foreign key: `vehicleId` → `vehicles.id` on delete cascade.

A record has a reminder if either `nextDueDate` or `nextDueKm` is non-null. The latest record per `(vehicleId, category)` is the only one whose reminder remains pending; older reminders are reported as `Completed`.

### `price_history`

| Column | SQLite type | Null | Notes |
|---|---|---:|---|
| `id` | `TEXT` | no | Primary key |
| `energySource` | `TEXT` | no | `Electricity` or `Petrol` |
| `effectiveFrom` | `TEXT` | no | ISO date from which the price applies |
| `price` | `REAL` | no | ₹/kWh or ₹/L |
| `note` | `TEXT` | no | Free text |
| `isSample` | `INTEGER` | no | Boolean 0/1 |

Indices:

- `index_price_history_energySource`
- `index_price_history_effectiveFrom`

No foreign key. Prices are historical: the effective price for an entry is the latest row for the same source whose `effectiveFrom <= entry.date`. Adding a newer tariff does not rewrite older entries. Sample tariffs are retained while genuine usage still depends on them, so removal of sample data does not change historical costs.

### `calibration_points`

| Column | SQLite type | Null | Notes |
|---|---|---:|---|
| `id` | `TEXT` | no | Primary key |
| `vehicleId` | `TEXT` | no | FK to `vehicles.id`, cascade delete |
| `voltage` | `REAL` | no | Pack voltage |
| `percent` | `REAL` | no | Battery percentage at that voltage |
| `note` | `TEXT` | no | Free text |
| `isSample` | `INTEGER` | no | Boolean 0/1 |
| `recordedAt` | `INTEGER` | yes | Epoch millis when the point was saved; `NULL` for rows that predate schema v7 |

Index: `index_calibration_points_vehicleId`.

The engine sorts points by voltage and interpolates linearly. Duplicate voltages and flat/falling curves are flagged in the evaluation result. Calibration is only used for voltage-derived EV energy.

### `reserve_events`

Odometer readings taken when a liquid-fuel vehicle reached reserve. Kept
separate from `usage_entries` on purpose: a reserve reading is never a
full-tank fill, so it cannot open, close or distort a full-to-full stretch.

| Column | SQLite type | Null | Notes |
|---|---|---:|---|
| `id` | `TEXT` | no | Primary key |
| `vehicleId` | `TEXT` | no | FK to `vehicles.id`, cascade delete |
| `date` | `TEXT` | no | Local ISO `yyyy-MM-dd` |
| `odometer` | `REAL` | no | Odometer at reserve |
| `remarks` | `TEXT` | no | Free text, may be blank |
| `isSample` | `INTEGER` | no | Boolean 0/1 |
| `createdAt` | `INTEGER` | no | Epoch millis; breaks ties between same-date readings |

Indices: `index_reserve_events_vehicleId`, `index_reserve_events_date`.

Two consecutive readings form one interval. Eligible refills with
`includeInMileage = true` whose dates fall in `(first.date, second.date]` are
the denominator. The calculation rules are in
[CALCULATION_LOGIC.md](CALCULATION_LOGIC.md#reserve-to-reserve-mileage).

### `app_settings`

Single-row table with `id = 1`.

| Column | SQLite type | Null | Kotlin default | Notes |
|---|---|---:|---|---|
| `id` | `INTEGER` | no | `1` | Primary key; the app writes `id = 1` |
| `chargerEfficiency` | `REAL` | no | `89.0` | Percent; converted to a fraction in the engine |
| `maxPlausibleDistance` | `REAL` | no | `250.0` | km gap warning/baseline threshold |
| `excludeImplausible` | `INTEGER` | no | `true` | Boolean 0/1 |
| `warnDays` | `INTEGER` | no | `14` | Reminder due-soon days |
| `warnKm` | `INTEGER` | no | `200` | Reminder due-soon km |
| `chartStartMonth` | `TEXT` | no | `2026-10` | `yyyy-MM` chart window start |
| `evPlausibleMin` | `REAL` | no | `10.0` | Lower EV efficiency bound, km/kWh |
| `evPlausibleMax` | `REAL` | no | `80.0` | Upper EV efficiency bound, km/kWh |
| `petrolPlausibleMin` | `REAL` | no | `20.0` | Lower petrol efficiency bound, km/L |
| `petrolPlausibleMax` | `REAL` | no | `90.0` | Upper petrol efficiency bound, km/L |
| `lowEfficiencyWarningPct` | `REAL` | no | `20.0` | Shortfall below rated mileage that raises the dashboard inspection hint |
| `maintenanceCategories` | `TEXT` | no | newline list | Custom + default categories |
| `reservePercent` | `REAL` | no | `15.0` | Range reserve percentage held back before charge/refuel recommendations; valid 0–50 (v13, v5.12.0) |
| `solarChargingEnabled` | `INTEGER` | no | `0` | Whether home rooftop solar charging assumptions apply (v14) |
| `solarPrimarilySolar` | `INTEGER` | no | `0` | Label for primarily-solar home charging (v14) |
| `solarSharePercent` | `REAL` | yes | — | Share of home charging from solar, 0–100 (v14) |
| `solarGridTariffInr` | `REAL` | yes | — | Applicable grid tariff for solar estimates (v14) |
| `solarCostPerKwhInr` | `REAL` | yes | — | Optional solar generation/opportunity cost; blank = ₹0 direct payment labelled (v14) |

The plausibility bounds compare the engine's full-to-full efficiency value: km/kWh for EV, km/L for petrol. The labels in the settings UI describe them as efficiency bands. They are not consumption-per-100-km values.

Default maintenance categories:

```text
Routine service
Repair
Tyres
Brakes
Battery / Charger
Chain / Drive
Electricals
Accessories
Other
```

`SettingsEntity.categoryList()` trims and drops blank lines. The stored text remains newline-separated.

### `app_meta`

| Column | SQLite type | Null | Notes |
|---|---|---:|---|
| `key` | `TEXT` | no | Primary key |
| `value` | `TEXT` | no | Metadata value |

Currently used for:

- `restoredAt` — epoch millis set after a successful full restore.

The table is not a general user-facing setting store. It is intentionally separate from `app_settings`. It is local-only and never synchronised.

### `sync_records` (v9; `sharedVehicleId` added v10)

Local sync metadata for selected user records. The entity tables keep their existing primary keys and relationships; `syncId` is the stable, device-independent Firestore document ID. See [CLOUD_SYNC.md](CLOUD_SYNC.md) for mapping and lifecycle details.

| Column | SQLite type | Null | Notes |
|---|---|---:|---|
| `syncId` | `TEXT` | no | Primary key; generated 32-hex UUID, or literal `settings` for the singleton settings row |
| `entityType` | `TEXT` | no | One of `vehicles`, `usageEntries`, `maintenanceEntries`, `maintenanceSchedules`, `priceHistory`, `calibrationPoints`, `reserveEvents`, `settings` |
| `localId` | `TEXT` | no | Current Room primary key; unique together with `entityType` |
| `ownerUid` | `TEXT` | yes | Firebase UID that owns the cloud copy; `NULL` for local-only/guest rows |
| `createdAt` | `INTEGER` | no | Epoch millis; creation time (copied from row timestamp where available) |
| `updatedAt` | `INTEGER` | no | Epoch millis; last local modification time |
| `createdBy` | `TEXT` | yes | Author marker (UID or local device author) |
| `lastModifiedBy` | `TEXT` | yes | Author of the most recent edit |
| `syncState` | `TEXT` | no | `LOCAL`, `PENDING`, `SYNCED`, or `FAILED` |
| `deleted` | `INTEGER` | no | Boolean 0/1 tombstone marker |
| `deletedAt` | `INTEGER` | yes | Epoch millis when tombstoned |
| `schemaVersion` | `INTEGER` | no | Cloud payload schema version (currently `1`) |
| `remoteRevision` | `INTEGER` | no | Last confirmed server revision for optimistic concurrency |
| `basePayloadJson` | `TEXT` | yes | Canonical last-synced payload used as the three-way merge base |
| `payloadHash` | `TEXT` | yes | SHA-256 content hash for idempotent retries |
| `lastError` | `TEXT` | yes | User-safe last error message for `FAILED` rows |
| `sharedVehicleId` | `TEXT` | yes | Release 3: non-null when the record belongs to canonical shared vehicle `sharedVehicleId`; null for personal/private records |

Indices: unique `(entityType, localId)`; `syncState`; `ownerUid`; `sharedVehicleId` (v10). Sample rows (`isSample = 1`) are never given sync metadata. Deleting an owned record leaves a row here with `deleted = 1` so its cloud document can become a tombstone and stale devices cannot resurrect it; local-ID reuse moves that tombstone aside to a synthetic `localId` (`oldId#tombstone#syncId`) instead of reusing the cloud identity. First-sync conflict counts exclude the device-level `settings` row via `SyncEntityTypes.USER_COLLECTIONS`; it is not a user record.

### Sharing mirror tables (v10; `shared_vehicles` composite PK v11)

Room v10 adds four local-only sharing tables (`SharingEntities.kt`); they cache per-account sharing state and never upload as their own entity. See [SHARING.md](SHARING.md).

- **`shared_vehicles`** — composite primary key `(vehicleSyncId, memberUid)` in schema v11 (v10 used `vehicleSyncId` alone); columns `ownerUid`, `ownerDisplayName`, `role`, `status` (indexed; `ACTIVE`/`REVOKED`/`STOPPED`/`UNVERIFIED`), `sharingActive`, `joinedAt`, `updatedAt`, `lastError`; `memberUid` is indexed. The composite key keeps owner/editor/viewer rows separate when two accounts use the same device. `UNVERIFIED` is a read-only placeholder created when restoring a v8 backup shared row; sync replaces it with verified membership or marks it `REVOKED`. All four sharing mirror tables are cleared transactionally on restore (`SharedSyncCursorDao.deleteAll()` and related DAO resets).
- **`shared_members`** — composite primary key `(vehicleSyncId, uid)`; `role`, `displayName`, `active`, `joinedAt`, `updatedAt`, `invitedBy`; index on `vehicleSyncId`.
- **`shared_invitations`** — primary key `token`; `vehicleSyncId` (indexed), `role`, `invitedEmail`, `createdBy`, `createdAt`, `expiresAt`, `status`, `acceptedBy`, `acceptedAt`.
- **`shared_sync_cursors`** — composite primary key `(vehicleSyncId, entityType)`; incremental sync cursor value per shared collection.

## Migration history

### Version 1 → 2

Adds per-entry mileage eligibility:

```sql
ALTER TABLE usage_entries
ADD COLUMN includeInMileage INTEGER NOT NULL DEFAULT 1;
```

Existing rows default to included, preserving the pre-upgrade calculation behaviour. The migration is additive; no user data is dropped.

### Version 2 → 3

Universal vehicle support. Adds 16 columns — `category`, `subcategory`, `trackingBasis`, the four `reference*` provenance columns, `tankCapacityLiters`, `cargoCapacityLiters`, `seatingCapacity`, `wheelCount`, `axleConfiguration`, `powerKw`, `engineDisplacementCc`, `torqueNm`, `engineOilGrade` on `vehicles`, plus `distanceKm` and `hoursUsed` on `usage_entries`. Every new column is nullable or carries a default that reproduces pre-upgrade behaviour.

> **Correction (5.2.1):** this migration previously also executed
> `ALTER TABLE vehicles ADD COLUMN initialOperatingHours REAL`, which does not
> belong to schema 3 (the column is a v4 addition, absent from `3.json`). Any
> database upgrading from v2 therefore either failed schema validation at 2→3
> or crashed at 3→4 with `duplicate column name: initialOperatingHours`. The
> statement has been removed.

### Version 3 → 4

Adds the wizard-collected starting operating hours:

```sql
ALTER TABLE vehicles
ADD COLUMN initialOperatingHours REAL;
```

Nullable; existing users default to `null` and keep their previous behaviour. The migration first checks `PRAGMA table_info(vehicles)` and only alters when the column is missing, so a database that already carries the stray column written by the superseded 2→3 statement upgrades cleanly instead of crashing.

### Version 4 → 5

Payback planning inputs for electric vehicles — `acquisitionPriceInr`, `comparablePetrolKmL`, and the legacy `bepHorizonMonths` — on `vehicles`:

```sql
ALTER TABLE vehicles ADD COLUMN acquisitionPriceInr REAL;
ALTER TABLE vehicles ADD COLUMN comparablePetrolKmL REAL;
ALTER TABLE vehicles ADD COLUMN bepHorizonMonths REAL;
```

All nullable: existing vehicles keep working unchanged, and the payback estimate only appears once the inputs, tariffs and actual logged daily average are present. `bepHorizonMonths` is legacy data preserved for schema, backup and sync compatibility; the payback formula and UI no longer read or display it, and no migration removes it.

### Version 5 → 6

Optional dashboard battery percentages for EV charging logs:

```sql
ALTER TABLE usage_entries ADD COLUMN socBefore REAL;
ALTER TABLE usage_entries ADD COLUMN socAfter REAL;
```

Both columns are nullable, so every existing usage row keeps its exact voltage or metered-kWh behaviour. No value is backfilled or invented: `null` means the person did not record a dashboard percentage. The migration is additive and does not touch any other table.

### Version 6 → 7

Reserve-to-reserve readings, calibration timestamps and the low-efficiency
hint threshold:

```sql
CREATE TABLE IF NOT EXISTS reserve_events (
    id TEXT NOT NULL PRIMARY KEY,
    vehicleId TEXT NOT NULL,
    date TEXT NOT NULL,
    odometer REAL NOT NULL,
    remarks TEXT NOT NULL,
    isSample INTEGER NOT NULL,
    createdAt INTEGER NOT NULL,
    FOREIGN KEY(vehicleId) REFERENCES vehicles(id) ON DELETE CASCADE
);
CREATE INDEX index_reserve_events_vehicleId ON reserve_events(vehicleId);
CREATE INDEX index_reserve_events_date ON reserve_events(date);

ALTER TABLE calibration_points ADD COLUMN recordedAt INTEGER;
ALTER TABLE app_settings ADD COLUMN lowEfficiencyWarningPct REAL NOT NULL DEFAULT 20.0;
```

Everything is additive. `recordedAt` is nullable, so existing calibration rows
show **Not recorded** instead of a fabricated time. The threshold defaults to
the documented 20% so an existing settings row behaves exactly as before.

### Version 7 → 8

Adds per-vehicle service-schedule overrides and service-record completion parts:

- `ALTER TABLE maintenance_entries ADD COLUMN parts TEXT;` (nullable; existing rows stay `NULL`, and the migration checks `PRAGMA table_info(maintenance_entries)` first).
- Creates the `maintenance_schedules` table and its `vehicleId` index; full columns and semantics are under [`maintenance_schedules` (v8)](#maintenance_schedules-v8).

Everything is additive; existing rows keep their values and parts stay `null` until recorded. `MigrationTest` covers this v7→v8 step and the v6→v8 chain against SQLite and exported `8.json`.

### Version 8 → 9

Additive sync metadata for Release 2 personal Firestore synchronization:

- Creates `sync_records` and its unique `(entityType, localId)`, `syncState`, and `ownerUid` indices.
- Backfills one row per non-sample record in `vehicles`, `usage_entries`, `maintenance_entries`, `maintenance_schedules`, `price_history`, `calibration_points`, and `reserve_events` with a generated 32-hex UUID, `syncState = 'LOCAL'`, no owner, schema version 1, revision 0, and null base/hash/error. Creation/update timestamps are copied from existing row timestamps where available.
- Inserts the fixed metadata row `syncId = 'settings'`, `localId = '1'` if `app_settings` row 1 exists.
- Does not alter existing tables, primary keys, foreign keys, or sample rows.

`MigrationTest` covers v8→v9 backfill/sample exclusion/fixed settings and the v7→v9 chain against SQLite and exported `9.json`.

### Version 9 → 10

Additive Release 3 sharing metadata:

```sql
ALTER TABLE sync_records ADD COLUMN sharedVehicleId TEXT;
CREATE INDEX index_sync_records_sharedVehicleId ON sync_records(sharedVehicleId);
CREATE TABLE shared_vehicles (...);      -- keyed by vehicleSyncId, indices on memberUid/status
CREATE TABLE shared_members (...);       -- keyed by (vehicleSyncId, uid), index on vehicleSyncId
CREATE TABLE shared_invitations (...);   -- keyed by token, index on vehicleSyncId
CREATE TABLE shared_sync_cursors (...);  -- keyed by (vehicleSyncId, entityType)
```

No existing entity row or sync metadata value is changed; every existing personal row gets `sharedVehicleId = NULL` and stays on the personal route until its owner explicitly shares the vehicle. `MigrationTest` covers v9→v10 and validates exported `10.json`. See [SHARING.md](SHARING.md) for the sharing schema/flow.

### Version 10 → 11

Per-account shared membership metadata:

- Rebuilds `shared_vehicles` with composite primary key `(vehicleSyncId, memberUid)` instead of `vehicleSyncId` alone, copying existing rows unchanged and recreating the `memberUid` and `status` indices. Other sharing tables and all entity/sync rows are untouched.
- Allows the same device to hold independent owner/editor/viewer rows for the same canonical shared vehicle when two accounts sign in, preventing one account's sync from overwriting the other's role/status.
- `MigrationTest` covers v10→v11 (preserves existing shared membership rows and inserts a second account row for the same vehicle) and validates exported `11.json`. See [SHARING.md](SHARING.md).

### Version 11 → 12

Ageing-aware full-charge observations and calibration metadata (all additive):

- Adds five nullable/defaulted columns to `vehicles`: `lastObservedFullChargeVoltage REAL`, `lastObservedFullChargeAt INTEGER`, `calibrationRevision INTEGER NOT NULL DEFAULT 0`, `calibrationUpdatedAt INTEGER`, and `originalFullChargeVoltage REAL`.
- Existing vehicles keep null observations/reference and `calibrationRevision = 0`; usage history and calibration points are untouched, so old logs remain readable and are never recalculated.
- `MigrationTest` adds a v11→v12 case (preserves existing curves and history, verifies defaults, validates exported `12.json`).

### Version 12 → 13

Configurable range reserve (v5.12.0, additive):

- Adds `reservePercent REAL NOT NULL DEFAULT 15.0` to `app_settings` (`MIGRATION_12_13` guards with `columnExists` before `ALTER TABLE`). Existing settings, vehicles, history and sync metadata keep their values; every existing settings row defaults to 15%.
- `MigrationTest` adds a v12→v13 case (`migrate12To13_addsReservePercentWithDefaultAndKeepsSettings`) that preserves existing settings and checks the default; it validates exported `13.json` and passed with the full 9-test suite on `emulator-5554` on 2026-12-30.

### Version 13 → 14

Advanced cost ownership, petrol comparison and rooftop solar assumptions
(v5.13.0 Milestone 6, additive):

- Adds vehicle fields `ownershipModel TEXT NOT NULL DEFAULT 'conventional'`,
  nullable `batteryPurchasePriceInr`, `batteryDepositInr`,
  `subscriptionPaymentInr`, `subscriptionFrequency`,
  `subscriptionDurationMonths`, `batteryReplacementResponsibility`,
  `batteryReplacementOwnerSharePct`, `petrolReferencePriceInr`,
  `ownershipPeriodYears`, `evElectricityPriceInr`, `petrolPriceInr`,
  `evAnnualMaintenanceInr`, `petrolAnnualMaintenanceInr` and
  `evOtherAnnualCostInr`.
- Adds settings fields `solarChargingEnabled INTEGER NOT NULL DEFAULT 0`,
  `solarPrimarilySolar INTEGER NOT NULL DEFAULT 0`, nullable
  `solarSharePercent`, `solarGridTariffInr` and `solarCostPerKwhInr`.
- Existing vehicles/settings/history are preserved; legacy ownership defaults to
  conventional and solar defaults to disabled. Backup v8 and sync payload
  schema 1 carry these fields optionally and default safely when absent.
- `MigrationTest` adds a v13→v14 case preserving existing vehicle/settings/usage
  values and verifying defaults against exported `14.json`; the full 9-test
  suite passed on `emulator-5554` on 2026-12-30.

### Version 14 → 15

Battery replacement management (Milestone 8, additive, unversioned working tree):

- Adds `vehicles.currentBatteryGeneration INTEGER NOT NULL DEFAULT 1`,
  `usage_entries.batteryGeneration INTEGER NOT NULL DEFAULT 1`, and
  `calibration_points.batteryGeneration INTEGER NOT NULL DEFAULT 1`; all legacy
  rows become Gen 1.
- Creates `battery_replacements` (`id` PK, `vehicleId` FK cascade, `replacedOn`,
  nullable `odometer`, `generation` >= 2, nullable `previousCapacityKwh`,
  `newCapacityKwh`, `costInr`, `baselineFullChargeVoltage`, `notes` default empty,
  `isSample`, `createdAt`) with indices on `vehicleId` and `replacedOn`.
- `MIGRATION_14_15` guards every column with `columnExists` before `ALTER TABLE`;
  existing rows and sync metadata are preserved. `15.json` is exported. The
  instrumented v14→v15 test is compiled; connected execution remains pending.

`FleetDatabase` registers all migrations in `FleetPulseApp`:

```kotlin
Room.databaseBuilder(this, FleetDatabase::class.java, FleetDatabase.NAME)
    .addMigrations(
        FleetDatabase.MIGRATION_1_2,
        FleetDatabase.MIGRATION_2_3,
        FleetDatabase.MIGRATION_3_4,
        FleetDatabase.MIGRATION_4_5,
        FleetDatabase.MIGRATION_5_6,
        FleetDatabase.MIGRATION_6_7,
        FleetDatabase.MIGRATION_7_8,
        FleetDatabase.MIGRATION_8_9,
        FleetDatabase.MIGRATION_9_10,
        FleetDatabase.MIGRATION_10_11,
        FleetDatabase.MIGRATION_11_12,
        FleetDatabase.MIGRATION_12_13,
        FleetDatabase.MIGRATION_13_14,
        FleetDatabase.MIGRATION_14_15,
    )
    .fallbackToDestructiveMigrationOnDowngrade()
    .build()
```

Room migration tests live in `app/src/androidTest/java/com/fleetpulse/app/data/db/MigrationTest.kt` (`MigrationTest`: 10 tests covering v7→v8, v6→v8, v8→v9, v7→v9, v9→v10, v10→v11, v11→v12, v5.12.0 v12→v13, v5.13.0 v13→v14, and Milestone 8 v14→v15; **9/9 passed** on `emulator-5554` on 2026-12-30 for the first nine, and the new tenth compiles but connected execution is pending; run with `./gradlew :app:connectedDebugAndroidTest`; not part of CI or `scripts/verify.sh`). A future schema change must:

1. Increment the Room version.
2. Provide a non-destructive `Migration`.
3. Export the new schema JSON.
4. Add a migration test.
5. Update the backup compatibility notes if fields change.

## DataStore preferences

File: `fleetpulse_prefs` (Preferences DataStore, stored under the app's private `datastore` directory).

| Key | Type | Default | Meaning |
|---|---|---|---|
| `theme_mode` | String | `system` | `system`, `light`, or `dark` |
| `onboarding_complete` | Boolean | `false` | Whether first-run onboarding/choice has been completed |
| `onboarding_chip_dismissed` | Boolean | `false` | User dismissed the minimized setup chip; replaying onboarding resets it |
| `notifications_enabled` | Boolean | `true` | User preference for local service reminders |
| `filter_vehicle_id` | String | `ALL` | Last Dashboard vehicle filter |
| `filter_period_key` | String | `all` | Last Dashboard period filter key |
| `filter_custom_from` | String | `2026-01-01` | Custom period start (`yyyy-MM-dd`) |
| `filter_custom_to` | String | `2027-12-31` | Custom period end (`yyyy-MM-dd`) |
| `last_entry_mode` | String | `quick` | Last entry form mode opened from the Quick Entry action |
| `last_vehicle_id` | String | empty | Vehicle of the last saved usage entry; Quick Entry fallback |
| `notified_reminders` | String | empty | Encoded reminder keys/signatures last notified by the worker |

Release 2 sync settings are stored in the same DataStore through `SyncSettingsStore`:

| Key | Type | Default | Meaning |
|---|---|---|---|
| `cloud_sync_enabled` | Boolean | `true` | User preference for personal cloud sync (only active in configured builds) |
| `sync_ready_{uid}` | Boolean | `false` | Whether the first guest/cloud decision for that account was resolved |
| `sync_last_success_{uid}` | Long | `0` | Epoch millis of the last successful sync for that UID |
| `sync_cursor_{uid}_{entityType}` | Long | `0` | Incremental pull cursor (server timestamp millis) per UID and collection |

These per-UID keys isolate accounts on the same device. External/account-deletion reset also uses a `sync_reset_marker` preference. `AppPreferencesState.loaded` is not persisted. It is false until DataStore emits its first value and is used to avoid flashing the onboarding screen during startup.

## `maintenance_schedules` (v8)

One optional row per vehicle; no row means the reference record drives the schedule.

| Column | Type | Null | Notes |
|---|---|---|---|
| `vehicleId` | `TEXT` | no | Primary key; FK to `vehicles.id` (`ON DELETE CASCADE`) |
| `category` | `TEXT` | no | Maintenance category this interval applies to |
| `everyKm` | `REAL` | yes | User distance interval |
| `everyDays` | `INTEGER` | yes | User day interval |
| `everyMonths` | `INTEGER` | yes | User month interval |
| `baselineDate` | `TEXT` | yes | Optional start date for used vehicles |
| `baselineOdometer` | `REAL` | yes | Optional start odometer |
| `source` | `TEXT` | no | `user` for saved overrides |
| `updatedAt` | `INTEGER` | no | Epoch millis |

Index: `index_maintenance_schedules_vehicleId`.

`MIGRATION_7_8` adds this table and `maintenance_entries.parts` additively; existing rows are untouched. Instrumented Room tests in `app/src/androidTest/.../MigrationTest.kt` run the v7→v8 migration, the v6→v8 chain, the v8→v9/v7→v9 sync-metadata migrations, v9→v10 sharing metadata, v10→v11 per-account shared membership, v11→v12 vehicle metadata defaults, v12→v13 reserve default, and v13→v14 ownership/petrol/solar defaults against SQLite and exported schema JSON (**9/9 passed** on `emulator-5554`, 2026-12-30).

## Backup mapping

JSON v9 (`format: "fleetpulse-backup"`, `version: 9`) maps to the tables as follows (Milestone 8 adds optional `data.batteryReplacements` and generation fields; the reader still accepts native versions 1–8 plus legacy v4 web-state files, defaulting absent generation fields to Gen 1 and replacements to empty).

| JSON section | Table |
|---|---|
| `data.vehicles` | `vehicles` |
| `data.usageEntries` | `usage_entries` |
| `data.maintenanceEntries` | `maintenance_entries` |
| `data.priceHistory` | `price_history` |
| `data.calibration` | `calibration_points` |
| `data.reserveEvents` | `reserve_events` |
| `data.maintenanceSchedules` | `maintenance_schedules` |
| `maintenanceEntries[].parts` | `maintenance_entries.parts` |
| `data.settings` | `app_settings` |
| `data.batteryReplacements` | `battery_replacements` (optional, v9; empty for older backups) |
| `data.syncRecords` | `sync_records` (optional, v8; tombstones excluded) |

`app_meta` and the four v10 sharing mirror tables (`shared_vehicles`, `shared_members`, `shared_invitations`, `shared_sync_cursors`) are not exported; sharing mirrors are cleared on restore and rebuilt from the server on next sync. `syncRecords` carries `syncId`, `entityType`, `localId`, optional `ownerUid`, timestamps/authors, schema version, remote revision, base payload JSON, payload hash, and optional `sharedVehicleId` (v8+ Release 3). Missing `syncRecords` (v1–v7) yields no supplied sync metadata; restore still generates fresh sync IDs for rows and marks them pending for the active account. Duplicate/malformed sync metadata is filtered safely.

Restore is a full replacement in one Room transaction: existing vehicles/usage/etc. not present in the backup are removed (dropped owned rows become sync tombstones, guest drops do not), so current data disappears by design. It is blocked locally while any account on the device has an `ACTIVE`, `REVOKED`, or restored `UNVERIFIED` shared vehicle. A restored row with supplied `sharedVehicleId` keeps its stable ID and gets a read-only `UNVERIFIED` `VIEWER` membership placeholder for its supplied account pair so shared history remains visible without write access; after restore the ViewModel triggers shared sync, which adopts unowned restored shared rows on initial/incremental/pure-download sync and reconciles real membership (active role/status or `REVOKED` with pending rows failed but data kept). See [CLOUD_SYNC.md](CLOUD_SYNC.md) for restore/tombstone planning. After a successful restore, `restoredAt` is written. `includeInMileage` is exported when present and defaults to `true` on import when missing, including legacy v4 files. `socBefore` and `socAfter` are exported only as numbers (or `null`) and are restored as `null` when absent, so older backups do not invent battery readings. `reserveEvents` is absent in v1–v5 backups and imports as an empty list; `maintenanceSchedules` is absent in v1–v6 backups and imports as an empty list; `maintenanceEntries[].parts` is absent/null in older backups and stays `null`. v7 backups still import fully without `syncRecords`. `calibration.recordedAt` is exported as `null` when a point has no timestamp, and `settings.lowEfficiencyWarningPct` defaults to `20.0` when an older backup omits it. Vehicle ageing/calibration metadata (`lastObservedFullChargeVoltage`, `lastObservedFullChargeAt`, `calibrationRevision`, `calibrationUpdatedAt`, `originalFullChargeVoltage`) is optional in backup v8: exports include it, while older v1–v8 backups without these keys restore null/default metadata (`calibrationRevision = 0`). Milestone 8 backup v9 adds optional `data.batteryReplacements` and generation fields on vehicles/usage/calibration, defaulting to Gen 1 and empty replacements for older backups. New Milestone 6 vehicle ownership/petrol-comparison fields and settings solar fields are also optional in backup v8: exports include them, and older or partial backups default to `ownershipModel = "conventional"`, null numeric assumptions, and disabled solar assumptions.

Nullable numeric fields (`odometer`, `distanceKm`, `hoursUsed`, `energyAdded`, `socBefore`, `socAfter`, …) are written as JSON `null` when absent and are restored as `null`. The parser never substitutes `0.0` for a missing value, so a round trip preserves the "no explicit distance" signal that odometer-based distance derivation depends on. The same applies to nullable string fields (`axleConfiguration`, `engineOilGrade`, `subcategory`, `reference*`): JSON `null` stays `null`, and the literal text `"null"` that restores before 5.2.2 wrote into those columns is read back as absent, so re-importing an affected backup clears it.

The backup writer identifies itself with:

```text
"app": "FleetPulse Android 5.14.0"
```

The value is generated from `BuildInfo.VERSION_NAME`, so it follows the current app version automatically. The sample shows the 5.14.0 build; the Milestone 8 working tree writes backup format **v9** and Room schema **v15** (FleetPulse 5.14.0/5.13.0 used backup v8 and Room schema **v14** with additive vehicle ownership/petrol-comparison and solar settings columns; v5.12.0 used schema **v13** adding `app_settings.reservePercent`; v5.11.0/v5.10.0/v5.9.0 used v8 backup / Room v12); backups remain traceable to the version that wrote them. v5.14.0 Milestone 7 adds no backup or schema fields; History analytics display preferences are local DataStore values excluded from backups. Unset Milestone 6 nullable vehicle/settings fields are omitted from sync payloads (decode defaults to null), while backup exports include them optionally.

CSV exports are evaluated views, not backups. They contain computed fields and should not be imported as a restore source.

## Storage and security notes

- The database is stored in the app's private internal storage and is protected by the Android app sandbox and device storage encryption.
- FleetPulse does **not** use SQLCipher or application-level database encryption. A rooted device or a backup of the app's private data can expose the database, as with most local Android databases.
- Android auto-backup is disabled (`android:allowBackup="false"`), so the database is not copied to Google's auto-backup service.
- Exported JSON and CSV files are outside the app's sandbox once the user chooses a destination. Their protection is the responsibility of the destination and the user.
- The app declares `INTERNET` for optional documented uses: anonymous vehicle-reference updates, latest-stable-release metadata/`update-manifest.json` checks, and an explicit on-tap verified update APK download against this project's public GitHub repository; optional Google sign-in through Credential Manager/Firebase Authentication when the build includes `app/google-services.json` and the user chooses to sign in; and Release 2 personal Firestore sync / Release 3 shared-vehicle Firestore sync of selected user records when signed in, enabled, and configured. The GitHub request paths send no user data, legacy releases without a manifest still show only a validated release link, and no APK is downloaded or installed automatically or silently. `REQUEST_INSTALL_PACKAGES` exists only to hand a verified APK to Android's system installer. See [PRIVACY.md](../PRIVACY.md), [FIREBASE_SETUP.md](FIREBASE_SETUP.md), [CLOUD_SYNC.md](CLOUD_SYNC.md), and [SHARING.md](SHARING.md).
- Room is a single device-level database. Sync ownership metadata and per-account shared membership rows (`shared_vehicles` composite key in v11) let the UI hide another signed-in account's private rows and isolate its pending/failed shared edits, but local rows survive sign-out and are not separately encrypted per account; see [CLOUD_SYNC.md](CLOUD_SYNC.md) §7.
- Never commit a real `fleetpulse.db`, exported backup, CSV, or screenshot containing personal data.
