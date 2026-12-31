# FleetPulse Universal Vehicle Reference Database — Phase 1, Batch 5 Source-Verified Additions Report

**Database Version:** `1.4.0-batch5` (upgraded incrementally from `1.3.0-batch4`) | **Schema Version:** `1.0.0` | **Audit Date:** `2026-12-31` | **Cumulative Records:** `135` (`30` B1 + `30` B2 + `30` B3 + `41` B4 + `4` B5)

## 1. Executive Summary

Phase 1, Batch 5 adds **4 source-verified, user-requested Indian vehicle records**: Volkswagen Polo Highline Plus 1.0 TSI 6MT (BS6, Oct 2020 brochure), Honda Amaze VX 1.2 i-VTEC 5MT (3rd Gen, 2025), Honda Hornet 2.0 (2025 OBD2B), and Maruti Suzuki Ritz VXi 1.2 K12M 5MT (2009). The cumulative database grows from **131 to 135 records**, **41 to 42 manufacturers** (adding `volkswagen_india`), and **455 to 469 sources**, while preserving **100% (131/131) of historical Batch 1–4 vehicle JSON files byte-for-byte**.

Batch 5 is a request-driven addition outside the fixed 141-model popular-vehicle benchmark universe. **Metric A remains anchored at 131/141 = 92.9%**; total verified records are **135**, tracked separately from benchmark coverage.

| Metric | `v1.3.0-batch4` | Batch 5 Delta | `v1.4.0-batch5` |
| --- | ---: | ---: | ---: |
| Total Verified Vehicle Records | 131 | +4 | **135** |
| Metric A — Popular-Model Coverage (141-Model Benchmark) | 92.9% (131/141) | 0.0 pp | **92.9% (131/141)** |
| Two-Wheelers (`two-wheelers`) | 47 | +1 | **48** |
| Passenger Vehicles (`passenger-vehicles`) | 40 | +3 | **43** |
| Manufacturers | 41 | +1 | **42** |
| Unique Cited Sources | 455 | +14 | **469** |
| Documented Cross-Source Discrepancies | 140 | +14 | **154** |
| Schema Validation Errors (Draft 2020-12) | 0 | 0 | **0** |

## 2. Batch 5 Additions Roster (4 Source-Verified Records)

| ID | Brand & Model | Locked Variant | Category / Subcategory | Fuel | Primary Metric | Verification | Primary Source |
| --- | --- | --- | --- | --- | --- | --- | --- |
| `volkswagen_polo_highline_plus_1_0_tsi_petrol_6mt_2021_in` | Volkswagen Polo | Highline Plus 1.0 TSI Petrol 6MT (BS6, Oct 2020) | `passenger_vehicle` / `hatchback` | `petrol` | 18.24 km_per_liter | `officially_verified` | [Volkswagen India Brochure (October 2020)](https://www.volkswagen.co.in/idhub/content/dam/onehub_pkw/importers/in/pdf/Polo-Brochure-October-2020.pdf) |
| `honda_amaze_vx_1_2_ivtec_petrol_5mt_2025_in` | Honda Amaze | VX 1.2L i-VTEC Petrol 5MT (3rd Gen) | `passenger_vehicle` / `sedan` | `petrol` | 18.65 km_per_liter | `officially_verified` | [Honda Cars India All-New Amaze 2025 Brochure](https://www.hondacarindia.com/web-data/brochures/pdfs/All-new%20Amaze%202025_28Nov25.pdf) |
| `honda_hornet_2_0_obd2b_2025_in` | Honda Hornet 2.0 | 2025 OBD2B (TFT, HSTC, Dual-Channel ABS) | `two_wheeler` / `sports_motorcycle` | `petrol` | 42.3 km_per_liter (secondary) | `officially_verified` | [HMSI Hornet 2.0 Official Page](https://www.honda2wheelersindia.com/motorcycle/hornet-2-0) / [2025 OBD2B Brochure](https://kunhonda.com/assets/front/pdf/Hornet20_Obd2b_brochure_25_new.pdf) |
| `maruti_suzuki_ritz_vxi_1_2_k12m_petrol_5mt_2009_in` | Maruti Suzuki Ritz | VXi 1.2L K12M Petrol 5MT (2009) | `passenger_vehicle` / `hatchback` | `petrol` | 18.5 km_per_liter (secondary) | `officially_verified` | [Maruti Suzuki Ritz 2009 Brochure](https://autocatalogarchive.com/wp-content/uploads/2017/06/Suzuki-Ritz-2009-IN.pdf) |

## 3. Verification, Source Quality & Gap Handling

- **JSON Schema Validation (`jsonschema (Draft 2020-12)`)**: **PASS** (`0` errors across all `135` records).
- **Verification Status (Cumulative 135 records)**: `officially_verified`: 106, `cross_verified`: 23, `partially_verified`: 3, `secondary_source`: 3.
- **Verification Status (Batch 5 — 4 records)**: `officially_verified`: 4.
- **Tier-1 Official Source Anchoring**: `131 / 135` records carry at least one Tier-1 official manufacturer page, official brochure PDF, official owner's manual, official press release, or government certification.
- **Source Reliability Breakdown (`469` unique sources)**: Tier-1 Official: `238`, Tier-2 Database Portals: `184`, Tier-3 Service References: `21`, Tier-2 Reputable Media: `26`.
- **Zero-Fabrication Handling**: Unverified or conflicting fields are stored as `null` (e.g., Polo boot capacity with conflicting secondary values 280 L vs 295 L; Hornet E20 compatibility unstated by 2025 official materials; Ritz BS emission standard unstated in archived 2009/2013 documents). Every non-OEM value is documented in `discrepancies-report.json`.

## 4. Batch 5 Cross-Source Discrepancies (14 New; 154 Cumulative)

| Vehicle | Field | Adopted Value | Conflicting Value | Status |
| --- | --- | --- | --- | --- |
| Volkswagen Polo (Highline Plus 1.0 TSI Petrol 6MT (BS6, Oct 2020)) | `dimensions.cargo_capacity_liters` | `null` (secondary portals conflict) | 280 L (ZigWheels) vs 295 L (CarWale) | `unresolved` |
| Volkswagen Polo (Highline Plus 1.0 TSI Petrol 6MT (BS6, Oct 2020)) | `dimensions.ground_clearance_mm` | 165 mm (ZigWheels & CarWale) | Not published in official brochure | `documented_unverified_oem` |
| Volkswagen Polo (Highline Plus 1.0 TSI Petrol 6MT (BS6, Oct 2020)) | `dimensions.kerb_weight_kg` | 1,072 kg (Highline Plus MT, official brochure) | 1,044 kg (CarWale) | `resolved_primary` |
| Volkswagen Polo (Highline Plus 1.0 TSI Petrol 6MT (BS6, Oct 2020)) | `powertrain.power` | 81 kW / 110 PS @ 5,000–5,500 rpm (1.0 TSI) | 75 bhp / 95 Nm (1.0 MPI figures on CarWale page) | `resolved_primary` |
| Honda Amaze (VX 1.2L i-VTEC Petrol 5MT (3rd Gen)) | `powertrain.power` | 66 kW / 90 PS @ 6,000 rpm (official brochure) | 89 bhp (CarDekho) | `resolved_primary` |
| Honda Amaze (VX 1.2L i-VTEC Petrol 5MT (3rd Gen)) | `dimensions.gross_weight_kg` | 1,360 kg (MT, official brochure) | 1,380 kg (CarDekho; official CVT figure) | `resolved_primary` |
| Honda Hornet 2.0 (2025 OBD2B) | `powertrain.torque` | 15.7 Nm @ 6,000 rpm (2025 OBD2B brochure) | 15.9 Nm (BikeWale) | `resolved_primary` |
| Honda Hornet 2.0 (2025 OBD2B) | `dimensions.ground_clearance_mm` | 168 mm (2025 OBD2B brochure) | 167 mm (2020 K1LA owner's manual) | `resolved_primary` |
| Honda Hornet 2.0 (2025 OBD2B) | `dimensions.wheelbase_mm` | 1,356 mm (2025 OBD2B brochure) | 1,355 mm (2020 K1LA owner's manual) | `resolved_primary` |
| Honda Hornet 2.0 (2025 OBD2B) | `powertrain.e20_compliant` | `null` (not stated for 2025 OBD2B) | 2020 manual specifies ethanol up to 10% (E10) | `documented_unverified_oem` |
| Honda Hornet 2.0 (2025 OBD2B) | `efficiency.fuel_economy` | 42.3 km/L (BikeWale secondary) | Not published in official 2025 OBD2B brochure | `documented_unverified_oem` |
| Maruti Suzuki Ritz (VXi 1.2L K12M Petrol 5MT (2009)) | `dimensions.length_mm` | 3,715 mm (2009 official brochure) | 3,775 mm (2013 owner's manual & CarWale) | `resolved_primary` |
| Maruti Suzuki Ritz (VXi 1.2L K12M Petrol 5MT (2009)) | `efficiency.fuel_economy` | 18.5 km/L (CarWale secondary) | Not published in official 2009 brochure | `documented_unverified_oem` |
| Maruti Suzuki Ritz (VXi 1.2L K12M Petrol 5MT (2009)) | `dimensions.cargo_capacity_liters` | 236 L (CarWale secondary) | Not published in official 2009 brochure | `documented_unverified_oem` |

Resolution summary: `resolved_primary`: 100, `unresolved`: 27, `split_sku_recommended`: 15, `documented_unverified_oem`: 9, `resolved_regulatory`: 3 (154 cumulative).

## 5. Missing-Data Audit (135 Records)

| Key Field | Populated (Cumulative) | Missing (`null`) | Completeness |
| --- | ---: | ---: | ---: |
| `model.manufacturer_model_code` | 39/135 | 96 | 28.9% |
| `powertrain.power` | 134/135 | 1 | 99.3% |
| `powertrain.torque` | 126/135 | 9 | 93.3% |
| `powertrain.drive_type` | 125/135 | 10 | 92.6% |
| `energy_storage.primary_energy` | 133/135 | 2 | 98.5% |
| `dimensions.kerb_weight_kg` | 100/135 | 35 | 74.1% |
| `dimensions.gross_weight_kg` | 51/135 | 84 | 37.8% |
| `dimensions.ground_clearance_mm` | 124/135 | 11 | 91.9% |
| `maintenance.engine_oil_grade` | 71/135 | 64 | 52.6% |
| `maintenance.engine_oil_capacity_liters` | 68/135 | 67 | 50.4% |
| `maintenance.tire_size_front` | 133/135 | 2 | 98.5% |
| `maintenance.tire_pressure_front_psi` | 36/135 | 99 | 26.7% |
| `maintenance.service_interval_value` | 86/135 | 49 | 63.7% |

## 6. Automated Regression & Integrity Diff (`v1.3.0-batch4` -> `v1.4.0-batch5`)

- **Regression Status**: **PASS**
- **Baseline Records Checked**: `131` (`1.3.0-batch4`)
- **Historical Records Unchanged (Byte-for-Byte Identical)**: `131 / 131`
- **Historical Records Modified**: `0`
- **Historical Records Removed**: `0`
- **New Batch 5 Records Added**: `+4`
- **Baseline Manufacturers / Sources**: `41` / `455`
- **Duplicate Detection**: **PASS** (`0` duplicate IDs, `0` duplicate variant fingerprints, `0` overlapping aliases across all `135` records)
- Machine-readable diff: `reports/regression-diff-v1.3.0-to-v1.4.0.json`

## 7. Search & Discoverability Improvement (App)

User feedback reported that the existing `ather_rizta_z_2_9_kwh_2025_in` record was hard to find. The data already existed under **Ather Energy** (`model: Rizta`, `variant: Z (2.9 kWh)`); there is no Greaves/Ampere model named Rizta. Two app fixes address the discoverability gap:

- **Typo-tolerant catalogue search**: `VehicleCatalogSearch` now accepts a one-substitution or one-adjacent-transposition error for query tokens of 4+ characters (e.g., `ritza` -> `rizta`), while keeping exact/substring matches ranked higher and preserving AND semantics.
- **Model-first display**: the wizard's Model step and details summary now show the model name (`Rizta`) as the primary title and the variant as supporting detail, instead of titling the row with the variant alone (`Z (2.9 kWh)`). Global search results already showed `brand · model`.

## 8. Gap Register & Next Steps

`reports/market-coverage-gap-register.json` retains the fixed 141-entry benchmark universe (131 covered / 10 missing backlog) and appends the 4 Batch 5 records as covered request-driven additions (`batch_added: "batch_5"`), with deduplication decisions recorded in `duplicate-detection-report.json`. The 10 remaining benchmark backlog models are unchanged, and Milestone 10 has not been started.
