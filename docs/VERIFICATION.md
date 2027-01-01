# Verification

This document is the authoritative record of **how FleetPulse is verified, what
has actually been checked, and what remains unverified**. Feature-by-feature
implementation status lives in [FEATURE_REGISTRY.md](FEATURE_REGISTRY.md);
formulas are in [CALCULATION_LOGIC.md](CALCULATION_LOGIC.md); build setup and
commands are in [DEVELOPMENT.md](DEVELOPMENT.md).

**Unreleased cross-device UI responsiveness pass (2027-01-01, `AGENT-20270101-UI-RESPONSIVE-01`, on `ce43afb`):**
Added shared adaptive layout helpers in `ui/components/Common.kt` and applied
them across the Garage, Dashboard, Analysis, History analytics, Maintenance,
Usage log, Settings, dialogs, sheets, onboarding, Quick Entry speed dial and
add-vehicle wizard; charts in `ui/components/Charts.kt` and the History
analytics daily chart now measure and scale labels/margins, wrap legends and
keep labels readable at large font scales. Added
`ui/components/ResponsiveLayoutTest.kt` (16 JVM tests). **Verified in Android
CI run `53182481601` on `2c00d72` (2027-01-01):** reference validation passed
(135 records, 469 sources, 0 errors), `./scripts/verify.sh` passed with
**571 JVM tests in 56 files** (0 failures, 0 errors, 0 skipped), Android lint
**0 errors / 30 warnings / 3 informational**, and debug APK assembled
(27,171,390 bytes; artifacts `fleetpulse-debug-apk-53182481601-2c00d726fe5cdd924408163d7eb3f080971c38c5`
and `fleetpulse-test-lint-reports-53182481601-2c00d726fe5cdd924408163d7eb3f080971c38c5`, 7-day
retention). The first CI run on `b4e9440` failed compilation; the two Compose
errors were fixed in `2c00d72` and the rerun was green. **Still pending:**
Compose/device visual verification on compact and large-font configurations.
The phone-hosted device has release `5.16.0` installed (signature `d9f7b203`)
while the CI APK is debug-signed by the ephemeral runner, so installing it
would require an uninstall/data clear that was not performed without explicit
user confirmation. No calculation, Room schema, backup format, sync payload or
Firestore-rules changes.

**v5.16.0 release scope check (Milestone 9 vehicle-reference Batch 5 and catalogue search discoverability, 2027-01-01; version bumped to 5.16.0 / versionCode 29):**
Added database `1.4.0-batch5` (135 records, 42 manufacturers, 469 sources; Metric A fixed at 131/141 = 92.9%) with four source-verified records (Volkswagen Polo Highline Plus 1.0 TSI 6MT, Honda Amaze VX 1.2 i-VTEC 5MT 3rd Gen, Honda Hornet 2.0 OBD2B, Maruti Suzuki Ritz VXi 1.2 K12M), manufacturer `volkswagen_india`, 14 sources (`src_0456`–`src_0469`), updated indexes/manifest (15 core checksums)/reports/gap register, `regression-diff-v1.3.0-to-v1.4.0.json`, and `FLEETPULSE_BATCH_5_REPORT.md`; 131 historical records are byte-identical. `VehicleCatalogSearch` adds bounded typo tolerance for alphabetic 4+ character tokens (one substitution or adjacent transposition, ranked below exact/substring matches, AND semantics unchanged) and the wizard Model step/Details summary show the model first with variant detail, fixing Ather Rizta discoverability. Verified on the version-bumped tree: `py -3 vehicle-reference/scripts/validate_database.py` passed on both root and asset copies (**135 records, 469 sources, 0 errors**; all 166 mirrored files identical and canonical); `:app:testDebugUnitTest` **555 tests / 55 files**, 0 failures/errors/skipped (adds 4 `VehicleCatalogSearchTest` cases); `:app:lintDebug` **0 errors / 29 warnings** (1 info); `:app:assembleDebug` built a debug APK of **27,157,994 bytes** with badging `5.16.0` / versionCode 29. No database schema, backup, sync, or rules changes. Published as signed stable `v5.16.0` on `2026-12-31T18:46:51Z` (Android CI run `53018801115`; Release workflow run `53018808120`; tag `v5.16.0` at commit `b9650c2`): downloaded APK (5,032,216 bytes, SHA-256 `bcca91a42096f55927b8708a6dba35ec04e6ada14285ad7f7ce54ccbb2c1caf0`), AAB (10,134,741 bytes, SHA-256 `af318e95613028c32a497154900dc1814093ad23a48976cc86837e5afe6eedee`), `SHA256SUMS` (283 bytes, SHA-256 `18d07a3e28d96e76c6b9d3b196d6a9f9a216b58d50728a8a697b8f792f482bf7`) and `update-manifest.json` (1,746 bytes, SHA-256 `5c6fe3093b8cb9689d5cfb5363a2883735cc676a6097aeb27b8ba8f26f0284b2`; schema 1, versionCode 29, APK size/SHA-256 match) matched `SHA256SUMS`; APK v2 signature `CN=FleetPulse Release` SHA-256 `eb501a2dd0bfba88f5266691fa652835bf8f2dd8507cb5ef3b49d478f52b9bb1`, badging `5.16.0` / versionCode 29, and injected Firebase resources (`google_app_id`, `default_web_client_id`) verified offline. **Not run:** connected/emulator instrumented or Compose UI device pass (no ADB device attached); no app install, uninstall or data clear was performed; `v5.15.0` and earlier tags/assets remain untouched.

**v5.15.0 release scope check (Milestone 8 battery replacement management, 2026-12-31; version bumped to 5.15.0 / versionCode 28):**
Added owner-only battery replacement records and generation-scoped battery
history. Room schema is **v15** (`MIGRATION_14_15` with guarded additive
columns/table and exported `15.json`), backup format is **v9** (optional
replacements and generation fields with legacy Gen 1 defaults), sync payload
schema remains **1** with optional generation/replacement fields, and local
`firestore.rules`/rules tests were updated but **not deployed**. Verified with
`:app:testDebugUnitTest` **551 tests / 55 files**, 0 failures/errors/skipped
(`BatteryGenerationTest` 4, `BackupV9BatteryTest` 4, updated mapper/sharing/sync
tests); `:app:lintDebug` **0 errors / 29 warnings**; `:app:assembleDebug` debug
APK built (**27,134,135 bytes**, badging 5.15.0 / 28); `:app:compileDebugAndroidTestKotlin`
succeeded including the new v14→v15 migration test; local Firestore emulator
suite **26/26 passed** (`cd firestore-tests && npm test`). Published as signed
stable `v5.15.0` on `2026-12-31T14:54:03Z` (Android CI run `52984702352`;
Release workflow run `52984706950`; tag commit `3aca515`): downloaded APK
(5,010,961 bytes, SHA-256 `7fd61bb1…d1375129`), AAB (10,112,472 bytes,
SHA-256 `7a2ddc40…8f37975`), `SHA256SUMS` (283 bytes, SHA-256 `74c38d64…ab4b0f4`)
and `update-manifest.json` (1,737 bytes, SHA-256 `5deef996…70330b5`; schema 1,
versionCode 28, APK size/SHA-256 match) matched `sha256sum -c`; APK v2
signature `CN=FleetPulse Release` and injected Firebase resources verified
offline. **Post-release rules deployment (2026-12-31):** the installed v5.15.0
build initially showed "Couldn't check cloud data: Cloud access was denied by
security rules" because the deployed rules predated the Milestone 8
`batteryReplacements` path. Ran `npm run firebase:rules:deploy` to
`fleetpulse-b9735` (rules compiled and deployed successfully; local
`firestore.rules` 45,081 bytes, SHA-256
`0a4543db9239462473ddccb55a314988d7303bdc4f67408257d8ebf23896c048`).
Verified on the POCO F5 v5.15.0 Account screen (2026-12-31): the security-rules
error cleared and the initial cloud-record choice appeared; no sync/download
choice was made and no app data was cleared. **Not run:** connected
`MigrationTest` (including v14→v15) and device/Compose UI pass for the new
screens/filters; no uninstall/app-data clear was performed.

**v5.14.0 release scope check (2026-12-31, version bumped to 5.14.0 / versionCode 27):**
adds a dedicated History analytics screen (`analytics` route) with one active
vehicle at a time, EV/ICE-specific summary cards, a daily added-vs-consumed
chart whose consumption comes only from closed verified full-to-full intervals
(open intervals reported added-only; explicit no-data/incomplete markers),
a date-grouped session feed separating additions from usage, and a
filter/customization sheet backed by local-only DataStore preferences. No Room
schema, backup format, sync payload, Firestore rules or calculation engine
changes (Room schema v14, backup v8 and sync payload schema 1 remain unchanged
from v5.13.0). Verified on the version-bumped tree by running the
`scripts/verify.sh` Gradle tasks individually with `--no-daemon --max-workers=1`
and reduced heap due to phone-hosted memory limits
(`-Dorg.gradle.jvmargs="-Xmx1024m -Dfile.encoding=UTF-8"` for tests,
`"-Xmx896m -Dfile.encoding=UTF-8"` for lint/assemble):
`:app:testDebugUnitTest` **541 tests / 53 files**, 0 failures/errors/skipped
(`HistoryAnalyticsTest` 10, `BUILD SUCCESSFUL in 2m 6s`); `:app:lintDebug`
**0 errors / 29 warnings** (`BUILD SUCCESSFUL in 2m 46s`); `:app:assembleDebug`
built a debug APK of **27,068,595 bytes** with badging `5.14.0` / versionCode
27 (`BUILD SUCCESSFUL in 1m 29s`). No device/Compose UI pass was run for the
new screen; duration, charging power, peak temperature and charging quality
remain omitted because no reliable recorded fields exist. No rules deployment
was performed. Published as signed stable `v5.14.0` on
`2026-12-31T02:59:15Z` (see
[Current stable release verification](#current-stable-release-verification-v5140-checked-2026-12-31));
published `v5.13.0` and all historical tags/assets remain untouched.

**Previous release scope check (v5.13.0, 2026-12-30/31, version bumped to 5.13.0 / versionCode 26):**
adds conventional EV and BaaS/battery-subscription ownership inputs, editable
petrol comparison assumptions, estimated ownership savings cards on Dashboard
and Analysis, optional rooftop solar charging assumptions in Settings, and
additive Room schema **v14** (`MIGRATION_13_14` adding vehicle
ownership/subscription/petrol-comparison columns and settings solar columns,
exported `14.json`). Backup format stays **v8** and sync payload schema stays
version 1 with optional new fields defaulting to conventional/null/disabled;
unset Milestone 6 nullable vehicle/settings fields are omitted from encoded
sync payloads so full vehicle payload create/archive updates stay inside
Firestore's 1,000-expression rules budget. `firestore.rules` adds local
ownership/petrol/solar allowlist and validation plus expression-budget
coverage; the local rules emulator suite **passed 26/26** on 2026-12-30 and
was **not deployed**. Verified on the version-bumped tree: `./scripts/verify.sh`
green (`BUILD SUCCESSFUL in 8m 7s`) with **531 tests across 52 files**, 0
failures/errors/skipped (`OwnershipCostTest` 19, `BackupManagerTest` 22,
`SyncEntityMapperTest` 7 including omitted-unset-nullable payload assertions),
lint 0 errors / 29 warnings, and debug APK 26,970,287 bytes with badging
`5.13.0` / versionCode 26. Connected `MigrationTest` on `emulator-5554`
(Android 17): **9/9 passed** on 2026-12-30 including v12→v13 and v13→v14.
Targeted emulator UI pass on 2026-12-30 (pre-bump debug APK 27,024,358 bytes
with the same Milestone 6 code, sample dataset, no uninstall/data clear)
verified editing Demo EV 1 to BaaS with deposit/quarterly subscription/24-month
duration/shared replacement/35% owner share and petrol assumptions, the
Dashboard and Analysis estimated savings cards (estimate labels,
purchase-cost difference, subscription total, excluded rented battery purchase,
assumptions list), and Settings solar validation (rejected 150% share) and
persistence (50% share, ₹8 grid tariff, ₹1.5/kWh solar cost); no FATAL/ANR in
logcat. Screenshots are under gitignored `.opencode/screenshots/`
(`m6-edit-start.png`, `m6-edit-ownership.png`, `m6-dashboard-savings.png`,
`m6-dashboard-savings-2.png`, `m6-analysis-savings.png`). Full device
acceptance and a signed release APK install over the phone's different-key
debug package remain pending; rules were not deployed. Published as signed
stable `v5.13.0` on `2026-12-31T00:33:26Z` (see
[Previous stable release verification](#previous-stable-release-verification-v5130-checked-2026-12-31));
published `v5.12.0` and all historical tags/assets remain untouched.

**Previous release scope check (v5.12.0, 2026-12-29, version bumped to 5.12.0 / versionCode 25):**
adds configurable reserve percentage (default **15%**, valid **0–50%**), the shared
`domain/RangeRecommendation.kt` model, and consistent full/remaining/reserved/usable
range plus recommended charge/refuel odometer across Dashboard cards/attention/Analysis,
Next charge/refuel forecasts (usable range used directly, no double subtraction), and
Trip estimate (reserve-adjusted usable-energy status plus shared range card). Room schema
is **v13** (`MIGRATION_12_13` additive `app_settings.reservePercent REAL NOT NULL DEFAULT 15.0`,
exported `13.json`), backup format stays **v8** with optional `settings.reservePercent`
defaulting to 15% for older/invalid input, sync settings payload schema stays version 1
with the optional field, and `firestore.rules` allowlists/range-validates
`settings.reservePercent` with local emulator cases added but **not run or deployed here**.
Verified on the version-bumped tree: `./scripts/verify.sh` green (`BUILD SUCCESSFUL in
7m 36s`; **510 JVM tests across 51 files**, 0 failures/errors/skipped;
`RangeRecommendationTest` 11, `BackupManagerTest` 21, `SyncEntityMapperTest` 6,
`TripEstimatorTest` 12, `Chunk2InsightsTest` 17, `DashboardPresentationTest` 5),
lint 0 errors / 29 warnings, debug APK 26,888,371 bytes with badging `5.12.0` /
versionCode 25. Released as signed stable **`v5.12.0`** on `2026-12-30T00:40:00Z`
(annotated tag `v5.12.0` → release commit `5d56ecb96c6f87a87e6b02747f8214b0b37d590a`;
Android CI run `52646820982`; Release workflow run `52646835781`; downloaded
APK/AAB/`SHA256SUMS`/`update-manifest.json` matched checksums and the v2
signature, Firebase resources, badging, and schema-1 manifest were verified
offline — see [Previous stable release verification](#previous-stable-release-verification-v5120-checked-2026-12-30)).
The instrumented
`MigrationTest.migrate12To13_addsReservePercentWithDefaultAndKeepsSettings`
is compiled (8 tests total) but **not run** on a device/emulator here. No device/Compose
pass of the new Settings field, range cards, forecast cards, Analysis card or Trip screen
was performed; the on-phone debug 5.10.0/23 package has a key mismatch with release
v5.11.0 and no uninstall/data clearing is permitted. Published v5.11.0 and all historical
tags/assets remain untouched.

**Previous release (`v5.11.0`, published 2026-12-29):** **v5.11.0** (published `2026-12-29T04:21:12Z`, non-draft/non-prerelease/`latest`), a backwards-compatible minor release combining UI/usability polish with a manifest-driven in-app update system. UI work adds shared scrollable inset-safe dialogs with fixed action footers, a non-truncating horizontally scrollable wizard reference bar, reference specs/relink bottom-inset spacing, trip vehicle-chip scrolling/overflow/selection bring-into-view, system-following light/dark status palettes and night window resources, and Material 3 long-press tooltips/48dp help icons. Updates add release-generated schema-v1 `update-manifest.json` publication (positive `versionCode` validation, optional `mandatory` dispatch input, manifest hash appended to `SHA256SUMS`), `versionCode`-authoritative manifest parsing/checks with legacy release-page fallback, unique 24h network-constrained `UpdateCheckWorker` plus throttled startup/resume checks sharing the DataStore cache, Home update chip with release-key dismissal/mandatory handling, About update controls/download states, resumable app-private APK download with progress/retry and obsolete-file cleanup, fail-closed size/SHA-256/package/version/minSdk/exact-signer verification, and automatic hand-off to Android's system installer via FileProvider with unknown-apps permission handling (never silent install; `REQUEST_INSTALL_PACKAGES` + installer `<queries>`). Verified on the version-bumped tree with `./scripts/verify.sh` green (`BUILD SUCCESSFUL in 4m`): **498 JVM tests across 50 files** (0 failures/errors/skipped; including `UpdateMetadataParserTest` 14, `UpdateManifestParserTest` 12, `AppUpdateManifestRepositoryTest` 8, `UpdateApkDownloaderTest` 19, `AppUpdateRepositoryTest` 12, `AppVersionTest` 7, `WizardStepNavigationTest` 9, `TripVehicleChipsTest` 4, `ThemeStatusColorsTest` 2), lint 0 errors / 29 warnings, and debug APK 26,871,987 bytes (versionCode 24 / versionName 5.11.0). Room schema stays **v12**, backup format stays **v8**, Firestore rules/indexes, calculation formulas and sync semantics are unchanged from v5.10.0. Release workflow run `52447002349` and Android CI run `52447002566` succeeded; downloaded APK/AAB/`SHA256SUMS`/`update-manifest.json` matched checksums, and the v2 signature, Firebase resources, badging, and first published manifest were verified offline (see [Previous stable release verification](#previous-stable-release-verification-v5110-checked-2026-12-29) and [RELEASE_HISTORY.md](development/RELEASE_HISTORY.md)). On the POCO F5 (`127.0.0.1:5555`, Android 17), a fresh debug APK (pre-version-bump 5.10.0/23 with the Milestone 3 + 4 code) `install -r` succeeded with no prior package installed (no uninstall/data clear), onboarding completed, Home empty state and **About → You're up to date (5.10.0).** rendered, manual **Check for updates** succeeded, the unique `fleetpulse-update-check` WorkManager job was scheduled, and logcat showed no FATAL/ANR; screenshots are under gitignored `.opencode/screenshots/` (`m4-home.png`, `m4-about.png`, `m4-about-update.png`) and focus was returned to OpenCode Mobile. **Not yet verified end-to-end:** a newer manifest-backed release chip, real APK download/resume/verification against a newer signed APK, unknown-sources settings flow, automatic Android installer opening/confirmation, mandatory/dismissed chip behavior, and Milestone 3 dialog/theme/tooltip/chip device flows — these require a later release/device pass and remain device/manual pending. Historical v5.10.0/v5.9.0/v5.8.0/v5.7.2/v5.7.1 and immutable v5.7.0 tags/assets remain unchanged.

**Previous release (`v5.10.0`, published 2026-12-28):** a backwards-compatible minor release on **v5.9.0** redesigning EV-vs-petrol break-even into actual-use payback (running-cost difference × actual logged daily average distance, divided into EV vehicle cost; payback shown in days only; battery wear stays in running cost; legacy `bepHorizonMonths` preserved but ignored). Verified on the version-bumped tree with **448 JVM tests across 45 files** (0 failures/errors/skipped; `BreakEvenTest` 14, `AdaptiveCalibrationTest` 16), `./scripts/verify.sh` green (`BUILD SUCCESSFUL in 4m 57s`; lint 0 errors / 29 warnings, debug APK 26,789,331 bytes). Room schema stays **v12**, backup format stays **v8**, Firestore rules/indexes are unchanged (deployment verified byte-identical on 2026-12-28), and all v5.9.0 calibration/schema work remains intact. Android CI run `52228003928` (push `main` at `8d91534`) and Release workflow run `52228008261` (push tag `v5.10.0`, 04:58:34Z–05:04:21Z, ~5m 47s) both succeeded. Downloaded release assets (`FleetPulse-5.10.0-release.apk` 4,895,545 bytes, `FleetPulse-5.10.0-release.aab` 9,714,852 bytes, `SHA256SUMS` 196 bytes) matched checksums; the APK verifies with APK Signature Scheme v2, signer `CN=FleetPulse Release` (`SHA-256 eb501a2d…b9bb1`), and contains `google_app_id`/`default_web_client_id` with badging `5.10.0` / versionCode `23`. The published release-signed APK was not installed on the POCO F5 because the on-phone package is debug-signed with a different key; no uninstall/clearing data was performed, so payback Compose UI flows remain device/manual pending.

**Previous release (`v5.9.0`, published 2026-12-28):** backwards-compatible minor release adding ageing-aware EV
full-charge observations and optional user-confirmed adaptive 100% calibration
updates. Verified with **443 JVM tests across 45 files** (0 failures/errors/
skipped), `./scripts/verify.sh` green (debug lint 0 errors/29 warnings, debug
APK built), `:app:lintRelease :app:assembleRelease :app:bundleRelease` green on
the version-bumped tree, **7/7** instrumented `MigrationTest` cases passed on
`emulator-5554` on 2026-12-28 including v11→v12, and **25/25** Firestore
rules-emulator tests. Room schema is **v12** (`MIGRATION_11_12`, exported
`12.json`); backup format stays **v8** and cloud payload schema version stays 1
with optional metadata. Firestore rules/indexes were redeployed to
`fleetpulse-b9735` on 2026-12-28 (ruleset
`1713642f-abcd-4504-a3c2-c5a199d4feb0`, 39,713 bytes, SHA-256
`72b53825a888c4e38e5c55de4b9bd24b467be72a97378f16a9edaf231bd43635`) and
verified byte-identical to local `firestore.rules`. Published signed v5.9.0
assets (`FleetPulse-5.9.0-release.apk` 4,879,157 bytes, AAB 9,716,286 bytes,
`SHA256SUMS`), v2 release signature, and injected Firebase resources were
verified offline; Release workflow run `52218400510` and Android CI run
`52218385554` both succeeded. A configured debug 5.9.0 build on the POCO F5
(`25ab73eb`, Android 17) installed via `install -r` over 5.8.0 preserving data
and passed targeted manual UI verification of the Quick Entry lower-voltage
Full Charge warning/action, lower-voltage Full Charge save, Battery Calibration
Status card, conflict explanation, explicitly confirmed adaptive 100% update
(lower/middle points unchanged), partial-charge non-promotion, and clean
logcat; test entries/curve were removed afterward. The pre-existing same-day
equal-date ordering quirk caused those same-day test rows to display ERROR/CHECK;
unrelated to this change. The release-signed APK was not installed on the phone
in that pass. Full acceptance pass, two-device live refresh, deep-link/share-
sheet hand-off, runtime viewer role, configured account deletion, multi-device
sync/conflict flows, and device/manual checks of the v5.8.0 import picker/
display labels remain unverified.

**Milestone 2 payback redesign (v5.10.0):** the EV-vs-petrol break-even redesign replaces the horizon-based planning estimate with actual-use payback in days (running-cost saving per km × actual logged daily average, divided into EV vehicle cost; battery wear stays in running cost; legacy `bepHorizonMonths` ignored by formula/UI but preserved in storage, backups and sync). On the rebased branch before the version bump, `./gradlew :app:testDebugUnitTest` succeeded (2026-12-28, `BUILD SUCCESSFUL in 4m 6s`) with **448 JVM tests across 45 files**, 0 failures/errors/skipped (`BreakEvenTest` expanded from 9 to 14 on top of v5.9.0's 443/45 including `AdaptiveCalibrationTest` 16); `./scripts/verify.sh` then succeeded (`BUILD SUCCESSFUL in 4m 16s`; tests up-to-date from that run): **448 tests**, lint **0 errors / 29 warnings**, `assembleDebug` green. The version-bumped v5.10.0 release tree was then re-verified with `./scripts/verify.sh` on 2026-12-28 (`BUILD SUCCESSFUL in 4m 57s`; **448 tests / 45 files**, 0 failures/errors/skipped, lint 0 errors / 29 warnings, debug APK 26,789,331 bytes). No Room schema (remains v12), backup format (remains v8), sync rule, or published historical artifact changed.

**Previous release (`v5.8.0`, published 2026-12-27):** backwards-compatible
minor release adding usage-import vehicle selection, explicit
`fleetpulse.usage.v2` fill-type provenance (legacy v1 readable), canonical
short `VEH-XXXXXX` vehicle display references, and shared-calibration coverage.
Verified with **425 JVM tests across 44 files**, lint 0 errors (29 warnings),
debug APK build, and unchanged **25/25** rules-emulator tests. Room schema v11,
backup format v8, and calculation formulas were unchanged. The signed
configured v5.8.0 release assets, checksums, signature, and Firebase resources
were verified; the published APK updated v5.7.2 on the POCO F5 with
`install -r` preserving vehicles/data and launching cleanly. Device/manual
verification of the new import picker and display labels remains pending.

The previous stable **v5.7.2** release (published 2026-12-26) had **417 JVM
tests across 43 files** and shipped the fixes for fresh-install sync record
counts, the vehicle archive/payload rules expression budget, full-replacement
v8 backup restore retaining shared and private vehicles, and restored
shared-row adoption/reconciliation on sync; its signed configured release
assets and checksums were verified, and the published APK installed with
`install -r` over v5.7.1 on the POCO F5 preserving vehicles/data and launching
without FATAL/ANR. v5.8.0 includes the earlier work developed after v5.6.0
(Chunks 3–5: derived service schedules/specs/relinking, AI-first vehicle setup,
pinned More bars, Quick Entry speed dial; the Release 1 optional
account/Firebase foundation; Release 2 personal cloud sync; and Release 3
multi-user vehicle sharing). The previous stable release **v5.7.1** (published
2026-12-25) had the same features and 408 tests and was the first to require
the encrypted `FIREBASE_GOOGLE_SERVICES_JSON` secret, inject it only on the
ephemeral runner, validate it, and check the built APK before publication; the
previous **v5.7.0** (published 2026-12-25) had the same 408 tests, schema v11,
and backup v8 but guest-only public artifacts. The previous **v5.6.0** release
(published 2026-12-12) had 254 JVM tests across 26 files, schema v7 and backup
v6. Runtime evidence on the target phone is targeted smoke testing, a
configured debug-build pass (2026-12-24, `fleetpulse-b9735`) covering real
Google sign-in and same-device two-account owner/editor sharing, configured
release-signed v5.7.0 sign-in (2026-12-25), the published v5.7.1 `install -r`
update preserving data and the signed-in session, and the published v5.7.2
`install -r` update preserving data; it is not a complete manual acceptance
pass. Two separate physical devices, cross-app deep-link/share-sheet
hand-off, real-backend viewer role, configured account deletion, and full
multi-device personal-sync/conflict flows remain **unverified**. The repository
does not commit `app/google-services.json`, so fresh clones and Android CI
remain guest-only; release builds fail if the Firebase secret is missing (see
[FIREBASE_SETUP.md](FIREBASE_SETUP.md), [CLOUD_SYNC.md](CLOUD_SYNC.md), and
[SHARING.md](SHARING.md)). Firestore rules pass 25/25 local-emulator tests and
the deployed ruleset is verified byte-identical. Historical totals: 417 tests
at v5.7.2, 408 at v5.7.1, 384 in Release 2, 346 in Release 1, 254 in v5.6.0,
200 in v5.5.0, and 141 at v5.4.0; release-by-release evidence is recorded in
[CHANGELOG.md](../CHANGELOG.md) and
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

| Level | What it establishes | How it runs | Current evidence (2026-12-31) |
|---|---|---|---|
| 1. Source / build | Code compiles into a debug APK | `./gradlew :app:assembleDebug` | Green on the v5.14.0 version-bumped release tree (2026-12-31; reduced-heap/no-daemon `scripts/verify.sh` Gradle tasks, 541 JVM tests / 53 files, lint 0 errors / 29 warnings, debug APK 27,068,595 bytes with badging `5.14.0` / versionCode 27); green on the v5.13.0 version-bumped release tree (2026-12-30; `./scripts/verify.sh` `BUILD SUCCESSFUL in 8m 7s`, 531 JVM tests / 52 files, lint 0 errors / 29 warnings, debug APK 26,970,287 bytes with badging `5.13.0` / versionCode 26); green on the v5.12.0 version-bumped release tree (2026-12-29; `./scripts/verify.sh` `BUILD SUCCESSFUL in 7m 36s`, 510 JVM tests / 51 files, lint 0 errors / 29 warnings, debug APK 26,888,371 bytes with badging `5.12.0` / versionCode 25); green on the pre-release Milestone 5 tree (2026-12-29; `BUILD SUCCESSFUL in 5m 26s`, debug APK 27,007,912 bytes), the v5.11.0 version-bumped release tree (2026-12-29; debug APK 26,871,987 bytes, `BUILD SUCCESSFUL in 4m` via `./scripts/verify.sh`), v5.10.0 release (2026-12-28), v5.9.0 release prep (2026-12-28), and v5.8.0 release prep (2026-12-27); CI artifacts are guest-only |
| 2. JVM unit tests | Pure-Kotlin engine, range/reserve model and trip estimate, advanced ownership/BaaS/petrol/solar calculations, history analytics projection/allocations/session preferences, backup/reference parsing, update manifest/check/download verification, support helpers, small UI models, optional-account orchestration, Release 2 sync/merge/backup/visibility logic, Release 3 sharing/invitation/role/offline/same-device-account flows, calibration/import/display-reference tests, payback/actual-daily-average tests, and Milestone 3 UI-model helpers with test doubles | `./gradlew :app:testDebugUnitTest` | **541 tests in 53 files**, 0 failures/errors/skipped on the v5.14.0 version-bumped release tree (2026-12-31; adds `HistoryAnalyticsTest` 10); **531 tests in 52 files**, 0 failures/errors/skipped on the v5.13.0 version-bumped release tree (2026-12-30; adds `OwnershipCostTest` 19, `BackupManagerTest` 21→22 ownership/solar round-trip/legacy defaults, `SyncEntityMapperTest` 6→7 payload round-trip/legacy/invalid fallback plus omitted-unset-nullable-field assertions); **510 tests in 51 files**, 0 failures/errors/skipped on the v5.12.0 release tree (2026-12-29; adds `RangeRecommendationTest` 11, `BackupManagerTest` 20→21 reserve default/round-trip, expanded `SyncEntityMapperTest` reserve encode/decode/legacy fallback); **498 tests in 50 files** on the v5.11.0 release tree (2026-12-29; adds `UpdateManifestParserTest` 12, `AppUpdateManifestRepositoryTest` 8, `UpdateApkDownloaderTest` 19, `UpdateMetadataParserTest` 11→14, plus Milestone 3's `WizardStepNavigationTest` 9, `TripVehicleChipsTest` 4, `ThemeStatusColorsTest` 2); **456 / 47** at Milestone 3 alone (2026-12-28/29); **448 / 45** in v5.10.0 release (2026-12-28); **443 / 45** at v5.9.0 release (2026-12-28); **425 / 44** at v5.8.0 release (2026-12-27); **417 / 43** at v5.7.2 release (2026-12-26); **408** at v5.7.1 release (384 / 42 after Release 2; 346 / 36 after Release 1; 254 / 26 at v5.6.0) |
| 3. Android lint | Static Android/Compose/resource checks | `./gradlew :app:lintDebug` | Green on the v5.14.0 release tree (2026-12-31; 0 errors / 29 warnings); green on the v5.13.0 release tree (2026-12-30; 0 errors / 29 warnings); green on the v5.12.0 release tree (2026-12-29; 0 errors / 29 warnings); green on the v5.11.0 release tree (2026-12-29; 0 errors/29 warnings), v5.10.0 release (2026-12-28; 0 errors/29 warnings), v5.9.0 release prep (2026-12-28; debug lint 0 errors/29 warnings, `lintRelease` green), and v5.8.0 release prep (2026-12-27); release path uses `lintRelease` |
| 4. Instrumented Room migration tests | Real SQLite executes additive migrations and validates against exported schema JSON | `./gradlew :app:connectedDebugAndroidTest` on a device/emulator | **9/9 passed** on 2026-12-30 on `emulator-5554` (Android 17) for `MigrationTest` (v7→v8, v6→v8, v8→v9, v7→v9, v9→v10, v10→v11, v11→v12, v5.12.0 v12→v13, v5.13.0 v13→v14); **not** in standard CI; availability via manual `Android Extended CI` emulator job or local device/emulator |
| 5. Continuous integration | Fresh runner repeats asset validation, JVM tests, lint and debug build | `.github/workflows/android-ci.yml` on push/PR to `main` | v5.14.0 version-bumped tree verified locally via the `scripts/verify.sh` Gradle tasks run individually with `--no-daemon --max-workers=1` and reduced heap (2026-12-31: **541 tests / 53 files**, 0 failures; lint 0 errors / 29 warnings; debug APK 27,068,595 bytes with badging `5.14.0` / versionCode 27; tests 2m 6s, lint 2m 46s, assemble 1m 29s); Android CI run `52889745554` green on `main` at `c3e2e1e` (2026-12-31, 02:54:04Z–02:58:12Z, ~4m 8s); Release workflow run `52889754663` green for tag `v5.14.0`; v5.13.0 version-bumped tree verified locally via `./scripts/verify.sh` (2026-12-30; `BUILD SUCCESSFUL in 8m 7s`, **531 tests / 52 files**, lint 0 errors / 29 warnings, debug APK 26,970,287 bytes with badging `5.13.0` / versionCode 26); v5.12.0 version-bumped tree verified locally via `./scripts/verify.sh` (2026-12-29; `BUILD SUCCESSFUL in 7m 36s`, **510 tests / 51 files**, lint 0 errors / 29 warnings, debug APK 26,888,371 bytes); Android CI run `52870422601` green on `main` at `86deeac` (2026-12-31, 00:26:59Z–00:32:24Z, ~5m 25s); Release workflow run `52870427996` green for tag `v5.13.0`; Android CI run `52646820982` green on `main` at `5d56ecb` (2026-12-30, ~4m 22s); Release workflow run `52646835781` green for tag `v5.12.0`. v5.11.0 release tree verified locally via `./scripts/verify.sh` (2026-12-29; **498 tests / 50 files**, lint 0 errors/29 warnings, debug APK 26,871,987 bytes); Android CI run `52447002566` green on `main` at `4128524` (2026-12-29, ~3m 23s). Android CI run `51718245751` green on `main` at `7efab06`; v5.7.1 local equivalent recorded green (408 tests, lint, debug APK); v5.7.2 release prep green locally (417 tests, lint, debug APK); v5.8.0 release prep green locally via `./scripts/verify.sh` (425 tests, lint, debug APK); Android CI run `52059274197` green on `main` at `c81fe4b` (2026-12-27); v5.9.0 release prep green locally via `./scripts/verify.sh` (443 tests, lint, debug APK) and tagged Android CI run `52218385554` green on `main` at `a87cc5c` (2026-12-28); v5.10.0 release green locally via `./scripts/verify.sh` (448 tests, lint, debug APK) and Android CI run `52228003928` green on `main` at `8d91534` (2026-12-28). CI has no Firebase config, so CI artifacts are guest-only. On 2027-01-01 the workflow moved to `./scripts/verify.sh` with runner overrides, named 7-day APK/report artifacts and a failure summary (`scripts/ci-summary.py`); Android CI run `53067583258` succeeded on `main` at `c5ddd70` and uploaded both named artifacts. Firestore rules tests are separate (`firestore-tests/`) and emulator-only; manual `Android Extended CI` can run them and `MigrationTest` on an emulator |
| 6. Release workflow | Tag/version validation, Firebase-config gate/injection, signing gate, release build, resource/signature/checksum artifacts, `update-manifest.json` generation/publication | `.github/workflows/release.yml` on `v*` tags or manual dispatch | v5.14.0 Release workflow run `52889754663` (push tag `v5.14.0`, 2026-12-31 02:54:08Z–02:59:18Z, ~5m 10s) succeeded and published signed stable `v5.14.0` assets plus the fourth schema-v1 `update-manifest.json` (1,729 bytes; SHA-256 `aca12241…2dd139`; schema/version/URLs/APK size/SHA-256 verified offline; release body records commit `c3e2e1e`); downloaded APK/AAB/`SHA256SUMS`/manifest matched `sha256sum -c`. v5.13.0 Release workflow run `52870427996` (push tag `v5.13.0`, 2026-12-31 00:27:01Z–00:33:30Z, ~6m 29s) succeeded and published signed stable `v5.13.0` assets plus the third schema-v1 `update-manifest.json` (1,729 bytes; SHA-256 `e062f066…fa1f0`; schema/version/URLs/APK size/SHA-256 verified offline; release body records commit `86deeac`); downloaded APK/AAB/`SHA256SUMS`/manifest matched `sha256sum -c`. v5.12.0 Release workflow run `52646835781` (push tag `v5.12.0`, 2026-12-30 00:33:47Z–00:40:03Z, ~6m 16s) succeeded and published signed stable `v5.12.0` assets plus the second schema-v1 `update-manifest.json` (1,732 bytes; SHA-256 `f24c8b82…34fc`; schema/version/URLs/APK size/SHA-256 verified offline; release body records commit `5d56ecb`); downloaded APK/AAB/`SHA256SUMS`/manifest matched `sha256sum -c`. v5.11.0 adds positive `versionCode` validation, optional `mandatory` dispatch input, schema-v1 manifest generation from the built APK/CHANGELOG notes/official URLs, manifest hash appended to `SHA256SUMS`, and publishing `update-manifest.json`. Release workflow run `52447002349` (push tag `v5.11.0`, ~7m 51s) succeeded and published the first manifest (`update-manifest.json` 1,728 bytes; SHA-256 listed in `SHA256SUMS`; schema/version/URLs/APK size/SHA-256 verified offline). v5.7.1+ requires `FIREBASE_GOOGLE_SERVICES_JSON`; workflow refuses a missing secret and verifies `google_app_id`/`default_web_client_id` in the built APK. Historical v5.7.0 evidence: first tag run `51718249529` failed before publication (`compileReleaseKotlin` OOM); CI-only heap override on `main` (`eb0706b`); `workflow_dispatch` run `51718958893` succeeded — signed stable `v5.7.0` published 2026-12-25 with APK/AAB/`SHA256SUMS`, verified (see [RELEASE_HISTORY.md](development/RELEASE_HISTORY.md) and the ledger). `v5.6.0` signed stable published 2026-12-12. v5.7.2 release prep/verification green; Release run `51965523292` and Android CI run `51965517440` succeeded, published assets/checksums/signature/Firebase resources verified, and the published APK updated the POCO F5 with `install -r` (data preserved). v5.8.0 release prep green; Release run `52059278202` (push tag `v5.8.0`) and Android CI run `52059274197` succeeded, published signed assets/checksums/signature/Firebase resources verified, and the published APK updated the POCO F5 with `install -r` (data preserved). v5.9.0 release prep and local release build green; Release run `52218400510` (push tag `v5.9.0`) succeeded, published signed assets/checksums/signature/Firebase resources verified (publication `2026-12-28T03:45:05Z`), and the targeted device pass used the configured debug 5.9.0 build, recorded in [RELEASE_HISTORY.md](development/RELEASE_HISTORY.md). v5.10.0 release green on the version-bumped tree; Release run `52228008261` (push tag `v5.10.0`, ~5m 47s) succeeded, published signed assets/checksums/signature/Firebase resources verified (publication `2026-12-28T05:04:18Z`), release-signed APK not installed over the phone's debug-signed 5.9.0/22 (different key; no uninstall/data clear) |
| 7. Device / manual | Real UI, IME, notifications, SAF pickers, external intents, accessibility, visual review | Checklist in [Device and manual testing](#device-and-manual-testing) on a physical device or emulator | **v5.14.0 Milestone 7 device/Compose pass pending** (the new History analytics screen, chart, bottom sheet and local-only preference persistence were not exercised on a device/emulator; duration/power/temperature/quality intentionally omitted). **v5.13.0 targeted emulator UI pass completed** on 2026-12-30 on `emulator-5554` (Android 17; pre-bump debug APK 27,024,358 bytes with the same Milestone 6 code, sample dataset): ownership/BaaS/petrol form edit/save, Dashboard/Analysis estimated savings cards, Settings solar 0–100% validation and persistence, clean logcat (no FATAL/ANR); screenshots under `.opencode/screenshots/`. Full device acceptance for Milestone 6 remains pending. **v5.12.0 device/Compose pass pending** (new reserve Settings field, Dashboard/Analysis/forecast/Trip range displays; on-phone debug 5.10.0/23 signature differs from release v5.11.0 and no uninstall/data clear was performed). Existing targeted smoke passes on the POCO F5 plus a configured debug-build pass on 2026-12-24 (`fleetpulse-b9735`) covering real Google sign-in, deployed rules/indexes, same-device owner/editor sharing lifecycle, and restore/delete guards; configured release-signed v5.7.0 build completed real Google sign-in on 2026-12-25 after release SHA-1/SHA-256 registration and `install -r` over the public release; the published v5.7.1 APK updated it with `install -r` preserving data and the signed-in session; the published v5.7.2 APK updated v5.7.1 with `install -r` preserving vehicles/data and launched without FATAL/ANR; the published v5.8.0 APK updated v5.7.2 with `install -r` preserving vehicles/data and launched without FATAL/ANR. v5.9.0 configured debug build updated 5.8.0 on the POCO F5 (`25ab73eb`) with `install -r` preserving data; targeted device verification covered Battery Calibration Status, Quick Entry lower-voltage Full Charge warning and **Review Battery Calibration** action, lower-voltage Full Charge save, conflict explanation, confirmed adaptive 100% update with lower/middle points unchanged, partial-charge non-promotion, and clean logcat, then test rows/curve were removed. The published release-signed v5.10.0 APK was verified offline (checksums/v2 signature/Firebase resources) but not installed because the on-phone 5.9.0/22 package is debug-signed with a different key (no uninstall/data clearing). On 2026-12-29 a fresh pre-bump 5.10.0/23 debug APK carrying the v5.11.0 code installed with `install -r` (package absent), completed onboarding, rendered Home empty state and About **You're up to date (5.10.0).**, passed manual **Check for updates**, had the unique update-check WorkManager job scheduled, and produced no FATAL/ANR; focus returned to OpenCode Mobile. **Full acceptance pass, two-device live refresh, deep-link/share-sheet hand-off, runtime viewer role, account deletion, individual device re-check of the four v5.7.2 fixes, device/manual checks of the v5.8.0 import picker/display labels, v5.10.0 payback UI flows, v5.11.0 Milestone 3 dialog/theme/tooltip/chip UI flows, and real newer-release in-app update download/verification/installer/unknown-sources flows still pending** |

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
| `AdaptiveCalibrationTest` | 16 | Confirmed Full Charge stays 100% with lower/out-of-order observations; partial never auto-promoted; single observation no auto-update; ≥2 consistent lower observations suggest only; confirmed adaptive update keeps lower/middle points; conflict rejection; missing curve; metered kWh authority; historical logs unchanged; Full→Partial→Full intervals; Ride-only exclusion; genuine ERROR invalidation; original-reference reset on manual top change |
| `BatterySocTest` | 6 | Optional dashboard SoC support, 0–100 validation, full-charge rule, energy derivation |
| `BreakEvenTest` | 14 | Actual-use payback arithmetic (running-cost difference × logged daily average), battery-wear non-double-count, guards, tariff resolution, legacy horizon ignored |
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
| `RangeRecommendationTest` | 11 | Shared reserve math/default/clamp, unavailable data, EV health/recent efficiency, calibrated-voltage SoC, ICE last-full-tank/partial refills, no double subtraction, cross-module consistency, reserve-aware TripEstimator (Milestone 5) |
| `OwnershipCostTest` | 19 | Conventional/BaaS ownership payback and savings, rented battery excluded from BaaS upfront, deposit/subscription frequency/duration, replacement responsibility/share, missing-input incomplete labels, labelled default period, editable recalculation, solar split/zero direct payment/all-solar guard, legacy BEP identity and solar blended payback (Milestone 6, v5.13.0) |
| `HistoryAnalyticsTest` | 10 | EV sample analytics, duplicate/mutation safety, date-range filtering, ICE interval accumulation/partial allocation, provisional efficiency, partial-charge equivalent cycles/open interval, incomplete sessions/missing values, session-type filters, metadata parsing/default alignment, range-key fallback (Milestone 7, v5.14.0) |
| `TripEstimatorTest` | 12 | Verified → all-time → rated basis, charge status, missing inputs/tariff |
| `UsageImportTest` | 13 | Usage-log JSON validation, vehicle selection restriction, v2 explicit fill-type provenance, legacy v1 compatibility, invalid/duplicate reporting, no mutation of history |
| `VehicleDisplayIdentityTest` | 3 | Canonical owner/member display-reference consistency, sync-ID preference/fallback, stable unnamed/unknown labels |
| `VehicleConfigImportTest` | 24 | AI prompt/schema parity, strict JSON validation, editable provenance/review, duplicate detection, manual fallback |
| `VehicleSpecsTest` | 6 | Vehicle-specific plausible range, partial-fill scaling, fallback, 5–10 partial sequences |
| `VerificationSuiteTest` | 1 | Executes the in-app parity suite so UI reference failure fails CI |
| `data/backup/BackupManagerTest` | 22 | Current/legacy backup round-trips, null semantics, legacy web-state import, rejection, reserve default/round-trip, Milestone 6 ownership/solar optional fields and legacy defaults |
| `data/backup/BackupV7Test` | 6 | Backup v7 parts/schedules round-trip, legacy fallback, validation |
| `data/db/MaintenanceCategoryTest` | 4 | Oil Change default, legacy backfill, custom order, dedupe |
| `data/repo/VehicleCatalogSearchTest` | 28 | Catalogue normalisation, token matching (including bounded typo tolerance and alphabetical-only fuzzy tokens), ranking, manufacturer filter, Batch 5/Rizta search |
| `data/repo/VehicleReferenceRepositoryTest` | 10 | Reference parsing/caching |
| `data/update/AppUpdateRepositoryTest` | 12 | Update/up-to-date/offline/HTTP/rate-limit/invalid states, throttling/cache replay |
| `data/update/AppVersionTest` | 7 | Semantic-version parsing, ordering, prereleases |
| `data/update/UpdateMetadataParserTest` | 14 | Stable-only metadata, malformed JSON, URL allow-list, truncation, official manifest-asset extraction, legacy release without manifest, untrusted manifest asset rejection |
| `data/update/UpdateManifestParserTest` | 12 | Schema v1 validation: package/version/tag identity, positive `versionCode`, version-code authority over version names, official APK/page URLs, size/checksum bounds, mandatory flag, capped notes, malformed JSON, artifact conversion |
| `data/update/AppUpdateManifestRepositoryTest` | 8 | Manifest fetch/evaluation, cached manifest re-evaluation by installed `versionCode`, newer cached manifest, tag mismatch rejection, manifest network/server failure caching, legacy release-page fallback, untrusted asset URL rejection before fetch |
| `data/update/UpdateApkDownloaderTest` | 19 | Resumable download/range continuation, verified final-file reuse, corrupt/mismatched file deletion, SHA-256/signer/package/version/minSdk rejection, non-newer/invalid-size pre-network guards, obsolete-file cleanup, progress percent/Content-Range/SHA helpers, Home notes summary and dismiss key |
| `support/FeedbackSupportTest` | 12 | Support links/UPI/email, opt-outs, redaction, URL capping, diagnostics builders |
| `ui/screens/AiCalibrationPromptTest` | 4 | Voltage-scaled prompt range and JSON contract |
| `ui/screens/CalibrationImportTest` | 7 | Imported calibration-curve cleaning rules |
| `ui/screens/CalibrationTemplatesTest` | 11 | Standard 16S/13S NMC templates |
| `ui/screens/DashboardPresentationTest` | 5 | Home attention policy, honest low-data rows, mileage guidance |
| `ui/screens/QuickEntryDialTest` | 5 | Speed-dial ordering, primary nearest thumb, last-used highlight, unavailable options, empty-fleet fallback |
| `ui/screens/WizardStepNavigationTest` | 9 | Wizard step-tab reachability, manual-entry navigation and reference-bar items |
| `ui/screens/TripVehicleChipsTest` | 4 | Trip vehicle-chip selected index, overflow summary and availability labels |
| `ui/theme/ThemeStatusColorsTest` | 2 | Light/dark status palette selection and tone semantics |
| `data/backup/BackupV8SyncTest` | 5 | v8 sync metadata round-trip/filtering/legacy v7 compatibility, `sharedVehicleId` round-trip, optional full-charge/calibration metadata round-trip and legacy defaults |
| `data/sync/SyncEngineTest` | 14 | first guest upload, existing cloud download, merge/duplicate adoption, offline create/retry, lost-response idempotency, multi-device, log conflict copy, delete-vs-edit, local delete wins, structural merge, clock skew, interruption, account isolation, orphan child deferral |
| `data/sync/SyncEntityMapperTest` | 7 | entity/payload mapping, canonical JSON/hash, three-way merge, null preservation, optional full-charge/calibration metadata mapping and legacy defaults, Milestone 5 settings reserve encode/decode/legacy/invalid fallback, Milestone 6 ownership/solar round-trip/legacy/invalid fallback |
| `data/sync/SyncManagerTest` | 11 | initial local/cloud decisions including empty-account first-sync shared discovery and settings excluded from fresh-install local/cloud counts, sign-out, account switch, deleted-account detach, disable, failure/retry, pending count, restored shared reconciliation |
| `data/sync/SyncRestorePlannerTest` | 8 | restore stable IDs/ownership, dropped-row tombstones, fixed settings, account isolation, legacy shared restore `UNVERIFIED` placeholders/visibility/account isolation |
| `data/sync/SyncVisibilityTest` | 2 | signed-in visibility filtering vs guest full dataset |
| `auth/AuthFoundationTest` | 5 | Firebase config detection/partial-resource gating, guest-only unavailable repository, account labels and user-safe error text |
| `auth/FirebaseAuthRepositoryTest` | 15 | Google sign-in success/cancel/missing-account/network/invalid/expired/config failures, session restore/reuse, concurrent duplicate prevention, sign-out local-data preservation, deletion reauth/cloud-cleanup ordering |
| `data/sync/SharingTest` | 28 | Share existing vehicle/history preservation, invitation accept/editor/viewer roles/attribution, concurrent entries, removal and offline pending preservation, expired/revoked/reused/duplicate invitations, atomic ownership transfer, stop sharing, invitation codec, safe attribution fallback, same-device multi-account visibility/isolation, restored shared revocation/active reconciliation, guest/cloud download adoption, pure-download no-membership reconciliation, shared calibration propagation and owner-only write rejection |
| **Total** | **555** | 55 files in FleetPulse 5.16.0 (verified 2027-01-01; adds 4 `VehicleCatalogSearchTest` cases to the 551/55 v5.15.0 Milestone 8 tree); 541 / 53 in FleetPulse 5.14.0 (verified 2026-12-31; adds `HistoryAnalyticsTest` 10); 531 / 52 in v5.13.0 (verified 2026-12-30; 510 / 51 in v5.12.0 on 2026-12-29; 498 / 50 in v5.11.0; 456 / 47 at Milestone 3 alone on 2026-12-28/29; 448 / 45 in v5.10.0 release 2026-12-28; 443 at v5.9.0 release; 425 / 44 at v5.8.0 release; 417 / 43 at v5.7.2 release; 408 at v5.7.1 release; 384 / 42 after Release 2; 346 / 36 after Release 1; 254 / 26 files at v5.6.0) |

## Instrumented tests

`app/src/androidTest/java/com/fleetpulse/app/data/db/MigrationTest.kt` contains
nine AndroidJUnit4/Room `MigrationTestHelper` tests; **9/9 passed** on
`emulator-5554` (Android 17) on 2026-12-30, including v11→v12, v5.12.0
v12→v13 and v5.13.0 v13→v14:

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
6. `migrate10To11_preservesSharedMembershipAndAllowsPerAccountRows` — runs
   `MIGRATION_10_11`, preserves the existing shared membership row and sync
   metadata, validates the composite primary key `(vehicleSyncId, memberUid)`
   by inserting a second account row for the same vehicle, and validates
   exported `11.json`.
7. `migrate11To12_preservesCurvesAndAddsCalibrationMetadataDefaults` — runs
   `MIGRATION_11_12`, preserves existing vehicles/usage/calibration curves and
   historical rows, verifies null/default metadata (`calibrationRevision = 0`),
   and validates exported `12.json`. Passed on `emulator-5554` on 2026-12-28
   (7/7 total).
8. `migrate12To13_addsReservePercentWithDefaultAndKeepsSettings` — runs
   `MIGRATION_12_13`, preserves existing settings (including custom
   `lowEfficiencyWarningPct`) and history, verifies `reservePercent` defaults
   to `15.0`, and validates exported `13.json`. Passed in the 9/9 suite on
   `emulator-5554` on 2026-12-30.
9. `migrate13To14_addsOwnershipAndSolarDefaultsAndPreservesExistingData` — runs
   `MIGRATION_13_14`, preserves existing vehicle/settings/usage data, verifies
   conventional ownership, null assumptions and disabled solar defaults, and
   validates exported `14.json`. Passed in the 9/9 suite on `emulator-5554`
   on 2026-12-30.

```bash
./gradlew :app:connectedDebugAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.class=com.fleetpulse.app.data.db.MigrationTest
```

Specified schema JSON files are exposed to `androidTest` via
`sourceSets["androidTest"].assets.srcDir("$projectDir/schemas")`. The ledger
records the latest run result: 2026-12-30 **9 tests, 0 failures/errors/skipped**
on `emulator-5554` (Android 17), including v12→v13 and v13→v14. They require
a connected device or emulator and are not part of `scripts/verify.sh` or
standard Android CI; the manual `Android Extended CI` workflow runs
`MigrationTest` on an API 35 emulator. **Use the emulator rather than the
primary phone for connected runs:** on 2026-12-24 a Gradle connected run
targeting the POCO F5 failed with `INSTALL_FAILED_DUPLICATE_PACKAGE` and its
cleanup uninstalled the phone app, resetting local data (cloud data was intact;
the debug APK was reinstalled with `install -r`). There are no instrumented
Compose/UI tests.

### Firestore Security Rules tests

`firestore-tests/rules.test.js` contains **26 tests** (12 Release 2, 13 Release 3 shared, and 1 v5.13.0 Milestone 6 ownership/petrol/solar validation test; the existing payload and full-payload expression-budget tests also cover reserve and Milestone 6 fields): 12 Release 2 tests
(static audit, unauthenticated/cross-account denial, unknown paths/IDs, valid
documents in all eight personal collections, envelope/payload validation
including optional full-charge/calibration metadata fields and type/range
denials, revision/immutability updates,
tombstones/fixed settings exception, owner hard delete, and a full vehicle
payload create/archive-update test exercising the rules expression budget on
personal and shared roots) plus 13 Release 3 shared tests (non-member denial, atomic owner share,
owner share transaction reading absent root/own membership, invitation
acceptance transaction reading invitation/own absent membership,
accept/expiry/email/role/revocation/duplicate membership, viewer
read-only/editor own-record/owner-only writes, cross-vehicle/spoofed fields/
revisions, member management and immediate removal, atomic ownership transfer,
stop sharing/re-enable, member-readable append-only audit log, collection-group
membership privacy, and owner listing/counting every personal collection).
Latest local run: 2026-12-30 against the local Firestore emulator with
`@firebase/rules-unit-testing` 6.0.0 and `firebase-tools` 13.35.1 (Java 17
compatible): **26 passed, 0 failed**. These v5.13.0 rules (including
reserve/ownership/petrol/solar validation and expression-budget coverage) were
**not deployed** in this pass. The deployed ruleset remains the 2026-12-28
baseline, verified byte-identical to the then-local `firestore.rules`
(39,713 bytes, ruleset `1713642f-abcd-4504-a3c2-c5a199d4feb0`, SHA-256
`72b53825a888c4e38e5c55de4b9bd24b467be72a97378f16a9edaf231bd43635`). Run with
`cd firestore-tests && npm install --no-audit --no-fund && npm test`. Standard
CI stays JVM-only; the manual `Android Extended CI` workflow runs this suite
with Node 24 against the local emulator without credentials. The
previous 2026-12-26 ruleset was `3ac52529-8867-41c5-a68a-a05ea5750a33`
(38,655 bytes, SHA-256
`aad8e336e6b5a0bf57d6e9cbf322bad6e02d584ae94591d7f8c6ec869bc5f3b5`); the
2026-12-24 ruleset was `5696f5f5-9ac9-4dfa-a1f3-fb2d6eb2fe31` (40,825 bytes).

## Build, CI and release validation

### CI-first policy and local fallback

GitHub Actions is the primary verification environment for FleetPulse. On the
phone-hosted POCO F5, routinely avoid local `./scripts/verify.sh`,
`./gradlew :app:testDebugUnitTest`, `./gradlew :app:lintDebug`,
`./gradlew :app:assembleDebug`, full compilation, and simultaneous builds; the
phone is for editing, Git, lightweight checks and targeted device smoke.
Local builds remain supported for offline work, CI-unavailable troubleshooting,
release/signing checks, desktop clones, and explicit requests. A green CI run
is the reusable evidence; do not duplicate it locally by habit.

Local fallback command:

```bash
./scripts/verify.sh   # ./gradlew --no-daemon :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```

`verify.sh` forwards extra arguments to Gradle (CI passes runner heap/worker
overrides and `--build-cache`); it checks that Java and an Android SDK are
configured and does not validate vehicle-reference assets or run connected
tests. Full local commands, toolchain versions, arm64 AAPT2 override and memory
notes are in [DEVELOPMENT.md](DEVELOPMENT.md#build-and-verify). When working on
reference data offline, validate both copies and their mirror before
committing (also packaged as `./scripts/check-reference-assets.sh`):

```bash
python3 vehicle-reference/scripts/validate_database.py
python3 app/src/main/assets/vehicle-reference/scripts/validate_database.py
diff -rq vehicle-reference app/src/main/assets/vehicle-reference
```

### Android CI (`.github/workflows/android-ci.yml`)

- Triggers on `push` to `main`, pull requests targeting `main`, and
  `workflow_dispatch`; permissions are `contents: read`. Concurrency cancels
  superseded runs for the same ref, and the job timeout is 30 minutes.
- Runner: `ubuntu-latest`, Temurin JDK 17, Android SDK packages
  `platform-tools`, `platforms;android-35`, `build-tools;35.0.0`, and
  `gradle/actions/setup-gradle` for dependency/build caching. No path filters
  are used so required checks and reference validation always run and cannot
  be skipped by changed-file heuristics.
- Steps:
  1. `./scripts/check-reference-assets.sh` validates both vehicle-reference
     copies with `validate_database.py` and checks recursive byte parity.
  2. `./scripts/verify.sh` runs the single CI-parity Gradle invocation
     (`:app:testDebugUnitTest :app:lintDebug :app:assembleDebug`) without
     duplicating tasks, passing runner overrides
     `-Dorg.gradle.jvmargs="-Xmx4g -Dfile.encoding=UTF-8"`,
     `-Pkotlin.daemon.jvmargs=-Xmx3g`, `--max-workers=2`, `--build-cache`.
     Committed `gradle.properties` stays phone-tuned.
- Failure reporting: `scripts/ci-summary.py` writes a workflow run summary with
  reference/verification outcomes, JUnit totals and failed test names, lint
  error/warning counts and error locations, and next steps. Test HTML/XML and
  lint HTML/XML/TXT reports are retained even on failure as
  `fleetpulse-test-lint-reports-<run-id>-<sha>` (7 days).
- Debug APK: `fleetpulse-debug-apk-<run-id>-<sha>` (7 days) is uploaded only
  after the verification step succeeds; it is never reported when the build or
  tests failed. Upload happens immediately after verification so a later
  report/summary problem cannot discard an already-built APK.
- **Guest-only and read-only:** standard CI uses no Firebase config, signing
  secrets or repository secrets; fork PRs never need secrets; no release
  build, signing or publishing runs. The debug APK is guest-only and
  debug-signed by the ephemeral runner.
- **No emulator, connected/instrumented device tests, release build, or
  publishing runs in standard CI.**

#### Interpreting a CI failure

- **Reference-data validation failed:** run
  `./scripts/check-reference-assets.sh` locally; fix the validator error or
  sync the bundled asset mirror (`gradle syncVehicleReferenceAssets` or copy
  the root dataset) and commit both sides.
- **JVM tests failed:** open the summary and
  `fleetpulse-test-lint-reports-<run-id>-<sha>`; failed test names and
  `app/build/test-results/testDebugUnitTest/TEST-*.xml` identify the suite.
- **Lint failed:** fix reported errors; lint HTML/XML/TXT is in the reports
  artifact and the `Run CI verification` log.
- **Compile/configuration failed:** no JUnit/lint reports may exist; read the
  Gradle error in the `Run CI verification` step log.
- **Missing APK:** expected when verification failed (the artifact is not
  uploaded or advertised); fix the failure and push a new commit.
- **Artifact expired (after 7 days):** manually trigger
  `gh workflow run android-ci.yml --ref main` and download the fresh run.
- **Manual trigger:** use the Actions UI **Run workflow** or
  `gh workflow run android-ci.yml --ref <branch>`.

#### Downloading and installing the CI debug APK

```bash
gh run list --workflow android-ci.yml --limit 5
gh run view <run-id>   # shows exact artifact name: fleetpulse-debug-apk-<run-id>-<sha>
gh run download <run-id> \
  --name fleetpulse-debug-apk-<run-id>-<full-commit-sha> \
  --dir /tmp/fleetpulse-ci-apk
adb -s "$ANDROID_SERIAL" install -r /tmp/fleetpulse-ci-apk/app-debug.apk
```

The CI APK is guest-only and signed by the runner's debug key, so `install -r`
over a differently signed debug install fails with a signature mismatch. Use
an emulator/second device, build locally with the matching keystore, or ask
the user before any uninstall/data clear.

### Android Extended CI (`.github/workflows/android-extended.yml`)

Manual-only (`workflow_dispatch`) extended checks for things intentionally
kept out of standard CI:

- **Firestore rules emulator tests:** Node 24 + JDK 17, `npm ci`, then
  `npm test` against the local Firestore emulator (no credentials or
  `google-services.json`; tests the real `firestore.rules`).
- **Instrumented Room migration tests:** installs API 35 x86_64 emulator
  packages, creates an AVD, boots headlessly, runs `:app:connectedDebugAndroidTest`
  for `com.fleetpulse.app.data.db.MigrationTest`, and uploads connected reports
  as `fleetpulse-connected-reports-<run-id>-<sha>` (7 days). Emulator boot
  depends on runner virtualization availability.
- This workflow is opt-in, has read-only permissions and requires no secrets.
  It does **not** run on PRs/pushes and does not verify the physical POCO F5 or
  real UI/IME/notifications/SAF/toast/accessibility flows; those still require
  targeted device or local emulator testing per
  [DEVELOPMENT.md](DEVELOPMENT.md#manual-device-testing).

### Release workflow (`.github/workflows/release.yml`)

- Triggers on pushing a `v*` tag or manual `workflow_dispatch` with an existing
  tag. It checks that the tag matches `v<major>.<minor>.<patch>` (optional
  suffix), matches `versionName` in `app/build.gradle.kts`, exists locally, and
  otherwise fails without publishing.
- **Firebase config gate (v5.7.1+):** the workflow requires the encrypted
  `FIREBASE_GOOGLE_SERVICES_JSON` secret before building. It fails if the secret
  is missing, writes it only to the gitignored `app/google-services.json` on
  the ephemeral runner, validates that the config contains one
  `com.fleetpulse.app` client with a Firebase app ID, Android API key, and Web
  OAuth client (`client_type: 3`), and verifies the built APK (signed release
  or debug fallback) contains `google_app_id` and `default_web_client_id`.
  Never print the config or fall back to a guest-only release.
- Signing is opt-in via four secrets: `FLEETPULSE_KEYSTORE_BASE64`,
  `FLEETPULSE_KEYSTORE_PASSWORD`, `FLEETPULSE_KEY_ALIAS`,
  `FLEETPULSE_KEY_PASSWORD`. `app/build.gradle.kts` also accepts the equivalent
  local file/password environment variables.
- **Signed path:** runs `:app:testDebugUnitTest`, `:app:lintRelease`,
  `:app:assembleRelease`, `:app:bundleRelease`, verifies the release APK with
  `apksigner`, confirms the Firebase string resources with `aapt2`, prepares
  `FleetPulse-<version>-release.apk` and `.aab` plus `SHA256SUMS`, and
  publishes the GitHub Release with `--latest`. Because the committed
  `gradle.properties` is tuned for phone-hosted builds, each CI build path
  overrides the runner heaps on the command line: standard Android CI uses
  `-Xmx4g` Gradle / `-Xmx3g` Kotlin with `--max-workers=2`, and the release
  workflow uses `-Dorg.gradle.jvmargs="-Xmx4g -Dfile.encoding=UTF-8"` and
  `-Pkotlin.daemon.jvmargs=-Xmx4g`; the committed local defaults stay unchanged.
- **Manual dispatch semantics:** `workflow_dispatch` runs the workflow file from
  the selected ref (normally `main`) and checks out the requested tag. The
  generated release notes use `git rev-parse HEAD` so they record the tag
  commit rather than the dispatch branch's `GITHUB_SHA`.
- **Unsigned/fallback path:** runs `:app:testDebugUnitTest`, `:app:lintDebug`,
  `:app:assembleDebug`, verifies the debug APK with `apksigner` and its Firebase
  resources with `aapt2`, publishes `FleetPulse-<version>-debug.apk` +
  `SHA256SUMS` as a clearly labelled **Development debug build** prerelease.
  It never claims to be production-signed and is not selected as `latest`; it
  still requires the Firebase config secret.
- Existing releases are not recreated if the tag's release already exists.
  The workflow uses the default `GITHUB_TOKEN` with `contents: write`.

### Current stable release verification (v5.14.0, checked 2026-12-31)

- GitHub Releases API `latest` at the post-release check: `v5.14.0`, draft
  `false`, prerelease `false`, published `2026-12-31T02:59:15Z`.
- Release page:
  <https://github.com/tejasmachchhar/FleetPulse/releases/tag/v5.14.0>
- Direct APK:
  <https://github.com/tejasmachchhar/FleetPulse/releases/download/v5.14.0/FleetPulse-5.14.0-release.apk>
  — 4,994,577 bytes; AAB 10,042,236 bytes.
- Published assets: `FleetPulse-5.14.0-release.apk` (SHA-256
  `873e706e5cede191225a823a6ad3d790816691dd95eb54b1c057eff0817c4cc2`),
  `FleetPulse-5.14.0-release.aab` (SHA-256
  `ed19df365f4e44551b92d0c1ef9b93f88a631e62ca68c485336c553b45d0e996`),
  `update-manifest.json` (1,729 bytes, SHA-256
  `aca1224197505c1026f93501f434055bf1259914ec13ed4a99c56358c52dd139`), and
  `SHA256SUMS` (283 bytes, SHA-256
  `9802f8faac273dba4ed37749a3cde7ba7b79e311a71782775c4ddeb279bd2416`).
- Downloaded all assets to `/tmp/opencode/release-5.14.0` and ran
  `sha256sum -c SHA256SUMS`; the APK, AAB, and `update-manifest.json` all
  matched. `apksigner verify --verbose --print-certs` passed with APK Signature
  Scheme v2 (v1/v3/v3.1/v4 false) and signer `CN=FleetPulse Release` (`SHA-256
  eb501a2dd0bfba88f5266691fa652835bf8f2dd8507cb5ef3b49d478f52b9bb1`), the same
  signing key as 5.5.0–5.13.0. `aapt2 dump resources` confirmed the published
  APK contains `string/google_app_id` and `string/default_web_client_id`;
  `aapt2 dump badging` reported package `com.fleetpulse.app` version `5.14.0` /
  versionCode `27`.
- `update-manifest.json`: `schemaVersion` 1, `packageName` `com.fleetpulse.app`,
  `versionName` `5.14.0`, `versionCode` `27`, official `apkUrl`
  <https://github.com/tejasmachchhar/FleetPulse/releases/download/v5.14.0/FleetPulse-5.14.0-release.apk>
  and `htmlUrl` <https://github.com/tejasmachchhar/FleetPulse/releases/tag/v5.14.0>,
  `apkSizeBytes` `4994577` and `apkSha256`
  `873e706e5cede191225a823a6ad3d790816691dd95eb54b1c057eff0817c4cc2` matching
  the downloaded APK, `publishedAt` `2026-12-31T02:59:00Z`, `mandatory` `false`,
  and a 1,200-character `releaseNotes` field (CHANGELOG 5.14.0 excerpt truncated
  to 1,200 characters ending in `…`). The manifest's own SHA-256 is included in
  `SHA256SUMS`.
- Tag `v5.14.0` is annotated (tag object
  `2742f2564fa099c66ad0fefddec0a901a9bb249d`) and points at release commit
  `c3e2e1efb536a5e160055ff3c9c2817a6dc2749e` (`docs(release): prepare FleetPulse
  5.14.0`). Android CI run `52889745554` (push `main`, 02:54:04Z–02:58:12Z,
  ~4m 8s) succeeded; Release workflow run `52889754663` (push tag `v5.14.0`,
  02:54:08Z–02:59:18Z, ~5m 10s) succeeded and published the signed stable
  release with `--latest`. The release body matches the CHANGELOG 5.14.0
  section and records release commit
  `c3e2e1efb536a5e160055ff3c9c2817a6dc2749e`.
- Device verification: the published release-signed APK was verified offline but
  not installed on the POCO F5 (`127.0.0.1:5555`, Android 17), whose existing
  debug package has a different signing key; no uninstall or data clearing was
  performed. Milestone 7 JVM/lint/build verification is recorded above; the
  Compose/device UI pass for the new History analytics screen, chart, filter
  sheet and local preference persistence and full device acceptance remain
  pending. No rules deployment was performed (no rules change). Published
  `v5.13.0` and all earlier tags/assets remain unchanged.

### Previous stable release verification (v5.13.0, checked 2026-12-31)

- GitHub Releases API `latest` at the post-release check: `v5.13.0`, draft
  `false`, prerelease `false`, published `2026-12-31T00:33:26Z`.
- Release page:
  <https://github.com/tejasmachchhar/FleetPulse/releases/tag/v5.13.0>
- Direct APK:
  <https://github.com/tejasmachchhar/FleetPulse/releases/download/v5.13.0/FleetPulse-5.13.0-release.apk>
  — 4,961,805 bytes; AAB 9,935,237 bytes.
- Published assets: `FleetPulse-5.13.0-release.apk` (SHA-256
  `4cbca4bc7bd3d18025f933c14769013c7c44ea8fd158f0544ed5a5ace4502fb8`),
  `FleetPulse-5.13.0-release.aab` (SHA-256
  `76ff54f4d3911cdac9b12e3e97855d8b9b5c7550fd191edcb6e7871b1d47061e`),
  `update-manifest.json` (1,729 bytes, SHA-256
  `e062f066a8ae4c59856ca22241d9c98220774c79b4eec49dfb0209406a6fa1f0`), and
  `SHA256SUMS` (283 bytes, SHA-256
  `5e94d61b6296507336d3c1f92071143e3e39e9cdb9622389a47da56776bffbcc`).
- Downloaded all assets to `/tmp/opencode/release-5.13.0` and ran
  `sha256sum -c SHA256SUMS`; the APK, AAB, and `update-manifest.json` all
  matched. `apksigner verify --verbose --print-certs` passed with APK Signature
  Scheme v2 (v1/v3/v3.1/v4 false) and signer `CN=FleetPulse Release` (`SHA-256
  eb501a2dd0bfba88f5266691fa652835bf8f2dd8507cb5ef3b49d478f52b9bb1`), the same
  signing key as 5.5.0–5.12.0. `aapt2 dump resources` confirmed the published
  APK contains `string/google_app_id` and `string/default_web_client_id`;
  `aapt2 dump badging` reported package `com.fleetpulse.app` version `5.13.0` /
  versionCode `26`.
- `update-manifest.json`: `schemaVersion` 1, `packageName` `com.fleetpulse.app`,
  `versionName` `5.13.0`, `versionCode` `26`, official `apkUrl`
  <https://github.com/tejasmachchhar/FleetPulse/releases/download/v5.13.0/FleetPulse-5.13.0-release.apk>
  and `htmlUrl` <https://github.com/tejasmachchhar/FleetPulse/releases/tag/v5.13.0>,
  `apkSizeBytes` `4961805` and `apkSha256`
  `4cbca4bc7bd3d18025f933c14769013c7c44ea8fd158f0544ed5a5ace4502fb8` matching
  the downloaded APK, `publishedAt` `2026-12-31T00:33:08Z`, `mandatory` `false`,
  and a 1,201-character `releaseNotes` field (1,200-character capped CHANGELOG
  5.13.0 excerpt ending in `…`). The manifest's own SHA-256 is included in
  `SHA256SUMS`.
- Tag `v5.13.0` is annotated (tag object
  `ed925ed7ab1609e97d249fbc04e4f9de7ef0d272`) and points at release commit
  `86deeac2589bbfd54ba5815102b3786bd075733a` (`docs(release): prepare FleetPulse
  5.13.0`). Android CI run `52870422601` (push `main`, 00:26:59Z–00:32:24Z,
  ~5m 25s) succeeded; Release workflow run `52870427996` (push tag `v5.13.0`,
  00:27:01Z–00:33:30Z, ~6m 29s) succeeded and published the signed stable
  release with `--latest`. The release body matches the CHANGELOG 5.13.0
  section and records release commit
  `86deeac2589bbfd54ba5815102b3786bd075733a`.
- Device verification: the published release-signed APK was verified offline but
  not installed on the POCO F5 (`127.0.0.1:5555`, Android 17), whose existing
  debug package has a different signing key; no uninstall or data clearing was
  performed. Targeted Milestone 6 emulator UI pass (pre-bump debug APK with the
  same code), connected `MigrationTest` 9/9, and local rules suite 26/26 were
  recorded above; rules deployment and full device acceptance remain pending.
  Published `v5.12.0` and all earlier tags/assets remain unchanged.

### Previous stable release verification (v5.12.0, checked 2026-12-30)

- GitHub Releases API `latest` at the post-release check: `v5.12.0`, draft
  `false`, prerelease `false`, published `2026-12-30T00:40:00Z`.
- Release page:
  <https://github.com/tejasmachchhar/FleetPulse/releases/tag/v5.12.0>
- Direct APK:
  <https://github.com/tejasmachchhar/FleetPulse/releases/download/v5.12.0/FleetPulse-5.12.0-release.apk>
  — 4,929,041 bytes; AAB 9,859,457 bytes.
- Published assets: `FleetPulse-5.12.0-release.apk` (SHA-256
  `2f64eb754f77e0917ba627df6ab425bf38a22051fa72392b3150b464aef9843f`),
  `FleetPulse-5.12.0-release.aab` (SHA-256
  `e7d974343b517246a40c81e28eb9766e668effc11925473f769b13038eb557a1`),
  `update-manifest.json` (1,732 bytes, SHA-256
  `f24c8b82d34437e8ff4de0506afb5bf45897f958595be6a425b09c748d5634fc`), and
  `SHA256SUMS` (283 bytes, SHA-256
  `d288eb2a362cd6e463680ed524219666ccb54e37391dc0a32828ed6bd3e3fe21`).
- Downloaded all assets to `/tmp/opencode/release-512` and ran
  `sha256sum -c SHA256SUMS`; the APK, AAB, and `update-manifest.json` all
  matched. `apksigner verify --verbose --print-certs` passed with APK Signature
  Scheme v2 (v1/v3/v3.1/v4 false) and signer `CN=FleetPulse Release` (`SHA-256
  eb501a2dd0bfba88f5266691fa652835bf8f2dd8507cb5ef3b49d478f52b9bb1`), the same
  signing key as 5.5.0–5.11.0. `aapt dump resources` confirmed the published
  APK contains `string/google_app_id` and `string/default_web_client_id`;
  `aapt dump badging` reported package `com.fleetpulse.app` version `5.12.0` /
  versionCode `25`.
- `update-manifest.json`: `schemaVersion` 1, `packageName` `com.fleetpulse.app`,
  `versionName` `5.12.0`, `versionCode` `25`, official `apkUrl`
  <https://github.com/tejasmachchhar/FleetPulse/releases/download/v5.12.0/FleetPulse-5.12.0-release.apk>
  and `htmlUrl` <https://github.com/tejasmachchhar/FleetPulse/releases/tag/v5.12.0>,
  `apkSizeBytes` `4929041` and `apkSha256`
  `2f64eb754f77e0917ba627df6ab425bf38a22051fa72392b3150b464aef9843f` matching
  the downloaded APK, `publishedAt` `2026-12-30T00:39:49Z`, `mandatory` `false`,
  and a 1,200-character `releaseNotes` field (the stripped CHANGELOG 5.12.0
  excerpt was exactly 1,200 characters, so the workflow's >1,200 truncation
  branch did not append `…`; the app parser still caps oversized notes with
  `…`). The manifest's own SHA-256 is included in `SHA256SUMS`.
- Tag `v5.12.0` is annotated (tag object
  `a85c7bc6c4b0c98c9c9932bf8b60779fcf351041`) and points at release commit
  `5d56ecb96c6f87a87e6b02747f8214b0b37d590a` (`chore(release): version 5.12.0`).
  Android CI run `52646820982` (push `main`, 00:33:41Z–00:38:03Z, ~4m 22s)
  succeeded; Release workflow run `52646835781` (push tag `v5.12.0`,
  00:33:47Z–00:40:03Z, ~6m 16s) succeeded and published the signed stable
  release with `--latest`. The release body matches the CHANGELOG 5.12.0
  section and records release commit `5d56ecb96c6f87a87e6b02747f8214b0b37d590a`.
- Device verification: the published release-signed APK was verified offline but
  not installed on the POCO F5 (`127.0.0.1:5555`, Android 17), whose existing
  debug 5.10.0/23 package has a different signing key; no uninstall or data
  clearing was performed. Connected `MigrationTest` v12→v13, updated Firestore
  rules emulator tests, rules deployment, and device/Compose UI flows for the
  reserve setting and range cards remain pending. Published `v5.11.0` and all
  earlier tags/assets remain unchanged.

### Previous stable release verification (v5.11.0, checked 2026-12-29)

- GitHub Releases API `latest` at the post-release check: `v5.11.0`, draft
  `false`, prerelease `false`, published `2026-12-29T04:21:12Z`.
- Release page:
  <https://github.com/tejasmachchhar/FleetPulse/releases/tag/v5.11.0>
- Direct APK:
  <https://github.com/tejasmachchhar/FleetPulse/releases/download/v5.11.0/FleetPulse-5.11.0-release.apk>
  — 4,929,037 bytes; AAB 9,839,117 bytes.
- Published assets: `FleetPulse-5.11.0-release.apk` (SHA-256
  `5607df84b711c5e707b0e4266038b59a2fa235d16adc5483f0e7470f763f43e1`),
  `FleetPulse-5.11.0-release.aab` (SHA-256
  `938bb8dd0e7ed7e0a8ae872294d9f7a79478027459262ec57985b21eb0894d3e`),
  `update-manifest.json` (1,728 bytes, SHA-256
  `8078ded2ca21e794295f95e86b10bc90977199de3ecad23778187a87457f2916`), and
  `SHA256SUMS` (283 bytes, SHA-256
  `46e3526f6a2d73cdf51aa01173f82187c8398de7cd5e3fc67bf3d6a3335ec8d0`).
- Downloaded all assets to `/tmp/opencode/release-511` and ran
  `sha256sum -c SHA256SUMS`; the APK, AAB, and `update-manifest.json` all
  matched. `apksigner verify --verbose --print-certs` passed with APK Signature
  Scheme v2 (v1/v3/v3.1/v4 false) and signer `CN=FleetPulse Release` (`SHA-256
  eb501a2dd0bfba88f5266691fa652835bf8f2dd8507cb5ef3b49d478f52b9bb1`), the same
  signing key as 5.5.0–5.10.0. `aapt2 dump resources` confirmed the published
  APK contains `string/google_app_id` and `string/default_web_client_id`;
  `aapt2 dump badging` reported package `com.fleetpulse.app` version `5.11.0` /
  versionCode `24`.
- `update-manifest.json`: `schemaVersion` 1, `packageName` `com.fleetpulse.app`,
  `versionName` `5.11.0`, `versionCode` `24`, official `apkUrl`
  <https://github.com/tejasmachchhar/FleetPulse/releases/download/v5.11.0/FleetPulse-5.11.0-release.apk>
  and `htmlUrl` <https://github.com/tejasmachchhar/FleetPulse/releases/tag/v5.11.0>,
  `apkSizeBytes` `4929037` and `apkSha256`
  `5607df84b711c5e707b0e4266038b59a2fa235d16adc5483f0e7470f763f43e1` matching
  the downloaded APK, `publishedAt` `2026-12-29T04:21:08Z`, `mandatory` `false`,
  and a 1,201-character `releaseNotes` field (the 1,200-character truncated
  CHANGELOG 5.11.0 excerpt plus `…`; the app parser truncates oversized notes
  with `…`). The manifest's own SHA-256 is included in `SHA256SUMS`.
- Tag `v5.11.0` is annotated (tag object
  `9454577b949e5c87e282377a40a68ba271a1aa91`) and points at release commit
  `4128524fbc24c7457302ff8c7a416def0f73492b` (`chore(release): version 5.11.0`).
  Android CI run `52447002566` (push `main`, 04:13:23Z–04:16:46Z, ~3m 23s)
  succeeded; Release workflow run `52447002349` (push tag `v5.11.0`,
  04:13:24Z–04:21:15Z, ~7m 51s) succeeded: `Validate tag and version`,
  `Require Firebase configuration`, `Configure optional release signing`,
  `Build and verify signed release`, and `Prepare release assets` passed, the
  debug fallback was skipped, and the signed stable release was published with
  `--latest`. The release body matches the CHANGELOG 5.11.0 section and records
  release commit `4128524fbc24c7457302ff8c7a416def0f73492b`.
- Device verification: the POCO F5 (`127.0.0.1:5555`, Android 17) had the fresh
  pre-version-bump debug 5.10.0/23 build installed (with the Milestone 3 + 4
  code and a local debug signer different from `CN=FleetPulse Release`). The
  published release-signed APK was verified offline but not installed on the
  phone because updating over that debug package would require uninstalling or
  clearing data (not performed). The earlier debug smoke covered onboarding,
  Home empty state, About **You're up to date (5.10.0).**, manual **Check for
  updates**, WorkManager scheduling, clean logcat, and returned focus; real
  newer-release download/installer/unknown-sources and mandatory/dismissed
  flows plus Milestone 3 device UI flows remain device/manual pending.
  Historical published `v5.10.0` and earlier tags/assets remain unchanged.

### Previous stable release verification (v5.10.0, checked 2026-12-28)

- GitHub Releases API `latest` at the post-release check: `v5.10.0`, draft
  `false`, prerelease `false`, published `2026-12-28T05:04:18Z`.
- Release page:
  <https://github.com/tejasmachchhar/FleetPulse/releases/tag/v5.10.0>
- Direct APK:
  <https://github.com/tejasmachchhar/FleetPulse/releases/download/v5.10.0/FleetPulse-5.10.0-release.apk>
  — 4,895,545 bytes; AAB 9,714,852 bytes.
- Published assets: `FleetPulse-5.10.0-release.apk` (SHA-256
  `f1410bab48eee884bbeddf7da2b04f8f9f33ed4e76c41486db72d210242b9936`),
  `FleetPulse-5.10.0-release.aab` (SHA-256
  `0605e36b0ffaab82e797477927125d38b8e94b0e9b1913344ac4ff1eda3369d2`) and
  `SHA256SUMS` (196 bytes, SHA-256
  `21e67c09b0d308035070c989a396d23f938529aac7d48a278fe276200f556ff7`).
- Downloaded all assets to `/tmp/opencode/release-510` and ran
  `sha256sum -c SHA256SUMS`; both files were `OK`. `apksigner verify --verbose
  --print-certs` passed with APK Signature Scheme v2 (v1/v3/v3.1/v4 false) and
  signer `CN=FleetPulse Release` (`SHA-1 aeabbd97…5a8b94`, `SHA-256
  eb501a2dd0bfba88f5266691fa652835bf8f2dd8507cb5ef3b49d478f52b9bb1`), the same
  signing key as 5.5.0–5.9.0. `aapt2 dump resources` confirmed the published
  APK contains `string/google_app_id` and `string/default_web_client_id`;
  `aapt2 dump badging` reported package `com.fleetpulse.app` version `5.10.0` /
  versionCode `23`.
- Tag `v5.10.0` is annotated (tag object
  `1d9aa968bb7ae5ed49aa93428f57a19b36a94fc0`) and points at release commit
  `8d915341d42ca7dfc6cda3c3ca9753be120b08b1` (`chore(release): version 5.10.0`).
  Android CI run `52228003928` (push `main`) succeeded; Release workflow run `52228008261` (push tag `v5.10.0`, 04:58:34Z–05:04:21Z, ~5m 47s)
  succeeded: `Require Firebase configuration`, `Configure optional release
  signing`, and `Build and verify signed release` passed, debug fallback was
  skipped, and the signed stable release was published with `--latest`. The
  release body matches the CHANGELOG 5.10.0 section and records the release
  commit (post-release verification wording aligned with this document; tag,
  commit, and published assets unchanged).
- Device verification: the POCO F5 (`127.0.0.1:5555`, `23049PCD8I`, Android 17)
  had FleetPulse 5.9.0 / versionCode 22 installed (firstInstallTime
  `2026-12-27 14:32:27`, lastUpdateTime `2026-12-27 16:08:40`). Pulling its
  `base.apk` showed signer `CN=Android Debug` (`SHA-256
  06c58c7b5c5ee96031f1f318879fb06511005c84823482233c4da6ae3b32d065`); the
  locally built debug APK uses another debug key (`CN=Android Debug`,
  `SHA-256 dcdaa8c1e708d0fd720f11497e2e9b4e489e5f7a34916b446253cbb56b6578a3`),
  and the published release-signed APK uses the release key. The local debug
  `install -r` failed with `INSTALL_FAILED_UPDATE_INCOMPATIBLE`, and the
  release-signed APK was not installed because it likewise cannot update over
  the existing app without uninstalling/clearing data. No uninstall, data
  clear, or app UI interaction was performed, and payback Compose flows remain
  device/manual pending. Historical published `v5.9.0`/`v5.8.0` tags and assets
  remain unchanged.

### v5.11.0 Milestone 4 device smoke (2026-12-29; pre-version-bump 5.10.0/23 debug build)

- Phone-hosted POCO F5 (`127.0.0.1:5555`, Android 17): fresh debug APK
  `adb install -r` succeeded (no prior `com.fleetpulse.app` package was installed
  at install time; no uninstall/data clear was performed), launched cleanly
  through onboarding, and replayed no `FATAL EXCEPTION`/ANR.
- Home rendered its empty state with no update chip because the installed
  5.10.0/23 app is current relative to the latest published stable release
  (v5.10.0 predates the update-manifest feature and therefore keeps legacy
  release-page-only metadata).
- **More → About FleetPulse** rendered the update section with
  `You're up to date (5.10.0).`; manual **Check for updates** completed and
  repeated the same state. The unique network-constrained
  `fleetpulse-update-check` periodic WorkManager job was observed scheduled
  after startup.
- Screenshots were saved only under gitignored `.opencode/screenshots/`
  (`m4-home.png`, `m4-about.png`, `m4-about-update.png`); focus was returned to
  OpenCode Mobile afterward.
- **Not exercised:** a newer manifest-backed release (none existed at smoke
  time; `v5.11.0` later published the first manifest), Home update
  chip/download progress, resumed HTTP Range download, verification rejection
  against a real newer APK, unknown-apps settings, automatic Android installer
  opening/confirmation, mandatory and dismissed chip states. Those remain
  device/manual pending.

### Previous stable release verification (v5.9.0, checked 2026-12-28)

- GitHub Releases API `latest` at the post-release check: `v5.9.0`, draft
  `false`, prerelease `false`, published `2026-12-28T03:45:05Z`.
- Release page:
  <https://github.com/tejasmachchhar/FleetPulse/releases/tag/v5.9.0>
- Direct APK:
  <https://github.com/tejasmachchhar/FleetPulse/releases/download/v5.9.0/FleetPulse-5.9.0-release.apk>
  — 4,879,157 bytes; AAB 9,716,286 bytes.
- Published assets: `FleetPulse-5.9.0-release.apk` (SHA-256
  `15276200e9b6cb09481fb026fc909765b1e4ef4dfb1c7c4e8ca57c42eeaa1621`),
  `FleetPulse-5.9.0-release.aab` (SHA-256
  `38166ab70bb2700939fc73ffcfedc2dcf5bf25df32796db19d05942e100d7466`) and
  `SHA256SUMS` (SHA-256
  `766da028d8ae09b86fb68fa22806c03a21c24da8153def9d525531d9395ea05d`).
- Downloaded all assets and recomputed SHA-256; both files matched
  `SHA256SUMS`. `apksigner verify --verbose --print-certs` passed with APK
  Signature Scheme v2 and signer `CN=FleetPulse Release` (`SHA-1
  aeabbd97…5a8b94`, `SHA-256
  eb501a2dd0bfba88f5266691fa652835bf8f2dd8507cb5ef3b49d478f52b9bb1`), the same
  signing key as 5.5.0–5.8.0. `aapt2 dump resources` confirmed the published
  APK contains `string/google_app_id` and `string/default_web_client_id`;
  `aapt2 dump badging` reported package `com.fleetpulse.app` version `5.9.0` /
  versionCode `22`.
- Tag `v5.9.0` is annotated and points at release commit
  `a87cc5cf9b0552b7debe0ffd6aa2fea3ad7ef2af`. Android CI run `52218385554`
  (push `main`) succeeded; Release workflow run `52218400510` (push tag)
  succeeded in ~6m 12s: `Require Firebase configuration`, `Configure optional
  release signing`, and `Build and verify signed release` all passed, the debug
  fallback was skipped, and the signed stable release was published with
  `--latest`. The release body records the release commit.
- Rules/indexes redeployment (2026-12-28): `npm run firebase:rules:deploy`
  succeeded for `fleetpulse-b9735`; deployed ruleset
  `1713642f-abcd-4504-a3c2-c5a199d4feb0` (39,713 bytes, SHA-256
  `72b53825a888c4e38e5c55de4b9bd24b467be72a97378f16a9edaf231bd43635`,
  updateTime `2026-12-28T03:29:36.787574Z`) was verified byte-identical to
  local `firestore.rules`. Rules emulator **25/25** pass.
- Device verification on the POCO F5 (`25ab73eb`, Android 17) used the
  configured debug 5.9.0/22 build installed with `install -r` over 5.8.0
  preserving data; the targeted manual pass covered the Quick Entry
  lower-voltage Full Charge warning and **Review Battery Calibration** action,
  lower-voltage Full Charge save as 100%, Battery Calibration Status card,
  conflict explanation, explicitly confirmed adaptive update changing only the
  100% point, partial-charge non-promotion, and clean logcat; test entries and
  curve were removed afterward. The published release-signed APK was verified
  offline (checksums/signature/Firebase resources) and was not installed on
  the phone in this pass; no uninstall or data clear was performed.

### Historical v5.8.0 release verification (checked 2026-12-27)

- GitHub Releases API `latest` at the post-release check: `v5.8.0`, draft
  `false`, prerelease `false`, published `2026-12-27T05:00:03Z`.
- Release page:
  <https://github.com/tejasmachchhar/FleetPulse/releases/tag/v5.8.0>
- Direct APK:
  <https://github.com/tejasmachchhar/FleetPulse/releases/download/v5.8.0/FleetPulse-5.8.0-release.apk>
  — 4,879,157 bytes; AAB 9,689,891 bytes.
- Published assets: `FleetPulse-5.8.0-release.apk` (SHA-256
  `8edb13741cbbae816072aafe9db643807b3ad1ce051a9068dcaf10a6a1903e9c`),
  `FleetPulse-5.8.0-release.aab` (SHA-256
  `57f6a17e6de191fdd4c01150bd400c18067fd05aebc871c857c081155c8ebf84`) and
  `SHA256SUMS` (SHA-256
  `492931d38bd1668974cfbcdce0ddf03bac5fd5fa555c29182a37900f4a6577bb`).
- Downloaded all assets to `/tmp/opencode/release-580`;
  `sha256sum -c SHA256SUMS` passed for both files. `apksigner verify --verbose
  --print-certs` passed with APK Signature Scheme v2 and signer
  `CN=FleetPulse Release` (`SHA-1 aeabbd97…5a8b94`, `SHA-256
  eb501a2dd0bfba88f5266691fa652835bf8f2dd8507cb5ef3b49d478f52b9bb1`), the same
  signing key as 5.5.0/5.6.0/5.7.0/5.7.1/5.7.2. `aapt2 dump resources` confirmed
  the published APK contains `string/google_app_id` and
  `string/default_web_client_id`; `aapt2 dump badging` reported package
  `com.fleetpulse.app` version `5.8.0` / versionCode `21`.
- Tag `v5.8.0` is annotated and points at release-prep commit
  `c81fe4bc33dcad2769384af0c5cc36f8b62b960e`. Android CI run `52059274197`
  (push `main`) succeeded; Release workflow run `52059278202` (push tag) took
  7m 3s and succeeded: `Require Firebase configuration`, `Configure optional
  release signing`, and `Build and verify signed release` all passed, the debug
  fallback was skipped, and the signed stable release was published with
  `--latest`. The release body records built commit
  `c81fe4bc33dcad2769384af0c5cc36f8b62b960e`.
- Device update check on the POCO F5 (`127.0.0.1:5555`): `adb install -r` of
  the published APK over the release-signed v5.7.2 app succeeded
  (`versionName=5.8.0`, `versionCode=21`), preserving app data
  (`firstInstallTime` 2026-12-25 21:05:43 unchanged; Garage still listed the
  existing vehicle and Home rendered 547 km / ₹357), with no
  `FATAL EXCEPTION`/ANR in logcat; Home screenshot saved to
  `.opencode/screenshots/v5.8.0-home.png`, then focus returned to OpenCode
  Mobile. This is an update/launch smoke check; the new usage-import picker and
  canonical display labels remain JVM-verified and were not manually exercised
  on the device in this pass. No uninstall or data clear was performed.

### Historical v5.7.2 release verification (checked 2026-12-26)

- GitHub Releases API `latest` at the post-release check: `v5.7.2`, draft
  `false`, prerelease `false`, published `2026-12-26T15:11:53Z`.
- Release page:
  <https://github.com/tejasmachchhar/FleetPulse/releases/tag/v5.7.2>
- Direct APK:
  <https://github.com/tejasmachchhar/FleetPulse/releases/download/v5.7.2/FleetPulse-5.7.2-release.apk>
  — 4,862,773 bytes; AAB 9,673,835 bytes.
- Published assets: `FleetPulse-5.7.2-release.apk` (SHA-256
  `0f407b7a1afb380dfdd1a2a3f66a6fb93570e5d74a8aa6b8294c2bf687c6cc07`),
  `FleetPulse-5.7.2-release.aab` (SHA-256
  `a9e57b87fbb7ad3d3f0b224d807c14454af9dec956e18eb4ab5933c70a43c30f`) and
  `SHA256SUMS` (SHA-256
  `4c235b03f37b67567ef51cd04862350ef4514cb82e3078060746ae5bd870f582`).
- Downloaded all assets to `/tmp/opencode/fleetpulse-release-572`;
  `sha256sum -c SHA256SUMS` passed for both files. `apksigner verify --verbose
  --print-certs` passed with APK Signature Scheme v2 and signer
  `CN=FleetPulse Release` (`SHA-1 aeabbd97…5a8b94`, `SHA-256
  eb501a2dd0bfba88f5266691fa652835bf8f2dd8507cb5ef3b49d478f52b9bb1`), the same
  signing key as 5.5.0/5.6.0/5.7.0/5.7.1. `aapt2 dump resources` confirmed the
  published APK contains `string/google_app_id` and
  `string/default_web_client_id`.
- Tag `v5.7.2` is annotated and points at release-prep commit
  `0165a0220bad1d1c0e8f84f11d6443377eddd828`. Android CI run `51965517440`
  (push `main`) succeeded; Release workflow run `51965523292` (push tag) took
  6m 11s and succeeded: `Require Firebase configuration`, `Configure optional
  release signing`, and `Build and verify signed release` all passed, the debug
  fallback was skipped, and the signed stable release was published with
  `--latest`. The release body records built commit
  `0165a0220bad1d1c0e8f84f11d6443377eddd828`.
- Device update check on the POCO F5 (`127.0.0.1:5555`): `adb install -r` of
  the published APK over the release-signed v5.7.1 app succeeded
  (`versionName=5.7.2`, `versionCode=20`), preserving app data (Garage still
  listed the two existing vehicles), with no `FATAL EXCEPTION`/ANR in logcat;
  Home rendered and screenshot saved to
  `.opencode/screenshots/v572-published-launch.png`, then focus returned to
  OpenCode Mobile. This is an update/launch smoke check; the four specific
  fixes remain JVM/rules-verified and were not individually re-exercised on the
  device in this pass. No uninstall or data clear was performed.

### Historical v5.7.1 release verification (checked 2026-12-25)

- GitHub Releases API `latest` at the post-release check: `v5.7.1`, draft
  `false`, prerelease `false`, published `2026-12-25T15:30:13Z`.
- Release page:
  <https://github.com/tejasmachchhar/FleetPulse/releases/tag/v5.7.1>
- Direct APK:
  <https://github.com/tejasmachchhar/FleetPulse/releases/download/v5.7.1/FleetPulse-5.7.1-release.apk>
  — 4,862,773 bytes; AAB 9,670,754 bytes.
- Published assets: `FleetPulse-5.7.1-release.apk` (SHA-256
  `af91674b9e25ed4fa3e44daf9277c65c342bb62a4f16cc1c2e00145e88bfb652`),
  `FleetPulse-5.7.1-release.aab` (SHA-256
  `07257515e2f4a7a2bc56f7ad3a6926b2eb572fc625d703d4f32abfd32d24340d`) and
  `SHA256SUMS` (SHA-256
  `f390c70c2c352c441ba8dcb63efce05363e7ced33a1f8eba82f6d4c7f86d738b`).
- Downloaded all assets to `/tmp/opencode/fleetpulse-release-571`;
  `sha256sum -c SHA256SUMS` passed for both files. `apksigner verify --verbose
  --print-certs` passed with APK Signature Scheme v2 and signer
  `CN=FleetPulse Release` (`SHA-1 aeabbd97…5a8b94`, `SHA-256
  eb501a2dd0bfba88f5266691fa652835bf8f2dd8507cb5ef3b49d478f52b9bb1`), the same
  signing key as 5.5.0/5.6.0/5.7.0. `aapt2 dump resources` confirmed the
  published APK contains `string/google_app_id` and
  `string/default_web_client_id`.
- Tag `v5.7.1` is annotated and points at release-prep commit
  `816f2c96494c6cce90f8763297f579ff3678417e`. Android CI run `51806690332`
  (push `main`) succeeded; Release workflow run `51806695357` (push tag) took
  5m 44s and succeeded: `Require Firebase configuration`, `Configure optional
  release signing`, and `Build and verify signed release` all passed, the debug
  fallback was skipped, and the signed stable release was published with
  `--latest`. The release body records built commit
  `816f2c96494c6cce90f8763297f579ff3678417e`.
- Device update check on the POCO F5 (`127.0.0.1:5555`): `adb install -r` of
  the published APK over the configured release-signed v5.7.0 build succeeded
  without uninstalling; package reports `versionName=5.7.1`,
  `versionCode=19`, `firstInstallTime` preserved at `2026-12-25 20:26:58`
  (`lastUpdateTime 21:01:58`). Cold launch showed no `AndroidRuntime`
  `FATAL EXCEPTION`/ANR, Home preserved the existing vehicle/empty state, and
  **More → Account** showed **Signed in** with **Cloud sync enabled** and the
  pre-existing local/cloud merge prompt still pending; no upload or merge was
  performed. This verifies the published asset's configured resources and
  signed-in session restore over update; a fresh sign-in on the published
  asset was not separately repeated and configured account deletion remains
  unverified. Focus was returned to OpenCode Mobile after testing.
- Historical `v5.7.0` remains untouched: its tag object (`00b6f44`) still points
  at `7efab06`, and its published asset sizes/digests are unchanged
  (guest-only).

### Previous stable release verification (v5.7.0, checked 2026-12-25)

- GitHub Releases API `latest` at the post-release check: `v5.7.0`, draft
  `false`, prerelease `false`, published `2026-12-25T03:47:56Z`.
- Release page:
  <https://github.com/tejasmachchhar/FleetPulse/releases/tag/v5.7.0>
- Direct APK:
  <https://github.com/tejasmachchhar/FleetPulse/releases/download/v5.7.0/FleetPulse-5.7.0-release.apk>
  — 4,412,816 bytes; AAB 8,521,082 bytes.
- Published assets: `FleetPulse-5.7.0-release.apk`,
  `FleetPulse-5.7.0-release.aab`, `SHA256SUMS`.
- Downloaded all assets to `/tmp/fleetpulse-release`; `sha256sum -c SHA256SUMS`
  passed for both files. `apksigner verify --verbose --print-certs` passed with
  APK Signature Scheme v2 and signer `CN=FleetPulse Release` (certificate
  SHA-256 `eb501a2dd0bfba88f5266691fa652835bf8f2dd8507cb5ef3b49d478f52b9bb1`),
  the same signing key as 5.5.0/5.6.0.
- Tag `v5.7.0` stays at release-prep commit `7efab06`. The tag-push workflow run
  `51718249529` failed before publication at `compileReleaseKotlin` with the
  1 GB phone-tuned Kotlin daemon heap (`OutOfMemoryError`). CI-only 4 GB
  Gradle/Kotlin daemon overrides and a release-notes source-commit fix were
  pushed to `main` as `eb0706b`; `workflow_dispatch` run `51718958893` (workflow
  from `main`, checkout `v5.7.0`) succeeded in 5m 0s. The release body's built
  commit line was corrected to `7efab068cf29e6ee7be5442b05067d2e738d0746`.

### Previous stable release verification (v5.6.0, checked 2026-12-22)

- GitHub Releases API `latest` at that check: `v5.6.0`, draft `false`,
  prerelease `false`, published `2026-12-12T04:42:07Z`.
- Release page:
  <https://github.com/tejasmachchhar/FleetPulse/releases/tag/v5.6.0>
- Direct APK:
  <https://github.com/tejasmachchhar/FleetPulse/releases/download/v5.6.0/FleetPulse-5.6.0-release.apk>
  — HTTP 200, 2,690,261 bytes.
- Published assets: `FleetPulse-5.6.0-release.apk`,
  `FleetPulse-5.6.0-release.aab`, `SHA256SUMS`.
- `v5.6.0` shipped schema v7 / backup v6; `v5.7.0` and the `v5.7.1` patch rebuild
  supersede it with schema v11 / backup v8, Chunk 3–5 features, the Release 1
  account foundation, Release 2 cloud sync, and Release 3 sharing. Post-release
  v5.7.0 artifact checks are recorded in
  [development/RELEASE_HISTORY.md](development/RELEASE_HISTORY.md) and the task
  ledger.

## Feature acceptance checklist

This checklist separates implemented/JVM-verified behavior from complete
device acceptance. Use the ledger and the relevant `CHANGELOG.md` Verification
section to record any new run. Statuses below reflect evidence recorded in this
repository as of 2026-12-28; update them when a real device/emulator run
changes the evidence.

| Area | What must be verified | Current status / evidence |
|---|---|---|
| Milestone 7 History analytics (v5.14.0, 2026-12-31) | Dedicated EV/ICE history analytics screen from More and Analysis; one active vehicle at a time (units never mixed); EV/ICE summary cards omit unsupported metrics; daily added-vs-consumed chart with measured/estimated additions, consumption allocated only from closed verified full-to-full intervals, open intervals reported added-only, explicit no-data/incomplete markers and tap details; date-grouped feed separating additions from usage; EV added %/SoC/capacity/segmented bar and ICE fuel details; no fabricated timestamps/duration/power/temperature/quality; filter sheet (Last 10 days/30 days/6 months/All time, addition/usage toggles, visible metadata) persisted locally only; no schema/backup/sync/rules changes | Verified on the version-bumped tree (2026-12-31): `HistoryAnalyticsTest` (10), full suite **541 tests / 53 files**, 0 failures/errors/skipped; `lintDebug` 0 errors / 29 warnings; `assembleDebug` green, debug APK **27,068,595 bytes** with badging `5.14.0` / versionCode 27. Commands ran individually with `--no-daemon --max-workers=1` and reduced heap (`-Xmx1024m` tests, `-Xmx896m` lint/assemble) because phone-hosted memory constraints made the combined default-heap run unreliable. Published as signed stable `v5.14.0` on `2026-12-31T02:59:15Z` (Android CI run `52889745554`; Release workflow run `52889754663`; downloaded APK 4,994,577 bytes, AAB 10,042,236 bytes, `SHA256SUMS`, and fourth `update-manifest.json` 1,729 bytes matched `SHA256SUMS`; APK v2 signature, Firebase resources, badging `5.14.0`/27, and schema-1 manifest verified offline). **Pending:** Compose/device UI pass for the new screen, chart, bottom sheet and local preference persistence; signed release APK install over the phone's different-key package (no uninstall/data clear); rules deployment (no rules change in v5.14.0) |
| Milestone 6 advanced cost calculations (v5.13.0, 2026-12-31) | Conventional vs BaaS ownership, deposit/subscription frequency/duration, replacement responsibility/share, missing-input incomplete labels; editable petrol comparison/savings card separated from recorded spend and labelled estimate; optional rooftop solar split preserving consumed energy and never rewriting history; schema v14/additive backup v8/sync schema 1 optional fields (unset nullable fields omitted); local rules validation | Verified on the version-bumped tree: `OwnershipCostTest` (19), `BackupManagerTest` (22), `SyncEntityMapperTest` (7); `./scripts/verify.sh` green with **531/52**, 0 failures, lint 0 errors / 29 warnings, debug APK 26,970,287 bytes (badging `5.13.0`/26); connected `MigrationTest` **9/9 passed** on `emulator-5554` (Android 17) including v13→v14; local rules emulator **26/26 passed** (not deployed). Targeted emulator UI pass verified edit/save ownership/BaaS/petrol form, Dashboard/Analysis estimated savings cards, Settings solar 0–100% validation/persistence, and clean logcat (no FATAL/ANR). **Pending:** full device acceptance, signed release APK install over the phone's different-key debug package (no uninstall/data clear), rules deployment |
| v5.11.0 in-app update system (2026-12-29) | Schema-v1 release manifest generated/checksummed/published by workflow; `versionCode` authoritative; legacy release-page fallback; unique 24h network-constrained WorkManager + throttled startup/resume checks and manual bypass sharing cache; Home chip only for newer release with dismissal key/mandatory rule; resumable app-private APK download with progress/retry/obsolete cleanup; fail-closed size/SHA-256/package/version/minSdk/exact-signer verification; Android system installer hand-off with unknown-sources permission and no silent install; no schema/backup/rules/formula/sync changes | JVM verified (`UpdateMetadataParserTest` 14, `UpdateManifestParserTest` 12, `AppUpdateManifestRepositoryTest` 8, `UpdateApkDownloaderTest` 19, `AppUpdateRepositoryTest` 12, `AppVersionTest` 7; full suite **498/50**, 0 failures); `./scripts/verify.sh` green on the v5.11.0 version-bumped tree 2026-12-29 (lint 0 errors / 29 warnings, debug APK 26,871,987 bytes); Release workflow run `52447002349` published the first `update-manifest.json` (`SHA256SUMS` included; schema-1 fields and APK size/SHA-256 verified offline). POCO F5 debug smoke (Android 17): fresh install, onboarding, Home empty state, About **You're up to date (5.10.0).**, manual check, WorkManager job scheduled, clean logcat, focus returned. v5.11.0 published the first update manifest; **Pending:** real newer manifest release/chip, download/resume/verification against a real newer signed APK, unknown-sources flow, automatic installer hand-off/confirmation, and mandatory/dismissed chip |
| Milestone 2 payback redesign (v5.10.0, published 2026-12-28) | EV-vs-petrol running-cost difference × actual logged daily average; payback in days only (no horizon/year-month input or display); battery wear counted once in running cost and not added again to EV vehicle cost; actual daily average from eligible dated non-Ride-only readings (unavailable when span/distance missing); legacy `bepHorizonMonths` preserved but ignored | JVM verified: `BreakEvenTest` (14), `Chunk2InsightsTest`, `RideOnlyExclusionTest`, plus v5.9.0 `AdaptiveCalibrationTest` (16); full suite **448/45**; `./scripts/verify.sh` green on version-bumped tree 2026-12-28 (`BUILD SUCCESSFUL in 4m 57s`; lint 0 errors / 29 warnings; debug APK 26,789,331 bytes). No schema/backup/sync-rule change (`bepHorizonMonths` legacy only). Published signed assets/checksums/v2 signature/Firebase resources verified offline (Release run `52228008261`, Android CI `52228003928`). Not installed on POCO F5 because the on-phone 5.9.0/22 is debug-signed with a different key and updating the release-signed APK would require uninstalling/clearing data (not performed); payback UI flows (wizard, editor, AI setup, dashboard card, payback explainer) remain device/manual pending |
| v5.8.0 enhancements (released 2026-12-27) | Usage-import vehicle picker limits prompt/rows to selected vehicles; v2 explicit fill-type provenance blocks unverified/guessed values while legacy v1 parses; canonical short vehicle display reference is stable across owner/member without ID migration; shared calibration owner writes propagate and non-owner writes are rejected | JVM verified: `UsageImportTest` (13), `VehicleDisplayIdentityTest` (3), `SharingTest` (28, including calibration propagation/rejection/replacement); `./scripts/verify.sh` green on release prep (425 tests / 44 files, lint 0 errors/29 warnings, debug APK). No schema/backup/formula changes. Published signed v5.8.0 assets/checksums/signature/Firebase resources verified; `install -r` update over v5.7.2 on POCO F5 preserved data and launched cleanly. Compose import picker, new display labels, and device flows remain manual/pending |
| Ageing-aware calibration (v5.9.0, schema v12, 2026-12-28) | Confirmed Full Charge stays 100% with lower observed voltage; Quick Entry contextual warning does not block save and offers Review Battery Calibration; status card shows original/current/latest/update; ≥2 consistent lower observations suggest only; explicit confirm replaces only 100% point via `replaceCalibration`, conflicts rejected; history/metered energy/Ride-only/ERROR semantics preserved; backup/sync/shared-owner metadata behavior | JVM verified: `AdaptiveCalibrationTest` (16), `VerificationSuiteTest`, `BackupV8SyncTest` (5), `SyncEntityMapperTest` (6), `SharingTest` (28); full suite **443/45**, `./scripts/verify.sh` green, `lintRelease`+`assembleRelease`+`bundleRelease` green; rules emulator **25/25** including metadata allowlist/validation and redeployed byte-identical on 2026-12-28. `MigrationTest` **7/7** on `emulator-5554` including v11→v12. Targeted device manual pass on POCO F5 (configured debug 5.9.0): Quick Entry lower-voltage warning/action, lower-voltage Full Charge save, status card, conflict explanation, confirmed adaptive update with lower/middle points unchanged, partial-charge non-promotion, clean logcat. Published signed v5.9.0 assets/checksums/v2 signature/Firebase resources verified (Release run `52218400510`, Android CI `52218385554`). No instrumented Compose UI tests; full acceptance pass remains pending |
| Build, JVM, lint (v5.11.0 / v5.10.0 / v5.9.0) | Unit tests, lintDebug, debug APK compile | Verified 2026-12-29 for v5.11.0 release: **498 tests / 50 files**, 0 failures; verify.sh green (`BUILD SUCCESSFUL in 4m`); lint 0 errors/29 warnings; debug APK 26,871,987 bytes. v5.10.0 release 2026-12-28: **448 tests / 45 files**, 0 failures; verify.sh green; lint 0 errors/29 warnings; debug APK built. v5.9.0 release prep 2026-12-28: 443 tests / 45 files, 0 failures; verify.sh green; lint 0 errors/29 warnings; debug + release lint/build/bundle green. Prior v5.8.0 release prep 2026-12-27: 425 tests / 44 files, 0 failures; v5.7.2 release prep 2026-12-26: 417 tests / 43 files, 0 failures |
| v5.7.2 sync/archive/restore fixes (released 2026-12-26) | Settings excluded from fresh-install local/cloud counts; full vehicle payload create/archive within rules budget; full-replacement v8 restore preserves shared+private vehicles; restored shared rows read-only `UNVERIFIED` then sync-verified/revoked; pure-download/guest adoption | JVM verified: `SyncManagerTest` (11), `SyncRestorePlannerTest` (8), `BackupV8SyncTest` (4), `SharingTest` (27 at v5.7.2 release; 28 in v5.8.0); rules 25/25; deployed ruleset byte-identical (38,655 bytes). The v5.7.2 release artifact is built from this source and verified by the Release workflow; targeted device re-check evidence and remaining verification boundaries are recorded with the v5.7.2 publication notes |
| Optional account / Firebase foundation (Release 1) | Guest fallback without config, Google sign-in success/cancel/failures, session restore/reuse, duplicate prevention, sign-out, deletion reauth/cloud cleanup, local data preservation, restrictive rules | JVM verified: `AuthFoundationTest` (5), `FirebaseAuthRepositoryTest` (15) with test doubles. Guest-only Account smoke on POCO F5 (unconfigured build), including the public v5.7.0 APK showing *sign-in not configured*; the historical v5.7.0 release remains guest-only, while v5.7.1+ release artifacts are built with the injected Firebase config secret. **Configured real Google sign-in and personal-path writes/sync verified** on configured debug build (2026-12-24, `fleetpulse-b9735`). On 2026-12-25 the release SHA-1/SHA-256 were added to Firebase and a locally built configured release-signed v5.7.0 APK installed with `install -r` over the public release completed real Google sign-in on the POCO F5 (initial sync/merge decision left pending; no upload/merge performed). The published v5.7.1 APK then installed with `install -r` over that configured release-signed v5.7.0 build preserved data and the signed-in session (Account showed Signed in / Cloud sync enabled; no merge/upload performed). Configured session persistence across force-stop and configured account deletion remain unverified; checklist in [FIREBASE_SETUP.md](FIREBASE_SETUP.md) §6 |
| Personal cloud sync (Release 2) | First guest/cloud decision, merge/duplicates, offline queue/retry, WorkManager recovery, conflicts, deletions/tombstones, account switching/sign-out, backup/restore with sync metadata, Firestore rules | JVM verified with test doubles: `SyncEngineTest` (14), `SyncManagerTest` (11), `SyncEntityMapperTest` (6 in v5.9.0; 5 at v5.8.0), `SyncRestorePlannerTest` (8), `SyncVisibilityTest` (2), `BackupV8SyncTest` (5 in v5.9.0; 4 at v5.8.0). Rules verified 25/25 against local Firestore emulator (12 Release 2 + 13 Release 3 shared) and deployed byte-identical (2026-12-28: ruleset `1713642f-abcd-4504-a3c2-c5a199d4feb0`, 39,713 bytes). **Same-device personal-path writes/sync verified** against real Firestore; **multi-device/conflict and configured account deletion remain unverified** |
| Multi-user vehicle sharing (Release 3) | Canonical shared vehicle, invitation link/code single-use/expiry/accept flow, owner/editor/viewer permissions, shared logging/attribution, offline pending/retry, removed-member revocation preservation, atomic ownership transfer, stop sharing, audit log, schema v11 | JVM verified: `SharingTest` (28, including shared-calibration owner-write propagation and non-owner rejection; 27 at v5.7.2 release) with cloud/local doubles including restored shared placeholder reconciliation and guest/cloud adoption; instrumented `MigrationTest` 7/7 including v9→v10/v10→v11/v11→v12 on `emulator-5554`; rules 25/25 total (13 shared scenarios). **Same-device two-account owner/editor lifecycle verified against real Firestore** (`fleetpulse-b9735`, 2026-12-24): same-vehicle share, invite code/denials, offline add/edit/delete, attribution/role restrictions, removal with preserved failed pending record, atomic transfer both ways, stop sharing → personal sync, re-share, restore/delete guards, audit actions. Restored-shared runtime behavior is JVM/rules-verified in v5.7.2; device pass remains an explicit gate. **Unverified:** two separate physical devices/live refresh, cross-app deep-link/share-sheet hand-off, runtime viewer role, configured account deletion; Compose UI flows remain manual |
| Calculation engine & in-app parity | Full-to-full mileage, eligibility, wear, tariffs, periods, verification suite | JVM verified (`CalcEngineTest`, `VerificationSuiteTest`, related domain tests); in-app Verification screen passed 30/30 on device at v5.5.0; screenshot `16-verification.png` |
| First run, onboarding & sample data | Fresh install/upgrade gating, **Get started**/Skip, **Explore with sample data**, 4-page tutorial, sample removal | No JVM UI coverage. Setup chip dismissal/replay and v5.7.0 chip behavior smoke-tested in Chunk 5; v5.6.0 device smoke used existing install; full fresh-install and upgrade matrix remains manual |
| Vehicles & setup | Add/edit/archive/delete, reference catalogue search, manual fallback, AI-first config import | JVM verified: `VehicleCatalogSearchTest`, `VehicleConfigImportTest`, reference/spec tests. Chunk 4 device smoke covered Find card, prompt/copy, invalid JSON, `.json` picker, review labels, duplicate-cancel and manual fallback; final add/save cutoff was not exercised interactively |
| EV/petrol/ride-only logging | Metered kWh, voltage/SoC derivation, two-of-three petrol helper, optional battery %, ride-only exclusion, tariff prefill, quality states, JSON import selection/provenance | JVM verified: `CalcEngineTest`, `BatterySocTest`, `PetrolPricingTest`, `RideOnlyExclusionTest`, `TariffPrefillTest`, `TariffCoverageTest`, `UsageImportTest` (13). Device smoke covers opening forms; full form matrix + keyboard remains manual |
| Dashboard & Analysis | Guided Home, filters, attention list, empty/partial states, Analysis tabs, chart labels, SoH/reserve/next-event cards | JVM verified: `DashboardPresentationTest`, `Chunk2InsightsTest`. v5.6.0 device smoke covered Home variants, attention list, garage hand-off, Analysis tabs; visual review of all data states remains manual |
| Trip estimate | EV/petrol energy, cost, charge status, named basis, missing inputs | JVM verified (`TripEstimatorTest`); device smoke at v5.5.0; screenshot `08-trip-estimate.png` from v5.5.0 |
| Maintenance records & reminders | Manual records, states/retirement, daily worker, notification permission, km/date reminders | JVM verified (`CalcEngineTest`, `Chunk2InsightsTest`). Notification delivery/permission/Done action not part of recorded smoke; manual |
| Service schedules, specs, relink, Oil Change (v5.7.0) | Derived schedules/overrides, Done completion form, reference specs sheet, relink comparison, Oil Change backfill/category | JVM verified (`ServiceScheduleTest`, `ReminderPlannerTest`, `ReferenceSpecsTest`, `ReferenceRelinkTest`, `MaintenanceCategoryTest`, `BackupV7Test`); instrumented `MigrationTest` 7/7 overall. Chunk 3 device install had no stored vehicles, so populated schedule/specs/relink dialogs need a UI pass |
| Quick Entry dial, pinned More bars & setup chip (v5.7.0) | One-tap four-option speed dial, pinned Back/title bars, persisted chip dismissal and replay reset | JVM verified `QuickEntryDialTest`; Chunk 5 device smoke covered all 14 More sub-pages, small-screen layout, chip persistence/replay and dial open/close/selection; disabled EV/fuel row visuals not live-covered (unit tested) |
| Schema & backup/restore | Non-destructive migrations, backup v8 round-trip/legacy v1–v8 + web-state, sync metadata/tombstones on restore, null semantics, preview/confirm restore, CSV exports | JVM verified (`BackupManagerTest`, `BackupV7Test`, `BackupV8SyncTest` 5, `SyncRestorePlannerTest` 8, `MaintenanceCategoryTest`); instrumented `MigrationTest` **7/7** passed on 2026-12-28 (`emulator-5554`, Android emulator) including v10→v11 and v11→v12; legacy v8 shared+private restore keeps both vehicles visible via read-only UNVERIFIED placeholders then reconciles on sync; restore remains full replacement and is blocked while active/revoked/UNVERIFIED sharing exists. SAF picker export/import and cross-version device upgrades remain manual |
| Vehicle reference data | Dataset validation, asset mirror parity, search, offline fallback, optional refresh | CI asset validation + `diff -r`; JVM verified search/repository. Device online/offline refresh behavior still belongs in the manual pass |
| App update check, download & About/links | Stable-only metadata/manifest validation with `versionCode` authority, URL allow-lists, shared throttle/caching, offline/error states, Home chip dismissal/mandatory policy, resumable app-private APK download with progress/retry, fail-closed SHA-256/package/version/minSdk/signer verification, system installer hand-off/unknown-sources flow, legacy release-page fallback, external link hand-offs | JVM verified (`AppVersionTest` 7, `UpdateMetadataParserTest` 14, `UpdateManifestParserTest` 12, `AppUpdateRepositoryTest` 12, `AppUpdateManifestRepositoryTest` 8, `UpdateApkDownloaderTest` 19, `FeedbackSupportTest`); POCO F5 debug smoke checked up-to-date state, manual check, WorkManager scheduling and share sheet; v5.5.0 device smoke checked update state + share sheet. **Outstanding:** a newer signed release with published manifest and real device flow for chip/download/resume/verification/installer/unknown-sources/mandatory/dismissed states (signature mismatch would require data-deleting uninstall); Android inspector/launcher have no instrumented tests |
| Feedback, diagnostics & support | Preview/consent, opt-outs, redaction, 2×64 KiB log cap, GitHub/email/share/clipboard/UPI hand-offs | JVM verified (`FeedbackSupportTest`); UI flows and external app hand-offs have no instrumented tests and require manual verification |
| Screenshots | 16 genuine app captures, provenance, dimensions/size | Complete: 16 PNGs in `docs/screenshots/`, verified 540×1200; see [Screenshots and capture procedure](#screenshots-and-capture-procedure) |
| Release artifact | Signed APK/AAB + checksums published for stable tag | `v5.7.1` was published 2026-12-25 (Release run `51806695357`, Android CI `51806690332`) with configured signed APK (4,862,773 bytes), AAB (9,670,754 bytes) and `SHA256SUMS`; checksums, v2 signature (same release key), `google_app_id`/`default_web_client_id` resources, and `install -r` update over configured v5.7.0 verified. Details below and in [development/RELEASE_HISTORY.md](development/RELEASE_HISTORY.md). `v5.7.0` was published 2026-12-25 (run `51718958893`) as guest-only with APK (4,412,816 bytes), AAB (8,521,082 bytes) and `SHA256SUMS`; `v5.6.0` published 2026-12-12 |
| Accessibility, localization, IME, themes | TalkBack labels, large font, RTL/localization, keyboard-open forms, light/dark themes | No automated coverage; manual acceptance pass still pending |

## Device and manual testing

The full device/manual checklist is a required release gate; a build or JVM
test pass alone is not a substitute. Commands below use
`adb -s "$ANDROID_SERIAL"` so they work from either host. On the **phone-hosted
environment** (arm64 Linux container on the phone) the primary target device is
the **POCO F5** (`23049PCD8I`, Evolution X, Android 17) reached over loopback ADB
at `127.0.0.1:5555`, and an `emulator-5554` Android emulator was used for the
v10→v11 migration test run (2026-12-24). On a **desktop/laptop checkout** the
target is whichever device/emulator is attached over USB, Wireless Debugging, or
the local emulator; select it from `adb devices -l` via `ANDROID_SERIAL`
(PowerShell: `$env:ANDROID_SERIAL = "<serial>"`), or run
`node scripts/android-test.mjs target` to prefer a connected physical device
and boot the local AVD only when no phone is attached. Multi-agent host detection and
device rules live in [AGENTS.md](../AGENTS.md).

### Preconditions and safety

- **Phone-hosted environment only:** run `/usr/local/bin/adb-auto` and confirm
  `adb -s 127.0.0.1:5555 get-state` reports `device`. If it exits 1, stop and ask
  the user to re-enable Wireless Debugging; never loop or kill the ADB server
  unless recovery fails. **Desktop/laptop:** do not use `/usr/local/bin/adb-auto`
  or `127.0.0.1:5555` (that loopback endpoint exists only inside the phone); run
  `adb devices -l` and select the serial via `ANDROID_SERIAL` (USB debugging,
  `adb pair` + `adb connect` for Wireless Debugging, or `emulator-5554`).
- Use the synthetic `[SAMPLE]` dataset for testing and screenshots. Do not put
  real vehicle names, registrations, odometer values, notes, backups, or
  personal screenshots into reports, commits, or docs.
- Install with `adb install -r` to preserve data when signatures match. A
  signature mismatch requires an uninstall (which deletes app data) — ask the
  user first and export a backup if the data matters. Never uninstall or clear
  app data without explicit confirmation. A desktop/laptop build signed with a
  different debug keystore will mismatch the phone-installed APK; use the same
  debug keystore or a separate device/emulator ([DEVELOPMENT.md](DEVELOPMENT.md#working-from-multiple-machines)).
  If uninstalling on the primary user still leaves a signature mismatch, check
  other Android users/work profiles (`adb shell pm list users`,
  `adb shell dumpsys package com.fleetpulse.app`): a copy in any secondary
  profile still pins the old signature until removed there with explicit
  confirmation.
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
# Phone-hosted environment only: reconnect the on-phone loopback endpoint
[ -x /usr/local/bin/adb-auto ] && /usr/local/bin/adb-auto

# Everywhere: list devices and select the target serial
adb devices -l
export ANDROID_SERIAL=<serial>    # PowerShell: $env:ANDROID_SERIAL = "<serial>"
adb -s "$ANDROID_SERIAL" get-state

# Clear old crash buffers, install over the existing app preserving data
adb -s "$ANDROID_SERIAL" logcat -c
adb -s "$ANDROID_SERIAL" install -r app/build/outputs/apk/debug/app-debug.apk

# Launch the launcher activity, wait for cold start, then check fatal errors
adb -s "$ANDROID_SERIAL" shell monkey -p com.fleetpulse.app \
  -c android.intent.category.LAUNCHER 1
sleep 3
adb -s "$ANDROID_SERIAL" logcat -d -s AndroidRuntime:E '*:F'

# Optional: inspect UI coordinates and capture a screenshot
adb -s "$ANDROID_SERIAL" shell uiautomator dump /sdcard/window_dump.xml
adb -s "$ANDROID_SERIAL" pull /sdcard/window_dump.xml /tmp/ui.xml
adb -s "$ANDROID_SERIAL" shell input tap <X> <Y>
adb -s "$ANDROID_SERIAL" shell input text "<TEXT>"
adb -s "$ANDROID_SERIAL" shell input keyevent 4
adb -s "$ANDROID_SERIAL" exec-out screencap -p > .opencode/screenshots/latest.png

# Phone-hosted environment only: return focus to OpenCode Mobile when finished
adb -s "$ANDROID_SERIAL" shell am start \
  -n io.github.eslamasabry.opencode_mobile/.MainActivity
```

The OpenCode Mobile focus step applies only on the phone-hosted environment
(serial `127.0.0.1:5555`); from a desktop/laptop skip it unless the device under
test is the phone running OpenCode Mobile. If the direct launch activity is
unavailable, fall back to
`adb -s "$ANDROID_SERIAL" shell monkey -p io.github.eslamasabry.opencode_mobile 1`.
Keep `.opencode/` untracked; do not commit test screenshots from it.

From a desktop/laptop, `scripts/android-test.mjs` follows the **hybrid device
workflow: use the phone when available, otherwise use the emulator.**
`node scripts/android-test.mjs smoke` prefers a connected authorized physical
device (leaving the laptop emulator off); when no phone is available it reuses
a running emulator or boots the local AVD. It then runs `assembleDebug`,
`install -r`, launches the app, waits for `MainActivity`, and fails on
`FATAL EXCEPTION`/ANR lines (`--physical` requires the phone, `--emulator`
forces the emulator, `--no-build` reuses the APK, `--screenshot <path>` saves
the screen). `node scripts/android-test.mjs target` prints the selected serial.
Run `node scripts/android-test.mjs migration` for `MigrationTest` (emulator by
default; pass `--physical` only if connected-test cleanup on the phone is
acceptable) and `node scripts/android-test.mjs stop-emulator` to free memory
afterwards. See
[DEVELOPMENT.md](DEVELOPMENT.md#hybrid-device-workflow-phone-when-available-emulator-otherwise)
for options and signature-mismatch handling (including copies in secondary
Android users/profiles).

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
      reference specs/relink flows in v5.7.0.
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
      derived schedules/overrides/Done flow in v5.7.0, daily worker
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
- [ ] **App update/About:** stable-only check online/offline/errors; manifest
      `versionCode` authority and legacy release-page fallback; Home chip
      dismissal remembered per release and non-dismissible mandatory notice;
      explicit **Download & install** only (never automatic/silent); percentage,
      progress bar and resume after interruption/retry; fail-closed rejection
      and deletion of size/SHA-256/package/version/minSdk/signer mismatches;
      unknown-apps settings opening and automatic installer hand-off on return;
      Android system confirmation screen; **Open installer again** / cancel
      recovery; all About links resolve.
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
      [FIREBASE_SETUP.md](FIREBASE_SETUP.md#6-verification-checklist-and-current-results).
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
- [ ] **Multi-user sharing (Release 3):** with a configured Firebase project on two accounts/devices verify sharing an existing synced vehicle preserves its ID and history and removes the owner's personal copies; invite via link/code/share sheet and accept signed in (including a new Google account); viewer is read-only and editor writes only own entries (owner can edit/delete any); attribution labels resolve safely; shared usage/fuel/charging/maintenance/expense rows sync live with targeted listeners and consistent formulas; offline saves queue and sync later; removed member's pending writes stay local as failed and are never uploaded under another account; invitation expiry, revocation, email mismatch, duplicate membership and reuse are rejected; owner-only schedule/calibration/vehicle config and member management; atomic ownership transfer; owner-confirmed stop sharing returns owner data to personal sync; audit entries append for changes/deletes; backup restore and vehicle deletion are blocked for active/revoked/restored-UNVERIFIED shared vehicles; restoring a legacy v8 backup containing a shared vehicle keeps it visible read-only until cloud sync verifies membership or marks it revoked. See [SHARING.md](SHARING.md).
  *Same-device configured run 2026-12-24 (POCO F5, `fleetpulse-b9735`):* verified share-existing vehicle with ID/history, editor own-record add/edit/delete and no edit/delete on another member's entry, attribution/role policy, offline queue, removal with preserved failed pending record never uploaded, invitation code via **Join shared** plus email-mismatch/revoked/reused denials, atomic transfer both directions, stop sharing → personal sync, re-share, restore/delete guards, and audit actions (`share_vehicle`, `invite_created`, `invite_accepted`, `record_updated`, `role_changed`, `invite_revoked`, `member_removed`, `ownership_transferred`, `stop_sharing`). **Still unchecked:** two separate physical devices/live refresh, cross-app `fleetpulse://invite` deep-link/share-sheet hand-off, runtime viewer role, configured account deletion.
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
| `01-dashboard.png` | Dashboard / Home | 5.12.0 debug build (versionCode 25), 2026-12-30 |
| `03-usage-log.png` | Usage Log | 5.12.0 debug build (versionCode 25), 2026-12-30 |
| `07-analysis.png` | Analysis (Costs tab) | 5.12.0 debug build (versionCode 25), 2026-12-30 |
| `08-trip-estimate.png` | Trip estimate | 5.12.0 debug build (versionCode 25), 2026-12-30 |
| `02-vehicles.png`, `04-usage-detail.png`, `05-add-usage.png`, `06-maintenance.png` | Garage, entry detail, Quick Entry, Maintenance | 5.12.0 debug build (versionCode 25), 2026-12-30 |
| `09-vehicle-setup.png`, `10-calibration.png`, `11-settings.png`, `12-data-management.png` | Setup, Calibration, Settings, Data management | 5.12.0 debug build (versionCode 25), 2026-12-30 |
| `13-feedback-hub.png`, `14-bug-report.png`, `15-about.png`, `16-verification.png` | Feedback hub, bug report, About, Verification | 5.12.0 debug build (versionCode 25), 2026-12-30 |

All were captured on the POCO F5 (Android 17) from the installed 5.12.0 debug
build (versionCode 25) on 2026-12-30, in guest mode with Sample Mode active and
only the synthetic `[SAMPLE]` demo dataset loaded. Raw `1080x2400` captures were
downscaled to `540x1200` with LANCZOS resampling and recompressed as optimized
RGB PNGs (127-196 KB each, all under 250 KB). No mockups, re-creations, or
retouched UI are used. Every image was checked against the live UI hierarchy
(screen title, key labels and sample markers) and scanned for personal data
before committing; the capture session produced no FATAL/ANR logcat entries for
`com.fleetpulse.app`. Keep filenames stable so the README gallery links and the
`docs/screenshots.html` deep links remain valid. The README screenshot links
open that self-contained swipeable gallery (touch swipe, prev/next buttons,
keyboard arrows, thumbnails); `.github/workflows/pages.yml` publishes the
`docs/` folder to GitHub Pages so the gallery renders as a web page.

Framing notes for the 2026-12-30 refresh:

- `04-usage-detail.png` isolates one usage record by selecting the `CHECK (1)`
  status filter on the Usage log (`27 Oct 2026 · Demo EV 1`): 5.12.0 usage cards
  always render all calculated fields inline with no expand toggle, and the
  full-to-full methodology card is visible below.
- `07-analysis.png` is framed on the Costs tab so the full 12-month
  `Monthly running cost` chart and the first vehicle cost breakdown
  (`Demo EV 1`) fit together.
- `09-vehicle-setup.png` is scrolled to the `ENERGY SOURCE`, `ODOMETER` and
  `BATTERY & WEAR MODEL` fields of `Edit Demo EV 1`.
- `10-calibration.png` is framed on the `Voltage curve` chart and the first
  calibration points for `Demo EV 1`.
- `11-settings.png` is framed on `Historical energy tariffs`, showing all five
  dated `[SAMPLE]` electricity and petrol tariffs.
- `14-bug-report.png` shows the optional description and automatic diagnostics
  step with the `UI or layout problem` category selected locally (no text
  entered, nothing submitted).
- `15-about.png` shows the completed update check (`You're up to date (5.12.0).`)
  and the `This build` card (`5.12.0 (versionCode 25) · debug build`).
- `16-verification.png` shows the built-in reference suite at the top of the
  screen (`All checks passed`, `33 of 33 passed`).

### Capture and refresh

```bash
# 1. Install the build you want to document and load the synthetic sample data.
# 2. Interactive: open each named screen on the device, then press Enter.
./scripts/capture-screenshots.sh docs/screenshots

# Or non-interactive while another script/agent drives the UI:
./scripts/capture-screenshots.sh --shot docs/screenshots/01-dashboard.png --serial "$ANDROID_SERIAL"
```

The script runs `adb -s <serial> exec-out screencap -p` and never fabricates or
modifies images. Pass `--serial "$ANDROID_SERIAL"` (or set `ADB_SERIAL`); the
script's built-in default `127.0.0.1:5555` is the phone-hosted endpoint only, so
a desktop/laptop must pass its own device/emulator serial. Review every capture for names, registration numbers, notes,
or other personal data before committing. Downscale each image to 540 px wide
(preserving aspect ratio) and recompress to keep sizes small; do not retouch
the UI. For the 2026-12-30 refresh, raw 1080×2400 captures were downscaled to
540×1200 (LANCZOS) and recompressed as optimized RGB PNGs. After refreshing
screenshots, update this provenance table, the README
captions/provenance, the matching titles/captions/ids in `docs/screenshots.html`,
and any affected `CHANGELOG.md` verification note and ledger entry. See the old README's relocated command set.

## Known limitations and deferred checks

- **No full device acceptance pass yet.** Notification delivery/Done actions,
  SAF export/import pickers, keyboard-open forms, TalkBack/accessibility, RTL
  and localization, light/dark themes, and visual review of every screen/data
  state remain deferred (the checklist above is the gate).
- **One Android version device-tested.** The primary POCO F5 is on Android 17
  (an `emulator-5554` emulator was used only for `MigrationTest`). API 26–35
  compatibility is supported by `minSdk 26`/`targetSdk 35` and JVM/compile
  checks, but older Android releases are not individually device-tested yet.
- **CI is JVM-only.** No connected/instrumented tests run in CI, and there are
  no instrumented Compose UI tests. `MigrationTest` has 9 tests; **9/9 passed**
  on `emulator-5554` (Android 17) on 2026-12-30 including v11→v12, v12→v13 and
  v13→v14. Schema v12 adds vehicle full-charge/calibration metadata, schema v13
  adds additive `app_settings.reservePercent`, and schema v14 adds additive
  vehicle ownership/petrol-comparison and settings solar fields (backup v8,
  rules local-only/not deployed). Only `MigrationTest` exists;
  migration coverage for pre-v6 paths is historical/unit/manual rather than a
  full instrumented chain. Firestore rules tests (26) run locally/emulator-only
  and are not part of `scripts/verify.sh` or standard Android CI; the manual
  `Android Extended CI` workflow can run them alongside `MigrationTest`. Do not
  run connected
  instrumentation carelessly on the primary phone: on 2026-12-24 a Gradle
  connected run failed with `INSTALL_FAILED_DUPLICATE_PACKAGE` and its cleanup
  uninstalled the phone app (local data reset; cloud data intact; debug APK
  reinstalled with `install -r`). Prefer the emulator.
- **Sharing runtime verification is partial (same-device two-account).**
  `app/google-services.json` is supplied only locally (gitignored), and the
  deployed rules/indexes were verified byte-identical to local
  `firestore.rules` on `fleetpulse-b9735` (latest redeploy 2026-12-28:
  ruleset `1713642f-abcd-4504-a3c2-c5a199d4feb0`, 39,713 bytes, 25/25 emulator
  tests). Real Google sign-in and same-device owner/editor
  sharing/invitation/removal/transfer/stop/re-share flows passed on 2026-12-24,
  but two separate physical devices (live listener refresh, concurrent conflict
  convergence), cross-app `fleetpulse://invite` deep-link/share-sheet hand-off,
  runtime viewer-role behavior, and configured account deletion remain
  unexercised. There are no Cloud Functions: invitation delivery is manual,
  audit entries are client-written in transactions (rules-validated), no audit
  viewer exists, and each member's shared-vehicle cost calculations use their
  own private tariffs/settings. Backup restore is a full replacement and is
  blocked while active, revoked, or restored-UNVERIFIED shared vehicles exist;
  restored shared rows stay read-only until sync verifies membership; shared
  vehicle deletion is blocked until stop sharing. Account deletion does not
  clean `/sharedVehicles`.
- **Signed release install check.** A release-signed APK cannot be installed
  over the debug build without uninstalling (which would delete app data). The
  v5.7.0 signed-to-signed `install -r` path was exercised locally; the v5.7.1
  published-asset update path is recorded with the v5.7.1 publication
  verification. The published v5.7.2 signed APK installed with `install -r` over the
  release-signed v5.7.1 app on the POCO F5, preserving data and launching
  cleanly (see the v5.7.2 release verification above). The pre-release debug
  APK could not be installed over release-signed v5.7.1 (signature mismatch);
  the release keystore is not present in this workspace and no uninstall/data
  clear was performed.
- **Optional account, cloud sync, and sharing are only partially runtime-verified.**
  This repository does not contain `app/google-services.json`, so fresh
  clones and Android CI remain guest-only and never touch Firestore. JVM tests
  cover auth/sync/sharing orchestration with test doubles; the configured local
  debug build verified real Google sign-in, personal-path writes/sync on
  stop-sharing, deployed rules/indexes, and same-device owner/editor sharing.
  On 2026-12-25 the release signing fingerprints were registered in
  `fleetpulse-b9735`, the local config was refreshed, and a configured
  release-signed v5.7.0 APK completed real Google sign-in on the POCO F5 over
  `install -r`; that local v5.7.0 build was not the historical public v5.7.0
  asset, which remains guest-only. Published v5.7.1+ release artifacts are
  built with the Firebase config injected from the encrypted repository secret.
  Remaining unverified flows: Firebase session persistence across force-stop,
  reauthentication/account deletion/cloud cleanup against the real backend,
  second-device live sync and conflict handling, cross-app invitation hand-off,
  and runtime viewer role. See [FIREBASE_SETUP.md](FIREBASE_SETUP.md) §6 and
  [SHARING.md](SHARING.md) §11–§13. Sharing is rules-only (no Cloud Functions);
  invitation delivery is manual, audit entries are transaction-written, and
  shared cost calculations use each member's private tariffs/settings.
- **Room is one device-level cache, not per-account encrypted storage.**
  `SyncVisibility` hides another signed-in account's private rows and its
  pending/failed shared edits from UI, snapshots, and backups, and schema v11
  keys `shared_vehicles` by `(vehicleSyncId, memberUid)` (unchanged in v12) so same-device accounts
  keep separate roles/statuses. Sign-out still keeps all local rows for guest
  use, and rows remain in the single local database. The singleton `settings`
  row is shared device-wide. See [CLOUD_SYNC.md](CLOUD_SYNC.md) §7.
- **Tombstones are retained indefinitely** as cloud identity reservations; the
  app has no in-app cloud-trash restore/retention UI. JSON backup/restore is the
  recovery mechanism. Schema version 1 is the only cloud payload version
  implemented/validated; future payload fields require a version bump, rule
  update, and compatible decoding.
- **Remaining release verification gates.** FleetPulse v5.14.0 is a
  backwards-compatible minor release adding History analytics (Milestone 7:
  one-vehicle EV/ICE summaries, daily added-vs-consumed chart using closed
  verified full-to-full intervals, date-grouped session feed and local-only
  display preferences; no Room schema, backup, sync, rules or calculation
  changes) on top of v5.13.0's advanced cost calculations
  (Milestone 6: conventional/BaaS ownership, editable petrol comparison and
  estimated savings, optional rooftop solar assumptions; Room schema v14,
  backup v8 and sync schema 1 optional fields), v5.12.0's
  range/reserve recommendations, v5.11.0's UI/usability polish and
  manifest-driven in-app updates, v5.10.0's actual-use payback, v5.9.0's
  ageing-aware Full Charge observations and optional confirmed adaptive
  calibration, v5.8.0/v5.7.2/v5.7.1/v5.7.0's optional-account/Firebase
  foundation, personal cloud sync, multi-user vehicle sharing, and Chunk 3–5
  work.
  `app/google-services.json` is not committed; fresh clones and
  Android CI remain guest-only, while v5.7.1+ public release artifacts
  (including v5.7.2/v5.8.0/v5.9.0/v5.10.0/v5.11.0/v5.12.0/v5.13.0/v5.14.0) are built with the encrypted
  `FIREBASE_GOOGLE_SERVICES_JSON` secret (the historical v5.7.0 release was
  guest-only). Real multi-device live refresh/concurrent conflicts, cross-app
  deep-link/share-sheet hand-off, runtime viewer role, configured account
  deletion, full multi-device personal-sync/conflict flows, a full acceptance
  pass, and device/manual verification of the v5.8.0 import picker/display
  labels, the v5.10.0 payback Compose flows, the v5.11.0 Milestone 3
  dialog/theme/tooltip/chip UI flows, the Milestone 4 real newer-release
  download/installer flows, and the v5.12.0 reserve Settings/range-card/forecast/
  Trip UI flows remain unverified
  and must not be described as production-verified. The v5.13.0 Milestone 6
  work (531 JVM tests / 52 files; schema v14, backup v8 optional fields) is
  verified on the JVM/lint/build, its connected `MigrationTest` suite **9/9**
  passed including v13→v14, local rules emulator **26/26** passed (not
  deployed), and a targeted emulator UI pass covered the ownership/BaaS/petrol
  form, Dashboard/Analysis estimated savings cards and Settings solar
  validation/persistence with clean logcat; full device acceptance and
  installation of the release-signed APK over the phone's different-key debug
  package remain pending. The v5.14.0 Milestone 7 work (541 JVM tests / 53
  files) is verified on the JVM/lint/build; its new History analytics screen,
  chart, filter sheet and local preference persistence have no Compose/device
  UI pass yet, so those and full device acceptance remain pending. Published
  v5.14.0 assets were verified offline (checksums, v2 signature, Firebase
  resources, badging and schema-1 update manifest); no rules deployment was
  performed, and installation of the release-signed v5.14.0 APK over the
  phone's different-key debug package remains pending. The v5.12.0 range/reserve
  work (510 JVM tests / 51 files) is verified on the JVM/lint/build; its
  connected v12→v13 migration test passed in the v5.13.0 9/9 suite and its
  local rules validation passed in the 26/26 suite, but the rules update was
  not deployed. The v5.11.0 update system
  (498 JVM tests / 50 files) is verified on the JVM/lint/build and the first
  release manifest is published with v5.11.0; v5.12.0 publishes the second
  manifest, while real download/installer flows need a compatible device pass.
  The v5.10.0 payback redesign
  (448 JVM tests / 45 files) is published and its signed assets were verified
  offline, but the published release-signed APK was not installed on the
  POCO F5 because the on-phone package is debug-signed with a different key;
  no uninstall or data clearing was performed. See [SHARING.md](SHARING.md)
  and [FIREBASE_SETUP.md](FIREBASE_SETUP.md).
- **Release workflows depend on maintainer secrets.** The Release workflow
  fails without `FIREBASE_GOOGLE_SERVICES_JSON`, so a guest-only release is not
  published silently. Without all signing secrets, the tag workflow publishes
  a clearly labelled debug prerelease; the maintainer must verify `apksigner`,
  `aapt2` Firebase resources, `SHA256SUMS`, and release notes before
  distributing any release. There is no Play Store publishing; the v5.11.0
  update flow downloads a manifest-validated APK only on explicit user tap and
  hands it to Android's system installer (no silent install), and its real
  newer-release download/installer flow remains unverified as noted above.
- **Backup/import fuzz coverage deferred.** Hostile/malformed backup and
  usage-import files are covered by targeted JVM rejection/validation tests,
  but fuzz testing and exhaustive legacy-fixture matrices are future work.
- **External hand-offs are not verifiable in-app.** GitHub issue creation,
  email delivery, share sheet, clipboard, UPI app and Buy Me a Coffee are
  external Android apps/pages. FleetPulse cannot confirm delivery or payment;
  manual tests should check each hand-off and fallback on a device.
- **Network checks depend on GitHub.** Vehicle-reference refresh, latest-release
  metadata/manifest checks, and the explicit on-tap update APK download are
  optional, offline-safe, and never carry user data; outage/rate-limit/offline
  behavior still deserves periodic manual checks, and no request should block
  local features.
- **Toolchain modernization deferred.** AGP 9 / `compileSdk 37` evaluation is
  intentionally future work; the verified baseline remains JDK 17, Gradle 8.9,
  AGP 8.7.3, Kotlin 2.0.21, `compileSdk`/`targetSdk` 35, `minSdk` 26.
- **Dependency/action updates** rely on Dependabot and manual review; a green
  JVM/CI run does not substitute for the device checklist above.
