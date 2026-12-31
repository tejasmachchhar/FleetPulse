<div align="center">
  <img src="docs/assets/fleetpulse-logo.svg" width="104" height="104" alt="FleetPulse logo">
  <h1>FleetPulse — Smart Vehicle Management</h1>
  <p><strong>Offline-first Android tracking for EV and petrol vehicle usage, efficiency, maintenance and running costs.</strong></p>
  <p>
    <img alt="Android 8.0+" src="https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white">
    <img alt="Kotlin 2.0.21" src="https://img.shields.io/badge/Kotlin-2.0.21-7F52FF?logo=kotlin&logoColor=white">
    <img alt="Jetpack Compose Material 3" src="https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white">
    <img alt="License: MIT" src="https://img.shields.io/badge/License-MIT-yellow.svg">
  </p>
  <p>
    <a href="https://github.com/tejasmachchhar/FleetPulse/actions/workflows/android-ci.yml"><img alt="Android CI" src="https://github.com/tejasmachchhar/FleetPulse/actions/workflows/android-ci.yml/badge.svg?branch=main"></a>
    <a href="https://github.com/tejasmachchhar/FleetPulse/releases/latest"><img alt="Latest stable release" src="https://img.shields.io/github/v/release/tejasmachchhar/FleetPulse?label=stable"></a>
  </p>
  <p>
    <a href="https://github.com/tejasmachchhar/FleetPulse/releases/latest"><strong>Download latest APK</strong></a> ·
    <a href="#screenshots">Screenshots</a> ·
    <a href="docs/USER_GUIDE.md">User guide</a> ·
    <a href="docs/DEVELOPMENT.md#build-and-verify">Build from source</a>
  </p>
</div>

## What is FleetPulse?

FleetPulse is a native Kotlin/Jetpack Compose Android app that turns odometer readings,
charges and refills into traceable full-to-full efficiency, running costs, battery wear
and service reminders for **EVs** and **petrol/ICE vehicles** — cars, two-wheelers,
three-wheelers and more.

It is **local-first and works fully in guest mode**: no account, analytics, ads or
tracking SDK. Records stay in the app's private database and DataStore unless you export
them, opt into optional sync/sharing in a Firebase-configured build, or send a report
yourself.

- **Full-to-full, not guesswork** — partial fills roll into the next verified stretch.
- **EV and petrol kept honest** — km/kWh vs km/L, metered or voltage-estimated energy,
  dated tariffs.
- **Wear and maintenance covered** — per-km battery wear allowance and service reminders.
- **Your data stays yours** — offline backups, CSV exports, and optional sync/sharing
  only when you choose.

## Screenshots

Tap any screenshot to open the swipeable gallery (swipe left/right, use the arrows, or pick a thumbnail).

<table width="100%">
  <tr>
    <td align="center" width="25%">
      <a href="https://tejasmachchhar.github.io/FleetPulse/screenshots.html#01-dashboard"><img src="docs/screenshots/01-dashboard.png" width="100%" alt="FleetPulse Dashboard with filters, sample-data notice, compact vehicle cards and the What needs attention list"></a><br>
      <sub><strong>Dashboard</strong> — guided Home with attention list and fleet summary</sub>
    </td>
    <td align="center" width="25%">
      <a href="https://tejasmachchhar.github.io/FleetPulse/screenshots.html#03-usage-log"><img src="docs/screenshots/03-usage-log.png" width="100%" alt="Usage Log showing entries with full-to-full status, basis and mileage eligibility"></a><br>
      <sub><strong>Usage Log</strong> — entries with full-to-full status and basis</sub>
    </td>
    <td align="center" width="25%">
      <a href="https://tejasmachchhar.github.io/FleetPulse/screenshots.html#07-analysis"><img src="docs/screenshots/07-analysis.png" width="100%" alt="Analysis Costs tab with monthly running-cost chart and cost breakdown"></a><br>
      <sub><strong>Analysis</strong> — Costs tab with monthly running-cost chart</sub>
    </td>
    <td align="center" width="25%">
      <a href="https://tejasmachchhar.github.io/FleetPulse/screenshots.html#08-trip-estimate"><img src="docs/screenshots/08-trip-estimate.png" width="100%" alt="Trip estimate for a 25 km EV trip showing energy needed, cost and charge status"></a><br>
      <sub><strong>Trip estimate</strong> — 25 km planning estimate with named basis</sub>
    </td>
  </tr>
</table>

All screenshots are genuine captures from the running Android app on a POCO F5 (Android
17) using the synthetic `[SAMPLE]` demo dataset. All 16 were refreshed on 30 December
2026 from the 5.12.0 **debug build** (versionCode 25; the APK below is release-signed),
downscaled to 540 px with no retouching. Details:
[docs/VERIFICATION.md](docs/VERIFICATION.md#screenshots-and-capture-procedure).

<details>
<summary><strong>Open the remaining 12 screenshots</strong></summary>

<br>

**Fleet, logging and maintenance**

<table width="100%">
  <tr>
    <td align="center" width="25%">
      <a href="https://tejasmachchhar.github.io/FleetPulse/screenshots.html#02-vehicles"><img src="docs/screenshots/02-vehicles.png" width="100%" alt="Vehicles garage showing active sample vehicles and their summary cards"></a><br>
      <sub><strong>Garage</strong> — active vehicles and summary cards</sub>
    </td>
    <td align="center" width="25%">
      <a href="https://tejasmachchhar.github.io/FleetPulse/screenshots.html#04-usage-detail"><img src="docs/screenshots/04-usage-detail.png" width="100%" alt="Single usage entry detail showing calculated distance, energy, cost and status"></a><br>
      <sub><strong>Entry details</strong> — calculated values for one usage record</sub>
    </td>
    <td align="center" width="25%">
      <a href="https://tejasmachchhar.github.io/FleetPulse/screenshots.html#05-add-usage"><img src="docs/screenshots/05-add-usage.png" width="100%" alt="Add usage entry form for recording an odometer reading and charge or refill"></a><br>
      <sub><strong>Quick entry</strong> — odometer, charge or refill form</sub>
    </td>
    <td align="center" width="25%">
      <a href="https://tejasmachchhar.github.io/FleetPulse/screenshots.html#06-maintenance"><img src="docs/screenshots/06-maintenance.png" width="100%" alt="Maintenance screen showing service records and reminder states"></a><br>
      <sub><strong>Maintenance</strong> — service records and reminder states</sub>
    </td>
  </tr>
</table>

**Vehicle setup and configuration**

<table width="100%">
  <tr>
    <td align="center" width="25%">
      <a href="https://tejasmachchhar.github.io/FleetPulse/screenshots.html#09-vehicle-setup"><img src="docs/screenshots/09-vehicle-setup.png" width="100%" alt="Vehicle edit and setup form showing energy source, odometer and battery capacity and wear fields"></a><br>
      <sub><strong>Vehicle setup</strong> — editable vehicle details</sub>
    </td>
    <td align="center" width="25%">
      <a href="https://tejasmachchhar.github.io/FleetPulse/screenshots.html#10-calibration"><img src="docs/screenshots/10-calibration.png" width="100%" alt="Voltage calibration screen mapping battery voltage to state of charge"></a><br>
      <sub><strong>Calibration</strong> — voltage to battery percentage curve</sub>
    </td>
    <td align="center" width="25%">
      <a href="https://tejasmachchhar.github.io/FleetPulse/screenshots.html#11-settings"><img src="docs/screenshots/11-settings.png" width="100%" alt="Settings screen showing historical electricity and petrol tariffs with effective dates"></a><br>
      <sub><strong>Settings</strong> — dated energy tariffs</sub>
    </td>
    <td align="center" width="25%">
      <a href="https://tejasmachchhar.github.io/FleetPulse/screenshots.html#12-data-management"><img src="docs/screenshots/12-data-management.png" width="100%" alt="Data Management screen with JSON backup, CSV export and sample-data controls"></a><br>
      <sub><strong>Data management</strong> — backups, CSV exports and sample data</sub>
    </td>
  </tr>
</table>

**Support, updates and verification**

<table width="100%">
  <tr>
    <td align="center" width="25%">
      <a href="https://tejasmachchhar.github.io/FleetPulse/screenshots.html#13-feedback-hub"><img src="docs/screenshots/13-feedback-hub.png" width="100%" alt="Feedback and Support hub with reporting and support actions"></a><br>
      <sub><strong>Feedback &amp; support</strong> — reporting and assistance actions</sub>
    </td>
    <td align="center" width="25%">
      <a href="https://tejasmachchhar.github.io/FleetPulse/screenshots.html#14-bug-report"><img src="docs/screenshots/14-bug-report.png" width="100%" alt="Bug report form with optional diagnostics and report preview controls"></a><br>
      <sub><strong>Bug report</strong> — previewed, consent-gated diagnostics</sub>
    </td>
    <td align="center" width="25%">
      <a href="https://tejasmachchhar.github.io/FleetPulse/screenshots.html#15-about"><img src="docs/screenshots/15-about.png" width="100%" alt="About FleetPulse screen with update check result and 5.12.0 build details"></a><br>
      <sub><strong>About</strong> — update check and build details</sub>
    </td>
    <td align="center" width="25%">
      <a href="https://tejasmachchhar.github.io/FleetPulse/screenshots.html#16-verification"><img src="docs/screenshots/16-verification.png" width="100%" alt="Calculation Verification screen showing built-in reference suite results"></a><br>
      <sub><strong>Verification</strong> — built-in calculation reference suite</sub>
    </td>
  </tr>
</table>

</details>

## Download & first run

**Latest stable release: [v5.14.0](https://github.com/tejasmachchhar/FleetPulse/releases/tag/v5.14.0)**
— [Download `FleetPulse-5.14.0-release.apk`](https://github.com/tejasmachchhar/FleetPulse/releases/download/v5.14.0/FleetPulse-5.14.0-release.apk)
· [release notes and `SHA256SUMS`](https://github.com/tejasmachchhar/FleetPulse/releases/tag/v5.14.0)

- **Requires Android 8.0 (API 26) or newer.**
- Release-signed APK with Firebase for optional sign-in and sync; compare its SHA-256
  with `SHA256SUMS` before installing.
- `main` is the development line; official binaries come from version tags.
  [Build and verify](docs/DEVELOPMENT.md#build-and-verify).

### What's new in 5.14.0

- **History analytics:** a dedicated EV/petrol analytics screen with summary cards, a
  daily added-vs-consumed chart (consumed only from closed verified full-to-full
  intervals), a date-grouped session feed, and local filter/customization choices.
- **Honest by design:** incomplete or unsupported data stays labelled or omitted rather
  than fabricated; EV and petrol units are never mixed.
- **Backwards-compatible:** Room schema v14, backup v8 and sync payload schema 1 are
  unchanged from 5.13.0. See [CHANGELOG.md](CHANGELOG.md) ·
  [docs/VERIFICATION.md](docs/VERIFICATION.md).

### Three-step setup

1. **Install and open.** Download the APK above and open it on the phone; allow
   installation from your browser or file manager if asked. No account or FleetPulse
   server is required.
2. **Choose how to start.** On Welcome, tap **Get started** (or **Skip**), or **Explore
   with sample data** to load synthetic `[SAMPLE]` records, removable later from
   **More → Data Management**.
3. **Add a vehicle and log an entry.** Tap **+** and choose **EV charge**, **Fuel
   refill**, **Odometer / ride only** or **Maintenance record**; Android 13+ asks once
   for optional reminder notifications.

New here? Read the [User guide](docs/USER_GUIDE.md) or get help in
[SUPPORT.md](SUPPORT.md).

## Features

### Electric vehicles (EV)

- Log metered wall energy in **kWh** (*Measured*) or derive it from the
  voltage-to-state-of-charge curve (*Estimated*); efficiency is **km/kWh**.
- Track dated charging tariffs; later tariffs never rewrite older entries. Battery wear
  is a separate per-km allowance labelled Actual-vs-Rated.

### Petrol / ICE vehicles

- **Two-of-three refill calculator:** enter any two of litres, ₹/L or total ₹; the third
  is derived.
- Partial refills roll into the next full-to-full stretch. Efficiency is **km/L**, with
  dated petrol prices.

### Fleet insights and maintenance

- Compare running cost per km across vehicles, EV-vs-petrol savings and payback in days
  when distance data exists. History analytics (More → History analytics) breaks down
  refuelling/charging sessions, daily added-vs-consumed energy or fuel, and summaries for
  one vehicle at a time.
- Plan trips with energy, cost and charge headroom, reserve-adjusted range, estimated EV
  battery state of health and next charge/refuel forecasts when data is reliable.
- Missing data is never shown as zero: unavailable metrics name the missing inputs;
  per-entry **OK**/**CHECK**/**ERROR** states keep quality visible.
- Service history tracks date/odometer reminders (**Overdue**, **Due Soon**, **OK**,
  **Completed**, **Logged**), with optional notifications and a searchable vehicle
  catalogue.

### Backups, exports and data ownership

- JSON backups (v8) include every record, tariff, curve and setting; imports preview
  first and require confirmation. CSVs export usage and maintenance with calculated
  columns.
- Sample data is `[SAMPLE]`-marked and removable without touching your own records.

### Optional account, sync and sharing (off by default)

- **Guest mode is the default** — everything works without an account or network.
- **Optional Google sign-in** in a Firebase-configured build; **Continue without an
  account** is always available.
- **Personal cloud sync** keeps Room as the source of truth and asks before any upload,
  download or merge on first sign-in.
- **Vehicle sharing** shares one vehicle as **editor** or **viewer**, with expiring
  invitations, attribution and an audit trail.
- `app/google-services.json` is **not committed**; clones and CI stay guest-only.
  [Firebase setup](docs/FIREBASE_SETUP.md) · [Cloud sync](docs/CLOUD_SYNC.md) ·
  [Sharing](docs/SHARING.md).

## Common tasks

| I want to… | Where to go |
|---|---|
| Install FleetPulse | Download the [latest APK](#download--first-run) or choose a version from [Releases](https://github.com/tejasmachchhar/FleetPulse/releases). |
| Try it without real data | On Welcome tap **Explore with sample data**; remove later via **More → Data Management → Remove sample records**. |
| Add or edit a vehicle | **Garage → Add vehicle**; edit a vehicle via **Edit setup**. |
| Log a charge, refill or ride | Tap **+** on Home or Usage → **EV charge**, **Fuel refill**, **Odometer / ride only** or **Maintenance record**. |
| Back up or move phones | **More → Data Management → Export backup (JSON)**; restore via **Import / restore backup**. |
| Export a spreadsheet | **More → Data Management → Export usage CSV** or **Export maintenance CSV**. |
| Plan a trip | **More → Trip estimate**. |
| Check a calculation or update | **More → Calculation Verification** · **More → About FleetPulse → Check for updates**. |
| Report a problem | **More → Feedback & Support → Report a Bug** (previewed locally before sending). |

## How the numbers work

Full rule contract: [docs/CALCULATION_LOGIC.md](docs/CALCULATION_LOGIC.md).

| Result | How it is calculated |
|---|---|
| **Verified distance** | `end odometer − start odometer` across one full-to-full stretch; partial fills accumulate into the next. |
| **Efficiency** | `verified distance ÷ energy or fuel added` — **km/kWh** (EV) or **km/L** (petrol). |
| **EV wall energy** | Metered kWh is used directly (*Measured*); voltage mode converts state-of-charge change through the calibration curve and charger efficiency (*Estimated*). |
| **Battery wear** | `battery price ÷ min(cycle capacity, age capacity)` — a per-km allowance, separate from cash energy cost. |
| **Running cost** | `verified energy cost per km + battery wear per km`; period totals include all saved energy spend. Maintenance is separate, with an optional all-in per-km view. |

Reference values (`Demo EV 1`: 254.0 km, 5.43 kWh, 46.7 km/kWh, ₹477.75 period cost)
and missing-data rules are in
[Verification reference values](docs/CALCULATION_LOGIC.md#verification-reference-values).

## Privacy at a glance

- **Local by default.** Records live in private app storage and DataStore; auto-backup
  is off. No analytics, ads, crash-reporting SDK or FleetPulse backend.
- **Network only for specific jobs.** HTTPS requests go to this project's public GitHub
  repository for optional reference-data updates, release checks, and an APK download
  only after you tap **Download & install**. Optional sign-in, sync and sharing require
  a Firebase-configured build and your opt-in.
- **You control sharing.** Data leaves only through Android's file picker (JSON/CSV),
  explicit sign-in/sync/sharing choices, or an external hand-off you start. Feedback
  reports are previewed locally before sending.
- **Deleting the optional account** removes its cloud documents and Firebase user
  without deleting local data or backups.

Full policy: [PRIVACY.md](PRIVACY.md) · [SUPPORT.md](SUPPORT.md).

## Tech stack

| Layer | Choice |
|---|---|
| Language | Kotlin 2.0.21 |
| UI | Jetpack Compose, Material 3, Navigation Compose |
| Architecture | Single-activity Compose shell, `AndroidViewModel`, `StateFlow` |
| Persistence | Room 2.6.1 with KSP; DataStore Preferences 1.1.1 |
| Background work | WorkManager 2.10.0 (local reminders + optional sync recovery) |
| Optional account + sync | Firebase BoM 33.16.0 (Auth + Firestore), Credential Manager 1.5.0, Google Identity 1.1.1; plugin only with `app/google-services.json` |
| Build & SDK | Gradle 8.9, Android Gradle Plugin 8.7.3, JDK 17; `minSdk 26`, `compileSdk`/`targetSdk` 35 |

Full dependency versions, module layout and build setup:
[docs/DEVELOPMENT.md](docs/DEVELOPMENT.md).

## Build, contribute & docs

Requirements: JDK 17, Android SDK platform 35 and build-tools 35.0.0 (Gradle 8.9 through
the wrapper).

```bash
git clone https://github.com/tejasmachchhar/FleetPulse.git
cd FleetPulse
./scripts/verify.sh        # JVM tests, lint and debug build
./gradlew assembleDebug    # debug APK only
```

Platform notes and full commands:
[docs/DEVELOPMENT.md](docs/DEVELOPMENT.md#build-and-verify).

Contributions are welcome — read [CONTRIBUTING.md](CONTRIBUTING.md) and the
[Code of Conduct](CODE_OF_CONDUCT.md), use synthetic data in reports and tests, and
report security issues privately per [SECURITY.md](SECURITY.md). AI coding agents must
follow [AGENTS.md](AGENTS.md) and
[AGENT_WORKFLOW.md](docs/development/AGENT_WORKFLOW.md).

| Document | What it covers |
|---|---|
| [User guide](docs/USER_GUIDE.md) | Step-by-step use of every screen and setting |
| [Development](docs/DEVELOPMENT.md) | Architecture, module layout, build/verify commands, conventions |
| [Verification](docs/VERIFICATION.md) | Tests, CI/release validation, device checks, limitations, screenshots |
| [Calculation logic](docs/CALCULATION_LOGIC.md) | Formulas, assumptions, reference values, insufficient-data rules |
| [Architecture](docs/ARCHITECTURE.md) · [Database schema](docs/DATABASE_SCHEMA.md) | Layer/data-flow design and Room schema/backup mapping |
| [Feature registry](docs/FEATURE_REGISTRY.md) · [Codebase index](docs/CODEBASE_INDEX.md) | Feature status with tests/limits and code navigation |
| [Cloud sync](docs/CLOUD_SYNC.md) · [Sharing](docs/SHARING.md) · [Firebase setup](docs/FIREBASE_SETUP.md) | Optional account/sync model, sharing architecture and console setup |
| [Release history](docs/development/RELEASE_HISTORY.md) · [Changelog](CHANGELOG.md) · [Documentation map](docs/development/DOCUMENTATION_MAP.md) | Release evidence, release notes and the full docs index |

## License & disclaimer

FleetPulse is released under the [MIT License](LICENSE); third-party dependencies keep
their own licenses ([THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)). The legacy
`reference/` prototype is historical source and not part of the Android build.

FleetPulse is a personal record-keeping and estimation tool. Battery wear, efficiency,
savings and service reminders are estimates from your data — not a substitute for the
manufacturer's service schedule, a qualified mechanic's inspection, or financial advice.
