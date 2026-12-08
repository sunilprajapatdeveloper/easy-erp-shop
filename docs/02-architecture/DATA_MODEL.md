# Data Model

| Field | Value |
|---|---|
| Document status | AS-IS Verified from migrations V1–V6 and entity mappings; TO-BE Proposed |
| Last updated | 2026-12-08 |
| Baseline commit | `15755a8` |
| Migration location | `backend/src/main/resources/db/migration/` |

## 1. Migration inventory (Verified)

| Version | File | Purpose | Notes |
|---|---|---|---|
| V1 | `V1__baseline_schema.sql` (4,026 lines) | Baseline: 63 tables, 47 foreign keys, 91 indexes, 44 CHECK clauses | Created in H-P1 from existing schema; PG15-compatible |
| V2 | `V2__add_product_search_vector.sql` + `.sql.conf` | Product full-text search vector, `CREATE INDEX CONCURRENTLY` | `.conf` sets non-transactional execution |
| V3 | `V3__tenant_role_name_uniqueness.sql` | `uk_roles_company_name_ci` on `(company_id, lower(name))` | Fails on existing duplicates (intended) |
| V4 | `V4__durable_onboarding_sessions.sql` | `onboarding_sessions`, challenge FK, `companies.onboarding_lifecycle` | Partial unique index for active session |
| V5 | `V5__onboarding_entitlement_intents.sql` | `onboarding_entitlement_intents`, plan availability metadata | One active intent per session |
| V6 | `V6__onboarding_payment_lifecycle.sql` | `onboarding_payment_intents`, `provider_event_ledger`, `transactional_outbox` | Unique provider IDs/event IDs |

Verified 2026-12-08 (V-06): V1→V6 apply in 1.8 s to empty PostgreSQL 15. Testcontainers upgrade tests (V3→V4, V4→V5, V5→V6) pass (V-01).

## 2. Schema/entity parity (Finding F-DB-01, Critical)

Entities with explicit `@Table` names but **no table in any migration**:

| Table | Feature | Impact |
|---|---|---|
| `discounts`, `discount_products` | Discount engine | Discounts unusable on migrated DB |
| `promotions`, `promotion_categories`, `promotion_customer_groups`, `promotion_products`, `promotion_usages` | Promotion engine | Promotions unusable |
| `import_export_jobs`, `import_errors` | Import/export | Jobs fail |
| `ai_prompts`, `ai_tool_executions`, `ai_usage_logs`, `tenant_ai_settings` | AI gateway | Startup failure (first table Hibernate checks) |
| `user_profiles` | User profile | Unknown usage |

Migration-only join table `role_permissions` is mapped via `@JoinTable` on `Role` (not a gap). **Update 2026-12-08 (P01-007.1, uncommitted):** V7 creates these 14 tables; V8 reconciles column drift in 15 V1-era tables (DEC-0022). `SchemaParityIntegrationTest` now guards Flyway ⇄ JPA parity (table, column and type level; Hibernate `validate` does not check nullability or `CHECK` constraints).

## 3. Tenant ownership (Verified from migrations)

68 tables after V6.

| Category | Tables |
|---|---|
| Global reference / platform | `currencies`, `subscription_plans`, `subscription_plan_features`, `subscription_plan_regions`, `cache_provider_properties`, `permissions` (nullable `company_id`) |
| Tenant root | `companies` |
| Tenant-owned via parent FK (no own `company_id`) | `role_permissions`, `user_warehouses`, `pos_receipt_settings`, `sms_provider_config`, `verification_attempts`, `email_verifications`, `onboarding_entitlement_intents` |
| Platform infrastructure | `provider_event_ledger`, `transactional_outbox` |
| Tenant-owned with **nullable** `company_id` | `adjustments`, `transfer`, `exchange_rates` (may be global by design: `ExchangeRateLevel`), `onboarding_sessions` (company attached later — by design) |
| Tenant-owned with `company_id NOT NULL` | all remaining tables |

**Finding:** `adjustments.company_id` and `transfer.company_id` are nullable although they are tenant documents. Service code sets them (H-P1), but the database does not enforce it. Proposed: backfill check + `NOT NULL` in a Phase 04 migration.

## 4. Concurrency control (Verified)

- Columns named `version` exist on 16 tables, including `product_stocks`, `products`, `product_prices`, `users`, onboarding tables.
- `@Version` is mapped on 14 entities (`BaseEntity`, `CompanyCurrency`, `CompanySubscription`, `EmailVerification`, `ExchangeRate`, `Media`, onboarding entities, `ProductBatch`, `ProductSerial`, `SubscriptionPlan`, `User`, `WarehouseCurrency`).
- **Finding:** `ProductStock` entity has **no `@Version`** although the table has a `version` column, and stock updates are read-modify-write (`ProductStockServiceImpl.adjustStock`, `StockValidationServiceImpl`) → lost updates/oversell possible. No pessimistic lock on stock. Pessimistic locks exist only in onboarding repositories; advisory lock in `OnboardingSessionRepository`.

## 5. Types and precision (Verified)

- No `double precision`/`real` columns in V1–V6. Monetary fields on `Sale`, `Payment` are `BigDecimal`.
- Quantities are `Integer` (`ProductStock.quantity`, `reservedQuantity`, `inTransitQuantity`, `committedQuantity`) — no fractional units.
- Onboarding amounts use scale 4, `HALF_EVEN` (H-P2-S2).

## 6. Deletion, audit and retention (Verified / Proposed)

| Aspect | Current | Proposed |
|---|---|---|
| Soft delete | `is_deleted`/`deleted_at` on 7 tables (`companies`, `company_subscriptions`, `media`, `online_ordering_settings`, `products`, `subscription_plans`, `warehouses`) | Master data: soft delete. Posted financial/stock documents: never deleted; cancel/reverse only |
| Audit fields | `created_at/by`, `updated_at/by` on most tables (mix of `BaseEntity` and duplicated fields) | Standardize on `BaseEntity`; DB defaults for `created_at` |
| Audit log | none (`AuditLogger` empty) | Append-only `audit_events` table (Phase 02) |
| Retention | none defined | See [PRIVACY_OPERATIONS.md](../04-security/PRIVACY_OPERATIONS.md#retention-schedule) |
| Financial immutability | Generic `Payment` update/delete endpoints exist (`PaymentController` PUT/DELETE) | Reversal-only from Phase 07-core |

## 7. Polymorphic references

`payments.reference_type` + `reference_id` (`PaymentSourceType`) point to sales, purchases, returns or subscriptions without a foreign key. H-P2-S3 analysis notes V1's reference-type CHECK predates the Java `SUBSCRIPTION` value. Proposed: allocation table with typed nullable FKs or per-type allocation tables (Phase 07).

## 8. Core ER diagram (AS-IS, simplified)

```mermaid
erDiagram
  companies ||--o{ users : ""
  companies ||--o{ roles : ""
  roles ||--o{ role_permissions : ""
  permissions ||--o{ role_permissions : ""
  users ||--o{ user_warehouses : ""
  warehouses ||--o{ user_warehouses : ""
  companies ||--o{ warehouses : ""
  companies ||--o{ products : ""
  products ||--o{ product_prices : ""
  products ||--o{ product_taxes : ""
  products ||--o{ product_stocks : ""
  warehouses ||--o{ product_stocks : ""
  products ||--o{ product_batches : ""
  products ||--o{ product_serials : ""
  sale ||--o{ sale_product : ""
  customers ||--o{ sale : ""
  warehouses ||--o{ sale : ""
  purchase ||--o{ purchase_product : ""
  supplier ||--o{ purchase : ""
  sale ||--o{ sale_return : ""
  purchase ||--o{ purchase_return : ""
  transfer ||--o{ transfer_product : ""
  adjustments ||--o{ adjustment_products : ""
  companies ||--o{ company_subscriptions : ""
  subscription_plans ||--o{ company_subscriptions : ""
  onboarding_sessions ||--o{ onboarding_entitlement_intents : ""
  onboarding_entitlement_intents ||--o{ onboarding_payment_intents : ""
```

## 9. TO-BE additions (Proposed, by phase)

| Phase | Tables | Key constraints |
|---|---|---|
| 01 | 14 parity tables (V7) | `company_id NOT NULL` + leading index where tenant-owned |
| 02 | `refresh_tokens` / `user_sessions`, `audit_events`, `login_attempts` | Token hash unique; append-only audit |
| 03 | tenant bootstrap saga state, subscription periods/invoices | One bootstrap per session |
| 04 | `stock_movements`, `stock_reservations`, `product_variants`, `goods_receipts` (shared with 06) | `UNIQUE(company_id, idempotency_key)`; CHECK non-zero delta; balance CHECK `quantity >= 0` (policy) |
| 05 | `sales_checkouts` (idempotency), `pos_shifts`, document number sequences | `UNIQUE(company_id, idempotency_key)`; `UNIQUE(company_id, series, number)` |
| 07 | `accounts`, `journal_entries`, `journal_lines`, `payment_allocations`, `credit_notes`, `tax_invoices` | Balanced-entry check via deferred constraint trigger or service+test; no UPDATE/DELETE on posted rows (trigger) |
| 10 | `seller_accounts`, `marketplace_listings`, `marketplace_orders`, `seller_settlements` | Per-seller tenant FK |

## 10. Migration and rollback strategy

- Additive, versioned, never edit applied files (GATE-TASK-005).
- Expand → migrate data → contract across separate releases for renames/drops.
- Flyway Community has no undo: rollback = forward fix; pre-migration backup required in every environment that matters.
- `baseline-on-migrate=true`, `baseline-version=1` in production template allows adopting legacy databases; with F-DB-01 any such database must be validated by the parity test first.
- Every migration task tests fresh install and upgrade with representative data on PostgreSQL 15 (Testcontainers pattern from `OnboardingMigrationIntegrationTest`).
