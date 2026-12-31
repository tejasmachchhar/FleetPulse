# Privacy Policy

**Effective date:** 2026-12-31

FleetPulse is an offline-first Android application. This policy describes what the app does with data. It applies to the Android app and the source repository. It does not describe GitHub's own collection when you visit the repository; GitHub's privacy statement governs that.

## Summary

- FleetPulse works fully offline in **guest mode** and never requires an account. Optional Google sign-in and personal cloud sync are available only in builds that include a Firebase project configuration; guest mode and unconfigured builds perform no Firestore reads or writes.
- Vehicle, usage, maintenance, tariff, calibration, settings, and backup data stay primarily in the app's private local storage, whether or not you sign in. Room remains the local source of truth.
- If you choose **Sign in with Google**, Google and Firebase Authentication process your Google account identity. FleetPulse uses only your Firebase UID, display name, and email to show the signed-in account; it never sees or stores your Google password, and its own code does not log authentication tokens.
- If you are signed in to a configured build, keep cloud sync enabled, and confirm the initial upload/download/merge decision, FleetPulse uploads selected personal records (vehicles, usage/charging/fuel entries, maintenance records/schedules, tariffs, calibration points, reserve readings, and settings) to Cloud Firestore under `/users/{your UID}/...`. Bundled vehicle reference data, sample demo rows, local diagnostics, backups/CSV files, and account tokens are never uploaded. Restrictive owner-only Security Rules protect the data.
- If you explicitly share a vehicle (Release 3), that vehicle's configuration, shared usage/fuel/charging/ride-only, maintenance, expense/history, schedules, calibration points and reserve events are stored under `/sharedVehicles/{vehicleId}/...` and visible to its owner and accepted members, with immutable creator/timestamps, last-modifier attribution, member/invitation metadata (including optional invited email if you enter one), and an append-only audit trail of sharing and record changes. Account-level tariffs/settings, other personal vehicles, and backups are never shared. You can revoke invitations/remove members, transfer ownership, or stop sharing in the app.
- Apart from optional Google sign-in and personal Firestore sync when you enable them in a configured build, FleetPulse's network uses are an optional, anonymous download of vehicle-reference database files, an optional check for the latest stable app release (including its public update manifest), and an APK download only when you explicitly tap **Download & install**, all from this project's public GitHub repository.
- Backups and CSV exports leave the app only when **you** choose a destination through Android's system file picker.
- Feedback reports are prepared locally. The exact text is previewed, optional diagnostics can be removed, and nothing is sent until you choose GitHub, an email app, the Android share sheet, or copy and confirm consent.
- Local diagnostics are capped, rotated, and never uploaded automatically.
- Android auto-backup is disabled.

## What the app stores

The app stores the information you enter:

- vehicle names, types, registration numbers, purchase dates, odometers, notes, and colour;
- EV battery capacity, replacement rate, expected life, cycles, rated km/charge, and daily km plan;
- optional ownership and cost assumptions: ownership model (conventional or BaaS/battery subscription), vehicle/battery purchase prices, battery deposit, subscription payment/frequency/duration, battery replacement responsibility and owner share, petrol comparison price/period/electricity/maintenance/other-cost inputs, and rooftop solar charging assumptions (enabled, primarily-solar, solar share, grid tariff and optional solar cost);
- petrol tank capacity;
- usage dates, odometers, fill types, kWh, litres, voltages, unit prices, and remarks;
- maintenance dates, odometers, categories, descriptions, amounts, next-due dates/km, and remarks;
- historical electricity and petrol tariffs;
- calibration points and notes;
- calculation/validation settings, maintenance categories, and range reserve percentage (default 15%);
- theme, onboarding completion, and notification preference;
- History analytics display preferences (selected date range and vehicle, addition/usage visibility, and visible session metadata) stored only in local DataStore and never synced or backed up;
- if you use Release 3 sharing: shared-vehicle membership/roles, owner/member display names, invitations (random single-use token, role, optional email, timestamps, status), sharing status, and audit entries (actor UID, action, target ID, timestamps).

The app does not ask for your name, email address, phone number, contacts, location, photos, microphone, camera, or advertising identifier for local use. Your name and email are received from Google only if you explicitly choose optional Google sign-in.

### Optional account information

If this build includes Firebase configuration and you choose **More → Account → Sign in with Google**, the app receives and processes:

- your Firebase user ID (UID), Google display name, and email address (when Google provides them) to identify and display the signed-in account;
- a Google ID token during sign-in, passed directly to Firebase Authentication and not stored by FleetPulse's own code;
- the Firebase Authentication session that Firebase's Android SDK persists locally so the optional session can be restored after a restart.

In the app's DataStore, FleetPulse also records an opaque `linked_account_uid` for the signed-in account, a random `local_dataset_id`, and (when sync is used) a sync-enabled preference plus per-UID setup/last-sync timestamps and incremental cursors. It does not copy your email, Google password, or authentication tokens into its DataStore or diagnostics log. Firebase Authentication's own local SDK storage holds the session credentials according to Firebase's behavior.

If Google sign-in is not configured in the build, no account information is collected and the Account screen stays guest-only.

## Where data is stored

- The main dataset is stored in a Room database named `fleetpulse.db` in the app's private internal storage. Release 2 adds a local `sync_records` table holding sync IDs, ownership UIDs, timestamps/authors, sync state, tombstones, revisions, and last-synced payload bases; Release 3 adds optional `sharedVehicleId` routing metadata and local sharing mirror tables (`shared_vehicles`, `shared_members`, `shared_invitations`, `shared_sync_cursors`); schema v11 keys `shared_vehicles` by `(vehicleSyncId, memberUid)` so two signed-in accounts on one device keep independent sharing rows. Schema v12 (FleetPulse 5.9.0) adds optional vehicle full-charge observation/calibration metadata (`lastObservedFullChargeVoltage`, `lastObservedFullChargeAt`, `calibrationRevision`, `calibrationUpdatedAt`, `originalFullChargeVoltage`) to the local vehicle row, JSON backup vehicle objects, and cloud vehicle payloads. Schema v13 (FleetPulse 5.12.0) adds additive `app_settings.reservePercent` (default 15%, valid 0–50) to the existing settings row, JSON backup settings, and personal settings sync payload. Schema v14 (FleetPulse 5.13.0) adds optional vehicle ownership/subscription/petrol-comparison fields to the existing vehicle row, JSON backup vehicle objects, and personal/shared vehicle payloads, plus optional solar fields to the existing settings row, JSON backup settings, and personal settings sync payload; no new tables or data categories are added, and unset optional Milestone 6 fields are omitted from sync payloads.
- UI/onboarding/account-link/sync-cursor preferences, History analytics display preferences (range, vehicle, addition/usage toggles and visible session metadata; local-only, not synced), app-update check cache/status, and a non-mandatory update dismissal key are stored in AndroidX DataStore under the app's private files. An update APK downloaded only when you tap **Download & install** is stored temporarily in the app-private `files/updates` directory (with a resumable `.part` file); verified files for a previous release are removed when a new download/cleanup runs, and the file is handed to Android's system installer through a private FileProvider URI.
- No FleetPulse server receives the vehicle dataset. The app has no FleetPulse backend.
- In a configured build where you sign in and enable sync, selected personal records are uploaded to your own Firebase Cloud Firestore project under `/users/{your UID}/<collection>/<docId>`. The same records are downloaded to your other signed-in devices. If you opt into Release 3 sharing, the shared vehicle and its in-scope records are stored under `/sharedVehicles/{vehicleId}/...` and readable/writable only by the owner and accepted members according to their role; remove/revoke/stop-sharing changes are enforced server-side by Security Rules. Guest mode and unconfigured builds never read or write Firestore. Firebase/Google's privacy and security terms govern Firestore and Authentication.
- Sync uses a stable random record ID (`syncId`) as the document ID; records carry owner UID, timestamps/authors, payload, schema version, revision, content hash, and a per-install random `deviceId` (not a hardware identifier). Deleted records leave a tombstone document with an empty payload and metadata. See [docs/CLOUD_SYNC.md](docs/CLOUD_SYNC.md).

The database is not encrypted with a separate app password. It relies on the Android app sandbox and the device's storage encryption. A rooted device or a full device backup could expose app-private data, as with most local Android apps. Room is one device-level database, not a per-account encrypted vault: after sign-out or account switching, local rows remain in app-private storage. While a different account is signed in, rows owned by another account and that account's pending/failed shared edits are hidden from the UI, snapshots, and backups, and guest mode sees the device's local rows; the singleton settings row is shared device-wide. Clearing app storage or uninstalling deletes all local rows and sync metadata.

## Network access

The Android app declares the `INTERNET` permission for optional purposes: vehicle-reference database updates, app-release checks, Google account sign-in when the build includes Firebase configuration and you choose to sign in, personal Firestore sync when you are signed in with sync enabled, and shared-vehicle Firestore access when you share a vehicle or accept an invitation.

**Google sign-in (optional).** When configured and you tap **Sign in with Google**, Android Credential Manager and Google Play services obtain a Google ID token from Google, and Firebase Authentication verifies it with Google's servers. The request carries your selected Google account identity and authentication data to Google/Firebase; it does **not** carry your FleetPulse vehicle, usage, maintenance, calibration, or backup data. If you cancel, stay in guest mode, or use a build without Firebase configuration, no sign-in request is made. Signing out, signing in again, account session restoration/refresh, and the fresh verification required for account deletion also contact Google/Firebase Authentication. FleetPulse uses only the Google provider; it has no email/password sign-in.

**Vehicle-reference updates.** When you open **More → Refresh reference data**, or opportunistically once per app start while online, the app performs anonymous HTTPS GET requests to `raw.githubusercontent.com/tejasmachchhar/FleetPulse` to download dataset files (manifest, category indexes, and vehicle records).

**App-release checks and updates.** Startup/resume checks and the unique 24-hour network-constrained WorkManager check share a 24-hour throttle, and **About → Check for updates** runs manually, so repeated app opens do not repeat requests. A check performs one anonymous HTTPS GET to `api.github.com/repos/tejasmachchhar/FleetPulse/releases/latest` to read public release metadata — tag, title, publication date, release notes, release-page URL, and the public `update-manifest.json` release asset when published — and validates it; drafts and prereleases are never offered as stable updates, tags and official `github.com/tejasmachchhar/FleetPulse/releases` URLs are validated before display, and `versionCode` in the manifest is authoritative when deciding whether an update is newer. The app never downloads or installs an APK automatically or silently. Only when you tap **Download & install** does it fetch the official APK asset from the validated manifest URL (resuming with HTTP Range if a partial download exists), verify its size, SHA-256, package name, version code, minimum SDK, and signing certificate against the installed app, and hand it to Android's system package installer. Android shows its own confirmation screen and may ask you to allow **Install unknown apps** for FleetPulse; granting that permission only opens the system installer, and FleetPulse still cannot install silently. Opening the release page in a browser is your choice.

The vehicle-reference, release-check, and user-triggered update requests:

- carry no account, identifier, token, or cookie — only a static `User-Agent` string;
- download public dataset files, public release metadata/manifest, or (only after **Download & install**) the public release APK;
- never upload any of your data;
- are skipped entirely when the device is offline, in which case the bundled dataset and every app feature keep working unchanged.

**Personal Firestore sync (Release 2).** In configured builds, after you sign in, keep sync enabled, and resolve the first local/cloud decision, the app reads and writes your own documents under `/users/{uid}/...` in your Firebase project's Cloud Firestore. It uploads only the selected personal records listed above and the sync envelope metadata; bundled reference data, sample rows, diagnostics, backups/CSV files, and account credentials are never sent. `firestore.rules` enforces default deny, owner-only authenticated paths, strict payload/envelope validation, revision increments, and tombstone rules; no collection is publicly writable. Sync status/errors appear on the Account screen; temporary failures retry with backoff through WorkManager, and foreground Firestore observers run only while the app UI is started. Guest mode performs no Firestore reads or writes. Account deletion hard-deletes the `/users/{uid}` document tree with the Firestore cleaner before deleting the Firebase user.

**Shared vehicle Firestore access (Release 3).** When a configured signed-in user shares a vehicle, manages members/invitations, accepts an invitation, or writes shared records, the app reads/writes `/sharedVehicles/{vehicleId}/...` in the Firebase project's Cloud Firestore. Shared documents include the vehicle/records, member role/display name, invitation token/status/optional email, immutable creator and last-modifier UIDs, and append-only audit entries. Invitations are delivered only when the owner shares the link/code through another app; FleetPulse does not send email. `firestore.rules` enforces member-only reads, role-limited writes, single-use/expiring invitations, immutable attribution, and owner-only management/transfer/stop sharing. Removed members lose access server-side; pending local writes remain on-device for review/export and are never uploaded under another account. No FleetPulse server or Cloud Functions are involved.

The app does not use:

- analytics or crash reporting;
- advertising or attribution SDKs;
- remote push notifications (notifications are local WorkManager reminders);
- location services;
- remote logging.

WorkManager and Google libraries contribute merged manifest permissions. WorkManager contributes local scheduling permissions (for example `WAKE_LOCK`, `ACCESS_NETWORK_STATE`, `RECEIVE_BOOT_COMPLETED`, and `FOREGROUND_SERVICE`) used to run the daily local reminder check. Firebase Authentication/Firestore, Google Play services Auth, and Credential Manager dependencies merge `ACCESS_NETWORK_STATE`, `USE_BIOMETRIC`, `USE_FINGERPRINT`, and `com.google.android.providers.gsf.permission.READ_GSERVICES`, and their provider/activity components. `USE_BIOMETRIC`/`USE_FINGERPRINT` are normal manifest permissions (not runtime prompts) contributed by AndroidX biometric/credential dependencies; FleetPulse's own code does not request biometric or fingerprint authentication. Google Play services can contact Google to provide the sign-in flow you explicitly initiate; FleetPulse does not send vehicle data in that flow. AndroidX Core also adds an app-signature internal permission for dynamic receivers.

The feedback and support screens use Android intents to hand an explicit action to another app: a browser for GitHub, an email app after the user reviews a draft, the Android share sheet, a clipboard, a UPI app, or the Buy Me a Coffee page. Those apps may have network access and their own privacy policies. FleetPulse does not receive the contents of a GitHub issue, an email, a payment result, or a third-party page.

## Feedback, diagnostics, and support

### What a report can contain

When you open **More → Feedback & Support → Report a Bug**, the app can prepare a GitHub report. The separate **Email Feedback & Support** flow can prepare an email draft for a bug, improvement, or general note. Both previews can include:

- the category and optional description you choose;
- the screen or navigation context, such as `Dashboard` or `Usage entry · EV charge`;
- FleetPulse version name, version code, and build type;
- Android version, API level, device manufacturer and model;
- screen size in dp, density, app language, and timestamp;
- redacted error type, stack frames, and recent local diagnostics, only when that toggle remains on.

The report or email draft does **not** include vehicle names or registration numbers, odometer readings, fuel/charging records, maintenance expenses, user-entered notes, database contents, personal files, location, account credentials, or advertising identifiers.

### Email feedback

- The email recipient is `tejasmachchhar2019@gmail.com`.
- The app fills in the recipient, subject, and body, then opens the user's email app through an Android `mailto:` intent. The user can edit the draft and must send it manually.
- FleetPulse does not embed SMTP credentials, operate a mail backend, send mail silently, or confirm delivery.
- If no email app is installed, the draft can be copied or shared, and the support address can be copied separately.
- Your email provider and the recipient's provider apply their own privacy policies. FleetPulse does not receive a copy of the email or delivery metadata.

### Local diagnostics log

- The log is stored in the app's private `files/diagnostics` directory as `fleetpulse-diagnostics.log` with one rotated `.1` file.
- Each file is capped at 64 KiB. The logger rotates or removes older content instead of growing without limit.
- It records timestamps, component names, app startup, and exception type/stack frames. Exception messages are not written, because a parser or file error can contain record labels or values. It is not a general activity log and does not record vehicle or expense values.
- Redaction is best-effort: it removes common email addresses, registration-like values, file/content URIs, file paths, long numbers, and secret-like `token=...` patterns from any text written to the log.
- The log is read into a report only when **Recent diagnostics** is enabled. You can disable it and still submit the category and description.
- FleetPulse never uploads the log automatically, never sends it to a backend, and has no crash-reporting SDK.

### Your choices before sharing

The review dialog shows the exact report. A checkbox must be ticked before the GitHub, email, share, or copy actions become available. You can cancel, go back, and remove app/device/log sections first. Opening GitHub does not create an issue; GitHub may require sign-in, and only you can press the final submit button. Opening an email app does not send an email; only you can press Send. FleetPulse does not claim an issue or email was submitted just because another app opened.

### Donations

- UPI support uses the verified ID `tejasmachchhar1@axl`. The QR code is generated locally; FleetPulse does not call a payment server.
- The UPI chooser hands the payment URI to an installed UPI app. FleetPulse does not read SMS, bank data, or UPI credentials, does not store transaction details, and never receives a payment result or confirmation — control returning to FleetPulse says nothing about the transaction.
- A thank-you dialog is only an expression of appreciation. It does not verify that a payment occurred.
- Buy Me a Coffee opens its verified public page externally.
- GitHub Sponsors is disabled until a public Sponsors profile exists.
- No Razorpay or other payment SDK/backend is included.

## Permissions

| Permission | Why |
|---|---|
| `POST_NOTIFICATIONS` (Android 13+) | Optional local service reminders. You can deny it and use the app without notifications. |
| `INTERNET` | Optional vehicle-reference updates, latest-stable-release metadata/update-manifest checks, explicit user-triggered update APK download, optional Google sign-in, and optional personal Firestore sync when configured and enabled. Local features work offline. |
| `REQUEST_INSTALL_PACKAGES` | Lets the app hand a verified update APK to Android's system package installer when you tap **Download & install**. Android still requires its own confirmation screen and the per-app unknown-apps permission; FleetPulse never installs silently. |
| WorkManager merged permissions | Schedule and run the local daily reminder check and optional network-constrained sync/retry work. |
| Google sign-in/sync library merged permissions/components | Credential Manager / Firebase Authentication / Firestore / Play services sign-in and sync. See above; vehicle data is sent to Firestore only in configured, signed-in builds with sync enabled. |

The app does not request runtime location, camera, microphone, contacts, SMS, call logs, or broad storage permissions. Backup/export uses Android's Storage Access Framework, which lets you choose a file and destination without granting broad storage access. Google sign-in/credential libraries contribute the normal manifest entries `USE_BIOMETRIC`, `USE_FINGERPRINT`, and `READ_GSERVICES`; FleetPulse's own code does not invoke biometric or fingerprint APIs.

The manifest contains `<queries>` declarations for the `upi` scheme, the `mailto` `SENDTO` action, and the Android package-installer MIME type so the app can identify installed UPI, email, and installer handlers on Android 11+. These are package-visibility declarations, not runtime permissions, and grant no access to payment data, email contents, or other apps' files.

## Exports and backups

When you export a JSON backup or CSV:

- the app creates the content only after you start the export;
- Android's system file picker asks where to put it;
- the resulting file is outside the app's private storage and is protected by the destination and your device's file permissions;
- FleetPulse does not upload the file anywhere.

Treat exported files as personal data. Store them securely and delete copies you no longer need.

## Notifications

Service reminders are generated locally by WorkManager. A notification may show a vehicle name, maintenance category, due date, and due odometer. Notifications are posted only when the preference is enabled, permission is granted, and the vehicle is not archived. Tapping a notification opens the Maintenance screen.

## Retention and deletion

- Data remains until you delete it in the app, clear the app's storage, or uninstall the app.
- Deleting a vehicle removes its usage, maintenance, and calibration records through database cascade rules, after confirmation.
- Removing sample data deletes only records flagged `isSample`; genuine records are preserved.
- **Signing out** of the optional Google account clears the local account link, Firebase session, and active sync/listener state; it does **not** delete or modify any vehicle, usage, maintenance, calibration, settings, backup, or other local data. Those rows remain usable in guest mode. While another account is signed in, rows owned by a different account are hidden from UI/snapshots/backups but remain in the device-level Room cache.
- **Deleting the optional FleetPulse account** requires fresh Google verification, hard-deletes all cloud documents under `/users/{uid}` in Firestore first, then deletes the Firebase Authentication user and local account link, and detaches local sync metadata from the deleted UID. It does **not** delete local FleetPulse data on the device, and it does **not** delete your Google Account. Signing out or deleting the account returns the app to guest mode with local data intact.
- **Cloud tombstones:** deleting a synced record/vehicle leaves a tombstone document (metadata, empty payload) so other devices learn about the deletion and stale offline devices cannot recreate it. Account deletion removes all cloud documents under the UID, including tombstones. There is no in-app cloud-trash restore UI; JSON backup/restore is the recovery mechanism.
- **Restoring a backup:** replaced rows that belonged to an account are tombstoned so their cloud copies are deleted by that owner's next sync; restored rows keep supplied stable IDs and are pushed when the active owner syncs.
- Uninstalling the app deletes the local database and preferences. Android auto-backup is disabled, so they are not restored from Google's backup service.
- Export a backup before uninstalling if you want to keep the data.

## Children

FleetPulse is a general-purpose record-keeping tool and is not directed at children. Vehicle and usage records stay local unless the user exports them or enables personal sync. Optional Google sign-in/sync is not intended for children and is processed under Google's and Firebase's terms; FleetPulse does not knowingly collect children's personal information or operate a server that collects it.

## Third-party components

The Android app uses open-source AndroidX, Jetpack Compose, Room, WorkManager, DataStore, Kotlin, coroutine libraries, ZXing core for local QR generation, and optional-account components: Google Firebase Authentication and Cloud Firestore SDKs, Google Play services Auth, AndroidX Credential Manager, and Google Identity libraries. Local libraries do not add FleetPulse telemetry; Google sign-in and Firebase services are governed by Google's and Firebase's own terms and privacy policies. See [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).

## Legacy web prototype

`reference/FleetPulse-v4.html` is a historical single-file prototype included in the source repository. It is **not** built into or loaded by the Android app.

If you open that HTML file directly in a browser, it loads its old CDN dependencies (Google Fonts, Tailwind CSS, and Chart.js) and uses browser `localStorage` for its own state. Those requests and storage are browser behaviour, not FleetPulse Android runtime behaviour. The Android app does not load the file or request those CDNs; its own network uses are described above.

## Repository and issue reports

Do not put personal data in a public issue, pull request, screenshot, log, or test fixture. Use synthetic names, dates, and registration numbers. If you use the in-app report preview, remove anything you do not want public before opening GitHub or sharing the text. Security reports should use the private process in [SECURITY.md](SECURITY.md).

## Changes to this policy

Material changes will be documented in the repository and, where appropriate, in `CHANGELOG.md`. The effective date above identifies the current version. FleetPulse has no mailing list, so there is no separate email notification; the optional Google sign-in account is not used to send marketing email. Personal sync in Release 2 is documented in [docs/CLOUD_SYNC.md](docs/CLOUD_SYNC.md); multi-user sharing in Release 3 is documented in [docs/SHARING.md](docs/SHARING.md).

## Contact

For privacy questions, email `tejasmachchhar2019@gmail.com` or open a repository issue if the question contains no personal data. For security-sensitive reports, use the private advisory flow described in [SECURITY.md](SECURITY.md). Never send a token, keystore, real backup, registration number, or other sensitive personal data in a public issue.
