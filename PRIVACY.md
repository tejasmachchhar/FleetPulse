# Privacy Policy

**Effective date:** 2026-12-23

FleetPulse is an offline-first Android application. This policy describes what the app does with data. It applies to the Android app and the source repository. It does not describe GitHub's own collection when you visit the repository; GitHub's privacy statement governs that.

## Summary

- FleetPulse works fully offline in **guest mode** and never requires an account. Optional Google sign-in is available only in builds that include a Firebase project configuration; this release enables sign-in and account management, **not cloud sync**.
- Vehicle, usage, maintenance, tariff, calibration, settings, and backup data stay in the app's private local storage, whether or not you sign in.
- If you choose **Sign in with Google**, Google and Firebase Authentication process your Google account identity. FleetPulse uses only your Firebase UID, display name, and email to show the signed-in account; it never sees or stores your Google password, and its own code does not log authentication tokens.
- Firestore is included as a foundation for a future release with restrictive owner-only rules. Release 1 performs **no Firestore reads or writes** and uploads no vehicle data.
- Apart from optional Google sign-in when you tap it, FleetPulse's network uses are an optional, anonymous download of vehicle-reference database files and an optional check for the latest stable app release, both from this project's public GitHub repository.
- Backups and CSV exports leave the app only when **you** choose a destination through Android's system file picker.
- Feedback reports are prepared locally. The exact text is previewed, optional diagnostics can be removed, and nothing is sent until you choose GitHub, an email app, the Android share sheet, or copy and confirm consent.
- Local diagnostics are capped, rotated, and never uploaded automatically.
- Android auto-backup is disabled.

## What the app stores

The app stores the information you enter:

- vehicle names, types, registration numbers, purchase dates, odometers, notes, and colour;
- EV battery capacity, replacement rate, expected life, cycles, rated km/charge, and daily km plan;
- petrol tank capacity;
- usage dates, odometers, fill types, kWh, litres, voltages, unit prices, and remarks;
- maintenance dates, odometers, categories, descriptions, amounts, next-due dates/km, and remarks;
- historical electricity and petrol tariffs;
- calibration points and notes;
- calculation/validation settings and maintenance categories;
- theme, onboarding completion, and notification preference.

The app does not ask for your name, email address, phone number, contacts, location, photos, microphone, camera, or advertising identifier for local use. Your name and email are received from Google only if you explicitly choose optional Google sign-in.

### Optional account information

If this build includes Firebase configuration and you choose **More → Account → Sign in with Google**, the app receives and processes:

- your Firebase user ID (UID), Google display name, and email address (when Google provides them) to identify and display the signed-in account;
- a Google ID token during sign-in, passed directly to Firebase Authentication and not stored by FleetPulse's own code;
- the Firebase Authentication session that Firebase's Android SDK persists locally so the optional session can be restored after a restart.

In the app's DataStore, FleetPulse also records only an opaque `linked_account_uid` for the signed-in account and a random `local_dataset_id` used for future sync planning. It does not copy your email, Google password, or authentication tokens into its DataStore or diagnostics log. Firebase Authentication's own local SDK storage holds the session credentials according to Firebase's behavior.

If Google sign-in is not configured in the build, no account information is collected and the Account screen stays guest-only.

## Where data is stored

- The main dataset is stored in a Room database named `fleetpulse.db` in the app's private internal storage.
- UI/onboarding/account-link preferences are stored in AndroidX DataStore under the app's private files.
- No FleetPulse server receives the vehicle dataset. The app has no FleetPulse backend.
- No vehicle data is uploaded to Firebase or Firestore in Release 1. Optional Firebase Authentication processing occurs only when you sign in with Google; Firebase's privacy and security terms govern that service.

The database is not encrypted with a separate app password. It relies on the Android app sandbox and the device's storage encryption. A rooted device or a full device backup could expose app-private data, as with most local Android apps.

## Network access

The Android app declares the `INTERNET` permission for three optional purposes: vehicle-reference database updates, app-release checks, and Google account sign-in when the build includes Firebase configuration and you choose to sign in.

**Google sign-in (optional).** When configured and you tap **Sign in with Google**, Android Credential Manager and Google Play services obtain a Google ID token from Google, and Firebase Authentication verifies it with Google's servers. The request carries your selected Google account identity and authentication data to Google/Firebase; it does **not** carry your FleetPulse vehicle, usage, maintenance, calibration, or backup data. If you cancel, stay in guest mode, or use a build without Firebase configuration, no sign-in request is made. Signing out, signing in again, account session restoration/refresh, and the fresh verification required for account deletion also contact Google/Firebase Authentication. FleetPulse uses only the Google provider; it has no email/password sign-in.

**Vehicle-reference updates.** When you open **More → Refresh reference data**, or opportunistically once per app start while online, the app performs anonymous HTTPS GET requests to `raw.githubusercontent.com/tejasmachchhar/FleetPulse` to download dataset files (manifest, category indexes, and vehicle records).

**App-release checks.** Once per app start at most (throttled to one request per 24 hours), or when you tap **About → Check for updates**, the app performs one anonymous HTTPS GET to `api.github.com/repos/tejasmachchhar/FleetPulse/releases/latest`. It reads public release metadata only — tag, title, publication date, release notes, and the release-page URL — and shows a link to the official release page when a newer stable version exists. Drafts and prereleases are never offered as stable updates, the tag and URL are validated before display, and the app never downloads or installs an APK. Opening the release page is your choice and happens in your browser.

The vehicle-reference and release-check requests:

- carry no account, identifier, token, or cookie — only a static `User-Agent` string;
- download public dataset files or public release metadata only;
- never upload any of your data;
- are skipped entirely when the device is offline, in which case the bundled dataset and every app feature keep working unchanged.

**Firestore foundation (no sync in Release 1).** The app includes the Cloud Firestore SDK and a restrictive security-rules file (`firestore.rules`) that denies all access except an authenticated owner's future `/users/{uid}/...` data. No collection is publicly writable. Release 1 does not initialize sync, read from Firestore, or write any document; vehicles and other records are never uploaded to Firestore in this release. Account deletion includes a cloud-data-cleanup boundary before deleting the Firebase user; because Release 1 uploads nothing, the cleaner currently clears no cloud data.

The app does not use:

- analytics or crash reporting;
- advertising or attribution SDKs;
- cloud vehicle storage or synchronization in Release 1;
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
| `INTERNET` | Optional vehicle-reference updates, latest-stable-release metadata check, and optional Google sign-in when configured and chosen. Local features work offline. |
| WorkManager merged permissions | Schedule and run the local daily reminder check. |
| Google sign-in library merged permissions/components | Credential Manager / Firebase Authentication / Play services sign-in. See the paragraph above; no vehicle data is sent. |

The app does not request runtime location, camera, microphone, contacts, SMS, call logs, or broad storage permissions. Backup/export uses Android's Storage Access Framework, which lets you choose a file and destination without granting broad storage access. Google sign-in/credential libraries contribute the normal manifest entries `USE_BIOMETRIC`, `USE_FINGERPRINT`, and `READ_GSERVICES`; FleetPulse's own code does not invoke biometric or fingerprint APIs.

The manifest contains `<queries>` declarations for the `upi` scheme and the `mailto` `SENDTO` action so the app can identify installed UPI and email handlers on Android 11+. These are package-visibility declarations, not runtime permissions, and grant no access to payment data or email contents.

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
- **Signing out** of the optional Google account clears the local account link and Firebase session; it does **not** delete or modify any vehicle, usage, maintenance, calibration, settings, backup, or other local data.
- **Deleting the optional FleetPulse account** requires fresh Google verification, clears any cloud data owned by that account first through the cleanup boundary (none exists in Release 1 because no sync has uploaded data), then deletes the Firebase Authentication user and local account link. It does **not** delete local FleetPulse data on the device, and it does **not** delete your Google Account. Signing out or deleting the account returns the app to guest mode with local data intact.
- Uninstalling the app deletes the local database and preferences. Android auto-backup is disabled, so they are not restored from Google's backup service.
- Export a backup before uninstalling if you want to keep the data.

## Children

FleetPulse is a general-purpose record-keeping tool and is not directed at children. Vehicle and usage records stay local unless the user exports them. Optional Google sign-in is not intended for children and is processed under Google's and Firebase's terms; FleetPulse does not knowingly collect children's personal information or operate a server that collects it.

## Third-party components

The Android app uses open-source AndroidX, Jetpack Compose, Room, WorkManager, DataStore, Kotlin, coroutine libraries, ZXing core for local QR generation, and optional-account components: Google Firebase Authentication and Cloud Firestore SDKs, Google Play services Auth, AndroidX Credential Manager, and Google Identity libraries. Local libraries do not add FleetPulse telemetry; Google sign-in and Firebase services are governed by Google's and Firebase's own terms and privacy policies. See [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).

## Legacy web prototype

`reference/FleetPulse-v4.html` is a historical single-file prototype included in the source repository. It is **not** built into or loaded by the Android app.

If you open that HTML file directly in a browser, it loads its old CDN dependencies (Google Fonts, Tailwind CSS, and Chart.js) and uses browser `localStorage` for its own state. Those requests and storage are browser behaviour, not FleetPulse Android runtime behaviour. The Android app does not load the file or request those CDNs; its own network uses are described above.

## Repository and issue reports

Do not put personal data in a public issue, pull request, screenshot, log, or test fixture. Use synthetic names, dates, and registration numbers. If you use the in-app report preview, remove anything you do not want public before opening GitHub or sharing the text. Security reports should use the private process in [SECURITY.md](SECURITY.md).

## Changes to this policy

Material changes will be documented in the repository and, where appropriate, in `CHANGELOG.md`. The effective date above identifies the current version. FleetPulse has no mailing list, so there is no separate email notification; the optional Google sign-in account is not used to send marketing email.

## Contact

For privacy questions, email `tejasmachchhar2019@gmail.com` or open a repository issue if the question contains no personal data. For security-sensitive reports, use the private advisory flow described in [SECURITY.md](SECURITY.md). Never send a token, keystore, real backup, registration number, or other sensitive personal data in a public issue.
