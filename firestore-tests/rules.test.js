'use strict';

/**
 * Firestore Security Rules tests for FleetPulse Release 2 cloud sync.
 *
 * Run through the Firebase Emulator Suite (see README.md):
 *   firebase emulators:exec --only firestore --project demo-fleetpulse \
 *     "node --test rules.test.js"
 *
 * These tests verify the repository's real `firestore.rules` against a local
 * Firestore emulator. No production Firebase project is contacted.
 */

const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const {
  initializeTestEnvironment,
  assertSucceeds,
  assertFails,
} = require('@firebase/rules-unit-testing');
require('firebase/compat/app');
const firebase = require('firebase/compat/app');
require('firebase/compat/firestore');

const RULES_PATH = path.resolve(__dirname, '..', 'firestore.rules');
const RULES_SOURCE = fs.readFileSync(RULES_PATH, 'utf8');
const PROJECT_ID = 'demo-fleetpulse';

const COLLECTIONS = [
  'vehicles',
  'usageEntries',
  'maintenanceEntries',
  'maintenanceSchedules',
  'priceHistory',
  'calibrationPoints',
  'reserveEvents',
  'settings',
];

const HEX_HASH = 'a'.repeat(64);

function payloadFor(collection) {
  switch (collection) {
    case 'vehicles':
      return {
        name: 'Street Bike',
        type: 'Motorcycle',
        energySource: 'Petrol',
        category: 'two_wheeler',
        subcategory: 'motorcycle',
        trackingBasis: 'distance_km',
        regNo: 'KA01AB1234',
        purchaseDate: '2025-01-01',
        initialOdometer: 1000,
        color: '#2563EB',
        notes: '',
        archived: false,
      };
    case 'usageEntries':
      return {
        date: '2026-01-10',
        vehicleSyncId: 'vehicle-1',
        fillType: 'Full tank',
        remarks: '',
        includeInMileage: true,
        createdAt: 1000,
      };
    case 'maintenanceEntries':
      return {
        date: '2026-01-15',
        vehicleSyncId: 'vehicle-1',
        odometer: 1250,
        category: 'Oil Change',
        description: 'Engine oil and filter',
        amount: 1500,
        remarks: '',
        createdAt: 1000,
      };
    case 'maintenanceSchedules':
      return {
        vehicleSyncId: 'vehicle-1',
        category: 'Oil Change',
        source: 'user',
        updatedAt: 1000,
      };
    case 'priceHistory':
      return {
        energySource: 'Petrol',
        effectiveFrom: '2026-01-01',
        price: 105,
        note: 'Test tariff',
      };
    case 'calibrationPoints':
      return {
        vehicleSyncId: 'vehicle-1',
        voltage: 58.4,
        percent: 100,
        note: 'Full',
      };
    case 'reserveEvents':
      return {
        vehicleSyncId: 'vehicle-1',
        date: '2026-01-20',
        odometer: 1300,
        remarks: 'Reserve on',
        createdAt: 1000,
      };
    case 'settings':
      return {
        chargerEfficiency: 89,
        maxPlausibleDistance: 250,
        excludeImplausible: true,
        warnDays: 14,
        warnKm: 200,
        chartStartMonth: '2026-10',
        maintenanceCategories: 'Oil Change\nTyres',
      };
    default:
      throw new Error(`Unknown collection ${collection}`);
  }
}

function docIdFor(collection, suffix = '1') {
  return collection === 'settings' ? 'settings' : `doc-${suffix}`;
}

function validEnvelope(uid, collection, overrides = {}) {
  return {
    ownerUid: uid,
    entityType: collection,
    payload: payloadFor(collection),
    createdAt: 1000,
    updatedAt: 1000,
    createdBy: uid,
    lastModifiedBy: uid,
    deleted: false,
    deletedAt: null,
    revision: 1,
    schemaVersion: 1,
    contentHash: HEX_HASH,
    deviceId: 'test-device',
    serverUpdatedAt: firebase.firestore.FieldValue.serverTimestamp(),
    ...overrides,
  };
}

function documentRef(context, uid, collection, docId = docIdFor(collection)) {
  return context
    .firestore()
    .collection('users')
    .doc(uid)
    .collection(collection)
    .doc(docId);
}

let testEnv;

test.before(async () => {
  const emulatorHost = process.env.FIRESTORE_EMULATOR_HOST;
  const firestore = emulatorHost
    ? {
        rules: RULES_SOURCE,
        host: emulatorHost.split(':')[0],
        port: Number(emulatorHost.split(':')[1]),
      }
    : { rules: RULES_SOURCE };
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore,
  });
});

test.after(async () => {
  if (testEnv) await testEnv.cleanup();
});

test.beforeEach(async () => {
  await testEnv.clearFirestore();
});

test('static: production rules contain no permissive public/test rules', () => {
  assert.doesNotMatch(RULES_SOURCE, /allow\s+read\s*,\s*write\s*:\s*if\s+true/);
  assert.doesNotMatch(RULES_SOURCE, /allow\s+read\s*,\s*write\s*:\s*if\s+request\.auth\s*!=\s*null\s*;/);
  assert.doesNotMatch(RULES_SOURCE, /allow\s+write\s*:\s*if\s+true/);
  assert.doesNotMatch(RULES_SOURCE, /allow\s+read\s*:\s*if\s+true/);
  assert.match(RULES_SOURCE, /function signedIn\(\)\s*\{\s*return request\.auth != null;/);
  assert.match(RULES_SOURCE, /function isOwner\(uid\)\s*\{\s*return signedIn\(\) && request\.auth\.uid == uid;/);
  assert.match(RULES_SOURCE, /match \/users\/\{userId\}\/\{collection\}\/\{docId\}/);
});

test('unauthenticated clients are denied reads and writes', async () => {
  const anonymous = testEnv.unauthenticatedContext();
  const alice = testEnv.authenticatedContext('alice');

  await assertSucceeds(
    documentRef(alice, 'alice', 'vehicles').set(validEnvelope('alice', 'vehicles')),
  );

  await assertFails(documentRef(anonymous, 'alice', 'vehicles').get());
  await assertFails(
    documentRef(anonymous, 'alice', 'vehicles').set(validEnvelope('alice', 'vehicles')),
  );
  await assertFails(documentRef(anonymous, 'alice', 'vehicles').delete());
});

test('one account cannot read, write, update or delete another account path', async () => {
  const alice = testEnv.authenticatedContext('alice');
  const bob = testEnv.authenticatedContext('bob');

  await assertSucceeds(
    documentRef(alice, 'alice', 'vehicles').set(validEnvelope('alice', 'vehicles')),
  );

  await assertFails(documentRef(bob, 'alice', 'vehicles').get());
  await assertFails(
    documentRef(bob, 'alice', 'vehicles').set(validEnvelope('bob', 'vehicles')),
  );
  await assertFails(
    documentRef(bob, 'alice', 'vehicles').set(
      validEnvelope('alice', 'vehicles', { revision: 2, updatedAt: 2000 }),
    ),
  );
  await assertFails(documentRef(bob, 'alice', 'vehicles').delete());
  // Bob can still write only his own path.
  await assertSucceeds(
    documentRef(bob, 'bob', 'vehicles').set(validEnvelope('bob', 'vehicles')),
  );
});

test('unknown collections, unknown paths and nested subcollections are denied', async () => {
  const alice = testEnv.authenticatedContext('alice');
  const db = alice.firestore();

  await assertFails(db.collection('users').doc('alice').get());
  await assertFails(
    db.collection('users').doc('alice').collection('notSynced').doc('x').set({
      ownerUid: 'alice',
      payload: {},
    }),
  );
  await assertFails(
    db
      .collection('users')
      .doc('alice')
      .collection('vehicles')
      .doc('doc-1')
      .collection('extra')
      .doc('x')
      .set({ anything: true }),
  );
  await assertFails(db.collection('public').doc('anything').set({ anything: true }));
});

test('valid documents are accepted in every synchronised collection', async () => {
  const alice = testEnv.authenticatedContext('alice');

  for (const collection of COLLECTIONS) {
    await assertSucceeds(
      documentRef(alice, 'alice', collection).set(validEnvelope('alice', collection)),
    );
    await assertSucceeds(documentRef(alice, 'alice', collection).get());
  }
});

test('document IDs must be safe and settings must use the fixed ID', async () => {
  const alice = testEnv.authenticatedContext('alice');

  for (const badId of ['bad.dot', 'has space', 'a'.repeat(81), 'slash/inside']) {
    if (badId.includes('/')) continue; // path segments cannot contain '/'
    await assertFails(
      documentRef(alice, 'alice', 'vehicles', badId).set(
        validEnvelope('alice', 'vehicles'),
      ),
    );
  }
  await assertFails(
    documentRef(alice, 'alice', 'settings', 'not-settings').set(
      validEnvelope('alice', 'settings'),
    ),
  );
  await assertSucceeds(
    documentRef(alice, 'alice', 'vehicles', 'A-Z_09-valid').set(
      validEnvelope('alice', 'vehicles'),
    ),
  );
});

test('envelope ownership, server time, revision and metadata fields are validated on create', async () => {
  const alice = testEnv.authenticatedContext('alice');

  const badEnvelopes = [
    ['ownerUid mismatch', validEnvelope('bob', 'vehicles')],
    ['entityType mismatch', validEnvelope('alice', 'vehicles', { entityType: 'usageEntries' })],
    ['revision not 1', validEnvelope('alice', 'vehicles', { revision: 2 })],
    ['revision 0', validEnvelope('alice', 'vehicles', { revision: 0 })],
    ['semantic deleted create', validEnvelope('alice', 'vehicles', {
      deleted: true,
      deletedAt: 1000,
      payload: {},
    })],
    ['client timestamp', validEnvelope('alice', 'vehicles', { serverUpdatedAt: Date.now() })],
    ['missing server timestamp', (() => {
      const value = validEnvelope('alice', 'vehicles');
      delete value.serverUpdatedAt;
      return value;
    })()],
    ['missing lastModifiedBy', (() => {
      const value = validEnvelope('alice', 'vehicles');
      delete value.lastModifiedBy;
      return value;
    })()],
    ['extra envelope field', validEnvelope('alice', 'vehicles', { extra: 'nope' })],
    ['bad contentHash', validEnvelope('alice', 'vehicles', { contentHash: 'not-a-hash' })],
    ['bad schemaVersion', validEnvelope('alice', 'vehicles', { schemaVersion: 0 })],
    ['blank deviceId', validEnvelope('alice', 'vehicles', { deviceId: '' })],
    ['lastModifiedBy another user', validEnvelope('alice', 'vehicles', { lastModifiedBy: 'bob' })],
    ['non-null deletedAt on active doc', validEnvelope('alice', 'vehicles', { deletedAt: 1000 })],
  ];

  for (const [label, data] of badEnvelopes) {
    await assertFails(documentRef(alice, 'alice', 'vehicles', 'bad-envelope').set(data));
  }
});

test('payload fields and values are validated per collection', async () => {
  const alice = testEnv.authenticatedContext('alice');

  const badCases = [
    ['vehicles', { energySource: 'Nuclear' }],
    ['vehicles', { initialOdometer: -1 }],
    ['vehicles', { archived: 'no' }],
    ['vehicles', { extraField: true }],
    ['vehicles', { name: '' }],
    ['usageEntries', { fillType: 'Teleport' }],
    ['usageEntries', { date: '10-01-2026' }],
    ['usageEntries', { includeInMileage: 'yes' }],
    ['usageEntries', { vehicleSyncId: 'bad id' }],
    ['usageEntries', { extraField: 'x' }],
    ['maintenanceEntries', { odometer: -5 }],
    ['maintenanceEntries', { amount: -1 }],
    ['maintenanceEntries', { category: 7 }],
    ['maintenanceSchedules', { everyKm: 'often' }],
    ['maintenanceSchedules', { baselineDate: '2026-13/01' }],
    ['maintenanceSchedules', { baselineOdometer: -1 }],
    ['usageEntries', { socAfter: 101 }],
    ['maintenanceEntries', { nextDueDate: '01/02/2026' }],
    ['maintenanceEntries', { parts: 42 }],
    ['calibrationPoints', { recordedAt: -1 }],
    ['settings', { evPlausibleMin: -1 }],
    ['settings', { lowEfficiencyWarningPct: 101 }],
    ['priceHistory', { price: -1 }],
    ['priceHistory', { effectiveFrom: '2026/01/01' }],
    ['calibrationPoints', { percent: 101 }],
    ['calibrationPoints', { voltage: -1 }],
    ['reserveEvents', { odometer: -1 }],
    ['reserveEvents', { date: 'not-a-date' }],
    ['settings', { chargerEfficiency: 0 }],
    ['settings', { excludeImplausible: 'yes' }],
    ['settings', { chartStartMonth: '2026-1' }],
    ['settings', { extraField: 1 }],
  ];

  for (const [collection, patch] of badCases) {
    const payload = { ...payloadFor(collection), ...patch };
    await assertFails(
      documentRef(alice, 'alice', collection).set(
        validEnvelope('alice', collection, {
          payload,
          revision: 1,
          updatedAt: 1000,
        }),
      ),
    );
  }

  // Missing required payload fields are rejected too.
  for (const [collection, field] of [
    ['vehicles', 'name'],
    ['usageEntries', 'vehicleSyncId'],
    ['maintenanceEntries', 'description'],
    ['maintenanceSchedules', 'source'],
    ['priceHistory', 'price'],
    ['calibrationPoints', 'percent'],
    ['reserveEvents', 'date'],
    ['settings', 'maintenanceCategories'],
  ]) {
    const payload = payloadFor(collection);
    delete payload[field];
    await assertFails(
      documentRef(alice, 'alice', collection, docIdFor(collection, 'missing')).set(
        validEnvelope('alice', collection, { payload }),
      ),
    );
  }
});

test('updates require revision + 1 and immutable ownership/creation fields', async () => {
  const alice = testEnv.authenticatedContext('alice');
  const ref = documentRef(alice, 'alice', 'vehicles');
  await assertSucceeds(ref.set(validEnvelope('alice', 'vehicles')));

  await assertFails(
    ref.set(validEnvelope('alice', 'vehicles', { revision: 3, updatedAt: 2000 })),
  );
  await assertFails(
    ref.set(validEnvelope('alice', 'vehicles', { revision: 1, updatedAt: 2000 })),
  );
  await assertFails(
    ref.set(validEnvelope('alice', 'vehicles', {
      revision: 2,
      ownerUid: 'bob',
    })),
  );
  await assertFails(
    ref.set(validEnvelope('alice', 'vehicles', {
      revision: 2,
      entityType: 'usageEntries',
    })),
  );
  await assertFails(
    ref.set(validEnvelope('alice', 'vehicles', {
      revision: 2,
      createdAt: 999,
    })),
  );
  await assertFails(
    ref.set(validEnvelope('alice', 'vehicles', {
      revision: 2,
      createdBy: 'someone-else',
    })),
  );
  await assertSucceeds(
    ref.set(validEnvelope('alice', 'vehicles', {
      revision: 2,
      updatedAt: 2000,
      payload: { ...payloadFor('vehicles'), name: 'Updated Bike' },
    })),
  );
});

test('tombstones validate payload and are final except for fixed settings', async () => {
  const alice = testEnv.authenticatedContext('alice');
  const vehiclesRef = documentRef(alice, 'alice', 'vehicles');
  await assertSucceeds(vehiclesRef.set(validEnvelope('alice', 'vehicles')));

  // A tombstone must have an empty payload and a numeric deletedAt.
  await assertFails(
    vehiclesRef.set(validEnvelope('alice', 'vehicles', {
      revision: 2,
      deleted: true,
      deletedAt: 2000,
      payload: payloadFor('vehicles'),
    })),
  );
  await assertFails(
    vehiclesRef.set(validEnvelope('alice', 'vehicles', {
      revision: 2,
      deleted: true,
      deletedAt: 2000,
    })),
  );
  await assertFails(
    vehiclesRef.set(validEnvelope('alice', 'vehicles', {
      revision: 2,
      deleted: true,
      deletedAt: null,
      payload: {},
    })),
  );

  await assertSucceeds(
    vehiclesRef.set(validEnvelope('alice', 'vehicles', {
      revision: 2,
      updatedAt: 2000,
      deleted: true,
      deletedAt: 2000,
      payload: {},
    })),
  );
  await assertSucceeds(vehiclesRef.get());
  // A deleted record cannot be resurrected by another update.
  await assertFails(
    vehiclesRef.set(validEnvelope('alice', 'vehicles', {
      revision: 3,
      updatedAt: 3000,
    })),
  );
  await assertFails(
    vehiclesRef.set(validEnvelope('alice', 'vehicles', {
      revision: 3,
      updatedAt: 3000,
      deleted: true,
      deletedAt: 3000,
      payload: {},
    })),
  );

  // The singleton settings document keeps its fixed ID and may be recreated.
  const settingsRef = documentRef(alice, 'alice', 'settings');
  await assertSucceeds(settingsRef.set(validEnvelope('alice', 'settings')));
  await assertSucceeds(
    settingsRef.set(validEnvelope('alice', 'settings', {
      revision: 2,
      updatedAt: 2000,
      deleted: true,
      deletedAt: 2000,
      payload: {},
    })),
  );
  await assertSucceeds(
    settingsRef.set(validEnvelope('alice', 'settings', {
      revision: 3,
      updatedAt: 3000,
    })),
  );
});

test('owner hard delete is allowed only for the owner (account cleanup path)', async () => {
  const alice = testEnv.authenticatedContext('alice');
  const bob = testEnv.authenticatedContext('bob');

  for (const collection of ['vehicles', 'usageEntries', 'settings']) {
    const ref = documentRef(alice, 'alice', collection);
    await assertSucceeds(ref.set(validEnvelope('alice', collection)));
    await assertFails(documentRef(bob, 'alice', collection).delete());
    await assertSucceeds(ref.delete());
    // A rules-allowed read of a missing document returns exists() == false.
    await assertSucceeds(ref.get());
    assert.equal((await ref.get()).exists, false);
  }
});
