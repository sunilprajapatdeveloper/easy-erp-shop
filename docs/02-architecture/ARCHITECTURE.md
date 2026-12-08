# Architecture

| Field | Value |
|---|---|
| Document status | AS-IS: Verified (Phase 00) · TO-BE: Proposed (DEC-0002) |
| Last updated | 2026-12-08 |
| Baseline commit | `15755a8` |
| Related | [SYSTEM_CONTEXT.md](SYSTEM_CONTEXT.md) · [DOMAIN_MODEL.md](DOMAIN_MODEL.md) · [DATA_MODEL.md](DATA_MODEL.md) · [BACKEND_SCHEMA.md](BACKEND_SCHEMA.md) · [DEPLOYMENT_ARCHITECTURE.md](DEPLOYMENT_ARCHITECTURE.md) |

## AS-IS architecture

### Shape

A **single Spring Boot 3.4.3 deployable** (`backend/`, Gradle project `nextpos`, base package `nextpos.app.nextpos`) serving a **Vue 3 SPA** (`frontend/`, Vue CLI 5) through nginx. One PostgreSQL database, Redis for caching, Kafka for asynchronous jobs. The README describes it as "microservice-ready"; in practice it is a **package-by-layer monolith** without enforced module boundaries.

```mermaid
flowchart TB
  subgraph Browser
    SPA[Vue 3 SPA<br/>Pinia stores → services → Axios<br/>JWT in localStorage]
  end
  subgraph Edge
    NGINX[nginx:alpine<br/>static files + /api/ proxy]
  end
  subgraph App[Spring Boot monolith :9090]
    SEC[Security chain<br/>JwtFilter → BusinessApiAuthorizationManager]
    CTRL[55 REST controllers]
    SVC[Services / *ServiceImpl]
    REPO[Spring Data JPA repositories]
    OUTBOX[TransactionalOutboxDispatcher]
    KCON[Kafka consumers:<br/>verification email, import, export, payment]
    WS[STOMP /ws-scanner]
  end
  PG[(PostgreSQL 15<br/>Flyway V1–V6)]
  REDIS[(Redis 7<br/>cache)]
  KAFKA[(Kafka 7.6 + ZooKeeper)]
  EXT[External: Razorpay · SMTP · S3/Azure/GCS · OpenAI/Claude/DeepSeek/Ollama]
  SPA --> NGINX --> SEC --> CTRL --> SVC --> REPO --> PG
  SVC --> REDIS
  SVC --> KAFKA
  OUTBOX --> PG
  OUTBOX --> KAFKA
  KAFKA --> KCON --> SVC
  SPA <-.-> WS
  SVC --> EXT
```

### Backend layering (verified)

| Layer | Package | Notes |
|---|---|---|
| Web | `controller/*` (by feature sub-package), `importexport/controller`, `ai/controller` | 55 `@RestController`s, 311 handler methods; 10 empty controller files |
| Security | `security/*`, `config/SecurityConfig` | Principal `AuthenticatedUser`, `UserContext`, `WarehouseAccessService`, `BusinessPermissionRules`, onboarding token, webhook rate limiter, scanner interceptor |
| Application/domain | `service/interf` + `service/impl` (+ `strategy`, `webhook`, `queue`, `payment`, `helper`) | Business logic and transactions; anemic entities |
| Persistence | `repository`, `model/entity` | 75 repositories, 90 entities; mix of `BaseEntity` and duplicated audit fields |
| Messaging | `messaging/kafka`, `importexport/producer|consumer`, `service/queue` | Direct publishers + one outbox dispatcher |
| Cross-cutting | `config`, `exception`, `logging`, `metrics`, `health`, `pagination`, `scheduler`, `runner` | `GlobalExceptionHandler`, `AiExceptionHandler` |
| Isolated features | `ai/*`, `importexport/*` | Own sub-packages (closest thing to modules today) |

### Request flow (verified for authenticated API)

`JwtFilter` validates the bearer token and loads the user → `AuthenticatedUser` (company, permissions, warehouses) → `BusinessApiAuthorizationManager` maps path+method to a permission (`BusinessPermissionRules`, fail-closed) → controller → service derives tenant from `UserContext` (never from the request) → tenant-qualified repository methods → PostgreSQL. Warehouse-scoped operations call `WarehouseAccessService`.

### Frontend architecture (verified)

`pages/*` (route views) → `components/*` → Pinia `stores/*` (47) → `services/*` (47, one per backend resource) → `services/api.ts` Axios instance (hard-coded `http://localhost:9091/api/v1`, attaches token and `X-Company-Id`). Router (`router/index.ts`) holds permission metadata used as UX guards. Eager imports → single 2.85 MiB entrypoint.

### Asynchronous messaging (verified)

| Topic / mechanism | Producer | Consumer | Reliability |
|---|---|---|---|
| `${kafka.topics.verification-email}` | `VerificationQueuePublisher` | email listener | Direct publish (no outbox) |
| `import-job`, `export-job` | `ImportJobProducer`, `ExportJobProducer` | import/export consumers | Direct; tables unmigrated (GAP-0001) |
| `payment-processing-topic` | `PaymentQueuePublisher` (legacy, logs full request) | payment listener without tenant context | Unsafe legacy path (H-P2-S3 analysis) |
| `transactional_outbox` | onboarding payment transitions | `TransactionalOutboxDispatcher` (`FOR UPDATE SKIP LOCKED`, retry) | At-least-once; DEC-0017 |

### Key AS-IS weaknesses

1. Schema/entity drift (F-DB-01) — production mode cannot start.
2. No inventory or accounting ledger; stock mutated in place.
3. Package-by-layer with cross-feature service calls; no boundary tests besides tenant repository rules.
4. Mixed messaging reliability (direct publish vs outbox).
5. Configuration hard-coded in code (CORS, API URL).

## TO-BE architecture

### Principles

1. **Modular monolith** (DEC-0002): one deployable, one database, explicit modules with owned tables and public service interfaces.
2. **Server authority**: prices, taxes, totals, rates, payment status decided on the server.
3. **Ledgers as truth**: stock movements and journal entries are immutable; balances are projections.
4. **Transactional integrity, eventual integration**: state change + outbox in one DB transaction; consumers idempotent.
5. **Tenant-first data access**: every tenant table keyed and indexed by `company_id`; enforced by tests.
6. **Boring infrastructure**: PostgreSQL first; Redis optional cache; Kafka kept only where it earns its cost (DEC-0010).

### Target modules

```mermaid
flowchart LR
  IAM[identity-access] --> TEN[tenancy-subscription]
  CAT[catalog] --> INV[inventory]
  INV --> SALES[sales-pos]
  CAT --> SALES
  PAY[payments] --> SALES
  SALES --> ACC[accounting]
  PROC[procurement] --> INV
  PROC --> ACC
  PAY --> ACC
  CRM[customers] --> SALES
  STORE[storefront] --> SALES
  MKT[marketplace] --> STORE
  RPT[reporting] -.reads.-> ACC
  RPT -.reads.-> INV
  PLAT[platform: media, notification, import-export, ai]
```

Arrows = allowed dependency direction (caller → callee API). Reporting reads projections only. Platform services are leaf modules used by others.

### Integration patterns

| Concern | Pattern |
|---|---|
| Intra-module | Direct method calls inside one transaction |
| Cross-module, same transaction needed (checkout) | Orchestrating application service in the owning module calls other modules' public interfaces; single DB transaction |
| Cross-module, eventual | Domain event → `transactional_outbox` → in-process or Kafka consumer; idempotent handler keyed by event ID |
| External providers | Adapter interface per provider (pattern: `OnboardingPaymentProvider`); stateful intent + webhook ledger + reconciliation |
| Retries / DLQ | Outbox retry with backoff; poison events parked in a dead-letter status row with alert |
| API | `/api/v1`, RFC 9457 errors, cursor or page pagination, `Idempotency-Key` on POST commands |
| Caching | Redis/Caffeine owned by the module that owns the data; keys include `company_id`; invalidation on write; never used for correctness (DEC-0016) |

### Marketplace and storefront boundary (proposal for DEC-0014)

- A **seller is a tenant** (`companies`) with a `seller_account` linked to a platform-owned marketplace. Seller stock, catalog and finance stay tenant-isolated.
- **Marketplace listings** reference seller products; marketplace orders split into per-seller sales posted in each seller tenant plus platform commission entries in the platform's own tenant.
- **Shoppers** have a platform-level identity; each merchant tenant keeps its own `customers` record (privacy and data ownership per tenant).

### Evolution and extraction criteria

A module is extracted into a separate service only when at least one is demonstrated with metrics: independent scaling need that cannot be met by horizontal app instances; a different availability/security zone (e.g. payments PCI scope); separate team ownership with conflicting release cadence; or a technology requirement the monolith cannot host. Until then: horizontal scaling of the stateless app, read replicas, and partitioning of large tables.

### Migration path (no big-bang)

1. P01-004: document module map; architecture tests forbid *new* violations.
2. New code (ledgers, checkout) is written in module packages (`nextpos.app.nextpos.inventory…`).
3. Existing features move when they are substantially changed by their roadmap phase.

## Constraints and trade-offs

| Decision | Trade-off |
|---|---|
| Monolith | Simpler ops and transactions vs. coarser scaling |
| Single DB schema with `company_id` | Cheap multi-tenancy vs. noisy-neighbour risk; row-level security considered later |
| Kafka retained | Existing investment vs. operational weight (ZooKeeper) |
| Vue CLI retained short-term | Stability vs. tooling age (DEC-0011) |
