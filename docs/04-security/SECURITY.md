# Security

| Field | Value |
|---|---|
| Document status | Canonical security posture and findings register |
| Last updated | 2026-12-08 |
| Baseline commit | `15755a8` |
| Historical evidence preserved | `docs/phase-1-security-audit.md`, `docs/phase-2-*` reports |

No compliance certification (ISO 27001, SOC 2, PCI DSS, GDPR, DPDP) is claimed.

## 1. Threat model (summary)

| Asset | Threats | Primary controls |
|---|---|---|
| Tenant business data | Cross-tenant access (IDOR/BOLA), privilege escalation, data exfiltration | Principal-derived tenant, tenant-qualified repositories, fail-closed RBAC, warehouse checks |
| Credentials & tokens | Brute force, token theft (XSS), replay, leaked secrets | BCrypt, short-lived JWT, signed onboarding context; **gaps:** throttling, revocation, storage, leaked history |
| Money flows | Client-forged totals/status, webhook forgery/replay, double charge | Onboarding: server amounts, HMAC webhook, event ledger, idempotency; **gap:** generic ERP payments |
| Stock | Race conditions, unauthorized adjustments | Permissions; **gap:** concurrency, ledger |
| Platform | Abuse of public endpoints, SSRF via AI/storage URLs, DoS | Allowlist, webhook limiter; **gaps:** login limiter, edge rate limits |
| Personal data | Exposure in logs, over-collection | Onboarding log-redaction tests; **gap:** project-wide |

Attackers considered: anonymous internet user; authenticated user of tenant A targeting tenant B; low-privilege employee; compromised browser (XSS); malicious webhook sender; insider with repository access.

## 2. Existing controls (verified at `15755a8`)

| Control | Where | Evidence |
|---|---|---|
| Stateless JWT auth (HS256) | `security/jwt/JwtUtils`, `JwtFilter` | Code |
| DB-backed principal with company, permissions, warehouses | `security/principal/AuthenticatedUser`, `UserDetailsServiceImpl` | `UserDetailsServiceImplTest`, `UserContextTest` |
| Fail-closed `/api/**` authorization | `BusinessApiAuthorizationManager`, `BusinessPermissionRules`; `anyRequest().denyAll()` | `BusinessPermissionRulesTest` |
| Tenant-qualified data access | repositories; architecture rule | `TenantRepositoryArchitectureTest`, `*SecurityTest`, `MediaTenantIsolationIntegrationTest` |
| Warehouse access | `WarehouseAccessService` | `WarehouseAccessServiceTest` |
| Frontend/backend permission consistency | router metadata vs `PermissionType` | `FrontendPermissionMappingTest` |
| Scanner WebSocket auth | `ScannerWebSocketSecurityInterceptor` | test |
| Onboarding: OTP BCrypt hashing, attempt limits, locks, signed rotating context | onboarding services, `OnboardingTokenService` | onboarding tests (Testcontainers) |
| No OTP/secret logging (onboarding) | — | `OnboardingSecretLoggingArchitectureTest` |
| Razorpay webhook: dedicated secret, hex HMAC-SHA256, constant-time, event ledger, rate limit | `RazorpaySignatureValidator`, `WebhookRateLimiter`, `provider_event_ledger` | `RazorpaySignatureValidatorTest`, `OnboardingPaymentEventProcessorTest` |
| Razorpay disabled by default; placeholder secrets fail startup when enabled | config | H-P2-S3 report |
| Password hashing | `BCryptPasswordEncoder` | `SecurityConfig` |
| Containers run backend as non-root | `backend/Dockerfile` | Code |
| SQL injection | Spring Data derived queries / parameter binding; no string-built SQL found in a sample review | Partial review only |

## Open findings

| ID | Finding | Severity | Evidence | Remediation | Phase |
|---|---|---|---|---|---|
| SEC-F00 | Literal credentials in public Git history (OpenAI key, SMTP password, Razorpay test secret + webhook secret; other `.env` secrets possibly real) | **Critical** | CURRENT_STATE §8; commits `0526110`…`ddb1786`, `5f95d1a` | Rotate/revoke all; secret scanning in CI; DEC-0021 on history | Immediate (owner) + P01-010 |
| SEC-F01 | No brute-force protection on `/api/v1/users/login` | High | No limiter in path | Per-account + per-IP throttling, progressive delay, lockout with notification | 02 |
| SEC-F02 | JWT cannot be revoked; no refresh rotation; subject-only claims; logout/role change ineffective until expiry | High | `JwtUtils` | Token version on user + short access TTL + rotating refresh tokens (DEC-0015) | 02 |
| SEC-F03 | Bearer token and user/tenant data in `localStorage` (XSS exposure) | High | historical analysis; frontend stores | DEC-0015 + CSP | 02 |
| SEC-F04 | No security headers / CSP (backend or nginx) | High | `SecurityConfig`, `nginx.conf` | CSP, `X-Content-Type-Options`, `Referrer-Policy`, `frame-ancestors`, HSTS at TLS edge | 02 |
| SEC-F05 | Generic ERP payment strategies simulate success; client-supplied amounts/status/exchange rate; mutable/deletable payments | High | H-P2-S3 analysis; `PaymentController` PUT/DELETE | Disable simulated strategies outside tests; server-owned payment lifecycle | 05/07 |
| SEC-F06 | No security audit log | High (for release) | `AuditLogger` empty | Append-only audit events | 02 |
| SEC-F07 | `management.endpoint.health.show-details=always` in base example config | Medium | `application.properties.example` | `when-authorized` | P01-002 |
| SEC-F08 | Swagger UI / OpenAPI public in all profiles | Medium | `SecurityConfig` permitAll | Disable or protect in production | 02 |
| SEC-F09 | CORS origins hard-coded incl. `https://*.ngrok-free.app/dev` with credentials allowed | Medium | `SecurityConfig.corsConfigurationSource` | Config-driven exact origins | P01-002 |
| SEC-F10 | Ollama exposed on host `11434`, `latest` tag, always started | Medium | compose template | Opt-in profile, internal network only, pinned tag | P01-002 |
| SEC-F11 | Platform administration shares tenant `SYSTEM_SETTING` permission (e.g. global subscription plans, verification admin) | Medium | `BusinessPermissionRules` | Separate platform role/realm | 02 |
| SEC-F12 | No password reset / change-password flow; generated owner password sent by email (historical analysis) | Medium | No endpoints | Reset via verified email token; force change on first login | 02 |
| SEC-F13 | Legacy `PaymentQueuePublisher` logs full payment request; listener runs without tenant context | Medium | H-P2-S3 analysis | Retire; outbox only | 07 |
| SEC-F14 | Node-local webhook rate limiter; STOMP simple broker | Low (single node) | `WebhookRateLimiter` | Edge rate limiting when scaled out | 14 |
| SEC-F15 | Dependency & container vulnerability status unknown (no scanning) | Medium | none | P01-010.2 | 01 |
| SEC-F16 | Outdated runtimes: Node 18 (EOL) build image; Spring Boot 3.4.x line support status to confirm | Medium | Dockerfiles, build | P01-003 | 01 |
| SEC-F17 | `X-Forwarded-For` trusted without proxy policy for rate limiting/audit | Low | historical analysis | `server.forward-headers-strategy` + trusted proxy list | 02 |
| SEC-F18 | Third-party font request (Google Fonts) from every client | Low | `style.scss` | Self-host Inter | 12 |

Historical H-P1 accepted debt still applicable: missing refund and generic export permissions (closest existing permission used).

## 3. Authentication

- Login: `POST /api/v1/users/login` → JWT (HS256, `jwt.secret`, `jwt.expirationMs`). Secret strength must be ≥ 256 bits; enforce at startup (P01-002.3).
- Registration only through onboarding (signed context).
- Email/OTP verification: hashed OTP, attempts, expiry, resend cooldown, row locks (H-P2-S1).
- Not implemented: MFA, password policy enforcement (verify), account recovery, session listing.

## 4. Authorization

Server-side and authoritative; frontend checks are UX only. Model: `Subject + Action + Resource + Tenant + Context` — details and matrix in [RBAC_ABAC.md](RBAC_ABAC.md).

## 5. Secure coding rules (binding via [RULES.md](../05-engineering/RULES.md))

1. Tenant ID only from `UserContext`/principal; never from request bodies, headers or paths without comparison.
2. New tenant repositories must use company-qualified methods; generic `findById` banned for tenant entities (architecture test).
3. Every new endpoint gets a `BusinessPermissionRules` entry; tests fail otherwise.
4. Server computes prices, taxes, totals, exchange rates and payment status.
5. Validate input at controller boundary (`@Valid`), business rules in services.
6. No secrets, OTPs, tokens, signatures, full payloads, card data or unnecessary personal data in logs.
7. Uploads: validate content type with Tika (present), size limits, tenant-scoped storage keys, no path traversal.
8. Outbound URLs (AI, storage, exchange rates) from configuration allowlists only (SSRF).
9. Webhooks: verify signature on raw body before parsing; replay-protect by provider event ID.
10. Cache keys include `company_id`.

## 6. Secrets management

- Today: environment variables and ignored local property files; examples use placeholders.
- Required: secret manager or protected environment for staging/production; rotation runbook; startup validation; CI secret scanning; **rotation of all SEC-F00 credentials**.

## 7. Dependency and supply-chain security

See [DEPENDENCY_POLICY.md](../05-engineering/DEPENDENCY_POLICY.md). Use lockfiles (`package-lock.json` present; Gradle dependency locking not enabled), official registries only, SBOM per release, vulnerability scanning in CI.

## 8. Release security gates

- GATE-SEC-001…004 in [IMPLEMENTATION_GATES.md](../08-governance/IMPLEMENTATION_GATES.md).
- Zero open Critical/High findings in the released scope; SEC-F00 closed (rotation confirmed) before any pilot.
- Pen-test or structured security review before M2.

## 9. Incident response (summary)

Owner is incident lead. Steps: contain (revoke tokens/keys, disable feature), assess scope from logs, notify as legally required (see PRIVACY_OPERATIONS), eradicate, recover from backup if needed, post-incident review recorded in DECISION_LOG.
