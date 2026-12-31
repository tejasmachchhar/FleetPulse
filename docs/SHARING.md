# Multi-User Vehicle Sharing & Collaborative Logging (Release 3)

This document is the authoritative reference for FleetPulse's optional
multi-user vehicle sharing: architecture, invitation flow, roles/permissions,
record scope, attribution/audit, offline and conflict behaviour, Firestore and
Room schemas, Security Rules, migrations, verification, deployment, and known
limitations. Release 2 personal sync remains the base; see
[CLOUD_SYNC.md](CLOUD_SYNC.md).

Related documents: [ARCHITECTURE.md](ARCHITECTURE.md) ·
[DATABASE_SCHEMA.md](DATABASE_SCHEMA.md) · [CLOUD_SYNC.md](CLOUD_SYNC.md) ·
[FIREBASE_SETUP.md](FIREBASE_SETUP.md) · [SECURITY.md](../SECURITY.md) ·
[PRIVACY.md](../PRIVACY.md) · [VERIFICATION.md](VERIFICATION.md) ·
[USER_GUIDE.md](USER_GUIDE.md).

## Status and verification boundary

- **Implemented in FleetPulse 5.7.0; unchanged in the 5.7.1 patch rebuild;
  included in FleetPulse 5.7.2 (2026-12-26), FleetPulse 5.8.0 (2026-12-27),
  FleetPulse 5.9.0 (2026-12-28, optional vehicle calibration metadata
  propagation only, no sharing schema/rule-model changes), and FleetPulse
  5.10.0 (2026-12-28, payback redesign only, no sharing schema/rule-model
  changes), and FleetPulse 5.11.0 (2026-12-29, UI/usability and app-update work
  only, no sharing schema/rule-model changes):** Room schema **v12**
  (v11 makes shared membership rows per account; v12 adds additive vehicle
  full-charge/calibration metadata), backup format **v8**
  (optional `sharedVehicleId` metadata), sharing
  gateway/engine/routing, invitation links/codes and Android share sheet,
  sharing UI/dialogs, attribution labels, Firestore rules, indexes, emulator
  rules tests, JVM tests, and Room migration tests.
- **Verified 2026-12-24:** `./scripts/verify.sh` green with **408 JVM tests in
  43 files** (including `SharingTest`, 23 tests, and `SyncManagerTest`, 9 tests),
  lint 0 errors, debug APK built; `firestore-tests` **24/24** passing against the
  local Firestore emulator; `MigrationTest` **6/6** passing on the
  `emulator-5554` Android emulator (including the new v10→v11 migration).
- **v5.7.2 fixes verified 2026-12-26:** `./scripts/verify.sh` green with
  **417 JVM tests in 43 files** (`SharingTest` 27, `SyncManagerTest` 11,
  `SyncRestorePlannerTest` 8, `BackupV8SyncTest` 4), lint 0 errors; rules
  emulator **25/25**; deployed rules redeployed to `fleetpulse-b9735` and
  verified byte-identical to local `firestore.rules` (38,655 bytes, ruleset
  `3ac52529-8867-41c5-a68a-a05ea5750a33`, SHA-256
  `aad8e336e6b5a0bf57d6e9cbf322bad6e02d584ae94591d7f8c6ec869bc5f3b5`). Restore
  now synthesizes read-only `UNVERIFIED` shared-membership placeholders for
  legacy v8 backups and reconciles them through sync; see §5, §8 and §10.
- **v5.8.0 verification (2026-12-27):** `./scripts/verify.sh` green with
  **425 JVM tests in 44 files** (`SharingTest` 28, including shared-calibration
  propagation/replacement and non-owner write rejection); lint 0 errors
  (29 warnings); debug APK built. No Room schema, backup format, or sharing
  rules changes; device/manual verification of the new import picker and
  display labels remains pending.
- **Milestone 8 battery replacements (unreleased working tree, 2026-12-31):**
  `batteryReplacements` syncs through the existing shared child route with
  **owner-only writes** (members read-only), and generation metadata rides the
  existing vehicle/usage/calibration payloads with Gen 1 defaults. Local
  rules/tests were updated (**26/26 passed locally**, not deployed). Room
  schema is **v15**, backup format **v9** with legacy defaults. Verified with
  **551 JVM tests / 55 files** (`SharingTest` 29), lint 0 errors / 29 warnings,
  debug APK built; no version bump, release, or rules deployment; shared
  replacement UI/device flows remain manual pending.
- **v5.14.0 Milestone 7 history analytics (2026-12-31):** adds no sharing schema, payload, permission, rules or sync changes; History analytics is a read-only local projection over existing records and its display preferences are local-only DataStore values (never synced or shared). Verified on the version-bumped tree: `HistoryAnalyticsTest` 10 with **541 JVM tests / 53 files**, lint 0 errors / 29 warnings, debug APK 27,068,595 bytes (`5.14.0` / versionCode 27), no rules deployment. See [VERIFICATION.md](VERIFICATION.md) for release verification.
- **v5.13.0 Milestone 6 advanced costs (2026-12-30/31):** vehicle ownership/BaaS
  and petrol-comparison fields and settings solar fields sync through the
  existing personal/shared vehicle and private settings payload mappings as
  optional fields with safe legacy/invalid defaults; unset nullable Milestone 6
  fields are omitted from encoded payloads to stay inside Firestore's
  1,000-expression rules budget. Backup v8 stays format v8 with optional
  fields; `firestore.rules` allowlists/validates the new fields and the local
  emulator suite **passed 26/26** on 2026-12-30 (not deployed). JVM
  verification on the version-bumped tree: `./scripts/verify.sh` green with
  **531 tests / 52 files**, lint 0 errors / 29 warnings, debug APK 26,970,287
  bytes with badging `5.13.0` / versionCode 26; Room schema v14
  (`MIGRATION_13_14`) and `MigrationTest` **9/9 passed** on `emulator-5554`
  (Android 17). Targeted emulator UI pass covered the ownership/BaaS/petrol
  form, Dashboard/Analysis savings cards and Settings solar validation/persistence
  with no FATAL/ANR; no shared formula semantics or permissions change.
- **v5.12.0 range reserve verification (2026-12-29):** settings
  `reservePercent` (default 15%, 0–50) is part of existing private settings sync
  encode/decode (v1 payload schema, optional field with legacy/invalid fallback
  15). Firestore rules allowlist and range-validate `settings.reservePercent`
  (null or numeric 0–50) with local emulator cases added to
  `firestore-tests/rules.test.js`; rules were not deployed and those updated
  emulator cases were not run in this pass. JVM coverage includes
  `SyncEntityMapperTest` and `RangeRecommendationTest`; no shared-vehicle
  formula semantics or permissions change. Release verification: **510 JVM
  tests in 51 files**, lint 0 errors / 29 warnings, debug APK built; Room schema
  **v13** (additive `app_settings.reservePercent` + compiled v12→v13 test),
  backup format **v8** with optional field.
- **v5.11.0 release verification (2026-12-29):**
  `./scripts/verify.sh` green with **498 JVM tests in 50 files** (UI/usability
  polish and app-update work; `SharingTest` 28 unchanged). Room schema stays
  **v12**, backup format stays **v8**, Firestore rules/indexes are unchanged
  from v5.10.0. Release publication and asset verification are recorded in
  [VERIFICATION.md](VERIFICATION.md) and
  [development/RELEASE_HISTORY.md](development/RELEASE_HISTORY.md).
- **v5.10.0 release verification (2026-12-28):**
  `./scripts/verify.sh` green with **448 JVM tests in 45 files** (payback
  redesign only; `SharingTest` 28 unchanged). Room schema stays **v12**,
  backup format stays **v8**, Firestore rules/indexes are unchanged from
  v5.9.0. Published `v5.10.0` on 2026-12-28T05:04:18Z (Release run
  `52228008261`, Android CI `52228003928`); signed assets/checksums/v2
  signature/Firebase resources verified offline. The release-signed APK was not
  installed on the POCO F5 because the on-phone 5.9.0/22 is debug-signed with a
  different key; no uninstall or data clearing was performed, so payback UI
  flows remain device/manual pending. See [VERIFICATION.md](VERIFICATION.md).
- **v5.9.0 verification (2026-12-28):**
  `./scripts/verify.sh` green with **443 JVM tests in 45 files**
  (`SharingTest` 28 still, now including owner-confirmed calibration metadata
  propagation to members and non-owner observation-metadata protection);
  `:app:lintRelease :app:assembleRelease :app:bundleRelease` green; rules
  emulator **25/25** including optional vehicle full-charge/calibration
  metadata allowlist and validation cases. Room schema is **v12** (v11
  per-account composite key unchanged; v12 adds nullable/defaulted vehicle
  metadata columns). Backup format stays **v8**. Rules and indexes were
  redeployed to `fleetpulse-b9735` on 2026-12-28 and verified byte-identical
  to local `firestore.rules` (ruleset `1713642f-abcd-4504-a3c2-c5a199d4feb0`,
  39,713 bytes, SHA-256
  `72b53825a888c4e38e5c55de4b9bd24b467be72a97378f16a9edaf231bd43635`);
  `MigrationTest` **7/7** passed on `emulator-5554` including v11→v12.
  Non-owner shared members never write owner-only vehicle metadata; their
  usage logs can still inform the read-only calibration status display from
  local usage entries. A targeted POCO F5 configured-debug pass covered the
  Quick Entry lower-voltage Full Charge warning/action, Battery Calibration
  Status card, conflict explanation, and confirmed adaptive update with
  lower/middle points preserved.
- **Real configured project verified 2026-12-24 (`fleetpulse-b9735`):** with the
  local (gitignored) `app/google-services.json`, registered debug SHA-1, and
  deployed rules/indexes, a configured debug build on the POCO F5 verified real
  Google sign-in and same-device two-account owner/editor flows against
  production Firestore: sharing an existing vehicle with ID/history preserved,
  editor offline add/edit/delete of own entries, no edit/delete on another
  member's entry, invitation creation via UI and acceptance via the
  `{vehicleId}:{token}` code (plus email-mismatch, revoked, and already-used
  denials), owner removal with server membership deletion and preserved failed
  local pending record never uploaded under another account, atomic ownership
  transfer both directions, stop sharing returning owner data to personal sync,
  re-sharing, and backup-restore/shared-vehicle delete guards. Deployed rules
  matched that day's local `firestore.rules` byte-for-byte (40,825 bytes;
  ruleset `5696f5f5-9ac9-4dfa-a1f3-fb2d6eb2fe31`; superseded by the
  2026-12-26 redeploy above) and the `members.uid` collection-group index is
  deployed. The project is left with one active shared vehicle (owner +
  editor, shared history including a member-created 180 km entry and one
  tombstone).
- **Not verified against a real project:** two separate physical devices (live
  listener refresh on a second device, concurrent conflict convergence),
  cross-app deep-link/share-sheet hand-off (`fleetpulse://invite` was not
  exercised end-to-end; acceptance used **Join shared** with the code),
  real-backend viewer-role behavior, configured account deletion, and full
  multi-device personal-sync/conflict flows. These are covered by JVM/rules
  tests or remain deployment-gated. Do not describe Release 3 as
  production-ready for multi-device live-refresh use until those are exercised;
  these gates remain open in v5.9.0 (and v5.8.0/v5.7.2). `app/google-services.json` is not committed
  to the repository, so fresh clones and Android CI builds remain guest-only
  until configuration is supplied; published v5.7.1+ release artifacts receive
  the config from the encrypted `FIREBASE_GOOGLE_SERVICES_JSON` Actions secret
  at build time (the historical v5.7.0 public release was guest-only).

## 1. Architecture

- **One canonical shared vehicle per `vehicleId`.** The owner shares an existing
  local vehicle; its stable sync ID (`syncId`, UUID assigned by Release 2)
  becomes the shared root document ID `/sharedVehicles/{vehicleId}`. Members
  never receive a copied cloud vehicle with a new identity and every member's
  local Room rows refer to that same canonical shared vehicle.
- **Room stays local-first and authoritative for UI/calculations.** Shared
  records are written to Room first with `sync_records.sharedVehicleId` routing
  metadata, then pushed by `SyncEngine` through `CloudSyncGateway` →
  `FirestoreSyncGateway` under `/sharedVehicles/{vehicleId}/...`. All existing
  calculation formulas and the local engine are unchanged.
- **Rules-only trust model (no Cloud Functions).** `firestore.rules` is the
  server-side authority for membership, roles, invitation single-use/expiry,
  immutable attribution fields, revision checks, and cross-vehicle payload
  binding. The client performs the same checks for immediate UX and offline
  feedback but never substitutes client checks for server enforcement. There
  are no deployed backend functions.
- **Shared route routing:** `SyncWriteHook` resolves a local write's
  `sharedVehicleId` from the parent vehicle sync record (or existing metadata)
  for shared-scope entity types. `SyncEngine` handles shared memberships,
  typed shared listeners, pull/push per shared root, conflict merging,
  revocation, and stop-sharing. Personal `/users/{uid}/...` push/pull ignores
  shared rows (`sharedVehicleId != null`).
- **Membership metadata mirror:** Room tables cache the current member's shared
  vehicle/members/invitations/cursors for UI and offline state. `shared_vehicles`
  is keyed by `(vehicleSyncId, memberUid)` (schema v11), so two signed-in
  accounts on the same device keep independent owner/editor/viewer roles and
  statuses for the same canonical vehicle. Every active member has a local
  mirror of the canonical vehicle and shared history; owner and editor writes
  are attributed and synchronized to all active members. On first sync, an
  account with no personal local/cloud rows still runs the merge pull so
  existing shared memberships, roots, and history are discovered before the
  account is marked ready.
- **Targeted real-time refresh:** while the UI is started, foreground listeners
  observe the current member's membership documents (collection group `members`
  where `uid == auth.uid`) and targeted paths for active shared vehicles (root
  plus shared child collections). Initial snapshots are skipped and events are
  debounced (1.5 s) before triggering an incremental sync; there is no polling
  and no global Firestore collection listener. Listeners are removed on
  stop/sign-out via `callbackFlow` cleanup, and Room updates trigger
  recomputation automatically.
- **Failures are safe:** sharing/re-share/stop-sharing/transfer operations use
  server transactions and leave local state/metadata intact if the server call
  fails; invitation acceptance creates metadata only after the server
  transaction succeeds.

### Existing-vehicle migration onto sharing

1. Owner selects **Share** on an existing private vehicle that is synced to the
   owner's personal path.
2. `SharingManager.shareExistingVehicle` reads the local vehicle and its
   non-deleted in-scope child records, computes canonical payloads/hashes, and
   calls `FirestoreSyncGateway.shareVehicle`.
3. In one server transaction the gateway creates/updates the canonical shared
   root (preserving stable ID; revision 1 on first share), the owner's
   membership document, all shared child documents with the **same `syncId`s**,
   and an audit entry; after shared copies are durable it removes the owner's
   old personal copies (`/users/{uid}/...`) so history/vehicle aren't
   duplicated.
4. The client then stamps local `sync_records` with
   `sharedVehicleId = vehicleId`, `syncState = SYNCED`, remote revision, canonical
   base payload/hash, and records owner membership/cursors. A pre-existing
   personal cloud copy is replaced, not duplicated; subsequent syncs are
   idempotent.
5. Re-sharing after **Stop sharing** updates the existing shared root with the
   same ID, recreates the owner membership, and keeps all existing shared
   historical records; local owner rows route back to `/sharedVehicles/...`.
   Failure before the server transaction leaves the vehicle private and local
   data untouched.

## 2. Invitation workflow

- **Where:** Vehicles → vehicle card **Share/Manage** opens the share/manage
  dialog. **Invite member** asks for editor/viewer role and an optional email
  (email-free link invitations are supported). **Join shared** on Vehicles,
  plus `fleetpulse://invite?...` deep links handled by `MainActivity`, open the
  invitation accept dialog.
- **Token/link:** `SharingManager.generateToken()` creates a 256-bit URL-safe
  random token (43 characters, `SecureRandom`, never derived from vehicle/user
  IDs). Invitation document ID is the token under
  `/sharedVehicles/{vehicleId}/invitations/{token}`. Link format is
  `fleetpulse://invite?v={vehicleId}&t={token}`; manual code format is
  `{vehicleId}:{token}` (`InvitationCodec` parses both). No Firebase Dynamic
  Links are used. The app's manifest intent filter handles `fleetpulse://invite`,
  and the link/code can be shared via Android's share sheet or copied.
- **Expiry:** invitations expire after **7 days** (`INVITATION_TTL_MS`); rules
  require `expiresAt > request.time.toMillis()` at acceptance.
- **Preview and acceptance:** the invitee must be signed in with cloud sync
  enabled. `previewInvitation` fetches the invitation (signed-in `get` requires
  the exact token path; listing is owner-only) and rejects accepted/revoked/
  expired invitations or an email mismatch. `acceptInvitation` runs a server
  transaction that validates the root is active, the invitation is `pending`
  and unexpired, checks optional intended email against the Google account
  email, rejects duplicate membership, consumes the token (`status=accepted`,
  `acceptedBy`, `acceptedAt` once), creates only the invitee's membership
  document with role/`invitedBy`/`invitationId`, and appends an audit entry.
  Reuse of an accepted/revoked token is rejected.
- **Offline registration/acceptance:** preview and acceptance require
  connectivity and explain that cloud connectivity is needed (`CloudTransientException`
  → user-safe "Connect to the internet…" message); the link is never accepted
  locally offline, so a token cannot be consumed without the server transaction.
  A signed-out or sync-disabled invitee gets a direct prompt to sign in/enable
  sync first. Email-free invitations work for both existing and new Google
  accounts (Firebase Auth creates the new account on sign-in); no vehicle-ID-only
  link grants access.
- **Revocation/removal:** owner can revoke a pending invitation (status becomes
  `revoked`, enforced by rules) or remove an active member. Removal disables the
  member immediately server-side (membership deleted; rules check membership on
  every read/write).

## 3. Roles and permission matrix

| Capability | Owner | Editor | Viewer |
|---|---|---|---|
| Read shared vehicle + shared history | Yes | Yes | Yes |
| Change vehicle configuration/setup | Yes | No | No |
| Change service schedule (`maintenanceSchedules`) | Yes | No | No |
| Change calibration points (`calibrationPoints`) | Yes | No | No |
| Add usage/fuel/charging/ride-only, maintenance, reserve entries | Yes | Yes | No |
| Edit/delete own shared records | Yes | Yes | No |
| Edit/delete another member's shared records | Yes | No | No |
| Create/revoke invitations | Yes | No | No |
| Remove members / change roles (editor↔viewer) | Yes | No | No |
| Transfer ownership (owner-confirmed atomic swap) | Yes | No | No |
| Stop sharing (owner-confirmed) | Yes | No | No |
| Manage tariffs/settings (private, not shared) | Personal only | Personal only | Personal only |

- **Editor deletion/update policy:** editors may edit/delete only records whose
  immutable `createdBy` equals their UID (and only via tombstone revision
  updates, never hard deletes). The owner may edit/delete any shared record.
  This policy is enforced both in UI/menu visibility/view-model guards and in
  Firestore rules.
- **Viewers are read-only:** UI hides/disables write actions with an explanatory
  hint, view-model guards reject writes/imports, and rules deny all shared
  writes.
- **Restored shared vehicles:** backups do not export sharing mirrors. Restoring
  a v8 backup with `sharedVehicleId` rows recreates read-only `UNVERIFIED`
  viewer placeholders so the shared history stays visible without write access.
  The ViewModel triggers shared sync after restore; sync adopts restored rows
  (including pure-download and guest restores), verifies membership, updates
  active roles, or marks REVOKED and fails pending rows when the account has no
  access. Until verified, local edits are blocked with a "sync to verify"
  explanation.
- **Removed/revoked members:** server rules deny access immediately. Local
  pending/failed shared writes are preserved for review/export, marked
  `FAILED` with a message, and are never retried under another account; reads
  become read-only. Deletion of a vehicle that is shared or revoked is blocked
  locally to preserve auditability; owners stop sharing first.
- **Stop sharing (owner-confirmed):** server transaction sets
  `sharingActive=false`, removes all member documents and pending invitations,
  and writes an audit entry. Rules then deny members; the owner's local rows
  return to personal sync as `PENDING` under the personal path, and members'
  pending edits are marked failed/preserved locally.
- **Ownership transfer (owner-confirmed):** server transaction atomically moves
  `ownerUid` on the root, promotes the chosen active member to `owner`, and
  demotes the outgoing owner to `editor` (and updates owner name metadata). Rules
  require all three changes in the same commit; failure rolls back.

## 4. Shared record types and data scope

Included in the canonical shared vehicle:

| Entity/collection | Shared location | Notes |
|---|---|---|
| Vehicle setup/specs | `/sharedVehicles/{vehicleId}` (root payload) | Owner-managed; same vehicle ID/history |
| Fuel/charging/ride-only/odometer entries | `/sharedVehicles/{vehicleId}/usageEntries/{syncId}` | Includes EV/fuel formulas, attribution |
| Maintenance entries | `/sharedVehicles/{vehicleId}/maintenanceEntries/{syncId}` | Includes parts/remarks/cost |
| Maintenance schedules | `/sharedVehicles/{vehicleId}/maintenanceSchedules/{syncId}` | Owner-managed; one per vehicle |
| Calibration points | `/sharedVehicles/{vehicleId}/calibrationPoints/{syncId}` | Owner-managed |
| Reserve odometer events | `/sharedVehicles/{vehicleId}/reserveEvents/{syncId}` | Shared history |

Excluded from sharing (stay private/account-level or local-only):

- `/users/{uid}/priceHistory` (tariffs) and `/users/{uid}/settings` (calculation
  settings), and any other personal vehicles/collections. `SharedEntityTypes`
  excludes them and `RoomSyncWriteHook` never routes them to a shared path.
- Bundled vehicle reference data, `app_meta`, demo/sample rows, diagnostics,
  backups/CSV files, account credentials/tokens, and unrelated local data.
- Invitation emails are stored only on the invitation document for optional
  address matching and are not displayed in shared history/member labels.

## 5. Attribution and audit trail

- Every shared document keeps the Release 2 envelope plus sharing metadata:
  `createdBy` (immutable creator UID; also equals child `ownerUid`), `createdAt`
  (immutable), `lastModifiedBy` (must equal the authenticated UID each write),
  `updatedAt`, `serverUpdatedAt`, `revision`, `contentHash`, etc. Rules reject
  spoofing `createdBy`/`lastModifiedBy` or cross-vehicle payloads.
- UI attribution (`SharedAttribution` + `buildSharingState`) shows simple labels
  such as **Added by Rahul** or **Edited by you**, with safe fallbacks
  (**a member** / **Added by a member**) when a display name isn't cached; raw
  UIDs and invitation tokens are never shown. Display names come from member
  profiles capped at 80 chars; last-editor labels show only when different from
  creator. Attribution is shown on shared usage/maintenance rows and shared
  badges/indicators on vehicle cards without cluttering Home.
- **Append-only audit log:** `/sharedVehicles/{vehicleId}/auditLog/{id}` stores
  `actorUid`, `vehicleId`, `action`, `targetId`, `detail`, `createdAt`,
  `serverUpdatedAt`. Actions: `share_vehicle`, `stop_sharing`,
  `invite_created`, `invite_revoked`, `invite_accepted`, `member_removed`,
  `role_changed`, `ownership_transferred`, `record_deleted`, `record_updated`.
  Server transactions write an audit entry for share/stop/invite/member/role/
  ownership changes, and shared child updates/deletions append `record_updated`/
  `record_deleted` entries (`targetId = syncId`, `detail = entityType`).
  Rules allow reads to active members/owner, allow only authenticated,
  actor-bound creates with action/role/root-transition constraints, and deny all
  audit updates/deletes.

## 6. Offline and conflict behaviour

- **Offline saves:** Room write + pending `sync_records` row (with
  `sharedVehicleId`) happen in one local transaction; the UI updates
  immediately. `SyncEngine` uploads when connectivity returns using
  WorkManager/foreground-triggered sync. Offline shared edits remain pending
  until reconnect or revocation.
- **Conflicts:** shared documents use the same optimistic `revision`/content-hash
  protocol and three-way merge policy as Release 2: non-overlapping edits merge,
  genuine same-field conflicts keep the cloud revision canonical and preserve
  the local edited version as a new record with a new sync ID so history isn't
  silently lost; deletes are tombstones with finality (no direct deletes);
  retrying identical content is idempotent (no duplicate rows/documents).
  Concurrent member entries converge through Room and recalculate consistently
  via the existing pure engine.
- **Same-device multi-account isolation:** Room schema v11 keys
  `shared_vehicles` by `(vehicleSyncId, memberUid)`, so switching between two
  accounts on one device keeps separate owner/editor/viewer rows for the same
  shared vehicle. Shared rows are visible only to accounts with a membership
  row, another account's private rows are hidden, and another account's
  pending/failed shared edit is isolated until that account syncs it. Shared
  edits/deletes are assigned to the acting account's sync ownership while
  preserving immutable `createdBy`; a remote shared `SYNCED` row may be adopted
  by another member account, but pending/failed rows are never overwritten or
  uploaded under the wrong account. A first sync with no personal local/cloud
  rows still runs an initial merge pull to discover shared memberships/history.
- **Revocation while offline/online:** every sync first refreshes membership
  from the server when possible. If access ended (removed/revoked/stopped), the
  local shared vehicle is marked `REVOKED`/`STOPPED`, pending/failed shared
  records are kept locally as `FAILED` with "not uploaded" explanation for
  review/export, and local revalidation refuses further writes. A rules denial
  during push (`PERMISSION_DENIED`) marks the record failed and never uploads it
  under another account. Owner stop-sharing converts owner rows back to the
  personal path as pending; after stop, re-sync rebuilds status.
- **Foreground listener cleanup:** observers are registered only for active
  shared vehicles and the member collection-group query, skip initial snapshots,
  debounce, and are removed on stop/sign-out; targeted Room updates drive
  calculation refresh without duplicate manual refresh actions.

## 7. Firestore schema and Security Rules

### Paths

```text
/sharedVehicles/{vehicleId}                       canonical shared vehicle root (envelope + sharingActive)
/sharedVehicles/{vehicleId}/members/{uid}         uid, vehicleId, role, displayName, active, joinedAt,
                                                   updatedAt, invitedBy, invitationId
/sharedVehicles/{vehicleId}/invitations/{token}   token, vehicleId, role, invitedEmail, createdBy,
                                                   createdAt, expiresAt, status, acceptedBy, acceptedAt
/sharedVehicles/{vehicleId}/auditLog/{entryId}    actorUid, vehicleId, action, targetId, detail,
                                                   createdAt, serverUpdatedAt
/sharedVehicles/{vehicleId}/usageEntries/{syncId}
/sharedVehicles/{vehicleId}/maintenanceEntries/{syncId}
/sharedVehicles/{vehicleId}/maintenanceSchedules/{syncId}
/sharedVehicles/{vehicleId}/calibrationPoints/{syncId}
/sharedVehicles/{vehicleId}/reserveEvents/{syncId}
```

- Root uses the vehicle envelope plus `sharingActive`; `validSharedRootData`
  validates payload/envelope fields and restricts deletes (`allow delete` absent
  on root/children so deletion is unsupported; `writeSharedVehicleRoot` rejects
  deletes client-side). Shared child documents have envelope with
  `ownerUid == createdBy`, `deletedAt == null` for active rows, payload
  `vehicleSyncId == vehicleId` (cross-vehicle denial), and payload validation
  per collection using the existing payload validators.
- `firestore.indexes.json` defines a collection-group field override for
  `members.uid` (ascending, collection + collection group) for the sign-in
  membership discovery query. Deploy with
  `firebase deploy --only firestore:rules,firestore:indexes` once project config
  exists; this was done for `fleetpulse-b9735` and the deployed ruleset was
  verified byte-identical to local `firestore.rules` on 2026-12-24 (ruleset
  `5696f5f5-9ac9-4dfa-a1f3-fb2d6eb2fe31`, 40,825 bytes), after the
  payload-validator refactor on 2026-12-26 (ruleset
  `3ac52529-8867-41c5-a68a-a05ea5750a33`, 38,655 bytes, SHA-256
  `aad8e336e6b5a0bf57d6e9cbf322bad6e02d584ae94591d7f8c6ec869bc5f3b5`), and
  after the optional vehicle metadata additions on 2026-12-28 (ruleset
  `1713642f-abcd-4504-a3c2-c5a199d4feb0`, 39,713 bytes, SHA-256
  `72b53825a888c4e38e5c55de4b9bd24b467be72a97378f16a9edaf231bd43635`).
- The vehicle payload validator uses small helper functions,
  `p.get(field, null)` optional reads, and an exact envelope key count
  (`size() == 14`) so full-payload creates and archive updates (personal and
  shared roots) stay within Firestore's 1,000-expression evaluation budget;
  type mismatches on optional numeric fields are denied.
- Shared rules enforce: authenticated only; member-only read of root/children;
  owner-only create/update/root stop/transfer; editor own-record create/update
  or owner update; owner-only schedules/calibration writes; viewer read-only;
  invitation create/revoke/accept constraints (256-bit token ID pattern,
  pending, expiry via `request.time`, optional email match, role editor/viewer,
  single-use transition, duplicate membership denial); immutable
  `ownerUid`/`createdBy`/`createdAt`/`entityType` on updates; revision +
  `lastModifiedBy = auth.uid`; audit append-only/actor/action scoping; no direct
  child deletes and no root deletion. Collection-group membership query returns
  only the caller's own member document (`resource.data.uid == auth.uid`).
- **Transaction read allowances (fixed 2026-12-24):** the owner's share
  transaction may read an absent shared root and its own absent membership
  before creating them; existing roots remain private to the owner/active
  members. Invitation acceptance reads only the invitation token and the
  invitee's own (absent) membership document — an invitee is not yet a member,
  so the shared root is not read; rules validation on the membership/audit
  writes enforces that the root exists and sharing is active. Personal
  `/users/{uid}/{collection}/{docId}` reads are split into `get` (validates the
  safe document ID) and `list` (validates the collection path only), so list
  and count queries work without a bound document ID.
- **No backend functions:** all authorization is declarative Security Rules plus
  client-run Firestore transactions; nothing requires deploying Cloud Functions.

## 8. Room schema, migration, and backup

Room schema is **v15** in the Milestone 8 working tree (v14 in FleetPulse 5.14.0/5.13.0) (exported as
`app/schemas/com.fleetpulse.app.data.db.FleetDatabase/14.json`; v14 adds additive
vehicle ownership/subscription/petrol-comparison and settings solar columns,
shipped in Milestone 6); Room schema was **v13** in FleetPulse 5.12.0 (exported as
`app/schemas/com.fleetpulse.app.data.db.FleetDatabase/13.json`; v13 adds additive
`app_settings.reservePercent` default 15.0); schema v12 was used in FleetPulse 5.11.0, 5.10.0, and 5.9.0 (exported as
`app/schemas/com.fleetpulse.app.data.db.FleetDatabase/12.json`); schema v12
adds nullable/defaulted vehicle full-charge-observation/calibration metadata
columns without touching existing tables or rows, and `MIGRATION_11_12` is
additive. Schema v11 (exported as
`app/schemas/com.fleetpulse.app.data.db.FleetDatabase/11.json`) rebuilt
`shared_vehicles` with composite key `(vehicleSyncId, memberUid)`. Schema v10
added `sync_records.sharedVehicleId` (nullable, indexed) and four new tables:
`shared_vehicles` (per-account shared vehicle mirror/owner name/role/status/
counters), `shared_members` (cached active members by vehicle+uid),
`shared_invitations` (owner/account invitation cache by token), and
`shared_sync_cursors` (per shared vehicle+entity type sync cursors).
`MIGRATION_9_10` is additive: `ALTER TABLE sync_records ADD COLUMN
sharedVehicleId TEXT`, creates its index, and creates the four new tables and
indexes without touching existing entity rows (`vehicles`, `usage_entries`,
etc.) or existing sync metadata. Existing personal rows keep
`sharedVehicleId = null` and therefore remain personal until the owner shares
the vehicle. `MIGRATION_10_11` rebuilds `shared_vehicles` with composite
primary key `(vehicleSyncId, memberUid)` (copying existing rows unchanged and
recreating the `memberUid`/`status` indices), so multiple signed-in accounts
on one device keep independent sharing rows for the same canonical vehicle;
other tables/rows are untouched. Backup format is **v9** in Milestone 8 (v8 in released builds) with optional
`sharedVehicleId` in optional `syncRecords` metadata; backup restore is blocked
locally while any account has an active, revoked, or restored-UNVERIFIED shared
vehicle on the device so shared history/metadata is not overwritten. Restore
clears the four sharing mirror tables transactionally and recreates read-only
`UNVERIFIED` viewer placeholders for restored shared rows; the next sync
verifies active membership or reconciles absent access to REVOKED/failed.
`MigrationTest` covers v11→v12 (additive vehicle metadata defaults), v5.12.0
v12→v13 (`MIGRATION_12_13`, `app_settings.reservePercent` default 15.0) and
v5.13.0 v13→v14 (`MIGRATION_13_14`, additive ownership/petrol/solar columns)
in addition to v7→v8, v6→v8, v8→v9, v7→v9, v9→v10, and v10→v11 (9 instrumented
tests; **9/9 passed** on `emulator-5554` on 2026-12-30, including v12→v13 and
v13→v14). Shared-vehicle schemas and private/settings sharing boundaries are
otherwise unchanged.

## 9. Files changed (Release 3)

- New: `data/db/SharingEntities.kt`, `data/sync/SharingModels.kt`,
  `data/sync/SharingStore.kt`, `data/sync/SharingManager.kt`,
  `ui/SharingUiModels.kt`, `ui/screens/SharingDialogs.kt`,
  `app/schemas/.../10.json` (v10 sharing tables), `app/schemas/.../11.json`
  (v11 per-account shared membership), `app/src/test/.../SharingTest.kt`,
  `docs/SHARING.md`.
- v5.9.0 schema-v12 addition: `domain/AdaptiveCalibration.kt`,
  `app/schemas/.../12.json`, `AdaptiveCalibrationTest.kt`; vehicle metadata
  serialization in `BackupManager.kt`/`SyncEntityMapper.kt`; rules allowlist and
  validation for optional vehicle metadata; companion UI/repository edits.
- Modified: `FirestoreSyncGateway.kt`, `CloudSyncGateway.kt`, `SyncEngine.kt`,
  `SyncManager.kt`, `SyncWriteHook.kt`, `SyncVisibility.kt`, `SyncLocalStore.kt`,
  `RoomSyncLocalStore.kt`, `SyncRestorePlanner.kt`, `SyncEntities.kt`,
  `FleetDatabase.kt`, `FleetPulseApp.kt`, `FleetRepository.kt`,
  `BackupManager.kt`, `MainActivity.kt`, `MainViewModel.kt`,
  `VehiclesScreen.kt`, `UsageLogScreen.kt`, `MaintenanceScreen.kt`,
  `AndroidManifest.xml`, `firestore.rules`, `firestore.indexes.json`,
  `firestore-tests/rules.test.js`, `MigrationTest.kt`,
  `TestSyncDoubles.kt`, and docs listed in [DOCUMENTATION_MAP.md](development/DOCUMENTATION_MAP.md).

## 10. Test accounts and scenarios (no credentials)

Tests use synthetic UIDs/accounts through in-memory test doubles and the
Firebase Auth/Firestore emulators; no real credentials or Firebase config are
stored. Scenarios exercised:

- **SharingTest (28 JVM tests):** owner shares existing petrol vehicle
  preserving identity/history; second member accepts invitation and receives
  vehicle + history; second member refuels with attribution; owner entry
  received by member; simultaneous multi-member entries converge with consistent
  calculations; removed member loses access with local pending edits preserved;
  viewer writes rejected locally/by backend; editor cannot change owner-only
  config or another member's entry; offline entry syncs later; revocation while
  edit pending never uploads; expired invitation rejected; reused/revoked
  invitation rejected; duplicate membership rejected; owner-confirmed atomic
  ownership transfer; existing history shared without duplication/repeated sync
  idempotent; private account data stays private; restart during pending sync
  uploads exactly once; one member sign-out doesn't affect others; owner stop
  sharing returns data to private sync/revokes members; editor/owner policies;
  invitation codec; attribution safe fallback; same-device owner+editor accounts
  keep separate roles/visibility and never upload each other's pending shared
  row; restored shared rows without cloud access reconcile to revoked instead
  of missing membership; restored placeholders reconcile to active membership;
  guest/cloud-download restored shared rows are adopted read-only; pure cloud
  download with no membership reconciles cleanly without retry errors;
  owner calibration points propagate to shared members and owner curve
  replacement tombstones the old point and owner-confirmed full-charge /
  calibration metadata propagates to members; editor/member calibration and
  owner-only metadata writes stay local as `FAILED` and never upload.
  `SyncManagerTest` (11 tests) adds the empty-personal-account first-sync
  discovery case and settings exclusion from fresh-install local/cloud counts;
  `SyncRestorePlannerTest` (8) covers legacy shared restore placeholders and
  visibility/account isolation; `BackupV8SyncTest` (5 in v5.9.0; 4 at v5.8.0)
  covers `sharedVehicleId` round-trips plus optional
  full-charge/calibration metadata round-trip and legacy defaults;
  `SyncEntityMapperTest` (7 in v5.13.0; 6 in v5.9.0) covers vehicle metadata
  mapping defaults and optional ownership/petrol/solar fields with omitted
  unset nullable keys.
- **Rules emulator (26/26 in v5.13.0; 25/25 for the 2026-12-28 deployed
  baseline)** covers Release 2 rules plus shared scenarios:
  unauthenticated/non-member denial; owner atomic creation with membership/audit
  (including optional full-charge/calibration metadata allowlist and validation);
  owner share transaction reading absent root/own membership; personal
  collection list/count queries allowed for the owner only; invitation
  acceptance single-use/duplicate-membership denial and invitee transaction
  reads (invitation + own absent membership); invitation
  email/expiry/role/revocation; viewer read-only/editor own-record/owner-only
  settings; cross-vehicle payload/spoofed field/revision rejection; owner-only
  member management/role changes/immediate removal; atomic ownership transfer;
  stop sharing/re-enable cleanup; audit append-only/actor/action validation;
  collection-group membership privacy. Run with:

```bash
cd firestore-tests
./node_modules/.bin/firebase emulators:exec --only firestore \
  --project demo-fleetpulse "node --test rules.test.js"
```

- **MigrationTest (9 instrumented tests)** includes
  `migrate9To10_preservesPersonalDataAndAddsSharingTables` and
  `migrate10To11_preservesSharedMembershipAndAllowsPerAccountRows` on a real
  SQLite database, validating `10.json`/`11.json` and preserving existing
  vehicle/usage/sync rows; the v5.9.0
  `migrate11To12_preservesCurvesAndAddsCalibrationMetadataDefaults` validates
  `12.json` and defaults; v5.12.0 v12→v13 and v5.13.0 v13→v14 validate exported
  `13.json`/`14.json` and their additive defaults. **9/9 passed** on
  `emulator-5554` on 2026-12-30.

## 11. Build and test results (2026-12-24)

| Check | Result |
|---|---|
| `./scripts/verify.sh` (JVM tests + lint + assembleDebug) | Green (version-bumped v5.13.0 tree, 2026-12-30): **531 tests / 52 files, 0 failures**; lint 0 errors (29 warnings); debug APK 26,970,287 bytes with badging `5.13.0` / versionCode 26; ownership/BaaS/petrol/solar estimates, schema v14, optional backup/sync fields (unset nullable fields omitted), local rules suite **26/26 passed** (not deployed). Green (v5.12.0 release, 2026-12-29): **510 tests / 51 files, 0 failures**; lint 0 errors (29 warnings); debug APK built; range/reserve model, schema v13, optional backup/sync reserve field, local-only rules validation. v5.11.0 release 2026-12-29: **498 tests / 50 files, 0 failures**; lint 0 errors (29 warnings); debug APK built; UI/usability and app-update changes with no sharing schema/rule changes. v5.10.0 release 2026-12-28: **448 tests / 45 files, 0 failures**; lint 0 errors (29 warnings); debug APK built; payback-only change. v5.9.0 release 2026-12-28: **443 tests / 45 files, 0 failures**; verify.sh green; `lintRelease` + `assembleRelease` + `bundleRelease` green; lint 0 errors (29 warnings); debug APK built. v5.8.0 release 2026-12-27: **425 tests / 44 files, 0 failures**. v5.7.2 release 2026-12-26: 417 tests / 43 files; 2026-12-24 baseline: 408 tests / 43 files |
| Firestore rules emulator (`firestore-tests`) | **26/26 pass** locally on 2026-12-30 (includes Milestone 6 ownership/petrol/solar validation and full-payload expression-budget case; rules not deployed). Deployed 2026-12-28 baseline was 25/25 and verified byte-identical |
| Instrumented `MigrationTest` (`emulator-5554`, Android emulator) | **9/9 pass** on 2026-12-30 including v9→v10, v10→v11, v11→v12, v12→v13 and v13→v14 (Android 17) |
| Deployed rules/indexes (`fleetpulse-b9735`) | Rules and indexes redeployed and verified byte-identical to local `firestore.rules` on 2026-12-28 (39,713 bytes, ruleset `1713642f-abcd-4504-a3c2-c5a199d4feb0`); prior 2026-12-26 ruleset `3ac52529-8867-41c5-a68a-a05ea5750a33` (38,655 bytes) and 2026-12-24 ruleset `5696f5f5-9ac9-4dfa-a1f3-fb2d6eb2fe31` (40,825 bytes); `members.uid` collection-group index deployed |
| Configured debug build on POCO F5 (`127.0.0.1:5555`) | Real Google sign-in; same-device owner+editor lifecycle verified against production Firestore: share, invite code/denials, offline add/edit/delete, attribution/role restrictions, removal + preserved failed pending record, ownership transfer both ways, stop sharing → personal sync, re-share, restore/delete guards |
| Real Firebase two-device / deep link / viewer / account deletion | **Not exercised** — single physical phone; code entry used **Join shared**; viewer and account-deletion behavior covered by JVM/rules tests only |

## 12. Deployment status and remaining steps

1. Create/choose the Firebase project and add the Android app; place the real
   `app/google-services.json` locally (ignored by git; never commit it). —
   **Done locally in the test workspace for `fleetpulse-b9735`**; fresh clones
   still need their own file.
2. Enable Google provider in Firebase Authentication and add the debug/release
   signing SHA-1/SHA-256 fingerprints as described in
   [FIREBASE_SETUP.md](FIREBASE_SETUP.md). — **Debug SHA-1 done and real sign-in
   verified**; register the release fingerprint before shipping a signed build.
3. Deploy rules and the `members.uid` collection-group index:
   `firebase deploy --only firestore:rules,firestore:indexes`.
   No Cloud Functions deployment is required. — **Done** for `fleetpulse-b9735`
   and verified byte-identical.
4. Build/install a configured debug build preserving existing data; verify
   configured real-account flows. — **Same-device owner+editor flows passed**
   2026-12-24 (see Section 11). Remaining: two physically separate devices with
   live listener refresh/concurrent edits, cross-app share-sheet/deep-link
   hand-off, runtime viewer role, configured account deletion, and full
   multi-device personal-sync/conflict checks.
5. Confirm deployed rules deny unauthorized/cross-vehicle/mutated-identity
   writes and that Firestore indexes build successfully; record results in the
   ledger/VERIFICATION. — Rules/index deployment and emulator suite done; denial
   scenarios were also exercised through real invitation/role/removal UI flows.
6. Only then release/tag a version including Release 3. — **Done** for v5.7.0
   and all subsequent releases (v5.7.1, v5.7.2, v5.8.0, v5.9.0, v5.10.0, and
   v5.11.0); no push/tag without explicit user authorization.

## 13. Known limitations

- **Not runtime-verified:** two physical devices (live listener refresh and
  simultaneous conflict convergence), cross-app deep-link/share-sheet delivery,
  runtime viewer-role behavior, configured account deletion, and full
  multi-device personal-sync conflict/restore. Same-device owner+editor runtime
  and deployed rules/indexes are verified; single-phone scope is documented
  above.
- **Rules-only authorization with client transactions:** there are no Cloud
  Functions for invitation email delivery, server-side role-aware field
  projection, or server timestamps beyond `request.time` checks; an invitation
  is delivered manually via share sheet/code (optional email is only an
  acceptance match, not sent by the app).
- Audit entries are client-written within the same transaction and rules-validated;
  there is no server-side append-only log service or admin retention policy.
  Record creates are not audited separately (creation attribution is
  `createdBy`); updates/deletes are audited. Audit log viewer/export UI is not
  implemented beyond storing/reading through rules/backend paths.
- Shared sync uses `revision`/three-way merge; a true same-field conflict
  preserves the local edited version as a new shared record (new sync ID) so
  both versions may appear until a member removes the duplicate.
- Deleting a shared vehicle is not supported while sharing exists; owner must
  stop sharing first. Backup restore is blocked while active, revoked, or
  restored-UNVERIFIED shared vehicles exist on the device; sync to verify
  restored access or leave/stop sharing first. Export remains available.
  Restore is a full dataset replacement, and restored shared rows remain
  read-only until cloud sync verifies membership.
- Shared artifact calculations use the local device's private tariff/settings
  values (`priceHistory`/`settings` are deliberately not shared), so two members
  can see different costs for the same shared entries unless they maintain
  matching local tariffs/settings.
- Local cache is one device-level Room database with account-visibility
  filtering (same platform limitation as Release 2); shared membership metadata
  is filtered to the signed-in UID at the UI/visibility layer, and another
  account's pending/failed shared edit is hidden and never uploaded under the
  wrong account, but rows remain in the single local database.
- **Account deletion does not clean shared paths:** `FirestoreCloudDataCleaner`
  deletes only `/users/{uid}` and `SyncManager.detachDeletedAccount` detaches
  local sync metadata. Shared root ownership/member/invitation/audit documents
  under `/sharedVehicles/...` are not automatically transferred or removed. An
  owner should transfer ownership or stop sharing before deleting an account;
  remaining member documents can be removed by the new owner. This needs
  explicit handling before a production multi-user rollout.
- Invitation TTL is 7 days fixed; no owner-configurable expiry, reminder, or
  in-app QR code. Token preview fetch is intentionally available to any
  signed-in user with the exact token path (subject to rules path/format),
  while acceptance still requires the intended account/email/expiry/status.
- Only Cloud Firestore and Google sign-in are supported; no email/password auth
  or iOS/web client is part of this repository.
