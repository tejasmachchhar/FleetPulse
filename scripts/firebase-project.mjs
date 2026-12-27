#!/usr/bin/env node
//
// FleetPulse Firebase project tooling.
//
// Wraps the project-local Firebase CLI (firebase-tools 13.35.1) for the
// Firebase work that is easy to get wrong by hand:
//   - resolve the project and Android app (com.fleetpulse.app) from the
//     gitignored app/google-services.json; no .firebaserc or secrets are
//     committed
//   - compute SHA-1/SHA-256 certificate fingerprints from the local debug or
//     release keystore (or a built APK) and compare/add them with the official
//     `firebase apps:android:sha:list|create` commands (idempotent)
//   - refresh app/google-services.json after fingerprints change so Google
//     sign-in includes the new Android OAuth clients
//   - deploy firestore.rules + firestore.indexes.json
//
// Usage:
//   node scripts/firebase-project.mjs status [--project ID] [--app-id ID] [--config FILE]
//   node scripts/firebase-project.mjs fingerprints [--local] [--add] [--dry-run]
//       [--target all|debug|release|apk] [--apk FILE] [--refresh-config]
//       [--project ID] [--app-id ID] [--config FILE]
//   node scripts/firebase-project.mjs refresh-config [--project ID] [--app-id ID] [--config FILE]
//   node scripts/firebase-project.mjs deploy-rules [--project ID] [--config FILE]
//   node scripts/firebase-project.mjs --help
//
// The script never prints google-services.json contents, keystore passwords, or
// Firebase tokens. Authentication is delegated to `firebase login` / the
// Firebase CLI's own credential store; sign in once with `npm run firebase:login`.

import { spawnSync } from 'node:child_process';
import crypto from 'node:crypto';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
const PACKAGE_NAME = 'com.fleetpulse.app';
const DEFAULT_CONFIG_REL = path.join('app', 'google-services.json');
const DEBUG_KS_REL = path.join('.android', 'debug.keystore');
const DEBUG_APK_REL = path.join('app', 'build', 'outputs', 'apk', 'debug', 'app-debug.apk');
const RELEASE_APK_REL = path.join('app', 'build', 'outputs', 'apk', 'release', 'app-release.apk');
const RELEASE_ENV = [
  'FLEETPULSE_KEYSTORE_FILE',
  'FLEETPULSE_KEY_ALIAS',
  'FLEETPULSE_KEYSTORE_PASSWORD',
];
const KEYTOOL_PASSWORD_ENV = 'FLEETPULSE_KEYTOOL_STOREPASS';
const FIREBASE_TIMEOUT_MS = 180_000;
const DEPLOY_TIMEOUT_MS = 600_000;

function fail(message) {
  throw new Error(message);
}

function safeCliText(value, maxLength = 240) {
  const text = String(value || '')
    .replace(/\x1b\[[0-9;]*m/g, '')
    .split(/\r?\n/)
    .map((line) => line.trim())
    .filter(Boolean)
    .slice(0, 3)
    .join(' | ');
  return text.length > maxLength ? `${text.slice(0, maxLength - 3)}...` : text;
}

function relPath(filePath) {
  const relative = path.relative(ROOT, filePath);
  return relative && !relative.startsWith('..') ? relative : filePath;
}

function rootPath(...parts) {
  return path.join(ROOT, ...parts);
}

function parseLocalProperties() {
  const file = rootPath('local.properties');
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
  const home = os.homedir();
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

function compareVersions(left, right) {
  const a = String(left).split(/[.-]/).map((part) => Number.parseInt(part, 10) || 0);
  const b = String(right).split(/[.-]/).map((part) => Number.parseInt(part, 10) || 0);
  const length = Math.max(a.length, b.length);
  for (let index = 0; index < length; index += 1) {
    const diff = (a[index] || 0) - (b[index] || 0);
    if (diff !== 0) return diff;
  }
  return 0;
}

function javaTool(name) {
  const exe = process.platform === 'win32' ? `${name}.exe` : name;
  if (process.env.JAVA_HOME) {
    const candidate = path.join(process.env.JAVA_HOME, 'bin', exe);
    if (fs.existsSync(candidate)) return candidate;
  }
  return exe;
}

function findFirebaseCli() {
  const candidates = [
    rootPath('node_modules', 'firebase-tools', 'lib', 'bin', 'firebase.js'),
    rootPath('firestore-tests', 'node_modules', 'firebase-tools', 'lib', 'bin', 'firebase.js'),
  ];
  const found = candidates.find((candidate) => fs.existsSync(candidate));
  if (!found) {
    fail('Firebase CLI is not installed. Run `npm install --no-audit --no-fund` in the repository root, then retry.');
  }
  return found;
}

function firebaseVersion(cliPath) {
  const result = spawnSync(process.execPath, [cliPath, '--version'], {
    cwd: ROOT,
    encoding: 'utf8',
    timeout: 30_000,
    windowsHide: true,
  });
  if (result.error || result.status !== 0) return 'unknown';
  return safeCliText(result.stdout) || 'unknown';
}

function runFirebase(args, options = {}) {
  const cliPath = findFirebaseCli();
  const result = spawnSync(process.execPath, [cliPath, ...args], {
    cwd: ROOT,
    env: { ...process.env, ...(options.env || {}) },
    encoding: 'utf8',
    stdio: options.inherit ? 'inherit' : 'pipe',
    timeout: options.timeout ?? FIREBASE_TIMEOUT_MS,
    windowsHide: true,
  });
  if (result.error) {
    if (result.error.code === 'ETIMEDOUT') {
      fail(`Firebase CLI timed out after ${Math.round((options.timeout ?? FIREBASE_TIMEOUT_MS) / 1000)}s.`);
    }
    fail(`Firebase CLI failed to start: ${result.error.message}`);
  }
  return result;
}

function parseFirebaseJson(stdout) {
  const text = String(stdout || '').trim();
  if (!text) return null;
  try {
    return JSON.parse(text);
  } catch {
    // The CLI occasionally prints a notice before the JSON payload.
  }
  const firstBrace = text.indexOf('{');
  const lastBrace = text.lastIndexOf('}');
  if (firstBrace >= 0 && lastBrace > firstBrace) {
    try {
      return JSON.parse(text.slice(firstBrace, lastBrace + 1));
    } catch {
      return null;
    }
  }
  return null;
}

function runFirebaseJson(args, options = {}) {
  const result = runFirebase(['--json', ...args], options);
  const parsed = parseFirebaseJson(result.stdout);
  if (parsed && parsed.status === 'error') {
    const message = String(parsed.error || 'Firebase CLI command failed.');
    const error = new Error(message);
    if (/authenticate|firebase login/i.test(message)) error.isAuthError = true;
    throw error;
  }
  if (result.status !== 0) {
    const detail = safeCliText(result.stderr || result.stdout);
    const error = new Error(`Firebase CLI exited with code ${result.status}${detail ? `: ${detail}` : '.'}`);
    if (/authenticate|firebase login/i.test(detail)) error.isAuthError = true;
    throw error;
  }
  if (!parsed) {
    fail(`Firebase CLI returned unexpected output: ${safeCliText(result.stdout) || '(empty)'}`);
  }
  return parsed.result;
}

function authState() {
  if (process.env.FIREBASE_TOKEN) return { signedIn: true, via: 'FIREBASE_TOKEN' };
  if (process.env.GOOGLE_APPLICATION_CREDENTIALS) {
    return { signedIn: true, via: 'GOOGLE_APPLICATION_CREDENTIALS' };
  }
  const result = spawnSync(process.execPath, [findFirebaseCli(), 'login:list'], {
    cwd: ROOT,
    encoding: 'utf8',
    timeout: 30_000,
    windowsHide: true,
  });
  if (result.error) return { signedIn: false, via: 'firebase login' };
  const output = `${result.stdout || ''}\n${result.stderr || ''}`;
  if (/No authorized accounts/i.test(output)) return { signedIn: false, via: 'firebase login' };
  return {
    signedIn: result.status === 0 && /Logged in as/i.test(output),
    via: 'firebase login',
  };
}

function missingAuthError() {
  const error = new Error('Firebase CLI is not signed in.');
  error.isAuthError = true;
  return error;
}

function configPathFor(opts) {
  return opts.config ? path.resolve(process.cwd(), opts.config) : rootPath(DEFAULT_CONFIG_REL);
}

function readGoogleServices(configPath) {
  if (!fs.existsSync(configPath)) return null;
  let data;
  try {
    data = JSON.parse(fs.readFileSync(configPath, 'utf8'));
  } catch (error) {
    fail(`Could not parse ${relPath(configPath)}: ${error.message}`);
  }
  const clients = Array.isArray(data.client) ? data.client : [];
  const client =
    clients.find(
      (entry) => entry.client_info?.android_client_info?.package_name === PACKAGE_NAME,
    ) || clients[0] || null;
  const oauthClients = clients.flatMap((entry) =>
    Array.isArray(entry.oauth_client) ? entry.oauth_client : [],
  );
  return {
    projectId: data.project_info?.project_id || null,
    appId: client?.client_info?.mobilesdk_app_id || null,
    packageName: client?.client_info?.android_client_info?.package_name || null,
    clientCount: clients.length,
    oauthClientCount: oauthClients.length,
    hasWebClient: oauthClients.some((entry) => entry.client_type === 3),
  };
}

function readFirebaseRc() {
  const file = rootPath('.firebaserc');
  if (!fs.existsSync(file)) return null;
  try {
    const data = JSON.parse(fs.readFileSync(file, 'utf8'));
    return data.projects?.default || null;
  } catch {
    return null;
  }
}

function resolveProjectId(opts, config) {
  const projectId =
    opts.project || process.env.FIREBASE_PROJECT || config?.projectId || readFirebaseRc();
  if (!projectId) {
    fail(
      'Could not determine the Firebase project id. Keep app/google-services.json in place ' +
        '(gitignored), set FIREBASE_PROJECT, or pass --project <projectId>.',
    );
  }
  return projectId;
}

async function resolveAndroidAppId(opts, config, projectId) {
  if (opts.appId) return opts.appId;
  if (config?.appId && (!config.packageName || config.packageName === PACKAGE_NAME)) {
    return config.appId;
  }
  const result = await runFirebaseJson(['--project', projectId, 'apps:list', 'ANDROID']);
  const apps = Array.isArray(result) ? result : [];
  const match =
    apps.find((app) => app.packageName === PACKAGE_NAME) ||
    (apps.length === 1 ? apps[0] : null);
  if (!match?.appId) {
    fail(
      `Could not determine the Android app id for ${PACKAGE_NAME} in project ${projectId}. ` +
        'Pass --app-id <appId> or check `firebase apps:list ANDROID --project ' +
        `${projectId}\`.`,
    );
  }
  return match.appId;
}

function normalizeHash(hash) {
  return String(hash || '')
    .replace(/[^0-9a-fA-F]/g, '')
    .toUpperCase();
}

function formatHash(hash) {
  return normalizeHash(hash).replace(/(..)(?=.)/g, '$1:');
}

function fingerprintsFromKeystore({ label, file, alias, storePassword }) {
  if (!file || !fs.existsSync(file)) {
    fail(`${label}: keystore not found${file ? ` at ${file}` : ''}.`);
  }
  if (!alias) fail(`${label}: key alias is not configured.`);
  if (!storePassword) fail(`${label}: keystore password is not available.`);
  const result = spawnSync(
    javaTool('keytool'),
    [
      '-exportcert',
      '-rfc',
      '-alias',
      alias,
      '-keystore',
      file,
      '-storepass:env',
      KEYTOOL_PASSWORD_ENV,
    ],
    {
      encoding: 'utf8',
      env: { ...process.env, [KEYTOOL_PASSWORD_ENV]: storePassword },
      timeout: 60_000,
      windowsHide: true,
    },
  );
  if (result.error) {
    fail(`${label}: could not run keytool (${result.error.message}). Is a JDK installed?`);
  }
  if (result.status !== 0) {
    fail(
      `${label}: keytool could not read alias "${alias}" from ${file}: ` +
        safeCliText(result.stderr || result.stdout),
    );
  }
  const match = /-----BEGIN CERTIFICATE-----([\s\S]+?)-----END CERTIFICATE-----/.exec(
    result.stdout || '',
  );
  if (!match) fail(`${label}: keytool did not return a certificate for alias "${alias}".`);
  const der = Buffer.from(match[1].replace(/\s+/g, ''), 'base64');
  return {
    sha1: crypto.createHash('sha1').update(der).digest('hex').toUpperCase(),
    sha256: crypto.createHash('sha256').update(der).digest('hex').toUpperCase(),
  };
}

function findApksignerJar() {
  const sdkDir = findSdkDir();
  if (!sdkDir) return null;
  const buildTools = path.join(sdkDir, 'build-tools');
  if (!fs.existsSync(buildTools)) return null;
  const versions = fs
    .readdirSync(buildTools)
    .filter((version) =>
      fs.existsSync(path.join(buildTools, version, 'lib', 'apksigner.jar')),
    )
    .sort((left, right) => compareVersions(right, left));
  return versions.length
    ? path.join(buildTools, versions[0], 'lib', 'apksigner.jar')
    : null;
}

function fingerprintsFromApk(label, apkPath) {
  const absolute = path.resolve(apkPath);
  if (!fs.existsSync(absolute)) fail(`${label}: APK not found at ${apkPath}.`);
  const jar = findApksignerJar();
  if (!jar) {
    fail(
      `${label}: could not find Android build-tools apksigner.jar. Set ANDROID_HOME / ` +
        'ANDROID_SDK_ROOT or local.properties sdk.dir to an SDK with build-tools installed.',
    );
  }
  const result = spawnSync(
    javaTool('java'),
    ['-jar', jar, 'verify', '--print-certs', absolute],
    { encoding: 'utf8', timeout: 120_000, windowsHide: true },
  );
  if (result.error) {
    fail(`${label}: could not run apksigner (${result.error.message}). Is Java installed?`);
  }
  if (result.status !== 0) {
    fail(
      `${label}: apksigner could not read ${apkPath}: ` +
        safeCliText(result.stderr || result.stdout),
    );
  }
  const output = result.stdout || '';
  const sha1 = /Signer #1 certificate SHA-1 digest:\s*([0-9a-fA-F]{40})/.exec(output);
  const sha256 = /Signer #1 certificate SHA-256 digest:\s*([0-9a-fA-F]{64})/.exec(output);
  if (!sha1 || !sha256) {
    fail(`${label}: could not read SHA-1/SHA-256 from ${apkPath}. Is the APK signed?`);
  }
  return { sha1: sha1[1].toUpperCase(), sha256: sha256[1].toUpperCase() };
}

function collectCertificates(opts) {
  const targets = opts.target
    ? opts.target === 'all'
      ? ['debug', 'release']
      : [opts.target]
    : opts.apk
      ? ['apk']
      : ['debug', 'release'];
  const certificates = [];
  const notes = [];
  const addKeystore = (label, file, alias, password, strict) => {
    try {
      certificates.push({
        label,
        ...fingerprintsFromKeystore({ label, file, alias, storePassword: password }),
      });
    } catch (error) {
      if (strict) throw error;
      notes.push(error.message);
    }
  };
  const addApk = (label, apkPath, strict) => {
    if (!fs.existsSync(apkPath)) {
      if (strict) fail(`${label}: APK not found at ${apkPath}.`);
      return;
    }
    try {
      certificates.push({ label, ...fingerprintsFromApk(label, apkPath) });
    } catch (error) {
      if (strict) throw error;
      notes.push(error.message);
    }
  };

  if (targets.includes('debug')) {
    const debugKeystore = path.join(os.homedir(), DEBUG_KS_REL);
    if (fs.existsSync(debugKeystore)) {
      addKeystore('debug keystore', debugKeystore, 'androiddebugkey', 'android', false);
    } else {
      notes.push(`debug keystore not found at ${debugKeystore}`);
    }
    addApk('debug APK', rootPath(DEBUG_APK_REL), false);
  }

  if (targets.includes('release')) {
    const [keystore, alias, password] = RELEASE_ENV.map((name) => process.env[name]);
    if (keystore && alias && password) {
      addKeystore('release keystore', keystore, alias, password, false);
    } else {
      const missing = RELEASE_ENV.filter((name) => !process.env[name]);
      notes.push(`release keystore not configured (missing ${missing.join(', ')})`);
    }
    addApk('release APK', rootPath(RELEASE_APK_REL), false);
  }

  if (targets.includes('apk')) {
    const apk = opts.apk ? path.resolve(process.cwd(), opts.apk) : rootPath(DEBUG_APK_REL);
    addApk(opts.apk ? `APK ${relPath(apk)}` : 'debug APK', apk, true);
  } else if (opts.apk) {
    const apk = path.resolve(process.cwd(), opts.apk);
    addApk(`APK ${relPath(apk)}`, apk, true);
  }

  if (certificates.length === 0) {
    const detail = notes.length ? ` (${notes.join('; ')})` : '';
    fail(`No local certificates found${detail}.`);
  }
  return { certificates, notes };
}

function buildFingerprintRows(certificates) {
  const rows = new Map();
  for (const certificate of certificates) {
    for (const [type, hex] of [
      ['SHA-1', certificate.sha1],
      ['SHA-256', certificate.sha256],
    ]) {
      const key = `${type}:${hex}`;
      const row = rows.get(key) || { type, hex, sources: [] };
      if (!row.sources.includes(certificate.label)) row.sources.push(certificate.label);
      rows.set(key, row);
    }
  }
  return [...rows.values()].sort(
    (left, right) => left.type.localeCompare(right.type) || left.hex.localeCompare(right.hex),
  );
}

function printFingerprintTable(rows, registered) {
  const headers = ['SOURCE', 'TYPE', 'FINGERPRINT'];
  if (registered) headers.push('REGISTERED');
  const data = rows.map((row) => {
    const cells = [row.sources.join(', '), row.type, formatHash(row.hex)];
    if (registered) cells.push(registered.has(row.hex) ? 'yes' : 'no');
    return cells;
  });
  const widths = headers.map((header, index) =>
    Math.max(header.length, ...data.map((cells) => cells[index].length)),
  );
  const format = (cells) =>
    cells
      .map((cell, index) =>
        index === cells.length - 1 ? cell : cell.padEnd(widths[index]),
      )
      .join('  ')
      .trimEnd();
  console.log(format(headers));
  console.log(widths.map((width) => '-'.repeat(width)).join('  '));
  for (const cells of data) console.log(format(cells));
}

async function listRegisteredFingerprints(projectId, appId) {
  const result = await runFirebaseJson([
    '--project',
    projectId,
    'apps:android:sha:list',
    appId,
  ]);
  const entries = Array.isArray(result) ? result : [];
  return entries
    .map((entry) => normalizeHash(entry?.shaHash))
    .filter((hash) => hash.length === 40 || hash.length === 64);
}

async function createFingerprint(projectId, appId, row) {
  await runFirebaseJson([
    '--project',
    projectId,
    'apps:android:sha:create',
    appId,
    row.hex.toLowerCase(),
  ]);
}

async function commandFingerprints(opts) {
  const { certificates, notes } = collectCertificates(opts);
  for (const note of notes) console.error(`note: ${note}`);
  const rows = buildFingerprintRows(certificates);

  if (opts.local) {
    printFingerprintTable(rows);
    console.log('\nLocal-only check: remote registration status was not requested.');
    return;
  }

  const configPath = configPathFor(opts);
  const config = readGoogleServices(configPath);
  const projectId = resolveProjectId(opts, config);
  const appId = await resolveAndroidAppId(opts, config, projectId);
  const registeredList = await listRegisteredFingerprints(projectId, appId);
  const registered = new Set(registeredList);
  printFingerprintTable(rows, registered);

  const missing = rows.filter((row) => !registered.has(row.hex));
  if (missing.length === 0) {
    console.log(
      `\nAll ${rows.length} local fingerprint(s) are already registered for ` +
        `${PACKAGE_NAME} in ${projectId}.`,
    );
    return;
  }
  if (!opts.add) {
    console.log(
      `\n${missing.length} local fingerprint(s) are not registered. Add them with:\n` +
        '  npm run firebase:fingerprints:add',
    );
    return;
  }
  if (opts.dryRun) {
    for (const row of missing) {
      console.log(
        `Would add ${row.type} ${formatHash(row.hex)} (${row.sources.join(', ')})`,
      );
    }
    return;
  }

  for (const row of missing) {
    await createFingerprint(projectId, appId, row);
    console.log(`Added ${row.type} ${formatHash(row.hex)}`);
  }

  let confirmed = new Set();
  for (let attempt = 0; attempt < 3; attempt += 1) {
    if (attempt > 0) {
      await new Promise((resolve) => setTimeout(resolve, 1_500));
    }
    confirmed = new Set(await listRegisteredFingerprints(projectId, appId));
    if (rows.every((row) => confirmed.has(row.hex))) break;
  }
  if (!rows.every((row) => confirmed.has(row.hex))) {
    const missingAfter = rows.filter((row) => !confirmed.has(row.hex));
    fail(
      `Firebase did not list the newly created fingerprint(s): ` +
        missingAfter.map((row) => formatHash(row.hex)).join(', '),
    );
  }
  console.log(
    `\nVerified all ${rows.length} local fingerprint(s) are registered for ` +
      `${PACKAGE_NAME} in ${projectId}.`,
  );

  if (opts.refreshConfig) {
    await commandRefreshConfig({ ...opts, project: projectId, appId });
  } else {
    console.log(
      'Refresh app/google-services.json so Google sign-in includes the new Android ' +
        'OAuth client:\n  npm run firebase:config:refresh',
    );
  }
}

async function commandRefreshConfig(opts) {
  const configPath = configPathFor(opts);
  const config = readGoogleServices(configPath);
  const projectId = resolveProjectId(opts, config);
  const appId = await resolveAndroidAppId(opts, config, projectId);
  const tempFile = path.join(
    os.tmpdir(),
    `fleetpulse-google-services-${process.pid}-${Date.now()}.json`,
  );
  try {
    const result = runFirebase([
      '--project',
      projectId,
      '--non-interactive',
      'apps:sdkconfig',
      'ANDROID',
      appId,
      '--out',
      tempFile,
    ]);
    if (result.status !== 0) {
      const detail = safeCliText(result.stderr || result.stdout);
      const error = new Error(
        detail
          ? `Firebase apps:sdkconfig failed: ${detail.replace(/\.$/, '')}`
          : `Firebase apps:sdkconfig failed with exit code ${result.status}`,
      );
      if (/authenticate|firebase login/i.test(detail)) error.isAuthError = true;
      throw error;
    }
    if (!fs.existsSync(tempFile)) {
      fail('Firebase CLI did not write the Android configuration file.');
    }
    let fresh;
    try {
      fresh = JSON.parse(fs.readFileSync(tempFile, 'utf8'));
    } catch (error) {
      fail(`Firebase returned invalid JSON for google-services.json: ${error.message}`);
    }
    if (fresh.project_info?.project_id !== projectId) {
      fail(
        `Refusing to replace google-services.json: response project ` +
          `"${fresh.project_info?.project_id || 'unknown'}" does not match "${projectId}".`,
      );
    }
    const clients = Array.isArray(fresh.client) ? fresh.client : [];
    const client =
      clients.find((entry) => entry.client_info?.mobilesdk_app_id === appId) || null;
    if (
      !client ||
      client.client_info?.android_client_info?.package_name !== PACKAGE_NAME
    ) {
      fail(
        `Refusing to replace google-services.json: response does not contain an ` +
          `Android client for ${PACKAGE_NAME} (${appId}).`,
      );
    }
    const oauthClients = clients.flatMap((entry) =>
      Array.isArray(entry.oauth_client) ? entry.oauth_client : [],
    );
    const hasWebClient = oauthClients.some((entry) => entry.client_type === 3);
    fs.mkdirSync(path.dirname(configPath), { recursive: true });
    fs.copyFileSync(tempFile, configPath);
    console.log(
      `Updated ${relPath(configPath)} for project ${projectId} and ${PACKAGE_NAME}.`,
    );
    console.log(
      `Validated Android app id and ${oauthClients.length} OAuth client(s)` +
        `${hasWebClient ? ' (Web client present)' : ''}.`,
    );
    if (!hasWebClient) {
      console.warn(
        'warning: no Web OAuth client (client_type 3) found; enable Google sign-in ' +
          'in Firebase Authentication and refresh again if Account shows ' +
          '"Google sign-in not configured".',
      );
    }
  } finally {
    if (fs.existsSync(tempFile)) {
      fs.rmSync(tempFile, { force: true });
    }
  }
}

async function commandDeployRules(opts) {
  const configPath = configPathFor(opts);
  const config = readGoogleServices(configPath);
  const projectId = resolveProjectId(opts, config);
  for (const file of ['firebase.json', 'firestore.rules', 'firestore.indexes.json']) {
    if (!fs.existsSync(rootPath(file))) {
      fail(`Missing ${file}; cannot deploy Firestore rules/indexes.`);
    }
  }
  if (!authState().signedIn) throw missingAuthError();
  console.log(
    `Deploying firestore.rules and firestore.indexes.json to ${projectId}...`,
  );
  const result = runFirebase(
    [
      '--project',
      projectId,
      '--non-interactive',
      'deploy',
      '--only',
      'firestore:rules,firestore:indexes',
    ],
    { inherit: true, timeout: DEPLOY_TIMEOUT_MS },
  );
  if (result.status !== 0) {
    console.error(
      'Firebase deploy failed. If it reports an authentication error, run: ' +
        'npm run firebase:login',
    );
    process.exitCode = result.status || 1;
    return;
  }
  console.log('Firestore rules and indexes deployed.');
}

function commandStatus(opts) {
  const cliPath = findFirebaseCli();
  const version = firebaseVersion(cliPath);
  const configPath = configPathFor(opts);
  const config = readGoogleServices(configPath);
  const rcProject = readFirebaseRc();
  const projectId =
    opts.project || process.env.FIREBASE_PROJECT || config?.projectId || rcProject;
  const projectSource = opts.project
    ? '--project'
    : process.env.FIREBASE_PROJECT
      ? 'FIREBASE_PROJECT'
      : config?.projectId
        ? relPath(configPath)
        : rcProject
          ? '.firebaserc'
          : '';
  const appId =
    opts.appId || (config?.packageName === PACKAGE_NAME ? config.appId : null);
  const auth = authState();
  const debugKeystore = path.join(os.homedir(), DEBUG_KS_REL);
  const missingRelease = RELEASE_ENV.filter((name) => !process.env[name]);

  console.log(`Firebase CLI:       ${version} (${relPath(cliPath)})`);
  console.log(
    `Firebase project:   ${projectId || 'not detected'}` +
      `${projectSource && projectId ? ` (${projectSource})` : ''}`,
  );
  console.log(
    `Android app:        ${
      appId
        ? `${appId} (${PACKAGE_NAME})`
        : 'not detected (provide app/google-services.json or --app-id)'
    }`,
  );
  if (config) {
    console.log(
      `Local config:       ${relPath(configPath)} present (${config.clientCount} client(s), ` +
        `${config.oauthClientCount} OAuth client(s)` +
        `${config.hasWebClient ? ', Web client' : ', no Web client'})`,
    );
  } else {
    console.log(
      `Local config:       ${relPath(configPath)} not found (gitignored; builds remain guest-only)`,
    );
  }
  console.log(
    `Firebase auth:      ${
      auth.signedIn
        ? `signed in (${auth.via})`
        : 'not signed in (run: npm run firebase:login)'
    }`,
  );
  console.log(`Debug keystore:     ${fs.existsSync(debugKeystore) ? `found (${debugKeystore})` : `not found (${debugKeystore})`}`);
  if (missingRelease.length > 0) {
    console.log(`Release keystore:   not configured (missing ${missingRelease.join(', ')})`);
  } else if (!fs.existsSync(process.env.FLEETPULSE_KEYSTORE_FILE)) {
    console.log(
      `Release keystore:   configured but file not found (${process.env.FLEETPULSE_KEYSTORE_FILE})`,
    );
  } else {
    console.log(
      `Release keystore:   configured (${process.env.FLEETPULSE_KEYSTORE_FILE})`,
    );
  }
  console.log('\nNext: npm run firebase:fingerprints (or --local before signing in).');
}

function printHelp() {
  console.log(`FleetPulse Firebase project tooling

Usage:
  node scripts/firebase-project.mjs status [--project ID] [--app-id ID] [--config FILE]
  node scripts/firebase-project.mjs fingerprints [options]
  node scripts/firebase-project.mjs refresh-config [--project ID] [--app-id ID] [--config FILE]
  node scripts/firebase-project.mjs deploy-rules [--project ID] [--config FILE]

Options:
  --local              fingerprints: only compute local certificates; no Firebase login needed
  --add                fingerprints: add missing hashes with firebase apps:android:sha:create
  --dry-run            fingerprints --add: print what would be added without calling the API
  --refresh-config     fingerprints --add: refresh app/google-services.json after adding
  --target NAME        fingerprints: all (default), debug, release, or apk
  --apk FILE           fingerprints: inspect a specific signed APK (default when given)
  --project ID         override the Firebase project (default: app/google-services.json)
  --app-id ID          override the Android app id (default: resolved from the config)
  --config FILE        path to google-services.json (default: app/google-services.json)
  -h, --help           show this help

Notes:
  - Run \`npm run firebase:login\` once before commands that call Firebase.
  - Fingerprints come from ~/.android/debug.keystore, the debug/release APKs when
    built, and the release keystore when FLEETPULSE_KEYSTORE_FILE,
    FLEETPULSE_KEY_ALIAS, and FLEETPULSE_KEYSTORE_PASSWORD are set.
  - Keystore passwords, google-services.json contents, and tokens are never printed.

Equivalent npm scripts:
  npm run firebase:status
  npm run firebase:fingerprints
  npm run firebase:fingerprints:local
  npm run firebase:fingerprints:add
  npm run firebase:config:refresh
  npm run firebase:rules:deploy
  npm run firebase:rules:test
`);
}

function needValue(argv, index, option) {
  const value = argv[index];
  if (value === undefined || value.startsWith('--')) {
    fail(`${option} requires a value.`);
  }
  return value;
}

function parseArgs(argv) {
  const opts = {
    command: null,
    project: null,
    appId: null,
    config: null,
    target: null,
    apk: null,
    add: false,
    local: false,
    dryRun: false,
    refreshConfig: false,
    help: false,
  };
  const positional = [];
  for (let index = 0; index < argv.length; index += 1) {
    const arg = argv[index];
    switch (arg) {
      case '-h':
      case '--help':
        opts.help = true;
        break;
      case '--add':
        opts.add = true;
        break;
      case '--local':
        opts.local = true;
        break;
      case '--dry-run':
        opts.dryRun = true;
        break;
      case '--refresh-config':
        opts.refreshConfig = true;
        break;
      case '--project':
        opts.project = needValue(argv, ++index, arg);
        break;
      case '--app-id':
        opts.appId = needValue(argv, ++index, arg);
        break;
      case '--config':
        opts.config = needValue(argv, ++index, arg);
        break;
      case '--target':
        opts.target = needValue(argv, ++index, arg);
        if (!['all', 'debug', 'release', 'apk'].includes(opts.target)) {
          fail('--target must be one of: all, debug, release, apk.');
        }
        break;
      case '--apk':
        opts.apk = needValue(argv, ++index, arg);
        break;
      default:
        if (arg.startsWith('-')) fail(`Unknown option: ${arg}`);
        positional.push(arg);
    }
  }
  opts.command = positional.shift() || null;
  if (positional.length > 0) fail(`Unexpected argument: ${positional[0]}`);
  return opts;
}

async function main() {
  const opts = parseArgs(process.argv.slice(2));
  if (opts.help || opts.command === 'help') {
    printHelp();
    return;
  }
  if (!opts.command) {
    printHelp();
    process.exitCode = 2;
    return;
  }
  switch (opts.command) {
    case 'status':
      commandStatus(opts);
      break;
    case 'fingerprints':
      await commandFingerprints(opts);
      break;
    case 'refresh-config':
      await commandRefreshConfig(opts);
      break;
    case 'deploy-rules':
      await commandDeployRules(opts);
      break;
    default:
      fail(`Unknown command: ${opts.command}. Run with --help.`);
  }
}

main().catch((error) => {
  console.error(`error: ${error?.message || String(error)}`);
  if (error?.isAuthError) {
    console.error(
      '\nSign in with a Firebase account that can manage this project:\n' +
        '  npm run firebase:login\n' +
        'Then rerun the command. Never commit tokens, keystores, or google-services.json.',
    );
  }
  if (process.env.FIREBASE_TOOL_DEBUG) {
    console.error(error?.stack || '');
  }
  process.exitCode = 1;
});
