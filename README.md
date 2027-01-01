<p align="center">
  <a href="https://github.com/tejasmachchhar/FleetPulse/releases/latest"><img src="docs/readme/hero.svg" width="100%" alt="FleetPulse — every litre and kilowatt, accounted for"></a>
</p>

<p align="center">
  <b>Offline-first Android tracking for EV and petrol vehicle usage, efficiency, maintenance and running costs.</b><br>
  Free, open source, no account, no ads, no trackers.
</p>

<p align="center">
  <a href="https://github.com/tejasmachchhar/FleetPulse/releases/latest"><img src="docs/readme/download.svg" width="300" alt="Download the latest FleetPulse APK"></a>
  <a href="docs/USER_GUIDE.md"><img src="docs/readme/guide.svg" width="300" alt="Read the FleetPulse user guide"></a>
</p>

<p align="center">
  <a href="https://github.com/tejasmachchhar/FleetPulse/releases/latest"><img alt="Latest version" src="https://img.shields.io/github/v/release/tejasmachchhar/FleetPulse?style=flat-square&label=version&labelColor=0F172A&color=38BDF8"></a>
  <img alt="Android 8.0 or newer" src="https://img.shields.io/badge/Android-8.0%2B-38BDF8?style=flat-square&labelColor=0F172A&logo=android&logoColor=white">
  <img alt="Kotlin 2.0.21" src="https://img.shields.io/badge/Kotlin-2.0.21-7F52FF?style=flat-square&labelColor=0F172A&logo=kotlin&logoColor=white">
  <img alt="Jetpack Compose Material 3" src="https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?style=flat-square&labelColor=0F172A&logo=jetpackcompose&logoColor=white">
  <img alt="License: MIT" src="https://img.shields.io/badge/license-MIT-34D399?style=flat-square&labelColor=0F172A">
</p>
<p align="center">
  <a href="https://github.com/tejasmachchhar/FleetPulse/actions/workflows/android-ci.yml"><img alt="Android CI" src="https://img.shields.io/github/actions/workflow/status/tejasmachchhar/FleetPulse/android-ci.yml?branch=main&style=flat-square&label=Android%20CI&labelColor=0F172A"></a>
  <a href="https://github.com/tejasmachchhar/FleetPulse/releases/latest"><img alt="Latest stable release" src="https://img.shields.io/github/v/release/tejasmachchhar/FleetPulse?style=flat-square&label=stable&labelColor=0F172A&color=38BDF8"></a>
</p>

## About

Fuel and charging records rarely survive a spreadsheet. A full tank's numbers are split
across partial fills, EV charging mixes metered wall energy with voltage estimates, and
EV-vs-petrol savings get argued with rules of thumb instead of your own data. FleetPulse
keeps all of it in one private log that works with no account and no connection.

It is built for people who actually track mileage: cars, two-wheelers, three-wheelers and
more, EV or petrol, logged from the pump or the charger. Every calculated number is
traceable to its inputs, incomplete data is named instead of filled with zero, and nothing
leaves the phone unless you choose to export, sync or share it.

## What's inside

<p align="center">Tap a tile to jump to it.</p>

<p align="center">
  <a href="#log"><img src="docs/readme/log.svg" width="49%" alt="Log: full-to-full, no guesswork"></a>
  <a href="#ev"><img src="docs/readme/ev.svg" width="49%" alt="EV: km/kWh, measured or estimated"></a>
  <a href="#petrol"><img src="docs/readme/petrol.svg" width="49%" alt="Petrol: enter two, get the third"></a>
  <a href="#costs--ownership"><img src="docs/readme/costs.svg" width="49%" alt="Costs: what a kilometre costs"></a>
  <a href="#range--trips"><img src="docs/readme/range.svg" width="49%" alt="Range and trips: reserve aware"></a>
  <a href="#history-analytics"><img src="docs/readme/insights.svg" width="49%" alt="History: daily added vs consumed"></a>
  <a href="#maintenance"><img src="docs/readme/maintenance.svg" width="49%" alt="Maintenance: reminders that fit"></a>
  <a href="#private-by-default"><img src="docs/readme/private.svg" width="49%" alt="Private by default"></a>
</p>

### Log

Every fill, charge and ride starts as one entry. Partial fills roll into the next
full-to-full stretch, and each record keeps its data-quality state visible so one bad
entry cannot quietly skew a number.

<details>
<summary><b>What you can log</b></summary>

- **Quick Entry** for EV charge, fuel refill, odometer / ride only and maintenance records,
  with a live preview and ERROR entries blocked before saving.
- **Full-to-full verification:** partial fills accumulate into the next verified stretch;
  verified and provisional results stay clearly labelled.
- **Per-entry quality states:** OK / CHECK / ERROR, with explanations on flagged rows.
- **Usage Log** with filters, edit/delete and ride-only rows kept visible but excluded from
  efficiency, cost-per-km and comparisons.
- **Usage JSON import** (`fleetpulse.usage.v2`, legacy `v1` accepted) with copyable prompt,
  preview, duplicate and invalid-row reporting, and explicit fill-type validation.

</details>

### EV

Charging is tracked honestly: wall energy can be metered or derived from a per-vehicle
voltage-to-state-of-charge curve, and dated tariffs mean a later price change never
rewrites an older cost.

<details>
<summary><b>Measured, estimated and calibrated</b></summary>

- **Metered wall energy** in kWh (*Measured*) or energy derived from voltage through the
  vehicle's calibration curve and charger efficiency (*Estimated*); efficiency is **km/kWh**.
- **Calibration curve editor** with templates, paste import and per-vehicle clear; confirmed
  full-charge observations can suggest a 100% point update only after explicit confirmation,
  keeping lower points and history.
- **Dated electricity tariffs** with effective dates, coverage warnings and per-entry
  overrides.
- **Battery wear** as a separate per-km allowance (Actual-vs-Rated), and estimated battery
  health/SoH only from metered wide charges.
- **Battery replacements** start a new generation; earlier usage, curves and observations stay
  attached to their original generation and are never mixed (v5.15.0).
- **Reserve-to-reserve mileage** is tracked separately and never mixed with full-to-full
  efficiency.

</details>

### Petrol

Two of the three refill numbers are enough. Enter litres, ₹/L or the total and FleetPulse
derives the third, then waits for the next full tank before calling a stretch verified.

<details>
<summary><b>Refills without the guesswork</b></summary>

- **Two-of-three refill calculator:** enter any two of litres, ₹/L or total ₹; the third is
  derived.
- **Partial refills accumulate** into the next full-to-full stretch; efficiency is **km/L**
  with dated petrol prices.
- **Cost-per-km and period totals** use verified stretches and effective-dated prices.
- **Plausible-distance checks** use vehicle-specific tank size and rated efficiency, widening
  only for repeated partial fills.
- **Reserve-to-reserve mileage** remains a separate estimate, never blended with full-to-full.

</details>

### Costs & ownership

See what a kilometre really costs on your own data, compare EV with petrol, and keep
recorded spending separate from clearly labelled what-if estimates.

<details>
<summary><b>What is recorded vs. what is estimated</b></summary>

- **Running cost per km:** verified energy cost per km plus battery wear per km; period totals
  include all saved energy spend, while maintenance stays separate (with an optional all-in
  view).
- **EV-vs-petrol comparison and savings:** editable petrol assumptions compared against your
  recorded EV spend; estimated savings are labelled as estimates, not verified real-world
  results.
- **Ownership plans:** conventional purchase or BaaS/battery-subscription inputs (price,
  deposit, payments, replacement responsibility); break-even/actual-use payback is reported
  in days only when supported by logged distance.
- **Solar charging assumptions:** optional rooftop solar share, grid tariff and solar cost for
  estimates only; historical charging rows are never rewritten.
- **Analysis screen:** distance/usage, mileage, cost and energy tabs; EV and petrol series are
  never mixed, and missing inputs are named instead of shown as zero.

</details>

### Range & trips

Plan with the usable range you actually have. A configurable reserve stays aside, estimated
battery health is applied once, and every prediction names its basis.

<details>
<summary><b>Range, reserve and trip planning</b></summary>

- **Configurable reserve** (default 15%, valid 0–50%) drives shared total/remaining/reserved/
  usable range and the recommended charge/refill odometer.
- **Trip estimate:** enter distance and get energy, cost, charge left and reserve-adjusted
  status; the basis is named (verified → all-time → rated) and missing inputs are listed.
- **Next charge/refuel forecast** uses reliability gates on recency, span and volume; weak
  data gets a rough range instead of a date, and long gaps show no date at all.
- **Dashboard, Analysis and vehicle cards** share the same range calculations, so reserve is
  never subtracted twice.

</details>

### History analytics

A dedicated EV/petrol analytics screen for one active vehicle at a time: daily added vs
consumed energy, session feed and health over time, with units never mixed.

<details>
<summary><b>What the charts and feed show</b></summary>

- **Daily added-vs-consumed chart:** additions separate measured and estimated energy;
  consumption is allocated only across closed verified full-to-full intervals, and open
  intervals are reported as added-only.
- **Honest gaps:** no-data and incomplete points are marked explicitly and can be tapped for
  details; nothing is zero-filled or fabricated.
- **Summary cards and feed:** EV/ICE-specific cards omit unsupported metrics; the date-grouped
  feed separates additions from usage and never invents timestamps, duration, power,
  temperature or quality data.
- **Local filters:** last 10 days / 30 days / 6 months / all time, session-type toggles,
  visible metadata and battery-generation filter; preferences stay local and are not synced.

</details>

### Maintenance

Service reminders follow the vehicle's real odometer and date instead of optimistic calendar
guesses, with optional local notifications.

<details>
<summary><b>Schedules, states and reminders</b></summary>

- **States at a glance:** Overdue, Due Soon, OK, Completed and Logged; km reminders use the
  latest logged odometer.
- **Reference-driven schedules:** km/months/days/hours guidance from the bundled vehicle
  reference with per-vehicle overrides; a missing baseline stays honestly missing.
- **Reminders that respect you:** deduplicated local notifications, cancellation, and a Done
  action that opens an editable prefilled completion form (Save required).
- **Categories and history:** Oil Change plus custom categories, parts and notes; a
  low-efficiency hint appears only after three verified stretches and is framed as "inspect".
- **Vehicle catalogue:** 135 reference records across 42 manufacturers and 469 sources, with
  typo-tolerant search (e.g. `ritza` finds Ather Rizta) and model-first results.

</details>

### Private by default

Guest mode is the default: no account, analytics, ads or tracking SDKs. Records live in the
app's private database and DataStore, and automatic backup is off.

<details>
<summary><b>Your data and the optional cloud</b></summary>

- **Versioned JSON backups:** export every record, tariff, curve and setting; imports preview
  first and require confirmation, and older backup versions still import with legacy defaults.
- **CSV exports** for usage and maintenance with calculated columns.
- **Sample data** is `[SAMPLE]`-marked and removable without touching your own records.
- **Optional Google sign-in, personal cloud sync and vehicle sharing** exist only in a
  Firebase-configured build, are off by default, and guest mode / "Continue without an
  account" always works. Sharing supports editor/viewer roles, expiring invitations,
  attribution and an audit trail.
- **Network only for specific jobs:** optional reference-data refresh, release/update checks,
  and an APK download only after you tap it; optionally chosen sync and sharing.
- **Feedback and diagnostics** are previewed locally before sending; logs are redacted and
  never uploaded automatically.
- `app/google-services.json` is **not committed**; clones and CI stay guest-only.
  [Firebase setup](docs/FIREBASE_SETUP.md) · [Cloud sync](docs/CLOUD_SYNC.md) ·
  [Sharing](docs/SHARING.md).

</details>

## Screenshots

Tap any screenshot to open the swipeable gallery (swipe left/right, use the arrows, or pick a
thumbnail).

<table width="100%">
  <tr>
    <td align="center" width="50%">
      <a href="https://tejasmachchhar.github.io/FleetPulse/screenshots.html#01-dashboard"><img src="docs/screenshots/01-dashboard.png" width="100%" alt="FleetPulse Dashboard with filters, sample-data notice, compact vehicle cards and the What needs attention list"></a><br>
      <sub><strong>Dashboard</strong> — guided Home with attention list and fleet summary</sub>
    </td>
    <td align="center" width="50%">
      <a href="https://tejasmachchhar.github.io/FleetPulse/screenshots.html#03-usage-log"><img src="docs/screenshots/03-usage-log.png" width="100%" alt="Usage Log showing entries with full-to-full status, basis and mileage eligibility"></a><br>
      <sub><strong>Usage Log</strong> — entries with full-to-full status and basis</sub>
    </td>
  </tr>
  <tr>
    <td align="center" width="50%">
      <a href="https://tejasmachchhar.github.io/FleetPulse/screenshots.html#07-analysis"><img src="docs/screenshots/07-analysis.png" width="100%" alt="Analysis screen with monthly running-cost chart and cost breakdown"></a><br>
      <sub><strong>Analysis</strong> — costs, mileage and energy tabs</sub>
    </td>
    <td align="center" width="50%">
      <a href="https://tejasmachchhar.github.io/FleetPulse/screenshots.html#08-trip-estimate"><img src="docs/screenshots/08-trip-estimate.png" width="100%" alt="Trip estimate for a 25 km EV trip showing energy needed, cost and charge status"></a><br>
      <sub><strong>Trip estimate</strong> — 25 km planning estimate with named basis</sub>
    </td>
  </tr>
  <tr>
    <td align="center" width="50%">
      <a href="https://tejasmachchhar.github.io/FleetPulse/screenshots.html#06-maintenance"><img src="docs/screenshots/06-maintenance.png" width="100%" alt="Maintenance screen showing service records and reminder states"></a><br>
      <sub><strong>Maintenance</strong> — service records and reminder states</sub>
    </td>
    <td align="center" width="50%">
      <a href="https://tejasmachchhar.github.io/FleetPulse/screenshots.html#09-vehicle-setup"><img src="docs/screenshots/09-vehicle-setup.png" width="100%" alt="Vehicle edit and setup form showing energy source, odometer and battery capacity and wear fields"></a><br>
      <sub><strong>Vehicle setup</strong> — editable vehicle details</sub>
    </td>
  </tr>
</table>

All screenshots are genuine captures from the running Android app on a POCO F5 (Android
17) using the synthetic `[SAMPLE]` demo dataset. All 16 were refreshed on 30 December
2026 from the 5.12.0 **debug build** (versionCode 25; the APK below is release-signed),
downscaled to 540 px with no retouching. Details:
[docs/VERIFICATION.md](docs/VERIFICATION.md#screenshots-and-capture-procedure).

<details>
<summary><b>Open the remaining 10 screenshots</b></summary>

<br>

**Fleet, logging and maintenance**

<table width="100%">
  <tr>
    <td align="center" width="50%">
      <a href="https://tejasmachchhar.github.io/FleetPulse/screenshots.html#02-vehicles"><img src="docs/screenshots/02-vehicles.png" width="100%" alt="Vehicles garage showing active sample vehicles and their summary cards"></a><br>
      <sub><strong>Garage</strong> — active vehicles and summary cards</sub>
    </td>
    <td align="center" width="50%">
      <a href="https://tejasmachchhar.github.io/FleetPulse/screenshots.html#04-usage-detail"><img src="docs/screenshots/04-usage-detail.png" width="100%" alt="Single usage entry detail showing calculated distance, energy, cost and status"></a><br>
      <sub><strong>Entry details</strong> — calculated values for one usage record</sub>
    </td>
  </tr>
  <tr>
    <td align="center" width="50%">
      <a href="https://tejasmachchhar.github.io/FleetPulse/screenshots.html#05-add-usage"><img src="docs/screenshots/05-add-usage.png" width="100%" alt="Add usage entry form for recording an odometer reading and charge or refill"></a><br>
      <sub><strong>Quick entry</strong> — odometer, charge or refill form</sub>
    </td>
    <td align="center" width="50%">
      <a href="https://tejasmachchhar.github.io/FleetPulse/screenshots.html#10-calibration"><img src="docs/screenshots/10-calibration.png" width="100%" alt="Voltage calibration screen mapping battery voltage to state of charge"></a><br>
      <sub><strong>Calibration</strong> — voltage to battery percentage curve</sub>
    </td>
  </tr>
</table>

**Configuration, exports and support**

<table width="100%">
  <tr>
    <td align="center" width="50%">
      <a href="https://tejasmachchhar.github.io/FleetPulse/screenshots.html#11-settings"><img src="docs/screenshots/11-settings.png" width="100%" alt="Settings screen showing historical electricity and petrol tariffs with effective dates"></a><br>
      <sub><strong>Settings</strong> — dated energy tariffs</sub>
    </td>
    <td align="center" width="50%">
      <a href="https://tejasmachchhar.github.io/FleetPulse/screenshots.html#12-data-management"><img src="docs/screenshots/12-data-management.png" width="100%" alt="Data Management screen with JSON backup, CSV export and sample-data controls"></a><br>
      <sub><strong>Data management</strong> — backups, CSV exports and sample data</sub>
    </td>
  </tr>
  <tr>
    <td align="center" width="50%">
      <a href="https://tejasmachchhar.github.io/FleetPulse/screenshots.html#13-feedback-hub"><img src="docs/screenshots/13-feedback-hub.png" width="100%" alt="Feedback and Support hub with reporting and support actions"></a><br>
      <sub><strong>Feedback &amp; support</strong> — reporting and assistance actions</sub>
    </td>
    <td align="center" width="50%">
      <a href="https://tejasmachchhar.github.io/FleetPulse/screenshots.html#14-bug-report"><img src="docs/screenshots/14-bug-report.png" width="100%" alt="Bug report form with optional diagnostics and report preview controls"></a><br>
      <sub><strong>Bug report</strong> — previewed, consent-gated diagnostics</sub>
    </td>
  </tr>
</table>

**About and verification**

<table width="100%">
  <tr>
    <td align="center" width="50%">
      <a href="https://tejasmachchhar.github.io/FleetPulse/screenshots.html#15-about"><img src="docs/screenshots/15-about.png" width="100%" alt="About FleetPulse screen with update check result and build details"></a><br>
      <sub><strong>About</strong> — update check and build details</sub>
    </td>
    <td align="center" width="50%">
      <a href="https://tejasmachchhar.github.io/FleetPulse/screenshots.html#16-verification"><img src="docs/screenshots/16-verification.png" width="100%" alt="Calculation Verification screen showing built-in reference suite results"></a><br>
      <sub><strong>Verification</strong> — built-in calculation reference suite</sub>
    </td>
  </tr>
</table>

</details>

## Common tasks

| I want to… | Where to go |
|---|---|
| Install FleetPulse | Download the [latest APK](#get-it) or choose a version from [Releases](https://github.com/tejasmachchhar/FleetPulse/releases). |
| Try it without real data | On Welcome tap **Explore with sample data**; remove later via **More → Data Management → Remove sample records**. |
| Add or edit a vehicle | **Garage → Add vehicle**; edit a vehicle via **Edit setup**. |
| Log a charge, refill or ride | Tap **+** on Home or Usage → **EV charge**, **Fuel refill**, **Odometer / ride only** or **Maintenance record**. |
| Back up or move phones | **More → Data Management → Export backup (JSON)**; restore via **Import / restore backup**. |
| Export a spreadsheet | **More → Data Management → Export usage CSV** or **Export maintenance CSV**. |
| Plan a trip | **More → Trip estimate**. |
| Check history | **More → History analytics** (one vehicle at a time). |
| Check a calculation or update | **More → Calculation Verification** · **More → About FleetPulse → Check for updates**. |
| Report a problem | **More → Feedback & Support → Report a Bug** (previewed locally before sending). |

<details>
<summary><b>How the numbers work</b></summary>

<br>

Full rule contract: [docs/CALCULATION_LOGIC.md](docs/CALCULATION_LOGIC.md).

| Result | How it is calculated |
|---|---|
| **Verified distance** | `end odometer − start odometer` across one full-to-full stretch; partial fills accumulate into the next. |
| **Efficiency** | `verified distance ÷ energy or fuel added` — **km/kWh** (EV) or **km/L** (petrol). |
| **EV wall energy** | Metered kWh is used directly (*Measured*); voltage mode converts state-of-charge change through the calibration curve and charger efficiency (*Estimated*). |
| **Battery wear** | `battery price ÷ min(cycle capacity, age capacity)` — a per-km allowance, separate from cash energy cost. |
| **Running cost** | `verified energy cost per km + battery wear per km`; period totals include all saved energy spend. Maintenance is separate, with an optional all-in per-km view. |

Reference values (`Demo EV 1`: 254.0 km, 5.43 kWh, 46.7 km/kWh, ₹477.75 period cost) and
missing-data rules are in
[Verification reference values](docs/CALCULATION_LOGIC.md#verification-reference-values).

</details>

## Privacy at a glance

- **Local by default.** Records live in private app storage and DataStore; auto-backup is
  off. No analytics, ads, crash-reporting SDK or FleetPulse backend.
- **Network only for specific jobs.** HTTPS requests go to this project's public GitHub
  repository for optional reference-data updates, release checks, and an APK download only
  after you tap **Download & install**. Optional sign-in, sync and sharing require a
  Firebase-configured build and your opt-in.
- **You control sharing.** Data leaves only through Android's file picker (JSON/CSV),
  explicit sign-in/sync/sharing choices, or an external hand-off you start. Feedback reports
  are previewed locally before sending.
- **Deleting the optional account** removes its cloud documents and Firebase user without
  deleting local data or backups.

Full policy: [PRIVACY.md](PRIVACY.md) · [SUPPORT.md](SUPPORT.md).

<details>
<summary><b>Tech stack</b></summary>

<br>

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

</details>

## Get it

**Latest stable release: [v5.16.0](https://github.com/tejasmachchhar/FleetPulse/releases/tag/v5.16.0)**
— [Download `FleetPulse-5.16.0-release.apk`](https://github.com/tejasmachchhar/FleetPulse/releases/download/v5.16.0/FleetPulse-5.16.0-release.apk)
· [release notes and `SHA256SUMS`](https://github.com/tejasmachchhar/FleetPulse/releases/tag/v5.16.0)

- **Requires Android 8.0 (API 26) or newer.**
- Release-signed APK with Firebase for optional sign-in and sync; compare its SHA-256
  with `SHA256SUMS` before installing.
- `main` is the development line; official binaries come from version tags.

Check a download yourself:

```sh
sha256sum FleetPulse-5.16.0-release.apk
# compare with the matching line in SHA256SUMS from the release page
```

<details>
<summary><b>What's new in 5.16.0</b></summary>

<br>

- **Vehicle reference database Batch 5 (`1.4.0-batch5`):** four new source-verified records
  (Volkswagen Polo Highline Plus 1.0 TSI 6MT, Honda Amaze VX 1.2 i-VTEC 5MT 3rd Gen, Honda
  Hornet 2.0 OBD2B, Maruti Suzuki Ritz VXi 1.2 K12M), bringing the catalogue to **135
  records / 42 manufacturers / 469 sources**.
- **Catalogue search typo tolerance and model-first results:** `ritza` now finds Ather
  Rizta, and the vehicle wizard shows the model first with the variant as supporting detail.
- **Also since 5.14.0:** battery replacement generations and generation-aware history
  analytics (5.15.0; Room schema v15, backup v9). 5.16.0 itself adds no schema, backup,
  sync or rules changes. See [CHANGELOG.md](CHANGELOG.md) ·
  [docs/VERIFICATION.md](docs/VERIFICATION.md).

</details>

<details>
<summary><b>First run: three steps</b></summary>

<br>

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

</details>

<details>
<summary><b>Build it yourself</b></summary>

<br>

Requirements: JDK 17, Android SDK platform 35 and build-tools 35.0.0 (Gradle 8.9 through
the wrapper).

```bash
git clone https://github.com/tejasmachchhar/FleetPulse.git
cd FleetPulse
./scripts/verify.sh        # JVM tests, lint and debug build
./gradlew assembleDebug    # debug APK only
```

Platform notes and full commands:
[docs/DEVELOPMENT.md](docs/DEVELOPMENT.md#build-and-verify). Android CI is the primary
verification path; `verify.sh` is the local fallback.

</details>

## Take part

- **Bugs:** use the [bug report form](https://github.com/tejasmachchhar/FleetPulse/issues/new?template=bug_report.yml),
  or in the app go to **More → Feedback & Support → Report a Bug**. Use synthetic data in reports.
- **Ideas:** [suggest a feature](https://github.com/tejasmachchhar/FleetPulse/issues/new?template=feature_request.yml)
  or a [UI/UX improvement](https://github.com/tejasmachchhar/FleetPulse/issues/new?template=ui_ux_improvement.yml).
- **Contributing:** read [CONTRIBUTING.md](CONTRIBUTING.md) and the
  [Code of Conduct](CODE_OF_CONDUCT.md); AI coding agents must follow [AGENTS.md](AGENTS.md)
  and [AGENT_WORKFLOW.md](docs/development/AGENT_WORKFLOW.md).
- **Security problems:** report them privately per [SECURITY.md](SECURITY.md).
- **Help:** [SUPPORT.md](SUPPORT.md) · [User guide](docs/USER_GUIDE.md).

## Credits

Built with Kotlin, Jetpack Compose, Room, DataStore, WorkManager and optional Firebase
(Auth + Firestore). Third-party libraries keep their own licenses; see
[THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).

## Docs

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
