# Agent Workflow — Multi-Agent Coordination Protocol

FleetPulse is often worked on by several AI coding agents at the same time, from
different chat sessions, terminals, or machines. Separate sessions **do not share
conversational memory**, but they do share this repository. Everything an agent
needs to know about other agents' work must therefore be discoverable from
repository state: Git, this documentation, and the task ledger.

This document defines the mandatory workflow. It is tool-agnostic: it works for
any AI coding agent (OpenCode, Claude Code, ChatGPT with repo access, a human
contributor, …).

- Task registration and status vocabulary: [AGENT_TASK_LEDGER.md](AGENT_TASK_LEDGER.md)
- File scope and ownership rules: [FILE_OWNERSHIP.md](FILE_OWNERSHIP.md)
- Authoritative documentation map: [../development/DOCUMENTATION_MAP.md](DOCUMENTATION_MAP.md)
- Device-specific build/deploy loop: root [AGENTS.md](../../AGENTS.md)

---

## 1. Onboarding reading order (every new session)

Read in this order before doing anything:

1. [`AGENTS.md`](../../AGENTS.md) — highest-priority instructions (device workflow + agent rules).
2. [`docs/development/DOCUMENTATION_MAP.md`](DOCUMENTATION_MAP.md) — which document is authoritative for what.
3. [`docs/development/AGENT_TASK_LEDGER.md`](AGENT_TASK_LEDGER.md) — what other agents are doing right now.
4. [`docs/FEATURE_REGISTRY.md`](../FEATURE_REGISTRY.md) — implementation status per feature.
5. Task-specific documents:
   - Architecture / data flow → [`docs/ARCHITECTURE.md`](../ARCHITECTURE.md)
   - Formulas and business rules → [`docs/CALCULATION_LOGIC.md`](../CALCULATION_LOGIC.md)
   - Database schema / migrations / backup → [`docs/DATABASE_SCHEMA.md`](../DATABASE_SCHEMA.md)
   - Build, tests, code style → [`docs/DEVELOPMENT.md`](../DEVELOPMENT.md)
   - Releases → [`docs/RELEASE_PROCESS.md`](../RELEASE_PROCESS.md) + [`docs/development/RELEASE_HISTORY.md`](RELEASE_HISTORY.md)
   - Code navigation → [`docs/CODEBASE_INDEX.md`](../CODEBASE_INDEX.md)
6. Established technical decisions → [`docs/development/DECISION_LOG.md`](DECISION_LOG.md)

Do not trust any claim that matters to your task until you have verified it in
source code or Git history. Documentation can lag behind the working tree.

## 2. Before editing anything

Run all of these; never skip them because the ledger "looked empty":

```bash
git status --short            # uncommitted changes belong to someone
git branch --show-current
git rev-parse HEAD
git log --oneline -10         # has another agent committed since your last look?
```

Then:

1. **Check the working tree.** Uncommitted changes are somebody's live work —
   possibly an agent session that is still active, or the user's own edits.
   Never assume they are abandoned.
2. **Check the ledger** for In progress / Blocked / Awaiting review tasks and
   their declared file scopes ([FILE_OWNERSHIP.md](FILE_OWNERSHIP.md)).
3. **Check for overlap** between your intended files and:
   - modified files in `git status --short`,
   - files touched by recent commits (`git log --name-only -5`),
   - file scopes registered in the ledger.
4. **Declare your task in the ledger** *before* your first edit: register a new
   entry with status `In progress`, your agent/session id, intended branch, and
   the exact files/directories you expect to modify.
5. **Announce your start in your reply to the user**, including your ledger
   entry id, so a human can correlate sessions.

If another agent's uncommitted work overlaps your files: **stop that portion**.
Do not overwrite, revert, stash, or "clean up" their changes. Either narrow your
file scope, wait, coordinate through the ledger, or ask the user to arbitrate.
If their work is already committed, integrate against the latest `HEAD` — never
recreate or revert their changes.

## 3. While working

- Stay inside your declared file scope. If you discover you need a file outside
  it, update your ledger entry first, then check for conflicts again.
- Keep each change focused; do not "improve" unrelated code.
- Never stage files you did not change. Never use broad staging
  (`git add .`, `git add -A`, `git add -u`) when the working tree may contain
  another agent's changes — stage explicit paths only:

  ```bash
  git add <exact-file-1> <exact-file-2>
  git status --short            # verify ONLY your files are staged
  ```

- If a build or test reveals a problem in someone else's area, record it in the
  ledger ("Outstanding risks") instead of fixing it inside your own commit.

## 4. Commit protocol

### 4.1 Before committing

```bash
git branch --show-current       # you are on the branch you declared
git rev-parse HEAD              # compare with the hash you recorded at start
git log --oneline -5            # did another agent commit while you worked?
git status --short              # only your task's files should be dirty
git diff                        # review the full diff of unstaged work
git diff --cached               # review exactly what is staged
```

- If `HEAD` moved since you started: re-read the new commits, rebase/merge only
  if the project workflow allows it and you understand both changes, and never
  discard the other commit.
- Run the relevant verification (see [§6 Workflows](#6-reusable-task-workflows)
  and [docs/DEVELOPMENT.md](../DEVELOPMENT.md)). **CI-first / phone-light:**
  GitHub Actions (`Android CI`) is the primary place for reference validation,
  JVM tests, lint and debug APK assembly. On the phone-hosted POCO F5,
  routinely avoid local `./scripts/verify.sh`, `./gradlew :app:testDebugUnitTest`,
  `./gradlew :app:lintDebug`, `./gradlew :app:assembleDebug`, full compilation,
  and simultaneous builds. Commit the change and let CI run after
  push/dispatch (pushing still requires explicit user authorization); local
  Gradle is for offline work, CI-unavailable troubleshooting, or explicit
  requests. Never claim CI passed without a completed green run.
  - docs-only change → link/path check; no build required
  - Kotlin/UI/resource change → lightweight checks locally; Android CI is the
    verification gate (`./scripts/verify.sh` is the local fallback with the
    same Gradle tasks; CI also validates vehicle-reference assets)
- Update the documents your change makes stale (see
  [DOCUMENTATION_MAP.md](DOCUMENTATION_MAP.md) "Update triggers").
- Update your ledger entry: status, latest commit hash (after committing), test
  results, remaining risks.

### 4.2 Commit message style

Follow the existing history (`feat:`, `fix:`, `docs:`, `chore(release):`, `ui:`,
`refactor(...)` prefixes, imperative mood, one logical change per commit):

```bash
git commit -m "docs: add multi-agent coordination workflow"
```

### 4.3 After committing

1. Record the commit hash, changed files, and test results in your ledger entry;
   set status to `Awaiting review` (or `Completed` if it was trivially verifiable).
2. Update feature status / architecture / schema / decision-log documents if
   the change affects them.
3. Re-run `git status --short` and confirm you left nothing half-staged.

### 4.4 Pushing

Never push automatically. Unless the user explicitly asked for a push, leave the
commit local and say so. Never force-push; never rewrite published history.

## 5. Git safety rules (hard limits)

These commands can destroy another agent's or the user's in-flight work. Do not
run them casually; some require explicit human approval every time:

| Command | Rule |
|---|---|
| `git reset --hard` | Never, without explicit user approval for this exact situation. |
| `git clean -fd` / `git clean -fdx` | Never; deletes other agents' untracked files. |
| `git checkout -- .` / `git restore .` / `git restore <path>` | Never on shared paths; discards uncommitted work. Use targeted `git diff` review instead. |
| `git stash` / `git stash pop` | Never on a shared working tree; hides and reshuffles another agent's changes. |
| `git add .` / `git add -A` / `git add -u` | Never when the tree may contain others' changes; stage explicit paths. |
| `git commit -a` | Same objection; stage explicit paths. |
| `git push --force` / `--force-with-lease` | Never without explicit user approval. |
| `git pull` / `git merge` / `git rebase` | Only after checking the ledger and working tree, and only when the task requires it; prefer letting the user decide. |
| `git switch` / `git checkout <branch>` | Only with a clean tree you fully understand; announce it. |
| `git tag` / branch creation / deletion | Coordinate through the ledger; tags are immutable once pushed (see [../RELEASE_PROCESS.md](../RELEASE_PROCESS.md)). |
| `adb uninstall com.fleetpulse.app` / clearing app data | Never without explicit user confirmation (deletes the user's local database). |

The ledger is a **coordination aid, not a lock**. It cannot prevent two agents
from editing the same file; only disciplined Git inspection before and after
editing can detect conflicts in time.

### 5.1 When to use a separate worktree

If your task is large, long-running, or clearly overlaps another registered
task, propose a Git worktree or a feature branch instead of editing the shared
checkout:

```bash
git worktree add ../FleetPulse-<task> -b agent/<task>
```

A worktree gives you an isolated working tree over the same history. Note that
on this phone-hosted environment Gradle builds inside a second worktree cost
extra memory and time — say so before starting one. The OpenCode harness also
supports creating worktrees directly; prefer that when available.

## 6. Reusable task workflows

Adapt the checklist to the task; keep the coordination steps from §2 and §4 in
every workflow.

### Workflow 1 — Codebase analysis & planning (read-only)

1. Complete §1 onboarding and §2 inspection (status, HEAD, log, ledger).
2. Register the task in the ledger with status `In progress`, scope
   "analysis only — no file modifications".
3. Read the relevant authoritative docs; then read the actual implementation
   (start from [CODEBASE_INDEX.md](../CODEBASE_INDEX.md)).
4. Trace the data flow end-to-end (screen → view model → repository → DAO →
   engine → UI state) with exact file/symbol references.
5. Identify the root cause / design answer with evidence (file:line or commit).
6. Produce a plan: files to change, functions to touch, tests to add, doc
   updates required, risks.
7. **No code changes.** Set the ledger entry to `Completed` with the plan, or
   hand over to an implementation entry.

### Workflow 2 — Bug diagnosis & repair

1. Establish the failure: reproduce it (test, logcat, device pass) or state the
   evidence from code reading.
2. Trace the complete execution path; identify the root cause with evidence —
   not just the symptom site.
3. Check neighbouring features and recent commits for regressions and shared
   causes (`git log --oneline -- <path>`).
4. Add a failing test first when the bug is in pure logic (engine, backup,
   pricing, search); use a minimal synthetic state, never real user data.
5. Implement the smallest justified fix inside your declared file scope.
6. Run a targeted test or lightweight check when practical; rely on Android CI
   for full JVM tests/lint/build (run `./scripts/verify.sh` locally only for
   offline/troubleshooting work on the phone-hosted environment).
7. Update docs (feature registry, known limitations, decision log if the
   behaviour was a deliberate rule).
8. Commit per §4; record test results in the ledger.

### Workflow 3 — New feature implementation

1. Check the feature registry and architecture docs for related, overlapping,
   or superseded work; check the ledger for agents already in the area.
2. Review data-model implications *before* coding: schema change? backup
   fields? migration? See Workflow 4.
3. Declare file scope in the ledger, including new files.
4. Break the work into testable chunks; keep the pure-Kotlin domain boundary
   (`domain/` must not import Android classes).
5. Preserve backward compatibility: existing databases, existing backups
   (import of older files must keep working), and historical cost behaviour.
6. Add JVM tests for every rule you implement; follow existing test style.
7. Update: feature registry, architecture doc (if structure changed), user
   guide (if user-visible), CHANGELOG (`Unreleased` section).
8. Verify through Android CI (preferred; local `./scripts/verify.sh` only
   offline/troubleshooting); commit per §4.

### Workflow 4 — Database & migration changes

1. Read [DATABASE_SCHEMA.md](../DATABASE_SCHEMA.md) and the exported schemas in
   `app/schemas/` first. Current schema version is 5.
2. Never modify an existing migration. Fix forward with a new migration.
3. Increment `@Database(version = …)`, write a non-destructive `Migration`,
   register it in `FleetPulseApp`, and rebuild so KSP exports the new schema
   JSON; commit the new `app/schemas/…/<version>.json`.
4. Preserve user data: nullable additions only unless a data migration is
   explicitly justified; destructive fallback exists for downgrade only.
5. Update `BackupManager` (build + parse + legacy defaults) and its tests for
   new/changed fields. Test: new round-trip **and** legacy payload without the
   field.
6. Update [DATABASE_SCHEMA.md](../DATABASE_SCHEMA.md) (tables, migration
   history) and the backup notes in [../DEVELOPMENT.md](../DEVELOPMENT.md) and
   README.
7. Verify fresh-install *and* upgrade behaviour (at minimum reason through
   1→N, 2→N, … upgrade paths; historically stray columns have happened before —
   see the 5.2.1 correction in [DATABASE_SCHEMA.md](../DATABASE_SCHEMA.md)).
8. Record the migration rationale in the decision log.

### Workflow 5 — Release preparation

1. Read [../RELEASE_PROCESS.md](../RELEASE_PROCESS.md) and
   [RELEASE_HISTORY.md](RELEASE_HISTORY.md); confirm with the user that a
   release is intended.
2. Check current `versionName` / `versionCode` in `app/build.gradle.kts` and
   the tag list (`git tag -l`). Never re-version or move a published tag.
3. Bump the version, update `CHANGELOG.md` (real, dated section), and check
   docs reflect the change (release checklist in RELEASE_PROCESS.md).
4. Confirm Android CI is green on the release commit (preferred; local
   `./scripts/verify.sh` only offline/troubleshooting or on a capable desktop).
   For release-grade verification the release workflow runs `lintRelease
   assembleRelease bundleRelease`; do not duplicate that locally on the phone
   unless required.
5. Confirm no secrets, keystores, personal data, or generated artifacts are
   tracked (`git status --short`; review the diff).
6. Tag (`v<versionName>`) and push **only when the user authorizes it**; the
   tag push starts the release workflow.
7. Add the release to [RELEASE_HISTORY.md](RELEASE_HISTORY.md).

### Workflow 6 — Independent code review (read-only + report)

1. Register the task with scope "review only".
2. Review the actual diff (`git diff`, `git diff main…<branch>`, or the commit
   range) — not a description of it.
3. Check for unrelated changes riding along, other agents' files staged,
   generated files, secrets, and personal data.
4. Evaluate correctness against the calculation rules
   ([CALCULATION_LOGIC.md](../CALCULATION_LOGIC.md)) and the architecture
   boundaries ([ARCHITECTURE.md](../ARCHITECTURE.md)).
5. Identify missing tests and documentation that the change makes stale.
6. Do not modify code unless separately authorized. Deliver findings as a
   report, and note them in the ledger entry ("Outstanding risks").

## 7. Documentation update duties (after any change)

See [DOCUMENTATION_MAP.md](DOCUMENTATION_MAP.md) for the full matrix. Minimum:

- Feature behaviour changed → [FEATURE_REGISTRY.md](../FEATURE_REGISTRY.md)
- User-visible behaviour changed → [../CHANGELOG.md](../../CHANGELOG.md)
  (`Unreleased`) and, when real, [../USER_GUIDE.md](../USER_GUIDE.md)
- Architecture / data flow changed → [../ARCHITECTURE.md](../ARCHITECTURE.md)
- Entities / migrations / backup changed → [../DATABASE_SCHEMA.md](../DATABASE_SCHEMA.md)
- Formula or business rule changed → [../CALCULATION_LOGIC.md](../CALCULATION_LOGIC.md)
- A technical choice was made that future agents must respect →
  [DECISION_LOG.md](DECISION_LOG.md)
- Released → [RELEASE_HISTORY.md](RELEASE_HISTORY.md)
- Always → your ledger entry.

Never copy a number (version, test count, schema version) into a new place
without checking the authoritative source; prefer linking.
