# Release 1 Architecture Report — Firebase Foundation & Optional Google Sign-In

Written before implementation on 2026-12-23 against `main` at
`7df0d16c8d9dc2692f0e42d1cf93b190c01c801e`.

## Existing app (inspected)

- **App identity:** application ID / namespace `com.fleetpulse.app`, launcher
  `com.fleetpulse.app/.MainActivity`, single activity, Jetpack Compose.
- **SDK / toolchain:** `minSdk 26`, `compileSdk 35`, `targetSdk 35`, Java/Kotlin
  17, AGP `8.7.3`, Kotlin `2.0.21`, Compose BOM `2024.12.01`, versionName
  `5.6.0` (versionCode 17).
- **Architecture layers:** Compose screens → `MainViewModel`
  (`StateFlow<UiSnapshot>`) → `FleetRepository` → Room DAOs + DataStore, with a
  pure-Kotlin `domain/` calculation engine. `FleetPulseApp` bootstraps the
  database, repository, preferences, notification channel and daily
  WorkManager reminder. Existing optional network code lives in
  `VehicleReferenceRepository` and `AppUpdateRepository` behind service classes,
  not in screens.
- **Local data:** Room schema v8 (9 entities, additive migrations 1→8). No user
  table or account identity exists in Room. `FleetRepository` exposes flows and
  transactional restore; `BackupManager` exports/imports JSON v7.
- **Preferences/onboarding:** DataStore preferences (`fleetpulse_prefs`) hold
  theme, onboarding completion/chip dismissal, notification flag, filters,
  last entry mode/vehicle and reminder signatures. Onboarding is local and
  skippable; existing installs with data are auto-marked onboarded.
- **Navigation/account placement:** `MainActivity` `NavHost`; bottom
  destinations are Home, Vehicles, Usage, Service, More. More sub-pages use the
  shared pinned `SubpageScaffold`. There is no existing account/settings
  profile screen, so Release 1 adds **More → Account (optional)** as a dedicated
  screen while leaving Settings/onboarding untouched.
- **Background/network:** WorkManager is local-only. `INTERNET` is declared for
  optional GitHub reference/update checks. No Firebase, Google Services plugin,
  Credential Manager, Play Services Auth, or `google-services.json` exists.

## Release 1 design constraints discovered

1. **No Firebase project configuration exists** (`app/google-services.json`
   absent, no `firestore.rules`, no resource `google_app_id`). The Google
   Services plugin must be applied only when `google-services.json` is present
   so debug/CI builds without it keep succeeding; auth exposes a clear
   unconfigured state instead of crashing or pretending to be operational.
2. **Local identity is device-local, not account-owned.** Adding Room ownership
   columns would risk data migration/duplication. Release 1 therefore never
   touches Room or backups from auth code. Sign-in only records an optional
   linked Firebase UID in DataStore; local vehicle IDs and relationships remain
   exactly as they are. Future sync can map the one local dataset to the signed-in
   UID with an explicit, non-destructive first-sync flow.
3. **Optional sign-in must live outside Compose screens.** A new
   `auth/` abstraction (`AuthRepository`, gateway/token-provider interfaces, pure
   result models) owns Firebase/credential logic. `MainViewModel` exposes
   session/operation state; `AccountScreen` renders it and calls view-model
   actions. Test doubles cover success, cancellation, network/invalid/expired
   failures, duplicate prevention, sign-out, deletion/reauth and local-data
   preservation on the JVM.
4. **Account deletion** deletes cloud-owned data (through a `CloudDataCleaner`
   abstraction; no-op in Release 1 because no sync has ever uploaded data) before
   deleting the Firebase user. Reauthentication is requested through Credential
   Manager when Firebase requires a recent login. Signing out never deletes local
   data.
5. **Firestore is foundation only.** Add the dependency and restrictive rules
   (`users/{uid}/{document=**}` owner-only, everything else denied; no public
   writes), but do not add sync reads/writes or a collection schema in Release 1.
6. **Signing fingerprints needed in Firebase Console:** debug certificate
   installed on the test phone is debug-signed (SHA-1 `6739CF1D…`, SHA-256
   `DCDAA8C1…`); release keystore certificate is SHA-1 `AEABBD97…`, SHA-256
   `EB501A2D…`. Exact values and console steps are recorded in
   [../FIREBASE_SETUP.md](../FIREBASE_SETUP.md).

## Data that will eventually be synchronized (not in Release 1)

Release 1 uploads **no vehicle data**. Before enabling cloud sync in a later
release, document and obtain consent for: vehicles, usage entries, maintenance
entries/schedules, tariff history, calibration points, reserve events, and app
settings — all currently in Room. Account identity data collected now is limited
to Firebase UID, display name and email (if provided by Google), used only to
show the optional signed-in account. Photo URLs and ID tokens are not stored by
FleetPulse's own code.
