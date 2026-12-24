# Firestore Security Rules tests

This directory contains the Release 2 + Release 3 rules test suite (22 tests)
for [`firestore.rules`](../firestore.rules). The tests run the repository's real
rules against the **local Firestore emulator** using
`@firebase/rules-unit-testing`; they never contact a production Firebase
project and require no credentials or `google-services.json`.

## Requirements

- Node.js 20+ (the pinned `@firebase/rules-unit-testing` 6.0.0 package declares
  Node 24+; use Node 24 if available)
- Java 17+ (for the Firestore emulator; `firebase-tools` 13.35.1 supports Java 17, unlike version 16 which requires Java 25)
- Internet access only on first run to download `firebase-tools` and the
  emulator JAR. After that the tests run offline.

## Run

```bash
cd firestore-tests
npm install --no-audit --no-fund
npm test
```

`npm test` runs `firebase emulators:exec --only firestore --project
demo-fleetpulse "node --test rules.test.js"`, so the emulator starts, the suite
runs, and the emulator shuts down automatically. `node_modules/` is ignored by
Git and is never committed.

If `firebase` is already installed globally:

```bash
firebase emulators:exec --only firestore --project demo-fleetpulse \
  "node --test firestore-tests/rules.test.js"
```

## Coverage

Release 2 personal sync rules (11 tests):

- unauthenticated requests denied
- cross-account reads, writes, updates and deletes denied
- unknown collections, root documents, deeper subcollections and malformed
  document IDs denied
- valid documents accepted in every synchronised collection
- envelope validation: ownership, `entityType`, server timestamp,
  `revision`, schema version, content hash, device ID and metadata fields
- payload validation for every collection (required fields, allowed keys,
  types, date formats, ranges and enum values)
- optimistic-concurrency update rules: `revision + 1`, immutable owner and
  creation fields
- tombstone validation and finality (the singleton `settings` document is the
  only explicit exception)
- owner-only hard delete used by the account-deletion cleaner
- static checks that no permissive public/test rules are present

Release 3 shared-vehicle rules (11 tests):

- non-members denied shared vehicle/member/record reads and invitations preview
  requires a signed-in user with the exact token
- atomic owner share of an existing vehicle preserving identity/history
- invitation acceptance single-use/expiry/email/role checks, revocation and
  duplicate-membership denial
- viewer read-only, editor own-record writes, owner-only vehicle/schedule/
  calibration configuration, and shared record revision/creator immutability
- cross-vehicle payload binding, spoofed creator/owner fields and stale
  revisions rejected
- owner-only member/role management, immediate access loss after removal,
  atomic ownership transfer, and stop sharing/re-enable cleanup
- member-readable append-only actor/action-bound audit log
- collection-group membership discovery privacy (`members.uid` index)

## Real project deployment

These tests only prove the rules file. A real Firebase project still needs
`app/google-services.json`, Firestore creation, deployment of `firestore.rules`
and `firestore.indexes.json` (including the collection-group `members.uid`
index), and configured device verification as described in
[`../docs/FIREBASE_SETUP.md`](../docs/FIREBASE_SETUP.md) and
[`../docs/SHARING.md`](../docs/SHARING.md).
