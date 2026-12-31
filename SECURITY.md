# Security Policy

## Supported versions

The latest published release and the current `main` branch receive security fixes.

| Version | Supported |
|---|---|
| 5.14.x (latest release) | Yes |
| Older releases | No |

FleetPulse is a local-first Android app. It does not provide a FleetPulse server or network API. Guest mode requires no account and works fully offline. Configured Firebase builds support optional Google sign-in, Release 2 personal Cloud Firestore sync of selected user records for the signed-in account when sync is enabled, and Release 3 invitation-based multi-user vehicle sharing under `/sharedVehicles/{vehicleId}` with server-enforced roles/attribution/audit; unconfigured/guest builds perform no Firestore I/O (see [PRIVACY.md](PRIVACY.md), [docs/FIREBASE_SETUP.md](docs/FIREBASE_SETUP.md), [docs/CLOUD_SYNC.md](docs/CLOUD_SYNC.md), and [docs/SHARING.md](docs/SHARING.md)).

## Reporting a vulnerability

**Do not open a public issue for a security vulnerability.**

Use GitHub's private security advisory flow:

1. Open the repository's **Security** tab.
2. Choose **Advisories** → **New draft security advisory**.
3. Describe the issue privately.

If private advisories are unavailable, contact the maintainer through the repository's private contact options. Do not post exploit details, a real database, a backup file, personal records, a token, or a signing key in a public issue.

Please include:

- affected version and commit;
- Android version and device type (if relevant);
- a minimal reproduction with synthetic data;
- impact and attack prerequisites;
- any suggested fix;
- whether the issue is already public.

## Scope

Examples of in-scope issues:

- a path traversal, file overwrite, or unexpected file access in import/export;
- processing a malicious backup that causes code execution, data loss, or a crash outside normal validation;
- an exported file being written somewhere the user did not choose;
- a permission or manifest mistake that exposes data or enables network access;
- a release artifact that is mislabeled, unsigned, or differs from its checksum;
- a leaked secret, keystore, or private record in the repository history.

Examples of out-of-scope reports:

- the app cannot sync between devices when Firebase is not configured or sync is disabled (guest mode is local-only by design);
- a user can read another local account's cached rows with OS-level access to app-private storage (documented single-device cache model; UI visibility filtering is not encryption);
- a member can see shared records intentionally shared with them, or an owner/member sees shared costs that differ because each device keeps its own private tariffs/settings (documented shared-scope limitation);
- a rooted device can read the app's private database (platform trust model; documented);
- an estimate is not financially exact;
- a third-party library issue that does not affect FleetPulse;
- social engineering, spam, or denial-of-service against GitHub itself.

## Security model

- The Android app declares `INTERNET` only for documented optional uses: anonymous vehicle-reference updates, latest-stable-release metadata and `update-manifest.json` checks, and an explicit user-triggered download of a validated official release APK from this project's public GitHub repository; optional Google sign-in when Firebase configuration is present and the user chooses to sign in; optional personal Firestore sync when configured, signed in, and enabled; and optional shared-vehicle Firestore access for explicitly shared vehicles/invitations. It has no FleetPulse backend; guest/unconfigured builds never touch Firestore (`PRIVACY.md` must match the manifest and merged Firebase/Credential Manager components).
- In-app updates are manifest-driven and fail closed. Release metadata and `update-manifest.json` must use the official `https://github.com/tejasmachchhar/FleetPulse/releases` URLs, schema version 1, matching package identity/semantic version, positive bounded `versionCode`, positive APK size within the 150 MiB cap, 64-hex SHA-256, and optional `mandatory` flag; `versionCode` (not version-name ordering) is authoritative for availability. Downloads go only to app-private `files/updates`, resume with validated HTTP Range handling, and are verified for size, SHA-256, package name, manifest `versionCode`, minimum SDK, and exact signer certificate SHA-256 set match with the installed app before any installer hand-off; bad or mismatched files are deleted. `REQUEST_INSTALL_PACKAGES` and a FileProvider URI only let Android's system installer show its own confirmation and unknown-apps flow — FleetPulse has no `PackageInstaller` silent-install path, mandatory updates remain non-dismissible on Home but never bypass Android consent or disable offline use, and obsolete temporary update files are cleaned up. v5.11.0 published the first release update manifest, v5.12.0 the second (versionCode 25), v5.13.0 the third (versionCode 26), and v5.14.0 the fourth (versionCode 27); these update paths are JVM-verified, and real download/install remains pending on a device (see `docs/VERIFICATION.md`).
- `firestore.rules` is production default-deny: authenticated owner-only `/users/{uid}/{collection}/{docId}` paths for eight known personal collections, strict envelope/payload validation, revision increments, immutable ownership/creation fields, and tombstone finality (fixed `settings` singleton exception). Release 3 adds `/sharedVehicles/{vehicleId}` server-enforced member reads, viewer read-only, editor own-record writes, owner-only schedules/calibration/vehicle config/member management/atomic ownership transfer/stop sharing, 256-bit single-use 7-day invitation tokens with optional email match, immutable creator/timestamps, cross-vehicle payload binding, and member-readable append-only actor-bound audit entries. Rules are never weakened to public/test mode; 26 local-emulator rules tests live in `firestore-tests/`, including optional ownership/petrol-comparison/solar validation and the full-payload expression-budget checks, and all **26/26 passed** locally on 2026-12-30. The rules/indexes deployed to the configured local test project `fleetpulse-b9735` remain the 2026-12-28 baseline (ruleset `1713642f-abcd-4504-a3c2-c5a199d4feb0`, 39,713 bytes, verified byte-identical with optional full-charge/calibration vehicle metadata allowlist/validation); the v5.12.0 reserve and v5.13.0 Milestone 6 rules updates were **not deployed** in their release passes, and v5.14.0 makes no rules change and performed no deployment. No Cloud Functions are used; trust boundaries are the rules plus authenticated client transactions. Real configured verification covered Google sign-in and same-device two-account owner/editor sharing; two-device live refresh, cross-app invitation deep-link/share-sheet hand-off, runtime viewer role, and configured account deletion remain unverified.
- Room is one device-level database (not per-account encryption). Sign-out keeps local rows for guest use; schema v11 (unchanged key in v12) keys `shared_vehicles` by `(vehicleSyncId, memberUid)`, and `SyncVisibility` hides another signed-in account's private rows and its pending/failed shared edits from UI/snapshots/backups; the singleton `settings` row is shared device-wide. Schema v12 (FleetPulse 5.9.0) adds nullable/defaulted vehicle full-charge observation/calibration metadata; schema v13 (FleetPulse 5.12.0) adds additive `app_settings.reservePercent` (default 15%, valid 0–50); schema v14 (FleetPulse 5.13.0, unchanged in v5.14.0) adds optional vehicle ownership/subscription/petrol-comparison columns and settings solar columns, with unset Milestone 6 nullable fields omitted from sync payloads. Local `firestore.rules` allowlist/validation passes **26/26** local emulator tests (including the full vehicle payload create/archive-update expression-budget case); rules were not deployed in this pass. Clearing app data/uninstalling removes local data.
- Cloud writes use stable random `syncId` document IDs (shared vehicles reuse the owner's canonical `vehicleId`/history IDs), revision-checked Firestore transactions, content hashes for idempotent retries, and server timestamps (`FieldValue.serverTimestamp()`); Firestore error messages are mapped to user-safe failures. Shared invitation tokens are 256-bit URL-safe random values used as document IDs, never derived from vehicle/user IDs, single-use and expired server-side; preview/accept require a signed-in, sync-enabled configured build. Local shared/revoked/restored-UNVERIFIED vehicle deletion and backup restore are blocked to preserve shared history/audit; backup restore is a full replacement (absent current records are removed), restores sharing mirrors as read-only `UNVERIFIED` placeholders cleared transactionally, and sync verifies or revokes restored membership. Removed-member pending writes stay local as failed and are never uploaded under another account. Account deletion uses fresh Google reauthentication and hard-deletes `/users/{uid}` in 400-document batches before deleting the Firebase user; local rows remain. Account deletion does **not** currently clean `/sharedVehicles/{vehicleId}` ownership/memberships: owners should transfer ownership or stop sharing first, and members should be removed; see the limitation in [docs/SHARING.md](docs/SHARING.md).
- `app/google-services.json` is build configuration and is ignored by `.gitignore`; never commit it or Firebase/signing credentials. The v5.7.1+ Release workflow reads it from the encrypted repository secret `FIREBASE_GOOGLE_SERVICES_JSON`, writes it only to the ephemeral runner's gitignored path, validates selected fields without printing contents, and fails rather than publishing a guest-only release if it is missing or invalid. Fresh clones and Android CI remain guest-only.
- Android auto-backup is disabled (`android:allowBackup="false"`).
- Data is stored in the app's private Room database (including local sync metadata/tombstones) and DataStore files.
- The database is not application-encrypted; it relies on the Android app sandbox and device storage encryption.
- Backups and CSV exports leave the app only through user-selected Storage Access Framework destinations.
- WorkManager adds local scheduling permissions, not network access.
- The legacy file under `reference/` is not built or loaded by the Android app. If opened directly in a browser, it uses its old CDN assets and browser storage; that is outside the Android app's runtime.
- Release signing is optional and environment-driven. Without all signing secrets, the release workflow publishes a clearly labelled debug development build, never a fake signed release. Independent of signing, the release workflow requires `FIREBASE_GOOGLE_SERVICES_JSON` and validates that the built APK contains the Firebase resources `google_app_id` and `default_web_client_id` before publication. It validates a positive `versionCode` in `app/build.gradle.kts`, generates `dist/update-manifest.json` from the built APK size/SHA-256, tag/versionCode, official release URLs and `CHANGELOG.md` notes (with optional `mandatory` dispatch input), appends its checksum to `SHA256SUMS`, and publishes it as a release asset.

## Secrets and personal data

Never commit:

- `*.jks`, `*.keystore`, `*.p12`, `*.pfx`, private keys, or base64 keystores;
- GitHub tokens, API keys, passwords, or `.env` files;
- `local.properties`;
- a real `fleetpulse.db`, JSON backup, or CSV;
- screenshots or logs containing a registration number, address, name, or notes.

If you believe a secret was published, rotate it immediately and report privately. Removing a commit from the tip is not sufficient; assume the value is compromised.

## Release verification

For a release artifact:

1. Download the APK/AAB, `update-manifest.json` (when published), and `SHA256SUMS` from the same GitHub Release.
2. Verify the checksums:
   ```bash
   sha256sum -c SHA256SUMS
   ```
3. Verify the signature:
   ```bash
   apksigner verify --verbose --print-certs FleetPulse-<version>-release.apk
   ```
4. For manifest-enabled releases, confirm `schemaVersion` is 1, `packageName` is `com.fleetpulse.app`, `versionName`/`versionCode` match the tag and APK badging, `apkUrl` is the official `releases/download/<tag>/...apk` URL for that asset, `apkSizeBytes`/`apkSha256` match the downloaded APK, and `htmlUrl` is the official release page.
5. Confirm the release is not marked as a debug/development prerelease if it claims to be production-signed.

A debug APK is debug-signed. Do not treat it as a production release.

## Disclosure

The maintainer will acknowledge a private report as soon as practical, investigate, and coordinate a fix and disclosure. No response SLA is promised. Please allow reasonable time before public disclosure.

## Credits

Responsible reports can be credited in the advisory and release notes if you wish.
