# Project Memory

| Field | Value |
|---|---|
| Document status | Living — durable facts only (no secrets, no transcripts, no transient logs) |
| Last updated | 2026-12-08 |
| Baseline commit | `15755a8` |

## Canonical sources

| Information | Canonical document |
|---|---|
| What is true now (baseline, evidence, blockers) | [CURRENT_STATE.md](../08-governance/CURRENT_STATE.md) |
| What to do next (exactly one task) | [NEXT_TASK.md](../08-governance/NEXT_TASK.md) |
| Authorization, status vocabulary, gates | [IMPLEMENTATION_GATES.md](../08-governance/IMPLEMENTATION_GATES.md) |
| Decisions | [DECISION_LOG.md](../08-governance/DECISION_LOG.md) |
| Requirements and gaps | [REQUIREMENTS_CATALOG.md](../01-product/REQUIREMENTS_CATALOG.md) |
| Phases and historical mapping | [PHASES.md](../07-planning/PHASES.md) |
| Roadmap, risks | [MASTER_ROADMAP.md](../07-planning/MASTER_ROADMAP.md) |
| Security findings | [SECURITY.md](../04-security/SECURITY.md) |
| Versions | [TECH_STACK.md](TECH_STACK.md) |
| Schema | [DATA_MODEL.md](../02-architecture/DATA_MODEL.md) |
| Endpoints | [BACKEND_SCHEMA.md](../02-architecture/BACKEND_SCHEMA.md) |
| Engineering rules | [RULES.md](RULES.md) |

If two documents disagree, the canonical one wins and the other is corrected.

## Confirmed facts

- Product name **EasyErpShop**; code names: Gradle project `nextpos`, package `nextpos.app.nextpos`, npm package `EasyERPShop`. Owner/author: Sunil Prajapat. Licence: "All Rights Reserved" in README; no `LICENSE` file.
- Stack: Java 21 + Spring Boot 3.4.3 monolith; Vue 3.5 + TypeScript 4.5 + Vue CLI 5 SPA; PostgreSQL 15; Redis 7; Kafka 7.6 + ZooKeeper; nginx. **Not Vite.**
- Backend port 9090 in containers; frontend source hard-codes `http://localhost:9091/api/v1`.
- Tenancy = `Company`; tenant identity only from the DB-backed principal; `/api/**` fail-closed; warehouse assignment enforced (historical Phase 1, verified by tests).
- Migrations V1–V6 exist and are frozen. V1–V6 apply on fresh PostgreSQL 15.
- **14 entity tables are not in migrations** → `ddl-auto=validate` startup fails (verified 2026-12-08).
- Onboarding is the most mature module: durable session, entitlement intent, Razorpay payment intent, provider event ledger, transactional outbox (historical Phase 2 slices 1–3). Tenant bootstrap not started.
- Stock is mutated in place without locks; no movement ledger; no accounting ledger.
- Tests: 67 backend tests pass (incl. Testcontainers); 0 frontend tests; no CI.
- Frontend lint: 44 errors / 965 warnings; build passes with 4 known warnings.
- Credentials exist in public Git history (SEC-F00); rotation pending owner action.

## Historical milestones

| Date | Milestone | Commit |
|---|---|---|
| 2025-12-28 | Initial monorepo commit | `0526110` |
| 2026-05-29 | `.env` removed from tracking; examples added | `cd775ed`, `f0674a7` |
| 2026-08-01 | Production-readiness analysis | (doc) |
| 2026-08-01 | Historical Phase 1 complete (security & tenancy) | `0f59b8a` (= `origin/main`) |
| 2026-08-01 | Historical Phase 2 slices 1–3 (onboarding) | `85a371c`, `3e9102e`, `15755a8` (local only) |
| 2026-12-08 | Phase 00 recovery audit and documentation | (uncommitted docs) |

## Active constraints

- Agents may change only what the active task authorizes; Git pushes/merges/destructive operations need explicit owner instruction.
- Do not modify V1–V6.
- Do not use real external services (payments, email, AI) in development verification.
- Preserve `backend/gradle/wrapper/gradle-wrapper.properties` uncommitted change until DEC-0003 is decided.
- Preserve 13 stashes and `main-branch` until DEC-0004 is decided.

## Unresolved blockers

SEC-F00 (rotate credentials), F-DB-01 / GAP-0001 (schema parity), RISK-0001 (unpushed commits), no CI.

## Continuation instructions

1. Follow the reading order in [AGENTS.md](../../AGENTS.md).
2. Compare `git rev-parse HEAD` with CURRENT_STATE's audited commit; if different, read `git log` since then and update CURRENT_STATE before planning.
3. Execute only NEXT_TASK, only after the owner authorizes it.
4. Re-run the verification commands listed in CURRENT_STATE §6 that relate to your change.
5. Update this file only with facts that will still matter in a month.
- Hibernate `validate` checks only tables, columns and types. Nullability, `CHECK` constraints and orphaned legacy `NOT NULL` columns need a separate diff (P01-007.1 found an onboarding state check that rejected `PAYMENT_COMPLETED`).
