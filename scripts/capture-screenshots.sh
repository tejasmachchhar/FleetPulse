#!/usr/bin/env bash
#
# Capture real screenshots from a connected Android device or emulator.
#
# Usage:
#   ./scripts/capture-screenshots.sh docs/screenshots
#   ./scripts/capture-screenshots.sh --shot docs/screenshots/01-dashboard.png
#
# The interactive mode prompts you to open each screen. The non-interactive
# --shot mode captures whatever is on screen right now, which is useful when
# another script or an agent drives the UI.
#
# The script never fabricates or modifies images. Use the synthetic demo
# dataset and review every image for personal information before committing.
set -euo pipefail

SERIAL="${ADB_SERIAL:-127.0.0.1:5555}"
OUT_DIR="docs/screenshots"
SHOT=""

usage() {
    cat <<'EOF'
Usage:
  capture-screenshots.sh [output-directory]
  capture-screenshots.sh --shot <path.png> [--serial <adb-serial>]

Options:
  --shot <path.png>   Capture the current screen to <path.png> and exit.
  --serial <serial>   ADB serial to use (default: $ADB_SERIAL or 127.0.0.1:5555).
  -h, --help          Show this help.
EOF
}

while [[ $# -gt 0 ]]; do
    case "$1" in
        --shot)
            [[ $# -ge 2 ]] || { echo "error: --shot needs a path." >&2; exit 1; }
            SHOT="$2"
            shift 2
            ;;
        --serial)
            [[ $# -ge 2 ]] || { echo "error: --serial needs a value." >&2; exit 1; }
            SERIAL="$2"
            shift 2
            ;;
        -h|--help)
            usage
            exit 0
            ;;
        --*)
            echo "error: unknown option: $1" >&2
            usage >&2
            exit 1
            ;;
        *)
            OUT_DIR="$1"
            shift
            ;;
    esac
done

if ! command -v adb >/dev/null 2>&1; then
    echo "error: adb is not installed or not on PATH." >&2
    echo "Install Android platform-tools and connect a device/emulator." >&2
    exit 1
fi

if ! adb -s "$SERIAL" get-state >/dev/null 2>&1; then
    echo "error: no adb device at $SERIAL." >&2
    echo "Start an emulator, connect a phone, or run /usr/local/bin/adb-auto." >&2
    exit 1
fi

capture_to() {
    local path="$1"
    mkdir -p "$(dirname "$path")"
    adb -s "$SERIAL" exec-out screencap -p > "$path"
    echo "wrote $path"
}

if [[ -n "$SHOT" ]]; then
    capture_to "$SHOT"
    exit 0
fi

capture_one() {
    local filename="$1"
    local screen_name="$2"

    read -r -p "Open $screen_name on the device, then press Enter to capture..."
    sleep 1
    capture_to "$OUT_DIR/$filename"
}

capture_one "01-dashboard.png" "Home dashboard with the sample dataset"
capture_one "02-vehicles.png" "Garage with the active sample vehicles"
capture_one "03-usage-log.png" "Usage log with the full-to-full results"
capture_one "04-usage-detail.png" "One expanded usage entry with its calculated fields"
capture_one "05-add-usage.png" "Add usage entry form"
capture_one "06-maintenance.png" "Service / maintenance screen"
capture_one "07-analysis.png" "Analysis charts"
capture_one "08-trip-estimate.png" "More → Trip estimate"
capture_one "09-vehicle-setup.png" "Garage → Edit setup for a vehicle"
capture_one "10-calibration.png" "More → Calibration"
capture_one "11-settings.png" "More → Settings with tariffs visible"
capture_one "12-data-management.png" "More → Data Management with the sample-data card"
capture_one "13-feedback-hub.png" "More → Feedback & Support"
capture_one "14-bug-report.png" "Report a Bug with the diagnostics card visible"
capture_one "15-about.png" "More → About FleetPulse"
capture_one "16-verification.png" "More → Verification with the built-in suite results"

echo
echo "Captured screenshots in $OUT_DIR."
echo "Review them for names, registration numbers, notes, and other personal data before committing."
