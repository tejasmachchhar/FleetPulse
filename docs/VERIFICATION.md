# Verification

This document is the authoritative record of **how FleetPulse is verified, what
has actually been checked, and what remains unverified**. Feature-by-feature
implementation status lives in [FEATURE_REGISTRY.md](FEATURE_REGISTRY.md);
formulas are in [CALCULATION_LOGIC.md](CALCULATION_LOGIC.md); build setup and
commands are in [DEVELOPMENT.md](DEVELOPMENT.md).

**Scope check (2026-12-23, current `main`):** the latest stable release is
**v5.6.0** (published 2026-12-12), verified with 254 JVM tests across 26 files.
Current `main` contains post-5.6.0 work (Chunks 3–5, the Release 1 optional
account/Firebase foundation, Release 2 personal cloud sync, and Release 3
multi-user vehicle sharing) with **406 JVM tests across 43 files**, Room schema
v10 and backup v8; those additions are **not** in the v5.6.0 APK. Runtime
evidence on the target phone is targeted smoke testing, not a complete manual
acceptance pass. `app/google-services.json` is absent, so current builds are
guest-only and real Google sign-in/session/account deletion/cloud-sync/shared
multi-account flows are **not yet verified** (see
[FIREBASE_SETUP.md](FIREBASE_SETUP.md), [CLOUD_SYNC.md](CLOUD_SYNC.md), and
[SHARING.md](SHARING.md)). Firestore rules pass 22/22 local-emulator tests.
Historical totals: 384 tests in Release 2, 346 in Release 1, 254 tests in
v5.6.0, 200 in v5.5.0, and 141 at v5.4.0; release-by-release evidence is
recorded in [CHANGELOG.md](../CHANGELOG.md) and
[development/RELEASE_HISTORY.md](development/RELEASE_HISTORY.md).

Jump to: [Verification levels](#verification-levels) ·
[JVM tests](#jvm-unit-test-inventory) ·
[Instrumented tests](#instrumented-tests) ·
[CI and releases](#build-ci-and-release-validation) ·
[Feature checklist](#feature-acceptance-checklist) ·
[Device testing](#device-and-manual-testing) ·
[Screenshots](#screenshots-and-capture-procedure) ·
[Limitations](#known-limitations-and-deferred-checks)

## Verification levels

| Level | What it establishes | How it runs | Current evidence (2026-12-23) |
|---|---|---|---|
| 1. Source / build | Code compiles into a debug APK | `./gradlew :app:assembleDebug` | Green on current `main`; debug APK is an uploaded CI artifact |
| 2. JVM unit tests | Pure-Kotlin engine, backup/reference parsing, update/support helpers, small UI models, optional-account orchestration, Release 2 sync/merge/backup/visibility logic, and Release 3 sharing/invitation/role/offline flows with test doubles | `./gradlew :app:testDebugUnitTest` | 406 tests in 43 files, 0 failures on current `main` (384 / 42 after Release 2; 346 / 36 after Release 1; 254 / 26 at v5.6.0) |
| 3. Android lint | Static Android/Compose/resource checks | `./gradlew :app:lintDebug` | Green on current `main` (0 errors, warnings non-blocking); release path uses `lintRelease` |
| 4. Instrumented Room migration tests | Real SQLite executes additive migrations and validates against exported schema JSON | `./gradlew :app:connectedDebugAndroidTest` on a device/emulator | 5/5 passed on 2026-12-23 on POCO F5 for `MigrationTest` (v7→v8, v6→v8, v8→v9, v7→v9, v9→v10); **not** in CI |
| 5. Continuous integration | Fresh runner repeats asset validation, JVM tests, lint and debug build | `.github/workflows/android-ci.yml` on push/PR to `main` | Workflow defined; current `main` local equivalent recorded green (406 tests, lint, debug APK). CI has no Firebase config, so CI artifacts are guest-only. Firestore rules tests are separate (`firestore-tests/`) and emulator-only |
| 6. Release workflow | Tag/version validation, signing gate, release build, signature/checksum artifacts | `.github/workflows/release.yml` on `v*` tags or manual dispatch | `v5.6.0` stable release published with signed APK, AAB and `SHA256SUMS`; download URL checked 2026-12-22 |
| 7. Device / manual | Real UI, IME, notifications, SAF pickers, external intents, accessibility, visual review | Checklist in [Device and manual testing](#device-and-manual-testing) on a physical device or emulator | Targeted smoke passes on the POCO F5 (v5.5.0, v5.6.0, Chunks 3–5, unconfigured guest-only Account smoke, and guest-only Vehicles → Join shared dialog smoke); **full acceptance pass and real Firebase-configured sign-in/sharing still pending** |

A JVM test pass does **not** exercise Compose rendering, Room integration,
Storage Access Framework pickers, notifications, IME behaviour, or external
intent hand-offs. Only level 7 plus level 4 cover those.

## JVM unit-test inventory

Tests live under `app/src/test/java/com/fleetpulse/app/` and run with
`./gradlew :app:testDebugUnitTest` (or `./scripts/verify.sh`). Results are
written to `app/build/reports/tests/testDebugUnitTest/index.html` and XML under
`app/build/test-results/testDebugUnitTest/`. The file-to-symbol navigation
index is in [CODEBASE_INDEX.md](CODEBASE_INDEX.md#7-test-file-index).

| Suite (`domain/` unless noted) | Tests | Focus |
|---|---:|---|
| `CalcEngineTest` | 29 | Workbook parity, full-to-full state machine, eligibility, battery wear, maintenance, tariffs, calibration, period metrics |
| `BatterySocTest` | 6 | Optional dashboard SoC support, 0–100 validation, full-charge rule, energy derivation |
| `BreakEvenTest` | 9 | Prospective break-even arithmetic, guards, tariff resolution |
| `Chunk2InsightsTest` | 17 | Estimated SoH confidence/unavailable states, OCV limits, reserve-to-reserve, low-efficiency hint, next-event reliability, break-even formula reconciliation |
| `EntryDefaultsTest` | 13 | Quick Entry vehicle fallback and date-scoped default-tariff decisions |
| `NumberTextTest` | 3 | Locale-safe editable-number parsing/formatting |
| `PetrolPricingTest` | 4 | Two-of-three petrol formulas, zero/invalid handling |
| `ReferenceRelinkTest` | 7 | Reference relink conflict keep/use, identity and history preservation |
| `ReferenceSpecsTest` | 8 | Reference specs grouping, missing sections, user values, completion parts |
| `ReminderPlannerTest` | 8 | Manual/derived reminder suppression, archived/OK filters, signature dedupe and dispatch |
| `RideOnlyExclusionTest` | 4 | Ride-only rows excluded from ratios, savings, cost-per-km and break-even |
| `ServiceScheduleTest` | 10 | km/month/day/hour schedules, overrides, missing baseline/interval |
| `TariffCoverageTest` | 7 | Coverage warnings match per-entry tariff lookup |
| `TariffPrefillTest` | 4 | Effective-tariff lookup, missing history, per-entry overrides |
| `TripEstimatorTest` | 12 | Verified → all-time → rated basis, charge status, missing inputs/tariff |
| `UsageImportTest` | 9 | Usage-log JSON validation, invalid/duplicate reporting, no mutation of history |
| `VehicleConfigImportTest` | 24 | AI prompt/schema parity, strict JSON validation, editable provenance/review, duplicate detection, manual fallback |
| `VehicleSpecsTest` | 6 | Vehicle-specific plausible range, partial-fill scaling, fallback, 5–10 partial sequences |
| `VerificationSuiteTest` | 1 | Executes the in-app parity suite so UI reference failure fails CI |
| `data/backup/BackupManagerTest` | 20 | Current/legacy backup round-trips, null semantics, legacy web-state import, rejection |
| `data/backup/BackupV7Test` | 6 | Backup v7 parts/schedules round-trip, legacy fallback, validation |
| `data/db/MaintenanceCategoryTest` | 4 | Oil Change default, legacy backfill, custom order, dedupe |
| `data/repo/VehicleCatalogSearchTest` | 24 | Catalogue normalisation, token matching, ranking, manufacturer filter |
| `data/repo/VehicleReferenceRepositoryTest` | 10 | Reference parsing/caching |
| `data/update/AppUpdateRepositoryTest` | 12 | Update/up-to-date/offline/HTTP/rate-limit/invalid states, throttling/cache replay |
| `data/update/AppVersionTest` | 7 | Semantic-version parsing, ordering, prereleases |
| `data/update/UpdateMetadataParserTest` | 11 | Stable-only metadata, malformed JSON, URL allow-list, truncation |
| `support/FeedbackSupportTest` | 12 | Support links/UPI/email, opt-outs, redaction, URL capping, diagnostics builders |
| `ui/screens/AiCalibrationPromptTest` | 4 | Voltage-scaled prompt range and JSON contract |
| `ui/screens/CalibrationImportTest` | 7 | Imported calibration-curve cleaning rules |
| `ui/screens/CalibrationTemplatesTest` | 11 | Standard 16S/13S NMC templates |
| `ui/screens/DashboardPresentationTest` | 5 | Home attention policy, honest low-data rows, mileage guidance |
| `ui/screens/QuickEntryDialTest` | 5 | Speed-dial ordering, primary nearest thumb, last-used highlight, unavailable options, empty-fleet fallback |
| `ui/screens/WizardStepNavigationTest` | 7 | Wizard step-tab reachability and manual-entry navigation |
| `data/backup/BackupV8SyncTest` | 3 | v8 sync metadata round-trip/filtering/legacy v7 compatibility |
| `data/sync/SyncEngineTest` | 14 | first guest upload, existing cloud download, merge/duplicate adoption, offline create/retry, lost-response idempotency, multi-device, log conflict copy, delete-vs-edit, local delete wins, structural merge, clock skew, interruption, account isolation, orphan child deferral |
| `data/sync/SyncEntityMapperTest` | 5 | entity/payload mapping, canonical JSON/hash, three-way merge, null preservation |
| `data/sync/SyncManagerTest` | 8 | initial local/cloud decisions, sign-out, account switch, deleted-account detach, disable, failure/retry, pending count |
| `data/sync/SyncRestorePlannerTest` | 6 | restore stable IDs/ownership, dropped-row tombstones, fixed settings, account isolation |
| `data/sync/SyncVisibilityTest` | 2 | signed-in visibility filtering vs guest full dataset |
| `auth/AuthFoundationTest` | 5 | Firebase config detection/partial-resource gating, guest-only unavailable repository, account labels and user-safe error text |
| `auth/FirebaseAuthRepositoryTest` | 15 | Google sign-in success/cancel/missing-account/network/invalid/expired/config failures, session restore/reuse, concurrent duplicate prevention, sign-out local-data preservation, deletion reauth/cloud-cleanup ordering |
| `data/sync/SharingTest` | 22 | Share existing vehicle/history preservation, invitation accept/editor/viewer roles/attribution, concurrent entries, removal and offline pending preservation, expired/revoked/reused/duplicate invitations, atomic ownership transfer, stop sharing, invitation codec, safe attribution fallback |
| **Total** | **406** | 43 files (2026-12-23; 384 / 42 after Release 2; 346 / 36 after Release 1; 254 / 26 files at v5.6.0) |

## Instrumented tests

`app/src/androidTest/java/com/fleetpulse/app/data/db/MigrationTest.kt` contains
five AndroidJUnit4/Room `MigrationTestHelper` tests:

1. `migrate7To8_preservesEntriesAndAddsSchedules` — runs `MIGRATION_7_8`
   against a v7 database, preserves existing rows and null `parts`, creates
   `maintenance_schedules`, and validates the resulting schema against exported
   `8.json`.
2. `migrate6To8_runsTheWholeChain` — upgrades v6 → v8 through `MIGRATION_6_7`
   and `MIGRATION_7_8`, preserving rows and creating the schedules table.
3. `migrate8To9_backfillsSyncMetadataAndExcludesSamples` — runs `MIGRATION_8_9`
   against a v8 database, verifies `sync_records` is created, non-sample rows get
   UUID metadata, sample rows are excluded, fixed `settings` metadata exists, and
   validates against exported `9.json`.
4. `migrate7To9_runsTheWholeChainAndAddsSyncMetadata` — upgrades v7 → v9 through
   the full chain and validates sync metadata and exported `9.json`.
5. `migrate9To10_preservesPersonalDataAndAddsSharingTables` — runs
   `MIGRATION_9_10`, preserves existing vehicle/usage/sync rows, adds
   `sync_records.sharedVehicleId` plus `shared_vehicles`, `shared_members`,
   `shared_invitations`, and `shared_sync_cursors`, and validates exported
   `10.json`.

```bash
./gradlew :app:connectedDebugAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.class=com.fleetpulse.app.data.db.MigrationTest
```

Specified schema JSON files are exposed to `androidTest` via
`sourceSets["androidTest"].assets.srcDir("$projectDir/schemas")`. The ledger
records the latest run result (2026-12-23: 5 tests, 0 failures on the POCO F5,
`127.0.0.1:5555`). They require a connected device or emulator and are not part
of `scripts/verify.sh` or Android CI. There are no instrumented Compose/UI
tests.

### Firestore Security Rules tests

`firestore-tests/rules.test.js` contains **22 tests**: 11 Release 2 tests
(static audit, unauthenticated/cross-account denial, unknown paths/IDs, valid
documents in all eight personal collections, envelope/payload validation,
revision/immutability updates, tombstones/fixed settings exception, owner hard
delete) plus 11 Release 3 shared tests (non-member denial, atomic owner share,
invitation accept/expiry/email/role/revocation/duplicate membership, viewer
read-only/editor own-record/owner-only writes, cross-vehicle/spoofed fields/
revisions, member management and immediate removal, atomic ownership transfer,
stop sharing/re-enable, member-readable append-only audit log, collection-group
membership privacy). Last verified 2026-12-23 against the local emulator with
`@firebase/rules-unit-testing` 6.0.0 and `firebase-tools` 13.35.1 (Java 17
compatible): **22 passed, 0 failed**. Run with
`cd firestore-tests && npm install --no-audit --no-fund && npm test`. These
tests prove the rules file only and do not deploy it to a real project.

## Build, CI and release validation

### Local verification

```bash
./scripts/verify.sh   # ./gradlew --no-daemon :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```

The script also checks that Java and an Android SDK are configured; it does not
validate the vehicle-reference assets or run connected tests. Full local
commands, toolchain versions, arm64 AAPT2 override and memory notes are in
[DEVELOPMENT.md](DEVELOPMENT.md#build-and-verify). In addition to the Gradle
build, validate the bundled vehicle-reference mirror before committing data
changes:

```bash
python3 vehicle-reference/scripts/validate_database.py
python3 app/src/main/assets/vehicle-reference/scripts/validate_database.py
diff -r vehicle-reference app/src/main/assets/vehicle-reference
```

### Android CI (`.github/workflows/android-ci.yml`)

- Triggers on `push` to `main`, pull requests targeting `main`, and
  `workflow_dispatch`; permissions are `contents: read`, with concurrency
  cancelling superseded runs.
- Runner: `ubuntu-latest`, Temurin JDK 17, Android SDK packages
  `platform-tools`, `platforms;android-35`, `build-tools;35.0.0`, Gradle action.
- Steps: validate both vehicle-reference copies with `validate_database.py`,
  `diff -r` them, then run
  `./gradlew --no-daemon :app:testDebugUnitTest :app:lintDebug :app:assembleDebug`.
- Uploads `fleetpulse-test-and-lint-reports` (test reports, lint HTML/XML) and
  `fleetpulse-debug-apk` (`app/build/outputs/apk/debug/app-debug.apk`), retained
  14 days.
- **No emulator, connected/instrumented tests, release build, or publishing
  runs in CI.**

### Release workflow (`.github/workflows/release.yml`)

- Triggers on pushing a `v*` tag or manual `workflow_dispatch` with an existing
  tag. It checks that the tag matches `v<major>.<minor>.<patch>` (optional
  suffix), matches `versionName` in `app/build.gradle.kts`, exists locally, and
  otherwise fails without publishing.
- Signing is opt-in via four secrets: `FLEETPULSE_KEYSTORE_BASE64`,
  `FLEETPULSE_KEYSTORE_PASSWORD`, `FLEETPULSE_KEY_ALIAS`,
  `FLEETPULSE_KEY_PASSWORD`. `app/build.gradle.kts` also accepts the equivalent
  local file/password environment variables.
- **Signed path:** runs `:app:testDebugUnitTest`, `:app:lintRelease`,
  `:app:assembleRelease`, `:app:bundleRelease`, verifies the release APK with
  `apksigner`, prepares `FleetPulse-<version>-release.apk` and `.aab` plus
  `SHA256SUMS`, and publishes the GitHub Release with `--latest`.
- **Unsigned/fallback path:** runs `:app:testDebugUnitTest`, `:app:lintDebug`,
  `:app:assembleDebug`, verifies the debug APK with `apksigner`, publishes
  `FleetPulse-<version>-debug.apk` + `SHA256SUMS` as a clearly labelled
  **Development debug build** prerelease. It never claims to be
  production-signed and is not selected as `latest`.
- Existing releases are not recreated if the tag's release already exists.
  The workflow uses the default `GITHUB_TOKEN` with `contents: write`.

### Verified stable release download (2026-12-22)

- GitHub Releases API `latest`: `v5.6.0`, draft `false`, prerelease `false`,
  published `2026-12-12T04:42:07Z`.
- Release page:
  <https://github.com/tejasmachchhar/FleetPulse/releases/tag/v5.6.0>
- Direct APK:
  <https://github.com/tejasmachchhar/FleetPulse/releases/download/v5.6.0/FleetPulse-5.6.0-release.apk>
  — HTTP 200, 2,690,261 bytes.
- Published assets: `FleetPulse-5.6.0-release.apk`,
  `FleetPulse-5.6.0-release.aab`, `SHA256SUMS`.
- `v5.6.0` shipped schema v7 / backup v6; current `main`'s schema v10 / backup
  v8, Chunk 3–5 features, Release 1 account foundation, Release 2 cloud sync,
  and Release 3 sharing are **not** in that artifact.

## Feature acceptance checklist

This checklist separates implemented/JVM-verified behavior from complete
device acceptance. Use the ledger and the relevant `CHANGELOG.md` Verification
section to record any new run. Statuses below reflect evidence recorded in this
repository as of 2026-12-22; update them when a real device/emulator run
changes the evidence.

| Area | What must be verified | Current status / evidence |
|---|---|---|
| Build, JVM, lint (current `main`) | Unit tests, lintDebug, debug APK compile | Verified 2026-12-23: 406 tests / 43 files, 0 failures; lint 0 errors (warnings allowed); assembleDebug green |
| Optional account / Firebase foundation (Release 1, current `main`) | Guest fallback without config, Google sign-in success/cancel/failures, session restore/reuse, duplicate prevention, sign-out, deletion reauth/cloud cleanup, local data preservation, restrictive rules | JVM verified: `AuthFoundationTest` (5), `FirebaseAuthRepositoryTest` (15) with test doubles. Guest-only Account smoke on POCO F5 (unconfigured build). **Configured real Google sign-in/session/delete and deployed Firestore rules not verified** — `app/google-services.json` absent; checklist in [FIREBASE_SETUP.md](FIREBASE_SETUP.md#6-verification-checklist-once-config-exists) |
| Personal cloud sync (Release 2, current `main`) | First guest/cloud decision, merge/duplicates, offline queue/retry, WorkManager recovery, conflicts, deletions/tombstones, account switching/sign-out, backup/restore with sync metadata, Firestore rules | JVM verified with test doubles: `SyncEngineTest` (14), `SyncManagerTest` (8), `SyncEntityMapperTest` (5), `SyncRestorePlannerTest` (6), `SyncVisibilityTest` (2), `BackupV8SyncTest` (3). Rules verified 22/22 against local Firestore emulator (11 Release 2 + 11 Release 3 shared). **Not runtime-verified against a real Firebase project** (`app/google-services.json` absent); real device configured checklist pending |
| Multi-user vehicle sharing (Release 3, current `main`) | Canonical shared vehicle, invitation link/code single-use/expiry/accept flow, owner/editor/viewer permissions, shared logging/attribution, offline pending/retry, removed-member revocation preservation, atomic ownership transfer, stop sharing, audit log, schema v10 | JVM verified: `SharingTest` (22) with cloud/local doubles; instrumented `MigrationTest` 5/5 including v9→v10; rules 22/22 total (11 shared scenarios); guest-only device smoke opened Vehicles and Join shared dialog with no crash/ANR. **Not runtime-verified against real Firebase multi-account/multi-device** (no config); UI Compose flows remain manual |
| Calculation engine & in-app parity | Full-to-full mileage, eligibility, wear, tariffs, periods, verification suite | JVM verified (`CalcEngineTest`, `VerificationSuiteTest`, related domain tests); in-app Verification screen passed 30/30 on device at v5.5.0; screenshot `16-verification.png` |
| First run, onboarding & sample data | Fresh install/upgrade gating, **Get started**/Skip, **Explore with sample data**, 4-page tutorial, sample removal | No JVM UI coverage. Setup chip dismissal/replay and current-main chip behavior smoke-tested in Chunk 5; v5.6.0 device smoke used existing install; full fresh-install and upgrade matrix remains manual |
| Vehicles & setup | Add/edit/archive/delete, reference catalogue search, manual fallback, AI-first config import | JVM verified: `VehicleCatalogSearchTest`, `VehicleConfigImportTest`, reference/spec tests. Chunk 4 device smoke covered Find card, prompt/copy, invalid JSON, `.json` picker, review labels, duplicate-cancel and manual fallback; final add/save cutoff was not exercised interactively |
| EV/petrol/ride-only logging | Metered kWh, voltage/SoC derivation, two-of-three petrol helper, optional battery %, ride-only exclusion, tariff prefill, quality states | JVM verified: `CalcEngineTest`, `BatterySocTest`, `PetrolPricingTest`, `RideOnlyExclusionTest`, `TariffPrefillTest`, `TariffCoverageTest`, `UsageImportTest`. Device smoke covers opening forms; full form matrix + keyboard remains manual |
| Dashboard & Analysis | Guided Home, filters, attention list, empty/partial states, Analysis tabs, chart labels, SoH/reserve/next-event cards | JVM verified: `DashboardPresentationTest`, `Chunk2InsightsTest`. v5.6.0 device smoke covered Home variants, attention list, garage hand-off, Analysis tabs; visual review of all data states remains manual |
| Trip estimate | EV/petrol energy, cost, charge status, named basis, missing inputs | JVM verified (`TripEstimatorTest`); device smoke at v5.5.0; screenshot `08-trip-estimate.png` from v5.5.0 |
| Maintenance records & reminders | Manual records, states/retirement, daily worker, notification permission, km/date reminders | JVM verified (`CalcEngineTest`, `Chunk2InsightsTest`). Notification delivery/permission/Done action not part of recorded smoke; manual |
| Service schedules, specs, relink, Oil Change (current `main`) | Derived schedules/overrides, Done completion form, reference specs sheet, relink comparison, Oil Change backfill/category | JVM verified (`ServiceScheduleTest`, `ReminderPlannerTest`, `ReferenceSpecsTest`, `ReferenceRelinkTest`, `MaintenanceCategoryTest`, `BackupV7Test`); instrumented `MigrationTest` 2/2. Chunk 3 device install had no stored vehicles, so populated schedule/specs/relink dialogs need a UI pass |
| Quick Entry dial, pinned More bars & setup chip (current `main`) | One-tap four-option speed dial, pinned Back/title bars, persisted chip dismissal and replay reset | JVM verified `QuickEntryDialTest`; Chunk 5 device smoke covered all 14 More sub-pages, small-screen layout, chip persistence/replay and dial open/close/selection; disabled EV/fuel row visuals not live-covered (unit tested) |
| Schema & backup/restore | Non-destructive migrations, backup v8 round-trip/legacy v1–v8 + web-state, sync metadata/tombstones on restore, null semantics, preview/confirm restore, CSV exports | JVM verified (`BackupManagerTest`, `BackupV7Test`, `BackupV8SyncTest`, `SyncRestorePlannerTest`, `MaintenanceCategoryTest`); instrumented `MigrationTest` 5/5 passed on 2026-12-23 (POCO F5, `127.0.0.1:5555`). SAF picker export/import and cross-version device upgrades remain manual |
| Vehicle reference data | Dataset validation, asset mirror parity, search, offline fallback, optional refresh | CI asset validation + `diff -r`; JVM verified search/repository. Device online/offline refresh behavior still belongs in the manual pass |
| App update check & About/links | Stable-only metadata, URL allow-list, throttling, offline/error states, external link hand-offs | JVM verified (`AppUpdate*`, `UpdateMetadataParserTest`, `FeedbackSupportTest`); v5.5.0 device smoke checked update state + share sheet. Signed v5.6.0 APK was not installed over the debug build, so signed-install update check remains outstanding |
| Feedback, diagnostics & support | Preview/consent, opt-outs, redaction, 2×64 KiB log cap, GitHub/email/share/clipboard/UPI hand-offs | JVM verified (`FeedbackSupportTest`); UI flows and external app hand-offs have no instrumented tests and require manual verification |
| Screenshots | 16 genuine app captures, provenance, dimensions/size | Complete: 16 PNGs in `docs/screenshots/`, verified 540×1200; see [Screenshots and capture procedure](#screenshots-and-capture-procedure) |
| Release artifact | Signed APK/AAB + checksums published for stable tag | `v5.6.0` published 2026-12-12 with APK/AAB/`SHA256SUMS`; URL checked 2026-12-22 |
| Accessibility, localization, IME, themes | TalkBack labels, large font, RTL/localization, keyboard-open forms, light/dark themes | No automated coverage; manual acceptance pass still pending |

## Device and manual testing

The full device/manual checklist is a required release gate; a build or JVM
test pass alone is not a substitute. The current environment is a phone-hosted
arm64 Linux container with **no emulator**; the target device is the connected
**POCO F5** (`23049PCD8I`, Evolution X, Android 17) reached over loopback ADB at
`127.0.0.1:5555`. Multi-agent device rules live in [AGENTS.md](../AGENTS.md).

### Preconditions and safety

- Run `/usr/local/bin/adb-auto` and confirm `adb -s 127.0.0.1:5555 get-state`
  reports `device`. If it exits 1, stop and ask the user to re-enable Wireless
  Debugging; never loop or kill the ADB server unless recovery fails.
- Use the synthetic `[SAMPLE]` dataset for testing and screenshots. Do not put
  real vehicle names, registrations, odometer values, notes, backups, or
  personal screenshots into reports, commits, or docs.
- Install with `adb install -r` to preserve data when signatures match. A
  signature mismatch requires an uninstall (which deletes app data) — ask the
  user first and export a backup if the data matters. Never uninstall or clear
  app data without explicit confirmation.
- On Android 13+, notification permission is requested once after onboarding;
  test both allow and deny paths, and verify the Settings toggle/permission
  state. Local reminders need a device that can deliver notifications; an
  Android emulator may be used for that check if available.
- Test network-dependent checks both online and in airplane mode/offline and
  confirm all local features still work. No user data should be sent.
- Record results (device/Android version, build/commit, manual steps, any
  FATAL/ANR, unresolved gaps) in
  [development/AGENT_TASK_LEDGER.md](development/AGENT_TASK_LEDGER.md) and in
  the changelog's Verification section for a release.

### Install, smoke launch and log check

```bash
/usr/local/bin/adb-auto
adb -s 127.0.0.1:5555 get-state

# Clear old crash buffers, install over the existing app preserving data
adb -s 127.0.0.1:5555 logcat -c
adb -s 127.0.0.1:5555 install -r app/build/outputs/apk/debug/app-debug.apk

# Launch the launcher activity, wait for cold start, then check fatal errors
adb -s 127.0.0.1:5555 shell monkey -p com.fleetpulse.app \
  -c android.intent.category.LAUNCHER 1
sleep 3
adb -s 127.0.0.1:5555 logcat -d -s AndroidRuntime:E '*:F'

# Optional: inspect UI coordinates and capture a screenshot
adb -s 127.0.0.1:5555 shell uiautomator dump /sdcard/window_dump.xml
adb -s 127.0.0.1:5555 pull /sdcard/window_dump.xml /tmp/ui.xml
adb -s 127.0.0.1:5555 shell input tap <X> <Y>
adb -s 127.0.0.1:5555 shell input text "<TEXT>"
adb -s 127.0.0.1:5555 shell input keyevent 4
adb -s 127.0.0.1:5555 exec-out screencap -p > .opencode/screenshots/latest.png

# Return focus to OpenCode Mobile when finished
adb -s 127.0.0.1:5555 shell am start \
  -n io.github.eslamasabry.opencode_mobile/.MainActivity
```

If the direct launch activity is unavailable, fall back to
`adb -s 127.0.0.1:5555 shell monkey -p io.github.eslamasabry.opencode_mobile 1`.
Keep `.opencode/` untracked; do not commit test screenshots from it.

### Manual acceptance checklist

- [ ] **Clean first launch:** Welcome screen with **Get started**, **Explore
      with sample data**, **Skip**; dismiss/advance through the 4-page tutorial
      (Welcome → Add your first vehicle → Log your first entry → You're ready);
      Android 13+ notification permission prompt/denial behavior.
- [ ] **Sample data:** load sample data, confirm `[SAMPLE]` labels/vehicles
      appear, remove sample records without deleting a genuine record.
- [ ] **Onboarding shortcut:** minimize during Add Vehicle, resume at saved
      step, close chip (persists across force-stop/relaunch), replay onboarding
      resets both completion and chip dismissal.
- [ ] **Navigation:** all bottom destinations; every More sub-page has pinned
      Back/title; back stack does not duplicate screens; garage focus from a
      Dashboard vehicle card lands on the correct card.
- [ ] **Quick Entry:** FAB opens one-tap four-option dial; last-used action is
      highlighted/nearest thumb; unavailable options show disabled reason;
      selecting each mode opens the correct form; outside/Back/FAB closes.
- [ ] **Vehicles:** add manual/catalogue/AI-first import, duplicate
      confirmation, category-change warning, edit/archive/delete rules
      (at least one vehicle remains; cascade removes dependent records),
      reference specs/relink flows on current `main`.
- [ ] **EV charge:** metered kWh, voltage/calibration derivation, partial vs
      full charge, optional battery % override/validation, missing
      calibration ERROR, CHECK warnings.
- [ ] **Petrol refill:** quantity/unit price/amount two-of-three helper,
      partial refill accumulation, full-to-full closing, missing price CHECK.
- [ ] **Ride-only / eligibility:** ride-only excluded from efficiency/cost/
      savings; **Include this entry for mileage estimation** toggle excludes
      boundary and denominator while keeping distance/cost/history.
- [ ] **Usage Log & import:** status filters, expanded detail/quality
      explanation, edit/delete, JSON usage import preview/duplicates/invalid
      rows with no mutation of existing history.
- [ ] **Tariffs & Settings:** date-effective tariffs, **Default now**/prefill,
      overrides, coverage warnings, thresholds, categories (Oil Change
      backfill), chart start, theme.
- [ ] **Dashboard & Analysis:** fleet/vehicle filters, period/custom range,
      no-data/partial states, attention rows, mileage/break-even/reserve/
      SoH/next-event states, all Analysis tabs, deep links from Home.
- [ ] **Trip estimate:** EV and petrol paths, enough/charge-needed/not-
      estimated status, named basis and assumptions, missing inputs named.
- [ ] **Maintenance & notifications:** manual record states
      (Overdue/Due Soon/OK/Logged/Completed), latest-per-category retirement,
      derived schedules/overrides/Done flow on current `main`, daily worker
      notification with permission allowed/denied, km reminder uses latest
      logged odometer.
- [ ] **Calibration:** edit/add curve, templates, confirmed transactional
      replace, paste/file import validation, prompt by nominal voltage, clear
      curve, missing/duplicate/flat/out-of-range checks.
- [ ] **Data management:** JSON backup export via SAF, import preview →
      confirm restore, null semantics/legacy v4 web-state and older backup
      imports, CSV usage/maintenance exports, sample load/remove. Confirm
      cancel/rollback leaves data intact.
- [ ] **Reference catalogue:** catalogue search/manufacturer/model filters,
      optional **Refresh reference data** online and offline fallback,
      validation of mirror parity.
- [ ] **Feedback & Support:** consent checkbox gates actions, opt-out
      sections, preview matches generated report, no vehicle/transaction
      fields, GitHub/email/share/copy/UPI hand-offs, no payment verification
      claims, diagnostics cap.
- [ ] **App update/About:** stable-only update check online/offline/errors,
      validated release link opened only after tap, no APK auto-download;
      all About links resolve.
- [ ] **Visual/accessibility/IME:** light/dark themes, large font/small screen,
      keyboard-open forms in dialogs (bring-into-view/no double IME padding),
      TalkBack labels, RTL/localization review.
- [ ] **Optional account (Release 1):** build without `app/google-services.json`
      shows **Google sign-in not configured** and **Continue without an account**;
      with valid config verify sign-in success, cancellation, offline/network
      error, missing account, persisted session after restart, duplicate-tap
      prevention, sign-out preserving local data, delete confirmation, fresh
      Google verification/reauth cancellation, successful Firebase user deletion
      with local data/Google Account preserved, and real Firestore cleanup.
      Full steps and expected results are in
      [FIREBASE_SETUP.md](FIREBASE_SETUP.md#6-verification-checklist-once-config-exists).
- [ ] **Personal cloud sync (Release 2):** with valid config verify the initial
      local-only/cloud-only/merge decision and counts; merge preserves local data
      and avoids duplicates; offline local saves show pending and sync after
      reconnect; WorkManager retries and periodic recovery; two-device sync and
      structural/log conflict policies; delete propagation and stale-device
      non-resurrection; sign-out keeps local data and guest mode exposes it;
      switching accounts isolates owned rows from UI/backups; account deletion
      removes `/users/{uid}` and detaches local sync metadata; backup v8 restore
      preserves IDs and tombstones dropped owned rows. See
      [CLOUD_SYNC.md](CLOUD_SYNC.md).
- [ ] **Multi-user sharing (Release 3):** with a configured Firebase project on two accounts/devices verify sharing an existing synced vehicle preserves its ID and history and removes the owner's personal copies; invite via link/code/share sheet and accept signed in (including a new Google account); viewer is read-only and editor writes only own entries (owner can edit/delete any); attribution labels resolve safely; shared usage/fuel/charging/maintenance/expense rows sync live with targeted listeners and consistent formulas; offline saves queue and sync later; removed member's pending writes stay local as failed and are never uploaded under another account; invitation expiry, revocation, email mismatch, duplicate membership and reuse are rejected; owner-only schedule/calibration/vehicle config and member management; atomic ownership transfer; owner-confirmed stop sharing returns owner data to personal sync; audit entries append for changes/deletes; backup restore and vehicle deletion are blocked for shared/revoked vehicles. See [SHARING.md](SHARING.md).
- [ ] **Upgrade path:** install signed release over matching signed build
      preserving data (do not uninstall debug build); backup/restore across
      upgrade; no FATAL/ANR in logcat.

### Related procedures elsewhere

- Build, toolchain, dependency, schema/backup change workflows and coding
  conventions: [DEVELOPMENT.md](DEVELOPMENT.md).
- Debugging commands, database/DataStore inspection and common build problems:
  [DEVELOPMENT.md](DEVELOPMENT.md#debugging).
- Release versioning and tag procedure: [RELEASE_PROCESS.md](RELEASE_PROCESS.md).

## Screenshots and capture procedure

`docs/screenshots/` contains **16 genuine PNGs** (all 540×1200, each under
250 KB):

| File | Screen | Build / date |
|---|---|---|
| `01-dashboard.png` | Dashboard / Home | 5.6.0 development build, 2026-12-12 |
| `03-usage-log.png` | Usage Log | release-signed 5.5.0, 2026-12-02 |
| `07-analysis.png` | Analysis (Costs tab) | 5.6.0 development build, 2026-12-12 |
| `08-trip-estimate.png` | Trip estimate | release-signed 5.5.0, 2026-12-02 |
| `02-vehicles.png`, `04-usage-detail.png`, `05-add-usage.png`, `06-maintenance.png` | Garage, entry detail, Quick Entry, Maintenance | release-signed 5.5.0, 2026-12-02 |
| `09-vehicle-setup.png`, `10-calibration.png`, `11-settings.png`, `12-data-management.png` | Setup, Calibration, Settings, Data management | release-signed 5.5.0, 2026-12-02 |
| `13-feedback-hub.png`, `14-bug-report.png`, `15-about.png`, `16-verification.png` | Feedback hub, bug report, About, Verification | release-signed 5.5.0, 2026-12-02 |

All were captured on the POCO F5 using the synthetic `[SAMPLE]` demo dataset,
downscaled to 540 px wide and recompressed. No mockups, re-creations, or
retouched UI are used. The two 2026-12-12 images reflect the 5.6.0 Home
redesign; screens changed by later current-`main` work (AI-first setup, pinned
More bars, speed dial, specs/relink dialogs) are not represented in the v5.5.0
set and should be refreshed in a future capture pass. Keep filenames stable so
the README gallery links remain valid.

### Capture and refresh

```bash
# 1. Install the build you want to document and load the synthetic sample data.
# 2. Interactive: open each named screen on the device, then press Enter.
./scripts/capture-screenshots.sh docs/screenshots

# Or non-interactive while another script/agent drives the UI:
./scripts/capture-screenshots.sh --shot docs/screenshots/01-dashboard.png --serial 127.0.0.1:5555
```

The script runs `adb -s <serial> exec-out screencap -p` and never fabricates or
modifies images. Review every capture for names, registration numbers, notes,
or other personal data before committing. Downscale each image to 540 px wide
(preserving aspect ratio) and recompress to keep sizes small; do not retouch
the UI. After refreshing screenshots, update this provenance table, the README
captions/provenance, and any affected `CHANGELOG.md` verification note and
ledger entry. See the old README's relocated command set; the script's
`--serial` default is `127.0.0.1:5555`.

## Known limitations and deferred checks

- **No full device acceptance pass yet.** Notification delivery/Done actions,
  SAF export/import pickers, keyboard-open forms, TalkBack/accessibility, RTL
  and localization, light/dark themes, and visual review of every screen/data
  state remain deferred (the checklist above is the gate).
- **No emulator in the current environment; one Android version tested.** The
  POCO F5 is on Android 17. API 26–35 compatibility is supported by `minSdk
  26`/`targetSdk 35` and JVM/compile checks, but older Android releases are not
  individually device-tested yet.
- **CI is JVM-only.** No connected/instrumented tests run in CI, and there are
  no instrumented Compose UI tests. Only `MigrationTest` (5 tests) exists;
  migration coverage for pre-v6→v10 paths is historical/unit/manual rather than
  a full instrumented chain. Firestore rules tests (22) run locally/emulator-only
  and are not part of `scripts/verify.sh` or Android CI.
- **Sharing is rules-only and not runtime-verified with real Firebase.**
  `app/google-services.json` is absent, so real two-account sign-in, invite
  link hand-off, live listeners, revocation, transfer, stop sharing, deployed
  rules/indexes and multi-device convergence have not been exercised. There are
  no Cloud Functions: invitation delivery is manual, audit entries are
  client-written in transactions (rules-validated), no audit viewer exists, and
  each member's shared-vehicle cost calculations use their own private
  tariffs/settings. Backup restore is blocked while active/revoked shared
  vehicles exist; shared vehicle deletion is blocked until stop sharing.
- **Signed release install check outstanding.** The v5.6.0 release-signed APK
  cannot be installed over the debug build without uninstalling (which would
  delete app data). The post-release signed-install update check/upgrade path
  should be tested on a spare install/data backup.
- **Optional account, cloud sync, and sharing are not runtime-verified with
  real Firebase.** This repository does not contain `app/google-services.json`,
  so current debug/CI builds are guest-only and never touch Firestore. JVM
  tests cover auth/sync/sharing orchestration with test doubles; guest UI smoke
  opened the Account guest state and the Vehicles → Join shared dialog; Firestore
  rules pass 22 local-emulator tests. Real Google sign-in, Firebase session
  persistence, reauthentication/account deletion/cloud cleanup, multi-device
  sync, conflict handling, multi-account invitation/live sharing/revocation/
  transfer/stop-sharing, and deployment of `firestore.rules` and indexes to a
  real project remain pending until the maintainer completes
  [FIREBASE_SETUP.md](FIREBASE_SETUP.md) and the sharing checklist in
  [SHARING.md](SHARING.md). Sharing is rules-only (no Cloud Functions);
  invitation delivery is manual, audit entries are transaction-written, and
  shared cost calculations use each member's private tariffs/settings.
- **Room is one device-level cache, not per-account encrypted storage.**
  `SyncVisibility` hides another signed-in account's owned rows from UI,
  snapshots, and backups, and sign-out keeps all local rows for guest use, but
  rows remain in the single local database. The singleton `settings` row is
  shared device-wide. See [CLOUD_SYNC.md](CLOUD_SYNC.md) §6.
- **Tombstones are retained indefinitely** as cloud identity reservations; the
  app has no in-app cloud-trash restore/retention UI. JSON backup/restore is the
  recovery mechanism. Schema version 1 is the only cloud payload version
  implemented/validated; future payload fields require a version bump, rule
  update, and compatible decoding.
- **Current `main` is ahead of the stable APK.** Chunk 3–5 work, the Release 1
  optional-account/Firebase foundation, Release 2 personal cloud sync, and
  Release 3 multi-user vehicle sharing (schema v10 / backup v8, service
  schedules, specs/relink/Oil Change, AI-first config import, pinned More
  bars/chip dismissal/speed dial) need a future tagged release before public
  release claims include it. Do not label `main` builds as v5.6.0.
- **Release signing depends on maintainer secrets.** Without all signing
  secrets, the tag workflow publishes a clearly labelled debug prerelease; the
  maintainer must verify `apksigner`, `SHA256SUMS`, and release notes before
  distributing any release. There is no Play Store publishing and no in-app
  APK download/install.
- **Backup/import fuzz coverage deferred.** Hostile/malformed backup and
  usage-import files are covered by targeted JVM rejection/validation tests,
  but fuzz testing and exhaustive legacy-fixture matrices are future work.
- **External hand-offs are not verifiable in-app.** GitHub issue creation,
  email delivery, share sheet, clipboard, UPI app and Buy Me a Coffee are
  external Android apps/pages. FleetPulse cannot confirm delivery or payment;
  manual tests should check each hand-off and fallback on a device.
- **Network checks depend on GitHub.** Vehicle-reference refresh and
  latest-release metadata are optional, offline-safe, and never carry user
  data; outage/rate-limit/offline behavior still deserves periodic manual
  checks, and no request should block local features.
- **Toolchain modernization deferred.** AGP 9 / `compileSdk 37` evaluation is
  intentionally future work; the verified baseline remains JDK 17, Gradle 8.9,
  AGP 8.7.3, Kotlin 2.0.21, `compileSdk`/`targetSdk` 35, `minSdk` 26.
- **Dependency/action updates** rely on Dependabot and manual review; a green
  JVM/CI run does not substitute for the device checklist above.
