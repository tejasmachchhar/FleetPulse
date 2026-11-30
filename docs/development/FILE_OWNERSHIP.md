# File Ownership & Scope Declaration

How agents declare which files they intend to modify, and how overlaps are
resolved. Protocol context: [AGENT_WORKFLOW.md](AGENT_WORKFLOW.md). Live claims:
[AGENT_TASK_LEDGER.md](AGENT_TASK_LEDGER.md).

> **Ownership declarations are advisory, not technical locks.** Nothing in Git
> prevents two agents from editing the same file. Declarations exist so that
> overlap is visible *before* it becomes a conflict. Verification is still each
> agent's job: inspect `git status --short`, `git log`, and the ledger before
> editing and before committing.

## 1. Declaring scope

In your ledger entry, list the exact paths you expect to create or modify —
files and directories, including new files. Rules of thumb:

- **Declare precisely.** `app/src/main/java/com/fleetpulse/app/domain/` is a
  scope; "the app" is not.
- **Include the docs your change will touch** (see the update-trigger matrix in
  [DOCUMENTATION_MAP.md](DOCUMENTATION_MAP.md)) — documentation is part of your
  scope, not an afterthought.
- **Include tests** you will add or modify.
- **Widen before touching.** If work grows beyond the declared scope, update
  your ledger entry first, then re-check for conflicts, then edit.
- **Analysis-only tasks** declare "analysis only — no file modifications".

## 2. Natural ownership areas

FleetPulse's architecture gives each area a clear boundary. When your task sits
mostly inside one area, you "own" that area for the duration of the task. Two
tasks should rarely hold the same area at once.

| Area | Paths | Typical concerns |
|---|---|---|
| Calculation engine (pure domain) | `app/src/main/java/com/fleetpulse/app/domain/` | Formulas, data-quality rules, tariffs, break-even, verification suite; **no Android imports** |
| Database & migrations | `app/src/main/java/com/fleetpulse/app/data/db/`, `app/schemas/` | Entities, DAOs, `FleetDatabase`, non-destructive migrations |
| Repository & reference data | `app/src/main/java/com/fleetpulse/app/data/repo/` | Flows, transactional restore, demo data, vehicle catalogue search, reference refresh |
| Backup / CSV | `app/src/main/java/com/fleetpulse/app/data/backup/` | JSON v4 build/parse, legacy import, null-semantics, CSV exports |
| Preferences | `app/src/main/java/com/fleetpulse/app/data/prefs/` | DataStore keys, onboarding state |
| View model | `app/src/main/java/com/fleetpulse/app/ui/MainViewModel.kt` | Snapshot combination, validation, one-shot messages; **frequent overlap point** — coordinate |
| Screens (one per feature) | `app/src/main/java/com/fleetpulse/app/ui/screens/<Screen>.kt` | Compose UI for a single screen; agents usually take whole screens, not shared ones |
| Shared UI components | `app/src/main/java/com/fleetpulse/app/ui/components/`, `ui/theme/` | Charts, fields, QR; touch carefully — many screens depend on them |
| Support & diagnostics | `app/src/main/java/com/fleetpulse/app/support/` | Links config, report builders, redaction, intents |
| Notifications | `app/src/main/java/com/fleetpulse/app/notifications/` | Reminder worker |
| App shell | `MainActivity.kt`, `FleetPulseApp.kt` | Navigation graph, bootstrap; high-overlap file — take it only when necessary |
| Vehicle reference dataset | `vehicle-reference/`, `app/src/main/assets/vehicle-reference/` | Catalogue records, indexes, validation; both copies must stay in sync (CI enforces it) |
| Build config | `app/build.gradle.kts`, `gradle.properties`, `gradle/wrapper/` | Versions, dependencies; usually release tasks only |
| Workflows / CI | `.github/workflows/`, `scripts/` | CI tasks, verification scripts |
| Tests | `app/src/test/java/**` (mirror the area you are changing) | JVM tests; co-owned with the area being tested |
| Root meta docs | `README.md`, `CHANGELOG.md`, `CONTRIBUTING.md`, `SECURITY.md`, `PRIVACY.md`, `SUPPORT.md`, `AGENTS.md` | Release tasks, privacy changes, agent workflow |
| Docs tree | `docs/**` | Prefer that the agent changing an area also updates the docs for it |

**High-collision files** — touched by many features; claim them explicitly and
late, and keep your hold short:

- `app/src/main/java/com/fleetpulse/app/ui/MainViewModel.kt`
- `app/src/main/java/com/fleetpulse/app/MainActivity.kt`
- `app/src/main/java/com/fleetpulse/app/data/repo/FleetRepository.kt`
- `app/src/main/java/com/fleetpulse/app/domain/CalcEngine.kt`
- `README.md` and `CHANGELOG.md`

## 3. Resolving overlap

If two tasks must touch the same file:

1. **Identify the dependency.** Same functions? Same screen? Only imports?
2. **Prefer sequencing.** The second task waits for the first to reach
   `Awaiting review` / `Completed`, then rebases its plan on the committed
   result. Record the dependency in both ledger entries.
3. **Prefer splitting.** Move shared helpers to a new file instead of editing
   the same file twice (e.g. a new file under `ui/components/`), provided the
   split follows existing structure and style.
4. **No simultaneous edits to one working tree.** If overlap is unavoidable and
   concurrent, one task must move to a separate branch/worktree (see
   [AGENT_WORKFLOW.md §5.1](AGENT_WORKFLOW.md)) or the user decides priority.
5. **Combined diff review.** Whoever commits second must review the combined
   diff against the first task's commit, not just their own change.
6. **Never** "clean up", revert, or reformat another agent's in-flight changes
   to reduce a merge conflict. Wait or coordinate.

If you find uncommitted changes in your area that nobody has registered in the
ledger: treat them as live work, register a note in your own entry, and ask the
user rather than assuming abandonment.
