# Decision Log

| Field | Value |
|---|---|
| Document status | Living register (canonical for architecture and engineering decisions) |
| Last updated | 2026-12-08 |
| Baseline commit | `15755a8` |

Status values: **Open** (needs an owner choice) · **Proposed** (recommended, not yet approved) · **Accepted** (owner-approved) · **Accepted (historical)** (decided and implemented in earlier phases; recorded from reports/commits) · **Superseded** · **Exception**.

No Phase 00 decision is Accepted: Phase 00 has no authority to accept decisions. Historical decisions are recorded so they are not re-litigated.

## Index

| ID | Title | Status | Approval needed |
|---|---|---|---|
| DEC-0001 | Retain Java/Spring Boot backend and Vue 3 frontend | Proposed | Owner |
| DEC-0002 | Modular monolith as target architecture | Proposed | Owner |
| DEC-0003 | Uncommitted Gradle wrapper `networkTimeout` change | Open | Owner |
| DEC-0004 | Handling of 13 stashes and `main-branch` commit `5277f86` | Open | Owner |
| DEC-0005 | Preserve historical phase IDs and map them to the new roadmap | Proposed | Owner |
| DEC-0006 | Documentation hierarchy `docs/01-…08-`; historical reports stay in place | Proposed | Owner |
| DEC-0007 | V7 schema-parity migration vs. databases created by `ddl-auto=update` | Applied as recommended (B), pending owner confirmation | Owner |
| DEC-0008 | Inventory movement ledger as the stock source of truth | Proposed | Owner |
| DEC-0009 | Minimum double-entry ledger before production POS | Proposed | Owner |
| DEC-0010 | Keep Kafka, require transactional outbox; evaluate KRaft/removal | Proposed | Owner |
| DEC-0011 | Vue CLI → Vite migration deferred to a planned, tested slice | Proposed | Owner |
| DEC-0012 | Evolve existing Bootstrap styling into a token system (no UI framework swap) | Proposed | Owner |
| DEC-0013 | Licensing: "All Rights Reserved" and missing `LICENSE` file | Open | Owner |
| DEC-0014 | Identity/data boundary for marketplace sellers vs. tenants | Open | Owner |
| DEC-0015 | Browser token storage strategy | Open | Owner |
| DEC-0016 | PostgreSQL is authoritative for workflow correctness; Redis never | Accepted (historical) | — |
| DEC-0017 | Transactional outbox for state-change events | Accepted (historical) | — |
| DEC-0018 | Tenant identity only from authenticated principal; fail-closed API authorization | Accepted (historical) | — |
| DEC-0019 | Onboarding payments via narrow Razorpay adapter, webhook-verified | Accepted (historical) | — |
| DEC-0020 | Commercial pricing/commission values are proposals until approved | Proposed | Owner |
| DEC-0021 | Response to credentials in public Git history (rotate; optionally rewrite history) | Open — urgent | Owner |
| DEC-0022 | How V1-era core tables are reconciled with the current entity model (column drift) | Accepted (B) 2026-12-08 | Owner |

---

### DEC-0001 — Retain Java/Spring Boot backend and Vue 3 frontend
- **Date:** 2026-12-08 · **Status:** Proposed
- **Context:** ~800 backend and ~740 frontend tracked source files; 67 passing backend tests encode security invariants; no verified blocker in either framework.
- **Alternatives:** Node.js backend; React/Next.js frontend; rewrite.
- **Rationale:** Rewrites would discard tenant-isolation and onboarding work verified in historical Phases 1–2 and reset test evidence. No requirement is unattainable on the current stack.
- **Consequences:** Upgrades happen in place (Boot 3.4→supported line, Vue CLI→Vite later).

### DEC-0002 — Modular monolith as target architecture
- **Date:** 2026-12-08 · **Status:** Proposed
- **Context:** Single Spring Boot deployable, package-by-layer (`controller`, `service`, `repository`, `model`). One PostgreSQL schema.
- **Alternatives:** Microservices now; keep package-by-layer indefinitely.
- **Rationale:** Team size (one owner) and transaction-heavy ERP flows favour one deployable with enforced internal module boundaries. Extraction criteria are defined in [ARCHITECTURE.md](../02-architecture/ARCHITECTURE.md#evolution-and-extraction-criteria).
- **Consequences:** Module boundaries enforced by architecture tests (existing ArchUnit-style source tests; no new dependency until approved). Reorganization is incremental and per-module, never a big-bang move.

### DEC-0003 — Uncommitted Gradle wrapper change
- **Date:** 2026-12-08 · **Status:** Open
- **Context:** `backend/gradle/wrapper/gradle-wrapper.properties` has `networkTimeout=60000` (committed value 10000). Origin unknown; probably made to survive slow downloads.
- **Options:** (A) commit as a deliberate change; (B) discard. Agents must not do either without instruction.

### DEC-0004 — Stashes and `main-branch`
- **Date:** 2026-12-08 · **Status:** Open
- **Context:** 13 stashes (names include onboarding, payment gateway, multi-layout design) and branch `main-branch` with one unique commit (discount-engine fix, 2026-05-29). Some may predate equivalent committed work.
- **Recommendation:** Owner reviews `git stash show -p stash@{n}` and `git show 5277f86`; preserve anything valuable on named branches; never drop without explicit approval.

### DEC-0005 — Preserve historical phase IDs
- **Date:** 2026-12-08 · **Status:** Proposed
- **Decision:** Historical phases are referenced as **H-P0…H-P7** (from `production-readiness-analysis.md`) and slices as **H-P2-S1…S3**. New roadmap phases use two digits (**Phase 00…14**, tasks `P01-001`). Mapping: [PHASES.md](../07-planning/PHASES.md#historical-phase-mapping).
- **Rationale:** Avoids "Phase 1" ambiguity and keeps completion evidence intact.

### DEC-0006 — Documentation hierarchy
- **Date:** 2026-12-08 · **Status:** Proposed
- **Decision:** Canonical documents in `docs/01-product … 08-governance`; root `AGENTS.md`, `CLAUDE.md`, `README.md`. Historical reports in `docs/*.md` and `docs/screenshots/` remain unchanged at their original paths as evidence. Each information category has one canonical owner document (see [MEMORY.md](../05-engineering/MEMORY.md#canonical-sources)).

### DEC-0007 — V7 schema parity vs `update`-created databases
- **Date:** 2026-12-08 · **Status:** Open
- **Context:** F-DB-01 — 14 entity tables lack migrations. Dev databases likely already contain them via Hibernate `update`, possibly with different columns.
- **Options:** (A) plain `CREATE TABLE` — clean but fails on such databases; (B) guarded `CREATE TABLE IF NOT EXISTS` + parity test as authority, `update`-created dev databases treated as disposable; (C) per-environment repair scripts.
- **Recommendation:** B. No production database is known to exist.
- **2026-12-08:** P01-007.1 authorized without an explicit option; V7 was written with option B (the recommendation). Switching to A only removes the `IF NOT EXISTS` guards.

### DEC-0008 — Inventory movement ledger
- **Date:** 2026-12-08 · **Status:** Proposed (target Phase 04)
- **Context:** `ProductStock.quantity` is mutated by read-modify-write without locks (`ProductStockServiceImpl.adjustStock`); no movement history.
- **Decision proposal:** Immutable `stock_movements` (tenant, warehouse, product/variant, delta, reason, source document, idempotency key) with `product_stocks` as a projection updated by atomic conditional `UPDATE … WHERE quantity + :delta >= 0` (or row lock) in the same transaction.
- **Alternatives:** Pessimistic locks only (no audit trail); event-sourced stock (too heavy now).

### DEC-0009 — Minimum double-entry ledger before production POS
- **Date:** 2026-12-08 · **Status:** Proposed
- **Decision proposal:** Before POS is declared production-ready, a minimal posting layer exists: chart of accounts per tenant, balanced journal entries for sale, payment, refund and stock valuation, immutable once posted, reversal-only corrections. Full accounting (Phase 07) builds on it.

### DEC-0010 — Kafka
- **Date:** 2026-12-08 · **Status:** Proposed
- **Context:** Kafka + ZooKeeper (Confluent 7.6.0) carry verification email, import/export jobs and legacy payment queue. Historical Slice 3 added an outbox dispatcher.
- **Decision proposal:** Keep Kafka for now; every business event goes through `transactional_outbox`; legacy direct publishers (`PaymentQueuePublisher`) are retired. Evaluate KRaft mode (no ZooKeeper) or replacing Kafka with an outbox + DB-polling worker during Phase 01 dependency planning (P01-003). Decide on evidence, not fashion.

### DEC-0011 — Vue CLI → Vite
- **Date:** 2026-12-08 · **Status:** Proposed
- **Context:** Vue CLI is in maintenance mode; README incorrectly says Vite; TypeScript 4.5; Node 18 image.
- **Decision proposal:** Plan in P01-003, execute as its own slice after lint baseline (P01-005) and frontend smoke tests exist. Not the first task.

### DEC-0012 — Design system approach
- **Date:** 2026-12-08 · **Status:** Proposed
- **Decision proposal:** Keep Bootstrap 5 + bootstrap-vue-next; introduce semantic CSS custom properties (`--ees-*`) mapped onto existing `--primaryColor` etc.; replace hard-coded hex values gradually. No component-library swap. See [DESIGN_TOKENS.md](../03-design/DESIGN_TOKENS.md).

### DEC-0013 — Licensing
- **Date:** 2026-12-08 · **Status:** Open
- **Context:** README declares "All Rights Reserved" and shows a `LICENSE` file in the tree diagram, but no `LICENSE` file exists. Public visibility does not grant an open-source licence.
- **Options:** Add a proprietary `LICENSE` file matching README text; choose a source-available or open-source licence; keep README-only. Third-party dependency licences must be compatible with any commercial distribution (see [DEPENDENCY_POLICY.md](../05-engineering/DEPENDENCY_POLICY.md)).

### DEC-0014 — Marketplace identity boundary
- **Date:** 2026-12-08 · **Status:** Open (needed before Phase 10)
- **Question:** Is a marketplace seller a tenant (company) with a seller profile, or a separate principal type inside a platform tenant? Are customers global across storefronts or per tenant?
- **Recommendation:** Seller = existing tenant (company) with a `seller_account` linked to a platform marketplace; customers = platform-level identity with per-tenant customer records. Rationale in [ARCHITECTURE.md](../02-architecture/ARCHITECTURE.md#to-be-architecture).

### DEC-0015 — Browser token storage
- **Date:** 2026-12-08 · **Status:** Open (Phase 02)
- **Options:** keep bearer in `localStorage` + strict CSP; short-lived access token in memory + refresh token in `HttpOnly; Secure; SameSite=Strict` cookie (requires CSRF design); BFF pattern.
- **Recommendation:** in-memory access token + HttpOnly refresh cookie with rotation.

### DEC-0016 … DEC-0019 — Historical accepted decisions
- **DEC-0016:** PostgreSQL row locks/advisory locks and uniqueness decide workflow correctness; Redis is cache only (H-P2-S1 report).
- **DEC-0017:** State change and its event commit together in `transactional_outbox`; dispatcher claims with `FOR UPDATE SKIP LOCKED` (H-P2-S3).
- **DEC-0018:** Tenant identity comes from the DB-backed `AuthenticatedUser`; `/api/**` is fail-closed via `BusinessApiAuthorizationManager`; client company IDs are ignored or rejected on mismatch (H-P1).
- **DEC-0019:** Onboarding never reuses generic ERP payment strategies; provider access via `OnboardingPaymentProvider` adapter; completion only from verified signature/webhook (H-P2-S3).

### DEC-0021 — Credentials in public Git history
- **Date:** 2026-12-08 · **Status:** Open — urgent
- **Context:** SEC-F00 ([SECURITY.md](../04-security/SECURITY.md#open-findings)). Literal credentials (OpenAI key, SMTP password, Razorpay test secret/webhook secret, possibly JWT/DB/Redis/encryption secrets) exist in commits reachable from public `origin/main`.
- **Required regardless of option:** revoke and rotate every affected credential (owner-only; agents cannot and must not access provider accounts).
- **Options for history:** (A) leave history, rely on rotation (simplest; secrets are dead once rotated); (B) rewrite history with `git filter-repo` and force-push (destructive; invalidates all clones/forks; does not remove already-copied data); (C) A now, B later if a fork-free window exists.
- **Recommendation:** A immediately, then decide on B. Any rewrite is a destructive Git operation requiring explicit owner execution or authorization (GATE-AUTH-004).

### DEC-0020 — Commercial values are proposals
- **Date:** 2026-12-08 · **Status:** Proposed
- All prices, plan limits, commission rates and fees in [BUSINESS_MODEL.md](../01-product/BUSINESS_MODEL.md) are illustrative until the owner approves them.

### DEC-0022 — Reconciling V1-era core tables with the current entities
- **Date:** 2026-12-08 · **Status:** Accepted — option B (owner, 2026-12-08)
- **Context:** With V7 applied, `SchemaParityIntegrationTest` fails on `missing column [exchange_rate_mode] in table [companies]`. A full diff of the Flyway schema against Hibernate's model shows the V1 baseline predates an entity refactor: 145 columns in 15 existing tables (`sale`, `sale_product`, `sale_return*`, `purchase*`, `payments`, `payment_transaction_logs`, taxes, `smtp_settings`, `companies`, `customers`) exist only in entities (63 of them `NOT NULL`), and 53 columns exist only in migrations, 34 of them `NOT NULL` without default (e.g. `users.username`, `users.firstname`, `sale_product.sale_qty`, `sale_return.sale_id`). `products.search_vector` is `tsvector` in V2 but mapped as a string. Hibernate `validate` checks only missing columns and types, so even after adding columns, inserts into `users`, `sale`, `purchase` and returns would fail on the orphaned `NOT NULL` legacy columns.
- **Options:** (A) additive V8: add every entity-only column (nullable, or `NOT NULL` with a default only where the entity has one) and `DROP NOT NULL` on orphaned legacy columns; no data carried over; (B) as A plus explicit renames/backfills where the mapping is unambiguous (`sale_qty`→`quantity`, `purchase_qty`/`return_qty`→`quantity`, `sale_return.sale_id`→`original_sale_id`, `users` profile fields→`user_profiles`), each confirmed against entity/enum semantics; ambiguous tax/status columns go to (A) treatment; (C) since no production database exists, a new consolidated baseline for fresh installs, with V1–V6 histories treated as disposable (conflicts with AC6 and Flyway history; needs re-planning).
- **Recommendation:** B.
- **Implemented (V8, inside P01-007.1):** renames — `sale.discount/order_tax`→`order_discount/total_tax_amount`; `purchase.discount`→`order_discount`; `sale_return`/`purchase_return` `return_status`, `return_discount`, `return_tax`, `refund_amount_*` → `sale_status`/`purchase_status`, `order_discount`, `order_tax`, `total_amount_*`; `sale_return.sale_id`→`original_sale_id`; `purchase_return.shipment_status`→`shipping_status`; line `*_qty`→`quantity`; purchase/return line `product_discount/product_tax` (or `return_*`)→`discount/tax_amount`; `tax_settings` `tax_type/inclusive_type/calculation_type`→`tax_category/inclusion_type/application_order`; `product_taxes.tax_type`→`tax_category`; `payment_transaction_logs.timestamp`→`created_at`; `users` profile fields copied to `user_profiles`. Treated as ambiguous (legacy column kept, `NOT NULL` dropped, no copy): `sale_product.product_discount/product_tax` (unit vs line semantics unknown), `product_taxes.is_inclusive`, `payment_transaction_logs.success`, `sale.is_refund`, `users.username/firstname/lastname`. Entity `NOT NULL` is applied wherever no `NULL` rows remain (always on fresh installs). `sale.source` check widened to the current `SaleSource` values (legacy `APP` still allowed). Also dropped V5's stale `ck_onboarding_session_state`, which rejected `PAYMENT_COMPLETED`/`COMPLETED` next to V6's wider check.
