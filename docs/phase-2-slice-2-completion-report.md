# Phase 2 Slice 2 Completion Report

## Scope and outcome

Slice 2 implements idempotent plan selection and an immutable entitlement intent. The backend is the authority for plan availability, price, currency, billing interval, trial eligibility, trial dates, payment requirement, and the next onboarding state. No subscription, payment, or tenant bootstrap record is created by this slice.

## State transitions

- `EMAIL_VERIFIED` -> `PLAN_SELECTED` -> `PAYMENT_PENDING` when an amount is due now.
- `EMAIL_VERIFIED` -> `PLAN_SELECTED` -> `TENANT_BOOTSTRAPPING` for a free or server-approved trial path.
- A permitted reselection supersedes the prior active intent; history remains immutable.
- The database permits only one active entitlement intent per onboarding session.

## Security and integrity controls

- Plan selection requires an authenticated principal whose company and user match the onboarding session's bound company and owner.
- The request accepts only plan identity, billing interval, trial preference, expected onboarding version, and an idempotency header. It accepts no price, currency, discount, tax, dates, duration, payment status, company ID, or user ID.
- Available plans must be active, not deleted, explicitly public for onboarding, and inside the configured availability window.
- Trial eligibility is evaluated by normalized verified email against earlier entitlement decisions and legacy trial subscriptions.
- Amounts use `BigDecimal`, scale 4, and `HALF_EVEN`; discount and tax remain zero until server-side policy exists.
- Reusing an idempotency key with the same request returns the original decision. Reusing it with a different request returns `IDEMPOTENCY_CONFLICT`.
- Optimistic onboarding versions reject stale decisions; row locking and database uniqueness protect concurrent requests.
- The authenticated `/onboarding/current` endpoint restores authoritative state without trusting a browser-supplied company or user identifier.

## Migration

`V5__onboarding_entitlement_intents.sql` adds public plan availability metadata, expands onboarding state constraints, and creates the entitlement intent table and invariants. Existing active plans are backfilled as publicly available to preserve compatibility. Upgrade testing runs V1-V4, inserts existing onboarding data, applies V5, and verifies preservation. Fresh-install testing applies the complete migration chain.

## Frontend

- Annual pricing and trial dates are no longer calculated in the browser.
- Local storage is only a cache and is overwritten from the status API.
- A stable cryptographically random idempotency key is reused for retries of the same plan intent.
- The wizard stops after the persisted commercial decision. Client-created active subscriptions and paid payments were removed; payment and tenant bootstrap remain deferred.

## Verification evidence

- Backend compile: passed.
- Focused onboarding service tests: passed.
- PostgreSQL migration integration tests: passed for fresh install, V4-to-V5 upgrade, data preservation, and concurrent active-intent insertion.
- Full backend suite: 57 tests passed, 0 failed.
- Frontend production build: passed.
- `git diff --check`: passed.

The frontend build reports four existing warnings: two unrelated invalid exports and two bundle-size warnings. This slice introduced no new warning category.

## Deferred work

- Payment-provider integration and payment confirmation.
- Subscription activation.
- Tenant bootstrap execution and recovery.
- Setup-wizard UX expansion.

These items are intentionally outside Slice 2 and were not implemented.
