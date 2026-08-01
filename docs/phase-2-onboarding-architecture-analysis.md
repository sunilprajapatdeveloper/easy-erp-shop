# Phase 2 Onboarding Architecture Analysis

Status: analysis complete; implementation not started
Scope: registration, verification, plan/trial selection, payment, tenant bootstrap, setup wizard, and resume behavior

## 1. Executive summary

The current onboarding path is a frontend-orchestrated sequence of otherwise independent APIs. It works only when every request succeeds in order and the same browser retains its local storage. The backend does not have a durable onboarding aggregate, state machine, resume API, or atomic/safely resumable bootstrap coordinator.

The most important production blocker is therefore architectural: the browser currently decides the current step, completed/skipped steps, whether payment is required, trial dates, and whether onboarding is complete. Persisted company, user, subscription, warehouse, currency, and POS records can be partially created without a durable record of the intended operation or a safe way to resume it.

Implementation must begin by establishing a backend-owned onboarding session and validated transition model. Existing signed onboarding tokens, authenticated tenant context, scoped repositories, RBAC, warehouse authorization, and Flyway baseline must be reused rather than duplicated.

No runtime code was changed as part of this analysis.

## 2. Current end-to-end flow

```text
Public /setup route
  -> request and validate email OTP
  -> create active Company (public API)
  -> receive signed 30-minute company/email token
  -> create company currencies using that token
  -> register company owner using that token
  -> receive normal JWT and generated password by email
  -> select plan or client-defined default trial
  -> optionally render payment step
  -> create warehouse and warehouse currencies
  -> create POS settings
  -> create active subscription
  -> create a PAID payment record from browser-supplied payment data
  -> clear browser onboarding state and open dashboard
```

The frontend persists the sequence in `localStorage`; the backend persists only the individual business records.

## 3. Frontend architecture

### 3.1 Entry, routing, and session behavior

- `/setup` is a public route.
- The route guard only checks authentication and frontend permission metadata. It has no onboarding-state redirect or resume decision.
- `onboardingStore.ts` persists the email, verification flag, current step, completed steps, onboarding token, user/company IDs, plan selection, payment information, warehouse data, and POS data in `localStorage`.
- A refresh resumes from browser data, not server data. A different browser, cleared storage, expired signed token, or partially completed backend operation cannot be recovered reliably.
- The standard API client adds `X-Company-Id` from locally stored user data to authenticated requests. Phase 1 makes the backend principal authoritative, but this remains unnecessary client coupling.

### 3.2 Wizard steps and ownership

The current wizard dynamically presents six or seven steps:

1. Email verification.
2. Company details.
3. Owner account creation.
4. Plan selection.
5. Payment when the frontend decides it is required.
6. Warehouse setup.
7. POS configuration.

All step validity and transitions are browser-owned. Plan, warehouse, and POS steps can be skipped locally. There is no backend definition of required, optional, completed, skipped, invalid, or next steps.

### 3.3 Frontend-specific findings

| Severity | Finding | Impact |
| --- | --- | --- |
| Critical | `CheckoutStep.vue` has no implementation. | A paid onboarding path cannot complete legitimately. |
| Critical | The browser creates payment data with `PAID` status and a generated transaction reference. | Payment success is asserted by an untrusted client rather than a verified provider event. |
| High | Payment and onboarding idempotency keys contain `Date.now()`. | Every retry has a new key, defeating server idempotency. |
| High | `isPaymentRequired`, trial selection, trial end date, and a default plan ID of `1` are client-derived. | Commercial entitlement can diverge from server plan rules. |
| High | The signed onboarding token and payment details are stored in `localStorage`. | XSS can expose bearer-like onboarding context and sensitive workflow data. |
| High | Company, currencies, owner, warehouse, warehouse currencies, POS settings, subscription, and payment are separate requests. | A failure leaves a partially initialized tenant without a durable recovery plan. |
| High | Completion only clears local storage. | Dashboard access is not based on backend completion validation. |
| Medium | POS default customer options use hard-coded IDs `1` and `2`. | IDs may reference missing or foreign records; backend tenant validation may reject them. |
| Medium | Warehouse creation and each currency association are separate operations. | Retry can encounter duplicates or leave incomplete currency configuration. |
| Medium | API base URL is hard-coded to localhost. | Environment deployment requires source modification unless another build transform replaces it. |
| Medium | Error handling generally exposes ad hoc backend messages and logs API response bodies to the console. | Recovery guidance is inconsistent and sensitive context may be logged in browsers. |
| Medium | Validation listeners use a document-level selector for `.warehouse-setup`. | Multiple instances or remount behavior can bind the wrong element. |

## 4. Backend architecture

### 4.1 Public security boundary

Spring Security intentionally permits:

- `POST /api/v1/companies`
- `POST /api/v1/users/register`
- `/api/v1/verifications/**`
- public subscription-plan reads
- selected company-currency reads/creates during onboarding
- the Razorpay webhook

Other `/api/**` requests use the Phase 1 fail-closed authorization manager. This is a sound base, but the public onboarding endpoints are not currently coordinated by a durable onboarding lifecycle.

### 4.2 Email verification

`EmailVerificationServiceImpl` creates a BCrypt hash of a short OTP, expires it, records attempts, and publishes an email event to Kafka.

Findings:

- The raw OTP is logged at INFO level. This is a Critical secret-disclosure issue.
- Successful verification is not converted into a durable, single-purpose onboarding proof consumed by company creation. `POST /companies` accepts an email address independently of the verification result.
- Pending verification selection is not deterministically ordered or locked.
- Attempt counters have no optimistic version or pessimistic lock, allowing concurrent validation races/lost increments.
- DB state and Kafka publication are not joined by an outbox. A broker/transaction timing failure can lose or orphan an email event.
- Resend checks the same rate-limited state again through `createVerification`, making legitimate resend behavior unreliable.
- Public status and revoke operations rely only on possession of a verification UUID; revoke should require a scoped proof or be removed from the public contract.
- `X-Forwarded-For` is accepted without an application-level trusted-proxy policy.

### 4.3 Company and signed onboarding context

`POST /companies` creates an active company and then issues the Phase 1 signed token bound to company ID and email for approximately 30 minutes.

Strengths:

- The token is signed, short-lived, purpose-bound, and binds company identity to email.
- Company-currency and owner registration endpoints derive company identity from that token.
- Database uniqueness protects company email and phone.

Gaps:

- Company creation is not gated by a consumed verified-email proof.
- A new company is immediately active before owner, entitlement, initialization, and setup are valid.
- Retrying after timeout produces a duplicate-conflict response rather than the same onboarding result.
- The token is stateless and has no session nonce, transition state, revocation, or replay record.
- The company table has no lifecycle/onboarding status distinct from general `is_active`.

### 4.4 Owner bootstrap

`POST /users/register` verifies that request email equals token email and creates a tenant-scoped `COMPANY_OWNER` role with permissions before creating the first user and profile. It rejects registration when the company already has a user.

Gaps:

- `existsByCompanyId` followed by insert is vulnerable to concurrent first-owner requests unless a database constraint or locked onboarding aggregate serializes the operation.
- Global user email, phone, and username uniqueness can produce conflicts across tenants; these are current schema rules and must be handled explicitly and consistently.
- Email publication occurs inside the database transaction without an outbox, so password delivery and database commit are not atomically coordinated.
- A generated password is emailed after account creation. A one-time password-setup credential would reduce long-lived credential exposure.
- Successful owner creation is not recorded as an onboarding transition.

### 4.5 Plans, trials, and subscriptions

Subscription plans are global reference data. A company subscription has a unique company foreign key and an optimistic version.

Gaps:

- Creation accepts client `companyId`, start date, trial flag, and trial end date. Phase 1 validates company identity, but commercial dates and trial state still come from the client.
- Trial duration is computed by the server only when the client omits an end date; a supplied trial end date is trusted.
- Every new subscription is marked `ACTIVE`, including trials and unpaid paid plans.
- Existing ACTIVE subscription checks and a one-row-per-company database constraint are semantically inconsistent for deleted/inactive rows.
- Retry returns a conflict instead of the original subscription result.
- Frontend list/active service methods target backend endpoints that are commented out.

### 4.6 Payment

The generic payment service has a useful `(idempotency_key, company_id)` unique constraint and returns an existing payment for an idempotent retry.

Onboarding cannot safely use it as currently designed:

- The generic payment reference types only cover sale, purchase, and their returns; there is no subscription/onboarding reference type.
- The frontend asserts `PAID` without provider confirmation.
- Razorpay signature validation exists, but the payment-captured handler body is commented out.
- There is no persisted provider-event ID uniqueness for duplicate webhook suppression.
- Kafka payment creation does not carry a durable authoritative onboarding/tenant execution context; an asynchronous consumer cannot rely on request-thread `UserContext`.
- Payment request logging risks recording financial metadata.

### 4.7 Warehouse, currency, and POS setup

Phase 1 tenant and warehouse guards protect authenticated business endpoints. Database constraints prevent duplicate company currency, warehouse currency, warehouse name per company, and POS settings per warehouse.

The wizard still orchestrates each record separately. No setup aggregate records which configuration is intended or complete, and there is no transaction covering a required step. POS defaults can indirectly reference customer/currency records and must be resolved by company/warehouse ownership, never by bare ID.

### 4.8 Errors, observability, and asynchronous reliability

- The global error body contains only `status` and `error`; it has no stable application code, field errors, correlation ID, retryability, or API version.
- The catch-all can expose raw exception messages to clients.
- No request correlation/MDC integration was found for onboarding.
- Kafka publishers are called from ordinary DB transactions without a transactional outbox.
- Redis is configured, but it is not the durable source of onboarding truth and should not become one. It can support throttling/ephemeral locks only when database constraints remain authoritative.

## 5. Database assessment

### 5.1 Existing useful constraints

- Unique company email and phone.
- Unique user email, phone, and username.
- Unique company subscription per company.
- Unique company/currency pair.
- Unique warehouse/currency pair.
- Unique warehouse name per company.
- Unique POS settings per warehouse.
- Unique payment idempotency key per company.
- Optimistic versions on users, company subscriptions, and currency associations.

### 5.2 Missing onboarding persistence and constraints

There is no table representing an onboarding session, verified proof binding, current state, completed/skipped steps, selected plan, idempotency request, last failure, state version, or expiry. There is also no provider webhook-event ledger or event outbox.

Email verification has no version column and no constraint ensuring a single active verification for an email/type. Owner creation has no database invariant expressing one bootstrap owner for an onboarding session. Company activation is not constrained by initialization/setup completion.

### 5.3 Migration strategy

Phase 2 changes must be additive Flyway migrations after V3. They must work against both the V1-to-V3 fresh path and existing V3 deployments. A first migration should add the onboarding state/session schema without rewriting existing business tables. Backfill policy for existing active companies must classify them as legacy-complete without forcing them through onboarding.

## 6. Failure and retry matrix

| Failure point | Current result | Required result |
| --- | --- | --- |
| Verification email publish fails | Request fails/transaction interaction is broker-dependent | Durable event recorded; retry delivery without duplicate verification session |
| Two OTP validations race | Attempts/status can race | Locked/versioned single transition; one successful consumption |
| Company request times out after commit | Retry conflicts | Stable idempotency key returns the same pending company/session |
| Currency creation partially fails | Company retains partial currencies | Step transaction or resumable desired-state reconciliation |
| Two owner requests race | Both may pass pre-check until DB conflicts elsewhere | Session lock plus invariant; same owner result for same idempotency key |
| Browser refresh/clear | Local progress may resume or be lost | `GET onboarding/current` returns authoritative next action |
| Token expires mid-flow | No structured recovery | Refresh/reauth path tied to same session and verified identity |
| Duplicate subscription request | Conflict | Existing result returned when request intent matches |
| Payment callback repeats | No webhook-event ledger | Provider event consumed exactly once logically |
| Browser claims payment success | PAID record can be created | Only server-to-provider verification/webhook changes payment state |
| Setup call partially succeeds | Orphaned configuration | Atomic step transaction or idempotent reconciliation |
| Final request repeats | Local state cleared again | Stable ACTIVE state and same completion response |

## 7. Required target architecture

### 7.1 Backend-owned aggregate

Introduce one durable onboarding session per registration attempt with:

- opaque public session ID;
- normalized verified email;
- state enum and optimistic version;
- expiry and terminal timestamps;
- selected plan and server-calculated entitlement intent;
- nullable company/user/subscription references created by the workflow;
- current required setup step plus completed/skipped step records;
- idempotency/request records or stable operation keys;
- last safe failure code for operational diagnosis (without secrets);
- audit timestamps.

The signed onboarding context should identify the session and purpose. Company identity, once present, is resolved through the session; the client never establishes it.

### 7.2 State model

The exact enum should distinguish commercial alternatives instead of forcing trial flows through payment:

```text
PENDING_VERIFICATION
  -> EMAIL_VERIFIED
  -> PLAN_SELECTED
  -> PAYMENT_PENDING      (paid path)
  -> PAYMENT_COMPLETED    (paid path)
  -> TENANT_BOOTSTRAPPING
  -> INITIALIZED
  -> SETUP_IN_PROGRESS
  -> SETUP_COMPLETED
  -> ACTIVE

Terminal alternatives: EXPIRED, CANCELLED, FAILED_REVIEW
```

Trial/no-charge plans transition from `PLAN_SELECTED` directly to tenant bootstrap after server-side eligibility calculation. Illegal and stale-version transitions return stable conflict codes and the current authoritative state.

### 7.3 Atomicity model

Do not attempt one transaction spanning email, a payment provider, and the entire multi-screen wizard. Use two complementary guarantees:

1. Small database transactions for each validated state transition or setup step.
2. Idempotent, resumable orchestration for the complete logical workflow.

Tenant bootstrap records that must exist together (company, owner role/permissions, owner, base settings, entitlement shell) should be created in one local transaction where feasible. External messages use an outbox committed with business state. Later setup steps reconcile their desired state idempotently.

### 7.4 API principles

- Begin/resume APIs return the authoritative state, allowed actions, next step, expiry, and version.
- Mutation APIs require an `Idempotency-Key` and expected state/version where appropriate.
- Server resolves plan prices, trial eligibility/duration, company identity, and required steps.
- Responses use stable error codes, correlation IDs, field violations, current state, and retryability.
- Sensitive signed context is preferably held in secure, SameSite, HttpOnly cookies; if bearer headers remain for compatibility, storage and rotation risks must be minimized.
- Public endpoints are narrowly matched by method and path, rate-limited, and do not expose verification existence unnecessarily.

## 8. Recommended implementation slices

Each slice must be built, tested, committed, and verified before the next begins.

### Slice 1 — Durable verification and onboarding state foundation

Objective: establish the backend source of truth before changing downstream bootstrap behavior.

- Add onboarding session/state entities, repositories, migration, state transition service, and begin/status/resume contracts.
- Bind successful registration verification to exactly one onboarding session.
- Remove raw OTP logging.
- serialize OTP validation attempts and correct resend behavior.
- Issue signed context for the onboarding session, not a freely created company.
- Add stable structured onboarding errors and correlation IDs for new endpoints.
- Add unit/integration/concurrency tests for begin, resend, validation, expiry, replay, illegal transitions, and resume.
- Preserve existing endpoint contracts temporarily through a documented compatibility adapter where safe.

Exit criterion: a verified identity has one durable, resumable, versioned server state and cannot create a company without that state.

### Slice 2 — Idempotent plan and entitlement intent

- Persist plan selection on the session.
- Calculate price, billing cycle, trial eligibility, and trial dates exclusively on the backend.
- Return whether provider payment is required.
- Test duplicate selection, plan changes, trial abuse, stale versions, and concurrent requests.

### Slice 3 — Payment initiation and verified completion

- Add subscription/onboarding payment intent and provider-event ledger.
- Implement provider initiation and webhook/callback verification.
- Use stable idempotency keys and reject client-supplied final status.
- Implement duplicate, failed, cancelled, pending, and expired paths.
- Use an outbox for durable side effects.

Provider-specific UI work must wait until a supported provider and backend contract are operational.

### Slice 4 — Atomic/idempotent tenant and owner bootstrap

- Create pending company, owner role/permissions, owner, base settings, and entitlement records through a locked session coordinator.
- Make retries return the same resources.
- Activate normal JWT only at the intended state and route incomplete users back to setup.
- Replace emailed generated passwords with a scoped one-time password setup flow, preserving compatibility during rollout if necessary.

### Slice 5 — Backend-owned setup wizard

- Define server step catalog, prerequisites, required/optional rules, and completion validators.
- Implement company information, business settings, currencies, taxes, warehouse, preferences/POS, review, and finish incrementally.
- Make each step transactionally idempotent and validate all indirect tenant/warehouse references.
- Replace local progress decisions with the resume/status response.

### Slice 6 — Activation, recovery, and operational hardening

- Activate the tenant only after server completion validation.
- Add outbox delivery/retries, cleanup/expiry jobs, metrics, alerts, audit events, and operator-safe recovery.
- Complete accessibility, offline/network recovery, responsive UI, and end-to-end interruption tests.

## 9. First-slice verification plan

Before Slice 1 can be committed:

- Flyway validates V1 -> latest on an empty PostgreSQL database.
- Flyway upgrades a V3-shaped database without data loss.
- Existing companies are backfilled/classified without being disabled.
- Concurrent verification requests cannot create multiple active sessions for the same normalized email/purpose.
- Concurrent OTP attempts cannot bypass maximum attempts or consume a token twice.
- A verified proof cannot be replayed into another session or email.
- Company creation fails without the required verified session state.
- Expired/revoked context fails closed.
- Repeated begin/validate/status calls return stable results.
- No OTP or signed context appears in logs.
- Backend unit and integration tests pass.
- Backend build passes.
- Frontend production build and existing tests pass even before frontend adoption of the new API.

## 10. Decisions and constraints

- Phase 1 security components are reused and extended; they are not replaced.
- PostgreSQL is the source of truth. Redis may accelerate rate limits/locks but cannot be the only correctness mechanism.
- A long browser wizard is not one database transaction; production atomicity means invariant-preserving local transactions plus safe resume.
- Existing active tenants must remain usable through additive migrations and explicit legacy-complete classification.
- Paid onboarding cannot be declared ready until a real provider flow is implemented and verified server-side.
- No Phase 2 implementation should proceed past a slice with failing builds, migrations, or tests.

## 11. Analysis conclusion

The existing code supplies useful tenant security, signed context, business services, and schema constraints, but the onboarding system is not production-ready. Critical/High findings remain in OTP logging, verification-to-company binding, browser-owned state and entitlements, client-asserted payment success, missing paid checkout, concurrency, event delivery, and partial initialization.

The appropriate first implementation slice is the durable verification/onboarding state foundation in Section 8. It is a prerequisite for every later improvement and can be delivered without beginning payment, tenant initialization expansion, or wizard redesign.
