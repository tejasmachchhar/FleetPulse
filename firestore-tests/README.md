# Firestore Security Rules tests

This directory contains the Release 2 + Release 3 rules test suite (**25
tests**) for [`firestore.rules`](../firestore.rules). The tests run the
repository's real rules against the **local Firestore emulator** using
`@firebase/rules-unit-testing`; they never contact a production Firebase
project and require no credentials or `google-services.json`. The repository's
rules were also deployed to the configured local test project
`fleetpulse-b9735`: last redeployed on 2026-12-26 and the deployed ruleset
verified byte-identical to local `firestore.rules` (ruleset
`3ac52529-8867-41c5-a68a-a05ea5750a33`, 38,655 bytes, SHA-256
`aad8e336e6b5a0bf57d6e9cbf322bad6e02d584ae94591d7f8c6ec869bc5f3b5`); the
prior 2026-12-24 ruleset was `5696f5f5-9ac9-4dfa-a1f3-fb2d6eb2fe31` (40,825
bytes).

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

Release 2 personal sync rules (12 tests):

- unauthenticated requests denied
- cross-account reads, writes, updates and deletes denied
- unknown collections, root documents, deeper subcollections and malformed
  document IDs denied
- valid documents accepted in every synchronised collection
- envelope validation: ownership, `entityType`, server timestamp,
  `revision`, schema version, content hash, device ID and metadata fields
- payload validation for every collection (required fields, allowed keys,
  types, date formats, ranges and enum values), including optional-field type
  denials (`batteryCapacity`, `initialOperatingHours`, `socBefore`,
  `baselineOdometer`, `socAfter`, `evPlausibleMin`) and full vehicle payload
  create/archive updates on personal and shared roots within Firestore's
  1,000-expression evaluation budget
- optimistic-concurrency update rules: `revision + 1`, immutable owner and
  creation fields
- tombstone validation and finality (the singleton `settings` document is the
  only explicit exception)
- owner-only hard delete used by the account-deletion cleaner
- personal collection `get`/`list` split allows owner list/count queries while
  denying malformed/other-account document reads
- static checks that no permissive public/test rules are present

Release 3 shared-vehicle rules (13 tests):

- non-members denied shared vehicle/member/record reads and invitations preview
  requires a signed-in user with the exact token
- atomic owner share of an existing vehicle preserving identity/history
- owner share transaction may read the absent shared root and its own absent
  membership before creation (rules validation still enforces the write)
- invitation acceptance transaction reads only the invitation and the invitee's
  own absent membership (not the shared root)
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

These tests prove the rules file against the local emulator. In the local test
workspace `firestore.rules` and `firestore.indexes.json` (including the
collection-group `members.uid` index) were deployed to `fleetpulse-b9735` and
the remote ruleset verified byte-identical to the local file: the rules were
redeployed on 2026-12-26 after the vehicle payload-validator refactor (38,655
bytes, ruleset `3ac52529-8867-41c5-a68a-a05ea5750a33`), and the emulator suite
passes 25/25. A configured debug build earlier verified real Google sign-in and
same-device two-account owner/editor sharing flows. A fresh clone/CI still needs `app/google-services.json`,
Firestore creation, deployment of `firestore.rules`/`firestore.indexes.json`,
and configured device verification as described in
[`../docs/FIREBASE_SETUP.md`](../docs/FIREBASE_SETUP.md) and
[`../docs/SHARING.md`](../docs/SHARING.md). Two-device live refresh, cross-app
deep-link/share-sheet hand-off, runtime viewer role, and configured account
deletion remain unverified.
