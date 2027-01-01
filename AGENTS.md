# FleetPulse — Agent Instructions

> **Scope note:** this project-level file describes the build → deploy → verify loop and
> agent safety rules for FleetPulse. It applies to every checkout of the repository:
> the **phone-hosted environment** (ARM64 Linux container running on the POCO F5 itself,
> where ADB over loopback works at `127.0.0.1:5555` via `/usr/local/bin/adb-auto`) and
> **desktop/laptop checkouts** (Windows, macOS, or Linux PCs) that reach a test device
> over USB, Wireless Debugging, or an emulator. It supersedes the generic phone-context
> line in the global `AGENTS.md` that says “there is no adb connection to this phone
> from here” — only on the phone-hosted environment. Detect the host before running any
> device command (§1).

## 0. Multi-Agent Coordination — mandatory for every session

Several AI agents may work on this repository at the same time from separate
chats/sessions or different machines. Sessions do not share conversational memory;
they share the repository (only committed and pushed Git changes move between
machines). Full protocol: [`docs/development/AGENT_WORKFLOW.md`](docs/development/AGENT_WORKFLOW.md).
Which document is authoritative for what: [`docs/development/DOCUMENTATION_MAP.md`](docs/development/DOCUMENTATION_MAP.md).

Before any edit, every agent must:

1. Read this file, then the relevant docs under `docs/` (start with
   [`docs/FEATURE_REGISTRY.md`](docs/FEATURE_REGISTRY.md) and
   [`docs/CODEBASE_INDEX.md`](docs/CODEBASE_INDEX.md) for navigation).
2. Inspect shared state: `git status --short`, `git branch --show-current`,
   `git rev-parse HEAD`, `git log --oneline -10`, and `git fetch` when working
   across machines. Uncommitted changes may be another agent's or the user's live
   work — never assume they are abandoned.
3. Read the task ledger
   ([`docs/development/AGENT_TASK_LEDGER.md`](docs/development/AGENT_TASK_LEDGER.md))
   and check [`docs/development/FILE_OWNERSHIP.md`](docs/development/FILE_OWNERSHIP.md)
   for work already in progress on your files.
4. **Register your task in the ledger before your first edit** — status, file
   scope, branch — and keep it current.

While working and committing:

5. Never overwrite, revert, stash, "clean", or stage another agent's changes.
   Stage explicit paths only (`git add <file>`, never `git add .` / `-A` / `-u`).
6. Recheck `git status`, `HEAD`, and recent commits immediately before
   committing; review the full diff; run the relevant verification.
7. After committing: record the commit hash, files, and test results in the
   ledger, and update the documentation your change made stale
   ([update-trigger matrix](docs/development/DOCUMENTATION_MAP.md)).
8. Report exactly what you changed, tested, and committed. Do not push or
   force-push without explicit user authorization.
9. **Machine boundaries:** only committed and pushed work moves between the phone
   and a PC. Before starting on another machine, `git fetch` and confirm you are
   on the intended branch/commit. Never work the same branch and files on two
   machines at once; move half-finished shared work on a pushed feature branch.
   Keep machine-local, gitignored files local to each machine (`local.properties`,
   `app/google-services.json`, debug/release keystores, `FLEETPULSE_*` env vars,
   `.opencode/`, `build/`, `.gradle/`); never force-push. See
   [Working from multiple machines](docs/DEVELOPMENT.md#working-from-multiple-machines).

Hard-forbidden without explicit user approval: `git reset --hard`,
`git clean -fd`, `git checkout -- .`, `git restore .`, `git stash` on the
shared tree, broad staging, force-push, and uninstalling/clearing the app's
data. The ledger is advisory, not a lock — only checking Git before and after
editing prevents conflicts.

## 1. Environment & Device Context

- **Host profiles — detect yours first:**

  | | Phone-hosted environment | Desktop / laptop |
  |---|---|---|
  | Host | ARM64 (aarch64) Linux container running directly on the target Android device — **POCO F5** (`23049PCD8I`), **Evolution X** custom ROM, unrooted, Android 17 | Windows, macOS, or Linux PC/ laptop with its own Git clone |
  | ADB target | `127.0.0.1:5555` (ADB over TCP/IP loopback) | Whichever serial `adb devices -l` shows: USB serial, `ip:port` after `adb pair`/`adb connect` (Wireless Debugging), or `emulator-5554` |
  | Connection pre-check | `/usr/local/bin/adb-auto` exists and is executable | No `adb-auto`; plain `adb devices -l`, then select with `ANDROID_SERIAL` (or `adb -s <serial>`) |
  | UI behavior | Testing happens on the user's active phone screen; return focus to OpenCode Mobile when done | Testing happens on the attached device/emulator, not the phone's screen; skip the OpenCode Mobile focus step unless the phone itself is the target |

- **Detect and select the target before any device work:**

  ```bash
  # Phone-hosted environment only: reconnect the on-phone loopback endpoint.
  # This helper does not exist on a desktop/laptop.
  if [ -x /usr/local/bin/adb-auto ]; then /usr/local/bin/adb-auto; fi

  # Everywhere: list attached devices and choose the serial.
  adb devices -l
  export ANDROID_SERIAL=<serial>        # PowerShell: $env:ANDROID_SERIAL = "<serial>"
  adb -s "$ANDROID_SERIAL" get-state
  ```

  - On the phone-hosted environment the serial is always `127.0.0.1:5555`.
  - On a desktop/laptop **never** use `127.0.0.1:5555` or `/usr/local/bin/adb-auto` —
    that loopback endpoint exists only inside the phone. Use a USB cable
    (USB debugging), Wireless Debugging (`adb pair <ip>:<port>` then
    `adb connect <ip>:<port>`), or an emulator, and set `ANDROID_SERIAL`.
  - **Hybrid device workflow (desktop/laptop): use the phone when available,
    emulator otherwise.** `node scripts/android-test.mjs target` (and `smoke`)
    prefers a connected, authorized physical device and leaves the emulator
    off; when no authorized phone is available it reuses or boots the local AVD
    and prints its serial (e.g. `emulator-5554`). `--physical` requires the
    phone; `--emulator` forces the emulator. `migration` defaults to the
    emulator (pass `--physical` only if connected-test cleanup on the phone is
    acceptable). `smoke` never uninstalls or clears app data; see
    [DEVELOPMENT.md](docs/DEVELOPMENT.md#hybrid-device-workflow-phone-when-available-emulator-otherwise).
  - **Never** hardcode Wi-Fi LAN IPs (such as `10.x.x.x` or `192.168.x.x`) in
    commands or docs; on the phone-hosted environment always use `127.0.0.1:5555`,
    on a desktop use the serial reported by `adb devices -l`.
- **Self-healing script (phone-hosted only):** `/usr/local/bin/adb-auto` reconnects
  `127.0.0.1:5555`. If that port is dead it tries mDNS (`avahi-browse` on
  `_adb-tls-connect._tcp`), then scans loopback ports `30000-65535` for a
  listening `adbd` — which catches a listener armed by a privileged app such as
  `com.baba.callvault` — and bridges the first working port to `5555`. It exits
  `1` only when nothing is listening, which means Wireless Debugging is off and
  the user must toggle it.
- **Screen & UI behaviour (phone-hosted only):** testing happens on the user's
  active phone screen. Launching the app (`am start`) or simulating touches
  (`input tap`) appears immediately over the OpenCode UI. Always return focus or
  notify the user when interactive UI testing finishes. From a desktop/laptop
  the test device/emulator is separate from this PC session; only return focus
  to OpenCode Mobile when the phone-hosted device is the one being tested.
- **App under test:** `com.fleetpulse.app` (launcher activity
  `com.fleetpulse.app/.MainActivity`).
- **OpenCode Mobile (phone-hosted environment):** `io.github.eslamasabry.opencode_mobile`
  (`io.github.eslamasabry.opencode_mobile/.MainActivity`).

## 2. When to Trigger This Workflow

**CI-first / phone-light policy:** GitHub Actions
(`.github/workflows/android-ci.yml`) is the primary place to run FleetPulse's
JVM tests, lint, vehicle-reference validation and debug APK build. On the
phone-hosted POCO F5, routinely avoid local `./scripts/verify.sh`,
`./gradlew :app:testDebugUnitTest`, `./gradlew :app:lintDebug`,
`./gradlew :app:assembleDebug`, full compilation, and simultaneous builds; keep
local work to editing, Git, lightweight syntax/script/reference checks and
targeted device smoke. Local builds remain supported for offline work,
CI-unavailable troubleshooting, release/signing checks, and explicit user
requests. Never claim CI passed without a completed green GitHub Actions run.

Use the full **Build → Deploy → Verify** loop automatically whenever:

1. You create or modify Kotlin/Java source files, XML/Compose UI, resources,
   `AndroidManifest.xml`, or Gradle dependencies.
2. The user asks to test, verify, debug, or preview a feature or fix.
3. A previous build or runtime check failed and you have applied a fix. Repeat up to
   **3 iterations** before asking the user for input.

For Kotlin/UI/resource changes on the phone-hosted environment, make the
change, run lightweight checks, commit, and rely on Android CI after the user
pushes or authorizes a push/dispatch. Use a local Gradle build only under the
exceptions above. For device verification, use the successful CI
`fleetpulse-debug-apk-<run-id>-<sha>` artifact when available
([download/install commands](docs/DEVELOPMENT.md#download-a-ci-debug-apk-and-install-it))
or a local build when allowed; never install a stale APK.

Skip device deployment if changes are strictly limited to documentation,
comments, or pure JVM unit tests — no local build is required; let Android CI
verify after push (local `./scripts/verify.sh` only under the exceptions
above).

If no device/emulator is attached (or the phone-hosted loopback is down),
still complete Phase 2 build/static verification via Android CI (or the local
fallback when allowed); report that device phases are blocked and ask the user
to connect a device — never install on an unrelated device.

## 3. End-to-End Execution Pipeline

All `adb` examples below use `-s "$ANDROID_SERIAL"`; set it from §1 before
starting (PowerShell: `$env:ANDROID_SERIAL = "<serial>"`). On Windows
PowerShell/cmd use `.\gradlew.bat` in place of `./gradlew`.

### Phase 1: Connection Pre-Check

Before any Gradle device task or ADB command:

```bash
# Phone-hosted environment only:
[ -x /usr/local/bin/adb-auto ] && /usr/local/bin/adb-auto

adb devices -l
adb -s "$ANDROID_SERIAL" get-state
```

- **Phone-hosted environment:** if `adb-auto` exits `0` and `get-state` reports
  `device`, proceed to Phase 2. If `adb-auto` exits `1` (device rebooted /
  offline), stop immediately and ask the user:

  > “ADB is disconnected (likely after a reboot). Please briefly toggle **Wi-Fi** and
  > the **Wireless Debugging** Quick Settings tile ON, then reply so I can re-bridge
  > `127.0.0.1:5555`.”

  Do not loop or retry blindly. A quick confirmation check is
  `adb -s 127.0.0.1:5555 get-state`.
- **Desktop/laptop:** confirm the intended device/emulator appears in
  `adb devices -l` and set `ANDROID_SERIAL` to its serial. If nothing is listed,
  ask the user to plug the device in with USB debugging, enable Wireless
  Debugging and pair/connect, or start an emulator. Do not try `adb-auto` or
  `127.0.0.1:5555` here.

### Phase 2: Build & Static Verification

1. **Preferred — Android CI:** push the branch/PR (only with the user's
   authorization) or trigger `workflow_dispatch`. Android CI validates both
   vehicle-reference copies and their parity, then runs `./scripts/verify.sh`
   with runner heap/worker overrides (JVM tests, lint, debug APK) and uploads
   named 7-day artifacts plus a failure summary. Read the actual run result;
   never assume a queued/failed run passed.

2. **Local fallback only when allowed** (offline, CI unavailable/troubleshooting,
   or explicit request; not routine phone-hosted work):

   ```bash
   ./scripts/verify.sh
   # or, when only a debug APK is needed:
   ./gradlew assembleDebug
   ```

3. **On build failure:** read the CI summary/logs or local compiler/Gradle
   output, fix the root cause in code, and re-run via Android CI (or the local
   fallback if it was already in use). Do not proceed to Phase 3 until the build
   succeeds.

> Gradle builds are slow on the phone-hosted environment and Android may stop
> background processes there. Announce any long local build before starting it
> and do not run it alongside CI or another build. A desktop/laptop build uses
> the host JDK 17 + Android SDK 35 toolchain (see
> [docs/DEVELOPMENT.md](docs/DEVELOPMENT.md#toolchain)).

### Phase 3: Install & Clean Launch

1. Clear old crash buffers so logs only reflect the new build:

   ```bash
   adb -s "$ANDROID_SERIAL" logcat -c
   ```

2. Install the updated APK over the existing app while preserving data:

   ```bash
   adb -s "$ANDROID_SERIAL" install -r app/build/outputs/apk/debug/app-debug.apk
   ```

   The APK may instead be a downloaded Android CI debug artifact (see
   [download/install commands](docs/DEVELOPMENT.md#download-a-ci-debug-apk-and-install-it));
   CI debug APKs are guest-only and signed by the ephemeral runner, so a
   signature mismatch is expected over differently signed installs.

   If installation fails due to a signature mismatch, **ask the user before
   uninstalling**. `adb uninstall` deletes the app’s local database, preferences and
   backups on the device. On a desktop/laptop, a phone-installed debug APK signed
   by a different debug keystore will mismatch — copy the same debug keystore or
   test on an emulator/second device instead ([multi-machine notes](docs/DEVELOPMENT.md#working-from-multiple-machines)).

3. Launch the main launcher activity cleanly:

   ```bash
   adb -s "$ANDROID_SERIAL" shell monkey -p com.fleetpulse.app \
     -c android.intent.category.LAUNCHER 1
   ```

4. Wait 3 seconds (`sleep 3`) for cold start and initial rendering to settle.

### Phase 4: Automated Functional & Visual Verification

Run all applicable checks after launching:

1. **Crash & fatal exception check:**

   ```bash
   adb -s "$ANDROID_SERIAL" logcat -d -s AndroidRuntime:E '*:F'
   ```

   Verify no `FATAL EXCEPTION` or ANR appears for `com.fleetpulse.app`.

2. **Instrumented tests** (if `src/androidTest` tests exist for the modified feature):

   ```bash
   ./gradlew connectedDebugAndroidTest \
     -Pandroid.testInstrumentationRunnerArguments.class=<TEST_CLASS>
   ```

   Prefer an emulator for connected runs; never risk the primary phone's data or
   another signature's app (see [VERIFICATION.md](docs/VERIFICATION.md#known-limitations-and-deferred-checks)).

3. **UI hierarchy & interactive flow check:**

   Dump the live view tree to verify expected text, buttons or Compose semantics:

   ```bash
   adb -s "$ANDROID_SERIAL" shell uiautomator dump /sdcard/window_dump.xml
   adb -s "$ANDROID_SERIAL" pull /sdcard/window_dump.xml /tmp/ui.xml
   ```

   Simulate interactions using coordinates parsed from `/tmp/ui.xml`:

   - Tap: `adb -s "$ANDROID_SERIAL" shell input tap <X> <Y>`
   - Text input: `adb -s "$ANDROID_SERIAL" shell input text "<TEXT>"`
   - Back navigation: `adb -s "$ANDROID_SERIAL" shell input keyevent 4`

4. **Screenshot capture** (for visual layout verification):

   ```bash
   mkdir -p .opencode/screenshots
   adb -s "$ANDROID_SERIAL" exec-out screencap -p > .opencode/screenshots/latest.png
   ```

### Phase 5: Cleanup & Reporting

1. **Phone-hosted environment only:** return focus to the OpenCode Mobile client
   so the user is not left inside the tested app:

   ```bash
   adb -s "$ANDROID_SERIAL" shell am start \
     -n io.github.eslamasabry.opencode_mobile/.MainActivity
   ```

   Fallback:

   ```bash
   adb -s "$ANDROID_SERIAL" shell monkey -p io.github.eslamasabry.opencode_mobile 1
   ```

   On a desktop/laptop skip this step unless the device under test is the phone
   running OpenCode Mobile.

2. Summarise the test run concisely:

   - **Host and target:** host profile, device serial, Android version
   - **Build status:** pass/fail
   - **Runtime & logcat status:** clean / stack trace summary if fixed
   - **UI & flow verification:** which screens/actions were verified, and the path to
     `.opencode/screenshots/latest.png`

## 4. Strict Guardrails

- **Phone-hosted only:** never run `adb disconnect 127.0.0.1:5555` or
  `adb kill-server` unless `adb-auto` fails to recover a hung daemon.
- **Never** use `127.0.0.1:5555` or `/usr/local/bin/adb-auto` outside the
  phone-hosted environment (when that helper does not exist), and never hardcode
  Wi-Fi LAN IPs (such as `10.x.x.x` or `192.168.x.x`). Select the target with
  `ANDROID_SERIAL` from `adb devices -l`.
- **Never** uninstall the app or clear its data without explicit user confirmation.
  Prefer `install -r`; report signature/schema problems and ask first.
- Keep `.opencode/` in `.gitignore` so test screenshots do not pollute commits.
- Do not leave test apps, servers or ADB port-forwards running after verification.
- Keep machine-local files (`local.properties`, `app/google-services.json`,
  keystores, `FLEETPULSE_*` env vars, build directories) out of Git; never commit
  or paste credentials, keystore passwords, tokens, or real user data.
- Keep standard CI and its debug artifacts guest-only: never add
  `app/google-services.json`, Firebase/signing secrets, or secret-dependent
  steps to `android-ci.yml`/fork-PR paths. Leave release signing, publication
  and encrypted `FIREBASE_GOOGLE_SERVICES_JSON` handling in `release.yml`.
