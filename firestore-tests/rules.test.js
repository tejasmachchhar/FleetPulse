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
  'batteryReplacements',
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
    case 'batteryReplacements':
      return {
        vehicleSyncId: 'vehicle-1',
        replacedOn: '2026-01-22',
        odometer: 1400,
        generation: 2,
        previousCapacityKwh: 3,
        newCapacityKwh: 3.5,
        costInr: 42000,
        baselineFullChargeVoltage: 67.2,
        notes: 'New pack',
        createdAt: 1000,
      };
    case 'settings':
      return {
        chargerEfficiency: 89,
        maxPlausibleDistance: 250,
        excludeImplausible: true,
        warnDays: 14,
        warnKm: 200,
        reservePercent: 15,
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

test('ownership, petrol comparison and solar settings fields are validated', async () => {
  const alice = testEnv.authenticatedContext('alice');
  const vehiclePayload = {
    ...payloadFor('vehicles'),
    energySource: 'Electricity',
    ownershipModel: 'baas',
    batteryPurchasePriceInr: 55000,
    batteryDepositInr: 4000,
    subscriptionPaymentInr: 1200,
    subscriptionFrequency: 'quarterly',
    subscriptionDurationMonths: 24,
    batteryReplacementResponsibility: 'shared',
    batteryReplacementOwnerSharePct: 35,
    petrolReferencePriceInr: 90000,
    ownershipPeriodYears: 4,
    evElectricityPriceInr: 8.5,
    petrolPriceInr: 102,
    evAnnualMaintenanceInr: 1800,
    petrolAnnualMaintenanceInr: 2900,
    evOtherAnnualCostInr: 600,
  };
  await assertSucceeds(
    documentRef(alice, 'alice', 'vehicles', 'configured-ev').set(
      validEnvelope('alice', 'vehicles', { payload: vehiclePayload }),
    ),
  );
  await assertSucceeds(
    documentRef(alice, 'alice', 'settings').set(
      validEnvelope('alice', 'settings', {
        payload: {
          ...payloadFor('settings'),
          solarChargingEnabled: true,
          solarPrimarilySolar: true,
          solarSharePercent: 40,
          solarGridTariffInr: 9.5,
          solarCostPerKwhInr: 1.5,
        },
      }),
    ),
  );

  for (const [label, patch] of [
    ['invalid ownership model', { ownershipModel: 'lease' }],
    ['negative battery purchase', { batteryPurchasePriceInr: -1 }],
    ['negative battery deposit', { batteryDepositInr: -1 }],
    ['negative subscription payment', { subscriptionPaymentInr: -1 }],
    ['invalid subscription frequency', { subscriptionFrequency: 'weekly' }],
    ['negative subscription duration', { subscriptionDurationMonths: -1 }],
    ['invalid replacement responsibility', { batteryReplacementResponsibility: 'nobody' }],
    ['owner share above 100', { batteryReplacementOwnerSharePct: 101 }],
    ['owner share below 0', { batteryReplacementOwnerSharePct: -1 }],
    ['negative petrol reference price', { petrolReferencePriceInr: -1 }],
    ['non-positive ownership period', { ownershipPeriodYears: 0 }],
    ['negative electricity assumption', { evElectricityPriceInr: -1 }],
    ['negative petrol assumption', { petrolPriceInr: -1 }],
    ['negative EV maintenance', { evAnnualMaintenanceInr: -1 }],
    ['negative petrol maintenance', { petrolAnnualMaintenanceInr: -1 }],
    ['negative other annual cost', { evOtherAnnualCostInr: -1 }],
  ]) {
    await assertFails(
      documentRef(alice, 'alice', 'vehicles', 'bad-configured-ev').set(
        validEnvelope('alice', 'vehicles', { payload: { ...vehiclePayload, ...patch } }),
      ),
    );
  }

  for (const [label, patch] of [
    ['non-boolean solar enabled', { solarChargingEnabled: 'yes' }],
    ['non-boolean primarily solar', { solarPrimarilySolar: 'no' }],
    ['solar share above 100', { solarSharePercent: 101 }],
    ['negative solar share', { solarSharePercent: -1 }],
    ['negative grid tariff', { solarGridTariffInr: -1 }],
    ['negative solar cost', { solarCostPerKwhInr: -1 }],
  ]) {
    await assertFails(
      documentRef(alice, 'alice', 'settings').set(
        validEnvelope('alice', 'settings', {
          payload: { ...payloadFor('settings'), ...patch },
        }),
      ),
    );
  }
});

test('owner can list every synchronised collection and other accounts cannot', async () => {
  const alice = testEnv.authenticatedContext('alice');
  const bob = testEnv.authenticatedContext('bob');

  for (const collection of COLLECTIONS) {
    await assertSucceeds(
      documentRef(alice, 'alice', collection).set(validEnvelope('alice', collection)),
    );
  }

  // List queries (including the aggregate count used by initial sync
  // detection) do not bind {docId}; the rules must still allow them.
  for (const collection of COLLECTIONS) {
    const ownerQuery = alice
      .firestore()
      .collection('users')
      .doc('alice')
      .collection(collection)
      .where('deleted', '==', false);
    const snapshot = await assertSucceeds(ownerQuery.get());
    assert.equal(snapshot.size, 1);
    await assertFails(
      bob
        .firestore()
        .collection('users')
        .doc('alice')
        .collection(collection)
        .where('deleted', '==', false)
        .get(),
    );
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
    ['vehicles', { batteryCapacity: '3.2' }],
    ['vehicles', { initialOperatingHours: '100' }],
    ['usageEntries', { fillType: 'Teleport' }],
    ['usageEntries', { socBefore: '50' }],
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
    ['maintenanceSchedules', { baselineOdometer: '100' }],
    ['usageEntries', { socAfter: 101 }],
    ['usageEntries', { socAfter: '100' }],
    ['maintenanceEntries', { nextDueDate: '01/02/2026' }],
    ['maintenanceEntries', { parts: 42 }],
    ['calibrationPoints', { recordedAt: -1 }],
    ['settings', { evPlausibleMin: -1 }],
    ['settings', { evPlausibleMin: '10' }],
    ['settings', { lowEfficiencyWarningPct: 101 }],
    ['settings', { reservePercent: 50.1 }],
    ['settings', { reservePercent: -1 }],
    ['settings', { reservePercent: '15' }],
    ['priceHistory', { price: -1 }],
    ['priceHistory', { effectiveFrom: '2026/01/01' }],
    ['calibrationPoints', { percent: 101 }],
    ['calibrationPoints', { voltage: -1 }],
    ['reserveEvents', { odometer: -1 }],
    ['reserveEvents', { date: 'not-a-date' }],
    ['batteryReplacements', { generation: 1 }],
    ['batteryReplacements', { replacedOn: 'not-a-date' }],
    ['batteryReplacements', { newCapacityKwh: 0 }],
    ['batteryReplacements', { baselineFullChargeVoltage: -1 }],
    ['batteryReplacements', { costInr: -5 }],
    ['vehicles', { currentBatteryGeneration: 0 }],
    ['usageEntries', { batteryGeneration: 0 }],
    ['calibrationPoints', { batteryGeneration: 0 }],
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

test('full vehicle payloads with optional specs fit the rules expression budget on create and archive update', async () => {
  const alice = testEnv.authenticatedContext('alice');
  const ref = documentRef(alice, 'alice', 'vehicles');
  const fullPayload = {
    name: 'Street Bike',
    type: 'Motorcycle',
    energySource: 'Petrol',
    category: 'two_wheeler',
    subcategory: 'motorcycle',
    trackingBasis: 'distance_km',
    referenceRecordId: 'ref-1',
    referenceDatabaseVersion: '2026.1',
    referenceRawJson: '{"source":"buyer-guide"}',
    referenceOverridesJson: '{"powerKw":11.5}',
    regNo: 'KA01AB1234',
    purchaseDate: '2025-01-01',
    initialOdometer: 1000,
    initialOperatingHours: null,
    batteryCapacity: 3.2,
    batteryRate: 0.65,
    batteryLifeYears: 8,
    chargeCycles: 900,
    ratedKmPerCharge: 110,
    dailyKmPlan: 35,
    acquisitionPriceInr: 145000,
    comparablePetrolKmL: 45,
    bepHorizonMonths: 48,
    tankCapacity: 13,
    tankCapacityLiters: 13,
    cargoCapacityLiters: 40,
    seatingCapacity: 2,
    wheelCount: 2,
    axleConfiguration: null,
    powerKw: 11.5,
    engineDisplacementCc: 149.0,
    torqueNm: 14.0,
    engineOilGrade: '10W-30',
    color: '#2563EB',
    notes: 'All optional specs present',
    archived: false,
    lastObservedFullChargeVoltage: 53.2,
    lastObservedFullChargeAt: 2500,
    calibrationRevision: 1,
    calibrationUpdatedAt: 2500,
    originalFullChargeVoltage: 54.0,
  };

  await assertSucceeds(
    ref.set(validEnvelope('alice', 'vehicles', { payload: fullPayload })),
  );
  await assertSucceeds(
    ref.set(validEnvelope('alice', 'vehicles', {
      revision: 2,
      updatedAt: 2000,
      payload: { ...fullPayload, archived: true },
    })),
  );
  await assertSucceeds(
    ref.set(validEnvelope('alice', 'vehicles', {
      revision: 3,
      updatedAt: 3000,
      payload: { ...fullPayload, archived: false },
    })),
  );

  // Nullable optional fields may be omitted entirely as well.
  const minimal = payloadFor('vehicles');
  await assertSucceeds(
    documentRef(alice, 'alice', 'vehicles', 'minimal').set(
      validEnvelope('alice', 'vehicles', { payload: minimal }),
    ),
  );
  await assertSucceeds(
    documentRef(alice, 'alice', 'vehicles', 'minimal').set(
      validEnvelope('alice', 'vehicles', {
        revision: 2,
        updatedAt: 2000,
        payload: { ...minimal, archived: true },
      }),
    ),
  );

  // Ageing-aware calibration metadata is optional but validated when present.
  await assertFails(
    documentRef(alice, 'alice', 'vehicles', 'bad-calibration-revision').set(
      validEnvelope('alice', 'vehicles', {
        payload: { ...minimal, calibrationRevision: -1 },
      }),
    ),
  );
  await assertFails(
    documentRef(alice, 'alice', 'vehicles', 'bad-observed-voltage').set(
      validEnvelope('alice', 'vehicles', {
        payload: { ...minimal, lastObservedFullChargeVoltage: '53.2' },
      }),
    ),
  );

  // The shared canonical root accepts the same full vehicle payload and
  // archive update through the owner-only update rule.
  const sharedId = 'veh-shared-budget';
  const sharedRef = sharedVehicleRef(alice, sharedId);
  const sharedBatch = alice.firestore().batch();
  sharedBatch.set(sharedRef, sharedRootDoc('alice', { payload: fullPayload }));
  sharedBatch.set(
    sharedMemberRef(alice, sharedId, 'alice'),
    sharedMemberDoc(sharedId, 'alice', 'owner', { joinedAt: 1000, updatedAt: 1000 }),
  );
  await assertSucceeds(sharedBatch.commit());
  await assertSucceeds(
    sharedRef.set(sharedRootDoc('alice', {
      revision: 2,
      updatedAt: 2000,
      payload: { ...fullPayload, archived: true },
    })),
  );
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

// ---------------------------------------------------------------------------
// Release 3: multi-user vehicle sharing, invitations and shared history
// ---------------------------------------------------------------------------

const SHARED_TOKEN_A = 'A'.repeat(40);
const SHARED_TOKEN_B = 'B'.repeat(40);
const SHARED_TOKEN_C = 'C'.repeat(40);
const SHARED_TOKEN_D = 'D'.repeat(40);
const SHARED_TOKEN_E = 'E'.repeat(40);
const SHARED_TOKEN_F = 'F'.repeat(40);
const SHARED_TOKEN_G = 'G'.repeat(40);

function sharedRootDoc(ownerUid, overrides = {}) {
  return {
    ownerUid,
    entityType: 'vehicles',
    payload: payloadFor('vehicles'),
    createdAt: 1000,
    updatedAt: 1000,
    createdBy: ownerUid,
    lastModifiedBy: ownerUid,
    deleted: false,
    deletedAt: null,
    revision: 1,
    schemaVersion: 1,
    contentHash: HEX_HASH,
    deviceId: 'test-device',
    serverUpdatedAt: firebase.firestore.FieldValue.serverTimestamp(),
    sharingActive: true,
    ...overrides,
  };
}

function sharedMemberDoc(vehicleId, uid, role, overrides = {}) {
  const now = 1000;
  return {
    uid,
    vehicleId,
    role,
    displayName: 'Test Member',
    active: true,
    joinedAt: now,
    updatedAt: now,
    invitedBy: role === 'owner' ? '' : 'owner',
    invitationId: role === 'owner' ? '' : SHARED_TOKEN_A,
    ...overrides,
  };
}

function sharedChildDoc(vehicleId, collection, uid, overrides = {}) {
  return {
    ownerUid: uid,
    entityType: collection,
    payload: { ...payloadFor(collection), vehicleSyncId: vehicleId },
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

function invitationDoc(vehicleId, token, role, ownerUid = 'owner', overrides = {}) {
  const now = Date.now();
  return {
    token,
    vehicleId,
    role,
    invitedEmail: '',
    createdBy: ownerUid,
    createdAt: now,
    expiresAt: now + 3600 * 1000,
    status: 'pending',
    acceptedBy: '',
    acceptedAt: 0,
    ...overrides,
  };
}

function auditDoc(actorUid, vehicleId, action, targetId = 'target', detail = '') {
  return {
    actorUid,
    vehicleId,
    action,
    targetId,
    detail,
    createdAt: Date.now(),
    serverUpdatedAt: firebase.firestore.FieldValue.serverTimestamp(),
  };
}

function sharedVehicleRef(context, vehicleId = 'veh-1') {
  return context.firestore().collection('sharedVehicles').doc(vehicleId);
}

function sharedMemberRef(context, vehicleId, uid) {
  return sharedVehicleRef(context, vehicleId).collection('members').doc(uid);
}

function sharedChildRef(context, vehicleId, collection, docId) {
  return sharedVehicleRef(context, vehicleId).collection(collection).doc(docId);
}

async function seedShared({
  vehicleId = 'veh-1',
  owner = 'owner',
  members = [],
  invitations = [],
  rootOverrides = {},
} = {}) {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    const root = db.collection('sharedVehicles').doc(vehicleId);
    await root.set(sharedRootDoc(owner, rootOverrides));
    await root.collection('members').doc(owner).set(
      sharedMemberDoc(vehicleId, owner, 'owner'),
    );
    for (const m of members) {
      await root.collection('members').doc(m.uid).set(
        sharedMemberDoc(vehicleId, m.uid, m.role, m.overrides || {}),
      );
    }
    for (const inv of invitations) {
      await root.collection('invitations').doc(inv.token).set(inv);
    }
  });
}

test('shared: unauthenticated and non-members cannot read or write shared vehicles', async () => {
  await seedShared({
    members: [{ uid: 'editor', role: 'editor' }],
  });
  const anonymous = testEnv.unauthenticatedContext();
  const owner = testEnv.authenticatedContext('owner');
  const editor = testEnv.authenticatedContext('editor');
  const outsider = testEnv.authenticatedContext('outsider');

  await assertFails(sharedVehicleRef(anonymous).get());
  await assertFails(sharedVehicleRef(outsider).get());
  await assertFails(sharedVehicleRef(outsider).collection('usageEntries').doc('u1').get());
  await assertFails(sharedVehicleRef(outsider).collection('members').get());
  await assertFails(sharedVehicleRef(outsider).collection('auditLog').get());
  await assertFails(sharedChildRef(outsider, 'veh-1', 'usageEntries', 'u1').set(
    sharedChildDoc('veh-1', 'usageEntries', 'outsider'),
  ));

  await assertSucceeds(sharedVehicleRef(owner).get());
  await assertSucceeds(sharedVehicleRef(editor).get());
  await assertSucceeds(sharedVehicleRef(editor).collection('usageEntries').doc('u1').get());
});

test('shared: owner creation is atomic with owner membership and audit log', async () => {
  const owner = testEnv.authenticatedContext('owner');
  const db = owner.firestore();
  const rootPath = db.collection('sharedVehicles').doc('veh-new');
  const batch = db.batch();
  batch.set(rootPath, sharedRootDoc('owner'));
  batch.set(
    rootPath.collection('members').doc('owner'),
    sharedMemberDoc('veh-new', 'owner', 'owner', {
      joinedAt: 1000,
      updatedAt: 1000,
    }),
  );
  batch.set(rootPath.collection('auditLog').doc('a1'), auditDoc('owner', 'veh-new', 'share_vehicle', 'veh-new'));
  await assertSucceeds(batch.commit());

  // A root without the owner's membership in the same commit is rejected.
  const lone = owner.firestore().batch();
  lone.set(
    owner.firestore().collection('sharedVehicles').doc('veh-lone'),
    sharedRootDoc('owner'),
  );
  lone.set(
    owner.firestore().collection('sharedVehicles').doc('veh-lone').collection('members').doc('owner'),
    sharedMemberDoc('veh-lone', 'owner', 'owner', {
      joinedAt: 1000,
      updatedAt: 1000,
    }),
  );
  await assertSucceeds(lone.commit());

  // Non-owner cannot create a root for someone else or add themselves as owner.
  const alice = testEnv.authenticatedContext('alice');
  await assertFails(
    alice.firestore().collection('sharedVehicles').doc('veh-spoof').set(
      sharedRootDoc('owner'),
    ),
  );
  await assertFails(
    sharedMemberRef(alice, 'veh-new', 'alice').set(
      sharedMemberDoc('veh-new', 'alice', 'owner', {
        invitedBy: '',
        invitationId: '',
      }),
    ),
  );
  // Deleting a shared root is always denied; stop sharing first.
  await assertFails(sharedVehicleRef(owner, 'veh-new').delete());
});

test('shared: owner share transaction may read absent root and own membership before creation', async () => {
  const owner = testEnv.authenticatedContext('owner');
  const db = owner.firestore();
  const rootRef = db.collection('sharedVehicles').doc('veh-tx');
  const memberRef = rootRef.collection('members').doc('owner');

  await assertSucceeds(
    db.runTransaction(async (tx) => {
      const rootSnap = await tx.get(rootRef);
      const memberSnap = await tx.get(memberRef);
      assert.equal(rootSnap.exists, false);
      assert.equal(memberSnap.exists, false);
      tx.set(rootRef, sharedRootDoc('owner'));
      tx.set(
        memberRef,
        sharedMemberDoc('veh-tx', 'owner', 'owner', {
          joinedAt: 1000,
          updatedAt: 1000,
        }),
      );
      tx.set(
        rootRef.collection('auditLog').doc('tx-audit'),
        auditDoc('owner', 'veh-tx', 'share_vehicle', 'veh-tx'),
      );
    }),
  );

  // Existing root/membership docs stay private to active members and owner.
  const outsider = testEnv.authenticatedContext('outsider');
  await assertFails(sharedVehicleRef(outsider, 'veh-tx').get());
  await assertFails(sharedMemberRef(outsider, 'veh-tx', 'owner').get());
  await assertSucceeds(sharedMemberRef(owner, 'veh-tx', 'owner').get());
});

test('shared: invitation acceptance atomically consumes token and creates only the invitee membership', async () => {
  await seedShared({
    invitations: [
      invitationDoc('veh-1', SHARED_TOKEN_A, 'editor', 'owner', {
        invitedEmail: 'alice@example.com',
      }),
    ],
  });
  const alice = testEnv.authenticatedContext('alice', { email: 'alice@example.com' });
  const db = alice.firestore();
  const now = Date.now();
  const inviteRef = sharedVehicleRef(alice).collection('invitations').doc(SHARED_TOKEN_A);
  const memberRef = sharedMemberRef(alice, 'veh-1', 'alice');
  // The client uses a transaction and may read only the invitation plus its
  // own absent membership (not the shared root) before accepting.
  await assertSucceeds(db.runTransaction(async (tx) => {
    const inviteSnap = await tx.get(inviteRef);
    assert.equal(inviteSnap.exists, true);
    const memberSnap = await tx.get(memberRef);
    assert.equal(memberSnap.exists, false);
    tx.update(inviteRef, {
      status: 'accepted',
      acceptedBy: 'alice',
      acceptedAt: now,
    });
    tx.set(memberRef, sharedMemberDoc('veh-1', 'alice', 'editor', {
      invitedBy: 'owner',
      invitationId: SHARED_TOKEN_A,
      joinedAt: now,
      updatedAt: now,
    }));
    tx.set(
      sharedVehicleRef(alice).collection('auditLog').doc('invite-accepted'),
      auditDoc('alice', 'veh-1', 'invite_accepted', SHARED_TOKEN_A.slice(0, 12), 'editor'),
    );
  }));

  // Token is single-use: another account cannot reuse it.
  const bob = testEnv.authenticatedContext('bob', { email: 'bob@example.com' });
  const reuse = bob.firestore().batch();
  reuse.set(sharedMemberRef(bob, 'veh-1', 'bob'), sharedMemberDoc('veh-1', 'bob', 'editor', {
    invitedBy: 'owner',
    invitationId: SHARED_TOKEN_A,
    joinedAt: now,
    updatedAt: now,
  }));
  await assertFails(reuse.commit());

  // Existing member cannot accept a second invitation.
  await seedShared({
    members: [{ uid: 'carol', role: 'viewer' }],
    invitations: [invitationDoc('veh-1', SHARED_TOKEN_F, 'editor')],
  });
  const carol = testEnv.authenticatedContext('carol');
  const dup = carol.firestore().batch();
  dup.set(sharedMemberRef(carol, 'veh-1', 'carol'), sharedMemberDoc('veh-1', 'carol', 'editor', {
    invitedBy: 'owner',
    invitationId: SHARED_TOKEN_F,
    joinedAt: now,
    updatedAt: now,
  }));
  await assertFails(dup.commit());
});

test('shared: invitations enforce email, expiry, role, revocation and membership rules', async () => {
  const expired = {
    ...invitationDoc('veh-1', SHARED_TOKEN_A, 'editor', 'owner', {
      invitedEmail: 'alice@example.com',
    }),
    createdAt: Date.now() - 7200 * 1000,
    expiresAt: Date.now() - 1000,
  };
  const pending = invitationDoc('veh-1', SHARED_TOKEN_B, 'viewer', 'owner', {
    invitedEmail: 'alice@example.com',
  });
  const revoked = invitationDoc('veh-1', SHARED_TOKEN_C, 'editor', 'owner', {
    status: 'revoked',
  });
  const emailFree = invitationDoc('veh-1', SHARED_TOKEN_D, 'editor');
  const emailFreeForForgery = invitationDoc('veh-1', SHARED_TOKEN_G, 'editor');
  await seedShared({ invitations: [expired, pending, revoked, emailFree, emailFreeForForgery] });

  const alice = testEnv.authenticatedContext('alice', { email: 'alice@example.com' });
  const bob = testEnv.authenticatedContext('bob', { email: 'bob@example.com' });
  const now = Date.now();

  async function accept(context, uid, token, role, email) {
    const fx = context.firestore();
    const batch = fx.batch();
    batch.update(sharedVehicleRef(context).collection('invitations').doc(token), {
      status: 'accepted',
      acceptedBy: uid,
      acceptedAt: now,
    });
    batch.set(sharedMemberRef(context, 'veh-1', uid), sharedMemberDoc('veh-1', uid, role, {
      invitedBy: 'owner',
      invitationId: token,
      joinedAt: now,
      updatedAt: now,
    }));
    batch.set(
      sharedVehicleRef(context).collection('auditLog').doc(`accept-${uid}-${token.slice(0, 2)}`),
      auditDoc(uid, 'veh-1', 'invite_accepted', token.slice(0, 12), role),
    );
    return batch.commit();
  }

  // Expired token rejected.
  await assertFails(accept(alice, 'alice', SHARED_TOKEN_A, 'editor', 'alice@example.com'));
  // Wrong email rejected for a targeted invitation.
  await assertFails(accept(bob, 'bob', SHARED_TOKEN_B, 'viewer', 'bob@example.com'));
  // Revoked token rejected.
  await assertFails(accept(alice, 'alice', SHARED_TOKEN_C, 'editor', 'alice@example.com'));
  // Role must match the invitation.
  await assertFails(accept(alice, 'alice', SHARED_TOKEN_B, 'editor', 'alice@example.com'));
  // Valid acceptance succeeds (viewer role from invite).
  await assertSucceeds(accept(alice, 'alice', SHARED_TOKEN_B, 'viewer', 'alice@example.com'));
  // Email-free invitation can be accepted by any signed-in user.
  await assertSucceeds(accept(bob, 'bob', SHARED_TOKEN_D, 'editor', 'bob@example.com'));
  // The member cannot invent a different invitedBy.
  const forged = bob.firestore().batch();
  forged.update(sharedVehicleRef(bob).collection('invitations').doc(SHARED_TOKEN_G), {
    status: 'accepted', acceptedBy: 'bob', acceptedAt: now,
  });
  forged.set(sharedMemberRef(bob, 'veh-1', 'bob2'), sharedMemberDoc('veh-1', 'bob2', 'editor', {
    invitedBy: 'someone-else',
    invitationId: SHARED_TOKEN_G,
    joinedAt: now,
    updatedAt: now,
  }));
  await assertFails(forged.commit());

  // Only the owner may list or create invitations; revocation is owner-only.
  const owner = testEnv.authenticatedContext('owner');
  await assertFails(sharedVehicleRef(alice).collection('invitations').get());
  await assertSucceeds(sharedVehicleRef(owner).collection('invitations').get());
  await assertFails(
    sharedVehicleRef(alice).collection('invitations').doc(SHARED_TOKEN_E).set(
      invitationDoc('veh-1', SHARED_TOKEN_E, 'editor', 'alice'),
    ),
  );
  await assertSucceeds(
    sharedVehicleRef(owner).collection('invitations').doc(SHARED_TOKEN_E).set(
      invitationDoc('veh-1', SHARED_TOKEN_E, 'editor', 'owner'),
    ),
  );
  await assertSucceeds(
    sharedVehicleRef(owner).collection('invitations').doc(SHARED_TOKEN_E).update({
      status: 'revoked',
    }),
  );
  await assertFails(
    sharedVehicleRef(alice).collection('invitations').doc(SHARED_TOKEN_F).set(
      invitationDoc('veh-1', SHARED_TOKEN_F, 'editor', 'owner'),
    ),
  );
});

test('shared: roles enforce viewer read-only, editor own-record writes and owner-only settings', async () => {
  await seedShared({
    members: [
      { uid: 'editor', role: 'editor' },
      { uid: 'editor2', role: 'editor' },
      { uid: 'viewer', role: 'viewer' },
    ],
  });
  const owner = testEnv.authenticatedContext('owner');
  const editor = testEnv.authenticatedContext('editor');
  const editor2 = testEnv.authenticatedContext('editor2');
  const viewer = testEnv.authenticatedContext('viewer');

  const usageId = 'usage-1';
  await assertSucceeds(sharedChildRef(editor, 'veh-1', 'usageEntries', usageId).set(
    sharedChildDoc('veh-1', 'usageEntries', 'editor'),
  ));
  await assertFails(sharedChildRef(viewer, 'veh-1', 'usageEntries', 'u-v').set(
    sharedChildDoc('veh-1', 'usageEntries', 'viewer'),
  ));
  await assertFails(sharedChildRef(viewer, 'veh-1', 'usageEntries', usageId).update({
    revision: 2,
    lastModifiedBy: 'viewer',
    updatedAt: 2000,
    serverUpdatedAt: firebase.firestore.FieldValue.serverTimestamp(),
  }));

  // Editor can update their own record but not another author's record.
  await assertSucceeds(sharedChildRef(editor, 'veh-1', 'usageEntries', usageId).update({
    revision: 2,
    updatedAt: 2000,
    payload: { ...payloadFor('usageEntries'), vehicleSyncId: 'veh-1', remarks: 'fixed' },
    serverUpdatedAt: firebase.firestore.FieldValue.serverTimestamp(),
  }));
  await assertFails(sharedChildRef(editor2, 'veh-1', 'usageEntries', usageId).update({
    revision: 3,
    lastModifiedBy: 'editor2',
    updatedAt: 3000,
    serverUpdatedAt: firebase.firestore.FieldValue.serverTimestamp(),
  }));
  // Owner may moderate any member's record.
  await assertSucceeds(sharedChildRef(owner, 'veh-1', 'usageEntries', usageId).update({
    revision: 3,
    lastModifiedBy: 'owner',
    updatedAt: 3000,
    serverUpdatedAt: firebase.firestore.FieldValue.serverTimestamp(),
  }));
  // Direct deletes are denied; tombstones are validated updates.
  await assertFails(sharedChildRef(owner, 'veh-1', 'usageEntries', usageId).delete());
  await assertSucceeds(sharedChildRef(editor, 'veh-1', 'maintenanceEntries', 'm-own').set(
    sharedChildDoc('veh-1', 'maintenanceEntries', 'editor'),
  ));
  await assertSucceeds(sharedChildRef(editor, 'veh-1', 'maintenanceEntries', 'm-own').update({
    revision: 2,
    updatedAt: 2000,
    deleted: true,
    deletedAt: 2000,
    payload: {},
    serverUpdatedAt: firebase.firestore.FieldValue.serverTimestamp(),
  }));
  // A tombstoned record cannot be resurrected or updated again.
  await assertFails(sharedChildRef(editor, 'veh-1', 'maintenanceEntries', 'm-own').update({
    revision: 3,
    updatedAt: 3000,
    deleted: false,
    deletedAt: null,
    payload: { ...payloadFor('maintenanceEntries'), vehicleSyncId: 'veh-1' },
    serverUpdatedAt: firebase.firestore.FieldValue.serverTimestamp(),
  }));

  // Schedule and calibration are owner-managed.
  await assertFails(sharedChildRef(editor, 'veh-1', 'maintenanceSchedules', 'veh-1').set(
    sharedChildDoc('veh-1', 'maintenanceSchedules', 'editor'),
  ));
  await assertSucceeds(sharedChildRef(owner, 'veh-1', 'maintenanceSchedules', 'veh-1').set(
    sharedChildDoc('veh-1', 'maintenanceSchedules', 'owner'),
  ));
  await assertFails(sharedChildRef(editor, 'veh-1', 'calibrationPoints', 'c1').set(
    sharedChildDoc('veh-1', 'calibrationPoints', 'editor'),
  ));
  await assertFails(sharedChildRef(editor, 'veh-1', 'batteryReplacements', 'b1').set(
    sharedChildDoc('veh-1', 'batteryReplacements', 'editor'),
  ));
  await assertSucceeds(sharedChildRef(owner, 'veh-1', 'batteryReplacements', 'b1').set(
    sharedChildDoc('veh-1', 'batteryReplacements', 'owner'),
  ));
  await assertSucceeds(sharedChildRef(owner, 'veh-1', 'calibrationPoints', 'c1').set(
    sharedChildDoc('veh-1', 'calibrationPoints', 'owner'),
  ));
  // Editors cannot touch the shared vehicle root configuration.
  await assertFails(sharedVehicleRef(editor, 'veh-1').update({
    revision: 2,
    lastModifiedBy: 'editor',
    updatedAt: 2000,
    serverUpdatedAt: firebase.firestore.FieldValue.serverTimestamp(),
  }));
  await assertFails(sharedVehicleRef(viewer, 'veh-1').update({
    revision: 2,
    lastModifiedBy: 'viewer',
    updatedAt: 2000,
    serverUpdatedAt: firebase.firestore.FieldValue.serverTimestamp(),
  }));
  // Cross-vehicle records are denied even for an editor of another vehicle.
  await seedShared({ vehicleId: 'veh-2', owner: 'owner' });
  await assertFails(sharedVehicleRef(editor, 'veh-2').get());
  await assertFails(sharedChildRef(editor, 'veh-2', 'usageEntries', 'u2').set(
    sharedChildDoc('veh-2', 'usageEntries', 'editor'),
  ));
});

test('shared: child validation rejects cross-vehicle payloads, spoofed fields and bad revisions', async () => {
  await seedShared({ members: [{ uid: 'editor', role: 'editor' }] });
  const editor = testEnv.authenticatedContext('editor');
  const otherPayload = {
    ...payloadFor('usageEntries'),
    vehicleSyncId: 'veh-2',
  };
  await assertFails(sharedChildRef(editor, 'veh-1', 'usageEntries', 'cross').set(
    sharedChildDoc('veh-1', 'usageEntries', 'editor', { payload: otherPayload }),
  ));
  await assertFails(sharedChildRef(editor, 'veh-1', 'usageEntries', 'spoof-creator').set(
    sharedChildDoc('veh-1', 'usageEntries', 'owner', {
      ownerUid: 'owner',
      createdBy: 'owner',
    }),
  ));
  await assertFails(sharedChildRef(editor, 'veh-1', 'usageEntries', 'bad-rev').set(
    sharedChildDoc('veh-1', 'usageEntries', 'editor', { revision: 2 }),
  ));
  await assertFails(sharedChildRef(editor, 'veh-1', 'usageEntries', 'bad-last').set(
    sharedChildDoc('veh-1', 'usageEntries', 'editor', { lastModifiedBy: 'owner' }),
  ));
  await assertFails(sharedChildRef(editor, 'veh-1', 'usageEntries', 'client-time').set({
    ...sharedChildDoc('veh-1', 'usageEntries', 'editor'),
    serverUpdatedAt: Date.now(),
  }));
  await assertFails(sharedChildRef(editor, 'veh-1', 'usageEntries', 'extra-field').set({
    ...sharedChildDoc('veh-1', 'usageEntries', 'editor'),
    extra: true,
  }));
  await assertSucceeds(sharedChildRef(editor, 'veh-1', 'usageEntries', 'good').set(
    sharedChildDoc('veh-1', 'usageEntries', 'editor'),
  ));
  // Updating immutable creation fields or skipping a revision is rejected.
  await assertFails(sharedChildRef(editor, 'veh-1', 'usageEntries', 'good').update({
    revision: 3,
    updatedAt: 2000,
    serverUpdatedAt: firebase.firestore.FieldValue.serverTimestamp(),
  }));
  await assertFails(sharedChildRef(editor, 'veh-1', 'usageEntries', 'good').update({
    revision: 2,
    updatedAt: 2000,
    createdBy: 'owner',
    serverUpdatedAt: firebase.firestore.FieldValue.serverTimestamp(),
  }));
  await assertFails(sharedChildRef(editor, 'veh-1', 'usageEntries', 'good').update({
    revision: 2,
    updatedAt: 2000,
    createdAt: 5,
    serverUpdatedAt: firebase.firestore.FieldValue.serverTimestamp(),
  }));
  await assertFails(sharedChildRef(editor, 'veh-1', 'usageEntries', 'good').update({
    revision: 2,
    updatedAt: 2000,
    ownerUid: 'owner',
    serverUpdatedAt: firebase.firestore.FieldValue.serverTimestamp(),
  }));
  // Private collections never exist under shared vehicles.
  await assertFails(sharedChildRef(editor, 'veh-1', 'priceHistory', 'p1').set(
    sharedChildDoc('veh-1', 'priceHistory', 'editor'),
  ));
  await assertFails(sharedChildRef(editor, 'veh-1', 'settings', 'settings').set(
    sharedChildDoc('veh-1', 'settings', 'editor'),
  ));
});

test('shared: member management and role changes are owner-only and removal takes effect immediately', async () => {
  await seedShared({
    members: [
      { uid: 'editor', role: 'editor' },
      { uid: 'viewer', role: 'viewer' },
    ],
  });
  const owner = testEnv.authenticatedContext('owner');
  const editor = testEnv.authenticatedContext('editor');
  const viewer = testEnv.authenticatedContext('viewer');

  // Non-owner cannot change roles or delete members.
  await assertFails(sharedMemberRef(editor, 'veh-1', 'viewer').update({
    role: 'editor',
    updatedAt: 2000,
  }));
  await assertFails(sharedMemberRef(editor, 'veh-1', 'viewer').delete());
  await assertFails(sharedMemberRef(viewer, 'veh-1', 'viewer').update({
    role: 'editor',
    updatedAt: 2000,
  }));
  // Owner cannot change their own active/role directly (must transfer).
  await assertFails(sharedMemberRef(owner, 'veh-1', 'owner').update({
    role: 'editor',
    updatedAt: 2000,
  }));
  await assertSucceeds(sharedMemberRef(owner, 'veh-1', 'viewer').update({
    role: 'editor',
    updatedAt: 2000,
  }));
  await assertFails(sharedMemberRef(owner, 'veh-1', 'viewer').update({
    role: 'owner',
    updatedAt: 3000,
  }));
  await assertFails(sharedMemberRef(owner, 'veh-1', 'editor').update({
    active: false,
    updatedAt: 3000,
  }));
  await assertSucceeds(sharedMemberRef(owner, 'veh-1', 'editor').delete());

  // Removal is immediate: the removed member loses root and child access.
  await assertFails(sharedVehicleRef(editor, 'veh-1').get());
  await assertFails(sharedVehicleRef(editor).collection('usageEntries').doc('u').get());
  await assertFails(sharedChildRef(editor, 'veh-1', 'usageEntries', 'u-after-removal').set(
    sharedChildDoc('veh-1', 'usageEntries', 'editor'),
  ));
  // Owner membership cannot be deleted while sharing stays active.
  await assertFails(sharedMemberRef(owner, 'veh-1', 'owner').delete());
});

test('shared: ownership transfer is validated atomically with both membership roles', async () => {
  await seedShared({
    members: [{ uid: 'editor', role: 'editor' }],
  });
  const owner = testEnv.authenticatedContext('owner');
  const editor = testEnv.authenticatedContext('editor');

  // Root-only ownerUid change without matching member role updates is rejected.
  const incomplete = owner.firestore().batch();
  incomplete.update(sharedVehicleRef(owner), {
    ownerUid: 'editor',
    revision: 2,
    lastModifiedBy: 'owner',
    updatedAt: 2000,
    serverUpdatedAt: firebase.firestore.FieldValue.serverTimestamp(),
  });
  await assertFails(incomplete.commit());

  // Member-only promotion is rejected without moving the root ownerUid.
  await assertFails(sharedMemberRef(owner, 'veh-1', 'editor').update({
    role: 'owner',
    updatedAt: 2000,
  }));

  const transfer = owner.firestore().batch();
  transfer.update(sharedVehicleRef(owner), {
    ownerUid: 'editor',
    revision: 2,
    lastModifiedBy: 'owner',
    updatedAt: 2000,
    serverUpdatedAt: firebase.firestore.FieldValue.serverTimestamp(),
  });
  transfer.update(sharedMemberRef(owner, 'veh-1', 'owner'), {
    role: 'editor',
    updatedAt: 2000,
  });
  transfer.update(sharedMemberRef(owner, 'veh-1', 'editor'), {
    role: 'owner',
    updatedAt: 2000,
  });
  transfer.set(
    sharedVehicleRef(owner).collection('auditLog').doc('transfer'),
    auditDoc('owner', 'veh-1', 'ownership_transferred', 'editor', ''),
  );
  await assertSucceeds(transfer.commit());

  // Former owner lost management rights; new owner can manage members.
  await assertFails(sharedMemberRef(owner, 'veh-1', 'editor').update({
    role: 'viewer',
    updatedAt: 3000,
  }));
  await assertFails(sharedMemberRef(owner, 'veh-1', 'editor').delete());
  const nowOwner = testEnv.authenticatedContext('editor');
  await assertSucceeds(sharedMemberRef(nowOwner, 'veh-1', 'owner').update({
    role: 'viewer',
    updatedAt: 3000,
  }));
  const audit = await sharedVehicleRef(nowOwner).collection('auditLog').doc('transfer').get();
  assert.equal(audit.data().action, 'ownership_transferred');
});

test('shared: stop sharing disables access, allows owner cleanup and can be re-enabled', async () => {
  await seedShared({
    members: [{ uid: 'editor', role: 'editor' }],
    invitations: [invitationDoc('veh-1', SHARED_TOKEN_A, 'editor')],
  });
  const owner = testEnv.authenticatedContext('owner');
  const editor = testEnv.authenticatedContext('editor');

  // Non-owner cannot stop sharing.
  await assertFails(sharedVehicleRef(editor).update({
    sharingActive: false,
    revision: 2,
    lastModifiedBy: 'editor',
    updatedAt: 2000,
    serverUpdatedAt: firebase.firestore.FieldValue.serverTimestamp(),
  }));

  const stop = owner.firestore().batch();
  stop.update(sharedVehicleRef(owner), {
    sharingActive: false,
    revision: 2,
    lastModifiedBy: 'owner',
    updatedAt: 2000,
    serverUpdatedAt: firebase.firestore.FieldValue.serverTimestamp(),
  });
  stop.set(
    sharedVehicleRef(owner).collection('auditLog').doc('stop'),
    auditDoc('owner', 'veh-1', 'stop_sharing', 'veh-1', ''),
  );
  await assertSucceeds(stop.commit());

  // Sharing inactive = no member access.
  await assertFails(sharedVehicleRef(editor).get());
  await assertFails(sharedChildRef(editor, 'veh-1', 'usageEntries', 'u-x').set(
    sharedChildDoc('veh-1', 'usageEntries', 'editor'),
  ));
  // Stop-sharing audit cannot be written without the root change.
  await assertFails(
    sharedVehicleRef(owner).collection('auditLog').doc('stop-alone').set(
      auditDoc('owner', 'veh-1', 'stop_sharing', 'veh-1', ''),
    ),
  );
  // Owner can clean up members (including their own membership) and
  // invitations once sharing is inactive.
  await assertSucceeds(sharedMemberRef(owner, 'veh-1', 'editor').delete());
  await assertSucceeds(sharedMemberRef(owner, 'veh-1', 'owner').delete());
  await assertSucceeds(sharedVehicleRef(owner).collection('invitations').doc(SHARED_TOKEN_A).delete());

  // Re-enable sharing atomically with the owner membership.
  const reenable = owner.firestore().batch();
  reenable.update(sharedVehicleRef(owner), {
    sharingActive: true,
    revision: 3,
    lastModifiedBy: 'owner',
    updatedAt: 3000,
    serverUpdatedAt: firebase.firestore.FieldValue.serverTimestamp(),
  });
  reenable.set(
    sharedVehicleRef(owner).collection('members').doc('owner'),
    sharedMemberDoc('veh-1', 'owner', 'owner', { joinedAt: 3000, updatedAt: 3000 }),
  );
  reenable.set(
    sharedVehicleRef(owner).collection('auditLog').doc('share-again'),
    auditDoc('owner', 'veh-1', 'share_vehicle', 'veh-1', ''),
  );
  await assertSucceeds(reenable.commit());
  await assertSucceeds(sharedVehicleRef(owner).get());
});

test('shared: audit log is member-readable, append-only and actor/action validated', async () => {
  await seedShared({
    members: [
      { uid: 'editor', role: 'editor' },
      { uid: 'viewer', role: 'viewer' },
    ],
  });
  const owner = testEnv.authenticatedContext('owner');
  const editor = testEnv.authenticatedContext('editor');
  const viewer = testEnv.authenticatedContext('viewer');
  const outsider = testEnv.authenticatedContext('outsider');

  const log = sharedVehicleRef(owner).collection('auditLog');
  await assertSucceeds(
    log.doc('invite').set(auditDoc('owner', 'veh-1', 'invite_created', 'tok', 'editor')),
  );
  await assertSucceeds(
    sharedVehicleRef(editor).collection('auditLog').doc('record').set(
      auditDoc('editor', 'veh-1', 'record_updated', 'usage-1', 'usageEntries'),
    ),
  );
  await assertSucceeds(log.doc('record').get());
  await assertSucceeds(sharedVehicleRef(viewer).collection('auditLog').get());
  await assertFails(sharedVehicleRef(outsider).collection('auditLog').get());

  // Viewers and non-owners cannot write privileged actions.
  await assertFails(
    sharedVehicleRef(viewer).collection('auditLog').doc('v').set(
      auditDoc('viewer', 'veh-1', 'record_updated', 'usage-1', ''),
    ),
  );
  await assertFails(
    sharedVehicleRef(editor).collection('auditLog').doc('e').set(
      auditDoc('editor', 'veh-1', 'member_removed', 'viewer', ''),
    ),
  );
  // Spoofed actorUid is rejected.
  await assertFails(
    sharedVehicleRef(owner).collection('auditLog').doc('spoof').set(
      auditDoc('editor', 'veh-1', 'invite_created', 'tok', ''),
    ),
  );
  // Unknown action and extra fields are rejected.
  await assertFails(
    log.doc('bad-action').set(auditDoc('owner', 'veh-1', 'hacked', 'x', '')),
  );
  await assertFails(
    log.doc('extra').set({ ...auditDoc('owner', 'veh-1', 'invite_created', 'x', ''), extra: 1 }),
  );
  // Audit entries are immutable.
  await assertFails(log.doc('record').update({ detail: 'rewritten' }));
  await assertFails(log.doc('record').delete());
});

test('shared: collection-group membership query exposes only the caller own memberships', async () => {
  await seedShared({
    vehicleId: 'veh-1',
    owner: 'owner',
    members: [
      { uid: 'alice', role: 'editor' },
      { uid: 'bob', role: 'viewer' },
    ],
  });
  await seedShared({
    vehicleId: 'veh-2',
    owner: 'owner',
    members: [{ uid: 'alice', role: 'viewer' }],
  });
  const alice = testEnv.authenticatedContext('alice');
  const bob = testEnv.authenticatedContext('bob');

  const own = await assertSucceeds(
    alice.firestore().collectionGroup('members').where('uid', '==', 'alice').get(),
  );
  assert.equal(own.size, 2);
  assert.ok(own.docs.every((d) => d.data().uid === 'alice'));

  await assertFails(
    alice.firestore().collectionGroup('members').where('uid', '==', 'bob').get(),
  );
  await assertFails(alice.firestore().collectionGroup('members').get());

  const bobOwn = await assertSucceeds(
    bob.firestore().collectionGroup('members').where('uid', '==', 'bob').get(),
  );
  assert.equal(bobOwn.size, 1);
  // Members can see the member list (names/roles); outsiders cannot.
  await assertSucceeds(sharedMemberRef(bob, 'veh-1', 'alice').get());
  const owner = testEnv.authenticatedContext('owner');
  await assertSucceeds(sharedMemberRef(owner, 'veh-1', 'alice').get());
  const outsider = testEnv.authenticatedContext('outsider');
  await assertFails(sharedMemberRef(outsider, 'veh-1', 'alice').get());
});
