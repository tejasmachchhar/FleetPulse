<div align="center">
  <img src="docs/assets/fleetpulse-logo.svg" width="104" height="104" alt="FleetPulse logo">
  <h1>FleetPulse - Smart Vehicle Management</h1>
  <p><strong>Offline-first Android tracking for vehicle usage, mileage, fuel and charging expenses, maintenance, and running costs.</strong></p>
  <p>
    <img alt="Android 8.0+" src="https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white">
    <img alt="Kotlin 2.0.21" src="https://img.shields.io/badge/Kotlin-2.0.21-7F52FF?logo=kotlin&logoColor=white">
    <img alt="Jetpack Compose" src="https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white">
    <img alt="Room 2.6.1" src="https://img.shields.io/badge/Room-2.6.1-3DDC84">
    <img alt="License: MIT" src="https://img.shields.io/badge/License-MIT-yellow.svg">
  </p>
  <p>
    <a href="https://github.com/tejasmachchhar/FleetPulse/actions/workflows/android-ci.yml"><img alt="Android CI" src="https://github.com/tejasmachchhar/FleetPulse/actions/workflows/android-ci.yml/badge.svg?branch=main"></a>
    <a href="https://github.com/tejasmachchhar/FleetPulse/releases/latest"><img alt="Latest stable release" src="https://img.shields.io/github/v/release/tejasmachchhar/FleetPulse?label=stable"></a>
  </p>
</div>

## Overview

FleetPulse is a native Kotlin/Jetpack Compose Android app for tracking a small personal fleet of **Electric Vehicles (EVs)** and **Petrol / Internal Combustion Engine (ICE)** vehicles — cars, two-wheelers, three-wheelers, and other categories. It records full-to-full mileage, wall energy or fuel use, historical tariffs, battery wear as a per-kilometre allowance, service reminders, and running costs, so real-world efficiency and EV-versus-petrol costs stay traceable to the entries you log.

It is deliberately local-first and **works fully in guest mode**: no account is required, and there is no analytics, ads, or tracking SDK. Data stays in the app's private Room database and DataStore preferences unless you choose optional personal cloud sync or shared-vehicle access while signed in to a configured Firebase build. Network access is limited to optional, anonymous HTTPS requests against this project's public GitHub repository — vehicle-reference data updates, latest stable release metadata/`update-manifest.json` checks, and a release APK download only when you explicitly tap **Download & install** in-app after integrity/signature verification — plus optional Google sign-in, personal Firestore sync when a build is configured with Firebase and you opt in, and shared-vehicle Firestore access when you share a vehicle or accept an invitation. Every local feature keeps working offline.

**Release status:** the latest release is **v5.11.0** (2026-12-29), a backwards-compatible minor release combining UI/usability polish with a manifest-driven in-app update system. UI improvements include shared scrollable inset-safe dialogs with fixed action footers, a non-truncating horizontally scrollable setup reference bar, specifications/relink bottom-inset padding, scrollable trip vehicle chips, system-following light/dark status palettes and night resources, and contextual long-press tooltips/48dp help icons. Updates add release-generated schema-v1 `update-manifest.json` assets via the Release workflow (positive `versionCode`, APK size/SHA-256, official URLs, notes, optional `mandatory` flag, checksum in `SHA256SUMS`), `versionCode`-authoritative checks with legacy release-page fallback for older releases, a unique network-constrained 24-hour WorkManager check plus throttled startup/resume checks sharing cache, a Home update chip with per-release dismissal/mandatory handling, resumable app-private APK downloads with progress/retry, fail-closed size/SHA-256/package/version/min-SDK/exact-signer verification and cleanup, and Android system-installer hand-off (unknown-apps settings handled; never silent install). Published as a signed stable release on 2026-12-29 (`2026-12-29T04:21:12Z`; Release workflow run `52447002349`, Android CI run `52447002566`), with downloaded APK/AAB/`SHA256SUMS`/`update-manifest.json` matching checksums and verified APK v2 signature and Firebase resources. Verified on the version-bumped tree with **498 JVM tests across 50 files** (0 failures/errors/skipped; including `UpdateManifestParserTest` 12, `AppUpdateManifestRepositoryTest` 8, `UpdateApkDownloaderTest` 19, `UpdateMetadataParserTest` 14, `AppUpdateRepositoryTest` 12, `AppVersionTest` 7, `WizardStepNavigationTest` 9, `TripVehicleChipsTest` 4, `ThemeStatusColorsTest` 2), lint 0 errors / 29 warnings, and debug APK 26,871,987 bytes. Room schema remains v12, backup format remains v8, and Firestore rules/indexes, calculation formulas and sync semantics are unchanged from v5.10.0. The published release is the first to include `update-manifest.json` (`schemaVersion` 1, versionCode 24, APK size/SHA-256 matching the published APK, manifest hash in `SHA256SUMS`); its release-signed APK was verified offline but not installed on the POCO F5 because the on-phone fresh debug 5.10.0/23 package has a different key (no uninstall/data clearing). A phone-hosted POCO F5 debug smoke (Android 17) verified onboarding, empty Home state, About **You're up to date (5.10.0).**, manual **Check for updates**, unique WorkManager update-check scheduling, clean logcat, and returned focus. Real newer-release in-app download/resume/verification/installer/unknown-sources flows and Milestone 3 dialog/theme/tooltip/chip device flows remain device/manual pending. Publication and device-verification evidence is recorded in [docs/VERIFICATION.md](docs/VERIFICATION.md) and [docs/development/RELEASE_HISTORY.md](docs/development/RELEASE_HISTORY.md). v5.11.0 builds on v5.10.0/v5.9.0/v5.8.0/v5.7.2/v5.7.1/v5.7.0 with actual-use payback, ageing-aware Full Charge observations and optional adaptive calibration, usage-import selection/v2 provenance, canonical display references, AI-first vehicle setup, reference-driven schedules/specs/relinking, pinned More bars, Quick Entry speed dial, the optional Google account/Firebase foundation, Release 2 personal cloud sync, Release 3 multi-user vehicle sharing, and the v5.7.2 sync/restore/archive fixes. `app/google-services.json` is not committed to the repository (it is gitignored); fresh clones and Android CI remain guest-only and perform no Firestore I/O until the user supplies Firebase configuration. The Release workflow injects the encrypted `FIREBASE_GOOGLE_SERVICES_JSON` configuration, fails if it is missing, and verifies the signed APK contains `google_app_id` and `default_web_client_id`; see [docs/FIREBASE_SETUP.md](docs/FIREBASE_SETUP.md) and [docs/CLOUD_SYNC.md](docs/CLOUD_SYNC.md). In the local test workspace the configured project `fleetpulse-b9735` has deployed rules/indexes; a configured debug build passed real Google sign-in plus same-device two-account owner/editor sharing flows on 2026-12-24, and configured release-signed builds completed real Google sign-in on the POCO F5 on 2026-12-25. Full acceptance pass, two-device live refresh, cross-app deep-link/share-sheet hand-off, runtime viewer role, configured account deletion, full multi-device personal-sync/conflict flows, and device/manual checks of the v5.8.0 import picker/display labels and v5.10.0 payback UI flows remain unverified unless later release-signed verification is recorded. The historical published v5.10.0/v5.9.0/v5.8.0/v5.7.2/v5.7.1 and immutable v5.7.0 tags/assets remain unchanged; v5.10.0 and earlier releases keep release-page-only update behavior because they predate the update manifest.

Jump to: [Download](#download--quick-start) · [Screenshots](#screenshots) · [Key Features](#key-features) · [More Screenshots](#more-screenshots) · [How FleetPulse Works](#how-fleetpulse-works) · [Technology Stack](#technology-stack) · [Privacy](#privacy--offline-use) · [Developer Documentation](#developer-documentation)

## Download & Quick Start

**Latest stable release:** [v5.11.0](https://github.com/tejasmachchhar/FleetPulse/releases/tag/v5.11.0) — [Download `FleetPulse-5.11.0-release.apk`](https://github.com/tejasmachchhar/FleetPulse/releases/download/v5.11.0/FleetPulse-5.11.0-release.apk) · [release page and `SHA256SUMS`](https://github.com/tejasmachchhar/FleetPulse/releases/tag/v5.11.0)

- **Requires Android 8.0 (API 26) or newer.**
- The v5.11.0 APK is release-signed and includes the Firebase Android configuration for optional Google sign-in and cloud sync; compare its SHA-256 with `SHA256SUMS` on the release page before installing.
- The `main` branch is the development line; official binaries are published from version tags. See [Build and setup](docs/DEVELOPMENT.md#build-and-verify).

### Three-step setup

1. **Install and open.** Download the release APK above and open it on the phone. If Android asks, allow installation from the browser or file manager you used. No account, subscription, or FleetPulse server is required.
2. **Choose how to start.** On the Welcome screen, tap **Get started** for your own clean dataset (or **Skip**), or tap **Explore with sample data** to load synthetic records marked `[SAMPLE]`. Sample records are clearly labelled and can be removed later from **More → Data Management** without touching genuine records. The short tutorial walks through Add vehicle → Log first entry → Ready.
3. **Add a vehicle and log the first entry.** Enter a vehicle (or use the sample fleet), then open the **+** button to record an odometer reading plus a charge or refill. On Android 13 and newer, notification permission is requested once after onboarding for optional local service reminders. Export a backup from **More → Data Management** whenever you want one.

## Screenshots

<table width="100%">
  <tr>
    <td align="center" width="25%">
      <a href="docs/screenshots/01-dashboard.png"><img src="docs/screenshots/01-dashboard.png" width="100%" alt="FleetPulse Dashboard with filters, sample-data notice, compact vehicle cards and the What needs attention list"></a><br>
      <sub><strong>Dashboard</strong> — guided Home with attention list and fleet summary</sub>
    </td>
    <td align="center" width="25%">
      <a href="docs/screenshots/03-usage-log.png"><img src="docs/screenshots/03-usage-log.png" width="100%" alt="Usage Log showing entries with full-to-full status, basis and mileage eligibility"></a><br>
      <sub><strong>Usage Log</strong> — entries with full-to-full status and basis</sub>
    </td>
    <td align="center" width="25%">
      <a href="docs/screenshots/07-analysis.png"><img src="docs/screenshots/07-analysis.png" width="100%" alt="Analysis Costs tab with monthly running-cost chart and cost breakdown"></a><br>
      <sub><strong>Analysis</strong> — Costs tab with monthly running-cost chart</sub>
    </td>
    <td align="center" width="25%">
      <a href="docs/screenshots/08-trip-estimate.png"><img src="docs/screenshots/08-trip-estimate.png" width="100%" alt="Trip estimate for a 25 km EV trip showing energy needed, cost and charge status"></a><br>
      <sub><strong>Trip estimate</strong> — planning estimate with named basis and charge status</sub>
    </td>
  </tr>
</table>

All screenshots are genuine captures from the running Android app on a POCO F5 using the synthetic `[SAMPLE]` demo dataset, downscaled to 540 px wide and recompressed with no mockups or retouched UI. The Dashboard and Analysis images were refreshed from the 5.6.0 build on 12 December 2026; the remaining images are from the release-signed 5.5.0 build captured on 2 December 2026. Capture details are in [docs/VERIFICATION.md](docs/VERIFICATION.md#screenshots-and-capture-procedure).

## Key Features

### Electric vehicles (EV)

- Log metered wall/charger energy in **kWh** (labelled *Measured*), or derive charge intake from the vehicle's battery voltage-to-state-of-charge calibration curve with linear interpolation (labelled *Estimated*).
- Model battery wear as a per-kilometre allowance, shown separately from cash energy cost, with an explicit Actual-vs-Rated basis.
- Track home and public charging tariffs with effective dates; a later tariff never rewrites an older entry's cost.
- Report efficiency as **km/kWh**, never mixed with fuel units.

### Petrol / ICE vehicles

- Use the **two-of-three refill calculator**: enter any two of litres, unit price (₹/L), or total amount (₹), and the third is derived.
- Partial refills accumulate into the next full-to-full stretch instead of producing separate, misleading efficiency results.
- Track historical petrol prices and report efficiency as **km/L**, kept separate from EV energy units.

### Fleet comparison, maintenance and insights

- Compare actual running cost per kilometre across active vehicles, measured EV-versus-petrol savings, and a separate EV-vs-petrol payback estimate in days using logged daily average distance when its inputs exist.
- Never hide missing or insufficient data behind zeroes: unavailable metrics are shown as unavailable, with their missing inputs named.
- Keep per-entry quality visible with **OK**, **CHECK**, and **ERROR** states; new entries that would be ERROR are blocked, while existing records stay visible to fix or delete.
- Record service history with date and odometer reminders. The latest service in each category retires older same-category reminders as **Completed**; states are **Overdue**, **Due Soon**, **OK**, and **Logged**. A daily local WorkManager check posts optional notifications, and km reminders use the latest logged odometer.
- Plan a trip with energy, cost, and charge-headroom estimates; also inspect reserve-to-reserve mileage (fuel vehicles, labelled alternative estimate), a low-efficiency inspection hint based on the last three verified stretches, an estimated EV battery state of health (SoH) from metered wide charge cycles with confidence and an honest unavailable state, and an expected next refuel or charge only when recent data is reliable.
- Search the bundled vehicle reference catalogue during setup and optionally refresh it from GitHub; supported energy sources for the cost/efficiency models are **Electricity (EV)** and **Petrol (ICE)**. Other fuel labels can be stored as vehicle metadata but do not have separate efficiency or cost formulas.

### Optional account, personal cloud sync & vehicle sharing (Release 1–3)

- **Guest mode is the default and always available.** Onboarding, tracking, calculations, reminders, and backups never require an account or network connection. Guest mode never touches Firestore.
- **Optional Google sign-in.** In a build configured with Firebase, **More → Account** offers **Sign in with Google** through Android Credential Manager alongside **Continue without an account**. Account cancellation, missing Google account, offline, invalid/expired session, rate-limit, and configuration errors show clear messages and keep local features usable.
- **Local-first personal sync (Release 2).** Room stays the source of truth: saves are immediate online or offline, and sync runs in the background through network-constrained WorkManager with pending state, retry, incremental pulls, idempotent writes, conflict policies, and tombstones. On first sign-in, the app compares local and cloud counts and asks whether to upload, download, or merge; nothing is uploaded before that decision, and a non-empty local database is never replaced by an empty cloud. Selected personal records sync (vehicles, usage/charging/fuel, maintenance, schedules, tariffs, calibration, reserves, settings); bundled reference data and sample rows are excluded.
- **Account screen controls.** Shows the signed-in account, sync enabled/disabled, last successful sync, pending changes, initial decision, and a retry/action control when needed. Sync status stays off Home.
- **Account isolation and cache semantics.** Signing out keeps local data available in guest mode. While a different account is signed in, rows owned by another account are hidden from screens, snapshots, and backups. Room is one device-level cache (not per-account encryption), and the settings row is shared device-wide; see [docs/CLOUD_SYNC.md](docs/CLOUD_SYNC.md).
- **Lifecycle controls.** The Account screen shows the signed-in name/email, supports session restoration after restart, signs out without deleting local data, and deletes the cloud documents plus Firebase sign-in account after fresh Google verification. Local vehicle data and the user's Google Account are not deleted.
- **Multi-user vehicle sharing (Release 3).** In a configured signed-in build, a vehicle owner can share **one existing vehicle** with other Google accounts as **editor** (add shared fuel/charging/ride-only/odometer, maintenance and expense entries; edit/delete only their own) or **viewer** (read-only), and remove members or stop sharing. The vehicle keeps one canonical cloud identity at `/sharedVehicles/{vehicleId}` with shared history, stable IDs, safe “Added by …” attribution, and an append-only audit trail for changes; account-level tariffs/settings remain private. Invitations use a 256-bit single-use token link/code (`fleetpulse://invite?v=…&t=…`, also shareable via Android share sheet) with 7-day expiry, explicit signed-in acceptance, revocation, duplicate-membership prevention, and server-enforced Firestore Rules (no Cloud Functions). Local saves remain Room-first and offline-safe; pending writes sync when online, and removed members keep local pending records as failed for review/export without ever uploading under another account. Ownership transfer is owner-confirmed and atomic. Shared UI lives on the existing **Vehicles**, **Usage Log**, and **Maintenance** screens. See [docs/SHARING.md](docs/SHARING.md).
- **Configuration required for real sign-in/sync/sharing.** `app/google-services.json` is gitignored and not committed. Fresh clones and Android CI builds remain guest-only with no Firestore reads/writes; published v5.7.1+ (including v5.7.2/v5.8.0/v5.9.0/v5.10.0/v5.11.0) release artifacts are built with the encrypted `FIREBASE_GOOGLE_SERVICES_JSON` repository secret injected only on the ephemeral release runner. The console steps, fingerprints, rules/index deployment, and verification checklist are in [docs/FIREBASE_SETUP.md](docs/FIREBASE_SETUP.md); design/conflict/security details are in [docs/CLOUD_SYNC.md](docs/CLOUD_SYNC.md) and [docs/SHARING.md](docs/SHARING.md). The configured local test workspace (`fleetpulse-b9735`) verified real Google sign-in and same-device two-account owner/editor sharing on 2026-12-24; two-device live refresh, cross-app invitation deep-link/share-sheet hand-off, runtime viewer role, configured account deletion, and full multi-device personal-sync/conflict flows remain unverified.

## More Screenshots

<details>
<summary><strong>Open the remaining 12 screenshots</strong> — vehicles, logging, setup, settings, support and verification</summary>

<br>

**Fleet, logging and maintenance**

<table width="100%">
  <tr>
    <td align="center" width="25%">
      <a href="docs/screenshots/02-vehicles.png"><img src="docs/screenshots/02-vehicles.png" width="100%" alt="Vehicles garage showing active sample vehicles and their summary cards"></a><br>
      <sub><strong>Garage</strong> — active vehicles and summary cards</sub>
    </td>
    <td align="center" width="25%">
      <a href="docs/screenshots/04-usage-detail.png"><img src="docs/screenshots/04-usage-detail.png" width="100%" alt="Expanded usage entry detail showing calculated distance, energy, cost and status"></a><br>
      <sub><strong>Entry details</strong> — calculated values for one usage record</sub>
    </td>
    <td align="center" width="25%">
      <a href="docs/screenshots/05-add-usage.png"><img src="docs/screenshots/05-add-usage.png" width="100%" alt="Add usage entry form for recording an odometer reading and charge or refill"></a><br>
      <sub><strong>Quick entry</strong> — odometer, charge or refill form</sub>
    </td>
    <td align="center" width="25%">
      <a href="docs/screenshots/06-maintenance.png"><img src="docs/screenshots/06-maintenance.png" width="100%" alt="Maintenance screen showing service records and reminder states"></a><br>
      <sub><strong>Maintenance</strong> — service records and reminder states</sub>
    </td>
  </tr>
</table>

**Vehicle setup and configuration**

<table width="100%">
  <tr>
    <td align="center" width="25%">
      <a href="docs/screenshots/09-vehicle-setup.png"><img src="docs/screenshots/09-vehicle-setup.png" width="100%" alt="Vehicle edit and setup form showing category, energy source and battery or tank fields"></a><br>
      <sub><strong>Vehicle setup</strong> — editable vehicle details</sub>
    </td>
    <td align="center" width="25%">
      <a href="docs/screenshots/10-calibration.png"><img src="docs/screenshots/10-calibration.png" width="100%" alt="Voltage calibration screen mapping battery voltage to state of charge"></a><br>
      <sub><strong>Calibration</strong> — voltage to battery percentage curve</sub>
    </td>
    <td align="center" width="25%">
      <a href="docs/screenshots/11-settings.png"><img src="docs/screenshots/11-settings.png" width="100%" alt="Settings screen showing calculation thresholds, categories and dated tariffs"></a><br>
      <sub><strong>Settings</strong> — thresholds, categories and tariffs</sub>
    </td>
    <td align="center" width="25%">
      <a href="docs/screenshots/12-data-management.png"><img src="docs/screenshots/12-data-management.png" width="100%" alt="Data Management screen with JSON backup, CSV export and sample-data controls"></a><br>
      <sub><strong>Data management</strong> — backups, CSV exports and sample data</sub>
    </td>
  </tr>
</table>

**Support, updates and verification**

<table width="100%">
  <tr>
    <td align="center" width="25%">
      <a href="docs/screenshots/13-feedback-hub.png"><img src="docs/screenshots/13-feedback-hub.png" width="100%" alt="Feedback and Support hub with reporting and support actions"></a><br>
      <sub><strong>Feedback &amp; support</strong> — reporting and assistance actions</sub>
    </td>
    <td align="center" width="25%">
      <a href="docs/screenshots/14-bug-report.png"><img src="docs/screenshots/14-bug-report.png" width="100%" alt="Bug report form with optional diagnostics and report preview controls"></a><br>
      <sub><strong>Bug report</strong> — previewed, consent-gated diagnostics</sub>
    </td>
    <td align="center" width="25%">
      <a href="docs/screenshots/15-about.png"><img src="docs/screenshots/15-about.png" width="100%" alt="About FleetPulse screen with build details and project links"></a><br>
      <sub><strong>About</strong> — build details, links and update check</sub>
    </td>
    <td align="center" width="25%">
      <a href="docs/screenshots/16-verification.png"><img src="docs/screenshots/16-verification.png" width="100%" alt="Calculation Verification screen showing built-in reference suite results"></a><br>
      <sub><strong>Verification</strong> — built-in calculation reference suite</sub>
    </td>
  </tr>
</table>

</details>

## How FleetPulse Works

The full rule contract, release scope, and insufficient-data conditions are in [docs/CALCULATION_LOGIC.md](docs/CALCULATION_LOGIC.md); the short summary below covers the core stable behaviour.

### Full-to-full mileage

A verified stretch starts at an eligible full charge or full tank and ends at the next eligible full charge or full tank.

```text
verified distance = end odometer - start odometer
verified energy   = eligible energy/fuel added during the stretch
efficiency        = verified distance / verified energy
```

Partial charges and refills accumulate into the next full-to-full stretch and never produce an independent mileage result. Turning off **Include this entry for mileage estimation** keeps the entry's distance, cost, and history but excludes its energy/fuel from the denominator and prevents it from acting as a boundary.

### EV energy

- **Meter mode:** wall kWh is used directly and labelled `Measured`.
- **Voltage mode:** battery percentages come from the calibration curve, then:

```text
wall energy = (percentAfter - percentBefore) / 100
              * batteryCapacity / (chargerEfficiency / 100)
```

The result is labelled `Estimated`; a full charge uses 100% as the after value. If the charger efficiency setting is missing or non-positive, 89% is used.

### Battery wear

```text
battery price       = batteryCapacity * replacementRatePerKWh
cycles capacity     = expectedCycles * kmPerCharge
age capacity        = expectedLifeYears * 365 * plannedKmPerDay
distance considered = min(cycles capacity, age capacity)
wear cost per km    = battery price / distance considered
```

`kmPerCharge` is the all-time average of verified EV stretches, falling back to the vehicle's rated km/charge when no verified stretch exists. Wear is an allowance, not cash spent, and is reported separately from energy cost; the dashboard states whether the actual or rated basis was used.

### Running cost

```text
running cost per km = verified energy cost per km + battery wear per km
total running cost  = all energy/fuel spend in the period + wear for distance in the period
```

The two figures answer different questions: the per-km rate uses verified stretch costs, while the period total includes every saved entry's energy/fuel cost (including a baseline or partial fill). That is why the reference total is ₹477.75 while the per-km rate is ₹1.79.

Maintenance is reported separately, with an optional all-in per-km view when both a running-cost basis and a maintenance cost basis exist.

### Petrol entry calculator

Enter any two of quantity (L), unit price (₹/L), or amount (₹):

```text
amount     = quantity * unitPrice
unitPrice  = amount / quantity
quantity   = amount / unitPrice
```

Zero, blank, non-finite, and division-by-zero inputs are rejected.

### Data quality and missing data

- **ERROR** — unusable in calculations: missing mandatory fields, missing calibration, impossible values, or an odometer rollback. Retained and listed; new entries with an ERROR preview are blocked.
- **CHECK** — calculated but unusual: implausible efficiency, duplicate reading, out-of-range voltage, or a first reading far above the initial odometer. Included and flagged.
- **OK** — complete and within configured plausibility bounds.
- Missing or insufficient data yields a labelled unavailable state, never a fabricated zero.

Reference parity values (for example 254.0 km verified distance, 5.43 kWh wall energy, 46.7 km/kWh efficiency, and ₹477.75 period running cost on Demo EV 1) are listed and explained in [docs/CALCULATION_LOGIC.md](docs/CALCULATION_LOGIC.md#verification-reference-values).

## Technology Stack

| Layer | Choice |
|---|---|
| Language | Kotlin 2.0.21 |
| UI | Jetpack Compose, Material 3, Navigation Compose |
| Architecture | Single-activity Compose shell, `AndroidViewModel`, `StateFlow` |
| Persistence | Room 2.6.1 with KSP; DataStore Preferences 1.1.1 |
| Background work | WorkManager 2.10.0 (daily local reminder check + optional network-constrained cloud sync recovery) |
| Optional account + sync | Firebase BoM 33.16.0 (Auth + Firestore), AndroidX Credential Manager 1.5.0, Google Identity 1.1.1; Google Services plugin 4.4.4 applied only when `app/google-services.json` exists; local-emulator rules tests in `firestore-tests/` |
| QR codes | ZXing core 3.5.3 (local generation only) |
| Build | Gradle 8.9, Android Gradle Plugin 8.7.3, JDK 17 |
| SDK | `minSdk 26`, `compileSdk 35`, `targetSdk 35` |
| Tests | JUnit 4, `kotlinx-coroutines-test`, `org.json`; AndroidX JUnit/Espresso and Room testing for instrumented migrations |

Full dependency versions, module layout, and build setup are in [docs/DEVELOPMENT.md](docs/DEVELOPMENT.md).

## Privacy & Offline Use

- The database is `fleetpulse.db` in the app's private storage; UI preferences and optional sync cursors are in DataStore. Android auto-backup is disabled (`android:allowBackup="false"`).
- No account is required; there is no analytics, advertising, crash-reporting SDK, or FleetPulse backend. Data leaves the app only when you export a JSON backup or CSV through Android's system file picker, when you opt into personal Firestore sync in a configured signed-in build, or when you choose an explicit external hand-off (Google sign-in when configured, GitHub, email, share sheet, clipboard, UPI app, or Buy Me a Coffee page).
- Optional Google sign-in uses Google/Firebase Authentication to show your account identity. FleetPulse never sees or stores your Google password and does not log authentication tokens. In a configured build, personal Firestore sync uploads only selected user records for the signed-in account when sync is enabled and after you resolve the initial local/cloud decision; guest mode never reads or writes Firestore.
- The manifest declares `INTERNET` for optional vehicle-reference updates (`raw.githubusercontent.com`), latest-stable-release metadata/update-manifest checks and explicit APK downloads (`api.github.com` / GitHub releases), optional Google sign-in, and optional personal Firestore sync when configured and chosen; `REQUEST_INSTALL_PACKAGES` is used only to hand a verified update APK to Android's system installer after you tap **Download & install**. The GitHub requests carry no account, identifier, token, or user data and are skipped offline; the app never downloads or installs an APK automatically or silently, and every local feature keeps working offline.
- Signing in, signing out, or deleting the optional account never deletes local vehicles, usage, maintenance, settings, or backups. Deleting the account removes its cloud documents before deleting the Firebase user; sign-out retains local rows in the device-level cache (other accounts' owned rows are hidden while signed in elsewhere). See [docs/CLOUD_SYNC.md](docs/CLOUD_SYNC.md) for conflict and cache behavior.
- Feedback reports are prepared locally, previewed exactly, consent-gated, and limited to app/device/environment details and redacted diagnostics you leave enabled. Diagnostics are capped at two rotated 64 KiB files locally, redacted, and never uploaded automatically.
- Payment/support actions are optional and handled by external apps; FleetPulse never verifies a payment or stores payment credentials.

See [PRIVACY.md](PRIVACY.md), [SUPPORT.md](SUPPORT.md), [docs/FIREBASE_SETUP.md](docs/FIREBASE_SETUP.md), and [docs/DATABASE_SCHEMA.md](docs/DATABASE_SCHEMA.md) for the full policy, support details, Firebase setup, and storage/backup format.

## Developer Documentation

| Document | What it covers |
|---|---|
| [docs/DEVELOPMENT.md](docs/DEVELOPMENT.md) | Architecture and module layout, toolchain/dependencies, setup, build and verification commands, coding conventions, backup/schema development workflow |
| [docs/VERIFICATION.md](docs/VERIFICATION.md) | Verification strategy and levels, JVM/instrumented test inventory, CI/release validation, feature checklist, device/manual requirements, limitations and deferred checks, screenshot and device procedures |
| [docs/CALCULATION_LOGIC.md](docs/CALCULATION_LOGIC.md) | Implemented formulas, assumptions, estimates, reference values, and insufficient-data rules |
| [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) · [docs/DATABASE_SCHEMA.md](docs/DATABASE_SCHEMA.md) | Layer/data-flow design and Room schema/backup mapping |
| [docs/FEATURE_REGISTRY.md](docs/FEATURE_REGISTRY.md) · [docs/CODEBASE_INDEX.md](docs/CODEBASE_INDEX.md) | Feature status with tests/limits and code-navigation index |
| [docs/FIREBASE_SETUP.md](docs/FIREBASE_SETUP.md) · [docs/CLOUD_SYNC.md](docs/CLOUD_SYNC.md) · [docs/SHARING.md](docs/SHARING.md) | Required Firebase Console setup/fingerprints/verification checklist, Release 2 cloud data model/mapping/conflicts/rules, and Release 3 sharing architecture/invitations/roles/audit/offline behavior |
| [docs/USER_GUIDE.md](docs/USER_GUIDE.md) · [CHANGELOG.md](CHANGELOG.md) | User-facing how-to and release notes |

## Contributing & License

Contributions are welcome; read [CONTRIBUTING.md](CONTRIBUTING.md) before opening a pull request. Run `./scripts/verify.sh` before submitting, use synthetic data in reports and tests, and report security issues privately as described in [SECURITY.md](SECURITY.md). AI coding agents must follow [AGENTS.md](AGENTS.md) and [docs/development/AGENT_WORKFLOW.md](docs/development/AGENT_WORKFLOW.md), including inspecting Git state and registering work in the ledger before editing.

FleetPulse is released under the [MIT License](LICENSE). Third-party dependencies keep their own licenses; see [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md). The legacy single-file prototype under `reference/` is historical source and is not part of the Android build.

FleetPulse is a personal record-keeping and estimation tool. Battery wear, efficiency, savings, and service reminders are estimates derived from the data you enter — not a substitute for the manufacturer's service schedule, a qualified mechanic's inspection, or professional financial advice.
