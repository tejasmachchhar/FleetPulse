# Vehicle Configuration Import & AI-First Setup

**Schema contract:** `fleetpulse.vehicle_config.v1`, version `1`.
**Status:** implemented and JVM-verified (2026-12-21); see [FEATURE_REGISTRY.md](FEATURE_REGISTRY.md).
**Source of truth:** `app/src/main/java/com/fleetpulse/app/domain/VehicleConfigImport.kt`.
**UI:** `app/src/main/java/com/fleetpulse/app/ui/screens/AiVehicleSetupScreen.kt` and
`app/src/main/java/com/fleetpulse/app/ui/screens/VehicleSetupWizard.kt`.

FleetPulse provides an **AI-assisted vehicle addition** path as the primary entry on
the Add Vehicle **Find** step. The person supplies only the clues they know, copies a
prompt into an external web-enabled AI chat, then pastes or opens the reply as JSON.
FleetPulse validates the JSON locally, labels every imported value, lets the person
edit it, asks for confirmation when a likely duplicate exists, and saves only when
the person presses **Save vehicle**.

This feature adds **no network calls, no AI API, no FleetPulse account
requirement (guest mode works), no API keys, and no automatic external
transmission**. It is the same offline-first model as the usage-log import. The
prompt is generated from the parser's own schema metadata so the prompt cannot
promise fields the validator does not read.

## 1. User flow

1. **Find** now shows the **Recommended · Add with AI research** card above the
   catalogue search and category browser. The existing catalogue search, category
   cards, manufacturer/model steps and **Enter this vehicle manually** card remain
   available.
2. **Clues (all optional):** name/nickname, manufacturer, model, variant, generation,
   year, category, fuel/energy type, battery capacity, fuel tank capacity, rated range
   and power. At least one of name, manufacturer or model is enough for a focused
   prompt, and the prompt can still be copied with nothing entered.
3. **Copy prompt:** the prompt preview is rendered in a scrollable monospace card with a
   **Copy prompt** button. It recommends a general web-enabled assistant with a free
   tier (ChatGPT, Google Gemini, Microsoft Copilot or Claude) and states that no API
   key, subscription or FleetPulse login is involved.
4. **Bring back JSON:** paste the reply into the JSON field or use **Open .json file**
   (Android document picker). The file is read locally with a 200 KB / 200,000
   character limit. **Validate JSON** or an opened file is checked immediately.
5. **Review:** after a successful parse the review screen shows identity, the field
   groups **Battery, range & power**, **Engine & fuel system**, **Body & dimensions**
   and **Maintenance & service**, plus verification, sources and ownership fields.
   Every field is editable and carries a provenance label:
   - `Imported · Verified` — came from `vehicle.specs`;
   - `Imported · Estimated` — came from `vehicle.estimates`;
   - `Edited by you` — changed in the review screen;
   - `Unknown — not imported; leave empty to save as unknown` — empty.
6. **Save:** **Save vehicle** re-validates the edited draft. Electric vehicles require
   a battery capacity and the EV wear/planning inputs (defaults are prefilled and
   editable). The candidate is checked against the current fleet; a likely duplicate
   opens a confirmation dialog naming the matching vehicle and reasons. Only
   **Add anyway** or a clean check creates the vehicle through the existing
   `MainViewModel` / `FleetRepository` save path. Existing vehicles and usage logs are
   never edited or merged.
7. **Manual fallback:** **Enter manually instead** / **Manual setup** switches to the
   existing full wizard Details step, prefilled with the AI clues that map to it
   (nickname, valid category, valid energy source, battery capacity, rated range).
   The AI screen state is held by the wizard, so going back to **Find** and reopening
   AI research restores the entered clues and pasted JSON. **Back to search** returns to
   Find without saving; closing the wizard discards all unsaved state.

## 2. Prompt contract

`VehicleConfigImport.aiPrompt` is built from the same constants and `SpecField`
entries that drive parsing:

- schema id and version;
- category ids and names;
- allowed `propulsion`, `fuelType`, verification status and confidence values;
- the accepted propulsion/fuel combinations and the unsupported fleet types;
- every supported spec key with type, unit, range or options;
- the research rules: identify exact manufacturer/model/variant/generation/year, use
  JSON `null` for unknown values, never use placeholder strings, never mix variants or
  generations, place manufacturer-verified values in `specs` and estimates in
  `estimates`, never duplicate a key across both, cite real source URLs with publisher,
  title and source type, and return the bare JSON object without markdown fences or
  commentary.

Because the prompt derives from `SpecField`, `SCHEMA`, `VERSION`, `CATEGORY_NAMES`,
`PROPULSIONS`, `FUEL_TYPES`, `VERIFICATION_STATUSES` and `CONFIDENCES`, the JVM test
asserts that every parser field and allowed enum is present in the generated prompt.

## 3. JSON import schema

Top-level object keys are exactly `schema`, `version` and `vehicle`.

```json
{
  "schema": "fleetpulse.vehicle_config.v1",
  "version": 1,
  "vehicle": {
    "name": "My scooter",
    "category": "two_wheeler",
    "subcategory": "electric_scooter",
    "propulsion": "bev",
    "fuelType": "electric",
    "manufacturer": {
      "id": "ather",
      "name": "Ather Energy",
      "brand": "Ather"
    },
    "model": {
      "name": "450X",
      "variant": "Gen 3",
      "generation": "Gen 3",
      "year": 2024,
      "modelYears": [2023, 2024]
    },
    "specs": {
      "batteryCapacityKwh": 3.7,
      "ratedKmPerCharge": 150,
      "powerKw": 6.2,
      "seatingCapacity": 2,
      "serviceIntervalValue": 5000,
      "serviceIntervalUnit": "km"
    },
    "estimates": {
      "fuelEconomyKmL": 35
    },
    "verification": {
      "status": "officially_verified",
      "confidence": "high",
      "lastVerified": "2026-12-01",
      "notes": null
    },
    "sources": [
      {
        "publisher": "Ather Energy",
        "title": "450X specifications",
        "url": "https://www.atherenergy.com/450x/specs",
        "sourceType": "official_manufacturer",
        "coversFields": ["batteryCapacityKwh"]
      }
    ]
  }
}
```

### Required and optional keys

| Location | Key | Rule |
|---|---|---|
| root | `schema` | Required string, exactly `fleetpulse.vehicle_config.v1` |
| root | `version` | Required integer, exactly `1` |
| root | `vehicle` | Required object |
| `vehicle` | `name` | Required non-blank string, ≤ 120 chars |
| `vehicle` | `category` | Required one of the category ids below |
| `vehicle` | `subcategory` | Optional lower-case `[a-z0-9_]`, ≤ 64 chars, or `null` |
| `vehicle` | `propulsion` | Required enum (`PROPULSIONS`) |
| `vehicle` | `fuelType` | Required enum (`FUEL_TYPES`) |
| `vehicle.manufacturer` | `id` | Optional `[a-z0-9_]`, ≤ 64 chars, or `null` |
| `vehicle.manufacturer` | `name` | Required non-blank string, ≤ 120 chars |
| `vehicle.manufacturer` | `brand` | Optional string ≤ 80 chars, or `null` |
| `vehicle.model` | `name` | Required non-blank string, ≤ 120 chars |
| `vehicle.model` | `variant`, `generation` | Optional strings ≤ 120 chars, or `null` |
| `vehicle.model` | `year` | Optional integer 1950–2035, or `null` |
| `vehicle.model` | `modelYears` | Optional array of up to 50 unique integers 1950–2035; if `year` is present it must be included |
| `vehicle` | `specs` | Optional object of verified fields (or `null`) |
| `vehicle` | `estimates` | Optional object of estimated fields (or `null`) |
| `vehicle.verification` | `status`, `confidence` | Required enums |
| `vehicle.verification` | `lastVerified` | Optional real calendar date `yyyy-MM-dd` |
| `vehicle.verification` | `notes` | Optional string ≤ 1000 chars |
| `vehicle.sources` | array items | Optional; max 20 sources. Each requires `publisher` (≤ 160), `title` (≤ 240), `url` (http/https, ≤ 500), `sourceType` (`[a-z0-9_]`, ≤ 48); `coversFields` is an optional array of ≤ 60 non-blank strings |

Unknown keys anywhere are rejected, including inside `specs`, `estimates`,
`verification`, `sources[]` items and nested objects. All strings are trimmed of
surrounding whitespace; typed values are not coerced from other JSON types.

### Supported spec fields (`specs` and `estimates`)

Fields are nullable/omittable: omit a key or use JSON `null` for unknown. Empty
strings and placeholder strings (`"unknown"`, `"N/A"`, `"none"`, `"null"`, `"TBD"`,
`"-"`, `"?"`, etc.) are rejected in text/URL fields.

| JSON key | Type | Unit | Range / limit |
|---|---|---|---|
| `batteryCapacityKwh` | number | kWh | > 0, ≤ 2000 |
| `batteryUsableKwh` | number | kWh | > 0, ≤ 2000, ≤ `batteryCapacityKwh` when both present |
| `batteryVoltageV` | number | V | > 0, ≤ 2000 |
| `batteryCapacityAh` | number | Ah | > 0, ≤ 5000 |
| `ratedKmPerCharge` | number | km | > 0, ≤ 2000 |
| `fuelEconomyKmL` | number | km/L | > 0, ≤ 500 |
| `powerKw` | number | kW | > 0, ≤ 5000 |
| `fuelTankLiters` | number | L | > 0, ≤ 2000 |
| `engineDisplacementCc` | number | cc | > 0, ≤ 30000 |
| `torqueNm` | number | Nm | > 0, ≤ 100000 |
| `engineOilGrade` | string | — | ≤ 120 chars |
| `seatingCapacity` | integer | seats | > 0, ≤ 200 |
| `cargoCapacityLiters` | number | L | > 0, ≤ 100000 |
| `wheelCount` | integer | wheels | > 0, ≤ 50 |
| `axleConfiguration` | string | — | ≤ 80 chars |
| `serviceIntervalValue` | number | — | > 0, ≤ 100000; required with `serviceIntervalUnit` |
| `serviceIntervalUnit` | enum | — | `km`, `hours`, `miles`; required with `serviceIntervalValue` |
| `serviceIntervalMonths` | integer | months | > 0, ≤ 120 |
| `serviceScheduleSummary` | string | — | ≤ 400 chars |
| `engineOilCapacityLiters` | number | L | > 0, ≤ 100 |
| `tireSizeFront` | string | — | ≤ 120 chars |
| `tireSizeRear` | string | — | ≤ 120 chars |
| `tirePressureFrontPsi` | number | psi | > 0, ≤ 300 |
| `tirePressureRearPsi` | number | psi | > 0, ≤ 300 |
| `coolantSpec` | string | — | ≤ 200 chars |
| `warranty` | string | — | ≤ 400 chars |
| `handbookUrl` | string URL | — | http/https URL ≤ 500 chars |

A key may appear in only one of `specs` or `estimates`; having the same key in both
fails validation. `specs` holds manufacturer/regulator-verified values; `estimates`
holds estimates or unverified values.

### Enumerations and compatibility

- **Categories:** `two_wheeler`, `three_wheeler`, `passenger_vehicle`,
  `commercial_vehicle`, `agricultural`, `construction`, `public_transport`, `other`.
  Tracking basis matches the bundled taxonomy (`distance_km` for two/three/passenger/
  commercial/public transport, `operating_hours` for agricultural/construction, `both`
  for other).
- **Propulsion:** `ice`, `bev`, `mild_hybrid`, `strong_hybrid`, `phev`, `fcev`,
  `non_motorized`.
- **Fuel type:** `petrol`, `diesel`, `cng`, `cng_petrol_bi_fuel`, `lpg`,
  `lpg_petrol_bi_fuel`, `electric`, `flex_fuel`, `hydrogen`, `none`.
- **Verification status:** `officially_verified`, `cross_verified`, `secondary_source`,
  `partially_verified`, `estimated`, `unverified`.
- **Confidence:** `high`, `medium`, `low`.

FleetPulse supports the energy sources `Electricity`, `Petrol`, `Diesel`, `CNG`, `LPG`
and `Hybrid`; the parser maps the reference-style pair as follows:

| Propulsion + fuelType | FleetPulse energy source |
|---|---|
| `bev` + `electric` | `Electricity` |
| `ice` + `petrol` | `Petrol` |
| `ice` + `diesel` | `Diesel` |
| `ice` + `cng` / `cng_petrol_bi_fuel` | `CNG` |
| `ice` + `lpg` / `lpg_petrol_bi_fuel` | `LPG` |
| `mild_hybrid`, `strong_hybrid`, `phev` + any liquid fuel (`petrol`, `diesel`, `cng`, `cng_petrol_bi_fuel`, `lpg`, `lpg_petrol_bi_fuel`) | `Hybrid` |

`fcev`/`hydrogen`, `flex_fuel`, `non_motorized` and `none` combinations are rejected
with an explicit unsupported-combination message. Other mismatched pairs (such as
`bev` + `petrol`) are rejected as invalid.

### Verification and source rules

- Any verified status (`officially_verified`, `cross_verified`, `secondary_source`,
  `partially_verified`) requires at least one entry in `sources`.
- `officially_verified` additionally requires a source whose `sourceType` starts with
  `official_` or equals `government_certification`.
- When `verification.status` is `estimated` or `unverified`, `specs` must be empty;
  values belong in `estimates`.
- `lastVerified` must parse as a real ISO date (`2026-02-30` is rejected).
- Source URLs must be valid `http`/`https` URLs with a host; other schemes such as
  `javascript:` or `ftp:` are rejected.
- On the review screen, editing a value labels it **Edited by you**; status and source
  requirements are checked again before saving.

### Strict parsing and error reporting

Parsing is local and untrusted-input safe:

- JSON must be a single object; markdown fences, commentary, trailing values and
  non-object roots are rejected.
- Wrong `schema` or unsupported `version` fails immediately with a clear message.
- Unknown keys are listed with their path (for example
  `Unsupported field "vehicle.specs.madeUpSpec".`).
- Type mismatches are not coerced (`"3.7"` is not accepted for a numeric field; a
  string is not accepted for an integer; `true` is not a number).
- All detected problems are collected and returned as newline-separated, path-qualified
  messages such as `vehicle.model.year must be an integer.` No partial save occurs.
- Pasted or picked JSON is kept only in memory and is treated as untrusted until
  validation succeeds and the person explicitly saves.

## 4. Mapping to FleetPulse storage

Saving converts the validated draft into the existing `Vehicle` entity and a canonical
`referenceRawJson` record shaped like the bundled reference schema `1.0.0`:

- `id` from the existing `MainViewModel.nextVehicleId()`;
- `name` from the reviewed name; `type` from the category display name;
  `category`, `subcategory`, `trackingBasis` from the taxonomy mapping;
- `energySource` from the compatibility table;
- `referenceRecordId` generated as `local_<brand-or-manufacturer>_<model>_<variant>_<year>`
  (slugged, ≤ 120 chars); `referenceDatabaseVersion` is `local-import-v1`;
- `referenceRawJson` contains `manufacturer`, `model`, `classification`, `powertrain`,
  `energy_storage`, `dimensions`, `efficiency.metrics`, `maintenance`, `sources`,
  `verification` and empty `aliases`/`discrepancies`, using snake_case reference keys
  so existing `ReferenceSpecs`, `ServiceSchedule` and `VehicleSpecs` consumers work
  without changes;
- Electric planning columns (`batteryCapacity`, `batteryRate`, `batteryLifeYears`,
  `chargeCycles`, `ratedKmPerCharge`, `dailyKmPlan`, EV vehicle cost, comparable
  petrol km/L) are set only for `Electricity` vehicles; defaults for replacement
  rate/life/cycles/daily km are editable prefilled planning values. The legacy
  `bepHorizonMonths` field is not collected or displayed; existing stored values
  remain untouched for compatibility;
- Tank, power, displacement, torque, cargo, seating, wheel count, axle configuration
  and engine oil grade come from the reviewed spec values;
- Registration, purchase date, initial odometer and operating hours are validated and
  stored with the vehicle.

**No database schema migration and no backup-format migration are required.** The
existing `vehicles` columns and nullable `referenceRawJson` carry the data; existing
vehicles and usage logs are untouched.

## 5. Duplicate detection

`VehicleConfigImport.findLikelyDuplicates(candidate, existing)` compares the new
vehicle with the current fleet and returns matches plus human-readable reasons. It is
read-only and never merges or rewrites records. Matches are reported for:

- the same normalized registration number (case and punctuation ignored);
- the same category, manufacturer and model when neither variant nor year conflicts
  (missing variant/year on either side does not count as a conflict);
- the same name, category and energy source;
- an existing manual vehicle (no reference identity) whose name matches the imported
  model in the same category.

When matches exist, the UI shows a **Possible duplicate vehicle** dialog listing up to
the first three matches and their reasons, with **Add anyway** and **Cancel**. Saving a
new vehicle always creates a separate record with a new ID.

## 6. Manual fallback

`VehicleConfigImport.manualFallbackPrefill(inputs)` maps the AI clue form to the
existing manual flow: nickname (or `manufacturer model` when no nickname was entered),
valid category and energy source ids only, battery capacity and rated range text.
The existing manual/catalogue wizard remains unchanged and fully available from Find;
manual fallback jumps directly to Details with those values prefilled, never discarding
the AI prompt inputs or pasted JSON held in `AiVehicleSetupState`.

## 7. Tests and verification

JVM tests live in
`app/src/test/java/com/fleetpulse/app/domain/VehicleConfigImportTest.kt` (24 tests)
and cover:

- prompt generation from schema metadata and minimal/partial inputs;
- valid JSON parsing, provenance labels, editing and mapping into `Vehicle` and
  reference JSON consumed by `ReferenceSpecs`/`ServiceInterval`;
- malformed JSON, markdown/trailing content, wrong/unsupported schema and version;
- required/missing fields, unknown fields at every level, type mismatches, ranges,
  placeholder strings, URL schemes, calendar dates and source limits;
- model/year/`modelYears` relationships and service-interval pair validation;
- propulsion/fuel compatibility and unsupported combinations;
- verification status/source rules and specs-vs-estimates separation;
- edited-draft validation and EV requirements;
- local `.json` reading with BOM stripping, cancellation, unreadable, empty and
  oversized files;
- duplicate detection (registration, reference identity including a missing imported
  variant, variant/year conflicts, name/category/energy, manual fallback match) and
  no mutation of existing vehicles or usage logs;
- cancelled/invalid validation leaving no draft or side effects;
- manual fallback prefill preserving entered information.

Run `./gradlew :app:testDebugUnitTest` to execute the full JVM suite. No in-app network
or AI API call is made by this feature.
