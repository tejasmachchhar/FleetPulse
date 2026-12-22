# Documentation Map — single source of truth

Which document is authoritative for which kind of information, what must be
updated when the code changes, and how documentation is kept trustworthy.
Part of the agent coordination system: [AGENT_WORKFLOW.md](AGENT_WORKFLOW.md).

Last structural review: **2026-12-22** (Chunk 6 documentation restructuring
`AGENT-20261222-CHUNK6` in [AGENT_TASK_LEDGER.md](AGENT_TASK_LEDGER.md)),
against current `main` after Chunk 5 / stable v5.6.0.

## 1. Authoritative sources

| Topic | Authoritative document | Notes |
|---|---|---|
| What the app is, features overview, install | [README.md](../../README.md) | First impression; links down, never duplicates detail |
| Agent behaviour rules (device + coordination) | [../../AGENTS.md](../../AGENTS.md) | Concise; points into `docs/` for detail |
| Architecture, layers, data flow, navigation | [../ARCHITECTURE.md](../ARCHITECTURE.md) | Update when structure or flow changes |
| Formulas & business rules | [../CALCULATION_LOGIC.md](../CALCULATION_LOGIC.md) | The contract for `CalcEngine`; tests enforce the reference values; release scope note distinguishes v5.6.0 vs current `main` |
| Database schema, migrations, backup format | [../DATABASE_SCHEMA.md](../DATABASE_SCHEMA.md) | The contract for entities/migrations/backups |
| Build, test, style, device testing | [../DEVELOPMENT.md](../DEVELOPMENT.md) | Toolchain, commands, architecture/module layout, conventions, schema/backup workflow |
| Verification status, test inventory, device checklist, CI/release evidence | [../VERIFICATION.md](../VERIFICATION.md) | What is checked, how, what remains manual/deferred; screenshots provenance and capture |
| Feature status per feature | [../FEATURE_REGISTRY.md](../FEATURE_REGISTRY.md) | Statuses + file paths; the "what is implemented" answer, with v5.6.0 vs current-`main` scope |
| Code navigation (routes, layers, symbols) | [../CODEBASE_INDEX.md](../CODEBASE_INDEX.md) | Fast path from question → file |
| How to release | [../RELEASE_PROCESS.md](../RELEASE_PROCESS.md) | Rules and checklists |
| Which releases exist | [development/RELEASE_HISTORY.md](RELEASE_HISTORY.md) | Index only; notes live in CHANGELOG |
| What changed per version | [../../CHANGELOG.md](../../CHANGELOG.md) | Keep-a-Changelog; the only release-notes source |
| Privacy behaviour | [../../PRIVACY.md](../../PRIVACY.md) | Must match `AndroidManifest.xml` exactly |
| Established technical decisions | [development/DECISION_LOG.md](DECISION_LOG.md) | Architectural/data-semantics choices only |
| User-facing how-to | [../USER_GUIDE.md](../USER_GUIDE.md) | Shipped behaviour only |
| Vehicle reference dataset | [../VEHICLE_REFERENCE_DEVELOPMENT.md](../VEHICLE_REFERENCE_DEVELOPMENT.md) + [../../vehicle-reference/README.md](../../vehicle-reference/README.md) | Dataset rules and batch process |
| AI-first vehicle config import schema/validation | [../VEHICLE_CONFIG_IMPORT.md](../VEHICLE_CONFIG_IMPORT.md) | Prompt contract, `fleetpulse.vehicle_config.v1`, offline validation, duplicate/manual-fallback rules |
| Multi-agent workflow | [development/AGENT_WORKFLOW.md](AGENT_WORKFLOW.md) | Coordination protocol, git safety, reusable workflows |
| Who is doing what right now | [development/AGENT_TASK_LEDGER.md](AGENT_TASK_LEDGER.md) | Live ledger; register before editing |
| File scope claims | [development/FILE_OWNERSHIP.md](FILE_OWNERSHIP.md) | Advisory ownership areas |
| Where a project link/URL lives | `app/src/main/java/com/fleetpulse/app/support/SupportConfig.kt` | Code is the source; docs only describe it |

## 2. Documents audited / restructured (2026-12-22)

- **Restructured:** README is now a concise landing page (features, verified
  stable download/quick start, 4 hero screenshots + `<details>` gallery for the
  other 12, short calculation summaries) and links to DEVELOPMENT,
  VERIFICATION, CALCULATION_LOGIC and FEATURE_REGISTRY for detail.
  DEVELOPMENT consolidated architecture/module layout, toolchain/dependencies,
  setup, workflow, conventions, testing/builds. VERIFICATION was created for
  verification levels, JVM/instrumented inventories, CI/release validation,
  feature acceptance checklist, device/manual requirements, limitations, and
  screenshot provenance/capture.
- **Retained as authoritative:** README, ARCHITECTURE, CALCULATION_LOGIC,
  DATABASE_SCHEMA, DEVELOPMENT, VERIFICATION, RELEASE_PROCESS, USER_GUIDE,
  FEATURE_REGISTRY, CODEBASE_INDEX, VEHICLE_REFERENCE_DEVELOPMENT,
  VEHICLE_CONFIG_IMPORT, CHANGELOG, PRIVACY, SECURITY, SUPPORT, CONTRIBUTING,
  CODE_OF_CONDUCT, THIRD_PARTY_NOTICES, root AGENTS.md,
  `vehicle-reference/README.md` (+ its two batch reports).
- **Corrected for factual drift (2026-12-22, Chunk 6):** ARCHITECTURE (9
  entities, schema v8/backup v7, 4-page onboarding, reminder planner,
  326/34 tests + MigrationTest), FEATURE_REGISTRY (review date/scope note,
  schema v8/backup v7, test counts, planned/known issues), DATABASE_SCHEMA
  (`8.json`, `MIGRATION_7_8`, full DataStore keys, v7 mappings), CODEBASE_INDEX
  (schema v8, entities/DAOs/cascades, androidTest presence), USER_GUIDE
  (4-page onboarding, backup v7, INTERNET FAQ, replay path), SUPPORT
  (`INTERNET` permission wording), CALCULATION_LOGIC (release scope and
  companion links), README (stable v5.6.0 vs current `main`, verified download,
  screenshot gallery, docs links).
- **Corrected for factual drift (2026-11-30):** ARCHITECTURE (INTERNET
  permission / HTTP client claim, JVM test count), DEVELOPMENT (backup format
  version, test-suite list, "no network calls" claim), RELEASE_PROCESS (stale
  version baseline), DATABASE_SCHEMA (INTERNET permission note), README
  (verification status, test table, backup format example).
- **Note:** the documents `DEVELOPMENT_REPORT.md`, `IMPLEMENTATION_STATUS.md`,
  `MASTER_SPECIFICATION.md`, and `WORKBOOK_RECONCILIATION.md` are named in some
  older task descriptions but **do not exist** in this repository. Their roles
  are covered by DEVELOPMENT + FEATURE_REGISTRY, FEATURE_REGISTRY, ARCHITECTURE
  + CALCULATION_LOGIC, and CALCULATION_LOGIC respectively. Do not recreate them.
- **Do not duplicate:** never copy schema tables, formulas, or release notes
  into a second file — link instead. Two copies will diverge.

## 3. Update triggers (change → documents)

| If you change… | You must update… |
|---|---|
| User-visible behaviour | CHANGELOG (`Unreleased`), USER_GUIDE (if how-to changed), FEATURE_REGISTRY status |
| Any feature's readiness/limitations | FEATURE_REGISTRY (+ KNOWN ISSUES there), VERIFICATION checklist |
| Test/CI/device/release verification status or screenshots | VERIFICATION (inventory, checklist, provenance), FEATURE_REGISTRY statuses if changed |
| Documentation landing page or links | README (keep concise; detail belongs in the linked docs) |
| Package/file structure or a layer's responsibilities | ARCHITECTURE, CODEBASE_INDEX |
| Navigation routes | CODEBASE_INDEX (route index), ARCHITECTURE (navigation section) |
| Entities, DAOs, migrations, backup format | DATABASE_SCHEMA, DEVELOPMENT (schema/backup sections), FEATURE_REGISTRY (backup rows) |
| Any formula or data-quality rule | CALCULATION_LOGIC (+ reference values if they shift), FEATURE_REGISTRY "Business rules" links |
| Permissions, network behaviour, data leaves device | PRIVACY, README (privacy section), VERIFICATION (network checks manual status), ARCHITECTURE (if layer-level) |
| Build commands, toolchain, scripts | DEVELOPMENT (verify against the actual Gradle config first), VERIFICATION (CI/release validation) |
| versionName/versionCode + tag | CHANGELOG, RELEASE_HISTORY, FEATURE_REGISTRY footer |
| An architectural/data-semantics choice | DECISION_LOG (new or amended entry) |
| Agent-facing rules or coordination state | AGENT_WORKFLOW / AGENT_TASK_LEDGER / FILE_OWNERSHIP as appropriate |

## 4. Writing rules (keep docs trustworthy)

- **One fact, one home.** Link; never copy version numbers, test counts, or
  schema details into a second location without marking it "verified
  YYYY-MM-DD against <source>".
- **Verify before writing.** Every file path, symbol name, and command in a
  document must exist. Prefer `git log`/source over memory or older docs.
- **Mark uncertainty.** Unverified claims are labelled "unverified", "assumed",
  or "proposed" — never stated as fact. Verified statements carry a date and/or
  commit reference.
- **Statuses are honest.** Planned ≠ in progress ≠ implemented. In-app
  verification, JVM tests, and device passes are different levels; name the
  level actually reached.
- **No secrets, ever.** No keystores, tokens, passwords, UPI PINs, real
  registration numbers, real backups, or personal data in any document.
  (Public contact/UPI IDs that the app itself displays are allowed.)
- **Keep the graph acyclic and alive.** Cross-link related docs; when a doc is
  superseded, leave a pointer to its replacement instead of deleting history
  silently.
- **Concise beats complete.** Do not paste source code wholesale; excerpt only
  what proves a rule.

## 5. Documentation validation checklist

Run before committing documentation changes (docs-only tasks included):

- [ ] Every relative Markdown link resolves (`docs/development/` links differ
      from `docs/` links — check relative depth).
- [ ] Every referenced file path exists (`grep -o` backtick paths and test a
      sample with `ls`).
- [ ] Every referenced symbol/class exists in the named source file.
- [ ] Commands match the current Gradle configuration
      (`app/build.gradle.kts`, `scripts/verify.sh`, `.github/workflows/`).
- [ ] Version/test-count/schema claims match the authoritative sources listed
      in §1.
- [ ] No contradictions with PRIVACY.md or the manifest.
- [ ] Nothing in the diff is app source code (docs-only tasks).
- [ ] The task ledger entry is updated.
