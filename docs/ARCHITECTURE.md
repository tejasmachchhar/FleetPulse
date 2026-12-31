# Architecture

FleetPulse is a single-activity Android app written in Kotlin with Jetpack Compose. It is intentionally local-first: Room is the source of truth, DataStore holds small preferences, and WorkManager performs daily local reminder and update checks plus optional background sync recovery. There is no FleetPulse backend and no analytics. Vehicle/usage data stays on the device unless the user exports it, signs in with a configured Firebase build and enables optional personal Firestore synchronization (Release 2), or opts into Release 3 multi-user sharing of a specific vehicle. The app declares the `INTERNET` permission for documented optional purposes — the vehicle-reference update check, latest-stable-release metadata and `update-manifest.json` checks against this project's public GitHub repository plus an explicit on-tap verified APK download, optional Google sign-in when a build includes Firebase configuration and the user chooses to sign in, personal Firestore sync of selected user records for that signed-in account, and shared-vehicle Firestore sync for vehicles explicitly shared with members (see [Universal vehicle support](#universal-vehicle-support), [App update flow](#app-update-flow), [Firebase setup](FIREBASE_SETUP.md), [Cloud sync](CLOUD_SYNC.md), [Sharing](SHARING.md), and [PRIVACY.md](../PRIVACY.md)). It declares `REQUEST_INSTALL_PACKAGES` only to hand a verified update APK to Android's system package installer; FleetPulse never installs silently, Android's confirmation and unknown-apps permission always apply, and the app remains fully usable offline in guest mode.

Companion documents: [CALCULATION_LOGIC.md](CALCULATION_LOGIC.md) (formulas), [DATABASE_SCHEMA.md](DATABASE_SCHEMA.md) (schema and backups), [CLOUD_SYNC.md](CLOUD_SYNC.md) (sync design/mapping/conflicts/security), [SHARING.md](SHARING.md) (Release 3 sharing/invitations/roles/audit), [CODEBASE_INDEX.md](CODEBASE_INDEX.md) (navigation), [FEATURE_REGISTRY.md](FEATURE_REGISTRY.md) (feature status). Multi-agent working rules: [development/AGENT_WORKFLOW.md](development/AGENT_WORKFLOW.md).

## Goals

- Keep the calculation engine pure Kotlin so it can be tested without Android.
- Make every stored value traceable to a user-entered record.
- Separate sample records from genuine records with `isSample`.
- Never silently hide a missing value behind a zero or a fabricated result.
- Keep data on the device unless the user explicitly exports it, chooses an external feedback/support action, or opts into configured personal Firestore sync while signed in.
- Make feedback low-effort without silently collecting vehicle or financial data.
- Preserve the reference behaviour of the original FleetPulse v4 prototype while using native Android storage and UI.

## Layers

```text
┌──────────────────────────────────────────────────────────────┐
│ UI: Compose screens, navigation, dialogs, charts             │
│     MainActivity, screens/*, AccountScreen, components/*     │
└──────────────────────────────┬───────────────────────────────┘
                               │ UiSnapshot / auth actions
┌──────────────────────────────▼───────────────────────────────┐
│ Presentation: MainViewModel                                  │
│     StateFlow<UiSnapshot>, auth session/actions, filters,   │
│     imports, verification                                    │
└──────────────────────────────┬───────────────────────────────┘
                               │ EngineState + optional account
┌──────────────────────────────▼───────────────────────────────┐
│ Domain: pure Kotlin                                          │
│     CalcEngine, PetrolPricing, NumberText,                   │
│     VerificationSuite, SampleData                            │
└──────────────────────────────┬───────────────────────────────┘
                               │ entities and flows
┌──────────────────────────────▼───────────────────────────────┐
│ Data: Room, DataStore, backup/CSV, repository, auth+sync     │
│       + update manifest/download/verifier                    │
│     FleetRepository, FleetDatabase, BackupManager,           │
│     AppPreferences, auth/AuthRepository, data/sync/*,        │
│     data/cloud/FirestoreSyncGateway + cleaner, data/update/* │
└──────────────────────────────┬───────────────────────────────┘
                               │ local storage (Room is truth)
┌──────────────────────────────▼───────────────────────────────┐
│ Platform: Application, WorkManager, notifications, SAF,      │
│     update installer hand-off/FileProvider, Firebase/         │
│     Credential Manager when configured                        │
└──────────────────────────────────────────────────────────────┘
```

### UI layer

- `MainActivity` is the only activity. It enables edge-to-edge drawing, collects preferences, the UI snapshot and optional account session state, and shows either onboarding, a loading state, or the main scaffold.
- `MainScaffold` owns the `NavHost`, bottom navigation, and the Quick Entry speed-dial FAB.
- Bottom destinations are still Dashboard, Vehicles, Usage Log, Maintenance, and More; Analysis is a detail destination reached from Home or More (`analysis?tab=usage|mileage|costs|energy`), `analytics` opens the Milestone 7 History analytics screen from More or Analysis, `vehicles?focus=<id>` opens the Garage scrolled to one vehicle, and `account` opens the optional account screen from More. Other detail destinations are Feedback & Support, bug/feature/general report forms, Support FleetPulse, Calibration, Settings, Data Management, User Guide, Calculation Verification, and the entry form.
- More sub-pages use the shared `SubpageScaffold`, which pins a Material 3 top app bar (Back, title/subtitle, optional actions) above a scrolling content area. Its nested Scaffold consumes zero extra window insets so the root `safeDrawing` padding is not doubled; only content scrolls.
- `Scaffold` uses `WindowInsets.safeDrawing`; full-screen editors use the same inset policy. Editable fields request bring-into-view when the IME inset changes.
- Screens receive immutable data and callbacks. They do not open the database directly.
- `ui/components/` contains shared cards, fields, empty states, Canvas charts, `ScrollableDialog`/`KeyboardAwareFormDialog`, `Tooltips.kt`, and the Milestone 4 `UpdateComponents.kt` Home update chip + shared download/install status controls. No chart library is used.
- `ui/theme/` defines the Material 3 palette, typography, dark/light handling, system-following status palettes, and vehicle colours.
- Home (`DashboardScreen`) renders `UpdateAvailabilityChip` near the top only for a newer available release; About shows release details and the same download controls. Legacy releases without an update manifest show the release page only.

### Presentation layer

`MainViewModel` is an `AndroidViewModel` that combines the repository's Room/DataStore flows into one `UiSnapshot`:

```kotlin
data class UiSnapshot(
    val state: EngineState,
    val evaluation: EvalResult,
    val filter: DashboardFilter,
)
```

- `repo.state` is a combined `Flow` of vehicles, usage, maintenance, prices, calibration, and settings.
- `filter` holds the selected vehicle, period key, and custom range.
- `CalcEngine.evaluate(state, options)` runs whenever either source changes.
- `snapshot` is shared with `SharingStarted.WhileSubscribed(5_000)` to avoid recomputation when the UI is not collecting.
- `rawState` exposes the un-evaluated state for edit forms and import building.
- One-shot messages use a `MutableSharedFlow` to avoid duplicate toasts after configuration changes.
- Backup import is previewed in `lastImportPreview`; the write happens only after explicit confirmation.

The view model also owns validation that needs the full dataset, such as duplicate odometer detection, duplicate entry detection, and the "at least one vehicle must remain" rule. Release 3 adds `sharingState` (Room sharing metadata + sync records + sync state) and policy guards/actions for share, invite, revoke, accept, roles, ownership transfer, stop sharing, and role-aware row/vehicle edits. Milestone 4 adds `appUpdateState` (`Idle`/`Checking`/`UpToDate`/`UpdateAvailable`/`Offline`/`Unavailable`/`Invalid`), `updateDownloadState` (`Idle`/`Downloading`/`Verifying`/`InstallerOpened`/`PermissionRequired`/`ReadyToInstall`/`Failed`), and actions `checkForAppUpdate(manual)`, `onAppResumed()`, `dismissUpdate(release)`, `downloadAndInstallUpdate()`, `openUpdateInstallSettings()`, and `openVerifiedUpdateInstaller()`; these coordinate the update repository, downloader, and installer launcher without screens touching files or intents directly.

For the optional account, `MainViewModel` exposes `authSession`, `authBusy`, `deleteReauthRequired`, sync status/decision actions (`syncState`, `retrySync`, `setCloudSyncEnabled`, `chooseInitialSync`, `syncNow`), and navigation-safe actions (`signInWithGoogle`, `signOut`, `deleteAccount`, `cancelDeleteReauth`). Screens only observe these states and call the view-model actions; they never call Firebase or Credential Manager directly. Local saves update Room immediately and enqueue coalesced sync work; sign-in/sign-out/delete never replace the local snapshot.

### Domain layer

The domain layer has no Android dependencies.

- `CalcEngine` evaluates entries in date order, computes distances, energy, costs, full-to-full stretches, all-time statistics, battery wear, maintenance states, period metrics, and calibration checks. It also resolves the tariff in force per energy source (`currentTariffs`) and reports sources used by active vehicles with no effective tariff (`missingTariffSources`), which Settings and the entry form use for coverage warnings. Milestone 5 adds `rangeByVehicle` from the shared range/reserve model.
- `RangeRecommendation` is the single range/reserve recommendation model (Milestone 5): estimated full range, remaining range at current charge/fuel, reserved range, usable range and recommended charge/refuel odometer, with explicit unavailable states. It combines verified efficiency, reliable measured `BatteryHealth` (applied once), dashboard/calibrated-voltage SoC provenance and ICE last-full-tank plus eligible partial refills. `NextEventPrediction` uses its usable range directly so reserve is not subtracted twice.
- `HistoryAnalyticsEngine` (Milestone 7) projects the existing `EvalResult` for one selected vehicle and date range into EV/ICE summary cards, daily added-vs-consumed points (consumption allocated only from closed verified full-to-full intervals by mileage distance; open intervals reported separately), and a date-grouped session feed. It deduplicates by entry id, excludes ERROR entries from totals, reuses `BatteryHealth`/wear/charger-efficiency models, omits unsupported metrics (no duration/power/temperature/quality values are fabricated), and never mutates records.
- `PetrolPricing` implements the two-of-three quantity/unit-price/amount relationships.
- `TripEstimator` turns a planned distance into energy, cost and remaining-charge estimates. It consumes the same `VehicleAllTimeStats`, calibration interpolation, date-scoped tariffs and range/reserve model as `CalcEngine`, returns an explicit basis ("verified last charge", "all-time average", "rated range"), compares EV trips with reserve-adjusted usable energy, shows full-battery range and the shared range card when SoC is known, and names missing inputs instead of zero-filling. It is a planning estimate, not a second efficiency engine.
- `VehicleConfigImport` owns the versioned `fleetpulse.vehicle_config.v1` contract: one `SpecField` metadata table drives prompt generation, strict local JSON validation, editable review drafts, duplicate detection and conversion into `Vehicle` + canonical `referenceRawJson`. It has no Android or network dependencies and adds no AI API or credential flow; see [VEHICLE_CONFIG_IMPORT.md](VEHICLE_CONFIG_IMPORT.md).
- `EntryDefaults` holds the pure Quick Entry decisions: the vehicle fallback order (preset → last saved → dashboard filter → first) and whether a typed price should insert, update or leave the date-scoped tariff.
- `QuickEntryDialModel` (`ui/screens/QuickEntryDialModel.kt`, pure Kotlin with no Android imports) holds the pure Quick Entry speed-dial ordering: the last-used available action is primary and ordered last (nearest the thumb), unavailable EV/fuel options remain listed disabled, and an empty fleet yields only the add-vehicle fallback.
- `NumberText` parses and formats editable decimal text without locale-dependent commas or silent coercion.
- `VerificationSuite` runs the same reference cases shown in the in-app verification screen.
- `SampleData` builds the synthetic demo dataset. Its numeric records are reference values; names and registration numbers are demo labels.

The engine returns immutable result types (`EvaluatedUsage`, `VehicleAllTimeStats`, `PeriodStats`, `EvaluatedMaintenance`, `CalibrationCheck`). The UI never recalculates a formula; it renders the engine's result and basis labels.

### Data layer

- `FleetDatabase` is a Room database (Milestone 8 working tree schema v15: additive generation fields on vehicles/usage_entries/calibration_points and a `battery_replacements` table, with `domain/BatteryGenerations.kt` and generation-scoped calculators/analytics; schema v14 in FleetPulse 5.14.0/v5.13.0; schema v13 in v5.12.0; schema v12 in v5.11.0/v5.10.0/v5.9.0; schema v11 at v5.8.0) with fifteen entities (Milestone 8 adds `BatteryReplacement`): vehicles, usage entries, maintenance entries, maintenance schedules, price history, calibration points, reserve events, app settings, app metadata, `sync_records` (Release 2 sync identity/state/tombstones + Release 3 `sharedVehicleId`), and the four Release 3 sharing mirror tables (`shared_vehicles`, `shared_members`, `shared_invitations`, `shared_sync_cursors`). Schema v14 (`MIGRATION_13_14`, v5.13.0 Milestone 6) adds additive vehicle ownership/subscription/petrol-comparison columns and settings solar columns (`solarChargingEnabled`, `solarPrimarilySolar`, nullable `solarSharePercent`, `solarGridTariffInr`, `solarCostPerKwhInr`); `domain/OwnershipCost.kt` provides conventional/BaaS payback, editable petrol comparison/savings (estimate-only, separate from recorded spend) and optional rooftop solar charging estimates while preserving the existing conventional BEP formula. Schema v13 (`MIGRATION_12_13`) adds additive `app_settings.reservePercent REAL NOT NULL DEFAULT 15.0` for the range reserve. Schema v12 adds additive nullable/defaulted vehicle metadata for full-charge observations and calibration revisions (`lastObservedFullChargeVoltage`, `lastObservedFullChargeAt`, `calibrationRevision`, `calibrationUpdatedAt`, `originalFullChargeVoltage`). Schema v11 keys `shared_vehicles` by `(vehicleSyncId, memberUid)` so two signed-in accounts on one device keep independent roles/statuses for the same shared vehicle.
- DAOs expose `Flow` queries for observation and `suspend` queries for writes/reads. Writes use `@Upsert` where appropriate.
- Foreign keys cascade from vehicles to usage, maintenance, maintenance schedules, calibration, and reserve events. A vehicle deletion therefore removes its dependent records in one database operation. Applying a template or importing a pasted curve replaces a vehicle's calibration inside one transaction (`replaceCalibration`), so the curve is never left half-written.
- `FleetRepository` combines flows, filters rows through `SyncVisibility` for the signed-in account, wraps non-sample writes/deletes with the transactional `SyncWriteHook`, provides demo load/remove, and performs restore in a `withTransaction` through `SyncRestorePlanner`.
- `BackupManager` builds and parses the JSON v9 backup in the Milestone 8 working tree (v8 in released builds; v9 adds optional `batteryReplacements` and generation fields with legacy Gen 1 defaults) (including optional `syncRecords` metadata, including Release 3 `sharedVehicleId`, and Milestone 5 optional `settings.reservePercent` defaulting to 15% for older/invalid values), reads backups v1–v8 plus legacy v4 web-state files, preserves nullable fields (`distanceKm`, `hoursUsed`, `parts`, …) exactly as absent, and generates evaluated CSV text. Restore is a full dataset replacement locally blocked while an active, revoked, or restored-unverified shared vehicle is present across accounts so shared history/metadata isn't overwritten; sharing mirrors are cleared transactionally and restored shared rows get read-only `UNVERIFIED` placeholders until the post-restore shared sync verifies membership or marks access revoked.
- `AppPreferences` stores theme mode, onboarding completion and setup-chip dismissal, notification enablement, last dashboard filters, last entry mode/vehicle, notified reminder signatures, update dismissal key, and Milestone 7 local-only History analytics display preferences (date range, selected analytics vehicle, addition/usage visibility, visible session fields) in DataStore Preferences (`fleetpulse_prefs`). Analytics preferences are device-local and not part of Room, backup or cloud sync.
- The optional account layer stores only `linked_account_uid` and a generated `local_dataset_id` in the same DataStore via `AccountLinkStore`; these keys are not part of `AppPreferencesState` and no Room rows or backups are changed.
- `data/update/` implements release awareness and updates: `AppVersion` (SemVer ordering), `UpdateMetadataParser` (latest-stable release validation and official manifest-asset URL extraction), `UpdateManifestParser` (schema v1 validation with `versionCode` authority), `AppUpdateRepository` + `DataStoreUpdateCheckCache` (shared 24h throttle/cache for automatic checks and manual bypass), `UpdateCheckWorker`/`UpdateCheckScheduler`, `UpdateApkDownloader`/`UrlConnectionUpdateDownloadClient` (resumable app-private APK download, verification, cleanup), `UpdatePresentation.kt` (note summary), and `AndroidUpdatePlatform.kt` (`AndroidApkInspector`, `UpdateInstallLauncher`). Update dismissal key lives in `AppPreferences` (`dismissed_update_key`). No Room schema, backup format, Firestore rule, or calculation changes are involved.

### Optional account layer

- `auth/AuthRepository.kt` separates optional account operations from UI and data access. `UnavailableAuthRepository` is the guest-only fallback when `BuildConfig.FIREBASE_CONFIGURED` is false or the generated `google_app_id`/`default_web_client_id` resources are missing.
- `FleetPulseApp` initializes Firebase and wires `FirebaseAuthRepository` only when `FirebaseConfig.isConfigured(context)` is true and Firebase initialization succeeds. Failure falls back to `UnavailableAuthRepository`; Room, DataStore, onboarding and WorkManager are created regardless.
- `FirebaseAuthRepository` uses `CredentialManagerGoogleIdTokenProvider` (AndroidX Credential Manager + `GetGoogleIdOption`) to obtain a Google ID token and passes it to `AuthGateway.signInWithGoogleIdToken(...)` (Firebase `signInWithCredential(GoogleAuthProvider.getCredential(...))`). Tokens are never stored, logged, or shown; failures map to `AuthError` and user-safe text.
- `session` observes Firebase auth state and maps it to `AuthSessionState` (`Loading`, `NotConfigured`, `SignedOut`, `SignedIn`). Repeated sign-in attempts reuse an existing account; sign-in and delete-account operations are mutex-serialized to prevent duplicate prompts/accounts.
- Sign-out clears the optional link, Firebase session, active sync owner/listeners, and claiming state without touching Room data. Account deletion requires a fresh Google ID token for reauthentication, calls `CloudDataCleaner.clearAccountData(uid)` before `deleteCurrentUser()`, then detaches local sync metadata from that deleted UID without deleting local rows; the local link is cleared only after success. Local records and the user's Google Account are untouched.
- `data/cloud/FirestoreCloudDataCleaner` is the Release 2 cleaner: it deletes all eight collections under `/users/{uid}` in 400-document batches and propagates failures so account deletion cannot proceed with orphaned cloud data.

### Optional cloud sync layer (Release 2)

- `data/sync/SyncEngine.kt` implements pull/push sync, optimistic-concurrency conflicts, three-way merge, idempotent retries, exact-duplicate adoption, orphan-child deferral, tombstones, and initial guest/cloud decisions. `SyncManager` owns per-account session state, UI status, retry, foreground listeners, and worker entry; `SyncScheduler`/`SyncWorker` provide network-constrained WorkManager work with exponential backoff and 6-hour periodic recovery.
- `data/sync/RoomSyncLocalStore.kt` + `SyncWriteHook.kt` write pending metadata inside the same Room transaction as each local edit and materialise pulled remote documents back into Room. `SyncEntityMapper.kt` maps entities to canonical JSON payloads, hashes `"active:"`/`"deleted:"` + payload with SHA-256, and performs field-level three-way merges.
- `data/sync/SyncVisibility.kt` filters `FleetRepository` flows/snapshots so a signed-in account sees its own and unowned guest rows plus shared rows visible through its own membership rows (another account's pending/failed shared row is hidden), while guest mode sees the full device dataset; it is UI-level isolation in one device-level Room database, not encryption. See [CLOUD_SYNC.md](CLOUD_SYNC.md) §7 for cache/sign-out semantics.
- `FirestoreSyncGateway` uses server transactions for writes, paginated `Source.SERVER` queries (400 docs), aggregate `count()` checks, `FieldValue.serverTimestamp()`, and optional foreground observers that skip initial snapshots and debounce events. Only `app/google-services.json`-configured builds with a signed-in user and sync enabled perform Firestore I/O.
- `firestore.rules` enforces default deny, authenticated owner-only `/users/{uid}/{collection}/{docId}` paths (separate `get`/`list` rules so list/count queries work), exact envelope/payload validation (helpers + `p.get(field, null)` + exact envelope `size() == 14` keep full vehicle creates/archive updates under the 1,000-expression evaluation limit), revision increments, immutable ownership/creation fields, and tombstone finality (fixed `settings` singleton exception), plus the Release 3 `/sharedVehicles/{vehicleId}` member/role/invitation/audit rules. Rules are tested against the local Firestore emulator in `firestore-tests/rules.test.js` (26 tests; **26/26 passed locally on 2026-12-30**). The rules/indexes deployed to the configured test project `fleetpulse-b9735` remain the 2026-12-28 baseline (ruleset `1713642f-abcd-4504-a3c2-c5a199d4feb0`, 39,713 bytes, verified byte-identical to the then-local `firestore.rules` v5.11.0 baseline). v5.12.0 adds `settings.reservePercent` allowlist/range validation to local `firestore.rules`; v5.13.0 Milestone 6 adds optional ownership/subscription/petrol-comparison and solar field allowlist/validation, omits unset Milestone 6 nullable fields from sync payloads to stay inside Firestore's 1,000-expression evaluation budget, and keeps full validation; the updated rules and tests were **not deployed** in this pass.

### Optional multi-user sharing layer (Release 3)

- `data/db/SharingEntities.kt`, `data/sync/SharingModels.kt`/`SharingStore.kt`/`RoomSharingStore.kt` hold per-account shared vehicle/member/invitation caches (`shared_vehicles` keyed by vehicle + member UID in schema v11, unchanged in v12), role/status constants, invitation codec, attribution helpers, and audit action names.
- `domain/AdaptiveCalibration.kt` is pure Kotlin for ageing-aware full-charge observation analysis and optional adaptive 100% voltage calibration suggestions. It never writes automatically: confirmed Full Charge entries stay 100% SoC with any ending voltage stored as an observation; a suggestion requires ≥2 non-sample consistent lower observations since the last calibration update; explicit user confirmation moves only the 100% curve point through the existing transactional `replaceCalibration`; conflicts are explained and historical logs/metered energy are preserved.
- `data/sync/SharingManager.kt` implements owner share-existing-vehicle migration, invitations/revocation/acceptance/preview, member removal/role changes, atomic ownership transfer, stop sharing, refresh, and local metadata updates after server transactions. `SyncManager` runs a first merge pull for an empty personal account so existing shared memberships/roots/history are discovered and excludes the settings singleton from fresh-install local/cloud counts.
- `SyncEngine`, `SyncWriteHook`, `RoomSyncLocalStore`, and `FirestoreSyncGateway` route records with `sharedVehicleId` to `/sharedVehicles/{vehicleId}/...`, sync shared membership/history through targeted listeners, assign shared local edits to the acting account while preserving `createdBy`, preserve removed-member pending edits as failed local rows without retrying under another account, and adopt/reconcile restored unowned/`UNVERIFIED` shared rows on initial, incremental and pure-download sync. Personal paths stay private; tariffs/settings are not shared. Real configured runtime verification on `fleetpulse-b9735` (2026-12-24) covered same-device two-account owner/editor flows; two-device live refresh, cross-app deep-link hand-off, runtime viewer role, and configured account deletion remain unverified.
- UI: `SharingDialogs.kt` (share/manage/invite/accept), `VehiclesScreen` Share/Manage/Join shared actions and shared/revoked indicators, `UsageLogScreen`/`MaintenanceScreen` attribution labels and role-aware edit/delete/add controls, `MainActivity` `fleetpulse://invite` deep-link handling, and `SharingUiModels.kt`. Full behavior and limitations: [SHARING.md](SHARING.md).

### Platform layer

- `FleetPulseApp` installs the local diagnostics logger, creates the Room database, repository, and preferences, wires the optional auth repository and (only when Firebase is configured) the Firestore sync gateway/cleaner, then creates the notification channel and schedules the unique periodic reminder work plus optional sync recovery/workers.
- `ReminderWorker` reads the database directly, evaluates maintenance with `CalcEngine`, and posts local notifications for overdue/due-soon reminders. It returns success even when notifications are disabled or permission is missing; the worker does not retry noisily.
- Backup export/import and CSV export use Android's Storage Access Framework through `ActivityResultContracts.CreateDocument` and `OpenDocument`.
- `FileProvider` exposes app-private caches, exports, and the `updates/` files path for explicit share hand-offs and verified update APK installation. No other files are shared automatically; the update installer receives a read grant only after verification.
- `REQUEST_INSTALL_PACKAGES` and the manifest `<queries>` APK-MIME entry allow handing a verified update file to Android's system package installer. The app never uses `PackageInstaller` or any silent-install path; Android's confirmation screen and per-app unknown-apps permission remain mandatory.

## Startup and onboarding

1. `Application.onCreate()` builds the database, repository, and preferences; creates the notification channel; schedules the daily reminder worker and the unique periodic update-check worker.
2. `MainActivity` collects `AppPreferencesState`. Until DataStore has loaded, a loading screen is shown.
3. If onboarding is incomplete, the onboarding screen shows the four-page tutorial:
   - **Welcome** — **Get started** for a clean start, **Explore with sample data** to load the synthetic `[SAMPLE]` demo fleet, or **Skip**.
   - **Add your first vehicle** — **Add my first vehicle** (or Skip for now).
   - **Log your first entry** — **Log my first entry** opens the entry form.
   - **You're ready** — **Done**.

   The user can skip, go back, or finish. Existing installations with vehicle/usage data are marked onboarded automatically so upgrades do not force the tutorial.

   If the user taps **Add my first vehicle**, the onboarding screen minimizes into a draggable floating companion while the real Vehicles screen opens. Tapping the companion restores the saved onboarding step. Its 48dp close button persists `onboarding_chip_dismissed` and hides the companion for the rest of onboarding and across launches until onboarding is replayed, which resets both onboarding completion and chip dismissal. A successful new-vehicle save marks the vehicle-setup step as completed.
4. After onboarding, the main scaffold observes the snapshot. Until the first Room emission arrives, a loading screen remains visible.
5. On Android 13+, notification permission is requested once after onboarding. Denial switches the notification preference off.

## Navigation and entry flow

- Bottom destinations use a single back-stack pattern (`popUpTo` start destination, `launchSingleTop`, `restoreState`) so quick actions cannot stack duplicate screens.
- The FAB toggles a focusable `Popup` quick-entry speed dial with four shortcuts: EV charge, petrol refill, ride/odometer only, and maintenance. The last-used available action is highlighted and placed last (nearest the thumb); unavailable EV/fuel options stay visible disabled with a reason, and an empty fleet offers Add a vehicle first. Choosing an option, tapping outside, pressing Back, or toggling the FAB closes the dial.
- Entry navigation uses a route with encoded `mode`, `vehicleId`, and `entryId` arguments. `QuickEntryScreen` adapts its fields to the selected vehicle's energy source and to edit/new mode.
- Vehicle and maintenance editors are full-screen dialogs with scrollable bodies. Settings, calibration, tariffs, and other forms use the shared keyboard-aware components.
- Notifications can deep-link to the maintenance screen through the `navigate` intent extra.

## Feedback and diagnostics flow

- `support/SupportConfig.kt` is the single source of truth for repository, documentation, changelog, issue, UPI, Buy Me a Coffee, GitHub Sponsors, and the verified support email. Optional destinations are nullable and hidden when unverified; the support email is configured.
- `support/DiagnosticReport.kt` holds pure GitHub report and email-draft builders, category-to-label mappings, and GitHub URL encoding. It receives a `DiagnosticSnapshot`; it has no Android UI dependency except the snapshot collection helper.
- `support/DiagnosticsLogger.kt` writes local, redacted, size-capped logs and installs an uncaught-exception handler that records exception types and stack frames without exception messages, then delegates to Android's normal crash handler. It never uploads data.
- `support/DiagnosticsRedactor.kt` removes common emails, registration-like values, private file/content URIs and paths, long numbers, and secret-like assignments from diagnostic text.
- `support/SupportActions.kt` performs permission-free intents for the browser, share sheet, clipboard, email, and UPI. The email and UPI helpers resolve handlers through `queryIntentActivities`, build explicit package targets for the chooser, and catch launch failures so the UI can show copy/share/QR fallbacks.
- `ui/components/QrCode.kt` generates the UPI QR locally with ZXing; no image or payment data leaves the device.
- `FeedbackHubScreen`, `BugReportScreen`, `FeatureRequestScreen`, `GeneralFeedbackScreen`, `EmailFeedbackScreen`, and `SupportFleetPulseScreen` own only ephemeral form state. Reports and email drafts are built in memory and shown in `ReportPreviewDialog` before any external action. `AboutScreen` contains the verified project links, changelog, release, privacy, support, and build information.
- The consent checkbox gates GitHub, email, share, and copy. The app does not set a success flag when an external activity returns. UPI's activity result opens a thank-you dialog that explicitly disclaims payment verification, and the email flow never claims delivery.
- Contextual report icons pass only a screen label (`Dashboard`, `Analysis · costs`, `Usage entry · EV charge`, and similar). They do not read vehicle or transaction values into the report.

```text
screen context + optional description
        │
        ▼
DiagnosticsCollector (app/device/environment + local log tail)
        │
        ▼
FeedbackReportBuilder (pure formatting, opt-out flags)
        │
        ▼
ReportPreviewDialog (exact text + consent)
        │
        ├── GitHub issues/new URL
        ├── Android share sheet
        ├── clipboard
        └── email draft (subject/body prefilled; user sends it in their email app)

No automatic upload and no FleetPulse backend. The `INTERNET` permission also allows optional Google sign-in and personal Firestore sync only when a build includes Firebase configuration, the user signs in, and sync is enabled, as described in [PRIVACY.md](../PRIVACY.md), [FIREBASE_SETUP.md](FIREBASE_SETUP.md), and [CLOUD_SYNC.md](CLOUD_SYNC.md).
```

## App update flow

```text
Startup / ON_RESUME (throttled)      UpdateCheckWorker (unique 24h, CONNECTED, 6h delay)
             │                                      │
             └──────────────┬───────────────────────┘
                            ▼
          AppUpdateRepository (shared DataStore cache/throttle)
                            │ GET /releases/latest (api.github.com)
                            ▼
             UpdateMetadataParser — stable, validated, official URLs
                            │ manifest asset present?
              no ────────► release-page-only legacy state
              yes ───────► fetch official update-manifest.json
                            │ UpdateManifestParser schema v1:
                            │ package, SemVer/tag match, positive versionCode,
                            │ 150 MiB size cap, SHA-256, official APK/page URLs
                            ▼
             compare manifest versionCode with installed BuildInfo code
                            │
                            ▼
             Home update chip near top + About release details
              (dismissible per release key unless mandatory)
                            │ explicit "Download & install" tap only
                            ▼
             UpdateApkDownloader → filesDir/updates
               resumable .part via HTTP Range → size/SHA-256/package/
               versionCode/minSdk/exact installed signer SHA-256 checks
               bad file deleted; obsolete temp files cleaned
                            │ verified file only
                            ▼
             UpdateInstallLauncher → FileProvider content URI
               ACTION_VIEW + application/vnd.android.package-archive
               unknown-apps permission screen if needed → auto retry/resume
                            ▼
             Android system package installer confirmation screen
               (FleetPulse never installs silently; no PackageInstaller)
```

- Checks treat GitHub metadata as untrusted. Drafts/prereleases are excluded; tags, official `github.com/tejasmachchhar/FleetPulse/releases` URLs, schema, package/version matching, positive `versionCode`, size cap, and 64-hex SHA-256 are validated. `versionCode` is authoritative for availability; equal/lower code is up to date. Failures are cached as `invalid:*`, `offline`, or `http:*`, stay non-blocking/silent for automatic checks, and manual **Check again** bypasses the throttle.
- `UpdateCheckScheduler` enqueues one unique periodic worker `fleetpulse-update-check` (`ExistingPeriodicWorkPolicy.KEEP`, `NetworkType.CONNECTED`, 24h period, 6h initial delay). Foreground startup/resume checks share the same cache, so a fresh check suppresses redundant requests. `ReleaseInfo` carries optional manifest `apk` data and `mandatory`; a release without a manifest keeps the release-page-only flow.
- Download happens only on explicit tap, into app-private `filesDir/updates`. Partial files survive retryable network failures and resume with validated `Range`/`206 Content-Range`; a server `200` restarts cleanly. Verification failure is non-retryable, deletes the bad file, and fails closed. `AppPreferences.dismissed_update_key` remembers dismissal for one release key; mandatory releases cannot be dismissed but still require Android's confirmation and offline app use remains unaffected.
- About shows the same update controls plus published date/notes; Home renders `UpdateAvailabilityChip` only when `appUpdateState` is `UpdateAvailable` and the non-mandatory dismissal key matches no longer. No Room schema, backup format, Firestore rule, or calculation changes are involved.

## Data flow for a saved entry

```text
User edits QuickEntryScreen
        │
        ▼
MainViewModel validation (required fields, duplicates, full-dataset checks)
        │
        ▼
FleetRepository.saveUsage()
        │
        ▼
Room upsert → Flow emission
        │
        ▼
combine(repo.state, filter)
        │
        ▼
CalcEngine.evaluate()
        │
        ▼
UiSnapshot → screens re-render
```

A save is asynchronous. The screen calls a view-model method, which launches in `viewModelScope`, writes to Room, and emits a one-shot message. The UI re-renders only from the resulting database emission; it does not mutate a local copy of the dataset.

## Backup and restore

- Export builds a `BackupBuildInput` from the visible (account-filtered) state plus live sync metadata and serialises JSON v8 with a format marker, version, timestamp, and data sections. The default file name is `fleetpulse-backup-yyyy-MM-dd-HH-mm.json`, so two exports the same day do not collide.
- Import parses and validates the file first (versions 1–8 are accepted). The view model stores the parsed `BackupPayload` as a preview; no database write occurs until the user confirms.
- Restore is a full replacement of entity, sync-metadata and sharing-mirror tables inside one Room transaction, so current vehicles/usage/etc. absent from the backup disappear (dropped owned rows are tombstoned for cloud deletion; guest drops are not). It is blocked while any account has an active, revoked, or restored-`UNVERIFIED` shared vehicle. If an unexpected exception occurs, the transaction rolls back and the existing dataset remains. Restored rows keep supplied sync IDs where valid (and optional `sharedVehicleId`); sharing mirrors are cleared and restored shared rows get read-only `UNVERIFIED` viewer placeholders that the post-restore shared sync verifies or revokes; the fixed `settings` ID is never tombstoned.
- Legacy v4 raw state JSON is accepted and normalised into the same `BackupPayload`.
- Missing `includeInMileage` values import as `true`, preserving pre-upgrade behaviour.
- Missing `reserveEvents` or `maintenanceSchedules` sections in older backups import as empty lists; missing `maintenanceEntries[].parts`, `socBefore`/`socAfter`, and calibration `recordedAt` stay `null` rather than being invented; absent `settings.lowEfficiencyWarningPct` defaults to `20.0` and absent/invalid `settings.reservePercent` defaults to `15.0`.
- Absent or `null` `distanceKm`/`hoursUsed` values import as `null`, never `0.0`. `CalcEngine` then keeps deriving distance from odometer deltas and the Usage Log keeps showing the odometer; coercing to `0.0` would report every restored trip as 0 km. Re-importing an already-affected backup file after this fix repairs those records, because restore replaces the dataset.
- Nullable string fields (`axleConfiguration`, `engineOilGrade`, `subcategory`, `reference*`) behave the same: absent or JSON `null` imports as `null`, and the literal text `"null"` that restores before 5.2.2 wrote into those columns (org.json's `optString` turns JSON `null` into that text) is read back as absent, so re-importing an affected backup also clears it.

## Reminder flow

```text
WorkManager (daily, unique work)
        │
        ▼
ReminderWorker.doWork()
        │
        ├── notifications disabled? → success, no notification
        ├── load vehicles, entries, maintenance, schedules, prices, calibration, settings
        ├── CalcEngine.evaluate(referenceDate = today)
        ├── MaintenanceReminderPlanner.plan() merges manual + derived reminders
        ├── skip archived/OK items, drop reminders whose signature was already notified
        └── post local notifications with maintenance deep link / Done completion action
```

Km-based reminders compare `nextDueKm` with the latest odometer in a non-error usage entry. The app never estimates the current odometer from the calendar. A derived reminder matching a manual reminder is suppressed; the Done action opens an editable, prefilled completion form (saving remains explicit).

## Error handling and data quality

- The engine distinguishes ERROR (excluded from calculations), CHECK (included but flagged), and OK.
- An odometer rollback breaks the current stretch and is ERROR; the next valid full fill starts a fresh baseline.
- Missing energy price is a CHECK: the entry is retained, but its cost is zero and the user is warned.
- Missing voltage calibration is ERROR for a voltage-derived entry.
- Error and check messages are stored on the evaluated result so the Usage Log can explain exactly why an entry is flagged.
- New entries whose preview has ERROR status are blocked by the entry form.
- The app avoids `Double.NaN` and division-by-zero results; unavailable metrics are `null` and displayed as unavailable rather than zero.

## Threading

- Room and DataStore operations are `suspend`/`Flow` based and run off the main thread.
- The calculation engine is CPU-light and runs on the view-model's flow collector; it does not perform I/O.
- WorkManager runs the reminder worker, the unique periodic update-check worker, and sync work on its own background executor; update APK download runs on `Dispatchers.IO` and progress is posted back through the view model.
- Compose collects state with `collectAsStateWithLifecycle` where appropriate and preserves local form state with `rememberSaveable`.

## Testing boundaries

- Pure engine tests instantiate `EngineState` directly with no Android runtime.
- Backup tests use `org.json` on the JVM.
- Petrol and number parsing tests are pure JVM.
- `VerificationSuiteTest` executes the in-app suite so a UI parity failure also fails CI.
- `FeedbackSupportTest` covers the central config and support email, exact UPI URI with `cu=INR`, report and email opt-outs, email subjects/bodies, GitHub URL encoding and length capping, category labels, and redaction on the JVM. `AuthFoundationTest` (5 tests) and `FirebaseAuthRepositoryTest` (15 tests) cover config detection, guest-only fallback, user-safe auth messages, successful Google sign-in, cancellation, missing-account/network/invalid/expired failures, existing-session reuse, concurrent duplicate prevention, local-data preservation, sign-out, and deletion reauth/cloud-cleanup ordering with test doubles. Release 2 adds sync/backup/visibility suites with cloud/local test doubles (`SyncEngineTest` 14, `SyncManagerTest` 11, `SyncRestorePlannerTest` 8, `SyncEntityMapperTest` 6 in v5.9.0 / 5 at v5.8.0, `SyncVisibilityTest` 2, `BackupV8SyncTest` 5 in v5.9.0 / 4 at v5.8.0); Release 3 adds `SharingTest` (28 tests in v5.9.0/v5.8.0; 27 at v5.7.2) and 13 shared rules tests (25 Firestore-emulator rules tests total, re-run 2026-12-28 with optional vehicle metadata allowlist/validation cases; rules/indexes redeployed byte-identical on 2026-12-28 as ruleset `1713642f-abcd-4504-a3c2-c5a199d4feb0`, 39,713 bytes). Milestone 4 adds update suites with HTTP/download/Android test doubles: `AppVersionTest` 7, `UpdateMetadataParserTest` 14, `UpdateManifestParserTest` 12, `AppUpdateRepositoryTest` 12, `AppUpdateManifestRepositoryTest` 8, `UpdateApkDownloaderTest` 19 (resume, verification rejection/deletion, cleanup, progress/header/hash/notes/dismissal helpers); `AndroidApkInspector`/`UpdateInstallLauncher` rely on the platform and have no instrumented tests. Milestone 3 adds UI-model suites `WizardStepNavigationTest` 9, `TripVehicleChipsTest` 4, `ThemeStatusColorsTest` 2. v5.12.0 adds `RangeRecommendationTest` 11 and expands `BackupManagerTest`/`SyncEntityMapperTest` for `reservePercent` roundtrip/default/validation. Milestone 6 (v5.13.0) adds `OwnershipCostTest` 19 and expands `BackupManagerTest` to 22 (ownership/solar round-trip/legacy defaults) and `SyncEntityMapperTest` to 7 (ownership/solar round-trip/legacy/invalid fallback plus omitted unset nullable fields), plus one local Firestore rules test (26 total; **26/26 passed locally on 2026-12-30**, not deployed). Milestone 8 (unreleased working tree) adds `BatteryGenerationTest` (4) and `BackupV9BatteryTest` (4), expands `SyncEntityMapperTest` to 8, `SharingTest` to 29 and migration coverage to 10 compiled tests, for **551 JVM tests across 55 files** (local rules **26/26**, not deployed). Milestone 7 (v5.14.0, 2026-12-31) adds `HistoryAnalyticsTest` (10) covering EV/ICE analytics, duplicates/mutation safety, ranges, verified-interval consumption allocation, provisional efficiency, equivalent full cycles, open intervals, incomplete rows/missing values and preference metadata; v5.14.0 has **541 JVM tests across 53 files** (verified 2026-12-31; no schema/backup/sync/rules changes). The v5.13.0 tree has **531 JVM tests across 52 files** (verified 2026-12-30; `./scripts/verify.sh` green, lint 0 errors / 29 warnings, debug APK 26,970,287 bytes with badging 5.13.0 / versionCode 26). The published v5.12.0 tree has **510 JVM tests across 51 files** (2026-12-29; `./scripts/verify.sh` green, lint 0 errors / 29 warnings, debug APK built). FleetPulse v5.11.0 has **498 JVM tests across 50 files** (2026-12-29; `./scripts/verify.sh` green, lint 0 errors / 29 warnings, debug APK built). The published v5.10.0 release has **448 JVM tests** across 45 files (`BreakEvenTest` 14 plus v5.9.0 coverage; verified 2026-12-28), v5.9.0 has **443 JVM tests** across 45 files (2026-12-28; adds `AdaptiveCalibrationTest` 16, including ageing-aware full-charge observation, suggestion/confirmation/conflict, history/ERROR/metered/Ride-only invariants, plus backup/sync/sharing metadata coverage; `./scripts/verify.sh`, lintRelease/assembleRelease/bundleRelease green; `MigrationTest` 7/7 on `emulator-5554` including v11→v12). The v5.8.0 minor release has **425 JVM tests** across 44 files (2026-12-27: usage-import vehicle selection/v2 provenance, canonical vehicle display references, and shared-calibration coverage; no schema/backup/rules/formula changes). The published v5.7.2 patch release had **417 JVM tests** across 43 files (2026-12-26 fixes: settings count exclusion, archive rules expression budget, full-replacement restore with shared placeholders, restored shared-row adoption/reconciliation; rules redeployed byte-identical at 38,655 bytes); v5.7.1 had **408** across 43 files, v5.6.0 had 254 across 26, 5.5.0 had 200, and v5.4.0 had 141. Per-suite inventory and verification levels: [VERIFICATION.md](VERIFICATION.md).
- Nine instrumented Room tests are compiled in `app/src/androidTest/java/com/fleetpulse/app/data/db/MigrationTest.kt`: six cover `MIGRATION_7_8`, the v6→v8 chain, v8→v9 sync metadata, the v7→v9 chain, v9→v10 sharing metadata, and v10→v11 per-account sharing metadata; the seventh (`migrate11To12_preservesCurvesAndAddsCalibrationMetadataDefaults`) preserves curves/history and validates vehicle metadata defaults against exported `12.json`; the eighth (v5.12.0, `migrate12To13_addsReservePercentWithDefaultAndKeepsSettings`) preserves settings and validates `reservePercent` default 15 against exported `13.json`; the ninth (v5.13.0 Milestone 6, `migrate13To14_addsOwnershipAndSolarDefaultsAndPreservesExistingData`) preserves existing vehicle/settings/usage rows and validates conventional/null/disabled defaults against exported `14.json`. **9/9 passed** on `emulator-5554` on 2026-12-30, including v12→v13 and v13→v14. They require a connected device/emulator and are **not** run by `scripts/verify.sh` or CI. Compose UI, notification hand-off, SAF picker, external-intent, real two-device live refresh, cross-app deep-link hand-off, runtime viewer role, and configured account deletion remain manual/device-only (see the checklist in [VERIFICATION.md](VERIFICATION.md)).

## Deliberate non-goals

- No FleetPulse backend, Cloud Functions, or server database. Release 3 sharing is limited to explicitly shared vehicles under `/sharedVehicles/{vehicleId}` with rules-only authorization; personal cloud sync is optional and config-gated, and guest mode/offline use remain complete without either.
- No email/password authentication, analytics, or FleetPulse backend.
- No automatic GPS trip detection.
- No OBD-II integration.
- No Play Store billing or subscription.
- No silent or background APK installation: updates download only on explicit tap into app-private storage, verify fail-closed, and hand off to Android's system installer with its confirmation/unknown-apps permission.
- No claim that estimated battery wear is an actual replacement invoice.

## Universal vehicle support

- Vehicle data is category-driven. `Vehicle.category`/`subcategory` come from the Vehicle Reference Database taxonomy and are additive for future batches.
- Road vehicles track distance (`distance_km`); agricultural/construction vehicles track operating hours (`operating_hours`); others can use both.
- Remote reference retrieval is implemented in `VehicleReferenceRepository`: manifest → category index → vehicle record. Downloads are HTTPS GETs with DataStore/Room caching, stale-cache fallback, and asset-based offline fallback.
- Vehicle setup is hosted once at `AppRoot` and shown whenever `vm.creating` is true; `VehiclesScreen` only raises the flag, so there is no second wizard instance. The `NavHostController` is hoisted to `AppRoot` so closing the wizard returns to the screen it was opened from.
- Vehicle setup is the four-step `VehicleSetupWizard`: **Find → Manufacturer → Model → Details**. Find puts the AI-first `AiVehicleSetupScreen` entry at the top, followed by the preserved global catalogue search, category cards, and manual-entry card. The AI screen collects optional clues, generates a copyable prompt from the import schema, accepts pasted or `.json`-picked replies (read locally, validated offline) and shows an editable provenance-labelled review before saving, with duplicate confirmation and manual fallback to prefilled Details; manufacturer/model lists filter through the pure `VehicleCatalogSearch` module, and catalogue results jump straight to Details. A step-tab strip lets the user jump back to any step whose inputs exist, gated by the pure `wizardStepReachable` rule; search fields and Details section headers are sticky, Details is emitted as separate lazy sections, and a final Summary card mirrors the values that will be saved.
- `VehicleCatalogSearch` (`data/repo/VehicleCatalogSearch.kt`) holds the normalisation, token matching (with bounded one-edit typo tolerance for alphabetic 4+ character tokens, ranked below exact/substring matches), scoring, and manufacturer filtering used by the wizard, so search behaviour is JVM-testable without Robolectric. The Model step titles rows by model name with the variant as supporting detail.
- The repository enumerates `assets/vehicle-reference/indexes/` to build the global catalogue index instead of trusting `manifest.categoryKeys`, whose ids do not always match the index file names.
- Details separates read-only reference data from editable user values. Saving a catalogue vehicle stores `referenceRecordId`, `referenceDatabaseVersion`, and `referenceRawJson`; manual vehicles store none. `Vehicle.referenceOverridesJson` still wins over reference values when the user edits later.
- `CalcEngine` uses `Vehicle.trackingBasis` and `UsageEntry.distanceKm`/`hoursUsed` so calculators do not assume a two-wheeler scope.
