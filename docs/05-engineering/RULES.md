# Engineering Rules

| Field | Value |
|---|---|
| Document status | Proposed — mandatory once Phase 00 is accepted |
| Last updated | 2026-12-08 |
| Baseline commit | `15755a8` |

"Must" rules are review blockers. Rules restate existing project conventions where they exist; deviations need a DECISION_LOG entry.

## 1. Development workflow

1. Work only on an authorized task ([IMPLEMENTATION_GATES.md](../08-governance/IMPLEMENTATION_GATES.md)). Read the task card in [NEXT_TASK.md](../08-governance/NEXT_TASK.md) first.
2. Must re-verify `git status` and HEAD before editing; never overwrite, stash, reset or clean someone else's uncommitted work.
3. Small, reviewable commits — one concern per commit (precedent: H-P1 delivered in 32 commits).
4. Understand the flow end to end (UI → route → store → service → controller → authorization → service → repository → DB) before changing it.

## 2. Naming

| Item | Rule |
|---|---|
| Java packages | lower-case; new code in module packages (`nextpos.app.nextpos.<module>`); do not add to the capitalized `controller/Payment` package |
| Classes | `XController`, `XService` + `XServiceImpl` (existing convention), `XRepository`, request/response DTOs `CreateXRequest`, `XResponse` |
| Tables | plural snake_case for new tables; never rename legacy tables without a decision |
| Migrations | `V<n>__snake_case_description.sql`, next integer only |
| REST paths | `/api/v1/<plural-kebab>`; commands `POST …/{id}/actions/<verb>` or sub-resource |
| Frontend | Pages `XxxPage.vue` under `pages/<Feature>/`; components PascalCase; stores `useXxxStore` in `stores/xxxStore.ts`; services `xxxService.ts` |
| Permissions | `<RESOURCE>_<ACTION>` uppercase; add to `PermissionType` and `BusinessPermissionRules` together |

## 3. Architecture

- Must: tenant ID comes only from `UserContext`/`AuthenticatedUser`.
- Must: controllers are thin (validate, delegate, map); business rules in services.
- Must: cross-module writes go through the owning module's service, not its repository.
- Must: money/stock/financial state changes happen in one DB transaction with their outbox event.
- Should: new modules follow the target map in [REPOSITORY_ARCHITECTURE.md](REPOSITORY_ARCHITECTURE.md); no mass package moves.
- Must not: introduce microservices, new infrastructure, or a second framework for an existing concern without a decision record.

## 4. Data access and database

- Must: tenant repositories use company-qualified methods; generic `findById/findAll/existsById/deleteById/getReferenceById/findAllById` on tenant entities fail `TenantRepositoryArchitectureTest`.
- Must: every schema change is a new Flyway migration; never edit an applied migration (V1–V6 are frozen).
- Must: new tenant tables have `company_id NOT NULL`, `company_id`-leading indexes, tenant-inclusive unique constraints.
- Must: money is `NUMERIC`/`BigDecimal` with explicit scale and rounding mode; never `double`.
- Must: concurrency-sensitive rows use `@Version` or explicit locks; stock and balances use atomic conditional updates or row locks.
- Must: posted financial and stock records are immutable; corrections are reversals.
- Must: migration tests on PostgreSQL 15 via Testcontainers for fresh install and upgrade.
- Must not: rely on `ddl-auto=update` in any shared environment.

## 5. APIs

- Must: `@Valid` request DTOs; never bind entities directly.
- Must: errors via the standard problem-details contract (P01-006); no stack traces or SQL in responses.
- Must: `Idempotency-Key` on money/stock commands; same key + different body → 409.
- Must: server recomputes prices, taxes, discounts, totals, exchange rates; client values are hints only.
- Must: list endpoints are paginated.
- Must: every new endpoint has a permission rule (enforced by `BusinessPermissionRulesTest`).

## 6. Security

Rules in [SECURITY.md §5](../04-security/SECURITY.md#5-secure-coding-rules-binding-via-rulesmd) are mandatory. In addition:
- Must not commit secrets, `.env`, real `application*.properties`, tokens, or customer data (SEC-F00).
- Must not log OTPs, passwords, tokens, signatures, full payment payloads, or full request bodies.
- Must add negative tests (cross-tenant, missing permission, wrong warehouse) for new endpoints.

## 7. Frontend / UI

- Must: frontend permission checks are UX only; never the only control.
- Must: use design tokens ([DESIGN_TOKENS.md](../03-design/DESIGN_TOKENS.md)) for new/changed UI; no raw hex.
- Must: accessible labels, keyboard operation, visible focus; honor `prefers-reduced-motion`.
- Must: no mock data presented as real; loading/empty/error states for each data region.
- Must: API base URL from configuration; no hard-coded hosts.
- Must: lint error-free for changed files; no new `any` where a type is available.

## 8. Testing

- Must: behavior changes include tests that fail without the change.
- Must: never disable, skip or weaken tests to get green; never `--no-verify`.
- Must: full backend suite and frontend build pass before a task is Implemented.
- Should: test names reference requirement/test IDs where practical.

## 9. Git

- Branch per task from `main` (proposed naming `task/P01-007.1-schema-parity`).
- Conventional commit prefixes already used: `feat:`, `fix:`, `test:`, `docs:`, `security:`, `database:`, `ops:`, `chore:`.
- Agents must not push, merge, rebase shared history, force anything, drop stashes or delete branches without explicit owner instruction.

## 10. Documentation

- Must: update CURRENT_STATE, REQUIREMENTS_CATALOG statuses, MEMORY (durable facts only), DECISION_LOG (if decided), phase plan and NEXT_TASK at task end.
- Must: label facts as verified/historical/proposed; never claim results that were not reproduced.
- Must: keep historical reports unchanged; add new evidence instead of rewriting old evidence.

## 11. Task completion

A task is complete only per [DEFINITION_OF_DONE.md](../06-quality/DEFINITION_OF_DONE.md), then the agent stops at the gate and proposes the next task.
