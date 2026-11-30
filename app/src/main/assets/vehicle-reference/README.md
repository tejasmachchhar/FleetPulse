# FleetPulse Universal Vehicle Reference Database (`vehicle-reference/`)

Source-verified, normalized vehicle reference database designed for public GitHub hosting and low-bandwidth consumption by the **FleetPulse** Android app.

## Release `1.1.0-batch2` (Phase 1 — Cumulative Batches 1 + 2)

- **Schema Version**: `1.0.0` (JSON Schema Draft 2020-12)
- **Verified Records**: `60` exact 2025/2026 India-market variants (`30` Batch 1 + `30` Batch 2)
- **Manufacturers**: `38`
- **Unique Cited Sources**: `226`
- **Schema Validation**: `0` errors (`jsonschema (Draft 2020-12)`)

## Android Sync Flow

1. Fetch `manifest.json` to compare `database_version` and per-index SHA-256 checksums.
2. Fetch only the selected category search index `indexes/<category>.json`.
3. Fetch the exact vehicle JSON `vehicles/<category>/<manufacturer>/<id>.json` upon user selection.

## CI Validation

```bash
python3 scripts/validate_database.py
```
