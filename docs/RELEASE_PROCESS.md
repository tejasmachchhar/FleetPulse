# Release Process

FleetPulse uses Semantic Versioning for the public version name and a separate, monotonically increasing Android `versionCode`. The version lives in exactly one place: `app/build.gradle.kts`. Always read it from there — never from docs. As a reference point, at the 2026-11-30 documentation review (release `v5.3.1`) it was:

```text
versionName = "5.3.1"
versionCode = 14
```

The first public tag was `v4.1.1`; the full tag→commit index is [development/RELEASE_HISTORY.md](development/RELEASE_HISTORY.md). Do not invent older release tags or back-date history that was not published.

## Versioning rules

- **MAJOR** — incompatible data/behaviour changes that require a migration or user action.
- **MINOR** — new user-facing capability, backwards-compatible.
- **PATCH** — bug fix, documentation-only release, or a rebuild with no breaking data change.
- `versionCode` must increase by at least one for every published build. Never reuse a code.
- The Git tag is `v` + `versionName`, for example `v4.3.0`.
- Pre-release tags may use a suffix, for example `v4.3.0-rc.1`. The release workflow accepts a suffix on the current `versionName`.
- A release tag is immutable. Never move, delete, or force-push a tag after publication. Ship a patch instead.

## What the automation does

### Android CI — `.github/workflows/android-ci.yml`

Triggers:

- push to `main`
- pull request targeting `main`
- manual dispatch (`workflow_dispatch`)

It validates both vehicle-reference copies and their parity with
`./scripts/check-reference-assets.sh`, then runs the CI-parity script:

```bash
./scripts/verify.sh \
  -Dorg.gradle.jvmargs="-Xmx4g -Dfile.encoding=UTF-8" \
  -Pkotlin.daemon.jvmargs=-Xmx3g \
  --max-workers=2 --build-cache
```

It uploads the test/lint reports and the debug APK as separately named
7-day workflow artifacts (`fleetpulse-test-lint-reports-<run-id>-<sha>` and
`fleetpulse-debug-apk-<run-id>-<sha>`), writes a failure summary to the run
page, and has read-only repository permissions. Standard CI is guest-only
and runs no emulator, connected tests, release build, or publishing. See
[VERIFICATION.md](VERIFICATION.md#build-ci-and-release-validation) for the
manual-only `Android Extended CI` emulator checks and local fallback policy.

### Release — `.github/workflows/release.yml`

Triggers:

- push of a tag matching `v*`
- manual dispatch with an existing tag

It:

1. checks out the tagged revision;
2. validates the tag shape and that it matches `app/build.gradle.kts` `versionName`, parses `versionCode`, requires it to be a positive integer, and confirms the tag exists locally;
3. requires the encrypted `FIREBASE_GOOGLE_SERVICES_JSON` secret, writes it only to the gitignored `app/google-services.json` on the ephemeral runner, validates the `com.fleetpulse.app` Firebase app ID/API key/Web OAuth client, and fails rather than publishing a guest-only release if the secret is missing or invalid;
4. detects whether the four signing secrets are present;
5. runs tests and lint;
6. builds a signed release APK/AAB when signing is configured and confirms the APK contains `google_app_id` and `default_web_client_id`;
7. otherwise builds the debug APK and labels the release as a **development debug build** (still with the injected Firebase config);
8. verifies the APK signature with `apksigner`;
9. creates `SHA256SUMS`;
10. extracts the matching `CHANGELOG.md` section and adds a note that Firebase configuration was injected from repository secrets;
11. generates `dist/update-manifest.json` (schema v1) from the built APK and that same `CHANGELOG.md` section, appends its SHA-256 to `SHA256SUMS`, and publishes it with the APK/AAB/checksums;
12. publishes the GitHub Release with `gh release create --verify-tag`.

A debug build is published as a prerelease and is never described as a signed production release. No release (signed or debug) is published if the Firebase configuration secret is absent or invalid.

#### In-app update manifest (`update-manifest.json`)

Since v5.11.0 (2026-12-29), every release includes a schema-v1 update manifest as a GitHub Release asset:

```json
{
  "schemaVersion": 1,
  "packageName": "com.fleetpulse.app",
  "versionName": "5.11.0",
  "versionCode": 24,
  "apkUrl": "https://github.com/tejasmachchhar/FleetPulse/releases/download/v5.11.0/FleetPulse-5.11.0-release.apk",
  "apkSizeBytes": 4900000,
  "apkSha256": "<64 lowercase hex chars>",
  "htmlUrl": "https://github.com/tejasmachchhar/FleetPulse/releases/tag/v5.11.0",
  "releaseNotes": "<trimmed CHANGELOG notes, truncated to 1200 chars + … if longer>",
  "publishedAt": "2026-01-01T00:00:00Z",
  "mandatory": false
}
```

- The manifest is generated from the actual built asset bytes (only the published APK/AAB/debug APK is included; the manifest hashes the matching APK, never a rebuild) and the matching `CHANGELOG.md` section obtained with `scripts/release-notes.sh "$VERSION"`. Empty changelog notes fail the job; notes longer than 1,200 characters are truncated to their first 1,200 characters with a trailing `…` (so the field can be 1,201 characters; the app's parser also caps oversized notes with `…`). The first published manifest was v5.11.0 (1,728 bytes, SHA-256 in `SHA256SUMS`; its 1,201-character notes are the 1,200-character CHANGELOG excerpt plus `…`).
- The app validates the manifest fail-closed before trusting it: official repository/asset/page URLs, package `com.fleetpulse.app`, semantic `versionName` matching the release tag, positive `versionCode`, positive APK size ≤ 150 MiB, 64-hex SHA-256, capped notes, and optional boolean `mandatory`. The manifest's `versionCode` is authoritative for deciding whether the release is newer than the installed app (equal/lower is up to date).
- **Prereleases/debug builds:** debug artifacts are still published as prereleases; the in-app stable check ignores GitHub prereleases and drafts. A manifest is still generated for the release asset set so the artifact set is complete, but it is never offered as a stable update.
- **`mandatory` policy flag:** `workflow_dispatch` adds an optional boolean input `mandatory` (default `false`); tag pushes always produce `mandatory: false`. Set `mandatory: true` only for a genuine security-critical or compatibility-required update, e.g. `gh workflow run release.yml --ref main -f tag=v5.11.0 -f mandatory=true` for an unpublished existing tag. Mandatory updates cannot be dismissed in the Home chip, but they still rely on Android's system confirmation, do not bypass the unknown-apps permission, and never disable offline app use.
- **Legacy releases:** releases published before this workflow change (including the published `v5.10.0` and all historical tags) have no `update-manifest.json`. The app deliberately keeps release-page-only behavior for them — no in-app download button. Do not retrofit, move, or modify published tags/assets to add manifests.
- **Integrity:** the manifest's own SHA-256 is appended to `SHA256SUMS`, and its `apkSha256`/`apkSizeBytes` must match the published APK asset. Verify both before announcing a release.

## Signing

Signing is optional for development and mandatory for a real production release.

### Required GitHub Actions secrets

Set these in **Settings → Secrets and variables → Actions**:

| Secret | Value |
|---|---|
| `FIREBASE_GOOGLE_SERVICES_JSON` | Full `app/google-services.json` for Firebase project `fleetpulse-b9735` / `com.fleetpulse.app` (multiline JSON; set from the local file with stdin, never printed) |
| `FLEETPULSE_KEYSTORE_BASE64` | Base64 of the release JKS/P12 keystore |
| `FLEETPULSE_KEYSTORE_PASSWORD` | Keystore password |
| `FLEETPULSE_KEY_ALIAS` | Key alias |
| `FLEETPULSE_KEY_PASSWORD` | Key password |

Set the Firebase config secret without echoing its contents:

```bash
gh secret set FIREBASE_GOOGLE_SERVICES_JSON < app/google-services.json
gh secret list
```

Refresh that secret whenever the Firebase Console downloads a new config (for
example after adding signing fingerprints). The workflow writes the secret to
the gitignored `app/google-services.json` on the ephemeral runner only and
validates the package, Firebase app ID, API key, and Web OAuth client before
building. Never commit the file or print the secret in logs/chat.

The workflow decodes the keystore to `$RUNNER_TEMP/fleetpulse-release.jks` and exports these environment variables for Gradle:

```text
FLEETPULSE_KEYSTORE_FILE
FLEETPULSE_KEYSTORE_PASSWORD
FLEETPULSE_KEY_ALIAS
FLEETPULSE_KEY_PASSWORD
```

`app/build.gradle.kts` only creates the `release` signing config when all four are present and the keystore file exists. If any is missing, the release variant remains unsigned.

### Creating a keystore locally

Use a strong password and store the keystore outside the repository:

```bash
keytool -genkeypair -v \
  -keystore ~/secure/fleetpulse-release.jks \
  -alias fleetpulse \
  -keyalg RSA \
  -keysize 4096 \
  -validity 10000
```

Base64-encode it for the GitHub secret:

```bash
base64 -w0 ~/secure/fleetpulse-release.jks > /tmp/fleetpulse-release.jks.b64
```

Upload the contents of the `.b64` file to `FLEETPULSE_KEYSTORE_BASE64`. Delete temporary files afterwards.

**Never commit** a `.jks`, `.keystore`, `.p12`, password, or base64 keystore. They are ignored by `.gitignore` and must stay outside the repository.

### Local signed build

```bash
export FLEETPULSE_KEYSTORE_FILE="$HOME/secure/fleetpulse-release.jks"
export FLEETPULSE_KEYSTORE_PASSWORD='...'
export FLEETPULSE_KEY_ALIAS='fleetpulse'
export FLEETPULSE_KEY_PASSWORD='...'
./gradlew :app:assembleRelease :app:bundleRelease
```

Verify:

```bash
"$ANDROID_HOME/build-tools/35.0.0/apksigner" verify --verbose --print-certs \
  app/build/outputs/apk/release/app-release.apk
```

Do not echo passwords into shell history or CI logs.

## Pre-release checklist

- [ ] `versionCode` increased (positive integer) and `versionName` updated in `app/build.gradle.kts`.
- [ ] `BackupManager` `"app"` version label updated if `versionName` changed.
- [ ] `CHANGELOG.md` has a dated section for the version with real changes only.
- [ ] README, user guide, calculation docs, and schema docs reflect the change.
- [ ] `app/schemas/` contains the new schema JSON if the database changed.
- [ ] Migration is non-destructive and tested.
- [ ] No APK, AAB, database, backup, CSV, keystore, `.env`, or `local.properties` is tracked.
- [ ] No real registration number, personal record, token, or private backup is tracked.
- [ ] Android CI is green on the release commit (preferred; run `./scripts/verify.sh` locally only for offline/troubleshooting verification), including reference validation, JVM tests, lint and debug APK.
- [ ] Device acceptance pass completed, or the limitation is stated honestly.
- [ ] Screenshots, if added, are genuine and sanitized.
- [ ] Release notes describe only shipped changes.
- [ ] Signing secrets are configured, or the release is intentionally a debug prerelease.
- [ ] `FIREBASE_GOOGLE_SERVICES_JSON` secret is configured and current; the release workflow fails without it.
- [ ] If this is a mandatory security/compatibility update, dispatch with `-f mandatory=true` only with a documented reason; otherwise leave `mandatory` false. Android confirmation and offline usability are never bypassed.
- [ ] The locally installed/downloaded release APK contains Firebase resources (`google_app_id`, `default_web_client_id`) before claiming sign-in support.
- [ ] Tag matches `versionName`.

## Publishing a release

```bash
# From a clean main branch after the release commit
git switch main
git pull --ff-only

# Ensure the release commit is on main and Android CI is green (preferred).
# A manual dispatch also works: gh workflow run android-ci.yml --ref main
git push origin main
gh run list --workflow android-ci.yml --limit 5
# Offline/troubleshooting fallback only: ./scripts/verify.sh

git tag -a v4.3.0 -m "FleetPulse 4.3.0"
git push origin v4.3.0
```

The tag push starts the release workflow. Do not force-push. If the workflow fails before publishing, fix the cause and push a new tag only if the old tag was never published. Once a GitHub Release exists, publish a patch version instead.

Manual dispatch is available for an existing tag. Enter the tag exactly, for example `v4.3.0`; the workflow checks that it exists and matches the app version. `workflow_dispatch` also accepts an optional boolean `mandatory` input (default `false`) for marking a security-required release in the generated update manifest. `workflow_dispatch` runs the workflow definition from the selected ref (normally `main`) while checking out the requested tag, so a CI-only workflow fix can be shipped on `main` and re-run against an existing unpublished tag without moving that tag. The generated release notes record the checked-out tag commit (`git rev-parse HEAD`), not the dispatch branch's `GITHUB_SHA`. Do not set `mandatory=true` on routine releases or use it to bypass Android's confirmation; it only keeps the Home update notice non-dismissible while offline use remains available.

## Post-release verification

```bash
gh release view v4.3.0
gh release download v4.3.0 --dir /tmp/fleetpulse-release
cd /tmp/fleetpulse-release
sha256sum -c SHA256SUMS

"$ANDROID_HOME/build-tools/35.0.0/apksigner" verify --verbose --print-certs \
  FleetPulse-4.3.0-release.apk
```

Then install on a real device and complete the acceptance checklist in [DEVELOPMENT.md](DEVELOPMENT.md#manual-device-testing).

Check:

- Release is marked as a prerelease only when it is a debug/development build.
- The APK/AAB filenames and checksums match the release notes.
- `update-manifest.json` is present in the release assets and listed in `SHA256SUMS`; `sha256sum -c SHA256SUMS` passes for it.
- Manifest fields match the release: `schemaVersion` 1, `packageName` `com.fleetpulse.app`, `versionName` matches the tag without `v`, positive `versionCode` matches `app/build.gradle.kts` and APK badging, `apkUrl`/`htmlUrl` point to the official repository/tag, `apkSizeBytes` and `apkSha256` match the published APK, `releaseNotes` are drawn from the matching changelog summary (first 1,200 characters + `…` when longer), and `mandatory` matches the intended dispatch input.
- Releases without a manifest (legacy releases) still open only the release page in-app; never patch old release assets to add one.
- The release notes match `CHANGELOG.md`.
- The workflow run is green and its artifacts are present.
- The repository README badge and release link resolve.

## Debug/development releases

When signing secrets are unavailable, the workflow publishes:

```text
FleetPulse-<version>-debug.apk
SHA256SUMS
update-manifest.json
```

The manifest points at the debug APK and is generated with the same schema; the GitHub Release is marked as a prerelease with a prominent warning that the APK is debug-signed, not a production/Play Store build. The in-app stable check ignores prereleases, so this manifest is not offered as a stable in-app update. This is an honest development artifact, not a fake signed release. The Firebase configuration secret is still required even for a debug prerelease; the workflow refuses to publish a guest-only release.

## Rollback policy

- Do not rewrite or delete a published tag.
- If a release is wrong but not dangerous, publish a patch with corrected notes and artifacts.
- If an artifact is malicious or must be withdrawn, edit the release to remove the unsafe asset and clearly explain the issue; then publish a patch.
- Never force-push `main` or a tag without the maintainer's explicit approval.

## CI and release troubleshooting

### Android CI failure

Open the workflow run summary first—it lists reference-validation/verification
outcomes, JUnit totals and failed test names, lint errors, and next steps.
Download `fleetpulse-test-lint-reports-<run-id>-<sha>` (retained 7 days) for
test/lint HTML, XML and text reports; the Gradle error is in the
`Run CI verification` step log. A missing debug APK means verification did not
succeed (standard CI never uploads or advertises an APK from a failed build).
The debug APK artifact is guest-only and debug-signed by the ephemeral runner;
do not treat it as a release build. Re-run manually with
`gh workflow run android-ci.yml --ref main` after fixing the cause or when an
artifact has expired. Emulator/connected tests are not part of standard CI;
use the manual `Android Extended CI` workflow or local device testing.

### `Tag does not match versionName`

Update `versionName` in `app/build.gradle.kts`, commit, and create the tag again only if it was never pushed. If the tag already exists, publish the next patch.

### `versionCode` is missing, non-numeric, or not positive

`app/build.gradle.kts` must declare `versionCode` as a positive integer; the release workflow refuses to build or publish a manifest otherwise. Bump it for every release and never reuse a code.

### Update manifest missing, empty notes, or checksum mismatch

The manifest step fails if the built APK asset is missing or the matching `CHANGELOG.md` section is empty. Ensure `CHANGELOG.md` has a dated section for the exact version. If the release has already been published, do not overwrite assets/tags; publish a corrected patch release. If the app rejects a manifest, verify the official asset/page URLs, package/version/tag match, positive `versionCode`, size ≤ 150 MiB, 64-hex `apkSha256`, and capped notes.

### `FIREBASE_GOOGLE_SERVICES_JSON` missing or invalid

The release workflow validates the secret before signing/building and fails with
`Repository secret FIREBASE_GOOGLE_SERVICES_JSON is missing` or a specific
package/ID/OAuth-client validation error. Set or refresh the secret from the
current Firebase Console `google-services.json` with
`gh secret set FIREBASE_GOOGLE_SERVICES_JSON < app/google-services.json` and
check that the file contains `com.fleetpulse.app`, the Firebase app ID, the
Android API key, and the Web OAuth client (`client_type: 3`). Do not paste or
print the file; never fall back to publishing a guest-only release.

### `app-release.apk` missing

The release variant may have failed to assemble. Check the Gradle log for minification/ProGuard errors. Do not silently fall back to a debug artifact in a signed release run. If the build fails with `Release APK is missing Firebase resource string/...`, refresh `FIREBASE_GOOGLE_SERVICES_JSON` from the Firebase project with the registered release fingerprints and rebuild.

### `compileReleaseKotlin` fails with `OutOfMemoryError`

The project `gradle.properties` is tuned for phone-hosted builds
(`kotlin.daemon.jvmargs=-Xmx1024m`), which can be tight for a clean CI release
compile. The release workflow overrides both daemon heaps on the command line
(`-Dorg.gradle.jvmargs="-Xmx4g -Dfile.encoding=UTF-8"` and
`-Pkotlin.daemon.jvmargs=-Xmx4g`). Keep that override in the workflow rather
than raising the committed defaults for local builds. If an unpublished tag run
fails here, commit the CI fix to `main` and re-run via
`gh workflow run release.yml --ref main -f tag=<tag>` without moving the tag.

### `apksigner` not found

The workflow installs `build-tools;35.0.0` through `android-actions/setup-android`. Check the SDK setup step.

### Signing secrets present but APK unsigned

Confirm all four secrets exist and are non-empty, the alias matches the key, and the keystore password is correct. The Gradle config only activates when all four are present and the decoded file exists.

### Release already exists

`gh release create` fails if the release exists. Do not delete and recreate a published release casually; publish a patch. If the previous attempt failed before publishing, verify with `gh release view <tag>` first.

### CI cannot find the Android SDK

The workflows install `platform-tools`, `platforms;android-35`, and `build-tools;35.0.0`. Check the setup step and the runner image. Locally, set `ANDROID_HOME` or `local.properties`.
