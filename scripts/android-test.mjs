#!/usr/bin/env node
//
// FleetPulse device tooling: pick an Android target and run device checks.
//
// Target policy (used by `target`, `smoke`, and `migration`):
//   1. Physical Android device already connected and authorized (USB or
//      Wireless Debugging) — preferred, so the laptop does not run an emulator.
//   2. An already-running emulator.
//   3. Otherwise boot the local AVD (default: $FLEETPULSE_AVD, a FleetPulse*
//      AVD, or the first AVD reported by `emulator -list-avds`).
//
// `--physical` requires a physical device; `--emulator` forces the emulator.
// Progress goes to stderr; `target` prints only the selected adb serial on
// stdout, e.g.:
//
//   export ANDROID_SERIAL="$(node scripts/android-test.mjs target)"
//   $env:ANDROID_SERIAL = node scripts/android-test.mjs target   # PowerShell
//
// Requires Node 18+ and the Android platform-tools + emulator on PATH or under
// ANDROID_HOME / ANDROID_SDK_ROOT / local.properties sdk.dir.
//
// Usage:
//   node scripts/android-test.mjs target   [--physical|--emulator] [--avd NAME] [--headless]
//   node scripts/android-test.mjs smoke    [--physical|--emulator] [--no-build] [--screenshot PATH]
//   node scripts/android-test.mjs migration [--emulator|--physical]
//   node scripts/android-test.mjs stop-emulator
//
// Common options: --avd NAME, --headless, --boot-timeout SECONDS.

import { spawn, spawnSync } from 'node:child_process';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
const APP_ID = 'com.fleetpulse.app';
const APK_REL = path.join('app', 'build', 'outputs', 'apk', 'debug', 'app-debug.apk');
const DEFAULT_BOOT_TIMEOUT_SEC = 240;

function log(message) {
  process.stderr.write(`[android-test] ${message}\n`);
}

function fail(message) {
  throw new Error(message);
}

function sleep(ms) {
  return new Promise((resolve) => setTimeout(resolve, ms));
}

function parseLocalProperties() {
  const file = path.join(ROOT, 'local.properties');
  if (!fs.existsSync(file)) return {};
  const values = {};
  for (const line of fs.readFileSync(file, 'utf8').split(/\r?\n/)) {
    const match = /^\s*([^#=:\s][^=:]*?)\s*[=:]\s*(.*)$/.exec(line);
    if (!match) continue;
    values[match[1].trim()] = match[2].trim().replace(/\\([:\\])/g, '$1');
  }
  return values;
}

function findSdkDir() {
  const local = parseLocalProperties();
  const home = process.env.USERPROFILE || process.env.HOME || '';
  const candidates = [
    process.env.ANDROID_HOME,
    process.env.ANDROID_SDK_ROOT,
    local['sdk.dir'],
    home && path.join(home, 'AppData', 'Local', 'Android', 'Sdk'),
    home && path.join(home, 'Library', 'Android', 'sdk'),
    home && path.join(home, 'Android', 'Sdk'),
  ].filter(Boolean);
  return candidates.find((dir) => fs.existsSync(dir)) || null;
}

const SDK_DIR = findSdkDir();

function sdkTool(subdir, name) {
  if (!SDK_DIR) return null;
  const exe = process.platform === 'win32' ? `${name}.exe` : name;
  const candidate = path.join(SDK_DIR, subdir, exe);
  return fs.existsSync(candidate) ? candidate : null;
}

function adbBin() {
  return sdkTool('platform-tools', 'adb') || 'adb';
}

function emulatorBin() {
  return sdkTool('emulator', 'emulator') || 'emulator';
}

function run(command, args, options = {}) {
  const result = spawnSync(command, args, {
    encoding: 'utf8',
    ...options,
  });
  if (result.error) {
    return { status: 127, stdout: '', stderr: result.error.message };
  }
  return {
    status: result.status ?? 1,
    stdout: result.stdout ?? '',
    stderr: result.stderr ?? '',
  };
}

function adb(serial, args, options = {}) {
  return run(adbBin(), ['-s', serial, ...args], options);
}

function listDevices() {
  const result = run(adbBin(), ['devices', '-l']);
  if (result.status !== 0 && !result.stdout) {
    fail(`adb is not usable (${result.stderr.trim() || 'not on PATH'}). Install Android platform-tools or set ANDROID_HOME.`);
  }
  const devices = [];
  for (const rawLine of result.stdout.split(/\r?\n/)) {
    const line = rawLine.trim();
    if (!line || line.startsWith('List of devices') || line.startsWith('*')) continue;
    const match = /^(\S+)\s+(\S+)(.*)$/.exec(line);
    if (!match) continue;
    const [, serial, state, rest] = match;
    const model = (/model:(\S+)/.exec(rest) || [])[1] || '';
    const isEmulator = /^emulator-\d+$/.test(serial);
    devices.push({ serial, state, model, isEmulator });
  }
  return devices;
}

function describe(device) {
  return `${device.serial}${device.model ? ` (${device.model})` : ''}`;
}

function listAvds() {
  const result = run(emulatorBin(), ['-list-avds']);
  if (result.status !== 0) {
    fail(`Could not list AVDs: ${result.stderr.trim() || 'emulator is not available'}`);
  }
  return result.stdout.split(/\r?\n/).map((line) => line.trim()).filter(Boolean);
}

function chooseAvd(explicitAvd) {
  if (explicitAvd) return explicitAvd;
  if (process.env.FLEETPULSE_AVD) return process.env.FLEETPULSE_AVD;
  const avds = listAvds();
  if (avds.length === 0) {
    fail('No Android Virtual Device exists. Create one in Android Studio Device Manager (or avdmanager), or connect a physical device.');
  }
  return avds.find((name) => /fleetpulse/i.test(name)) || avds[0];
}

async function bootEmulator({ avd, headless, bootTimeoutSec }) {
  const name = chooseAvd(avd);
  const before = new Set(listDevices().filter((d) => d.isEmulator).map((d) => d.serial));
  const args = ['-avd', name, '-no-snapshot-save', '-no-boot-anim', '-no-audio'];
  if (headless) args.push('-no-window');
  log(`no physical device attached; booting emulator AVD "${name}"${headless ? ' (headless)' : ''}...`);

  let child;
  try {
    child = spawn(emulatorBin(), args, { detached: true, stdio: 'ignore' });
  } catch (error) {
    fail(`Could not start emulator: ${error.message}`);
  }
  let spawnError = null;
  let earlyExit = null;
  child.once('error', (error) => {
    spawnError = error;
  });
  child.once('exit', (code, signal) => {
    earlyExit = signal || code;
  });
  child.unref();

  const deadline = Date.now() + bootTimeoutSec * 1000;
  let serial = null;
  let announced = false;
  while (Date.now() < deadline) {
    if (spawnError) fail(`Could not start emulator: ${spawnError.message}`);
    if (earlyExit !== null && earlyExit !== 0) {
      fail(`Emulator "${name}" exited before booting (${earlyExit}). Check the AVD and run emulator -avd "${name}" manually.`);
    }
    const emulators = listDevices().filter((d) => d.isEmulator);
    const fresh = emulators.find((d) => !before.has(d.serial));
    const target = fresh || emulators.find((d) => d.serial === serial);
    if (target) {
      serial = target.serial;
      if (!announced) {
        log(`waiting for ${serial} to finish booting...`);
        announced = true;
      }
      if (target.state === 'device') {
        const booted = adb(serial, ['shell', 'getprop', 'sys.boot_completed']).stdout.trim();
        const packageManager = adb(serial, ['shell', 'pm', 'path', 'android']).stdout.trim();
        if (booted === '1' && packageManager.startsWith('package:')) {
          log(`emulator ${serial} is ready.`);
          return { kind: 'emulator', serial, model: target.model, bootedEmulator: true, avd: name };
        }
      }
    }
    await sleep(2000);
  }
  fail(
    `Timed out after ${bootTimeoutSec}s waiting for emulator AVD "${name}" to boot. ` +
      `Start it manually (emulator -avd "${name}") or raise --boot-timeout.`,
  );
}

async function selectTarget({ mode = 'auto', avd, headless = false, bootTimeoutSec = DEFAULT_BOOT_TIMEOUT_SEC }) {
  const devices = listDevices();
  const ready = devices.filter((d) => d.state === 'device');
  const physical = ready.filter((d) => !d.isEmulator);
  const emulators = ready.filter((d) => d.isEmulator);
  const unavailable = devices.filter((d) => d.state !== 'device');

  if (mode === 'physical') {
    if (physical.length === 0) {
      const detail = unavailable.length
        ? ` (found ${unavailable.map((d) => `${d.serial}: ${d.state}`).join(', ')})`
        : '';
      fail(`No authorized physical Android device is attached${detail}. Connect it with USB debugging or Wireless Debugging, or run with --emulator.`);
    }
    log(`using physical device ${describe(physical[0])}`);
    return { kind: 'physical', ...physical[0] };
  }

  if (mode === 'auto' && physical.length > 0) {
    if (unavailable.length) {
      log(`ignoring offline/unauthorized device(s): ${unavailable.map((d) => `${d.serial}: ${d.state}`).join(', ')}`);
    }
    log(`using physical device ${describe(physical[0])} (emulator stays off)`);
    return { kind: 'physical', ...physical[0] };
  }

  if (mode !== 'emulator' && emulators.length > 0) {
    log(`using running emulator ${describe(emulators[0])}`);
    return { kind: 'emulator', ...emulators[0] };
  }
  if (mode === 'emulator' && emulators.length > 0) {
    log(`using running emulator ${describe(emulators[0])}`);
    return { kind: 'emulator', ...emulators[0] };
  }

  if (mode === 'physical') {
    fail('No authorized physical Android device is attached.');
  }

  return bootEmulator({ avd, headless, bootTimeoutSec });
}

function parseArgs(argv) {
  const options = {
    mode: 'auto',
    headless: false,
    noBuild: false,
    avd: undefined,
    screenshot: undefined,
    bootTimeoutSec: DEFAULT_BOOT_TIMEOUT_SEC,
    help: false,
    positional: [],
  };
  for (let i = 0; i < argv.length; i += 1) {
    const arg = argv[i];
    if (arg === '--physical') options.mode = 'physical';
    else if (arg === '--emulator') options.mode = 'emulator';
    else if (arg === '--headless') options.headless = true;
    else if (arg === '--no-build') options.noBuild = true;
    else if (arg === '--avd') options.avd = argv[++i];
    else if (arg === '--screenshot') options.screenshot = argv[++i];
    else if (arg === '--boot-timeout') options.bootTimeoutSec = Number(argv[++i]);
    else if (arg === '--help' || arg === '-h') options.help = true;
    else if (arg.startsWith('-')) fail(`Unknown option: ${arg}`);
    else options.positional.push(arg);
  }
  if (options.avd === undefined && argv.includes('--avd')) fail('--avd needs a value.');
  if (options.screenshot === undefined && argv.includes('--screenshot')) fail('--screenshot needs a path.');
  if (!Number.isFinite(options.bootTimeoutSec) || options.bootTimeoutSec <= 0) fail('--boot-timeout must be a positive number of seconds.');
  return options;
}

function help() {
  process.stdout.write(`FleetPulse Android device tooling (Node 18+)

Usage:
  node scripts/android-test.mjs target   [--physical|--emulator] [--avd NAME] [--headless]
  node scripts/android-test.mjs smoke    [--physical|--emulator] [--no-build] [--screenshot PATH]
  node scripts/android-test.mjs migration [--emulator|--physical]
  node scripts/android-test.mjs stop-emulator

Target policy (hybrid: phone when available, emulator otherwise):
  auto (default)  connected physical device first, else running emulator, else boot an AVD
  --physical      require a physical device; never boot an emulator
  --emulator      force the emulator (running one is reused, otherwise an AVD is booted)

Options:
  --avd NAME          AVD to boot (default: $FLEETPULSE_AVD, a FleetPulse* AVD, or the first AVD)
  --headless          boot the emulator with -no-window
  --boot-timeout SEC  emulator boot timeout (default ${DEFAULT_BOOT_TIMEOUT_SEC})
  --no-build          smoke: reuse the existing debug APK
  --screenshot PATH   smoke: also save a PNG of the launched screen
  --help              show this help

Examples:
  node scripts/android-test.mjs target
  node scripts/android-test.mjs smoke --screenshot .opencode/screenshots/latest.png
  node scripts/android-test.mjs migration --emulator
`);
}

function gradleBin() {
  return process.platform === 'win32' ? 'gradlew.bat' : './gradlew';
}

function javaMajor(javaHome) {
  if (!javaHome) return null;
  const exe = path.join(javaHome, 'bin', process.platform === 'win32' ? 'java.exe' : 'java');
  if (!fs.existsSync(exe)) return null;
  try {
    const release = fs.readFileSync(path.join(javaHome, 'release'), 'utf8');
    const version = (/JAVA_VERSION="([^"]+)"/.exec(release) || [])[1] || '';
    if (version.startsWith('1.')) return Number(version.split('.')[1]);
    return Number(version.split('.')[0]) || null;
  } catch {
    return null;
  }
}

function findJavaHome() {
  // Gradle 8.9 / AGP 8.7.3 are tested with JDK 17 and run on 17-22; newer
  // default JDKs on PATH (25/27) fail before Gradle reads its own properties.
  const current = process.env.JAVA_HOME;
  const currentMajor = javaMajor(current);
  if (currentMajor !== null && currentMajor >= 17 && currentMajor <= 22) return current;

  const home = process.env.USERPROFILE || process.env.HOME || '';
  const programFiles = [process.env.ProgramFiles, process.env['ProgramFiles(x86)']].filter(Boolean);
  const candidates = [];
  const addGlob = (base, pattern) => {
    if (!base || !fs.existsSync(base)) return;
    for (const entry of fs.readdirSync(base, { withFileTypes: true })) {
      if (entry.isDirectory() && pattern.test(entry.name)) candidates.push(path.join(base, entry.name));
    }
  };
  addGlob(path.join(home, 'jdks'), /17/);
  addGlob(path.join(home, '.jdks'), /17/);
  for (const dir of programFiles) {
    for (const vendor of ['Eclipse Adoptium', 'Java', 'Microsoft', 'Zulu', 'BellSoft', 'Amazon Corretto', 'AdoptOpenJDK']) {
      addGlob(path.join(dir, vendor), /17/);
    }
  }
  addGlob('/usr/lib/jvm', /17/);
  addGlob('/Library/Java/JavaVirtualMachines', /17/);
  for (const candidate of candidates) {
    const major = javaMajor(candidate);
    if (major === 17) return candidate;
  }
  return current || null;
}

async function waitForForeground(serial, timeoutMs) {
  const deadline = Date.now() + timeoutMs;
  while (Date.now() < deadline) {
    const dump = adb(serial, ['shell', 'dumpsys', 'activity', 'activities']).stdout;
    if (new RegExp(`(?:topResumedActivity|mResumedActivity).*${APP_ID.replace(/\./g, '\\.')}/`).test(dump)) {
      return true;
    }
    await sleep(1000);
  }
  log(`warning: ${APP_ID} was not reported as the resumed activity within ${Math.round(timeoutMs / 1000)}s; continuing with the crash check.`);
  return false;
}

function runGradle(args, { serial, stdio = 'inherit' } = {}) {
  const env = { ...process.env };
  if (serial) env.ANDROID_SERIAL = serial;
  const javaHome = findJavaHome();
  if (javaHome) {
    if (!process.env.JAVA_HOME || process.env.JAVA_HOME !== javaHome) {
      log(`using JDK at ${javaHome}`);
    }
    env.JAVA_HOME = javaHome;
    const pathKey = Object.keys(env).find((key) => key.toLowerCase() === 'path') || 'PATH';
    env[pathKey] = `${path.join(javaHome, 'bin')}${path.delimiter}${env[pathKey] || ''}`;
  } else {
    log('warning: no JDK 17 found (set JAVA_HOME); Gradle may fail on a newer default Java.');
  }
  const command = process.platform === 'win32' ? process.env.ComSpec || 'cmd.exe' : './gradlew';
  const commandArgs = process.platform === 'win32' ? ['/d', '/s', '/c', `gradlew.bat ${args.join(' ')}`] : args;
  log(`running ${gradleBin()} ${args.join(' ')}${serial ? ` (ANDROID_SERIAL=${serial})` : ''}`);
  const result = spawnSync(command, commandArgs, {
    cwd: ROOT,
    env,
    stdio,
  });
  if (result.error) fail(`Could not run Gradle: ${result.error.message}`);
  return result.status ?? 1;
}

async function cmdTarget(options) {
  const target = await selectTarget(options);
  process.stdout.write(`${target.serial}\n`);
}

async function cmdSmoke(options) {
  if (!options.noBuild) {
    const buildStatus = runGradle([':app:assembleDebug']);
    if (buildStatus !== 0) fail('Gradle assembleDebug failed; not installing.');
  }
  const apk = path.join(ROOT, APK_REL);
  if (!fs.existsSync(apk)) fail(`Debug APK not found at ${APK_REL}. Build it first (node scripts/android-test.mjs smoke without --no-build).`);

  const target = await selectTarget(options);
  const serial = target.serial;
  log(`installing ${APK_REL} on ${serial} with install -r (keeps app data)...`);
  const install = adb(serial, ['install', '-r', apk]);
  if (install.status !== 0) {
    const output = `${install.stdout}\n${install.stderr}`.trim();
    process.stderr.write(`${output}\n`);
    if (/INSTALL_FAILED_UPDATE_INCOMPATIBLE|INSTALL_PARSE_FAILED_NO_CERTIFICATES|signatures do not match/i.test(output)) {
      process.stderr.write(
        '\n[android-test] Signature mismatch: the installed app was signed with a different key, and this script will NOT uninstall it (that deletes local app data).\n' +
          '  Options: use --emulator, install a build signed with the same key, or copy the matching keystore first.\n' +
          '  If already uninstalled on the primary user, check other Android users/profiles\n' +
          '  (adb shell pm list users; adb shell dumpsys package com.fleetpulse.app) — a copy there still enforces the old signature.\n' +
          '  See docs/DEVELOPMENT.md#hybrid-device-workflow-phone-when-available-emulator-otherwise.\n',
      );
    }
    fail(`adb install -r failed on ${serial}.`);
  }

  log('clearing logcat and launching the launcher activity...');
  adb(serial, ['logcat', '-c']);
  const launch = adb(serial, ['shell', 'monkey', '-p', APP_ID, '-c', 'android.intent.category.LAUNCHER', '1']);
  if (launch.status !== 0) {
    process.stderr.write(`${launch.stdout}\n${launch.stderr}\n`);
    fail(`Could not launch ${APP_ID} on ${serial}.`);
  }
  await waitForForeground(serial, 20000);
  await sleep(3000);

  const logs = adb(serial, ['logcat', '-d', '-s', 'AndroidRuntime:E', '*:F']);
  const crashLines = logs.stdout
    .split(/\r?\n/)
    .filter((line) => /FATAL EXCEPTION|ANR in com\.fleetpulse\.app|Process: com\.fleetpulse\.app.*died/i.test(line));

  let screenshotPath = null;
  if (options.screenshot) {
    screenshotPath = path.resolve(ROOT, options.screenshot);
    fs.mkdirSync(path.dirname(screenshotPath), { recursive: true });
    const shot = spawnSync(adbBin(), ['-s', serial, 'exec-out', 'screencap', '-p'], { maxBuffer: 64 * 1024 * 1024 });
    if (shot.status !== 0 || !shot.stdout || shot.stdout.length === 0) {
      process.stderr.write(`${shot.stderr ? shot.stderr.toString() : ''}\n`);
      fail('Screenshot capture failed.');
    }
    fs.writeFileSync(screenshotPath, shot.stdout);
  }

  console.log('Smoke test summary:');
  console.log(`  Target:   ${target.kind}${target.bootedEmulator ? ` (booted AVD ${target.avd})` : ''} — ${serial}${target.model ? ` (${target.model})` : ''}`);
  console.log(`  Install:  pass (install -r)`);
  console.log(`  Launch:   pass (${APP_ID})`);
  console.log(`  Crash:    ${crashLines.length === 0 ? 'clean — no FATAL EXCEPTION/ANR for ' + APP_ID : `FAIL — ${crashLines.length} fatal/ANR line(s)`}`);
  if (screenshotPath) console.log(`  Shot:     ${path.relative(ROOT, screenshotPath)}`);
  if (crashLines.length > 0) {
    process.stderr.write(`${crashLines.join('\n')}\n`);
    fail('Crash detected after launch.');
  }
}

async function cmdMigration(options) {
  if (options.mode === 'auto') options.mode = 'emulator';
  if (options.mode === 'physical') {
    log('warning: connectedDebugAndroidTest can leave the device without local app data if Gradle cleanup uninstalls the app; prefer --emulator unless you accept that.');
  }
  const target = await selectTarget(options);
  const status = runGradle(
    [
      ':app:connectedDebugAndroidTest',
      '-Pandroid.testInstrumentationRunnerArguments.class=com.fleetpulse.app.data.db.MigrationTest',
    ],
    { serial: target.serial },
  );
  if (status !== 0) fail('Instrumented MigrationTest failed.');
  console.log(`MigrationTest passed on ${target.kind} ${target.serial}.`);
}

async function cmdStopEmulator() {
  const emulators = listDevices().filter((d) => d.isEmulator);
  if (emulators.length === 0) {
    console.log('No running emulator to stop.');
    return;
  }
  for (const emulator of emulators) {
    log(`stopping emulator ${emulator.serial}...`);
    adb(emulator.serial, ['emu', 'kill']);
  }
  const stopDeadline = Date.now() + 30000;
  let remaining = [];
  do {
    remaining = listDevices().filter((d) => d.isEmulator);
    if (remaining.length === 0) break;
    await sleep(1000);
  } while (Date.now() < stopDeadline);
  if (remaining.length > 0) {
    log(`warning: still listed after 30s: ${remaining.map((d) => d.serial).join(', ')}`);
    process.exitCode = 1;
    return;
  }
  console.log(`Stopped: ${emulators.map((d) => d.serial).join(', ')}`);
}

async function main() {
  const argv = process.argv.slice(2);
  let command = argv[0] && !argv[0].startsWith('-') ? argv[0] : 'target';
  const rest = argv[0] && !argv[0].startsWith('-') ? argv.slice(1) : argv;
  if (command === '--help' || command === '-h') command = 'help';
  const options = parseArgs(rest);
  if (options.help || command === 'help') {
    help();
    return;
  }
  switch (command) {
    case 'target':
      await cmdTarget(options);
      break;
    case 'smoke':
      await cmdSmoke(options);
      break;
    case 'migration':
      await cmdMigration(options);
      break;
    case 'stop-emulator':
      await cmdStopEmulator();
      break;
    default:
      fail(`Unknown command "${command}". Run: node scripts/android-test.mjs --help`);
  }
}

main().catch((error) => {
  process.stderr.write(`[android-test] error: ${error.message}\n`);
  process.exitCode = 1;
});
