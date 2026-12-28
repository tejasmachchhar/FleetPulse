# Feature Implementation Registry

Per-feature implementation status with source paths, tests, and known
limitations. This is the authoritative answer to "what is implemented?".

- Statuses and coordination rules: [development/AGENT_WORKFLOW.md](development/AGENT_WORKFLOW.md)
- Architecture detail: [ARCHITECTURE.md](ARCHITECTURE.md) · Code navigation: [CODEBASE_INDEX.md](CODEBASE_INDEX.md)
- Formulas: [CALCULATION_LOGIC.md](CALCULATION_LOGIC.md) · Schema: [DATABASE_SCHEMA.md](DATABASE_SCHEMA.md)
- Release notes: [../CHANGELOG.md](../CHANGELOG.md)

> **Current release (v5.10.0, 2026-12-28, published `2026-12-28T05:04:18Z`, schema v12, backup v8, rules unchanged from v5.9.0):** EV-vs-petrol break-even redesigned into actual-use payback in days (running-cost difference × actual logged daily average distance, EV vehicle cost without double-counting battery wear, legacy `bepHorizonMonths` stored but ignored); **448 JVM tests across 45 files** (443 at v5.9.0), lint 0 errors / 29 warnings, debug APK built; no Room schema, backup-format, or Firestore-rule changes from v5.9.0. Release run `52228008261` and Android CI run `52228003928` succeeded; downloaded signed assets matched `SHA256SUMS`, APK v2 signature and Firebase resources verified, release body matches CHANGELOG and commit `8d91534`. The published release-signed APK was verified offline but not installed on the POCO F5 because the on-phone 5.9.0/22 package is debug-signed with a different key (no uninstall/data clearing), so payback Compose flows remain device/manual pending. v5.9.0's ageing-aware Full Charge/adaptive calibration, schema v12, 7/7 migration, 25/25 rules and targeted device pass remain intact.
> **Last reviewed: 2026-12-28 (FleetPulse v5.10.0 release; 448 JVM tests / 45 files; v5.9.0 release at 443 JVM tests / 45 files; v5.8.0 release at 425 JVM tests; v5.7.2 release at 417).**
> Verification level per
> feature is stated explicitly; "JVM-verified" means the JVM unit suite (448
> tests in v5.10.0 release on 2026-12-28; 443 in v5.9.0 on 2026-12-28; 425 in v5.8.0 on 2026-12-27; 417 at the v5.7.2
> release after the 2026-12-26 sync/restore/archive fixes;
> 408 at the v5.7.1 release after the 2026-12-24 Release 3/same-device work; 384
> after Release 2; 346 after Release 1; 254 in v5.6.0; 200 in 5.5.0; 141 at the
> v5.4.0 release) plus compile/lint. A full runtime
> device pass has **not** been completed, although targeted smoke passes cover
> the 5.5.0, 5.6.0, and v5.7.x changes plus a configured debug-build
> pass on 2026-12-24 (real Google sign-in and same-device two-account
> owner/editor sharing on `fleetpulse-b9735`) and configured release-signed
> builds on 2026-12-25 — see "Known issues & gaps".
> Verification levels, per-suite inventory and the device checklist live in
> [VERIFICATION.md](VERIFICATION.md). Update this file whenever a
> feature's behaviour or status changes.
>
> **Release scope:** the current release **v5.10.0** (2026-12-28) redesigns
> EV-vs-petrol break-even into actual-use payback using the actual logged daily
> average distance and running-cost difference, shown in days only, with
> legacy `bepHorizonMonths` preserved but ignored. It builds on **v5.9.0**
> (2026-12-28), which adds ageing-aware confirmed Full Charge handling (always
> 100% SoC with lower observed ending voltage stored as an observation) and
> optional user-confirmed adaptive 100% calibration after repeated consistent
> lower observations, preserving lower/middle points, history, metered energy,
> and full-to-full semantics. That in turn builds on **v5.8.0** (2026-12-27), a backwards-compatible minor
> release on **v5.7.2**/**v5.7.1**/**v5.7.0** adding usage-log import vehicle
> selection, `fleetpulse.usage.v2` explicit fill-type provenance (legacy v1
> readable), canonical short vehicle display references, and
> shared-calibration test coverage, with the same features through Chunks
> 3–5 (derived service schedules, specs/relink, Oil Change, reminder planner/Done,
> AI-first vehicle config import, pinned More bars, setup-chip dismissal, Quick
> Entry speed dial), the Release 1 optional-account/Firebase foundation,
> Release 2 personal cloud sync, and Release 3 multi-user vehicle sharing
> (schema v12 in v5.10.0/v5.9.0; schema v11 at the v5.8.0 release; backup v8, `/sharedVehicles`, invitations/roles/audit), plus the
> v5.7.2 fixes for fresh-install sync record counts, vehicle archive/payload
> rules expression budget, full-replacement v8 backup restore preserving shared
> and private vehicles, and restored shared-row adoption/reconciliation on
> sync. Rows marked **post-5.6.0** were added after **v5.6.0** (Chunk 1–2 +
> guided Home, schema v7, backup v6). The repository does not commit
> `app/google-services.json`, so fresh clones and CI remain guest-only until
> configuration is supplied from the Firebase Console; published v5.7.1+
> release artifacts receive the configuration from the encrypted
> `FIREBASE_GOOGLE_SERVICES_JSON` Actions secret at build time, while the
> historical v5.7.0 public release remains guest-only (see
> [FIREBASE_SETUP.md](FIREBASE_SETUP.md)).

## Status vocabulary

| Status | Meaning |
|---|---|
| ✅ Implemented & verified | Compiles + JVM tests + lint cover it; behaviour asserted by tests |
| ☑️ Implemented, device pass pending | Compiles + JVM-verified where possible; runtime/device behaviour not yet exercised |
| 🚧 Partially implemented | Some paths work, others missing — described in Notes |
| 🔜 Planned | Agreed intention, no implementation |
| ⛔ Deprecated | Superseded; kept only for compatibility |
| ⚠️ Known issue | Implemented but with a tracked defect or limitation |

## Verification levels

1. **Source-verified** — compiles (`assembleDebug`).
2. **JVM-verified** — covered by `:app:testDebugUnitTest` (448 tests in v5.10.0 release on 2026-12-28; 443 in v5.9.0 on 2026-12-28; 425 in v5.8.0 on 2026-12-27; 417 at v5.7.2 release on 2026-12-26; 408 at v5.7.1 release; 384 after Release 2; 254 in 5.6.0; 200 at the 5.5.0 release; 141 as of v5.4.0).
3. **Lint-verified** — `:app:lintDebug` clean (non-blocking warnings only).
4. **Device-verified** — exercised on a real device/emulator (the honest bar for UI, intents, notifications).

## Core calculation & domain

| Feature | Status | Source | Tests | Notes / limits |
|---|---|---|---|---|
| Full-to-full mileage engine (verified/provisional, eligibility flag, ERROR invalidation) | ✅ | `domain/CalcEngine.kt` (`evaluate`) | `CalcEngineTest`, `VerificationSuiteTest` | Reference values pinned in [CALCULATION_LOGIC.md](CALCULATION_LOGIC.md); UI must keep Verified/Provisional labelling |
| EV energy: metered & voltage-derived (calibration interpolation) | ✅ | `CalcEngine.kt`, `domain/NumberText.kt` | `CalcEngineTest` | Missing curve = ERROR; out-of-range voltage = CHECK with clamped use |
| Petrol two-of-three pricing helper | ✅ | `domain/PetrolPricing.kt` | `PetrolPricingTest` | Rejects null/non-finite/zero |
| Battery wear allowance model | ✅ | `CalcEngine.kt` | `CalcEngineTest` | Separate from cash costs; Actual-vs-Rated source label |
| Ageing-aware full-charge observation & adaptive upper calibration (schema v12, v5.9.0) | ✅ | `domain/AdaptiveCalibration.kt`, `ui/screens/QuickEntryScreen.kt`, `ui/screens/CalibrationScreen.kt`, `ui/MainViewModel.kt`, `data/repo/FleetRepository.kt` | `AdaptiveCalibrationTest` (16), `VerificationSuiteTest`, `BackupV8SyncTest` (5), `SyncEntityMapperTest` (6), `SharingTest` (28) | Confirmed Full Charge is always 100% SoC; lower observed `voltsAfter` is stored as an observation, never auto-applied. Suggestion only after ≥2 non-sample consistent lower observations since last calibration (within 0.3 V, rounded down to 0.1 V); explicit user confirmation moves only the 100% point through transactional `replaceCalibration`; conflict explained, lower/middle points and history preserved; Rules/metadata-only v12 change; targeted POCO F5 device pass 2026-12-28 (no Compose/instrumented UI tests; full acceptance pass pending) |
| Tariff resolution (date-effective history) | ✅ | `CalcEngine.kt` (`getEffectivePrice`, `currentTariffs`) | `TariffCoverageTest` | New tariffs never rewrite past costs |
| Tariff coverage warnings (Settings + entry form) | ✅ | `CalcEngine.kt` (`missingTariffSources`), `ui/screens/SettingsScreen.kt`, `ui/screens/QuickEntryScreen.kt`, `ui/MainViewModel.kt` | `TariffCoverageTest` (7), `TariffPrefillTest` | Entry stays saveable with zero cost + warning; new logs prefill the effective tariff, overrides stay per-entry, missing history stays blank |
| Battery % inputs (optional dashboard SoC for EV charging) | ✅ | `domain/BatterySoc.kt`, `ui/screens/QuickEntryScreen.kt`, `domain/CalcEngine.kt` | `BatterySocTest` | 0–100 validation, after ≥ before, full charge = 100%; dashboard value overrides voltage estimate; stored `null` when not entered |
| Vehicle-specific plausible distance (tank × rated km/L, rated EV range, partial-fill scaling) | ✅ | `domain/VehicleSpecs.kt`, `domain/CalcEngine.kt` | `VehicleSpecsTest` | 5–10 partial refills widen the allowance; missing specs fall back to `settings.maxPlausibleDistance` with an explicit message |
| Break-even / payback planning (EV vs petrol, actual-use payback) | ✅ | `CalcEngine.kt` (`breakEvenPlan`, `BreakEvenPlan`) | `BreakEvenTest` (14) | Running-cost difference × actual logged daily average; payback in days only (no horizon/year-month); battery wear stays in running cost; missing inputs named; "not viable" guard; distinct from measured savings; legacy `bepHorizonMonths` stored but ignored |
| Battery health / estimated SoH (metered wide charges, confidence, honest unavailable state) | ✅ | `domain/BatteryHealth.kt`, `domain/CalcEngine.kt` (`batteryHealthByVehicle`) | `Chunk2InsightsTest` | Voltage/OCV cannot measure capacity; median of ≥40-point metered cycles; range retention is calculated and separate |
| Reserve-to-reserve mileage (alternative estimate, never mixed with full-to-full) | ✅ | `domain/ReserveMileage.kt`, `domain/CalcEngine.kt` (`reserveByVehicle`) | `Chunk2InsightsTest` | Separate `reserve_events` table; disjoint refill windows; cost fallback only when no verified interval exists |
| Low-efficiency maintenance hint (rated vs last 3 verified stretches) | ✅ | `domain/EfficiencyAlert.kt`, `domain/VehicleSpecs.kt` | `Chunk2InsightsTest` | Configurable 20% default; needs 3 verified stretches; framed as "inspect", not "service required" |
| Next refuel/charge estimate (separate EV and ICE paths) | ✅ | `domain/NextEventPrediction.kt` | `Chunk2InsightsTest` | Reliability gates on recency/span/volume; rough range instead of a date on weak data; >60 days shows no date |
| Trip estimate (pre-trip distance → energy, cost, charge left) | ✅ | `domain/TripEstimator.kt`, `ui/screens/TripPlanScreen.kt` | `TripEstimatorTest` (12) | Verified → all-time → rated basis; names missing inputs; no zero-fill; planning estimate only |
| Maintenance reminders (Overdue/Due Soon/OK/Logged, latest-per-category retirement) | ✅ | `CalcEngine.kt`, `notifications/ReminderWorker.kt` | `CalcEngineTest` | Km reminders use latest logged odometer only |
| Reference-driven service schedules + overrides (km/months/days/hours, honest missing baseline) — post-5.6.0 | ☑️ | `domain/ServiceSchedule.kt`, `ui/screens/MaintenanceScreen.kt` | `ServiceScheduleTest` | Saved schedule overrides reference per vehicle; no invented due point |
| Reminder dedupe, cancellation and Done action → editable prefilled completion form — post-5.6.0 | ☑️ | `domain/MaintenanceReminderPlanner.kt`, `notifications/ReminderWorker.kt`, `MainActivity.kt` | `ReminderPlannerTest` | Signature `status\|dueDate\|dueKm` in DataStore; derived suppressed by matching manual reminder; Save required |
| Vehicle reference specs dialog + compact garage line — post-5.6.0 | ☑️ | `ui/screens/VehicleReferenceDialogs.kt`, `domain/ReferenceSpecs.kt` | `ReferenceSpecsTest` | Read from the vehicle's own `referenceRawJson`; missing sections explained |
| Relink existing vehicle to updated reference record — post-5.6.0 | ☑️ | `domain/ReferenceRelink.kt`, `ui/screens/VehicleReferenceDialogs.kt` | `ReferenceRelinkTest` | Per-field keep/use conflict choice; ID and all history preserved |
| Oil Change category (create/edit/filter/backup) — post-5.6.0 | ☑️ | `Entities.kt` (`DEFAULT_CATEGORY_TEXT`, `categoryList`) | `MaintenanceCategoryTest`, `BackupV7Test` | Read-time backfill for legacy settings; custom categories preserved |
| Additive DB v8 migration (schedules + parts) with instrumented Room tests — post-5.6.0 | ☑️ | `FleetDatabase.kt` (`MIGRATION_7_8`), `app/src/androidTest/.../MigrationTest.kt` | `MigrationTest` (2 tests) | Existing rows preserved; parts null; requires device/emulator, not run in CI |
| Calibration curve checks (duplicates, flat/falling, out-of-range) | ✅ | `CalcEngine.kt` (`CalibrationCheck`) | `CalcEngineTest` | Duplicate voltage = ERROR on check |
| Data-quality model (OK / CHECK / ERROR) | ✅ | `CalcEngine.kt` | `CalcEngineTest` | ERROR entries blocked for new saves; existing retained |
| Demo dataset (reference workbook parity) | ✅ | `domain/SampleData.kt` | via `CalcEngineTest`, `VerificationSuiteTest` | Numeric records are reference values; labels are demo-only |
| In-app Calculation Verification screen | ✅ | `domain/VerificationSuite.kt`, `ui/screens/VerificationScreen.kt` | `VerificationSuiteTest` | Same suite as JVM tests |

## Persistence, backup & reference data

| Feature | Status | Source | Tests | Notes / limits |
|---|---|---|---|---|
| Room database schema v12 (14 entities incl. sharing mirrors and per-account `shared_vehicles` composite PK, cascading FKs; v12 adds vehicle full-charge observation/calibration metadata) — Release 3 + v5.9.0 v12 | ✅ | `data/db/Entities.kt`, `data/db/SyncEntities.kt`, `data/db/SharingEntities.kt`, `data/db/FleetDatabase.kt` (`MIGRATION_11_12`), `app/schemas/` | `MigrationTest` (7 tests; **7/7 passed** on `emulator-5554` on 2026-12-28 including v11→v12) | See [DATABASE_SCHEMA.md](DATABASE_SCHEMA.md) and [SHARING.md](SHARING.md) |
| Non-destructive migrations 1→12 | ☑️ | `FleetDatabase.kt` (`MIGRATION_1_2`…`MIGRATION_11_12`) | `MigrationTest` covers 7→8, 6→8, 8→9, 7→9, 9→10, 10→11, 11→12; earlier steps manual/JVM-checks ⚠️ | Destructive fallback downgrade-only; 2→3 correction shipped in 5.2.1 |
| Repository flows & transactional restore | ✅ | `data/repo/FleetRepository.kt` (`state`, `restoreAll`, `replaceCalibration`, `clearCalibration`) | indirect via backup tests | Restore fully replaces all entity tables, sync metadata and sharing mirrors in one transaction (current non-backup rows disappear/tombstone); visible rows filtered by active owner; triggers shared sync after restore |
| JSON backup v8 export/import (preview → confirm) — Release 2/3 | ✅ | `data/backup/BackupManager.kt` (`VERSION = 8`), `ui/MainViewModel.kt` (`previewImport`, `confirmImport`), `data/sync/SyncRestorePlanner.kt` | `BackupManagerTest` (20), `BackupV7Test` (6), `BackupV8SyncTest` (5), `SyncRestorePlannerTest` (8) | Imports versions 1–8 plus legacy v4 web-state; null-semantics per [DATABASE_SCHEMA.md](DATABASE_SCHEMA.md); optional `syncRecords` incl. `sharedVehicleId` round-trip, tombstones/IDs/account isolation; restored shared rows get read-only `UNVERIFIED` membership placeholders, cleared mirrors and next-sync verification; restore blocked while active/revoked/restored-UNVERIFIED shared vehicles exist |
| Legacy FleetPulse v4 web-state import | ✅ | `BackupManager.kt` | `BackupManagerTest` | Normalised into `BackupPayload` |
| CSV exports (usage, maintenance) | ✅ | `BackupManager.kt` (`usageCsv`, `maintenanceCsv`) | indirect | Evaluated views; not restore sources |
| Sample data load/remove | ✅ | `FleetRepository.kt`, `domain/SampleData.kt` | indirect | `isSample` separation; genuine records survive removal |
| Vehicle reference database v1.3.0-batch4 (bundled, 131 records / 455 sources) | ✅ | `vehicle-reference/`, `app/src/main/assets/vehicle-reference/`, `data/repo/VehicleReferenceRepository.kt` | `VehicleReferenceRepositoryTest` (10) | CI validates root↔assets sync (`diff -r`) |
| Runtime reference refresh (GitHub check, on-demand fetch, offline-safe) | ☑️ | `VehicleReferenceRepository.kt`, `ui/MainViewModel.kt` (`refreshReferenceData`) | `VehicleReferenceRepositoryTest` | Only schema 1.0.0 accepted; one of three optional network uses (reference, app-release metadata, optional configured Google sign-in) — see [PRIVACY.md](../PRIVACY.md) |
| App update check (latest stable GitHub release, validated link, throttled) | ✅ | `data/update/AppUpdate.kt`, `data/update/AppUpdateRepository.kt`, `ui/screens/AboutScreen.kt`, `ui/MainViewModel.kt` | `AppVersionTest` (7), `UpdateMetadataParserTest` (11), `AppUpdateRepositoryTest` (12) | No auto-download or install; drafts/prereleases excluded; `https://github.com/tejasmachchhar/FleetPulse/releases` URL allow-list; device-verified |
| Catalogue search (normalise, token match, manufacturer filter) | ✅ | `data/repo/VehicleCatalogSearch.kt` | `VehicleCatalogSearchTest` (24) | Pure module; JVM-testable |

## UI & navigation

| Feature | Status | Source | Tests | Notes / limits |
|---|---|---|---|---|
| Single-activity Compose shell, 5 bottom destinations | ☑️ | `MainActivity.kt` | none (UI) | Route list in [CODEBASE_INDEX.md](CODEBASE_INDEX.md) |
| Pinned sub-page top app bars (More destinations) — post-5.6.0 | ☑️ | `ui/components/Common.kt` (`SubpageScaffold`) + 14 More sub-page screens | none (UI; device pass 2026-12-22) | Back/title/subtitle stay fixed while content scrolls; status-bar insets preserved; top-level More kept its existing header |
| Onboarding (4-page tutorial, floating companion, dismissible setup chip, demo-data choice) | ☑️ | `ui/screens/OnboardingScreen.kt`, `MainActivity.kt`, `data/prefs/AppPreferences.kt` | none | Welcome (Get started / Explore with sample data / Skip) → Add first vehicle → Log first entry → Done; auto-completed for upgraded installs with data; chip dismissal persists across restarts (`onboarding_chip_dismissed`, post-5.6.0) and replay onboarding resets it |
| Four-step add-vehicle wizard (Find → Manufacturer → Model → Details; step tabs, pinned summary, sticky headers, save summary, confirmed category reset) | ☑️ | `ui/screens/VehicleSetupWizard.kt`, `ui/screens/VehicleTaxonomy.kt`, hosted at `AppRoot` | search logic via `VehicleCatalogSearchTest`; tab reachability via `WizardStepNavigationTest` | Single host per decision D-012; break-even live preview and Summary in Details; existing catalogue and manual paths preserved |
| AI-first vehicle addition & strict configuration import (optional clues → schema-derived prompt → copy to external AI → paste/.json picker → local validation → editable provenance review → duplicate confirm → save; manual fallback preserves AI state) — post-5.6.0 | ☑️ | `domain/VehicleConfigImport.kt`, `ui/screens/AiVehicleSetupScreen.kt`, `ui/screens/VehicleSetupWizard.kt` | `VehicleConfigImportTest` (24) | Contract `fleetpulse.vehicle_config.v1` / version 1 in [VEHICLE_CONFIG_IMPORT.md](VEHICLE_CONFIG_IMPORT.md); no in-app AI API, network call or keys; no DB/backup migration |
| Dashboard (guided Home: filters, compact vehicle cards, attention list, running summary, mileage/BEP/reserve, analytics links) | ☑️ | `ui/screens/DashboardScreen.kt`, `ui/screens/DashboardPresentation.kt`, `ui/screens/DashboardInsights.kt` | `DashboardPresentationTest`; engine aggregates via `Chunk2InsightsTest`; Compose UI untested | No charts on Home; attention shows only actionable items, never repeated "not enough data" rows |
| Quick entry (EV/petrol/ride-only/maintenance, live preview, ERROR blocking, optional battery %, tariff prefill) | ☑️ | `ui/screens/QuickEntryScreen.kt`, `ui/MainViewModel.kt`, `domain/EntryDefaults.kt`, `domain/BatterySoc.kt` | `EntryDefaultsTest` (13), `BatterySocTest`, `TariffPrefillTest` | Remembers the last vehicle (preset → last → filter → first); optional default-tariff write-back is date-scoped |
| Quick Entry speed dial (single-tap four-option FAB popup, primary action nearest thumb, last-used highlight, unavailable options disabled) — post-5.6.0 | ☑️ | `ui/screens/QuickEntryDial.kt`, `ui/screens/QuickEntryDialModel.kt`, `MainActivity.kt` | `QuickEntryDialTest` (5) | Focusable popup closes on selection, outside tap, Back or FAB toggle; empty fleet offers Add a vehicle first; no long-press or modal sheet |
| Trip estimate screen (distance, voltage, energy/cost/charge-left, assumptions) | ☑️ | `ui/screens/TripPlanScreen.kt`, `ui/screens/MoreScreen.kt`, `domain/TripEstimator.kt` | `TripEstimatorTest` (12) | Device pass pending; no charging-time claim |
| Usage log (filters, quality explanations, edit/delete, Ride-only exclusion) | ☑️ | `ui/screens/UsageLogScreen.kt`, `domain/CalcEngine.kt` | `RideOnlyExclusionTest`, engine-level coverage | Ride-only rows stay visible but are excluded from efficiency, cost-per-km, BEP and EV-vs-ICE savings |
| Usage-log JSON import (vehicle selection, copyable prompt, paste/file, preview, duplicate + invalid reporting, transactional append) | ☑️ | `domain/UsageImport.kt`, `ui/screens/UsageImportDialog.kt`, `ui/MainViewModel.kt`, `data/repo/FleetRepository.kt` | `UsageImportTest` (13) | Current `fleetpulse.usage.v2` / version 2 requires `fillTypeSource: "explicit"` and rejects unverified/guessed fill types; legacy `fleetpulse.usage.v1` / version 1 still parses; prompt lists only selected vehicles and out-of-selection rows are rejected; existing rows never edited; invalid rows reported, never silently merged |
| Canonical vehicle display reference (short hash from stable sync identity) | ☑️ | `domain/VehicleDisplayIdentity.kt`, `ui/SharingUiModels.kt`, `ui/screens/VehiclesScreen.kt`, `ui/screens/UsageLogScreen.kt`, `ui/screens/UsageImportDialog.kt` | `VehicleDisplayIdentityTest` (3) | Display-only label (e.g. `VEH-7F3A2C`) consistent for owner and shared members; stored IDs unchanged; deterministic local-ID fallback when no sync metadata is available |
| Analysis (distance/usage, mileage, cost and energy tabs; verified-vs-provisional; tariff history; SoH and next-event detail) | ☑️ | `ui/screens/AnalysisScreen.kt` | engine-level coverage | Never mixes EV and petrol series; optional `tab` route argument for dashboard deep links |
| Maintenance screen (records, states, categories; All filter first) | ☑️ | `ui/screens/MaintenanceScreen.kt` | engine-level coverage | All chip is leftmost; category pickers guarantee Oil Change |
| Calibration screen (curve editor, templates, confirmed replace, per-vehicle clear, paste import, AI prompt by voltage, Battery Calibration Status and confirmed adaptive 100% update) | ☑️ | `ui/screens/CalibrationScreen.kt`, `ui/MainViewModel.kt`, `domain/AdaptiveCalibration.kt` | `CalibrationImportTest` (7), `CalibrationTemplatesTest` (11), `AiCalibrationPromptTest` (4), `AdaptiveCalibrationTest` (16), shared sync via `SharingTest` (28) | 5.3.1: transactional replace + cleaning rules; prompt is generated from the entered nominal voltage and copied via a plain hand-off; shared curve is owner-managed and propagates to members, non-owner writes are rejected; status section distinguishes original/configured 100%, latest observed full-charge voltage, suggestion and last update; adaptive apply requires explicit confirmation and conflicts are explained (v5.9.0 schema v12) |
| Settings (bands, thresholds, categories, theme, tariffs grouped + "Default now", coverage warnings) | ☑️ | `ui/screens/SettingsScreen.kt`, `data/prefs/AppPreferences.kt` | indirect | — |
| Data management screen (backup/CSV/sample) | ☑️ | `ui/screens/DataManagementScreen.kt` | via `BackupManagerTest` | SAF pickers; device pass pending |
| Universal vehicle support (distance & operating-hours tracking) | ✅ | `Vehicle.trackingBasis`, `UsageEntry.distanceKm/hoursUsed`, engine | `CalcEngineTest` | Hours-tracked vehicles: agricultural/construction |

## Support, feedback & platform

| Feature | Status | Source | Tests | Notes / limits |
|---|---|---|---|---|
| Feedback & Support hub (bug/feature/general/email, consent gate, preview) | ☑️ | `ui/screens/FeedbackHubScreen.kt` + 4 form screens, `support/DiagnosticReport.kt` | `FeedbackSupportTest` (12) | No auto-submission; device hand-offs pending |
| Diagnostics logger + redaction | ✅ | `support/DiagnosticsLogger.kt`, `support/DiagnosticsRedactor.kt` | `FeedbackSupportTest` | 2×64 KiB rotated, redacted, never uploaded |
| About screen (verified links, build info, app update check, star/share) | ✅ | `ui/screens/AboutScreen.kt`, `data/update/`, `support/SupportActions.kt` | `AppUpdateRepositoryTest` + `FeedbackSupportTest` | Links from `SupportConfig.kt`; update check never installs; star/share are plain hand-offs |
| Support FleetPulse (UPI `tejasmachchhar1@axl`, QR, chooser, disclaimers) | ☑️ | `ui/screens/SupportFleetPulseScreen.kt`, `ui/components/QrCode.kt`, `support/SupportActions.kt` | `FeedbackSupportTest` | No payment verification; fallbacks when no UPI app |
| Daily reminder worker + notification channel | ☑️ | `notifications/ReminderWorker.kt`, `FleetPulseApp.kt` | none (engine states covered) | Local-only; deep link to Maintenance |
| Release signing pipeline (conditional on secrets) | ✅ | `.github/workflows/release.yml`, `app/build.gradle.kts` | — | Unsigned when secrets absent; debug builds published as prerelease |
| Genuine device screenshot set (16 screens) | ✅ | `docs/screenshots/`, `scripts/capture-screenshots.sh` | — | POCO F5, release-signed 5.5.0 set; Dashboard and Analysis refreshed from the 5.6.0 build on 2026-12-12; synthetic `[SAMPLE]` data; 540 px wide, ≤250 KB each |

## Optional account (Release 1 foundation)

| Feature | Status | Source | Tests | Notes / limits |
|---|---|---|---|---|
| Guest mode & unconfigured-build fallback (default) | ☑️ | `FleetPulseApp.kt`, `auth/FirebaseConfig.kt`, `auth/UnavailableAuthRepository.kt`, `ui/screens/AccountScreen.kt` | `AuthFoundationTest` (5) | No account/network required; without `app/google-services.json` the Account screen shows “Google sign-in not configured” and all local features work; unconfigured device smoke on POCO F5 passed with no FATAL/ANR and unchanged local data counts/IDs |
| Optional Google sign-in & session management (Google provider only) | ☑️ | `auth/FirebaseAuthRepository.kt`, `CredentialManagerGoogleIdTokenProvider.kt`, `FirebaseAuthGateway.kt`, `AuthPresentation.kt`, `ui/MainViewModel.kt`, `AuthRepository.kt` | `FirebaseAuthRepositoryTest` (15) | Credential Manager ID token → Firebase `signInWithCredential`; handles success/cancel/missing account/network/invalid/expired/rate-limit/config with test doubles; existing-session reuse and mutex duplicate prevention; observes auth state for session restore; tokens never stored/logged; real Google sign-in verified on configured debug build (2026-12-24, `fleetpulse-b9735`); session persistence/account deletion on a configured build not yet fully exercised |
| Account link metadata & local-data preservation | ☑️ | `auth/AccountLinkStore.kt` | `FirebaseAuthRepositoryTest` | Only optional DataStore keys `linked_account_uid` and generated `local_dataset_id`; no Room schema/DAO/entity/backup changes; sign-in/sign-out/delete never mutate vehicle IDs, records, backups |
| Sign-out & reauth-aware account deletion with cloud cleanup ordering | ☑️ | `auth/FirebaseAuthRepository.kt`, `data/cloud/CloudDataCleaner.kt` | `FirebaseAuthRepositoryTest` | Sign-out clears link/session only; deletion confirms, requires fresh Google verification/reauthentication, calls `CloudDataCleaner` before Firebase user delete, then clears link; local data and Google Account preserved; configured account deletion remains unverified |
| Firebase/Firestore foundation & restrictive rules | ☑️ | `build.gradle.kts`, `app/build.gradle.kts`, `firebase.json`, `firestore.rules`, `firestore.indexes.json` | build + `FirebaseAuthRepositoryTest` (config detection) | BoM 33.16.0 (Auth + Firestore), Credential Manager 1.5.0, Google Identity 1.1.1, Google Services 4.4.4 applied only when `app/google-services.json` exists; owner-only `/users/{userId}/{collection}/{docId}` rules (`get`/`list` split) and default deny elsewhere; rules/indexes deployed to configured local project `fleetpulse-b9735` and verified byte-identical (2026-12-24); Release workflow injects the gitignored config from `FIREBASE_GOOGLE_SERVICES_JSON` for v5.7.1+, but repo/fresh clones/CI still build guest-only; published v5.7.1 APK verified to contain `google_app_id`/`default_web_client_id`, installed over configured v5.7.0 with signed-in session preserved |

## Personal cloud sync (Release 2)

| Feature | Status | Source | Tests | Notes / limits |
|---|---|---|---|---|
| Optional personal Firestore sync (Room local source of truth, guest/offline preserved) | ☑️ | `data/sync/SyncEngine.kt`, `SyncManager.kt`, `data/cloud/FirestoreSyncGateway.kt`, `FleetPulseApp.kt` | `SyncEngineTest` (14), `SyncManagerTest` (11) | Only configured builds signed in with sync enabled touch Firestore; all eight collections use stable UUID doc IDs; reference/sample/app_meta excluded; `settings` excluded from fresh-install conflict counts; real Google sign-in and personal-path writes/sync verified on configured debug build (`fleetpulse-b9735`, 2026-12-24); full multi-device personal-sync/conflict flows remain unverified |
| First guest → account detection and merge decision | ☑️ | `SyncManager.kt`, `ui/screens/AccountScreen.kt` | `SyncManagerTest` (11) | Counts decide local-only/cloud-only/both with settings excluded; nothing uploads until user confirms; merge keeps both and adopts exact duplicates; never replaces local data with empty cloud; shared membership discovery still runs for zero personal counts |
| Offline pending queue, retry, WorkManager recovery, foreground observers | ☑️ | `SyncWriteHook.kt`, `SyncWorker.kt`, `SyncScheduler`, `SyncManager.kt` | `SyncEngineTest` (offline/retry/idempotency/interruption), `SyncManagerTest` | Local save immediate; pending sync state in Account screen; network-constrained one-time + 6-hour periodic WorkManager; no polling, observer query limit 1; actual device/network runtime pending config |
| Conflict resolution, stable IDs, tombstones, multi-device | ☑️ | `SyncEntityMapper.kt`, `SyncEngine.kt`, `RoomSyncLocalStore.kt` | `SyncEngineTest` (multi-device, structural/log conflicts, delete-vs-edit, clock skew, lost response), `SyncEntityMapperTest` (6) | Optimistic `revision` + content hash; structural same-field server wins; log conflicts preserve local copy as new record; delete wins; tombstones prevent stale-device resurrection |
| Account isolation, switching, sign-out, deletion cleanup | ☑️ | `SyncVisibility.kt`, `SyncManager.kt`, `data/cloud/FirestoreCloudDataCleaner.kt`, `FleetRepository.kt` | `SyncManagerTest` (11), `SyncVisibilityTest` (2), `SyncRestorePlannerTest` (8), `FirebaseAuthRepositoryTest` | Per-UID ready/cursors/last-sync; sign-out keeps local rows; signed-in visibility filters another account's owned rows; legacy restored shared rows get read-only UNVERIFIED memberships per account without leaking across accounts; shared device-level Room cache and settings row documented; real account deletion pending config |
| Firestore Security Rules + emulator tests | ☑️ | `firestore.rules`, `firebase.json`, `firestore.indexes.json`, `firestore-tests/rules.test.js` | 12 Release 2 rules tests + 13 shared = 25 pass against local emulator (2026-12-28, including optional full-charge/calibration metadata allowlist/validation cases) | Default deny, owner-only authenticated paths, strict envelope/payload/range/date validation including full vehicle payload create/archive update within the expression budget, revision increments, immutable creation metadata, tombstone finality with fixed `settings`; deployed to configured project `fleetpulse-b9735` (ruleset `1713642f-abcd-4504-a3c2-c5a199d4feb0`, 39,713 bytes, verified byte-identical 2026-12-28) |
| Schema v9 sync metadata + backup v8 restore planning | ☑️ | `FleetDatabase.kt` (`MIGRATION_8_9`), `SyncEntities.kt`, `BackupManager.kt`, `SyncRestorePlanner.kt` | `MigrationTest` (7 instrumented incl. v9→v10/v10→v11/v11→v12; all 7 passed on emulator 2026-12-28), `BackupV8SyncTest` (5), `SyncRestorePlannerTest` (8) | Additive table/backfill; sample exclusion; fixed `settings`; restore preserves IDs/ownership/sharedVehicleId, tombstones dropped owned rows, creates read-only UNVERIFIED shared placeholders and preserves account isolation |

## Multi-user vehicle sharing (Release 3)

| Feature | Status | Source | Tests | Notes / limits |
|---|---|---|---|---|
| Canonical shared vehicle + member roles/invitations | ☑️ | `data/sync/SharingManager.kt`, `SharingModels.kt`, `SharingStore.kt`, `data/db/SharingEntities.kt` | `SharingTest` (28) | One stable `vehicleId` under `/sharedVehicles/{vehicleId}`, owner/editor/viewer, 7-day single-use random token links/codes (`fleetpulse://invite?...`), explicit accept, revoke/remove, duplicate prevention, atomic ownership transfer, owner-confirmed stop sharing; no Cloud Functions; same-device owner/editor lifecycle verified on configured build (2026-12-24); runtime viewer role unverified |
| Shared logging, attribution and audit trail | ☑️ | `SyncEngine.kt`, `SyncWriteHook.kt`, `FirestoreSyncGateway.kt`, `ui/SharingUiModels.kt` | `SharingTest` (28), `firestore-tests` shared scenarios | Shared usage/fuel/charging/ride-only, maintenance, expenses (usage/maintenance), schedules/calibration (owner-only writes), reserves; immutable creator/timestamps, safe "Added by …" labels, append-only audit entries for changes/deletes; private tariffs/settings remain unshared; same-device attribution/audit verified against real Firestore |
| Sharing UI + deep links | ☑️ | `ui/screens/SharingDialogs.kt`, `ui/screens/VehiclesScreen.kt`, `ui/screens/UsageLogScreen.kt`, `ui/screens/MaintenanceScreen.kt`, `MainActivity.kt` | none for Compose (manual smoke) | Share/Manage dialogs on vehicle cards, Join shared + deep-link accept dialog, shared/revoked badges, owner/member/invitation management, transfer/stop confirmations, role-aware actions and attribution labels; same-device real UI flows verified 2026-12-24; cross-app `fleetpulse://invite` deep-link/share-sheet hand-off still unverified (acceptance used **Join shared** code) |
| Shared Firestore rules + indexes | ☑️ | `firestore.rules`, `firestore.indexes.json`, `firestore-tests/rules.test.js` | 25/25 rules tests pass against local emulator (12 Release 2 + 13 Release 3, re-run 2026-12-28) | Server-side member reads, viewer read-only, editor own-record writes, owner-only management/transfer/stop, invitation single-use/expiry/email/role, cross-vehicle/creator spoofing denial, audit append-only, collection-group `members.uid` index; **deployed to `fleetpulse-b9735` and verified byte-identical** (ruleset `1713642f-abcd-4504-a3c2-c5a199d4feb0`, 39,713 bytes, 2026-12-28) |
| Offline/revocation safety and existing-vehicle migration | ☑️ | `SyncEngine.kt`, `SyncManager.kt`, `FirestoreSyncGateway.kt`, `FleetRepository.kt` | `SharingTest` (28), `SyncEngineTest` (14) | Room-first saves + pending shared queue, retry/idempotency, same canonical ID/history when sharing an existing synced vehicle with personal copies replaced, removed members' pending writes preserved as `FAILED` (never uploaded under another account), restored unverified rows adopted/reconciled without hidden-vehicle errors, local delete blocked for active/revoked/UNVERIFIED shared vehicles; same-device offline/removal/transfer/stop verified against real Firestore; two-device live refresh remains unverified |

## Planned (no implementation yet)

| Item | Status | Where it would land |
|---|---|---|
| Full device acceptance pass (notifications, SAF pickers, keyboard, TalkBack, themes) | 🔜 | manual device checklist in `docs/VERIFICATION.md` |
| Instrumented Compose tests (wizard, Home, consent gate, UPI chooser) | 🔜 | `app/src/androidTest/` (currently only `MigrationTest.kt` exists) |
| Instrumented migration coverage for older chains (v1→…→v8) | 🔜 | `app/src/androidTest/.../MigrationTest.kt` |
| Real Firebase two-device live refresh, cross-app deep-link/share-sheet hand-off, runtime viewer role, configured account deletion | 🔜 | second physical device / configured accounts + deployed rules/indexes (same-device owner/editor sharing verified 2026-12-24) |
| Backup import-validation fuzz tests | 🔜 | `app/src/test/` |
| Accessibility & localization review (TalkBack, RTL) | 🔜 | UI-wide |
| AGP 9 / compileSdk 37 evaluation | 🔜 | `app/build.gradle.kts`, CI |

## Deprecated / historical

| Item | Status | Note |
|---|---|---|
| `reference/FleetPulse-v4.html` prototype | ⛔ historical | Kept for parity/history; **not** part of the Android build |
| Backup format versions 1–7 writers | ⛔ superseded | v8 reader accepts versions 1–8 and legacy v4 web-state (see [DATABASE_SCHEMA.md](DATABASE_SCHEMA.md)) |
| Multi-instance vehicle wizard | ⛔ superseded | Replaced by single `AppRoot` host (5.1.0) |

## Business rules that must be preserved (quick list)

The formulas live in [CALCULATION_LOGIC.md](CALCULATION_LOGIC.md); these are the
invariants agents most often break:

1. Partial fills never produce independent mileage; they accumulate into the next full-to-full stretch.
2. `includeInMileage = false` → no energy in the denominator, never a boundary; distance/cost/history kept.
3. ERROR inside an interval invalidates the stretch; next full fill starts a fresh baseline.
4. `distanceKm`/`hoursUsed` `null` is meaningful (derive/show odometer) — never coerce to `0.0` on restore.
5. Per-entry cost rounding is JS-compatible (`jsRound2`) before period sums.
6. Verified vs Provisional vs unavailable is always labelled; no fake zeroes.
7. Battery wear is an allowance, separate from energy cost; `runningCostPerKm` ≠ `totalRunningCost`.
8. Tariffs are date-effective history; adding one never rewrites past entries.
9. Km reminders use the latest logged odometer; never calendar-estimated.
10. Latest service record per category retires older reminders as Completed.
11. `last_30`/`last_90` windows include both endpoints.
12. Payback uses the same wear model and effective tariffs as the dashboard plus the actual logged daily average; nothing invented, and legacy `bepHorizonMonths` is ignored.
13. Calibration replacement is one transaction; imports are cleaned before writing.
14. Sample rows are flagged `isSample` and removed without touching genuine data.

## Known issues & gaps (2026-12-28, FleetPulse 5.10.0 release)

- ⚠️ `app/google-services.json` is not committed/ignored; fresh clones and CI remain guest-only, and unconfigured builds perform no Firestore I/O. Published v5.7.1+ release artifacts are built with the config injected from the encrypted `FIREBASE_GOOGLE_SERVICES_JSON` Actions secret (the historical v5.7.0 release is guest-only). In the local test workspace it was supplied for `fleetpulse-b9735`, rules/indexes were deployed, and a configured debug build verified real Google sign-in plus same-device two-account owner/editor sharing, offline queueing, removal/preservation, invitation denials, transfer both ways, stop/re-share, and restore/delete guards. **Still unverified against real Firebase:** two physically separate devices (live listener refresh/concurrent conflicts), cross-app `fleetpulse://invite` deep-link/share-sheet hand-off, runtime viewer role, configured account deletion, and full multi-device personal-sync/conflict flows. Never fabricate or commit config.
- ⚠️ Multi-user sharing is rules-only (no Cloud Functions): invitation delivery is manual via link/code/share sheet (optional email is only an acceptance match, not sent), audit entries are transaction-written by clients under rules validation, the audit viewer is not implemented, and record creates are not separately audited. Shared calculations use each device's private tariffs/settings, so costs can differ across members. Backup restore is blocked while an active, revoked or restored-UNVERIFIED shared vehicle exists on the device; restore is a full replacement, and restored shared rows stay read-only as `UNVERIFIED` placeholders until cloud sync verifies membership or marks them revoked/failed. Shared-vehicle deletion is blocked until stop sharing. Account deletion does not clean `/sharedVehicles` ownership/memberships. See [SHARING.md](SHARING.md).
- ⚠️ Room is one device-level database and is not per-account encrypted. Schema v11 keys `shared_vehicles` by `(vehicleSyncId, memberUid)` and `SyncVisibility` hides another signed-in account's private rows and its pending/failed shared edits in UI/snapshots/backups, but local rows survive sign-out and could be read with OS-level access to app storage. The singleton `settings` row is shared device-wide. See [CLOUD_SYNC.md](CLOUD_SYNC.md) §7.
- ⚠️ Tombstones are retained indefinitely as identity reservations; there is no in-app cloud-trash restore/retention UI (JSON backup/restore is the recovery path).
- ⚠️ No full device acceptance pass: notification delivery/Done actions, SAF pickers, keyboard-open forms, TalkBack/accessibility, RTL/localization, themes, and visual review of every state remain manual (checklist in [VERIFICATION.md](VERIFICATION.md)).
- ⚠️ Instrumented coverage is limited to `MigrationTest` (7 tests compiled: v7→v8, v6→v8, v8→v9, v7→v9, v9→v10, v10→v11, and v11→v12; all 7 passed on `emulator-5554` on 2026-12-28), which is not run in CI; `scripts/verify.sh` and CI are JVM-only. Earlier migration steps lack automated instrumented checks. Sharing/admission/adaptive UI has no Compose/instrumented tests.
- ⚠️ **Ageing-aware calibration (schema v12, v5.9.0) limitations:** JVM/lint/build verified (443 tests / 45 files, lint 0 errors, debug + release builds, local rules emulator 25/25), `MigrationTest` 7/7 on emulator, and `firestore.rules`/indexes redeployed byte-identical to `fleetpulse-b9735` on 2026-12-28. A targeted POCO F5 device pass verified the Compose Quick Entry warning/action, Battery Calibration Status card/confirmation dialog, lower-voltage Full Charge save, conflict explanation, adaptive update with lower/middle points preserved, partial-charge non-promotion, and clean logcat, but there are no Compose/instrumented UI tests and the full acceptance pass remains pending. Shared non-owner members do not write owner-only vehicle metadata; their logs still update the derived read-only status from usage entries. Backup v8 and sync payload schema version 1 remain unchanged; legacy payloads/backups default the new fields safely.
- ⚠️ A signed release cannot be installed over the debug build without uninstalling (which deletes data); signed-install update-check/upgrade behavior for v5.7.0 remains an outstanding manual check.
- ⚠️ The historical public v5.7.0 release is guest-only because `app/google-services.json` is not committed; v5.7.1+ public release artifacts include Firebase configuration injected from the repository secret at build time. Fresh clones and Android CI artifacts still require local configuration for sign-in/sync/sharing. The remaining multi-device/viewer/deep-link/account-deletion gates above are still open.
- ⚠️ The v5.7.2 fixes (2026-12-26: fresh-install settings count, archive/payload rules expression budget, full-replacement restore with UNVERIFIED shared placeholders, restored shared-row adoption/reconciliation) are included in the published release-signed v5.7.2 build and are verified by JVM tests, lint, debug build, the 25/25 rules emulator suite, deployed-rules byte verification, the Release workflow, and published-asset checks. The published APK installed with `install -r` over v5.7.1 on the POCO F5 preserving data and launching cleanly; individual device re-check of the four fixes remains open and is recorded with the other runtime gates in [VERIFICATION.md](VERIFICATION.md) and the task ledger. Historical published v5.7.1 and immutable v5.7.0 tags/assets remain unchanged.
- ⚠️ **BEP payback redesign (v5.10.0, published 2026-12-28):** JVM/lint/build verified with **448 tests / 45 files** and `./scripts/verify.sh` green on the version-bumped tree; no Room schema (v12), backup-format (v8), or sync-rule changes (legacy `bepHorizonMonths` preserved but ignored). Published release-signed assets/checksums/v2 signature/Firebase resources were verified offline (Release run `52228008261`, Android CI `52228003928`). No APK was installed on the POCO F5: the on-phone 5.9.0/22 package is debug-signed with a different key (`CN=Android Debug`), and updating either the local debug or release-signed APK would require uninstalling/clearing data (not performed). Compose UI flows (wizard, editor, AI setup, dashboard card, payback explainer) remain device/manual pending.
- ⚠️ The v5.8.0 enhancements (usage-import vehicle picker and v2 provenance, canonical short vehicle display references, shared-calibration coverage) are JVM/lint/build verified (425 tests / 44 files), with no Room schema, backup, Firestore rule, or formula changes. The published signed v5.8.0 release assets/checksums/signature/Firebase resources and `install -r` update over v5.7.2 on the POCO F5 (data preserved, clean launch) were verified; device/manual checks of the new Compose import picker and display labels remain pending.
