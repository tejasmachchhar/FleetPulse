# Codebase Index

Fast navigation from question → file → symbol. Exact paths verified
2027-01-01; FleetPulse 5.16.0 (Milestone 9) adds vehicle-reference Batch 5 (`1.4.0-batch5`: 135 records, 42 manufacturers, 469 sources) and typo-tolerant/model-first catalogue search (**555 JVM tests / 55 files**). FleetPulse 5.15.0 (Milestone 8) added battery replacement management (schema v15, backup v9, 551 tests / 55 files). FleetPulse 5.14.0 adds
`domain/HistoryAnalytics.kt`, `ui/screens/AnalyticsScreen.kt`, the `analytics`
route and local-only DataStore display preferences, and
`HistoryAnalyticsTest` (10), for **541 tests / 53 files**. FleetPulse 5.13.0
(Milestone 6) added `domain/OwnershipCost.kt`, `ui/components/OwnershipForm.kt`,
BaaS/petrol/solar assumptions and Room schema v14 on top of v5.12.0's
range/reserve recommendations and Room schema v13, v5.11.0's UI/usability
polish and manifest-driven app updates, v5.10.0's actual-use payback redesign,
`v5.9.0` ageing-aware full-charge observation/adaptive calibration, `v5.8.0`
usage-import selection/provenance, canonical vehicle display references, and
shared-calibration coverage: Release 3 multi-user vehicle sharing,
Release 2 personal cloud sync, Release 1 optional account/Firebase foundation,
and Chunks 3–5. If code moves, update this file (see
[development/DOCUMENTATION_MAP.md](development/DOCUMENTATION_MAP.md)).

Package root: `app/src/main/java/com/fleetpulse/app/` (referred to as `…/` below).

## 1. Package map

| Path | Responsibility | Key symbols |
|---|---|---|
| `…/MainActivity.kt` | Single activity: edge-to-edge, nav host, Quick Entry speed-dial FAB, onboarding gate, wizard host, lifecycle `ON_RESUME` update check, Home chip/About update wiring | `MainActivity`, `AppRoot`, `MainScaffold` |
| `…/ui/screens/QuickEntryDial.kt` | Single-tap four-option Quick Entry speed dial: focusable popup, primary-row styling, accessibility labels | `QuickEntrySpeedDial` |
| `…/ui/screens/QuickEntryDialModel.kt` | Pure ordering/availability for the Quick Entry speed dial | `QuickEntryKind`, `QuickEntryDialItem`, `quickEntryDialItems` |
| `…/ui/screens/AccountScreen.kt` | Optional account and sync UI: guest mode, unconfigured state, Google sign-in, signed-in identity, sync enable/status/pending/retry, initial local/cloud decision, sign-out, delete confirmation/reauth dialogs | `AccountScreen` |
| `…/ui/components/Common.kt` | Shared cards, fields, empty states, pinned sub-page frame, scrollable inset-safe dialogs, adaptive layout primitives (`ScreenHeader`, `AdaptiveActionRow`/`DialogActionRow`, `AdaptiveHeaderRow`, `AdaptiveKpiRow`, `AdaptiveTwoColumn`, `AdaptiveMetricGrid`, `AdaptiveValueCopyRow`, `OptionChips`) | `SubpageScaffold`, `ScreenHeader`, `SectionCard`, `ScrollableDialog`, `KeyboardAwareFormDialog`, adaptive layout helpers |
| `…/ui/components/Charts.kt` | Measured/scaled bar, line, trend and donut charts with wrapping legends and pure `chooseChartLabelStep` helper | `GroupedBarChart`, `LineChart`, `TrendChart`, `DonutChart`, `ChartLegend` |
| `…/ui/components/Tooltips.kt` | Native Material 3 long-press tooltip wrapper and 48dp help-icon target (Milestone 3, v5.11.0) | `FleetTooltip`, `HelpTooltipIcon` |
| `…/ui/components/UpdateComponents.kt` | Home update availability chip and shared download/verify/installer status controls (Milestone 4, v5.11.0) | `UpdateAvailabilityChip`, `UpdateDownloadControls` |
| `…/ui/components/OwnershipForm.kt` | Shared ownership, BaaS/battery subscription and petrol-comparison form state/fields (Milestone 6, v5.13.0) | `OwnershipFormState`, `OwnershipAssumptionsFields` |
| `…/FleetPulseApp.kt` | Application bootstrap: Room, DataStore, notification channel, daily reminder worker, periodic update-check worker, conditional Firebase/auth wiring, sync gateway/worker/scheduler wiring | `FleetPulseApp` |
| `…/auth/` | Optional account boundary, Firebase/Credential Manager implementation, session observation, account-link metadata, presentation labels/errors | `AuthRepository`, `FirebaseAuthRepository`, `UnavailableAuthRepository`, `FirebaseConfig`, `FirebaseAuthGateway`, `CredentialManagerGoogleIdTokenProvider`, `PreferencesAccountLinkStore`, `PreferencesLocalDatasetIdStore`, `AuthSessionState`, `AuthError`, `AuthPresentation.kt` |
| `…/data/cloud/` | Owned cloud-data cleanup boundary and real Firestore sync implementation | `CloudDataCleaner`, `NoCloudDataCleaner`, `FirestoreCloudDataCleaner`, `FirestoreSyncGateway` |
| `…/data/sync/` | Release 2 sync metadata/mapping/merge engine/session manager/visibility/restore planner/WorkManager scheduling + Release 3 sharing | `SyncEntities` (`SyncRecord`), `SyncEntityMapper`, `CloudSyncGateway`, `SyncLocalStore`, `RoomSyncLocalStore`, `SyncWriteHook`, `SyncSettingsStore`, `SyncEngine`, `SyncManager`, `SyncVisibility`, `SyncRestorePlanner`, `SyncWorker`/`SyncScheduler`, `SharingModels`, `SharingStore`/`RoomSharingStore`, `SharingManager` |
| `…/data/db/` | Entities, DAOs, database, migrations, sync metadata entity/collection names, Release 3 sharing mirror tables | `Entities.kt`, `FleetDatabase.kt`, `SyncEntities.kt`, `SharingEntities.kt` |
| `…/data/repo/` | Repository, catalogue search, reference refresh | `FleetRepository`, `VehicleCatalogSearch`, `VehicleReferenceRepository` |
| `…/data/update/` | Update system: version/manifest validation, throttled checks/cache, periodic worker, resumable verified APK download, system installer hand-off | `AppVersion`, `ReleaseInfo`, `UpdateApkInfo`, `UpdateMetadataParser`, `UpdateManifestParser`, `AppUpdateRepository`/`UrlConnectionUpdateHttpClient`/`DataStoreUpdateCheckCache`, `UpdateCheckWorker`/`UpdateCheckScheduler`, `UpdateArtifact`, `UpdateDownloadState`, `UpdateDownloadOutcome`, `UpdateApkDownloader`, `UpdateDownloadClient`/`UrlConnectionUpdateDownloadClient`, `UpdateApkInspector`/`AndroidApkInspector`, `UpdateInstallLauncher`, `UpdatePresentation.kt` (`summarizeUpdateNotes`) |
| `…/domain/RangeRecommendation.kt` | Shared range/reserve model: full/remaining/reserved/usable range and recommended charge/refuel odometer (v5.12.0) | `RangeRecommendation.evaluate`, `compute`, `sanitizeReservePercent`, `Result` |
| `…/domain/OwnershipCost.kt` | Advanced cost calculations (Milestone 6, v5.13.0): conventional/BaaS payback, editable petrol comparison/savings, optional rooftop solar charging estimate (estimate-only; conventional path delegates to existing engine) | `breakEvenPlan`, `savingsComparison`, `solarEstimate`, `resolveElectricityPrice`, `resolvePetrolPrice`, `ownershipPeriod` |
| `…/domain/BatteryGenerations.kt` | Milestone 8 generation normalization/history/capacity helpers (pure Kotlin; legacy Gen 1 defaults) | `BatteryGenerations` |
| `…/ui/screens/BatteryReplacementsScreen.kt` | Milestone 8 battery replacement CRUD/history UI and active-generation display | `BatteryReplacementsScreen` |
| `…/domain/HistoryAnalytics.kt` | Refill/charging history analytics (Milestone 7, v5.14.0): EV/ICE summaries, daily added-vs-consumed allocation from closed verified full-to-full intervals, date-grouped sessions, preference models (pure; never mutates history) | `AnalyticsDateRange`, `AnalyticsSessionField`, `AnalyticsSession`, `DailyEnergyPoint`, `AnalyticsSummary`, `HistoryAnalytics`, `HistoryAnalyticsEngine.compute`, `visibleSessions`, `bounds` |
| `…/ui/screens/AnalyticsScreen.kt` | History analytics UI (Milestone 7, v5.14.0): vehicle selector, summary cards, custom daily bar chart with tap inspection, EV SoC bar/battery section, grouped session feed, filter/customization bottom sheet, recording-limits card | `AnalyticsScreen` |
| `…/domain/TripEstimator.kt` | Pure pre-trip energy/cost/charge estimate with an explicit basis, reserve-adjusted status and shared range card | `TripEstimateInputs`, `TripEstimateResult`, `TripStatus` |
| `…/domain/EntryDefaults.kt` | Pure Quick Entry defaults: vehicle fallback + tariff write decision | `chooseVehicleId`, `tariffWrite` |
| `…/domain/BatterySoc.kt` | Optional dashboard SoC support and validation for EV charging logs | `supportsDashboardSoc`, `validate`, `compatibilityNote` |
| `…/domain/AdaptiveCalibration.kt` | Ageing-aware full-charge observation analysis, adaptive 100% voltage suggestion, curve replacement validation, calibration metadata derivation (pure; no automatic writes) | `AdaptiveCalibration.analyze`, `buildUpdatedCurve`, `metadataAfterCalibrationChange`, `currentFullVoltage`, `isBelowFullReference`, `Status`, `CurveUpdate` |
| `…/domain/VehicleSpecs.kt` | Vehicle-specific plausible distance from tank/rated range, scaled by partial fills | `tankLiters`, `ratedKmL`, `plausibleRange` |
| `…/domain/UsageImport.kt` | Versioned usage-log JSON parser (v2 provenance + legacy v1), selection restriction, validation, duplicate detection and preview | `UsageImport`, `UsageImportPreview`, `UsageImportRow` |
| `…/domain/VehicleDisplayIdentity.kt` | Deterministic short display reference from stable sync identity (display only; IDs unchanged) | `VehicleDisplayIdentity` |
| `…/domain/BatteryHealth.kt` | Estimated EV state of health from metered wide charge cycles, with confidence and honest unavailable state | `BatteryHealth.estimate`, `Estimate`, `Confidence` |
| `…/domain/ReserveMileage.kt` | Reserve-to-reserve alternative mileage for fuel vehicles; disjoint refill windows | `ReserveMileage.evaluate`, `Summary`, `Interval` |
| `…/domain/EfficiencyAlert.kt` | Rated-vs-verified low-efficiency inspection hint (last 3 stretches) | `EfficiencyAlert.evaluate`, `Result` |
| `…/domain/NextEventPrediction.kt` | Expected next refuel/charge with reliability gates and separate EV/ICE paths; uses `RangeRecommendation` usable range without double-subtracting reserve | `NextEventPrediction.predict`, `Prediction`, `Status` |
| `…/domain/ServiceSchedule.kt` | Reference/user service interval → next due km/date/hours with honest missing-baseline reasons | `ServiceInterval`, `ServiceSchedule.plan` |
| `…/domain/MaintenanceReminderPlanner.kt` | Unified manual + derived reminder list, suppression, signature dedupe and cancel dispatch | `MaintenanceReminderPlanner.plan`, `dispatch` |
| `…/domain/ReferenceSpecs.kt` | Read-only reference specs from the vehicle's own stored record; completion parts prefill | `ReferenceSpecs.sheet`, `interval`, `completionParts` |
| `…/domain/ReferenceRelink.kt` | Relink comparison: conflict detection, per-field apply/keep, stable identity | `ReferenceRelink.draft`, `apply` |
| `…/domain/VehicleConfigImport.kt` | Versioned AI vehicle-configuration import contract, schema-derived prompt, strict JSON parser/validator, duplicate detector and local file reader | `VehicleConfigImport`, `SpecField`, `SetupInputs`, `aiPrompt`, `parse`, `validateDraft`, `findLikelyDuplicates`, `readJsonFile` |
| `…/ui/screens/AiVehicleSetupScreen.kt` | AI-first Add Vehicle guided UI: clues, copyable prompt, paste/file JSON, editable provenance review, duplicate confirm, manual fallback | `AiVehicleSetupScreen`, `AiVehicleSetupState` |
| `…/data/backup/` | JSON backup v9 build/parse (Milestone 8 optional replacements/generation; legacy v1–v8 import), optional sync metadata, CSV | `BackupManager` (`VERSION = 9`) |
| `…/data/prefs/` | DataStore preferences incl. update dismissal key (plus optional account-link keys written via `auth/AccountLinkStore.kt`) | `AppPreferences`, `AppPreferencesState` (`dismissedUpdateKey`), `fleetDataStore` |
| `…/domain/` | Pure Kotlin engine & helpers (no Android imports) | `CalcEngine`, `PetrolPricing`, `NumberText`, `SampleData`, `VerificationSuite` |
| `…/notifications/` | Daily reminder worker with Done action and signature dedupe | `ReminderWorker` |
| `…/support/` | Links config, report builders, diagnostics, redaction, intents | `SupportConfig`, `DiagnosticReport`, `DiagnosticsLogger`, `DiagnosticsRedactor`, `SupportActions` |
| `…/ui/` | View model, sharing presentation models/dialogs, components, theme, screens | `MainViewModel`, `SharingUiModels.kt`, `ui/screens/SharingDialogs.kt`, `ui/components/*`, `ui/theme/*`, `ui/screens/*` |
| `app/schemas/` | Exported Room schemas v1–v14 (tracked source; v14 shipped in v5.13.0) | `com.fleetpulse.app.data.db.FleetDatabase/<n>.json` |

## 2. Navigation route index (from `MainActivity.kt`)

| Route | Screen |
|---|---|
| `dashboard` | `DashboardScreen` |
| `vehicles`, `vehicles?focus={id}` | `VehiclesScreen` (scrolls to the focused card) |
| `usage` | `UsageLogScreen` (+ `UsageImportDialog`: select vehicles → prompt → paste/file → preview → confirm) |
| `analysis`, `analysis?tab={usage|mileage|costs|energy}` | `AnalysisScreen` |
| `analytics` | `AnalyticsScreen` (History analytics, Milestone 7 v5.14.0; one active vehicle, local-only filters/customization) |
| `maintenance` | `MaintenanceScreen` |
| `more` | `MoreScreen` |
| `calibration` | `CalibrationScreen` |
| `settings` | `SettingsScreen` |
| `data` | `DataManagementScreen` |
| `guide` | `UserGuideScreen` |
| `verification` | `VerificationScreen` |
| `feedback` | `FeedbackHubScreen` |
| `feedback/email` | `EmailFeedbackScreen` |
| `feedback/bug?origin={origin}` | `BugReportScreen` |
| `feedback/feature?origin={origin}` | `FeatureRequestScreen` |
| `feedback/general?origin={origin}` | `GeneralFeedbackScreen` |
| `about` | `AboutScreen` |
| `account` | `AccountScreen` (optional Google sign-in/guest mode + Release 2 sync controls/status) |
| `vehicles` sharing controls / deep link `fleetpulse://invite?v=…&t=…` | `VehiclesScreen` Share/Manage dialogs, Join shared dialog, `MainActivity` deep-link accept dialog |
| `trip` | `TripPlanScreen` |
| `support` | `SupportFleetPulseScreen` |
| `entry?mode={mode}&vehicleId={vehicleId}&entryId={entryId}` | `QuickEntryScreen` (new/edit; mode: EV charge, petrol refill, ride only, maintenance) |

All More sub-page routes in the table above render inside `SubpageScaffold`
(`ui/components/Common.kt`): the top app bar with Back, title/subtitle and
optional actions stays pinned while only the content scrolls. The top-level
`more` destination keeps its existing header.

Wizard is **not** a route: `VehicleSetupWizard` is hosted once at `AppRoot`
while `MainViewModel.creating` is true (decision D-012 in
[development/DECISION_LOG.md](development/DECISION_LOG.md)). Its Find step hosts
the AI-first `AiVehicleSetupScreen` flow alongside the existing catalogue and
manual wizard; schema/validation details are in
[VEHICLE_CONFIG_IMPORT.md](VEHICLE_CONFIG_IMPORT.md).

## 3. Screen → ViewModel → Repository → DAO → Entity map

All writes go through `MainViewModel` → `FleetRepository` → DAO. Screens never
touch the database. Reads are reactive: DAO `Flow` → `FleetRepository.state`
(combined `EngineState`) → `MainViewModel.snapshot` (`UiSnapshot` = engine
`EvalResult` + filter) → screens.

| Screen | ViewModel entry points | Repository | DAO | Entity/table |
|---|---|---|---|---|
| Dashboard | `snapshot`, `setVehicleFilter`, `setPeriodFilter`, `setCustomRange` | `state` | all (combined) | all |
| Vehicles | `nextVehicleId`, `saveVehicle`, `setVehicleArchived`, `deleteVehicleCascade`, `startCreateVehicle`, `setCreating` | `saveVehicle`, `setVehicleArchived`, `deleteVehicle`, `vehicleCount` | `VehicleDao` | `Vehicle` → `vehicles` |
| Setup wizard | `startCreateVehicle`, `setCreating`, `saveVehicle`, payback preview via `snapshot`/engine | `saveVehicle` | `VehicleDao` | `Vehicle` |
| Quick entry | `saveUsage`, `deleteUsage`, `isDuplicateOdometer`, `previousFullEntry`, `currentOdometer`, `setLastEntryMode` | `saveUsage`, `deleteUsage` | `UsageDao` | `UsageEntry` → `usage_entries` |
| Usage log | `snapshot`, `deleteUsage` | `saveUsage`, `deleteUsage` | `UsageDao` | `UsageEntry` |
| Analysis | `snapshot` (engine output) | `state` | all | derived |
| History analytics | `snapshot`, `setAnalyticsRange`, `setAnalyticsVehicle`, `setAnalyticsShowAdditions`, `setAnalyticsShowUsage`, `setAnalyticsVisibleFields` | `state` + DataStore analytics preferences | all (via `snapshot`) | derived (no schema changes) |
| Maintenance | `saveMaintenance`, `deleteMaintenance` | `saveMaintenance`, `deleteMaintenance` | `MaintenanceDao` | `MaintenanceEntry` → `maintenance_entries` |
| Calibration | `saveCalibration`, `deleteCalibration`, `applyCalibrationTemplate`, `importCalibrationCurve`, `clearCalibrationCurve` | `saveCalibration`, `saveCalibrationBatch`, `deleteCalibration`, `replaceCalibration`, `clearCalibration` | `CalibrationDao` | `CalibrationPoint` → `calibration_points` |
| Settings | `saveSettings`, `setThemeMode`, `setNotificationsEnabled` | `saveSettings`, `ensureSettings` | `SettingsDao` | `SettingsEntity` → `app_settings` |
| Tariffs (inside Settings) | `savePrice`, `deletePrice` | `savePrice`, `deletePrice` | `PriceDao` | `PriceEntry` → `price_history` |
| Data management | `buildBackup`, `previewImport`, `confirmImport`, `clearImportPreview`, `usageCsv`, `maintenanceCsv`, `loadDemoData`, `removeSampleData`, `sampleCounts` | `restoreAll`, `loadDemoData`, `removeSampleData`, `snapshot*` | all (transaction) | all |
| Account | `authSession`, `authBusy`, `deleteReauthRequired`, `syncState`, `retrySync`, `setCloudSyncEnabled`, `chooseInitialSync`, `syncNow`, `signInWithGoogle`, `signOut`, `deleteAccount`, `cancelDeleteReauth`, `toast` | `AuthRepository`, `SyncManager`, `FleetRepository` | — (Firebase Auth/Credential Manager and Firestore sync when optional/configured; local writes still Room-first) | `SyncRecord` → `sync_records` |
| More / About / Feedback / Support | `toast`, `refreshReferenceData` | `VehicleReferenceRepository` | own DataStore/Room cache | reference cache |
| Verification | `runVerification`, `verification` | — (pure engine) | — | — |

## 4. Database entity & DAO index

Entities (`data/db/Entities.kt` + `data/db/SharingEntities.kt` + `SyncEntities.kt`) → tables: `Vehicle` → `vehicles`;
`UsageEntry` → `usage_entries`; `MaintenanceEntry` → `maintenance_entries`;
`MaintenanceSchedule` → `maintenance_schedules`; `PriceEntry` →
`price_history`; `CalibrationPoint` → `calibration_points`; `ReserveEvent` →
`reserve_events`; `SettingsEntity` → `app_settings` (single row `id = 1`);
`MetaEntity` → `app_meta` (`restoredAt`); `SyncRecord` → `sync_records` (v9 sync identity/tombstones + v10 nullable `sharedVehicleId`); `SharedVehicleEntity` → `shared_vehicles` (v11 composite PK `(vehicleSyncId, memberUid)`); `SharedMemberEntity` → `shared_members`; `SharedInvitationEntity` → `shared_invitations`; `SharedSyncCursorEntity` → `shared_sync_cursors` (v10 sharing mirrors; `shared_vehicles` keyed per account in v11).

DAOs (all in `data/db/FleetDatabase.kt`): `VehicleDao`, `UsageDao`,
`MaintenanceDao`, `MaintenanceScheduleDao`, `PriceDao`, `CalibrationDao`,
`ReserveEventDao`, `SettingsDao`, `MetaDao`, `SyncDao`, plus sharing DAOs in `SharingEntities.kt` (`SharedVehicleDao`, `SharedMemberDao`, `SharedInvitationDao`, `SharedSyncCursorDao`).
`FleetDatabase` version = **15** in the Milestone 8 working tree (14 shipped in FleetPulse 5.14.0/5.13.0; v5.11.0 shipped **12**);
migrations `MIGRATION_1_2`…`MIGRATION_14_15` registered in `FleetPulseApp`; exported
schemas through `14.json` (v13 adds additive `app_settings.reservePercent`
default `15.0`; v14 adds additive vehicle ownership/subscription/petrol-comparison
columns and settings solar columns). Column-level detail: [DATABASE_SCHEMA.md](DATABASE_SCHEMA.md).

Cascade deletes: `vehicles` → `usage_entries`, `maintenance_entries`,
`maintenance_schedules`, `calibration_points`, `reserve_events`
(`ON DELETE CASCADE`). `price_history` is independent (matched by
`energySource` + date).

## 5. Business-logic entry points (`domain/CalcEngine.kt`)

| Symbol | Purpose |
|---|---|
| `evaluate(state, options)` | Main evaluation: distances, energy, costs, stretches, wear, reminders, period stats → `EvalResult` |
| `getPeriodBounds(periodKey, ref, customFrom, customTo)` | Period windows (`all`, `current_month`, `last_30`, `last_90`, `current_fy`, `prev_fy`, `custom`) |
| `interpolateVoltage(...)` | Calibration curve lookup (`VoltageResult`) |
| `getEffectivePrice(...)` | Date-effective tariff lookup |
| `currentTariffs(...)`, `missingTariffSources(...)` | Tariff-in-force snapshot + coverage warnings (5.3.1) |
| `breakEvenPlan(...)` | EV-vs-petrol payback from running-cost difference and actual logged daily average (`BreakEvenPlan`, `Insufficient`, `NotViable`); legacy horizon ignored; Milestone 6 `OwnershipCost.breakEvenPlan` extends with BaaS/solar while preserving conventional results |
| `fleetTotals(stats)` | Fleet aggregates + EV-vs-petrol savings |
| `monthWindow(startMonth, count)` | Chart month slots |
| `jsRound2(value)` | JS-compatible 2-decimal rounding — **the** cost rounding rule |

Siblings: `domain/PetrolPricing.kt` (two-of-three), `domain/NumberText.kt`
(parsing/formatting), `domain/VerificationSuite.kt` (in-app parity suite),
`domain/RangeRecommendation.kt` (shared range/reserve recommendation),
`domain/OwnershipCost.kt` (conventional/BaaS ownership, editable petrol
comparison/savings and solar charging estimates; delegates conventional
payback to `CalcEngine.breakEvenPlan`),
`domain/TripEstimator.kt` (pre-trip planning estimate),
`domain/EntryDefaults.kt` (Quick Entry vehicle/tariff defaults),
`domain/BatteryHealth.kt` (estimated SoH),
`domain/AdaptiveCalibration.kt` (ageing-aware full-charge observation and adaptive 100% calibration analysis),
`domain/ReserveMileage.kt` (reserve-to-reserve), `domain/EfficiencyAlert.kt`
(low-mileage hint), `domain/NextEventPrediction.kt` (next refuel/charge),
`domain/SampleData.kt` (synthetic demo dataset: 7 vehicles, 16 usage, 12
service, 42 calibration points; Vh1–Vh3 remain the workbook fixtures).

## 6. Backup & support entry points

- `data/backup/BackupManager.kt`: `VERSION = 8`, build/parse (accepts versions
  1–8 + legacy web-state), optional `data.syncRecords`, `usageCsv`,
  `maintenanceCsv`. Null semantics are a contract — see decision D-004 in
  [development/DECISION_LOG.md](development/DECISION_LOG.md).
- `data/sync/SyncRestorePlanner.kt`: pure restore planning for stable sync IDs,
  ownership, `sharedVehicleId`, tombstones for dropped owned rows, fixed
  `settings` handling, and read-only `UNVERIFIED` membership placeholders for
  restored shared rows (account-isolated; mirrors are cleared transactionally).
- `data/sync/SharingManager.kt` / `SharingStore.kt` / `SharingModels.kt`:
  owner share-existing-vehicle migration, invitation link/code creation/preview/
  accept/revoke, member role changes/removal, atomic ownership transfer, stop
  sharing, refresh, attribution helpers, role/status/audit constants.
- `ui/SharingUiModels.kt` / `ui/screens/SharingDialogs.kt`: policy-safe labels
  and share/manage/invite/accept dialogs used by `VehiclesScreen`, `UsageLogScreen`,
  `MaintenanceScreen`, and `MainActivity` deep links.
- `support/SupportConfig.kt`: every external URL/UPI ID/email. Screens must not
  hardcode destinations.
- `support/DiagnosticsLogger.kt` / `DiagnosticsRedactor.kt`: local rotated logs,
  redaction rules.
- `support/SupportActions.kt`: browser/share/clipboard/email/UPI intents.
- `data/update/`: `UpdateManifestParser` (schema v1, `versionCode` authority, official asset/page allow-lists, 150 MiB cap), manifest-aware `AppUpdateRepository`, `UpdateCheckScheduler`/`UpdateCheckWorker` (unique 24h `fleetpulse-update-check`, connected network, 6h initial delay), `UpdateApkDownloader` (app-private `filesDir/updates`, resumable `.part`, fail-closed verification, obsolete cleanup), `AndroidApkInspector`/`UpdateInstallLauncher` (signer/package inspection and Android system installer via FileProvider + `REQUEST_INSTALL_PACKAGES`, never silent install), `UpdateComponents.kt`/`UpdatePresentation.kt`.
- `ui/screens/DashboardScreen.kt` shows `UpdateAvailabilityChip` near the top only for `AppUpdateUiState.UpdateAvailable`; `AboutScreen.kt` shows details/download controls; `MainViewModel.kt` owns `checkForAppUpdate(manual)`, `onAppResumed()`, `dismissUpdate(release)`, `downloadAndInstallUpdate()`, `openUpdateInstallSettings()`, `openVerifiedUpdateInstaller()`.

## 7. Test file index

Paths below are relative to `app/src/test/java/com/fleetpulse/app/`.

| Test | @Test count | Covers |
|---|---:|---|
| `domain/CalcEngineTest.kt` | 29 | Workbook parity, stretches, eligibility, wear, maintenance, tariffs, periods |
| `domain/AdaptiveCalibrationTest.kt` | 16 | Confirmed full charge 100% at lower observed voltage, partial never promoted, single vs repeated consistent observations, confirmed adaptive curve replacement keeping lower/middle points, conflict rejection, missing curve, metered energy authority, history unchanged, Full→Partial→Full interval, Ride-only exclusion, genuine ERROR invalidation, original-reference/reset behavior |
| `data/backup/BackupManagerTest.kt` | 22 | round-trip, legacy import, null semantics, rejection, Milestone 5 reserve default/round-trip, Milestone 6 ownership/solar optional fields and legacy defaults |
| `data/backup/BackupV7Test.kt` | 6 | v7 parts + schedules round-trip, legacy array fallback, validation |
| `data/backup/BackupV8SyncTest.kt` | 5 | v8 sync metadata round-trip, filtering, legacy v7 compatibility, `sharedVehicleId` round-trip, optional full-charge/calibration metadata round-trip and legacy defaults |
| `data/sync/SyncEngineTest.kt` | 14 | first guest upload, cloud download, merge/duplicate adoption, offline/retry/idempotency, multi-device, conflicts, tombstones, clock skew, interruption, isolation, orphan deferral |
| `data/sync/SyncEntityMapperTest.kt` | 7 | entity payload mapping, canonical JSON/hash, three-way merge, null semantics, vehicle full-charge/calibration metadata encoding and legacy default decoding, Milestone 5 settings `reservePercent` roundtrip/default/invalid fallback, Milestone 6 ownership/solar payload round-trip/legacy/invalid fallback |
| `data/sync/SyncManagerTest.kt` | 11 | initial decisions incl. empty-account first-sync shared discovery and settings excluded from local/cloud counts, sign-out/switch, deleted-account detach, enable/disable, failure/retry, pending count, restored shared reconciliation |
| `data/sync/SyncRestorePlannerTest.kt` | 8 | restore ID preservation, dropped-row tombstones, fixed settings, ownership isolation, legacy restored shared UNVERIFIED placeholders/visibility/account isolation |
| `data/sync/SyncVisibilityTest.kt` | 2 | signed-in visibility filter and guest/full-dataset behavior |
| `data/db/MaintenanceCategoryTest.kt` | 4 | Oil Change default, legacy backfill, custom order, dedupe |
| `domain/ServiceScheduleTest.kt` | 10 | km/months/days/hours plans, overrides, missing interval/baseline, unknown unit |
| `domain/ReminderPlannerTest.kt` | 8 | manual/derived suppression, archived/OK filters, signature dedupe, cancel, encoding |
| `domain/ReferenceSpecsTest.kt` | 8 | grouped specs, missing sections, user values, parts prefill, miles/hours |
| `domain/ReferenceRelinkTest.kt` | 7 | auto-apply, conflict keep/use, identity preserved, removed fields, manual vehicles |
| `domain/Chunk2InsightsTest.kt` | 17 | SoH confidence/unavailable, OCV limits, reserve-to-reserve, no double-counting, low-efficiency thresholds, next-event reliability, BEP formula reconciliation |
| `data/repo/VehicleCatalogSearchTest.kt` | 28 | Normalisation, matching with bounded typo tolerance, ranking, manufacturer filter, Batch 5/Rizta queries |
| `support/FeedbackSupportTest.kt` | 12 | Links/UPI/email config, opt-outs, redaction, URL capping |
| `ui/screens/CalibrationTemplatesTest.kt` | 11 | Template curves (16S/13S NMC) |
| `ui/screens/DashboardPresentationTest.kt` | 5 | Home attention policy, honest low-data rows, mileage guidance |
| `data/repo/VehicleReferenceRepositoryTest.kt` | 10 | Reference parsing/caching |
| `data/update/AppVersionTest.kt` | 7 | Semantic-version parsing, ordering, prereleases |
| `data/update/UpdateMetadataParserTest.kt` | 14 | Stable-only metadata, malformed JSON, URL allow-list, truncation, manifest-asset extraction, legacy fallback, untrusted asset rejection |
| `data/update/UpdateManifestParserTest.kt` | 12 | Schema-v1 manifest validation, package/version/tag identity, positive version code and authority, official APK/page URLs, size/checksum limits, mandatory flag, capped notes, artifact conversion |
| `data/update/AppUpdateRepositoryTest.kt` | 12 | Update/up-to-date/offline/HTTP/rate-limit/invalid states, throttle and cache replay |
| `data/update/AppUpdateManifestRepositoryTest.kt` | 8 | Manifest fetch/evaluation, cached version-code re-evaluation, tag mismatch, network/server failure caching, legacy release-page fallback, untrusted asset URL rejection |
| `data/update/UpdateApkDownloaderTest.kt` | 19 | Resumable download/range continuation, final-file reuse, cleanup, size/SHA-256/signer/package/version/minSdk rejection and deletion, pre-network guards, progress/header/hash/notes/dismiss-key helpers |
| `domain/BreakEvenTest.kt` | 14 | Payback arithmetic, actual daily average, guards, tariff resolution, legacy horizon ignored |
| `domain/EntryDefaultsTest.kt` | 13 | Quick Entry vehicle fallback and date-scoped tariff write decisions |
| `domain/BatterySocTest.kt` | 6 | Dashboard SoC support, 0–100 validation, full-charge rule and engine energy derivation |
| `domain/VehicleSpecsTest.kt` | 6 | Vehicle-specific range, partial-fill scaling, fallback and 5–10 partial sequences |
| `domain/UsageImportTest.kt` | 13 | Valid/invalid/duplicate imports, malformed envelopes, selection restriction, v2 fill-type provenance, legacy v1 compatibility, no mutation of history |
| `domain/VehicleDisplayIdentityTest.kt` | 3 | Owner/member canonical reference consistency, sync-ID preference and fallback, stable unnamed/unknown labels |
| `domain/VehicleConfigImportTest.kt` | 24 | Prompt/schema parity, valid/partial/invalid JSON, file reading, provenance edits, duplicate detection, manual fallback and preservation |
| `domain/RideOnlyExclusionTest.kt` | 4 | Ride-only rows excluded from efficiency, savings, cost-per-km and BEP |
| `domain/TariffPrefillTest.kt` | 4 | Effective-tariff lookup, missing history, per-entry overrides |
| `domain/RangeRecommendationTest.kt` | 11 | Shared reserve math/default/clamp, unavailable data, EV health/recent efficiency, calibrated voltage, ICE last-full-tank/partial refills, no double subtraction, cross-module consistency, reserve-aware TripEstimator (Milestone 5) |
| `domain/OwnershipCostTest.kt` | 19 | Conventional/BaaS payback and savings math, rented battery excluded from BaaS upfront, deposit/subscription frequency/duration, owner/provider/shared replacement responsibility, missing-input incomplete labels, labelled default period, editable recalculation, solar split/zero direct payment/all-solar guard, legacy BEP identity and solar blended payback (Milestone 6, v5.13.0) |
| `domain/BatteryGenerationTest.kt` | 4 | Generation normalization, active generation/history/capacity and generated analytics separation |
| `data/backup/BackupV9BatteryTest.kt` | 4 | Backup v9 replacement/generation round-trip, validation and legacy v8 defaults |
| `domain/HistoryAnalyticsTest.kt` | 10 | EV sample analytics, duplicate/mutation safety, date ranges, ICE interval accumulation/partial allocation, provisional efficiency, partial-charge equivalent cycles/open interval, incomplete sessions/missing values, session-type filters, metadata parsing/default alignment, range-key fallback (Milestone 7, v5.14.0) |
| `domain/TripEstimatorTest.kt` | 12 | Trip basis selection, charge status, missing inputs and tariff |
| `ui/screens/AiCalibrationPromptTest.kt` | 4 | Voltage-scaled prompt range and JSON contract |
| `domain/TariffCoverageTest.kt` | 7 | Coverage warning parity with per-entry lookup |
| `ui/screens/WizardStepNavigationTest.kt` | 9 | Wizard step-tab reachability, manual-entry navigation and reference-bar item labels |
| `ui/screens/TripVehicleChipsTest.kt` | 4 | Trip vehicle-chip selected index, overflow summary and availability labels |
| `ui/theme/ThemeStatusColorsTest.kt` | 2 | Light/dark variant palette selection and status-tone contrast |
| `ui/screens/QuickEntryDialTest.kt` | 5 | Speed-dial ordering, primary nearest thumb, last-used highlight, unavailable options, empty-fleet fallback |
| `ui/screens/CalibrationImportTest.kt` | 7 | Import cleaning rules |
| `ui/components/ResponsiveLayoutTest.kt` | 16 | Added with the cross-device responsive pass; header/action wrapping, metric-grid column folding and chart label-step math (CI green in Android CI run `53182481601` on `2c00d72`; total suite 571 tests / 56 files) |
| `domain/NumberTextTest.kt` | 3 | Number parsing/formatting |
| `domain/PetrolPricingTest.kt` | 4 | Two-of-three formulas |
| `domain/VerificationSuiteTest.kt` | 1 | In-app suite parity |
| `auth/AuthFoundationTest.kt` | 5 | Firebase config detection, guest-only fallback repository, account labels/error messages |
| `auth/FirebaseAuthRepositoryTest.kt` | 15 | Google sign-in success/cancel/missing-account/network/invalid/expired/config, existing-session reuse, concurrent duplicate prevention, sign-out/local-data preservation, delete reauth/cloud-cleanup ordering |
| `data/sync/SharingTest.kt` | 28 | share existing vehicle/history, invitations/roles, attribution, offline/revocation, atomic transfer, stop sharing, codec/fallbacks, same-device multi-account visibility/isolation, restored shared revocation/active reconciliation, guest/cloud adoption, pure-download no-membership handling, shared calibration propagation and owner-only writes |
| **Total** | **555** | 55 files in FleetPulse 5.16.0 (verified 2027-01-01; adds 4 `VehicleCatalogSearchTest` cases to 551 / 55 in v5.15.0; 541 in FleetPulse 5.14.0); 531 / 52 in v5.13.0 (verified 2026-12-30; 510 / 51 in published v5.12.0 on 2026-12-29; 498 / 50 in published v5.11.0; 456 / 47 at Milestone 3 alone on 2026-12-28/29; 45 files / 448 tests in v5.10.0 release on 2026-12-28; 443 at v5.9.0 release; 425 / 44 at v5.8.0 release; 417 / 43 at v5.7.2 release; 408 at v5.7.1 release; 384 / 42 after Release 2; 346 / 36 after Release 1; 254 / 26 at v5.6.0; 141 at v5.4.0) |

There is an `androidTest/` source set containing only
`app/src/androidTest/java/com/fleetpulse/app/data/db/MigrationTest.kt`
(9 tests: v7→v8, v6→v8, v8→v9, v7→v9, v9→v10, v10→v11, v11→v12, v5.12.0 v12→v13, and v5.13.0 Milestone 6 v13→v14; **9/9 passed** on `emulator-5554` on 2026-12-30). It requires a connected
device/emulator and is **not** run by CI or `scripts/verify.sh`; CI is JVM-only.
Firestore rules tests live separately in `firestore-tests/` and run against the
local Firestore emulator (26 tests; see `firestore-tests/README.md`), or from
the root via `npm run firebase:rules:test`. Rules/indexes deployed to the configured local test project `fleetpulse-b9735` remain the 2026-12-28 baseline (`1713642f-abcd-4504-a3c2-c5a199d4feb0`, 39,713 bytes, byte-identical to the then-local v5.11.0 rules). The v5.13.0 local rules/tests add `settings.reservePercent` and ownership/petrol/solar validation cases and stay within Firestore's expression budget; **26/26 passed** locally on 2026-12-30, and rules were not deployed in this pass.

## 8. Build & verification command reference

Verified against `scripts/verify.sh`, `.github/workflows/android-ci.yml`, and
`app/build.gradle.kts` (versionName 5.14.0 / versionCode 27, minSdk 26,
compileSdk/targetSdk 35, JDK 17, Gradle 8.9, AGP 8.7.3, Kotlin 2.0.21).
GitHub Actions is the primary verification environment (phone-light policy);
local commands are the offline/troubleshooting fallback (see
[VERIFICATION.md](VERIFICATION.md#build-ci-and-release-validation)):

```bash
./scripts/verify.sh                        # same tasks as Android CI: unit tests + lint + debug APK
./scripts/check-reference-assets.sh        # both validators + asset mirror parity (run by Android CI)
./gradlew --no-daemon :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
./gradlew :app:installDebug                # device install (adb)
./gradlew :app:lintRelease :app:assembleRelease :app:bundleRelease   # release-grade set
python3 vehicle-reference/scripts/validate_database.py               # reference data check
./scripts/capture-screenshots.sh docs/screenshots                    # needs a device (interactive)
./scripts/capture-screenshots.sh --shot docs/screenshots/01-dashboard.png  # capture current screen
```

Manual-only emulator checks live in `.github/workflows/android-extended.yml`
(Firestore rules + `MigrationTest`); standard Android CI stays JVM-only.

Reports: `app/build/reports/tests/testDebugUnitTest/`, `app/build/reports/lint-results-debug.html`,
APK: `app/build/outputs/apk/debug/app-debug.apk`. arm64 host notes and memory
tuning: [DEVELOPMENT.md](DEVELOPMENT.md). Device deploy loop: root [AGENTS.md](../AGENTS.md).
Optional Firebase configuration is local-only (`app/google-services.json` is
gitignored); without it the build is guest-only and performs no Firestore I/O.
The Release workflow injects the config from the encrypted
`FIREBASE_GOOGLE_SERVICES_JSON` secret on the ephemeral runner for v5.7.1+
release artifacts, while fresh clones and Android CI builds remain guest-only.
For the Firebase Console steps, fingerprints, and verification checklist, see
[FIREBASE_SETUP.md](FIREBASE_SETUP.md); sync architecture/conflicts/rules are in
[CLOUD_SYNC.md](CLOUD_SYNC.md).

Rules test command (Java 17-compatible `firebase-tools` 13.35.1):

```bash
cd firestore-tests
npm install --no-audit --no-fund
npm test   # firebase emulators:exec --only firestore ...
```

Project-local Firebase CLI tooling (root `package.json` pins `firebase-tools` 13.35.1; wrapper `scripts/firebase-project.mjs`):

```bash
npm install --no-audit --no-fund          # once per checkout; node_modules/ ignored
npm run firebase:status                   # CLI/project/app/auth/config/keystore summary
npm run firebase:fingerprints:local       # compute local SHA-1/SHA-256 offline
npm run firebase:login                    # interactive project-owner sign-in, once per PC
npm run firebase:fingerprints             # compare local certs with registered hashes
npm run firebase:fingerprints:add -- --dry-run   # preview missing hashes
npm run firebase:fingerprints:add         # idempotent add (+ -- --refresh-config)
npm run firebase:config:refresh           # rewrite gitignored app/google-services.json
npm run firebase:rules:deploy             # deploy firestore.rules + firestore.indexes.json
npm run firebase:rules:test               # same 25 rules tests from the root
```

Details: [DEVELOPMENT.md](DEVELOPMENT.md#firebase-cli-tooling) and
[FIREBASE_SETUP.md](FIREBASE_SETUP.md#21-project-local-firebase-cli-automation).

## 9. Known hotspots (read before touching)

| Hotspot | Why |
|---|---|
| `domain/CalcEngine.kt` | Single point of truth for every number; changes must keep the reference values in [CALCULATION_LOGIC.md](CALCULATION_LOGIC.md) green |
| `data/backup/BackupManager.kt` | Null semantics (D-004) and legacy import compatibility; every new field needs build+parse+tests |
| `data/db/FleetDatabase.kt` migrations | Never edit a shipped migration; fix forward (D-005) |
| `ui/MainViewModel.kt` | Highest-collision file; full-dataset validation, restore guard (blocks ACTIVE/REVOKED/UNVERIFIED sharing across accounts), post-restore shared sync trigger, and all optional-account actions live here |
| `auth/FirebaseAuthRepository.kt` | Auth orchestration: mutex serialization, session reuse, token handoff, reauth-before-delete, cloud-cleanup-before-user-delete; local rows preserved; deleted UID's sync metadata detached by `SyncManager` |
| `auth/FirebaseAuthGateway.kt` / `CredentialManagerGoogleIdTokenProvider.kt` | Native Firebase/Credential Manager boundary; never log tokens or raw exception text |
| `data/cloud/CloudDataCleaner.kt` / `FirestoreCloudDataCleaner.kt` | Account-deletion cleanup boundary; `NoCloudDataCleaner` is used when unconfigured, real cleaner deletes all `/users/{uid}` docs in 400-doc batches before Firebase user deletion |
| `data/sync/SyncEngine.kt` | Pull/push/merge/tombstone/conflict logic; optimistic revision + content hash; log conflict copies; no silent data loss |
| `data/sync/SyncManager.kt` | Session lifecycle, initial local/cloud decision, UI state, retry, foreground observers, worker entry |
| `data/sync/SyncVisibility.kt` | Hides another signed-in account's owned local rows from flows/snapshots/backups; not encryption |
| `data/sync/RoomSyncLocalStore.kt` / `SyncWriteHook.kt` | Pending metadata in local write transactions; remote materialization; tombstone handling |
| `data/sync/SyncWorker.kt` / `SyncScheduler` | Durable network-constrained WorkManager sync and retry/backoff |
| `firestore.rules` / `firestore-tests/rules.test.js` | Strict production rules (personal sync + shared vehicles/members/invitations/audit) + 25 local emulator tests; full-payload validators use helpers/`get(...,null)`/exact envelope size to stay under the 1,000-expression budget |
| `firestore.rules` | Owner-only `/users/{userId}/{collection}/{docId}`, strict envelope/payload validation, default deny; never weaken to public/test writes |
| `domain/VehicleConfigImport.kt` | Prompt text, parser field metadata, validation rules and duplicate detection share one source of truth; update tests when adding a spec field |
| `MainActivity.kt` | Navigation graph + wizard host; follow the single-back-stack pattern (D-012) |
| `data/repo/VehicleReferenceRepository.kt` | One of the documented optional network paths (reference refresh, release metadata/manifest and explicit update download, optional configured sign-in/sync/sharing); privacy-relevant (D-002) |
| `data/update/AppUpdateRepository.kt`, `UpdateManifestParser.kt` | Documented network path (app-release metadata, manifest fetch); validate tag/asset/page URLs, schema, package/version and `versionCode` authority; keep offline-first and legacy fallback |
| `data/update/UpdateDownload.kt`, `UrlConnectionUpdateDownloadClient.kt`, `AndroidUpdatePlatform.kt` | High-trust update path: download only on explicit tap, app-private `filesDir/updates`, resumable range handling, fail-closed size/SHA-256/package/version/minSdk/exact-signer verification, delete rejected files, hand off only via Android system installer (`REQUEST_INSTALL_PACKAGES` + `file_paths.xml` `updates/`), never silent install |
| `vehicle-reference/` + `app/src/main/assets/vehicle-reference/` | Must stay byte-identical; CI diffs them |
| `support/SupportConfig.kt` | Verified destinations only; unverified stays `null` (D-011) |
