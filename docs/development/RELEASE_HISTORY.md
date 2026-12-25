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

## Facts agents frequently need

- Current app version lives in `app/build.gradle.kts` (`versionName`,
  `versionCode`) — always read it from there, never from docs.
- Schema version and backup format version are documented in
  [../DATABASE_SCHEMA.md](../DATABASE_SCHEMA.md) and defined in
  `data/db/FleetDatabase.kt` / `data/backup/BackupManager.kt`.
- `BackupManager.VERSION` is currently **8** and imports versions 1–8 (plus legacy v4 web-state).
- Room schema version is currently **11** with migrations 1→2 … 10→11.
- Tags are immutable once published; ship a patch instead of moving a tag.
- Pre-release verification for 5.6.0 (from CHANGELOG): 254 unit tests green;
  `verify.sh` and the tag workflow's `lintRelease assembleRelease
  bundleRelease` green with the release keystore. Published 2026-12-12 as a
  signed APK (2,690,261 bytes), AAB and `SHA256SUMS`; APK signer
  `CN=FleetPulse Release` (`SHA-256 eb501a2d…b9bb1`), the same key as 5.5.0.

## How to add an entry

1. Bump `versionName`/`versionCode` in `app/build.gradle.kts` (release commit,
   e.g. `chore(release): version X.Y.Z`).
2. Add the dated section to [CHANGELOG.md](../../CHANGELOG.md) under a new
   version heading (move `Unreleased` items down).
3. After the tag exists, add the row here with the tag date and commit hash
   (`git rev-parse vX.Y.Z^{commit}`).
4. Update [../FEATURE_REGISTRY.md](../FEATURE_REGISTRY.md) statuses if the
   release changed feature readiness.
