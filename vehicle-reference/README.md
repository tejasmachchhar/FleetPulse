# FleetPulse Universal Vehicle Reference Database (`vehicle-reference/`)

Source-verified, normalized vehicle reference database designed for public GitHub hosting and low-bandwidth consumption by the **FleetPulse** Android app.

## Release `1.2.0-batch3` (Phase 1 — Cumulative Batches 1 + 2 + 3)

- **Schema Version**: `1.0.0` (JSON Schema Draft 2020-12)
- **Verified Records**: `90` exact India-market variants (`30` Batch 1 + `30` Batch 2 + `30` Batch 3)
- **Manufacturers**: `40` (`+2` new in Batch 3: Revolt Motors, VE Commercial Vehicles / Eicher)
- **Unique Cited Sources**: `321` (`+95` new in Batch 3)
- **Schema Validation**: `0` errors (`jsonschema (Draft 2020-12)`)
- **Regression vs. `1.1.0-batch2`**: `PASS` (`60/60` historical records byte-for-byte intact, `0` modified, `0` removed)

## Android Sync Flow

1. Fetch `manifest.json` to compare `database_version` and per-index SHA-256 checksums.
2. Fetch only the selected category search index `indexes/<category>.json`.
3. Fetch the exact vehicle JSON `vehicles/<category>/<manufacturer>/<id>.json` upon user selection.

## CI Validation

```bash
python3 scripts/validate_database.py
```
