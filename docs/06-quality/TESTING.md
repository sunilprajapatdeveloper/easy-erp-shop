# Testing

| Field | Value |
|---|---|
| Document status | Current evidence Verified (2026-12-08); strategy Proposed |
| Last updated | 2026-12-08 |
| Baseline commit | `15755a8` |

## 1. Current test evidence

| Item | Value |
|---|---|
| Command | `cd backend; .\gradlew.bat clean test --no-daemon --console=plain` |
| Result | BUILD SUCCESSFUL; 25 suites, **67 tests, 0 failures, 0 errors, 0 skipped** (V-01) |
| Includes PostgreSQL | Yes — Testcontainers `postgres` image via `OnboardingMigrationIntegrationTest` (7) and `OnboardingConcurrencyIntegrationTest` (2); requires Docker |
| H2-based | `MediaTenantIsolationIntegrationTest` and context tests (Hibernate `create-drop` on H2) |
| Frontend tests | **none** |
| E2E / accessibility / performance tests | **none** |
| Coverage measurement | none configured (no JaCoCo) — no coverage percentage is claimed |

### 1.1 Existing test classes (preserve)

| Area | Classes |
|---|---|
| Architecture rules | `TenantRepositoryArchitectureTest`, `FrontendPermissionMappingTest`, `OnboardingSecretLoggingArchitectureTest` |
| Authorization | `BusinessPermissionRulesTest`, `WarehouseAccessServiceTest`, `UserContextTest`, `UserDetailsServiceImplTest`, `ScannerWebSocketSecurityInterceptorTest`, `GroupServiceImplTest` |
| Tenant isolation | `ProductServiceSecurityTest`, `PurchaseServiceSecurityTest`, `PaymentServiceSecurityTest`, `MediaTenantIsolationIntegrationTest` |
| Onboarding | `OnboardingServiceImplTest`, `OnboardingTokenServiceTest`, `OnboardingCompanyRegistrationServiceTest`, `OnboardingOwnerRegistrationServiceTest`, `OnboardingPlanServiceImplTest`, `OnboardingPaymentServiceImplTest`, `OnboardingVerificationCompatibilityServiceTest`, `OnboardingConcurrencyIntegrationTest`, `OnboardingMigrationIntegrationTest` |
| Payments/outbox | `OnboardingPaymentEventProcessorTest`, `RazorpaySignatureValidatorTest`, `TransactionalOutboxDispatcherTest` |
| Smoke | `NextposApplicationTests` |

Historical counts for reference: 27 (H-P1) → 48 (S1) → 57 (S2) → 67 (S3). Current run reproduces 67.

## 2. Test tiers (proposed)

| Tier | Scope | Tools (existing ✔ / proposed ✚) | When |
|---|---|---|---|
| T0 Static | lint, type-check, architecture rules, secret scan | ESLint ✔, `tsc` ✔, `vue-tsc` ✚, source-scan architecture tests ✔, gitleaks ✚ | Every commit/PR |
| T1 Unit | calculations, policies, state machines | JUnit 5 ✔, Mockito ✔; frontend Vitest/Jest ✚ (decide with DEC-0011) | Every PR |
| T2 Integration | repositories, migrations, transactions, security | Spring Boot Test ✔, Testcontainers PostgreSQL ✔ | Every PR |
| T3 Contract | API request/response, error contract | Spring MockMvc ✔ + OpenAPI snapshot ✚ | Every PR |
| T4 E2E | Critical journeys in a browser | Playwright ✚ (+ axe-core ✚) | PR smoke subset; full nightly |
| T5 Non-functional | load, concurrency soak, security scan, restore drill | k6/Gatling ✚, OWASP ZAP baseline ✚ | Release / weekly |
| T6 Manual & UAT | exploratory, pilot acceptance | Checklists | Per milestone |

No new tool is added in Phase 00; each needs DEPENDENCY_POLICY approval.

## Critical invariant tests

Prioritized over coverage percentage. Each becomes a required test when its module is built.

| ID | Invariant | Tier | Exists? |
|---|---|---|---|
| TEST-PLT-001 | Flyway-built schema passes Hibernate `validate` | T2 | **No — NEXT_TASK** |
| TEST-SEC-001…010 | Tenant/permission/warehouse negative cases | T2/T3 | Partial (see RBAC_ABAC §5) |
| TEST-ONB-001 | Concurrent OTP validation has one winner | T2 | Yes |
| TEST-ONB-002 | Same idempotency key → same plan decision; different body → conflict | T1 | Yes |
| TEST-ONB-003 | Webhook replay processed once; amount mismatch fails closed | T1/T2 | Yes |
| TEST-ONB-004 | Repeated bootstrap → exactly one usable tenant | T2 | No (Phase 03) |
| TEST-INV-001 | Parallel decrement of last unit → one success | T2 | No (Phase 04) |
| TEST-INV-002 | Balance equals sum of movements after mixed operations | T2 | No |
| TEST-POS-001 | Checkout retry with same key → one sale, one payment, one movement set | T2 | No (Phase 05) |
| TEST-POS-002 | Server ignores client totals/tax/prices | T3 | No |
| TEST-FIN-001 | Every posting balances; posted entries immutable | T2 | No (Phase 07-core) |
| TEST-FIN-002 | Refund/return creates reversal, never deletes | T2 | No |
| TEST-FIN-003 | Rounding/precision table tests (HALF_EVEN, tax inclusive/exclusive) | T1 | No |
| TEST-MKT-001 | Order split attributes stock and settlement to correct seller | T2 | No (Phase 10) |
| TEST-OPS-001 | Backup restores to a working instance | T5 | No (P01-013) |
| TEST-A11Y-001 | Key screens pass axe-core with no serious violations | T4 | No |

## 3. Test environments and data

- Local/CI: Testcontainers PostgreSQL 15 (Docker required); synthetic builders per aggregate; no real provider calls (controlled adapters, as in H-P2-S3).
- Staging: provider **sandbox** credentials only; anonymized or synthetic data.
- Fixtures must contain no real personal data or secrets.

## 4. Commands

```powershell
# Backend: full suite (Docker must be running for Testcontainers)
cd backend; .\gradlew.bat clean test --no-daemon --console=plain
# Backend: single class
.\gradlew.bat test --tests "*TenantRepositoryArchitectureTest" --no-daemon
# Frontend
cd frontend; npm ci; npm run build
npx vue-cli-service lint --no-fix
npx tsc --noEmit -p tsconfig.json
```

`npm run lint` (`vue-cli-service lint`) **auto-fixes files by default** — always pass `--no-fix` for verification.

## 5. Quality gates

See [IMPLEMENTATION_GATES.md](../08-governance/IMPLEMENTATION_GATES.md) GATE-TASK-003/004 and [CI_CD.md](CI_CD.md). A build that executes zero tests is a failure, not a pass.
