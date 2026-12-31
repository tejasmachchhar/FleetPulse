# Firebase Setup — Optional Google Sign-In, Cloud Sync & Vehicle Sharing (Release 1 + Release 2 + Release 3)

> **Unreleased Milestone 8 note (2026-12-31):** local `firestore.rules` and `firestore-tests/rules.test.js` add `batteryReplacements`, optional generation fields and owner-only shared replacement writes. The updated local suite passes **26/26**; **rules are not deployed** and published/deployed baseline remains the 2026-12-28 ruleset. No credentials or project changes.

**Status checked 2026-12-25:** the repository does **not** commit or include
`app/google-services.json` (it is gitignored), so fresh clones and Android CI
builds remain **guest-only**: all local features work, and **More → Account**
shows **Google sign-in not configured**. Since v5.7.1 the release workflow
injects the gitignored Firebase Android configuration from the encrypted
GitHub Actions secret `FIREBASE_GOOGLE_SERVICES_JSON`, validates it, and fails
rather than publishing if it is missing; published v5.7.1+ release APK/AAB
artifacts therefore support optional Google sign-in/cloud sync (the historical
v5.7.0 release remains guest-only). In the configured phone-hosted workspace the file is
supplied locally for project `fleetpulse-b9735`; both debug and release
SHA-1/SHA-256 fingerprints are registered, Google sign-in is enabled, and
Firestore production rules/indexes are deployed. A configured debug build
passed real Google sign-in plus same-device two-account owner/editor sharing
verification (2026-12-24, see Section 6 and [SHARING.md](SHARING.md)). On
2026-12-25 a locally built configured **release-signed** v5.7.0 APK installed
with `install -r` over the guest-only public release completed real Google
sign-in after the release fingerprints were added and the local
`google-services.json` was refreshed with the Android OAuth clients; no
credentials, tokens, or personal account emails are recorded here.

> **Tooling update (2026-12-27):** the repository pins `firebase-tools`
> 13.35.1 at the root (`package.json` / `package-lock.json`; `node_modules`
> ignored) and ships `scripts/firebase-project.mjs` for status, certificate
> fingerprint comparison/registration, `google-services.json` refresh, and
> rules/indexes deploy (Section 2.1). The tooling was verified offline on this
> PC checkout; that checkout is not signed in to Firebase yet, so its own
> debug/release fingerprints must still be added by the project owner after
> `npm run firebase:login`.

This guide lists what is required in a fresh workspace, where to obtain it from
the Firebase Console, and which console steps are needed before real Google
sign-in and personal cloud synchronization can be verified. Release 1 added
optional sign-in/account deletion; Release 2 adds personal Firestore sync of
selected user records for the signed-in account; Release 3 adds
invitation-based multi-user vehicle sharing under `/sharedVehicles/{vehicleId}`
with server-enforced roles/attribution/audit. Without configuration the app
performs **no Firestore reads or writes**. The full sync design, mapping,
conflict policies, and limitations are in [CLOUD_SYNC.md](CLOUD_SYNC.md); the
sharing architecture, invitation workflow, roles, schema, rules, migrations and
verification are in [SHARING.md](SHARING.md).

> **Never share private credentials in chat, commits, logs, or screenshots.**
> Nobody needs a Google account password, service-account private key, keystore
> password, or OAuth client secret to configure this app. Do not paste such
> values into prompts or source files.

## 1. What is missing right now (fresh clone / CI)

| Item | Current state | Where to get it / what to do |
|---|---|---|
| `app/google-services.json` | **Not committed**; ignored by `.gitignore` (supplied locally in each configured workspace — phone-hosted and any desktop/laptop — and injected into v5.7.1+ release builds from the encrypted `FIREBASE_GOOGLE_SERVICES_JSON` Actions secret) | Firebase Console → Project settings → Your apps → Android app `com.fleetpulse.app` → download `google-services.json` |
| Firebase Android app for `com.fleetpulse.app` | Configured in the test workspace (not reproducible from Git) | Register Android package `com.fleetpulse.app` in the Firebase project |
| SHA-1 / SHA-256 fingerprints | Debug and release SHA-1/SHA-256 registered for `com.fleetpulse.app` in `fleetpulse-b9735` (release fingerprints added 2026-12-25; local `google-services.json` refreshed with Android OAuth clients) | Firebase Console → Project settings → Your apps → Android → Add fingerprint (debug and release) |
| Google sign-in provider | Enabled in the test workspace | Firebase Console → Build → Authentication → Sign-in method → Google → Enable |
| Web client ID (`default_web_client_id`) | Generated only from the Firebase/Google Services config after Google sign-in is set up | Enable Google provider; keep the generated Web client (`client_type: 3`) in `google-services.json`; re-download the file if it was downloaded before enabling Google sign-in |
| Firestore database and rules | Created in production mode; `firestore.rules` and `firestore.indexes.json` deployed to `fleetpulse-b9735` (verified byte-identical to local rules, including the `members.uid` collection-group index); rules/indexes redeployed 2026-12-28 with optional vehicle full-charge/calibration metadata allowlist/validation (ruleset `1713642f-abcd-4504-a3c2-c5a199d4feb0`, 39,713 bytes, SHA-256 `72b53825a888c4e38e5c55de4b9bd24b467be72a97378f16a9edaf231bd43635`; prior 2026-12-26 ruleset `3ac52529-8867-41c5-a68a-a05ea5750a33`, 38,655 bytes); v5.12.0/v5.13.0 add local `settings.reservePercent` and ownership/petrol/solar validation (local suite **26/26 passed** on 2026-12-30) not yet deployed | Firebase Console → Build → Firestore Database → Create database (Production mode), then deploy `firestore.rules` / `firestore.indexes.json` |
| Real-device Google sign-in, sync, and sharing verification | **Partially run**: 2026-12-24 configured debug build verified real Google sign-in, personal-path writes, and same-device two-account owner/editor sharing/revocation/transfer/stop-sharing; 2026-12-25 configured release-signed v5.7.0 build verified real Google sign-in on the POCO F5 over `install -r`; the published configured v5.7.1 APK then installed with `install -r` preserving data and the signed-in session (Account showed Signed in / Cloud sync enabled; merge choice left pending, no upload/merge). Fresh sign-in on the published v5.7.1 asset was not separately repeated. Two-device live refresh, deep-link hand-off, runtime viewer role, and configured account deletion remain unverified; details in [VERIFICATION.md](VERIFICATION.md) | Complete the remaining steps below and the checklist in Section 6 |

The repository **already contains** the app-side foundation:

- Firebase BoM `33.16.0` with Firebase Authentication and Cloud Firestore.
- Credential Manager `1.5.0` + Google Identity `1.1.1` for Google ID tokens.
- Conditional Google Services plugin: applied only when
  `app/google-services.json` exists at build time.
- `BuildConfig.FIREBASE_CONFIGURED` plus runtime checks for `google_app_id`
  and `default_web_client_id`; a partial or missing configuration falls back to
  guest mode rather than crashing.
- Restrictive production [firestore.rules](../firestore.rules) and
  [firestore.indexes.json](../firestore.indexes.json) (including the
  collection-group `members.uid` index for shared membership discovery),
  validated by **25** local Firestore emulator tests in
  [`firestore-tests/rules.test.js`](../firestore-tests/rules.test.js).
- Optional **More → Account** UI, guest-mode option, sign-in, sign-out, account
  deletion with re-authentication, and the Release 2 sync controls (enable/disable,
  initial local/cloud decision, last sync, pending count, retry).
- Room v11 `sync_records` metadata (including `sharedVehicleId`) plus four
  sharing mirror tables (with per-account `shared_vehicles` rows), Firestore
  sync gateway/cleaner, WorkManager background sync, conflict policies, JVM
  sync/sharing tests with test doubles, and the Release 3 sharing
  dialogs/deep-link handling.

## 2. Certificate fingerprints

Use these under **Project settings → General → Your apps → Android app
(`com.fleetpulse.app`) → Add fingerprint**.

| Build | Certificate | SHA-1 | SHA-256 |
|---|---|---|---|
| Debug APK installed on the POCO F5 test phone | Debug signing certificate of `app/build/outputs/apk/debug/app-debug.apk` | `67:39:CF:1D:C8:5E:AF:4D:F2:95:9F:D1:7F:EB:E1:C1:6B:F9:B6:2F` | `DC:DA:A8:C1:E7:08:D0:FD:72:0F:11:49:7E:2E:9B:4E:48:9E:5F:7A:34:91:6B:44:62:53:CB:B5:6B:65:78:A3` |
| Release APK/AAB | Release keystore `/root/.fleetpulse-release/fleetpulse-release.jks`, alias `fleetpulse-release` (`CN=FleetPulse Release`) | `AE:AB:BD:97:0E:0C:44:53:73:05:5A:BB:54:E9:8E:DD:99:5A:8B:94` | `EB:50:1A:2D:D0:BF:BA:88:F5:26:66:91:FA:65:28:35:BF:8F:2D:D8:50:7C:B5:EF:3B:49:D4:78:F5:2B:9B:B1` |

Notes:

- The debug values come from the installed debug APK; the release values come
  from the existing release certificate. If CI or another machine signs builds
  with a different certificate, add **that** certificate's fingerprints too.
- Verify locally before adding if the keystore or debug key changes:

  ```bash
  # Debug APK
  apksigner verify --print-certs app/build/outputs/apk/debug/app-debug.apk

  # Release keystore (enter the password interactively; do not paste it in chat)
  keytool -list -v -keystore /root/.fleetpulse-release/fleetpulse-release.jks \
    -alias fleetpulse-release
  ```

- A certificate mismatch usually produces a Google sign-in `DEVELOPER_ERROR`
  (status code 10) or a `12500`/`12501` credential error.
- A different machine/signing key (for example a PC checkout's own
  `~/.android/debug.keystore`, whose debug certificate differs from the phone's
  table value) needs that machine's SHA-1 and SHA-256 registered too; use the
  automation below instead of copying the table values.

### 2.1 Project-local Firebase CLI automation

The repository root pins `firebase-tools` 13.35.1 (Java 17-compatible; Node
18+) and wraps the routine Firebase operations in
[`scripts/firebase-project.mjs`](../scripts/firebase-project.mjs). Install once
per checkout; root `node_modules/` is ignored:

```bash
npm install --no-audit --no-fund
npm run firebase:login              # interactive project-owner sign-in (once per PC)
npm run firebase:status             # CLI/project/app/auth/config/keystore summary
```

Fingerprint and configuration commands (PowerShell uses the same npm scripts;
pass script flags after `--`):

```bash
npm run firebase:fingerprints:local             # compute local SHA-1/SHA-256 offline
npm run firebase:fingerprints                   # compare local certs with registered hashes
npm run firebase:fingerprints:add -- --dry-run  # preview missing hashes without API calls
npm run firebase:fingerprints:add               # register missing hashes (idempotent)
npm run firebase:fingerprints:add -- --refresh-config  # add + rewrite google-services.json
npm run firebase:config:refresh                 # rewrite app/google-services.json only
npm run firebase:rules:deploy                   # deploy firestore.rules + indexes
npm run firebase:rules:test                     # 25 local-emulator rules tests
```

- Project id and Android app id (`fleetpulse-b9735` /
  `1:385865757474:android:e634a988af411557c7eb7b`) are resolved from the local
  gitignored `app/google-services.json`; override with `--project ID`,
  `--app-id ID`, or `FIREBASE_PROJECT`. `.firebaserc` is not needed or
  committed. The script reads the config to resolve ids but never prints its
  contents, tokens, or passwords.
- Local certificates come from `~/.android/debug.keystore`
  (`androiddebugkey`/Android default store password), built debug/release APKs
  via `apksigner` when present, and the release keystore when
  `FLEETPULSE_KEYSTORE_FILE`, `FLEETPULSE_KEY_ALIAS`, and
  `FLEETPULSE_KEYSTORE_PASSWORD` are set. `--target all|debug|release|apk`,
  `--apk FILE`, `--config FILE`, `--local`, `--add`, `--dry-run`, and
  `--refresh-config` select scope and action.
- After new fingerprints are registered, refresh `app/google-services.json`
  (`firebase:config:refresh` or `fingerprints --add --refresh-config`) and
  rebuild so Google sign-in receives the updated Android OAuth clients. The
  refresh validates project id, Android app id, package `com.fleetpulse.app`,
  and warns if the Web client (`client_type: 3`) is missing; it replaces the
  local file only after validation succeeds.
- Authentication errors stop with instructions to run
  `npm run firebase:login`. Do not paste tokens or account passwords into
  chat, scripts, or committed files; this PC checkout currently has no Firebase
  login, so remote add/refresh/deploy were not executed here.

## 3. Exact Firebase Console setup

Do these in order in <https://console.firebase.google.com/>. Use the project
owner's own login; this workspace cannot sign in for you.

### 3.1 Create or select the Firebase project

1. Open the Firebase Console and either use an existing Firebase project or
   choose **Add project**.
2. Complete the wizard. Google Analytics is **not** required for Release 1 and
   FleetPulse has no analytics; you may disable it.
3. Do **not** create or download a service-account private key. The Android app
   uses the public client configuration in `google-services.json` and user
   consent through Google sign-in.

### 3.2 Register the Android app

1. On the project overview, choose **Add app** → **Android** (or **Project
   settings → General → Your apps → Add app**).
2. **Android package name:** enter exactly `com.fleetpulse.app`.
3. **App nickname:** any label, for example `FleetPulse Android`.
4. **Debug signing certificate SHA-1:** optional in the wizard; add both debug
   and release fingerprints now or immediately after registering (Section 2).
5. Choose **Register app**.
6. Keep the page open for downloading the config file after Section 3.4.

### 3.3 Enable Google as a sign-in provider

1. In the left navigation choose **Build → Authentication**.
2. If prompted, choose **Get started**.
3. Open the **Sign-in method** tab.
4. Select **Google** from the providers list, toggle **Enable**, choose a
   project public-facing name and a support email, and save.
5. Do **not** enable Email/Password or other providers for Release 1. The app
   only implements Google sign-in through Firebase Authentication.
6. Enabling Google sign-in creates/uses an OAuth **Web client** in the linked
   Google Cloud project (visible under Google Cloud Console → APIs & Services →
   Credentials). The Google Services plugin turns that Web client ID into the
   Android string resource `default_web_client_id`, which Credential Manager
   uses as `serverClientId`. Do not hand-edit `google-services.json` to invent
   this ID.

### 3.4 Download and place `google-services.json`

1. Return to **Project settings → General → Your apps → Android
   (`com.fleetpulse.app`)**.
2. Confirm both debug and release fingerprints from Section 2 appear in the
   app's **SHA certificate fingerprints** list.
3. Choose **Download google-services.json**.
4. Save it **exactly** as:

   ```text
   <repository-root>/app/google-services.json
   ```

   The package name inside the file must be `com.fleetpulse.app`, and it must
   come from the same Firebase project where Google sign-in is enabled. If you
   downloaded the file before enabling Google sign-in, download it again after
   Section 3.3 and check that `oauth_client` includes a Web client
   (`"client_type": 3`).
5. The file is deliberately ignored by Git (`.gitignore`). Do not commit it,
   and do not share its contents unnecessarily. It is build-time client
   configuration, not a server secret, but this repository's policy keeps it
   out of source control.
6. For GitHub release builds, store the same file as the encrypted repository
   secret `FIREBASE_GOOGLE_SERVICES_JSON` (for example
   `gh secret set FIREBASE_GOOGLE_SERVICES_JSON < app/google-services.json`).
   The release workflow writes it only to the ephemeral runner's gitignored
   `app/google-services.json`, validates package/IDs/Web client, and verifies
   the built APK contains `google_app_id` and `default_web_client_id`. Refresh
   the secret whenever the Firebase config is downloaded again. Do not print
   the file contents or paste them into logs or chat.

### 3.5 Create Firestore in production mode and deploy restrictive rules

Release 2 uses Cloud Firestore for personal cloud sync and Release 3 adds
shared-vehicle paths when configured, signed in, and enabled. Create the
database in production mode and deploy the strict rules/indexes before enabling
sync/sharing on a device.

1. In the Firebase Console choose **Build → Firestore Database**.
2. Choose **Create database**.
3. Select **Production mode** (do not start in test mode with public writes).
4. Choose a region and create the database.
5. Deploy the repository's rules and indexes from the repository root with the
   project-local tooling (preferred), which resolves the project from the local
   `app/google-services.json`:

   ```bash
   npm install --no-audit --no-fund          # once per checkout
   npm run firebase:login
   npm run firebase:rules:deploy             # firestore.rules + firestore.indexes.json
   ```

   Direct CLI equivalent after sign-in:
   `firebase deploy --only firestore:rules,firestore:indexes --project fleetpulse-b9735`.
   Or open **Firestore Database → Rules**, replace the default rules with the
   contents of [firestore.rules](../firestore.rules), and publish; also create
   the composite/collection-group indexes from
   [firestore.indexes.json](../firestore.indexes.json) (the `members.uid`
   collection-group index is required for shared membership discovery). The
   rules require default deny, authenticated owner-only
   `/users/{uid}/{collection}/{docId}` paths (eight known personal
   collections; separate `get`/`list` rules so list/count queries work without a
   bound document ID), exact envelope/payload validation, revision increments,
   immutable ownership and creation fields, tombstone finality (with the fixed
   `settings` singleton exception), plus Release 3 shared rules for
   `/sharedVehicles/{vehicleId}` (member reads, editor own-record writes,
   owner-only management/schedules/calibration/transfer/stop, single-use
   expiring invitations, immutable attribution, append-only actor-bound audit
   log, and cross-vehicle payload binding). Unknown paths and unauthenticated
   requests are denied. No collection is publicly writable. The repository
   includes `firestore-tests/` with **25** local-emulator rules tests
   (12 Release 2 + 13 shared); see
   [`firestore-tests/README.md`](../firestore-tests/README.md). In this test
   workspace the rules and indexes were deployed to `fleetpulse-b9735` and the
   latest deployed ruleset (`1713642f-abcd-4504-a3c2-c5a199d4feb0`, 39,713
   bytes, redeployed 2026-12-28 with optional vehicle full-charge/calibration
   metadata allowlist/validation) was verified byte-identical to the v5.11.0 local `firestore.rules` (2026-12-28).
   Full vehicle payload create/archive updates are covered within the
   1,000-expression rules budget. v5.12.0 locally adds
   `settings.reservePercent` null-or-0–50 validation and bad-value test cases;
   v5.13.0 adds ownership/subscription/petrol-comparison and solar validation
   plus unset-nullable-field omission in sync payloads to stay inside the
   budget. The updated local suite passes **26/26** (2026-12-30) but was
   **not deployed** in this pass.

> `.firebaserc` is not committed. Do not commit service-account JSON files or
> CI tokens used by the Firebase CLI.

### 3.6 Rebuild with configuration

With `app/google-services.json` in place, clean/sync Gradle and rebuild. The
Google Services plugin is now applied and generates `google_app_id` and
`default_web_client_id`; `BuildConfig.FIREBASE_CONFIGURED` becomes `true`.

```bash
./scripts/verify.sh
```

On a connected device, install over the existing app without clearing data.
Select the target serial first: on the phone-hosted environment it is
`127.0.0.1:5555` (run `/usr/local/bin/adb-auto` if present); from a
desktop/laptop use the serial shown by `adb devices -l` (USB, Wireless
Debugging, or emulator).

```bash
adb -s "$ANDROID_SERIAL" install -r app/build/outputs/apk/debug/app-debug.apk
```

## 4. What the app does after configuration

- **Startup:** `FirebaseConfig.isConfigured()` requires the build flag plus both
  `google_app_id` and `default_web_client_id`. If valid, `FleetPulseApp` creates
  the Firebase app/auth gateway and `FirebaseAuthRepository`; otherwise it uses
  `UnavailableAuthRepository`. Either way Room, DataStore, onboarding,
  reminders, and all local features start unchanged.
- **Session:** Firebase Authentication persists the signed-in session using its
  default local persistence and observes auth-state changes through
  `AuthStateListener`. A restored session is shown in **More → Account** and
  reused on repeated sign-in attempts rather than prompting again.
- **Sign-in:** Credential Manager requests a Google ID token with the
  `default_web_client_id`; the token is passed directly to
  `FirebaseAuth.signInWithCredential(GoogleAuthProvider.getCredential(...))`.
  The token is never stored by FleetPulse's own code, logged, or shown in UI.
- **Local data:** signing in does not delete, replace, or upload local rows by
  itself. It adds optional DataStore metadata (`linked_account_uid` and a
  generated `local_dataset_id`). On first sign-in with configuration, the
  Account screen compares local eligible record counts with cloud document
  counts and asks the user to **Upload local data**, **Download from cloud**, or
  **Merge local and cloud (recommended)** when both sides have data. Nothing is
  uploaded before that decision. See [CLOUD_SYNC.md](CLOUD_SYNC.md) §3.
- **Sync behavior:** local saves are immediate and marked pending; a
  network-constrained WorkManager job synchronizes when connectivity is
  available, with periodic recovery and optional foreground listeners only while
  the UI is started. Synced collections are `vehicles`, `usageEntries`,
  `maintenanceEntries`, `maintenanceSchedules`, `priceHistory`,
  `calibrationPoints`, `reserveEvents`, and the fixed `settings` document.
  Bundled reference data and `isSample` demo rows are never uploaded.
- **Sign-out:** signs out of Firebase, clears the local account link, and stops
  sync/listeners; local data stays on the device and guest use continues. Rows
  owned by another account are hidden while a different account is signed in,
  but the single device-level Room cache is not erased; see the cache note in
  [CLOUD_SYNC.md](CLOUD_SYNC.md) §6.
- **Delete account:** confirms with the user, obtains a fresh Google credential
  for Firebase reauthentication, calls the real `FirestoreCloudDataCleaner` to
  hard-delete all documents under `/users/{uid}` before deleting the Firebase
  user, then clears the local account link and detaches owned sync metadata
  from the deleted UID. Local vehicle data and the user's Google Account are
  never deleted by this action.
- **Firestore:** personal sync and sharing read/write only when a configured
  build has a signed-in user with sync enabled (and, for shared vehicles, an
  explicit membership or invitation token). Guest and unconfigured builds never
  touch Firestore. Sharing uses `/sharedVehicles/{vehicleId}` roots, member/
  invitation/audit subcollections, and shared child collections with the same
  Room-first sync engine; private tariffs/settings are never shared. There are
  no Cloud Functions to deploy.
- **Sharing:** **Vehicles → Share/Manage** opens sharing dialogs; **Join
  shared** or a `fleetpulse://invite?...` link opens acceptance. Invitations
  are 7-day single-use tokens shared via link/code/Android share sheet; optional
  email is only an acceptance match, not sent by the app. Owner-confirmed
  actions cover role changes, removal, atomic ownership transfer, and stop
  sharing; editors write own entries only; viewers are read-only. Removed
  members lose server access immediately and pending local writes remain
  failed/preserved, never uploaded under another account. See
  [SHARING.md](SHARING.md).

## 5. Security and source-control rules

- Keep `app/google-services.json` local or injected in a controlled CI build
  environment from the encrypted `FIREBASE_GOOGLE_SERVICES_JSON` secret; it is
  ignored by Git. Never commit keystores, passwords, service-account keys,
  access tokens, or real backups.
- Never ask the user for their Google password or paste a token into chat.
- Do not weaken `firestore.rules` to public/test mode. There is no public
  writable collection; every read/write is owner-only and default deny.
- Do not log authentication tokens, authorization headers, or raw Firebase
  exception messages. The auth code maps failures to `AuthError` values and
  user-safe text.
- Do not bump the release version or label a build as a production release
  until the Firebase configuration and configured-device sign-in/sync/account-
  deletion and multi-account sharing checks are complete. Same-device
  owner/editor sharing, rules/index deployment and real sign-in/sync are
  verified in the test workspace (2026-12-24); two-device live refresh,
  cross-app deep link/share sheet, runtime viewer role and account deletion are
  still open gates before a production multi-user release.

## 6. Verification checklist and current results

Run `./scripts/verify.sh` plus the local rules tests
(`npm run firebase:rules:test` from the root, or
`cd firestore-tests && npm install --no-audit --no-fund && npm test`, using
Java 17-compatible `firebase-tools` 13.35.1) before device verification. Then
verify:

v5.14.0 Milestone 7 (2026-12-31): the `scripts/verify.sh` Gradle tasks (`:app:testDebugUnitTest :app:lintDebug :app:assembleDebug`) passed on the version-bumped tree when run individually with `--no-daemon --max-workers=1` and reduced heap due to phone-hosted memory limits (**541 JVM tests / 53 files**, lint 0 errors / 29 warnings, debug APK 27,068,595 bytes with badging `5.14.0` / versionCode 27). History analytics is read-only over existing records; Room schema v14, backup v8, sync payload schema 1 and `firestore.rules` are unchanged from v5.13.0, its display preferences are local-only DataStore values, and no rules suite run or deployment was performed in this pass. Published v5.13.0 and earlier historical tags/assets remain untouched.

v5.13.0 Milestone 6 (2026-12-30/31): `./scripts/verify.sh` passed on the version-bumped tree (**531 JVM tests / 52 files**, lint 0 errors / 29 warnings, debug APK 26,970,287 bytes with badging `5.13.0` / versionCode 26). Room schema v14 adds additive ownership/subscription/petrol-comparison and solar columns; backup v8 and sync payload schema 1 carry them optionally with legacy defaults, with unset nullable Milestone 6 fields omitted from encoded payloads. Local `firestore.rules` adds reserve/ownership/petrol/solar allowlist/validation and passes the full **26/26** emulator suite (2026-12-30); rules were **not deployed** in this pass, and the deployed ruleset remains the 2026-12-28 baseline. Connected `MigrationTest` **9/9 passed** on `emulator-5554` (Android 17) including v13→v14, and a targeted emulator UI pass verified the ownership/BaaS/petrol form, Dashboard/Analysis savings cards, and Settings solar validation/persistence with clean logcat. Published v5.12.0 and earlier historical assets remain untouched.

v5.12.0 range/reserve release (2026-12-29): `./scripts/verify.sh` passed on the
version-bumped tree (**510 JVM tests / 51 files**, lint 0 errors / 29 warnings,
debug APK built with badging `5.12.0` / versionCode 25). Room schema v13 adds
additive `app_settings.reservePercent`; backup v8 and sync payload schema
version 1 carry it as an optional field defaulting to 15%. Local
`firestore.rules` adds `settings.reservePercent` allowlist/type/range
validation plus three bad-value cases in `firestore-tests/rules.test.js`; these
updated rules/tests were **not run or deployed** here. The deployed ruleset
remains the 2026-12-28 baseline, and published v5.11.0 and earlier assets are
untouched. Release workflow run `52646835781` and Android CI run
`52646820982` succeeded; published signed stable `v5.12.0` assets (including
the second `update-manifest.json`) matched downloaded `SHA256SUMS`, and the
APK's v2 release signature and injected `google_app_id`/`default_web_client_id`
resources were verified offline (see [VERIFICATION.md](VERIFICATION.md)).
>
> **v5.11.0 minor release (2026-12-29):** `./scripts/verify.sh` passed
> (**498 JVM tests / 50 files**, lint 0 errors / 29 warnings, debug APK built);
> UI/usability polish plus manifest-driven app updates, with no Firebase
> configuration, rules, indexes, or schema changes from v5.10.0. The 25/25
> rules emulator result and deployed ruleset (`1713642f-abcd-4504-a3c2-c5a199d4feb0`,
> 39,713 bytes) remain current. Release workflow run `52447002349` and Android CI
> run `52447002566` succeeded; published assets matched checksums, the APK v2
> signature and Firebase resources were verified offline, and the first
> `update-manifest.json` was published and verified (schema 1, versionCode 24,
> APK size/SHA-256 match, manifest hash in `SHA256SUMS`). The release-signed APK
> was not installed on the POCO F5 because the on-phone fresh debug 5.10.0/23
> package has a different key; no uninstall or data clearing was performed.
> Publication evidence is recorded in [VERIFICATION.md](VERIFICATION.md).
>
> **v5.10.0 minor release (2026-12-28):** `./scripts/verify.sh` passed
> (**448 JVM tests / 45 files**, lint 0 errors / 29 warnings, debug APK
> built); payback redesign only, with no Firebase configuration, rules, or
> schema changes from v5.9.0. The 25/25 rules emulator result and deployed
> ruleset (`1713642f-abcd-4504-a3c2-c5a199d4feb0`, 39,713 bytes) remain
> current. Release workflow run `52228008261` and Android CI run `52228003928`
> succeeded; published assets matched checksums and the APK v2 signature and
> Firebase resources were verified offline. The release-signed APK was not
> installed on the POCO F5 because the on-phone 5.9.0/22 package is debug-signed
> with a different key; no uninstall or data clearing was performed.
>
> **v5.9.0 minor release (2026-12-28):** `./scripts/verify.sh` passed
> (**443 JVM tests / 45 files**, lint 0 errors / 29 warnings, debug APK);
> `:app:lintRelease :app:assembleRelease :app:bundleRelease` green; rules
> emulator **25/25** including optional vehicle metadata allowlist/validation
> cases; rules/indexes redeployed to `fleetpulse-b9735` and verified
> byte-identical (ruleset `1713642f-abcd-4504-a3c2-c5a199d4feb0`, 39,713 bytes,
> SHA-256 `72b53825a888c4e38e5c55de4b9bd24b467be72a97378f16a9edaf231bd43635`);
> `MigrationTest` **7/7** on `emulator-5554` including v11→v12. A configured
> debug 5.9.0 build updated 5.8.0 on the POCO F5 with `install -r` preserving
> data and passed targeted manual verification of the Quick Entry lower-voltage
> Full Charge warning/action, Battery Calibration Status card, conflict
> explanation, confirmed adaptive update, partial-charge non-promotion, and
> clean logcat; test rows/curve were removed afterward. No uninstall or data
> clear was performed.
>
> **v5.8.0 minor release (2026-12-27):** `./scripts/verify.sh`
> passed (425 JVM tests / 44 files, lint 0 errors / 29 warnings, debug APK);
> no Firebase rules, indexes, configuration, or cloud-schema changes, so the
> 25/25 rules emulator result and deployed ruleset
> (`3ac52529-8867-41c5-a68a-a05ea5750a33`, 38,655 bytes) remain current.
> Device/manual verification of the new usage-import picker and display labels
> remains pending; no uninstall or data clear was performed.
>
> **v5.7.2 fixes (2026-12-26):** `./scripts/verify.sh`
> passed (417 JVM tests / 43 files, lint, debug APK); rules emulator tests
> 25/25; rules redeployed and verified byte-identical (ruleset
> `3ac52529-8867-41c5-a68a-a05ea5750a33`, 38,655 bytes). The Release workflow
> published signed configured v5.7.2 assets (verified checksums/signature/
> Firebase resources); the published APK installed with `install -r` over
> release-signed v5.7.1 on the POCO F5 preserving data and launching without
> FATAL/ANR. Individual device re-check of the four fixes remains open;
> publication evidence is in VERIFICATION.md, RELEASE_HISTORY.md, and the task
> ledger. No uninstall or data clear was performed.
>
> **2026-12-24 configured debug-build run on the POCO F5 (`fleetpulse-b9735`):**
> passed `./scripts/verify.sh` (408 JVM tests, lint, debug APK), 24/24 rules
> emulator tests, deployed rules/indexes verified byte-identical, real Google
> sign-in, same-device owner+editor sharing/attribution/offline queue/removal/
> preserved failed pending row, invitation code accept plus email-mismatch/
> revoked/reused denials, atomic ownership transfer both ways, stop sharing and
> re-share, personal `/users/{uid}` sync on stop-sharing, and backup-restore/
> shared-vehicle delete guards. **Not yet exercised:** two separate physical
> devices/live second-device refresh, cross-app `fleetpulse://invite` deep-link
> and share-sheet hand-off, runtime viewer role, real account deletion, and full
> multi-device personal-sync conflict scenarios. Treat those as open gates for
> a production multi-device release.
>
> **2026-12-25 configured release-signed v5.7.0 build run on the POCO F5
> (`fleetpulse-b9735`):** the public v5.7.0 GitHub release APK was guest-only,
> so after it was installed, **More → Account** correctly showed *Google sign-in
> not configured*. The release SHA-1/SHA-256 were added to the Firebase Android app
> and `app/google-services.json` was refreshed (Android OAuth clients now
> present alongside the Web client). A local `:app:assembleRelease` build with
> that config and the release keystore was installed with `adb install -r`
> over the public release (same signature; `firstInstallTime` preserved).
> **More → Account** then showed *Guest mode · optional Google sign-in
> available*; real Credential Manager sign-in completed and the Account screen
> showed the signed-in state plus the initial sync/merge decision. No merge or
> upload was performed; no `FATAL EXCEPTION`/ANR appeared. The public GitHub
> release assets themselves were not changed and remain guest-only.

1. `./scripts/verify.sh` passes; the generated debug APK includes Firebase
   resources and `BuildConfig.FIREBASE_CONFIGURED = true`.
2. Installed over existing data with `adb -s "$ANDROID_SERIAL" install -r app/build/outputs/apk/debug/app-debug.apk` (or `adb install -r`); logcat has no
   `FATAL EXCEPTION` or ANR. On a desktop/laptop without the phone's debug
   keystore, the debug APK's debug signing certificate differs — register its
   fingerprints or test on an emulator/second device; never uninstall the
   phone app to force it ([DEVELOPMENT.md](DEVELOPMENT.md#working-from-multiple-machines)).
3. **More → Account** shows **Sign in with Google** (not “not configured”) and
   **Continue without an account** is still available.
4. Google account chooser opens via Credential Manager.
5. **Cancel** the chooser: toast says sign-in was cancelled, app stays in guest
   mode, local data unchanged.
6. Put the device in airplane mode and try sign-in: offline/network message,
   app remains usable offline, local data unchanged.
7. Sign in with a Google account: Account shows the correct display name/email
   and an initial sync decision when local/cloud counts warrant it; local
   vehicles/usage/maintenance/calibration/settings/backups are unchanged before
   the user confirms any upload/download/merge, and count/IDs match the
   pre-sign-in data. Choose the merge decision and verify progress, last-sync
   time, and pending count.
8. Force-stop and relaunch: the signed-in account is still shown (session
   persistence) and all local data remains.
9. Repeated sign-in taps while signed in do not launch duplicate prompts or
   create duplicate accounts.
10. Sign out: app returns to guest mode; local data still present; optional
    account link cleared; sign-in prompt can open again.
11. Offline/create/edit/delete sync: put the device in airplane mode, add/edit
    a fuel/charging/maintenance record and delete another; confirm local saves
    are immediate with pending status. Reconnect and verify pending count clears,
    `sync_records` is `SYNCED`, and Firestore shows the matching documents under
    `/users/{uid}/<collection>/<syncId>` (tombstone for deletes).
12. Multi-device/conflict smoke: sign in with the same account on a second
    device/emulator, sync, modify the same record on both, and verify the
    documented structural/log conflict policies preserve data and do not create
    duplicates. Check that a deleted record does not reappear from a stale
    offline device.
13. Sign out / switch account: confirm local data remains in guest mode; sign in
    with a second account and verify the first account's owned rows are hidden
    from screens/backups and its cloud data is untouched. Switch back and confirm
    the first account's rows reappear.
14. Delete account: confirm dialog explains cloud/local effects; fresh Google
    verification is requested. Cancel verification: account remains, local data
    unchanged. Complete verification: Firestore `/users/{uid}` documents are
    deleted, the Firebase user is deleted, app returns to guest mode with local
    data intact, and the user can continue offline.
15. Firestore Console shows the deployed restrictive rules and indexes; the
    user's Google Account still exists after in-app account deletion.
16. **Multi-user sharing (Release 3):** with two real Google accounts (owner +
    invitee; also test viewer/editor roles and a new Google account) share an
    existing synced vehicle, verify its ID/history are preserved and personal
    copies removed, accept the invitation via link/code/share sheet, and check
    both accounts see shared history with attribution. Verify viewer write
    denial, editor own-record policy, owner-only configuration/schedules/
    calibration/member management, offline pending saves syncing later,
    removed-member pending preservation, invitation expiry/revocation/email
    mismatch/duplicate/reuse denial, atomic ownership transfer, stop sharing
    returning owner data to personal sync, audit entries, and that backup
    restore/shared-vehicle deletion are blocked as documented. Full checklist:
    [SHARING.md](SHARING.md) §12 and [VERIFICATION.md](VERIFICATION.md).

If any configured check fails, treat Firebase/Google sign-in as **not verified**
and keep builds guest-only until fixed. Also keep the debug-Android-test caveat:
do not run `connectedDebugAndroidTest` on the primary phone with existing local
data unless you accept Gradle's cleanup can uninstall the app (on 2026-12-24 a
connected run targeting POCO F5 failed with `INSTALL_FAILED_DUPLICATE_PACKAGE`
and its cleanup removed the phone app's local database; cloud data was intact
and the debug APK was reinstalled with `install -r`). Use the available
emulator for instrumented tests.

## 7. Troubleshooting

| Symptom | Likely cause / fix |
|---|---|
| **More → Account** says “Google sign-in not configured” | `app/google-services.json` is missing or the build did not regenerate resources; ensure the file exists at `app/google-services.json`, re-sync Gradle, and check both `google_app_id` and `default_web_client_id` were generated. Fresh-clone/Android-CI builds and the historical v5.7.0 GitHub release are guest-only; v5.7.1+ release builds require `FIREBASE_GOOGLE_SERVICES_JSON` and fail if it is missing |
| Build fails or Firebase initialization fails | JSON package name does not match `com.fleetpulse.app`, malformed JSON, or download was from the wrong project; re-download the Android app config |
| Sign-in fails with configuration error | Google provider not enabled, or `google-services.json` lacks the Web client (`client_type: 3`); enable Google sign-in and re-download |
| Google sign-in returns `DEVELOPER_ERROR` / status 10 | SHA-1/SHA-256 of the installed signing key not registered for `com.fleetpulse.app`; add fingerprints from Section 2 and re-download config if needed |
| No Google account available | No Google account on device or Play services unavailable; user can continue as guest |
| Network error | Device offline or Google Play services unreachable; local app still works offline |
| Session expired / reauth required during deletion | Sign in again / complete fresh Google verification; account is not deleted until verification succeeds |
| `google-services.json` accidentally staged | Unstage it; `.gitignore` excludes it. It is build configuration, not vehicle data; never commit it |

## 8. CI and release note

The Android CI workflow builds without `google-services.json`, so its debug
artifacts remain guest-only builds with optional sign-in and cloud sync
unconfigured. The separate `firestore-tests/` suite runs against the local
Firestore emulator and needs no project credentials. The **Release** workflow
requires the encrypted repository secret `FIREBASE_GOOGLE_SERVICES_JSON`,
writes it only to the gitignored `app/google-services.json` on the ephemeral
runner, validates the `com.fleetpulse.app` client plus Firebase app ID, API
key, and Web OAuth client, and fails before building if the secret is missing.
It also verifies the signed release APK (and, on the debug fallback path, the
debug APK) contains `google_app_id` and `default_web_client_id` before
publication. No Firebase configuration is
committed to Git. The historical public **v5.7.0** release APK/AAB remain
guest-only (tag `v5.7.0` is immutable); **v5.7.1+** public release artifacts
are built from the configured secret and support optional Google sign-in,
personal cloud sync, and vehicle sharing. Fresh clones and Android CI artifacts
still require a locally supplied config. Do not publish a production release
that claims working Google sign-in unless the release workflow passed with the
secret present; see Section 6 for remaining runtime verification limits.
