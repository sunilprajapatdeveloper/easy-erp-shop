# Technical Requirements Document

| Field | Value |
|---|---|
| Document status | Proposed targets; current values Verified where stated |
| Last updated | 2026-12-08 |
| Baseline commit | `15755a8` |

## 1. Performance (proposed targets, measured in Phase 14 load tests)

| ID | Requirement | Target | Current |
|---|---|---|---|
| NFR-PERF-001 | POS checkout API (excl. gateway) | p95 < 300 ms, p99 < 800 ms at 20 concurrent terminals per tenant | Not measured |
| NFR-PERF-003 | Product search (barcode/SKU/name) | p95 < 150 ms on 100k products/tenant | `V2` adds a search vector; not measured |
| NFR-PERF-004 | List APIs | Paginated; max page size 100; no unbounded `findAll` | Mixed |
| NFR-PERF-002 | SPA initial load | ERP shell < 500 KiB gzip JS; POS route lazy-loaded | 2.85 MiB entrypoint (V-02) |
| NFR-PERF-005 | Report queries | < 5 s for 1 year of data per tenant, else async export | Reports not implemented |

## 2. Scalability

- Stateless backend (JWT, no HTTP session) → horizontal scaling behind a load balancer. Exceptions to resolve before scaling out: node-local `WebhookRateLimiter`; STOMP simple broker (in-memory) for scanner topics needs sticky sessions or a broker relay; `@Scheduled` jobs must be single-runner (outbox uses `SKIP LOCKED` — safe; `ExchangeRateScheduler` and `VerificationCleanupScheduler` are not guarded → add DB lock/ShedLock-style guard).
- Database: single PostgreSQL primary; read replica for reports later; tenant-leading indexes.

## 3. Availability & recovery (proposed)

| Item | Pilot (M2) | Production (M3) |
|---|---|---|
| Availability | 99.5 % | 99.9 % |
| RPO | 15 min (WAL archiving) | 5 min |
| RTO | 4 h | 1 h |

Requires owner approval and is costed in [DEPLOYMENT_ARCHITECTURE.md](DEPLOYMENT_ARCHITECTURE.md).

## 4. API conventions

| Topic | Rule |
|---|---|
| Base path | `/api/v1/<resource-plural-kebab>`; non-versioned families (`/api/permissions`, `/api/dashboard`, `/api/tax-settings`, `/api/settings/shipping-provider`, `/api/ai`) move under `/api/v1` with temporary aliases |
| Methods | GET read, POST create/command, PUT replace, PATCH partial, DELETE soft/hard per data policy. Commands that aren't CRUD are `POST /resource/{id}/actions/<verb>` (pattern already used by onboarding: `/verification/validate`) |
| Idempotency | `Idempotency-Key` header required on money/stock commands; same key + same body → original response; same key + different body → 409 `IDEMPOTENCY_CONFLICT` (pattern from H-P2-S2) |
| Concurrency | Optimistic version in request (`expectedVersion`) for state machines; 409 on mismatch |
| Errors | RFC 9457 `application/problem+json`: `type`, `title`, `status`, `detail`, `code` (stable), `fieldErrors[]`, `correlationId`, `retryable` |
| Pagination | `page`, `size` (≤100), `sort`; response `{items, page, size, totalItems}`; cursor pagination for large logs |
| Filtering | Explicit query params; no client-supplied raw SQL/JPQL fragments |
| Money | Decimal strings or numbers with currency code; scale 2 for display, 4 for storage where already used; `HALF_EVEN` unless tax rule says otherwise |
| Time | ISO-8601 with offset; stored as `timestamptz` (verify per column in P01-007) |
| Tenant | Never accepted from client as authority; `X-Company-Id` header deprecated |
| Documentation | OpenAPI via springdoc (runtime document not verified — V-06 blocked startup) |

## 5. Security requirements (summary)

See [SECURITY.md](../04-security/SECURITY.md). Mandatory: fail-closed authorization, tenant-qualified data access, warehouse checks, secrets from environment, no sensitive logging, verified webhooks, password hashing with BCrypt (in place), throttled authentication (missing), token revocation (missing).

## 6. Data integrity requirements

- Monetary amounts `BigDecimal`/`NUMERIC` — never floating point (V1 contains no `double precision`/`real` columns: verified).
- Quantities: currently `Integer`; decision needed for fractional UoM (PRD §9).
- Ledgers immutable; corrections by reversal.
- All multi-step money/stock operations in one DB transaction, or a persisted saga with compensation when an external provider is involved.

## 7. Maintainability

- Frontend lint 0 errors (currently 44), type check in CI.
- Backend: compile without new warnings; Gradle 9 compatibility.
- No empty placeholder classes on `main` (42 today) — delete or implement.
- Every module has tests for its invariants.

## 8. Interoperability

- Import/export: CSV, XLSX (Apache POI), PDF (PDFBox) supported in code.
- Accounting export (Tally/other) — future integration, Phase 13.
- Webhooks out (future): signed, retried via outbox.

## 9. Operational requirements

- Health: liveness `/actuator/health/liveness`, readiness `/actuator/health/readiness`; details only to authenticated operators.
- Structured logs with `correlationId`, `companyId` (ID only), no PII.
- Metrics: Micrometer/actuator (dependency present); tracing OpenTelemetry API+SDK declared — exporter not configured (unverified).
- Configuration validated at startup; missing secrets fail fast.
- Zero-downtime-compatible migrations (expand/contract).

## 10. Browser/device support (proposed)

ERP: last 2 versions of Chrome, Edge, Firefox, Safari; ≥1280 px primary, usable at 1024 px. POS: Chrome/Edge on Windows/Android tablets, ≥1024×768 touch. Storefront: mobile-first ≥360 px. `.browserslistrc` exists in frontend; align with this list in P01-005.
