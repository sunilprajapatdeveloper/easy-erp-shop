# System Context

| Field | Value |
|---|---|
| Document status | AS-IS Verified from code/config; TO-BE Proposed |
| Last updated | 2026-12-08 |
| Baseline commit | `15755a8` |

## 1. Actors

| Actor | Interface | Trust |
|---|---|---|
| Prospective tenant (unauthenticated) | `/setup` wizard → `/api/v1/onboarding/**`, `/api/v1/verifications/**`, `POST /api/v1/companies` (signed context) | Untrusted |
| Tenant users (owner, manager, cashier, …) | ERP/POS SPA → `/api/**` with JWT | Authenticated, permission-scoped |
| Mobile scanner device | `MobileScannerPage.vue`, STOMP `/ws-scanner` | Authenticated at STOMP CONNECT |
| Platform operator | Same SPA, tenant `SYSTEM_SETTING` (no separate role) | Gap (REQ-ORG-004) |
| Shopper (future) | Storefront (mock today) | Untrusted |
| Payment provider (Razorpay) | Webhook `POST /api/v1/webhooks/razorpay` | Untrusted until HMAC verified |

## 2. External systems

| System | Purpose | Code | Status |
|---|---|---|---|
| Razorpay | Onboarding payments, order creation, webhooks | `RazorpayServiceImpl`, onboarding provider adapter, `RazorpaySignatureValidator` | Disabled by default; sandbox not exercised |
| SMTP server | Verification and system email | `MailService`, `SMTPSettingsServiceImpl` | Configurable per tenant |
| AWS S3 / Azure Blob / GCS / local disk | Media storage | `storage` services | Partial (11 unsupported ops) |
| OpenAI / Anthropic Claude / DeepSeek / Ollama | AI gateway | `ai/provider/*` | Blocked (tables), partial |
| External exchange-rate provider | Rate sync | `ExchangeRateSyncService`, `ExternalExchangeRateProvider` enum | Scheduled 02:00 daily |
| Google Fonts | Inter font for UI | `assets/css/style.scss` `@import url(...)` | Third-party request from browsers (privacy/CSP consideration) |

## 3. Context diagram

```mermaid
flowchart LR
  U[Tenant users] -->|HTTPS SPA + JWT| SYS[EasyErpShop]
  P[Prospective tenant] -->|Onboarding API| SYS
  M[Scanner device] -->|STOMP + JWT| SYS
  S[Shopper - future] -.-> SYS
  SYS -->|orders, refunds| RZP[Razorpay]
  RZP -->|signed webhooks| SYS
  SYS -->|SMTP| MAIL[Mail server]
  SYS -->|objects| OBJ[Object storage]
  SYS -->|prompts| AI[AI providers - optional]
  SYS -->|rates| FX[FX provider]
```

## 4. Container diagram

```mermaid
flowchart TB
  subgraph docker-compose network easy-erp-network
    FE[frontend: nginx + SPA :80]
    BE[backend: Spring Boot :9090]
    PG[(postgres:15-alpine)]
    RD[(redis:7-alpine)]
    ZK[zookeeper 7.6.0]
    KF[kafka 7.6.0]
    OL[ollama:latest - optional but always started]
  end
  FE -->|/api/ proxy| BE
  BE --> PG
  BE --> RD
  BE --> KF --> ZK
  BE --> OL
```

## 5. Trust boundaries

| Boundary | Control today | Gap |
|---|---|---|
| Internet → nginx | none configured (no TLS in repo) | TLS termination, headers, rate limits |
| nginx → backend | trusted network | `X-Forwarded-For` trusted without proxy policy (H-P2 analysis) |
| Unauthenticated → onboarding APIs | Signed onboarding context, OTP hashing, advisory locks, rate limits on verification | Login endpoint unthrottled |
| Authenticated user → tenant data | Principal-derived tenant, fail-closed permissions, warehouse access | Audit log missing |
| Backend → providers | Adapter + secrets from config | Secret manager not used |
| Provider → webhook | HMAC-SHA256 constant-time, event ledger, rate limiter (node-local) | Distributed rate limit |
| Kafka consumers | Internal; job IDs re-verified against persisted company | Legacy payment listener has no tenant context |

## 6. System responsibilities

EasyErpShop is the system of record for tenants, catalog, stock, sales, purchases, customers/suppliers and (future) ledgers. It is **not** the system of record for card data (never stored; provider-hosted checkout), email delivery state, or provider settlement — those are reconciled from providers.
