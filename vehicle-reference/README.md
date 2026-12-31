# FleetPulse Universal Vehicle Reference Database (`vehicle-reference/`)

Source-verified, normalized vehicle reference database designed for public GitHub hosting and low-bandwidth consumption by the **FleetPulse** Android app.

## Release `1.4.0-batch5` (Phase 1 — Cumulative Batches 1 + 2 + 3 + 4 + 5)

- **Schema Version**: `1.0.0` (JSON Schema Draft 2020-12)
- **Verified Records**: `135` exact India-market variants (`30` B1 + `30` B2 + `30` B3 + `41` B4 + `4` B5)
- **Popular-Model Benchmark Coverage (Metric A)**: `131/141` (`92.9%`); Batch 5 adds 4 request-driven records outside the benchmark universe
- **Market-Weighted Coverage (Metric B)**: `100.0%` of Top 25 Cars (H1 2026), `100.0%` of Top 10 Motorcycles (Oct 2026), `100.0%` of Top 10 Scooters (Oct 2026), `92.3%` of Top 10 E-Scooter volume (Oct 2026)
- **Manufacturers**: `42` (`+1` new in Batch 5: Škoda Auto Volkswagen India Private Limited — Volkswagen)
- **Active Categories**: `6/8`
- **Unique Cited Sources**: `469` (`+14` new in Batch 5)
- **Schema Validation**: `0` errors (`jsonschema (Draft 2020-12)`)
- **Regression vs. `1.3.0-batch4`**: `PASS` (`131/131` historical records byte-for-byte intact, `0` modified, `0` removed)

## Android Sync Flow

1. Fetch `manifest.json` to compare `database_version` and per-index SHA-256 checksums.
2. Fetch only the selected category search index `indexes/<category>.json`.
3. Fetch the exact vehicle JSON `vehicles/<category>/<manufacturer>/<id>.json` upon user selection.

## CI Validation

```bash
python3 scripts/validate_database.py
```
