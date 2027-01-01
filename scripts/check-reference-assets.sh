#!/usr/bin/env bash
# Validate both copies of the vehicle-reference dataset and ensure the bundled
# assets are byte-for-byte identical to the root source of truth.
set -euo pipefail

cd "$(dirname "${BASH_SOURCE[0]}")/.."

python3 vehicle-reference/scripts/validate_database.py
python3 app/src/main/assets/vehicle-reference/scripts/validate_database.py

if ! diff -rq vehicle-reference app/src/main/assets/vehicle-reference; then
    echo "error: vehicle-reference and app/src/main/assets/vehicle-reference differ; sync the bundled assets." >&2
    exit 1
fi

echo "Vehicle reference assets are identical and valid."
