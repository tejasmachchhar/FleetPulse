# Cloud Synchronization (Release 2)

This document is the authoritative design and operations reference for
FleetPulse's optional personal Firebase Cloud Firestore synchronization. It
covers the cloud data model, Room mapping, sync flow, offline queue, conflict
policies, account isolation, deletions/restore, Security Rules, schema
migration, performance/cost expectations, and what remains to be configured in
a real Firebase project. **Release 3 multi-user vehicle sharing** adds the
separate `/sharedVehicles/{vehicleId}` tree, invitation/member/role rules, and
shared sync routing documented in [SHARING.md](SHARING.md); the personal paths
below remain per-account and unchanged.

Related documents: [ARCHITECTURE.md](ARCHITECTURE.md) ·
[DATABASE_SCHEMA.md](DATABASE_SCHEMA.md) · [SHARING.md](SHARING.md) ·
[FIREBASE_SETUP.md](FIREBASE_SETUP.md) ·
[PRIVACY.md](../PRIVACY.md) · [SECURITY.md](../SECURITY.md) ·
[VERIFICATION.md](VERIFICATION.md).

## 1. Scope and guarantees

- **Room is still the local source of truth.** Every screen reads local
  repositories/DAOs and every calculation runs locally. Firestore is an
  optional sync and backup layer only.
- **Guest mode is unchanged and fully offline.** Without
  `app/google-services.json`, without Google sign-in, or with cloud sync
  switched off, the app never initializes Firestore sync.
- **Local saves never wait on the network.** Entity write + pending metadata
  are committed in one Room transaction; background work is scheduled
  separately and coalesced by WorkManager.
- **This personal path syncs only the signed-in account's own data.**
  Release 3 shared vehicles use the separate canonical
  `/sharedVehicles/{vehicleId}/...` paths and rules described in
  [SHARING.md](SHARING.md); they are never copied to another member's personal
  path.
- **Bundled reference data is excluded.** The vehicle reference database and
  `isSample` demo rows are never uploaded. `app_meta` is local-only.
- **No fabricated Firebase configuration.** Real cloud execution requires the
  user's own Firebase project and `app/google-services.json`, as described in
  [FIREBASE_SETUP.md](FIREBASE_SETUP.md).
- **Milestone 7 (v5.14.0) adds no sync or rules changes.** History analytics is a
  read-only projection over existing local rows; its date-range/vehicle/visibility/
  metadata display preferences are local-only DataStore values and are never encoded
  in sync payloads or backups. Room schema stays v14, backup stays v8 and sync payload
  schema stays version 1.

### Milestone 8 (unreleased working tree, schema v15 / backup v9)

- Adds `batteryReplacements` as a ninth synced collection (`vehicleSyncId`,
  `replacedOn`, `generation`, optional odometer/capacities/cost/baseline
  voltage, notes, createdAt) with optional generation fields on vehicle, usage
  and calibration payloads. Sync payload schema stays **1**; legacy payloads
  default to Gen 1 and missing replacement collections are empty.
- Shared `batteryReplacements` are **owner-only writes** (member-readable);
  generation metadata propagates through shared vehicle/child payloads with
  legacy defaults. Local `firestore.rules` allowlist/validate these fields and
  the full local rules suite **26/26 passed**; rules are **not deployed**.
- Room schema is **v15** (`MIGRATION_14_15`) and backup format is **v9**
  (optional replacements/generation fields, older backups import safely). All
  other Milestone 7 behavior and the published v5.14.0 baseline remain.

## 2. Cloud data model

All documents live under the signed-in account's private path:

```text
/users/{ownerUid}/{collection}/{docId}
```

`collection` is one of nine stable names shared by code and rules (Milestone 8 adds `batteryReplacements`):

| Collection | Source Room table | `docId` |
|---|---|---|
| `vehicles` | `vehicles` | stable record `syncId` |
| `usageEntries` | `usage_entries` | stable record `syncId` |
| `maintenanceEntries` | `maintenance_entries` | stable record `syncId` |
| `maintenanceSchedules` | `maintenance_schedules` | stable record `syncId` |
| `priceHistory` | `price_history` | stable record `syncId` |
| `calibrationPoints` | `calibration_points` | stable record `syncId` |
| `reserveEvents` | `reserve_events` | stable record `syncId` |
| `settings` | `app_settings` | fixed literal `settings` |

### Document envelope

Each Firestore document is a narrow, rules-validated envelope around a
canonical payload:

| Field | Type | Meaning |
|---|---|---|
| `ownerUid` | string | Firebase Auth UID; must equal the path UID |
| `entityType` | string | Must equal the collection name |
| `payload` | map | Versioned canonical record payload (empty map for tombstones) |
| `createdAt` | integer (epoch ms) | Client creation time; preserved across updates |
| `updatedAt` | integer (epoch ms) | Client modification time (not used for conflict decisions) |
| `createdBy` | string | UID/device author of the creation |
| `lastModifiedBy` | string | Must equal the authenticated UID on each write |
| `deleted` | boolean | Tombstone marker |
| `deletedAt` | integer or null | Required for tombstones, null for active records |
| `revision` | integer | Server-side optimistic concurrency token; starts at 1, increments by 1 per update |
| `schemaVersion` | integer | Payload schema version (currently `1`) |
| `contentHash` | string | SHA-256 of `"active:"`/`"deleted:"` + canonical JSON payload |
| `deviceId` | string | Random per-install label; not a hardware identifier |
| `serverUpdatedAt` | Firestore timestamp | `request.time` (server-controlled, used for incremental cursors and listeners) |

The rules require the exact envelope keys, require `serverUpdatedAt ==
request.time`, forbid changing `ownerUid`/`entityType`/`createdAt`/`createdBy`
on update, and require `revision == resource.data.revision + 1`.

### Payload mapping

`SyncEntityMapper` converts Room entities to/from `org.json` objects and then
to/from Firestore maps. Payloads omit local primary keys, `isSample`, and
device-local parent keys:

| Collection | Payload fields |
|---|---|
| `batteryReplacements` | `vehicleSyncId`, `replacedOn`, `generation`, optional `odometer`, `previousCapacityKwh`, `newCapacityKwh`, `costInr`, `baselineFullChargeVoltage`, `notes`, `createdAt` (Milestone 8; schema version 1 optional entity) |
| `vehicles` | `name`, `type`, `energySource`, `category`, `subcategory`, `trackingBasis`, `reference*` provenance fields, `regNo`, `purchaseDate`, `initialOdometer`, optional EV/ICE/spec/break-even numeric fields, `color`, `notes`, `archived`, optional ageing/calibration metadata `lastObservedFullChargeVoltage`, `lastObservedFullChargeAt`, `calibrationRevision`, `calibrationUpdatedAt`, `originalFullChargeVoltage` (v5.9.0 schema v12; legacy payloads default null/0), plus v5.13.0 Milestone 6 optional ownership/subscription/petrol-comparison fields (`ownershipModel` defaulting to `conventional`, `batteryPurchasePriceInr`, `batteryDepositInr`, `subscriptionPaymentInr`, `subscriptionFrequency`, `subscriptionDurationMonths`, `batteryReplacementResponsibility`, `batteryReplacementOwnerSharePct`, `petrolReferencePriceInr`, `ownershipPeriodYears`, `evElectricityPriceInr`, `petrolPriceInr`, `evAnnualMaintenanceInr`, `petrolAnnualMaintenanceInr`, `evOtherAnnualCostInr`; unset nullable Milestone 6 fields are omitted from encoded payloads) |
| `usageEntries` | `date`, `vehicleSyncId`, `odometer`, `fillType`, `energyAdded`, `voltsBefore`, `voltsAfter`, `socBefore`, `socAfter`, `unitPrice`, `remarks`, `includeInMileage`, `createdAt`, `distanceKm`, `hoursUsed` |
| `maintenanceEntries` | `date`, `vehicleSyncId`, `odometer`, `category`, `description`, `amount`, `nextDueDate`, `nextDueKm`, `remarks`, `createdAt`, `parts` |
| `maintenanceSchedules` | `vehicleSyncId`, `category`, `everyKm`, `everyDays`, `everyMonths`, `baselineDate`, `baselineOdometer`, `source`, `updatedAt` |
| `priceHistory` | `energySource`, `effectiveFrom`, `price`, `note` |
| `calibrationPoints` | `vehicleSyncId`, `voltage`, `percent`, `note`, `recordedAt` |
| `reserveEvents` | `vehicleSyncId`, `date`, `odometer`, `remarks`, `createdAt` |
| `settings` | `chargerEfficiency`, `maxPlausibleDistance`, `excludeImplausible`, `warnDays`, `warnKm`, `chartStartMonth`, `evPlausible*`, `petrolPlausible*`, `lowEfficiencyWarningPct`, `maintenanceCategories`, optional `reservePercent` (v5.12.0), plus optional Milestone 6 `solarChargingEnabled`, `solarPrimarilySolar`, `solarSharePercent`, `solarGridTariffInr`, `solarCostPerKwhInr` (unset Milestone 6 nullable solar fields omitted) |

Legacy nullable local fields map to JSON `null` and stay `null` on decode
(never coerced to zero), preserving the null-semantics contract in
[DATABASE_SCHEMA.md](DATABASE_SCHEMA.md) and decision D-004. Unset v5.13.0
Milestone 6 nullable vehicle/settings fields are omitted from encoded payloads
(and decode to null/defaults) so full payloads stay within Firestore's
1,000-expression rules evaluation budget.

Child records reference the parent vehicle by **`vehicleSyncId`**, not by a
local ID such as `Vh1`. The parent's `syncId` is resolved locally to the
device's `vehicles.id` when materialising. `maintenanceSchedules` has one row
per local vehicle; its `syncId` identifies the schedule document while its
`vehicleSyncId` anchors it to the vehicle. The singleton settings payload has
the fixed `docId = "settings"`.

### Room sync metadata (`sync_records`)

Room v9 adds one local table, `sync_records`, keyed by the stable `syncId`:

- `entityType`, `localId` (unique pair per record)
- `ownerUid` (null for local-only/guest records)
- `createdAt`, `updatedAt`, `createdBy`, `lastModifiedBy`
- `syncState` (`LOCAL`, `PENDING`, `SYNCED`, `FAILED`)
- `deleted`, `deletedAt` (local tombstones)
- `schemaVersion`, `remoteRevision`
- `basePayloadJson` (canonical last-synced payload used as the three-way merge base)
- `payloadHash`, `lastError`

The local entity tables are never rewritten with remote IDs. A local row's
primary key stays stable; `syncId` is the device-independent identity. Local
reuse of a deleted primary key moves the tombstone aside
(`"${localId}#tombstone#${syncId}"`) and gives the new row a fresh UUID so an
old deletion is never resurrected. Settings is the one exception with a fixed
cloud ID and explicit tombstone-recreation handling.

### Excluded data

- Bundled vehicle reference assets and `reference*` source cache files.
- `isSample = true` demo rows: `syncHook` skips them and migration backfills
  only non-sample rows.
- `app_meta`, DataStore UI preferences (theme, onboarding, filters, last
  vehicle, notification signatures), diagnostic logs, backups/CSV files.
- Account identity tokens, email, display name, and passwords are never
  uploaded to Firestore. Account link metadata stays in DataStore.

## 3. Sync architecture

### Components

| Component | Role |
|---|---|
| `data/sync/SyncEntities.kt` | Table metadata (`SyncRecord`), collection names, pull/push ordering, state constants |
| `data/sync/SyncEntityMapper.kt` | Entity ↔ payload encoding/decoding, canonical JSON, SHA-256 content hash, three-way field merge |
| `data/sync/CloudSyncGateway.kt` | Narrow cloud boundary: write with revision, fetch all/changes since, count, delete-account tree, foreground observer; transient/permanent errors |
| `data/cloud/FirestoreSyncGateway.kt` | Real Firestore implementation using transactions, server reads, pagination, aggregate count, server timestamps |
| `data/sync/SyncLocalStore.kt` / `RoomSyncLocalStore.kt` | Persists metadata, materialises remote entities, computes live payloads from Room rows, owns pending count/owner detach |
| `data/sync/SyncWriteHook.kt` | Atomic save/delete/vehicle-cascade hook called inside `FleetRepository` transactions |
| `data/sync/SyncEngine.kt` | Pull/push engine: initial sync, incremental sync, duplicates, three-way merge, conflict copies, tombstones |
| `data/sync/SyncManager.kt` | Session lifecycle, initial detection/decision, UI state, retry, sync-now, foreground listener, worker entry point |
| `data/sync/SyncWorker.kt` / `SyncScheduler` | WorkManager durable background sync and coalesced immediate sync |
| `data/sync/SyncSettingsStore.kt` | DataStore keys for enabled flag, per-UID ready flag, last-success time, per-UID/type cursors |
| `data/sync/SyncRestorePlanner.kt` | Pure backup-restore planning preserving sync IDs/tombstones/account isolation |
| `data/sync/SyncVisibility.kt` | Hides another signed-in account's owned local rows from views/snapshots/backups |
| `data/cloud/FirestoreCloudDataCleaner.kt` | Deletes `/users/{uid}` documents before Firebase Auth user deletion |

### Write path (local first)

1. A screen calls `MainViewModel` → `FleetRepository`.
2. For non-sample writes, `FleetRepository` writes the entity and calls
   `RoomSyncWriteHook` **inside the same Room transaction**.
3. The hook creates a `PENDING` `SyncRecord` stamped with the active owner UID
   (only when signed in, sync enabled, and initial setup complete), or marks an
   existing record `PENDING`; deletions create/update a tombstone metadata row.
4. If an owner is active, the hook asks `SyncManager` to enqueue coalesced
   WorkManager work. It performs **no network I/O** in the transaction.
5. UI observes Room flows and updates immediately. A pending record is already
   saved; sync status is shown only on the Account screen.

### Pull/push algorithm

`SyncEngine.syncIncremental(uid)`:

1. Claim unowned local guest records for this account and mark them `PENDING`
   (owned by another account is never claimed).
2. **Pull incrementally** in `PULL_ORDER` (`vehicles` first, then `settings`,
   `priceHistory`, child records, schedules). For each collection it reads
   documents with `serverUpdatedAt > cursor - 5 s` (overlap guards
   same-millisecond writes), in server order, filtered to `ownerUid == uid`.
   If a child arrives without a local parent vehicle, counters increment and
   the cursor is held at the previous value so the child can be materialised
   on a later run instead of being silently dropped.
3. **Push pending/failed records** for this account in `PUSH_ORDER`
   (`vehicles` before children, `settings` before child data). Writes are sent
   with `expectedRemoteRevision` and content hash; failures stop the network
   loop on the first transient error and leave remaining rows pending. A
   conflict re-enters pull handling and may enqueue newly pending records up
   to 3 convergence attempts.

`SyncEngine.initialSync(uid, choice)` fetches every collection once
(paginated in the gateway), optionally claims local unowned rows depending on
choice, **adopts exact-content cloud duplicates** so retries/interrupted first
syncs do not upload copies, applies remote documents, pushes pending rows, and
updates cursors unless orphan children were deferred.

### Initial guest → account sync decision

On first sign-in (per UID, stored in DataStore as `sync_ready_{uid}`), the
manager compares local eligible record count with the account's non-deleted
cloud document count via aggregate queries:

| Local | Cloud | Situation | UI action |
|---|---|---|---|
| 0 | 0 | Nothing to sync | Mark ready/synced immediately |
| >0 | 0 | `LOCAL_ONLY` | **Upload local data** — claims local rows and pushes; local data stays |
| 0 | >0 | `CLOUD_ONLY` | **Download from cloud** — materialises remote records; samples untouched |
| >0 | >0 | `BOTH_LOCAL_AND_CLOUD` | **Merge local and cloud (recommended)** — keeps both sides, adopts exact duplicates, never overwrites a non-empty local database with an empty cloud |

No upload happens before the user makes this decision. If both sides have data
the UI presents the counts and the merge/conflict explanation before enabling
sync. Errors during checking/initial sync show a retry state; local data
remains untouched. A partial/interrupted first sync is retry-safe because
claiming, duplicate adoption, and pushes are idempotent.

### Background and foreground scheduling

- `SyncScheduler.scheduleImmediate(context)` enqueues a unique one-time
  `SyncWorker` with `NetworkType.CONNECTED`, a 2-second initial delay, and
  exponential backoff. `ExistingWorkPolicy.REPLACE` coalesces bursts of edits.
- `SyncScheduler.schedulePeriodic(context)` registers unique 6-hour periodic
  work with network constraints and exponential backoff (`KEEP`), providing
  recovery after app restarts/reboots or missed events.
- `SyncWorker` resolves the current signed-in UID, calls
  `SyncManager.syncFromWorker(uid)`, and returns `Result.retry()` only for
  transient failures/timeouts; permanent rules/schema errors are recorded as
  `FAILED` on the record without a retry storm.
- Foreground observers exist only while the UI is started (`MainActivity`
  lifecycle `ON_START`/`ON_STOP` → `MainViewModel.setAppForeground`). When
  ready and previously synced, `SyncManager` observes each collection for
  documents newer than the oldest local cursor, **skips the initial snapshot**,
  debounces 1.5 seconds, and triggers a background incremental pull. Listener
  failures are non-fatal; WorkManager is the durable path. There is no polling.

### Firestore implementation details

- Writes run in a Firestore transaction: read current document, compare
  content hash (exact retry → return existing without writing), compare
  revision (mismatch → `Conflict(existing)`), otherwise `set` with next
  revision and `FieldValue.serverTimestamp()`.
- If a client with a non-zero expected revision finds the cloud document gone,
  it receives a synthetic tombstone conflict instead of recreating the record.
- Reads use `Source.SERVER`, paginated by document ID in chunks of 400 for
  initial sync, and ordered/paginated by `serverUpdatedAt` for incremental
  fetch. Document counts use Firestore aggregate `count()` queries.
- Account deletion cleaner deletes documents in batches of at most 400 across
  all eight collections; failures propagate so account deletion stops rather
  than orphaning cloud data.
- `FirestoreSyncGateway` maps network/IO/rate-limit/unavailable/deadline/
  exhausted/aborted errors to transient exceptions; permission/authentication/
  invalid/failed-precondition errors to permanent exceptions.

## 4. Offline behaviour and sync status

- **Saving is local and immediate.** Room transaction succeeds even with no
  network; the record is marked pending if an active owner exists. The UI is
  never blocked by sync.
- **Pending state** is represented by `PENDING`/`FAILED` rows in
  `sync_records`; `RoomSyncLocalStore.observePendingCount(uid)` feeds the
  Account screen. The Home screen shows no sync clutter.
- **Account screen states:** synced, waiting to sync (with pending count),
  syncing/checking (with progress text/spinner), sync failed (error text and
  **Retry sync**), disabled/off, and initial decision prompts. It also shows
  the signed-in account, last successful sync time, sync enabled switch,
  **Sync now** when waiting, and **Sync pending changes** when needed.
- **Retry on connectivity:** WorkManager network constraints keep queued work
  waiting offline; the first successful connection runs it. Manual retry
  re-detects initial situation if setup was incomplete, or runs an incremental
  sync if ready. Transient failures use exponential backoff.
- **A local save is not a cloud save**; the UI explicitly says pending changes
  are saved on this device and waiting to sync.
- **Interrupted/restarted uploads:** pending rows, revisions, base payloads,
  and tombstones are persisted in Room; WorkManager survives process death.
  Exact retry with the same content hash is a no-op server-side. A restart
  during initial sync re-runs duplicate adoption and idempotent pushes.

## 5. Conflict resolution policies

Conflicts are detected with **optimistic concurrency (`revision`)** and
**content hashes**, not device wall-clock comparison. Inaccurate clocks affect
only displayed/audit timestamps and cursor ordering safety (server time is used
for cursors; a 5-second overlap re-reads the boundary). They cannot overwrite a
newer cloud revision.

### Structural records (`vehicles`, `maintenanceSchedules`, `settings`)

- Three-way field merge from `basePayloadJson`, `localPayload`, and
  `remotePayload`.
- Non-overlapping field edits on both sides survive (merged payload becomes
  pending and is pushed).
- If both sides changed the **same** field differently, the cloud revision wins
  that field; the local edited field is not merged over it. The conflict is
  counted.
- Same-content edits converge without a write.
- A remote structural edit and local delete: the local tombstone wins and is
  re-pushed (documented "delete wins" policy); a redundant cloud copy is not
  resurrected.

### Log/expense records (`usageEntries`, `maintenanceEntries`, `priceHistory`,
`calibrationPoints`, `reserveEvents`)

- Three-way merge applies first.
- If the merge is conflict-free, the merged payload is saved locally and pushed.
- If the same field genuinely conflicts, the **cloud revision remains canonical
  on the original record**, and the local version is preserved as a **new local
  record with a new stable syncId**, which is uploaded in the same sync run.
  No valid fuel, charging, maintenance, tariff, or calibration entry is
  silently discarded.
- A remote tombstone colliding with a locally edited log record: the cloud
  identity stays deleted, and the local edited record is preserved as a new
  record and pushed. This also applies when another device deletes a record
  while this device edited it offline.
- A local delete wins over a remote edit and pushes a tombstone; local
  tombstones prevent stale devices from recreating deleted records.

### Deletions and tombstones

- Deleting a non-sample record creates a local tombstone metadata row with
  `deleted = true`, `syncState = PENDING`, and pushes `deleted = true` with an
  empty payload via revision update. The cloud document remains as a tombstone
  (rules forbid resurrecting it except fixed `settings`).
- Deleting a vehicle marks all child syncable records for tombstone before the
  Room foreign-key cascade removes the local rows. Records that never reached
  the cloud are simply removed.
- Once a push confirms a tombstone, the local tombstone is kept `SYNCED`
  (cloud document retained) so identity remains reserved and stale devices
  observe deletion. Guest-only unowned rows delete metadata directly.
- Account deletion uses the explicit cleaner to hard-delete all account
  documents after fresh reauthentication; account data is gone from Firestore,
  while local rows remain on-device.

### Retries/duplicates

- Cloud write transaction checks `contentHash` first: retrying the same content
  is idempotent and does not increment `revision` or create a second document.
- Stable `syncId` prevents duplicate documents across devices and restarts.
- Exact-content duplicates during first merge are adopted (local metadata is
  remapped to the existing cloud `syncId`) rather than uploaded again.
- Local primary-key reuse after deletion never reuses a cloud identity.

## 6. Account switching, sign-out, and local cache

- **Sign-out** clears Firebase Authentication session and account-link
  metadata, clears the active sync owner, and stops listeners/claiming. It
  **never deletes or modifies local Room rows** (existing Release 1 semantics
  preserved). Those rows remain usable in guest mode.
- **Switch accounts:** `SyncSettingsStore` keys ready flag, last-sync time,
  and cursors by UID, so Account B never inherits Account A's cursor or setup
  state. `SyncEngine` only claims unowned rows and only pushes/pulls for the
  current `uid`; `applyRemoteDocument` rejects any local metadata owned by a
  different account, and the cloud path/rules are owner-only.
- **Visibility while signed in:** `SyncVisibility` filters `FleetRepository`
  flows and backup/CSV snapshots to hide rows owned by a different account.
  Owned rows from a previous account reappear when that account signs back in
  or in guest mode. Release 3 adds per-account shared membership visibility:
  shared rows are visible through the active account's `shared_vehicles` row
  (schema v11 composite key `(vehicleSyncId, memberUid)`); another account's
  `SYNCED` shared row on the same device is adoptable/visible to members, while
  that account's pending/failed shared edits remain hidden and are never
  uploaded under the wrong account. Unowned guest rows and sample/reference
  rows stay visible to the signed-in account until claimed; `settings` remains
  one device-level row (documented limitation below).
- **On-device cache semantics:** Room is a single device-level database, not a
  per-account encrypted vault. Local rows for multiple accounts can coexist on
  the device; the UI hides the other account's owned rows, but someone with
  OS-level access to app-private storage could read them (same platform trust
  model as all local data). Signing out does not erase the cache; uninstalling
  or clearing app storage does. `PRIVACY.md` and the Account screen explain
  this. `app_settings` is one shared device row and is not independently hidden
  per account; do not use the same device with two accounts expecting separate
  calculation settings.
- **Account deletion:** `MainViewModel.deleteAccount` calls
  `SyncManager.detachDeletedAccount(uid)` after successful Firebase deletion:
  owned tombstones are removed and active owned rows are detached to `LOCAL`
  with `ownerUid = null` (local data stays). New writes are no longer queued
  for that deleted UID.

## 7. Backup, restore, and recovery

- Backup JSON format is **v9** in the Milestone 8 working tree
  (`BackupManager.VERSION = 9`, adding optional `batteryReplacements` and
  generation fields with legacy defaults; published v5.14.0 remains v8,
  unchanged by v5.11.0/v5.10.0 releases and v5.9.0 schema v12, with optional
  vehicle full-charge/calibration metadata; v5.12.0 adds optional
  `settings.reservePercent` with safe default 15% when absent, non-numeric or
  out of 0–50; v5.13.0 Milestone 6 adds optional vehicle ownership/petrol
  comparison fields and settings solar fields with safe legacy defaults),
  adding optional
  `data.syncRecords` entries with `syncId`, entity type/local ID, owner UID,
  timestamps/authors, schema version, remote revision, base payload JSON,
  payload hash, and (Release 3) optional `sharedVehicleId`. Tombstones are not
  exported. The reader still accepts v1–v8 and legacy v4 web-state; missing
  `syncRecords` is valid and yields empty metadata.
- Duplicate or malformed sync metadata in a backup is ignored safely.
- Restore (`FleetRepository.restoreAll` + `SyncRestorePlanner`) is a **full
  dataset replacement** in one Room transaction, not a merge: vehicles, usage,
  maintenance, prices, calibration, reserve events, schedules, settings, sync
  metadata and sharing mirrors not present in the backup are removed.
  - Restored rows keep their supplied stable `syncId`, optional
    `sharedVehicleId`, and conflict base when present; otherwise generate a new
    UUID (or fixed `settings`), with the active account as owner when signed
    in, and mark `PENDING` for that owner.
  - Rows dropped by the restore that belonged to an account become tombstones
    (local ID changed to `old#deleted#syncId`) so their cloud copies are
    removed by that owner's next sync. Guest rows are dropped without
    tombstones. Existing non-backup vehicles/usage therefore disappear by
    design; export a fresh backup first (the import UI states that restore
    replaces current data).
  - `settings` keeps fixed ID `settings` and is never tombstoned; an existing
    settings row's cloud base/revision is carried when restored without metadata.
  - Supplied metadata owned by another account stays owned by that account and
    is never queued for upload by the currently active account.
  - Supplied sync IDs are reserved against tombstones to avoid deleting a
    document the restore is keeping.
  - Release 3: sharing mirror tables are not exported. Restore clears all four
    sharing mirror tables transactionally and recreates a read-only
    `SharedMembershipStatus.UNVERIFIED` membership (`SharedRoles.VIEWER`,
    `sharingActive = false`) for every restored shared row/account pair (or
    keeps the restored row unowned in guest mode for adoption on next account
    sync). Restored shared history stays visible read-only until cloud sync
    verifies the real membership.
  - Release 3 guard: restore is blocked locally while **any** account on the
    device has an ACTIVE, REVOKED, or restored-UNVERIFIED shared vehicle,
    because restore would replace shared mirror rows, overwrite shared history,
    or create tombstones for rows whose access is still pending verification.
    The guard message tells the user to stop sharing or sync to verify restored
    access before restoring; see [SHARING.md](SHARING.md).
- After restoring a backup on a signed-in device, `MainViewModel` triggers a
  shared sync. `SyncEngine` adopts restored/unowned shared rows on both
  initial and incremental sync (including pure cloud download), then
  `syncShared` reconciles each `UNVERIFIED` placeholder: a live membership
  updates it to the server role/status; a missing membership marks it REVOKED
  and fails pending shared rows with local data preserved for review/export.
  Personal records reconcile idempotently with cloud revisions; conflicts
  follow Section 5. Backups exported while Account B is signed in exclude
  Account A's hidden records and metadata (except the shared settings row).

### Retention/recovery summary

| Situation | Local data | Cloud data | Recovery |
|---|---|---|---|
| Delete one record/vehicle | Removed locally; tombstone metadata remains | Tombstone document retained (no payload) | Other devices apply deletion; no automatic undelete |
| Sign out / switch account | Kept; other account hidden while signed in | Untouched | Sign back in or use guest mode |
| Disable sync | Kept; local edits no longer queued | Untouched | Re-enable sync |
| Account deletion | Kept, detached to local | Hard-deleted by cleaner | Re-sign-in starts a fresh cloud space; local data can be uploaded again |
| Restore old backup | Replaced by backup rows; dropped owned rows tombstoned | Tombstones delete dropped copies; restored rows push | Fix/restore as needed |

There is no server-side soft-delete retention/restore console in the app:
tombstones are kept indefinitely as identity reservations and deleted account
data is removed immediately. Export a JSON backup before destructive operations.

## 8. Firestore Security Rules and validation

[`firestore.rules`](../firestore.rules) is production default-deny:

- Every path is denied unless it matches
  `/users/{userId}/{collection}/{docId}` with `request.auth.uid == userId`, a
  known collection, and a valid document ID (`settings` requires literal
  `settings`; others match `^[A-Za-z0-9_-]{1,80}$`).
- Unauthenticated reads/writes, root user documents, unknown collections,
  nested subcollections, and other paths are denied.
- Read is owner-only.
- Create requires `revision == 1`, `deleted == false`, exact envelope keys, a
  valid payload for that collection, `ownerUid == uid`,
  `lastModifiedBy == uid`, `serverUpdatedAt == request.time`, a 64-hex
  `contentHash`, bounded `deviceId`/`schemaVersion`, and required payload
  fields/types/ranges/date formats/enums. Extra payload keys and invalid values
  are rejected.
- Update requires `revision == resource.data.revision + 1`, immutable
  `ownerUid`/`entityType`/`createdAt`/`createdBy`, full envelope/payload
  validation, and tombstone finality: once `deleted == true`, only the fixed
  `settings` collection may be recreated/updated (needed for the singleton row
  lifecycle).
- Direct hard `delete` is owner-only and exists for the explicit
  account-deletion cleaner; normal record deletion uses tombstones.
- No permissive test-mode/public rules remain in `firestore.rules`.
- **Release 3 sharing paths** (`/sharedVehicles/{vehicleId}` and its
  `members`, `invitations`, `auditLog`, and shared child collections) are also
  default-deny and member/role/invitation/attribution/revision validated. See
  [SHARING.md](SHARING.md) §7 for the complete shared rule model.

Rules are tested against the local Firestore emulator by
[`firestore-tests/rules.test.js`](../firestore-tests/rules.test.js) (**25
tests**: 12 Release 2 personal-sync tests — static rule audit, unauthenticated
denial, cross-account denial, unknown paths/IDs, valid document acceptance per
collection, envelope/payload validation including full vehicle payload
create/archive updates under the expression budget and type-validation denials,
revision/immutability updates, tombstones/settings exception, and owner hard
delete — plus 13 Release 3 shared tests covering membership, owner share
transaction reads, invitation acceptance reads, invitations, roles,
cross-vehicle denial, atomic transfer, stop sharing, audit log, and
collection-group privacy). See
[`firestore-tests/README.md`](../firestore-tests/README.md) for the exact
commands. The suite does not require credentials or `google-services.json`; it
proves the rules file.

**FleetPulse 5.9.0 (2026-12-28):** the optional vehicle metadata fields
above were added to both personal and shared vehicle payload allowlists and
validators (numeric fields null or non-negative; `calibrationRevision` integer
≥ 0 defaulting to 0). `firestore-tests/rules.test.js` was extended to include
them in the full payload budget test and to reject negative revision / wrong
type; **25/25** pass against the local emulator. The rules and indexes were
redeployed to `fleetpulse-b9735` on 2026-12-28 and the deployed ruleset was
verified byte-identical to local `firestore.rules` (39,713 bytes, ruleset
`1713642f-abcd-4504-a3c2-c5a199d4feb0`, SHA-256
`72b53825a888c4e38e5c55de4b9bd24b467be72a97378f16a9edaf231bd43635`).

The vehicle payload validator was refactored into small helpers using
`p.get(field, null)` and an exact `size() == 14` envelope check so full-payload
creates and archive updates (personal and shared roots) stay under Firestore's
1,000-expression evaluation limit. The updated rules and indexes were deployed
to `fleetpulse-b9735` on 2026-12-24, the rules were redeployed on 2026-12-26,
and the metadata allowlist/validator update was deployed on 2026-12-28 (ruleset
`1713642f-abcd-4504-a3c2-c5a199d4feb0`, 39,713 bytes, SHA-256
`72b53825a888c4e38e5c55de4b9bd24b467be72a97378f16a9edaf231bd43635`; prior
2026-12-26 ruleset `3ac52529-8867-41c5-a68a-a05ea5750a33`, 38,655 bytes), each
time verified byte-identical to local `firestore.rules`.

Personal-path rule notes: `/users/{uid}/{collection}/{docId}` reads are split
into `get` (validates the safe document ID) and `list`/count (validates the
collection path only), fixing list/count denial during initial sync detection
and pulls. The shared-owner share transaction may read an absent root and its
own absent membership; invitation acceptance reads only the invitation and the
invitee's own absent membership (rules validation on the writes enforces that
the root exists and sharing is active).

### Same-device multi-account sharing changes (Release 3)

The personal cloud path and Release 2 behavior are unchanged. Changes made for
Release 3 and same-device multi-account safety:

- **Same-device multi-account visibility:** `SyncVisibility.isVisible` accepts
  the active account's shared vehicle IDs. Shared rows are visible only when the
  active account has a local `shared_vehicles` membership row for that vehicle;
  shared rows owned by another account on the same device are visible only when
  `SYNCED`; another account's pending/failed shared edit and all other-account
  private rows stay hidden. `FleetRepository` combines sharing membership rows
  with entity/sync metadata for flows and snapshots.
- **Write ownership:** `RoomSyncWriteHook` assigns a shared local edit/delete to
  the acting account as `ownerUid` while preserving `createdBy` and updating
  `lastModifiedBy`. `SyncEngine` shared routing is per `(vehicleId, uid)`
  membership; `applyRemoteDocument` may adopt a shared `SYNCED` row across
  accounts, never overwrites a shared row with a stale personal copy, never
  crosses shared vehicles, and skips another account's pending/failed shared
  row.
- **Empty-account first sync:** `SyncManager` no longer skips initial sync when
  the personal local/cloud counts are both zero; it runs `initialSync(uid, MERGE)`
  so existing shared memberships/roots/history are pulled before the account is
  marked ready (the UI shows waiting if pending rows remain).
- **Restore/delete guards across accounts:** backup restore is blocked while any
  account on the device has an ACTIVE, REVOKED, or restored UNVERIFIED shared
  membership; shared or revoked vehicle deletion is blocked for active
  memberships and the active account's revoked membership. Restored shared
  rows are adopted read-only on sync and reconciled against real membership
  (see Section 7).

## 9. Schema migration (Room v8 → v15)

`MIGRATION_8_9` is additive:

1. Creates `sync_records` with its primary key and indices
   (`entityType, localId` unique; `syncState`; `ownerUid`).
2. Backfills a generated 32-hex UUID `syncId` with state `LOCAL`, no owner,
   schema version 1, revision 0, and null base/hash/error for every non-sample
   row in `vehicles`, `usage_entries`, `maintenance_entries`, `price_history`,
   `calibration_points`, `reserve_events`, and for every
   `maintenance_schedules` row. `createdAt`/`updatedAt` are copied from
   existing timestamps where available.
3. Inserts the fixed `settings` metadata row (`syncId = 'settings'`,
   `localId = '1'`) if `app_settings` row 1 exists.
4. Does not alter any existing entity table, primary keys, relationships, or
   sample rows. Destructive fallback remains downgrade-only.

Exported schema:
`app/schemas/com.fleetpulse.app.data.db.FleetDatabase/9.json`. Instrumented
tests (`MigrationTest`) cover v7→v8, v6→v8, v8→v9 backfill/sample exclusion/
fixed settings, and v7→v9 chain validation against exported schemas.
Release 3 adds `MIGRATION_9_10` (`sync_records.sharedVehicleId` + sharing
tables, validated against exported `10.json`) and `MIGRATION_10_11` (per-account
`shared_vehicles` composite primary key `(vehicleSyncId, memberUid)`, validated
against exported `11.json`); v5.9.0 adds `MIGRATION_11_12` (additive
vehicle full-charge/calibration metadata columns, validated against exported
`12.json`); v5.12.0 adds `MIGRATION_12_13` (additive
`app_settings.reservePercent REAL NOT NULL DEFAULT 15.0`, validated against
exported `13.json`). v5.13.0 Milestone 6 adds `MIGRATION_13_14` (additive
vehicle ownership/subscription/petrol-comparison columns and settings solar
columns, validated against exported `14.json`). Milestone 8 adds
`MIGRATION_14_15` (additive generation columns + `battery_replacements` table,
validated against exported `15.json`; compiled, connected run pending). **9/9**
instrumented `MigrationTest` cases passed on `emulator-5554` on 2026-12-30 for
the pre-Milestone-8 suite. The sync settings/vehicle payloads (schema version 1)
carry optional `reservePercent`, ownership/petrol-comparison and solar fields
inside the existing JSON, encoded/decoded by `SyncEntityMapper` with safe
defaults for legacy or invalid values; unset Milestone 6 nullable vehicle and
settings fields are omitted from encoded payloads, and Firestore rules
allowlist/validate the new fields locally while keeping full vehicle payloads
inside the 1,000-expression evaluation budget. The local rules emulator suite
passes **26/26** locally including Milestone 8 replacements/generation fields; rules were not deployed. See
[DATABASE_SCHEMA.md](DATABASE_SCHEMA.md) and [SHARING.md](SHARING.md).

## 10. Performance, cost, and expected usage

Design keeps Firestore reads/writes incremental and bounded:

- **Steady-state local edit:** one Room transaction, one pending marker, one
  coalesced WorkManager run (2-second delay) pulling only changes newer than
  per-collection server cursors and pushing only pending rows. One document
  write per changed record; a retry of a lost response is read-only when the
  content hash already matches.
- **Initial sync/merge:** one full paginated read per collection (400 docs per
  page, `Source.SERVER`) plus one aggregate `count()` per collection, then
  writes only for local/pending records and merged changes. Exact duplicates
  are adopted without a write.
- **Ongoing background:** periodic 6-hour work is a cheap incremental query per
  collection plus pending pushes; no polling loops. WorkManager network
  constraints avoid wasted runs offline.
- **Foreground:** up to eight small real-time observer queries (one per
  collection, limit 1, newest `serverUpdatedAt`) active only while the UI is
  started; initial snapshots are skipped and events debounce to one sync.
- **Account deletion:** batched deletes of at most 400 documents per commit and
  paginated reads; account size drives total operations.
- **Expected real-world scale:** a personal fleet with hundreds to a few
  thousand records typically costs a few hundred reads on first sync and 1–2
  writes per user edit; Firestore pricing/quotas still apply to the user's
  project. The largest costs come from first sync, large imports (usage/calibration
  batches can write one document per row), and foreground observer reconnects,
  not from local reads/calculations (which never touch Firestore).
- Batch-writing limits are respected in the cleaner (400 per batch); normal
  record writes use per-document transactions for revision conflict detection.

## 11. Testing and verification

- JVM (test doubles for the cloud boundary and local store):
  `SyncEngineTest` (14: guest upload, cloud download, merge/duplicates, offline
  create/retry, lost-response idempotency, multi-device, log conflict copy,
  delete-vs-edit, local delete wins, structural merge, clock skew, interruption,
  account isolation, orphan child deferral), `SyncManagerTest` (11: initial
  decisions including empty-account first-sync shared membership discovery and
  settings excluded from fresh-install local/cloud counts, sign-out, switching,
  deletion detach, disable, failure/retry, pending count),
  `SyncRestorePlannerTest` (8: legacy shared restore placeholders, visibility,
  account isolation), `SyncEntityMapperTest` (6 in v5.10.0 release / v5.9.0; 5 at v5.8.0),
  `SyncVisibilityTest` (2), and backup tests `BackupV8SyncTest` (5 in v5.10.0 release / v5.9.0;
  4 at v5.8.0: includes `sharedVehicleId` round-trip and optional full-charge /
  calibration metadata round-trip plus legacy defaults).
- Release 3 sharing adds `SharingTest` (28 JVM tests in v5.10.0 release/v5.9.0/v5.8.0 — 27 at
  v5.7.2 release — with cloud/local doubles, including
  shared-calibration owner-only writes, same-device multi-account
  role/visibility/isolation, restored shared rows without cloud access
  reconciling to revoked, active-membership reconciliation, guest/cloud-download
  adoption, and pure cloud download without membership); see
  [SHARING.md](SHARING.md) §10.
- Rules: 26 emulator tests in `firestore-tests/rules.test.js` (12 Release 2 +
  13 Release 3 shared + 1 v5.13.0 Milestone 6 ownership/petrol/solar validation,
  including the full vehicle payload create/archive-update expression-budget
  case; **26/26 passed locally on 2026-12-30**, not deployed) via
  `@firebase/rules-unit-testing` 6.0.0 and `firebase-tools` 13.35.1. v5.14.0
  Milestone 7 makes no sync or rules change and has **541 JVM tests / 53 files**
  (verified 2026-12-31; adds `HistoryAnalyticsTest` 10); its History analytics
  display preferences are local DataStore values and not synced. The v5.13.0
  tree has **531 JVM tests / 52 files** and lint 0 errors / 29 warnings
  (verified 2026-12-30; adds `OwnershipCostTest` 19, backup/sync coverage for
  ownership and solar fields plus omitted unset nullable fields, schema v14
  with local rules validation); v5.12.0 release has **510 JVM tests / 51 files**
  and lint 0 errors (2026-12-29; adds range/reserve model, optional
  `settings.reservePercent` in backup/sync schema 1 and schema v13 with
  local-only rules validation); v5.11.0 had **498 JVM tests / 50 files**
  (2026-12-29; UI/usability and app-update changes only, no
  schema/backup/rules/firestore changes). v5.10.0
  release had **448 JVM tests / 45 files** (2026-12-28; payback redesign only,
  no schema/backup/rules changes); v5.9.0 had 443 tests / 45 files with debug +
  release lint/build/bundle green, rules emulator 25/25, rules/indexes
  redeployed byte-identical, and `MigrationTest` 7/7 on `emulator-5554`
  including v11→v12. v5.8.0 release 2026-12-27: 425 JVM tests / 44 files;
  v5.7.2 release: 417 / 43; 408 at v5.7.1 release.
- Instrumented: `MigrationTest` (9 tests incl. v5.12.0 v12→v13 and v5.13.0
  v13→v14; **9/9 passed** on `emulator-5554` on 2026-12-30) requires a connected
  device/emulator and is not part of `scripts/verify.sh` or CI.
- Full build/verification results and the configured real-project run are
  recorded in [VERIFICATION.md](VERIFICATION.md), [SHARING.md](SHARING.md), and
  the task ledger.

## 12. Remaining Firebase setup and limitations

In the local test workspace the Firebase configuration (`app/google-services.json`,
gitignored, project `fleetpulse-b9735`), Google provider, debug/release
fingerprints, and deployed Firestore rules/`members.uid` index were supplied
and configured debug and release-signed builds passed real Google sign-in,
personal-path writes/sync, and same-device two-account owner/editor sharing
flows (2026-12-24 debug; 2026-12-25 release sign-in). The repository still does
not commit or include the config; fresh clones and Android CI builds remain
guest-only until the user supplies their own configuration from
[FIREBASE_SETUP.md](FIREBASE_SETUP.md), enables Google sign-in, creates
Firestore in production mode, deploys `firestore.rules`/indexes, rebuilds, and
runs the configured-device checklist. The Release workflow injects the
gitignored config from the encrypted `FIREBASE_GOOGLE_SERVICES_JSON` secret
for v5.7.1+ public release builds (the historical v5.7.0 release remains
guest-only).

Known limitations:

- **Not runtime-verified against a real project:** two separate physical
  devices (live listener refresh/concurrent conflicts), cross-app
  `fleetpulse://invite` deep-link/share-sheet hand-off, real-backend viewer
  role, configured account deletion, and full multi-device personal-sync/
  conflict flows. Same-device owner/editor runtime and deployed rules are
  verified; see [SHARING.md](SHARING.md) §11–§13.
- Room is one device-level database: local rows survive sign-out and remain
  readable at OS level; UI visibility filtering hides another account's private
  rows and pending/failed shared rows but is not encryption/per-account storage.
  Schema v11 keeps per-account `shared_vehicles` rows for same-device accounts.
  The singleton `settings` row is shared device-level configuration.
- Release 3 multi-user sharing exists for opted-in configured builds and uses
  `/sharedVehicles/...`; same-device sharing/invitations/roles/transfer/stop
  are verified against `fleetpulse-b9735`, while two-device live refresh and
  cross-app invitation hand-off remain unverified. See [SHARING.md](SHARING.md).
  Personal `priceHistory`/`settings` remain private to each account even for
  shared vehicles.
- Tombstones are retained indefinitely as identity reservations; there is no
  in-app cloud-trash restore/retention UI. JSON backup/restore is the recovery
  mechanism.
- Schema evolution for future payload fields requires bumping
  `SyncEntityMapper.SCHEMA_VERSION`, updating rules, and compatible decoding;
  only schema version 1 is implemented and validated.
- Firestore rules tests prove the rules file against the emulator; deployment
  was additionally verified byte-identical against the configured project's
  remote ruleset, and real UI denial flows were exercised same-device.
