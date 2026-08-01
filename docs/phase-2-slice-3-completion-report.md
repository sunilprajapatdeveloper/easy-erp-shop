# Phase 2 Slice 3 Completion Report

## Executive summary

Slice 3 implements backend-owned Razorpay payment initiation and signature-verified completion for onboarding. Payment state can no longer be advanced by browser-supplied status. The amount, currency, tenant, owner, and entitlement relationship are resolved from the persisted Slice 2 commercial decision. No subscription is created or activated, tenant bootstrap is not executed, and final company activation is unchanged.

## Architecture and state

- `V6__onboarding_payment_lifecycle.sql` adds immutable-history onboarding payment attempts, a provider-event ledger, and a reusable transactional outbox.
- Payment attempts retain provider order/payment/refund references, authoritative amount/currency, idempotency identity, attempt number, expiry, state timestamps, failure code, and optimistic version.
- Initiation requires the authenticated session owner, `PAYMENT_PENDING`, the active entitlement, expected onboarding version, and a stable idempotency key.
- Free and approved-trial paths reject payment initiation.
- Active attempts are reused. Failed/cancelled/expired attempts remain auditable; a genuinely new retry uses a new key and attempt. Expired active attempts are explicitly expired before retry.
- Plan changes are rejected after the first payment attempt, preventing completion of an old provider order against a superseded entitlement.
- Verified capture moves the payment attempt to `PAYMENT_COMPLETED` and leaves onboarding at `TENANT_BOOTSTRAPPING` as the next authoritative action. Bootstrap is not executed.

## Provider and security controls

- Razorpay order creation is behind a narrow provider adapter and receives only backend-derived amount, currency, and receipt identity.
- Only the public Razorpay checkout key is returned. API and webhook secrets never enter response DTOs.
- Razorpay webhook verification uses the dedicated webhook secret, hexadecimal HMAC-SHA256, and constant-time comparison.
- Webhook processing requires a provider event ID, validates order binding, amount, currency, captured state, and event type, and does not use browser authentication or tenant headers.
- Provider event IDs and provider order/payment IDs have database uniqueness constraints.
- The ledger stores a payload hash and safe processing metadata, not raw payloads or signatures.
- Logs contain safe internal intent/event identifiers and exception types only; signatures, signed contexts, full payloads, card data, and secrets are not logged.
- Webhooks have an application rate limit. Aggregate edge rate limiting remains recommended for multi-node deployments.
- Razorpay is disabled explicitly by default. When enabled, missing/placeholder credentials fail startup. Test keys are rejected in production unless the explicit sandbox override is enabled.

## Transactional outbox

Payment completion/failure and its outbox row commit in one database transaction. The dispatcher claims rows with PostgreSQL `FOR UPDATE SKIP LOCKED`, publishes after the business transaction, retains failed publications with backoff, and uses unique logical event IDs. Multiple workers cannot claim the same row concurrently.

## Frontend

The checkout page requests a backend-issued payment intent and opens Razorpay with the returned public checkout data. It never sends an amount, currency, company/user ID, payment status, transaction reference, or subscription state to the backend. The provider callback only displays a pending message and refreshes server state; it does not mark payment successful. Stable initiation keys and status restoration support refresh and cross-browser recovery.

## Migration evidence

- Fresh V1-to-V6 migration: passed.
- V5-to-V6 upgrade: passed.
- Existing company remained active and unchanged.
- Existing subscriptions, onboarding payment intents, provider events, and outbox rows remained zero during upgrade.
- Concurrent duplicate provider-event insertion: exactly one database winner.
- Existing companies, generic payments, and subscriptions are not charged, created, or transitioned by V6.

## Automated verification

- Focused initiation tests: authoritative amount/currency, idempotent retry, and no-payment rejection passed.
- Provider event tests: verified capture, amount mismatch fail-closed, and duplicate replay passed.
- Signature contract tests: valid dedicated-secret signature and tampered payload rejection passed.
- Outbox tests: failed publication remains retryable without event loss.
- PostgreSQL migration/concurrency tests: passed.
- Complete backend suite: 67 tests, 0 failures, 0 errors.
- Clean backend build: passed.
- Frontend production build: passed.
- `git diff --check`: passed.

The frontend build retains the same four pre-existing warning categories: two unrelated export warnings and bundle/entrypoint size warnings. The backend retains existing Gradle 9 deprecation and deprecated mail API notices. Slice 3 introduced no new warning category.

## Refund and cancellation boundary

No local API can mark an onboarding refund successful. Provider refund storage is reserved on the payment intent. Before tenant activation, an accidental completed charge requires an operator/provider reconciliation workflow; a future refund slice must verify the provider refund reference, reverse entitlement/accounting effects, and write a reversal outbox event atomically.

## Accepted technical debt

- The webhook limiter is node-local; production ingress should enforce an aggregate distributed limit. Cryptographic verification and database replay protection remain authoritative.
- Existing generic ERP payment strategies include simulated or client-controlled legacy behavior. Onboarding does not call them. Refactoring those legacy workflows belongs to the later centralized-payment phase.
- Automated provider tests use the controlled adapter/signature contract and do not call Razorpay live systems. Pre-production must run Razorpay sandbox smoke tests with deployment-owned credentials and webhook routing.

## Scope confirmation

Subscription activation, tenant bootstrap execution, final company activation, complete refunds, and setup-wizard redesign were not implemented. Slice 4 has not started.

All Slice 3 exit criteria pass within this defined boundary. Slice 3 is ready for acceptance before any Slice 4 work begins.
