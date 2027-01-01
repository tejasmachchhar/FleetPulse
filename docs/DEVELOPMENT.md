# Development Guide

This guide is for contributors building, testing, and changing FleetPulse. Read [ARCHITECTURE.md](ARCHITECTURE.md), [CALCULATION_LOGIC.md](CALCULATION_LOGIC.md), [DATABASE_SCHEMA.md](DATABASE_SCHEMA.md), and [VERIFICATION.md](VERIFICATION.md) before changing data, formulas, storage, or build configuration. The project landing page is [README.md](../README.md).

AI coding agents: before editing anything, follow [development/AGENT_WORKFLOW.md](development/AGENT_WORKFLOW.md) — inspect Git state, register in [development/AGENT_TASK_LEDGER.md](development/AGENT_TASK_LEDGER.md), and declare your file scope. For fast code navigation use [CODEBASE_INDEX.md](CODEBASE_INDEX.md); for document ownership and update triggers see [development/DOCUMENTATION_MAP.md](development/DOCUMENTATION_MAP.md).

## Toolchain

| Component | Required version |
|---|---|
| JDK | 17 |
| Gradle | 8.9 via the wrapper |
| Android Gradle Plugin | 8.7.3 |
| Kotlin | 2.0.21 |
| Compose BOM | 2024.12.01 |
| Android SDK platform | 35 |
| Android build-tools | 35.0.0 |
| `minSdk` | 26 (Android 8.0) |
| `compileSdk` / `targetSdk` | 35 |

Use a JDK 17 installation. Newer JDKs may work with Gradle 8.9, but they are not the tested configuration.

## Key dependencies

All versions are declared directly in `app/build.gradle.kts`; there is no Gradle version catalog (`gradle/libs.versions.toml` does not exist).

- **Core/AndroidX:** `core-ktx` 1.15.0, `core-splashscreen` 1.0.1, `activity-compose` 1.9.3, `lifecycle-runtime-ktx` / `lifecycle-runtime-compose` / `lifecycle-viewmodel-compose` 2.8.7, `navigation-compose` 2.8.5.
- **Compose (BOM 2024.12.01):** Compose UI, Material 3, `material-icons-extended`, `ui-tooling-preview`, plus debug `ui-tooling`. Compose UI testing uses `ui-test-junit4` and `ui-test-manifest` (debug).
- **Persistence/background:** Room 2.6.1 (`room-runtime`, `room-ktx`, KSP `room-compiler`), DataStore Preferences 1.1.1, WorkManager `work-runtime-ktx` 2.10.0, `kotlinx-coroutines-android` 1.9.0.
- **Optional account + cloud sync (Release 1–2):** Firebase BoM `33.16.0` (`firebase-auth`, `firebase-firestore`), `androidx.credentials:credentials` / `credentials-play-services-auth` `1.5.0`, `com.google.android.libraries.identity.googleid:googleid` `1.1.1`, `kotlinx-coroutines-play-services` `1.9.0`; Google Services plugin `4.4.4` declared in the root build and applied in `app/build.gradle.kts` **only when `app/google-services.json` exists**. Firestore sync also uses WorkManager 2.10.0 already present for reminders.
- **Other:** ZXing `core` 3.5.3 for locally generated QR codes.
- **Tests:** JUnit 4.13.2, `org.json` 20260814, `kotlinx-coroutines-test` 1.9.0, `androidx.room:room-testing` 2.6.1, `androidx.test.ext:junit` 1.2.1, `androidx.test.espresso:espresso-core` 3.6.1. Firestore rules tooling lives separately under `firestore-tests/` (`@firebase/rules-unit-testing` 6.0.0, `firebase-tools` 13.35.1, Node/Java; `node_modules` ignored).
- **Plugins:** Android Gradle Plugin 8.7.3, Kotlin Android/Compose plugin 2.0.21, KSP 2.0.21-1.0.28, Google Services 4.4.4 (conditional).

The repository root `package.json` pins the Firebase CLI (`firebase-tools` 13.35.1, Node 18+, Java 17-compatible) for the project-maintenance wrapper `scripts/firebase-project.mjs`; root `node_modules/` is ignored and `package-lock.json` is tracked, following the same pattern as `firestore-tests/`. See [Firebase CLI tooling](#firebase-cli-tooling) and [FIREBASE_SETUP.md](FIREBASE_SETUP.md#21-project-local-firebase-cli-automation).

Optional Firebase configuration is **not** in source control. `app/google-services.json` is ignored by `.gitignore`; without it, `BuildConfig.FIREBASE_CONFIGURED` is false and the app builds as guest-only. Fresh clones and Android CI builds are therefore guest-only; the Release workflow requires the encrypted `FIREBASE_GOOGLE_SERVICES_JSON` repository secret and writes it only to the gitignored `app/google-services.json` on the ephemeral runner for v5.7.1+ release builds. The exact Firebase Console steps, fingerprints, required generated resources (`google_app_id`, `default_web_client_id`), and verification gate are in [FIREBASE_SETUP.md](FIREBASE_SETUP.md). Never ask for or commit passwords, service-account private keys, tokens, keystores, or `google-services.json`.

Optional release signing is environment-driven via `FLEETPULSE_KEYSTORE_FILE`, `FLEETPULSE_KEYSTORE_PASSWORD`, `FLEETPULSE_KEY_ALIAS`, and `FLEETPULSE_KEY_PASSWORD`. If any is missing, the release variant is unsigned and the Release workflow publishes a clearly labelled debug development build instead of a production release; see [RELEASE_PROCESS.md](RELEASE_PROCESS.md). Never commit a keystore, password, token, or real backup.

## First checkout

```bash
git clone https://github.com/tejasmachchhar/FleetPulse.git
cd FleetPulse
export JAVA_HOME=/path/to/jdk-17
export ANDROID_HOME=/path/to/android-sdk     # platform 35 + build-tools 35.0.0
```

Create `local.properties` with your SDK path if Gradle cannot find it:

```properties
sdk.dir=/path/to/android-sdk
```

`local.properties` is ignored and must never be committed. Do not put signing passwords or tokens in it.

## Working from multiple machines

FleetPulse is maintained from the phone-hosted environment and from desktop/laptop clones. Git is the only bridge: only committed and pushed work moves between machines.

- **Machine-local files stay local.** Each clone creates its own gitignored `local.properties` (`sdk.dir` for that machine's Android SDK). `app/google-services.json`, debug/release keystores, the `FLEETPULSE_KEYSTORE_FILE` / `FLEETPULSE_KEYSTORE_PASSWORD` / `FLEETPULSE_KEY_ALIAS` / `FLEETPULSE_KEY_PASSWORD` environment variables, `.gradle/`, `.kotlin/`, `build/`, `.opencode/`, `~/.gradle/gradle.properties`, and the phone-only `/usr/local/bin/adb-auto` helper are per-machine and do not sync.
- **Toolchain on the PC:** follow [Toolchain](#toolchain) (JDK 17, Android SDK platform 35, build-tools 35.0.0). On Windows use `.\gradlew.bat` from PowerShell/cmd or `./gradlew` from Git Bash/WSL; `scripts/verify.sh` needs a POSIX shell. On an arm64 Linux PC add the AAPT2 override from [arm64 Linux hosts](#arm64-linux-hosts).
- **Debug signing parity.** `adb install -r` over the phone's existing debug APK only works when both machines sign with the same debug key. To install a PC-built debug APK on the phone without uninstalling (which deletes app data), copy the phone's `~/.android/debug.keystore` to the PC's `~/.android/debug.keystore` (`chmod 600` on Linux/macOS) before building. Otherwise test PC builds on an emulator or second device, or register the PC debug certificate's SHA-1/SHA-256 in Firebase and expect a signature mismatch on the phone. Never uninstall or clear the phone app without explicit user confirmation and a backup.
- **Firebase config is per machine.** If the PC should build configured (Google sign-in/sync) builds, download `google-services.json` for `fleetpulse-b9735` / `com.fleetpulse.app` into the PC's gitignored `app/google-services.json` (or transfer it securely from the phone — never via Git or a chat). Release signing on a PC additionally needs the release keystore and the four `FLEETPULSE_*` environment variables; without them the release variant is unsigned (see [RELEASE_PROCESS.md](RELEASE_PROCESS.md)).
- **Firebase CLI automation is per machine too.** Root `npm install --no-audit --no-fund` installs the pinned `firebase-tools` 13.35.1; `npm run firebase:login` stores the project owner's credentials in the Firebase CLI's own per-user config (never in Git). Use `npm run firebase:fingerprints:local` offline, then `npm run firebase:fingerprints:add -- --dry-run`, `npm run firebase:fingerprints:add`, and `npm run firebase:config:refresh` (or combine the last two with `-- --refresh-config`) to register this PC's debug/release certificates and refresh its local `app/google-services.json`. `npm run firebase:status` summarises CLI/project/app/auth/keystore state without printing secrets; see [Firebase CLI tooling](#firebase-cli-tooling).
- **Device tooling from a PC:** `scripts/android-test.mjs` (Node 18+, already needed for `firestore-tests`) picks the test target automatically: a connected, authorized **physical device first** (so the laptop does not spend memory on an emulator), then an already-running emulator, and finally a fresh local AVD boot. A desktop/laptop needs JDK 17 (`JAVA_HOME`, or a JDK 17 found under `~/jdks`, `~/.jdks`, or the standard vendor folders), Android SDK platform 35 + build-tools 35.0.0 + platform-tools + emulator + at least one AVD/image, and Node. On the phone-hosted environment run `/usr/local/bin/adb-auto` first, as always; the script then uses the loopback device when connected (or the on-device emulator only if no device is attached). Install/runs never uninstall the app.
- **ADB from a desktop/laptop.** `127.0.0.1:5555` and `/usr/local/bin/adb-auto` belong to the phone-hosted environment only; they do not work on a PC. Use USB debugging, Wireless Debugging (`adb pair <ip>:<port>` then `adb connect <ip>:<port>`), or an emulator, and select the serial from `adb devices -l` with `ANDROID_SERIAL` (PowerShell: `$env:ANDROID_SERIAL = "<serial>"`), or let `node scripts/android-test.mjs target` choose and boot it (see [Manual device testing](#manual-device-testing)). See [AGENTS.md](../AGENTS.md) and [VERIFICATION.md](VERIFICATION.md#device-and-manual-testing).
- **Git sync discipline.** Before starting on either machine run `git fetch`, inspect `git status --short`, the log, and [AGENT_TASK_LEDGER.md](development/AGENT_TASK_LEDGER.md), then pull. When done, stage explicit files, update the ledger and affected docs, commit, and push only when the user authorizes it (agents never push on their own). Do not work the same branch/files on both machines at once; put half-finished work that must move on a pushed feature branch. Uncommitted work and unpushed ledger entries on one machine are invisible to the other. Never keep the clone in a cloud-synced folder (OneDrive/Dropbox/Drive) and never force-push. Release tags are pushed only by one authorized action; CI owns release secrets.

## Build and verify

### CI-first workflow (phone-light)

GitHub Actions (`Android CI`, `.github/workflows/android-ci.yml`) is the
primary place to run the resource-intensive Android verification: vehicle
reference validation, JVM unit tests, Android lint and the debug APK build.
It runs on pushes to `main`, pull requests targeting `main`, and manual
`workflow_dispatch`, using a fresh Ubuntu runner with JDK 17, Android SDK 35,
Gradle dependency/build caching, and runner-appropriate memory settings.

Default development loop:

1. Make the change and run lightweight local checks (formatting, `bash -n`,
   Python syntax, reference scripts when editing data, targeted quick tests).
2. Push the branch or open a pull request (push only when authorized) and let
   Android CI run. The run page shows a concise test/lint summary and failure
   next steps; reports and the debug APK are separate workflow artifacts
   retained for 7 days.
3. Download the CI debug APK when you need a device build, or run separate
   device/emulator checks. A CI debug APK is guest-only and debug-signed by
   the ephemeral runner, so `adb install -r` can hit a signature mismatch over
   a locally signed debug install. Never uninstall or clear app data without
   explicit confirmation and a backup; see
   [Download a CI debug APK and install it](#download-a-ci-debug-apk-and-install-it).

**Phone-light policy:** on the phone-hosted POCO F5 environment, routinely
avoid local `./scripts/verify.sh`, `./gradlew :app:testDebugUnitTest`,
`./gradlew :app:lintDebug`, `./gradlew :app:assembleDebug`, full compilation,
and simultaneous Gradle builds. They compete for the phone's memory and CPU
and are no longer the default verification gate. Local Gradle builds remain
supported for offline work, CI-unavailable troubleshooting, release/signing
checks, desktop clones, and explicit user requests. Never start a local build
and CI verification at the same time on this phone.

The committed `gradle.properties` stays tuned for the phone (1536 MB Gradle
heap, 1024 MB Kotlin daemon, at most 2 workers). Android CI passes its own
runner settings to `./scripts/verify.sh` as argument overrides
(`-Xmx4g`, `-Xmx3g`, `--max-workers=2`, `--build-cache`) instead of raising
committed defaults. Do not increase project defaults just to speed up one
local run.

### Local commands (offline / troubleshooting)

```bash
# Same verification tasks as standard Android CI (local fallback)
./scripts/verify.sh

# Forward extra Gradle arguments (CI uses this for runner memory/worker limits)
./scripts/verify.sh --max-workers=2 --build-cache

# Or run the individual Gradle tasks when troubleshooting
./gradlew :app:testDebugUnitTest
./gradlew :app:lintDebug
./gradlew :app:assembleDebug

# Install the debug APK on a connected device/emulator (requires adb)
./gradlew :app:installDebug

# Instrumented Room migration tests (requires a device or emulator)
./gradlew :app:connectedDebugAndroidTest
./gradlew :app:connectedDebugAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.class=com.fleetpulse.app.data.db.MigrationTest

# Automatic target selection (physical device first, else boot the local emulator)
node scripts/android-test.mjs target
node scripts/android-test.mjs smoke --screenshot .opencode/screenshots/latest.png
node scripts/android-test.mjs migration --emulator

# Firestore Security Rules tests against the local emulator (no credentials)
cd firestore-tests && npm install --no-audit --no-fund && npm test

# Project-local Firebase CLI tooling (root package.json; firebase-tools 13.35.1)
npm install --no-audit --no-fund          # once per checkout; root node_modules/ ignored
npm run firebase:status                   # CLI/project/app/auth/config summary
npm run firebase:fingerprints:local       # compute local SHA-1/SHA-256 without signing in
npm run firebase:login                    # interactive project-owner sign-in (once per PC)
npm run firebase:fingerprints             # compare local certificates with registered hashes
npm run firebase:fingerprints:add -- --dry-run   # preview missing hashes (no API calls)
npm run firebase:fingerprints:add         # add missing hashes (idempotent)
npm run firebase:config:refresh           # refresh gitignored app/google-services.json
npm run firebase:rules:deploy             # deploy firestore.rules + firestore.indexes.json
npm run firebase:rules:test               # same as cd firestore-tests && npm test

# Validate the vehicle reference dataset and its bundled mirror
python3 vehicle-reference/scripts/validate_database.py
python3 app/src/main/assets/vehicle-reference/scripts/validate_database.py
diff -r vehicle-reference app/src/main/assets/vehicle-reference
```

`./scripts/verify.sh` runs `./gradlew --no-daemon :app:testDebugUnitTest :app:lintDebug :app:assembleDebug` and forwards any extra arguments to Gradle. Android CI additionally runs `./scripts/check-reference-assets.sh` (both `validate_database.py` copies plus recursive asset parity), passes runner-appropriate memory/worker overrides, and uploads reports and the debug APK. See [VERIFICATION.md](VERIFICATION.md#build-ci-and-release-validation) for workflow details, failure interpretation and manual extended checks.

Reports and artifacts:

- Tests: `app/build/reports/tests/testDebugUnitTest/index.html` and XML under `app/build/test-results/testDebugUnitTest/`
- Lint: `app/build/reports/lint-results-debug.html` / `.xml` / `.txt`
- Debug APK: `app/build/outputs/apk/debug/app-debug.apk`
- Instrumented test results: `app/build/reports/androidTests/connected/`
- Android CI artifacts (7-day retention): `fleetpulse-debug-apk-<run-id>-<sha>` and `fleetpulse-test-lint-reports-<run-id>-<sha>`

Do not commit `build/`, `dist/`, APKs, AABs, databases, exported backups, CSVs, or keystores. They are ignored by `.gitignore`. `app/schemas/` **is** tracked source.

### Download a CI debug APK and install it

Standard Android CI uploads the debug APK only when verification succeeds.
List runs and inspect artifact names with `gh`, or use the workflow run page in
GitHub:

```bash
gh run list --workflow android-ci.yml --limit 5
gh run view <run-id>

gh run download <run-id> \
  --name fleetpulse-debug-apk-<run-id>-<full-commit-sha> \
  --dir /tmp/fleetpulse-ci-apk

# Select the target serial first (phone-hosted: 127.0.0.1:5555 after adb-auto)
adb -s "$ANDROID_SERIAL" install -r /tmp/fleetpulse-ci-apk/app-debug.apk
```

The CI artifact is guest-only (no Firebase configuration) and signed with the
runner's debug key. `install -r` works when the installed package has the same
signing key or no package is present; otherwise it fails with a signature
mismatch. Test on an emulator/second device, copy the matching debug keystore
when building locally, or ask the user before any uninstall/data clear. If the
artifact has expired, trigger Android CI manually with
`gh workflow run android-ci.yml --ref main` and download the new run.

### arm64 Linux hosts

The x86_64 AAPT2 binary bundled with AGP cannot run natively on arm64. On an arm64 host, point Gradle at a local wrapper from a machine-specific Gradle property outside the repository:

```properties
# ~/.gradle/gradle.properties
android.aapt2FromMavenOverride=/path/to/aapt2-wrapper
```

The wrapper must execute an amd64 AAPT2 with an amd64 sysroot through `qemu-x86_64-static` or an equivalent setup. Never add this override to the project `gradle.properties`; it is not portable.

### Memory-constrained hosts

`gradle.properties` is deliberately conservative:

```properties
org.gradle.jvmargs=-Xmx1536m -Dfile.encoding=UTF-8
kotlin.daemon.jvmargs=-Xmx1024m
org.gradle.parallel=false
org.gradle.workers.max=2
org.gradle.caching=true
```

On a normal desktop, you can raise `-Xmx` and `org.gradle.workers.max` in your user-level `~/.gradle/gradle.properties`. Do not commit machine-specific memory tuning unless it is a deliberate project-wide change.

## Architecture and module structure

FleetPulse is a single-activity Android app using Jetpack Compose, a single `AndroidViewModel`, and pure Kotlin calculation modules. The full design and data flow are in [ARCHITECTURE.md](ARCHITECTURE.md); the source map below is the practical entry point.

```text
.
├── app/
│   ├── build.gradle.kts                 Versions, signing config, dependencies, schema export (v11)
│   ├── schemas/                         Exported Room schemas 1.json … 11.json (tracked)
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml      Launcher activity, INTERNET + POST_NOTIFICATIONS, allowBackup=false
│       │   ├── assets/vehicle-reference/ Mirrored copy of root vehicle-reference/ (synced at build)
│       │   └── java/com/fleetpulse/app/
│       │       ├── MainActivity.kt      Compose shell, navigation, FAB / speed-dial, onboarding gate
│       │       ├── FleetPulseApp.kt     Room + DataStore + WorkManager bootstrap; conditional Firebase/auth wiring
│       │       ├── auth/                Optional AuthRepository, Firebase/Credential Manager gateway, config detection, link stores
│       │       ├── data/
│       │       │   ├── cloud/           CloudDataCleaner + FirestoreSyncGateway implementation
│       │       │   ├── sync/            Sync metadata/mapper/engine/manager/worker/visibility/restore planner
│       │       │   ├── db/              Entities, SyncRecord, DAOs, FleetDatabase, non-destructive migrations
│       │       │   ├── repo/            FleetRepository flows/restore, catalogue search, reference refresh
│       │       │   ├── backup/          BackupManager JSON build/parse + CSV exports
│       │       │   ├── prefs/           AppPreferences (DataStore)
│       │       │   └── update/          Update manifest/checks, throttling/cache, worker, resumable APK download and installer hand-off
│       │       ├── domain/              Pure Kotlin calculation/import/validation logic
│       │       ├── notifications/       ReminderWorker, channel setup, Done action
│       │       ├── support/             SupportConfig links, diagnostics, redaction, intents
│       │       └── ui/                  MainViewModel, sharing dialogs/models, update components, components, theme, screens (incl. AccountScreen, SharingDialogs)
│       ├── test/                        55 JVM test files in Milestone 8 working tree (551 tests; 53 files / 541 in FleetPulse 5.14.0; 52 files / 531 tests in v5.13.0; 51 files / 510 tests in v5.12.0; 50 files / 498 tests in v5.11.0; 456 / 47 at Milestone 3 alone; 45 files / 448 tests in v5.10.0 release; 443 in v5.9.0; 425 at v5.8.0; 417 at v5.7.2 release; 408 at v5.7.1 release)
│       └── androidTest/                 MigrationTest (10 instrumented Room tests in Milestone 8; 9/9 previously passed on emulator-5554 on 2026-12-30; new v14→v15 compiles, connected run pending)
├── docs/                                Architecture, formulas, schema, verification, cloud-sync guides
├── firebase.json, firestore.rules, firestore.indexes.json   Firestore rules/indexes for Release 2–3 sync + sharing
├── firestore-tests/                     Local-emulator Security Rules tests (26 tests; 26/26 passed on 2026-12-30; not deployed)
├── package.json, package-lock.json      Root Firebase CLI tooling (firebase-tools 13.35.1; node_modules ignored)
├── vehicle-reference/                   Source of truth for the bundled catalogue
├── scripts/                             verify.sh, check-reference-assets.sh, ci-summary.py, capture-screenshots.sh, release-notes.sh, android-test.mjs, firebase-project.mjs
├── .github/workflows/                   Android CI, manual Android Extended CI, tagged Release and Pages workflows
└── reference/FleetPulse-v4.html         Legacy single-file prototype; not built or shipped
```

### Layer responsibilities

| Layer / module | Responsibility |
|---|---|
| `ui/MainActivity.kt` | Single activity, edge-to-edge Compose shell, bottom navigation, Quick Entry speed dial, onboarding gate, single wizard host where applicable |
| `ui/MainViewModel.kt` | Combines repository flows into `UiSnapshot` (`EngineState` + `EvalResult` + filter); owns full-dataset validation, import previews and one-shot messages |
| `ui/screens/`, `ui/components/`, `ui/theme/` | Immutable-state screens, shared cards/fields/charts, `ScrollableDialog`/`KeyboardAwareFormDialog` and `Tooltips.kt` long-press helpers, Material 3 theme with system light/dark status palettes; sharing dialogs/badges/attribution on vehicle/usage/maintenance screens; screens never open the database directly |
| `domain/` | Pure Kotlin (no Android imports): `CalcEngine`, `PetrolPricing`, `NumberText`, `TripEstimator`, `BatteryHealth`, `ReserveMileage`, `EfficiencyAlert`, `NextEventPrediction`, `ServiceSchedule`, `MaintenanceReminderPlanner`, `ReferenceSpecs`, `ReferenceRelink`, `VehicleConfigImport`, `UsageImport`, `VehicleDisplayIdentity`, `BatterySoc`, `VehicleSpecs`, `EntryDefaults`, `OwnershipCost`, `RangeRecommendation`, `HistoryAnalyticsEngine`, `SampleData`, `VerificationSuite` |
| `data/db/` | Room entities/DAOs, `SyncRecord` metadata entity (`sharedVehicleId` v10), sharing mirror entities/DAOs (`shared_vehicles` keyed by vehicle + member UID in v11, `shared_members`, `shared_invitations`, `shared_sync_cursors`), `FleetDatabase`; migrations `MIGRATION_1_2` … `MIGRATION_11_12` |
| `data/repo/` | `FleetRepository` reactive state, transactional restore, sample-data load/remove; `VehicleCatalogSearch`; `VehicleReferenceRepository` |
| `data/backup/` | `BackupManager` JSON backup build/parse, legacy import, null-semantics preservation, CSV export text |
| `data/prefs/` | `AppPreferences` DataStore keys (theme, onboarding/chip state, filters, notifications, last entry/vehicle, notified reminders, update dismissal key, and Milestone 7 local-only History analytics range/vehicle/session visibility/visible metadata); optional account-link keys (`linked_account_uid`, `local_dataset_id`) are written by `auth/AccountLinkStore.kt` |
| `auth/` | `AuthRepository` boundary, Firebase/Credential Manager implementation, config detection, account-link/local-dataset stores, user-safe auth labels/errors |
| `data/cloud/` | `CloudDataCleaner` boundary called before Firebase user deletion; `NoCloudDataCleaner` for unconfigured builds and `FirestoreCloudDataCleaner` for real batched `/users/{uid}` cleanup; `FirestoreSyncGateway` Firestore implementation |
| `data/sync/` | Release 2 sync: stable IDs/payload mapping/hash/merge, pull/push engine, per-account session manager, Room write hook/local store, visibility filtering, WorkManager worker/scheduler, restore planner, DataStore sync settings. Release 3 sharing: canonical `/sharedVehicles/{vehicleId}` routing, targeted shared listeners, invitations/roles/attribution/audit, atomic ownership transfer, owner-confirmed stop sharing, removed-member revocation handling (`SharingManager`, `SharingStore`, `SharingModels`, `SharingEntities`) |
| `data/update/` | `AppVersion`, `ReleaseInfo`/`UpdateApkInfo`, `UpdateMetadataParser`, `UpdateManifestParser` (schema v1, `versionCode` authority), manifest-aware throttled `AppUpdateRepository`, `UpdateCheckWorker`/`UpdateCheckScheduler` (unique 24h network-constrained work sharing cache), `UpdateApkDownloader`/`UpdateDownloadState` + `UrlConnectionUpdateDownloadClient` (resumable private APK download, verification/cleanup), `UpdatePresentation.kt`, `AndroidUpdatePlatform.kt` (`AndroidApkInspector`, `UpdateInstallLauncher` system-installer hand-off) |
| `notifications/` | `ReminderWorker`: daily local WorkManager maintenance check, signature dedupe, notification actions |
| `support/` | `SupportConfig` central verified links/UPI/email, report/email builders, diagnostics logger/redactor, permission-free intents |

### Data flow and storage facts

- Room is the source of truth; DAO `Flow`s combine into `FleetRepository.state`, `MainViewModel` evaluates it with `CalcEngine.evaluate`, and screens render the resulting snapshot. Writes return to Room and re-render only from the next emission.
- Backups are previewed before any write; confirmed restore is a full replacement of entity, sync-metadata and sharing-mirror tables in one `withTransaction` (current non-backup vehicles/usage disappear; dropped owned rows become cloud tombstones). Missing/null nullable fields restore as `null` (never `0.0`); see the null-semantics contract in [DATABASE_SCHEMA.md](DATABASE_SCHEMA.md) and decision D-004 in [development/DECISION_LOG.md](development/DECISION_LOG.md). Legacy v8 shared rows get read-only `UNVERIFIED` membership placeholders and are verified/reconciled by the post-restore shared sync; restore is blocked while active, revoked or restored-unverified sharing exists.
- **Storage (Milestone 8 working tree schema v15 / backup v9; FleetPulse 5.14.0 / v5.13.0 schema v14; v5.12.0 schema v13; v5.11.0 shipped schema v12):** Room schema **v14** with 14 entities (`vehicles`, `usage_entries`, `maintenance_entries`, `maintenance_schedules`, `price_history`, `calibration_points`, `reserve_events`, `app_settings`, `app_meta`, `sync_records` with nullable `sharedVehicleId`, plus sharing mirrors `shared_vehicles` keyed by `(vehicleSyncId, memberUid)`, `shared_members`, `shared_invitations`, `shared_sync_cursors`); v12 adds nullable/defaulted vehicle full-charge-observation/calibration metadata columns, v13 (`MIGRATION_12_13`) adds additive `app_settings.reservePercent REAL NOT NULL DEFAULT 15.0`, and v14 (`MIGRATION_13_14`, v5.13.0) adds additive vehicle ownership/subscription/petrol-comparison columns and settings solar columns. Milestone 8 adds schema **v15** (`MIGRATION_14_15`) with additive generation columns (`currentBatteryGeneration`/`batteryGeneration`, default 1) and `battery_replacements`; backup JSON **v9** adds optional replacements/generation fields and still reads versions 1–9 plus legacy v4 web-state, with v1–v8 legacy defaults (optional `syncRecords.sharedVehicleId`, optional vehicle metadata, optional `settings.reservePercent` defaulting to 15%, and Milestone 6 optional ownership/petrol/solar fields defaulting to conventional/null/disabled). v5.14.0 (Milestone 7) adds no schema/backup/sync changes; History analytics display preferences live only in local DataStore. **FleetPulse v5.11.0** shipped schema **v12** and backup **v8**. The earlier **v5.6.0** release shipped schema **v7** and backup **v6** (254 JVM tests across 26 files); v5.7.0 added reference-driven service schedules, vehicle configuration import, pinned More bars, setup-chip dismissal, Quick Entry speed dial, the optional-account/Firebase foundation, personal cloud sync, and multi-user sharing. v5.7.1 was a configured-release patch rebuild with the same storage and app behavior; v5.7.2 is a patch release on v5.7.1/v5.7.0 with the same storage and app behavior plus the 2026-12-26 sync/archive/restore fixes; v5.8.0 added usage-import selection/provenance and canonical display references; v5.9.0 added ageing-aware Full Charge observations and optional confirmed adaptive calibration; v5.10.0 redesigned break-even into actual-use payback in days; v5.11.0 added UI/usability polish and manifest-driven updates; v5.12.0 added range/reserve recommendations; v5.13.0 (Milestone 6) adds advanced ownership/BaaS/petrol/solar cost estimates with schema v14 and optional backup/sync fields.
- Optional account metadata lives in DataStore (`linked_account_uid`, generated `local_dataset_id`) via `auth/AccountLinkStore.kt`; sync settings/cursors are also per-UID in DataStore. Room v9 adds `sync_records`; v10 adds `sharedVehicleId` and the four sharing mirror tables; v11 keys `shared_vehicles` by `(vehicleSyncId, memberUid)` for same-device multi-account isolation; v12 adds additive vehicle full-charge/calibration metadata; local entity primary keys/relationships stay stable. Sign-in/out never deletes local rows. Sync uploads selected user records only when configured, signed in, sync enabled, and the initial local/cloud decision is resolved; see [CLOUD_SYNC.md](CLOUD_SYNC.md). Release 3 shared vehicles use canonical `/sharedVehicles/{vehicleId}` roots and rules-only permissions/invitations/roles/audit; private tariffs/settings are never shared; see [SHARING.md](SHARING.md).
- Network use is deliberately narrow and optional: vehicle-reference HTTPS GETs from `raw.githubusercontent.com`; latest-stable-release metadata from `api.github.com`, its validated `update-manifest.json` release asset, and (only on explicit **Download & install**) the validated official release APK from `github.com/tejasmachchhar/FleetPulse/releases`; optional Google sign-in through Credential Manager/Firebase Authentication; optional personal Firestore sync when Firebase is configured (locally via `app/google-services.json` or in v5.7.1+ release builds via the CI secret), the user signs in, and sync is enabled; and optional shared-vehicle Firestore reads/writes for vehicles explicitly shared with the signed-in account. Guest/unconfigured builds never touch Firestore. The GitHub requests are anonymous/offline-safe and never carry user data. `PRIVACY.md` and `AndroidManifest.xml` must stay aligned.
- Update handling is manifest-driven and fail-closed: `ReleaseInfo` carries manifest `versionCode`/APK data/`mandatory`; `versionCode` is authoritative (equal/lower is up to date); releases without a manifest keep release-page-only behavior. The unique periodic worker `UpdateCheckScheduler.WORK_NAME = "fleetpulse-update-check"` runs every 24 hours with a 6-hour initial delay, `NetworkType.CONNECTED`, and `ExistingPeriodicWorkPolicy.KEEP`, sharing the DataStore cache/throttle with startup/resume checks; manual checks bypass the throttle. `UpdateApkDownloader` stores files only in `filesDir/updates`, resumes `.part` files with validated HTTP Range (`200` restarts, `206` must match `Content-Range`), verifies size/SHA-256/package/versionCode/minSdk and exact installed signer SHA-256 set, deletes rejected files, and cleans obsolete files only in that folder. `REQUEST_INSTALL_PACKAGES`, the installer `<queries>` intent, and FileProvider `files-path updates/` support opening Android's system package installer via `ACTION_VIEW`; there is no `PackageInstaller`/silent-install path, and Android's confirmation and unknown-apps permission always apply.
- WorkManager runs the daily reminder worker, the unique daily update-check worker, plus optional network-constrained sync recovery/one-time jobs. There is no FleetPulse backend, Cloud Functions, analytics, or automatic crash upload. Firestore is used only through `data/sync`/`data/cloud` behind `CloudSyncGateway`; rules/indexes live in `firestore.rules` and `firestore.indexes.json` with 26 emulator tests in `firestore-tests/`. Deployed rules/indexes on the configured local test project `fleetpulse-b9735` remain the 2026-12-28 baseline (ruleset `1713642f-abcd-4504-a3c2-c5a199d4feb0`, 39,713 bytes); local v5.13.0 rules/tests **26/26 pass** on 2026-12-30, including reserve and ownership/petrol/solar validation, but were not deployed in the v5.13.0 or v5.14.0 release passes (v5.14.0 makes no rules change). Unset Milestone 6 nullable sync fields are omitted from encoded payloads so full vehicle payload create/archive updates stay under Firestore's 1,000-expression limit via helper functions, `p.get(field, null)` reads and exact envelope `size() == 14`. See [FIREBASE_SETUP.md](FIREBASE_SETUP.md), [CLOUD_SYNC.md](CLOUD_SYNC.md), and [SHARING.md](SHARING.md).

## Code style and conventions

- Kotlin official style, 4-space indentation, trailing commas where the surrounding code uses them.
- Keep Compose functions small and stateless where practical. Pass data and callbacks down; do not open the database in a screen.
- Use Material 3 theme colours and existing components. Avoid hard-coded colours except the defined vehicle palette. Semantic/status colours live in `FleetTheme.statusColors` (`Theme.kt`), which switches with the effective light/dark theme; dialog content belongs in `ScrollableDialog` (or `KeyboardAwareFormDialog` for forms), and unfamiliar terms/icons use `FleetTooltip`/`HelpTooltipIcon` from `ui/components/Tooltips.kt`.
- Keep user-facing strings explicit and honest. If a value is unavailable, show `—` or a labelled unavailable state, not `0`. State the basis (Verified, Provisional, Measured, Estimated, Actual, Rated) whenever it affects a number.
- Keep update trust fail-closed: never auto-download or silently install an APK; download only on explicit tap from a validated manifest URL, verify size/SHA-256/package/version/minSdk/exact installed signer before any installer hand-off, keep files in app-private `filesDir/updates`, and leave legacy release-page-only behavior when a manifest is absent.
- Preserve the pure-Kotlin boundary of `domain/`: it must not import Android classes. New formulas/rules belong there with tests.
- Do not add network calls beyond the documented optional uses (anonymous vehicle-reference/release checks on GitHub, optional Google sign-in, optional personal Firestore sync when configured/signed-in/enabled, and optional Firestore reads/writes for explicitly shared vehicles with the signed-in account), and never add analytics, ads, crash-reporting SDKs, or payment verification SDKs/backends. Do not add automatic diagnostic upload; reports stay previewed and consent-gated. Keep Firestore access behind `CloudSyncGateway`/`SyncEngine`; never touch Firestore from screens or from guest/unconfigured paths. Keep sharing authorization server-enforced in `firestore.rules`, never only in UI/ViewModel guards, and never share account-level tariffs/settings unless the sharing schema is deliberately versioned.
- Keep optional account wiring behind `auth/AuthRepository` and sync behind `SyncManager`/`CloudSyncGateway`; screens call `MainViewModel` actions and never Firebase/Firestore directly. Never log or store ID tokens; use user-safe `AuthPresentation` messages. Never fabricate or commit `app/google-services.json`; it is ignored by `.gitignore`, supplied locally for development builds, and injected from the encrypted `FIREBASE_GOOGLE_SERVICES_JSON` Actions secret only on the ephemeral Release runner (see [FIREBASE_SETUP.md](FIREBASE_SETUP.md)). Local saves must stay immediate/offline and never wait on sync.
- Keep external destinations and verified values in `support/SupportConfig.kt`; never scatter unverified URLs, UPI IDs, email addresses, or payment links through screens. Optional values stay `null` and the UI hides them. `SUPPORT_EMAIL` is the verified public support mailbox.
- Do not add a dependency for something the standard library or existing Compose/Room APIs can do.
- Add KDoc for non-obvious formulas and state-machine transitions. Update the affected docs listed in [development/DOCUMENTATION_MAP.md](development/DOCUMENTATION_MAP.md) when behaviour changes.

## Testing

The JVM suite is the main safety net:

```bash
./gradlew :app:testDebugUnitTest
```

Milestone 8 working tree has **551 tests in 55 files** (verified 2026-12-31): adds `BatteryGenerationTest` 4 and `BackupV9BatteryTest` 4 plus mapper/sharing/sync updates. FleetPulse 5.14.0 has **541 tests in 53 files** (verified 2026-12-31): adds `HistoryAnalyticsTest` 10 for EV/ICE history analytics, consumption allocation from closed verified intervals, partial-charge equivalent cycles/open intervals, incomplete/missing data, session filtering and local preference encoding. FleetPulse 5.13.0 has **531 tests in 52 files** (verified 2026-12-30): adds `OwnershipCostTest` 19, expands `BackupManagerTest` 21→22 for ownership/solar round-trip and legacy defaults, and extends `SyncEntityMapperTest` 6→7 for ownership/solar round-trip/legacy/invalid fallback plus omitted unset nullable payload fields. FleetPulse v5.12.0 has **510 tests in 51 files** (verified 2026-12-29): adds `RangeRecommendationTest` 11, expands `BackupManagerTest` 20→21 for reserve default/roundtrip, and extends `SyncEntityMapperTest` reserve encode/decode/legacy coverage. FleetPulse v5.11.0 has **498 tests in 50 files** (release verified 2026-12-29): Milestone 4 added `UpdateManifestParserTest` 12, `AppUpdateManifestRepositoryTest` 8, `UpdateApkDownloaderTest` 19 and expanded `UpdateMetadataParserTest` 11→14; Milestone 3 added `WizardStepNavigationTest` 9 with reference-bar helpers, `TripVehicleChipsTest` 4, `ThemeStatusColorsTest` 2 (Milestone 3 alone had 456 tests in 47 files). v5.10.0 has **448 tests in 45 files** (release verified 2026-12-28; `BreakEvenTest` 14, on top of v5.9.0's 443/45 including `AdaptiveCalibrationTest` 16). v5.9.0 had **443 tests in 45 files** (verified 2026-12-28; added `AdaptiveCalibrationTest`, one `BackupV8SyncTest`, one `SyncEntityMapperTest`). The v5.8.0 minor release has **425 tests in 44 files** (verified 2026-12-27); the v5.7.2 release has **417 tests in 43 files** (verified 2026-12-26 for the sync/archive/restore fixes); published v5.7.1 had **408 tests in 43 files** (verified 2026-12-24 for the Release 3/v5.7.0 work, re-run for v5.7.1 release prep 2026-12-25); the Release 2 baseline had 384 in 42 files, the Release 1 baseline 346 in 36, v5.6.0 had 254 in 26 files, 5.5.0 had 200, and v5.4.0 had 141. The full per-suite inventory and verification levels are maintained in [VERIFICATION.md](VERIFICATION.md#jvm-unit-test-inventory); file paths are indexed in [CODEBASE_INDEX.md](CODEBASE_INDEX.md#7-test-file-index).

Test areas:

- **Calculation and domain:** `CalcEngineTest` (workbook parity, full-to-full state machine, eligibility, battery wear, maintenance, tariffs, calibration, periods), `AdaptiveCalibrationTest` (16: ageing-aware full-charge observation, suggestion/confirmation/conflict, history/ERROR/metered/Ride-only invariants), `RangeRecommendationTest` (11: shared reserve math, EV/ICE range inputs, health once, unavailable states, no double subtraction, cross-module consistency, TripEstimator reserve/health), `OwnershipCostTest` (19: conventional/BaaS payback and savings, subscription frequency/duration/deposit, replacement responsibility/share, missing-input labels, default period, editable recalculation, solar split/zero direct payment/all-solar guard), `HistoryAnalyticsTest` (10: Milestone 7 EV/ICE analytics, allocation, cycles, incomplete/missing data, local preferences), `BreakEvenTest`, `TripEstimatorTest`, `BatterySocTest`, `RideOnlyExclusionTest`, `Chunk2InsightsTest` (SoH, reserve mileage, low-efficiency hint, next-event reliability, break-even), `VehicleSpecsTest`, `TariffCoverageTest`, `TariffPrefillTest`, `EntryDefaultsTest`, `ServiceScheduleTest`, `ReminderPlannerTest`, `ReferenceSpecsTest`, `ReferenceRelinkTest`, `VehicleConfigImportTest`, `UsageImportTest`, `VehicleDisplayIdentityTest`, `PetrolPricingTest`, `NumberTextTest`, `VerificationSuiteTest`.
- **Backup/storage/sync/share:** `BackupManagerTest` (22), `BackupV7Test`, `BackupV8SyncTest` (5), `MaintenanceCategoryTest`, `SyncEntityMapperTest` (7), `SyncEngineTest`, `SyncManagerTest` (11), `SyncRestorePlannerTest` (8), `SyncVisibilityTest` (2) (cloud/local test doubles; see [CLOUD_SYNC.md](CLOUD_SYNC.md) §11), plus `SharingTest` (28 tests for sharing/invitations/roles/attribution/revocation/transfer/stop/offline, same-device multi-account isolation, restored shared placeholder reconciliation, guest/cloud adoption, and shared-calibration/metadata owner-only writes; see [SHARING.md](SHARING.md) §10).
- **Reference/update/support/UI logic:** `VehicleCatalogSearchTest`, `VehicleReferenceRepositoryTest`, `AppVersionTest` (7), `UpdateMetadataParserTest` (14: stable metadata, URL/asset allow-lists, legacy release path), `UpdateManifestParserTest` (12: schema/tag/package/URL/size/checksum/mandatory/version-code authority), `AppUpdateRepositoryTest` (12: states/throttle/cache), `AppUpdateManifestRepositoryTest` (8: manifest fetch/evaluation/cache/failures/legacy fallback), `UpdateApkDownloaderTest` (19: resumable download, verification failures/deletion, cleanup, percent/range/hash/notes/dismiss helpers with test doubles), `FeedbackSupportTest`, `CalibrationImportTest`, `CalibrationTemplatesTest`, `AiCalibrationPromptTest`, `DashboardPresentationTest`, `WizardStepNavigationTest` (9: step reachability + reference-bar items), `TripVehicleChipsTest` (4: selected-chip index, overflow summary), `ThemeStatusColorsTest` (2: light/dark status palettes), `QuickEntryDialTest`.
- **Optional account (Release 1, test doubles):** `AuthFoundationTest` (config gating, guest-only fallback, presentation labels/errors) and `FirebaseAuthRepositoryTest` (Google sign-in success/cancel/missing account/network/invalid/expired/config failures, existing-session reuse, concurrent duplicate prevention, sign-out/local-data preservation, account deletion fresh verification and cloud-cleanup-before-user-delete ordering). Real Google sign-in was verified on configured local workspace builds (debug 2026-12-24, release-signed 2026-12-25, `fleetpulse-b9735`); configured account deletion and two-device flows remain unverified.

Instrumented tests live in `app/src/androidTest/` and currently contain `data/db/MigrationTest.kt` (10 tests in the Milestone 8 tree: the first nine passed 9/9 on `emulator-5554` on 2026-12-30, and the tenth adds Milestone 8 v14→v15 (compiled, connected run pending); previously 9 tests: v7→v8, v6→v8, v8→v9 sync metadata, v7→v9 chain, v9→v10 sharing metadata, v10→v11 per-account shared membership, v11→v12 vehicle metadata defaults, v5.12.0 v12→v13 `reservePercent` default, and v5.13.0 Milestone 6 v13→v14 ownership/petrol/solar defaults, validated against exported schema JSON; **9/9 passed** on `emulator-5554` on 2026-12-30). Run them with:

```bash
./gradlew :app:connectedDebugAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.class=com.fleetpulse.app.data.db.MigrationTest
```

They require a connected device or emulator and are not part of `scripts/verify.sh` or standard Android CI. The manual-only `Android Extended CI` workflow (`.github/workflows/android-extended.yml`) can run `MigrationTest` on an API 35 emulator and the Firestore rules suite on the local Firestore emulator; it never replaces physical-device smoke/acceptance checks. Firestore rules tests also run locally (`cd firestore-tests && npm install --no-audit --no-fund && npm test`; `firebase-tools` 13.35.1 works with Java 17 and Node 24 for the pinned rules library). See [VERIFICATION.md](VERIFICATION.md) for what has actually been run and what remains device-only.

When fixing a calculation bug, add a failing test first that uses a minimal synthetic state. Do not use real vehicle records in tests; the bundled reference indexes are seed data and are fine for search tests.

When changing a feedback report or email draft, update `FeedbackSupportTest` and verify the preview still contains no vehicle/transaction fields. Do not embed a real GitHub token, UPI PIN, SMTP password, or keystore in the app. The support address is public; external actions remain intents only.

When changing backup JSON, test both:

1. a round-trip of the current format version; and
2. a legacy payload without the new field.

## Schema changes

The database is at schema version 14 in FleetPulse 5.14.0/5.13.0 (version 13 in FleetPulse 5.12.0, version 12 in 5.11.0/5.10.0/5.9.0; version 11 in 5.8.0/5.7.2/5.7.1/5.7.0); exported schemas under `app/schemas/` cover versions 1–14 and are tracked source. Never use destructive migration on upgrade; destructive fallback is configured only for downgrade.

1. Change the entity/DAO.
2. Increment `@Database(version = ...)` in `FleetDatabase`.
3. Add a `Migration(old, new)` with explicit additive SQL.
4. Register it in `FleetPulseApp` (`addMigrations(...)`).
5. Run `./gradlew :app:kspDebugKotlin` or a normal build to export the new schema JSON.
6. Commit the new `app/schemas/com.fleetpulse.app.data.db.FleetDatabase/<version>.json`.
7. Add/extend a migration test in `app/src/androidTest/java/com/fleetpulse/app/data/db/MigrationTest.kt` using `MigrationTestHelper` (currently covers v7→v8, v6→v8, v8→v9, v7→v9, v9→v10, v10→v11, v11→v12, v12→v13, v13→v14, v14→v15).
8. Update [DATABASE_SCHEMA.md](DATABASE_SCHEMA.md), [FEATURE_REGISTRY.md](FEATURE_REGISTRY.md), [ARCHITECTURE.md](ARCHITECTURE.md), and backup notes if fields change.
9. Verify exported schema identity and run `./gradlew :app:connectedDebugAndroidTest` on a device/emulator when available.

## Backup format changes

FleetPulse 5.14.0 writes `"format": "fleetpulse-backup"`, `"version": 8` (`BackupManager.VERSION = 8`, optional `data.syncRecords`; unchanged from 5.13.0/5.12.0/5.11.0/5.10.0/5.9.0/5.8.0/5.7.2/5.7.1/5.7.0) and keeps the optional vehicle full-charge/calibration metadata fields, optional `settings.reservePercent` (default 15% when absent/invalid), and optional Milestone 6 ownership/subscription/petrol-comparison and solar fields defaulting to conventional/null/disabled on older or partial backups; `BackupV8SyncTest` covers the round-trip and legacy defaults. The reader accepts native versions 1–8 plus the legacy FleetPulse v4 web-state JSON. The previous v5.6.0 tag wrote version 6 and read versions 1–6. Format sections and null-semantics contract: [DATABASE_SCHEMA.md](DATABASE_SCHEMA.md).

- Keep old files importable. If a field is optional, default it on import.
- Preserve null semantics: absent/`null` restores as `null`, never `0.0` or `""`; new nullable fields need the same treatment and tests.
- Bump `BackupManager.VERSION` only when the change is incompatible or needs explicit versioning.
- Update `BackupManagerTest` / `BackupV7Test` / `BackupV8SyncTest` (and `SyncRestorePlannerTest` when sync IDs/tombstones are involved) with both current-format and legacy payloads.
- Update [README.md](../README.md), [DATABASE_SCHEMA.md](DATABASE_SCHEMA.md), and [USER_GUIDE.md](USER_GUIDE.md) if the user-visible format documentation changes.
- `BackupManager` writes an `"app"` label from `BuildInfo.VERSION_NAME`. Keep it in sync automatically; do not hardcode a version string.

## UI and IME changes

The app is edge-to-edge. Keep these rules:

- `Scaffold` uses `WindowInsets.safeDrawing`.
- Full-screen dialogs use `safeDrawing` padding around the scrollable body.
- Form actions stay outside the scrolling body.
- Editable fields request `BringIntoViewRequester` when the IME inset changes.
- Do not use `Modifier.imePadding()` in multiple nested containers; it causes double padding.
- Test the form with the keyboard open on a small screen.

Immediate UI feedback and IME behaviour must still be checked on a device or emulator where one is available: the phone-hosted environment has no separate emulator and uses targeted smoke tests on the connected POCO F5 over ADB, while a desktop/laptop can use an emulator or attached device (see [AGENTS.md](../AGENTS.md), [VERIFICATION.md](VERIFICATION.md#device-and-manual-testing), and [Working from multiple machines](#working-from-multiple-machines)). Compile/lint or smoke testing alone does not replace the full IME/manual checklist.

## Manual device testing

Full runtime acceptance still requires the manual checklist. Select the target serial first with `adb devices -l` and `ANDROID_SERIAL` (on the phone-hosted environment the serial is `127.0.0.1:5555`, and `/usr/local/bin/adb-auto` is run first when present; a desktop/laptop uses USB, Wireless Debugging, or an emulator serial). Install the debug APK—either a local build or a downloaded/renamed Android CI artifact, see [Download a CI debug APK and install it](#download-a-ci-debug-apk-and-install-it)—and check crash logs:

```bash
# Phone-hosted environment only
[ -x /usr/local/bin/adb-auto ] && /usr/local/bin/adb-auto
export ANDROID_SERIAL=<serial>
adb -s "$ANDROID_SERIAL" logcat -c
adb -s "$ANDROID_SERIAL" install -r app/build/outputs/apk/debug/app-debug.apk
adb -s "$ANDROID_SERIAL" shell monkey -p com.fleetpulse.app \
  -c android.intent.category.LAUNCHER 1
sleep 3
adb -s "$ANDROID_SERIAL" logcat -d -s AndroidRuntime:E '*:F'
```

The full device/manual checklist (first run and onboarding, EV/petrol entry paths, calculation quality, maintenance and notifications, backup/CSV, calibration, reference catalogue, feedback/support flows, accessibility and themes) and the genuine-screenshot capture/downscale procedure are in [VERIFICATION.md](VERIFICATION.md#device-and-manual-testing). Results and any unresolved gaps should be recorded in the task ledger and in the changelog Verification section for a release.

### Hybrid device workflow: phone when available, emulator otherwise

From a desktop/laptop, `scripts/android-test.mjs` follows the **hybrid device policy: use the connected physical phone whenever it is available and authorized; otherwise fall back to the emulator.** `smoke` never uninstalls or clears app data.

```bash
# Print the auto-selected serial (authorized phone first; boots the AVD only when no phone is available)
node scripts/android-test.mjs target

# Confirm the phone is selected, or force the emulator even when a phone is attached
node scripts/android-test.mjs target --physical
node scripts/android-test.mjs target --emulator

# assembleDebug + install -r + launch + FATAL/ANR log check (add --no-build to reuse the APK)
node scripts/android-test.mjs smoke --screenshot .opencode/screenshots/latest.png

# MigrationTest on the emulator (default target: emulator; pass --physical only if connected-test cleanup is acceptable)
node scripts/android-test.mjs migration --emulator

# Free laptop memory when done with the emulator
node scripts/android-test.mjs stop-emulator
```

- **Target order:** authorized physical device (USB or Wireless Debugging; `emulator stays off`) → already-running emulator → boot the local AVD. `--physical` requires a phone; `--emulator` forces the emulator; `--headless` boots without a window; `--avd NAME` or `FLEETPULSE_AVD` selects the AVD (default: a `FleetPulse*` AVD, else the first listed); `--boot-timeout SEC` adjusts the emulator boot wait.
- **Phone authorization:** `adb devices -l` must show the phone as `device` (not `unauthorized`/`offline`). Accept the USB-debugging RSA prompt on the phone, or toggle USB debugging/revoke authorizations if it does not appear. With no authorized phone, `target`/`smoke` fall back to the emulator; use `--physical` to confirm the phone is really being selected.
- **Signature mismatches:** a PC debug APK can `install -r` over a phone install only when both use the same signing key. On a mismatch (`INSTALL_FAILED_UPDATE_INCOMPATIBLE`) `smoke` stops; it never uninstalls or clears app data. Use the emulator (`--emulator`), copy the matching keystore to the PC, or install a same-signature build. Uninstalling the phone app once (only with explicit user confirmation and after syncing/backing up data) lets the debug APK install cleanly. If an uninstall on the primary user still reports a mismatch, check for a copy in another Android user/work profile (`adb shell pm list users`; `adb shell dumpsys package com.fleetpulse.app`): a package installed in any secondary profile still enforces the old signature until it is removed there with explicit confirmation.
- **Prerequisites:** JDK 17, Node 18+, Android SDK platform 35 + build-tools 35.0.0 + platform-tools + emulator with at least one AVD/system image, and `local.properties` (gitignored) pointing `sdk.dir` at the SDK.

## Firebase CLI tooling

The repository pins `firebase-tools` 13.35.1 at the root (Java 17-compatible) and wraps routine Firebase project maintenance in `scripts/firebase-project.mjs` (Node 18+, cross-platform; also needs JDK `keytool` and, for APK inspection, Android build-tools `apksigner`). Install and sign in once per machine:

```bash
npm install --no-audit --no-fund   # root dependencies; node_modules/ is gitignored
npm run firebase:login             # interactive browser sign-in; never paste tokens in chat
npm run firebase:status
```

- **Project/app resolution:** the wrapper reads the project id and Android app id from the gitignored `app/google-services.json`; override with `--project ID` / `--app-id ID` or `FIREBASE_PROJECT`. `.firebaserc` is not required or committed. If the config file is absent, `--project` (or `FIREBASE_PROJECT`) plus `--app-id` are required for remote commands; `apps:list ANDROID` resolves the app when signed in.
- **Fingerprints:** `npm run firebase:fingerprints:local` computes local certificates without signing in: `~/.android/debug.keystore` (`androiddebugkey`, Android default store password), a built debug/release APK through `apksigner` when present, and the release keystore when `FLEETPULSE_KEYSTORE_FILE`, `FLEETPULSE_KEY_ALIAS`, and `FLEETPULSE_KEYSTORE_PASSWORD` are set (same variable names as release signing). `npm run firebase:fingerprints` compares them with the hashes registered on the Android app; `npm run firebase:fingerprints:add -- --dry-run` previews missing hashes and `npm run firebase:fingerprints:add` adds them idempotently with `apps:android:sha:create` and re-lists to verify. Flags after `--` include `--target all|debug|release|apk`, `--apk FILE`, `--config FILE`, `--project ID`, `--app-id ID`, and `--refresh-config`.
- **Config refresh:** `npm run firebase:config:refresh` (or `fingerprints --add --refresh-config`) regenerates `app/google-services.json` from `firebase apps:sdkconfig ANDROID <appId> --out <temp>` and replaces the local file only after validating the project id, Android app id, package name `com.fleetpulse.app`, and (warning if absent) a Web OAuth client. Rebuild after refresh so `google_app_id`/`default_web_client_id` regenerate. Never commit the file; update the `FIREBASE_GOOGLE_SERVICES_JSON` Actions secret only when the shared CI config should change.
- **Rules/indexes:** `npm run firebase:rules:deploy` runs `firebase deploy --only firestore:rules,firestore:indexes --project <projectId> --non-interactive`. `npm run firebase:rules:test` runs the 25-test local emulator suite.
- **Safety:** the wrapper reads keystore passwords from environment variables and passes them to `keytool` via an environment variable, never prints `google-services.json` contents, passwords, or tokens, and stops with sign-in guidance on authentication errors. Offline/error paths are testable with a mock CLI; do not fake credentials.

## Debugging

- Use `adb logcat` (or Android Studio's Logcat when available) for runtime issues.
- There is no analytics and no remote logging. Network use is limited to the optional vehicle-reference/release checks, optional Google sign-in, and optional personal Firestore sync in configured signed-in builds with sync enabled (see [PRIVACY.md](../PRIVACY.md) and [CLOUD_SYNC.md](CLOUD_SYNC.md)).
- To inspect the database on a debug build, use `adb exec-out run-as com.fleetpulse.app cat databases/fleetpulse.db > /tmp/fleetpulse.db` (or Android Studio's Database Inspector). Treat the extracted database as personal data and delete it afterwards.
- To inspect DataStore, use the Device File Explorer under `files/datastore/` or `adb exec-out run-as com.fleetpulse.app cat files/datastore/fleetpulse_prefs.preferences_pb`.
- To reset the app, clear app storage or uninstall/reinstall. This deletes the local database and preferences; export a backup first if the data matters.

## Common problems

### `SDK location not found`

Create `local.properties` with `sdk.dir=...` or set `ANDROID_HOME`. Do not commit the file.

### AAPT2 fails on arm64

Use the local `android.aapt2FromMavenOverride` workaround described above. Do not replace project binaries.

### Gradle runs out of memory

Prefer Android CI for full verification; it passes runner-appropriate heap and
worker overrides on the command line. Locally, raise memory in your user-level
`~/.gradle/gradle.properties` or stop other builds. The committed project
defaults stay tuned for a phone-hosted environment.

### Tests pass but the UI is untested

The JVM suite does not exercise Compose rendering, Room integration, SAF pickers, notifications, or IME behaviour. Those need an emulator or device; see [VERIFICATION.md](VERIFICATION.md) for the device requirements and deferred checks.

### The release build is unsigned

This is expected when signing environment variables are absent. See [RELEASE_PROCESS.md](RELEASE_PROCESS.md). Never label an unsigned/debug artifact as a signed production release.

## Before opening a pull request

Android CI runs reference validation, the JVM suite, lint and the debug build
on every push/PR. Rely on that green run by default; do not duplicate it with
a heavy local build on the phone-hosted environment. Run the local fallback
only when offline, debugging a CI failure, or explicitly requested:

```bash
./scripts/verify.sh
```

Also:

- Review `git diff` for accidental personal data, generated files, and secrets.
- Update tests and the affected docs listed in [development/DOCUMENTATION_MAP.md](development/DOCUMENTATION_MAP.md).
- For sync changes, run the JVM suite, the migration tests on device when migrations change, and the local-emulator Firestore rules tests.
- Keep the change focused; stage explicit paths only.
- Follow [CONTRIBUTING.md](../CONTRIBUTING.md).

## Vehicle Reference Database

- The dataset lives in `vehicle-reference/` (manifest `v1.4.0-batch5`: 135 records, 42 manufacturers, 469 sources, 8 categories at the 2027-01-01 check; verify `manifest.json` before quoting counts).
- The Gradle `syncVehicleReferenceAssets` task mirrors `vehicle-reference/` into `app/src/main/assets/vehicle-reference/` before asset merging; CI runs `validate_database.py` on both copies and `diff -r vehicle-reference app/src/main/assets/vehicle-reference`.
- Run `python3 vehicle-reference/scripts/validate_database.py` after adding a batch, then commit the matching asset mirror (or let the build sync it).
- The app reads `SupportConfig.VEHICLE_REFERENCE_BASE_URL`; do not hardcode URLs in screens. Only schema version `1.0.0` is accepted for remote updates; offline/bundled data remains the fallback.
- Dataset structure, batch workflow, and validation details: [VEHICLE_REFERENCE_DEVELOPMENT.md](VEHICLE_REFERENCE_DEVELOPMENT.md) and [vehicle-reference/README.md](../vehicle-reference/README.md).
