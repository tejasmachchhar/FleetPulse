# FleetPulse — Agent Instructions

> **Scope note:** this project-level file describes the real device setup for FleetPulse.
> It supersedes the generic phone-context line in the global `AGENTS.md` that says
> “there is no adb connection to this phone from here”. ADB over loopback is verified
> working here at `127.0.0.1:5555`.

## 0. Multi-Agent Coordination — mandatory for every session

Several AI agents may work on this repository at the same time from separate
chats/sessions. Sessions do not share conversational memory; they share the
repository. Full protocol: [`docs/development/AGENT_WORKFLOW.md`](docs/development/AGENT_WORKFLOW.md).
Which document is authoritative for what: [`docs/development/DOCUMENTATION_MAP.md`](docs/development/DOCUMENTATION_MAP.md).

Before any edit, every agent must:

1. Read this file, then the relevant docs under `docs/` (start with
   [`docs/FEATURE_REGISTRY.md`](docs/FEATURE_REGISTRY.md) and
   [`docs/CODEBASE_INDEX.md`](docs/CODEBASE_INDEX.md) for navigation).
2. Inspect shared state: `git status --short`, `git branch --show-current`,
   `git rev-parse HEAD`, `git log --oneline -10`. Uncommitted changes may be
   another agent's or the user's live work — never assume they are abandoned.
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

Hard-forbidden without explicit user approval: `git reset --hard`,
`git clean -fd`, `git checkout -- .`, `git restore .`, `git stash` on the
shared tree, broad staging, force-push, and uninstalling/clearing the app's
data. The ledger is advisory, not a lock — only checking Git before and after
editing prevents conflicts.

## 1. Environment & Device Context

- **Host & target device:** an ARM64 (aarch64) Linux container running directly on the
  target Android device — **POCO F5** (`23049PCD8I`), **Evolution X** custom ROM,
  unrooted, Android 17.
- **Persistent ADB endpoint:** always target `127.0.0.1:5555` (ADB over TCP/IP
  loopback). This works offline even when Wi-Fi is turned off.
- **Self-healing script:** `/usr/local/bin/adb-auto` reconnects `127.0.0.1:5555`.
  If that port is dead it tries mDNS (`avahi-browse` on `_adb-tls-connect._tcp`),
  then scans loopback ports `30000-65535` for a listening `adbd` — which catches a
  listener armed by a privileged app such as `com.baba.callvault` — and bridges the
  first working port to `5555`. It exits `1` only when nothing is listening, which
  means Wireless Debugging is off and the user must toggle it.
- **Screen & UI behaviour:** testing happens on the user’s active screen. Launching the
  app (`am start`) or simulating touches (`input tap`) appears immediately over the
  OpenCode UI. Always return focus or notify the user when interactive UI testing
  finishes.
- **App under test:** `com.fleetpulse.app` (launcher activity
  `com.fleetpulse.app/.MainActivity`).
- **OpenCode Mobile:** `io.github.eslamasabry.opencode_mobile`
  (`io.github.eslamasabry.opencode_mobile/.MainActivity`).

## 2. When to Trigger This Workflow

Execute the full **Build → Deploy → Verify** loop automatically whenever:

1. You create or modify Kotlin/Java source files, XML/Compose UI, resources,
   `AndroidManifest.xml`, or Gradle dependencies.
2. The user asks to test, verify, debug, or preview a feature or fix.
3. A previous build or runtime check failed and you have applied a fix. Repeat up to
   **3 iterations** before asking the user for input.

Skip device deployment if changes are strictly limited to documentation, comments, or
pure JVM unit tests — in that case, run `./gradlew testDebugUnitTest` only.

## 3. End-to-End Execution Pipeline

### Phase 1: Connection Pre-Check

Before any Gradle device task or ADB command:

```bash
/usr/local/bin/adb-auto
```

- **Exit code 0:** proceed to Phase 2.
- **Exit code 1 (device rebooted / offline):** stop immediately and ask the user:

  > “ADB is disconnected (likely after a reboot). Please briefly toggle **Wi-Fi** and
  > the **Wireless Debugging** Quick Settings tile ON, then reply so I can re-bridge
  > `127.0.0.1:5555`.”

Do not loop or retry blindly. A quick confirmation check is:

```bash
adb -s 127.0.0.1:5555 get-state
```

### Phase 2: Build & Static Verification

1. Compile the debug APK (and run fast unit tests if present):

   ```bash
   ./gradlew assembleDebug
   ```

2. **On build failure:** read the compiler/Gradle output, fix the root cause in code,
   and re-run `./gradlew assembleDebug`. Do not proceed to Phase 3 until the build
   succeeds.

> Gradle builds are slow on the phone and Android may stop background processes.
> Announce long builds before starting them.

### Phase 3: Install & Clean Launch

1. Clear old crash buffers so logs only reflect the new build:

   ```bash
   adb -s 127.0.0.1:5555 logcat -c
   ```

2. Install the updated APK over the existing app while preserving data:

   ```bash
   adb -s 127.0.0.1:5555 install -r app/build/outputs/apk/debug/app-debug.apk
   ```

   If installation fails due to a signature mismatch, **ask the user before
   uninstalling**. `adb uninstall` deletes the app’s local database, preferences and
   backups on the device.

3. Launch the main launcher activity cleanly:

   ```bash
   adb -s 127.0.0.1:5555 shell monkey -p com.fleetpulse.app \
     -c android.intent.category.LAUNCHER 1
   ```

4. Wait 3 seconds (`sleep 3`) for cold start and initial rendering to settle.

### Phase 4: Automated Functional & Visual Verification

Run all applicable checks after launching:

1. **Crash & fatal exception check:**

   ```bash
   adb -s 127.0.0.1:5555 logcat -d -s AndroidRuntime:E '*:F'
   ```

   Verify no `FATAL EXCEPTION` or ANR appears for `com.fleetpulse.app`.

2. **Instrumented tests** (if `src/androidTest` tests exist for the modified feature):

   ```bash
   ./gradlew connectedDebugAndroidTest \
     -Pandroid.testInstrumentationRunnerArguments.class=<TEST_CLASS>
   ```

3. **UI hierarchy & interactive flow check:**

   Dump the live view tree to verify expected text, buttons or Compose semantics:

   ```bash
   adb -s 127.0.0.1:5555 shell uiautomator dump /sdcard/window_dump.xml
   adb -s 127.0.0.1:5555 pull /sdcard/window_dump.xml /tmp/ui.xml
   ```

   Simulate interactions using coordinates parsed from `/tmp/ui.xml`:

   - Tap: `adb -s 127.0.0.1:5555 shell input tap <X> <Y>`
   - Text input: `adb -s 127.0.0.1:5555 shell input text "<TEXT>"`
   - Back navigation: `adb -s 127.0.0.1:5555 shell input keyevent 4`

4. **Screenshot capture** (for visual layout verification):

   ```bash
   mkdir -p .opencode/screenshots
   adb -s 127.0.0.1:5555 exec-out screencap -p > .opencode/screenshots/latest.png
   ```

### Phase 5: Cleanup & Reporting

1. Return focus to the OpenCode Mobile client so the user is not left inside the
   tested app:

   ```bash
   adb -s 127.0.0.1:5555 shell am start \
     -n io.github.eslamasabry.opencode_mobile/.MainActivity
   ```

   Fallback:

   ```bash
   adb -s 127.0.0.1:5555 shell monkey -p io.github.eslamasabry.opencode_mobile 1
   ```

2. Summarise the test run concisely:

   - **Build status:** pass/fail
   - **Runtime & logcat status:** clean / stack trace summary if fixed
   - **UI & flow verification:** which screens/actions were verified, and the path to
     `.opencode/screenshots/latest.png`

## 4. Strict Guardrails

- **Never** run `adb disconnect 127.0.0.1:5555` or `adb kill-server` unless
  `adb-auto` fails to recover a hung daemon.
- **Never** hardcode Wi-Fi LAN IPs (such as `10.x.x.x` or `192.168.x.x`); always use
  `127.0.0.1:5555`.
- **Never** uninstall the app or clear its data without explicit user confirmation.
  Prefer `install -r`; report signature/schema problems and ask first.
- Keep `.opencode/` in `.gitignore` so test screenshots do not pollute commits.
- Do not leave test apps, servers or ADB port-forwards running after verification.
