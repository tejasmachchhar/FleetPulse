# FleetPulse Universal Vehicle Reference Database (`vehicle-reference/`)

Source-verified, normalized vehicle reference database designed for public GitHub hosting and low-bandwidth consumption by the **FleetPulse** Android app.

## Release `1.3.0-batch4` (Phase 1 — Cumulative Batches 1 + 2 + 3 + 4)

- **Schema Version**: `1.0.0` (JSON Schema Draft 2020-12)
- **Verified Records**: `131` exact India-market variants (`30` B1 + `30` B2 + `30` B3 + `41` B4)
- **Popular-Model Benchmark Coverage (Metric A)**: `131/141` (`92.9%`)
- **Market-Weighted Coverage (Metric B)**: `100.0%` of Top 25 Cars (H1 2026), `100.0%` of Top 10 Motorcycles (Oct 2026), `100.0%` of Top 10 Scooters (Oct 2026), `92.3%` of Top 10 E-Scooter volume (Oct 2026)
- **Manufacturers**: `41` (`+1` new in Batch 4: Force Motors Limited)
- **Active Categories**: `6/8` (`public_transport` newly unlocked with Force Traveller 3350)
- **Unique Cited Sources**: `455` (`+134` new in Batch 4)
- **Schema Validation**: `0` errors (`jsonschema (Draft 2020-12)`)
- **Regression vs. `1.2.0-batch3`**: `PASS` (`90/90` historical records byte-for-byte intact, `0` modified, `0` removed)

## Android Sync Flow

1. Fetch `manifest.json` to compare `database_version` and per-index SHA-256 checksums.
2. Fetch only the selected category search index `indexes/<category>.json`.
3. Fetch the exact vehicle JSON `vehicles/<category>/<manufacturer>/<id>.json` upon user selection.

## CI Validation

```bash
python3 scripts/validate_database.py
```
