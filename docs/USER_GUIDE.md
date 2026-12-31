# User Guide

FleetPulse is an offline Android app for tracking daily vehicle use, full-to-full mileage, fuel and charging costs, maintenance, and running costs. It is designed for a small personal fleet of electric and petrol two-wheelers, though the fields are general enough for other vehicles.

All data stays on the phone unless you export a backup or CSV file, or choose optional personal cloud sync or vehicle sharing while signed in to a configured Firebase build. No account is required; guest mode is the default and always works offline. The app has no ads, analytics, or FleetPulse server. Network access is limited to optional checks for vehicle-reference data and new app releases, an explicit update APK download only when you tap **Download & install**, optional Google sign-in, personal Firestore sync when configured, signed in, and enabled, and shared-vehicle Firestore access when you share a vehicle or accept an invitation. Every feature works offline.

> **Version note (2026-12-31):** this guide tracks **FleetPulse v5.14.0** (Milestone 7), a backwards-compatible minor release adding **History analytics** (reachable from **More → History analytics** and the **Analysis** screen). Choose one active vehicle at a time; EV and petrol units are never mixed. The screen shows EV charging/energy or petrol refuelling/fuel summary cards adapted to that vehicle, a daily added-vs-consumed chart where consumption is allocated only from closed verified full-to-full intervals (open intervals and no-data days are labelled), and a chronological session feed grouped by date and separated into additions vs usage. A filter sheet offers Last 10 days / Last 30 days / Last 6 months / All time, session-type visibility, and visible metadata choices; these display preferences are saved on this device only and are not cloud-synced. No duration, charging power, peak temperature or charging quality is shown because the app does not record them. Room schema stays **v14**, backup stays **v8**, sync payload schema stays **1**, and `firestore.rules` is unchanged; no rules deployment was performed. Verified on the version-bumped tree with the `scripts/verify.sh` Gradle tasks (`:app:testDebugUnitTest :app:lintDebug :app:assembleDebug`, run individually with `--no-daemon --max-workers=1` and reduced heap for phone-hosted memory limits): **541 JVM tests in 53 files**, lint 0 errors / 29 warnings, debug APK 27,068,595 bytes with badging `5.14.0` / versionCode 27; Compose/device UI verification of the new analytics screen and local preference persistence remains pending. Historical publication evidence is in [VERIFICATION.md](VERIFICATION.md).
>
> **Previous release note (v5.13.0, 2026-12-31):** v5.13.0 added advanced cost calculations (Milestone 6): **Conventional EV** or **BaaS / battery subscription** ownership inputs, editable petrol-comparison assumptions, Dashboard/Analysis estimated ownership savings cards separated from recorded spend and labelled as estimates, and optional rooftop solar charging assumptions blended into charging cost estimates without rewriting recorded entries. It added additive Room schema **v14**, kept backup **v8** and sync schema 1 with optional fields, and validated the new fields locally in `firestore.rules` (**26/26** local emulator tests, not deployed). Connected `MigrationTest` **9/9 passed** (including v13→v14), and a targeted emulator UI pass covered the ownership/BaaS/petrol form, savings cards and solar validation/persistence.
>
> **Earlier releases (v5.12.0 and older):** v5.12.0 added configurable range and reserve recommendations and Room schema v13; v5.11.0 added UI/usability polish and manifest-driven in-app updates; v5.10.0 introduced actual-use payback in days; v5.9.0 added ageing-aware Full Charge observations and optional confirmed adaptive calibration; v5.8.0 added usage-import vehicle selection/provenance and display references; v5.7.x added optional Google sign-in, personal cloud sync, multi-user vehicle sharing and vehicle reference/service features. Optional Google sign-in, cloud sync, and vehicle sharing are active only in builds configured with `app/google-services.json`. That file is not committed to the repository, so fresh clones and Android CI builds remain guest-only; published v5.7.1+ release artifacts are built with Firebase configuration injected from the encrypted `FIREBASE_GOOGLE_SERVICES_JSON` GitHub Actions secret, while the historical v5.7.0 release was guest-only. Two-device live refresh, cross-app deep-link/share-sheet hand-off, runtime viewer role, configured account deletion, full multi-device personal-sync/conflict flows, real newer-release in-app download/installer flows, Milestone 3 UI device flows, and the full acceptance pass remain unverified. See [FIREBASE_SETUP.md](FIREBASE_SETUP.md), [CLOUD_SYNC.md](CLOUD_SYNC.md), [SHARING.md](SHARING.md), and [VERIFICATION.md](VERIFICATION.md) for release and verification status.

> **Unreleased — Milestone 8 battery replacement management:** **More → Battery replacements** records battery replacements and starts a new battery generation (Gen 2, Gen 3, …). Each replacement updates the active capacity/baseline and resets the active full-charge observation without changing older logs or calibration curves. Usage, calibration, health and History analytics are generation-aware; History analytics offers an **All generations** or single-generation filter stored locally (not synced). Legacy rows default to Gen 1. Working tree uses additive Room schema **v15** (`MIGRATION_14_15`), backup format **v9** (older backups still import with Gen 1 defaults), sync schema 1 optional generation/replacement payloads, and local-only rules validation (**26/26** local tests; **not deployed**). Verified locally with **551 JVM tests / 55 files**, lint 0 errors / 29 warnings, debug APK built; connected migration and device UI passes remain pending. Version remains **5.14.0** (no push/release/rules deployment).

## Install and first launch

### Install

1. Download the APK from the [latest stable release](https://github.com/tejasmachchhar/FleetPulse/releases/latest) ([v5.14.0 release page](https://github.com/tejasmachchhar/FleetPulse/releases/tag/v5.14.0)).
2. Open the APK on the phone.
3. Allow installation from the browser or file manager if Android asks.
4. Release assets are labelled **release** or **debug**. A debug/development APK is for testing and is not a production-signed build; compare the APK's SHA-256 with `SHA256SUMS` on the release page.

FleetPulse requires Android 8.0 (API 26) or newer.

### First-run onboarding

The first launch presents a four-page tutorial:

1. **Welcome** — tap **Get started** to begin with your own clean dataset, **Explore with sample data** to load synthetic records marked `[SAMPLE]`, or **Skip** to go straight in.
2. **Add your first vehicle** — tap **Add my first vehicle** (or **Continue** if already added); **Skip for now** advances without adding one.
3. **Log your first entry** — tap **Log my first entry** to open the entry form.
4. **You're ready** — tap **Done** to finish.

**Explore with sample data** loads seven synthetic demo vehicles (including `Demo EV 1`, `Demo EV 2`, and `Demo Petrol`) with usage, maintenance, calibration and tariff examples. Everything is marked `[SAMPLE]`; remove sample records later from **More → Data Management** without deleting genuine records. Upgraded installs that already contain vehicle/usage data are marked onboarded automatically.

### Setup shortcut

If you tap **Add my first vehicle** (or record usage) during onboarding, the tutorial minimizes into a floating **Setup** chip above the bottom navigation bar while you use the app. Tap the chip to resume the tutorial at its saved step, or tap its **×** button (**Dismiss setup shortcut**) to hide it; dismissal is remembered across restarts. Replaying onboarding from **More → Getting Started** or **Settings → Replay getting started** resets this preference and starts the tutorial again.

### Notification permission

On Android 13 and newer, the app asks for notification permission after onboarding. If you deny it, the notification preference is switched off. You can enable notifications later in Settings and grant the permission in Android's app settings.

## Navigation

The bottom bar contains:

- **Dashboard** — fleet overview and filters.
- **Vehicles** — add, edit, archive, and delete vehicles.
- **Usage Log** — all usage records with status filters.
- **Analysis** — mileage, cost, energy, and savings details.
- **Maintenance** — service records and reminders.
- **More** — Account (optional account + sync status), Feedback & Support, About FleetPulse, Calibration, Settings, Data Management, History analytics, User Guide, Calculation Verification, and Trip estimate.

The floating **+** button opens a compact quick-entry speed dial with four options: **EV charge**, **Fuel refill**, **Odometer / ride only**, and **Maintenance record**. The last-used available action is highlighted as **Last used** and placed at the bottom, nearest your thumb; unavailable EV or fuel options stay visible but disabled with the reason. With no active vehicle, the dial offers **Add a vehicle first** instead. Choose an option to open its form, or tap **+** again, tap outside, or press Back to close the dial without recording anything.

Detail screens hide the bottom bar. On the More sub-pages (Account, Analysis, Trip estimate, Data management, Settings, Calibration, User Guide, Calculation verification, Feedback & Support forms, About FleetPulse and Support FleetPulse), the Back arrow and page title stay pinned at the top while only the content scrolls. Use the back arrow to return.

## Optional account and cloud sync (Release 2)

FleetPulse works fully in **guest mode** and never requires an account or internet connection. **More → Account** opens the optional account screen, which always keeps **Continue without an account** available.

- **Unconfigured builds:** if the APK was built without `app/google-services.json` (fresh clones, Android CI artifacts, or the historical v5.7.0 public release), the Account screen says **Google sign-in not configured** and remains guest-only. Every local feature still works. Without configuration the app performs no Firestore reads or writes; published v5.7.1+ release APKs include the configuration via CI secret injection. Setup steps are in [FIREBASE_SETUP.md](FIREBASE_SETUP.md).
- **Sign in with Google (configured builds):** choose **Sign in with Google** and pick a Google account through Android's account chooser. FleetPulse uses only the Google provider; there is no email/password sign-in. Cancelling the chooser leaves you in guest mode. Missing Google account, offline/network failure, invalid or expired credentials, rate limits, and configuration errors show a clear message and leave local features usable.
- **Account identity:** when signed in, the screen shows your Google display name or email from Firebase Authentication. The session is restored from Firebase's local SDK storage after a restart; repeated sign-in taps reuse the existing session rather than opening duplicate prompts. FleetPulse's own code does not store tokens or log them.
- **Local-first saving:** every edit is saved to Room immediately, online or offline, and the app continues calculating locally. If you are signed in with sync enabled, the record is marked **Waiting to sync** until the network sync confirms it. A local save is never presented as already synced.
- **First sign-in decision:** nothing is uploaded automatically. If local records exist and the cloud is empty, you are offered **Upload local data**. If local is empty and the cloud has data, you can **Download from cloud**. If both have data, **Merge local and cloud (recommended)** keeps both sides, adopts exact duplicates, and avoids uploading a second copy. The screen shows the counts of real personal records (the device-wide `settings` singleton is not counted) and explains the choice; a guest-to-account merge never replaces a non-empty local database with an empty cloud.
- **What syncs:** personal vehicles, usage and charging/fuel records, maintenance entries, maintenance schedules, price history/tariffs, calibration points, reserve readings, and the shared settings row. Bundled vehicle reference data and sample demo records are never uploaded.
- **Sync status and controls:** the Account screen shows the signed-in account, whether sync is enabled, the last successful sync time, pending-change count, and a **Retry sync** / **Sync now** action when needed. States include Synced, Waiting to sync, Syncing, and Sync failed. Home stays uncluttered by sync status.
- **Background behaviour:** sync uses network-constrained WorkManager work and retries temporary failures with backoff; it recovers after app restarts and periodically while online. Foreground updates are observed only while the app is open. There is no polling and no unnecessary full download.
- **Conflicts and deletions:** edits to the same record on two devices are compared with server revisions and content hashes, not just device clocks. Structural records (vehicles, schedules, settings) merge non-overlapping fields and keep the cloud value on a same-field conflict; fuel/charging/maintenance/tariff/calibration/reserve records preserve the local conflicting version as a new record instead of silently discarding it. Deletions create tombstones so an old offline device cannot recreate a deleted record. Details: [CLOUD_SYNC.md](CLOUD_SYNC.md).
- **Local cache and account switching:** sign-out clears the Firebase session and local account link but **never deletes local vehicle data**, which remains available in guest mode. The device keeps one Room database; while a different account is signed in, rows owned by the previous account are hidden from screens, backups, and snapshots, and reappear when you switch back or use guest mode. Settings is one shared device-level row. This is visibility isolation, not per-account encryption; clearing app storage or uninstalling removes all local data.
- **Delete account:** asks for confirmation explaining cloud and local effects, then requires a fresh Google verification/reauthentication before deletion. All cloud documents under your account are deleted first, then the Firebase Authentication user is deleted, and local sync metadata is detached from that UID. Local FleetPulse data on this device and your Google Account itself are **not** deleted. If you cancel verification, nothing is deleted.
- **Backups:** JSON backup format v8 includes optional sync metadata so restore can preserve stable IDs and optional `sharedVehicleId`, tombstone dropped owned records for cloud deletion, and keep account ownership isolated. Sharing mirror tables are not exported: restoring shared rows shows them as read-only pending-verification vehicles, and the next sync verifies membership (active role or revoked/no-access). Older backups still import; see [DATABASE_SCHEMA.md](DATABASE_SCHEMA.md#backup-mapping).

## Multi-user vehicle sharing (Release 3)

With a configured, signed-in, sync-enabled build, you can share **one existing vehicle** with other Google accounts and track usage together.

- **Sharing a vehicle:** open **Vehicles**, choose **Share vehicle** on a vehicle card, review what becomes shared and what stays private, and confirm. The vehicle keeps its identity and existing history (fuel, charging, ride-only/odometer, maintenance, expenses, schedules, calibration, reserves) under one canonical cloud record. Your **price history/tariffs**, **settings**, other vehicles, and backups stay private. **Share vehicle** is unavailable when not configured/signed in/sync-enabled, and guest mode never touches Firestore.
- **Roles:** the **owner** has full control, invites/removes members, changes roles, edits vehicle configuration/schedules/calibration, can transfer ownership or stop sharing, and may edit/delete any shared record. An **editor** can add shared entries and edit/delete only entries they created. A **viewer** is read-only. The UI hides or disables actions your role does not allow, and the server enforces the same rules.
- **Inviting someone:** in **Manage sharing → Invite member**, choose **Editor** or **Viewer**, optionally enter the invitee's email, then **Create invitation link**. You get a single-use 7-day link (`fleetpulse://invite?...`) and a manual code; use **Copy link**, **Copy code**, or **Share…** (WhatsApp or any Android app). Email is optional and is only used to match acceptance; FleetPulse does not send email.
- **Joining a shared vehicle:** the invitee signs in with cloud sync enabled, opens the shared link (or **Vehicles → Join shared** and pastes the link/code), reviews the invitation, and taps **Accept invitation**. The token is consumed once; expired, revoked, already-used, duplicate-membership, or wrong-email invitations are rejected. New Google accounts can accept after signing in. Offline or signed-out users see a prompt that connectivity/sign-in is needed; invitations are only accepted online.
- **Shared logging and attribution:** shared fuel/charging/ride-only/odometer, maintenance, and expense entries save to Room immediately, online or offline, then sync to all active members. Simple labels such as **Added by Rahul** appear on shared rows (with safe fallback labels if a name is unavailable); raw UIDs and invitation tokens are never shown. Shared badges distinguish shared vehicles from private ones without cluttering Home.
- **Offline and revocation:** pending shared saves upload when connectivity returns. If the owner removes you, stops sharing, or you are revoked, server access ends immediately. Pending changes saved on your device remain locally marked **FAILED** for review/export with an explanation and are never uploaded under another account. Refresh the shared list from **Manage sharing → Refresh**; live updates also sync while the app is open.
- **Owner management:** remove a member or change editor↔viewer in **Manage sharing**; revoke pending invitations. **Make owner** asks for confirmation and atomically transfers ownership (the new owner gets full control and the outgoing owner becomes an editor). **Stop sharing this vehicle** asks for confirmation, disables sharing, removes members/invitations, and returns the owner's data to private personal sync.
- **Safeguards:** a shared, restored-unverified, or revoked vehicle cannot be deleted locally (verify access or stop sharing first); backup restore is blocked while an active, revoked, or restored-unverified shared vehicle exists on the device so shared history/metadata is not overwritten. Export is still available. Restoring a legacy v8 backup containing a shared vehicle keeps it visible read-only until cloud sync verifies access or marks it revoked with pending edits preserved.
- **Cost note:** each member's calculations use their own device's private tariffs/settings, so displayed costs for the same shared entries can differ unless members maintain matching local values. Shared changes/deletions are recorded in an append-only audit log; there is no audit viewer screen yet. See [SHARING.md](SHARING.md) for the full architecture, permission matrix, schema, and limitations.

## Vehicles

Open **Vehicles → Add vehicle**.

### Add a vehicle with AI research (recommended)

The **Recommended · Add with AI research** card on **Find** is the primary path. It works with any external web-enabled AI chat (for example ChatGPT, Google Gemini, Microsoft Copilot or Claude); a free tier is enough and FleetPulse never needs an API key, its own account, or a subscription. FleetPulse does not call an AI service or send anything automatically.

1. **Enter clues (all optional).** Type only what you know: a name, manufacturer, model, variant, generation, year, category, fuel/energy type, battery capacity, tank capacity, rated range or power. A name, manufacturer or model alone is enough to start.
2. **Copy the prompt.** Tap **Copy prompt** and paste it into the AI chat. The prompt is generated from FleetPulse's own import schema and asks the AI to research the exact vehicle, separate manufacturer-verified specs from estimates, cite sources and return strict JSON only.
3. **Bring back the JSON.** Paste the AI reply into the JSON field, or save the reply as a `.json` file and tap **Open .json file**. Tap **Validate JSON** if you pasted it. Validation happens locally on this phone; malformed JSON, wrong schema versions, unknown fields, placeholder strings such as `"unknown"`, wrong types, out-of-range values and unsupported fuel combinations are rejected with clear messages.
4. **Review and edit.** Every imported value is shown with a label: **Imported · Verified**, **Imported · Estimated**, **Edited by you**, or **Unknown**. Correct anything that needs changing; verification status, confidence, sources and ownership/EV planning fields are editable too.
5. **Save.** Tap **Save vehicle**. If a similar existing vehicle is found, FleetPulse names it and asks before adding; **Add anyway** creates a separate new vehicle. Existing vehicles and usage logs are never changed. Saving adds the vehicle with no usage history; log its first reading from the + button.

If you prefer to type everything yourself, tap **Enter manually instead** (or **Manual setup**). The full manual wizard opens at Details with your entered name, category, energy source, battery capacity and rated range prefilled; your AI clues and pasted JSON remain saved in the wizard so you can return to **Find → Add with AI research** without losing them. **Back to search** returns to Find without saving.

### Add from the catalogue

1. **Find** — search the whole reference database by brand, model, or variant, or browse by category. Categories with no records offer **Enter this vehicle manually** and **Choose another category**. Tapping a search result opens Details directly.
2. **Manufacturer** — search and pick a brand. Manufacturers are scoped to the chosen category, so a brand that builds several vehicle types (for example Mahindra) only offers the relevant one.
3. **Model** — search and pick a variant. Its record loads in the background.
4. **Details** — review the reference data, then fill in your own values.

A step strip above the form shows **Find → Brand → Model → Details**. Completed steps are ticked; tap any reachable step to go back and change it. A step stays disabled until the choices it needs exist (for example, Model needs a brand). Search fields stay pinned while you scroll long result lists, and Details keeps its section header visible as you move through the form. A compact summary under the header (`Category · Manufacturer · Model`) stays pinned so you can always see what the steps describe. Its selected-option chips are never truncated; when there are many or long configuration labels, scroll the row sideways to inspect them.

Changing the category after picking a manufacturer or model asks for confirmation first and names exactly what will be cleared. Nothing is discarded silently, and you can cancel and keep your selection.

### Add a vehicle manually

Use the manual card on **Find**, or **Enter this vehicle manually** from an empty manufacturer or model list. Manual entry skips straight to Details and asks you to choose the category and energy source yourself.

### Details

- **Reference data** is read-only and comes from the catalogue record.
- **Your values** holds the name, registration, purchase date, odometer or operating hours, and EV wear inputs.
- EV wear inputs (replacement rate, expected life, charge cycles, daily km) are required and prefilled with editable defaults. Rated range is prefilled from the record and stays optional for manual EVs.
- **Summary** at the end repeats every value that will be saved, including the electric-vehicle wear and payback inputs you set. Check it before saving; you can edit everything later.
- Validation messages appear above the buttons, and the form scrolls to them.
- Saving a catalogue vehicle records its reference id, database version, and raw record so later edits keep their provenance. Manual vehicles store no reference data.

### Editing an existing vehicle

**Vehicles → Edit** opens the editor with the fields below.

### Reference specifications

The vehicle card shows a compact line with the published tyre and oil grade when available. **Specs** opens the full read-only, scrollable sheet grouped into Tyres, Engine oil, Cooling & filters, Service schedule, and Warranty & handbook; the last card has extra bottom spacing so it clears the system navigation area. Each value comes from that vehicle's own linked record and shows the record's verification status and publisher. A section the record does not publish says "not published for this variant" instead of borrowing another variant's data. Values you changed away from the reference are listed under **Your values**.

### Relinking an updated reference record

**Vehicles → Reference** opens the relink workflow:

1. Search manufacturer, model or variant and tap **Compare** on a result.
2. Review what the new record changes. Matching or empty fields update automatically.
3. Fields you had changed away from the old reference are listed individually as **Your value** with **Keep mine** / **Use reference** choices. Keeping yours is the default. Fields the new record no longer publishes stay as you entered them.
4. **Apply relink** saves only after confirmation. **Cancel** keeps the current link.

Relinking never changes the vehicle ID, name, registration, odometer or any usage, maintenance, calibration or reserve history. Manual vehicles treat their existing populated fields as your values, so nothing is overwritten without a choice.

### Common fields

- **Name** — a short display name.
- **Vehicle ID** — a stable ID. A suggested value is filled in; changing it later can break references, so keep it simple. Vehicle cards, archived cards and usage rows show a short display reference such as `VEH-7F3A2C` derived from the vehicle's stable sync identity, so the same vehicle has the same reference for its owner and shared members. This is display-only; the stored Vehicle ID is not changed.
- **Type** — free text, such as `Electric Bike`.
- **Energy source** — `Electricity`, `Petrol`, `Diesel`, `CNG`, `LPG`, or `Hybrid`. This changes the entry form and the available calculations.
- **Registration** — optional. Do not put personal information in a public screenshot or issue.
- **Purchase date** and **initial odometer** — the reading when tracking began.
- **Colour** and **notes** — display and reference only.
- **Archived** — hides the vehicle from active workflows while preserving history.

### Electric vehicle fields

- **Battery capacity (kWh)** — usable capacity.
- **Battery rate (₹/kWh)** — replacement cost per kWh.
- **Battery life (years)** — expected service life.
- **Charge cycles** — expected full-charge cycles.
- **Rated km/charge** — fallback when no verified stretch exists.
- **Daily km plan** — used for the age-capacity limit.

Battery wear is an allowance based on these values; it is not a real replacement invoice.

### Payback planning (electric vehicles)

Two optional fields — **EV vehicle cost** (purchase price) and **Comparable petrol mileage (km/L)** — enable a payback estimate. The add-vehicle wizard shows a **Payback preview** for the values you enter:

- petrol running cost per km and EV running cost per km (EV cost includes electricity plus battery wear and states whether it uses your verified average or the rated figure);
- the actual daily average from your logged distance readings (with the logged distance and day span used);
- the EV vehicle cost, saving per km and per day, payback in days, and the distance to recover.

Battery wear is already included in the EV running cost, so battery cost is not added again to the EV vehicle cost. The estimate appears only when every input plus an effective electricity and petrol tariff and an actual daily average are present — FleetPulse names exactly what is missing instead of inventing numbers. If the comparable petrol vehicle does not cost more per kilometre, the screen says the EV vehicle cost is never recovered rather than showing a meaningless figure. Payback is shown in days only; there is no horizon input or year/month display. The vehicle's Dashboard card shows the same estimate once it is computable.

The actual daily average uses eligible logged distance on dated non-Ride-only records between the first and last dates; Ride-only records do not add distance or extend the span. It updates as you log readings. Older saved horizon values remain stored for compatibility but are no longer used or shown.

These are planning figures: the **Analysis** screen's EV-vs-petrol savings use your actual logged costs and can differ.

### Ownership, BaaS and petrol comparison (Milestone 6, v5.13.0)

The add-vehicle wizard and vehicle edit dialog add optional ownership/comparison fields. Leave a field blank to use the existing behaviour; FleetPulse labels anything it assumes instead of silently inventing a value.

- **Ownership model** — **Conventional EV** (default) or **BaaS / battery subscription**.
- **Vehicle purchase price** — for BaaS this is the vehicle-only price; **battery purchase price** is disclosed for reference but **excluded** from initial investment and payback when the battery is rented.
- **Initial battery deposit** — added to BaaS upfront cash outlay (no refund is assumed).
- **Subscription payment, frequency and duration** — monthly, quarterly, half-yearly or yearly. A blank duration assumes the full comparison period (labelled); a shorter duration charges only its active months.
- **Battery replacement responsibility** — owner, provider, or shared with an owner share (0–100%). Owner/shared replacement uses the existing battery-wear ₹/km model; provider replacement is ₹0. A missing responsibility or missing shared share is reported instead of guessed.
- **Petrol reference purchase price**, **ownership period (years)**, **EV electricity ₹/kWh**, **petrol ₹/L**, **comparable petrol km/L**, **annual maintenance** for EV/petrol, and **other EV annual running costs**. A blank ownership period uses a labelled 5-year default; blank maintenance/other costs are labelled as ₹0/excluded; blank electricity/petrol prices use the effective tariffs.
- **Payback preview** includes ownership-aware BaaS calculations; when no new assumptions are entered, conventional payback keeps the existing formula and result.
- **Estimated savings comparison** on Dashboard and Analysis compares purchase prices, charging/fuel, maintenance, battery replacement/subscription and other costs over the period. It shows estimated savings/loss, actual recorded EV operating expenses (kept separate from projections), estimated petrol alternative expenses, purchase-cost difference, recurring costs and the comparison period. It is an **estimate, not verified real-world savings**, and recalculates when assumptions change without editing history.
- Missing BaaS subscription inputs make the estimate visibly incomplete rather than using a guessed number.

### Petrol vehicle fields

- **Tank capacity (L)** — used for a plausibility check when a refill exceeds the tank.

### Vehicle actions

- **Edit** — change fields. A new usage entry is not required.
- **Archive** — preserve all history but hide the vehicle from active selection. Restore it later.
- **Specs** — open the reference specifications sheet.
- **Reference** — re-link the vehicle to an updated reference record with per-field conflict choices.
- **Delete** — permanently removes the vehicle and its usage, maintenance, and calibration records. The app refuses to delete the last vehicle. Confirm carefully.

An archived vehicle still appears in historical analysis if selected, but reminder notifications skip archived vehicles.

## Quick entry

Open the quick-entry speed dial with **+** on Dashboard or Usage Log, then choose EV charge, Fuel refill, Odometer / ride only, or Maintenance record. The form changes based on the vehicle's energy source and the selected shortcut.

The vehicle field opens with the vehicle you last saved an entry for. If there is none, it uses the vehicle selected in the Dashboard filter, and finally the first active vehicle. An explicit deep link or vehicle-card action always wins. A deleted or archived vehicle is never preselected.

When you type a unit price, an optional **Use as default energy rate for future entries** checkbox (on by default) appears. Leaving it checked writes that price as the tariff effective from the entry date: an existing row for the same energy source and date is corrected instead of duplicated, and an unchanged price does nothing. Costs before that date are never recalculated. Uncheck it for a one-off price.

### EV charge

Choose an EV and a fill type:

- **Full charge** — the battery is charged to 100%.
- **Partial charge** — the battery is charged to a level below 100%.
- **Ride only** — records distance with no charging energy.

Enter either:

- **Metered wall energy (kWh)** — the most accurate option; the app labels it `Measured`; or
- **Volts before** — for a full charge; the app interpolates the battery percentage from the calibration curve and uses 100% as the after value; or
- **Volts before and after** — for a partial charge.

In voltage mode, optional **Battery % before/after charge** fields appear for vehicles whose reference record identifies a battery-electric or plug-in powertrain. These are dashboard readings, not estimates: when entered they override the voltage-derived percentage for that side, and a large disagreement adds a CHECK note rather than blocking the entry. They must be between 0 and 100, and the after value cannot be lower than the before value. A full charge is 100%; entering a lower after value is an error. Leaving them blank keeps voltage-only behaviour.

For a **Full charge** in voltage mode, an optional **Volts after charge (full-charge observation)** field records the voltage seen when charging completed. It never lowers the entry's 100% state of charge and never updates calibration on its own. If that reading is below your current calibration's 100% reference, the form explains: “Your battery's full-charge voltage is lower than its current calibration reference. Since you've confirmed charging is complete, this entry can still be recorded as a Full Charge. You may update your battery calibration to improve future estimates.” You can still save the Full Charge, or tap **Review Battery Calibration**; there is no mandatory recalibration wizard. A voltage outside the curve range still adds the normal CHECK note.

If you use voltage mode, the EV needs calibration points unless you enter dashboard percentages for every required side. Without a curve and without percentages, the entry is an error and cannot be saved as a new entry.

### Petrol refill

Enter the quantity in litres and optionally the unit price or total amount. The app can derive the third value:

- quantity + unit price → amount
- amount + quantity → unit price
- amount + unit price → quantity

The derived field is labelled. The unit price is prefilled with the tariff effective on the chosen date. Edit or clear the field to override it for this entry only; a manually edited or cleared price is never overwritten by a later date or vehicle change. If no tariff is effective on the chosen date, the form says so and offers a shortcut to Settings; the entry can still be saved, but it will not add a cost. A missing tariff is never fabricated.

### Ride/odometer only

Records the odometer and distance without energy or fuel. Use it for a trip reading, a baseline, or a non-refuel event. The reading stays visible in history and counts in displayed total distance, but it is excluded from km/L, km/kWh, full-to-full mileage, running cost per km, break-even, and EV-vs-petrol savings. The odometer gap it represents is absorbed by the next normal reading, so a stretch that contains a Ride-only row still has the correct distance.

### Maintenance shortcut

Opens the maintenance form directly. You can also add a maintenance record from the Maintenance screen.

### Include this entry for mileage estimation

This checkbox is on by default. Turn it off when the energy/fuel quantity should not affect the full-to-full mileage denominator, for example:

- a partial charge whose kWh you do not trust;
- a free or undocumented top-up;
- an entry you want in history and expenses but not in the efficiency calculation.

Effects:

- The entry's energy/fuel is not added to the mileage denominator.
- The entry cannot open or close a full-to-full stretch.
- Its odometer distance is still real travel between readings and remains part of the stretch distance.
- Its cost remains in expenses and history.

### Validation

The form previews the entry before saving:

- **ERROR** — missing mandatory data, rollback, missing calibration, or impossible values. A new entry with an ERROR preview is blocked.
- **CHECK** — unusual but usable, such as a duplicate reading, a large gap, an out-of-range voltage, or implausible efficiency. The entry can be saved and remains flagged.
- **OK** — complete and within the configured bands.

Duplicate readings and duplicate same-date/type/odometer entries are rejected to prevent accidental double entry.

## Dashboard

The Dashboard shows fleet-level and per-vehicle information.

### Filters

- **Vehicle** — all vehicles or one vehicle.
- **Period** — all data, current month, last 30/90 days, current/previous financial year, or a custom range.

The period includes both endpoints. The `last_30`/`last_90` labels match the reference implementation even though both endpoints are inclusive.

### Home layout

Home is ordered so the next action is always obvious:

1. **Filters** — vehicle and period.
2. **Sample Mode notice** — compact, with **Remove**.
3. **Your vehicles** — up to three compact cards; **Show all** expands the
   rest. Each card shows period distance, running cost, the latest verified
   efficiency, an overdue/due-soon service badge, and **Log**/**Service**
   actions. Tapping a card opens the Garage scrolled to that vehicle.
4. **What needs attention** — only items that need a decision: overdue or
   due-soon service, a verified mileage shortfall, entries flagged for a check,
   missing tank/battery capacity, and a reliable next charge/refuel estimate.
   Each row has one action. A prediction without enough data is explained in
   Analysis instead of repeating a "not enough data" row per vehicle.
5. **Running summary** — distance, running cost per km, energy paid, estimated
   battery wear (marked as an allowance, not money paid), the most economical
   vehicle, EV-vs-petrol savings, and maintenance spend (kept separate from
   running cost).
6. **Mileage & efficiency** — verified full-to-full results first; provisional
   values are labelled. Fuel vehicles also show the reserve-to-reserve
   alternative; EVs show the EV-vs-petrol payback line with its explainer.
7. **Range recommendation** — each vehicle card summarizes estimated remaining
   range, the reserve held back and the reserve-adjusted usable range. The
   detailed range card shows full-battery/full-tank range, current remaining
   range, reserved range, recommended usable range, and the odometer at which
   to charge or refuel. Estimates come from the same verified efficiency,
   reliable measured battery health, dashboard/calibrated charge and recent
   usage as the rest of the app; rated or voltage-estimated fallbacks are
   labelled, and missing data shows an explanation instead of a fabricated
   recommendation.
8. **Detailed analytics** — links to the Analysis tabs and the full usage log.

Home draws no empty charts. If the selected period has no records, the summary
says so and offers **Show all time**.

### Analysis tabs

- **Distance & usage** — period distance, monthly average, distance by vehicle,
  monthly distance, fleet/vehicle monthly trend, and the expected next refuel or
  charge.
- **Mileage** — verified and provisional efficiency history.
- **Costs** — cost per km split into energy, battery wear and maintenance,
  monthly running cost, and the EV-vs-petrol comparison.
- **Energy & battery** — battery health (SoH), battery-wear estimation, measured
  vs estimated energy, the shared range/reserve recommendation card, and
  tariffs.

The dashboard links open Analysis on the matching tab. The More screen opens it
on **Mileage** by default.

### Insight cards

- **Battery health (EV)** — in **Analysis → Energy & battery**. An estimated SoH
  percentage with **Data confidence** (High / Medium / Low / Insufficient) and
  the **Last calibrated** date. It is calculated from metered wall kWh and
  dashboard Battery % over wide charges (at least 40 points). Narrow top-ups and
  voltage-only charges cannot measure capacity, so when the data is not good
  enough the card says **Not available** and explains what to log instead of
  showing a made-up percentage. **Range retention** is a separate calculated
  comparison with rated range; it is not battery health.
- **Payback explainer.** The info action beside the EV-vs-petrol payback line
  on Home opens a plain-language explanation: what the estimate means, which
  electricity, battery-wear and petrol costs are included, the actual logged
  daily average, the formula, the exact efficiency basis and tariffs used, and
  the assumptions. The numbers come from the same calculation as the summary.
- **Reserve-to-reserve (fuel vehicles).** On Home, record the odometer each time
  the vehicle reaches reserve with the **Record/Readings** action. Two readings
  and at least one eligible refill between them produce an **alternative
  estimate** in km/L, with the interval count, distance and fuel. It is kept
  separate from full-to-full mileage and never counted twice. With fewer
  readings, the card explains what is missing.
- **Mileage below rated.** When the last three verified full-to-full stretches
  average at least the configured shortfall (default 20%) below the rated
  figure, a row under **What needs attention** suggests checking tyre pressure,
  brakes, chain/drive, air filter and alignment. Rated mileage is an
  ideal-condition reference, so this is an inspection hint, not a claim that a
  service is required.
- **Expected next refuel or charge.** In **Analysis → Distance & usage** and,
  when reliable, as one row under **What needs attention**. EV and fuel vehicles
  use separate inputs. It shows a date only when usage is regular and the
  horizon is under 60 days; otherwise it shows a rough day range or explains why
  no date is available.

### Interpreting efficiency

The app distinguishes:

- **Verified** — completed full-to-full stretches.
- **Provisional** — non-error distance divided by eligible energy when no verified stretch exists.
- **Not enough data** — no usable denominator.

The label is always shown. A provisional result is not equivalent to a verified one.

## Usage Log

The Usage Log lists records by date.

- Filter by vehicle and status: all, OK, CHECK, ERROR.
- Each card shows the date, vehicle, fill type, odometer, distance, energy/fuel, cost, basis, status, and eligibility.
- **Edit** opens the same quick-entry form in edit mode.
- **Delete** asks for confirmation and removes the record.
- ERROR entries explain what must be fixed. They remain in history but are excluded from calculations.

### Import usage logs from JSON

The Usage Log screen has an **Import** action for adding entries in bulk without retyping them.

1. Open **Import** and select one or more existing vehicles in the searchable list. Copy the generated prompt into any AI chat. The prompt lists only the selected vehicles, describes the exact versioned schema, the allowed fill types for each selected vehicle, and which fields are optional. FleetPulse does not call an AI service and needs no API key.
2. Paste the assistant's JSON reply, or open a `.json` file with Android's document picker.
3. Press **Preview**. The app validates the whole document and shows every row as **Valid**, **Duplicate**, or **Invalid**, with the reason. Importing never creates vehicles.
4. Press **Import** to append only the valid rows.

Rules:

- New imports use the `fleetpulse.usage.v2` schema and version `2`, and every row must declare `fillTypeSource`. Legacy `fleetpulse.usage.v1` / version `1` documents remain readable; a preview notes their legacy provenance.
- In v2, `fillTypeSource` must be `"explicit"` only when the source record itself states the fill type. Missing provenance, `"unverified"`, or guessed/inferred values are rejected instead of imported.
- Rows for vehicles outside the selected set are rejected with a reason. Existing entries are never edited, merged, or deleted. Only new valid rows are appended, in one transaction.
- Duplicates are matched against history and against earlier rows in the same document by vehicle, date, fill type, and reading (or an explicit ID). Duplicates are skipped and reported; the first copy wins.
- Invalid rows are skipped with a clear reason. If every row is invalid, nothing is imported; there is no silent partial import.
- Unknown vehicles, disallowed fill types, dates other than `yyyy-MM-dd`, negative quantities, impossible battery percentages, Ride-only rows carrying energy/price, and battery values on non-electric vehicles are rejected.
- Imported rows use the current calculation engine and appear in history immediately. They can be edited or deleted like any other entry.

## Analysis

Analysis has three tabs: mileage, cost, and energy.

- Verified vs provisional detail and the basis used.
- EV km/kWh and petrol km/L trends are separate; the app does not mix units.
- Battery-wear breakdown and the cycle/age capacity limit.
- Running-cost split and maintenance cost.
- EV-vs-petrol savings when both sides have a valid cost basis; otherwise unavailable.
- Historical tariff list and the tariff in effect for each entry.

Savings use running cost (energy/fuel plus battery wear), not fuel price alone. A negative saving is possible and is shown honestly. Milestone 6 (v5.13.0) also shows the full estimated ownership savings comparison on the Costs tab, separating recorded actual EV spend from projected assumptions and labelling it as an estimate.

## History analytics (Milestone 7, v5.14.0)

Open **More → History analytics**, or tap **Refill & charging history analytics** on Analysis. Pick one active vehicle; switching the analytics vehicle does not change the dashboard filter.

- **Summary cards** adapt to the vehicle: EV shows charging sessions, usage/discharging sessions, energy added (measured vs estimated), energy consumed allocated from closed verified full-to-full intervals, estimated equivalent full cycles (added energy × charger efficiency ÷ battery capacity; partial charges count proportionally), charging spend/average paid price, and a battery health/wear section using the existing calibration and wear models. Petrol shows refuelling sessions, usage sessions, fuel volume added, fuel expenditure, average fuel efficiency (verified or provisional label), and allocated fuel consumed. Unsupported metrics are omitted.
- **Daily chart** compares added energy/fuel with consumed energy/fuel. Added is dated on the recorded day and split into measured vs estimated; consumed is an estimated allocation across days of closed verified full-to-full intervals by mileage distance, never the same-day added quantity. Open intervals after the last full reading are reported separately as added-only. Tap a day to inspect values, basis, no-data status, and incomplete entries. Incomplete (ERROR) entries stay visible in the feed but are excluded from totals.
- **Session history** is grouped by date and separated into charging/refuelling sessions and usage/discharging (ride-only) sessions. Cards show fill type, status, logged timestamp only when a plausible log-creation time exists (otherwise **Not recorded**), odometer with distance from the previous log, cost/price, EV added %, SoC before/after, battery capacity and segmented SoC bar, ICE volume/price/cost/efficiency, notes, and calculated warnings. Session duration, charging power, peak temperature and charging quality are not shown because FleetPulse does not record reliable start/end times or those fields; nothing is fabricated.
- **Filters & display** (top-right tune icon) offers the date range, addition/usage session toggles, and which optional card metadata to show. Choices persist locally in the app's DataStore preferences; they are not synced to the cloud and never rewrite stored records.

## Trip estimate

Open **More → Trip estimate** before a ride.

1. Pick the vehicle (a horizontally scrollable chip row appears when you have more than one; selected chips scroll into view and an arrow/cue shows when more vehicles are off to the side) and enter the trip distance.
2. For an electric vehicle, optionally enter the current pack voltage. The field is prefilled from your latest reading, so change it to the voltage right now.
3. Read the estimate: energy needed at the plug (and from the battery for an EV), estimated cost, the efficiency used and its basis, the charge before the trip, the energy left in the battery, the full-battery/full-tank range, the shared range/reserve card, and a status.

The efficiency basis is chosen in this order:

- **Electric:** the last verified full-to-full stretch, then the all-time charge average, then the rated range.
- **Petrol:** the last verified full-to-full refill, then the all-time average.

The status compares the trip's pack energy with the **reserve-adjusted usable energy**: **Enough charge for this trip**, **Charge needed before this trip**, or **Charge left not estimated** when no voltage or calibration curve exists. The trip source table shows the reserve percentage and the energy held back. Energy and cost come from the same verified data and date-effective tariff as the rest of the app; a reliable measured battery health estimate adjusts EV capacity once and is named in the assumptions.

If a required input is missing, the screen names it instead of showing a zero: a distance, a battery capacity, a rated range or verified charge (EV), or a verified full-to-full refill (petrol). Add the missing record and return.

The trip estimate is **planning only**. It excludes battery wear, maintenance, traffic, load, temperature and charging time; real consumption will differ.

## Maintenance

Open **Maintenance** or use the quick-entry shortcut.

Fields:

- date
- vehicle
- odometer
- category (includes a standalone **Oil Change** category; existing custom categories are kept)
- description
- amount
- parts / checklist (optional free text, prefilled from the reference record on a Done action)
- next due date (optional)
- next due km (optional)
- remarks

The filter chips are ordered **All · Pending · Overdue · Due Soon · Scheduled OK · Completed · Logged**; **All** is the leftmost chip.

### Automatic service schedule

The **Automatic service schedule** card lists each vehicle's derived next service:

- The interval comes from the vehicle's own reference record (km, miles converted to km, operating hours, or months), or from your saved override.
- The category defaults to **Oil Change** when the record interval mentions oil, otherwise **Routine service**; **Configure** lets you change the category, set km/days/months, or give a last-service date/odometer for a used vehicle.
- The next due point is calculated from the latest record in that category. If the reference publishes no interval, or there is no baseline record yet, the card says exactly what is missing instead of guessing.
- **Use the reference interval instead** removes your override without deleting any record.

An automatic reminder is suppressed when a manual pending reminder already covers the same vehicle and category.

### Reminder states

- **Overdue** — the due date or due km has passed.
- **Due Soon** — within the configured warning days or km.
- **OK** — has a pending reminder but is not near it.
- **Completed** — an older record in the same vehicle/category has been superseded by a newer record.
- **Logged** — no reminder is attached.

The latest record per vehicle/category owns the pending reminder. Logging a newer service record automatically retires the older reminder. This prevents duplicate notifications for repeated work.

Km-based reminders compare the next-due km with the latest odometer you actually logged. The app does not estimate the current odometer from the calendar.

### Notifications

The app schedules a daily local check through WorkManager. It notifies for Overdue and Due Soon reminders on active (non-archived) vehicles, including derived service schedules. A reminder is notified once per status/due-threshold signature and its notification is cancelled when it is resolved, so daily checks do not stack duplicates. Tapping a notification opens the Maintenance screen.

Each notification also has a **Done** action. It opens a prefilled, fully editable completion form: vehicle, category, today's date, current odometer, next due date/km from the interval, and parts text from published oil/filter data (amount stays empty). Opening the notification or Done never saves anything; the record is written only when you tap **Save**.

Notifications are local only. No data leaves the device. Android 13+ requires notification permission.

## Calibration

Calibration is only needed for EVs where you record voltage instead of metered kWh.

1. Open **More → Calibration**.
2. Choose an EV.
3. Add voltage/percentage points from the manufacturer's data or your own measurements.
4. Use the live voltage checker to see the interpolated percentage.

Rules:

- Points are sorted by voltage.
- Values between points are interpolated linearly.
- A voltage below the lowest point is clamped to the lowest percentage and flagged.
- A voltage above the highest point is clamped to the highest percentage and flagged.
- Duplicate voltages are errors.
- A flat or falling percentage curve is flagged.
- A missing curve makes a voltage-derived entry an error.

The demo curve is a typical example, not a measurement of your pack. Replace it with your own data.

### Battery Calibration Status and ageing-aware updates

The Calibration screen shows a **Battery Calibration Status** section for the selected EV: the original 100% calibration reference, the current configured 100% voltage, the latest confirmed full-charge voltage observation (with its date), whether an adjustment is suggested, and the last calibration update date/revision. An observed full-charge voltage is displayed as an observation, never as an automatically verified calibration change.

After at least **2** confirmed Full Charge entries (not samples) recorded since the last calibration change report a voltage below the configured 100% point and all within **0.3 V** of each other, the screen suggests a lower 100% voltage rounded down to 0.1 V. You must tap **Review & update 100% calibration** and confirm before anything changes. The confirmed update moves only the 100% point, leaves lower/middle calibration points untouched, and never rewrites historical usage entries or past calculations (the next eligible entries use the updated curve). If the suggestion conflicts with the existing curve (for example it would be at or below the next lower point, or the curve has duplicate/flat/falling points), the app explains the conflict and refuses the automatic replacement; recalibrate the curve manually instead. A single observation never updates calibration.

### Templates, import and clearing

- **Apply template** copies a standard 60V (16S NMC) or 48V (13S NMC) curve to the selected vehicle. A confirmation first states how many existing points will be replaced — the replacement happens in one transaction, so an interrupted apply cannot leave half a curve.
- **AI prompt** — enter the pack's nominal voltage (prefilled from the reference database when known; manual vehicles start blank) and tap **Copy prompt**. Paste the text into any external AI chatbot, then paste its JSON answer into Import. The prompt derives an approximate rest-voltage range from the voltage you entered and asks for plain JSON only; the app never trusts the answer, and the same cleaning rules apply. Check any generated curve against the manufacturer's specification.
- **Import** accepts pasted JSON (an array or one object per line) and replaces the selected vehicle's curve after confirmation. Percentages are clamped to 0–100, non-positive voltages and incomplete objects are dropped, duplicate voltages keep the last supplied value, and the result is reported as a toast. If nothing valid was found, the app says so instead of importing an empty curve.
- **Clear this vehicle's curve** deletes every point for the selected vehicle after confirmation. Only that vehicle is affected; other vehicles keep their curves.

## Settings

Settings contains:

- **Behaviour** — charger efficiency, max plausible km between readings, exclude implausible efficiency.
- **Plausible efficiency band** — EV min/max in km/kWh; petrol min/max in km/L.
- **Low-mileage maintenance hint** — how far below rated mileage (default 20%) raises the dashboard inspection card. It needs three verified stretches and never claims a service is required.
- **Range reserve** — percentage of estimated remaining range held back before a charge/refuel recommendation (default **15%**, valid **0–50%**). Reserved and usable range and the recommended odometer update everywhere from this single setting; the reserve is subtracted once and never applied twice.
- **Rooftop solar charging (Milestone 6, v5.13.0)** — optional switch asking whether home rooftop solar exists, whether charging is primarily solar, the solar share of home charging (0–100%), the applicable grid tariff, and an optional solar generation/opportunity cost (₹/kWh). Estimates split energy into grid and solar shares: **Estimated Charging Cost = Grid-Supplied Energy × Grid Tariff + Solar Energy × Solar Cost**. Consumed energy, maintenance and battery wear are preserved; a blank solar cost is shown as ₹0 **direct payment**, not zero economic cost; an all-solar setup with no grid and no solar cost cannot produce a conventional payback and says so. Changing solar assumptions never rewrites historical charging records or their costs.
- **Reminders** — warning days and warning km.
- **Chart start month** — the first month shown in charts.
- **Maintenance categories** — one category per line.
- **Appearance and notifications** — theme and local reminders. The theme can follow Android's light/dark setting and switch automatically when the system changes; status colours adapt to keep readable contrast. Long forms and confirmation dialogs scroll vertically with their action buttons kept visible. Long-press unfamiliar terms or help icons (such as SoH, reserve-to-reserve mileage, payback, kWh or a calibrate action) for a short explanation.
- **Tariffs** — historical ₹/kWh and ₹/L prices with effective dates. Rows are grouped by energy source, and the row applied today carries a **Default now** badge. If an active vehicle's energy source has no tariff effective today, the section names the source and vehicle so missing costs are easy to spot.

Changing a tariff does not rewrite old entry costs. An explicit unit price on an entry always wins over the tariff. Saving a vehicle whose energy source has no effective tariff also warns you, and the entry form shows the same warning next to the price field with a shortcut to Settings.

## Data management

Open **More → Data Management**.

### Export JSON backup

Backups contain your vehicles, usage, maintenance, tariffs, calibration, reserves, settings, and optional sync metadata. Export while signed in excludes rows hidden as belonging to another account. Treat backup files as personal data.

Choose a destination through Android's file picker. The suggested name is `fleetpulse-backup-yyyy-MM-dd-HH-mm.json`, stamped to the minute so repeated exports never overwrite each other. FleetPulse 5.14.0 writes format v8 (unchanged from 5.9.0/5.12.0/5.13.0 and earlier v8 writers including optional sync metadata with optional `sharedVehicleId`); v5.6.0 wrote v6. The backup contains vehicles, usage, maintenance (including `parts`), maintenance schedules, prices, calibration, reserve readings, and settings. `includeInMileage`, the optional `socBefore` / `socAfter` readings, calibration timestamps, reserve odometer readings, maintenance schedules/completion parts, the low-efficiency threshold, and the range reserve percentage (`reservePercent`, defaulting to 15% when an older backup omits it or stores an out-of-range value) are included. Optional vehicle ageing/calibration metadata (`lastObservedFullChargeVoltage`, `lastObservedFullChargeAt`, `calibrationRevision`, `calibrationUpdatedAt`, `originalFullChargeVoltage`) is exported with backups and defaults safely to null/0 when restoring older files. FleetPulse 5.14.0 also exports those optional vehicle ownership/subscription/petrol-comparison fields and settings solar fields; older or partial backups restore them as conventional ownership, null numeric assumptions and disabled solar. History analytics preferences are local-only and are not included in backups. Older backups (v1–v7) and legacy v4 web-state files still import; absent newer fields use safe defaults (empty reserve/schedule lists, null parts/timestamps, 20% threshold) while existing values are preserved. Backup restore is blocked while an active, revoked, or restored-unverified shared vehicle exists on the device (sync to verify restored access, stop sharing, or export instead).

Back up regularly. A local database can be lost if the phone is lost, reset, or the app is uninstalled.

### Import JSON backup

1. Choose a backup file.
2. Review the preview: vehicles, usage, maintenance, prices, calibration, and settings.
3. Confirm the restore.

Restore replaces the entire local dataset in one transaction: vehicles, usage, maintenance, prices, calibration, reserves, schedules, settings, and sync metadata that are not in the backup are removed, and dropped rows owned by an account become tombstones for cloud deletion. It is not a merge; a vehicle/private record kept on the device but absent from the backup disappears. If the write fails, the existing data remains. Restored shared vehicles from v8 backups keep their `sharedVehicleId` and appear read-only (`UNVERIFIED`) until cloud sync verifies the account's membership; if no access exists they become read-only revoked with pending changes preserved for review/export. Import accepts format v5 (and earlier native versions) and the legacy FleetPulse v4 raw state JSON. Old files without `includeInMileage` import as included. Old files without `socBefore` / `socAfter` import those fields as missing, not as zero. A field that is missing, null, or contains the leftover text `null` from an older restore — such as distance on an odometer-based vehicle — is restored as missing, not as `0` or the text `null`, so usage logs keep showing the real odometer and derived distance after a restore.

Importing a backup replaces current data. Export a fresh backup first if you are unsure.

### Export CSV

- **Usage CSV** — evaluated usage rows, including status, basis, eligibility, and computed metrics.
- **Maintenance CSV** — maintenance records and computed due states.

CSV files are for spreadsheets and review. They are not a restore source.

### Sample data

- **Load samples** adds the synthetic demo dataset without overwriting records with the same IDs.
- **Remove samples** deletes only rows flagged `isSample`. Genuine usage, maintenance, and calibration remain. Demo vehicles are removed only when no genuine record references them. Sample tariffs remain while genuine usage still depends on them, so historical costs do not change.

## Feedback and Support

Open **More → Feedback & Support**. The centre has five actions. Project links and build details are in **More → About FleetPulse**.

- **Report a Bug** — choose a category such as crash, incorrect calculation, missing data, UI, navigation, or performance; optionally add one sentence.
- **Suggest an Improvement** — choose a category and write a short suggestion. Problem and expected-behaviour fields are optional.
- **Send General Feedback** — a short note is enough.
- **Email Feedback & Support** — send a bug, improvement, or general note to the support address without a GitHub account.
- **Support FleetPulse** — optional UPI, Buy Me a Coffee, and GitHub Sponsors when configured.

### Paying with UPI (optional)

**Support FleetPulse → Pay using UPI** opens a chooser listing every installed UPI app that can handle the payment link. Each app is addressed directly by its resolved activity (no app is preselected or hardcoded), and when only one handler exists it opens without a chooser. The payment link carries no amount — you enter it in your UPI app.

If resolution finds nothing, FleetPulse still attempts the hand-off; only when Android reports no app at all does the screen say **No compatible UPI app found** and offer the QR code, the copyable UPI ID, and the share action. If opening fails for another reason, a short toast suggests those same alternatives.

FleetPulse never asks whether a payment succeeded and shows no thank-you confirmation on return: it cannot see your transaction. Check your UPI app for the status; no amount, credential, or transaction detail is stored or verified by FleetPulse.

### What the app fills in

The report can include:

- the screen name, such as `Dashboard` or `Usage entry · EV charge`;
- FleetPulse version and version code;
- Android version, device manufacturer and model;
- screen size, density, language, and timestamp;
- redacted recent diagnostics, exception type and stack frames for bug reports.

It never includes vehicle names or registrations, odometer readings, fuel/charging records, expenses, notes, database contents, location, files, or credentials. The screen context is only a label; the actual values on the screen are not read into the report.

### Preview and consent

1. Tap **Review report**.
2. Read the exact text in the preview.
3. If needed, cancel and turn off app version, device/environment, or recent diagnostics on the form.
4. Tick the consent checkbox.
5. Choose one destination:
   - **Open GitHub issue** — opens a prefilled issue page. GitHub may ask you to sign in. FleetPulse cannot press the submit button or confirm that an issue was posted.
   - **Share** — opens the Android share sheet with the report text.
   - **Copy** — copies the report to the clipboard.
   - **Email report** — opens your email app with the report as a draft. This is available on the GitHub preview and from the dedicated email flow.

Opening GitHub is not a submission. The app never says an issue was created just because a browser opened. Opening an email app does not send the email; you must press Send there.

Long reports are shortened locally so the prefilled GitHub link stays reliable. The preview shows the exact shortened text and a note that it was shortened; Share and Copy use the same text. Shorten the description or turn off recent diagnostics to keep more of the technical detail.

### Email feedback

Open **More → Feedback & Support → Email Feedback & Support**:

1. Choose **Report a Bug**, **Suggest an Improvement**, or **General Feedback**.
2. Fill only the fields that help explain the issue. Bug steps and expected/actual behaviour are optional.
3. Leave app version, Android/device details, and recent diagnostics on or turn them off.
4. Tap **Review email draft** and read the exact subject and body.
5. Tick the consent box, then tap **Open email app**. The recipient `tejasmachchhar2019@gmail.com`, subject, and body are prefilled; you can edit them before sending.
6. If no email app is installed, use **Copy email**, **Share draft**, or **Copy support address** instead.

FleetPulse cannot send email itself and cannot confirm delivery. The support address is shown on the screen and can be copied separately.

### Contextual report buttons

A small bug icon on Dashboard, Usage Log, Analysis, Maintenance, and Quick Entry opens the bug form with that screen already filled in. A failed backup import shows a **Report problem** action. These shortcuts do not add personal records to the report.

### Local diagnostics

FleetPulse keeps a small local diagnostics log for troubleshooting. It is stored in the app's private storage, capped at two rotated files of 64 KiB, and redacted before writing. It is read into a report only when **Recent diagnostics** is enabled. It is never uploaded automatically and there is no crash-reporting service.

## About and project links

Open **More → About FleetPulse** for the verified project destinations:

- GitHub repository;
- documentation and user guide;
- changelog and release notes;
- latest release and APK downloads;
- privacy information;
- support and privacy-safe reporting guide.

The screen also shows the current version, version code, build type, and package name. Feedback & Support stays focused on reporting and assistance instead of repeating the same link list.

**App updates** compares the installed app with the latest stable release published on this project's GitHub repository and reports one explicit state: up to date, update available, offline, service unavailable, or invalid metadata. The release's `update-manifest.json` supplies its version code, APK URL, size, SHA-256, release notes and optional `mandatory` flag; the manifest's `versionCode` is authoritative for deciding whether an update is newer (a mismatched or stale version code is never offered). Drafts and prereleases are never offered as stable updates. Startup/resume checks and the unique daily WorkManager check share a 24-hour throttle so routine opens do not repeat network requests; **Check again** always runs immediately, and failures stay silent until you open About or check manually. **View release page** always opens the validated GitHub release page.

When a newer compatible release exists, a compact update chip appears near the top of Home (and the same details appear under About). It shows the available and installed versions, a short release-notes preview, **Release notes & details**, and either **Download & install** or, for older releases published before update manifests existed, only **View release page**. A non-mandatory chip can be dismissed with its close button for that specific release; dismissal is remembered and a later release appears again. If the release policy marks a mandatory security update, the chip stays visible and is labelled **Required update**, but Android's confirmation still applies and the installed app keeps working offline.

Tapping **Download & install** downloads the APK over HTTPS into FleetPulse's private updates storage, showing a percentage, progress bar, and downloaded/total size. If the connection drops, the partial download is kept and retry resumes from where it stopped (a server that cannot resume restarts cleanly). Before handing the file to Android, FleetPulse checks its exact size, SHA-256, package name, manifest `versionCode`, minimum SDK, and that the APK is signed by the same certificate as the installed app. A mismatched or corrupted file is deleted and reported; the app never proceeds with an unverified file. On success it opens Android's system package installer automatically. If Android asks you to allow **Install unknown apps** for FleetPulse, tap **Open install settings**, enable it, and return to FleetPulse; the installer opens automatically (or tap **Open Android installer** / **Open installer again**). You must still confirm the installation on Android's own screen — FleetPulse never installs silently or bypasses Android's confirmation. After a successful install the app restarts updated; after cancelling, you can open the installer again from the chip or About.

**Enjoying FleetPulse?** offers **Star on GitHub** (opens the repository) and **Share app** (opens the Android share sheet with a short description and link). Both are one-way hand-offs; the app does not know whether you starred or shared.

## Calculation Verification

Open **More → Calculation Verification** and tap **Run verification**. The screen runs the same reference suite as the JVM tests:

- workbook parity values;
- full-to-full boundaries;
- partial refill/charge behaviour;
- eligibility;
- battery wear;
- historical tariffs;
- calibration interpolation and range checks;
- maintenance retirement;
- edge cases.

A failure means the engine does not match the expected reference values. Report it with a synthetic reproduction, not a real backup.

## Data safety and privacy

- No analytics or ads, and no account required. Optional Google sign-in and personal Firestore sync work only in configured builds with your consent. Optional anonymous network requests are limited to vehicle-reference data, app-release metadata/`update-manifest.json` checks, and an update APK download only after you tap **Download & install**. Guest mode never touches Firestore.
- Downloaded update APKs live only in the app's private updates folder and are deleted when obsolete or rejected during verification. `REQUEST_INSTALL_PACKAGES` only allows handing a verified file to Android's system installer; the system confirmation and unknown-apps permission still apply, and FleetPulse never installs silently.
- Signing in, signing out, or deleting the optional account never deletes local vehicles, usage, maintenance, settings, or backups. Sync uploads only when you are signed in with sync enabled and have resolved the initial decision; sign-out keeps local data, and deleting the account removes its cloud documents while keeping local data.
- Android auto-backup is disabled.
- The database and preferences are in the app's private storage.
- Backups and CSV files go only where you choose through the system file picker.
- Exported files are outside the app's protection once written. Store them securely.
- The feedback preview shows the exact report before any external action; optional diagnostics can be disabled and consent is required.
- The local diagnostics log is capped at two 64 KiB files and is read into a report only when you leave **Recent diagnostics** on.
- UPI and Buy Me a Coffee are optional. FleetPulse does not verify payments or store payment credentials.
- Email feedback opens your email app with a reviewed draft. FleetPulse does not send email silently or confirm delivery.
- The app does not encrypt the database with a user password; it relies on the Android app sandbox and device encryption.
- Deleting the app or clearing its storage deletes the local database. Export a backup first.

See [PRIVACY.md](../PRIVACY.md) for the full statement.

## Troubleshooting

### A new entry is blocked as ERROR

Check the message on the form. Common causes:

- missing odometer;
- an odometer lower than the previous reading;
- an EV voltage entry with no calibration curve;
- a partial voltage charge without Volts After;
- a full/partial charge with neither metered kWh nor voltage;
- a petrol refill with no quantity.

Fix the entry or edit the calibration.

### My efficiency is provisional

A verified result needs a completed full-to-full stretch with positive distance and eligible energy. Partial fills alone cannot produce one. Check that the opening and closing entries are full fills and that the eligibility checkbox is on.

### The total cost and the per-km cost do not match

They answer different questions. The per-km rate uses verified stretch costs; the period total includes every saved entry's energy/fuel cost, including a baseline or partial fill. See the “Why ₹477.75 is not ₹1.79 × 254” section in [CALCULATION_LOGIC.md](CALCULATION_LOGIC.md).

### A reminder is marked Completed

A newer record in the same vehicle/category supersedes the older reminder. This is intentional. Edit the newer record if its next-due values are wrong.

### I denied notification permission

Enable notifications in Settings, then grant the permission in Android's app settings. The daily worker skips notifications when the preference is off or permission is missing.

### An update will not download or the installer does not open

Check the message on the Home update chip or **More → About FleetPulse**. A network failure keeps any partial download so **Retry download** resumes from the saved part; an invalid size, checksum, package, version code, minimum SDK, or signing certificate fails verification and deletes the bad file. If Android blocks the hand-off, tap **Open install settings**, allow **Install unknown apps** for FleetPulse, and return — the installer opens automatically. FleetPulse can only open Android's package installer; you must confirm installation in the system screen. Releases published before update manifests existed offer only **View release page**.

### The app has no data after reinstalling

Uninstalling removes the local database. Android auto-backup is disabled, so restore from your own JSON backup.

### I need to move to a new phone

Choose one method:

- **Signed-in sync (configured builds):** sign in with the same Google account on both phones, resolve the initial sync decision, and let sync finish. Pending changes sync when online; check the Account screen's last successful sync and pending count.
- **Backup file:** export a JSON backup on the old phone, install FleetPulse on the new phone, complete/skip/replay onboarding, then import the backup and confirm.

### A screenshot contains my registration number

Do not publish it. Use the synthetic demo dataset or redact the image before sharing. The same applies to issue reports and logs.

## FAQ

**Does the app need internet?** No. Every feature works offline without a connection. The manifest declares the `INTERNET` permission for optional uses: anonymous vehicle-reference data updates, latest-stable-release metadata and `update-manifest.json` checks against this project's public GitHub repository, an update APK download only when you tap **Download & install**, optional Google sign-in when the build includes Firebase configuration, personal Firestore sync when you sign in and keep sync enabled, and shared-vehicle Firestore access when you share a vehicle or accept an invitation. The GitHub requests carry no vehicle, usage, account, or personal data; guest mode and offline use never touch Firestore. `REQUEST_INSTALL_PACKAGES` is used only to hand a verified APK to Android's system installer; FleetPulse never installs silently.

**Does it sync between phones?** In configured builds, Release 2 can sync your personal records through your signed-in Google account when you enable sync and resolve the first-sign-in decision. Without configuration or sign-in, guest mode stays local-only; export/import a JSON backup remains the account-free transfer method. Personal sync is private to one account; to collaborate, use Release 3 **Share vehicle** and invite editors/viewers (in a configured signed-in build). See [SHARING.md](SHARING.md).

**Can I track a car?** The fields are general, but the interface and defaults are tuned for two-wheelers. You can enter a car as a vehicle and use the same calculations.

**Does it read the vehicle's computer?** No OBD-II or GPS integration.

**Is battery wear money I spent?** No. It is an allowance per km based on your replacement cost and expected life. It is reported separately from energy spend.

**Are the demo values real?** No. Names, registration, and records are synthetic demo/reference values. Replace them with your own data.

**Can I use miles or gallons?** The current UI uses kilometres, litres, kWh, and ₹. Unit conversion is not implemented.

**Can I delete all sample data?** Yes, from Data Management. Genuine records are preserved.

## Universal vehicle categories

FleetPulse supports two-wheelers, three-wheelers, passenger vehicles, commercial vehicles, agricultural machinery, construction equipment, and other vehicle types. New categories are added through the Vehicle Reference Database; the app does not hardcode them.

Agricultural and construction vehicles are tracked in operating hours, while road vehicles use distance in km. Both are displayed on Dashboard, Usage Log, and the Quick Entry form as appropriate.
