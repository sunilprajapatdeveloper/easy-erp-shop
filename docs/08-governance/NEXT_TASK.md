# Next Task

| Field | Value |
|---|---|
| Document status | Authorized 2026-12-08 — implemented, awaiting owner review (uncommitted) |
| Last updated | 2026-12-08 |
| Baseline commit | `15755a8` |
| Rule | Exactly one active next task. Replace this file's content when the task is accepted. |

---

## P01-007.1 — Restore Flyway ⇄ JPA schema parity

| Field | Value |
|---|---|
| Task ID | P01-007.1 |
| Parent | Phase 01 — Engineering Foundation, workstream P01-007 Database migration governance ([plan](../07-planning/phases/PHASE-01-ENGINEERING-FOUNDATION.md)) |
| Status | Implemented — all acceptance criteria verified 2026-12-08; awaiting owner review and commit |
| Priority / severity | P0 / Critical |
| Traces to | GAP-0001, REQ-PLT-003, RISK-0002, DEC-0007, GATE-REL-001 |

### Objective

Make a database built only from Flyway migrations match every JPA entity, so the backend starts with `spring.jpa.hibernate.ddl-auto=validate`, and add an automated test that keeps it that way.

### Business and technical context

Phase 00 verification V-06 ([CURRENT_STATE §6](CURRENT_STATE.md#6-build-and-test-evidence-verified-2026-12-08)) applied V1→V6 to a fresh PostgreSQL 15 database and then failed startup with `Schema-validation: missing table [ai_prompts]`. Fourteen entity tables (discounts, promotions, import/export jobs, AI usage, user profiles) were never added to migrations; development profiles hide this because they default to `ddl-auto=update`. Consequences:

- The configured production mode (`docker-compose.example.yml`: Flyway on, `validate`) cannot start on a new install.
- Discounts, promotions and import/export — features already implemented — cannot work on a migrated database.
- Every later phase that adds migrations is testing against an incomplete schema.

### Why this is next

It is the only Critical finding that blocks *any* deployable build, it is a data-integrity foundation for POS (discounts/promotions feed sale totals), and it is small and well-bounded. CI (P01-010) and other foundation work are less valuable while the main runtime configuration cannot start.

### Prerequisites

0. **Containment first (owner-only, not an agent task):** revoke/rotate the credentials found in public Git history (SEC-F00 — OpenAI API key, SMTP password, Razorpay test secret and webhook secret, and any `.env` secrets that were real). This does not block the code work below but must not wait for it.
1. Owner authorization of this task (GATE-AUTH-002).
2. Owner decisions recorded or explicitly deferred: DEC-0003 (wrapper timeout change), RISK-0001 (push/back up the 14 local commits before new work).
3. Owner decision DEC-0007 on how existing databases created by `ddl-auto=update` are treated (recommended option below).
4. Docker available for Testcontainers (verified available 2026-12-08).

### Authorized scope (once approved)

- New migration `backend/src/main/resources/db/migration/V7__unmigrated_entity_tables.sql` (name may change; must be V7).
- New test `backend/src/test/java/nextpos/app/nextpos/schema/SchemaParityIntegrationTest.java` (Testcontainers PostgreSQL 15: run Flyway, then build the Hibernate `SessionFactory` with `validate`).
- Possibly a column-level fix migration if the parity test reveals column drift in existing tables (still V7 or V8, additive only).
- Documentation updates: CURRENT_STATE, DATA_MODEL, BACKEND_SCHEMA, REQUIREMENTS_CATALOG, MEMORY, PHASES.

### Explicit exclusions

- No change to V1–V6.
- No entity redesign, renaming, or business-logic change to discounts, promotions, import/export or AI.
- No change of `ddl-auto` defaults in example configs (separate task P01-002).
- No dependency changes, no CI files.

### Implementation steps

1. Re-verify Git baseline; record pre-existing changes.
2. Write `SchemaParityIntegrationTest` first; confirm it fails with the `missing table` error (red).
3. Generate the expected DDL for the 14 tables from the entity mappings (e.g. Hibernate schema export against a scratch database), then hand-review: tenant column `company_id` NOT NULL where the entity is tenant-owned, foreign keys, unique constraints, indexes beginning with `company_id`, `NUMERIC` precision for money, check constraints for enums.
4. Write V7 using `CREATE TABLE IF NOT EXISTS` / guarded `DO` blocks only if DEC-0007 chooses compatibility with `update`-created databases.
5. Run the parity test until green; fix any column-level drift it reports with additive DDL.
6. Run full backend suite and the Phase 00 V-06 boot check again.
7. Update documentation and propose the next task.

### Acceptance criteria

- AC1: `SchemaParityIntegrationTest` passes: Flyway V1→V7 on empty PostgreSQL 15, then Hibernate `validate` succeeds.
- AC2: Existing upgrade tests (`OnboardingMigrationIntegrationTest`) still pass; an added upgrade case migrates a V6 database with data to V7 without data loss.
- AC3: `gradlew.bat clean test` passes with 0 failures and no skipped Testcontainers suites.
- AC4: V-06 boot check reaches "Started" or fails only on unavailable external infrastructure (Redis/Kafka), not on schema validation.
- AC5: Every new tenant-owned table has `company_id NOT NULL` and a `company_id`-leading index; money columns are `NUMERIC` with explicit scale.
- AC6: V1–V6 are byte-identical to the baseline commit.

### Verification commands

```powershell
cd backend
.\gradlew.bat clean test --no-daemon --console=plain
.\gradlew.bat test --tests "*SchemaParityIntegrationTest" --no-daemon
git diff --stat 15755a8 -- src/main/resources/db/migration/V1__baseline_schema.sql src/main/resources/db/migration/V2__add_product_search_vector.sql src/main/resources/db/migration/V3__tenant_role_name_uniqueness.sql src/main/resources/db/migration/V4__durable_onboarding_sessions.sql src/main/resources/db/migration/V5__onboarding_entitlement_intents.sql src/main/resources/db/migration/V6__onboarding_payment_lifecycle.sql
```

### Risks

- Existing development databases already contain these tables (created by `update`) with possibly different columns; a plain `CREATE TABLE` V7 would fail there. Mitigated by DEC-0007.
- Entity mappings may encode weak constraints (nullable tenant IDs); V7 must not silently weaken invariants to match — mismatches go to the owner.
- Hibernate-generated DDL can differ by dialect details; hand review required.

### Rollback

Before any environment applies V7: revert the commit. After application: forward-fix with V8 (Flyway Community has no undo); for disposable/dev databases, drop and rebuild. No production database exists (verified: none known).

### Required owner authorization

"Authorize P01-007.1" plus a choice for DEC-0007. Recommended DEC-0007 option: **B** — V7 uses guarded creation (`IF NOT EXISTS`) and the parity test is the authority; `update`-created dev databases are treated as disposable.

### Progress (2026-12-08)

- Done: `SchemaParityIntegrationTest` (red confirmed: `missing table [ai_prompts]`); `V7__unmigrated_entity_tables.sql` creates the 14 tables (DEC-0007 option B), `company_id NOT NULL` + company-leading indexes on tenant-owned tables, `NUMERIC` with explicit scale for money; V6→V7 upgrade test case added.
- Column drift in 15 V1-era tables resolved by `V8__reconcile_core_tables_with_entities.sql` under [DEC-0022](DECISION_LOG.md#dec-0022--reconciling-v1-era-core-tables-with-the-current-entities) option B (owner-chosen).
- Entity change (mapping only): `Product.searchVector` declares `columnDefinition = "tsvector"` to match V2's generated column.
- Evidence: AC1 parity test green; AC2 V6→V8 upgrade keeps company, user profile (copied to `user_profiles`) and renamed tax-setting values; AC3 `gradlew.bat clean test` 26 suites / 70 tests / 0 failures / 0 skipped; AC4 `bootRun` with Flyway + `validate` on fresh PostgreSQL 15 reached `Started NextposApplication` (V-10); AC5 met for tables with a `company_id` column; AC6 `git diff 15755a8` on V1–V6 is empty.
- Remaining differences, not insert-breaking (DB looser than entity): `email_verifications.created_at`, `payments.idempotency_key`, `users.phone` nullable in DB; enum checks missing on some onboarding/payment/exchange-rate columns. Candidates for P01-007.2's rules work.
- Proposed next task (owner to authorize): P01-010.1 CI PR workflow, so the parity test and the 70-test suite run on every change.
- Deviations from entity annotations, for owner review: promotion `code` unique per tenant (`company_id, code`) instead of globally; discount `code` unique per tenant (repository lookup returns one row); FKs to `companies`, `warehouses`, `users`, `sale`, `customers`, `import_export_jobs` added where the entity holds a plain id.
- Not tenant-scoped by `company_id` because the entity has no such column: `ai_usage_logs` (string `tenant_id`), `ai_tool_executions` (request only), `ai_prompts` (global). `tenant_ai_settings.api_key` is stored in plain text (encryption converter commented out in the entity) and is `varchar(255)`.
