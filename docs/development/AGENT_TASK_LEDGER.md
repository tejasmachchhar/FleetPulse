# Agent Task Ledger

Live coordination record for AI agents (and humans) working on FleetPulse.
**Read this before editing anything** and register your task before your first
change. Protocol, statuses, and rules: [AGENT_WORKFLOW.md](AGENT_WORKFLOW.md).
File-scope guidance: [FILE_OWNERSHIP.md](FILE_OWNERSHIP.md).

> **This ledger is advisory, not a lock.** It may be out of date; sessions may
> have crashed without updating it. Always verify against the repository
> itself before and after editing:
>
> ```bash
> git status --short && git branch --show-current && git rev-parse HEAD && git log --oneline -5
> ```

Separate chat sessions do not share conversational memory. This file, the rest
of `docs/`, and Git history are the only shared state — keep them accurate.

---

## How to use

1. **Before working:** add your entry under *Active tasks* with status
   `In progress` (or `Proposed` if you are only suggesting work).
2. **While working:** keep the entry current — status, files, risks, latest
   commit.
3. **After committing:** record the commit hash, test results, and docs updated;
   move the entry to *Completed / Archived* (keep it, do not delete history).
4. **Never** edit or "tidy up" another agent's entry. If an entry looks stale
   or wrong, add a note row inside your own entry or ask the user.
5. One task per entry; break large tasks into linked sub-entries.

### Entry template

```markdown
### AGENT-YYYYMMDD-NNN — <short task name>
- **Agent/session:** <agent name + session id or chat label>
- **Status:** Proposed | In progress | Blocked | Awaiting review | Completed | Abandoned
- **Started:** YYYY-MM-DD HH:MM (timezone)
- **Branch:** <branch you are working on>
- **Files in scope:** <exact paths / directories; say "new files" where applicable>
- **Objective:** <1–3 sentences>
- **Depends on:** <other ledger ids, or "—">
- **Latest commit:** <hash, or "none yet">
- **Tests/verification:** <commands run + result, or "pending">
- **Docs updated:** <list>
- **Outstanding risks / notes:** <things the next agent must know>
```

Multiple agents may work simultaneously; register before you edit so overlaps
surface early. If you discover a conflict with a registered task, do not touch
its files — coordinate via a new note in your own entry or ask the user.

---

## Active tasks

### AGENT-20261130-DOCS-01 — Documentation modernization & multi-agent coordination system
- **Agent/session:** OpenCode Mobile session (documentation task, GLM agent)
- **Status:** Completed
- **Started:** 2026-11-30 (morning, UTC; device-local)
- **Branch:** `main`
- **Files in scope (docs only — no app source):**
  - new: `docs/development/AGENT_WORKFLOW.md`, `AGENT_TASK_LEDGER.md`,
    `FILE_OWNERSHIP.md`, `DECISION_LOG.md`, `RELEASE_HISTORY.md`,
    `DOCUMENTATION_MAP.md`, `docs/FEATURE_REGISTRY.md`, `docs/CODEBASE_INDEX.md`
  - update: root `AGENTS.md`, `docs/ARCHITECTURE.md`, `docs/DEVELOPMENT.md`,
    `docs/RELEASE_PROCESS.md`, `docs/DATABASE_SCHEMA.md`, `README.md`
    (factual drift fixes only), `CHANGELOG.md` (`Unreleased`)
- **Objective:** audit all documentation; fix contradictions with the current
  code (backup v4, INTERNET permission, test count 134, version 5.3.1); add a
  feature registry, codebase index, decision log, release history, and the
  multi-agent coordination workflow (this directory).
- **Depends on:** —
- **Latest commit:** `2230bcd` — docs: add multi-agent coordination system,
  feature registry and codebase index (15 files, +1196/−36; committed after
  user approval; ledger hash update follows in the next commit)
- **Tests/verification:** documentation-only. Validation completed: (1) all
  relative Markdown links across every tracked `.md` resolve; (2) referenced
  file paths in the new/edited docs exist (remaining "missing" matches are
  intentional placeholders/globs/planned directories); (3) commands cross-checked
  against `scripts/verify.sh`, `.github/workflows/android-ci.yml`, and
  `app/build.gradle.kts`; (4) test count 134 confirmed by counting `@Test`
  annotations; (5) `git status` showed only this task's files before and after
  staging.
- **Docs updated:** all files listed above (this ledger included).
- **Outstanding risks / notes:**
  - During this session, another agent committed `cd6fb70` (calibration
    replacement + tariff coverage), `dfd94dc` (docs), and `ead42c4`
    (release 5.3.1); tag `v5.3.1` appeared mid-session. Docs were written
    against `HEAD = ead42c4`.
  - Docs-only task: no Kotlin/XML/Gradle files were modified.
  - README's roadmap line about a signed release pipeline was left untouched —
    whether signing secrets are configured in GitHub repo settings cannot be
    verified from the repository alone.

<!-- Register new tasks above this line. -->

---

## Completed / Archived

<!-- Move finished entries here verbatim (update Status + Latest commit). -->

---

## Observed concurrent work (facts from Git history)

Factual notes about commits observed landing while sessions were active. Add a
row when you notice another session's commit mid-task; do not interpret, just
record.

| Date (UTC) | Commit | Subject | Impact on other tasks |
|---|---|---|---|
| 2026-11-30 | `cd6fb70` | feat(calibration): confirmed curve replacement, batch writes, per-vehicle clear and tariff coverage | Touched CalibrationScreen, SettingsScreen, QuickEntryScreen, MainViewModel, CalcEngine, FleetRepository, FleetDatabase |
| 2026-11-30 | `dfd94dc` | docs: calibration replacement flow, tariff defaults and coverage warnings | Updated USER_GUIDE / CALCULATION_LOGIC / ARCHITECTURE |
| 2026-11-30 | `ead42c4` | chore(release): version 5.3.1 | `app/build.gradle.kts` versionName 5.3.1, versionCode 14; tag `v5.3.1` → `ead42c4` |
