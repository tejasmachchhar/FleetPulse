# FleetPulse Universal Vehicle Reference Database — Phase 1 (Batch 2 & Cumulative) Report

**Database Version:** `1.1.0-batch2` | **Schema Version:** `1.0.0` | **Verified Date:** `2026-11-21` | **Cumulative Records:** `60` (30 Batch 1 + 30 Batch 2)

## 1. Phase 1 Cumulative Coverage Summary

| Category | Batch 1 | Batch 2 Added | Cumulative Total | Newly Unlocked Subcategories in Batch 2 |
| --- | ---: | ---: | ---: | --- |
| Two-Wheelers (`two-wheelers`) | 8 | 8 | **16** | `sports_motorcycle` (Apache RTR 160 4V), `moped` (TVS XL100), plus split Ather 450X 3.5 kWh SKU |
| Three-Wheelers (`three-wheelers`) | 5 | 5 | **10** | Expanded L5M EV (TVS King EV Max), L5N EV cargo (Zor Grand DV+), Atul & Kinetic Green |
| Passenger Vehicles (`passenger-vehicles`) | 7 | 7 | **14** | `sedan` (Dzire 4th Gen, Honda City 2026 MMC), `van` (Eeco S-CNG), MG Windsor EV |
| Commercial Vehicles (`commercial-vehicles`) | 5 | 5 | **10** | Commercial EV mini truck (Tata Ace EV 1000), 2T LNT pickup (Yodha 2.0), SCR pickup (Isuzu S-CAB) |
| Agricultural Machinery (`agricultural`) | 5 | 5 | **10** | `power_tiller` (VST Shakti 130 DI with SRFMTTI test report), Farmtrac, Kubota, New Holland, Eicher |
| Construction, Public Transport, Other | 0 | 0 | **0** | Empty valid index scaffolds ready for Phase 2 & Phase 3 |
| **Total** | **30** | **30** | **60** | **22 active subcategories, 38 manufacturers, 226 unique sources** |

## 2. Batch 2 Newly Added Vehicle Roster (30 Records)

| ID | Brand & Model | Locked Variant | Fuel | Primary Metric | Verification |
| --- | --- | --- | --- | --- | --- |
| `ola_s1_pro_4_kwh_gen3_2025_in` | Ola Electric S1 Pro | S1 Pro 4 kWh (Gen 3) | `electric` | 242.0 km | `cross_verified` |
| `bajaj_chetak_c3501_35_series_2026_in` | Bajaj Chetak Chetak 35 Series | Chetak C3501 (35 Series, 2026) | `electric` | 153.0 km | `cross_verified` |
| `hero_vida_v2_pro_3_94_kwh_2025_in` | VIDA VIDA V2 | VIDA V2 Pro (3.94 kWh) | `electric` | 165.0 km | `officially_verified` |
| `ather_450x_3_5_kwh_post_jul2026_2026_in` | Ather 450X | Ather 450X 3.5 kWh (Post-July 2026 NMC Pack Revision) | `electric` | 161.0 km | `officially_verified` |
| `ampere_magnus_neo_2_3_kwh_lfp_2026_in` | Ampere Magnus Neo | Magnus Neo (2026 LFP Update) | `electric` | 125.0 km | `officially_verified` |
| `tvs_apache_rtr_160_4v_dual_abs_usd_obd2b_2025_in` | TVS Apache RTR 160 4V | Apache RTR 160 4V Dual-Channel ABS with USD (OBD2B) | `petrol` | 41.4 km_per_liter | `officially_verified` |
| `yamaha_fzs_fi_v4_dlx_obd2b_2025_in` | Yamaha FZ-S Fi Ver 4.0 | FZ-S Fi Ver 4.0 DLX (OBD2B) | `petrol` | 46.0 km_per_liter | `officially_verified` |
| `tvs_xl100_heavy_duty_itouchstart_obd2b_2025_in` | TVS XL100 Heavy Duty | XL100 Heavy Duty i-Touchstart (OBD2B, Spoke Wheels) | `petrol` | 65.0 km_per_liter | `officially_verified` |
| `tvs_king_ev_max_9_2_kwh_lfp_2025_in` | TVS King EV Max | Standard (9.2 kWh LFP, 2000 mm WB, 3-Seater) | `electric` | 179.0 km | `officially_verified` |
| `piaggio_ape_city_plus_230_cng_2025_in` | Piaggio Apé City+ | Apé City+ 3-Seater / 1920 / CNG (230cc BS6) | `cng_petrol_bi_fuel` | 40.0 km_per_kg | `secondary_source` |
| `atul_gem_paxx_cng_aqua_395cc_2025_in` | Atul Gem Paxx | GEM-PAXX CNG AQUA Double Cylinder (395cc Water-Cooled) | `cng_petrol_bi_fuel` | 36.0 km_per_kg | `officially_verified` |
| `kinetic_green_safar_smart_li_ion_4kwh_2025_in` | Kinetic Green Safar Smart | Safar Smart Lithium-ion (48V, 4 kWh) | `electric` | 100.0 km | `partially_verified` |
| `mahindra_zor_grand_range_plus_dv_plus_2025_in` | Mahindra Zor Grand | Zor Grand Range+ DV Plus (170 cu.ft, 10.24 kWh) | `electric` | 172.0 km | `officially_verified` |
| `tata_punch_accomplished_1_2_petrol_5mt_2026_in` | Tata Punch | Accomplished 1.2L Revotron Petrol 5MT (2026 Facelift) | `petrol` | 20.09 km_per_liter | `secondary_source` |
| `maruti_suzuki_dzire_zxi_1_2_z12e_5mt_2025_in` | Maruti Suzuki Dzire | ZXi 1.2L Z12E Petrol 5MT (4th Gen) | `petrol` | 24.79 km_per_liter | `officially_verified` |
| `maruti_suzuki_baleno_zeta_1_2_k12n_5mt_2025_in` | Maruti Suzuki Baleno | Zeta 1.2L K12N Petrol 5MT (Pre-Sep 2026 4-Cyl) | `petrol` | 22.35 km_per_liter | `cross_verified` |
| `kia_sonet_htx_1_5_crdi_diesel_6mt_2026_in` | Kia Sonet | HTX 1.5L CRDi VGT Diesel 6MT | `diesel` | 24.1 km_per_liter | `officially_verified` |
| `honda_city_zx_1_5_ivtec_petrol_6mt_2026_in` | Honda City | ZX 1.5L i-VTEC Petrol 6MT (2026 MMC) | `petrol` | 17.77 km_per_liter | `officially_verified` |
| `mg_windsor_ev_exclusive_38_kwh_2025_in` | MG Windsor EV | Exclusive (38 kWh) | `electric` | 332.0 km | `officially_verified` |
| `maruti_suzuki_eeco_5_str_ac_scng_2025_in` | Maruti Suzuki Eeco | 5-Seater AC S-CNG (1.2L K12N 5MT) | `cng_petrol_bi_fuel` | 26.78 km_per_kg | `officially_verified` |
| `tata_ace_ev_1000_flatbed_2100_2025_in` | Tata Ace EV 1000 | Flatbed (2100 WB, 1000 kg Payload) | `electric` | 161.0 km | `officially_verified` |
| `ashok_leyland_dost_plus_le_1_5_diesel_2025_in` | Ashok Leyland Dost+ | LE (1.5L TDCR Diesel, Fixed Side Deck) | `diesel` | 19.6 km_per_liter | `partially_verified` |
| `mahindra_jeeto_strong_diesel_2500_2025_in` | Mahindra Jeeto Strong | Jeeto Strong Diesel Cargo (2500 WB) | `diesel` | 32.0 km_per_liter | `officially_verified` |
| `tata_yodha_2_0_2_2_diesel_4x2_2025_in` | Tata Yodha 2.0 | 2.2L Diesel 4x2 Single Cab (3300 WB, 2050 kg Payload) | `diesel` | 12.0-13.0 km_per_liter | `officially_verified` |
| `isuzu_dmax_scab_2wd_hr_2_5_diesel_2026_in` | Isuzu D-MAX S-CAB | S-CAB 2WD HR (High-Ride, 5-Seater Crew Cab) | `diesel` | 13.0-16.0 km_per_liter | `officially_verified` |
| `farmtrac_45_classic_45hp_2wd_2025_in` | Farmtrac 45 Classic | Farmtrac 45 Classic 2WD (45 HP Category) | `diesel` | 236.0 g_per_kwh | `officially_verified` |
| `kubota_mu4501_2wd_45hp_2025_in` | Kubota MU4501 | Kubota MU4501 2WD (45 HP Category) | `diesel` | 263.0 g_per_kwh | `officially_verified` |
| `new_holland_3630_tx_plus_special_edition_2wd_2025_in` | New Holland 3630 TX Plus | 3630 TX Plus Special Edition 2WD (50 HP Cat. / 49.5 HP) | `diesel` | 252.0 g_per_kwh | `officially_verified` |
| `eicher_380_standard_2wd_40hp_2025_in` | Eicher 380 | Eicher 380 Standard 2WD (40 HP) | `diesel` | 259.0 g_per_kwh | `officially_verified` |
| `vst_shakti_130_di_power_tiller_13hp_2025_in` | VST Shakti 130 DI | VST Shakti 130 DI Power Tiller (13 HP Hand-Crank) | `diesel` | 264.0 g_per_kwh | `officially_verified` |

## 3. Cumulative Data Quality, Duplicate & Missing-Data Audit

- **JSON Schema Validation (`jsonschema (Draft 2020-12)`)**: **PASS** (`0` errors across all `60` records).
- **Duplicate Detection**: **PASS** (`0` duplicate IDs, `0` duplicate variant fingerprints, `0` overlapping aliases).
- **Verification Breakdown (60 records)**: `officially_verified`: 40, `cross_verified`: 14, `partially_verified`: 3, `secondary_source`: 3.
- **Official Primary Source Anchoring**: `56 / 60` records carry at least one Tier-1 official manufacturer page, official PDF brochure, official owner's manual, or CFMTTI/SRFMTTI government test report.

| Key Field | Populated (Cumulative) | Missing (`null`) | Completeness |
| --- | ---: | ---: | ---: |
| `model.manufacturer_model_code` | 16/60 | 44 | 26.7% |
| `powertrain.power` | 60/60 | 0 | 100.0% |
| `powertrain.torque` | 52/60 | 8 | 86.7% |
| `powertrain.drive_type` | 50/60 | 10 | 83.3% |
| `energy_storage.primary_energy` | 58/60 | 2 | 96.7% |
| `dimensions.kerb_weight_kg` | 49/60 | 11 | 81.7% |
| `dimensions.gross_weight_kg` | 26/60 | 34 | 43.3% |
| `dimensions.ground_clearance_mm` | 55/60 | 5 | 91.7% |
| `maintenance.engine_oil_grade` | 34/60 | 26 | 56.7% |
| `maintenance.engine_oil_capacity_liters` | 31/60 | 29 | 51.7% |
| `maintenance.tire_size_front` | 58/60 | 2 | 96.7% |
| `maintenance.tire_pressure_front_psi` | 9/60 | 51 | 15.0% |
| `maintenance.service_interval_value` | 29/60 | 31 | 48.3% |

## 4. Batch 2 Cross-Source Discrepancies Log (31 New; 72 Cumulative)

| Vehicle | Field | Adopted Value | Conflicting Value | Status | Sources |
| --- | --- | --- | --- | --- | --- |
| Ola Electric S1 Pro (S1 Pro 4 kWh (Gen 3)) | `powertrain.drive_type` | Chain Drive (Official Ola Gen 3 page) | Belt Drive (BikeDekho retaining legacy Gen 2 spec) | `resolved_primary` | [Primary](https://www.olaelectric.com/s1pro-gen3) / [Alt](https://www.bikedekho.com/ola-electric/s1-pro/specifications) |
| Bajaj Chetak Chetak 35 Series (Chetak C3501 (35 Series, 2026)) | `efficiency.top_speed` | 80 km/h (Official April 2026 C3501 Brochure) | 73 km/h (Earlier 2024/2025 Chetak 3501 listings on Maxabout) | `resolved_primary` | [Primary](https://www.chetak.com/-/media/chetakv2/brochure/2026/chetak-c35-and-c30-series.pdf) / [Alt](https://autos.maxabout.com/bikes/bajaj/chetak/chetak-3501-tecpac) |
| VIDA VIDA V2 (VIDA V2 Pro (3.94 kWh)) | `dimensions.cargo_capacity_liters` | 26 L (Official VIDA V2 Spec Sheet PDF) | 27.2 L (ElectricVehicleTalks) | `resolved_primary` | [Primary](https://www.vidaworld.com/content/dam/vida2-0/product-list-pages/desktop/vida-2/Vida_V2_Spec_Sheet.pdf) / [Alt](https://find.electricvehicletalks.com/compare/hero-motocorp-vida-v2-pro-3-94-kwh-vs-odysse-electric-sun-60v-48ah) |
| Ather 450X (Ather 450X 3.5 kWh (Post-July 2026 NMC Pack Revision)) | `energy_storage.charging_time_0_80` | 3 hr 25 min (900W home charger per Ather official specs) | 3 hrs (ZigWheels rounded) | `resolved_primary` | [Primary](https://www.atherenergy.com/450/specifications) / [Alt](https://www.zigwheels.com/ather-energy-bikes/450x/specifications/) |
| Ampere Magnus Neo (Magnus Neo (2026 LFP Update)) | `2025_vs_2026_revision` | 125 km IDC, 104 kg kerb, 156 mm GC, 12-in F / 10-in R tyres (April 2026 update) | 118 km IDC, 108 kg kerb, 165 mm GC, 12-in F & R tyres (2025 launch brochure) | `resolved_primary` | [Primary](https://ampere-electric.com/) / [Alt](https://ampere.greaveselectricmobility.com/storage/downloadables/Magnus-Neo-brochure.pdf) |
| TVS Apache RTR 160 4V (Apache RTR 160 4V Dual-Channel ABS with USD (OBD2B)) | `powertrain.cooling_and_urban_torque_rpm` | Oil-cooled (O3C); Urban torque 14.14 Nm @ 7,250 rpm (2026 Brochure) | Manual p.120 prints 'air cooled' (despite oil cooler on p.25) and 7,000 rpm for Urban torque | `resolved_primary` | [Primary](https://www.tvsmotor.com/tvs-apache/-/media/Brand-Pages/Apache/Brochure/2026/All-New-TVS-Apache-RTR-160-4V-Brochure.pdf) / [Alt](https://www.tvsmotor.com/-/media/Feature/AfterAprilPdf/TVS-Apache-RTR-160-4V-USD.pdf) |
| Yamaha FZ-S Fi Ver 4.0 (FZ-S Fi Ver 4.0 DLX (OBD2B)) | `dimensions.length_mm_and_kerb` | 2,000 mm length & 136 kg kerb (Official Yamaha India page) | 1,990 mm (older dealer brochure) / 135 kg (V3 carryover on dealer sites) | `resolved_primary` | [Primary](https://www.yamaha-motor-india.com/yamaha-fzs-fi-v4.html) / [Alt](https://www.indelyamaha.com/images/bro-pdf.pdf) |
| TVS XL100 Heavy Duty (XL100 Heavy Duty i-Touchstart (OBD2B, Spoke Wheels)) | `powertrain.transmission` | Single-speed gearbox with centrifugal wet clutch & chain drive (Official OBD-IIB Manual) | CVT (BikeWale error) | `resolved_primary` | [Primary](https://www.tvsmotor.com/-/media/Feature/AfterAprilPdf/TVS-XL100-OBD-IIB.pdf) / [Alt](https://www.bikewale.com/tvs-bikes/xl-100-heavy-duty/) |
| TVS XL100 Heavy Duty (XL100 Heavy Duty i-Touchstart (OBD2B, Spoke Wheels)) | `efficiency.fuel_economy` | 65-80 km/L ARAI range (flagged conflict) | 65 km/L (ZigWheels) vs 80 km/L (BikeDekho) vs 57 km/L owner avg (BikeWale) | `unresolved` | [Primary](https://www.zigwheels.com/tvs-bikes/xl100/mileage/) / [Alt](https://www.bikedekho.com/tvs/xl-100/faqs/what-is-the-mileage-of-tvs-xl100~2663498) |
| TVS King EV Max (Standard (9.2 kWh LFP, 2000 mm WB, 3-Seater)) | `classification.vehicle_class_and_charge_time` | L5M (60 km/h); 0-100% in 3 hr 30 min (TVS Official Spec Table) | L3M tag & 3 hr 0 min charge (TrucksDekho); 3 hr 25 min banner on TVS page | `resolved_primary` | [Primary](https://www.tvsmotor.com/three-wheelers/king-ev-max) / [Alt](https://trucks.cardekho.com/en/trucks/tvs/king-ev-max) |
| Piaggio Apé City+ (Apé City+ 3-Seater / 1920 / CNG (230cc BS6)) | `lineup_and_torque` | 17.0 Nm @ 2,300 rpm (TrucksDekho & 91Trucks); L5M class | 17.51 Nm (TruckJunction); Piaggio CV official site currently routes Apé City+ to 435cc Diesel only | `unresolved` | [Primary](https://trucks.cardekho.com/en/trucks/piaggio/ape-city-plus) / [Alt](https://piaggio-cv.co.in/passenger/ape-city-3-wheeler-auto/) |
| Atul Gem Paxx (GEM-PAXX CNG AQUA Double Cylinder (395cc Water-Cooled)) | `classification.vehicle_class_and_unit` | L5M (60 km/h); 36 km/kg normalized CNG unit | TrucksDekho tags L3M and 100 Ah aux battery (OEM confirms 45 Ah); OEM prints '36 kmpl' | `resolved_primary` | [Primary](https://atulauto.co.in/product/atul-gem-paxx-aqua-cng/) / [Alt](https://trucks.cardekho.com/en/trucks/atul/gem-paxx/3-seater1925cngaqua-3p) |
| Kinetic Green Safar Smart (Safar Smart Lithium-ion (48V, 4 kWh)) | `battery_range_and_kerb_weight` | 4 kWh / 100 km / 679 kg GVW (Akasa Finance & 91Trucks); kerb = null | 5 kWh / 120 km / 710 kg GVW / 367 kg kerb (TrucksDekho) vs 309 kg kerb (91Trucks) | `unresolved` | [Primary](https://akasafin.com/kinetic-green-product-range/) / [Alt](https://trucks.cardekho.com/en/trucks/kinetic/safar-smart/specifications) |
| Mahindra Zor Grand (Zor Grand Range+ DV Plus (170 cu.ft, 10.24 kWh)) | `dimensions.payload_and_range_plus_refresh` | 610 kg kerb, 998 kg GVW, 2445 mm height, 185 mm GC (2025/2026 Range+ Brochure) | Legacy 91Trucks shows 598 kg kerb / 2490 mm height / 180 mm GC; TruckJunction lists 400 kg payload alongside 610 kg kerb (998 - 610 = 388 kg) | `resolved_primary` | [Primary](https://mahindralastmilemobility.com/assets/pdf/zor-grand/zor-grand-english.pdf?v.3) / [Alt](https://trucks.tractorjunction.com/en/mahindra-truck/zor-grand-delivery-van170-cu-ft) |
| Tata Punch (Accomplished 1.2L Revotron Petrol 5MT (2026 Facelift)) | `dimensions_facelift_2026` | 3,876 mm length & 193 mm GC (Jan 2026 Facelift) | 3,827 mm length & 187 mm GC (2021-2025 pre-facelift) | `resolved_primary` | [Primary](https://www.cardekho.com/overview/Tata_Punch/Tata_Punch_Accomplished.htm) / [Alt](https://www.cardekho.com/tata/punch-2021-2026/specs) |
| Maruti Suzuki Dzire (ZXi 1.2L Z12E Petrol 5MT (4th Gen)) | `dimensions.kerb_weight_kg` | 960 kg (upper bound of OEM 920-960 kg petrol range) | 970 kg (CarWale ZXi MT) | `resolved_primary` | [Primary](https://www.marutisuzuki.com/content/dam/msil/arena/in/en/assets/cars/dzire/documents/Arena-Dzire-Brochure.pdf) / [Alt](https://www.carwale.com/maruti-suzuki-cars/dzire/zxi/) |
| Maruti Suzuki Baleno (Zeta 1.2L K12N Petrol 5MT (Pre-Sep 2026 4-Cyl)) | `powertrain.sep2026_z12e_switch` | 4-cyl K12N (66 kW / 113 Nm / 22.35 km/L / 1,500 mm height) — pre-Sep 2026 SKU | 3-cyl Z12E (61 kW / 112.4 Nm / 23.8 km/L / 1,530 mm height) launched Sep 2026 | `split_sku_recommended` | [Primary](https://www.cardekho.com/overview/Maruti_Baleno_2022-2026/Maruti_Baleno_2022-2026_Zeta.htm) / [Alt](https://www.carwale.com/maruti-suzuki-cars/baleno/zeta/) |
| Kia Sonet (HTX 1.5L CRDi VGT Diesel 6MT) | `dimensions.cargo_capacity_liters` | 385 L VDA (Official Kia India specs & CarDekho) | 392 L (pre-facelift CarAndBike listing) | `resolved_primary` | [Primary](https://www.kia.com/in/our-vehicles/sonet/specs.html) / [Alt](https://www.carandbike.com/kia-cars/sonet/gravity-15-diesel-mt-variant) |
| Honda City (ZX 1.5L i-VTEC Petrol 6MT (2026 MMC)) | `dimensions.length_mm_and_mileage` | 4,594 mm length & 17.77 km/L (May 2026 MMC Brochure) | 4,583 mm & 17.8 km/L (2023-2025 listings on CarAndBike) | `resolved_primary` | [Primary](https://www.hondacarindia.com/web-data/brochures/The%20New%20City%20Brochure_21.pdf) / [Alt](https://www.carandbike.com/honda-cars/city) |
| MG Windsor EV (Exclusive (38 kWh)) | `dimensions.width_mm_and_service_interval` | 1,850 mm width (excl. mirrors) & 15,000 km / 12 mo service (Official Brochure & Service Manual) | 2,126 mm width incl. mirrors (CarDekho); 10,000 km service (CarAndBike) | `resolved_primary` | [Primary](https://s7ap1.scene7.com/is/content/mgmotor/mgmotor/documents/mg-windsor-ev-service-and-manual.pdf) / [Alt](https://www.cardekho.com/mg/windsor-ev/specs) |
| Maruti Suzuki Eeco (5-Seater AC S-CNG (1.2L K12N 5MT)) | `maintenance.tire_size_and_height` | 155 R13C 8PR tyres & 1,825 mm height (Official Arena Eeco Brochure) | 155/65 R13 tyres (CarWale) & 1,800 mm height (legacy G12B listings) | `resolved_primary` | [Primary](https://www.marutisuzuki.com/content/dam/msil/arena/in/en/assets/cars/eeco/document/Arena-Eeco-Brochure.pdf) / [Alt](https://www.carwale.com/compare-cars/maruti-suzuki-eeco-vs-maruti-suzuki-eeco-2010-2022/) |
| Tata Ace EV 1000 (Flatbed (2100 WB, 1000 kg Payload)) | `dimensions.cargo_deck_mm` | 2,140 x 1,430 x 300 mm (TrucksDekho & CMV360) | 2,163 x 1,475 x 300 mm (eVehicals) | `resolved_primary` | [Primary](https://trucks.cardekho.com/en/trucks/tata/ace-ev-1000/2100-flatbed) / [Alt](https://www.evehicals.com/vehicle-detail/tata%20ace%20ev%201000) |
| Ashok Leyland Dost+ (LE (1.5L TDCR Diesel, Fixed Side Deck)) | `powertrain.power_and_torque` | 80 HP (59 kW) / 190 Nm (i-GEN6 update on TruckJunction, 91Trucks, TrucksBuses) | 70 HP / 170 Nm (older TrucksDekho & TrucksFloor listings) | `unresolved` | [Primary](https://trucks.tractorjunction.com/en/ashok-leyland-truck/dost) / [Alt](https://trucks.cardekho.com/en/trucks/ashok-leyland/dost) |
| Mahindra Jeeto Strong (Jeeto Strong Diesel Cargo (2500 WB)) | `dimensions.payload_kg` | 815 kg (MLMM spec summary & body) | 750 kg (MLMM FAQ #3 typo — actually the CNG variant payload) | `resolved_primary` | [Primary](https://mahindralastmilemobility.com/jeeto-strong-diesel-cargo) / [Alt](https://www.motoring-trends.com/commercial-vehicles/mahindra-jeeto-strong-launched) |
| Tata Yodha 2.0 (2.2L Diesel 4x2 Single Cab (3300 WB, 2050 kg Payload)) | `dimensions.gvw_payload_and_tank` | 3,890 kg GVW, 2,050 kg payload, 52 L tank (Tata Motors official page) | 3,840 kg GVW / 2,000 kg payload (91Trucks/TruckJunction); 45 L tank (TrucksDekho) | `resolved_primary` | [Primary](https://smalltrucks.tatamotors.com/tata-yodha-2.0) / [Alt](https://trucks.cardekho.com/en/trucks/tata/yodha-2-0/specifications) |
| Isuzu D-MAX S-CAB (S-CAB 2WD HR (High-Ride, 5-Seater Crew Cab)) | `energy_storage.def_capacity_liters` | 14.7 L DEF (AdBlue) tank (Official BS6 Stage 2 Isuzu India page) | Legacy BS6.1 dealer pages claim 'No AdBlue required'; sibling S-CAB Z lists 14.0 L | `resolved_primary` | [Primary](https://www.isuzu.in/scab) / [Alt](https://torqueisuzu.in/d-max/) |
| Farmtrac 45 Classic (Farmtrac 45 Classic 2WD (45 HP Category)) | `energy_storage.fuel_tank_and_front_tyre` | 60 L tank, 6.00x16 front tyre, 38.5 PTO HP (Official Farmtrac page) | 50 L tank, 6.50x16 front tyre, 38.3 PTO HP (TractorJunction — Champion 45 carryover) | `resolved_primary` | [Primary](https://farmtrac.escortskubota.com/classic/classic-45) / [Alt](https://www.tractorjunction.com/farmtrac-tractor/45-classic/) |
| Kubota MU4501 (Kubota MU4501 2WD (45 HP Category)) | `efficiency.specific_fuel_consumption` | 263 g/kWh (TractorKarvan CFMTTI attribution) | 249 g/kWh (TractorNext) | `unresolved` | [Primary](https://tractorkarvan.com/tractor/kubota-mu-4501) / [Alt](https://www.tractornext.com/tractor/kubota-mu4501-2wd) |
| New Holland 3630 TX Plus (3630 TX Plus Special Edition 2WD (50 HP Cat. / 49.5 HP)) | `powertrain.power_and_cylinders` | 36.94 kW (50 HP Cat. / 49.5 HP), 3-cyl FPT S8000 (Official Leaflet) | 55 HP conflation on TractorDost; '4-cylinder' typo on TractorGyan 2WD page | `resolved_primary` | [Primary](https://s3.ap-southeast-1.amazonaws.com/delen/uploads/af7225b9-dba6-4e7c-8693-5f195885ff03-New%20Holland%203630%20TX%20Plus%20Special%20Edition.pdf) / [Alt](https://tractorgyan.com/tractor/new-holland-3630-tx-special-edition/1142) |
| Eicher 380 (Eicher 380 Standard 2WD (40 HP)) | `energy_storage.fuel_tank_liters_and_warranty` | 46 L tank (Eicher official page); 2 yr / 2,000 hr warranty (TractorGuru) | 45 L tank (TractorGuru/TractorJunction); 5-yr warranty (TractorKarvan comparison) | `resolved_primary` | [Primary](https://eichertractors.in/eichertractors/eicher-tractor-380) / [Alt](https://tractorguru.in/tractor/eicher-380) |
| VST Shakti 130 DI (VST Shakti 130 DI Power Tiller (13 HP Hand-Crank)) | `efficiency.sfc_and_weight` | 264 g/kWh observed (SRFMTTI PT-91/707); 430 kg with rotary & 2,370x880x1,260 mm (2024 OEM Leaflet) | TractorKarvan prints unit error '190 gm/kWh' (actually 190 g/hp/hr) and 405 kg / 2,720 mm | `resolved_primary` | [Primary](https://5.imimg.com/data5/SELLER/Doc/2021/11/MP/EY/UH/10929663/vst-shakti-130-di-power-tiller.pdf) / [Alt](https://tractorkarvan.com/implement/vst-shakti-130-di) |

## 5. Recommendations for Phase 2

1. **Split Sep 2026 Maruti Suzuki Baleno Z12E SKU**: Add a dedicated record for the 3-cylinder Z12E Baleno facelift launched in September 2026 alongside the existing 4-cylinder K12N SKU.
2. **Phase 2 Commercial Trucks & Buses**: Populate `commercial-vehicles` MCV/HCV (Tata Signa/Prima, Ashok Leyland AVTR, Eicher Pro, BharatBenz, Volvo FMX) and `public-transport` (Tata Starbus EV, Olectra K9, Volvo 9600, Force Traveller School Bus).
3. **Phase 2 Construction & Additional Agri Machinery**: Populate `construction` (JCB 3DX Backhoe Loader, Tata Hitachi EX200, Komatsu PC210, Ace Hydra Crane, Godrej Forklift) and combine harvesters (Kartar 4000, Preet 987, John Deere W70).
