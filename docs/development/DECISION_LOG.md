# Decision Log

Significant technical decisions that future agents must respect or consciously
change. This is not a changelog (see [../../CHANGELOG.md](../../CHANGELOG.md))
and not a list of implementation details — only choices that constrain future
work or that someone might be tempted to "simplify" incorrectly.

## Format

```markdown
### D-NNN — <title>
- **Date:** YYYY-MM (month the decision landed; `Amended:` lines update it)
- **Context:** the problem or constraint
- **Options considered:** brief alternatives
- **Decision:** what was chosen
- **Reason:** why
- **Consequences:** what this forces on future work
- **Evidence:** files / commits / docs
```

Record a new entry when a choice is (a) architectural, (b) about data
semantics, (c) about user trust/privacy, or (d) corrects a previous decision.
Do not record routine implementation choices.

---

### D-001 — Calculation engine stays pure Kotlin
- **Date:** project baseline (pre-4.1.1)
- **Context:** mileage/cost/battery-wear rules must be testable and must never drift between UI and background worker.
- **Options considered:** calculations inside Compose/ViewModel code; Android service; pure Kotlin object.
- **Decision:** all evaluation lives in `object CalcEngine` under `domain/`, with no Android imports; the UI and `ReminderWorker` both consume its results.
- **Reason:** JVM-testable without Robolectric (important on the aarch64 host, where Robolectric does not run); one source of truth for formulas; the same suite powers the in-app Calculation Verification screen.
- **Consequences:** no Android context, logging, or date classes beyond `java.time` in `domain/`; new calculations belong in `CalcEngine` (or a sibling pure file), not in screens.
- **Evidence:** `app/src/main/java/com/fleetpulse/app/domain/CalcEngine.kt`; [../CALCULATION_LOGIC.md](../CALCULATION_LOGIC.md); [../ARCHITECTURE.md](../ARCHITECTURE.md) "Testing boundaries".

### D-002 — Local-first storage; INTERNET permission limited to documented optional uses
- **Date:** baseline; **Amended:** 2026-11 (batch 2 reference release), 2026-12 (latest-release metadata check and Release 1 optional Google sign-in foundation), 2026-12-29 (v5.11.0 release manifest plus explicit on-tap verified APK download and system-installer hand-off)
- **Context:** the app must never leak vehicle/expense data; originally this meant "no INTERNET permission at all". Optional catalogue updates, update checks/downloads, optional Google sign-in, and optional cloud sync/sharing require narrow network use.
- **Options considered:** stay fully permission-less (no refresh/update/sign-in/sync); add a general network/backend stack; declare `INTERNET` only for documented, optional, privacy-reviewed uses.
- **Decision:** data stays in Room/DataStore; auto-backup disabled; network use is limited to documented, optional, offline-safe uses: anonymous HTTPS GETs to this repository/public GitHub for vehicle-reference updates, latest-stable-release metadata/`update-manifest.json` validation, and — only after the user taps **Download & install** — the manifest-validated release APK from the official GitHub release asset URL; optional Google sign-in via Credential Manager/Firebase Authentication (`auth/`) only in builds with `app/google-services.json` and only when the user chooses sign-in; and optional personal Release 2 Firestore sync / shared-vehicle Release 3 Firestore access only when configured, signed in, and enabled/invited. `REQUEST_INSTALL_PACKAGES` is used only to hand a verified update APK to Android's system package installer; there is no silent install and Android's confirmation/unknown-apps permission always apply. There is no FleetPulse backend or automatic upload; guest mode and offline use upload nothing and retain every local feature.
- **Reason:** keeps the privacy promise while allowing catalogue batches, release awareness/manual verified updates, optional account identity, and optional cloud features without a FleetPulse server.
- **Consequences:** no analytics/ads/crash SDKs/FleetPulse backend may be added; any new network use, permission, or update path is privacy/security-relevant and requires PRIVACY.md/README/VERIFICATION/FIREBASE_SETUP/ARCHITECTURE updates and user-visible disclosure. Updates never download or install automatically or silently; rejected/unverified files are deleted. Never commit `app/google-services.json`, credentials, or keystores.
- **Evidence:** `AndroidManifest.xml` (`INTERNET`, `POST_NOTIFICATIONS`, `REQUEST_INSTALL_PACKAGES`, installer `<queries>`, FileProvider); `data/update/`; [../../PRIVACY.md](../../PRIVACY.md); [../FIREBASE_SETUP.md](../FIREBASE_SETUP.md); commit `20bd40a`; D-020; ARCHITECTURE.md previously claimed "no INTERNET permission" — corrected when the permission was introduced.

### D-003 — Sample data is flag-separated, never deleted as collateral
- **Date:** baseline
- **Context:** demo data must be explorable and removable without touching user records.
- **Options considered:** separate database; delete-and-reseed; `isSample` column on every table.
- **Decision:** every table carries `isSample`; `removeSampleData()` deletes only flagged rows; demo vehicles are removed only when no genuine record references them.
- **Reason:** one database, honest removal, no risk to user history.
- **Consequences:** new entities must carry `isSample` from day one; queries that aggregate costs must consider whether to include sample rows.
- **Evidence:** `data/db/Entities.kt`; `FleetRepository.loadDemoData/removeSampleData`; [../ARCHITECTURE.md](../ARCHITECTURE.md) "Goals".

### D-004 — Null is meaningful: backup/restore never coerces missing values
- **Date:** 2026-11 (fixed in 5.2.2 after a real regression)
- **Context:** `distanceKm = null` means "derive from odometer deltas"; `hoursUsed = null` means "show odometer". Early restore code coerced absent values to `0.0` (and org.json wrote the literal text `"null"` into nullable string columns), corrupting restored data.
- **Options considered:** coerce to `0.0`; require fields on import; preserve absent/null exactly and treat the literal `"null"` text as absent.
- **Decision:** JSON `null`/absent restores as `null`; the literal `"null"` string is read back as absent so re-importing an affected backup repairs it; restore replaces the whole dataset in one transaction, which is the repair mechanism.
- **Reason:** a 0.0 distance or 0 operating hours is a *different fact* from "not recorded"; coercion silently falsifies history.
- **Consequences:** every new nullable column must get the same treatment in `BackupManager` (build + parse) and its tests; "re-import the backup" is the documented repair path.
- **Evidence:** `data/backup/BackupManager.kt`; commits `e6a5837`, `c7f948f`; [../DATABASE_SCHEMA.md](../DATABASE_SCHEMA.md) "Backup mapping".

### D-005 — Migrations are additive and never rewritten; destructive fallback is downgrade-only
- **Date:** baseline; **Amended:** 5.2.1 (2→3 correction)
- **Context:** user databases must survive every upgrade; a superseded migration once added `initialOperatingHours` in 2→3 (not part of schema 3), crashing upgrades.
- **Options considered:** destructive fallback on upgrade (fast, loses data); careful additive migrations with forward-only fixes.
- **Decision:** only `fallbackToDestructiveMigrationOnDowngrade()`; every upgrade migration is explicit `ALTER TABLE` SQL registered in `FleetPulseApp`; broken migrations are corrected forward (3→4 checks `PRAGMA table_info` first), never edited in place once shipped.
- **Reason:** deleting user data is unacceptable for a record-keeping app; shipped migrations must keep working for devices that already ran them.
- **Consequences:** new schema changes follow the checklist in [../DEVELOPMENT.md](../DEVELOPMENT.md) "Schema changes"; migration tests are still missing (roadmap) — until then, migration SQL is executed manually against exported schemas before release.
- **Evidence:** `data/db/FleetDatabase.kt`; [../DATABASE_SCHEMA.md](../DATABASE_SCHEMA.md) "Migration history" (incl. 5.2.1 correction note); commit `761cb0b`.

### D-006 — Full-to-full mileage state machine with per-entry eligibility
- **Date:** baseline; eligibility column added schema v2
- **Context:** partial charges/refills must not produce fake per-fill efficiency; some entries (e.g. a baseline top-up) should not contribute energy to averages.
- **Options considered:** per-entry efficiency; moving average; full-to-full stretch accumulation with `includeInMileage` flag.
- **Decision:** verified efficiency only from complete full-to-full stretches; an eligible full fill opens/closes the interval; `includeInMileage = false` entries keep distance/cost/history but contribute no energy and never bound a stretch; ERROR inside an interval invalidates it; partials accumulate into the next stretch.
- **Reason:** matches the reference workbook the project preserves parity with; avoids inventing numbers from incomplete intervals.
- **Consequences:** UI must label Verified vs Provisional vs unavailable and never merge measured/estimated series; any new entry type must define its behaviour in this state machine and in tests.
- **Evidence:** [../CALCULATION_LOGIC.md](../CALCULATION_LOGIC.md) "Full-to-full interval state machine"; `CalcEngineTest`; reference values (254.0 km / 5.43 kWh / 46.7 km/kWh).

### D-007 — Battery wear is an allowance, reported separately from cash costs
- **Date:** baseline
- **Context:** EV battery degradation is a real cost but not a transaction.
- **Options considered:** fold into running cost silently; omit; show as a separate labelled allowance.
- **Decision:** wear = battery price / min(cycle capacity, age capacity) per km, shown separately; `runningCostPerKm` (verified-basis rate) and `totalRunningCost` (period cash + wear) are distinct labelled figures (reference: ₹1.79/km vs ₹477.75).
- **Reason:** the two figures answer different questions; hiding or merging them misrepresents either cash or depreciation.
- **Consequences:** dashboards must state the wear source (Actual N valid charges vs Rated); savings comparisons use running cost including wear.
- **Evidence:** [../CALCULATION_LOGIC.md](../CALCULATION_LOGIC.md) "Battery wear" and "Why ₹477.75 is not ₹1.79 × 254".

### D-008 — Tariffs are date-effective history
- **Date:** baseline; coverage warnings added 5.3.1
- **Context:** energy prices change; older entries must keep their historical cost.
- **Options considered:** single current price; edit-in-place; date-effective `price_history` with per-entry lookup.
- **Decision:** effective price = latest row with `effectiveFrom <= entry.date` unless the entry pins an explicit `unitPrice`; adding a tariff never rewrites past entries. 5.3.1 added `currentTariffs` / `missingTariffSources` so Settings and the entry form can warn when an active vehicle's source has no effective tariff.
- **Reason:** historical cost truthfulness; explicit coverage warnings prevent silent zero-cost entries.
- **Consequences:** new cost logic must use `CalcEngine.getEffectivePrice`/`currentTariffs`, not "the latest price"; sample tariffs are retained while genuine usage still depends on them.
- **Evidence:** [../CALCULATION_LOGIC.md](../CALCULATION_LOGIC.md) "Price and entry cost"; commit `cd6fb70`; `TariffCoverageTest`.

### D-009 — Break-even planning is prospective and conservative (historical; superseded by D-019)
- **Date:** 5.3.0
- **Context:** users want to know when an EV's premium pays off; measured savings and prospective planning are different questions.
- **Options considered:** dashboard-only measured savings; a separate prospective model; reusing measured data for planning.
- **Decision:** `CalcEngine.breakEvenPlan` uses configured inputs (purchase price, comparable petrol km/L, horizon) + the same battery-wear model and effective tariffs; nothing is invented — missing inputs are named, zero/negative saving means "not viable"; it is displayed separately from measured EV-vs-petrol savings.
- **Reason:** a planning estimate that disagrees with the dashboard's cost model would undermine both; inventing numbers violates the project's honesty rules.
- **Consequences:** schema v5 added three nullable `vehicles` columns (`acquisitionPriceInr`, `comparablePetrolKmL`, `bepHorizonMonths`); backup v4 carries them; the estimate appears only when all inputs and tariffs exist.
- **Evidence:** `CalcEngine.BreakEvenPlan`; [../CALCULATION_LOGIC.md](../CALCULATION_LOGIC.md) "Break-even planning"; `BreakEvenTest`; commits `dc41158`, `49d4067`.

### D-010 — Calibration curve replacement is transactional and confirmed
- **Date:** 5.3.1
- **Context:** applying a template or pasted import previously wrote points one-by-one; an interrupted write left a half-replaced curve.
- **Options considered:** keep per-point writes; delete-then-insert without confirmation; single-transaction replace after explicit confirmation, with import cleaning.
- **Decision:** `FleetRepository.replaceCalibration` runs delete+insert in one Room transaction; both template apply and pasted import confirm first and report the point count; imports are cleaned (clamp 0–100 %, drop non-positive voltages/incomplete objects, duplicate voltages keep the last value); a per-vehicle "clear curve" action exists.
- **Reason:** a calibration curve is only valid as a whole; half-written curves produce ERROR entries.
- **Consequences:** any new bulk write should follow the same transactional pattern; curve-cleaning rules are tested in `CalibrationImportTest`.
- **Evidence:** `data/repo/FleetRepository.kt` (`replaceCalibration`, `clearCalibration`); commit `cd6fb70`; `CalibrationImportTest`, `CalibrationTemplatesTest`.

### D-011 — Support/external destinations are centralized and verified only
- **Date:** baseline (feedback era)
- **Context:** scattered URLs invite typos, dead links, and unverified payment destinations.
- **Options considered:** hardcode per screen; centralize in one config with nullable unverified fields.
- **Decision:** all repository/doc/issue/UPI/email/BMC/Sponsors destinations live in `support/SupportConfig.kt`; unverified destinations stay `null` and are hidden; no payment SDK; external actions are intent-only and consent-gated.
- **Reason:** privacy, honesty, and one place to audit.
- **Consequences:** new destinations require a verified value + `FeedbackSupportTest` update; screens must not embed URLs.
- **Evidence:** `support/SupportConfig.kt`; [../DEVELOPMENT.md](../DEVELOPMENT.md) "Code style"; `FeedbackSupportTest`.

### D-012 — One wizard host, one navigation back-stack pattern
- **Date:** 5.1.0 (wizard hosted once), refined with the four-step flow
- **Context:** the add-vehicle wizard was historically reachable from multiple hosts, risking duplicate instances and inconsistent back-stack behaviour.
- **Options considered:** per-screen wizard instances; a single host driven by a `creating` flag with the `NavHostController` hoisted to `AppRoot`.
- **Decision:** `VehicleSetupWizard` is hosted once at `AppRoot` while `vm.creating` is true; `VehiclesScreen` only raises the flag; bottom destinations use a single back-stack pattern (`popUpTo` start, `launchSingleTop`, `restoreState`).
- **Reason:** prevents duplicate wizard instances and duplicate back-stack entries; closing the wizard returns to the screen that opened it.
- **Consequences:** new top-level screens must follow the same navigation pattern; do not add a second wizard entry point.
- **Evidence:** commit `95f0a3f`; [../ARCHITECTURE.md](../ARCHITECTURE.md) "Navigation and entry flow" and "Universal vehicle support".

### D-013 — Trip estimate reuses verified data and names its basis
- **Date:** 2026-12-02 (unreleased)
- **Context:** a pre-trip estimate could easily become a second efficiency engine that disagrees with the log.
- **Options considered:** a separate consumption model; reuse the existing verified stretches/tariffs; hide the estimate when data is thin.
- **Decision:** `domain/TripEstimator.kt` consumes `VehicleAllTimeStats`, `interpolateVoltage` and `getEffectivePrice`; electric efficiency falls back verified → all-time (converted with charger efficiency) → rated range, petrol verified → all-time. Missing inputs are named; no zero-fill and no cost when no tariff is effective. The result carries a human-readable basis and explicit exclusions.
- **Reason:** an estimate that contradicts the measured log would undermine both; showing a basis keeps planning and measurement distinct.
- **Consequences:** UI must always show the basis and "planning estimate" wording; new estimate types should follow the same `Insufficient`/`Estimate` result shape.
- **Evidence:** `domain/TripEstimator.kt`, `ui/screens/TripPlanScreen.kt`, `TripEstimatorTest` (12), [../CALCULATION_LOGIC.md](../CALCULATION_LOGIC.md) "Trip estimate".

### D-014 — Quick Entry defaults are pure, validated decisions
- **Date:** 2026-12-02 (unreleased)
- **Context:** remembering the last vehicle and offering a default tariff both involve small rules that are easy to get subtly wrong in Compose state.
- **Options considered:** inline logic in the screen/ViewModel; a pure domain object with tests.
- **Decision:** `domain/EntryDefaults.kt` owns the vehicle fallback (preset → last saved → dashboard filter → first allowed, each validated against the active list) and the tariff write decision (insert, update same-date row, or no-op). The ViewModel and screen only apply the decision.
- **Reason:** the rules are safety-relevant — an archived vehicle must not trap the form, and a historical cost must never change silently.
- **Consequences:** new defaults should be added here with tests rather than in Compose state; tariff write-back is date-scoped and never rewrites earlier rows.
- **Evidence:** `domain/EntryDefaults.kt`, `EntryDefaultsTest` (13), `ui/MainViewModel.kt` (`persistDefaultTariff`).

### D-015 — Optional account foundation never rewrites Room identity or syncs in Release 1
- **Date:** 2026-12-23 (unreleased Release 1)
- **Context:** an optional Google sign-in foundation was requested while preserving every existing local record, vehicle ID, relationship, backup, and guest-mode path. Adding account ownership columns or pulling cloud data would risk migration/duplicate/overwrite bugs before any sync contract exists.
- **Options considered:** add account/owner columns to Room and migrate; upload local data to Firestore immediately; keep Room untouched and store only optional link metadata behind auth boundaries, with Firestore rules as foundation only.
- **Decision:** `auth/AuthRepository` separates auth/UI/data; Firebase initialization and plugin application are gated on `app/google-services.json` with a guest-only fallback. Sign-in records only optional DataStore keys `linked_account_uid` and a generated `local_dataset_id`; Room schema/backup format do not change and no vehicle data is uploaded. Sign-out clears link/session only. Account deletion requires fresh Google reauthentication and calls `CloudDataCleaner` before deleting the Firebase user; `NoCloudDataCleaner` is a documented no-op in Release 1. `firestore.rules` denies all paths except an authenticated owner's future `/users/{userId}/...` document tree. No email/password provider or multi-user sharing is added.
- **Reason:** preserves local data by construction, keeps guest mode and offline behavior intact, avoids unverified cloud behavior, and gives a clear boundary for a future sync release.
- **Consequences:** no sync/Firestore runtime reads or writes may be added without a separate design, migration/identity contract, consent/retention review, and a real `CloudDataCleaner`; never fabricate or commit `app/google-services.json`; real sign-in must complete the configured-device checklist in [../FIREBASE_SETUP.md](../FIREBASE_SETUP.md) before release claims.
- **Evidence:** `app/src/main/java/com/fleetpulse/app/auth/`, `data/cloud/CloudDataCleaner.kt`, `ui/screens/AccountScreen.kt`, `firestore.rules`, `firebase.json`, `firestore.indexes.json`, `AuthFoundationTest`, `FirebaseAuthRepositoryTest`, [../FIREBASE_SETUP.md](../FIREBASE_SETUP.md), [RELEASE1_ARCHITECTURE_REPORT.md](RELEASE1_ARCHITECTURE_REPORT.md).

### D-016 — Release 2 personal sync uses stable IDs, optimistic revisions, and record-specific conflict policies
- **Date:** 2026-12-23 (unreleased Release 2)
- **Context:** Release 1 added an optional Google account but no cloud sync. Release 2 must sync personal records across devices without making Room secondary, overwriting guest data on first sign-in, duplicating records on retries, silently discarding edits/deletes, or leaking one account's data to another.
- **Options considered:** make Firestore primary; last-write-wins on device timestamps; mirror local autogenerated row IDs; add owner columns to entity tables; delete cloud data on sign-out. Rejected: these risk offline regression, collision across devices, lost records on clock skew, destructive migrations, and cross-account data exposure.
- **Decision:**
  - Room remains the local source of truth; every save writes locally immediately. Firestore is an optional sync layer behind `CloudSyncGateway`, active only in configured builds with a signed-in user, sync enabled, and the first local/cloud decision resolved.
  - Additive Room v9 `sync_records` maps each entity's stable local key to a device-independent UUID `syncId` (fixed `settings` singleton), with owner UID, timestamps/authors, `LOCAL`/`PENDING`/`SYNCED`/`FAILED`, tombstone state, schema version, remote revision, canonical base payload, content hash, and last error. Entity primary keys/relations remain unchanged. Sample rows and bundled reference data are excluded.
  - First sign-in compares local eligible counts with cloud counts and requires an explicit upload/download/merge choice; merge adopts exact duplicates and never replaces non-empty local data with an empty cloud. Merge uploads after confirmation only.
  - Sync uses server transactions and optimistic concurrency: `revision` must match on update, content hashes make lost-response retries idempotent, and tombstones prevent stale-device resurrection. No reliance on device clocks for ordering. Structural records (vehicles, schedules, settings) use three-way field merge and keep the cloud value on same-field conflict; log/expense records preserve conflicting local versions as new records instead of discarding them.
  - Local writes record pending metadata in the same Room transaction; network-constrained WorkManager one-time work (coalesced) plus 6-hour periodic recovery handles retries/backoff and restarts. Foreground Firestore observers are limited to one newest-change query per collection while the UI is started, skipping initial snapshots and debouncing; no polling.
  - Per-UID DataStore keys isolate setup state, last-sync time, and cursors. Sign-out stops sync/listeners and keeps local rows for guest mode. `SyncVisibility` hides other accounts' owned rows while signed in, but Room is documented as one device-level cache (not per-account encryption) and the `settings` row is shared device-wide. Account deletion uses a real `FirestoreCloudDataCleaner` to batch-delete `/users/{uid}` before deleting the Firebase user, then detaches local sync metadata without deleting local rows.
  - `firestore.rules` is production default-deny, owner-only, strictly validates envelopes/payloads/ranges/dates/revisions and tombstone finality (fixed `settings` exception), and is verified by local-emulator tests under `firestore-tests/`.
  - Backup format v8 adds optional `syncRecords`; restore planning preserves supplied IDs/ownership, tombstones dropped owned rows, and never tombstones fixed `settings`.
- **Reason:** keeps offline-first behavior and all existing IDs/backups intact, gives explicit user control over first merge, makes retries/multi-device conflicts deterministic without silent data loss, and enforces strict per-account boundaries.
- **Consequences:** tombstones are retained indefinitely as identity reservations with no in-app cloud-trash UI; Room local cache is not erased on sign-out; `app/google-services.json` remains required for real runtime sync and must never be fabricated/committed. Multi-user vehicle sharing remains out of scope. Full design and mapping: [../CLOUD_SYNC.md](../CLOUD_SYNC.md).
- **Evidence:** `data/sync/`, `data/cloud/Firestore*`, `data/db/SyncEntities.kt`, `FleetDatabase.kt` (`MIGRATION_8_9`), `BackupManager.kt` (`VERSION = 8`), `firestore.rules`, `firestore-tests/`, `SyncEngineTest` (14), `SyncManagerTest` (8), `SyncEntityMapperTest` (5), `SyncRestorePlannerTest` (6), `SyncVisibilityTest` (2), `BackupV8SyncTest` (3), `MigrationTest` (4 instrumented).

### D-017 — Release 3 sharing uses canonical `/sharedVehicles`, rules-only authorization, and transaction-written audit
- **Date:** 2026-12-23 (unreleased Release 3)
- **Context:** Release 2 sync is strictly per-account. Release 3 must let an owner share one existing vehicle with multiple members who collaboratively log fuel/charging/ride-only/odometer, maintenance, and expenses with attribution, invitations, roles, offline safety, revocation, ownership transfer, and stop sharing — without duplicating the vehicle per member, exposing private account tariffs/settings, or relying on hidden UI for security. No FleetPulse backend or Cloud Functions exists.
- **Options considered:** copy a separate cloud vehicle per member; merge all data into one account's personal path; add Cloud Functions for invitations/authorization; rely on UI role checks; hard-delete shared records. Rejected: copies break shared identity/history, personal paths violate account isolation, Cloud Functions add a backend/deployment dependency, UI-only checks are bypassable, and hard deletes lose audit/history.
- **Decision:**
  - One canonical owner-rooted shared tree `/sharedVehicles/{vehicleId}` reusing the owner's `vehicleSyncId` and same child `syncId`s; children are `usageEntries`, `maintenanceEntries`, `maintenanceSchedules`, `calibrationPoints`, and `reserveEvents`. `priceHistory`/`settings` remain private. Sharing an existing synced vehicle moves/copies canonical documents in one transaction and removes the owner's old personal copies; failure leaves private data intact.
  - Roles: owner (all control, config/schedules/calibration, member/invitation management, atomic ownership transfer, owner-confirmed stop sharing), editor (add entries; update/delete own records via tombstones only), viewer (read-only). Removal, revocation, and stop sharing take effect server-side immediately; pending local writes of removed members stay local `FAILED` with an explanation and are never uploaded under another account.
  - Invitations are 256-bit URL-safe random tokens used as document IDs under `/sharedVehicles/{vehicleId}/invitations/{token}` with 7-day expiry, optional email match, `pending/revoked/accepted` status, explicit signed-in/sync-enabled acceptance, single-use consumption, duplicate-membership denial, and no Firebase Dynamic Links. Link/code (`fleetpulse://invite?v=…&t=…`, `{vehicleId}:{token}`) is shared manually via Android share sheet; the app does not send email.
  - Authorization is enforced in `firestore.rules` with default deny, member-only reads, role/revision/immutability/cross-vehicle checks, owner-only management/transfer/stop, append-only actor-bound audit entries, and collection-group `members.uid` index; no Cloud Functions are deployed. UI/ViewModel guards provide UX only.
  - Shared records keep immutable `createdBy`/`createdAt` and per-write `lastModifiedBy`/revisions/content hashes using the Release 2 sync engine; attribution labels use safe member names or generic fallbacks and never expose UIDs/tokens. Transactions append audit entries for share/stop/invite/member/role/ownership changes and shared record updates/deletes.
  - Room v10 adds nullable `sync_records.sharedVehicleId` plus local-only `shared_vehicles`, `shared_members`, `shared_invitations`, `shared_sync_cursors` tables in an additive migration with no personal-row changes; backup stays v8 with optional `sharedVehicleId`. Deleting active/revoked shared vehicles and backup restore are locally blocked; shared-vehicle root deletion is denied by rules.
  - Shared calculations use each device's private tariffs/settings (so costs can differ across members); shared history converges via Room/targeted listeners and existing pure formulas.
- **Reason:** preserves one shared vehicle identity/history and all personal/history IDs, keeps offline-first behavior, enforces least privilege server-side without adding a backend, and makes revocation/attribution auditable.
- **Consequences / limitations:** rules/indexes were deployed to the configured local test project `fleetpulse-b9735` and same-device two-account owner/editor sharing, invitation denials, removal/preservation, atomic transfer, stop/re-share, guards, and audit were verified against production Firestore on a configured debug build (2026-12-24). Two separate physical devices/live refresh, cross-app `fleetpulse://invite` deep-link/share-sheet hand-off, runtime viewer role, and configured account deletion remain unverified; no Cloud Functions means manual invitation delivery, client-transaction audit writes (no separate audit viewer, creates not separately audited), fixed 7-day TTL, and no shared tariff/settings sync; same-field conflicts retain the local-edited version as a new shared record; account deletion currently cleans `/users/{uid}` only and does not clean `/sharedVehicles` ownership/memberships. `app/google-services.json` remains uncommitted/ignored so fresh clones/CI are guest-only. Full reference: [../SHARING.md](../SHARING.md).
- **Evidence:** `data/sync/Sharing*.kt`, `data/db/SharingEntities.kt`, `FleetDatabase.kt` (`MIGRATION_9_10`, `MIGRATION_10_11`), `data/cloud/FirestoreSyncGateway.kt`, `firestore.rules`, `firestore.indexes.json`, `firestore-tests/` (24 tests), `SharingTest` (23), `SyncManagerTest` (9), `MigrationTest` (6 instrumented), `ui/screens/SharingDialogs.kt`, `ui/SharingUiModels.kt`.

### D-018 — Same-device multi-account sharing uses per-account Room membership keys and account-owned shared writes
- **Date:** 2026-12-24
- **Context:** Real configured verification on one phone signed in as both an owner and an invited editor. Room schema v10 keyed `shared_vehicles` only by `vehicleSyncId`, so the editor's membership row overwrote the owner's role/status for the same canonical vehicle on the same device. Shared rows also needed account-safe visibility and write ownership so one account's pending/failed shared edit could not be shown to or uploaded by the other account.
- **Options considered:** assume one account per device (rejected: same-device multi-account supported and exercised); duplicate the vehicle per account locally (rejected: breaks canonical IDs/history); wipe local data on sign-out (rejected: guest-mode preservation and data-loss risk); leave schema and hide only by UI (rejected: wrong roles/statuses and cross-account upload risk).
- **Decision:**
  - Room schema v11 rebuilds `shared_vehicles` with composite primary key `(vehicleSyncId, memberUid)` and copies existing rows unchanged (`MIGRATION_10_11`), keeping independent owner/editor/viewer rows per account on one device.
  - `SyncVisibility` shows shared rows only through the active account's membership row (or a shared `SYNCED` row adoptable by a member), hiding another account's private rows and pending/failed shared rows. Shared local edits/deletes are assigned to the acting account as sync owner while preserving `createdBy`/updating `lastModifiedBy`; `applyRemoteDocument` never overwrites or uploads another account's pending/failed shared row.
  - First sync of an account with zero personal local/cloud rows still runs `initialSync(uid, MERGE)` so shared memberships/roots/history are discovered before the account is marked ready; restore/delete guards consider shared/revoked memberships across accounts on the device.
  - Rules fixes from live verification: split personal `/users` `get`/`list` rules; owner share transaction may read an absent shared root and its own absent membership; invitee acceptance reads only the invitation and own absent membership (rules validation on writes enforces active root/sharing). Deployed ruleset verified byte-identical to local `firestore.rules`.
- **Reason:** preserves one canonical shared vehicle/history while making same-device account switching role-correct and preventing cross-account uploads without wiping local data.
- **Consequences / limitations:** Room remains one device-level unencrypted cache; schema migration adds a v10→v11 instrumented test (6/6 total on `emulator-5554`); same-device flows are verified but two-device live refresh/cross-app hand-off/viewer runtime/account deletion remain open gates. `MigrationTest` now has 6 instrumented tests.
- **Evidence:** `FleetDatabase.kt` (`MIGRATION_10_11`), `SharingEntities.kt`, `SyncVisibility.kt`, `SyncEngine.kt`, `SyncManager.kt`, `SyncWriteHook.kt`, `FleetRepository.kt`, `SharingStore.kt`/`SharingManager.kt`, `FirestoreSyncGateway.kt`, `firestore.rules`, `SharingTest` (23), `SyncManagerTest` (9), `MigrationTest` (6), [../SHARING.md](../SHARING.md).

### D-019 — Break-even payback uses actual logged daily average, not a horizon
- **Date:** 2026-12-27 (released in v5.10.0 on 2026-12-28)
- **Context:** The horizon-based break-even plan was hard to understand. The user asked for the EV-vs-comparable-petrol running-cost difference multiplied by actual daily average running kilometres, divided into the EV vehicle cost to show how long the EV takes to recover its cost. Battery wear is already part of running cost, so battery cost must not be double-counted. No year/month horizon display is wanted.
- **Options considered:** keep the prospective horizon planner and add a second payback figure; replace the planner in place using logged daily distance and keep legacy storage untouched; add a new schema field for actual daily average.
- **Decision:** `CalcEngine.breakEvenPlan` computes EV running cost/km = effective electricity tariff ÷ efficiency + existing battery wear/km, petrol running cost/km = effective petrol tariff ÷ comparable km/L, saving per day = (petrol − EV) ₹/km × actual daily average km, and payback days = EV vehicle cost (purchase price, no added battery cost) ÷ saving per day. Actual daily average = eligible mileage distance ÷ day span between the first and last dated non-Ride-only usage readings; it requires a positive span and positive distance and is unavailable otherwise. Missing inputs are named and non-positive savings return `NotViable`. UI shows payback in days only, with no horizon input or year/month display. `bepHorizonMonths` remains nullable and untouched in Room/backup/sync for compatibility but is ignored by the formula and UI; no schema, backup-format or sync-rule change.
- **Reason:** matches the requested formula, uses actual logged use instead of arbitrary planning horizons, keeps battery wear counted once, remains honest when data is missing, and preserves existing data and backups.
- **Consequences:** legacy saved horizon values are preserved but invisible; payback is unavailable until dated distance readings with a positive span exist; calculation remains separate from measured EV-vs-petrol savings.
- **Evidence:** `CalcEngine.kt` (`VehicleAllTimeStats.actualDailyAvgKm`, `breakEvenPlan`); [../CALCULATION_LOGIC.md](../CALCULATION_LOGIC.md) "Break-even / payback planning"; [../USER_GUIDE.md](../USER_GUIDE.md) "Payback planning"; `BreakEvenTest` (14).

### D-020 — In-app updates are manifest-verified, fail-closed, and hand off to Android's system installer
- **Date:** 2026-12-29 (shipped in v5.11.0; no schema/backup/sync change)
- **Context:** the existing update check opened a validated GitHub release page only. Milestone 4 asks for release-generated update metadata, version-code-aware checks, scheduled background checks, a Home update chip with dismissal/mandatory policy, resumable in-app APK download with progress/retry, integrity/signature/package verification, and automatic Android installer hand-off — without weakening offline use, bypassing Android consent, or touching published tags/assets.
- **Options considered:** keep release-page-only checks (rejected: no in-app download/progress/resume/verification); download APKs automatically or install silently via `PackageInstaller` (rejected: violates Android consent, privacy, and user-control requirements); trust GitHub metadata and launch the APK directly without verification (rejected: spoof/mismatch/corruption risk); add a release manifest asset, `versionCode`-authoritative validation, explicit on-tap app-private resumable download with fail-closed verification, and FileProvider hand-off to the system installer (chosen).
- **Decision:**
  - The release workflow generates schema-v1 `update-manifest.json` from the built APK's actual size/SHA-256, tag/version, official asset/page URLs, `CHANGELOG.md` notes (truncated to 1,200 chars + `…` if longer) and an optional `mandatory` flag (only via `workflow_dispatch`), appends its hash to `SHA256SUMS`, and publishes it as a release asset. Published pre-M4 releases without a manifest keep release-page-only behavior; never retrofit historical assets.
  - Update checks (`AppUpdateRepository`, shared DataStore 24h cache/throttle) tolerate GitHub metadata only after validation: stable non-draft/non-prerelease, SemVer tag, official repository release URLs, manifest schema/package/version-tag match, positive `versionCode`, positive APK size ≤ 150 MiB, 64-hex SHA-256, capped notes, optional boolean mandatory. `versionCode` is authoritative for availability (`greater than installed` is available; equal/lower is up to date; mismatched tag/version or parse/network failures fail closed). Startup/resume checks are throttled; one unique network-constrained 24h `UpdateCheckWorker` (`ExistingPeriodicWorkPolicy.KEEP`, 6h initial delay) shares the cache; manual checks bypass the throttle. Failures stay silent/non-blocking and offline use remains complete.
  - Home shows `UpdateAvailabilityChip` only for a newer compatible release, with installed/available version, short notes preview and details; About shows full details/controls. Non-mandatory dismissal is stored per release key in DataStore and cleared for a later release; `mandatory` notices cannot be dismissed but do not bypass Android confirmation or disable offline use.
  - Downloads happen only on explicit tap into app-private `filesDir/updates`, resume `.part` files using HTTP Range (validated `206 Content-Range`; `200` restarts cleanly), bound writes to manifest size, and report percentage/progress. Verification requires exact size, SHA-256, package name, manifest `versionCode` (> installed), `minSdk ≤ current SDK`, and exact set match of installed app signer SHA-256 with APK archive signer SHA-256. Rejected/corrupt files are deleted; retryable network failures keep the partial file; obsolete files in the update directory are cleaned. Verified files only are handed to Android via FileProvider `ACTION_VIEW` APK MIME with read grant; missing unknown-apps permission opens settings and auto-retries on resume. There is no `PackageInstaller` or silent-install path.
- **Reason:** gives users real in-app update progress/resume/verification while keeping update trust fail-closed, respecting Android's installer consent/unknown-sources UI, and preserving offline usability and historical release immutability.
- **Consequences:** future update changes must keep manifest/APK URL allow-lists, fail-closed verification, exact signer-set equality, app-private storage, no automatic download/silent install, and legacy release-page fallback. v5.11.0 published the first update manifest (schema 1, versionCode 24, APK size/SHA-256 match, hash in `SHA256SUMS`); real end-to-end newer-release download/installer/unknown-sources/mandatory/dismissed verification remains device-pending until a compatible newer signed build is available to a device. No Room schema, backup format, Firestore rules/indexes, calculation formula, or sync semantics change; `REQUEST_INSTALL_PACKAGES` and installer `<queries>` are manifest-visible privacy/security changes requiring PRIVACY/README/VERIFICATION updates.
- **Evidence:** `data/update/UpdateManifestParser.kt`, `UpdateDownload.kt`, `UrlConnectionUpdateDownloadClient.kt`, `UpdateCheckWorker.kt`, `AndroidUpdatePlatform.kt`, `AppUpdate.kt`, `AppUpdateRepository.kt`, `UpdatePresentation.kt`, `ui/components/UpdateComponents.kt`, `ui/MainViewModel.kt`, `ui/screens/DashboardScreen.kt`, `ui/screens/AboutScreen.kt`, `AndroidManifest.xml`, `res/xml/file_paths.xml`, `.github/workflows/release.yml`, `docs/RELEASE_PROCESS.md`, `docs/ARCHITECTURE.md` "App update flow", `docs/VERIFICATION.md`; tests `UpdateManifestParserTest` (12), `AppUpdateManifestRepositoryTest` (8), `UpdateApkDownloaderTest` (19), `UpdateMetadataParserTest` (14), `AppUpdateRepositoryTest` (12), `AppVersionTest` (7), full suite **498 tests / 50 files** green on 2026-12-29, POCO F5 debug smoke (Home/About up-to-date, manual check, WorkManager scheduling), first manifest published by Release workflow run `52447002349` (`update-manifest.json`, 1,728 bytes, verified offline against the published APK and `SHA256SUMS`).


### D-021 — One shared range/reserve model; percentage reserve stored additively in schema v13
- **Date:** 2026-12-29 (Milestone 5; shipped in v5.12.0, based on `3f3c96a` after published v5.11.0)
- **Context:** Milestone 5 asks for a user-configurable reserve percentage (default 15%, sensible range), estimated remaining range, reserved range, actual usable range, recommended charging odometer = current odometer + usable range, consistent across Dashboard, Trip estimator, Charging/refuel recommendations and Vehicle analytics, using reliable health/recent efficiency/calibration data, never inventing recommendations or subtracting reserve twice. The codebase previously computed range in separate places (next-event forecast, trip estimate, reserve mileage summary) and had no persisted reserve setting.
- **Options considered:** duplicate reserve/range formulas in each screen/domain path (rejected: drift and double-subtraction risk); store a per-vehicle reserve or distance-based reserve (rejected for this milestone: spec requires a percentage setting and distance-based reserve was deferred); store reserve in DataStore only (rejected: it must backup/sync with settings and survive migration; Room settings is the existing home for warning thresholds and defaults); subtract reserve in both the range model and the forecast (rejected: double subtraction).
- **Decision:**
  - `domain/RangeRecommendation.kt` is the single source of truth for full range, remaining range at current charge/fuel, reserved range (`remaining × reserve% / 100`), usable range (`remaining − reserved`), and recommended charge/refuel odometer (`current odometer + usable range`), plus explicit `Result.Unavailable` reasons. `CalcEngine.evaluate` exposes `rangeByVehicle`.
  - EV full range uses latest verified km/charge, then all-time verified average, then rated range (labelled); a reliable measured `BatteryHealth` estimate is applied **once** to the rated-capacity-normalised km/charge basis. Current charge comes from a confirmed Full Charge (100%, non-estimated), a supported dashboard `socAfter` percentage (non-estimated), or calibrated-voltage interpolation (marked estimated with basis).
  - ICE uses last verified full-to-full efficiency then all-time/rated; remaining fuel = tank − km since last full tank ÷ efficiency + eligible partial refills, clamped; missing full-tank or inconsistent odometer yields explicit unavailable state.
  - `SettingsEntity.reservePercent: Double = 15.0` in Room schema **v13** via additive `MIGRATION_12_13` (`ALTER TABLE app_settings ADD COLUMN reservePercent REAL NOT NULL DEFAULT 15.0`, guarded by `columnExists`; `13.json` generated; v12→v13 instrumented test added). Values are sanitized to finite 0–50 with 15% fallback.
  - Backup JSON stays **v8** and sync settings payload schema stays 1, carrying optional `reservePercent` with legacy/invalid fallback 15%; `firestore.rules` allowlists the field and validates null or numeric 0–50, with local emulator test cases (not deployed in this pass).
  - `NextEventPrediction` uses `RangeRecommendation`'s `usableRangeKm` directly for forecast days and retains `remainingRangeKm` for display so reserve is never subtracted twice. `TripEstimator` uses reliable battery health for EV capacity and compares trip pack energy against reserve-adjusted usable energy; UI shows the shared range card and full-battery/tank range. Settings validates 0–50 and shares explanatory copy.
- **Reason:** one auditable formula keeps Dashboard, Trips, forecasts and analytics consistent; additive storage preserves existing data, backups and published history; explicit unavailable states and provenance labels avoid fabricated estimates.
- **Consequences:** additional reserve/range fields in settings affect Room schema v13, backup/sync mapping and Firestore rules (rules update not deployed yet); distance-based reserve, vehicle reference additions and Milestone 10 web work remain deferred. No historical tags/assets or published v5.11.0 are modified; this work shipped in v5.12.0.
- **Evidence:** `domain/RangeRecommendation.kt`, `NextEventPrediction.kt`, `CalcEngine.kt`, `TripEstimator.kt`, `data/db/Entities.kt`/`FleetDatabase.kt`, `13.json`, `MigrationTest`, `RangeRecommendationTest` (11), expanded `BackupManagerTest`/`SyncEntityMapperTest`, `firestore.rules`/`firestore-tests/rules.test.js`; `./scripts/verify.sh` green with **510 tests / 51 files**, lint 0 errors / 29 warnings; docs in [../CALCULATION_LOGIC.md](../CALCULATION_LOGIC.md), [../DATABASE_SCHEMA.md](../DATABASE_SCHEMA.md), [../VERIFICATION.md](../VERIFICATION.md), [../FEATURE_REGISTRY.md](../FEATURE_REGISTRY.md), [../USER_GUIDE.md](../USER_GUIDE.md); ledger `AGENT-20261229-RANGE-05`.

### D-022 — Milestone 6 advanced costs are additive estimates on Room schema v14, with conventional payback preserved
- **Date:** 2026-12-30 (implemented; shipped as v5.13.0 on 2026-12-31)
- **Context:** The app needed to support BaaS/battery-subscription ownership, editable petrol comparisons and estimated savings, and optional rooftop solar charging without silently inventing assumptions, changing conventional EV payback results, rewriting historical records, or breaking backups/sync/published releases.
- **Options considered:** overwrite/replace the existing BEP formula and data model (rejected: regresses v5.10.0 actual-use payback and legacy data); store assumptions only in UI state/DataStore (rejected: must backup/sync with vehicles/settings and survive migration); treat blank solar cost as free electricity or silently default other blanks (rejected: misleading economics and fabricated numbers); add a new backup/sync schema version (rejected: additive optional fields with safe fallbacks keep v8/schema 1 compatibility).
- **Decision:**
  - Additive Room schema **v14** (`MIGRATION_13_14`) adds nullable/defaulted ownership/subscription/petrol-comparison fields on `vehicles` and optional solar fields on `app_settings`; existing rows default to conventional ownership and solar disabled. Backup v8 and sync payload schema 1 carry the fields optionally with safe legacy/invalid fallbacks; `firestore.rules` allowlists/validates them locally (not deployed in this pass).
  - `domain/OwnershipCost.kt` is the single pure-Kotlin source for `breakEvenPlan`, `savingsComparison` and `solarEstimate`. Conventional ownership with no new assumptions delegates to the unchanged `CalcEngine.breakEvenPlan`, preserving existing results.
  - BaaS excludes the rented battery purchase price from upfront investment/payback, adds the refundable-unassumed deposit and subscription payments at the selected frequency/duration (blank duration assumes the labelled comparison period; shorter duration charges active months only), and applies battery replacement per owner/provider/shared agreement (`provider` = ₹0, shared uses entered owner share). Missing required BaaS inputs are reported as incomplete, never guessed. Blank ownership period uses a labelled 5-year default; blank maintenance/other costs are labelled ₹0/excluded.
  - The savings comparison separates recorded actual EV operating spend from projected assumptions, compares purchase/energy/petrol/maintenance/battery-replacement/subscription/other costs over the period, and is labelled an estimate rather than verified real-world savings.
  - Solar is opt-in with primarily-solar label, solar share 0–100%, grid tariff and optional solar generation/opportunity cost. Estimates apply `Grid Energy × Grid Tariff + Solar Energy × Solar Cost`, preserving total consumed energy, maintenance and battery wear. Blank solar cost is labelled ₹0 direct payment (not zero economic cost); all-solar with no grid and no solar cost reports insufficient payback. Historical charging rows and recorded costs are never rewritten.
- **Reason:** keeps calculations honest and auditable, preserves conventional behavior and published data/artifacts, and clearly distinguishes recorded history from editable planning assumptions.
- **Consequences / limitations:** schema v14 adds a v13→v14 instrumented test; the full `MigrationTest` suite **9/9 passed** on `emulator-5554` (Android 17) on 2026-12-30. The local rules suite **26/26 passed** on 2026-12-30 (not deployed; deployed baseline remains the 2026-12-28 ruleset). Unset Milestone 6 nullable vehicle/settings fields are omitted from encoded sync payloads to stay within Firestore's 1,000-expression budget. A targeted emulator UI/Compose pass covered the ownership/BaaS/petrol form, Dashboard/Analysis estimated savings cards and Settings solar validation/persistence with no FATAL/ANR; full device acceptance remains pending. Released in v5.13.0 (versionCode 26); `v5.12.0` and earlier historical tags/assets remain untouched.
- **Evidence:** `domain/OwnershipCost.kt`, `ui/components/OwnershipForm.kt`, `data/db/Entities.kt`, `FleetDatabase.kt` (`MIGRATION_13_14`), `FleetPulseApp.kt`, `BackupManager.kt`, `SyncEntityMapper.kt`, `CalcEngine.kt`, `Screen` integrations (`VehicleSetupWizard`, `VehiclesScreen`, `DashboardInsights`, `DashboardScreen`, `AnalysisScreen`, `SettingsScreen`), `14.json`, `MigrationTest` (9/9), `OwnershipCostTest` (19), `BackupManagerTest` (22), `SyncEntityMapperTest` (7), `firestore.rules`/`firestore-tests/rules.test.js` (26/26); version-bumped `./scripts/verify.sh` green on 2026-12-30 with **531 JVM tests / 52 files**, lint 0 errors / 29 warnings, debug APK 26,970,287 bytes with badging `5.13.0` / versionCode 26; docs in [../CALCULATION_LOGIC.md](../CALCULATION_LOGIC.md), [../DATABASE_SCHEMA.md](../DATABASE_SCHEMA.md), [../VERIFICATION.md](../VERIFICATION.md), [../FEATURE_REGISTRY.md](../FEATURE_REGISTRY.md), [../USER_GUIDE.md](../USER_GUIDE.md); ledger `AGENT-20261230-COST-06` and release task `AGENT-20261231-REL-513`.
