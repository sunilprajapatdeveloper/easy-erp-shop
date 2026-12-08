# Phase 01 — Engineering Foundation

| Field | Value |
|---|---|
| Document status | Proposed — implementation-ready plan, **not authorized** |
| Last updated | 2026-12-08 |
| Baseline commit | `15755a8` |
| Phase status | Planned |
| Acceptance authority | Project owner |

## 1. Objective

Make subsequent development safe, reproducible and efficient: a fresh install starts in production schema mode, every change is checked automatically, and existing security guarantees cannot silently regress. Target milestone: **M0 Internal development baseline** ([MASTER_ROADMAP](../MASTER_ROADMAP.md#1-release-milestones)).

## 2. Entry criteria

- Phase 00 accepted by the owner.
- RISK-0001 handled (local commits pushed or backed up) — recommended, owner's call.
- DEC-0003 and DEC-0004 decided or explicitly deferred.
- Each task individually authorized (GATE-AUTH-002).

## 3. Exit criteria (GATE-P01-*)

| Gate | Criterion | Evidence |
|---|---|---|
| GATE-P01-001 | Flyway V1→latest on empty PostgreSQL 15, then startup with `ddl-auto=validate` succeeds | `SchemaParityIntegrationTest` + boot check |
| GATE-P01-002 | CI runs backend tests, frontend lint/type-check/build, migration parity on every PR | Green pipeline run link |
| GATE-P01-003 | Frontend lint: 0 errors; warnings no higher than baseline (965) and ratcheting | CI log |
| GATE-P01-004 | Security regression suite (H-P1/H-P2 tests) required in CI | CI configuration |
| GATE-P01-005 | Frontend API base URL and backend CORS come from configuration, not source | Code review + build for two environments |
| GATE-P01-006 | Documented local stack starts from scratch; backup + restore executed once | Recorded run in CURRENT_STATE |
| GATE-P01-007 | Dependency upgrade plan approved (decisions, not upgrades) | DECISION_LOG entries |
| GATE-P01-008 | No Critical finding open; no new High finding | SECURITY.md |

## 4. Workstreams and tasks

Workstream IDs follow the Phase 00 brief. Evaluation against evidence decided which are needed; none were found already complete. Order below is the recommended execution order.

### P01-007 — Database migration governance (first)
| Task | Description | Acceptance | Depends |
|---|---|---|---|
| **P01-007.1** | Schema parity: V7 for 14 unmigrated entity tables + `SchemaParityIntegrationTest` | See [NEXT_TASK.md](../../08-governance/NEXT_TASK.md) | — |
| P01-007.2 | Migration rules: naming, additive-only, no edits to applied files, `CONCURRENTLY` handling (existing `V2…sql.conf` pattern), upgrade-test template | Rules in RULES.md §Database; template test exists | 007.1 |
| P01-007.3 | Dev profiles default to Flyway + `validate`; `update` allowed only via explicit opt-in | Example configs changed; README updated | 007.1, 002 |
- **Rollback:** forward-fix migrations only; dev DBs disposable (DEC-0007).

### P01-001 — Reproducible development and build baseline
| Task | Description | Acceptance |
|---|---|---|
| P01-001.1 | Pin toolchain facts: JDK 21 (Gradle toolchain), Node version file (`.nvmrc`/`engines`) matching the chosen supported LTS, `npm ci` from lockfile | Clean clone builds with documented commands |
| P01-001.2 | Remove Kotlin plugins if no Kotlin sources exist (they declare `jvmTarget = "20"`, mismatched with Java 21) — or align target to 21 | Build passes; no Kotlin compile task (decision recorded) |
| P01-001.3 | Fix Gradle 9 deprecation warnings in build script | `--warning-mode all` shows none from project scripts |
- **Rollback:** revert build-file commit.

### P01-010 — CI/CD foundation
| Task | Description | Acceptance |
|---|---|---|
| P01-010.1 | GitHub Actions PR workflow: backend `clean test` (Docker available for Testcontainers), frontend `npm ci`, lint `--no-fix`, `tsc`, build | Required check on `main` |
| P01-010.2 | Secret scanning (e.g. gitleaks) and dependency audit (OWASP dependency-check or `gradle dependency-check`, `npm audit --omit=dev`) as non-blocking first, then blocking on High | Reports attached to runs |
| P01-010.3 | Scheduled weekly job: container build + image scan, SBOM (CycloneDX) | Artifacts produced |
- Tools are **proposed**; each new tool needs DEPENDENCY_POLICY approval. See [CI_CD.md](../../06-quality/CI_CD.md).

### P01-005 — Frontend structure, lint and type-check foundation
| Task | Description | Acceptance |
|---|---|---|
| P01-005.1 | Fix the 44 lint errors (investigate `no-undef` ×25 and `vue/no-dupe-keys` ×2 as potential bugs) and the 2 invalid-import build warnings | Lint 0 errors; build warnings = 2 (size only) |
| P01-005.2 | Add `vue-tsc --noEmit` type check for SFCs | Command in CI; baseline recorded |
| P01-005.3 | Enable lint in CI with warning ceiling | CI fails above ceiling |

### P01-008 — Security regression baseline
| Task | Description | Acceptance |
|---|---|---|
| P01-008.1 | Tag existing security/onboarding tests (`@Tag("security")`) and run them as a named CI job | Job green |
| P01-008.2 | Add cross-tenant negative tests for controller families not yet covered (sales, stock, customers, settings) | One test per family |
| P01-008.3 | Assert security headers/actuator exposure in an integration test (prepares Phase 02) | Test documents current state |

### P01-002 — Environment and configuration standardization
| Task | Description | Acceptance |
|---|---|---|
| P01-002.1 | Frontend API base from `VUE_APP_API_URL` / relative `/api/v1` behind nginx (current hard-coded `http://localhost:9091/api/v1`) | Same build works behind compose nginx |
| P01-002.2 | CORS allowed origins from configuration; remove ngrok wildcards from code | Config property + test |
| P01-002.3 | Configuration validation at startup (`@ConfigurationProperties` + `@Validated`) for required secrets; `health.show-details` restricted; fix dead `com.easyerpshop` logging key | Startup fails fast with clear message |
| P01-002.4 | Compose: Ollama behind an opt-in profile, pinned tags, consistent ports (backend 9090) | `docker compose config` valid; default stack lacks Ollama |

### P01-006 — API contract and error-handling standards
Standardize on RFC 9457 problem details (extend the structured onboarding error format already built in H-P2-S1) with stable codes, field errors, correlation ID; pagination/filter conventions; document in [TRD.md](../../02-architecture/TRD.md). Acceptance: `GlobalExceptionHandler` emits the contract; contract tests for 3 representative controllers.

### P01-009 — Automated testing infrastructure
Shared Testcontainers base class (PostgreSQL 15, reuse), test data builders, frontend test runner decision (Vitest after Vite, or Jest with Vue CLI — DEC needed), Playwright smoke for login + POS sale (proposed). Acceptance: one frontend component test and one E2E smoke run in CI.

### P01-003 — Dependency compatibility and modernization planning
Produce decision records (not upgrades) for: Spring Boot 3.4 → supported 3.x line; springdoc compatibility; Node 18 → supported LTS; Vue CLI → Vite (DEC-0011); TypeScript 4.5 → 5.x; jjwt 0.11 → 0.12; AWS SDK; ZooKeeper → KRaft (DEC-0010); `spring-aspects:6.1.5` explicit pin vs Boot-managed; H2 on main runtime classpath. Acceptance: each has compatibility notes, test plan, rollback, target phase.

### P01-004 — Backend package and architecture standards
Define target module map ([REPOSITORY_ARCHITECTURE.md](../../05-engineering/REPOSITORY_ARCHITECTURE.md)); add source-based architecture tests (existing pattern of `TenantRepositoryArchitectureTest`) preventing new cross-module violations; delete or mark the 42 empty files (owner decision per file group). No mass package moves.

### P01-011 — UI/UX design token and component foundation
Introduce `--ees-*` semantic tokens mapped to existing variables; remove duplicate `bootstrap.css` import; document component inventory. Acceptance: tokens file present, no visual regression on 5 key screens (screenshots before/after).

### P01-012 — Logging, observability and operational standards
Structured JSON logs with correlation ID; log-redaction rules test (pattern exists in `OnboardingSecretLoggingArchitectureTest`); actuator exposure policy; decide on OpenTelemetry (API+SDK declared, usage unverified).

### P01-013 — Local deployment and recovery verification
Fix `scripts/backup.sh` container names (`erp-*` vs `easy-erp-*`), add restore script, run backup→restore drill on disposable stack, record evidence.

### P01-014 — Engineering foundation final validation
Re-run all gates, update CURRENT_STATE, request owner acceptance.

## 5. Testing requirements

All tasks: full backend suite green; frontend build with no new warning category; task-specific tests listed above. Migration tasks: fresh + upgrade on PostgreSQL 15.

## 6. Risks

| Risk | Mitigation |
|---|---|
| Fixing lint errors changes behavior | Treat each `no-undef`/dupe-key as a bug investigation; smoke-test affected pages |
| CI Testcontainers needs Docker on runners | GitHub-hosted Ubuntu runners provide Docker |
| Scope creep into upgrades | P01-003 produces decisions only |

## 7. Documentation updates per task

CURRENT_STATE (evidence), REQUIREMENTS_CATALOG (status), MEMORY (durable facts), DECISION_LOG (decisions), this plan (task status), NEXT_TASK (next one).

## 8. Task status

| Task | Status |
|---|---|
| P01-007.1 | Planned (proposed next) |
| All others | Planned |
