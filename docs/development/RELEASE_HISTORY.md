# Release History — coordination index

Operational index of releases for agents: which tag maps to which commit, and
where the authoritative notes live. **Release notes are authoritative in
[CHANGELOG.md](../../CHANGELOG.md)** — this table never duplicates their
content, it only indexes it. Versioning rules, signing, and the publishing
checklist: [../RELEASE_PROCESS.md](../RELEASE_PROCESS.md).

> Agents: update this table as part of [Workflow 5 — Release
> preparation](AGENT_WORKFLOW.md). Verify every row against `git tag -l` and
> `git log` before trusting it; a row can drift if a tag was created without
> updating this file.

## Index

| Version | Tag | Commit | Tag date | Notes | Highlights |
|---|---|---|---|---|---|
| 4.1.1 | `v4.1.1` | `fbf6da8` | 2026-11-17 | [CHANGELOG](../../CHANGELOG.md) | Public baseline |
| 4.2.0 | `v4.2.0` | `bda6d87` | 2026-11-19 | [CHANGELOG](../../CHANGELOG.md) | — |
| 4.3.0 | `v4.3.0` | `6cb8b45` | 2026-11-19 | [CHANGELOG](../../CHANGELOG.md) | — |
| 4.4.0 | `v4.4.0` | `19525c7` | 2026-11-20 | [CHANGELOG](../../CHANGELOG.md) | — |
| 4.5.0 | `v4.5.0` | `c5e8ada` | 2026-11-20 | [CHANGELOG](../../CHANGELOG.md) | — |
| 5.0.0 | `v5.0.0` | `201d398` | 2026-11-20 | [CHANGELOG](../../CHANGELOG.md) | Universal vehicle support, batched reference database |
| 5.1.0 | `v5.1.0` | `ca55e19` | 2026-11-29 | [CHANGELOG](../../CHANGELOG.md) | Four-step add-vehicle wizard hosted once |
| 5.2.0 | `v5.2.0` | `1ec56b2` | 2026-11-29 | [CHANGELOG](../../CHANGELOG.md) | Calibration template cards (16S/13S NMC) |
| 5.2.1 | `v5.2.1` | `816cf0c` | 2026-11-29 | [CHANGELOG](../../CHANGELOG.md) | Fix: restore nulls, v2 migration repair, component-exact UPI, timestamped backups |
| 5.2.2 | `v5.2.2` | `a0f6f3e` | 2026-11-29 | [CHANGELOG](../../CHANGELOG.md) | Fix: backup `null` / leftover `"null"` text handling for vehicle string fields |
| 5.3.0 | `v5.3.0` | `1a22a39` | 2026-11-30 | [CHANGELOG](../../CHANGELOG.md) | Break-even planning; schema v5; backup v4 |
| 5.3.1 | `v5.3.1` | `ead42c4` | 2026-11-30 | [CHANGELOG](../../CHANGELOG.md) | Calibration replace-in-transaction + clearing; tariff "Default now" and coverage warnings |
| 5.4.0 | `v5.4.0` | `7beb90f` | 2026-11-30 | [CHANGELOG](../../CHANGELOG.md) | Wizard step tabs, sticky headers and save summary |
| 5.5.0 | `v5.5.0` | `5213643` | 2026-12-02 | [CHANGELOG](../../CHANGELOG.md) | Trip estimate, AI calibration prompt, Quick Entry defaults, wizard summary/category guard, star/share, app update check |
| 5.6.0 | `v5.6.0` | `5abbd6a` | 2026-12-12 | [CHANGELOG](../../CHANGELOG.md) | Guided Home redesign (attention list, honest empty states, charts and SoH moved to Analysis), usage/calculation integrity (battery % on charges, ride-only exclusion, tariff prefill, vehicle-specific plausible distance, JSON import), schema v7 / backup v6 |
| 5.7.0 | `v5.7.0` | `7efab06` | 2026-12-25 | [CHANGELOG](../../CHANGELOG.md) | Release 1 optional account/Firebase foundation, Release 2 personal sync, Release 3 shared vehicles/roles/invitations; service schedules/specs/relink, AI-first vehicle setup, pinned More bars, Quick Entry speed dial; schema v11 / backup v8 |
| 5.7.1 | `v5.7.1` | `816f2c9` | 2026-12-25 | [CHANGELOG](../../CHANGELOG.md) | Patch rebuild of 5.7.0 with the same behavior/schema v11/backup v8; Release workflow requires/injects encrypted `FIREBASE_GOOGLE_SERVICES_JSON` and verifies Firebase APK resources; configured public APK/AAB (historical 5.7.0 assets remain guest-only) |
| 5.7.2 | `v5.7.2` | `0165a02` | 2026-12-26 | [CHANGELOG](../../CHANGELOG.md) | Patch release of sync/restore/archive fixes: settings excluded from first-sync counts, vehicle payload/archive rules expression budget, full-replacement v8 restore with `UNVERIFIED` shared placeholders, restored shared-row adoption/reconciliation; JVM 417 tests, rules 25/25; signed configured public APK/AAB |
| 5.8.0 | `v5.8.0` | `c81fe4b` | 2026-12-27 | [CHANGELOG](../../CHANGELOG.md) | Backwards-compatible minor release: usage-log import vehicle selection, explicit `fleetpulse.usage.v2` fill-type provenance (legacy v1 readable), canonical short vehicle display references, shared-calibration coverage; JVM 425 tests / 44 files, unchanged rules 25/25; signed configured public APK/AAB |
| 5.9.0 | `v5.9.0` | `a87cc5c` | 2026-12-28 | [CHANGELOG](../../CHANGELOG.md) | Backwards-compatible minor release: ageing-aware Full Charge observations (confirmed Full Charge stays 100% with lower observed voltage) and optional user-confirmed adaptive 100% calibration update preserving lower/middle points and history; Quick Entry warning/action, Battery Calibration Status, schema v12 / backup v8 optional metadata, rules metadata allowlist/validation; JVM 443 tests / 45 files, rules 25/25 and redeployed, MigrationTest 7/7; signed configured public APK/AAB |
| 5.10.0 | `v5.10.0` | `8d91534` | 2026-12-28 | [CHANGELOG](../../CHANGELOG.md) | Backwards-compatible minor release: EV-vs-petrol break-even redesigned into actual-use payback in days (running-cost difference × actual logged daily average distance; EV cost without double-counting battery wear; legacy `bepHorizonMonths` preserved but ignored); JVM 448 tests / 45 files, lint 0 errors/29 warnings; schema v12 / backup v8 / rules unchanged; signed configured public APK/AAB |
| 5.11.0 | `v5.11.0` | `4128524` | 2026-12-29 | [CHANGELOG](../../CHANGELOG.md) | Backwards-compatible minor release: UI/usability polish (scrollable inset-safe dialogs with fixed action footers, non-truncating setup reference bar, reference specs/relink inset padding, trip vehicle-chip scrolling/selection, system-following light/dark status palettes and night resources, contextual long-press tooltips/48dp help icons) plus manifest-driven in-app updates (schema-v1 `update-manifest.json` release asset, `versionCode`-authoritative checks with legacy fallback, unique 24h WorkManager plus throttled startup/resume checks, Home update chip, resumable verified APK download, system-installer hand-off, no silent install); JVM 498 tests / 50 files, lint 0 errors/29 warnings; schema v12 / backup v8 / rules and formulas unchanged; first release publishing `update-manifest.json`; signed configured public APK/AAB |
| 5.12.0 | `v5.12.0` | `5d56ecb` | 2026-12-30 | [CHANGELOG](../../CHANGELOG.md) | Backwards-compatible minor release: configurable range reserve (default 15%, valid 0–50%), shared `RangeRecommendation` full/remaining/reserved/usable range and recommended charge/refuel odometer across Dashboard/Analysis/forecasts/Trip estimate, additive Room schema v13 (`MIGRATION_12_13`), backup v8/sync schema 1 optional `reservePercent`, local `firestore.rules` validation (not run/deployed); JVM 510 tests / 51 files, lint 0 errors/29 warnings; second release publishing `update-manifest.json`; signed configured public APK/AAB |
| 5.13.0 | `v5.13.0` | `86deeac` | 2026-12-31 | [CHANGELOG](../../CHANGELOG.md) | Backwards-compatible minor release: advanced cost calculations (Milestone 6) — conventional/BaaS ownership and subscription inputs, editable petrol comparison assumptions, estimated ownership savings cards separated from recorded spend, optional rooftop solar charging assumptions, additive Room schema v14 (`MIGRATION_13_14`), backup v8/sync schema 1 optional fields with unset nullable fields omitted, local `firestore.rules` validation (26/26 local, not deployed); JVM 531 tests / 52 files, lint 0 errors/29 warnings, MigrationTest 9/9, targeted emulator UI pass; third release publishing `update-manifest.json`; signed configured public APK/AAB |
| 5.14.0 | `v5.14.0` | `c3e2e1e` | 2026-12-31 | [CHANGELOG](../../CHANGELOG.md) | Backwards-compatible minor release: History analytics (Milestone 7) — dedicated one-vehicle EV/ICE analytics screen, daily added-vs-consumed chart allocating consumption only across closed verified full-to-full intervals, date-grouped session feed, local-only DataStore filter/customization preferences; no Room schema/backup/sync/rules/calculation changes from v5.13.0; JVM 541 tests / 53 files, lint 0 errors/29 warnings; fourth release publishing `update-manifest.json`; signed configured public APK/AAB |
| 5.15.0 | `v5.15.0` | `3aca515` | 2026-12-31 | [CHANGELOG](../../CHANGELOG.md) | Backwards-compatible minor release: battery replacement management and generation-aware battery history (Milestone 8) — owner-only replacement records, additive Room schema v15 (`MIGRATION_14_15`), backup v9, sync/sharing generation support, local rules validation (26/26, not deployed); JVM 551 tests / 55 files, lint 0 errors/29 warnings; fifth release publishing `update-manifest.json`; signed configured public APK/AAB |
| 5.16.0 | `v5.16.0` | `b9650c2` | 2027-01-01 | [CHANGELOG](../../CHANGELOG.md) | Backwards-compatible minor release: vehicle-reference database Batch 5 (`1.4.0-batch5`: four source-verified records, 135 records / 42 manufacturers / 469 sources, 131 historical records byte-identical) and catalogue search typo tolerance/model-first display (Milestone 9) — no Room schema/backup/sync/rules changes; JVM 555 tests / 55 files, lint 0 errors/29 warnings; sixth release publishing `update-manifest.json`; signed configured public APK/AAB |

## Facts agents frequently need

- Current app version lives in `app/build.gradle.kts` (`versionName`,
  `versionCode`) — always read it from there, never from docs.
- Schema version and backup format version are documented in
  [../DATABASE_SCHEMA.md](../DATABASE_SCHEMA.md) and defined in
  `data/db/FleetDatabase.kt` / `data/backup/BackupManager.kt`.
- `BackupManager.VERSION` is currently **8** and imports versions 1–8 (plus legacy v4 web-state).
- Room schema version is currently **14** with migrations 1→2 … 11→12, 12→13 and 13→14.
- Tags are immutable once published; ship a patch instead of moving a tag.
- Pre-release verification for 5.6.0 (from CHANGELOG): 254 unit tests green;
  `verify.sh` and the tag workflow's `lintRelease assembleRelease
  bundleRelease` green with the release keystore. Published 2026-12-12 as a
  signed APK (2,690,261 bytes), AAB and `SHA256SUMS`; APK signer
  `CN=FleetPulse Release` (`SHA-256 eb501a2d…b9bb1`), the same key as 5.5.0.
- Pre-release verification for 5.7.0: `./scripts/verify.sh` green with 408 JVM
  tests across 43 files, 0 failures, lint 0 errors (29 warnings), debug APK;
  local `:app:lintRelease :app:assembleRelease :app:bundleRelease` green (8m46s);
  Android CI run `51718245751` green on `main` at `7efab06`. The first
  tag-triggered Release run `51718249529` failed before publication at
  `:app:compileReleaseKotlin` because the committed phone-tuned 1 GB Kotlin
  daemon heap hit `OutOfMemoryError` on a clean runner. CI-only 4 GB
  Gradle/Kotlin daemon overrides and a release-notes source-commit fix were
  committed on `main` (`eb0706b`); `workflow_dispatch` run `51718958893`
  (workflow from `main`, checkout `v5.7.0`) succeeded and published the signed
  stable release on 2026-12-25 (non-draft, non-prerelease, `latest`).
- Pre-release verification for 5.7.1: `./scripts/verify.sh` green (7m18s)
  with 408 JVM tests across 43 files, 0 failures, lint 0 errors (29 warnings),
  debug APK built; workflow YAML parsed and extracted shell steps passed
  `bash -n`; missing-secret simulation refused publication and the local
  config validated. Secret `FIREBASE_GOOGLE_SERVICES_JSON` was set without
  printing its contents.
- Pre-release verification for 5.9.0 (2026-12-28): `./scripts/verify.sh`
  green (2m 29s; **443 JVM tests across 45 files**, 0 failures/errors/skipped,
  lint 0 errors/29 warnings, debug APK built) on the version-bumped tree;
  local `:app:lintRelease :app:assembleRelease :app:bundleRelease` green
  (14m 18s). Rules emulator suite **25/25** (re-run with optional vehicle
  metadata allowlist/validation cases); rules and indexes redeployed to
  `fleetpulse-b9735` on 2026-12-28 and verified byte-identical to local
  `firestore.rules` (ruleset `1713642f-abcd-4504-a3c2-c5a199d4feb0`,
  39,713 bytes, SHA-256
  `72b53825a888c4e38e5c55de4b9bd24b467be72a97378f16a9edaf231bd43635`).
  Instrumented `MigrationTest` **7/7** passed on `emulator-5554` including
  v11→v12. A configured debug 5.9.0/22 build updated 5.8.0 on the POCO F5
  (`25ab73eb`, Android 17) with `install -r` preserving data and passed
  targeted manual verification of the Quick Entry lower-voltage Full Charge
  warning/action, lower-voltage Full Charge save, Battery Calibration Status
  card, conflict explanation, confirmed adaptive 100% update with lower/middle
  points unchanged, partial-charge non-promotion, and clean logcat; test
  entries and curve were removed afterward without uninstalling or clearing
  data.
- Published `v5.9.0` assets: `FleetPulse-5.9.0-release.apk` (4,879,157 bytes,
  SHA-256 `15276200e9b6cb09481fb026fc909765b1e4ef4dfb1c7c4e8ca57c42eeaa1621`),
  `FleetPulse-5.9.0-release.aab` (9,716,286 bytes, SHA-256
  `38166ab70bb2700939fc73ffcfedc2dcf5bf25df32796db19d05942e100d7466`) and
  `SHA256SUMS` (194 bytes, SHA-256
  `766da028d8ae09b86fb68fa22806c03a21c24da8153def9d525531d9395ea05d`);
  downloaded assets matched `SHA256SUMS` byte-for-byte. APK verifies with APK
  Signature Scheme v2, signer `CN=FleetPulse Release` (`SHA-256
  eb501a2dd0bfba88f5266691fa652835bf8f2dd8507cb5ef3b49d478f52b9bb1`), the same
  key as 5.5.0–5.8.0. `aapt2` confirmed `string/google_app_id` and
  `string/default_web_client_id` in the published APK and badging `5.9.0` /
  versionCode `22`. Release workflow run `52218400510` (push tag `v5.9.0`,
  ~6m 12s) and Android CI run `52218385554` (push `main`) both succeeded;
  publication was `2026-12-28T03:45:05Z`, built from commit
  `a87cc5cf9b0552b7debe0ffd6aa2fea3ad7ef2af`, non-draft/non-prerelease/
  `latest`. The published signed APK was verified offline with
  checksums/signature/resources; the targeted device pass used the configured
  debug 5.9.0 build, so the release-signed artifact was not installed on the
  phone this pass (no uninstall or data clear was performed). Historical
  v5.8.0 and earlier tags/assets remain unchanged.
- Pre-release verification for 5.11.0 (2026-12-29): fast-forward merged the
  Milestone 3 + 4 feature commit `b1a5f91` into `main` and committed release
  prep at `4128524fbc24c7457302ff8c7a416def0f73492b`
  (`chore(release): version 5.11.0`; `versionCode 24`). On the version-bumped
  tree `./scripts/verify.sh` was green (**BUILD SUCCESSFUL in 4m; 498 JVM tests
  across 50 files**, 0 failures/errors/skipped, lint **0 errors / 29 warnings**,
  debug APK 26,871,987 bytes with badging `5.11.0` / versionCode `24`). No Room
  schema (remains v12), backup format (remains v8), Firestore rules/indexes,
  calculation formulas, or sync semantics changed from v5.10.0. Historical
  `v5.10.0` (`1d9aa968…` tag object) and earlier releases and assets remain
  untouched.
- Published `v5.11.0` assets: `FleetPulse-5.11.0-release.apk` (4,929,037 bytes,
  SHA-256 `5607df84b711c5e707b0e4266038b59a2fa235d16adc5483f0e7470f763f43e1`),
  `FleetPulse-5.11.0-release.aab` (9,839,117 bytes, SHA-256
  `938bb8dd0e7ed7e0a8ae872294d9f7a79478027459262ec57985b21eb0894d3e`),
  `SHA256SUMS` (283 bytes, SHA-256
  `46e3526f6a2d73cdf51aa01173f82187c8398de7cd5e3fc67bf3d6a3335ec8d0`), and
  `update-manifest.json` (1,728 bytes, SHA-256
  `8078ded2ca21e794295f95e86b10bc90977199de3ecad23778187a87457f2916`);
  downloaded all four assets to `/tmp/opencode/release-511` and ran
  `sha256sum -c SHA256SUMS`; the APK, AAB, and manifest all matched. APK
  verifies with APK Signature Scheme v2, signer `CN=FleetPulse Release`
  (`SHA-256 eb501a2dd0bfba88f5266691fa652835bf8f2dd8507cb5ef3b49d478f52b9bb1`),
  the same key as 5.5.0–5.10.0. `aapt2` confirmed `string/google_app_id` and
  `string/default_web_client_id` in the published APK and badging `5.11.0` /
  versionCode `24`. The first published `update-manifest.json` has
  `schemaVersion` 1, `packageName` `com.fleetpulse.app`, `versionName` `5.11.0`,
  `versionCode` 24, official `apkUrl`/`htmlUrl` for tag `v5.11.0`,
  `apkSizeBytes` 4,929,037 and `apkSha256` matching the published APK
  byte-for-byte, `publishedAt` `2026-12-29T04:21:08Z`, `mandatory` `false`, and
  a 1,201-character `releaseNotes` field (the 1,200-character truncated
  CHANGELOG 5.11.0 excerpt plus `…`; the app's parser caps oversized notes the
  same way); its SHA-256 is included in `SHA256SUMS`. Annotated tag `v5.11.0`
  (tag object `9454577b949e5c87e282377a40a68ba271a1aa91`) points at release
  commit `4128524fbc24c7457302ff8c7a416def0f73492b`. Release workflow run
  `52447002349` (push tag `v5.11.0`, 04:13:24Z–04:21:15Z, ~7m 51s) and Android CI
  run `52447002566` (push `main`, 04:13:23Z–04:16:46Z, ~3m 23s) both succeeded;
  publication was `2026-12-29T04:21:12Z`, non-draft/non-prerelease/`latest`
  (GitHub Releases API `latest`), and the release body records release commit
  `4128524fbc24c7457302ff8c7a416def0f73492b`. The released APK was verified
  offline but not installed on the POCO F5: the on-phone package is the fresh
  debug 5.10.0/23 build with a different key, and no uninstall or data clearing
  was performed. The earlier debug smoke covered onboarding, Home empty state,
  About `You're up to date (5.10.0).`, manual check, and WorkManager scheduling;
  real newer-release download/installer/unknown-sources and mandatory/dismissed
  flows plus Milestone 3 device UI flows remain device/manual pending. Historical
  `v5.10.0` and earlier tags/assets remain unchanged.
- Pre-release verification for 5.12.0 (2026-12-29): Milestone 5 committed in
  `94edf91` (`feat(range): add Milestone 5 range and reserve recommendations`)
  and ledger evidence in `61e125e`; release prep committed at
  `5d56ecb96c6f87a87e6b02747f8214b0b37d590a` (`chore(release): version 5.12.0`;
  `versionCode 25`). On the version-bumped tree `./scripts/verify.sh` was green
  (`BUILD SUCCESSFUL in 7m 36s`; **510 JVM tests across 51 files**, 0
  failures/errors/skipped, lint **0 errors / 29 warnings**, debug APK 26,888,371
  bytes with badging `5.12.0` / versionCode `25`). Room schema **v13** adds
  additive `app_settings.reservePercent REAL NOT NULL DEFAULT 15.0`
  (`MIGRATION_12_13`, exported `13.json`); backup format stays **v8** and sync
  settings payload schema stays version 1 with optional `reservePercent`
  defaulting to 15% for older/invalid input. Local `firestore.rules` adds
  `settings.reservePercent` allowlist/type/range validation with three
  bad-value emulator cases; updated rules/tests were **not run or deployed** in
  this pass. Historical `v5.11.0` and earlier releases and assets remain
  untouched.
- Published `v5.12.0` assets: `FleetPulse-5.12.0-release.apk` (4,929,041 bytes,
  SHA-256 `2f64eb754f77e0917ba627df6ab425bf38a22051fa72392b3150b464aef9843f`),
  `FleetPulse-5.12.0-release.aab` (9,859,457 bytes, SHA-256
  `e7d974343b517246a40c81e28eb9766e668effc11925473f769b13038eb557a1`),
  `SHA256SUMS` (283 bytes, SHA-256
  `d288eb2a362cd6e463680ed524219666ccb54e37391dc0a32828ed6bd3e3fe21`), and
  `update-manifest.json` (1,732 bytes, SHA-256
  `f24c8b82d34437e8ff4de0506afb5bf45897f958595be6a425b09c748d5634fc`);
  downloaded all four assets to `/tmp/opencode/release-512` and ran
  `sha256sum -c SHA256SUMS`; the APK, AAB, and manifest all matched. APK
  verifies with APK Signature Scheme v2, signer `CN=FleetPulse Release`
  (`SHA-256 eb501a2dd0bfba88f5266691fa652835bf8f2dd8507cb5ef3b49d478f52b9bb1`),
  the same key as 5.5.0–5.11.0. `aapt` confirmed `string/google_app_id` and
  `string/default_web_client_id` in the published APK and badging `5.12.0` /
  versionCode `25`. The second published `update-manifest.json` has
  `schemaVersion` 1, `packageName` `com.fleetpulse.app`, `versionName` `5.12.0`,
  `versionCode` `25`, official `apkUrl`/`htmlUrl` for tag `v5.12.0`,
  `apkSizeBytes` 4,929,041 and `apkSha256` matching the published APK
  byte-for-byte, `publishedAt` `2026-12-30T00:39:49Z`, `mandatory` `false`, and
  a 1,200-character `releaseNotes` field (the 1,200-character truncated
  CHANGELOG 5.12.0 excerpt without an added ellipsis because the stripped
  excerpt was exactly 1,200 characters); its SHA-256 is included in
  `SHA256SUMS`. Annotated tag `v5.12.0` (tag object
  `a85c7bc6c4b0c98c9c9932bf8b60779fcf351041`) points at release commit
  `5d56ecb96c6f87a87e6b02747f8214b0b37d590a`. Release workflow run
  `52646835781` (push tag `v5.12.0`, 00:33:47Z–00:40:03Z, ~6m 16s) and Android
  CI run `52646820982` (push `main`, 00:33:41Z–00:38:03Z, ~4m 22s) both
  succeeded; publication was `2026-12-30T00:40:00Z`,
  non-draft/non-prerelease/`latest` (GitHub Releases API `latest`), and the
  release body records release commit
  `5d56ecb96c6f87a87e6b02747f8214b0b37d590a`. The released APK was verified
  offline but not installed on the POCO F5: the on-phone package is debug-signed
  with a different key, and no uninstall or data clearing was performed.
  Connected `MigrationTest` v12→v13, updated rules emulator cases/rules
  deployment, and device/Compose UI flows for the reserve setting and range
  cards remain pending. Historical `v5.11.0` and earlier tags/assets remain
  unchanged.
- Pre-release verification for 5.13.0 (2026-12-30/31): Milestone 6 committed in
  `2a8e1ce` (`feat(cost): add Milestone 6 advanced cost calculations`) with
  ledger evidence in `44806d7` (merged at `3529a6d`), and sync payload/rule
  budget fix in `eb57edc` (`fix(sync): keep Milestone 6 payloads inside
  Firestore rules budget`); release prep committed at
  `86deeac2589bbfd54ba5815102b3786bd075733a` (`docs(release): prepare FleetPulse
  5.13.0`; `versionCode 26`). On the version-bumped tree `./scripts/verify.sh`
  was green (`BUILD SUCCESSFUL in 8m 7s`; **531 JVM tests across 52 files**, 0
  failures/errors/skipped, lint **0 errors / 29 warnings**, debug APK 26,970,287
  bytes with badging `5.13.0` / versionCode `26`). Room schema **v14** adds
  additive vehicle ownership/subscription/petrol-comparison and settings solar
  columns (`MIGRATION_13_14`, exported `14.json`); backup format stays **v8**
  and sync payload schema stays version 1 with optional fields and unset
  nullable Milestone 6 fields omitted. Local `firestore.rules` validation
  passed **26/26** on 2026-12-30 (not deployed; deployed baseline remains the
  2026-12-28 ruleset `1713642f-abcd-4504-a3c2-c5a199d4feb0`). Connected
  `MigrationTest` **9/9 passed** on `emulator-5554` (Android 17) on 2026-12-30,
  and a targeted emulator UI pass verified the ownership/BaaS/petrol form,
  Dashboard/Analysis estimated savings cards, and Settings solar
  validation/persistence with no FATAL/ANR. Historical `v5.12.0` and earlier
  tags/assets remain untouched.
- Published `v5.13.0` assets: `FleetPulse-5.13.0-release.apk` (4,961,805 bytes,
  SHA-256 `4cbca4bc7bd3d18025f933c14769013c7c44ea8fd158f0544ed5a5ace4502fb8`),
  `FleetPulse-5.13.0-release.aab` (9,935,237 bytes, SHA-256
  `76ff54f4d3911cdac9b12e3e97855d8b9b5c7550fd191edcb6e7871b1d47061e`),
  `SHA256SUMS` (283 bytes, SHA-256
  `5e94d61b6296507336d3c1f92071143e3e39e9cdb9622389a47da56776bffbcc`), and
  `update-manifest.json` (1,729 bytes, SHA-256
  `e062f066a8ae4c59856ca22241d9c98220774c79b4eec49dfb0209406a6fa1f0`);
  downloaded all four assets to `/tmp/opencode/release-5.13.0` and ran
  `sha256sum -c SHA256SUMS`; the APK, AAB, and manifest all matched. APK
  verifies with APK Signature Scheme v2, signer `CN=FleetPulse Release`
  (`SHA-256 eb501a2dd0bfba88f5266691fa652835bf8f2dd8507cb5ef3b49d478f52b9bb1`),
  the same key as 5.5.0–5.12.0. `aapt2` confirmed `string/google_app_id` and
  `string/default_web_client_id` in the published APK and badging `5.13.0` /
  versionCode `26`. The third published `update-manifest.json` has
  `schemaVersion` 1, `packageName` `com.fleetpulse.app`, `versionName` `5.13.0`,
  `versionCode` `26`, official `apkUrl`/`htmlUrl` for tag `v5.13.0`,
  `apkSizeBytes` 4,961,805 and `apkSha256` matching the published APK
  byte-for-byte, `publishedAt` `2026-12-31T00:33:08Z`, `mandatory` `false`, and
  a 1,201-character `releaseNotes` field (1,200-character capped CHANGELOG
  5.13.0 excerpt ending in `…`); its SHA-256 is included in `SHA256SUMS`.
  Annotated tag `v5.13.0` (tag object
  `ed925ed7ab1609e97d249fbc04e4f9de7ef0d272`) points at release commit
  `86deeac2589bbfd54ba5815102b3786bd075733a`. Release workflow run
  `52870427996` (push tag `v5.13.0`, 00:27:01Z–00:33:30Z, ~6m 29s) and Android
  CI run `52870422601` (push `main`, 00:26:59Z–00:32:24Z, ~5m 25s) both
  succeeded; publication was `2026-12-31T00:33:26Z`,
  non-draft/non-prerelease/`latest` (GitHub Releases API `latest`), and the
  release body records release commit
  `86deeac2589bbfd54ba5815102b3786bd075733a`. The released APK was verified
  offline but not installed on the POCO F5: the on-phone package is debug-signed
  with a different key, and no uninstall or data clearing was performed. Rules
  were not deployed; full device acceptance remains pending. Historical
  `v5.12.0` and earlier tags/assets remain unchanged.
- Pre-release verification for 5.14.0 (2026-12-31): Milestone 7 committed in
  `268d173` (`feat(analytics): add Milestone 7 history analytics`) with ledger
  evidence in `a31477b` (`docs(ledger): close out Milestone 7 analytics task`),
  and release prep committed at
  `c3e2e1efb536a5e160055ff3c9c2817a6dc2749e` (`docs(release): prepare FleetPulse
  5.14.0`; `versionCode 27`). Verified on the version-bumped tree by running the
  `scripts/verify.sh` Gradle tasks individually with `--no-daemon --max-workers=1`
  and reduced heap (`-Xmx1024m` tests, `-Xmx896m` lint/assemble) due to
  phone-hosted memory limits: **541 JVM tests across 53 files**, 0
  failures/errors/skipped (`HistoryAnalyticsTest` 10, `BUILD SUCCESSFUL in 2m
  6s`), lint **0 errors / 29 warnings** (`BUILD SUCCESSFUL in 2m 46s`), and
  debug APK 27,068,595 bytes with badging `5.14.0` / versionCode `27`
  (`BUILD SUCCESSFUL in 1m 29s`). No device/Compose UI pass was run for the new
  History analytics screen; duration, charging power, peak temperature and
  charging quality remain omitted because no reliable recorded fields exist. No
  app schema/backup/sync/rules/calculation changes: Room schema stays
  **v14**, backup format stays **v8**, sync payload schema stays **1** and
  `firestore.rules` is unchanged from 5.13.0; no rules deployment was performed.
  Historical `v5.13.0` and earlier tags/assets remain untouched.
- Published `v5.14.0` assets: `FleetPulse-5.14.0-release.apk` (4,994,577 bytes,
  SHA-256 `873e706e5cede191225a823a6ad3d790816691dd95eb54b1c057eff0817c4cc2`),
  `FleetPulse-5.14.0-release.aab` (10,042,236 bytes, SHA-256
  `ed19df365f4e44551b92d0c1ef9b93f88a631e62ca68c485336c553b45d0e996`),
  `SHA256SUMS` (283 bytes, SHA-256
  `9802f8faac273dba4ed37749a3cde7ba7b79e311a71782775c4ddeb279bd2416`), and
  `update-manifest.json` (1,729 bytes, SHA-256
  `aca1224197505c1026f93501f434055bf1259914ec13ed4a99c56358c52dd139`);
  downloaded all four assets to `/tmp/opencode/release-5.14.0` and ran
  `sha256sum -c SHA256SUMS`; the APK, AAB, and manifest all matched. APK
  verifies with APK Signature Scheme v2, signer `CN=FleetPulse Release`
  (`SHA-256 eb501a2dd0bfba88f5266691fa652835bf8f2dd8507cb5ef3b49d478f52b9bb1`),
  the same key as 5.5.0–5.13.0. `aapt2` confirmed `string/google_app_id` and
  `string/default_web_client_id` in the published APK and badging `5.14.0` /
  versionCode `27`. The fourth published `update-manifest.json` has
  `schemaVersion` 1, `packageName` `com.fleetpulse.app`, `versionName` `5.14.0`,
  `versionCode` `27`, official `apkUrl`/`htmlUrl` for tag `v5.14.0`,
  `apkSizeBytes` 4,994,577 and `apkSha256` matching the published APK
  byte-for-byte, `publishedAt` `2026-12-31T02:59:00Z`, `mandatory` `false`, and
  a 1,200-character `releaseNotes` field (CHANGELOG 5.14.0 excerpt truncated to
  1,200 characters ending in `…`); its SHA-256 is included in `SHA256SUMS`.
  Annotated tag `v5.14.0` (tag object
  `2742f2564fa099c66ad0fefddec0a901a9bb249d`) points at release commit
  `c3e2e1efb536a5e160055ff3c9c2817a6dc2749e`. Release workflow run
  `52889754663` (push tag `v5.14.0`, 02:54:08Z–02:59:18Z, ~5m 10s) and Android
  CI run `52889745554` (push `main`, 02:54:04Z–02:58:12Z, ~4m 8s) both
  succeeded; publication was `2026-12-31T02:59:15Z`,
  non-draft/non-prerelease/`latest` (GitHub Releases API `latest`), and the
  release body records release commit
  `c3e2e1efb536a5e160055ff3c9c2817a6dc2749e`. The released APK was verified
  offline but not installed on the POCO F5: the on-phone package is debug-signed
  with a different key, and no uninstall or data clearing was performed. No
  rules deployment was performed; the Milestone 7 Compose/device UI pass and
  full device acceptance remain pending. Historical `v5.13.0` and earlier
  tags/assets remain unchanged.
- Pre-release verification for 5.10.0 (2026-12-28): fast-forward merged
  `agent/20261227-bep-02` into `main` at `23d0d3f` and committed release prep
  at `8d91534` (`chore(release): version 5.10.0`; `versionCode 23`). On the
  version-bumped tree `./scripts/verify.sh` was green (**BUILD SUCCESSFUL in
  4m 57s; 448 JVM tests across 45 files**, 0 failures/errors/skipped, lint
  **0 errors / 29 warnings**, debug APK 26,789,331 bytes). No Room schema
  (remains v12), backup format (remains v8), Firestore rules/indexes, or
  calculation formulas outside the actual-use payback redesign changed.
  Historical `v5.9.0` (`dead0def…` tag object) and `v5.8.0` (`d8470e1b…` tag
  object) and their assets remain untouched.
- Published `v5.10.0` assets: `FleetPulse-5.10.0-release.apk` (4,895,545 bytes,
  SHA-256 `f1410bab48eee884bbeddf7da2b04f8f9f33ed4e76c41486db72d210242b9936`),
  `FleetPulse-5.10.0-release.aab` (9,714,852 bytes, SHA-256
  `0605e36b0ffaab82e797477927125d38b8e94b0e9b1913344ac4ff1eda3369d2`) and
  `SHA256SUMS` (196 bytes, SHA-256
  `21e67c09b0d308035070c989a396d23f938529aac7d48a278fe276200f556ff7`);
  downloaded assets to `/tmp/opencode/release-510` matched `SHA256SUMS`
  byte-for-byte. APK verifies with APK Signature Scheme v2, signer
  `CN=FleetPulse Release` (`SHA-256
  eb501a2dd0bfba88f5266691fa652835bf8f2dd8507cb5ef3b49d478f52b9bb1`), the same
  key as 5.5.0–5.9.0. `aapt2` confirmed `string/google_app_id` and
  `string/default_web_client_id` in the published APK and badging `5.10.0` /
  versionCode `23`. Annotated tag `v5.10.0` (tag object
  `1d9aa968bb7ae5ed49aa93428f57a19b36a94fc0`) points at release commit
  `8d915341d42ca7dfc6cda3c3ca9753be120b08b1`. Release workflow run
  `52228008261` (push tag `v5.10.0`, 04:58:34Z–05:04:21Z, ~5m 47s) and Android CI
  run `52228003928` (push `main`) both succeeded; publication was `2026-12-28T05:04:18Z`,
  non-draft/non-prerelease/`latest`, release body matches the CHANGELOG 5.10.0
  section and records commit `8d915341d42ca7dfc6cda3c3ca9753be120b08b1` (the
  post-release verification wording was aligned with this document; tag,
  commit, and published assets unchanged).
  Device check: the POCO F5 (`127.0.0.1:5555`) had FleetPulse 5.9.0 /
  versionCode 22 installed, signed `CN=Android Debug` (`SHA-256
  06c58c7b5c5ee96031f1f318879fb06511005c84823482233c4da6ae3b32d065`). The
  locally built debug APK uses another debug key (`CN=Android Debug`,
  `SHA-256 dcdaa8c1e708d0fd720f11497e2e9b4e489e5f7a34916b446253cbb56b6578a3`),
  so its `install -r` failed with `INSTALL_FAILED_UPDATE_INCOMPATIBLE`; the
  published release-signed APK likewise cannot update over the existing app
  and was not installed. No uninstall, data clearing, or UI interaction was
  performed. Payback Compose UI flows remain device/manual pending. Historical
  `v5.8.0`/`v5.9.0` tags and assets remain unchanged.
- Pre-release verification for 5.8.0 (2026-12-27): `./scripts/verify.sh`
  green (6m 3s incremental; 425 JVM tests across 44 files, 0 failures/errors/
  skipped, lint 0 errors (29 warnings), debug APK built) on the version-bumped
  tree. No Room schema, backup format, Firestore rules, or calculation-formula
  changes; existing 25/25 rules-emulator result and deployed ruleset
  `3ac52529-8867-41c5-a68a-a05ea5750a33` (38,655 bytes) remain current.
- Published `v5.8.0` assets: `FleetPulse-5.8.0-release.apk` (4,879,157 bytes,
  SHA-256 `8edb13741cbbae816072aafe9db643807b3ad1ce051a9068dcaf10a6a1903e9c`),
  `FleetPulse-5.8.0-release.aab` (9,689,891 bytes, SHA-256
  `57f6a17e6de191fdd4c01150bd400c18067fd05aebc871c857c081155c8ebf84`) and
  `SHA256SUMS` (SHA-256
  `492931d38bd1668974cfbcdce0ddf03bac5fd5fa555c29182a37900f4a6577bb`);
  `sha256sum -c SHA256SUMS` passed after download to
  `/tmp/opencode/release-580`. APK verifies with APK Signature Scheme v2,
  signer `CN=FleetPulse Release` (`SHA-256
  eb501a2dd0bfba88f5266691fa652835bf8f2dd8507cb5ef3b49d478f52b9bb1`), the same
  key as 5.5.0/5.6.0/5.7.0/5.7.1/5.7.2. `aapt2` confirmed
  `string/google_app_id` and `string/default_web_client_id` in the published
  APK and badging `5.8.0` / versionCode `21`. Release workflow run
  `52059278202` (push tag `v5.8.0`, 7m 3s) and Android CI run `52059274197`
  (push `main`) both succeeded; publication was `2026-12-27T05:00:03Z`, built
  from commit `c81fe4bc33dcad2769384af0c5cc36f8b62b960e`, non-draft/
  non-prerelease/`latest`. Installed with `install -r` over release-signed
  v5.7.2 on the POCO F5 (`127.0.0.1:5555`): version 5.8.0/21,
  `firstInstallTime` preserved (2026-12-25 21:05:43), existing vehicle/data
  preserved (Garage listed the vehicle; Home rendered 547 km / ₹357), no
  FATAL/ANR in logcat, screenshot `.opencode/screenshots/v5.8.0-home.png`,
  focus returned to OpenCode Mobile. The new usage-import picker and canonical
  display labels remain JVM-verified and were not manually exercised in this
  smoke pass. Historical v5.7.2, v5.7.1, and v5.7.0 tags/assets remain unchanged.
- Pre-release verification for 5.7.2 (2026-12-26): `./scripts/verify.sh`
  green (4m13s incremental; 417 JVM tests across 43 files, 0 failures/errors/
  skipped, lint 0 errors (29 warnings), debug APK built). Rules emulator suite
  25/25; production ruleset deployed and verified byte-identical to local
  `firestore.rules` (38,655 bytes, ruleset
  `3ac52529-8867-41c5-a68a-a05ea5750a33`).
- Published `v5.7.2` assets: `FleetPulse-5.7.2-release.apk` (4,862,773 bytes,
  SHA-256 `0f407b7a1afb380dfdd1a2a3f66a6fb93570e5d74a8aa6b8294c2bf687c6cc07`),
  `FleetPulse-5.7.2-release.aab` (9,673,835 bytes, SHA-256
  `a9e57b87fbb7ad3d3f0b224d807c14454af9dec956e18eb4ab5933c70a43c30f`) and
  `SHA256SUMS` (SHA-256
  `4c235b03f37b67567ef51cd04862350ef4514cb82e3078060746ae5bd870f582`);
  `sha256sum -c SHA256SUMS` passed after download to
  `/tmp/opencode/fleetpulse-release-572`. APK verifies with APK Signature
  Scheme v2, signer `CN=FleetPulse Release` (`SHA-256
  eb501a2dd0bfba88f5266691fa652835bf8f2dd8507cb5ef3b49d478f52b9bb1`), the same
  key as 5.5.0/5.6.0/5.7.0/5.7.1. `aapt2` confirmed `string/google_app_id` and
  `string/default_web_client_id` in the published APK. Release workflow run
  `51965523292` (push tag `v5.7.2`) and Android CI run `51965517440` (push
  `main`) both succeeded; publication was `2026-12-26T15:11:53Z`, built from
  commit `0165a0220bad1d1c0e8f84f11d6443377eddd828`, non-draft/non-prerelease/
  `latest`. Installed with `install -r` over release-signed v5.7.1 on the POCO
  F5: version 5.7.2/20, existing vehicles/data preserved, no FATAL/ANR in
  logcat, Home rendered; focus returned to OpenCode Mobile. The four specific
  runtime re-checks beyond update/launch (fresh-install count, archive write,
  restore, restored shared-row sync) remain JVM/rules-verified, not
  device-exercised. Historical v5.7.1 and v5.7.0 tags/assets remain unchanged.
- Published `v5.7.1` assets: `FleetPulse-5.7.1-release.apk` (4,862,773 bytes,
  SHA-256 `af91674b9e25ed4fa3e44daf9277c65c342bb62a4f16cc1c2e00145e88bfb652`),
  `FleetPulse-5.7.1-release.aab` (9,670,754 bytes, SHA-256
  `07257515e2f4a7a2bc56f7ad3a6926b2eb572fc625d703d4f32abfd32d24340d`) and
  `SHA256SUMS`; `sha256sum -c SHA256SUMS` passed after download. APK verifies
  with APK Signature Scheme v2, signer `CN=FleetPulse Release`
  (`SHA-256 eb501a2dd0bfba88f5266691fa652835bf8f2dd8507cb5ef3b49d478f52b9bb1`),
  the same key as 5.5.0/5.6.0/5.7.0. `aapt2` confirmed `string/google_app_id`
  and `string/default_web_client_id` in the published APK. Release workflow
  run `51806695357` and Android CI run `51806690332` both succeeded;
  publication was `2026-12-25T15:30:13Z`, built from commit
  `816f2c96494c6cce90f8763297f579ff3678417e`, non-draft/non-prerelease/`latest`.
  Installed with `install -r` over the configured release-signed v5.7.0 on the
  POCO F5: data and `firstInstallTime` preserved, version 5.7.1/19, no
  FATAL/ANR, signed-in Account session persisted with sync enabled and merge
  decision pending (no upload/merge performed). Historical v5.7.0 tag/assets
  remain unchanged and guest-only.
- Published `v5.7.0` assets: `FleetPulse-5.7.0-release.apk` (4,412,816 bytes,
  SHA-256 `d7e4c044e7385e18e8854b07e9880a42c83efb807cf76ee1e0a9108707e7e4f3`),
  `FleetPulse-5.7.0-release.aab` (8,521,082 bytes, SHA-256
  `55fcc1f2e397486488b9bb5e8a498305f72a8f1c88e37d9cd46747c9f0ab3a6e`) and
  `SHA256SUMS`; `sha256sum -c SHA256SUMS` passed after download. APK verifies
  with APK Signature Scheme v2, signer `CN=FleetPulse Release`
  (`SHA-256 eb501a2dd0bfba88f5266691fa652835bf8f2dd8507cb5ef3b49d478f52b9bb1`),
  the same key as 5.5.0/5.6.0. Release body records the built tag commit
  `7efab068cf29e6ee7be5442b05067d2e738d0746` (corrected from the dispatch
  branch's `GITHUB_SHA`; future runs use the checked-out tag commit).

## How to add an entry

1. Bump `versionName`/`versionCode` in `app/build.gradle.kts` (release commit,
   e.g. `chore(release): version X.Y.Z`).
2. Add the dated section to [CHANGELOG.md](../../CHANGELOG.md) under a new
   version heading (move `Unreleased` items down).
3. After the tag exists, add the row here with the tag date and commit hash
   (`git rev-parse vX.Y.Z^{commit}`).
4. Update [../FEATURE_REGISTRY.md](../FEATURE_REGISTRY.md) statuses if the
   release changed feature readiness.
