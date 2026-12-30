# Documentation Map — single source of truth

Which document is authoritative for which kind of information, what must be
updated when the code changes, and how documentation is kept trustworthy.
Part of the agent coordination system: [AGENT_WORKFLOW.md](AGENT_WORKFLOW.md).

Last structural review: **2026-12-30** (unreleased Milestone 6 advanced cost calculations
`AGENT-20261230-COST-06` on top of published FleetPulse 5.12.0 range/reserve minor release
`AGENT-20261229-REL-512`, shipping Milestone 5 `AGENT-20261229-RANGE-05`; following FleetPulse 5.11.0 minor release
`AGENT-20261229-REL-511`, shipping Milestone 3 UI/usability `AGENT-20261228-UI-03` and Milestone 4 in-app update system `AGENT-20261229-UPDATE-04`, and FleetPulse 5.10.0 minor release
`AGENT-20261228-REL-510`, FleetPulse 5.9.0 minor release
`AGENT-20261228-REL-590`, FleetPulse 5.8.0 minor release
`AGENT-20261227-REL-580`, FleetPulse 5.7.2 patch-release publication
`AGENT-20261226-REL-572`, FleetPulse 5.7.1 configured-release publication
`AGENT-20261225-REL-571`, and FleetPulse 5.7.0 release publication
`AGENT-20261225-REL-570`, after configured Firebase verification and
same-device multi-account schema v11 `AGENT-20261224-FIREBASE-VERIFY-01`,
Release 3 multi-user vehicle sharing `AGENT-20261223-SHARE-01`, Release 2
personal cloud sync `AGENT-20261223-SYNC-01`, and Release 1 optional
account/Firebase foundation `AGENT-20261223-AUTH-01`; previous restructuring
2026-12-22 Chunk 6 `AGENT-20261222-CHUNK6`, all in
[AGENT_TASK_LEDGER.md](AGENT_TASK_LEDGER.md)), against v5.12.0.

## 1. Authoritative sources

| Topic | Authoritative document | Notes |
|---|---|---|
| What the app is, features overview, install | [README.md](../../README.md) | First impression; links down, never duplicates detail |
| Agent behaviour rules (device + coordination) | [../../AGENTS.md](../../AGENTS.md) | Concise; points into `docs/` for detail |
| Architecture, layers, data flow, navigation | [../ARCHITECTURE.md](../ARCHITECTURE.md) | Update when structure or flow changes |
| Formulas & business rules | [../CALCULATION_LOGIC.md](../CALCULATION_LOGIC.md) | The contract for `CalcEngine`; tests enforce the reference values; release scope note distinguishes v5.6.0 vs current v5.12.0 |
| Database schema, migrations, backup format | [../DATABASE_SCHEMA.md](../DATABASE_SCHEMA.md) | The contract for entities/migrations/backups |
| Build, test, style, device testing, phone+PC setup | [../DEVELOPMENT.md](../DEVELOPMENT.md) | Toolchain, commands, architecture/module layout, conventions, schema/backup workflow, "Working from multiple machines" (local files, signing parity, Git sync discipline), PC smoke/migration commands |
| Device target selection, smoke and migration runner | [../../scripts/android-test.mjs](../../scripts/android-test.mjs) + [../DEVELOPMENT.md](../DEVELOPMENT.md#hybrid-device-workflow-phone-when-available-emulator-otherwise) | Code is authoritative for flags; hybrid policy: authorized physical phone when available, emulator fallback only when no phone is attached |
| Firebase CLI automation (status, SHA-1/SHA-256 fingerprints, config refresh, rules deploy) | [../../scripts/firebase-project.mjs](../../scripts/firebase-project.mjs) + [../FIREBASE_SETUP.md](../FIREBASE_SETUP.md#21-project-local-firebase-cli-automation) | Root `package.json` pins `firebase-tools` 13.35.1; ids resolve from gitignored `app/google-services.json`; interactive `firebase login` only, never commits credentials |
| Verification status, test inventory, device checklist, CI/release evidence | [../VERIFICATION.md](../VERIFICATION.md) | What is checked, how, what remains manual/deferred; screenshots provenance and capture |
| Feature status per feature | [../FEATURE_REGISTRY.md](../FEATURE_REGISTRY.md) | Statuses + file paths; the "what is implemented" answer, with v5.6.0 vs current v5.12.0 scope |
| Code navigation (routes, layers, symbols) | [../CODEBASE_INDEX.md](../CODEBASE_INDEX.md) | Fast path from question → file |
| How to release | [../RELEASE_PROCESS.md](../RELEASE_PROCESS.md) | Rules and checklists |
| Which releases exist | [development/RELEASE_HISTORY.md](RELEASE_HISTORY.md) | Index only; notes live in CHANGELOG |
| What changed per version | [../../CHANGELOG.md](../../CHANGELOG.md) | Keep-a-Changelog; the only release-notes source |
| Privacy behaviour | [../../PRIVACY.md](../../PRIVACY.md) | Must match `AndroidManifest.xml` and merged manifests exactly |
| Optional Google account / Firebase setup, fingerprints, console steps, verification gate | [../FIREBASE_SETUP.md](../FIREBASE_SETUP.md) | Required configuration (`app/google-services.json` not committed/gitignored; locally supplied for `fleetpulse-b9735` during verification), console actions, test checklist; never stores credentials |
| Personal cloud sync design: cloud data model, Room↔Firestore mapping, architecture, offline queue, conflict policies, account isolation/cache, backup/restore/retention, rules, migration, cost, testing, remaining Firebase steps | [../CLOUD_SYNC.md](../CLOUD_SYNC.md) | Release 2 authoritative sync reference; links to schema/rules/privacy rather than duplicating |
| Multi-user vehicle sharing: canonical `/sharedVehicles`, invitation flow, role matrix, shared record scope, attribution/audit, offline/revocation, Firestore schema/rules/indexes, Room v11 per-account mirrors, tests, deployment, limitations | [../SHARING.md](../SHARING.md) | Release 3 authoritative sharing reference; links to schema/rules/privacy rather than duplicating |
| Pre-implementation Release 1 architecture analysis | [development/RELEASE1_ARCHITECTURE_REPORT.md](RELEASE1_ARCHITECTURE_REPORT.md) | Historical architecture report written before code changes |
| Established technical decisions | [development/DECISION_LOG.md](DECISION_LOG.md) | Architectural/data-semantics choices only |
| User-facing how-to | [../USER_GUIDE.md](../USER_GUIDE.md) | Shipped behaviour only |
| Vehicle reference dataset | [../VEHICLE_REFERENCE_DEVELOPMENT.md](../VEHICLE_REFERENCE_DEVELOPMENT.md) + [../../vehicle-reference/README.md](../../vehicle-reference/README.md) | Dataset rules and batch process |
| AI-first vehicle config import schema/validation | [../VEHICLE_CONFIG_IMPORT.md](../VEHICLE_CONFIG_IMPORT.md) | Prompt contract, `fleetpulse.vehicle_config.v1`, offline validation, duplicate/manual-fallback rules |
| Multi-agent workflow | [development/AGENT_WORKFLOW.md](AGENT_WORKFLOW.md) | Coordination protocol, git safety, reusable workflows |
| Who is doing what right now | [development/AGENT_TASK_LEDGER.md](AGENT_TASK_LEDGER.md) | Live ledger; register before editing |
| File scope claims | [development/FILE_OWNERSHIP.md](FILE_OWNERSHIP.md) | Advisory ownership areas |
| Where a project link/URL lives | `app/src/main/java/com/fleetpulse/app/support/SupportConfig.kt` | Code is the source; docs only describe it |
| Swipeable screenshot gallery | [../screenshots.html](../screenshots.html) + [../screenshots/](../screenshots/) | Self-contained HTML gallery deep-linked from README; deployed to GitHub Pages by `.github/workflows/pages.yml` |

## 2. Documents audited / restructured

- **Swipeable README screenshot gallery (2026-12-30, `AGENT-20261230-GALLERY-01`):** added self-contained `docs/screenshots.html` (16 screenshots with touch/pointer swipe, prev/next buttons, keyboard arrows, thumbnails, per-image deep links and captions) and `.github/workflows/pages.yml` to publish `docs/` via GitHub Pages; rewrote all 16 README screenshot `href`s to `https://tejasmachchhar.github.io/FleetPulse/screenshots.html#<id>` while keeping the PNG `src`s unchanged, added a README gallery hint, and updated VERIFICATION, CHANGELOG, this map, and the task ledger. Docs-only: no app source, screenshot PNGs, schema, backup, rules, or release assets changed. Local HTML/JS syntax and README/gallery id/file consistency checked; pushed to `main`, GitHub Pages enabled (Actions workflow build type), run `52769885908` deployed, and the live gallery URL and sample PNGs verified HTTP 200.
- **Milestone 6 advanced cost calculations (2026-12-30, `AGENT-20261230-COST-06`, unreleased on top of published v5.12.0):** added conventional/BaaS ownership and subscription inputs, editable petrol comparison assumptions, estimated savings comparison cards on Dashboard/Analysis (separated from recorded spend and labelled estimates), optional rooftop solar charging assumptions in Settings, pure-Kotlin `domain/OwnershipCost.kt`, shared `ui/components/OwnershipForm.kt`, additive Room schema **v14** (`MIGRATION_13_14`, `14.json`, v13→v14 test compiled not run), optional new fields in backup v8/sync schema 1 with legacy defaults, and local-only `firestore.rules` validation (26 rules tests; not run/deployed). Updated CHANGELOG, CALCULATION_LOGIC, DATABASE_SCHEMA, CLOUD_SYNC, FEATURE_REGISTRY, USER_GUIDE, VERIFICATION, ARCHITECTURE, DEVELOPMENT, CODEBASE_INDEX, DECISION_LOG D-022, firestore-tests README, FIREBASE_SETUP, SHARING, this map, and the task ledger. Verified: **531 JVM tests / 52 files**, lint 0 errors / 29 warnings, debug APK 27,024,358 bytes, `compileDebugAndroidTestKotlin` green. Not run: connected v13→v14 migration test, rules emulator tests, device/Compose UI flows. No push, release, tag, version bump, or rules deployment; published v5.12.0 and earlier artifacts untouched.
- **Published FleetPulse 5.12.0 range and reserve minor release (2026-12-30, `AGENT-20261229-REL-512`, feature commit `94edf91`, release commit `5d56ecb`, tag `v5.12.0`):** shipped Milestone 5 configurable reserve/range recommendations (`AGENT-20261229-RANGE-05`) on top of v5.11.0; bumped to 5.12.0 / versionCode 25, converted Milestone 5 to the dated CHANGELOG section, committed release prep at `5d56ecb`, pushed `main`, and published annotated tag `v5.12.0` (tag object `a85c7bc6…`, commit `5d56ecb`). Android CI run `52646820982` and Release workflow run `52646835781` succeeded; publication `2026-12-30T00:40:00Z`, non-draft/non-prerelease/`latest`. Downloaded APK/AAB/`SHA256SUMS`/second `update-manifest.json` matched checksums; APK v2 signature, Firebase resources, badging `5.12.0`/25, and manifest (schema 1, versionCode 25, APK size/SHA-256 match, manifest hash in `SHA256SUMS`) were verified offline. Updated README, SECURITY, PRIVACY, USER_GUIDE, FEATURE_REGISTRY, VERIFICATION (510/51 verification, publication/run/asset/manifest evidence, pending migration/rules/device gates), ARCHITECTURE, CALCULATION_LOGIC, DATABASE_SCHEMA, DEVELOPMENT, CODEBASE_INDEX, CLOUD_SYNC, SHARING, FIREBASE_SETUP, firestore-tests/README, DECISION_LOG D-021, CHANGELOG, RELEASE_HISTORY (5.12.0 row/artifacts), this map, and the task ledger. Room schema v13, backup v8, sync schema 1 optional reserve field, local-only rules validation (not run/deployed); published v5.11.0 and earlier tags/assets remain untouched; release-signed APK not installed over the phone's different-key debug package (no uninstall/data clear), with device/Compose UI flows and connected v12→v13 test pending.
- **Milestone 5 range and reserve recommendations (2026-12-29, `AGENT-20261229-RANGE-05`, shipped in v5.12.0):** added shared `domain/RangeRecommendation.kt` (full/remaining/reserved/usable range and recommended charge/refuel odometer, explicit unavailable states), configurable reserve percentage default 15% validated 0–50% in Settings, reserve-aware forecasts using usable range directly (no double subtraction), Trip estimate reserve/health adjustments plus shared range card, and Dashboard/Vehicle card/attention/Analysis range displays. Room schema **v13** adds additive `app_settings.reservePercent` (`MIGRATION_12_13`, `13.json`, instrumented v12→v13 test compiled not run); backup format stays **v8** and sync settings payload schema 1 with optional `reservePercent` default 15%; `firestore.rules` allowlists/validates `reservePercent` with local emulator cases added (not run or deployed here). Updated CALCULATION_LOGIC, USER_GUIDE, FEATURE_REGISTRY, DATABASE_SCHEMA, CLOUD_SYNC, SHARING, ARCHITECTURE, CODEBASE_INDEX, DEVELOPMENT, VERIFICATION, DECISION_LOG (D-021), CHANGELOG, this map, and the task ledger. Verified `./scripts/verify.sh` green on the pre-release tree: **510 JVM tests / 51 files**, 0 failures/errors/skipped, lint 0 errors / 29 warnings, debug APK built; `RangeRecommendationTest` 11 and backup/sync reserve coverage pass. Device/Compose pass, v12→v13 connected migration test, updated rules emulator tests and rules deployment remain pending. Shipped in v5.12.0 (`AGENT-20261229-REL-512`); historical v5.11.0 and earlier tags/assets untouched.
- **Published FleetPulse 5.11.0 UI/usability + in-app update minor release (2026-12-29, `AGENT-20261229-REL-511`, feature commit `b1a5f91`, release commit `4128524`, tag `v5.11.0`):** shipped Milestone 3 UI/usability (`AGENT-20261228-UI-03`) and Milestone 4 manifest-driven updates (`AGENT-20261229-UPDATE-04`) together; bumped to 5.11.0 / versionCode 24, converted `[Unreleased]` to the dated CHANGELOG section, committed release prep at `4128524`, pushed `main`, and published annotated tag `v5.11.0` (tag object `9454577b…`, commit `4128524`). Android CI run `52447002566` and Release run `52447002349` succeeded; publication `2026-12-29T04:21:12Z`, non-draft/non-prerelease/`latest`. Downloaded APK/AAB/`SHA256SUMS`/`update-manifest.json` matched checksums; APK v2 signature, Firebase resources, badging 5.11.0/24, and the first published manifest (schema 1, versionCode 24, APK size/SHA match, manifest hash in `SHA256SUMS`) were verified offline. Updated README, SECURITY, USER_GUIDE, FEATURE_REGISTRY, VERIFICATION (version-bumped 498/50 verification, publication/run/asset/manifest evidence and pending device boundary), DEVELOPMENT, CODEBASE_INDEX, ARCHITECTURE, CALCULATION_LOGIC, CLOUD_SYNC, SHARING, DATABASE_SCHEMA, FIREBASE_SETUP, RELEASE_PROCESS, DECISION_LOG, CHANGELOG, RELEASE_HISTORY (5.11.0 row/artifacts), this map, and the task ledger. No Room schema (v12), backup format (v8), Firestore rules/indexes, calculation formulas, or sync semantics changed from v5.10.0; historical tags/assets remain untouched. The release-signed 5.11.0 APK was verified offline but not installed over the POCO F5's different-key debug 5.10.0/23 package (no uninstall/data clear); real newer-release update download/installer flows and Milestone 3 device UI flows remain device/manual pending.
- **Milestone 4 in-app update system (2026-12-29, `AGENT-20261229-UPDATE-04`, committed in `b1a5f91` and shipped in v5.11.0):** added release-generated `update-manifest.json` schema v1 with workflow publication (positive `versionCode` check, optional `mandatory` dispatch input, manifest hash in `SHA256SUMS`), `versionCode`-authoritative manifest parsing and legacy release-page fallback, throttled startup/resume checks plus unique 24h network-constrained `UpdateCheckWorker` sharing the DataStore cache, Home update chip with per-release dismissal/mandatory handling, About download controls, resumable app-private APK download with fail-closed size/SHA-256/package/version/minSdk/exact-signer verification and obsolete cleanup, and Android system-installer hand-off via FileProvider/`REQUEST_INSTALL_PACKAGES` (never silent install). Updated CHANGELOG, README, PRIVACY, SECURITY, USER_GUIDE, FEATURE_REGISTRY, VERIFICATION, DEVELOPMENT, CODEBASE_INDEX, ARCHITECTURE, RELEASE_PROCESS, DATABASE_SCHEMA, DECISION_LOG, this map, and the task ledger. Verified with `./scripts/verify.sh` green on the version-bumped tree: **498 JVM tests / 50 files**, lint 0 errors / 29 warnings, debug APK built; local manifest generation simulation; POCO F5 debug smoke of Home/About update states, manual check and WorkManager scheduling. Real newer-release download/installer flow, unknown-sources/mandatory/dismissed states remain device/manual pending; no Room schema (v12), backup format (v8), Firestore rules/indexes, calculation formulas, or sync semantics changed.
- **Milestone 3 existing UI and usability (2026-12-28/29, `AGENT-20261228-UI-03`, committed in `b1a5f91` and shipped in v5.11.0):** added shared `ScrollableDialog` (long/multi-action dialogs, fixed action footer, safe insets), `ui/components/Tooltips.kt` long-press tooltips/48dp help icons, theme-aware `FleetTheme.statusColors` + `values-night` resources, non-truncating horizontally scrollable wizard reference bar, reference specs/relink bottom-inset padding, and trip vehicle-chip scrolling/overflow/selected bring-into-view. Updated CHANGELOG, README, FEATURE_REGISTRY, VERIFICATION, USER_GUIDE, DEVELOPMENT, CODEBASE_INDEX, this map, and the task ledger. No Room schema (v12), backup format (v8), Firestore rules/indexes, calculation formulas, or sync semantics changed; Milestone 3 UI flows remain device/manual pending.
- **Published FleetPulse 5.10.0 actual-use payback minor release (2026-12-28, `AGENT-20261228-REL-510`):** fast-forward merged the rebased BEP payback branch into `main` at `23d0d3f`; committed release prep at `8d91534` (`chore(release): version 5.10.0`, versionCode 23); pushed `main` and published annotated tag `v5.10.0` (tag object `1d9aa968…`, commit `8d91534`); Android CI run `52228003928` and Release run `52228008261` succeeded; publication `2026-12-28T05:04:18Z`, signed assets/checksums/v2 signature/Firebase resources verified offline. Updated README, USER_GUIDE, CALCULATION_LOGIC, DATABASE_SCHEMA, DEVELOPMENT, CODEBASE_INDEX, ARCHITECTURE, FEATURE_REGISTRY, VERIFICATION (448/45 tests, schema v12/backup v8/rules unchanged, publication/run/asset evidence, phone signer check and device limitation), DECISION_LOG D-019 status, CLOUD_SYNC, SHARING, FIREBASE_SETUP, RELEASE_HISTORY (5.10.0 row/artifacts), this map, CHANGELOG, and the task ledger while preserving published v5.9.0/v5.8.0/v5.7.2/v5.7.1 and immutable v5.7.0 tags/assets. The on-phone 5.9.0/22 is debug-signed with a different key, so neither the debug nor release-signed v5.10.0 APK was installed (no uninstall/data clearing); payback Compose flows remain device/manual pending.
- **Published FleetPulse 5.9.0 minor release (2026-12-28, `AGENT-20261228-REL-590`):** bumped to 5.9.0 / versionCode 22; committed feature at `a87cc5c` (`feat(calibration): add ageing-aware full-charge observations`), pushed `main`, and published annotated tag `v5.9.0`; added dated CHANGELOG section; updated README, USER_GUIDE, VERIFICATION (v5.9.0 scope/current-release publication, 443/45 tests, schema v12, 7/7 MigrationTest, 25/25 rules, redeployed ruleset, Release run `52218400510` and Android CI `52218385554`, published asset hashes/v2 signature/Firebase resources, configured-debug POCO F5 pass, historical v5.8.0 preserved), FEATURE_REGISTRY, FIREBASE_SETUP, ARCHITECTURE, CALCULATION_LOGIC, CODEBASE_INDEX, DATABASE_SCHEMA, DEVELOPMENT, CLOUD_SYNC, SHARING, SECURITY, PRIVACY, RELEASE_HISTORY (5.9.0 row/artifacts), this map, and the task ledger while preserving published v5.8.0/v5.7.2/v5.7.1 and immutable v5.7.0 tags/assets. No Compose/instrumented UI tests; targeted configured-debug device pass completed, full acceptance pass and prior unverified gates remain pending.
- **FleetPulse 5.9.0 ageing-aware calibration release (2026-12-28, `AGENT-20261227-ADAPT-CAL-01`, tagged `v5.9.0`):** added `domain/AdaptiveCalibration.kt` and `AdaptiveCalibrationTest` (16), Room schema v12 (`MIGRATION_11_12`, `12.json`) with optional vehicle observation/calibration metadata, guarded repository observation refresh and calibration metadata updates through transactional `replaceCalibration`, `MainViewModel` owner-only observation/adaptive guards, Quick Entry full-charge lower-voltage contextual warning and **Review Battery Calibration** action, Calibration screen **Battery Calibration Status** card/confirmation dialog, backup v8/sync payload/shared propagation support, and `firestore.rules`/rules-test metadata allowlist/validation. Updated CALCULATION_LOGIC, DATABASE_SCHEMA, USER_GUIDE, FEATURE_REGISTRY, VERIFICATION (443/45 tests, schema v12, 25/25 rules, `MigrationTest` 7/7 on `emulator-5554`, rules/indexes redeployed byte-identical, POCO F5 targeted device pass), CLOUD_SYNC, SHARING, CODEBASE_INDEX, DEVELOPMENT, ARCHITECTURE, SECURITY, PRIVACY, README, CHANGELOG, `firestore-tests/README.md`, this map, and the task ledger. Verified `./scripts/verify.sh`, `:app:testDebugUnitTest` 443/45, `:app:lintRelease :app:assembleRelease :app:bundleRelease`, and `npm test` in `firestore-tests` 25/25; rules/indexes redeployed to `fleetpulse-b9735` (ruleset `1713642f-abcd-4504-a3c2-c5a199d4feb0`, 39,713 bytes, SHA-256 `72b53825a888c4e38e5c55de4b9bd24b467be72a97378f16a9edaf231bd43635`) and verified byte-identical; targeted POCO F5 configured-debug manual pass completed with test data cleaned up. No Compose/instrumented UI tests; full acceptance pass remains pending.
- **Hybrid phone-first/emulator-fallback device workflow guide (2026-12-27, `AGENT-20261227-HYBRID-01`):** codified the desktop/laptop hybrid policy (authorized physical phone when available; emulator fallback otherwise) in DEVELOPMENT ("Hybrid device workflow: phone when available, emulator otherwise"), VERIFICATION (device testing intro, signature-mismatch preconditions, smoke automation paragraph), AGENTS (desktop target rule), and the `android-test.mjs` signature-mismatch hint (check secondary Android users/profiles before concluding the phone app is uninstalled). No app source, schema, or device-tool behavior changed.
- **Project-local Firebase CLI automation (2026-12-27, `AGENT-20261227-FIREBASE-CLI-01`):** added root `package.json` / `package-lock.json` (private; `firebase-tools` pinned 13.35.1; `node_modules/` ignored) and `scripts/firebase-project.mjs` (status; local/remote SHA-1/SHA-256 fingerprint comparison and idempotent add via `apps:android:sha:list|create`; validated atomic `google-services.json` refresh via `apps:sdkconfig`; rules/indexes deploy). Updated FIREBASE_SETUP (tooling update, §2.1 fingerprints/config/deploy automation, §3.5 and §6 commands), DEVELOPMENT (root tooling dependency note, build/verify commands, per-machine Firebase tooling bullet, "Firebase CLI tooling" section, layout), CODEBASE_INDEX (command reference), and this map. Verified offline (`status`, `--local` debug/release keystore + APK fingerprints, error paths) and against a local mock CLI for add/dry-run/refresh/deploy/safeguards; this PC checkout has no Firebase login yet, so no remote fingerprint was added, config refreshed, or rules deployed. No app source, rules, or schema changed.
- **Published FleetPulse 5.8.0 minor release (2026-12-27, `AGENT-20261227-REL-580`):** bumped to 5.8.0 / versionCode 21; added dated CHANGELOG section; updated README, USER_GUIDE, VERIFICATION (425/44 release-prep verification, Release run `52059278202`, Android CI `52059274197`, published asset hashes/signature/Firebase resources, POCO F5 `install -r` update preserving data), FEATURE_REGISTRY, FIREBASE_SETUP, ARCHITECTURE, CALCULATION_LOGIC, CODEBASE_INDEX, DATABASE_SCHEMA, DEVELOPMENT, CLOUD_SYNC, SHARING, RELEASE_HISTORY (5.8.0 row/artifacts), this map, and the task ledger while preserving published v5.7.2/v5.7.1 and immutable v5.7.0 tags/assets. No Room schema, backup, rules, or formula changes; new import picker/display-label device interactions remain pending manual verification.
- **Milestone 1 usage-import selection, display identity and calibration verification (2026-12-27, `AGENT-20261226-ENH-01`, shipped in v5.8.0 commit `c40d6c5`):** updated USER_GUIDE (vehicle picker flow, v2 explicit fill-type provenance, legacy v1 compatibility, canonical short display reference), FEATURE_REGISTRY (import/display-reference rows, calibration/shared counts, 425-test v5.8.0), CODEBASE_INDEX (new `VehicleDisplayIdentity` module, import flow, test inventory 425/44), VERIFICATION (v5.8.0 results 425/44, targeted suites, acceptance row, shared-calibration coverage, device-pending status), DEVELOPMENT (domain/test lists and counts), SHARING (verification and calibration test coverage), CLOUD_SYNC (SharingTest/current counts), this map, and the task ledger. No schema, backup, sync-rule, or calculation-formula changes.
- **PC device tooling — physical-first target selection, smoke and migration runner (2026-12-26, `AGENT-20261226-PC-SMOKE-01`):** added `scripts/android-test.mjs` (`target`, `smoke`, `migration`, `stop-emulator`; Node 18+; authorizes physical device first, else running/booted AVD; `smoke` runs `assembleDebug`, `install -r`, launch, foreground wait and FATAL/ANR check without ever uninstalling; `migration` defaults to the emulator). Updated DEVELOPMENT (multi-machine device-tooling bullet, build/verify commands, "PC device smoke and instrumented tests"), VERIFICATION (device testing intro + smoke automation paragraph), AGENTS (desktop target detection via the tool), this map, and the task ledger. No app source changed.
- **Host-aware agent instructions and multi-machine notes (2026-12-26, `AGENT-20261226-MULTIHOST-01`):** updated AGENTS.md §0/§1/§3/§4 (host profiles, target detection via `adb devices -l` / `ANDROID_SERIAL`, `127.0.0.1:5555` and `/usr/local/bin/adb-auto` scoped to the phone-hosted environment, machine-boundary rules), VERIFICATION (Device and manual testing intro/preconditions/install commands, screenshot capture serial), FIREBASE_SETUP (configured install command/checklist, per-workspace `google-services.json` wording), DEVELOPMENT (new "Working from multiple machines" section; manual device testing and IME notes made host-aware), this map, and the task ledger. Docs-only: no app source, scripts, or machine-local files.
- **Published FleetPulse 5.7.2 patch release (2026-12-26, `AGENT-20261226-REL-572`):** bumped to 5.7.2 / versionCode 20; dated CHANGELOG; updated README, USER_GUIDE, VERIFICATION (Release run `51965523292`, Android CI `51965517440`, published assets/hashes/signature/Firebase resources, POCO F5 `install -r` update/launch preserving data, open device re-check gate), FEATURE_REGISTRY, FIREBASE_SETUP, ARCHITECTURE, CALCULATION_LOGIC, CODEBASE_INDEX, DATABASE_SCHEMA, DEVELOPMENT, CLOUD_SYNC, SHARING, RELEASE_HISTORY (5.7.2 row/artifacts), this map, and the task ledger while preserving published v5.7.1 and immutable v5.7.0 tags/assets.
- **v5.7.2 sync, archive, restore and sharing reconciliation (2026-12-26, `AGENT-20261225-SYNC-01`, shipped in `AGENT-20261226-REL-572`):** updated CLOUD_SYNC (full-replacement restore with read-only `UNVERIFIED` shared placeholders and sync reconciliation, guard across accounts, rules 25/25 and expression-budget refactor, deployed ruleset `3ac52529-8867-41c5-a68a-a05ea5750a33`, 417/43 tests), SHARING (status/verification boundary, restore placeholder/guard semantics, rules 25/25, deployed ruleset, updated suite counts), DATABASE_SCHEMA (restore full-replacement/mirror reset/UNVERIFIED placeholder semantics), FEATURE_REGISTRY (counts, rules/deployment, restore/sharing rows and unreleased-fix scope note), CODEBASE_INDEX (schema v11, test counts, planner/guard/full-payload rules notes), VERIFICATION (scope, counts, rules/deployment, restore/shared runtime evidence vs pending signed-device pass, install-signature limitation), USER_GUIDE (settings count, full-replacement restore, restored shared read-only verification), ARCHITECTURE (backup/restore/rules/sync/sharing and counts), DEVELOPMENT (counts, sharing/sync test coverage, rules deployment), FIREBASE_SETUP (25 tests, ruleset redeploy, 417-test run and device limitation), firestore-tests/README (25 tests, expression-budget/type-denial coverage, deployed ruleset), README (v5.7.2 release status), SECURITY (restore/shared guards, 25 tests, ruleset), CHANGELOG (dated 5.7.2 fixed/changed/verification entries; published v5.7.1 and immutable v5.7.0 history preserved), this map, and the task ledger. Published v5.7.1 tag/assets were not modified.
- **Published FleetPulse 5.7.1 configured patch release (2026-12-25, `AGENT-20261225-REL-571`):** bumped to 5.7.1 / versionCode 19; added the encrypted `FIREBASE_GOOGLE_SERVICES_JSON` Firebase-config gate, validation, and APK resource checks to the Release workflow; updated CHANGELOG, README, SECURITY, USER_GUIDE, FIREBASE_SETUP, RELEASE_PROCESS, VERIFICATION (Release `51806695357`, Android CI `51806690332`, published asset sizes/hashes/signature/resources, POCO F5 `install -r` update and session preservation), RELEASE_HISTORY (5.7.1 row/artifacts), FEATURE_REGISTRY, ARCHITECTURE, CALCULATION_LOGIC, CODEBASE_INDEX, DATABASE_SCHEMA, DEVELOPMENT, CLOUD_SYNC, SHARING, this map, and the task ledger while preserving the historical guest-only v5.7.0 tag/release and all unverified multi-device/viewer/deep-link/account-deletion gates.
- **Published FleetPulse 5.7.0 release (2026-12-25, `AGENT-20261225-REL-570`):** bumped version/versionCode (5.7.0 / 18); dated CHANGELOG (release 3, 2, 1, Chunks 3–5 all under 5.7.0, incremental milestone caveats made historical); updated README, USER_GUIDE, VERIFICATION (CI run `51718245751`; Release run `51718958893` after CI-only heap override and tags/artifact verification), SHARING, ARCHITECTURE, CALCULATION_LOGIC, CODEBASE_INDEX, DATABASE_SCHEMA, DEVELOPMENT (including stale schema-v9 text), FEATURE_REGISTRY, RELEASE_PROCESS (manual-dispatch/CI memory/source-commit notes), this map, RELEASE_HISTORY (5.7.0 row and artifact facts), and task ledger so v5.7.0 is the current release while preserving the public release's guest-only config limitation and unverified multi-device/viewer/deep-link/account-deletion gates.
- **Reconciled configured verification + same-device multi-account v11 (2026-12-24, `AGENT-20261224-FIREBASE-VERIFY-01`):** updated SHARING (status boundary, real `fleetpulse-b9735` same-device owner/editor run, Room v11 composite key, rules 24/24 = 11 Release 2 + 13 shared with transaction-read allowances, tests 408/43, sharing-test 23, migration 6/6, remaining unverified gates/limitations), FIREBASE_SETUP (fresh-clone/CI guest-only vs configured local workspace status, deployed rules/indexes + metadata, verification run/checklist), CLOUD_SYNC (same-device visibility/write-ownership/empty-account first sync, rules 24/24, schema v11, MigrationTest 6, remaining verification limits), VERIFICATION (scope 408/43 schema v11, levels/checklist/rules 24/24/MigrationTest 6/6 on `emulator-5554`, configured same-device evidence and open gates, emulator caveat), FEATURE_REGISTRY (counts, schema v11/migrations/rules/deployment/runtime status, gaps), DATABASE_SCHEMA (schema 1–11, v11 composite PK, `MIGRATION_10_11`, MigrationTest 6, backup guard), ARCHITECTURE (schema v11, counts, sharing layer/runtime wording), DEVELOPMENT (schema v11/exports, migrations, 408/43, SharingTest 23, SyncManagerTest 9, MigrationTest 6, runtime note, emulator test command caveat), CODEBASE_INDEX (schemas v1–v11, test counts, configured rules), README (release status, counts, config/verification wording), CHANGELOG (Release 3 schema v11/same-device fixes and real configured verification block; historical Release 1–2 caveats preserved), USER_GUIDE (config-gated version note, backup v8/restore guard), SECURITY (rules 24 tests/deployed/verification boundary, v11 per-account cache), PRIVACY (v11 per-account mirrors), firestore-tests/README (24 tests/13 shared, added cases, deployed note), DECISION_LOG (D-017 updated evidence/verified scope; new D-018 for v11 same-device multi-account), this map, and the task ledger.
- **Updated for Release 3 multi-user vehicle sharing (2026-12-23):** created SHARING.md (architecture, invitation workflow, role matrix, shared record scope, attribution/audit, offline/conflict/revocation, Firestore schema/rules/indexes, Room v10 migration, files, test scenarios/results, remaining deployment steps, limitations); updated CLOUD_SYNC (shared path pointer, v10/backup field, 22 rules tests, sharing limitation), ARCHITECTURE (sharing layer/mirrors, network scope, counts), DATABASE_SCHEMA (schema v10, `sharedVehicleId`, four sharing tables, `MIGRATION_9_10`, backup note), FEATURE_REGISTRY (Release 3 rows, 406/43, gaps), CODEBASE_INDEX (sharing files/DAOs/routes/tests, 406/43, schema v10), VERIFICATION (406/43, Release 3 checklist/rules 22/22/MigrationTest 5/5/smoke, limitations), FIREBASE_SETUP (shared rules/index deployment and multi-account checklist), USER_GUIDE (sharing workflow and FAQ), DEVELOPMENT (schema v10/sharing modules/tests/network scope), PRIVACY (shared data/processing/network/cache), SECURITY (shared rules/model/limitations), CHANGELOG (Release 3 section), README (sharing overview/status/counts), DECISION_LOG (D-017), this map, and the task ledger.
- **Updated for Release 2 personal cloud sync (2026-12-23):** created
  CLOUD_SYNC.md (cloud data model, Room↔Firestore mapping, sync architecture,
  offline behavior, conflict policies, account isolation/cache, backup/restore/
  retention, Security Rules, migrations, cost, tests, remaining Firebase
  steps); added `firestore-tests/` (11 local-emulator rules tests) and
  `firestore-tests/README.md`; updated FIREBASE_SETUP (Release 2 sync status,
  strict rules, initial decision/sync/deletion checklist), DATABASE_SCHEMA
  (schema v9, `sync_records`, `MIGRATION_8_9`, backup v8, sync DataStore keys,
  account-cache/security note), ARCHITECTURE (sync layer, wiring, schema v9/
  backup v8, counts, limitations), FEATURE_REGISTRY (Release 2 rows, 384/42
  tests, known Firebase/cache/tombstone gaps), CODEBASE_INDEX (sync/cloud
  paths, schema v9, backup v8, test rows, 384/42), VERIFICATION (384/42,
  Release 2 suites/rules tests, 4 migration tests, configured Firebase
  checklist/limitations), USER_GUIDE (account/cloud sync, cache/sign-out,
  transfer/FAQ), DEVELOPMENT (sync modules/deps/commands/tests, schema v9/
  backup v8), PRIVACY (sync data, local cache, tombstones, deletion),
  SECURITY (sync trust model, rules, cache), CHANGELOG (Release 2 section),
  README (optional account + sync overview/status), DECISION_LOG (D-016), this
  map, and the task ledger. `app/google-services.json` remains absent/ignored;
  no credentials fabricated.
- **Updated for Release 1 optional account/Firebase foundation (2026-12-23):**
  created FIREBASE_SETUP.md (missing-config status, fingerprints, exact console
  steps, verification checklist); added `docs/development/RELEASE1_ARCHITECTURE_REPORT.md`;
  updated README (guest-first optional account, 346/36 tests, Firebase status,
  docs links), PRIVACY (optional sign-in/Firebase processing, no Release 1
  sync/uploads, permissions), THIRD_PARTY_NOTICES (Firebase/Credential Manager/
  Google Identity), CHANGELOG (`Unreleased` optional-account section),
  ARCHITECTURE (auth layer, account flow, network/account non-goals, counts),
  FEATURE_REGISTRY (optional-account rows/status/config gap, counts),
  CODEBASE_INDEX (auth/cloud paths, `account` route, test rows, counts),
  DEVELOPMENT (deps/config build gating, module layout, auth tests, counts),
  VERIFICATION (counts, auth inventory/checklist, Firebase-unverified
  limitation), USER_GUIDE (guest/optional account section, privacy/FAQ), this
  map, and the task ledger. `app/google-services.json` is absent and ignored;
  no credentials fabricated.
- **Restructured (2026-12-22):** README is now a concise landing page (features, verified
  stable download/quick start, 4 hero screenshots + `<details>` gallery for the
  other 12, short calculation summaries) and links to DEVELOPMENT,
  VERIFICATION, CALCULATION_LOGIC and FEATURE_REGISTRY for detail.
  DEVELOPMENT consolidated architecture/module layout, toolchain/dependencies,
  setup, workflow, conventions, testing/builds. VERIFICATION was created for
  verification levels, JVM/instrumented inventories, CI/release validation,
  feature acceptance checklist, device/manual requirements, limitations, and
  screenshot provenance/capture.
- **Retained as authoritative:** README, ARCHITECTURE, CALCULATION_LOGIC,
  DATABASE_SCHEMA, DEVELOPMENT, VERIFICATION, RELEASE_PROCESS, USER_GUIDE,
  FEATURE_REGISTRY, CODEBASE_INDEX, VEHICLE_REFERENCE_DEVELOPMENT,
  VEHICLE_CONFIG_IMPORT, CHANGELOG, PRIVACY, SECURITY, SUPPORT, CONTRIBUTING,
  CODE_OF_CONDUCT, THIRD_PARTY_NOTICES, root AGENTS.md,
  `vehicle-reference/README.md` (+ its two batch reports).
- **Corrected for factual drift (2026-12-22, Chunk 6; counts now 346/36 after
  Release 1 on 2026-12-23):** ARCHITECTURE (9
  entities, schema v8/backup v7, 4-page onboarding, reminder planner,
  326/34 tests at that review + MigrationTest), FEATURE_REGISTRY (review date/scope note,
  schema v8/backup v7, test counts, planned/known issues), DATABASE_SCHEMA
  (`8.json`, `MIGRATION_7_8`, full DataStore keys, v7 mappings), CODEBASE_INDEX
  (schema v8, entities/DAOs/cascades, androidTest presence), USER_GUIDE
  (4-page onboarding, backup v7, INTERNET FAQ, replay path), SUPPORT
  (`INTERNET` permission wording), CALCULATION_LOGIC (release scope and
  companion links), README (stable v5.6.0 vs current `main`, verified download,
  screenshot gallery, docs links).
- **Corrected for factual drift (2026-11-30):** ARCHITECTURE (INTERNET
  permission / HTTP client claim, JVM test count), DEVELOPMENT (backup format
  version, test-suite list, "no network calls" claim), RELEASE_PROCESS (stale
  version baseline), DATABASE_SCHEMA (INTERNET permission note), README
  (verification status, test table, backup format example).
- **Note:** the documents `DEVELOPMENT_REPORT.md`, `IMPLEMENTATION_STATUS.md`,
  `MASTER_SPECIFICATION.md`, and `WORKBOOK_RECONCILIATION.md` are named in some
  older task descriptions but **do not exist** in this repository. Their roles
  are covered by DEVELOPMENT + FEATURE_REGISTRY, FEATURE_REGISTRY, ARCHITECTURE
  + CALCULATION_LOGIC, and CALCULATION_LOGIC respectively. Do not recreate them.
- **Do not duplicate:** never copy schema tables, formulas, or release notes
  into a second file — link instead. Two copies will diverge.

## 3. Update triggers (change → documents)

| If you change… | You must update… |
|---|---|
| User-visible behaviour | CHANGELOG (`Unreleased`), USER_GUIDE (if how-to changed), FEATURE_REGISTRY status |
| Any feature's readiness/limitations | FEATURE_REGISTRY (+ KNOWN ISSUES there), VERIFICATION checklist |
| Test/CI/device/release verification status or screenshots | VERIFICATION (inventory, checklist, provenance), FEATURE_REGISTRY statuses if changed |
| Documentation landing page or links | README (keep concise; detail belongs in the linked docs) |
| Package/file structure or a layer's responsibilities | ARCHITECTURE, CODEBASE_INDEX |
| Navigation routes | CODEBASE_INDEX (route index), ARCHITECTURE (navigation section) |
| Entities, DAOs, migrations, backup format | DATABASE_SCHEMA, DEVELOPMENT (schema/backup sections), FEATURE_REGISTRY (backup rows) |
| Any formula or data-quality rule | CALCULATION_LOGIC (+ reference values if they shift), FEATURE_REGISTRY "Business rules" links |
| Permissions, network behaviour, data leaves device | PRIVACY, README (privacy section), VERIFICATION (network checks manual status), ARCHITECTURE (if layer-level), DATABASE_SCHEMA (permission note), FIREBASE_SETUP (optional sign-in setup/verification) |
| Update manifest schema/format, APK download/verification/installer hand-off, release-workflow manifest publication | RELEASE_PROCESS (manifest generation/publication/verification), ARCHITECTURE (app update flow), FEATURE_REGISTRY (update rows), VERIFICATION (update tests/smoke/pending device flow), CODEBASE_INDEX (update files/symbols/tests), DECISION_LOG (D-002/D-020), PRIVACY/SECURITY, USER_GUIDE, README, CHANGELOG |
| Build commands, toolchain, scripts | DEVELOPMENT (verify against the actual Gradle config first), VERIFICATION (CI/release validation) |
| Firebase CLI tooling, root `package.json`, fingerprint/config automation | DEVELOPMENT (§ Firebase CLI tooling), FIREBASE_SETUP (§2.1), CODEBASE_INDEX (§8), DOCUMENTATION_MAP, task ledger; never commit `google-services.json`, tokens, keystores, or passwords |
| versionName/versionCode + tag | CHANGELOG, RELEASE_HISTORY, FEATURE_REGISTRY footer |
| An architectural/data-semantics choice | DECISION_LOG (new or amended entry) |
| Agent-facing rules or coordination state | AGENT_WORKFLOW / AGENT_TASK_LEDGER / FILE_OWNERSHIP as appropriate |
| Firebase dependencies, auth behavior, security rules, `google-services.json` | FIREBASE_SETUP, PRIVACY, ARCHITECTURE, FEATURE_REGISTRY, CODEBASE_INDEX, VERIFICATION, CHANGELOG; never commit client config or credentials |
| Sync behavior, mapping, conflict/retention policy, account isolation/cache | CLOUD_SYNC (authoritative), DATABASE_SCHEMA (sync_records/backup v8), ARCHITECTURE, FEATURE_REGISTRY, PRIVACY, SECURITY, USER_GUIDE, DECISION_LOG |

## 4. Writing rules (keep docs trustworthy)

- **One fact, one home.** Link; never copy version numbers, test counts, or
  schema details into a second location without marking it "verified
  YYYY-MM-DD against <source>".
- **Verify before writing.** Every file path, symbol name, and command in a
  document must exist. Prefer `git log`/source over memory or older docs.
- **Mark uncertainty.** Unverified claims are labelled "unverified", "assumed",
  or "proposed" — never stated as fact. Verified statements carry a date and/or
  commit reference.
- **Statuses are honest.** Planned ≠ in progress ≠ implemented. In-app
  verification, JVM tests, and device passes are different levels; name the
  level actually reached.
- **No secrets, ever.** No keystores, tokens, passwords, UPI PINs, real
  registration numbers, real backups, or personal data in any document.
  (Public contact/UPI IDs that the app itself displays are allowed.)
- **Keep the graph acyclic and alive.** Cross-link related docs; when a doc is
  superseded, leave a pointer to its replacement instead of deleting history
  silently.
- **Concise beats complete.** Do not paste source code wholesale; excerpt only
  what proves a rule.

## 5. Documentation validation checklist

Run before committing documentation changes (docs-only tasks included):

- [ ] Every relative Markdown link resolves (`docs/development/` links differ
      from `docs/` links — check relative depth).
- [ ] Every referenced file path exists (`grep -o` backtick paths and test a
      sample with `ls`).
- [ ] Every referenced symbol/class exists in the named source file.
- [ ] Commands match the current Gradle configuration
      (`app/build.gradle.kts`, `scripts/verify.sh`, `.github/workflows/`).
- [ ] Version/test-count/schema claims match the authoritative sources listed
      in §1.
- [ ] No contradictions with PRIVACY.md or the manifest.
- [ ] Nothing in the diff is app source code (docs-only tasks).
- [ ] The task ledger entry is updated.
