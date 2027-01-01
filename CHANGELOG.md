# Changelog

All notable changes to FleetPulse are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project uses [Semantic Versioning](https://semver.org/spec/v2.0.0.html). Version codes are monotonic Android integers and are independent of the Git tag suffix.

The public repository history begins with the 4.1.1 baseline. Earlier private iterations are not reconstructed or back-dated.

## [Unreleased]

### Fixed

- **Cross-device responsive layout pass.** Fixed the Garage/Vehicles header
  collapsing its title/subtitle into a narrow vertical column and the
  vehicle-card action rows squeezing their trailing button into a clipped
  column on compact or large-font displays. Added shared adaptive layout
  building blocks in `ui/components/Common.kt` (`ScreenHeader`,
  `AdaptiveActionRow`, `DialogActionRow`, `AdaptiveHeaderRow`,
  `AdaptiveKpiRow`, `AdaptiveTwoColumn`, `AdaptiveMetricGrid`,
  `AdaptiveValueCopyRow`, `OptionChips`) and applied them across screens,
  dialogs and sheets. Charts now measure and scale labels/margins, wrap
  legends and adapt donut layouts; dialog and form fields scroll into view
  above the IME; the Quick Entry speed dial is bounded to the visible window
  and scrollable; the onboarding floating companion clamps drag in screen
  coordinates; and the add-vehicle wizard step tabs scroll horizontally.
  No business logic, database schema, backup format or sync rules changed.

### Verification

- Added `ui/components/ResponsiveLayoutTest.kt` (16 JVM tests) covering header
  and action-row wrapping, metric-grid column folding and chart label-step
  selection. Android CI run `53182481601` on `2c00d72` passed: reference
  validation (135 records, 469 sources, 0 errors), **571 JVM tests in 56 files**
  (0 failures/errors/skipped), lint **0 errors / 30 warnings / 3 informational**
  and debug APK build (27,171,390 bytes). The initial CI run on `b4e9440`
  caught two Compose compile errors (missing `Placeable.PlacementScope`
  receivers/`constrainHeight` import in `Common.kt`, implicit lambda parameter
  in `Charts.kt`), fixed in `2c00d72`. Device/emulator visual verification on
  compact and large-font configurations remains pending — see
  [docs/VERIFICATION.md](docs/VERIFICATION.md).

## [5.16.0] - 2027-01-01

### Added

- **Vehicle reference database Batch 5 (`1.4.0-batch5`).** Added four
  source-verified Indian records: Volkswagen Polo Highline Plus 1.0 TSI 6MT
  (BS6, Oct 2020 brochure), Honda Amaze VX 1.2 i-VTEC 5MT (3rd Gen, 2025),
  Honda Hornet 2.0 (2025 OBD2B), and Maruti Suzuki Ritz VXi 1.2 K12M 5MT
  (2009). Added manufacturer `volkswagen_india` (Škoda Auto Volkswagen India);
  cumulative totals are 135 records, 42 manufacturers, and 469 sources (14 new
  sources `src_0456`–`src_0469`). Metric A remains anchored at 131/141 = 92.9%
  of the fixed benchmark universe. Updated indexes, manifest checksums, gap
  register, coverage/data-quality/missing-data/discrepancies/duplicate reports,
  the `v1.3.0-batch4` → `v1.4.0-batch5` regression diff, and
  `FLEETPULSE_BATCH_5_REPORT.md`; 131 historical records remain byte-identical.

### Changed

- **Catalogue search typo tolerance and model-first display.** Query tokens of
  4+ characters now match a same-length haystack token with one substitution or
  adjacent transposition (e.g. `ritza` finds Ather Rizta), ranked below
  exact/substring matches; AND semantics are unchanged. The vehicle wizard's
  Model step and Details summary now show the model name as the title with the
  variant as supporting detail, so entries like `Rizta` are discoverable even
  when their variant is `Z (2.9 kWh)`.

### Verification

- Verified on the version-bumped tree (5.16.0 / versionCode 29):
  `py -3 vehicle-reference/scripts/validate_database.py` on both root and
  asset copies **PASSED** (**135 records, 469 sources, 0 errors**; all 166
  mirrored files identical and canonical JSON); `:app:testDebugUnitTest`
  **555 tests / 55 files**, 0 failures/errors/skipped; `:app:lintDebug`
  **0 errors / 29 warnings** (1 info); `:app:assembleDebug` built the debug
  APK (**27,157,994 bytes**, badging 5.16.0 / 29). Not run:
  connected/emulator device or Compose UI pass (no ADB device attached); no
  database schema, backup, sync, or rules changes.
- Published as signed stable `v5.16.0` on `2026-12-31T18:46:51Z` (Android CI
  run `53018801115`; Release workflow run `53018808120`; tag `v5.16.0` at
  commit `b9650c2`): downloaded APK (5,032,216 bytes, SHA-256
  `bcca91a42096f55927b8708a6dba35ec04e6ada14285ad7f7ce54ccbb2c1caf0`), AAB
  (10,134,741 bytes, SHA-256
  `af318e95613028c32a497154900dc1814093ad23a48976cc86837e5afe6eedee`),
  `SHA256SUMS` (283 bytes, SHA-256
  `18d07a3e28d96e76c6b9d3b196d6a9f9a216b58d50728a8a697b8f792f482bf7`), and
  `update-manifest.json` (1,746 bytes, SHA-256
  `5c6fe3093b8cb9689d5cfb5363a2883735cc676a6097aeb27b8ba8f26f0284b2`;
  schema 1, versionCode 29, APK size/SHA-256 match) all matched checksums.
  The APK verifies with APK Signature Scheme v2 (`CN=FleetPulse Release`,
  SHA-256 `eb501a2dd0bfba88f5266691fa652835bf8f2dd8507cb5ef3b49d478f52b9bb1`)
  and contains the injected Firebase resources. No app install, uninstall or
  data clear was performed; `v5.15.0` and all earlier tags/assets remain
  untouched.

## [5.15.0] - 2026-12-31

### Added

- **Battery replacement management (Milestone 8).** Added owner-owned battery
  replacement records from **More → Battery replacements**, each starting the
  next battery generation for a vehicle. Replacing a battery updates active
  capacity and calibration baseline metadata, clears the active full-charge
  observation, and preserves all earlier generation history.
- **Generation-aware battery history.** Usage entries, calibration curves and
  replacement records carry additive generation numbers defaulting to Gen 1.
  Calculation, battery health, adaptive calibration, quick entry and
  calibration templates/import now operate on the active generation; earlier
  generations remain attached to their original curves and observations.
- **Historical analytics separation.** History analytics can filter by **All
  generations** or a specific generation, stored as a local-only preference
  (not cloud-synced), so historical EV health/efficiency is never mixed with a
  replacement battery.

### Changed

- **Room schema v15 (`MIGRATION_14_15`).** Adds additive generation columns
  with Gen 1 defaults and a `battery_replacements` table with a vehicle foreign
  key/index. Existing vehicles, usage, calibration and settings rows are kept
  unchanged by the guarded migration; exported `15.json` is checked in.
- **Backup format v9.** Exports an optional `batteryReplacements` array and
  generation fields, while older v1–v8 backups still import with Gen 1
  defaults and no replacement records. Backup restore keeps existing shared
  guards and transaction semantics.
- **Sync and sharing compatibility.** `batteryReplacements` is a synced entity;
  generation fields are optional in sync payloads and default to Gen 1 for
  older clients. Shared-vehicle replacement records are owner-only writes and
  propagate read-only to members, preserving legacy shared generation behavior.
- Local-only updates to `firestore.rules` and `firestore-tests/rules.test.js`
  allowlist and validate battery replacements and generation metadata, with
  **26/26 rules tests passing locally**; rules are **not deployed**.

### Verification

- Verified on the version-bumped tree (5.15.0 / versionCode 28) with
  `--no-daemon --max-workers=1` and reduced heap: `:app:testDebugUnitTest`
  **551 tests across 55 files**, 0 failures/errors/skipped, including
  `BatteryGenerationTest`, `BackupV9BatteryTest`, updated sync/sharing mapper
  coverage; `:app:lintDebug` **0 errors / 29 warnings**; `:app:assembleDebug`
  built the debug APK (27,134,135 bytes, badging 5.15.0 / 28);
  `:app:compileDebugAndroidTestKotlin` succeeded including the new v14→v15
  migration test; local Firestore emulator rules suite **26/26 passed**.
- Not run: connected `MigrationTest` v14→v15/device UI pass; rules deployment,
  uninstall or app-data clear were not performed.
- Published as signed stable `v5.15.0` on `2026-12-31T14:54:03Z` (Android CI
  run `52984702352`; Release workflow run `52984706950`; tag `v5.15.0` at
  commit `3aca515`): downloaded APK (5,010,961 bytes, SHA-256
  `7fd61bb10e12a5b10b2a51b2b954b3e886da851d7b9aaf65272ee491d1375129`),
  AAB (10,112,472 bytes, SHA-256
  `7a2ddc408c570123d9f8d6883797c7b77459436b9f2e62966d876a8258f37975`),
  `SHA256SUMS` (283 bytes, SHA-256
  `74c38d64b6b472f06e46a8d6ca159909bb20c1244f7fde0fff648be1eab4b0f4`), and
  `update-manifest.json` (1,737 bytes, SHA-256
  `5deef996a12460452552f9925eba01d9d6f83f231e500d6a0e151da0370330b5`;
  schema 1, versionCode 28, APK size/SHA-256 match) all matched checksums.
  The APK verifies with APK Signature Scheme v2 (`CN=FleetPulse Release`,
  SHA-256 `eb501a2dd0bfba88f5266691fa652835bf8f2dd8507cb5ef3b49d478f52b9bb1`)
  and contains the injected Firebase resources. No rules deployment or app
  install/uninstall/data clear was performed; published `v5.14.0` and all
  earlier tags/assets remain untouched.

## [5.14.0] - 2026-12-31

### Added

- **Refill and charging history analytics (Milestone 7).** A dedicated
  **History analytics** screen (reachable from **More** and **Analysis**) is
  now available for one selected EV or petrol vehicle at a time, so EV energy
  and fuel units are never mixed. It provides:
  - Comparative **daily added vs consumed** chart with measured/estimated
    additions stacked separately, allocated consumption from closed verified
    full-to-full intervals, explicit no-data days, incomplete-entry markers,
    and tap-to-inspect day details.
  - EV summary cards (charging sessions, usage/discharging sessions, energy
    added measured/estimated, allocated energy consumed, estimated equivalent
    full cycles, charging spend) and ICE summary cards (refuelling sessions,
    usage sessions, fuel volume added, fuel expenditure, verified/provisional
    average fuel efficiency, allocated fuel consumed). Unsupported metrics are
    omitted; open full-to-full intervals are reported as added-only until
    closed.
  - Chronological date-grouped session feed separated into charging/refuelling
    and usage/discharging sections, showing fill type, status, timestamp only
    when a plausible log-creation time exists, odometer/distance, price/cost,
    EV added %, SoC start/end, battery capacity and segmented SoC bar, ICE fuel
    type/volume, efficiency, notes and calculated errors/checks. Duration,
    charging power, peak temperature and charging quality are not fabricated
    and are omitted because no reliable recorded source fields exist.
  - Filter/customization sheet with **Last 10 days**, **Last 30 days**,
    **Last 6 months** and **All time** ranges, addition/usage visibility
    toggles, and customizable visible session-card metadata. Preferences are
    stored locally in DataStore and are not cloud-synced.
- **Local-only analytics preferences.** New `AppPreferences` keys
  (`analytics_range_key`, `analytics_vehicle_id`, `analytics_show_additions`,
  `analytics_show_usage`, `analytics_visible_fields`) persist display choices
  without any Room schema, backup format, sync payload, or Firestore rules
  changes.

### Verification

- Verified on the version-bumped tree (5.14.0 / versionCode 27) by running the
  `scripts/verify.sh` Gradle tasks individually with `--no-daemon --max-workers=1`
  and reduced heap (`-Xmx1024m` tests, `-Xmx896m` lint/assemble) due to
  phone-hosted memory limits:
  - `:app:testDebugUnitTest`: **541 tests across 53 files**, 0
    failures/errors/skipped (`BUILD SUCCESSFUL in 2m 6s`), including
    `HistoryAnalyticsTest` (10 tests) for EV/ICE analytics, duplicate and
    mutation safety, date ranges, allocated consumption, provisional
    efficiency, partial-charge equivalent cycles, open intervals, incomplete
    sessions, missing values, session-type filtering and metadata preference
    encoding.
  - `:app:lintDebug`: **0 errors / 29 warnings** (`BUILD SUCCESSFUL in 2m 46s`).
  - `:app:assembleDebug`: debug APK **27,068,595 bytes** with badging
    `5.14.0` / versionCode 27 (`BUILD SUCCESSFUL in 1m 29s`).
- No device/Compose UI pass was run for the new History analytics screen;
  duration, charging power, peak temperature and charging quality remain
  omitted because no reliable recorded fields exist. Room schema v14, backup
  format v8, sync payload schema 1 and `firestore.rules` are unchanged from
  5.13.0; no rules deployment was performed. Full results are recorded in
  [docs/VERIFICATION.md](docs/VERIFICATION.md).
- Published as signed stable `v5.14.0` on `2026-12-31T02:59:15Z` (Android CI
  run `52889745554`; Release workflow run `52889754663`,
  non-draft/non-prerelease/`latest`): downloaded
  `FleetPulse-5.14.0-release.apk` (4,994,577 bytes, SHA-256
  `873e706e5cede191225a823a6ad3d790816691dd95eb54b1c057eff0817c4cc2`),
  `FleetPulse-5.14.0-release.aab` (10,042,236 bytes, SHA-256
  `ed19df365f4e44551b92d0c1ef9b93f88a631e62ca68c485336c553b45d0e996`),
  `SHA256SUMS` (283 bytes, SHA-256
  `9802f8faac273dba4ed37749a3cde7ba7b79e311a71782775c4ddeb279bd2416`), and
  the fourth `update-manifest.json` (1,729 bytes; SHA-256
  `aca1224197505c1026f93501f434055bf1259914ec13ed4a99c56358c52dd139`;
  schema 1, versionCode 27, APK size/SHA-256 match, manifest hash in
  `SHA256SUMS`) all matched checksums. The APK verifies with APK Signature
  Scheme v2 (`CN=FleetPulse Release`, SHA-256
  `eb501a2dd0bfba88f5266691fa652835bf8f2dd8507cb5ef3b49d478f52b9bb1`),
  contains the injected Firebase resources, and reports badging `5.14.0` /
  versionCode 27. The release body records release commit
  `c3e2e1efb536a5e160055ff3c9c2817a6dc2749e`. The release-signed APK was not
  installed over the phone's different-key debug package (no uninstall/data
  clear); no rules deployment was performed, and the Compose/device UI pass
  and full device acceptance remain pending. Published `v5.13.0` and all
  earlier tags/assets remain untouched.

## [5.13.0] - 2026-12-31

### Added

- **Advanced cost calculations (Milestone 6).** Electric vehicles now support
  **Conventional EV** and **BaaS / battery subscription** ownership. The form
  captures vehicle purchase price, battery purchase price, initial battery
  deposit, subscription payment/frequency/duration, battery replacement
  responsibility (owner/provider/shared owner share), and editable petrol
  comparison assumptions (petrol reference purchase price, ownership period, EV
  electricity price, petrol price, and annual maintenance/other costs). BaaS
  excludes the rented battery purchase from initial investment, includes the
  deposit and subscription payments, and applies replacement costs only to the
  owner's agreed share; missing inputs are named as incomplete instead of being
  guessed.
- **Editable petrol comparison and savings dashboard.** Dashboard and Analysis
  show an estimated ownership savings card comparing EV upfront/recurring costs
  with a petrol alternative over the entered period, separating **recorded
  actual EV expenses** from **assumptions/estimates** and explicitly labelling
  it as an estimate, not verified real-world savings. Conventional payback keeps
  the existing formula when no new assumptions are entered; BaaS payback
  includes subscription/deposit/replacement rules.
- **Optional rooftop solar charging assumptions.** Settings asks whether a home
  rooftop solar system exists, whether charging is primarily solar, the solar
  share, grid tariff, and optional solar generation/opportunity cost. Estimated
  charging cost uses `Grid-Supplied Energy × Grid Tariff + Solar Energy × Solar
  Cost`; consumed energy remains separate from cost, blank solar cost is labelled
  as ₹0 direct payment (not zero economic cost), and changing solar assumptions
  never rewrites recorded charging entries.
- **Room schema v14 (`MIGRATION_13_14`).** Adds additive vehicle ownership,
  subscription, petrol-comparison and solar-setting columns with defaults and
  preserves all existing data, history and settings. Backup format stays **v8**
  with optional new fields, sync payload schema stays version 1, and local
  `firestore.rules` allowlists/validates the new fields while keeping full
  vehicle payloads inside Firestore's expression evaluation budget; the local
  rules emulator suite passes **26/26** (rules were not deployed in this pass).

### Changed

- **Refreshed documentation screenshots.** All 16 images in
  `docs/screenshots/` were recaptured on 30 December 2026 from the installed
  FleetPulse 5.12.0 debug build (versionCode 25) on the POCO F5 using only the
  synthetic `[SAMPLE]` demo dataset in guest mode. Filenames are unchanged;
  `README.md` provenance/captions and the `docs/VERIFICATION.md` provenance
  table now reflect the 5.12.0 captures.
- **Reorganised README for clearer guidance.** `README.md` now leads with a
  hero and quick links, a short overview, and one screenshot gallery (4
  featured + 12 collapsed); adds a "What's new in 5.12.0" summary, a
  common-tasks table and a compact calculation summary; and trims detailed
  release-engineering notes behind the existing CHANGELOG, VERIFICATION,
  calculation and architecture links. All 16 screenshot links and every
  documentation link are preserved.
- **Swipeable screenshot gallery.** Every screenshot in `README.md` now opens
  `docs/screenshots.html` at that image (via GitHub Pages) instead of a single
  image file, so viewers can swipe left/right, use the previous/next arrows,
  keyboard arrows, or the thumbnail strip to browse all 16 captures without
  going back. Added `.github/workflows/pages.yml` to deploy the `docs/` gallery
  folder; screenshot PNGs are unchanged.

### Verification

- Verified on the version-bumped v5.13.0 tree (2026-12-30): `./scripts/verify.sh`
  succeeded (`BUILD SUCCESSFUL in 8m 7s`) with **531 JVM tests across 52 files**
  (0 failures/errors/skipped; adds `OwnershipCostTest` 19, `BackupManagerTest`
  22, `SyncEntityMapperTest` 7 with omitted-null payload assertions), debug lint
  **0 errors / 29 warnings**, and debug APK 26,970,287 bytes with badging
  `5.13.0` / versionCode 26.
- Connected `MigrationTest` on `emulator-5554` (Android 17): **9/9 passed** with
  0 failures/errors/skipped, including the new
  `migrate13To14_addsOwnershipAndSolarDefaultsAndPreservesExistingData` case.
- Local Firestore rules emulator suite (`firestore-tests`, `npm test`):
  **26/26 passed** (0 failed) including ownership/petrol/solar validation and the
  full vehicle payload create/archive-update expression-budget test. Rules were
  not deployed; published `v5.12.0` and all historical tags/assets remain
  untouched.
- Emulator UI/Compose pass on `emulator-5554` (debug APK 27,024,358-byte
  pre-bump build with the same Milestone 6 code, sample dataset; no uninstall or
  data clear): edited Demo EV 1 to **BaaS / battery subscription** with deposit,
  quarterly subscription, 24-month duration, shared replacement responsibility
  and 35% owner share, plus all petrol-comparison assumptions; verified the
  Dashboard and Analysis **Estimated savings** cards (entered 4.0-year
  assumption, estimate labels, purchase-cost difference, subscription total,
  excluded rented battery price and assumptions list); verified Settings
  rooftop solar validation (share 150% showed the 0–100% error and was not
  saved), then saved 50% solar share, ₹8 grid tariff, ₹1.5/kWh solar cost and
  the primarily-solar label, reopened Settings and confirmed persistence. No
  FATAL/ANR entries appeared in logcat during the pass.
- 2026-12-30 screenshot refresh (no app code changed): 16 genuine `adb screencap`
  captures downscaled from 1080×2400 to 540×1200 RGB PNG (127–196 KB each, under
  the 250 KB limit), each differing from the previous repo image; uiautomator
  text/bounds assertions on every screen, personal-data scan (sample-only
  vehicles, no emails/phones/plates), and logcat check showing no FATAL/ANR
  entries for `com.fleetpulse.app`.
- Published as signed stable `v5.13.0` on `2026-12-31T00:33:26Z` (Android CI
  run `52870422601`; Release workflow run `52870427996`,
  non-draft/non-prerelease/`latest`): downloaded `FleetPulse-5.13.0-release.apk`
  (4,961,805 bytes, SHA-256
  `4cbca4bc7bd3d18025f933c14769013c7c44ea8fd158f0544ed5a5ace4502fb8`),
  `FleetPulse-5.13.0-release.aab` (9,935,237 bytes), `SHA256SUMS`, and the third
  `update-manifest.json` (1,729 bytes; schema 1, versionCode 26, APK
  size/SHA-256 match, manifest hash in `SHA256SUMS`) all matched checksums. The
  APK verifies with APK Signature Scheme v2 (`CN=FleetPulse Release`), contains
  the injected Firebase resources, and reports badging `5.13.0` / versionCode
  26. The release-signed APK was not installed over the phone's different-key
  debug package (no uninstall/data clear); rules were not deployed and all
  historical tags/assets remain untouched.

## [5.12.0] - 2026-12-29

### Added

- **Configurable range reserve (Milestone 5).** Settings now has a reserve
  percentage (default **15%**, validated **0–50%**) and each vehicle shows its
  estimated **total remaining range**, **reserved range**, **usable range** and
  **recommended charge/refuel odometer** from one shared calculation
  (`RangeRecommendation`). Estimates distinguish full-battery/full-tank range
  from remaining range at the current charge level, label rated-efficiency or
  estimated-voltage fallbacks, apply reliable measured battery health once, and
  never invent a recommendation when data is missing.
- **Consistent reserve-aware forecasts and trip planning.** Next charge/refuel
  forecasts use the reserve-adjusted usable range directly (never subtracting
  reserve twice); the Trip estimate screen shows full-battery range, the shared
  range card, reserve-adjusted charge-needed status and reserve assumptions.
- **Room schema v13 (`MIGRATION_12_13`).** Adds `app_settings.reservePercent
  REAL NOT NULL DEFAULT 15.0` additively with a new committed schema file
  (`13.json`) and an instrumented migration test; existing settings and history
  are preserved. Backup format v8 and sync payload schema version 1 carry the
  optional field with a safe default of 15%, and `firestore.rules` validates
  `reservePercent` as null or numeric 0–50.

### Verification

- Verified on the version-bumped v5.12.0 tree (2026-12-29): `./scripts/verify.sh`
  succeeded (`BUILD SUCCESSFUL in 7m 36s`) with **510 JVM tests across 51 files**
  (0 failures/errors/skipped), debug lint **0 errors / 29 warnings**, and debug
  APK 26,888,371 bytes with badging `5.12.0` / versionCode 25. `RangeRecommendationTest` (11), expanded
  `BackupManagerTest` (21), and `SyncEntityMapperTest` (6) pass.
- Not run in this pass: connected `MigrationTest` v12→v13 (compiled as 8 total
  tests), updated Firestore rules emulator tests, and device/Compose UI flows.
  Firestore rules were not deployed. Published `v5.11.0` and all historical
  tags/assets were preserved.
- Published as signed stable `v5.12.0` on `2026-12-30T00:40:00Z` (Release
  workflow run `52646835781`, Android CI run `52646820982`,
  non-draft/non-prerelease/`latest`): downloaded `FleetPulse-5.12.0-release.apk`
  (4,929,041 bytes, SHA-256
  `2f64eb754f77e0917ba627df6ab425bf38a22051fa72392b3150b464aef9843f`),
  `FleetPulse-5.12.0-release.aab` (9,859,457 bytes), `SHA256SUMS`, and the
  second `update-manifest.json` (1,732 bytes; schema 1, versionCode 25, APK
  size/SHA-256 match, manifest hash in `SHA256SUMS`) all matched checksums. The
  APK verifies with APK Signature Scheme v2 (`CN=FleetPulse Release`) and
  contains the injected Firebase resources; badging is `5.12.0` / versionCode
  25. The release-signed APK was not installed over the phone's different-key
  debug package (no uninstall/data clearing); updated rules tests/deployment,
  connected v12→v13 migration test, and device/Compose UI flows remain
  pending.

## [5.11.0] - 2026-12-29

### Added

- **Scrollable, inset-safe dialogs.** Long and multi-action dialogs now share a
  `ScrollableDialog` layout: vertically scrollable body, bounded height for
  small screens and large fonts, system safe-drawing insets, and a fixed action
  footer so Cancel/Save/Confirm stay reachable. Form dialogs reuse it through
  `KeyboardAwareFormDialog`; short notices/confirmations stay compact.
- **Contextual long-press tooltips.** Material 3 long-press tooltips and 48dp
  help icons explain unfamiliar terms and controls such as SoH, reserve-to-reserve
  mileage, payback, kWh/energy units and the Quick Entry calibrate action, with
  the tooltip text exposed to accessibility services.
- **System light/dark theme polish.** Status colours use theme-aware tonal
  palettes across cards, dialogs, charts, navigation, chips and inputs; night
  window resources and system-bar icon contrast follow the effective theme.
- **Manifest-driven in-app updates.** Release tags now publish an
  `update-manifest.json` asset (schema 1: package identity, `versionName`,
  positive `versionCode`, APK URL/size/SHA-256, official release page/notes,
  optional `mandatory` flag) via `.github/workflows/release.yml`, with the
  manifest checksum added to `SHA256SUMS`. Update checks read the manifest when
  present and treat `versionCode` as authoritative; releases without a manifest
  keep the legacy validated release-page-only behaviour. A unique
  network-constrained 24-hour WorkManager check shares its throttled cache with
  startup/resume checks, and manual checks bypass the throttle; offline and
  HTTP failures stay non-blocking.
- **Home update chip and resumable verified APK download.** A newer compatible
  release appears near the top of Home with the available/installed versions, a
  short release-notes summary and release link; non-mandatory releases can be
  dismissed for that release key, while a policy-marked mandatory/security
  update cannot be dismissed (Android confirmation and offline app use still
  apply). Tapping **Download & install** streams the APK into app-private
  `filesDir/updates` storage with percentage/progress bar, HTTP Range resume
  from a saved `.part` file, retry, and obsolete-temp cleanup. Before hand-off it
  verifies size, SHA-256, package name, manifest/`versionCode`, minimum SDK and
  that the APK signing certificates exactly match the installed app; then it
  opens Android's package installer through FileProvider (`ACTION_VIEW`,
  `REQUEST_INSTALL_PACKAGES`, unknown-apps settings when needed) and never
  installs silently.

### Changed

- **Vehicle setup reference bar.** The wizard's selected-options reference bar
  is now a horizontally scrollable row of non-truncating chips instead of a
  clipped single-line summary.
- **Reference specifications and relink sheets.** Content padding moved into the
  scrollable list with bottom safe-area spacing so the final card is no longer
  cropped.
- **Trip vehicle chips.** All eligible vehicle chips are reachable by horizontal
  scrolling, the selected chip is brought into view, and an overflow cue indicates
  more vehicles; eligibility and saved selection are preserved.

### Verification

- `./scripts/verify.sh` green on the version-bumped v5.11.0 tree (2026-12-29):
  **498 JVM tests across 50 files**, 0 failures/errors/skipped (including new
  `UpdateManifestParserTest` 12, `AppUpdateManifestRepositoryTest` 8,
  `UpdateApkDownloaderTest` 19, and expanded `UpdateMetadataParserTest` 14),
  lint 0 errors / 29 warnings, debug APK 26,871,987 bytes (`BUILD SUCCESSFUL in
  4m`). No Room schema (remains v12),
  backup format (remains v8), Firestore rules/indexes, calculation formulas or
  sync semantics changed.
- Release-manifest generation was simulated in a temporary directory from
  `scripts/release-notes.sh` and the workflow's manifest Python snippet: valid
  schema-1 JSON with changelog-derived release notes. The signed stable release
  was published on 2026-12-29 (`2026-12-29T04:21:12Z`; Release workflow run
  `52447002349`, Android CI run `52447002566`): downloaded APK/AAB/`SHA256SUMS`/
  `update-manifest.json` matched checksums, and the APK v2 signature and
  Firebase resources were verified offline. The manifest matched the published
  APK's size/SHA-256 and versionCode 24, and its SHA-256 is listed in
  `SHA256SUMS`; the release-signed APK was not installed over the phone's
  debug-signed package (no uninstall/data clearing).
- Phone-hosted smoke on the POCO F5 (`127.0.0.1:5555`, Android 17) installed the
  fresh debug APK with `install -r` (no prior app package), launched cleanly
  with no FATAL/ANR, completed onboarding, rendered the empty Home state and
  About update card ("You're up to date (5.10.0)."), completed a manual update
  check, and showed the periodic WorkManager check scheduled. Focus was returned
  to OpenCode Mobile; screenshots are in `.opencode/screenshots/m4-*.png`.
- Real end-to-end download and Android installer hand-off of a newer signed
  release remain unverified: `v5.11.0` is the first release publishing a
  manifest, so exercising an in-app update needs a later manifest-backed
  release. The prior published `v5.10.0` release predates the manifest and keeps
  release-page-only behavior. Milestone 3 dialog/theme/tooltip/chip flows were
  not separately device-verified. No app data was cleared or app uninstalled.

## [5.10.0] - 2026-12-28

### Changed

- **Break-even planning redesigned into actual-use payback.** The estimate now
  uses the EV-vs-comparable-petrol running-cost difference (electricity plus
  existing battery wear versus petrol) multiplied by the actual logged daily
  average distance, and divides the EV vehicle cost by that daily saving to show
  payback in days. Battery wear is already in running cost, so battery cost is
  no longer added again. The horizon-in-months input, suggested daily km, and
  year/month display are removed from the wizard, vehicle editor, AI setup and
  dashboard; the actual daily average comes from eligible dated non-Ride-only
  readings and is named as missing until enough data exists. Legacy stored
  `bepHorizonMonths` values remain untouched for compatibility, with no Room
  schema, backup-format or sync-rule changes.

### Verification

- `./scripts/verify.sh` green on the version-bumped v5.10.0 tree: **448 JVM
  tests across 45 files**, 0 failures/errors/skipped (`BreakEvenTest` expanded
  from 9 to 14, alongside v5.9.0's `AdaptiveCalibrationTest` 16), lint 0 errors
  / 29 warnings, and debug APK built. No Room schema (remains v12), backup
  format (remains v8), Firestore rules, or calculation-formula changes outside
  the payback redesign.
- The published release-signed assets/checksums/v2 signature/Firebase
  resources were verified offline. No APK was installed on the POCO F5: the
  on-phone 5.9.0/22 package is debug-signed with a different debug key
  (`CN=Android Debug`, SHA-256 `06c58c7b…b32d065`) than the local debug APK
  (`CN=Android Debug`, SHA-256 `dcdaa8c1…f6578a3`); its `install -r` failed
  with `INSTALL_FAILED_UPDATE_INCOMPATIBLE`, and the release-signed APK would
  likewise require uninstalling/clearing data (not performed). Full publication
  evidence is in [docs/VERIFICATION.md](docs/VERIFICATION.md) and
  [docs/development/RELEASE_HISTORY.md](docs/development/RELEASE_HISTORY.md);
  Compose UI flows remain device/manual verification items.

## [5.9.0] - 2026-12-28

### Added

- **Ageing-aware full-charge observation and optional adaptive calibration.**
  A user-confirmed EV Full Charge is always recorded as 100% SoC even when an
  optional ending `voltsAfter` reading is below the currently configured 100%
  calibration voltage. The reading is stored as an observation on the vehicle
  (`lastObservedFullChargeVoltage`, `lastObservedFullChargeAt`,
  `originalFullChargeVoltage`, `calibrationRevision`, `calibrationUpdatedAt`)
  and never changes calibration by itself. Quick Entry explains the lower
  reading without blocking save and offers **Review Battery Calibration**.
- **Battery Calibration Status.** The Calibration screen distinguishes the
  original/configured 100% reference, the latest observed full-charge voltage,
  the suggestion state, and the last calibration update/revision. After at
  least two non-sample confirmed full-charge observations recorded since the
  last calibration change are consistently below the configured 100% point
  (within 0.3 V), it offers an explicitly confirmed update that moves only the
  100% calibration point through the existing transactional
  `replaceCalibration` path. Lower/middle points, historical usage entries and
  metered energy are unchanged; conflicting curves are explained and rejected.
- **Room schema v12** with additive nullable/defaulted vehicle metadata,
  guarded `MIGRATION_11_12`, exported `12.json`, and a v11→v12 migration test.
  JSON backup v8 and cloud sync vehicle payloads carry the optional metadata;
  legacy backups and older payloads restore safe defaults. Firestore rules
  allowlist and validate the optional fields for personal and shared vehicles.
  Add 16 `AdaptiveCalibrationTest` JVM tests plus backup, sync-mapper,
  sharing-propagation, migration and verification-suite coverage (443 JVM
  tests across 45 files).

### Changed

- Shared-vehicle owner writes propagate calibration metadata and observation
  updates; non-owner member saves never write owner-only vehicle metadata while
  still informing the read-only status display from usage entries.

### Verification

- `./gradlew :app:testDebugUnitTest` green (**443 tests, 45 files**, 0
  failures/errors/skipped); `./scripts/verify.sh` green (lint 0 errors,
  29 warnings, debug APK built); `./gradlew :app:lintRelease :app:assembleRelease
  :app:bundleRelease` green on the version-bumped tree; `firestore-tests`
  **25/25** against the local Firestore emulator.
- Firestore rules/indexes redeployed to `fleetpulse-b9735` on 2026-12-28
  (ruleset `1713642f-abcd-4504-a3c2-c5a199d4feb0`, 39,713 bytes, SHA-256
  `72b53825a888c4e38e5c55de4b9bd24b467be72a97378f16a9edaf231bd43635`) and
  verified byte-identical to local `firestore.rules`.
- Instrumented `MigrationTest` **7/7 passed** on `emulator-5554` on 2026-12-28,
  including `migrate11To12_preservesCurvesAndAddsCalibrationMetadataDefaults`.
- Device pass on the POCO F5 (`25ab73eb`, Android 17) with the configured
  debug 5.9.0 build installed via `install -r` over 5.8.0 preserving data:
  smoke clean (no FATAL/ANR); verified Battery Calibration Status, the Quick
  Entry lower-voltage Full Charge contextual warning and **Review Battery
  Calibration** action, lower-voltage confirmed Full Charges accepted and saved
  as Full Charge (100%), no automatic calibration change from observations, an
  explained conflict rejection when the suggested voltage would not keep the
  curve monotonic, a user-confirmed adaptive update that moved only the 100%
  point (66.5 V, revision 3) with lower/middle points unchanged, and a partial
  charge below the configured full-charge voltage remaining Partial. Test
  entries/curve were removed afterward. The pre-existing same-day equal-date
  ordering quirk made the same-day test rows display ERROR/CHECK rather than
  OK; that is unrelated to this change.

## [5.8.0] - 2026-12-27

### Added

- **Usage-log import vehicle selection.** Before generating an import prompt,
  the person now chooses one or more existing vehicles in a searchable
  multi-select picker. The prompt lists only those vehicles, the parser rejects
  rows for any vehicle outside the selection, and confirmation re-checks the
  selection before saving. Imports still never create vehicles.
- **Explicit fill-type provenance (`fleetpulse.usage.v2`).** New imports use
  `fleetpulse.usage.v2` / version `2`, and every row must declare
  `fillTypeSource`. Only `"explicit"` is accepted; missing, `"unverified"`,
  guessed, or inferred fill types are rejected with a clear reason. The
  generated prompt instructs assistants never to guess a fill type.
- **Canonical short vehicle display references.** Vehicle cards, archived
  vehicles, usage-log rows, and the import picker show a stable display
  reference such as `VEH-7F3A2C` derived from the vehicle's stable sync ID
  (with a deterministic local-ID fallback when no sync ID is visible). Stored
  local IDs and cloud identities are unchanged.

### Changed

- Legacy `fleetpulse.usage.v1` / version `1` documents remain readable for
  backward compatibility, with a preview notice that they carry legacy
  provenance; existing formulas, Room schema v11, backup format v8, sync rules,
  and historical records are unchanged.
- Usage-import preview validation now reports selection and provenance failures
  per row, and the import dialog clears stale previews when the vehicle
  selection changes.

### Verification

- `./scripts/verify.sh` — **425 JVM tests across 44 files**, 0
  failures/errors/skipped: `UsageImportTest` (13, including selection
  restriction, v2 explicit provenance, unverified blocking, and legacy v1
  parsing), `VehicleDisplayIdentityTest` (3), and `SharingTest` (28, including
  shared-calibration owner-write propagation, replacement tombstones, and
  non-owner write rejection); lint 0 errors (29 warnings); debug APK built.
- No Room schema, exported schema, backup format, Firestore rules, or
  calculation-formula changes. Compose import-picker and display-label device
  checks remain manual/pending and are recorded in
  [docs/VERIFICATION.md](docs/VERIFICATION.md).

## [5.7.2] - 2026-12-26

### Fixed

- **Fresh-install first-sign-in record count.** The device-wide `settings`
  singleton is no longer counted as a local/cloud user record when deciding
  whether to upload, download or merge. A fresh device with a private vehicle
  and a shared vehicle now reports only real personal records instead of the
  off-by-one “1 local record; account already has 2 cloud records” prompt;
  the first-sync merge still discovers existing shared memberships when the
  personal account is empty. Settings remain synced/adoptable but excluded from
  conflict counts via `SyncEntityTypes.USER_COLLECTIONS`.
- **Vehicle archive/payload writes rejected by Firestore rules.** Refactored
  `validVehiclePayload` into small helper functions using `p.get(field, null)`
  and an exact envelope `hasOnly` + `size() == 14` check so full-payload
  vehicle creates and archive updates on personal and shared roots stay under
  Firestore's 1,000-expression evaluation limit. Rules emulator coverage adds
  the full-payload create/archive-budget test and optional numeric-field type
  denial cases; suite is now 25/25 passing. The rules are deployed to
  `fleetpulse-b9735` and the remote ruleset was verified byte-identical to
  local `firestore.rules` (38,655 bytes, ruleset
  `3ac52529-8867-41c5-a68a-a05ea5750a33`, SHA-256
  `aad8e336e6b5a0bf57d6e9cbf322bad6e02d584ae94591d7f8c6ec869bc5f3b5`).

### Changed

- **Backup restore is a full dataset replacement with read-only restored-shared
  verification.** Restoring a backup replaces vehicles, usage, maintenance,
  prices, calibration, reserves, schedules, settings, sync metadata and
  sharing mirrors in one Room transaction, so current non-backup records
  disappear by design and dropped owned rows become cloud tombstones. Legacy
  v8 backups with `sharedVehicleId` keep stable IDs and optional conflict
  bases, preserve account isolation, and recreate read-only
  `SharedMembershipStatus.UNVERIFIED` viewer placeholders per restored shared
  row/account after clearing sharing mirror tables; both shared and private
  vehicles in a two-vehicle restore remain visible. The ViewModel triggers
  shared sync after restore: `SyncEngine` adopts unowned restored shared rows
  on initial, incremental and pure-download sync, `syncShared` verifies live
  membership and updates the real role, or marks absent access `REVOKED` and
  fails pending shared writes while preserving local data for review/export.
  Until verified, restored shared rows stay read-only with a sync-to-verify
  explanation.
- **Restore guard includes restored-unverified sharing.** Backup restore is
  blocked locally while any account on the device has an ACTIVE, REVOKED or
  restored-UNVERIFIED shared vehicle; the guard toast and UI documentation
  explain that the user can sync to verify restored access or stop sharing
  first.

### Verification

- `./scripts/verify.sh` — **417 JVM tests across 43 files**, 0 failures, lint
  0 errors (29 warnings), debug APK built (`SharingTest` 27,
  `SyncManagerTest` 11, `SyncRestorePlannerTest` 8, `BackupV8SyncTest` 4).
- `cd firestore-tests && npm test` — **25/25** rules-emulator tests passing;
  deployed ruleset verified byte-identical (details above).
- The v5.7.2 Release workflow (run `51965523292`) published the signed
  configured APK/AAB with injected Firebase configuration; download checksums,
  APK v2 release signature, and Firebase APK resources were verified, and the
  published APK installed with `install -r` over v5.7.1 on the POCO F5
  preserving data and launching cleanly (update/launch smoke; the four fixes
  remain JVM/rules-verified and not individually device-exercised). Publication
  details are recorded in [docs/VERIFICATION.md](docs/VERIFICATION.md) and
  [docs/development/RELEASE_HISTORY.md](docs/development/RELEASE_HISTORY.md).
  Historical published v5.7.1 and immutable v5.7.0 tags/assets remain unchanged.

## [5.7.1] - 2026-12-25

### Configured public release builds

- **The Release workflow now injects Firebase configuration from an encrypted
  GitHub Actions secret.** `FIREBASE_GOOGLE_SERVICES_JSON` is written only to
  the ephemeral runner's gitignored `app/google-services.json`; the workflow
  validates the `com.fleetpulse.app` Firebase app ID, Android API key, and Web
  OAuth client, fails instead of publishing a guest-only release when the
  secret is missing or invalid, and confirms the built APK contains
  `google_app_id` and `default_web_client_id` before publishing. No Firebase
  configuration is committed to Git; fresh clones and Android CI artifacts
  remain guest-only unless supplied locally.
- **Public v5.7.1 release APK/AAB support optional Google sign-in, personal
  cloud sync, and multi-user vehicle sharing.** App behavior, Room schema v11,
  and backup format v8 are unchanged from 5.7.0; the release uses the same
  package and release signing certificate, so a signed v5.7.0 install updates
  in place with data preserved. The historical v5.7.0 GitHub release assets
  remain unchanged and guest-only.
- **Verification:** `./scripts/verify.sh` — 408 JVM tests across 43 files,
  0 failures, lint 0 errors (non-blocking warnings only), debug APK built; the
  Release workflow builds and verifies the signed configured APK/AAB with
  `apksigner` plus Firebase resource checks. Published assets, checksums,
  signature, and device/update evidence are recorded in
  [docs/VERIFICATION.md](docs/VERIFICATION.md) and
  [docs/development/RELEASE_HISTORY.md](docs/development/RELEASE_HISTORY.md).
  Verified real Google sign-in evidence remains the configured debug build
  (2026-12-24) and configured release-signed builds on the POCO F5; two-device
  live refresh, cross-app invitation deep-link/share-sheet hand-off, runtime
  viewer role, configured account deletion, and full multi-device
  personal-sync/conflict flows remain unverified and are not claimed.

## [5.7.0] - 2026-12-25

### Multi-user vehicle sharing & collaborative logging (Release 3)

- **One canonical shared vehicle per fleet.** An owner shares an existing
  vehicle under a stable shared identity at `/sharedVehicles/{vehicleId}`;
  members receive the same vehicle ID and shared history instead of a copied
  cloud vehicle. Sharing an existing synced vehicle moves/copies the canonical
  root and non-deleted shared children (usage/charging/fuel/ride-only,
  maintenance, schedules, calibration, reserves) with the same `syncId`s and
  replaces the owner's old `/users/{uid}` copies to avoid duplication; failures
  leave the private vehicle/local data untouched. Private tariffs and settings
  are never shared.
- **Roles enforced server-side.** Owner (full control, manage members/roles,
  schedule/calibration/vehicle config, invite/revoke, atomic ownership
  transfer, owner-confirmed stop sharing), Editor (add shared entries and
  edit/delete only own records via tombstones), Viewer (read-only). UI/ViewModel
  guard actions and explain restrictions, while Firestore Rules enforce
  membership/roles/revisions/immutable attribution/cross-vehicle bindings and
  immediate access loss after removal/revocation/stop sharing.
- **Practical invitation flow.** 256-bit unpredictable single-use tokens as
  invitation document IDs with 7-day expiry; shareable link
  `fleetpulse://invite?v={vehicleId}&t={token}`, manual code
  `{vehicleId}:{token}`, Android share sheet, and manifest deep-link handling
  (no deprecated Firebase Dynamic Links). Optional email is an acceptance
  match only; email-free invitations work for existing/new Google accounts.
  Preview/accept require signed-in cloud connectivity and explain offline
  limits; expired/revoked/accepted tokens and duplicate memberships are
  rejected; accepting consumes the token atomically and creates only the
  invitee's membership.
- **Shared logging, attribution and audit.** Room-first saves with
  `sync_records.sharedVehicleId` route to shared collections through the
  existing sync engine, retaining formulas/calculations and offline pending
  queue/retry/idempotency. Immutable creator/timestamps plus last-modified
  attribution drive safe “Added by …” labels (fallback member labels, never raw
  UIDs/tokens). Append-only `/sharedVehicles/{vehicleId}/auditLog` records
  share/stop/invite/member/role/ownership changes and shared record
  updates/deletes.
- **Offline/revocation and lifecycle safeguards.** Removed/revoked members'
  pending local records are preserved as `FAILED` with an explanation and never
  uploaded under another account; local shared-vehicle deletion and backup
  restore are blocked while active/revoked shared vehicles exist to protect
  history/audit. Targeted foreground listeners + debounced incremental sync +
  Room updates refresh shared data without polling. Owner-confirmed atomic
  ownership transfer updates root and both membership roles in one transaction;
  stop sharing disables access, clears members/invitations, and returns owner
  records to personal sync.
- **Schema v11 + rules/indexes/tests.** Additive `MIGRATION_9_10` adds nullable
  `sync_records.sharedVehicleId` (indexed) and four local-only sharing mirror
  tables (`shared_vehicles`, `shared_members`, `shared_invitations`,
  `shared_sync_cursors`) without changing existing rows; backup remains v8 with
  optional `sharedVehicleId`. Schema v11 (`MIGRATION_10_11`) rebuilds
  `shared_vehicles` with composite primary key `(vehicleSyncId, memberUid)`
  (copying existing rows unchanged) so same-device accounts keep independent
  roles/statuses for one shared vehicle; shared visibility/write ownership keeps
  another account's private and pending/failed shared rows isolated, and an
  empty personal account runs a first merge pull to discover shared
  memberships/history. `firestore.rules` adds shared member/role/token/audit
  enforcement (plus separate personal `get`/`list` rules and transaction read
  allowances for absent root/member reads) and `firestore.indexes.json` adds the
  collection-group `members.uid` index. Added `SharingTest` (23 JVM tests) and
  `SyncManagerTest` (9, incl. empty-account discovery), 13 shared
  rules-emulator tests (24/24 total), and the v9→v10/v10→v11 instrumented
  migration tests (6/6 on `emulator-5554`). `./scripts/verify.sh` green:
  **408 JVM tests in 43 files**, lint 0 errors (29 warnings), debug APK.
- **Configured real-project verification (2026-12-24, `fleetpulse-b9735`).**
  With a local (gitignored) `app/google-services.json`, registered debug SHA-1,
  and deployed rules/indexes (deployed ruleset verified byte-identical to local
  `firestore.rules`, 40,825 bytes, ruleset
  `5696f5f5-9ac9-4dfa-a1f3-fb2d6eb2fe31`), a configured debug build on the POCO
  F5 verified real Google sign-in and same-device two-account owner/editor
  sharing against production Firestore: sharing an existing vehicle preserving
  ID/history, editor offline add/edit/delete of own entries, no edit/delete on
  another member's entry, invitation creation via UI and acceptance via the
  `{vehicleId}:{token}` code plus email-mismatch/revoked/reused denials, owner
  removal with server membership deletion and preserved failed local pending
  record never uploaded, atomic ownership transfer both directions, stop sharing
  returning owner data to personal sync, re-sharing, and backup-restore/
  shared-vehicle delete guards. **Still unverified:** two separate physical
  devices (live refresh/concurrent conflict convergence), cross-app
  `fleetpulse://invite` deep-link/share-sheet hand-off (acceptance used **Join
  shared** code), runtime viewer role, configured account deletion, and full
  multi-device personal-sync/conflict flows. `app/google-services.json`
  remains uncommitted/gitignored so fresh clones and CI are guest-only. See
  [docs/SHARING.md](docs/SHARING.md) and
  [docs/FIREBASE_SETUP.md](docs/FIREBASE_SETUP.md).

### Personal cloud sync, schema v9 & backup v8 (Release 2)

- **Optional personal Firestore synchronization.** In builds with
  `app/google-services.json`, a signed-in Google account can sync selected
  personal records to `/users/{uid}/...`: vehicles, usage/charging/fuel entries,
  maintenance records, maintenance schedules, price history/tariffs,
  calibration points, reserve readings, and the singleton settings row. Room
  remains the local source of truth; calculations and every screen stay local;
  bundled reference data, `isSample` demo rows, `app_meta`, diagnostics, and
  backups/CSV files are excluded. Guest and unconfigured builds never touch
  Firestore.
- **First guest → account decision.** Signing in compares local eligible record
  counts with cloud document counts and asks whether to upload local data,
  download from cloud, or merge local and cloud (recommended). Nothing uploads
  before that decision; merging keeps both sides, adopts exact duplicates, and
  never overwrites a non-empty local database with an empty cloud. Errors and
  interruptions remain retry-safe.
- **Offline-first pending queue and durable recovery.** Local saves commit Room
  rows plus `PENDING` sync metadata in one transaction and return immediately;
  a coalesced network-constrained WorkManager job uploads when connectivity
  returns, with exponential backoff and 6-hour periodic recovery. Temporary
  failures retry; content hashes and revision checks make interrupted/lost-
  response retries idempotent and prevent duplicate documents. Foreground
  listeners run only while the UI is started, skip initial snapshots, allow one
  newest-change query per collection, and debounce; there is no polling.
- **Conflict policies without silent data loss.** Sync uses server revision
  numbers and content hashes, not device clocks. Structural records (vehicles,
  schedules, settings) use three-way field merge and keep the cloud value on a
  same-field conflict; log/expense records
  (usage/maintenance/tariffs/calibration/reserves) preserve a conflicting local
  version as a new record and upload it. Local deletes create tombstones and
  cloud tombstones cannot be resurrected (fixed `settings` exception), so stale
  offline devices cannot recreate deleted rows; local primary-key reuse gets a
  fresh stable sync identity.
- **Account isolation, sign-out, and deletion cleanup.** Per-UID DataStore
  keys isolate setup state, last-sync time, and incremental cursors. Sign-out
  keeps all local rows in guest mode and stops sync/listeners. While another
  account is signed in, `SyncVisibility` hides rows owned by the previous
  account from screens/snapshots/backups; the device-level Room cache and shared
  settings row are documented limitations (not per-account encryption). Account
  deletion uses a real `FirestoreCloudDataCleaner` to delete `/users/{uid}` in
  400-document batches before deleting the Firebase user, then detaches local
  sync metadata from that UID without deleting local rows.
- **Account UI.** The Account screen shows the signed-in account, sync enabled
  switch, last successful sync, pending-change count, Synced/Waiting to
  sync/Syncing/Sync failed states, initial local/cloud decision, and retry/sync
  actions. Home stays free of sync clutter.
- **Room v9 / backup v8.** Additive `MIGRATION_8_9` adds `sync_records` with
  stable UUID sync IDs, owner UID, timestamps/authors, sync state, tombstone
  flag, schema version, remote revision, base payload, payload hash, and last
  error; it backfills non-sample user rows and fixed `settings` metadata
  without altering existing tables. Backup v8 includes optional filtered
  `syncRecords` metadata; v1–v7 backups still import, restore preserves supplied
  IDs/ownership, tombstones dropped owned rows, and never tombstones fixed
  `settings`.
- **Strict Firestore Security Rules + tests.** Rewrote `firestore.rules` with
  default deny, authenticated owner-only paths, exact envelope/payload/range/
  date validation for every collection, revision increments, immutable
  ownership/creation metadata, and tombstone finality. Added 11 rules tests
  (`firestore-tests/`) run against the local Firestore emulator with
  `@firebase/rules-unit-testing` and Java-17-compatible `firebase-tools`
  13.35.1; all 11 pass. No permissive test rules remain.
- **Tests/build:** 38 new JVM tests (sync engine/manager/mapper/restore
  planner/visibility and backup v8) brought the Release 2 milestone to
  **384 JVM tests across 42 files, 0 failures**; `./scripts/verify.sh` passes
  (lint 0 errors, debug APK built). Instrumented `MigrationTest` then had 4
  tests (including v8→v9 and v7→v9); local-emulator Firestore rules suite
  11/11.
- **Firebase configuration at the Release 2 milestone:** `app/google-services.json`
  was still absent and ignored, so real Google sign-in, multi-device sync,
  conflict handling, account-deletion cleanup, and rules deployment had not yet
  been runtime-verified. Release 3 adds deployment and configured same-device
  verification; follow [docs/FIREBASE_SETUP.md](docs/FIREBASE_SETUP.md) for
  setup and full design in [docs/CLOUD_SYNC.md](docs/CLOUD_SYNC.md).
  Multi-user sharing arrived separately in Release 3
  ([docs/SHARING.md](docs/SHARING.md)).

### Optional account foundation & Google sign-in (Release 1)

- **Guest mode remains the default.** Added an optional Account screen
  (**More → Account**) and a guest-only fallback; onboarding, tracking,
  calculations, reminders, and backups never require sign-in or Firebase.
- **Firebase foundation.** Added Firebase BoM 33.16.0 (Authentication and
  Cloud Firestore), AndroidX Credential Manager + Google Identity for Google ID
  tokens, and the Google Services plugin 4.4.4. The plugin is applied only when
  `app/google-services.json` exists; its absence produces a guest-only build
  and a clear “Google sign-in not configured” state instead of a crash.
- **Optional Google sign-in and account lifecycle.** `More → Account` offers
  **Continue without an account** or **Sign in with Google**. Cancellation,
  missing Google account, offline, invalid/expired credentials, rate-limit, and
  configuration failures are mapped to user-safe messages. Displays the
  signed-in name/email, observes Firebase auth-state changes for session
  restoration, reuses an existing session to prevent duplicate attempts, and
  supports sign-out without touching local data.
- **Account deletion.** Confirmed via dialog with explicit cloud/local effects:
  fresh Google verification/reauthentication is required, cloud-owned data is
  cleared through a `CloudDataCleaner` boundary before the Firebase user is
  deleted, and local vehicle/usage/maintenance/settings/backups and the user's
  Google Account are untouched. Release 1 has no cloud sync, so the cleaner is
  a documented no-op.
- **Local data preserved by construction.** No Room schema or backup change.
  Sign-in adds only optional DataStore metadata (`linked_account_uid` and a
  generated `local_dataset_id`); vehicle IDs, relationships, and records are
  never replaced or deduplicated against cloud data.
- **Firestore foundation only.** Added restrictive owner-only
  `firestore.rules`, empty `firestore.indexes.json`, and `firebase.json`. No
  public writes, no reads/writes, no sync, and no multi-user sharing in Release 1.
- **Tests:** 20 new JVM tests with test doubles cover guest fallback, sign-in
  success/cancellation/network/invalid/expired failure paths, persisted-session
  reuse, concurrent duplicate prevention, sign-out preserving local data, and
  account-deletion reauth/cloud-cleanup ordering. At the Release 1 milestone
  there were 346 JVM tests across 36 files, 0 failures; lint 0 errors; debug APK
  builds.
- **Device smoke (guest build on POCO F5):** installed over existing data with
  `install -r`, verified More → Account / Continue without an account and the
  unconfigured guest state; no FATAL/ANR; local vehicle/usage/etc. counts and
  vehicle IDs unchanged. At the Release 1 milestone Firestore rules had not
  been deployed to a real project and real Google sign-in was not yet
  runtime-verified because `app/google-services.json` was absent (Release 3
  later added deployment and configured verification) — see
  [docs/FIREBASE_SETUP.md](docs/FIREBASE_SETUP.md).
- **Not included in Release 1 itself:** cloud synchronization, Firestore
  runtime usage, multi-user sharing, email/password sign-in. Those capabilities
  arrived in Release 2 and Release 3.

### Navigation, onboarding chip & Quick Entry discoverability (Chunk 5)

- **Pinned top app bars on every More sub-page.** Analysis, Trip estimate, Data
  management, Settings, Calibration, User Guide, Calculation verification,
  Feedback & Support, Email Feedback & Support, Report a Bug, Suggest an
  Improvement, Send General Feedback, About FleetPulse and Support FleetPulse
  share a `SubpageScaffold` whose Back button, title and subtitle stay fixed at
  the top while only the page content scrolls. Status-bar/edge-to-edge insets
  are preserved without double padding, and unrelated top-level screens keep
  their existing header behaviour.
- **Dismissible setup chip.** The minimized floating onboarding/setup chip above
  the bottom navigation bar has a 48dp close control (`Dismiss setup shortcut`). Dismissing it persists `onboarding_chip_dismissed` in DataStore so
  the chip stays hidden across restarts; tapping the chip still resumes the
  tutorial at its saved step. Replaying onboarding (Getting Started / Settings
  → Replay getting started) resets both onboarding completion and chip
  dismissal.
- **Single-tap Quick Entry speed dial.** Replaces the hidden long-press and
  modal bottom sheet with one tap on the FAB opening a compact four-option
  menu anchored above it. The last-used available action is highlighted as
  primary and placed at the bottom, nearest the thumb; unavailable EV/fuel
  actions remain visible but disabled with a reason, and an empty fleet offers
  **Add a vehicle first**. Selection performs the existing action; selecting,
  tapping outside, pressing Back or toggling the FAB closes the focusable
  popup. Rows expose clear labels, icons and accessibility descriptions.
- **No calculation or data changes.** No database schema, backup format or
  calculation logic changed.

### AI-first vehicle addition & configuration import (Chunk 4)

- **AI-assisted setup is the primary Add Vehicle entry.** The Find step now opens a
  guided flow above the existing catalogue and manual options: enter only the clues
  you know, copy a research prompt, then paste or open the AI reply as `.json`.
- **Prompt generated from the real import metadata.** The prompt describes
  `fleetpulse.vehicle_config.v1`, all supported spec keys with types/units/ranges,
  allowed category/propulsion/fuel/verification values, and exact JSON/null rules. It
  recommends a general web-enabled assistant with a free tier; no API key, login or
  subscription is needed.
- **Strict local validation.** Pasted and picked files (200 KB cap) are parsed
  offline; unknown fields, unsupported schema versions, wrong JSON types, out-of-range
  values, placeholder strings like `"unknown"`, contradictory verification/source
  rules, model-year mismatches and unsupported propulsion/fuel combinations are
  rejected with path-qualified messages. The same checks run again on edited drafts
  before saving.
- **Editable review with provenance.** Imported verified specs, AI estimates, edited
  values and unknown fields are labelled separately; every value can be edited,
  verification and sources are shown, and saving requires explicit confirmation.
- **Duplicate confirmation.** Possible duplicates (normalized registration, same
  reference identity, or same name/category/energy) are reported before adding and
  require **Add anyway**. Existing vehicles and usage logs are never modified.
- **Manual fallback preserves work.** The full manual/catalogue wizard remains
  available; switching to manual pre-fills matching clues while the AI prompt inputs
  and pasted JSON stay in wizard state.
- **No storage migration and no network calls.** Imported values map onto existing
  `Vehicle` columns plus a canonical `referenceRawJson`, so `ReferenceSpecs`,
  `ServiceSchedule` and `VehicleSpecs` work unchanged. No schema v8 or backup v7
  changes are needed.

### Maintenance & vehicle configuration (Chunk 3)

- **Reference-driven service schedules.** Vehicles with a published service
  interval now get an automatic next-due date/odometer/operating-hours reminder
  derived from the latest record in the bound category. Missing intervals or
  baselines are reported explicitly, never guessed. Owners can override the
  category and interval per vehicle, or set a starting date/odometer for used
  vehicles.
- **One-tap Done flow.** Service notifications carry a Done action that opens a
  prefilled but fully editable completion form; nothing is saved until Save.
  Reminders are deduplicated by status/due signature and cancelled when resolved.
  Derived reminders feed the Home attention list and vehicle card.
- **Reference specifications in the vehicle profile.** A Specs sheet groups
  tyres, engine oil, cooling/filters, service schedule and warranty/handbook
  from the vehicle's own stored record, with verification and publisher, and
  explicit "not published" states. User-changed values are labelled separately.
- **Vehicle relinking.** Search and compare a new reference record, see the
  changed fields, choose Keep mine / Use reference per conflicting field, and
  apply on confirmation. Vehicle ID and all usage, maintenance and calibration
  history stay intact.
- **Oil Change category** added to defaults and backfilled at read time for
  existing settings without dropping custom categories. The **All** maintenance
  filter chip moved to the leftmost position.
- **Schema v8 / backup v7** (additive): `maintenance_schedules` table,
  `maintenance_entries.parts`, and instrumented Room migration tests.

## [5.6.0] - 2026-12-12

### Home dashboard redesign (2026-12-12)

- **Guided Home hierarchy.** Home now reads filters → sample notice → compact
  vehicle cards → **What needs attention** → running summary → mileage and
  efficiency → detailed-analytics links. The large multi-line title, eight KPI
  tiles and all Home charts are gone from the default view.
- **Action-only attention list.** Overdue/due-soon service, verified low
  mileage, flagged entries, missing tank/battery capacity and reliable
  next-charge/refuel estimates appear with one action each. Predictions without
  enough history no longer repeat a "not enough data" row for every vehicle;
  they are explained in Analysis. The policy lives in
  `DashboardPresentation` and is unit-tested.
- **Honest empty and partial states.** A vehicle with no entries shows one
  sentence and a Log action instead of two misleading `—` metrics. A period
  without usage says so and offers **Show all time**. No empty chart is drawn.
- **Moved detail to Analysis.** A new **Distance & usage** tab holds
  distance-by-vehicle (ranked bars), monthly distance, the fleet/vehicle trend
  and the expected next refuel/charge. **Costs** gains a monthly running-cost
  chart; **Energy & battery** now hosts battery health (SoH). Home links open
  the matching tab through `analysis?tab=…`.
- **Garage hand-off.** Tapping a vehicle card opens the Garage scrolled to that
  vehicle (`vehicles?focus=<id>`). The vehicle card Log action opens the correct
  EV-charge or petrol-fill form directly.
- **Chart label clipping.** Bar-chart category labels are measured and
  ellipsized to their slot, so long vehicle names no longer overprint each
  other.

### Dashboard & analytics enhancements (2026-12-11)

- **Estimated EV battery health (SoH).** The dashboard now shows a battery-health card with a percentage only when metered wall kWh and dashboard Battery % describe wide charges (≥40 points). It reports data confidence, the number of charges used, estimate spread, range retention as a separate calculated figure, and the last calibration time. Narrow top-ups and voltage/OCV-only charges cannot measure capacity, so an honest **Not available** state replaces a fabricated number.
- **Break-even explainer.** An info action beside the EV break-even line explains, in plain language, what the estimate means, the included electricity, battery-wear and petrol costs, the formula, the exact efficiency basis and tariffs used, and the assumptions. It reads the existing `BreakEvenPlan`, so the explanation cannot drift from the calculation.
- **Reserve-to-reserve mileage.** Fuel vehicles can record the odometer at reserve. Two readings and the eligible refills between them produce an alternative km/L estimate with cost per km. It is stored separately, never enters a full-to-full stretch, and is used for cost per km only when no verified basis exists.
- **Low-efficiency maintenance hint.** When the last three verified stretches are at least the configured shortfall (default 20%) below the rated mileage, the dashboard suggests inspecting tyre pressure, brakes, chain/drive, air filter and alignment. The wording says rated mileage is a reference and does not claim a service is required. The threshold is editable in Settings.
- **Expected next refuel or charge.** A reactive estimate from recent daily distance and remaining range, with separate EV and fuel paths. It shows a date only for regular, recent data under a 60-day horizon; otherwise it shows a rough range or an explicit unavailable reason.
- **Schema v7 / backup v6.** Adds `reserve_events`, nullable `calibration_points.recordedAt`, and `app_settings.lowEfficiencyWarningPct` via an additive migration. Backups include reserve readings, calibration timestamps and the threshold, and still read v1–v6.

### Usage logging & calculation integrity (2026-12-11)

- **Optional dashboard battery % on EV charging logs.** Full and partial charges can record Battery % before/after alongside the existing voltage inputs. Dashboard readings override the voltage-derived percentage for that side, impossible values and backwards transitions are rejected, and a full charge is 100% without inventing a stored reading. The fields are offered only when the vehicle's reference record identifies a battery-electric or plug-in powertrain.
- **Ride-only rows no longer distort efficiency.** They stay in history and total distance, but are excluded from km/L, km/kWh, full-to-full mileage, running cost per km, break-even, and measured EV-vs-ICE savings. The odometer gap is absorbed by the next normal reading so a full-to-full stretch keeps its real distance.
- **Tariff prefill for new logs.** New usage entries start with the unit price effective on the selected date. Editing or clearing it creates a per-entry override; a missing tariff stays blank and is reported instead of fabricated, and history is never rewritten.
- **Vehicle-specific plausible distance.** The global 250 km cap is replaced by the vehicle's tank capacity × rated km/L, or its rated electric range, with a 1.3 allowance. Each partial refill/charge since the last full fill widens the allowance, so 5–10 partial refills are accepted. Missing specifications fall back to the configured limit and the CHECK message says which basis applied.
- **Usage-log JSON import.** The Usage Log has an Import action with a copyable AI prompt (no API key, no in-app AI call), paste or `.json` picker, full-document validation, per-row Valid/Duplicate/Invalid preview, duplicate detection against history and within the payload, and a transactional append of valid rows only. Existing records are never edited or partially imported.
- **Schema v6 / backup v5.** Adds nullable `socBefore` and `socAfter` to `usage_entries` via an additive migration; backups now write version 5 and still read v1–v5, restoring absent percentages as `null`.

### Verification (2026-12-11)

- `:app:testDebugUnitTest` — 230 tests, 0 failures, including new battery-SoC, ride-only, tariff, vehicle-range, and JSON-import suites.
- `:app:lintDebug` and `:app:assembleDebug` — green.
- No device deployment was required for this documentation-only verification note; runtime testing remains on the project roadmap.

### Verification (2026-12-12)

- `./gradlew :app:testDebugUnitTest` — 254 tests, 0 failures (26 files; 54 more
  than the 5.5.0 baseline of 200, including 5 new `DashboardPresentationTest`
  cases).
- `:app:lintDebug` and `:app:assembleDebug` — green via `./scripts/verify.sh`.
- Device smoke test on the POCO F5 (development build, existing data
  preserved): Home checked with all vehicles, one vehicle and a period with no
  usage; the six-vehicle list collapsed and expanded; attention rows, running
  summary, mileage/break-even/reserve blocks and analytics links rendered; a
  vehicle card opened the Garage scrolled to that vehicle; the new Analysis
  `Distance & usage`, `Costs` and `Energy & battery` (SoH) tabs opened from
  Home; no FATAL exception or ANR in logcat.
- Release APK/AAB signing and publication are performed by the `v5.6.0` tag
  workflow; checksums and the signing state are attached to the GitHub Release.
- Screenshots: `docs/screenshots/01-dashboard.png` and `07-analysis.png`
  refreshed from the 5.6.0 development build; raw device captures in
  `.opencode/screenshots/final-home-*.png` and `final-analysis-usage.png`.

## [5.5.0] - 2026-12-02

### Added

- **Trip estimate (More → Trip estimate).** Plan a distance and see the energy and cost it needs, the charge left at the current pack voltage, and an explicit status — enough charge, charge needed, or charge-left not estimated. Electric vehicles use the last verified stretch first, then the all-time charge average, then the rated range; petrol vehicles use the verified refill efficiency. The estimate names its basis, reuses the date-scoped tariff, and lists its assumptions. A missing input is named rather than zero-filled, and battery wear, maintenance and traffic are explicitly excluded.
- **AI calibration prompt from the pack voltage.** The calibration screen now accepts a nominal battery voltage (prefilled from the reference database when known) and generates a copyable, locale-safe JSON prompt for any external AI, with a **Copy prompt** action. The prompt-scaling rule is covered by tests; pasted output still goes through the existing validated importer.
- **Quick Entry remembers the vehicle you actually log against.** The form now falls back to the vehicle of the last saved entry (then the dashboard filter, then the first active vehicle) instead of always opening the first one. The preference is validated on read, so an archived or deleted vehicle cannot trap the form.
- **Optional default tariff from an entry.** When a price is typed on an entry, a checked-by-default **Use as default energy rate for future entries** option writes the tariff effective from that entry date. An existing row for the same source and date is corrected rather than duplicated; an unchanged price is a no-op; costs before that date never change.
- **Star and share card (About).** One card with **Star on GitHub** and **Share app** — both plain Android hand-offs with no new permission or background work.
- **App update check (About → App updates).** The app now compares its installed version with the latest stable GitHub release and reports one explicit state: up to date, update available, offline, service unavailable, or invalid metadata. Release metadata is treated as untrusted: the tag must be a semantic version, drafts and prereleases are never offered as stable, and the release-page URL must be `https://github.com/tejasmachchhar/FleetPulse/releases/...`. The UI shows the release title, date, and a short notes preview, and opens the validated page only when the user taps **View release page**. FleetPulse never downloads or installs an APK. Automatic checks are throttled to one request per 24 hours and reuse cached metadata; manual checks bypass the throttle and always report the outcome. HTTP errors, rate limits, timeouts, malformed JSON, and invalid URLs are handled without blocking any offline feature.
- **Real device screenshots and README gallery.** Sixteen genuine captures from the release-signed Android app live in `docs/screenshots/` and appear as a hero strip and labelled gallery in the README: dashboard, garage, usage log and entry detail, quick entry, maintenance, analysis, trip estimate, vehicle setup, calibration, settings, data management, feedback hub, bug report, about, and calculation verification. They were taken on the POCO F5 with the synthetic `[SAMPLE]` dataset, then downscaled to 540 px wide and recompressed; no mockups or retouched UI.
- **Richer synthetic demo dataset.** `domain/SampleData.kt` seeds seven vehicles instead of three: the original EV/petrol workbook fixtures (Vh1–Vh3, unchanged) plus a petrol sedan (Vh4), petrol auto-rickshaw (Vh5), hours-tracked petrol generator (Vh6), and an archived 2025 scooter (Vh7). It adds 13 usage entries, 5 service records, and a 2025 petrol tariff (₹88.00/L), and raises the default plausible-distance threshold from 250 km to 600 km so a normal car refill is not falsely flagged. The extra vehicles are petrol or hours-based only, because the engine does not model Diesel/CNG running cost.

### Changed

- **Add-vehicle wizard summary and safe category changes.** A single-line summary (`Category · Manufacturer · Model`) now sits under the header, above the step tabs, so the selection stays visible while scrolling. Changing category when a manufacturer or model is already selected opens a confirmation that names exactly what will be cleared; nothing is discarded silently.
- The manifest declares the `INTERNET` permission for two optional, anonymous checks against this project's public GitHub repository: reference-database updates and the latest stable app release (see PRIVACY.md). No user data is ever transmitted, and no request is made when the app is offline.
- The About and More screens' privacy notes and the README/PRIVACY/ARCHITECTURE/USER_GUIDE documents now describe both network uses accurately. The About screen no longer claims that the app has no `INTERNET` permission.
- The More screen's privacy note and the README/PRIVACY documents were updated to describe the new permission and the refresh behaviour.
- **App and repository title.** The launcher label (`app_name`) and the About-screen identity line read **"FleetPulse - Smart Vehicle Management"**, and the README title matches. The product name, package id (`com.fleetpulse.app`), GitHub URLs, and release titles are unchanged.
- `scripts/capture-screenshots.sh` supports non-interactive `--shot <path.png>` and `--serial <serial>` in addition to the interactive 16-screen walkthrough.
- **More → Data Management** copy describes the seven-vehicle sample set, and `BackupManagerTest` derives the legacy-fixture size from `SampleData` instead of a hardcoded three-vehicle expectation.

### Fixed

- **Bundled vehicle-reference assets match the root dataset again.** Batch 3 (`4a2e54d`) and batch 4 (`c6a6387`) updated `vehicle-reference/` but not `app/src/main/assets/vehicle-reference/`, so the CI asset-drift step failed. Running the canonical `:app:syncVehicleReferenceAssets` task restored the mirror at `v1.3.0-batch4` (131 records, 455 sources); both copies pass `validate_database.py` and `diff -r` is clean. Tag `v5.4.0` and its release artifacts are untouched.

### Verification

- `./gradlew :app:testDebugUnitTest` — 200 tests, 0 failures (29 new since the 5.4.0 baseline: update-check, entry defaults, trip estimator and AI prompt tests; bundled-dataset expectations aligned to batch 4).
- `:app:lintDebug` and `:app:assembleDebug` — green.
- `python3 vehicle-reference/scripts/validate_database.py` on both copies, plus `diff -r vehicle-reference app/src/main/assets/vehicle-reference` — clean at v1.3.0-batch4 (131 records, 455 sources).
- Device smoke test on the POCO F5 (release build signed with the release key, existing data preserved): **More → Trip estimate** rendered plug/battery energy, cost, the verified basis, charge before the trip, energy left and **Enough charge** for an EV, and named the missing full-to-full refill for a petrol vehicle; **About** showed "You're up to date (5.4.0)" against the then-current release, the star/share card and a working Android share sheet; the wizard showed the pinned `Two-Wheelers · Ather Energy Limited` summary and the category-change dialog named the manufacturer it would clear (Confirm applied, Cancel kept it); Quick Entry opened on the last saved vehicle and showed the default-tariff checkbox after a price was typed. No FATAL exception or ANR in logcat.
- `./gradlew :app:assembleRelease` with the release keystore — green; `versionName 5.5.0`, `versionCode 16`.
- In-app **Calculation Verification** — 30 of 30 checks passed on the device after loading the refreshed seven-vehicle sample data.
- All 16 screenshots captured from the running 5.5.0 release build on the POCO F5; each PNG is 540 px wide and under 250 KB.
- Screenshot: `.opencode/screenshots/chunk9-trip-estimate.png`.

### Planned

- Instrumented UI tests for the wizard.
- Migration tests for future Room schema versions.
- A deliberate Android Gradle Plugin 9 / `compileSdk 37` migration before adopting AndroidX releases that require it.
- Accessibility and localization review.

## [5.4.0] - 2026-11-30

### Added

- **Wizard step tabs.** The add-vehicle wizard now shows a **Find → Brand → Model → Details** strip above the form. Completed steps carry a check mark, and any step whose inputs already exist can be tapped to jump back and change it; steps whose prerequisites are missing stay disabled. The reachability rule is a pure function (`wizardStepReachable`) covered by `WizardStepNavigationTest`.
- **Save summary.** Details ends with a **Summary** card listing exactly what will be saved: name, category, model, energy source, provenance, registration, purchase date, odometer or operating hours, and every electric-vehicle wear and break-even input that is set. Optional fields appear only when filled.

### Changed

- **Sticky headers.** The search field stays pinned while scrolling global, manufacturer and model results, and Details is split into Vehicle, Reference data (or Category & energy), Battery & running costs, Ownership and Summary sections whose headers stick to the top while the form scrolls. The dialog card now uses the same surface colour as the headers so pinned content does not show through.

### Documentation

- Added a multi-agent coordination system and reference indexes (no application code changed): `docs/development/` now holds `AGENT_WORKFLOW.md` (mandatory Git-inspection/commit protocol, six reusable task workflows, Git safety rules), `AGENT_TASK_LEDGER.md` (live task registration), `FILE_OWNERSHIP.md`, `DECISION_LOG.md`, `RELEASE_HISTORY.md`, and `DOCUMENTATION_MAP.md` (single-source-of-truth map and update triggers). New `docs/FEATURE_REGISTRY.md` and `docs/CODEBASE_INDEX.md` index feature status and code navigation.
- Corrected factual drift against the code: ARCHITECTURE and DATABASE_SCHEMA no longer claim "no INTERNET permission"; DEVELOPMENT now describes backup format v4 and the full test-suite list; RELEASE_PROCESS points at `app/build.gradle.kts` for the live version instead of a stale 4.3.0 baseline; README's verification narrative, backup example, and test table now match v5.3.1 (134 tests).
- Root `AGENTS.md` gained a mandatory "Multi-Agent Coordination" section; the device testing workflow it contains is unchanged.

### Verification

- `./gradlew :app:testDebugUnitTest` — 141 tests, 0 failures (7 new wizard step-reachability tests).
- `./gradlew :app:lintRelease :app:assembleRelease :app:bundleRelease` — green (the same task set the release workflow runs).

## [5.3.1] - 2026-11-30

### Changed

- **Calibration management.** Applying a standard template now asks for confirmation and states how many existing points will be replaced; template apply and pasted-curve import run in a single database transaction, so an interrupted write cannot leave a half-copied curve. A new **Clear this vehicle's curve** action deletes every point for the selected vehicle (and only that vehicle) after confirmation.
- **Import feedback.** The paste/import section now confirms before replacing the curve, reports how many points were imported with a toast, and explains when nothing usable was found. Imported data is cleaned: percentages clamp to 0–100, non-positive voltages and incomplete objects are dropped, and duplicate voltages keep the last supplied value so a copied table never imports as ERROR points.
- **Tariff defaults.** Settings groups tariffs by energy source and marks the row in force today with a **Default now** badge, so the tariff that applies to new entries is explicit.
- **Vehicle ↔ tariff coverage.** Settings warns when an active vehicle's energy source has no tariff effective today, naming the source and vehicles. Saving such a vehicle raises the same warning, and the entry form shows it inline next to the price field with a shortcut to Settings (the entry stays saveable but adds no cost).

### Verification

- `./gradlew :app:testDebugUnitTest` — 134 tests, 0 failures (7 new tariff-coverage and 7 new calibration-import tests).
- Tariff coverage is tested against the same per-entry lookup it must mirror, including future tariffs, same-day revisions, archived vehicles and duplicate sources.
- `./gradlew :app:lintRelease :app:assembleRelease :app:bundleRelease` — green (the same task set the release workflow runs).

## [5.3.0] - 2026-11-30

### Added

- Break-even planning for electric vehicles. Three optional vehicle inputs — purchase price, comparable petrol km/L, and a horizon in months — feed a prospective estimate: petrol vs electric cost per kilometre (electric cost includes battery wear and the effective tariffs), the distance that recovers the purchase premium, and the suggested daily average over the chosen horizon. A live preview appears in the add-vehicle wizard while you type, the estimate shows on the vehicle's Dashboard card once computable, and the vehicle editor can change the inputs later.
- Missing inputs are named explicitly instead of inventing numbers, and a zero-or-negative saving per kilometre is reported as never recovering the premium rather than showing a meaningless figure.
- `CalcEngine.breakEvenPlan` pure domain function with JVM coverage: plan arithmetic, verified-vs-rated efficiency basis, battery-wear inclusion, missing-input naming, not-viable guards (cheaper petrol and an exact tie), tariff resolution by effective date, and zero/negative input handling.
- **Vehicle reference database v1.1.0-batch2 is bundled with the app** (previously batch 1 with 30 records): 60 vehicle records, 226 sources, and 38 manufacturers across 8 categories, including the new batch 2 two-wheelers, three-wheelers, passenger vehicles, commercial vehicles, and agricultural machinery. The dataset ships in `app/src/main/assets/vehicle-reference/`, and a Gradle `Sync` task mirrors the root `vehicle-reference/` directory into assets before every build, so a fresh build never needs manual file copying. CI now validates both copies with the database validator and fails when they drift apart.
- **Runtime reference refresh works for the first time.** The startup check (and the new **More → Refresh reference data** action, which reports the current `database_version` and the outcome via a toast) now compares the manifest published on GitHub with the version in use. On a version change it clears every cached index and vehicle record, caches the new manifest, re-downloads all listed category indexes, and re-enumerates the catalogue — so future data batches reach existing installs without a new APK. Vehicle records that are neither cached nor bundled (from a newer batch than the installed app) are fetched on demand and cached. Only schema 1.0.0 is accepted; incompatible remote schemas are refused and bundled data stays in use. All network work runs on `Dispatchers.IO` with short timeouts and failures are ignored — the app remains fully usable offline.

### Changed

- Database schema v5 — three nullable `vehicles` columns with a non-destructive `MIGRATION_4_5`; backup format v4 carries the new fields and still imports v3-and-earlier files.

### Verification

- `./gradlew :app:testDebugUnitTest` — 122 tests, 0 failures (8 new break-even tests, 2 new backup round-trip/legacy tests).
- Migration SQL executed against real SQLite databases built from the exported v1–v4 schemas: every upgrade path (1→5, 2→5, 3→5, 4→5, and the historically stray v3) reproduces the schema v5 column set exactly.
- `./gradlew :app:lintRelease :app:assembleRelease :app:bundleRelease` — green (the same task set the release workflow runs).

## [5.2.2] - 2026-11-29

### Fixed

- Backup restore no longer turns absent vehicle string fields into the literal text `null`. org.json's `optString` converts a JSON `null` into that text, so restores before this version wrote `"null"` into `axleConfiguration`, `engineOilGrade`, `subcategory` and the `reference*` provenance columns. These now import as genuinely absent, and a literal `"null"` in an existing backup is read as absent too — re-importing an affected backup (for example one exported after the corruption happened) clears the leftover text from the database.

### Verification

- `./gradlew :app:testDebugUnitTest` — 105 tests, 0 failures (new: JSON-null strings, literal `"null"` self-heal, genuine values preserved).
- `./gradlew :app:lintRelease :app:assembleRelease :app:bundleRelease` — green (same task set as the release workflow).
- On-device: installing 5.2.2 and re-importing a backup that contained the leftover `"null"` strings restored cleanly (2 vehicles · 7 usage entries · 32 calibration points, no errors in logcat); the string self-heal itself is covered by the `literal null strings … self-heal` unit test on that exact content. Numeric null-preservation was verified on device with 5.2.1: restoring a clean backup showed odometer-derived distances (24 km / 33 km …) and verified full-to-full efficiency in the Usage Log.

## [5.2.1] - 2026-11-29

### Fixed

- Backup restore preserves absent `distanceKm`/`hoursUsed` as `null` instead of coercing them to `0.0`. Restored history once again derives distance from odometer deltas and usage logs show the odometer instead of "Operating hours 0.0 h". Re-importing an affected backup file repairs those records, because restore replaces the dataset.
- Upgrading from database v2 no longer crashes: the spurious `initialOperatingHours` statement was removed from `MIGRATION_2_3` (the column belongs to schema 4), and `MIGRATION_3_4` only alters when `PRAGMA table_info` shows the column missing — so a database that already carries the stray column upgrades cleanly.
- The UPI hand-off addresses each installed app by explicit activity rather than by package, opening the correct payment screen; when resolution comes up empty the implicit intent is still attempted, "No compatible UPI app found" appears only when no handler exists at all, other failures show a distinct message, and returning from a UPI app no longer displays an unconditional thank-you dialog.
- Backup exports are named with a minute stamp (`fleetpulse-backup-yyyy-MM-dd-HH-mm.json`) instead of colliding on the same day.
- Data Management copy reports the real backup format version (v3) instead of v2, derived from `BackupManager.VERSION`.

### Verification

- `./gradlew :app:testDebugUnitTest` — 102 tests, 0 failures.
- `./gradlew :app:assembleDebug` — green.
- The migration SQL was executed against real SQLite databases built from the exported v1/v2/v3 schemas: all paths reproduce the schema v4 column set exactly, and the pre-fix 2→3 + 3→4 sequence reproduces the `duplicate column name` failure as a control.

## [5.2.0] - 2026-11-29

### Added

- Standard calibration template cards on the Calibration screen: "60V Li-ion (16S NMC)" and "48V Li-ion (13S NMC)", with one-tap Apply to jump-start a vehicle's rest-voltage curve.
- Paste-import section for AI-generated calibration curves (JSON array or one JSON object per line).
- A copy-ready AI prompt for non-standard pack voltages, shown when the reference database reports a nominal voltage other than 48V or 60V.
- Quick Entry shortcut to the calibration screen for EV vehicles, plus an "Open calibration" action when no curve exists yet.
- `CalibrationTemplatesTest` JVM coverage: exact table contents, the required reference points, midpoint interpolation, clamping and missing-curve policy, sample/user-data regressions, backup round-trip, and default selection.

### Changed

- Default voltage→SoC lookup tables corrected to the authoritative 21-point curves: 60V (16S NMC) from 67.3V/100% down to 51.0V/0%, and 48V (13S NMC) from 54.6V/100% down to 41.5V/0%, both in 5% SoC steps.
- The 48V template is now labelled "48V Li-ion (13S NMC)" instead of "48V LiFePO4", matching the chemistry of the supplied curve.
- The AI calibration prompt now quotes the corrected voltage ranges (51–67.3 V and 41.5–54.6 V).
- Release signing credentials are configured in GitHub Actions, so tagged releases publish signed APK/AAB artifacts automatically.

### Fixed

- The sample Vh2 reference curve note and comment identify the pack as 13S instead of "16S"; curve values are unchanged.
- Template identifiers renamed to `TEMPLATE_60V_16S_NMC` and `TEMPLATE_48V_13S_NMC`.

### Verification

- `./gradlew :app:testDebugUnitTest` — 99 tests, 0 failures.
- `./gradlew :app:assembleDebug` — green.

## [5.1.0] - 2026-11-29

### Added

- Global vehicle search across every bundled category index, with ranked results that open Details directly.
- Manual vehicle entry from the Find screen and from empty manufacturer/model states, including category and energy-source pickers.
- Provenance capture for catalogue vehicles: `referenceRecordId`, `referenceDatabaseVersion`, and `referenceRawJson` are stored on save.
- `VehicleCatalogSearch` pure search module with JVM coverage of the matching, ranking, and manufacturer-filter rules.
- Electric range (`electric_range`) parsed from reference records to prefill rated km per charge.

### Changed

- Add-vehicle is now a four-step flow (Find → Manufacturer → Model → Details) with searchable lists, explicit loading/error/empty states, and selection indicators.
- Details separates read-only reference data from editable user values; EV wear inputs are required, prefilled, and validated with inline messages.
- Model lists are scoped by stable `manufacturerId`, so a brand split across several manufacturer entities no longer shows unrelated models.
- The catalogue index enumerates `assets/vehicle-reference/indexes/` instead of `manifest.categoryKeys`, which did not match index file names.

### Fixed

- Wizard is a real step-by-step flow: current step, progress, Back/Continue/Create, manual fallback, full-screen overlay, and system-back handling.
- Saving now validates before writing, scrolls the message into view, and keeps the action row reachable above the keyboard.
- Closing or backing out of the add-vehicle wizard returns to the screen it was opened from.
- Only one add-vehicle wizard host exists; the duplicate path inside `VehiclesScreen` is gone.
- Reference index/record cache keys are no longer version-suffixed, and a manifest schema change invalidates cached entries.
- EV creation validates available reference data instead of requiring a missing fuel rate.
- Reference loading is offline-first and cannot crash on save.
- Wizard state uses primitive IDs/strings for `rememberSaveable`.
- Editing wizard-created vehicles preserves universal fields, reference data, and user overrides.
- Backup format v3 preserves universal vehicle and usage fields; v1/v2 imports default new fields.
- Diesel/CNG/LPG/Hybrid are first-class fuel types in setup, pricing, labels, and calculations.
- Reference specification overrides are stored and used by CalcEngine/Vehicles.
- Operating-hours baseline is persisted and used by hours-only vehicles.
- CalcEngine validates distance-only, hours-only, both-basis, and explicit-distance vehicles correctly.
- Hours vehicles use hours/cost-per-hour instead of km/L in setup, quick entry, usage log, dashboard, and analysis.
- Reference repository parsing handles the manifest object format, caches assets/remote, filters manufacturers by category, and returns null instead of throwing.
- Reference asset copies are checked by `scripts/check-reference-assets.sh`.

### Verification

- `./gradlew :app:testDebugUnitTest` — 88 tests, 0 failures.
- `./gradlew :app:lintRelease` — 0 errors, 20 non-blocking warnings.
- `./gradlew :app:assembleDebug` — debug APK green with versionName 5.1.0 and versionCode 9.
- Device pass on a POCO F5 (Android 17, 1080x2400): global search, category browse, manufacturer/model scoping, empty-state escapes, manual and catalogue saves with EV wear defaults, provenance columns, inline validation, keyboard-safe footer, rotation while the wizard is open, and no `FATAL EXCEPTION`/ANR in logcat.

## [5.0.0] - 2026-11-20

### Added

- Universal vehicle support: two-wheelers, three-wheelers, cars, pickups, tractors, trucks, buses, and construction equipment can be managed without a separate app.
- Flexible vehicle taxonomy with future-extensible categories and subcategories.
- Batch 1 vehicle reference database integration with `database_version: 1.0.0-batch1`: 30 verified records, 23 manufacturers, 133 citations, complete specification data, source provenance, and discrepancy reports.
- Remote reference retrieval with local DataStore/Room caching, offline fallback, and manual-entry fallback.
- Guided 7-step vehicle setup wizard: category, subtype, propulsion, manufacturer search, model search, reference-spec review, and personalisation.
- Universal calculations with distance for road vehicles and operating hours for agricultural/construction machinery.
- Dashboard, usage log, and quick-entry support for operating-hours tracking.

### Changed

- Existing EV/bike behaviour remains backward compatible.
- Database version is now 3 with additive migrations.

### Verification

- `./gradlew :app:testDebugUnitTest` — 54 tests, 0 failures.
- `./gradlew :app:lintDebug` — 0 errors.
- `./gradlew :app:assembleRelease` — signed release APK produced with versionName 5.0.0 and versionCode 8, SHA-256 `e0fdb364cb4bed3e8ed8d2f67e102ddf785179472707ddf7e3748b3dcde0b936`.
- `vehicle-reference/scripts/validate_database.py` — 30 records, 133 sources, 0 errors.

## [4.5.0] - 2026-11-20

### Added

- Persistent floating onboarding companion: when the user starts vehicle setup, onboarding minimizes into a dismissible, draggable pill while the user completes the vehicle creation flow.
- Tapping the pill restores onboarding at the saved step and progress.
- Completion state is based on a successful new-vehicle save; the bubble updates to show “Vehicle added”.
- Setup progress, animation, and restoration survive screen transitions and configuration changes.

### Changed

- Vehicle creation from onboarding now opens the real Vehicles screen, then minimizes onboarding.
- Existing users are not forced into onboarding if vehicle/usage data is already present.

### Verification

- `./gradlew :app:testDebugUnitTest` — 54 tests, 0 failures.
- `./gradlew :app:lintDebug` — 0 errors, 18 non-blocking warnings.
- `./gradlew :app:assembleRelease` — signed release APK produced with versionName 4.5.0 and versionCode 7.
- APK verified with `apksigner`: valid signature, not debuggable, package `com.fleetpulse.app`, SHA-256 `4d1df5ff068f171eb2160c330a712086cc5632b954a5876cc7329b40a0f06408`.

## [4.4.0] - 2026-11-20

### Added

- Self-guided first-time onboarding with Welcome, Add Vehicle, Usage Tracking, Mileage & Analytics, Maintenance, Backup & Data Safety, and Ready screens.
- Replayable onboarding from Settings and More → Getting Started.
- Automatic completion for existing installations that already contain vehicle or usage data, so upgrades do not force onboarding.

### Changed

- Production release is now signed with the dedicated FleetPulse release key instead of being published as an unsigned/debug-signed artifact.
- Onboarding completion persists in app preferences and survives process recreation.

### Fixed

- Release signing setup now uses the verified keystore at `~/.fleetpulse-release/fleetpulse-release.jks`.

### Verification

- `./gradlew :app:testDebugUnitTest` — 54 tests, 0 failures.
- `./gradlew :app:lintDebug` — 0 errors, 18 non-blocking warnings.
- `./gradlew :app:assembleRelease` — signed release APK produced with versionName 4.4.0 and versionCode 6.
- APK verified with `apksigner`: valid signature, not debuggable, package `com.fleetpulse.app`.

## [4.3.0] - 2026-11-19

### Added

- Dedicated **About FleetPulse** screen under More with verified project links for the GitHub repository, user guide, changelog, latest release, privacy policy, and support/reporting guide, plus version, versionCode, build type, and package details.
- **Email Feedback & Support** flow with Bug, Improvement, and General Feedback drafts, prefilled recipient `tejasmachchhar2019@gmail.com`, generated subjects and bodies, optional app/device diagnostics, exact preview, consent gate, mailto chooser, and copy/share/copy-address fallbacks.
- Structured **UI/UX improvement** GitHub issue form with affected screen, current behaviour, suggested improvement, expected benefit, improvement area, optional version/screenshot, and privacy confirmations.
- Review-first email builder coverage for bug, feature, and general messages, including opt-outs for app, device, and recent diagnostics.
- `mailto` package-visibility query so Android 11+ can identify installed email handlers.

### Changed

- Project links moved from Feedback & Support to **More → About FleetPulse**; Feedback & Support now focuses on reporting, email, and support actions without a duplicate link list.
- Bug and feature GitHub issue forms now use clearer required/optional fields, frequency, separate Android/device inputs, optional screenshots, privacy reminders, and triage labels.
- Issue template chooser links to email support, the user guide, support policy, UPI/Buy Me a Coffee support, and the private security policy. Blank issues remain disabled.
- The support email is configured as a public FleetPulse feedback address; app and documentation no longer describe it as hidden.
- Backup app metadata now uses the current build version instead of a hard-coded string.
- Version name is `4.3.0` and versionCode is `5`.

### Fixed

- **Pay using UPI** now resolves handlers with `queryIntentActivities`, builds explicit package targets for the chooser, includes `cu=INR` in the URI, skips the chooser for a single handler, and catches launch failures. No amount is fixed.
- UPI fallback now offers install/configure guidance, QR scanning, UPI ID copy, and payment-details sharing instead of leaving the button apparently unresponsive.
- Email hand-offs use a proper `mailto:` URI instead of an empty `mailto` with extras, so more email clients receive the prefilled subject and body.

### Security

- No email is sent silently, no SMTP credentials or mail backend are included, and no delivery confirmation is claimed.
- Email drafts never attach database files, backups, usage records, maintenance records, expenses, notes, location, or private logs automatically.
- UPI remains amount-free and does not verify payment completion.

### Verification

- `./gradlew :app:testDebugUnitTest` — 54 tests, 0 failures.
- `./gradlew :app:lintDebug` — 0 errors, 18 non-blocking dependency/legacy warnings.
- `./gradlew :app:assembleDebug`, `:app:assembleRelease`, and `:app:bundleRelease` — all succeeded; debug APK is versionName 4.3.0 / versionCode 5. The release APK is signed with a newly generated local release key and published as stable GitHub Release `v4.3.0`.
- UPI and email intent construction, report/draft formatting, opt-outs, and fallback copy are JVM/compile-verified. Actual Google Pay, PhonePe, Paytm, BHIM, email-client, GitHub, and share-sheet hand-offs still require a device pass because the publication environment has no Android runtime.

## [4.2.0] - 2026-11-19

### Added

- Native **Feedback & Support Centre** under More with Report a Bug, Suggest an Improvement, Send General Feedback, Support FleetPulse, and verified project links.
- Structured bug, feature, and general-feedback reports with automatic app/device/environment details and optional redacted local diagnostics.
- Exact report preview with per-section diagnostic opt-outs and an explicit consent checkbox before GitHub, share, copy, or email actions.
- Prefilled GitHub issue URLs with category labels and honest handling: opening a browser is never reported as a submitted issue. Reports longer than the reliable prefilled-link size are shortened locally with an explicit note, and the preview shows that exact shortened text.
- Android Sharesheet and clipboard alternatives that work without a GitHub account. Email remains hidden because no support mailbox is configured.
- Contextual report actions on Dashboard, Usage Log, Analysis, Maintenance, Quick Entry, and failed backup imports.
- Local diagnostics logger with rotation, a 64 KiB per-file cap, redaction of common secrets/URIs/paths/identifiers, safe exception type/stack-frame logging without exception messages, and an uncaught-exception hook that delegates to Android's normal crash handler.
- Optional support screen with verified UPI ID `tejasmachchhar1@axl`, locally generated QR code, UPI chooser, copy button, and no fixed amount.
- A non-verifying thank-you dialog after returning from a UPI app, plus explicit statements that FleetPulse cannot confirm payment.
- Verified Buy Me a Coffee link. GitHub Sponsors stays hidden until a public Sponsors profile exists; the required configuration step is documented.
- Central configuration for repository, documentation, privacy, releases, issue labels, UPI, Buy Me a Coffee, Sponsors, and optional support email.
- New bug, feature-request, and general-feedback issue forms; category labels; README, user-guide, architecture, development, privacy, support, and release documentation updates.
- `FeedbackSupportTest` coverage for central links, UPI URI, report opt-outs, GitHub URL encoding and length capping, safe stack traces, categories, and redaction.

### Changed

- Version name is `4.2.0` and versionCode is `4`. Backup app label matches the current version.
- `buildConfig` generation is enabled for version/build metadata.
- ZXing core 3.5.3 is used only for local QR rendering.
- The More screen now exposes Feedback & Support and describes the expanded tools.

### Security

- No `INTERNET` permission, backend, analytics, crash-reporting SDK, payment SDK, or payment verification.
- Diagnostics remain local unless the user reviews the report, ticks consent, and chooses an external destination.
- No vehicle names/registrations, odometer values, fuel/charging records, expenses, notes, database contents, files, location, or credentials are included automatically.
- The manifest adds a `<queries>` declaration for the `upi` scheme, not a runtime permission.
- No tokens, payment secrets, or keystores are embedded in the APK.

### Verification

- `./gradlew :app:testDebugUnitTest` — 51 tests, 0 failures.
- `./gradlew :app:lintDebug` — 0 errors, 18 non-blocking dependency/legacy warnings.
- `./gradlew :app:assembleDebug` — debug APK produced with versionName 4.2.0 and versionCode 4.
- Feedback reports, UPI URI, redaction, and URL encoding are JVM-tested. GitHub, browser, share-sheet, email, and UPI hand-offs still require a device pass because the publication environment has no Android runtime.

## [4.1.1] - 2026-11-17

### Added

- Native Kotlin/Jetpack Compose Android application with an offline-first Room database.
- Dashboard with fleet KPIs, vehicle/period filters, energy charts, efficiency trends, data-quality counts, and Sample Mode.
- Vehicle management for electric and petrol two-wheelers, including archiving and cascade-safe deletion.
- Quick entry for EV charging, petrol refills, ride-only odometer readings, and maintenance.
- Full-to-full mileage engine with verified and provisional bases, partial-fill accumulation, and per-entry mileage eligibility.
- Metered and voltage-derived EV energy calculation with per-vehicle calibration curves and linear interpolation.
- Historical tariffs, battery-wear allowance, running-cost per km, period totals, EV-vs-petrol savings, and all-in maintenance cost.
- Usage log with status filters, eligibility markers, and data-quality explanations.
- Maintenance records, automatic retirement of superseded reminders, due/overdue states, and daily local notifications.
- JSON backup export/import (format v2), legacy FleetPulse v4 state import, transactional restore, and evaluated CSV exports.
- In-app calculation verification suite and JVM test coverage.
- Synthetic demo dataset clearly separated from user records with `isSample`.
- Repository documentation, architecture and calculation guides, privacy/security/support policies, issue and pull-request templates, Dependabot configuration, CI, and a tag-driven release workflow.

### Changed

- Vehicle, maintenance, Quick Entry, Settings, calibration, and tariff forms now use IME-safe layout and scrolling.
- Full-screen editors use `WindowInsets.safeDrawing`, and editable fields request bring-into-view when the keyboard inset changes.
- Tariff and calibration-point dialogs share a keyboard-aware form dialog with fixed actions and a scrollable body.
- Demo vehicle names and the registration number were replaced with synthetic `Demo EV 1`, `Demo EV 2`, `Demo Petrol`, and `DEMO-0001` labels before public publication.

### Fixed

- Keyboard and IME overlap on long forms and dialogs.
- Focused fields remaining hidden behind the keyboard after the IME animation.
- Vehicle notes field not scrolling into view while editing.

### Security

- No `INTERNET` permission, analytics, ads, cloud account, or network API.
- Android auto-backup disabled; backups and CSV exports are user-initiated through the system file picker.
- No signing keys, tokens, keystores, local databases, or generated APKs are tracked in the repository.
- Release signing is environment-driven and never falls back to a fake signed build.

### Verification

- `./gradlew :app:testDebugUnitTest` — 42 tests, 0 failures.
- `./gradlew :app:lintDebug` and `:app:lintRelease` — 0 errors, 18 non-blocking warnings each.
- `./gradlew :app:assembleDebug` — debug APK produced with versionName 4.1.1 and versionCode 3.
- `./gradlew :app:assembleRelease` / `:app:bundleRelease` — unsigned without signing secrets; the conditional signing path was verified with a temporary local test key, which was deleted afterwards.
- Device launch, screenshots, notification delivery, SAF pickers, and visual keyboard behaviour remain pending on a real Android runtime.

[Unreleased]: https://github.com/tejasmachchhar/FleetPulse/compare/v5.16.0...HEAD
[5.16.0]: https://github.com/tejasmachchhar/FleetPulse/releases/tag/v5.16.0
[5.15.0]: https://github.com/tejasmachchhar/FleetPulse/releases/tag/v5.15.0
[5.14.0]: https://github.com/tejasmachchhar/FleetPulse/releases/tag/v5.14.0
[5.13.0]: https://github.com/tejasmachchhar/FleetPulse/releases/tag/v5.13.0
[5.12.0]: https://github.com/tejasmachchhar/FleetPulse/releases/tag/v5.12.0
[5.11.0]: https://github.com/tejasmachchhar/FleetPulse/releases/tag/v5.11.0
[5.10.0]: https://github.com/tejasmachchhar/FleetPulse/releases/tag/v5.10.0
[5.5.0]: https://github.com/tejasmachchhar/FleetPulse/releases/tag/v5.5.0
[5.4.0]: https://github.com/tejasmachchhar/FleetPulse/releases/tag/v5.4.0
[5.3.1]: https://github.com/tejasmachchhar/FleetPulse/releases/tag/v5.3.1
[5.3.0]: https://github.com/tejasmachchhar/FleetPulse/releases/tag/v5.3.0
[5.2.2]: https://github.com/tejasmachchhar/FleetPulse/releases/tag/v5.2.2
[5.2.1]: https://github.com/tejasmachchhar/FleetPulse/releases/tag/v5.2.1
[5.2.0]: https://github.com/tejasmachchhar/FleetPulse/releases/tag/v5.2.0
[5.1.0]: https://github.com/tejasmachchhar/FleetPulse/releases/tag/v5.1.0
[5.0.0]: https://github.com/tejasmachchhar/FleetPulse/releases/tag/v5.0.0
[4.5.0]: https://github.com/tejasmachchhar/FleetPulse/releases/tag/v4.5.0
[4.4.0]: https://github.com/tejasmachchhar/FleetPulse/releases/tag/v4.4.0
[4.3.0]: https://github.com/tejasmachchhar/FleetPulse/releases/tag/v4.3.0
[4.2.0]: https://github.com/tejasmachchhar/FleetPulse/releases/tag/v4.2.0
[4.1.1]: https://github.com/tejasmachchhar/FleetPulse/releases/tag/v4.1.1
