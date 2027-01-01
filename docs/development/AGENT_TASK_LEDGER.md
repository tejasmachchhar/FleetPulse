# Agent Task Ledger

Live coordination record for AI agents (and humans) working on FleetPulse.
**Read this before editing anything** and register your task before your first
change. Protocol, statuses, and rules: [AGENT_WORKFLOW.md](AGENT_WORKFLOW.md).
File-scope guidance: [FILE_OWNERSHIP.md](FILE_OWNERSHIP.md).

> **This ledger is advisory, not a lock.** It may be out of date; sessions may
> have crashed without updating it. Always verify against the repository
> itself before and after editing:
>
> ```bash
> git status --short && git branch --show-current && git rev-parse HEAD && git log --oneline -5
> ```

Separate chat sessions do not share conversational memory. This file, the rest
of `docs/`, and Git history are the only shared state — keep them accurate.

---

## How to use

1. **Before working:** add your entry under *Active tasks* with status
   `In progress` (or `Proposed` if you are only suggesting work).
2. **While working:** keep the entry current — status, files, risks, latest
   commit.
3. **After committing:** record the commit hash, test results, and docs updated;
   move the entry to *Completed / Archived* (keep it, do not delete history).
4. **Never** edit or "tidy up" another agent's entry. If an entry looks stale
   or wrong, add a note row inside your own entry or ask the user.
5. One task per entry; break large tasks into linked sub-entries.

### Entry template

```markdown
### AGENT-YYYYMMDD-NNN — <short task name>
- **Agent/session:** <agent name + session id or chat label>
- **Status:** Proposed | In progress | Blocked | Awaiting review | Completed | Abandoned
- **Started:** YYYY-MM-DD HH:MM (timezone)
- **Branch:** <branch you are working on>
- **Files in scope:** <exact paths / directories; say "new files" where applicable>
- **Objective:** <1–3 sentences>
- **Depends on:** <other ledger ids, or "—">
- **Latest commit:** <hash, or "none yet">
- **Tests/verification:** <commands run + result, or "pending">
- **Docs updated:** <list>
- **Outstanding risks / notes:** <things the next agent must know>
```

Multiple agents may work simultaneously; register before you edit so overlaps
surface early. If you discover a conflict with a registered task, do not touch
its files — coordinate via a new note in your own entry or ask the user.

---

## Active tasks

### AGENT-20270101-UI-RESPONSIVE-01 — Cross-device UI layout & responsiveness pass
- **Agent/session:** OpenCode session (phone-hosted POCO F5, 2027-01-01, screenshot-driven UI responsiveness pass)
- **Status:** In progress — implementation and Android CI green at `2c00d72`; device visual verification pending user decision on installing over the release-signed app
- **Started:** 2027-01-01 (UTC)
- **Branch:** `main` (baseline `ce43afb`; pushed `b4e9440` and `2c00d72`; avoids the uncommitted files of `AGENT-20270101-UPGRADE-01`)
- **Files in scope:** `app/src/main/java/com/fleetpulse/app/ui/components/{Common,Charts,FeedbackComponents,UpdateComponents}.kt`, `app/src/main/java/com/fleetpulse/app/ui/screens/{AboutScreen,AccountScreen,AiVehicleSetupScreen,AnalysisScreen,AnalyticsScreen,BatteryReplacementsScreen,CalibrationScreen,DashboardScreen,DataManagementScreen,EmailFeedbackScreen,MaintenanceScreen,OnboardingScreen,QuickEntryDial,SettingsScreen,SharingDialogs,SupportFleetPulseScreen,UsageImportDialog,UsageLogScreen,VehicleReferenceDialogs,VehicleSetupWizard,VehiclesScreen,VerificationScreen}.kt`, `app/src/main/java/com/fleetpulse/app/MainActivity.kt`, new `app/src/test/java/com/fleetpulse/app/ui/components/ResponsiveLayoutTest.kt`, `docs/development/AGENT_TASK_LEDGER.md`, and relevant docs (`CHANGELOG.md`, `docs/VERIFICATION.md`, `docs/FEATURE_REGISTRY.md`, `docs/CODEBASE_INDEX.md`). Explicitly excludes `AGENT-20270101-UPGRADE-01` uncommitted files (`QuickEntryScreen.kt`, `DashboardInsights.kt`, `DashboardPresentation.kt`, data/domain files, new schema/plan files).
- **Objective:** fix the screenshot-confirmed cross-device layout defects on Garage/Vehicles (`ScreenHeader` squeezing title/subtitle; `VehicleCard` action rows clipping the trailing button), then complete an app-wide responsive audit and fixes for headers, action rows, dialog footers, KPI/metric strips, forms/IME, charts, sheets, tabs, speed dial and floating onboarding companion while preserving existing visual identity, business logic, schema/backup/sync behaviour and standard-width layouts.
- **Depends on:** —
- **Latest commit:** `b4e9440` — `fix(ui): make headers, actions and charts adapt across screen sizes`; `2c00d72` — `fix(ui): resolve Compose compile errors in adaptive layouts`; both pushed to `origin/main` with explicit user authorization.
- **Tests/verification:** Lightweight local checks passed (Kotlin delimiter balance across edited UI files, duplicate/conflicting import scan, `git diff --check`). Remote Android CI run `53181888663` on `b4e9440` failed compilation (missing `Placeable.PlacementScope` receivers + `constrainHeight` import in `Common.kt`, implicit lambda parameter in `Charts.kt`); fixed in `2c00d72`. Remote Android CI run `53182481601` on `2c00d72` succeeded (2027-01-01): reference validation passed (135 records, 469 sources, 0 errors), `./scripts/verify.sh` passed with **571 JVM tests / 56 files** (0 failures, 0 errors, 0 skipped), lint **0 errors / 30 warnings / 3 informational**, debug APK 27,171,390 bytes; artifacts `fleetpulse-debug-apk-53182481601-2c00d726fe5cdd924408163d7eb3f080971c38c5` and `fleetpulse-test-lint-reports-53182481601-2c00d726fe5cdd924408163d7eb3f080971c38c5`. Device/Compose visual pass still pending: the connected phone has release `5.16.0` installed (signature `d9f7b203`) vs ephemeral CI debug signing, so `adb install -r` would fail and an uninstall/data clear was not performed without explicit confirmation.
- **Docs updated:** `CHANGELOG.md` (`[Unreleased]`), `docs/VERIFICATION.md`, `docs/FEATURE_REGISTRY.md`, `docs/CODEBASE_INDEX.md`, this ledger entry.
- **Outstanding risks / notes:** `AGENT-20270101-UPGRADE-01` has uncommitted changes in other UI/data files and a broad `ui/**` scope; this task never stages/reverts the other agent's changes (the shared ledger entry is staged selectively). Device visual verification on compact/large-font configurations is still pending; do not claim it passed. Audit findings in excluded upgrade-agent files (`QuickEntryScreen.kt` chip rows, `DashboardInsights.kt` cards/IME dialog) remain deferred to that agent.

### AGENT-20270101-CI-01 — CI-first verification and GitHub Actions build optimization
- **Agent/session:** OpenCode session (phone-hosted POCO F5, 2027-01-01, CI-first workflow optimization)
- **Status:** Completed — feature/docs commit `57aa434`, ledger commit `c5ddd70`; `main` pushed; Android CI run `53067583258` green at `c5ddd70`
- **Started:** 2027-01-01 (UTC)
- **Branch:** `main` (baseline `ae327c7`)
- **Files in scope:** `.github/workflows/android-ci.yml`, new `.github/workflows/android-extended.yml`, `scripts/verify.sh`, `scripts/check-reference-assets.sh`, new `scripts/ci-summary.py`, `AGENTS.md`, `CONTRIBUTING.md`, `docs/DEVELOPMENT.md`, `docs/VERIFICATION.md`, `docs/RELEASE_PROCESS.md`, `docs/CODEBASE_INDEX.md`, `docs/development/AGENT_WORKFLOW.md`, `docs/development/DOCUMENTATION_MAP.md`, this ledger
- **Objective:** Make GitHub Actions the primary execution environment for JVM tests, lint, reference validation and debug APK generation; keep phone-hosted work lightweight; preserve release workflow/signing/Firebase boundaries and local build availability.
- **Depends on:** —
- **Latest commit:** `57aa434` — `ci: move verification to GitHub Actions with phone-light policy`; `c5ddd70` — `docs(ledger): record CI-first task results`; pushed to `origin/main`
- **Tests/verification:** Lightweight local checks: `./scripts/check-reference-assets.sh` passed both validators (135 records, 469 sources, 0 errors) and byte-identical asset mirror; `bash -n scripts/verify.sh scripts/check-reference-assets.sh` passed; `python3 -m py_compile scripts/ci-summary.py` passed; `js-yaml` parsed `.github/workflows/android-ci.yml` and `.github/workflows/android-extended.yml`; `scripts/ci-summary.py` exercised with success and reference-failure/verification-failure fixtures; changed-doc local Markdown links all resolve; `git diff --check` clean; `.github/workflows/release.yml` diff empty. Remote standard Android CI run `53067583258` succeeded on `main` at `c5ddd70` (2027-01-01) and uploaded `fleetpulse-debug-apk-53067583258-c5ddd707791fd24792013021a4c807354f65b88b` (26,056,227 bytes) and `fleetpulse-test-lint-reports-53067583258-c5ddd707791fd24792013021a4c807354f65b88b` (194,173 bytes), both expiring 2027-01-08. Manual Android Extended CI not yet dispatched.
- **Docs updated:** `AGENTS.md`, `CONTRIBUTING.md`, `docs/DEVELOPMENT.md`, `docs/VERIFICATION.md`, `docs/RELEASE_PROCESS.md`, `docs/CODEBASE_INDEX.md`, `docs/development/AGENT_WORKFLOW.md`, `docs/development/DOCUMENTATION_MAP.md`, this ledger.
- **Outstanding risks / notes:** standard Android CI passed remotely (`53067583258`); manual Android Extended CI has not yet been dispatched and its emulator jobs remain unverified remotely; standard CI remains guest-only and read-only with no Firebase/signing secrets, `release.yml` signing/publication/Firebase handling untouched; CI debug APK is debug-signed by the ephemeral runner so `adb install -r` may hit a signature mismatch over existing local debug installs; no application logic, UI, Room schema, backup, sync/rules, Gradle dependency or version changes; emulator/device and physical-device acceptance remain separate/manual.

### AGENT-20270101-REL-516 — Publish FleetPulse 5.16.0 vehicle reference Batch 5 release
- **Agent/session:** OpenCode session (desktop Windows checkout, 2027-01-01, release v5.16.0; user explicitly authorized pushing Milestone 9 and releasing the tag)
- **Status:** Completed — release prep committed at `b9650c2`, `main` and annotated tag `v5.16.0` pushed, Android CI run `53018801115` and Release workflow run `53018808120` succeeded, published assets/manifest verified offline, post-release docs recorded in follow-up commit
- **Started:** 2027-01-01 (IST)
- **Branch:** `main` (baseline `698bf15` at published v5.15.0; includes Milestone 9 commits `e7f8479` and `b9650c2`)
- **Files in scope:** `app/build.gradle.kts`, `CHANGELOG.md`, release docs (`docs/VERIFICATION.md`, `docs/development/RELEASE_HISTORY.md`, `docs/FEATURE_REGISTRY.md`, `docs/CODEBASE_INDEX.md`, `docs/ARCHITECTURE.md`, `docs/DEVELOPMENT.md`, `docs/VEHICLE_REFERENCE_DEVELOPMENT.md`, `docs/development/DOCUMENTATION_MAP.md`), this ledger
- **Objective:** publish Milestone 9 vehicle-reference Batch 5 and catalogue-search discoverability as stable `v5.16.0` / versionCode 29 with signed APK/AAB/assets and update manifest, preserving all historical tags/assets; no rules deployment or app install/uninstall/data clear.
- **Depends on:** `AGENT-20261231-REF-09`, published `v5.15.0`
- **Latest commit:** `b9650c2` — `docs(release): prepare FleetPulse 5.16.0` (tag `v5.16.0`, tag object `604d30a`); post-release evidence commit pending
- **Tests/verification:** version-bumped tree (5.16.0 / 29): root and asset `validate_database.py` passed (135 records, 469 sources, 0 errors; 166 mirrored files identical); `:app:testDebugUnitTest` **555 tests / 55 files**, 0 failures/errors/skipped; `:app:lintDebug` **0 errors / 29 warnings** (1 info); `:app:assembleDebug` debug APK **27,157,994 bytes**, badging 5.16.0 / 29. Published signed stable `v5.16.0` on `2026-12-31T18:46:51Z`: Android CI `53018801115` and Release workflow `53018808120` green; downloaded APK 5,032,216 bytes (SHA-256 `bcca91a42096f55927b8708a6dba35ec04e6ada14285ad7f7ce54ccbb2c1caf0`), AAB 10,134,741 bytes (SHA-256 `af318e95613028c32a497154900dc1814093ad23a48976cc86837e5afe6eedee`), `SHA256SUMS` 283 bytes (SHA-256 `18d07a3e28d96e76c6b9d3b196d6a9f9a216b58d50728a8a697b8f792f482bf7`), and sixth `update-manifest.json` 1,746 bytes (SHA-256 `5c6fe3093b8cb9689d5cfb5363a2883735cc676a6097aeb27b8ba8f26f0284b2`, schema 1, versionCode 29, APK size/SHA-256 match) matched checksums; APK v2 signature `CN=FleetPulse Release` SHA-256 `eb501a2dd0bfba88f5266691fa652835bf8f2dd8507cb5ef3b49d478f52b9bb1`, badging 5.16.0 / 29, and injected Firebase resources verified offline.
- **Docs updated:** `app/build.gradle.kts`, `CHANGELOG.md`, `docs/VERIFICATION.md`, `docs/development/RELEASE_HISTORY.md`, `docs/FEATURE_REGISTRY.md`, `docs/CODEBASE_INDEX.md`, `docs/DEVELOPMENT.md`, `docs/development/DOCUMENTATION_MAP.md`, this ledger.
- **Outstanding risks / notes:** no connected/emulator device or Compose UI pass was run; no app install/uninstall or data clear was performed; no database schema/backup/sync/rules changes in this release (`vehicle-reference` data and catalogue search/wizard display only); published historical tags/assets untouched.

### AGENT-20261231-REF-09 — Milestone 9: vehicle reference database Batch 5
- **Agent/session:** OpenCode session (desktop Windows checkout, 2026-12-31, Milestone 9 vehicle reference database expansion)
- **Status:** Completed — feature/data/docs commit `e7f8479`; released as signed stable `v5.16.0` under `AGENT-20270101-REL-516` (release prep `b9650c2`, tag `v5.16.0`)
- **Started:** 2026-12-31 (IST)
- **Branch:** `main` (baseline `698bf15` on top of published v5.15.0)
- **Files in scope:** `vehicle-reference/**` (new vehicle records, `indexes/**`, `manufacturers/index.json`, `sources/source-index.json`, `manifest.json`, `reports/**`, `README.md`), `app/src/main/assets/vehicle-reference/**` (mirrored via `syncVehicleReferenceAssets`), `app/src/main/java/com/fleetpulse/app/data/repo/VehicleCatalogSearch.kt`, `app/src/main/java/com/fleetpulse/app/ui/screens/VehicleSetupWizard.kt`, `app/src/test/java/com/fleetpulse/app/data/repo/VehicleReferenceRepositoryTest.kt`, `app/src/test/java/com/fleetpulse/app/data/repo/VehicleCatalogSearchTest.kt`, `docs/DEVELOPMENT.md`, `docs/FEATURE_REGISTRY.md`, `docs/VEHICLE_REFERENCE_DEVELOPMENT.md`, `docs/VERIFICATION.md`, `docs/CODEBASE_INDEX.md`, `docs/ARCHITECTURE.md`, `docs/development/DOCUMENTATION_MAP.md`, `CHANGELOG.md`, this ledger
- **Objective:** add verified India-market records for Volkswagen Polo Highline Plus 1.0 TSI 6MT (2021 BS6), Honda Amaze VX 1.2 i-VTEC 5MT (3rd gen, 2025), Honda Hornet 2.0 (2025 OBD2B), and Maruti Suzuki Ritz VXi 1.2 K12M 5MT (2009 launch) with source anchors, database version bump to `1.4.0-batch5`, reports, tests, and docs. User follow-up: Ather Rizta (`ather_rizta_z_2_9_kwh_2025_in`) is already in the database but was hard to find because the Model step titles rows with the variant (`Z (2.9 kWh)`) and search rejects one-character typos (`ritza` vs `rizta`); improve catalogue search typo tolerance and model-row titling.
- **Depends on:** published `v5.15.0` / `698bf15`; Milestones 0–8 complete
- **Latest commit:** `e7f8479` — `feat(reference): add Batch 5 vehicle records and improve catalogue search`
- **Tests/verification:** `py -3 vehicle-reference/scripts/validate_database.py` passed on root and asset copies (135 records, 469 sources, 0 errors; 166 mirrored files byte-identical and canonical JSON); `gradlew :app:syncVehicleReferenceAssets` synced; `gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug` BUILD SUCCESSFUL — **555 tests / 55 files**, 0 failures/errors/skipped; lint 0 errors / 29 warnings (1 info); pre-bump debug APK 27,158,002 bytes, version then `5.15.0` / versionCode 28. Initial run failed one existing query (`450x,` fuzzy-matched Kubota `4501`); fixed by restricting typo tolerance to alphabetic tokens only (digits/codes require exact match). Not run: connected/emulator instrumented or Compose UI pass (no ADB device attached).
- **Docs updated:** `vehicle-reference/README.md`, new `vehicle-reference/reports/FLEETPULSE_BATCH_5_REPORT.md`, `regression-diff-v1.3.0-to-v1.4.0.json`; `docs/FEATURE_REGISTRY.md`, `docs/DEVELOPMENT.md`, `docs/VEHICLE_REFERENCE_DEVELOPMENT.md`, `docs/VERIFICATION.md`, `docs/CODEBASE_INDEX.md`, `docs/ARCHITECTURE.md`, `docs/development/DOCUMENTATION_MAP.md`, `CHANGELOG.md` (`[Unreleased]` at commit time).
- **Outstanding risks / notes:** committed in `e7f8479`; released as `v5.16.0` via `AGENT-20270101-REL-516` (Android CI `53018801115`; Release `53018808120`; assets/manifest verified offline). Verify unverified secondary fields use `null` and document discrepancies. No Greaves/Ampere model named Rizta exists; confirmed with user that the target is Ather Rizta and the issue is discoverability/search. New DB: 135 records, 42 manufacturers (adds `volkswagen_india`), 469 sources (`src_0456`–`src_0469`), 154 discrepancies (14 new); Metric A remains 131/141 = 92.9% with 4 request-driven records outside the benchmark; 131 historical records unchanged byte-for-byte. Search fuzzy match is limited to alphabetic tokens length 4+ with one substitution/adjacent transposition and ranks below exact/substring matches.

### AGENT-20261231-REL-515 — Publish FleetPulse 5.15.0 battery replacement release
- **Agent/session:** OpenCode session (phone-hosted, 2026-12-31, release v5.15.0; user explicitly authorized "pushing, and releasing the new tag for the commits")
- **Status:** Completed — release prep committed at `3aca515`, `main` and annotated tag `v5.15.0` pushed, Android CI run `52984702352` and Release workflow run `52984706950` succeeded, published assets/manifest verified offline, post-release docs recorded in follow-up commit
- **Started:** 2026-12-31 (UTC)
- **Branch:** `main` (baseline `3e85cf2` at published v5.14.0; includes Milestone 8 commits `e75711a` and `fc286be`)
- **Files in scope:** `app/build.gradle.kts`, `CHANGELOG.md`, release docs (`docs/VERIFICATION.md`, `docs/development/RELEASE_HISTORY.md`, `docs/FEATURE_REGISTRY.md`), this ledger
- **Objective:** publish Milestone 8 battery replacement management as stable `v5.15.0` / versionCode 28 with signed APK/AAB/assets and update manifest, preserving all historical tags/assets; no rules deployment or app uninstall/data clear.
- **Depends on:** `AGENT-20261231-BATTERY-08`, published `v5.14.0`
- **Latest commit:** `3aca515` — `docs(release): prepare FleetPulse 5.15.0` (tag `v5.15.0`); post-release evidence commit pending
- **Tests/verification:** version-bumped tree (5.15.0 / 28) verified with `--no-daemon --max-workers=1` reduced heap: `:app:testDebugUnitTest` **551 tests / 55 files**, 0 failures/errors/skipped; `:app:lintDebug` **0 errors / 29 warnings**; `:app:assembleDebug` debug APK **27,134,135 bytes**, badging 5.15.0 / 28. Published signed stable `v5.15.0` on `2026-12-31T14:54:03Z`: Android CI `52984702352` and Release workflow `52984706950` green; downloaded APK 5,010,961 bytes (SHA-256 `7fd61bb1…d1375129`), AAB 10,112,472 bytes, `SHA256SUMS`, and fifth `update-manifest.json` 1,737 bytes (SHA-256 `5deef996…70330b5`, schema 1, versionCode 28, APK size/SHA-256 match) matched checksums; APK v2 signature `CN=FleetPulse Release` SHA-256 `eb501a2d…fb9bb1` and injected Firebase resources verified offline.
- **Docs updated:** `app/build.gradle.kts`, `CHANGELOG.md`, `docs/VERIFICATION.md`, `docs/development/RELEASE_HISTORY.md`, `docs/FEATURE_REGISTRY.md`, this ledger.
- **Post-release follow-up (2026-12-31):** user reported "Couldn't check cloud data: Cloud access was denied by security rules" on installed v5.15.0. Root cause: deployed rules lacked the Milestone 8 `batteryReplacements` collection/validation. Ran `npm run firebase:rules:deploy` to `fleetpulse-b9735` (rules compiled and deployed successfully; local `firestore.rules` 45,081 bytes, SHA-256 `0a4543db9239462473ddccb55a314988d7303bdc4f67408257d8ebf23896c048`). Verified on POCO F5 v5.15.0 Account screen: error cleared and initial cloud-record choice appeared; no sync/download choice made, no app data cleared.
- **Outstanding risks / notes:** connected v14→v15 migration and device/Compose UI pass remain pending; published historical tags/assets untouched.

### AGENT-20261231-BATTERY-08 — Milestone 8: battery replacement management
- **Agent/session:** OpenCode session (phone-hosted, 2026-12-31, Milestone 8 battery replacement management)
- **Status:** Completed locally — feature/docs commit `e75711a` on `main` (not pushed, version remains 5.14.0)
- **Started:** 2026-12-31 (UTC)
- **Branch:** `main` (baseline `3e85cf2` at published v5.14.0)
- **Files in scope:** `app/src/main/java/com/fleetpulse/app/data/db/**` (new battery replacement/generation entities, DAO, schema v15 + migration 14→15), `app/schemas/com.fleetpulse.app.data.db.FleetDatabase/15.json` (new), `app/src/main/java/com/fleetpulse/app/domain/**` (new battery replacement/generation domain logic; generation-aware `CalcEngine`, `BatteryHealth`, `AdaptiveCalibration`, `HistoryAnalytics`), `app/src/main/java/com/fleetpulse/app/data/repo/FleetRepository.kt`, `app/src/main/java/com/fleetpulse/app/data/backup/BackupManager.kt`, `app/src/main/java/com/fleetpulse/app/data/sync/**`, `firestore.rules`, `firestore-tests/rules.test.js`, `app/src/main/java/com/fleetpulse/app/ui/MainViewModel.kt`, `app/src/main/java/com/fleetpulse/app/ui/screens/**`, `app/src/main/java/com/fleetpulse/app/MainActivity.kt`, `app/src/main/java/com/fleetpulse/app/FleetPulseApp.kt`, tests `app/src/test/java/**` and `app/src/androidTest/java/**`, docs (`CHANGELOG.md`, `docs/USER_GUIDE.md`, `docs/FEATURE_REGISTRY.md`, `docs/DATABASE_SCHEMA.md`, `docs/CALCULATION_LOGIC.md`, `docs/CLOUD_SYNC.md`, `docs/SHARING.md`, `docs/ARCHITECTURE.md`, `docs/CODEBASE_INDEX.md`, `docs/DEVELOPMENT.md`, `docs/VERIFICATION.md`, `docs/FIREBASE_SETUP.md`, `docs/development/DECISION_LOG.md`, `docs/development/DOCUMENTATION_MAP.md`), this ledger
- **Objective:** implement Milestone 8 battery replacement management covering replacement records, battery generation history, calibration baseline handling, historical analytics separation, and shared-vehicle compatibility, additive schema v15 with legacy defaults, backup/sync/shared compatibility, and version-unchanged verification (no push/release/rules deployment).
- **Depends on:** published `v5.14.0` / `3e85cf2`
- **Latest commit:** `e75711a` — `feat(battery): add Milestone 8 battery replacement management` (local only; not pushed)
- **Tests/verification:** `:app:testDebugUnitTest` **551 tests / 55 files**, 0 failures/errors/skipped (`BatteryGenerationTest` 4, `BackupV9BatteryTest` 4, `SharingTest` 29, `SyncEntityMapperTest` 8, `SyncEngineTest` 14); `:app:lintDebug` **0 errors / 29 warnings**; `:app:assembleDebug` debug APK **27,134,131 bytes** (version unchanged `5.14.0` / versionCode 27); `:app:compileDebugAndroidTestKotlin` passed including v14→v15 migration test; local Firestore emulator rules suite **26/26 passed** (`cd firestore-tests && npm test`) with rules not deployed. Not run: connected `MigrationTest` (v14→v15), device/Compose UI pass, rules deployment.
- **Docs updated:** `CHANGELOG.md` `[Unreleased]`, `docs/USER_GUIDE.md`, `docs/FEATURE_REGISTRY.md`, `docs/DATABASE_SCHEMA.md`, `docs/CALCULATION_LOGIC.md`, `docs/CLOUD_SYNC.md`, `docs/SHARING.md`, `docs/ARCHITECTURE.md`, `docs/CODEBASE_INDEX.md`, `docs/DEVELOPMENT.md`, `docs/VERIFICATION.md`, `docs/FIREBASE_SETUP.md`, `docs/development/DECISION_LOG.md` (D-024), `docs/development/DOCUMENTATION_MAP.md`, this ledger.
- **Outstanding risks / notes:** No push, tag, release, rules deployment, app uninstall/data clear, or historical asset changes authorized or performed. Published baseline remains v5.14.0 / Room v14 / backup v8 / sync schema 1 / undeployed rules; working tree adds Room v15 / backup v9 / local rules validation only. Phone-hosted low-memory Gradle flags required. Connected v14→v15 migration, rules deployment and device UI verification remain pending.

### AGENT-20261231-REL-514 — Publish FleetPulse 5.14.0 history analytics release
- **Agent/session:** OpenCode session (phone-hosted, 2026-12-31, release v5.14.0; user explicitly authorized “Push, release with tag bump”)
- **Status:** Completed — release prep committed at `c3e2e1e`, `main` and annotated tag `v5.14.0` pushed, Android CI run `52889745554` and Release workflow run `52889754663` succeeded, published assets/manifest verified offline, and post-release docs recorded in follow-up commit
- **Started:** 2026-12-31 (UTC)
- **Branch:** `main` (baseline `a31477b` after Milestone 7 analytics commits `268d173` and `a31477b`, on top of published `v5.13.0` docs `c830630`)
- **Files in scope:** `app/build.gradle.kts`, `CHANGELOG.md`, `README.md`, `SECURITY.md`, `PRIVACY.md`, `docs/**` (`USER_GUIDE`, `FEATURE_REGISTRY`, `VERIFICATION`, `ARCHITECTURE`, `CALCULATION_LOGIC`, `CODEBASE_INDEX`, `DEVELOPMENT`, `DATABASE_SCHEMA`, `CLOUD_SYNC`, `SHARING`, `FIREBASE_SETUP`, `development/*`), `firestore-tests/README.md`, this ledger
- **Objective:** bump to 5.14.0 / versionCode 27, convert the Milestone 7 CHANGELOG section to dated 5.14.0, run version-bumped verification, update current-release docs, commit release prep on `main`, publish annotated tag `v5.14.0`, monitor Android CI + Release workflows, verify published APK/AAB/`SHA256SUMS`/`update-manifest.json` offline, and record post-release evidence while preserving all published historical tags/assets.
- **Depends on:** `AGENT-20261231-ANALYTICS-07`, published `v5.13.0`
- **Latest commit:** `c3e2e1e` — `docs(release): prepare FleetPulse 5.14.0` (tag `v5.14.0` → `c3e2e1e`; post-release docs in follow-up commit)
- **Tests/verification:** version-bumped tree verified 2026-12-31 by running the `scripts/verify.sh` Gradle tasks individually with `--no-daemon --max-workers=1` and reduced heap (`-Xmx1024m` tests, `-Xmx896m` lint/assemble): `:app:testDebugUnitTest` **541 tests / 53 files**, 0 failures/errors/skipped (`HistoryAnalyticsTest` 10, `BUILD SUCCESSFUL in 2m 6s`); `:app:lintDebug` **0 errors / 29 warnings** (`BUILD SUCCESSFUL in 2m 46s`); `:app:assembleDebug` debug APK **27,068,595 bytes** with badging `5.14.0` / versionCode 27 (`BUILD SUCCESSFUL in 1m 29s`). No device/Compose UI pass; no rules deployment.
- **Docs updated:** release prep in `c3e2e1e` (`app/build.gradle.kts`, `CHANGELOG.md`, `README.md`, `SECURITY.md`, `PRIVACY.md`, `docs/USER_GUIDE.md`, `docs/FEATURE_REGISTRY.md`, `docs/VERIFICATION.md`, `docs/ARCHITECTURE.md`, `docs/CALCULATION_LOGIC.md`, `docs/CODEBASE_INDEX.md`, `docs/DEVELOPMENT.md`, `docs/DATABASE_SCHEMA.md`, `docs/CLOUD_SYNC.md`, `docs/SHARING.md`, `docs/FIREBASE_SETUP.md`, `firestore-tests/README.md`, `docs/development/DECISION_LOG.md`, `docs/development/DOCUMENTATION_MAP.md`, and this ledger); post-release publication evidence added to `CHANGELOG.md`, `docs/VERIFICATION.md`, `docs/development/RELEASE_HISTORY.md`, `docs/FEATURE_REGISTRY.md`, `docs/development/DOCUMENTATION_MAP.md`, and this ledger in the follow-up docs commit.
- **Release evidence (2026-12-31):** annotated tag `v5.14.0` (tag object `2742f2564fa099c66ad0fefddec0a901a9bb249d`) → release commit `c3e2e1efb536a5e160055ff3c9c2817a6dc2749e`; Android CI run `52889745554` (push `main`, 02:54:04Z–02:58:12Z, ~4m 8s) and Release workflow run `52889754663` (push tag `v5.14.0`, 02:54:08Z–02:59:18Z, ~5m 10s) succeeded; published `2026-12-31T02:59:15Z`, non-draft/non-prerelease/`latest`. Assets: `FleetPulse-5.14.0-release.apk` 4,994,577 bytes SHA-256 `873e706e5cede191225a823a6ad3d790816691dd95eb54b1c057eff0817c4cc2`; `FleetPulse-5.14.0-release.aab` 10,042,236 bytes SHA-256 `ed19df365f4e44551b92d0c1ef9b93f88a631e62ca68c485336c553b45d0e996`; `SHA256SUMS` 283 bytes SHA-256 `9802f8faac273dba4ed37749a3cde7ba7b79e311a71782775c4ddeb279bd2416`; `update-manifest.json` 1,729 bytes SHA-256 `aca1224197505c1026f93501f434055bf1259914ec13ed4a99c56358c52dd139`. Downloaded all assets to `/tmp/opencode/release-5.14.0`; `sha256sum -c SHA256SUMS` passed; APK verifies with APK Signature Scheme v2 signer `CN=FleetPulse Release` (`SHA-256 eb501a2dd0bfba88f5266691fa652835bf8f2dd8507cb5ef3b49d478f52b9bb1`); `aapt2` confirmed `string/google_app_id`/`string/default_web_client_id` and badging `5.14.0`/27; manifest schema 1 with versionCode 27, matching APK size/SHA-256, official URLs, `publishedAt` `2026-12-31T02:59:00Z`, `mandatory` false, 1,200-character notes ending in `…`, and manifest hash in `SHA256SUMS`. Rules remain undeployed; release-signed APK not installed over the phone's different-key debug package (no uninstall/data clear).
- **Outstanding risks / notes:** no schema/backup/sync/rules changes in Milestone 7; no rules deployment, no app data clear/uninstall, no modification of historical tags/assets; M7 Compose/device UI pass and full device acceptance remain pending.

### AGENT-20261231-REL-513 — Publish FleetPulse 5.13.0 advanced cost release
- **Agent/session:** OpenCode session (phone-hosted, 2026-12-31, release v5.13.0; user explicitly authorized tests/UI pass then push and release with tag/version bump)
- **Status:** Completed — release prep committed at `86deeac`, `main` and annotated tag `v5.13.0` pushed, Android CI run `52870422601` and Release workflow run `52870427996` succeeded, published assets verified offline, and post-release docs recorded in follow-up commit
- **Started:** 2026-12-31 (UTC)
- **Branch:** `main` (baseline `eb57edc` local-only fix on top of `24a549d`/`origin/main`; Milestone 6 feature `2a8e1ce` and ledger `44806d7` are ancestors via `3529a6d`)
- **Files in scope:** `app/build.gradle.kts`, `CHANGELOG.md`, `README.md`, `SECURITY.md`, `PRIVACY.md`, `docs/**` (`VERIFICATION`, `ARCHITECTURE`, `CALCULATION_LOGIC`, `CLOUD_SYNC`, `CODEBASE_INDEX`, `DATABASE_SCHEMA`, `DEVELOPMENT`, `FEATURE_REGISTRY`, `FIREBASE_SETUP`, `SHARING`, `USER_GUIDE`, `development/*`), `firestore-tests/README.md`, this ledger
- **Objective:** finish Milestone 6 verification (JVM/lint/build, rules emulator, connected migration, targeted emulator UI pass), bump to 5.13.0 / versionCode 26, convert CHANGELOG Unreleased to dated 5.13.0, update current-release docs, commit/push `main`, publish annotated `v5.13.0`, monitor workflows, verify published assets/checksums/signature/Firebase resources/update manifest, and record honest post-release evidence while preserving all published historical tags/assets.
- **Depends on:** `AGENT-20261230-COST-06`, published `v5.12.0`
- **Latest commit:** `86deeac` — `docs(release): prepare FleetPulse 5.13.0` (tag `v5.13.0` → `86deeac`; post-release docs in follow-up commit)
- **Tests/verification:** version-bumped `./scripts/verify.sh` green on 2026-12-30 (`BUILD SUCCESSFUL in 8m 7s`): **531 JVM tests / 52 files**, 0 failures/errors/skipped, lint 0 errors / 29 warnings, debug APK 26,970,287 bytes with badging `5.13.0` / versionCode 26. Local Firestore rules emulator **26/26 passed** (not deployed; deployed baseline remains 2026-12-28 ruleset `1713642f-abcd-4504-a3c2-c5a199d4feb0`). Connected `MigrationTest` **9/9 passed** on `emulator-5554` (Android 17) including v12→v13 and v13→v14. Targeted emulator UI pass on pre-bump debug APK 27,024,358 bytes (same Milestone 6 code, sample dataset, no uninstall/data clear) verified Edit ownership/BaaS/petrol inputs, Dashboard/Analysis estimated savings cards, and Settings solar validation/persistence with no FATAL/ANR; screenshots under `.opencode/screenshots/`.
- **Docs updated:** release prep in `86deeac` (README, CHANGELOG, SECURITY, PRIVACY, `app/build.gradle.kts`, ARCHITECTURE, CALCULATION_LOGIC, CLOUD_SYNC, CODEBASE_INDEX, DATABASE_SCHEMA, DEVELOPMENT, FEATURE_REGISTRY, FIREBASE_SETUP, SHARING, USER_GUIDE, VERIFICATION, DECISION_LOG D-022, DOCUMENTATION_MAP, firestore-tests/README, ledger); post-release publication evidence added to CHANGELOG, VERIFICATION, RELEASE_HISTORY (5.13.0 row/artifacts), FEATURE_REGISTRY, DOCUMENTATION_MAP, and this ledger in the follow-up docs commit.
- **Release evidence (2026-12-31):** annotated tag `v5.13.0` (tag object `ed925ed7ab1609e97d249fbc04e4f9de7ef0d272`) → release commit `86deeac2589bbfd54ba5815102b3786bd075733a`; Android CI run `52870422601` (push `main`, 00:26:59Z–00:32:24Z, ~5m 25s) and Release workflow run `52870427996` (push tag `v5.13.0`, 00:27:01Z–00:33:30Z, ~6m 29s) succeeded; published `2026-12-31T00:33:26Z`, non-draft/non-prerelease/`latest`. Assets: `FleetPulse-5.13.0-release.apk` 4,961,805 bytes SHA-256 `4cbca4bc7bd3d18025f933c14769013c7c44ea8fd158f0544ed5a5ace4502fb8`; `FleetPulse-5.13.0-release.aab` 9,935,237 bytes SHA-256 `76ff54f4d3911cdac9b12e3e97855d8b9b5c7550fd191edcb6e7871b1d47061e`; `SHA256SUMS` 283 bytes SHA-256 `5e94d61b6296507336d3c1f92071143e3e39e9cdb9622389a47da56776bffbcc`; `update-manifest.json` 1,729 bytes SHA-256 `e062f066a8ae4c59856ca22241d9c98220774c79b4eec49dfb0209406a6fa1f0`. Downloaded all assets to `/tmp/opencode/release-5.13.0`; `sha256sum -c SHA256SUMS` passed; APK verifies with APK Signature Scheme v2 signer `CN=FleetPulse Release` (`SHA-256 eb501a2d…52b9bb1`); `aapt2` confirmed `string/google_app_id`/`string/default_web_client_id` and badging `5.13.0`/26; manifest schema 1 with versionCode 26, matching APK size/SHA-256, official URLs, `publishedAt` `2026-12-31T00:33:08Z`, `mandatory` false, 1,201-character notes (capped with `…`), and manifest hash in `SHA256SUMS`. Rules remain undeployed; release-signed APK not installed over the phone's different-key debug package (no uninstall/data clear).
- **Outstanding risks / notes:** rules were not deployed and remain local-only (deployed baseline is the 2026-12-28 ruleset); no uninstall or app-data clear was performed; published `v5.12.0` and older tags/assets remain untouched (immutable). Full device acceptance, signed-APK install over the phone's different-key debug package, and real in-app newer-release download/installer flows remain pending.

### AGENT-20261230-SOCIAL-01 — Add 1280×640 GitHub social preview image
- **Agent/session:** OpenCode session (phone-hosted, 2026-12-30, GitHub social preview)
- **Status:** Completed — image generated and committed locally at `f03b435`; not pushed, no GitHub settings changed
- **Started:** 2026-12-30 (UTC); completed 2026-12-30 (UTC)
- **Branch:** `main` (baseline `4eac85e`; asset commit `f03b435`)
- **Files in scope / changed:** new `docs/assets/social-preview.png`, this ledger
- **Objective:** create a 1280×640 PNG (under 1 MB) with the FleetPulse logo centered on a solid background with generous padding so GitHub and WhatsApp link previews render it cleanly; GitHub social preview upload remains a manual repository-settings action.
- **Depends on:** —
- **Latest commit:** `f03b435` — `docs(assets): add 1280x640 GitHub social preview image` (local commit only; this ledger close-out is a follow-up docs commit)
- **Tests/verification:** Generated from the exact geometry of `docs/assets/fleetpulse-logo.svg` at 4× supersampling with Pillow and downsampled to 1280×640. Verified PNG dimensions `1280×640`, file size 26,550 bytes (< 1 MB), solid `#0F172A` background, logo content bounding box `294×294` centered at `(493,173)–(786,466)`; inside the central 640×640 WhatsApp square crop the logo has 173–174 px padding on every side. Docs/asset-only change: no Kotlin, schema, Gradle, or test changes, so no device build required.
- **Docs updated:** `docs/assets/social-preview.png` (new), this ledger.
- **Outstanding risks / notes:** GitHub has no API/CLI setting for repository social preview; the user must upload `docs/assets/social-preview.png` manually under repository **Settings → Social preview → Edit → Upload an image…**. Commit `f03b435` is local only (not pushed) and existing uncommitted `SyncEntityMapper.kt` and `firestore.rules` changes belong to another task and were not touched.

### AGENT-20261230-GALLERY-01 — Make README screenshots open a swipeable gallery
- **Agent/session:** OpenCode session (phone-hosted, 2026-12-30, README screenshot gallery)
- **Status:** Completed — implemented, committed at `b687093`/`7e4136e`, pushed to `main`, GitHub Pages enabled, and live gallery verified
- **Started:** 2026-12-30 (UTC); completed 2026-12-30 (UTC)
- **Branch:** `main` (baseline `3529a6d`; feature commit `b687093`; ledger close-out `7e4136e`; pushed to `origin/main`)
- **Files in scope / changed:** new `docs/screenshots.html`, new `.github/workflows/pages.yml`, `README.md`, `CHANGELOG.md`, `docs/VERIFICATION.md`, `docs/development/DOCUMENTATION_MAP.md`, this ledger
- **Objective:** make every screenshot link in `README.md` open a self-contained swipeable gallery (touch swipe, prev/next buttons, keyboard arrows, thumbnails, deep-link per screenshot) served via GitHub Pages instead of the single-image blob/raw view, without changing the screenshot PNGs or app code.
- **Depends on:** — (follows `AGENT-20261230-README-01`)
- **Latest commit:** `b687093` — `docs(readme): open screenshots in swipeable gallery`; `7e4136e` — `docs(ledger): close out AGENT-20261230-GALLERY-01 screenshot gallery`; pushed `main` `6161906..7e4136e` after user authorized push + Pages enablement (this ledger evidence update is a follow-up docs commit).
- **Tests/verification:** Docs/static-only change (no Gradle build required). Extracted inline gallery JavaScript passed `node --check`; a Node DOM stub exercised initial render, next/prev, pointer-swipe left/right, thumbnail jump, wrap-around and hash updates; HTML tag-stack parse clean; all 16 gallery ids/files match `docs/screenshots/` and all 16 README gallery hashes/image sources match; `git diff --check` clean; Pages action SHAs resolved via GitHub API (`configure-pages` v5 `983d7736…`, `upload-pages-artifact` v3 `56afc609…`, `deploy-pages` v4 `d6db9016…`). Live deployment: enabled GitHub Pages via API (`build_type: workflow`, `https_enforced: true`), re-ran workflow run `52769885908` which succeeded in 15s, and verified `https://tejasmachchhar.github.io/FleetPulse/screenshots.html` returns HTTP 200 with gallery HTML and sample screenshot PNGs (`01-dashboard`, `08-trip-estimate`, `16-verification`) return HTTP 200; raw `main` README contains all 16 gallery deep links. No live visual browser QA in this environment.
- **Docs updated:** `README.md` (16 screenshot `href`s deep-link to the Pages gallery, PNG `src`s unchanged, swipe hint), `CHANGELOG.md` (`[Unreleased]` Changed bullet), `docs/VERIFICATION.md` (gallery/deep-link/provenance notes), `docs/development/DOCUMENTATION_MAP.md` (gallery source row + audit bullet), this ledger.
- **Outstanding risks / notes:** GitHub Pages is now enabled with the Actions workflow build type and serves the `docs/` folder; future pushes touching `docs/screenshots.html`, `docs/screenshots/**`, or `.github/workflows/pages.yml` redeploy it automatically. Keep gallery ids/captions in sync if screenshot filenames change. Existing uncommitted `SyncEntityMapper.kt` and `firestore.rules` changes are another task's work and were not touched.

### AGENT-20261230-COST-06 — Milestone 6: advanced cost calculations (BaaS, petrol comparison, savings, solar)
- **Agent/session:** OpenCode session (phone-hosted, 2026-12-30, Milestone 6 advanced cost calculations)
- **Status:** Completed — implemented and committed at `2a8e1ce`; verification completed 2026-12-30/31 and shipped in published `v5.13.0` (`AGENT-20261231-REL-513`)
- **Started:** 2026-12-30 (UTC); implementation, verification, docs and local commit completed 2026-12-30 (UTC)
- **Branch:** `main` (baseline `501174e` after published v5.12.0)
- **Files in scope / changed:** new `app/src/main/java/com/fleetpulse/app/domain/OwnershipCost.kt`, new `ui/components/OwnershipForm.kt`; `domain/CalcEngine.kt`; `data/db/Entities.kt`, `FleetDatabase.kt`, `FleetPulseApp.kt`, new `app/schemas/com.fleetpulse.app.data.db.FleetDatabase/14.json`; `data/backup/BackupManager.kt`; `data/sync/SyncEntityMapper.kt`; `ui/screens/VehicleSetupWizard.kt`, `VehiclesScreen.kt`, `SettingsScreen.kt`, `DashboardScreen.kt`, `DashboardInsights.kt`, `AnalysisScreen.kt`; `firestore.rules`, `firestore-tests/rules.test.js`; `app/src/androidTest/java/com/fleetpulse/app/data/db/MigrationTest.kt`; new `app/src/test/java/com/fleetpulse/app/domain/OwnershipCostTest.kt` plus `BackupManagerTest.kt`/`SyncEntityMapperTest.kt`; docs `CHANGELOG.md`, `docs/CALCULATION_LOGIC.md`, `DATABASE_SCHEMA.md`, `CLOUD_SYNC.md`, `FEATURE_REGISTRY.md`, `USER_GUIDE.md`, `VERIFICATION.md`, `ARCHITECTURE.md`, `CODEBASE_INDEX.md`, `DEVELOPMENT.md`, `FIREBASE_SETUP.md`, `SHARING.md`, `firestore-tests/README.md`, `development/DECISION_LOG.md` (D-022), `development/DOCUMENTATION_MAP.md`, this ledger
- **Objective:** implement Milestone 6: conventional/BaaS/subscription EV ownership cost inputs and BEP/TCO integration (excluding rented battery purchase, including deposit/subscription/recurring costs, replacement responsibility and ownership period), editable petrol comparison assumptions and estimated savings dashboard (separating recorded expenses from assumptions, preserving existing BEP), and optional rooftop solar charging assumptions applied only to clearly labelled estimates without rewriting historical records; additive schema v14/backup/sync/rules updates; preserve existing conventional calculations and published history.
- **Depends on:** `AGENT-20261229-RANGE-05`, published `v5.12.0` baseline
- **Latest commit:** `2a8e1ce` — `feat(cost): add Milestone 6 advanced cost calculations` (local commit only, not pushed); this ledger close-out is a follow-up docs commit
- **Tests/verification:** `./gradlew testDebugUnitTest` passed on the working tree (2026-12-30): **531 tests across 52 files**, 0 failures/errors/skipped (`OwnershipCostTest` 19, `BackupManagerTest` 22, `SyncEntityMapperTest` 7; adds 21 tests/1 file over v5.12.0's 510/51). `./gradlew lintDebug assembleDebug` passed: lint **0 errors / 29 warnings**; debug APK 27,024,358 bytes, version unchanged 5.12.0 / versionCode 25. `./gradlew compileDebugAndroidTestKotlin` passed: 9 instrumented `MigrationTest` cases compiled including v13→v14. `git diff --check` clean. **Not run:** connected `MigrationTest` v13→v14 (earlier 7/7 last passed on `emulator-5554` 2026-12-28; v12→v13 and v13→v14 not run), updated Firestore rules emulator cases (suite now 26 tests; last run 25/25 on 2026-12-28; rules not deployed), and device/Compose pass for the ownership/petrol form, Dashboard/Analysis savings cards and Settings solar validation (phone debug package 5.10.0/23 has a key mismatch with release builds; no uninstall/data clear permitted). Published `v5.12.0` and all historical tags/assets untouched; no version bump, tag, push, release or rules deployment.
- **Docs updated:** `CHANGELOG.md` (`[Unreleased]`), `docs/CALCULATION_LOGIC.md`, `docs/DATABASE_SCHEMA.md`, `docs/CLOUD_SYNC.md`, `docs/FEATURE_REGISTRY.md`, `docs/USER_GUIDE.md`, `docs/VERIFICATION.md`, `docs/ARCHITECTURE.md`, `docs/CODEBASE_INDEX.md`, `docs/DEVELOPMENT.md`, `docs/FIREBASE_SETUP.md`, `docs/SHARING.md`, `firestore-tests/README.md`, `docs/development/DECISION_LOG.md` (D-022), `docs/development/DOCUMENTATION_MAP.md`, this ledger.
- **Outstanding risks / notes:** Milestone 5 quick audit gaps remain documented (connected v12→v13 `MigrationTest` not run, updated Firestore reserve rules emulator cases not run/deployed, device/Compose reserve UI pass pending, phone debug package key mismatch without uninstall/data clear). Milestone 6 inherits the same device/rules/migration gates; Room schema is v14 in the working tree while published v5.12.0 remains v13; backup format stays v8 and sync payload schema stays 1 with optional fields. Rules updates are local-only and not deployed.
- **Follow-up (2026-12-31):** connected `MigrationTest` **9/9 passed** on `emulator-5554` (Android 17) including v12→v13 and v13→v14; local Firestore rules emulator **26/26 passed** (not deployed); targeted emulator UI pass verified ownership/BaaS/petrol form, Dashboard/Analysis estimated savings cards, and Settings solar validation/persistence with no FATAL/ANR; Firestore rules budget fix committed at `eb57edc`; release prepared under `AGENT-20261231-REL-513` at 5.13.0 / versionCode 26.

### AGENT-20261229-RANGE-05 — Milestone 5: range and charging recommendations
- **Agent/session:** OpenCode session (phone-hosted, 2026-12-29, Milestone 5 range/recommendations)
- **Status:** Completed — implemented, verified, and committed locally at `94edf91`; working tree feature commit `94edf91f70f87cf17652fc273a54e72bbec1aaff`; no push/release authorized
- **Started:** 2026-12-29 (UTC); implementation and local verification completed 2026-12-29 (UTC)
- **Branch:** `main` (baseline `3f3c96a` docs follow-up after published v5.11.0)
- **Files in scope / changed:** new `app/src/main/java/com/fleetpulse/app/domain/RangeRecommendation.kt` and `app/src/test/java/com/fleetpulse/app/domain/RangeRecommendationTest.kt`; `domain/NextEventPrediction.kt`, `CalcEngine.kt`, `TripEstimator.kt`; `data/db/Entities.kt`, `FleetDatabase.kt`, `FleetPulseApp.kt`, new `app/schemas/com.fleetpulse.app.data.db.FleetDatabase/13.json`; `data/backup/BackupManager.kt`, `data/sync/SyncEntityMapper.kt`; `ui/screens/SettingsScreen.kt`, `DashboardInsights.kt`, `DashboardPresentation.kt`, `DashboardScreen.kt`, `AnalysisScreen.kt`, `TripPlanScreen.kt`; `firestore.rules`, `firestore-tests/rules.test.js`; `app/src/androidTest/java/com/fleetpulse/app/data/db/MigrationTest.kt`; `BackupManagerTest.kt`, `SyncEntityMapperTest.kt`; docs `CHANGELOG.md`, `PRIVACY.md`, `ARCHITECTURE.md`, `CALCULATION_LOGIC.md`, `CLOUD_SYNC.md`, `CODEBASE_INDEX.md`, `DATABASE_SCHEMA.md`, `DEVELOPMENT.md`, `FEATURE_REGISTRY.md`, `FIREBASE_SETUP.md`, `SHARING.md`, `USER_GUIDE.md`, `VERIFICATION.md`, `firestore-tests/README.md`, `development/DOCUMENTATION_MAP.md`, `development/DECISION_LOG.md` (D-021), this ledger
- **Objective:** implement Milestone 5 configurable reserve percentage (default 15%, validated 0–50%), consistent estimated remaining range / reserved range / usable range / recommended charge-or-refuel odometer calculations across Dashboard, Trip estimator, Charging/refuel recommendations and Vehicle analytics, honoring reliable battery health, recent efficiency and calibration data without inventing estimates or double-subtracting reserve; preserve v5.11.0 history and published tags/assets.
- **Depends on:** `AGENT-20261229-REL-511` (v5.11.0 baseline)
- **Latest commit:** `94edf91f70f87cf17652fc273a54e72bbec1aaff` (`94edf91` — `feat(range): add Milestone 5 range and reserve recommendations`; local commit only, not pushed); this ledger close-out is a follow-up docs commit
- **Tests/verification:** `./scripts/verify.sh` green on the final tree (2026-12-29): `BUILD SUCCESSFUL in 5m 26s`; **510 JVM tests across 51 files**, 0 failures/errors/skipped; debug lint **0 errors / 29 warnings**; debug APK built (27,007,912 bytes, version unchanged 5.11.0/24). Targeted suites passing: new `RangeRecommendationTest` 11 (reserve math/default/clamp, unavailable data, EV health/recent efficiency, calibrated voltage, ICE partial refill, no double subtraction, cross-module consistency, reserve-aware TripEstimator), `BackupManagerTest` 21 (reserve default/round-trip), `SyncEntityMapperTest` 6 (reserve encode/decode/legacy/invalid fallback), plus existing engine/UI-model suites (510 total). `git diff --check` clean; changed-docs relative Markdown links checked 0 broken. **Not run:** connected `MigrationTest` v12→v13 (compiled as 8 total tests; earlier 7 last passed 2026-12-28), updated `firestore-tests` emulator cases (rules not deployed), and device/Compose UI pass (on-phone debug 5.10.0/23 signature differs from release v5.11.0; no uninstall/data clear performed).
- **Docs updated:** `CHANGELOG.md` (`[Unreleased]` range/reserve features, schema/backup/rules, verification), `CALCULATION_LOGIC.md` (shared model/formulas, EV health once + SoC provenance, ICE, unavailable states, reserve-aware next event + trip estimate), `USER_GUIDE.md` (reserve setting, dashboard/analytics range card, trip reserve/health, backup field), `FEATURE_REGISTRY.md` (unreleased summary, new feature/schema/rules/trip/analysis rows, counts/gaps), `DATABASE_SCHEMA.md` (schema v13, `reservePercent`, `MIGRATION_12_13`, test status), `CLOUD_SYNC.md` (backup v8 optional field, schema v13/rules local-only), `SHARING.md` (private settings reserve sync/rules, local-only update status), `ARCHITECTURE.md` (RangeRecommendation, schema v13/backup v8, counts/tests/migrations/rules), `CODEBASE_INDEX.md` (new module, schema v13, test inventory 510/51), `DEVELOPMENT.md` (layout/storage/test counts/migrations, local rules note), `VERIFICATION.md` (unreleased M5 scope/status, exact verify evidence, inventory 510/51, migration/rules/device limits), `FIREBASE_SETUP.md` (unreleased rules local vs deployed, verification pointer), `PRIVACY.md` (reserve setting), `firestore-tests/README.md` (local reserve validation not run/deployed), `development/DOCUMENTATION_MAP.md` (M5 summary/config sync), `development/DECISION_LOG.md` (D-021), this ledger.
- **Outstanding risks / notes:** Room schema v13 adds additive `app_settings.reservePercent` and `13.json`; existing settings/history are preserved by `MIGRATION_12_13`; backup format stays v8 and sync payload schema stays 1 with optional reserve field defaulting to 15%; local `firestore.rules` adds `settings.reservePercent` validation but is **not deployed** and updated emulator tests were not run. Distance-based reserve, vehicle reference additions and Milestone 10 web remain deferred. No version bump, release tag, push, published artifact, or historical tag/asset was touched; published v5.11.0 and older remain immutable. Compose/device UI flows and real newer-release update flows remain pending; no uninstall/data clear.

### AGENT-20261229-REL-511 — Publish FleetPulse 5.11.0 UI/usability + in-app update minor release
- **Agent/session:** OpenCode session (phone-hosted, 2026-12-29, release v5.11.0; user explicitly authorized commit, push, and release)
- **Status:** Completed — release prep committed at `4128524`, annotated tag `v5.11.0` pushed and published; Android CI and Release workflows succeeded; signed assets/checksums/v2 signature/Firebase resources/update manifest verified offline; post-release docs updated
- **Started:** 2026-12-29 (UTC); completed 2026-12-29 (UTC)
- **Branch:** `main` (baseline `d92f127` v5.10.0; fast-forward merged feature commit `b1a5f91`; release commit `4128524`)
- **Files in scope:** `app/build.gradle.kts`, `CHANGELOG.md`, `README.md`, `PRIVACY.md`, `SECURITY.md`, `docs/**` (`ARCHITECTURE`, `CALCULATION_LOGIC`, `CLOUD_SYNC`, `CODEBASE_INDEX`, `DATABASE_SCHEMA`, `DEVELOPMENT`, `FEATURE_REGISTRY`, `FIREBASE_SETUP`, `RELEASE_PROCESS`, `SHARING`, `USER_GUIDE`, `VERIFICATION`, `development/*`), this ledger
- **Objective:** bump to 5.11.0 / versionCode 24, convert unreleased Milestone 3 + 4 docs to the dated release, run full version-bumped verification, commit release prep, push `main`, publish annotated tag `v5.11.0`, monitor Android CI + Release workflows, verify signed assets/checksums/update manifest/Firebase resources, and record honest post-release evidence.
- **Depends on:** `AGENT-20261228-UI-03`, `AGENT-20261229-UPDATE-04`, `AGENT-20261228-REL-510` (v5.10.0 baseline)
- **Latest commit:** `4128524fbc24c7457302ff8c7a416def0f73492b` (`4128524` — `chore(release): version 5.11.0`; annotated tag `v5.11.0` tag object `9454577b949e5c87e282377a40a68ba271a1aa91`); post-release docs follow-up records this ledger update.
- **Tests/verification:** `./scripts/verify.sh` green on the version-bumped v5.11.0 tree (2026-12-29): `BUILD SUCCESSFUL in 4m`; **498 JVM tests across 50 files**, 0 failures/errors/skipped; debug lint 0 errors / 29 warnings; debug APK 26,871,987 bytes with badging `5.11.0` / versionCode `24`. GitHub: tag `v5.11.0` → release commit `4128524`; Android CI run `52447002566` (push `main`, ~3m 23s) success; Release run `52447002349` (push tag `v5.11.0`, 04:13:24Z–04:21:15Z, ~7m 51s) success; publication `2026-12-29T04:21:12Z`, non-draft/non-prerelease/`latest`; release body matches CHANGELOG 5.11.0 and records commit `4128524fbc24c7457302ff8c7a416def0f73492b`. Downloaded assets to `/tmp/opencode/release-511`: APK 4,929,037 bytes SHA-256 `5607df84b711c5e707b0e4266038b59a2fa235d16adc5483f0e7470f763f43e1`, AAB 9,839,117 bytes SHA-256 `938bb8dd0e7ed7e0a8ae872294d9f7a79478027459262ec57985b21eb0894d3e`, `SHA256SUMS` 283 bytes SHA-256 `46e3526f6a2d73cdf51aa01173f82187c8398de7cd5e3fc67bf3d6a3335ec8d0`, `update-manifest.json` 1,728 bytes SHA-256 `8078ded2ca21e794295f95e86b10bc90977199de3ecad23778187a87457f2916`; `sha256sum -c SHA256SUMS` passed for APK/AAB/manifest. APK v2 signature `CN=FleetPulse Release` SHA-256 `eb501a2dd0bfba88f5266691fa652835bf8f2dd8507cb5ef3b49d478f52b9bb1`, badging `5.11.0` / versionCode `24`, `google_app_id` and `default_web_client_id` present. First published manifest: schema 1, package `com.fleetpulse.app`, versionName `5.11.0`, versionCode `24`, official APK/release URLs, APK size 4,929,037 and SHA-256 matching the published APK, `publishedAt` `2026-12-29T04:21:08Z`, `mandatory` false, `releaseNotes` 1,201 chars (1,200-char truncated CHANGELOG excerpt plus `…`), hash appended to `SHA256SUMS`. `git diff --check` clean; docs links checked after follow-up edit. The release-signed APK was not installed over the POCO F5's fresh debug 5.10.0/23 package (different key; no uninstall/data clear).
- **Docs updated:** release prep updates across CHANGELOG, README, SECURITY, USER_GUIDE, FEATURE_REGISTRY, VERIFICATION, DEVELOPMENT, CODEBASE_INDEX, ARCHITECTURE, CALCULATION_LOGIC, CLOUD_SYNC, SHARING, DATABASE_SCHEMA, FIREBASE_SETUP, RELEASE_PROCESS, DECISION_LOG, DOCUMENTATION_MAP, and this ledger; post-release publication evidence added to RELEASE_HISTORY (5.11.0 row and artifact/verification bullets), VERIFICATION (current stable release check, run/asset/manifest evidence, workflow/checklist rows, remaining gates), README, CHANGELOG, FEATURE_REGISTRY, FIREBASE_SETUP, DOCUMENTATION_MAP, and this ledger.
- **Outstanding risks / notes:** Published `v5.10.0` and all historical tags/assets remain untouched; `v5.11.0` tags/assets are now immutable as well. No uninstall/data clearing; the POCO F5 has a fresh debug 5.10.0/23 package with a different key, so the release-signed 5.11.0 APK cannot update over it without uninstall/data clear. Real in-app update download/installer still needs a future newer manifest-backed release than the installed compatible build; `v5.11.0` published the first `update-manifest.json` for future updates. `v5.10.0` and earlier releases remain release-page-only. Signing and Firebase secrets exist in GitHub Actions; never print secrets.

### AGENT-20261229-UPDATE-04 — Milestone 4: in-app update system
- **Agent/session:** OpenCode session (phone-hosted, 2026-12-29, Milestone 4 update system)
- **Status:** Completed — implemented manifest-driven update checks, scheduled worker, Home update chip/dismissal, resumable verified APK download (SHA-256/package/version/minSdk/signer), and Android system-installer hand-off without schema/backup/sync changes; committed in `b1a5f91` and fast-forward merged into `main` for v5.11.0 release (`AGENT-20261229-REL-511`)
- **Started:** 2026-12-29 (UTC); completed 2026-12-29 (UTC)
- **Branch:** `agent/20261228-ui-03` (stacked on Milestone 3; fast-forward merged into `main` at `b1a5f91`; baseline `d92f127` v5.10.0)
- **Files in scope / changed:** `app/src/main/java/com/fleetpulse/app/data/update/**` (`AppUpdate.kt`, `AppUpdateRepository.kt`, new `UpdateManifestParser.kt`, `UpdateDownload.kt`, `UrlConnectionUpdateDownloadClient.kt`, `UpdateCheckWorker.kt`, `AndroidUpdatePlatform.kt`, `UpdatePresentation.kt`), `data/prefs/AppPreferences.kt` (`dismissedUpdateKey`), `FleetPulseApp.kt` (schedule update worker), `MainActivity.kt` (`ON_RESUME` check + chip/About wiring), `ui/MainViewModel.kt` (check/resume/dismiss/download/install actions), `ui/screens/DashboardScreen.kt` (Home chip), `ui/screens/AboutScreen.kt` (update controls/details), new `ui/components/UpdateComponents.kt`, `AndroidManifest.xml` (`REQUEST_INSTALL_PACKAGES`, installer `<queries>`), `res/xml/file_paths.xml` (`updates/`), `.github/workflows/release.yml` (versionCode validation, optional `mandatory`, manifest generation/checksum/publication), tests `app/src/test/java/com/fleetpulse/app/data/update/**` (new `UpdateManifestParserTest.kt`, `AppUpdateManifestRepositoryTest.kt`, `UpdateApkDownloaderTest.kt`; expanded `UpdateMetadataParserTest.kt`), docs, and this ledger. `support/SupportConfig.kt` was inspected but needed no change.
- **Objective:** implement the Part 8 Milestone 4 update system (release manifest, version-code aware checks, periodic WorkManager check plus throttled startup/resume check, compatible-update Home chip with dismissal/mandatory handling, resumable app-private APK download with progress/retry, SHA-256/package/version/minSdk/signer verification, automatic system installer hand-off and unknown-sources permission handling, release workflow manifest publication) while preserving v5.10.0 history, Room v12, backup v8, Firestore rules and all Milestone 3 work.
- **Depends on:** `AGENT-20261228-UI-03` (stacked working tree), `AGENT-20261228-REL-510` (v5.10.0 baseline)
- **Latest commit:** `b1a5f91` — `feat: add milestone 3 UI polish and manifest-driven update system` (feature commit; release prep tracked under `AGENT-20261229-REL-511`)
- **Tests/verification:** `./scripts/verify.sh` green on the Milestone 3 + 4 feature tree (2026-12-29, before the v5.11.0 version bump): **498 JVM tests across 50 files**, 0 failures/errors/skipped; `:app:lintDebug` **0 errors / 29 warnings**; `:app:assembleDebug` green (debug APK 28,194,748 bytes). Targeted update suites: `UpdateManifestParserTest` 12, `AppUpdateManifestRepositoryTest` 8, `UpdateApkDownloaderTest` 19, `UpdateMetadataParserTest` 14, `AppUpdateRepositoryTest` 12, `AppVersionTest` 7. Cross-checked `app/build/test-results/testDebugUnitTest/TEST-*.xml` (50 files / 498 tests / 0 failures / 0 errors / 0 skipped), lint report (0 errors, 29 warnings), and debug APK bytes. Release manifest generation was simulated in a temporary directory using `scripts/release-notes.sh` and the workflow Python snippet: valid schema-v1 JSON and changelog notes within the 1,200-char cap (no workflow run/tag published). Phone-hosted POCO F5 (`127.0.0.1:5555`, Android 17) debug smoke on 2026-12-29: fresh debug `install -r` succeeded (no prior `com.fleetpulse.app` package installed; no uninstall/data clear), launch and onboarding completed, Home empty state with no update chip, **More → About FleetPulse** showed `You're up to date (5.10.0).`, manual **Check for updates** succeeded with the same state, the unique `fleetpulse-update-check` periodic WorkManager job was observed scheduled, and logcat showed no FATAL/ANR; screenshots saved only under gitignored `.opencode/screenshots/` (`m4-home.png`, `m4-about.png`, `m4-about-update.png`), then focus returned to OpenCode Mobile. Documentation validation: relative Markdown links across changed docs (278 checked, 0 broken); `git diff --check` clean; no app source edited after the green verify. **Not exercised end-to-end:** a newer manifest-backed release chip, real resumable APK download/progress/verification against a newer signed APK, unknown-sources settings flow, automatic Android installer opening/confirmation, mandatory/dismissed chip states, and a release workflow run publishing a manifest.
- **Docs updated:** `CHANGELOG.md` (Milestone 4 section later dated as 5.11.0 + verification/limitations), `README.md` (network/update wording, M3+M4 status, 498/50), `PRIVACY.md` (effective date, manifest checks, explicit verified download/installer hand-off, app-private updates storage/cleanup, `REQUEST_INSTALL_PACKAGES`/installer `<queries>`), `SECURITY.md` (supported versions, update trust model/fail-closed verification, manifest generation/checksum/verification), `docs/USER_GUIDE.md` (update flow, chip/download/resume/verification/installer, FAQ, unreleased note), `docs/FEATURE_REGISTRY.md` (Unreleased M4 summary, manifest/check/chip/download/installer/release-workflow rows, counts 498/50, gaps), `docs/VERIFICATION.md` (M4 evidence, inventory, level tables, manifest/workflow row, POCO F5 smoke, checklist, limitations), `docs/DEVELOPMENT.md` (layout/data/update layer, network/update rules, permissions/WorkManager, test areas, 498/50), `docs/CODEBASE_INDEX.md` (update components/files/symbols/test index, totals, hotspots), `docs/ARCHITECTURE.md` (network/permissions, app update flow, platform/FileProvider, startup, threading, testing boundaries, non-goals, counts), `docs/RELEASE_PROCESS.md` (positive `versionCode`, manifest schema/generation/checksum/publication, `mandatory` dispatch policy, legacy fallback, checklists/troubleshooting), `docs/DATABASE_SCHEMA.md` (INTERNET/REQUEST_INSTALL_PACKAGES note), `docs/development/DOCUMENTATION_MAP.md` (M4 audit summary + update trigger row), `docs/development/DECISION_LOG.md` (D-002 amendment + D-020), and this ledger.
- **Outstanding risks / notes:** No Room schema (remains v12), backup format (remains v8), Firestore rules/indexes, calculation formulas, sync semantics, published `v5.10.0` tag/commit/assets or historical tags/assets were changed. Feature commit `b1a5f91` was merged into `main`; tag `v5.11.0` and release publication are tracked under `AGENT-20261229-REL-511`. v5.10.0 and earlier releases lack `update-manifest.json` and intentionally stay release-page-only. v5.11.0 publishes the first manifest; real newer-release download/installer/unknown-sources/mandatory/dismissed device flows remain pending until a release newer than the installed build exists. Never uninstall or clear app data; no uninstall/data clear was performed. `AndroidApkInspector`/`UpdateInstallLauncher` have no instrumented tests; WorkManager scheduling was observed only on the POCO F5 smoke. Do not edit published release assets to add manifests.

### AGENT-20261228-UI-03 — Milestone 3: existing UI and usability
- **Agent/session:** OpenCode session (phone-hosted, 2026-12-28, Milestone 3 UI/usability; user requested next milestone)
- **Status:** Completed — implemented UI/usability polish without schema, backup, sync-rule, or calculation changes; committed in `b1a5f91` and fast-forward merged into `main` for v5.11.0 release (`AGENT-20261229-REL-511`)
- **Started:** 2026-12-28 (UTC); completed 2026-12-29 (UTC)
- **Branch:** `agent/20261228-ui-03` (branched from `main` `d92f127` v5.10.0; fast-forward merged into `main` at `b1a5f91`)
- **Files in scope / changed:** UI/components `Common.kt`, `Tooltips.kt` (new), `Charts.kt`, `FeedbackComponents.kt`, `MainActivity.kt`, `Theme.kt`, screens `AboutScreen`, `AccountScreen`, `AiVehicleSetupScreen`, `AnalysisScreen`, `BugReportScreen`, `CalibrationScreen`, `DashboardInsights`, `DashboardScreen`, `DataManagementScreen`, `EmailFeedbackScreen`, `FeatureRequestScreen`, `FeedbackHubScreen`, `GeneralFeedbackScreen`, `MaintenanceScreen`, `MoreScreen`, `QuickEntryDial`, `QuickEntryScreen`, `SettingsScreen`, `SharingDialogs`, `SupportFleetPulseScreen`, `TripPlanScreen`, `UsageImportDialog`, `UsageLogScreen`, `VehicleReferenceDialogs`, `VehicleSetupWizard`, `VehiclesScreen`, `VerificationScreen`; resources `app/src/main/res/values-night/themes.xml` + `colors.xml` (new); tests `WizardStepNavigationTest.kt` (+2), `TripVehicleChipsTest.kt` (new, 4), `ThemeStatusColorsTest.kt` (new, 2); docs `CHANGELOG.md`, `README.md`, `docs/VERIFICATION.md`, `docs/FEATURE_REGISTRY.md`, `docs/USER_GUIDE.md`, `docs/DEVELOPMENT.md`, `docs/CODEBASE_INDEX.md`, `docs/development/DOCUMENTATION_MAP.md`, this ledger. `ARCHITECTURE.md`/`DECISION_LOG.md` needed no update (no layer or data-semantics change).
- **Objective:** implement the Part 8 Milestone 3 UI/usability scope (shared scrollable dialogs with fixed footers, non-truncating horizontally scrollable wizard selection bar, specifications-screen bottom inset/content-padding fix, trip vehicle-chip overflow cue + selected-chip bring-into-view, theme-aware tonal status colours/capsules, and native long-press tooltips on unfamiliar info terms) while preserving all existing behavior and compatibility.
- **Depends on:** `AGENT-20261228-REL-510` (v5.10.0 baseline), `AGENT-20261227-BEP-02`
- **Latest commit:** `b1a5f91` — `feat: add milestone 3 UI polish and manifest-driven update system` (feature commit; release prep tracked under `AGENT-20261229-REL-511`)
- **Tests/verification:** `./gradlew :app:testDebugUnitTest` passed with **456 tests across 47 files**, 0 failures/errors/skipped; `:app:lintDebug` **0 errors / 29 warnings**; `:app:assembleDebug` green (debug APK 28,184,704 bytes, 2026-12-28 06:04 UTC); `./scripts/verify.sh` green (`BUILD SUCCESSFUL in 46s`, 1 executed / 56 up-to-date); targeted tests `WizardStepNavigationTest`, `TripVehicleChipsTest`, `ThemeStatusColorsTest` passed; `git diff --check` clean. No instrumented/Compose UI tests exist for these flows.
- **Docs updated:** 2026-12-29 — CHANGELOG (Milestone 3 scope later dated as 5.11.0), README release-status note, FEATURE_REGISTRY (scope + wizard/specs/trip/theme rows), VERIFICATION (evidence, test inventory, pending device checklist), USER_GUIDE (setup reference bar, specs scroll, trip chips, theme/dialog/tooltips), DEVELOPMENT (layout/style/test counts), CODEBASE_INDEX (components, test index, total 456/47), DOCUMENTATION_MAP, and this ledger.
- **Outstanding risks / notes:** No Room schema, backup format, Firestore rules/indexes, calculation formulas, sync semantics, published `v5.10.0` tag/commit/assets, or historical tags/assets changed. Device install on the pre-fresh-install phone was blocked by the on-phone 5.9.0/22 debug signer mismatch (`06c58c7b…` vs local debug `dcdaa8c1…`); later fresh debug smoke in `AGENT-20261229-UPDATE-04` had no prior package and did not uninstall or clear data. UI layout/theme/tooltip/chip flows remain device/manual pending; rerun `./scripts/verify.sh` after any further edit (docs-only edits since last green verify do not affect build).

### AGENT-20261228-REL-510 — Publish FleetPulse 5.10.0 actual-use payback minor release
- **Agent/session:** OpenCode session (phone-hosted, 2026-12-28, release v5.10.0; user explicitly authorized push, merge, and release with tag)
- **Status:** Completed — BEP branch fast-forward merged into `main` at `23d0d3f`; release prep committed at `8d91534`; annotated tag `v5.10.0` pushed and published; signed assets/checksums/signature/Firebase resources verified offline; post-release docs updated
- **Started:** 2026-12-28 (UTC)
- **Branch:** `main` (baseline `ed545f1` v5.9.0; merged `agent/20261227-bep-02` commits `0824455`/`4cb4e30`/`4b42636`/`23d0d3f`; release commit `8d91534`)
- **Files in scope:** `app/build.gradle.kts`, `CHANGELOG.md`, `README.md`, `docs/VERIFICATION.md`, `docs/FEATURE_REGISTRY.md`, `docs/USER_GUIDE.md`, `docs/CALCULATION_LOGIC.md`, `docs/DATABASE_SCHEMA.md`, `docs/DEVELOPMENT.md`, `docs/CODEBASE_INDEX.md`, `docs/ARCHITECTURE.md`, `docs/CLOUD_SYNC.md`, `docs/SHARING.md`, `docs/FIREBASE_SETUP.md`, `docs/development/RELEASE_HISTORY.md`, `docs/development/DOCUMENTATION_MAP.md`, `docs/development/DECISION_LOG.md`, `docs/development/AGENT_TASK_LEDGER.md`
- **Objective:** integrate the rebased BEP actual-use payback feature, bump to 5.10.0 / versionCode 23, run release verification, commit release prep, push `main`, publish annotated tag `v5.10.0`, verify workflow runs and GitHub Release assets/checksums/signature/Firebase resources, and record honest post-release/device evidence.
- **Depends on:** `AGENT-20261227-BEP-02`, `AGENT-20261228-REL-590` (v5.9.0 baseline)
- **Latest commit:** `8d915341d42ca7dfc6cda3c3ca9753be120b08b1` (`8d91534` — `chore(release): version 5.10.0`; annotated tag `v5.10.0` tag object `1d9aa968bb7ae5ed49aa93428f57a19b36a94fc0`); post-release docs follow-up commit records this ledger update.
- **Tests/verification:** Rebased branch: 448 JVM tests / 45 files, `./scripts/verify.sh` green, lint 0 errors / 29 warnings; local debug `install -r` failed against on-phone 5.9.0/22 debug-signed with a different debug key (`CN=Android Debug` SHA-256 `06c58c7b…b32d065` vs local debug `dcdaa8c1…f6578a3`) with `INSTALL_FAILED_UPDATE_INCOMPATIBLE`. Version-bumped `main` release tree (2026-12-28): `./scripts/verify.sh` → `BUILD SUCCESSFUL in 4m 57s`; **448 tests / 45 files**, 0 failures/errors/skipped; debug lint 0 errors / 29 warnings; debug APK 26,789,331 bytes. GitHub: tag `v5.10.0` → commit `8d91534`; Android CI run `52228003928` success; Release run `52228008261` success (~5m 47s); publication `2026-12-28T05:04:18Z` non-draft/non-prerelease/`latest`. Downloaded assets to `/tmp/opencode/release-510`: APK 4,895,545 bytes SHA-256 `f1410bab48eee884bbeddf7da2b04f8f9f33ed4e76c41486db72d210242b9936`, AAB 9,714,852 bytes SHA-256 `0605e36b0ffaab82e797477927125d38b8e94b0e9b1913344ac4ff1eda3369d2` (both `sha256sum -c` OK); APK v2 signature `CN=FleetPulse Release` SHA-256 `eb501a2d…b9bb1`, badging `5.10.0` / versionCode `23`, `google_app_id` and `default_web_client_id` present. On-phone POCO F5 (`127.0.0.1:5555`, `23049PCD8I`, Android 17) has 5.9.0/22 debug-signed `CN=Android Debug` SHA-256 `06c58c7b…b32d065`, firstInstallTime `2026-12-27 14:32:27`, lastUpdateTime `2026-12-27 16:08:40`; the release-signed APK cannot update over it without uninstall/data clear, so the release-signed APK was not installed, no data was cleared, and payback UI flows remain device/manual pending.
- **Docs updated:** release scope/version docs, README, CHANGELOG 5.10.0, VERIFICATION (publication/run/asset evidence and device signer limitation), FEATURE_REGISTRY, USER_GUIDE, CALCULATION_LOGIC, DATABASE_SCHEMA, DEVELOPMENT, CODEBASE_INDEX, ARCHITECTURE, CLOUD_SYNC, SHARING, FIREBASE_SETUP, DECISION_LOG D-019 status, RELEASE_HISTORY (5.10.0 row and verification/publication bullets), DOCUMENTATION_MAP, this ledger; GitHub release-body verification wording aligned post-publication with the debug-signer finding (tag, commit, and published assets unchanged).
- **Outstanding risks / notes:** Published tags and assets are immutable; `v5.8.0` and `v5.9.0` remain untouched and `v5.10.0` must not be moved/recreated. Room schema remains v12, backup format v8, Firestore rules/indexes unchanged; legacy `bepHorizonMonths` preserved but ignored. Do not uninstall the POCO F5 app or clear data; the installed 5.9.0/22 is debug-signed with a different key from both the local debug and published release-signed v5.10.0 APKs. Payback Compose UI flows (wizard, editor, AI setup, dashboard card, payback explainer) remain device/manual pending.

### AGENT-20261227-BEP-02 — Milestone 2: simplify break-even planning
- **Agent/session:** OpenCode session (2026-12-27, Milestone 2 BEP redesign; rebased onto v5.9.0 on 2026-12-28)
- **Status:** Completed — rebased onto `main` `ed545f1` (v5.9.0), fast-forward merged into `main` at `23d0d3f`; tests/verify green; publication tracked under `AGENT-20261228-REL-510`
- **Started:** 2026-12-27 (UTC)
- **Branch:** `agent/20261227-bep-02` (rebased onto `ed545f1` / v5.9.0; original commits `f09ea79`/`fd55902` were based on v5.8.0 `f1ce778`)
- **Files in scope:** `app/src/main/java/com/fleetpulse/app/domain/CalcEngine.kt`, `app/src/main/java/com/fleetpulse/app/ui/screens/DashboardScreen.kt`, `app/src/main/java/com/fleetpulse/app/ui/screens/DashboardInsights.kt`, `app/src/main/java/com/fleetpulse/app/ui/screens/VehicleSetupWizard.kt`, `app/src/main/java/com/fleetpulse/app/ui/screens/VehiclesScreen.kt`, `app/src/main/java/com/fleetpulse/app/ui/screens/AiVehicleSetupScreen.kt`, `app/src/main/java/com/fleetpulse/app/domain/VehicleConfigImport.kt`, `app/src/test/java/com/fleetpulse/app/domain/BreakEvenTest.kt`, `app/src/test/java/com/fleetpulse/app/domain/Chunk2InsightsTest.kt`, `app/src/test/java/com/fleetpulse/app/domain/RideOnlyExclusionTest.kt`, relevant docs and this ledger
- **Objective:** replace the prospective horizon-based BEP with an actual-daily-average payback estimate: EV-vs-petrol running-cost difference × logged daily average distance, EV vehicle cost excluding double-counted battery cost (battery wear stays in running cost), payback shown only in days with no year/month display, without disturbing v5.9.0 adaptive calibration/schema v12 work.
- **Depends on:** `AGENT-20261227-REL-580` (5.8.0 baseline), `AGENT-20261228-REL-590` (v5.9.0 baseline for the rebase)
- **Latest commit:** `0824455` — feat(bep): replace horizon break-even with actual-use payback (rebased onto `ed545f1`); `4cb4e30` — docs(ledger): park BEP-02 on branch for v5.9.0 sync (rebased); `4b42636` — docs(bep): record rebased verification on v5.9.0; this ledger closeout records that hash.
- **Rebase conflicts resolved:** `CHANGELOG.md` (kept the full v5.9.0 section and placed the BEP `[Unreleased]` entry above it), `docs/VERIFICATION.md` (kept v5.9.0 443/45 evidence and merged BEP evidence), and `docs/development/AGENT_TASK_LEDGER.md` (kept all v5.9.0/other entries and placed BEP-02 under Active tasks). No source-code conflicts; v5.9.0 adaptive calibration, schema v12, migration, and docs remain intact.
- **Tests/verification:** `./gradlew :app:testDebugUnitTest` (2026-12-28): BUILD SUCCESSFUL in 4m 6s — **448 JVM tests across 45 files**, 0 failures/errors/skipped (`BreakEvenTest` 14, `AdaptiveCalibrationTest` 16). `./scripts/verify.sh` (2026-12-28; rerun after an interrupted low-memory attempt): BUILD SUCCESSFUL in 4m 16s — tests up-to-date from the 448-test run, lint **0 errors / 29 warnings**, `assembleDebug` green (debug APK 26,789,327 bytes). Device check: `/usr/local/bin/adb-auto` bridged loopback port 59712 to `127.0.0.1:5555`; `adb install -r app/build/outputs/apk/debug/app-debug.apk` failed with `INSTALL_FAILED_UPDATE_INCOMPATIBLE` because the installed 5.9.0 package uses a different signing key. No uninstall or data clearing was performed; the existing 5.9.0 app launched without FATAL/ANR and focus was returned to OpenCode Mobile. The new BEP APK remains device/manual unverified. No Room schema (stays v12), backup-format (stays v8), sync-rule, or published artifact changed.
- **Docs updated:** `docs/CALCULATION_LOGIC.md` (actual-use payback formula, legacy horizon note, ride-only exclusion), `docs/USER_GUIDE.md` (payback fields/preview/explainer, days-only, legacy stored values), `docs/DATABASE_SCHEMA.md` (legacy `bepHorizonMonths` persisted but unused; v5.9.0 schema v12 intact), `docs/VEHICLE_CONFIG_IMPORT.md` (payback planning columns, horizon not collected/displayed), `docs/FEATURE_REGISTRY.md`, `docs/CODEBASE_INDEX.md`, `docs/DEVELOPMENT.md` (448/45 combined test count), `docs/VERIFICATION.md` (v5.9.0 + BEP combined evidence, 448/45 inventory, checklist/limitations), `README.md` (feature overview), `docs/development/DECISION_LOG.md` (D-019 supersedes D-009), `CHANGELOG.md` `[Unreleased]`, this ledger.
- **Outstanding risks / notes:** `Vehicle`, backup, sync mapper, `VehicleConfigImport` draft validation, and `SampleData` retain legacy `bepHorizonMonths` fields for compatibility; never clear stored values. `CalcEngine` actual daily average requires dated non-Ride-only readings with positive span and distance, otherwise payback is unavailable. Successful build and phone smoke on the new APK remain blocked by the debug/release signing-key mismatch; optionally verify using matching signing or an emulator, never by uninstalling/clearing the user's data without explicit approval. The earlier screenshot `.opencode/screenshots/bep-rebased-smoke.png` shows the existing installed 5.9.0 app, not the new APK. Push, merge to `main`, tag, and release require explicit user authorization. Published tags `v5.8.0` (`c81fe4b`) and `v5.9.0` (`a87cc5c`) and their assets remain untouched.

### AGENT-20261227-ADAPT-CAL-01 — Ageing-aware full-charge observations and adaptive calibration
- **Agent/session:** OpenCode desktop session (PC checkout, 2026-12-27)
- **Status:** Completed — feature, tests, docs, device pass, migration run and rules deployment done; release commit/tag tracked under `AGENT-20261228-REL-590`
- **Started:** 2026-12-27 (local)
- **Branch:** `main` (baseline `949e73f4d9309a129d2dce988e29d0020a32c52c`)
- **Files changed:** app source — `domain/AdaptiveCalibration.kt` (new), `domain/VerificationSuite.kt`, `data/db/Entities.kt`, `data/db/FleetDatabase.kt` (`MIGRATION_11_12`), `FleetPulseApp.kt`, `data/repo/FleetRepository.kt`, `data/backup/BackupManager.kt`, `data/sync/SyncEntityMapper.kt`, `ui/MainViewModel.kt`, `MainActivity.kt`, `ui/screens/QuickEntryScreen.kt`, `ui/screens/CalibrationScreen.kt`; schema — `app/schemas/com.fleetpulse.app.data.db.FleetDatabase/12.json` (new, generated); tests — `app/src/test/.../domain/AdaptiveCalibrationTest.kt` (new, 16), `data/backup/BackupV8SyncTest.kt`, `data/sync/SyncEntityMapperTest.kt`, `data/sync/SharingTest.kt`, `app/src/androidTest/.../data/db/MigrationTest.kt` (v11→v12 case); rules — `firestore.rules`, `firestore-tests/rules.test.js`, `firestore-tests/README.md`; docs — `docs/CALCULATION_LOGIC.md`, `docs/DATABASE_SCHEMA.md`, `docs/FEATURE_REGISTRY.md`, `docs/USER_GUIDE.md`, `docs/VERIFICATION.md`, `docs/CLOUD_SYNC.md`, `docs/SHARING.md`, `docs/CODEBASE_INDEX.md`, `docs/DEVELOPMENT.md`, `docs/ARCHITECTURE.md`, `docs/FIREBASE_SETUP.md`, `SECURITY.md`, `PRIVACY.md`, `README.md`, `CHANGELOG.md`, `docs/development/DOCUMENTATION_MAP.md`, this ledger.
- **Objective:** Accept confirmed Full Charge ending voltages without rejecting them when lower than the configured 100% reference, capture the observation, and offer an optional, explicitly user-confirmed adaptive upper-voltage calibration update after repeated consistent lower observations while preserving lower/middle curve points, history, metered-energy semantics, backup/sync compatibility, and shared owner-only writes.
- **Depends on:** —
- **Latest commit:** pending release commit under `AGENT-20261228-REL-590` (tag `v5.9.0`).
- **Tests/verification:**
  - `.\gradlew.bat :app:testDebugUnitTest --console=plain` → BUILD SUCCESSFUL; **443 tests in 45 files, 0 failures/errors/skipped** (v5.8.0 baseline 425/44; +`AdaptiveCalibrationTest` 16, +1 `BackupV8SyncTest` = 5, +1 `SyncEntityMapperTest` = 6; `VerificationSuiteTest` 1, `SharingTest` 28).
  - `bash scripts/verify.sh` (Git Bash, post-version-bump) → BUILD SUCCESSFUL in 2m29s, "Verification complete." (JVM tests + lintDebug 0 errors/29 warnings + assembleDebug).
  - `.\gradlew.bat :app:lintRelease :app:assembleRelease :app:bundleRelease --console=plain` (post-version-bump) → BUILD SUCCESSFUL in 14m18s.
  - `node scripts/android-test.mjs migration --emulator` → `MigrationTest` **7/7 passed** on `emulator-5554` (AVD API 37), including `migrate11To12_preservesCurvesAndAddsCalibrationMetadataDefaults`; emulator stopped afterward.
  - `firestore-tests` `npm test` → **25/25 passed, 0 failed** (local Firestore emulator; full vehicle payload budget test now carries all five metadata fields; rejects negative `calibrationRevision` and string `lastObservedFullChargeVoltage`). Rules/indexes redeployed via `npm run firebase:rules:deploy` to `fleetpulse-b9735` on 2026-12-28 (ruleset `1713642f-abcd-4504-a3c2-c5a199d4feb0`, 39,713 bytes, SHA-256 `72b53825a888c4e38e5c55de4b9bd24b467be72a97378f16a9edaf231bd43635`; updateTime `2026-12-28T03:29:36.787574Z`) and verified via Firestore Rules REST API byte-identical to local `firestore.rules`.
  - Physical POCO F5 `25ab73eb` (Android 17): `node scripts/android-test.mjs smoke --physical --no-build --screenshot .opencode/screenshots/latest.png` passed; configured debug 5.9.0/22 installed via `install -r` over 5.8.0 preserving data; launch and logcat clean (no FleetPulse FATAL/ANR). Manual UI pass verified Battery Calibration Status initial state, 16S template application, exact Quick Entry lower-voltage Full Charge warning and **Review Battery Calibration** action preserving draft, Cancel discard, lower-voltage confirmed Full Charge save as Full Charge (100%), repeated observations suggestion and conflict explanation, `Update 100% battery calibration?` explicit confirmation, suggested 66.5 V update moving only the 100% point (95% 66.08 V unchanged, 20 curve points, revision 3), and partial charge below configured top remaining Partial with Estimated SoC and no warning. All test usage entries (0 entries) and calibration curve cleared afterward; no FleetPulse FATAL/ANR after cleanup. Screenshots under `.opencode/screenshots/`.
  - Note: the pre-existing same-day equal-date usage-entry ordering quirk made same-day test rows display ERROR/CHECK; unrelated to this feature and out of scope.
  - `git diff --check` clean (before final commit).
- **Docs updated:** `CALCULATION_LOGIC.md` (confirmed-full-charge ageing observations, suggestion threshold/confirmation/conflict rules, metadata), `DATABASE_SCHEMA.md` (schema v12 columns, `MIGRATION_11_12`, backup v8 optional metadata defaults, migration test status), `USER_GUIDE.md` (Quick Entry `Volts after charge` observation, contextual warning/action, Battery Calibration Status/adaptive flow, backup metadata, v5.9.0 release note), `FEATURE_REGISTRY.md` (443/45 release, schema v12 row, adaptive row, calibration/backup/sharing rows, limitations), `VERIFICATION.md` (v5.9.0 scope/results, inventory 443/45, instrumented 7/7, rules 25/25/deployed byte-identical, acceptance matrix, limitations), `CLOUD_SYNC.md` (vehicle payload fields, rules validation/deployed ruleset, schema v12 migration, test counts), `SHARING.md` (schema v12, metadata propagation/non-owner protection, rules/tests/deployment, verification), `CODEBASE_INDEX.md` (AdaptiveCalibration entry, schema v12, inventory 443/45, migration/rules facts), `DEVELOPMENT.md` (counts/layout/test areas/migrations/backup metadata/deployed ruleset), `ARCHITECTURE.md`, `FIREBASE_SETUP.md`, `SECURITY.md`, `PRIVACY.md`, `README.md`, `CHANGELOG.md` (dated 5.9.0 section), `firestore-tests/README.md`, `development/DOCUMENTATION_MAP.md` (release bullet), this ledger.
- **Outstanding risks / notes:** No Compose/instrumented UI tests; targeted POCO F5 manual pass done, full acceptance pass remains pending. Backup format remains v8 and sync payload schema version 1; shared non-owner members do not write owner-only vehicle metadata (their logs still update derived read-only status). The pre-existing same-day equal-date ordering quirk is unrelated. The local checkout's configured debug install remains on the phone; machine-local `app/google-services.json`, keystores, `.opencode/` screenshots and build outputs stay untracked/uncommitted.

### AGENT-20261228-REL-590 — Publish FleetPulse 5.9.0 minor release
- **Agent/session:** OpenCode desktop session (PC checkout, 2026-12-28)
- **Status:** Completed — feature/release committed and pushed, tag `v5.9.0` published, post-release docs updated
- **Started:** 2026-12-28 (local)
- **Branch:** `main` (baseline `949e73f4d9309a129d2dce988e29d0020a32c52c`; `origin/main` was at `2a41c0294f983c8122f027a3519be09ddcfc6a33`, so the push fast-forwarded and included `949e73f`)
- **Files in scope:** `app/build.gradle.kts`, `app/src/**`, `app/schemas/**`, `app/src/test/**`, `app/src/androidTest/**`, `firestore.rules`, `firestore-tests/**`, `CHANGELOG.md`, `README.md`, `SECURITY.md`, `PRIVACY.md`, `docs/**`
- **Objective:** Commit the verified ageing-aware calibration feature and release docs, bump to `5.9.0` / `versionCode 22`, push `main`, publish annotated tag `v5.9.0`, and verify GitHub Release assets/checksums/signature/Firebase resources plus CI/Release workflow runs.
- **Depends on:** `AGENT-20261227-ADAPT-CAL-01`
- **Latest commit:** `a87cc5cf9b0552b7debe0ffd6aa2fea3ad7ef2af` (`a87cc5c` — `feat(calibration): add ageing-aware full-charge observations`, 39 files) pushed to `origin/main` (`2a41c02..a87cc5c`); annotated tag `v5.9.0` points at it and was pushed. Post-release documentation follow-up commit `78d04b88082e2b38f4efd179408358554f919767` (`78d04b8` — `docs(release): record v5.9.0 publication verification`) pushed to `main`; this ledger closeout records that hash.
- **Tests/verification:** Pre-release results recorded in `AGENT-20261227-ADAPT-CAL-01` (443 JVM/45 files, `verify.sh` green, release lint/build/bundle green, `MigrationTest` 7/7 on `emulator-5554`, rules 25/25 + deployed byte-identical, configured-debug POCO F5 targeted pass + data cleanup). Tagged runs: Android CI `52218385554` (push `main`, `a87cc5c`) succeeded (created `2026-12-28T03:38:51Z`, updated `03:43:50Z`); Release workflow `52218400510` (push tag `v5.9.0`) succeeded (created `03:38:58Z`, updated `03:45:10Z`, ~6m12s). Published `v5.9.0` `2026-12-28T03:45:05Z` (non-draft/non-prerelease/`latest`): `FleetPulse-5.9.0-release.apk` 4,879,157 bytes SHA-256 `15276200e9b6cb09481fb026fc909765b1e4ef4dfb1c7c4e8ca57c42eeaa1621`; `FleetPulse-5.9.0-release.aab` 9,716,286 bytes SHA-256 `38166ab70bb2700939fc73ffcfedc2dcf5bf25df32796db19d05942e100d7466`; `SHA256SUMS` 194 bytes SHA-256 `766da028d8ae09b86fb68fa22806c03a21c24da8153def9d525531d9395ea05d`. Downloaded assets recomputed hashes and matched `SHA256SUMS`; APK `apksigner` verified v2 signature signer `CN=FleetPulse Release` SHA-256 `eb501a2dd0bfba88f5266691fa652835bf8f2dd8507cb5ef3b49d478f52b9bb1` (same key as 5.5.0–5.8.0); `aapt2` confirmed `string/google_app_id`/`string/default_web_client_id`, package `com.fleetpulse.app`, badging `5.9.0`/22.
- **Docs updated:** release prep updates across README, CHANGELOG, USER_GUIDE, ARCHITECTURE, CALCULATION_LOGIC, CLOUD_SYNC, CODEBASE_INDEX, DATABASE_SCHEMA, DEVELOPMENT, FEATURE_REGISTRY, FIREBASE_SETUP, SHARING, VERIFICATION, SECURITY, PRIVACY, DOCUMENTATION_MAP; post-release publication evidence added to RELEASE_HISTORY, VERIFICATION, README, DOCUMENTATION_MAP, and this ledger.
- **Outstanding risks / notes:** The targeted POCO F5 pass used the configured debug 5.9.0 build (installed over 5.8.0 preserving data); the published release-signed APK was verified offline (checksums/v2 signature/Firebase resources) and was not installed on the phone this pass, so a release-signed install/update check remains optional/outstanding and would require handling the debug/release signature difference without data-clearing uninstall. No Compose/instrumented UI tests; full acceptance pass and prior unverified gates (two-device live refresh, deep-link/share-sheet, runtime viewer role, account deletion, full multi-device sync/conflict, v5.8.0 import picker/display-label device checks) remain pending. `app/google-services.json` is not tracked; Release workflow requires the Firebase secret on the runner. Published `v5.9.0` and all prior tags/assets are immutable; never move/replace them.

### AGENT-20261227-HYBRID-01 — Document hybrid phone-first/emulator-fallback device workflow
- **Agent/session:** OpenCode desktop session (PC checkout, 2026-12-27)
- **Status:** Completed
- **Started:** 2026-12-27 (local)
- **Branch:** `main`
- **Files in scope:** `AGENTS.md`, `docs/DEVELOPMENT.md`, `docs/VERIFICATION.md`, `docs/development/DOCUMENTATION_MAP.md`, `scripts/android-test.mjs` (signature-mismatch hint only), `docs/development/AGENT_TASK_LEDGER.md`
- **Objective:** codify the desktop/laptop hybrid device workflow — use the connected physical phone when available, otherwise fall back to the local emulator — across the agent, development, and verification guides, and publish all local `main` commits when authorized by the user.
- **Depends on:** `AGENT-20261226-PC-SMOKE-01`
- **Latest commit:** `2a41c02` — docs(ledger): record hybrid device workflow guide and push authorization; `7d518f7` — docs: codify hybrid phone-first/emulator-fallback device workflow. Pushed to `origin/main` with `bc6caae`, `76ee77b`, `da142a7`, `d157309` (fast-forward, no force-push). This local follow-up ledger closeout records the physical smoke pass after the secondary profile was removed; not yet pushed.
- **Tests/verification:**
  - `node --check scripts/android-test.mjs` clean; `node scripts/android-test.mjs --help` shows the hybrid target policy.
  - Relative Markdown links/anchors in the touched docs: 143 checked, 0 missing; `git diff --check` clean.
  - `node scripts/android-test.mjs target` → `25ab73eb` (`23049PCD8I`, POCO F5 over USB; `emulator stays off`).
  - Initial physical smoke attempt before the secondary profile was removed stopped at `INSTALL_FAILED_UPDATE_INCOMPATIBLE`; User 0 was uninstalled, but secondary User 11 (`Safe1234`) still had release-signed 5.8.0 (`d9f7b203`), and the script did not uninstall anything. After the user removed the `Safe1234` profile entirely: `pm list users` shows only User 0; `pm list packages -u` and `pm path com.fleetpulse.app` show no installed copy. `node scripts/android-test.mjs smoke --screenshot .opencode/screenshots/latest.png` then **passed on physical `25ab73eb`** (emulator stayed off): `assembleDebug` up-to-date (3s), `install -r` pass, launch pass, crash clean — no FATAL EXCEPTION/ANR for `com.fleetpulse.app`; screenshot saved to `.opencode/screenshots/latest.png`. Emulator fallback chain previously verified under `AGENT-20261226-PC-SMOKE-01` (smoke clean, `MigrationTest` 6/6).
- **Docs updated:** `AGENTS.md` (desktop hybrid device rule), `docs/DEVELOPMENT.md` (renamed "Hybrid device workflow: phone when available, emulator otherwise" with target/flag/signature/authorization details), `docs/VERIFICATION.md` (hybrid intro, secondary-profile signature note, smoke paragraph + anchor), `scripts/android-test.mjs` (help wording + signature-mismatch secondary-user hint), `docs/development/DOCUMENTATION_MAP.md` (row + audit bullet), this ledger.
- **Outstanding risks / notes:** No app source, schema, or device-tool behavior changed. The user removed the `Safe1234` secondary profile; the phone now has a fresh install of the PC debug APK on User 0 (PC debug signing key). Future `install -r` from this PC works while that debug key is unchanged; installing a release-signed build on the phone later would require syncing/backing up and uninstalling first (signature mismatch). Commits through `2a41c02` are pushed to `origin/main`; this follow-up ledger closeout is local and not yet pushed. The phone-hosted checkout still needs `git pull --ff-only`. Machine-local `app/google-services.json`, keystores, env vars, and `.opencode/` screenshots remain untracked.

### AGENT-20261227-FIREBASE-CLI-01 — Install Firebase CLI and automate project tasks (fingerprints, config, rules)
- **Agent/session:** OpenCode desktop session (PC checkout, 2026-12-27)
- **Status:** Completed
- **Started:** 2026-12-27 (local)
- **Branch:** `main`
- **Files in scope:** `package.json` (new), `package-lock.json` (new), `scripts/firebase-project.mjs` (new), `.gitignore`, `docs/FIREBASE_SETUP.md`, `docs/DEVELOPMENT.md`, `docs/CODEBASE_INDEX.md`, `docs/development/DOCUMENTATION_MAP.md`, `docs/development/AGENT_TASK_LEDGER.md`
- **Objective:** Add project-local Firebase CLI tooling (`firebase-tools` 13.35.1, Java 17 compatible) and a cross-platform Node script that resolves the Firebase project/Android app from the gitignored `app/google-services.json`, computes SHA-1/SHA-256 certificate fingerprints from debug/release keystores or APKs, lists/adds missing fingerprints idempotently via `firebase apps:android:sha:*`, refreshes `app/google-services.json` after fingerprint changes, and deploys Firestore rules/indexes. Never commit config, keystores, tokens, or passwords.
- **Depends on:** —
- **Latest commit:** `da142a7` — feat(tooling): add project-local Firebase CLI automation (on `main`; not pushed — awaiting user authorization). This ledger close-out is a docs follow-up.
- **Tests/verification:**
  - `npm install --no-audit --no-fund` in the root installed `firebase-tools` 13.35.1 (Node v24.11.0; only non-fatal EBADENGINE/deprecation warnings from transitive packages); `npm run firebase -- --version` → `13.35.1`; `node --check scripts/firebase-project.mjs` clean.
  - `npm run firebase:status` → detected CLI 13.35.1 (`node_modules\firebase-tools\lib\bin\firebase.js`), project `fleetpulse-b9735` and Android app id from `app\google-services.json` (present, 1 client, 1 OAuth client, Web client), auth not signed in, debug keystore found, release keystore env vars missing; exit 0.
  - `npm run firebase:fingerprints:local` → debug keystore + debug APK SHA-1 `7D:CE:60:0E:6D:51:EC:4A:FF:20:18:D1:C2:A2:07:08:76:CC:AE:D3` and SHA-256 `06:C5:8C:7B:5C:5E:E9:60:31:F1:F3:18:87:9F:B0:65:11:00:5C:84:82:34:82:23:3C:4D:A6:AE:3B:32:D0:65`; exit 0. `--apk app/build/outputs/apk/debug/app-debug.apk` also passed; `--target release` with the three `FLEETPULSE_*` vars pointed at the debug keystore passed; missing release vars/APK, bad target/command, and wrong keystore password fail with clear errors; the wrong-password error did not echo the supplied password.
  - Unauthenticated error paths on this PC (no Firebase login): `fingerprints` (exit 1), `refresh-config` (exit 1; `app/google-services.json` SHA-256 unchanged), `deploy-rules` (exit 1) — all direct the user to `npm run firebase:login` without printing secrets.
  - Offline mock-CLI exercise of the remote branches (`%TEMP%\opencode\firebase-mock-test`, removed afterwards; no real Firebase calls): `fingerprints --add --dry-run` made zero `sha:create` calls; `fingerprints --add` added only missing hashes with lowercase hex, re-listed and verified; repeat was idempotent; `fingerprints --add --refresh-config` and `refresh-config` validated and atomically replaced the local config; `refresh-config --project other-project` refused a mismatched project and left the config unchanged (exit 1); a failed `sha:create` surfaced `error: mock create failure` (exit 1); `status` detected the mock signed-in session; `deploy-rules` invoked `--project fleetpulse-b9735 --non-interactive deploy --only firestore:rules,firestore:indexes`.
  - `npm run firebase:rules:test` → **25/25** local Firestore emulator rules tests pass (0 failures/skipped, ~27s) using the root `firebase-tools` 13.35.1.
  - Relative Markdown links/anchors in the edited docs: 110 checked, 0 missing; `git diff --check` clean.
- **Docs updated:** `docs/FIREBASE_SETUP.md` (tooling update note, new §2.1 project-local automation, §3.5 deploy command, §6 rules-test command), `docs/DEVELOPMENT.md` (root tooling dependency note, per-machine Firebase tooling bullet, build/verify commands, new "Firebase CLI tooling" section, layout tree), `docs/CODEBASE_INDEX.md` (rules test pointer + command reference block), `docs/development/DOCUMENTATION_MAP.md` (authoritative-source row, update-trigger row, audit bullet), this ledger.
- **Outstanding risks / notes:** Remote Firebase work is still pending because this PC checkout has no authorized Firebase account: run `npm run firebase:login` interactively with an account that can manage `fleetpulse-b9735`, then `npm run firebase:fingerprints:add -- --dry-run`, `npm run firebase:fingerprints:add -- --refresh-config`, rebuild, and verify configured Google sign-in. Release fingerprints require `FLEETPULSE_KEYSTORE_FILE`, `FLEETPULSE_KEY_ALIAS`, and `FLEETPULSE_KEYSTORE_PASSWORD` on this PC; never paste passwords/tokens in chat or commit `app/google-services.json`, `.firebaserc`, keystores, or the Firebase CLI credential store. `firebase-tools` is pinned to 13.35.1 for Java 17 compatibility; npm reported only warnings from transitive engine/deprecation notices on Node 24.

### AGENT-20261227-REL-580 — Publish FleetPulse 5.8.0 minor release
- **Agent/session:** OpenCode session (release of Milestone 1 enhancements, 2026-12-27)
- **Status:** Completed
- **Started:** 2026-12-27 (UTC)
- **Branch:** `main`
- **Files in scope:** `app/build.gradle.kts`, `CHANGELOG.md`, `README.md`, `docs/ARCHITECTURE.md`, `docs/CALCULATION_LOGIC.md`, `docs/CLOUD_SYNC.md`, `docs/CODEBASE_INDEX.md`, `docs/DATABASE_SCHEMA.md`, `docs/DEVELOPMENT.md`, `docs/FEATURE_REGISTRY.md`, `docs/FIREBASE_SETUP.md`, `docs/SHARING.md`, `docs/USER_GUIDE.md`, `docs/VERIFICATION.md`, `docs/development/AGENT_TASK_LEDGER.md`, `docs/development/DOCUMENTATION_MAP.md`, `docs/development/RELEASE_HISTORY.md`
- **Objective:** commit the verified Milestone 1 work, bump to a backwards-compatible minor version (`5.8.0` / `versionCode 21`), publish annotated tag `v5.8.0`, and record release/publication verification.
- **Depends on:** `AGENT-20261226-ENH-01` (Milestone 1 implementation, 425 JVM tests green)
- **Latest commit:** `c81fe4bc33dcad2769384af0c5cc36f8b62b960e` (`c81fe4b` — `chore(release): version 5.8.0`); annotated tag `v5.8.0` points at it. Feature commit `c40d6c5` (`feat: add usage import selection and canonical vehicle references`). Post-release documentation follow-up recorded below.
- **Tests/verification:** `./scripts/verify.sh` after version bump (2026-12-27): BUILD SUCCESSFUL in 6m 3s — **425 JVM tests across 44 files**, 0 failures/errors/skipped; lint 0 errors (29 warnings); `assembleDebug` green. Tagged Android CI run `52059274197` succeeded; Release workflow run `52059278202` (push tag `v5.8.0`) succeeded in 7m 3s with signed release (debug fallback skipped). Published `v5.8.0` 2026-12-27T05:00:03Z (non-draft/non-prerelease/`latest`): APK 4,879,157 bytes SHA-256 `8edb1374…1903e9c`, AAB 9,689,891 bytes SHA-256 `57f6a17e…5c8ebf84`, `SHA256SUMS` 194 bytes SHA-256 `492931d3…f4a6577bb`; `sha256sum -c` passed; APK v2 signature from `CN=FleetPulse Release` SHA-256 `eb501a2d…52b9bb1` (same key as 5.5.0–5.7.2); `aapt2` confirmed `string/google_app_id` / `string/default_web_client_id` and version `5.8.0`/21. POCO F5 `install -r` over v5.7.2 succeeded preserving data (`firstInstallTime` 2026-12-25 21:05:43 unchanged; existing vehicle/547 km/₹357 rendered), no FATAL/ANR, screenshot `.opencode/screenshots/v5.8.0-home.png`, focus returned to OpenCode Mobile.
- **Docs updated:** release prep updates across README, CHANGELOG, USER_GUIDE, ARCHITECTURE, CALCULATION_LOGIC, CLOUD_SYNC, CODEBASE_INDEX, DATABASE_SCHEMA, DEVELOPMENT, FEATURE_REGISTRY, FIREBASE_SETUP, SHARING, VERIFICATION, DOCUMENTATION_MAP; post-release publication evidence added to RELEASE_HISTORY, VERIFICATION, README, FEATURE_REGISTRY, USER_GUIDE, DOCUMENTATION_MAP, and this ledger.
- **Outstanding risks / notes:** new usage-import picker and canonical display labels were not manually exercised on device in this smoke pass; they remain JVM/lint/build verified with device/manual interaction pending. No Room schema, backup, sync-rule, or formula changes. `app/google-services.json` is not tracked; Release workflow requires the repository secret on the runner. Published `v5.8.0` and all prior tags/assets are immutable; never move/replace them.

### AGENT-20261226-ENH-01 — Milestone 1: usage import selection, vehicle display identity, calibration verification
- **Agent/session:** OpenCode session (v5.7.x enhancements, 2026-12-26)
- **Status:** Completed
- **Started:** 2026-12-26 18:27 UTC
- **Branch:** `main`
- **Files in scope:** `app/src/main/java/com/fleetpulse/app/domain/UsageImport.kt`, `app/src/main/java/com/fleetpulse/app/domain/VehicleDisplayIdentity.kt` (new), `app/src/main/java/com/fleetpulse/app/ui/screens/UsageImportDialog.kt`, `app/src/main/java/com/fleetpulse/app/ui/MainViewModel.kt`, `app/src/main/java/com/fleetpulse/app/ui/screens/UsageLogScreen.kt`, `app/src/main/java/com/fleetpulse/app/ui/screens/VehiclesScreen.kt`, `app/src/main/java/com/fleetpulse/app/MainActivity.kt`, `app/src/main/java/com/fleetpulse/app/ui/SharingUiModels.kt`, corresponding JVM tests (`UsageImportTest`, `VehicleDisplayIdentityTest` new, `SharingTest`, `TestSyncDoubles`), docs/ledger
- **Objective:** Let the user choose one or more existing vehicles before generating the usage-log import prompt; require explicit fill-type provenance and block unverified fill types; show a canonical human-readable vehicle reference derived from stable sync identity without migrating IDs; verify existing shared calibration behaviour.
- **Depends on:** Milestone 0 audit decisions (reference-vehicle work deferred; web deferred)
- **Latest commit:** `c40d6c5` — feat: add usage import selection and canonical vehicle references (on `main`; shipped in 5.8.0 release)
- **Tests/verification:** `./scripts/verify.sh` (2026-12-27): BUILD SUCCESSFUL in 21m54s — **425 JVM tests across 44 files**, 0 failures/errors/skipped (`UsageImportTest` 13, `VehicleDisplayIdentityTest` 3, `SharingTest` 28 including shared calibration owner-write propagation/non-owner rejection/replacement); lint 0 errors (29 warnings); `assembleDebug` green. Targeted suites also passed individually before full run. Device/UI verification not run; no schema/backup/sync-rule/formula changes. Release-prep rerun after version bump is recorded under `AGENT-20261227-REL-580`.
- **Docs updated:** `docs/USER_GUIDE.md`, `docs/FEATURE_REGISTRY.md`, `docs/CODEBASE_INDEX.md`, `docs/VERIFICATION.md`, `docs/DEVELOPMENT.md`, `docs/SHARING.md`, `docs/CLOUD_SYNC.md`, `docs/development/DOCUMENTATION_MAP.md`, `CHANGELOG.md`, this ledger.
- **Outstanding risks / notes:** authored in commit `c40d6c5`; shipped as part of v5.8.0. Import UI selection state, new display labels, and device flows remain manual/pending. `fleetpulse.usage.v2` prompt/parser requires explicit fill-type provenance; legacy v1 still parses. Display reference is a short hash of stable sync ID (local-ID fallback) and never mutates stored IDs. Deferred decisions remain: vehicle reference additions, BEP redesign, Milestone 10 web platform.

### AGENT-20261226-PC-SMOKE-01 — PC toolchain setup + auto-selecting device smoke tooling
- **Agent/session:** OpenCode desktop session (PC checkout, 2026-12-26)
- **Status:** Completed
- **Started:** 2026-12-26 (local)
- **Branch:** `main`
- **Files in scope:** `scripts/android-test.mjs` (new), `AGENTS.md`, `docs/DEVELOPMENT.md`, `docs/VERIFICATION.md`, `docs/development/DOCUMENTATION_MAP.md`, `docs/development/AGENT_TASK_LEDGER.md`
- **Objective:** finish the PC setup (JDK 17, Android SDK 35, configured Firebase build, emulator/AVD) and add Node-based device tooling that selects a connected physical Android device first and falls back to booting the local emulator only when no phone is attached, then drives build/install/smoke/migration runs.
- **Depends on:** `AGENT-20261226-MULTIHOST-01`
- **Latest commit:** `0c32925` — feat(tooling): add physical-first Android target and smoke runner (on `main`; not pushed — awaiting user authorization)
- **Tests/verification:** on PC (Windows, JDK 17.0.21.1, configured `app/google-services.json`, SDK platform 35 / build-tools 35.0.0, AVD `Medium_Phone_API_37.0`):
  - `./scripts/verify.sh` (Git Bash) — **417 JVM tests / 43 files, 0 failures**, `lintDebug` 0 errors / 29 warnings, `assembleDebug` green (configured build).
  - `node scripts/android-test.mjs target` — no physical device attached → booted `Medium_Phone_API_37.0` → `emulator-5554`.
  - `node scripts/android-test.mjs smoke --screenshot .opencode/screenshots/pc-smoke.png` — `assembleDebug`, `install -r`, launch, `MainActivity` foreground, no FATAL/ANR.
  - `node scripts/android-test.mjs migration --emulator` — `MigrationTest` **6/6 passed** on `emulator-5554` (AVD API 37).
  - `node scripts/android-test.mjs stop-emulator` — emulator stopped and disappeared from `adb devices`.
  - `node scripts/android-test.mjs target --physical` with no phone — exits 1 with a clear message.
  - `cd firestore-tests && npm ci && npm test` — **25/25 rules tests** pass (`firebase-tools` 13.35.1 + Firestore emulator under JDK 17).
  - Relative Markdown links/anchors in the edited docs: 138 checked, 0 missing; `node --check scripts/android-test.mjs` clean; `git diff --check` clean.
- **Docs updated:** `scripts/android-test.mjs` (new: `target`, `smoke`, `migration`, `stop-emulator`), `AGENTS.md` (desktop target selection via the tool), `docs/DEVELOPMENT.md` (multi-machine device-tooling bullet, build/verify commands, "PC device smoke and instrumented tests"), `docs/VERIFICATION.md` (desktop target detection + smoke automation paragraph), `docs/development/DOCUMENTATION_MAP.md` (new row and audit bullet), this ledger.
- **Outstanding risks / notes:** Machine-local setup (not committed): Temurin JDK 17 extracted to `C:\Users\zeega\jdks\jdk-17.0.21.1+2` with user `JAVA_HOME`/PATH updated (restart terminals/OpenCode to inherit); cmdline-tools installed to `<sdk>\cmdline-tools\latest`; `platforms;android-35` and `build-tools;35.0.0` added; `.gradle` and `.android\avd` moved to `D:\AndroidTools\` and junctioned back because C: had ~0.01 GB free (now ~28 GB free). PC debug keystore SHA-1 `7D:CE:60:0E:6D:51:EC:4A:FF:20:18:D1:C2:A2:07:08:76:CC:AE:D3` / SHA-256 `06:C5:8C:7B:5C:5E:E9:60:31:F1:F3:18:87:9F:B0:65:11:00:5C:84:82:34:82:23:3C:4D:A6:AE:3B:32:D0:65` differs from the registered phone debug fingerprint (`67:39:CF:…`); add the PC fingerprints in Firebase Console or copy the phone debug keystore before expecting configured Google sign-in on PC-built debug builds. A PC debug APK cannot `install -r` over the release-signed phone app; the smoke script reports signature mismatches and never uninstalls. No physical device was attached for this run, so the physical branch was verified only via the no-device error path plus emulator fallback.

### AGENT-20261226-MULTIHOST-01 — Make agent instructions and setup docs host-aware (phone + desktop)
- **Agent/session:** OpenCode desktop session (PC checkout, 2026-12-26)
- **Status:** Completed
- **Started:** 2026-12-26 (local)
- **Branch:** `main`
- **Files in scope:** `AGENTS.md`, `docs/DEVELOPMENT.md`, `docs/VERIFICATION.md`, `docs/FIREBASE_SETUP.md`, `docs/development/DOCUMENTATION_MAP.md`, `docs/development/AGENT_TASK_LEDGER.md`
- **Objective:** keep the phone-hosted workflow intact while making device pre-checks and commands host-aware (`ANDROID_SERIAL` / `adb devices` on desktops; `127.0.0.1:5555` and `/usr/local/bin/adb-auto` only when the phone-hosted helper exists), and document multi-machine Git and machine-local file rules.
- **Depends on:** —
- **Latest commit:** `4ad8558` — docs: make agent instructions and device setup host-aware (on `main`; not pushed — awaiting user authorization)
- **Tests/verification:** docs-only. Verified 134 relative Markdown links/anchors in the six touched docs (0 missing after correcting the stale `FIREBASE_SETUP.md#6-verification-checklist-and-current-results` anchor in `VERIFICATION.md`); `git diff --check` clean. No build run (docs-only); PC build/device smoke not run — this PC currently has JDK 25 (JDK 17 missing), Android SDK `android-37.0` / build-tools `36.0.0` (platform 35 / build-tools 35.0.0 missing), no attached ADB device, no `app/google-services.json` and no phone debug keystore.
- **Docs updated:** `AGENTS.md` (host profiles, target detection, host-scoped loopback/adb-auto rules, machine boundaries), `docs/VERIFICATION.md` (Device and manual testing, screenshot capture serial, stale anchor fix), `docs/FIREBASE_SETUP.md` (configured install command, per-workspace config note, checklist step 2), `docs/DEVELOPMENT.md` (new "Working from multiple machines" section; IME and manual device testing host-aware), `docs/development/DOCUMENTATION_MAP.md` (new audit bullet and DEVELOPMENT row), this ledger.
- **Outstanding risks / notes:** docs-only; no app source, scripts, or machine-local files committed. The PC checkout has untracked gitignored `local.properties` only. Remaining PC setup is manual: install JDK 17 and Android SDK platform 35 + build-tools 35.0.0, connect a device (USB/Wireless Debugging/emulator), and — only for configured or phone `install -r` builds — supply `app/google-services.json` and the phone's debug keystore (or register the PC debug fingerprints / test on an emulator). Push commit `4ad8558` (+ ledger commit) only when the user authorizes it, then pull on the phone.

### AGENT-20261212-REL-560 — Release FleetPulse 5.6.0
- **Agent/session:** OpenCode Mobile session (release of the committed Home
  redesign and usage/calculation integrity work)
- **Status:** Completed
- **Started:** 2026-12-12 04:00 (UTC)
- **Branch:** `main`
- **Files in scope:** `app/build.gradle.kts`, `CHANGELOG.md`, `README.md`,
  `docs/screenshots/01-dashboard.png`, `docs/screenshots/07-analysis.png`,
  `docs/FEATURE_REGISTRY.md`, `docs/CODEBASE_INDEX.md`, `docs/DEVELOPMENT.md`,
  `docs/development/RELEASE_HISTORY.md`, this ledger
- **Objective:** publish the committed 5.6.0 work (versionCode 17) as a signed
  release with APK, AAB and checksums via the tag-triggered workflow.
- **Depends on:** `AGENT-20261211-DASH-02` (Home redesign) and the
  usage-integrity chunk, both already committed on `main`.
- **Latest commit:** `5abbd6a` — chore(release): version 5.6.0; tag `v5.6.0`
  points at `5abbd6a7a5ff844dfdb0475c42567d7ec3e6d02e`.
- **Tests/verification:** `./scripts/verify.sh` — 254 tests across 26 files,
  0 failures; lint and debug APK green. Android CI run `48931704087` — success;
  Release workflow run `48931715295` — success. GitHub Release `v5.6.0`
  published 2026-12-12 with `FleetPulse-5.6.0-release.apk` (2,690,261 bytes),
  `.aab` (5,799,462 bytes) and `SHA256SUMS`; downloaded APK matches its
  checksum and verifies with `CN=FleetPulse Release`
  (`SHA-256 eb501a2d…b9bb1`), same key as 5.5.0. Device smoke on the
  development build: Home states, attention list, Garage hand-off, Analysis
  tabs, no FATAL/ANR.
- **Docs updated:** `CHANGELOG.md` (5.6.0 section now holds only the new
  chunks; the stray screenshot/sample-data/title entries that cited the 5.5.0
  build moved into the 5.5.0 section), `README.md` (5.6.0 counts, refreshed
  Dashboard/Analysis screenshots, honest smoke-test wording),
  `docs/FEATURE_REGISTRY.md`, `docs/CODEBASE_INDEX.md`, `docs/ARCHITECTURE.md`,
  `docs/DEVELOPMENT.md`, `docs/development/RELEASE_HISTORY.md` (5.6.0 row,
  schema v7 / backup v6 facts), this ledger.
- **Outstanding risks / notes:** the signed 5.6.0 APK was not installed over the
  debug build on the phone (signature mismatch would need an uninstall that
  deletes app data); post-release About/update-check verification on a signed
  install is therefore still outstanding. Tag `v5.6.0` is immutable; ship
  5.6.1 for fixes. Schema (v7) and backup format (v6) advanced from 5.5.0.

### AGENT-20261204-TITLE-01 — Rename repo & app title to "FleetPulse - Smart Vehicle Management"
- **Agent/session:** OpenCode Mobile session (rename task)
- **Status:** Completed
- **Started:** 2026-12-04 (UTC)
- **Branch:** main
- **Files in scope:** `app/src/main/res/values/strings.xml` (`app_name`), `README.md` (h1), `app/src/main/java/com/fleetpulse/app/ui/screens/AboutScreen.kt` (app identity line), `CHANGELOG.md` (entry), this ledger
- **Objective:** User request — rename the displayed title of the repository (README title) and the app (launcher label + About identity) to "FleetPulse - Smart Vehicle Management". Product name stays FleetPulse; no package/class/URL renames.
- **Depends on:** —
- **Latest commit:** `bbf8c58` (feat(app): rename displayed title); ledger update is a separate docs commit
- **Tests/verification:** `./gradlew assembleRelease` (release keystore `fleetpulse-release`) — green; `adb install -r` over 5.5.0 preserving data — Success; clean launch via monkey; `logcat -d -s AndroidRuntime:E '*:F'` — no FATAL/ANR; resources.arsc contains the new label; device UI verified: dashboard header and About identity line render "FleetPulse - Smart Vehicle Management" without layout breakage (screenshots `.opencode/screenshots/rename-dashboard.png`, `rename-about.png`). Unit tests not run — no test-covered logic changed (string resource + one UI literal).
- **Docs updated:** `CHANGELOG.md` ([Unreleased] → Changed), this ledger
- **Outstanding risks / notes:** dashboard header now wraps to 3 lines at `headlineMedium` (acceptable; may tighten later if user wants). Launcher label is long and may truncate on the home screen. GitHub repo name itself (tejasmachchhar/FleetPulse) not renamed — needs owner action on GitHub; all hardcoded URLs stay valid. `DiagnosticReport` metadata now carries the full title via `app_name` (intended).

### AGENT-20261202-SHOTS-01 — Real device screenshots + enriched demo dataset
- **Agent/session:** OpenCode Mobile session (screenshots/docs)
- **Status:** Completed
- **Started:** 2026-12-02 (UTC)
- **Completed:** 2026-12-03 (UTC)
- **Branch:** `main`
- **Base commit:** `119b01e`
- **Files in scope:** `app/src/main/java/com/fleetpulse/app/domain/SampleData.kt`,
  `app/src/main/java/com/fleetpulse/app/ui/screens/DataManagementScreen.kt`,
  `app/src/test/java/com/fleetpulse/app/data/backup/BackupManagerTest.kt`
  (fixture-size assertion only), `scripts/capture-screenshots.sh`,
  `docs/screenshots/**` (new), `README.md`, `docs/DEVELOPMENT.md`,
  `docs/CODEBASE_INDEX.md`, `docs/FEATURE_REGISTRY.md`, `CHANGELOG.md`,
  this ledger.
- **Objective:** capture genuine FleetPulse screenshots from the POCO F5
  (release-signed build installed with `install -r`, no data clear), enrich
  the bundled sample dataset so the demo covers the built feature set, and
  decorate the README with a hero strip and gallery.
- **Constraints:** keep every calculation pinned by `CalcEngineTest` and
  `VerificationSuite` unchanged (Vh1/Vh2/Vh3 records untouched; new records
  are additive and non-EV so `evDistance` stays 254.0 km); synthetic data
  only; no personal data in images; explicit-path staging.
- **Latest commit:** `0a38223` — `docs: add real app screenshots and decorate README`
- **Tests/verification:** `:app:testDebugUnitTest` — 200 tests, 0 failures
  (re-run 2026-12-03 after the final sample-data wording fix);
  `:app:assembleRelease` with the release keystore — green; installed over
  the existing app with `adb install -r` (data preserved); in-app
  Calculation Verification — 30/30; 16 genuine screenshots captured on the
  POCO F5, each 540×1200 PNG and ≤198 KB (2.6 MB total); README links checked
  against the files on disk.
- **Outstanding risks / notes:** the device demo dataset still contains the
  pre-wording sample remarks for Vh4/Vh5 (the committed source has the
  corrected petrol labels); reload sample data after the next install to
  refresh visible text. Screenshot capture settings (animations, DND,
  stay-awake) were restored afterwards. The phone was picked up mid-task, so
  automation stopped and the user's foreground app was left untouched.

### AGENT-20261202-REL-550 — Release FleetPulse 5.5.0
- **Agent/session:** OpenCode Mobile session (release follow-up to AGENT-20261202-CHUNK9)
- **Status:** Completed
- **Started:** 2026-12-02 01:40 (UTC)
- **Branch:** `main`
- **Files in scope:** `app/build.gradle.kts`, `CHANGELOG.md`, `README.md`,
  `docs/development/RELEASE_HISTORY.md`, this ledger
- **Objective:** publish the committed Chunk 9 work as a signed, versioned
  release (versionCode 16 / versionName 5.5.0) with APK, AAB and checksums.
- **Depends on:** `AGENT-20261202-CHUNK9`.
- **Latest commit:** `5213643` — chore(release): version 5.5.0; tag `v5.5.0`
  points at `5213643dc24a837b0d287ee0861c507ddce66538`.
- **Tests/verification:** `./scripts/verify.sh` — 200 tests, lint and debug APK
  green. `:app:lintRelease :app:assembleRelease :app:bundleRelease` with the
  release keystore — green; APK signer `CN=FleetPulse Release`
  (`SHA-256 eb501a2d…b9bb1`). Release workflow run `46789893664` — success;
  GitHub Release `v5.5.0` published with `FleetPulse-5.5.0-release.apk`
  (2,641,281 bytes), `.aab` and `SHA256SUMS`. On-device post-release check:
  About shows `FleetPulse 5.5.0 (versionCode 16) · release build`, and the
  manual check fetched the new release and reported "You're up to date
  (5.5.0)" against "latest stable release v5.5.0". No FATAL/ANR.
- **Docs updated:** `CHANGELOG.md` (dated 5.5.0 section; stale unreleased
  entries moved to the versions that shipped them), `README.md` verification
  status, `docs/development/RELEASE_HISTORY.md`, this ledger.
- **Outstanding risks / notes:** the release workflow emitted only the existing
  Gradle 8.9 end-of-life annotation (non-blocking). Tag `v5.5.0` is immutable;
  ship 5.5.1 for fixes. Schema (v5), backup format (v4) and calculation rules
  are unchanged from 5.4.0.

### AGENT-20261202-CHUNK9 — Chunk 6/7/8 gap closure + Chunk 9 (trip estimate)
- **Agent/session:** OpenCode Mobile session (roadmap continuation)
- **Status:** Completed (commit `79b8d1a`; push pending user authorization)
- **Started:** 2026-12-02 (late, UTC)
- **Branch:** `main`
- **Files in scope:**
  - new: `domain/EntryDefaults.kt`, `domain/TripEstimator.kt`,
    `ui/screens/TripPlanScreen.kt`, `test/.../EntryDefaultsTest.kt`,
    `test/.../TripEstimatorTest.kt`, `test/.../AiCalibrationPromptTest.kt`
  - update: `data/prefs/AppPreferences.kt`, `ui/MainViewModel.kt`,
    `ui/screens/QuickEntryScreen.kt`, `ui/screens/VehicleSetupWizard.kt`,
    `ui/screens/AboutScreen.kt`, `ui/screens/CalibrationScreen.kt`,
    `ui/screens/MoreScreen.kt`, `MainActivity.kt`
  - docs: `CHANGELOG.md`, `README.md`, `docs/FEATURE_REGISTRY.md`,
    `docs/CODEBASE_INDEX.md`, `docs/ARCHITECTURE.md`,
    `docs/CALCULATION_LOGIC.md`, `docs/DEVELOPMENT.md`, `docs/USER_GUIDE.md`,
    this ledger
  - docs review only: `docs/FEATURE_REGISTRY.md` status column,
    `docs/CODEBASE_INDEX.md` test table
- **Objective:** close the Chunk 6 (P1.4 default tariff, P1.6 filter↔entry
  vehicle sync), Chunk 7 (P1.2 pinned wizard summary, BUG-12 category-change
  confirmation) and Chunk 8 (P1.11 star & share) gaps found in the roadmap
  audit, then implement Chunk 9 (pre-trip estimate + AI calibration prompt from
  the nominal pack voltage).
- **Depends on:** `AGENT-20261130-DOCS-01` (docs system) — reviewed status only.
- **Latest commit:** `79b8d1a` — feat: trip estimate, quick-entry defaults,
  wizard category guard and star/share (24 files, +1413/−50).
- **Tests/verification:** `:app:testDebugUnitTest` — 200 tests, 0 failures;
  `:app:lintDebug :app:assembleDebug` and
  `:app:assembleRelease` (release keystore) — green.
  Device smoke on POCO F5 (release APK over 5.4.0 data): More → Trip estimate
  shows plug/battery energy, ₹ cost, verified basis, 16.2% SoC, battery energy
  left and **Enough charge**; switching to the petrol SP 125 shows the named
  missing-inputs state; About shows **You're up to date (5.4.0)**, the star
  card and a working Share sheet with the expected text; wizard pinned summary
  (`Two-Wheelers · Ather Energy Limited`) and the category-change dialog
  (names the manufacturer to be cleared; Confirm applies, Cancel keeps);
  Quick Entry opened on Reo (last saved vehicle) and the default-tariff
  checkbox appeared after typing a price. No FATAL/ANR.
  Screenshot: `.opencode/screenshots/chunk9-trip-estimate.png`.
- **Docs updated:** `CHANGELOG.md`, `README.md`, `docs/FEATURE_REGISTRY.md`,
  `docs/CODEBASE_INDEX.md`, `docs/ARCHITECTURE.md`,
  `docs/CALCULATION_LOGIC.md`, `docs/DEVELOPMENT.md`, `docs/USER_GUIDE.md`,
  `docs/development/DECISION_LOG.md` (D-013, D-014), this ledger.
- **Outstanding risks / notes:** schema, backup format and calculation rules are
  unchanged. D18/D20 remain deferred. `TripEstimator` is a planning estimate
  and must never be labelled as a measurement in UI copy. The first attempt to
  tap the category dialog's confirm during its enter animation was swallowed by
  the system and treated as a dismiss; tapping after the dialog settled applied
  the change — no code defect, but worth knowing for device tests.

### AGENT-20261130-DOCS-01 — Documentation modernization & multi-agent coordination system
- **Agent/session:** OpenCode Mobile session (documentation task, GLM agent)
- **Status:** Completed
- **Started:** 2026-11-30 (morning, UTC; device-local)
- **Branch:** `main`
- **Files in scope (docs only — no app source):**
  - new: `docs/development/AGENT_WORKFLOW.md`, `AGENT_TASK_LEDGER.md`,
    `FILE_OWNERSHIP.md`, `DECISION_LOG.md`, `RELEASE_HISTORY.md`,
    `DOCUMENTATION_MAP.md`, `docs/FEATURE_REGISTRY.md`, `docs/CODEBASE_INDEX.md`
  - update: root `AGENTS.md`, `docs/ARCHITECTURE.md`, `docs/DEVELOPMENT.md`,
    `docs/RELEASE_PROCESS.md`, `docs/DATABASE_SCHEMA.md`, `README.md`
    (factual drift fixes only), `CHANGELOG.md` (`Unreleased`)
- **Objective:** audit all documentation; fix contradictions with the current
  code (backup v4, INTERNET permission, test count 134, version 5.3.1); add a
  feature registry, codebase index, decision log, release history, and the
  multi-agent coordination workflow (this directory).
- **Depends on:** —
- **Latest commit:** `2230bcd` — docs: add multi-agent coordination system,
  feature registry and codebase index (15 files, +1196/−36; committed after
  user approval; ledger hash update follows in the next commit)
- **Tests/verification:** documentation-only. Validation completed: (1) all
  relative Markdown links across every tracked `.md` resolve; (2) referenced
  file paths in the new/edited docs exist (remaining "missing" matches are
  intentional placeholders/globs/planned directories); (3) commands cross-checked
  against `scripts/verify.sh`, `.github/workflows/android-ci.yml`, and
  `app/build.gradle.kts`; (4) test count 134 confirmed by counting `@Test`
  annotations; (5) `git status` showed only this task's files before and after
  staging.
- **Docs updated:** all files listed above (this ledger included).
- **Outstanding risks / notes:**
  - During this session, another agent committed `cd6fb70` (calibration
    replacement + tariff coverage), `dfd94dc` (docs), and `ead42c4`
    (release 5.3.1); tag `v5.3.1` appeared mid-session. Docs were written
    against `HEAD = ead42c4`.
  - Docs-only task: no Kotlin/XML/Gradle files were modified.
  - README's roadmap line about a signed release pipeline was left untouched —
    whether signing secrets are configured in GitHub repo settings cannot be
    verified from the repository alone.

### AGENT-20261201-UPD-01 — Chunk 8: app update check
- **Agent/session:** OpenCode Mobile session (roadmap chunk 8)
- **Status:** Completed
- **Started:** 2026-12-01 (device-local)
- **Branch:** `main`
- **Files in scope:**
  - new: `app/src/main/java/com/fleetpulse/app/data/update/AppUpdate.kt`
  - new: `app/src/main/java/com/fleetpulse/app/data/update/AppUpdateRepository.kt`
  - `app/src/main/java/com/fleetpulse/app/support/SupportConfig.kt`
  - `app/src/main/java/com/fleetpulse/app/ui/MainViewModel.kt`
  - `app/src/main/java/com/fleetpulse/app/MainActivity.kt`
  - `app/src/main/java/com/fleetpulse/app/ui/screens/AboutScreen.kt`
  - `app/src/main/java/com/fleetpulse/app/ui/screens/MoreScreen.kt`
  - new tests: `app/src/test/java/com/fleetpulse/app/data/update/AppVersionTest.kt`,
    `UpdateMetadataParserTest.kt`, `AppUpdateRepositoryTest.kt`
  - `app/src/test/java/com/fleetpulse/app/data/repo/VehicleCatalogSearchTest.kt`,
    `VehicleReferenceRepositoryTest.kt` (dataset expectations updated to batch 4)
  - `CHANGELOG.md`, `README.md`, `PRIVACY.md`, `docs/ARCHITECTURE.md`,
    `docs/DATABASE_SCHEMA.md`, `docs/USER_GUIDE.md`, `docs/DEVELOPMENT.md`,
    `docs/FEATURE_REGISTRY.md`, `docs/CODEBASE_INDEX.md`, this ledger
- **Objective:** check the installed version against the latest stable GitHub
  release, with explicit up-to-date / update-available / offline / unavailable /
  invalid-metadata states, throttled checks, and a validated link to the
  official release page. No automatic download or install.
- **Depends on:** AGENT-20261201-GIT-01 (clean CI baseline)
- **Latest commit:** `4ff8764` — `feat(update): check the latest stable GitHub release`
- **Tests/verification:** 171 JVM tests pass (30 new); `:app:lintDebug` and
  `:app:assembleDebug` pass. Release build (`:app:assembleRelease`, release key)
  installed over the existing 5.4.0 install with data preserved. Device smoke:
  More → About → App updates showed "You're up to date (5.4.0)" against the real
  GitHub release `v5.4.0`; the manual **Check for updates** action completed with
  no FATAL/ANR. Screenshot: `.opencode/screenshots/chunk8-app-update.png`.
- **Docs updated:** CHANGELOG, README, PRIVACY, ARCHITECTURE, DATABASE_SCHEMA,
  USER_GUIDE, DEVELOPMENT, FEATURE_REGISTRY, CODEBASE_INDEX, this ledger.
- **Outstanding risks / notes:** update checks remain optional and throttled; the
  app stays fully usable offline. The About screen's old "no INTERNET permission"
  claim was corrected. Pushed to `origin/main` as `c516ffe`; GitHub Android CI run
  `46774424190` passed (asset validation, 171 JVM tests, lint, and assemble).

### AGENT-20261203-README-01 — Repository README refresh & screenshot showcase
- **Agent/session:** OpenCode Mobile session (README/docs)
- **Status:** Completed
- **Started:** 2026-12-03 (UTC)
- **Completed:** 2026-12-03 (UTC)
- **Branch:** `main`
- **Base commit:** `c452df4`
- **Files in scope:** `README.md` (only), `docs/development/AGENT_TASK_LEDGER.md` (this entry)
- **Objective:** Refresh the README to match the product-intent brief: broaden the overview beyond two-wheelers to all vehicle types, reorganize Key Features by capability (EV / ICE / multi-vehicle comparison / maintenance / analytics) with concise bullets, refine the offline claim to reflect optional anonymous network checks, align the table of contents, and keep all 16 existing genuine screenshots embedded with valid relative paths.
- **Depends on:** —
- **Latest commit:** `244cd2d` — docs(readme): refresh FleetPulse README with capability-based features and accurate offline framing
- **Tests/verification:** manual link/anchor/path validation against repo; all 16 screenshot paths exist; every TOC anchor matches its heading; no build required (docs-only)
- **Docs updated:** `README.md`
- **Outstanding risks / notes:** preserved all existing verified sections (tech stack, install, verification, contributing, license, disclaimer); did not touch app source, screenshots, or unrelated files; staged only `README.md`; not pushed.

### AGENT-20261211-CHUNK1 — Usage logging & calculation integrity (Chunk 1)
- **Agent/session:** OpenCode Mobile session (Chunk 1 implementation)
- **Status:** Completed (pending commit record)
- **Started:** 2026-12-11 (UTC)
- **Branch:** `main`
- **Files in scope:**
  - `app/src/main/java/com/fleetpulse/app/data/db/Entities.kt`, `FleetDatabase.kt`, `app/schemas/` (schema v6)
  - `app/src/main/java/com/fleetpulse/app/FleetPulseApp.kt` (migration registration)
  - `app/src/main/java/com/fleetpulse/app/domain/` — `CalcEngine.kt`, new `BatterySoc.kt`, `VehicleSpecs.kt`, `UsageImport.kt`, `EntryDefaults.kt`
  - `app/src/main/java/com/fleetpulse/app/data/backup/BackupManager.kt`
  - `app/src/main/java/com/fleetpulse/app/data/repo/FleetRepository.kt`
  - `app/src/main/java/com/fleetpulse/app/ui/MainViewModel.kt`
  - `app/src/main/java/com/fleetpulse/app/ui/screens/QuickEntryScreen.kt`, `UsageLogScreen.kt`, new `UsageImportDialog.kt`
  - `app/src/main/java/com/fleetpulse/app/MainActivity.kt` (Usage Log host signature)
  - tests under `app/src/test/java/com/fleetpulse/app/`
  - `docs/DATABASE_SCHEMA.md`, `docs/CALCULATION_LOGIC.md`, `docs/FEATURE_REGISTRY.md`, `docs/CODEBASE_INDEX.md`, `docs/ARCHITECTURE.md`, `docs/USER_GUIDE.md`, `README.md`, `CHANGELOG.md`, this ledger
- **Objective:** Chunk 1 only — optional battery % inputs, Ride Only exclusion from efficiency/cost calculations, latest-tariff unit-price prefill, vehicle-specific plausible-range validation, and a local JSON usage-log bulk import. No Chunk 2 work.
- **Depends on:** —
- **Latest commit:** `66b84f39556d3befcd837ce27e793a355de91d63` — `feat(app): usage logging and calculation integrity (Chunk 1)`
- **Tests/verification:**
  - `:app:testDebugUnitTest` — 230 tests, 0 failures
  - `:app:lintDebug :app:assembleDebug` — green
  - New suites: `BatterySocTest` (6), `VehicleSpecsTest` (6), `UsageImportTest` (9), `RideOnlyExclusionTest` (4), `TariffPrefillTest` (4); `BackupManagerTest` +1
- **Docs updated:** schema v6 / backup v5, calculation semantics, feature registry, codebase index, architecture test count, user guide, README and changelog
- **Outstanding risks / notes:** schema v6 migration is additive (two nullable SoC columns); backup format bumps to v5 and keeps reading v1–v5. `maxPlausibleDistance` remains only as a documented fallback when reference/vehicle specs are missing. No automated Room migration test and no on-device pass in this session; JVM/lint/build verification only.

### AGENT-20261211-CHUNK2 — Dashboard & analytics enhancements (Chunk 2)
- **Agent/session:** OpenCode Mobile session (Chunk 2 implementation)
- **Status:** Completed
- **Started:** 2026-12-11 (UTC)
- **Branch:** `main`
- **Base commit:** `3d9136e5c1395749fcffba987381f7edc7a8af63`
- **Files in scope:**
  - `app/src/main/java/com/fleetpulse/app/data/db/Entities.kt`, `FleetDatabase.kt`, `app/schemas/` (schema v7: reserve events, calibration timestamp, low-efficiency threshold)
  - `app/src/main/java/com/fleetpulse/app/FleetPulseApp.kt` (migration registration)
  - `app/src/main/java/com/fleetpulse/app/domain/` — new `BatteryHealth.kt`, `ReserveMileage.kt`, `EfficiencyAlert.kt`, `NextEventPrediction.kt`; `CalcEngine.kt`
  - `app/src/main/java/com/fleetpulse/app/data/backup/BackupManager.kt`, `data/repo/FleetRepository.kt`
  - `app/src/main/java/com/fleetpulse/app/ui/MainViewModel.kt`, `MainActivity.kt`
  - `app/src/main/java/com/fleetpulse/app/ui/screens/` — `DashboardScreen.kt`, `DashboardInsights.kt` (SoH, reserve dialog, BEP explainer, next-event and hint cards), `SettingsScreen.kt` (threshold)
  - tests under `app/src/test/java/com/fleetpulse/app/` (`Chunk2InsightsTest`, `BackupManagerTest`)
  - `docs/CALCULATION_LOGIC.md`, `docs/DATABASE_SCHEMA.md`, `docs/FEATURE_REGISTRY.md`, `docs/CODEBASE_INDEX.md`, `docs/ARCHITECTURE.md`, `docs/USER_GUIDE.md`, `docs/development/FILE_OWNERSHIP.md`, `README.md`, `CHANGELOG.md`, this ledger
- **Objective:** Chunk 2 only — SoH monitoring (honest confidence/insufficient states), BEP explainer reusing the existing formula, reserve-to-reserve mileage tracking, low-efficiency maintenance alert, and expected next refuel/charge date. No Chunk 3 work.
- **Depends on:** `AGENT-20261211-CHUNK1`
- **Latest commit:** `e3bd437` — `feat(dashboard): add SoH, BEP explainer, reserve mileage and next-event insights`
- **Tests/verification:**
  - `./gradlew --no-daemon :app:testDebugUnitTest` — 249 tests across 25 files, 0 failures (new `Chunk2InsightsTest` 17 tests; `BackupManagerTest` 19)
  - `./gradlew --no-daemon :app:lintDebug :app:assembleDebug` — green; lint warnings are pre-existing (GradleDependency, ModifierParameter, PluralsCandidate)
  - Schema `app/schemas/.../7.json` inspected against `MIGRATION_6_7` SQL (columns, default `20.0`, indices, FKs match)
  - No instrumented tests and no on-device pass in this session; Compose cards are compile-verified only
- **Docs updated:** `CALCULATION_LOGIC.md` (SoH, reserve, alert, prediction semantics), `DATABASE_SCHEMA.md` (v7 + migration), `FEATURE_REGISTRY.md`, `CODEBASE_INDEX.md`, `ARCHITECTURE.md` (test count), `USER_GUIDE.md`, `README.md`, `CHANGELOG.md`, `development/FILE_OWNERSHIP.md`, this ledger
- **Outstanding risks / notes:** SoH is estimated only from metered wide charge cycles with dashboard SoC; voltage/OCV alone cannot measure capacity and stays unavailable. Reserve-to-reserve is an alternative estimate and never mixed into full-to-full totals. `calibration_points.recordedAt` is null on pre-v7 rows and the card shows "Not recorded" rather than inventing a time. No Room migration instrumentation test exists; migration correctness rests on schema/migration inspection. Prediction quality depends on log freshness; stale or irregular logs fall back to rough or unavailable states.

<!-- Register new tasks above this line. -->

### AGENT-20261223-SYNC-01 — Release 2: Personal Cloud Data Synchronization
- **Agent/session:** OpenCode Mobile session (Release 2 Firestore sync implementation)
- **Status:** Completed
- **Started:** 2026-12-23 (UTC)
- **Completed:** 2026-12-23 (UTC)
- **Branch:** `main`
- **Base commit:** `66769805a4ee47e33e71890e25d368e2a2626631`
- **Files in scope:**
  - schema/sync: `data/db/Entities.kt` (add `SyncRecord`), `FleetDatabase.kt` (v9 migration + sync DAO), `app/schemas/` (9.json), `data/sync/**` (new)
  - Firestore boundary: `data/cloud/**` (real cleaner + Firestore sync gateway)
  - repository/backup: `data/repo/FleetRepository.kt`, `data/backup/BackupManager.kt` (sync metadata in backup)
  - app wiring/UI: `FleetPulseApp.kt`, `MainViewModel.kt`, `MainActivity.kt`, `ui/screens/AccountScreen.kt`, `MoreScreen.kt`, `DataManagementScreen.kt`, `notifications/ReminderWorker.kt` read-only if needed
  - security/tooling: `firestore.rules`, `firestore.indexes.json`, `firebase.json` (rules tests config)
  - tests: `app/src/test/java/com/fleetpulse/app/data/sync/**`, auth tests if interfaces extend, `app/src/androidTest/**` migration test, rules tests under `firestore-tests/`
  - docs: `docs/CLOUD_SYNC.md` (new), `docs/FIREBASE_SETUP.md`, `docs/DATABASE_SCHEMA.md`, `docs/ARCHITECTURE.md`, `docs/FEATURE_REGISTRY.md`, `docs/CODEBASE_INDEX.md`, `docs/VERIFICATION.md`, `docs/USER_GUIDE.md`, `docs/DEVELOPMENT.md`, `PRIVACY.md`, `SECURITY.md`, `CHANGELOG.md`, `README.md`, `docs/development/DECISION_LOG.md`, `docs/development/DOCUMENTATION_MAP.md`, this ledger
- **Objective:** Release 2 only — personal cloud synchronization for Release 1's optional Google account: Room remains local source of truth; documented entity mapping; stable sync IDs and metadata with additive Room v9 migration; initial guest-to-account merge decision; offline pending queue; WorkManager background sync with retry; incremental Firestore pull/push with conflict policies, tombstones and idempotent retries; account isolation/sign-out/account switch safeguards; real Firestore account-data cleaner; production Firestore rules + tests; Account sync UI; JVM tests with test doubles/emulator where tooling permits. No multi-user vehicle sharing.
- **Depends on:** `AGENT-20261223-AUTH-01`
- **Latest commit:** `0f27b82`
- **Tests/verification:**
  - `./scripts/verify.sh` (`:app:testDebugUnitTest :app:lintDebug :app:assembleDebug`) — BUILD SUCCESSFUL (2026-12-23): 384 JVM tests across 42 files, 0 failures/errors/skipped; lint 0 errors; debug APK built.
  - `ANDROID_SERIAL=emulator-5554 ./gradlew --no-daemon :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.fleetpulse.app.data.db.MigrationTest` — BUILD SUCCESSFUL (2026-12-23): 4/4 tests passed (v7→v8, v6→v8, v8→v9, v7→v9).
  - Firestore emulator rules suite `firestore-tests/rules.test.js` via `NODE_PATH=/tmp/opencode/ftest/node_modules /tmp/opencode/ftest/node_modules/.bin/firebase emulators:exec --only firestore --project demo-fleetpulse --config firebase.json "node --test firestore-tests/rules.test.js"` — 11/11 passed (2026-12-23), `firebase-tools` 13.35.1.
- **Docs updated:** `docs/CLOUD_SYNC.md` (new), `firestore-tests/README.md`, `docs/FIREBASE_SETUP.md`, `docs/DATABASE_SCHEMA.md`, `docs/ARCHITECTURE.md`, `docs/FEATURE_REGISTRY.md`, `docs/CODEBASE_INDEX.md`, `docs/VERIFICATION.md`, `docs/USER_GUIDE.md`, `docs/DEVELOPMENT.md`, `PRIVACY.md`, `SECURITY.md`, `CHANGELOG.md`, `README.md`, `docs/development/DECISION_LOG.md` (D-016), `docs/development/DOCUMENTATION_MAP.md`, this ledger.
- **Outstanding risks / notes:** `app/google-services.json` remains absent/ignored; real Firestore sync, real sign-in/session/deletion, multi-device/conflict runtime behavior, and rules deployment cannot be runtime-verified without the user's Firebase project. Rules/sync tests use test doubles and local tooling where possible. Firestore rules pass local emulator tests only. Room is a documented single device-level cache (not per-account encryption) and tombstones are retained indefinitely. No production release or push.

### AGENT-20270101-README-02 — Filex-inspired visual README overhaul
- **Agent/session:** OpenCode session (phone-hosted POCO F5, 2027-01-01, README visual overhaul)
- **Status:** Completed — docs commit `139c0aa`; no push
- **Started:** 2027-01-01 (UTC); completed 2027-01-01 (UTC)
- **Branch:** `main` (baseline `1e6533e`)
- **Files in scope:** `README.md`; new `docs/readme/*.svg` (hero, download/guide buttons, 8 feature tiles); `docs/development/DOCUMENTATION_MAP.md`; `docs/development/AGENT_TASK_LEDGER.md`. Excludes app source, Gradle, and `CHANGELOG.md` (avoid overlap with in-flight `AGENT-20270101-UPGRADE-01`).
- **Objective:** add an animated SVG hero, custom CTA buttons and clickable animated feature tiles, and restructure README into a scannable filex-style layout while preserving all existing links, anchors and screenshot-gallery deep links; fix stale release info (v5.14.0 → v5.16.0).
- **Depends on:** —
- **Latest commit:** `139c0aa` — `docs(readme): visual filex-style overhaul with animated SVG artwork` (README, 11 SVGs, DOCUMENTATION_MAP); this ledger close-out is a follow-up docs commit.
- **Tests/verification:** all 11 SVGs parse as XML; all 11 include `prefers-reduced-motion` CSS; README relative targets exist; heading anchors resolve; all 16 screenshot files and all 16 gallery deep links referenced; docs-only so no Gradle build. Visual render inspection not performed locally (no SVG rasterizer/browser on the phone); preview on GitHub after push.
- **Docs updated:** `README.md`, `docs/readme/` (11 SVG files), `docs/development/DOCUMENTATION_MAP.md`, this ledger.
- **Outstanding risks / notes:** `AGENT-20270101-UPGRADE-01` has uncommitted app/docs changes on the same tree and claims `README.md`/`CHANGELOG.md`/`docs/**` as possible scope; its files were not staged. `CHANGELOG.md` intentionally left untouched to avoid overlap. Its pre-existing ledger entry remains uncommitted in the working tree; only this entry was staged/committed. README artwork only appears on GitHub after pushing `main` (needs authorization).

---

## Completed / Archived

### AGENT-20261231-ANALYTICS-07 — Milestone 7: refill & charging history analytics
- **Agent/session:** OpenCode session (phone-hosted, 2026-12-31, Milestone 7 analytics)
- **Status:** Completed — implemented, documented, and committed locally at `268d173`; no version bump, tag, push, release, or rules deployment (this ledger close-out is a follow-up docs commit)
- **Started:** 2026-12-31 (UTC); completed 2026-12-31 (UTC)
- **Branch:** `main` (baseline `c830630` after published v5.13.0)
- **Files in scope / changed:**
  - new: `app/src/main/java/com/fleetpulse/app/domain/HistoryAnalytics.kt`
  - new: `app/src/main/java/com/fleetpulse/app/ui/screens/AnalyticsScreen.kt`
  - new: `app/src/test/java/com/fleetpulse/app/domain/HistoryAnalyticsTest.kt`
  - update: `app/src/main/java/com/fleetpulse/app/data/prefs/AppPreferences.kt`, `ui/MainViewModel.kt`, `MainActivity.kt`, `ui/screens/MoreScreen.kt`, `ui/screens/AnalysisScreen.kt`
  - docs: `CHANGELOG.md`, `docs/FEATURE_REGISTRY.md`, `docs/USER_GUIDE.md`, `docs/CALCULATION_LOGIC.md`, `docs/ARCHITECTURE.md`, `docs/CODEBASE_INDEX.md`, `docs/DEVELOPMENT.md`, `docs/VERIFICATION.md`, `docs/development/DOCUMENTATION_MAP.md`, `docs/development/DECISION_LOG.md` (D-023), this ledger
- **Objective:** implement Milestone 7: dedicated refill/charging history analytics screen adapted to the selected vehicle's energy type, comparative daily energy/fuel added vs consumed chart using existing full-to-full interval rules, EV/ICE-specific summary cards, chronological date-grouped session feed separating charging/refuelling from usage/discharging, honest battery metadata limits (no invented power/temperature/quality), filter/customization sheet (Last 10 days / Last 30 days / Last 6 months / All time; session types; visible metadata) persisted locally in DataStore, and analytics integrity (no duplicates, incomplete excluded from totals, missing values preserved, measured vs estimated distinction, no partial-charge cycle simplification, no historical rewrite). No schema/backup/sync/rules changes.
- **Depends on:** published `v5.13.0` baseline
- **Latest commit:** `268d173` — `feat(analytics): add Milestone 7 history analytics` (local commit only, not pushed)
- **Tests/verification:** Full JVM suite passed on 2026-12-31 with `./gradlew --no-daemon --max-workers=1 -Dorg.gradle.jvmargs="-Xmx1024m -Dfile.encoding=UTF-8" :app:testDebugUnitTest`: **541 tests across 53 files**, 0 failures/errors/skipped, including new `HistoryAnalyticsTest` (10). `:app:lintDebug` passed: **0 errors / 29 warnings** (`BUILD SUCCESSFUL in 6m 40s`). `:app:assembleDebug` passed: debug APK **27,300,949 bytes** (version unchanged `5.13.0` / versionCode 26). Commands were run individually with reduced Gradle heap because combined default-heap runs repeatedly lost the phone-hosted agent session; `./scripts/verify.sh` was not rerun after the Milestone 7 edits. `git diff --check` clean and 238 changed-doc relative Markdown links checked with 0 broken. **Not run:** device/Compose UI pass for the analytics screen, chart, bottom sheet and local preference persistence; connected migration or rules tests (no schema/rules changes). No version bump, tag, push, release, APK install, uninstall/data clear, or rules deployment.
- **Docs updated:** `CHANGELOG.md` (`[Unreleased]` feature/verification entry), `docs/FEATURE_REGISTRY.md` (unreleased summary, feature row, test/known-gap updates), `docs/USER_GUIDE.md` (unreleased milestone note and History analytics section), `docs/CALCULATION_LOGIC.md` (analytics ranges, dedupe, additions, closed-interval consumption allocation, efficiency, equivalent cycles, health/wear reuse, feed, local preferences), `docs/ARCHITECTURE.md` (`analytics` route, `HistoryAnalyticsEngine`, local-only prefs, test counts), `docs/CODEBASE_INDEX.md` (new files/route/ViewModel row/tests, 541/53), `docs/DEVELOPMENT.md` (layout/storage/domain/test counts), `docs/VERIFICATION.md` (M7 scope/evidence, inventory 541/53, `HistoryAnalyticsTest` row, acceptance row), `docs/development/DECISION_LOG.md` (D-023), `docs/development/DOCUMENTATION_MAP.md` (audit row), this ledger.
- **Outstanding risks / notes:** inspect codebase confirms no start/end session timestamps, duration, charging power, peak temperature or charging quality fields exist; do not fabricate them. Consumption is allocated only from closed verified full-to-full intervals; open intervals remain added-only until closed. Local DataStore display preferences only; no schema migration, backup format change, sync payload change, rules deployment, version bump, tag, push or release. No device/Compose UI pass yet; published `v5.13.0` and older tags/assets untouched.

### AGENT-20261230-README-01 — Restructure README for clarity and user guidance
- **Agent/session:** OpenCode (phone-hosted session `ses_d390c211cffeBhbM94eJ3Qp6x6`, README overhaul, user-authorized push to `main`)
- **Status:** Completed — README restructured, validated and pushed to `main` in `33e852e`; changelog and this ledger updated.
- **Started:** 2026-12-30 (UTC); completed 2026-12-30 (UTC)
- **Branch:** `main` (baseline `d61d739a6e450899bb54212ead1c8e8e6886b920`; ledger registration `09f4e489d7f135184146b03602e177bc98dfc8fb`; README + changelog commit `33e852ef25f79bef6b28a42b128190c7f235cd1c`)
- **Files in scope:** `README.md`, `CHANGELOG.md` (`[Unreleased]` docs note only), `docs/development/AGENT_TASK_LEDGER.md`
- **Objective:** restructure `README.md` into a concise, scannable, user-first guide (~1,300–1,500 words): hero with CTAs, "What is FleetPulse?", one unified screenshot section, Download & first run with a 3-bullet "What's new", short feature groups, a common-tasks/FAQ table, condensed "How the numbers work", privacy at a glance, compact tech stack, build/contribute/docs, and license/disclaimer. Move release-engineering detail to existing `CHANGELOG.md`, `docs/VERIFICATION.md` and `docs/development/RELEASE_HISTORY.md` links without losing information, and keep all 16 screenshot links/filenames and every doc link valid.
- **Depends on:** — (follows `AGENT-20261230-SHOTS-01`)
- **Latest commit:** `33e852ef25f79bef6b28a42b128190c7f235cd1c` (`33e852e` — `docs(readme): restructure README for clearer guidance`); registration `09f4e48`; this ledger close-out is a follow-up docs commit.
- **Tests/verification:** Documentation-only change (no app code, tests, screenshots or release assets changed), so no Gradle build was required. Metrics old → new: visible text words 3,415 → 1,625 all-inclusive (1,521 with the collapsed 12-shot gallery excluded); raw `wc -w` 3,815 → 2,112; source lines 299 → 332; longest source line 4,297 → 233 chars (gallery/badge HTML attribute lines remain naturally longer); the 4,297-char release-status wall is gone. All 16 screenshots are still referenced unchanged, each twice (href + image src), in one `## Screenshots` section: 4 featured + 12 in the existing three groups inside one `<details>`. 36 relative documentation links and 4 in-repo anchors resolve against the repository tree (`docs/DEVELOPMENT.md#build-and-verify`, `docs/VERIFICATION.md#screenshots-and-capture-procedure`, `docs/CALCULATION_LOGIC.md#verification-reference-values`); external links are unchanged release/CI/badge/repo URLs plus the GitHub Releases list. GitHub's GFM Markdown API (gfm mode, repo context) rendered 8 tables (4 HTML galleries + 4 Markdown tables), 16 screenshot images, 16 screenshot anchors and the `<details>` block intact, with no leftover `**` markers, unrendered table syntax or escaped raw HTML. Stale-claim scan found no 5.5.0/5.6.0/v5.11.0 references, old workflow IDs or internal milestone labels; version facts match 5.12.0 (versionCode 25, Room v13 / `app_settings.reservePercent`, backup v8, reserve 15% default / 0–50%). README was byte-verified against remote `main` after the commit; rendered HTML was saved locally only for inspection (not committed).
- **Docs updated:** `README.md` (full restructure: hero + CTA row, 6 badges, short "What is FleetPulse?", unified screenshot gallery with 5.12.0 debug-build provenance, "Download & first run" with 3-bullet "What's new in 5.12.0" and three-step setup, 5 short feature groups, 9-row "Common tasks" table, 5-row "How the numbers work" summary + link, "Privacy at a glance", 7-row "Tech stack", "Build, contribute & docs" quickstart + trimmed doc table, "License & disclaimer"); `CHANGELOG.md` (new `[Unreleased]` Changed bullet describing the README reorganisation); `docs/development/AGENT_TASK_LEDGER.md` (this entry).
- **Outstanding risks / notes:** The collapsed gallery text and HTML markup are excluded from the 1,521-word open-page count; counting collapsed captions too gives 1,625 visible words, slightly above the nominal 1,300–1,500 target but still ~half the previous 3,415. No visual browser QA was possible in this environment (OpenChamber had no controllable client), so rendering was verified via GitHub's GFM Markdown API rather than a desktop/mobile screenshot; gallery tables keep the same `width="100%"` structure that previously rendered correctly. The screenshots remain 5.12.0 debug-build captures while the download is release-signed — the README provenance line keeps that explicit. Removed README facts (release-engineering/test counts, formula detail, cloud architecture) remain covered by `CHANGELOG.md`, `docs/VERIFICATION.md`, `docs/CALCULATION_LOGIC.md`, `docs/CLOUD_SYNC.md`, `docs/SHARING.md`, `docs/FIREBASE_SETUP.md`, `docs/ARCHITECTURE.md`, `docs/DATABASE_SCHEMA.md`, `docs/FEATURE_REGISTRY.md` and `docs/development/RELEASE_HISTORY.md`, all linked from the trimmed docs table. Phone state untouched by this task.

### AGENT-20261230-SHOTS-01 — Refresh docs screenshots from FleetPulse 5.12.0 on POCO F5
- **Agent/session:** OpenCode (phone-hosted session `ses_d390c211cffeBhbM94eJ3Qp6x6`, screenshot refresh, user-authorized push to `main`)
- **Status:** Completed — all 16 screenshots recaptured from the installed FleetPulse 5.12.0 debug build and pushed to `main` in `d81f5c3`; provenance docs and this ledger updated.
- **Started:** 2026-12-30 12:53 (UTC); completed 2026-12-30 (UTC)
- **Branch:** `main` (baseline `501174e902f6a188253cc8f322700450a9e06ace`; ledger registration `93761d30790546b68f2cee2a787b120ad51a294a`; screenshots + docs commit `d81f5c3bf663f20bcf4b12424d4479f22d453b7b`)
- **Files in scope:** `docs/screenshots/` (the existing 16 `01-*.png` … `16-*.png` files), `README.md` (screenshot provenance/captions), `docs/VERIFICATION.md` (screenshots provenance table and capture notes), `CHANGELOG.md` (verification note), this ledger
- **Objective:** replace the outdated v5.5.0/v5.6.0 gallery images with genuine captures of the installed FleetPulse 5.12.0 (versionCode 25) app on the POCO F5 using only the synthetic `[SAMPLE]` demo dataset; keep all 16 filenames unchanged, downscale to 540×1200 (<250 KB each), and refresh provenance documentation.
- **Depends on:** —
- **Latest commit:** `d81f5c3bf663f20bcf4b12424d4479f22d453b7b` (`d81f5c3` — `docs(screenshots): refresh all 16 screenshots from FleetPulse 5.12.0 debug build`); this ledger close-out is a follow-up docs commit.
- **Tests/verification:** All 16 PNGs in `docs/screenshots/` are genuine `adb exec-out screencap -p` captures from the installed 5.12.0 debug build (versionCode 25, Android 17 build `CP2A.260605.016`, POCO F5 `23049PCD8I`), taken in guest mode with Sample Mode active and only the `[SAMPLE]` demo dataset loaded (16 usage, 12 service, 42 calibration points; no app data, settings, or install state mutated). Capture used `./scripts/capture-screenshots.sh --shot <raw> --serial emulator-5554`, then Pillow downscale 1080×2400 → 540×1200 (LANCZOS) and RGB PNG `optimize=True`: all 16 are RGB 540×1200, 127–196 KB (under 250 KB), and every SHA-256 differs from the previous repo image. Every screen passed uiautomator text/bounds assertions (title plus key labels/values), keyboard-off checks, and a personal-data scan (sample-only vehicles, `Demo …`/`DEMO-…`/`[SAMPLE]` markers, no emails/phones/real plates). `adb logcat -d -s AndroidRuntime:E '*:F'` showed no FATAL/ANR entries for `com.fleetpulse.app` during the capture session. Framing: `04-usage-detail.png` isolates one record via the `CHECK (1)` status filter (5.12.0 renders all calculated fields inline, no expand toggle); `07-analysis.png` shows the Costs tab `Monthly running cost` chart + `Demo EV 1` breakdown; `11-settings.png` shows all five dated `[SAMPLE]` historical tariffs; `14-bug-report.png` has the `UI or layout problem` chip selected locally (nothing typed or submitted); `15-about.png` shows `You're up to date (5.12.0).` and `This build` (`5.12.0 (versionCode 25) · debug build`); `16-verification.png` shows `All checks passed` / `33 of 33 passed`.
- **Docs updated:** `README.md` (provenance paragraph now states 5.12.0 debug build refresh on 2026-12-30; updated alts/captions for `04-usage-detail`, `09-vehicle-setup`, `11-settings`, `15-about`), `docs/VERIFICATION.md` (provenance table all 16 rows = 5.12.0 debug build 2026-12-30; refreshed capture description, downscale pipeline and framing notes per screenshot), `CHANGELOG.md` (new `[Unreleased]` Changed/Verification note), `docs/development/AGENT_TASK_LEDGER.md` (this entry).
- **Outstanding risks / notes:** Screenshots come from the installed **debug** build (5.12.0, versionCode 25), not a release-signed APK; the About screen therefore visibly shows `debug build`. Keep filenames stable so README gallery links stay valid. No app code, schema, backup format, or release assets changed. Phone focus was returned to OpenCode after capture and no dialogs/keyboard were left open.

### AGENT-20261229-REL-512 — Publish FleetPulse 5.12.0 range and reserve minor release
- **Agent/session:** OpenCode session (phone-hosted, 2026-12-29/30, release v5.12.0; user explicitly authorized "Push, and release /tag")
- **Status:** Completed — release prep committed at `5d56ecb` (`chore(release): version 5.12.0`), pushed `main`, annotated tag `v5.12.0` published; Android CI and Release workflows succeeded; signed assets/checksums/v2 signature/Firebase resources/update manifest verified offline; post-release docs updated
- **Started:** 2026-12-29 (UTC); completed 2026-12-30 (UTC)
- **Branch:** `main` (baseline `61e125e` after Milestone 5 commits `94edf91` and `61e125e`; release commit `5d56ecb`)
- **Files in scope:** `app/build.gradle.kts`; `CHANGELOG.md`; `README.md`; `SECURITY.md`; `PRIVACY.md`; `docs/USER_GUIDE.md`, `FEATURE_REGISTRY.md`, `VERIFICATION.md`, `ARCHITECTURE.md`, `CALCULATION_LOGIC.md`, `DATABASE_SCHEMA.md`, `DEVELOPMENT.md`, `CODEBASE_INDEX.md`, `CLOUD_SYNC.md`, `SHARING.md`, `FIREBASE_SETUP.md`, `firestore-tests/README.md`; `docs/development/DECISION_LOG.md`, `DOCUMENTATION_MAP.md`, `RELEASE_HISTORY.md`, `AGENT_TASK_LEDGER.md`
- **Objective:** bump to 5.12.0 / versionCode 25, convert Milestone 5 docs/CHANGELOG to the dated release, run full version-bumped verification, commit release prep, push `main`, publish annotated tag `v5.12.0`, monitor Android CI + Release workflows, verify signed assets/checksums/update manifest/Firebase resources, and record honest post-release evidence while preserving published v5.11.0 and all older tags/assets.
- **Depends on:** `AGENT-20261229-RANGE-05` (Milestone 5 feature), `AGENT-20261229-REL-511` (v5.11.0 baseline)
- **Latest commit:** `5d56ecb96c6f87a87e6b02747f8214b0b37d590a` (`5d56ecb` — `chore(release): version 5.12.0`); annotated tag `v5.12.0` tag object `a85c7bc6c4b0c98c9c9932bf8b60779fcf351041`; post-release docs follow-up records this ledger update.
- **Tests/verification:** version-bumped `./scripts/verify.sh` green (`BUILD SUCCESSFUL in 7m 36s`): **510 JVM tests / 51 files**, 0 failures/errors/skipped, lint 0 errors / 29 warnings, debug APK 26,888,371 bytes with badging `5.12.0` / versionCode 25. GitHub: Android CI run `52646820982` (push `main`, 00:33:41Z–00:38:03Z, ~4m 22s) green; Release workflow run `52646835781` (push tag `v5.12.0`, 00:33:47Z–00:40:03Z, ~6m 16s) green; publication `2026-12-30T00:40:00Z`, non-draft/non-prerelease/`latest`; release body matches CHANGELOG 5.12.0 and records commit `5d56ecb96c6f87a87e6b02747f8214b0b37d590a`. Downloaded assets to `/tmp/opencode/release-512`: APK 4,929,041 bytes SHA-256 `2f64eb754f77e0917ba627df6ab425bf38a22051fa72392b3150b464aef9843f`, AAB 9,859,457 bytes SHA-256 `e7d974343b517246a40c81e28eb9766e668effc11925473f769b13038eb557a1`, `SHA256SUMS` 283 bytes SHA-256 `d288eb2a362cd6e463680ed524219666ccb54e37391dc0a32828ed6bd3e3fe21`, `update-manifest.json` 1,732 bytes SHA-256 `f24c8b82d34437e8ff4de0506afb5bf45897f958595be6a425b09c748d5634fc`; `sha256sum -c SHA256SUMS` passed for APK/AAB/manifest. APK v2 signature `CN=FleetPulse Release` SHA-256 `eb501a2dd0bfba88f5266691fa652835bf8f2dd8507cb5ef3b49d478f52b9bb1`, badging `5.12.0` / versionCode 25, `google_app_id` and `default_web_client_id` present. Second published manifest: schema 1, package `com.fleetpulse.app`, versionName `5.12.0`, versionCode 25, official APK/release URLs, APK size 4,929,041 and SHA-256 matching the published APK, `publishedAt` `2026-12-30T00:39:49Z`, `mandatory` false, `releaseNotes` 1,200 chars (the stripped 1,200-char CHANGELOG excerpt, so the workflow's >1,200 truncation branch added no ellipsis), hash in `SHA256SUMS`. Connected `MigrationTest` v12→v13, updated rules emulator tests, and device/Compose UI pass remain pending; rules not deployed; release-signed APK not installed over the phone's different-key debug package; no uninstall/data clear.
- **Docs updated:** release prep converted Milestone 5 and current-release wording to v5.12.0 across CHANGELOG, README, SECURITY, PRIVACY, USER_GUIDE, FEATURE_REGISTRY, VERIFICATION, ARCHITECTURE, CALCULATION_LOGIC, DATABASE_SCHEMA, DEVELOPMENT, CODEBASE_INDEX, CLOUD_SYNC, SHARING, FIREBASE_SETUP, firestore-tests/README, DECISION_LOG D-021, DOCUMENTATION_MAP, RELEASE_HISTORY, and this ledger; post-release publication evidence added to VERIFICATION (current stable release check, table rows, scope paragraph), RELEASE_HISTORY (5.12.0 row/pre-release/published bullets), CHANGELOG, README, FEATURE_REGISTRY, FIREBASE_SETUP, DOCUMENTATION_MAP, and this ledger.
- **Outstanding risks / notes:** Release workflow requires Firebase and signing secrets (present in GitHub); never print secrets. Published `v5.11.0` and all historical tags/assets remain untouched and `v5.12.0` is now immutable. Device/Compose UI flows, connected v12→v13 migration test, updated rules emulator cases, and rules deployment remain pending. No uninstall/data clearing; the release-signed APK was verified offline only.

### AGENT-20261226-REL-572 — Publish FleetPulse 5.7.2 patch release
- **Agent/session:** OpenCode Mobile session (user requested pushing green release with tag)
- **Status:** Completed
- **Started:** 2026-12-26 (UTC)
- **Completed:** 2026-12-26 15:16 (UTC)
- **Branch:** `main`
- **Files in scope:** `app/build.gradle.kts`, `CHANGELOG.md`, `README.md`,
  `SECURITY.md`, `docs/USER_GUIDE.md`, `docs/VERIFICATION.md`,
  `docs/FEATURE_REGISTRY.md`, `docs/ARCHITECTURE.md`, `docs/CODEBASE_INDEX.md`,
  `docs/DEVELOPMENT.md`, `docs/DATABASE_SCHEMA.md`, `docs/CLOUD_SYNC.md`,
  `docs/SHARING.md`, `docs/FIREBASE_SETUP.md`,
  `docs/development/RELEASE_HISTORY.md`,
  `docs/development/DOCUMENTATION_MAP.md`, this ledger
- **Objective:** publish the green v5.7.1 sync/archive/restore fixes as the
  patch release **v5.7.2** (`versionCode 20`): bump version, reconcile release
  docs/changelog, verify, commit, push `main` and annotated tag `v5.7.2`,
  verify the Release workflow/assets, and record publication evidence. Preserve
  immutable published `v5.7.1` and `v5.7.0` tags/assets.
- **Depends on:** `AGENT-20261225-SYNC-01`
- **Latest commit:** `0165a0220bad1d1c0e8f84f11d6443377eddd828` (`0165a02`) —
  `chore(release): version 5.7.2`; annotated tag `v5.7.2` (`96f382a7`) points
  at the same commit. Post-publication evidence recorded in the follow-up docs
  commit.
- **Tests/verification:**
  - `./scripts/verify.sh` (2026-12-26) — BUILD SUCCESSFUL in 4m 13s incremental
    (earlier attempt was interrupted by an OpenCode crash mid-lint; no Gradle
    process survived and rerun completed): **417 tests across 43 files**,
    0 failures/errors/skipped; lint 0 errors (29 warnings); debug APK built.
  - Rules emulator suite 25/25; production rules deployed and verified
    byte-identical to local `firestore.rules` (38,655 bytes, SHA-256
    `aad8e336e6b5a0bf57d6e9cbf322bad6e02d584ae94591d7f8c6ec869bc5f3b5`,
    ruleset `3ac52529-8867-41c5-a68a-a05ea5750a33`).
  - Pushed `main` (`7457d3a..0165a02`) and new annotated tag `v5.7.2`.
    Android CI run `51965517440` (push `main`) succeeded; Release run
    `51965523292` (push tag `v5.7.2`) succeeded in 6m 11s: Firebase config
    gate, release signing, signed release build/verification, asset
    preparation, and publication all passed; debug fallback skipped.
  - Published `v5.7.2` 2026-12-26T15:11:53Z, non-draft/non-prerelease/`latest`,
    built from `0165a0220bad1d1c0e8f84f11d6443377eddd828`. Downloaded assets to
    `/tmp/opencode/fleetpulse-release-572`: APK 4,862,773 bytes SHA-256
    `0f407b7a1afb380dfdd1a2a3f66a6fb93570e5d74a8aa6b8294c2bf687c6cc07`;
    AAB 9,673,835 bytes SHA-256
    `a9e57b87fbb7ad3d3f0b224d807c14454af9dec956e18eb4ab5933c70a43c30f`;
    `SHA256SUMS` SHA-256
    `4c235b03f37b67567ef51cd04862350ef4514cb82e3078060746ae5bd870f582`;
    `sha256sum -c` passed. `apksigner` verified APK Signature Scheme v2 with
    `CN=FleetPulse Release` (`SHA-256
    eb501a2dd0bfba88f5266691fa652835bf8f2dd8507cb5ef3b49d478f52b9bb1`), same key
    as prior releases; `/opt/aapt2-wrapper.sh dump resources` confirmed
    `string/google_app_id` and `string/default_web_client_id`.
  - Device update on POCO F5 (`127.0.0.1:5555`): `adb install -r` of published
    APK over release-signed v5.7.1 succeeded (version 5.7.2 / code 20), existing
    vehicles/data preserved, launched with no FATAL/ANR in logcat, Home
    rendered (screenshot `.opencode/screenshots/v572-published-launch.png`),
    focus returned to OpenCode Mobile. Update/launch smoke only; the four
    specific fixes were not individually re-exercised on device (JVM/rules
    verified). No uninstall/data clear.
- **Docs updated:** all listed docs; CHANGELOG dated 5.7.2 section; README,
  USER_GUIDE, VERIFICATION, FEATURE_REGISTRY, FIREBASE_SETUP, ARCHITECTURE,
  CALCULATION_LOGIC, CODEBASE_INDEX, DATABASE_SCHEMA, DEVELOPMENT, CLOUD_SYNC,
  SHARING, RELEASE_HISTORY (5.7.2 row/assets), DOCUMENTATION_MAP, and this
  ledger moved to Completed.
- **Outstanding risks / notes:** Published `v5.7.1` tag (`47a81f34`, commit
  `816f2c96494c6cce90f8763297f579ff3678417e`) and immutable `v5.7.0` tag
  (`00b6f44e`, commit `7efab068cf29e6ee7be5442b05067d2e738d0746`) remain
  unchanged. Four reported fixes are JVM/rules-verified and shipped in signed
  v5.7.2; individual device re-check of fresh-install count, archive write,
  restore, and restored shared-row sync remains open, along with two-device
  live refresh, cross-app deep-link/share-sheet, runtime viewer role,
  configured account deletion, and multi-device personal-sync conflicts.
  `app/google-services.json` stays gitignored; never commit secrets/config or
  keystores. Backup `/tmp/opencode/backup-2026-12-25-21-03.json` remains
  private/never committed.

<!-- Move finished entries here verbatim (update Status + Latest commit). -->

### AGENT-20261225-SYNC-01 — Fix v5.7.1 sync, sharing, archive and backup-restore bugs
- **Agent/session:** OpenCode Mobile session (follow-up to v5.7.1 bug report)
- **Status:** Completed
- **Started:** 2026-12-25 15:58 (UTC)
- **Completed:** 2026-12-26 04:45 (UTC)
- **Branch:** `main`
- **Files in scope:** shared sync/cloud/DB/repository/UI restore and sharing
  files, `firestore.rules`, `firestore-tests/rules.test.js`,
  `firestore-tests/README.md`, backup/sync tests, and reconciled docs
  (`docs/CLOUD_SYNC.md`, `docs/SHARING.md`, `docs/DATABASE_SCHEMA.md`,
  `docs/FEATURE_REGISTRY.md`, `docs/CODEBASE_INDEX.md`, `docs/VERIFICATION.md`,
  `docs/ARCHITECTURE.md`, `docs/DEVELOPMENT.md`, `docs/FIREBASE_SETUP.md`,
  `docs/USER_GUIDE.md`, `CHANGELOG.md`, `README.md`, `SECURITY.md`,
  `docs/development/DOCUMENTATION_MAP.md`, this ledger)
- **Objective:** fix the four reported v5.7.1 bugs: singleton settings counted
  as a local/cloud user record on first sync; archive denied by Firestore rules;
  v8 backup restore hiding shared vehicles and dropping pre-existing vehicles;
  restored shared rows failing with "This shared vehicle is not available under
  the current account." Preserve guest mode, account isolation, shared access
  controls, and sync-ID semantics.
- **Depends on:** —
- **Latest commit:** `f0d18648017489b8930db0a0cba022f2fedaaab2` — `fix(sync):
  correct restore, sharing and archive rules` (35 files; ledger follow-up
  commit records this entry).
- **Files changed (35 committed):** `app/src/main/java/com/fleetpulse/app/`
  `data/cloud/FirestoreSyncGateway.kt`, `data/db/SharingEntities.kt`,
  `data/db/SyncEntities.kt`, `data/repo/FleetRepository.kt`,
  `data/sync/{CloudSyncGateway,RoomSyncLocalStore,SyncEngine,SyncLocalStore,SyncRestorePlanner}.kt`,
  `ui/{MainViewModel,SharingUiModels}.kt`,
  `ui/screens/{SharingDialogs,VehiclesScreen}.kt`; tests
  `data/backup/BackupV8SyncTest.kt`,
  `data/sync/{SharingTest,SyncManagerTest,SyncRestorePlannerTest,TestSyncDoubles}.kt`;
  `firestore.rules`, `firestore-tests/{rules.test.js,README.md}`; docs
  `CHANGELOG.md`, `README.md`, `SECURITY.md`, `docs/{ARCHITECTURE,CLOUD_SYNC,CODEBASE_INDEX,DATABASE_SCHEMA,DEVELOPMENT,FEATURE_REGISTRY,FIREBASE_SETUP,SHARING,USER_GUIDE,VERIFICATION}.md`,
  `docs/development/DOCUMENTATION_MAP.md`. `app/google-services.json` remains
  gitignored and uncommitted; no secrets/keystores/tokens were added.
- **Tests/verification:**
  - `./scripts/verify.sh` (2026-12-26 final): BUILD SUCCESSFUL — **417 JVM
    tests across 43 files**, 0 failures/errors/skipped (`SharingTest` 27,
    `SyncManagerTest` 11, `SyncRestorePlannerTest` 8, `BackupV8SyncTest` 4);
    lint **0 errors, 29 warnings**; debug APK built.
  - `cd firestore-tests && npm test` (2026-12-26): **25/25** rules-emulator
    tests passing (12 Release 2 + 13 Release 3 shared), including full vehicle
    payload create/archive within the 1,000-expression budget and optional-field
    type denials.
  - Production rules redeployed to `fleetpulse-b9735` on 2026-12-26: active
    release `projects/fleetpulse-b9735/releases/cloud.firestore` points to
    ruleset `projects/fleetpulse-b9735/rulesets/3ac52529-8867-41c5-a68a-a05ea5750a33`
    (update `2026-12-26T03:00:24.230886Z`), remote `firestore.rules` verified
    byte-identical to local (38,655 bytes, SHA-256
    `aad8e336e6b5a0bf57d6e9cbf322bad6e02d584ae94591d7f8c6ec869bc5f3b5`).
  - Device runtime re-check of the four reported flows was not possible: the
    debug APK cannot `install -r` over the release-signed v5.7.1 build without
    the release keystore, and no uninstall/data clear was performed. JVM tests,
    rules emulator, lint/build and deployed-rules checks cover the unreleased
    fixes; a release-signed build is needed for device verification.
- **Docs updated:** all 15 docs listed above; `CHANGELOG.md` `Unreleased`
  records fixes/changes/verification while published v5.7.1 and immutable
  v5.7.0 sections/assets remain untouched; `AGENT_TASK_LEDGER.md` entry moved
  to Completed.
- **Outstanding risks / notes:** Published v5.7.1 tag (annotated `47a81f34`,
  commit `816f2c96494c6cce90f8763297f579ff3678417e`) and immutable v5.7.0 tag
  (annotated `00b6f44e`, commit `7efab068cf29e6ee7be5442b05067d2e738d0746`)
  are unchanged; no push was performed. Fresh-install/archive/restore/restored
  shared-row runtime behavior needs a signing-compatible release build for
  device verification. Remaining open verification gates: two-device live
  refresh, cross-app deep-link/share-sheet hand-off, runtime viewer role,
  configured account deletion, and full multi-device personal-sync conflicts.
  Restore remains a full-dataset replacement by design and is blocked while
  active/revoked/restored-UNVERIFIED shared vehicles exist.

### AGENT-20261225-REL-571 — Publish configured FleetPulse 5.7.1 release
- **Agent/session:** OpenCode Mobile session (follow-up to release 5.7.0 and sign-in restoration)
- **Status:** Completed
- **Started:** 2026-12-25 15:13 (UTC)
- **Completed:** 2026-12-25 15:31 (UTC)
- **Branch:** `main`
- **Files in scope:** `.github/workflows/release.yml`, `app/build.gradle.kts`,
  `CHANGELOG.md`, `README.md`, `SECURITY.md`, `docs/FIREBASE_SETUP.md`,
  `docs/RELEASE_PROCESS.md`, `docs/VERIFICATION.md`,
  `docs/FEATURE_REGISTRY.md`, `docs/ARCHITECTURE.md`, `docs/CODEBASE_INDEX.md`,
  `docs/DEVELOPMENT.md`, `docs/CALCULATION_LOGIC.md`,
  `docs/DATABASE_SCHEMA.md`, `docs/USER_GUIDE.md`, `docs/CLOUD_SYNC.md`,
  `docs/SHARING.md`, `docs/development/RELEASE_HISTORY.md`,
  `docs/development/DOCUMENTATION_MAP.md`, this ledger
- **Objective:** add the gitignored Firebase Android config to GitHub Actions
  as the encrypted repository secret `FIREBASE_GOOGLE_SERVICES_JSON`, make the
  release workflow require and inject it securely (no config committed), bump
  to 5.7.1 (versionCode 19), verify, commit/push `main` and tag `v5.7.1`,
  publish the configured signed APK/AAB, and verify assets/checksums/signature
  plus configured Firebase resources and device update.
- **Depends on:** `AGENT-20261225-SIGNIN-01`, `AGENT-20261225-REL-570`
- **Latest commit:** `816f2c96494c6cce90f8763297f579ff3678417e` (`816f2c9`) —
  `chore(release): version 5.7.1`; annotated tag `v5.7.1` points at the same
  commit. Post-publication evidence recorded in the follow-up docs commit.
- **Tests/verification:**
  - `./scripts/verify.sh` (2026-12-25, 7m18s) — BUILD SUCCESSFUL: 408 tests
    across 43 files, 0 failures/errors/skipped; lint 0 errors (29 warnings);
    debug APK built.
  - Release workflow YAML parsed and all 13 extracted shell steps passed
    `bash -n`; missing-secret simulation exited 1 with a refusal message; the
    local config validated for package `com.fleetpulse.app` (app ID, API key,
    Web OAuth client) without printing contents. GitHub secret
    `FIREBASE_GOOGLE_SERVICES_JSON` set 2026-12-25T15:13:16Z (name only).
  - `main` pushed as `816f2c9`; tag `v5.7.1` pushed as a new annotated tag.
    Android CI run `51806690332` (push `main`) succeeded; Release run
    `51806695357` (push tag) succeeded in 5m 44s: `Require Firebase
    configuration`, `Configure optional release signing`, and `Build and
    verify signed release` passed; debug fallback skipped; release published
    `2026-12-25T15:30:13Z` (non-draft, non-prerelease, `latest`, URL
    <https://github.com/tejasmachchhar/FleetPulse/releases/tag/v5.7.1>), body
    built from commit `816f2c96494c6cce90f8763297f579ff3678417e`.
  - Published assets downloaded to `/tmp/opencode/fleetpulse-release-571`:
    `FleetPulse-5.7.1-release.apk` (4,862,773 bytes, SHA-256
    `af91674b9e25ed4fa3e44daf9277c65c342bb62a4f16cc1c2e00145e88bfb652`),
    `FleetPulse-5.7.1-release.aab` (9,670,754 bytes, SHA-256
    `07257515e2f4a7a2bc56f7ad3a6926b2eb572fc625d703d4f32abfd32d24340d`) and
    `SHA256SUMS` (SHA-256
    `f390c70c2c352c441ba8dcb63efce05363e7ced33a1f8eba82f6d4c7f86d738b`);
    `sha256sum -c SHA256SUMS` passed. `apksigner verify --verbose
    --print-certs` passed (v2 scheme; `CN=FleetPulse Release`, SHA-1
    `aeabbd97…5a8b94`, SHA-256 `eb501a2d…b9bb1`, same release key as
    5.5.0/5.6.0/5.7.0). `aapt2 dump resources` confirmed published APK has
    `string/google_app_id` and `string/default_web_client_id`.
  - Device update on the POCO F5 (`127.0.0.1:5555`): `adb install -r` of the
    published APK over the configured release-signed v5.7.0 succeeded without
    uninstall; `versionName=5.7.1`, `versionCode=19`, `firstInstallTime`
    preserved (`2026-12-25 20:26:58`; `lastUpdateTime` updated to `21:01:58`).
    Cold launch showed no `AndroidRuntime` `FATAL EXCEPTION`/ANR; Home
    preserved existing vehicle `Magnus` with its empty-usage state. **More →
    Account** showed **Signed in** with **Cloud sync enabled** and the existing
    local/cloud merge prompt still pending ("2 local records; account already
    has 1 cloud record"); no upload or merge was performed. Focus returned to
    OpenCode Mobile after testing.
  - Historical `v5.7.0` untouched: tag object `00b6f44` still points at
    `7efab06`; release asset sizes/digests unchanged and guest-only.
- **Docs updated:** `.github/workflows/release.yml`, `app/build.gradle.kts`
  (5.7.1 / 19), `CHANGELOG.md`, `README.md`, `SECURITY.md`,
  `docs/FIREBASE_SETUP.md`, `docs/RELEASE_PROCESS.md`,
  `docs/VERIFICATION.md`, `docs/FEATURE_REGISTRY.md`,
  `docs/ARCHITECTURE.md`, `docs/CODEBASE_INDEX.md`, `docs/DEVELOPMENT.md`,
  `docs/CALCULATION_LOGIC.md`, `docs/DATABASE_SCHEMA.md`,
  `docs/USER_GUIDE.md`, `docs/CLOUD_SYNC.md`, `docs/SHARING.md`,
  `docs/development/RELEASE_HISTORY.md`,
  `docs/development/DOCUMENTATION_MAP.md`, this ledger.
- **Outstanding risks / notes:** `app/google-services.json` remains
  gitignored, untracked, mode 600 (1632 bytes); no secret contents, keystore
  bytes, tokens, or passwords were printed or committed. Fresh clones and
  Android CI remain guest-only; Release workflow fails if the Firebase secret
  is missing. Keep the documented scope boundary: same-device two-account
  sharing and real release/debug Google sign-in are verified (published v5.7.1
  verified configured-resource presence and signed-in session preservation on
  update; fresh sign-in on the published asset was not separately repeated);
  multi-device live refresh, cross-app deep-link/sharing hand-off, runtime
  viewer role, configured account deletion, and full multi-device
  personal-sync/conflict flows remain unverified. Merge decision on the phone
  remains pending.

### AGENT-20261225-SIGNIN-01 — Restore Google sign-in on release-signed build
- **Agent/session:** OpenCode Mobile session (follow-up to v5.7.0 release)
- **Status:** Completed
- **Started:** 2026-12-25 15:05 (UTC)
- **Completed:** 2026-12-25 15:09 (UTC)
- **Branch:** `main`
- **Files in scope:** `docs/FIREBASE_SETUP.md`, `docs/VERIFICATION.md`, this ledger
- **Objective:** diagnose why Google sign-in failed after the public v5.7.0
  release APK was installed, register the release signing fingerprints in
  Firebase project `fleetpulse-b9735`, build a configured release-signed APK
  locally from the existing v5.7.0 commit with the local `google-services.json`
  and release keystore, install it over the existing release with `install -r`
  (same signature, data preserved), and verify sign-in. Do not move tag
  `v5.7.0` or modify the published guest-only release assets.
- **Depends on:** `AGENT-20261225-REL-570`
- **Latest commit:** `0d7cc01` — docs(firebase): record release fingerprint
  registration and sign-in verification; ledger update committed separately.
- **Tests/verification (2026-12-25):**
  - Diagnosed installed public v5.7.0 release (`versionName=5.7.0`,
    `versionCode=18`, release signature `d9f7b203`) as guest-only: the APK had
    zero Firebase string resources, and **More → Account** displayed
    “Google sign-in not configured”.
  - Firebase CLI (`fleetpulse-b9735`) showed only the debug SHA-1 registered.
    Added release SHA-1 `aeabbd97…8b94` and SHA-256 `eb501a2d…9bb1` to Android
    app `1:385865757474:android:e634a988af411557c7eb7b`; refreshed the local
    gitignored `app/google-services.json` (now includes Android OAuth clients
    alongside the Web client).
  - Local `./gradlew --no-daemon :app:assembleRelease` with the release
    keystore/env vars and refreshed config succeeded; APK contains
    `google_app_id`, `default_web_client_id`, and `gcm_defaultSenderId`;
    `apksigner` verified `CN=FleetPulse Release` (cert SHA-256
    `eb501a2d…b9bb1`, same as the public release).
  - `adb install -r app/build/outputs/apk/release/app-release.apk` succeeded
    over the installed public release; `firstInstallTime` preserved
    (2026-12-25 20:26:58), `lastUpdateTime` updated (20:37:25), no uninstall
    or data clear.
  - Relaunched fresh and navigated **More → Account**: showed “Guest mode ·
    optional Google sign-in available”. Tapping “Sign in with Google”
    completed real Credential Manager sign-in; Account showed the signed-in
    state and initial sync/merge choice pending (no merge or upload performed).
    `adb logcat -d -s AndroidRuntime:E '*:F'` was empty (no FATAL/ANR).
    Screenshot captured at `.opencode/screenshots/latest.png` (gitignored).
- **Docs updated:** `docs/FIREBASE_SETUP.md` (status, fingerprint table,
  release verification note, troubleshooting, public-release guest-only
  caveat), `docs/VERIFICATION.md` (runtime summary, verification levels,
  feature status, caveats), this ledger.
- **Outstanding risks / notes:** published GitHub v5.7.0 release assets are
  unchanged and remain guest-only because `app/google-services.json`, the
  keystore, and passwords remain local/gitignored and were never committed or
  printed; tag `v5.7.0` was not moved. Making public release artifacts
  sign-in-capable requires controlled CI config injection and a new version.
  The local configured release-signed APK is installed on the phone with the
  test account signed in and the sync decision pending; no data was uploaded
  or merged. Configured session persistence across force-stop, account
  deletion, two-device live refresh, deep-link/share-sheet hand-off, runtime
  viewer role, and full multi-device conflict flows remain unverified.

### AGENT-20261225-REL-570 — Release FleetPulse 5.7.0
- **Agent/session:** OpenCode Mobile session (release of Release 3 sharing,
  Release 2 personal sync, Release 1 optional account, and Chunks 3–5)
- **Status:** Completed
- **Started:** 2026-12-25 03:09 (UTC)
- **Completed:** 2026-12-25 03:48 (UTC)
- **Branch:** `main`
- **Files in scope:** `app/build.gradle.kts`, `CHANGELOG.md`, `README.md`,
  `docs/USER_GUIDE.md`, `docs/ARCHITECTURE.md`, `docs/CALCULATION_LOGIC.md`,
  `docs/CODEBASE_INDEX.md`, `docs/DATABASE_SCHEMA.md`, `docs/DEVELOPMENT.md`,
  `docs/FEATURE_REGISTRY.md`, `docs/SHARING.md`, `docs/VERIFICATION.md`,
  `docs/RELEASE_PROCESS.md`, `.github/workflows/release.yml`,
  `docs/development/DOCUMENTATION_MAP.md`,
  `docs/development/RELEASE_HISTORY.md`, this ledger
- **Objective:** bump to 5.7.0 (versionCode 18), date the 5.7.0 changelog,
  reconcile release-status docs, run verification, push `main` and `v5.7.0`,
  and confirm the signed release workflow publishes the APK/AAB and checksums.
- **Depends on:** `AGENT-20261224-FIREBASE-VERIFY-01`
- **Latest commit:** `7efab06` — chore(release): version 5.7.0; tag `v5.7.0`
  points at `7efab068cf29e6ee7be5442b05067d2e738d0746`. Follow-up CI fix
  `eb0706b` — ci(release): raise Gradle and Kotlin daemon memory; docs/ledger
  update committed separately.
- **Tests/verification (2026-12-25):**
  - `./scripts/verify.sh` — BUILD SUCCESSFUL in 5m 16s: 408 JVM tests across 43
    files, 0 failures/errors/skipped; lint 0 errors (29 warnings); debug APK
    built.
  - `./gradlew --no-daemon :app:lintRelease :app:assembleRelease
    :app:bundleRelease` — BUILD SUCCESSFUL in 8m 46s (local build unsigned
    because signing secrets are only in GitHub Actions); `lintRelease` clean,
    R8/minified release APK and AAB produced.
  - `scripts/release-notes.sh 5.7.0` extracts the dated 5.7.0 changelog section.
  - Android CI run `51718245751` on `main` at `7efab06` — success (asset
    validation, unit tests, lint, debug APK, artifact uploads).
  - Tag `v5.7.0` pushed at `7efab06`. First tag-triggered Release workflow run
    `51718249529` failed before publication at `:app:compileReleaseKotlin` with
    Kotlin daemon `OutOfMemoryError: GC overhead limit exceeded` under the
    committed 1 GB phone-tuned heap.
  - CI-only fix on `main` (`eb0706b`): 4 GB Gradle/Kotlin daemon overrides
    (`-Dorg.gradle.jvmargs="-Xmx4g -Dfile.encoding=UTF-8"`,
    `-Pkotlin.daemon.jvmargs=-Xmx4g`) in the release workflow, plus release
    notes now record the checked-out tag commit rather than `GITHUB_SHA`.
    `workflow_dispatch` run `51718958893` (workflow from `main`, checkout
    `v5.7.0`) — success in 5m 0s; tag not moved.
  - GitHub Release `v5.7.0` published 2026-12-25T03:47:56Z: non-draft,
    non-prerelease, `latest=true`. Assets:
    `FleetPulse-5.7.0-release.apk` (4,412,816 bytes, SHA-256
    `d7e4c044e7385e18e8854b07e9880a42c83efb807cf76ee1e0a9108707e7e4f3`),
    `FleetPulse-5.7.0-release.aab` (8,521,082 bytes, SHA-256
    `55fcc1f2e397486488b9bb5e8a498305f72a8f1c88e37d9cd46747c9f0ab3a6e`) and
    `SHA256SUMS`. Downloaded all assets to `/tmp/fleetpulse-release`;
    `sha256sum -c SHA256SUMS` passed. `apksigner verify --verbose --print-certs`
    passed (v2 scheme; `CN=FleetPulse Release`, cert SHA-256
    `eb501a2d…b9bb1`, same key as 5.5.0/5.6.0). Release body's built-commit
    line corrected to `7efab06`.
- **Docs updated:** `CHANGELOG.md` (dated 5.7.0 section covering Release 3,
  Release 2, Release 1, Chunks 3–5; milestone caveats made historical),
  `README.md`, `docs/USER_GUIDE.md`, `docs/VERIFICATION.md`, `docs/SHARING.md`,
  `docs/ARCHITECTURE.md`, `docs/CALCULATION_LOGIC.md`,
  `docs/CODEBASE_INDEX.md`, `docs/DATABASE_SCHEMA.md`,
  `docs/DEVELOPMENT.md` (including stale schema-v9/1–9 text corrected to
  v11/1–11), `docs/FEATURE_REGISTRY.md`, `SECURITY.md`,
  `docs/RELEASE_PROCESS.md` (manual-dispatch/CI memory/source-commit notes),
  `docs/development/DOCUMENTATION_MAP.md`,
  `docs/development/RELEASE_HISTORY.md`, this ledger.
- **Outstanding risks / notes:** release remains honest about unverified
  two-device live refresh, cross-app deep-link/share-sheet hand-off, runtime
  viewer role, configured account deletion, and full multi-device
  personal-sync/conflict flows. `app/google-services.json` remains gitignored
  and must not be committed; GitHub release builds are guest-only. Tag
  `v5.7.0` is immutable; the signed APK was not installed over the phone's
  debug build (signature mismatch would require a data-deleting uninstall), so
  post-release signed-install update/upgrade check remains outstanding.

### AGENT-20261224-FIREBASE-VERIFY-01 — Configured Firebase verification, rules fixes + same-device multi-account v11
- **Agent/session:** OpenCode Mobile session (Release 3 deployment verification)
- **Status:** Completed
- **Started:** 2026-12-24 (UTC)
- **Completed:** 2026-12-24 (UTC)
- **Branch:** `main`
- **Base commit:** `1c5a4a35f0335a6e642303c55e1c8343120976b6`
- **Files in scope:**
  - code/schema: `app/src/main/java/com/fleetpulse/app/FleetPulseApp.kt`,
    `data/cloud/FirestoreSyncGateway.kt`,
    `data/db/FleetDatabase.kt`, `data/db/SharingEntities.kt`,
    `data/repo/FleetRepository.kt`, `data/sync/SharingManager.kt`,
    `data/sync/SharingStore.kt`, `data/sync/SyncEngine.kt`,
    `data/sync/SyncManager.kt`, `data/sync/SyncVisibility.kt`,
    `data/sync/SyncWriteHook.kt`, `ui/MainViewModel.kt`,
    `ui/SharingUiModels.kt`,
    `app/schemas/com.fleetpulse.app.data.db.FleetDatabase/11.json` (new)
  - rules/tests: `firestore.rules`, `firestore-tests/rules.test.js`,
    `firestore-tests/README.md`,
    `app/src/test/java/com/fleetpulse/app/data/sync/SharingTest.kt`,
    `app/src/test/java/com/fleetpulse/app/data/sync/SyncManagerTest.kt`,
    `app/src/test/java/com/fleetpulse/app/data/sync/TestSyncDoubles.kt`,
    `app/src/androidTest/java/com/fleetpulse/app/data/db/MigrationTest.kt`
  - docs: `docs/SHARING.md`, `docs/FIREBASE_SETUP.md`, `docs/CLOUD_SYNC.md`,
    `docs/VERIFICATION.md`, `docs/FEATURE_REGISTRY.md`,
    `docs/DATABASE_SCHEMA.md`, `docs/ARCHITECTURE.md`, `docs/DEVELOPMENT.md`,
    `docs/CODEBASE_INDEX.md`, `docs/USER_GUIDE.md`,
    `docs/development/DECISION_LOG.md`,
    `docs/development/DOCUMENTATION_MAP.md`,
    `docs/development/FILE_OWNERSHIP.md`, `README.md`, `CHANGELOG.md`,
    `SECURITY.md`, `PRIVACY.md`, this ledger
- **Objective:** complete configured Firebase deployment verification on
  `fleetpulse-b9735`, fix runtime/rules/same-device multi-account bugs found,
  and reconcile docs/ledger; only consider a release/tag after verification
  gates pass.
- **Depends on:** `AGENT-20261223-SHARE-01`, `AGENT-20261223-AUTH-01`
- **Latest commit:** `f464ddfadb510eefccd642f3d26bfc9dfc22a7ed` (`f464ddf`) — `fix(sharing): verify configured Firebase flows and isolate same-device accounts` (this ledger completion recorded in a follow-up docs commit).
- **Tests/verification:**
  - `./scripts/verify.sh` (`:app:testDebugUnitTest :app:lintDebug :app:assembleDebug`) — BUILD SUCCESSFUL (2026-12-24, 4m14s): **408 JVM tests across 43 files**, 0 failures/errors/skipped (`SharingTest` 23, `SyncManagerTest` 9); lint 0 errors (29 warnings); debug APK built.
  - Firestore emulator rules suite (`firestore-tests`, `firebase-tools` 13.35.1, Java 17) — **24/24 passed** (11 Release 2 + 13 Release 3 shared, including new owner-share absent-root/own-membership read test and personal list/count rule split).
  - `MigrationTest` on `emulator-5554` — **6/6 passed** (v7→v8, v6→v8, v8→v9, v7→v9, v9→v10, v10→v11 `migrate10To11_preservesSharedMembershipAndAllowsPerAccountRows`; XML `TEST-emulator-5554 - 17-_app-.xml tests="6" failures="0"`). Note: overall Gradle connected task failed later while installing to POCO F5 (`INSTALL_FAILED_DUPLICATE_PACKAGE`) and its cleanup uninstalled the phone app (local data reset; cloud intact); the same debug APK was reinstalled with `adb install -r`. Use the emulator for connected tests; never uninstall/clear app data without confirming.
  - Production rules/indexes on `fleetpulse-b9735`: `firestore.rules` and `firestore.indexes.json` (`members.uid` collection-group index) deployed; remote ruleset `5696f5f5-9ac9-4dfa-a1f3-fb2d6eb2fe31` updated `2026-12-24T05:15:47Z` verified byte-identical to local `firestore.rules` (40,825 bytes).
  - Configured debug build on POCO F5 (`127.0.0.1:5555`, gitignored `app/google-services.json`): real Google sign-in; same-device two-account owner/editor flows against production Firestore — share existing vehicle preserving ID/history, editor own-record offline add/edit/delete, no edit/delete on another member's entry, editor/owner role policy + attribution, invitation create via UI and accept via `{vehicleId}:{token}` **Join shared**, email-mismatch/revoked/reused denials, offline pending record preserved and skipped by other account, owner removal deleting server membership + audit `member_removed`, removed member pending row `FAILED` with access-ended explanation and server count unchanged (never uploaded), re-invite/re-accept uploading the queued record with original `createdBy`, atomic ownership transfer A→B→A with role swap and `ownership_transferred` audit, owner stop sharing clearing members/invitations and returning data to personal `/users/<uid>`, re-share/re-accept, backup-restore guard toast with DB unchanged (`.opencode/screenshots/restore-guard.png`), shared-vehicle delete guard/blocked cascade, and observed audit actions `share_vehicle`, `invite_created`, `invite_accepted`, `record_updated`, `role_changed`, `invite_revoked`, `member_removed`, `ownership_transferred`, `stop_sharing`.
  - Project left with one active shared vehicle (`sharedVehicles/1e98c92a-5482-4963-baef-05466defb962`, owner A + editor B, shared usage 6 docs incl. tombstone, odometer 180 km); no personal emails/tokens recorded in docs.
- **Docs updated:** `docs/SHARING.md`, `docs/FIREBASE_SETUP.md`,
  `docs/CLOUD_SYNC.md`, `docs/VERIFICATION.md`, `docs/FEATURE_REGISTRY.md`,
  `docs/DATABASE_SCHEMA.md`, `docs/ARCHITECTURE.md`, `docs/DEVELOPMENT.md`,
  `docs/CODEBASE_INDEX.md`, `docs/USER_GUIDE.md`, `README.md`, `CHANGELOG.md`,
  `SECURITY.md`, `PRIVACY.md`, `firestore-tests/README.md`,
  `docs/development/DECISION_LOG.md` (D-017 updated, D-018 added),
  `docs/development/DOCUMENTATION_MAP.md`,
  `docs/development/FILE_OWNERSHIP.md`, this ledger.
- **Outstanding risks / notes:** multi-device real verification is not possible
  with one physical phone; two-device live listener refresh/concurrent conflict
  convergence, cross-app `fleetpulse://invite` deep-link/share-sheet hand-off,
  runtime viewer role, configured account deletion, and full multi-device
  personal-sync/conflict flows remain unverified and must not be claimed as
  production-ready. `app/google-services.json` stays gitignored/uncommitted so
  fresh clones/CI remain guest-only. No release/tag, push, or force-push was
  performed; no tag should be cut without explicit user authorization. Rules-only
  limitations remain (manual invite delivery, client-transaction audit, fixed
  7-day TTL, no shared tariffs/settings, account deletion does not clean
  `/sharedVehicles`).

### AGENT-20261223-SHARE-01 — Release 3: Multi-user vehicle sharing & collaborative logging
- **Agent/session:** OpenCode Mobile session (Release 3 sharing implementation)
- **Status:** Completed
- **Started:** 2026-12-23 (UTC)
- **Completed:** 2026-12-24 (UTC)
- **Branch:** `main`
- **Base commit:** `4e710303b8b181b8412a80756be2a93ab7a17b0f`
- **Files in scope:**
  - New: `app/src/main/java/com/fleetpulse/app/data/db/SharingEntities.kt`,
    `app/src/main/java/com/fleetpulse/app/data/sync/SharingModels.kt`,
    `app/src/main/java/com/fleetpulse/app/data/sync/SharingStore.kt`,
    `app/src/main/java/com/fleetpulse/app/data/sync/SharingManager.kt`,
    `app/src/main/java/com/fleetpulse/app/ui/SharingUiModels.kt`,
    `app/src/main/java/com/fleetpulse/app/ui/screens/SharingDialogs.kt`,
    `app/src/test/java/com/fleetpulse/app/data/sync/SharingTest.kt`,
    `docs/SHARING.md`, `app/schemas/com.fleetpulse.app.data.db.FleetDatabase/10.json`
  - Modified: `app/src/main/java/com/fleetpulse/app/data/sync/*`,
    `app/src/main/java/com/fleetpulse/app/data/cloud/FirestoreSyncGateway.kt`,
    `app/src/main/java/com/fleetpulse/app/data/db/FleetDatabase.kt`,
    `app/src/main/java/com/fleetpulse/app/data/db/SyncEntities.kt`,
    `app/src/main/java/com/fleetpulse/app/data/repo/FleetRepository.kt`,
    `app/src/main/java/com/fleetpulse/app/data/backup/BackupManager.kt`,
    `app/src/main/java/com/fleetpulse/app/ui/MainViewModel.kt`,
    `app/src/main/java/com/fleetpulse/app/MainActivity.kt`,
    `app/src/main/java/com/fleetpulse/app/FleetPulseApp.kt`,
    `app/src/main/java/com/fleetpulse/app/ui/screens/VehiclesScreen.kt`,
    `app/src/main/java/com/fleetpulse/app/ui/screens/UsageLogScreen.kt`,
    `app/src/main/java/com/fleetpulse/app/ui/screens/MaintenanceScreen.kt`,
    `app/src/main/AndroidManifest.xml`, `firestore.rules`,
    `firestore.indexes.json`, `firestore-tests/rules.test.js`,
    `firestore-tests/README.md`,
    `app/src/test/java/com/fleetpulse/app/data/sync/TestSyncDoubles.kt`,
    `app/src/androidTest/java/com/fleetpulse/app/data/db/MigrationTest.kt`,
    docs (`CLOUD_SYNC`, `ARCHITECTURE`, `DATABASE_SCHEMA`, `FEATURE_REGISTRY`,
    `CODEBASE_INDEX`, `VERIFICATION`, `FIREBASE_SETUP`, `USER_GUIDE`,
    `SECURITY`, `PRIVACY`, `CHANGELOG`, `README`, `DECISION_LOG`,
    `DOCUMENTATION_MAP`, ledger)
- **Objective:** implement Release 3 multi-user vehicle sharing and
  collaborative logging on top of Release 2 sync with server-enforced
  Firestore rules, invitation tokens, roles, attribution, offline/revocation
  behavior, Room v10 migration and tests.
- **Depends on:** Release 1 (`443c176`) and Release 2 (`0f27b82`).
- **Latest commit:** `ed16d7c0d8ce6a37833e9eed2313d0732c8b48fc` (`ed16d7c`) — `feat(sharing): add Release 3 multi-user vehicle sharing and collaborative logging` (this ledger completion recorded in a follow-up docs commit).
- **Tests/verification:**
  - `./scripts/verify.sh` (`:app:testDebugUnitTest :app:lintDebug :app:assembleDebug`) — BUILD SUCCESSFUL (2026-12-23): **406 JVM tests across 43 files**, 0 failures/errors/skipped (incl. `SharingTest` 22); lint 0 errors; debug APK built.
  - Firestore emulator rules suite via `firebase emulators:exec --only firestore --project demo-fleetpulse "node --test rules.test.js"` — **22/22 passed** (2026-12-23; 11 Release 2 + 11 Release 3 shared), `firebase-tools` 13.35.1.
  - `ANDROID_SERIAL=127.0.0.1:5555 ./gradlew :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.fleetpulse.app.data.db.MigrationTest` — **5/5 passed** on POCO F5 Android 17 including v9→v10 (`migrate9To10_preservesPersonalDataAndAddsSharingTables`).
  - Guest-only device smoke on POCO F5 (`127.0.0.1:5555`): debug APK installed over existing data with `adb install -r`, launched, opened Vehicles and the **Join shared vehicle** dialog, returned focus to OpenCode Mobile; no `FATAL EXCEPTION`/ANR in logcat.
- **Docs updated:** `docs/SHARING.md` (new), `firestore-tests/README.md`, `docs/CLOUD_SYNC.md`, `docs/ARCHITECTURE.md`, `docs/DATABASE_SCHEMA.md`, `docs/FEATURE_REGISTRY.md`, `docs/CODEBASE_INDEX.md`, `docs/VERIFICATION.md`, `docs/FIREBASE_SETUP.md`, `docs/USER_GUIDE.md`, `docs/DEVELOPMENT.md`, `PRIVACY.md`, `SECURITY.md`, `CHANGELOG.md`, `README.md`, `docs/development/DECISION_LOG.md` (D-017), `docs/development/DOCUMENTATION_MAP.md`, this ledger.
- **Outstanding risks / notes:** rules-only model (no Cloud Functions): invitation delivery is manual via link/code/share sheet (optional email is only an acceptance match), audit entries are client-transaction-written and rules-validated (no audit viewer; record creates are not separately audited), fixed 7-day invitation TTL, no shared tariffs/settings (each member's local costs can differ), same-field conflicts retain the local-edited version as a new shared record, backup restore/vehicle deletion are blocked while shared/revoked vehicles exist, and account deletion does not clean `/sharedVehicles` ownership/memberships. `app/google-services.json` remains absent/ignored, so real Firebase Google sign-in, multi-account/multi-device live sharing, invitation hand-off, deployed rules/indexes, and ownership-transfer/stop-sharing runtime remain unverified; follow `docs/FIREBASE_SETUP.md` §6 and `docs/SHARING.md` §12 before a production release.

### AGENT-20261223-AUTH-01 — Release 1: Firebase foundation & optional Google sign-in
- **Agent/session:** OpenCode Mobile session (Release 1 Firebase/auth implementation)
- **Status:** Completed
- **Started:** 2026-12-23 (UTC)
- **Completed:** 2026-12-23 (UTC)
- **Branch:** `main`
- **Base commit:** `7df0d16c8d9dc2692f0e42d1cf93b190c01c801e`
- **Files in scope:**
  - build: `build.gradle.kts`, `app/build.gradle.kts`, `.gitignore`
  - new Firebase/security config: `firestore.rules`, `firestore.indexes.json`, `firebase.json`
  - new auth package: `app/src/main/java/com/fleetpulse/app/auth/**`
  - cloud abstraction: `app/src/main/java/com/fleetpulse/app/data/cloud/**`
  - app shell / DI: `FleetPulseApp.kt`, `MainViewModel.kt`, `MainActivity.kt`, `app/src/main/AndroidManifest.xml` (comments only)
  - UI: new `ui/screens/AccountScreen.kt`, `MoreScreen.kt`, small copy updates in `AboutScreen.kt`
  - tests: new `app/src/test/java/com/fleetpulse/app/auth/AuthFoundationTest.kt`, `FirebaseAuthRepositoryTest.kt`
  - docs: new `docs/FIREBASE_SETUP.md`, `docs/development/RELEASE1_ARCHITECTURE_REPORT.md`; updates to `docs/ARCHITECTURE.md`, `docs/FEATURE_REGISTRY.md`, `docs/CODEBASE_INDEX.md`, `docs/USER_GUIDE.md`, `docs/DEVELOPMENT.md`, `docs/VERIFICATION.md`, `docs/VEHICLE_CONFIG_IMPORT.md`, `docs/DATABASE_SCHEMA.md`, `docs/development/DOCUMENTATION_MAP.md`, `docs/development/DECISION_LOG.md`, `PRIVACY.md`, `README.md`, `SECURITY.md`, `SUPPORT.md`, `CONTRIBUTING.md`, `CHANGELOG.md`, `THIRD_PARTY_NOTICES.md`, this ledger
- **Objective:** Release 1 only — add official Firebase Android foundation (Auth + Firestore dependency/config/rules), optional Credential Manager Google sign-in on a dedicated Account screen with Continue without account, guest-mode preservation, safe local-data link metadata, sign-out, session observation, reauth-aware account deletion with cloud-cleanup ordering, and JVM tests using test doubles. No cloud sync, Firestore writes, or multi-user sharing in this release.
- **Depends on:** —
- **Latest commit:** `443c176` — `feat(auth): optional Google sign-in and Firebase foundation (Release 1)` (this ledger completion recorded in a follow-up docs commit).
- **Tests/verification:**
  - `./gradlew --no-daemon :app:testDebugUnitTest :app:lintDebug :app:assembleDebug` — BUILD SUCCESSFUL; 346 JVM tests across 36 files (20 new auth tests), 0 failures/errors; lint 0 errors, 29 warnings; debug APK built.
  - Unconfigured guest-only device smoke on POCO F5 via `127.0.0.1:5555`: installed over existing data with `adb install -r`, launched app, opened **More → Account**, verified “Google sign-in not configured” / “Continue without an account”, returned to More, no `FATAL EXCEPTION`/ANR. Local DB counts unchanged before/after (vehicles 9, usage 16, maintenance 12, schedules 0, price history 5, calibration 42, reserve 0, settings 1) and vehicle IDs `Vh1`–`Vh9` preserved.
  - Documentation validation: relative links resolve; referenced paths/symbols checked; missing `app/google-services.json` intentional and confirmed gitignored.
- **Docs updated:** `README.md`, `PRIVACY.md`, `SECURITY.md`, `SUPPORT.md`, `CONTRIBUTING.md`, `CHANGELOG.md`, `THIRD_PARTY_NOTICES.md`, `docs/ARCHITECTURE.md`, `docs/CODEBASE_INDEX.md`, `docs/DATABASE_SCHEMA.md`, `docs/DEVELOPMENT.md`, `docs/FEATURE_REGISTRY.md`, `docs/USER_GUIDE.md`, `docs/VEHICLE_CONFIG_IMPORT.md`, `docs/VERIFICATION.md`, `docs/FIREBASE_SETUP.md` (new), `docs/development/DECISION_LOG.md`, `docs/development/DOCUMENTATION_MAP.md`, `docs/development/RELEASE1_ARCHITECTURE_REPORT.md` (new), this ledger.
- **Outstanding risks / notes:** `app/google-services.json` is absent and must be supplied from the user's Firebase project (not fabricated); `app/build.gradle.kts` stays guest-only via conditional Google Services plugin and unconfigured auth fallback. Real Google sign-in, persisted session restore, reauthentication/account deletion against Firebase, and deployment of `firestore.rules` are **not runtime-verified** until config exists; follow `docs/FIREBASE_SETUP.md` and its section 6 checklist. Release 1 has no cloud sync and no production release was made.

### AGENT-20261222-CHUNK6 — README, screenshots & documentation restructuring (Chunk 6)
- **Agent/session:** OpenCode Mobile session (Chunk 6 documentation)
- **Status:** Completed
- **Started:** 2026-12-22 (UTC)
- **Completed:** 2026-12-22 (UTC)
- **Branch:** `main`
- **Base commit:** `ba79d738b34542fdea3b1c7ad128976075f0c934`
- **Files in scope:**
  - `README.md` (concise landing page, stable download/quick start, hero
    screenshots, collapsible remaining gallery, links only for technical detail)
  - `docs/DEVELOPMENT.md` (architecture/module structure, tech stack/setup,
    workflow/conventions, tests/builds, moved technical/development content)
  - new `docs/VERIFICATION.md` (verification strategy, test/CI matrix,
    feature checklist, device/manual requirements, limitations)
  - `docs/CALCULATION_LOGIC.md` (accuracy review and moved calculation details)
  - `docs/ARCHITECTURE.md`, `docs/USER_GUIDE.md`, `docs/FEATURE_REGISTRY.md`,
    `docs/DATABASE_SCHEMA.md`, `docs/CODEBASE_INDEX.md`, `SUPPORT.md`
    (targeted stale-claim alignment found during accuracy review)
  - `docs/development/DOCUMENTATION_MAP.md` (add VERIFICATION authority/triggers)
  - `docs/development/AGENT_TASK_LEDGER.md` (this entry)
- **Objective:** Make `README.md` a concise, accurate landing page for the
  published stable release with a verified v5.6.0 APK link, honest three-step
  first-run quick start and all 16 genuine screenshots (four hero + 12 inside a
  GitHub-compatible `<details>` gallery), while relocating technical,
  verification and calculation detail into linked docs without duplication or
  contradictions. Documentation-only; no app source, schema, release artifact
  or screenshot file changes.
- **Depends on:** —
- **Latest commit:** `1ccadfbd46668e68c809a242b48361baa2ff17e4` — `docs: restructure README and verification documentation (Chunk 6)` (this ledger entry recorded in a follow-up docs commit).
- **Tests/verification:**
  - `./gradlew --no-daemon :app:testDebugUnitTest` — BUILD SUCCESSFUL, 326 tests across 34 files, 0 failures/errors (current-main XML results; docs-only change, no source touched).
  - Documentation validation: README/doc relative links and anchors resolve; 16/16 screenshots embedded and present (4 hero in a 4-column table + 12 in grouped `<details>`); HTML tags/tables balanced; all formulas/counts/version claims checked against source and release metadata.
  - `v5.6.0` stable release verified via GitHub API/HTTP: non-draft/non-prerelease, published 2026-12-12, `FleetPulse-5.6.0-release.apk` URL returns HTTP 200 (2,690,261 bytes).
- **Docs updated:** `README.md`, `SUPPORT.md`, `docs/DEVELOPMENT.md`,
  `docs/VERIFICATION.md` (new), `docs/CALCULATION_LOGIC.md`,
  `docs/ARCHITECTURE.md`, `docs/FEATURE_REGISTRY.md`, `docs/USER_GUIDE.md`,
  `docs/DATABASE_SCHEMA.md`, `docs/CODEBASE_INDEX.md`,
  `docs/development/DOCUMENTATION_MAP.md`, this ledger.
- **Outstanding risks / notes:** `v5.6.0` (254 JVM tests / 26 files, schema v7,
  backup v6) does not include current-`main` Chunks 3–5 work (326 tests / 34
  files, schema v8, backup v7); README and docs now label that scope. Full
  device acceptance and the signed-install update-check check remain pending;
  `BackupManager.kt` doc-comment `"version": 2` drift is documented in
  `FEATURE_REGISTRY.md` and intentionally not code-edited in this docs task.

### AGENT-20261222-CHUNK5 — Navigation, onboarding chip & Quick Entry discoverability (Chunk 5)
- **Agent/session:** OpenCode Mobile session (Chunk 5 implementation)
- **Status:** Completed
- **Started:** 2026-12-22 (UTC)
- **Completed:** 2026-12-22 (UTC)
- **Branch:** `main`
- **Base commit:** `e7e8d48c380918afbc9787a02ce01e2c1db824a3`
- **Files in scope:**
  - update: `app/src/main/java/com/fleetpulse/app/MainActivity.kt`
    (sticky sub-page host, setup-chip dismissal, Quick Entry speed dial)
  - update: `app/src/main/java/com/fleetpulse/app/ui/components/Common.kt`
    (shared `SubpageScaffold` pinned app-bar scaffold)
  - new: `app/src/main/java/com/fleetpulse/app/ui/screens/QuickEntryDial.kt`
    (single-tap four-option speed dial)
  - new: `app/src/main/java/com/fleetpulse/app/ui/screens/QuickEntryDialModel.kt`
    (pure ordering/availability model for the speed dial)
  - update (sticky top app bar on 14 More sub-pages):
    `ui/screens/AnalysisScreen.kt`, `CalibrationScreen.kt`,
    `SettingsScreen.kt`, `DataManagementScreen.kt`, `UserGuideScreen.kt`,
    `VerificationScreen.kt`, `FeedbackHubScreen.kt`,
    `EmailFeedbackScreen.kt`, `AboutScreen.kt`, `TripPlanScreen.kt`,
    `SupportFleetPulseScreen.kt`, `BugReportScreen.kt`,
    `FeatureRequestScreen.kt`, `GeneralFeedbackScreen.kt`
  - update: `data/prefs/AppPreferences.kt`, `ui/MainViewModel.kt`,
    `ui/screens/OnboardingScreen.kt`, `res/values/strings.xml`
    (chip close + persisted dismissal, replay reset, speed-dial strings)
  - tests: new `app/src/test/java/com/fleetpulse/app/ui/screens/QuickEntryDialTest.kt`
  - docs: `CHANGELOG.md`, `docs/FEATURE_REGISTRY.md`, `docs/CODEBASE_INDEX.md`,
    `docs/USER_GUIDE.md`, `docs/ARCHITECTURE.md`, this ledger
- **Objective:** Chunk 5 only — pin visible Back/title app bars on every More
  sub-page while only content scrolls; add a persisted dismiss control to the
  setup chip above the bottom bar and reset it only on replay onboarding; replace
  Quick Entry long-press discovery with a single-tap compact four-option speed
  dial with the primary action nearest the thumb. No Chunk 6, no calculation or
  data-logic changes, no DB/backup migration.
- **Depends on:** `AGENT-20261221-CHUNK4` (completed).
- **Latest commit:** `fee6cc4` — `feat(ui): sticky More app bars, dismissible setup chip, Quick Entry speed dial`; this ledger update is a separate docs commit.
- **Tests/verification:**
  - `./gradlew :app:testDebugUnitTest` — 34 files / 326 tests, 0 failures
    (new `QuickEntryDialTest` 5 tests: primary last/nearest thumb, last-used
    highlight, unavailable disabled fallback, maintenance primary, empty-fleet
    add-vehicle fallback).
  - `./gradlew :app:assembleDebug` — success.
  - `./gradlew :app:lintDebug` — success (0 errors, 26 warnings).
  - Device (`127.0.0.1:5555`, POCO F5): `install -r`, clean launch, no FATAL/ANR.
    Checked all 14 More sub-pages by opening, scrolling content and confirming
    Back/title bounds stayed pinned before Back returned to More; top-level More
    and bottom navigation unchanged. Small-screen test at 720x1280 / density 320
    (restored to 1080x2400 / 440 afterwards) confirmed pinned Analysis top bar,
    Back return and Quick Entry popup fit. Setup chip: close (`Dismiss setup
    shortcut`, 48dp) hides the minimized chip and persists
    `onboarding_chip_dismissed=true` in DataStore across force-stop/relaunch;
    replay onboarding resets both `onboarding_complete` and
    `onboarding_chip_dismissed`, restoring the chip, and tapping the chip resumes
    its saved step. Quick Entry: one tap on the 56dp FAB opens four 56dp rows
    above it; last-used action sits last/highlighted, outside tap and Back close
    the modal popup, selecting EV charge opens the EV form and makes it last-used
    next time; TalkBack content descriptions present on FAB, close control and
    rows. Screenshot: `.opencode/screenshots/latest.png`.
- **Docs updated:** `CHANGELOG.md`, `docs/FEATURE_REGISTRY.md`,
  `docs/CODEBASE_INDEX.md`, `docs/USER_GUIDE.md`, `docs/ARCHITECTURE.md`,
  this ledger.
- **Outstanding risks / notes:** No DB schema, backup-format, calculation or
  data-logic changes. Device fleet contained both EV and fuel vehicles, so the
  disabled EV/fuel row UI was covered by `QuickEntryDialTest` and code review
  rather than a live disabled-row screen. `SubpageScaffold` deliberately consumes
  zero extra window insets because the root shell already applies safe drawing.

### AGENT-20261221-CHUNK4 — AI-first vehicle addition & configuration import (Chunk 4)
- **Agent/session:** OpenCode Mobile session (Chunk 4 implementation)
- **Status:** Completed
- **Started:** 2026-12-21 (UTC)
- **Completed:** 2026-12-22 (UTC)
- **Branch:** `main`
- **Base commit:** `593d465332ecbcd047e74d3388e67eb0fcf3192d`
- **Files in scope:**
  - new: `app/src/main/java/com/fleetpulse/app/domain/VehicleConfigImport.kt`,
    `app/src/main/java/com/fleetpulse/app/ui/screens/AiVehicleSetupScreen.kt`
  - update: `app/src/main/java/com/fleetpulse/app/ui/screens/VehicleSetupWizard.kt`
    (AI-first entry card + manual fallback prefill/state preservation)
  - tests: new `app/src/test/java/com/fleetpulse/app/domain/VehicleConfigImportTest.kt`
  - docs: `CHANGELOG.md`, `docs/USER_GUIDE.md`, `docs/FEATURE_REGISTRY.md`,
    `docs/CODEBASE_INDEX.md`, `docs/ARCHITECTURE.md`, `docs/VEHICLE_CONFIG_IMPORT.md`
    (schema/flow contract), `docs/development/DOCUMENTATION_MAP.md`, this ledger
- **Objective:** Chunk 4 only — make AI-assisted vehicle setup the primary Add
  Vehicle path with minimal optional inputs, a schema-derived copyable prompt,
  paste/.json file input parsed locally, strict validation and editable review,
  duplicate confirmation, and an always-available manual fallback that preserves
  entered information. No in-app AI/API calls, no automatic external
  transmission, no new keys/credentials, no schema migration.
- **Depends on:** `AGENT-20261212-CHUNK3` (completed) — no Chunk 5 work.
- **Latest commit:** `ef4aca3` — `feat(vehicle-setup): add AI-first vehicle addition and config import`; this ledger update is a separate docs commit
- **Tests/verification:**
  - `./gradlew :app:testDebugUnitTest` — 33 files / 321 tests, 0 failures (new `VehicleConfigImportTest` 24 tests)
  - `./gradlew :app:assembleDebug` — success
  - `./gradlew :app:lintDebug` — success
  - Device (`127.0.0.1:5555`) after `install -r`: clean launch, no FATAL/ANR. Find showed the `Recommended · Add with AI research` card above the preserved catalogue/manual options; entering a clue (`SmokeTestScooter`) updated the generated prompt (schema/version/enums/spec keys + clue shown); Copy prompt showed the copied confirmation; invalid pasted JSON showed the single-object error; a pushed `.json` opened through the system document picker and parsed into the editable review with `Imported · Verified`, `Imported · Estimated` and `Unknown` labels; Save on a matching vehicle opened the `Possible duplicate vehicle` dialog naming Demo EV 1 and Cancel left data unchanged; Manual fallback opened Details prefilled with `SmokeTestScooter`, and returning to Find → AI restored the entered clue. Screenshot: `.opencode/screenshots/latest.png`.
- **Docs updated:** `CHANGELOG.md`, `docs/USER_GUIDE.md`, `docs/FEATURE_REGISTRY.md`, `docs/CODEBASE_INDEX.md`, `docs/ARCHITECTURE.md`, `docs/VEHICLE_CONFIG_IMPORT.md`, `docs/development/DOCUMENTATION_MAP.md`, this ledger.
- **Outstanding risks / notes:** No DB/backup migration was required; imported values use existing `Vehicle` columns plus canonical `referenceRawJson`. There is no in-app AI API, network call, account or key. Device smoke deliberately canceled at duplicate confirmation rather than adding/saving a test vehicle, so final persistence was verified through the JVM mapping/validation tests and the existing `saveVehicle` path; no new instrumented tests were added.

### AGENT-20261212-CHUNK3 — Maintenance & vehicle configuration (Chunk 3)
- **Agent/session:** OpenCode Mobile session (Chunk 3 implementation)
- **Status:** Completed
- **Started:** 2026-12-12 (UTC)
- **Completed:** 2026-12-21 (UTC)
- **Branch:** `main`
- **Base commit:** `e341e74b05949e8b5c8c8c4bc2c9b0b63800c2cc`
- **Files in scope:**
  - `app/src/main/java/com/fleetpulse/app/domain/` — new `ServiceSchedule.kt`, `MaintenanceReminderPlanner.kt`, `ReferenceSpecs.kt`, `ReferenceRelink.kt`; `CalcEngine.kt`
  - `app/src/main/java/com/fleetpulse/app/data/db/Entities.kt`, `FleetDatabase.kt`, `app/schemas/.../8.json` (v8: schedules + parts)
  - `app/src/main/java/com/fleetpulse/app/data/repo/FleetRepository.kt`, `data/prefs/AppPreferences.kt`
  - `app/src/main/java/com/fleetpulse/app/data/backup/BackupManager.kt` (v7)
  - `app/src/main/java/com/fleetpulse/app/FleetPulseApp.kt`, `MainActivity.kt`, `ui/MainViewModel.kt`
  - `app/src/main/java/com/fleetpulse/app/ui/screens/` — `MaintenanceScreen.kt`, `VehiclesScreen.kt`, `DashboardScreen.kt`, `DashboardPresentation.kt`, new `VehicleReferenceDialogs.kt`
  - `app/src/main/java/com/fleetpulse/app/notifications/ReminderWorker.kt`
  - tests under `app/src/test/` (new `ServiceScheduleTest`, `ReminderPlannerTest`, `ReferenceSpecsTest`, `ReferenceRelinkTest`, `BackupV7Test`, `MaintenanceCategoryTest`) and new `app/src/androidTest/.../MigrationTest.kt`
  - `app/build.gradle.kts`, docs and this ledger
- **Objective:** Chunk 3 only — reference-driven automated maintenance reminders with an editable one-tap Done flow, reference specifications in the vehicle profile, a standalone Oil Change category, "All" first in maintenance filters, and relinking an existing vehicle to an updated reference record without touching history. No Chunk 4 work.
- **Depends on:** `AGENT-20261211-CHUNK2`
- **Latest commit:** `ca3538e` — `feat(maintenance): add Chunk 3 schedules, specs, Oil Change and relink`; this ledger update is a separate docs commit
- **Tests/verification:** `./gradlew :app:testDebugUnitTest` — 32 files / 297 tests, 0 failures; `./gradlew :app:assembleDebug` — success; `./gradlew :app:lintDebug` — success; `./gradlew :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.fleetpulse.app.data.db.MigrationTest` — 2 tests, 0 failures (v7→v8 and v6→v8). Device (`127.0.0.1:5555`) after `install -r`: clean launch, no FATAL/ANR, Maintenance "All" chip leftmost and selected; screenshot `.opencode/screenshots/latest.png`. Device had no vehicles/data after install, so schedule/reference flows were exercised by JVM tests rather than interactive UI on this pass.
- **Docs updated:** `CHANGELOG.md`, `docs/CALCULATION_LOGIC.md`, `docs/CODEBASE_INDEX.md`, `docs/DATABASE_SCHEMA.md`, `docs/FEATURE_REGISTRY.md`, `docs/USER_GUIDE.md`, this ledger.
- **Outstanding risks / notes:** DB v8 + backup v7 are additive and backward-compatible; derived reminders are suppressed by a manual pending reminder for the same vehicle+category and deduped by `status|dueDate|dueKm` signature in DataStore; missing reference intervals produce no invented schedule; schedule category is an editable heuristic; background-work limits may defer reminder checks; device UI smoke could not cover populated vehicle/schedule dialogs because this install had no stored vehicles.

### AGENT-20261212-HOME-UX — Home dashboard guided, action-oriented redesign
- **Agent/session:** OpenCode Mobile session (Home dashboard UX redesign)
- **Status:** Completed
- **Started:** 2026-12-12 (device-local)
- **Completed:** 2026-12-12 (device-local)
- **Branch:** `main`
- **Files in scope:**
  - `app/src/main/java/com/fleetpulse/app/ui/screens/DashboardScreen.kt`
  - `app/src/main/java/com/fleetpulse/app/ui/screens/DashboardInsights.kt`
  - `app/src/main/java/com/fleetpulse/app/ui/screens/AnalysisScreen.kt`
  - `app/src/main/java/com/fleetpulse/app/MainActivity.kt`
    (`onOpenVehicle`, `analysis?tab=…`, `vehicles?focus=…`, route normalisation)
  - `app/src/main/java/com/fleetpulse/app/ui/screens/VehiclesScreen.kt`
    (scroll to the focused vehicle)
  - `app/src/main/java/com/fleetpulse/app/ui/components/Charts.kt`
    (category-label ellipsis)
  - new: `app/src/main/java/com/fleetpulse/app/ui/screens/DashboardPresentation.kt`
  - new: `app/src/test/java/com/fleetpulse/app/ui/screens/DashboardPresentationTest.kt`
  - `CHANGELOG.md`, `docs/USER_GUIDE.md`, `docs/FEATURE_REGISTRY.md`,
    `docs/ARCHITECTURE.md`, `docs/CODEBASE_INDEX.md`, this ledger
  - `strings.xml` needed no change; new Home copy is in the composable
- **Objective:** Reorganize Home around a guided hierarchy (scope → vehicles →
  attention → running summary → mileage → detailed analytics links), move
  charts/SoH/next-event detail to Analysis, and make empty/low-data states
  honest and compact. UI/information architecture only — no formula, schema or
  backup changes.
- **Depends on:** —
- **Latest commit:** `28cb76c` (code + docs); this ledger update is a separate docs commit
- **Tests/verification:** `./gradlew :app:testDebugUnitTest` — 254 tests, 0
  failures (includes 5 new `DashboardPresentationTest` cases);
  `./gradlew :app:assembleDebug` — green. Device (POCO F5, `127.0.0.1:5555`):
  `install -r` preserving data, clean launch, no FATAL/ANR; verified All-all-time,
  single-vehicle, no-usage-in-period, 6-vehicle collapsed/expanded, Garage focus
  scroll, Analysis `usage`/`costs`/`energy` tabs and SoH card. Screenshots in
  `.opencode/screenshots/final-home-*.png`, `final-analysis-usage.png`,
  `analysis-costs.png`, `analysis-energy.png`.
- **Docs updated:** `CHANGELOG.md`, `docs/USER_GUIDE.md`,
  `docs/FEATURE_REGISTRY.md`, `docs/ARCHITECTURE.md`, `docs/CODEBASE_INDEX.md`,
  this ledger.
- **Outstanding risks / notes:** moves existing Home charts into Analysis tabs
  and adds optional `tab`/`focus` route arguments; no formula, schema or backup
  change. The global quick-entry FAB still overlays mid-scroll list content (as
  before). `VehiclesScreen` scroll target is index-based (header + active list).

### AGENT-20261201-GIT-01 — Batch 2 stash audit and vehicle-reference asset sync
- **Agent/session:** OpenCode Mobile session (git/CI repair)
- **Status:** Completed
- **Started:** 2026-12-01 (device-local)
- **Branch:** `main`
- **Files in scope:** `app/src/main/assets/vehicle-reference/` (regenerated
  mirror only), `docs/development/AGENT_TASK_LEDGER.md`
- **Objective:** reconcile (not drop) `stash@{0}` by proving every meaningful
  change is already in `main` or superseded by the cumulative batch 3/4 data;
  then run the canonical `syncVehicleReferenceAssets` Gradle task so the
  committed Android assets mirror `vehicle-reference/` again and the asset-drift
  CI step passes. Do not touch tag `v5.4.0` or its release.
- **Latest commit:** `87ef596` — `fix(assets): mirror vehicle-reference v1.3.0-batch4 into Android assets`
- **Tests/verification:** `python3 vehicle-reference/scripts/validate_database.py`
  and the asset-copy validator both pass (131 records, 455 sources, 0 errors);
  `diff -r vehicle-reference app/src/main/assets/vehicle-reference` is clean;
  `:app:testDebugUnitTest` passes. CI asset-drift step is unblocked; GitHub
  Android CI run `46774424190` (after push) passed the validation step.
- **Docs updated:** this ledger; `CHANGELOG.md` records the fix.
- **Stash evidence:** all 30 tracked + 30 untracked vehicle records and the
  batch-2 report in `stash@{0}` are byte-identical to current `main`; every
  stash-only record is already present. The stash was **not dropped** and
  remains available for the user to review.
- **Outstanding risks / notes:** stash retained by design; batch 3/4 data came
  from another agent's commits `4a2e54d` / `c6a6387`.

### AGENT-20261130-WIZ-01 — Wizard step tabs, sticky headers and save summary
- **Agent/session:** OpenCode Mobile session (roadmap chunk 7)
- **Status:** Completed
- **Started:** 2026-11-30 (device-local)
- **Branch:** `main`
- **Files in scope:**
  - `app/src/main/java/com/fleetpulse/app/ui/screens/VehicleSetupWizard.kt`
  - new: `app/src/test/java/com/fleetpulse/app/ui/screens/WizardStepNavigationTest.kt`
  - `app/build.gradle.kts` (version bump at release only)
  - `CHANGELOG.md`, `docs/USER_GUIDE.md`, `docs/ARCHITECTURE.md`,
    `docs/FEATURE_REGISTRY.md`, this ledger
- **Objective:** make the four-step add-vehicle wizard navigable through a
  visible step-tab strip (jump back to any reachable step), pin the search field
  and Details section headers while scrolling, and add a read-only Summary card
  on Details showing exactly what will be saved.
- **Depends on:** —
- **Latest commit:** `7beb90f` — chore(release): version 5.4.0 (feature
  `bc570dc`, docs `a584ca7`; tag `v5.4.0`)
- **Tests/verification:**
  - `./gradlew :app:testDebugUnitTest` — 141 tests, 0 failures (7 new
    `WizardStepNavigationTest` cases).
  - `./gradlew :app:lintRelease :app:assembleRelease :app:bundleRelease` —
    green with the release keystore.
  - Release CI run `46426952012` — success; APK/AAB checksums and the
    `CN=FleetPulse Release` certificate verified; `versionName 5.4.0`,
    `versionCode 15`.
  - Device smoke test on POCO F5 (5.4.0 over 5.3.1 data): tab strip renders
    `1 Find · 2 Brand · 3 Model · 4 Details`; Details is disabled before a
    category exists; a catalogue search result jumps straight to Details;
    completed tabs show checks; tapping Model/Details jumps back and forward;
    the search field and Details section headers stay pinned while scrolling;
    the Summary card lists the model, energy source, battery values and
    defaults; closing without saving left both vehicles and 580 km intact; no
    FATAL/ANR in logcat.
- **Docs updated:** `CHANGELOG.md` (5.4.0), `README.md` (test table/count),
  `docs/USER_GUIDE.md`, `docs/ARCHITECTURE.md`, `docs/FEATURE_REGISTRY.md`,
  `docs/CODEBASE_INDEX.md`, `docs/DEVELOPMENT.md`,
  `docs/development/DOCUMENTATION_MAP.md`, `docs/development/RELEASE_HISTORY.md`,
  this ledger
- **Outstanding risks / notes:** no schema, backup-format or calculation change.
  Screenshots: `.opencode/screenshots/540-wizard-tabs.png`,
  `540-wizard-sticky.png`, `540-wizard-summary.png`.


---

## Observed concurrent work (facts from Git history)

Factual notes about commits observed landing while sessions were active. Add a
row when you notice another session's commit mid-task; do not interpret, just
record.

| Date (UTC) | Commit | Subject | Impact on other tasks |
|---|---|---|---|
| 2026-11-30 | `cd6fb70` | feat(calibration): confirmed curve replacement, batch writes, per-vehicle clear and tariff coverage | Touched CalibrationScreen, SettingsScreen, QuickEntryScreen, MainViewModel, CalcEngine, FleetRepository, FleetDatabase |
| 2026-11-30 | `dfd94dc` | docs: calibration replacement flow, tariff defaults and coverage warnings | Updated USER_GUIDE / CALCULATION_LOGIC / ARCHITECTURE |
| 2026-11-30 | `ead42c4` | chore(release): version 5.3.1 | `app/build.gradle.kts` versionName 5.3.1, versionCode 14; tag `v5.3.1` → `ead42c4` |
