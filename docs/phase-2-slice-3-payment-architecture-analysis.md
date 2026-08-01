# Phase 2 Slice 3 Payment Architecture Analysis

## Existing architecture

### Common payment model

`Payment` is the ERP settlement record for sales, purchases, returns, and subscriptions. It is tenant-scoped, supports four-decimal transaction/base amounts, and has company-scoped idempotency. `PaymentTransactionLog` records strategy attempts but permits raw request/response payloads. The generic create/update DTOs accept amount, currency, status, transaction reference, and metadata from clients; those contracts are unsuitable for onboarding.

`PaymentServiceImpl` delegates creation to method strategies. Its idempotency lookup returns an existing record without comparing request identity. Generic updates may directly change status and monetary fields. These APIs remain useful for existing ERP workflows but must not be reused as the onboarding trust boundary.

### Strategies and providers

Cash, card, UPI, cheque, gift-card, and PayPal strategies exist. Several strategies simulate success, generate timestamp references, or persist `PAID` directly. The UPI strategy generates a synthetic UPI link rather than creating a provider order. `RazorpayServiceImpl` can create a Razorpay order, but it constructs a new SDK client for each request, returns a placeholder QR payload, catches provider failures as a success-shaped response, and consumes the generic client-controlled payment DTO.

The safe reuse boundary is the common provider enum and configured Razorpay SDK, not the current strategy execution semantics. Onboarding therefore needs a provider adapter behind a narrow server-owned contract while retaining the existing ERP payment tables and services unchanged.

### Webhooks

The webhook controller reads the raw body and attempts signature validation before dispatch. However, validation currently uses the API secret rather than the webhook secret, Base64 rather than Razorpay's hex digest format, non-constant-time comparison, and logs expected/actual signatures on mismatch. There is no event ledger or replay protection. The captured-payment handler is disabled, while the refund handler logs the complete request and contains only a TODO.

Webhook processing is public in Spring Security, as required for provider delivery, but has no application rate limit. It must stay independent of browser authentication and derive the onboarding/tenant relationship through persisted provider-order bindings.

### Idempotency, events, and Kafka

The generic payment table has `(idempotency_key, company_id)` uniqueness. There is no request hash, provider-order uniqueness, webhook-event uniqueness, or durable publication record. `PaymentQueuePublisher` publishes the full generic request directly to Kafka and logs it; the listener executes under no authenticated tenant context. It is not a transactional outbox and must not be used for onboarding transitions.

No reusable outbox exists. Slice 3 requires an additive generic outbox table whose row is committed with the payment transition. A dispatcher may publish after commit; database claiming must be safe across workers and failed delivery must retain the row.

### Database constraints

V1 contains generic payment, payment-log, provider-settings, and subscription tables. Its payment reference-type constraint predates the Java `SUBSCRIPTION` enum value. V4 and V5 add durable onboarding and entitlement intent state. No current schema binds a provider order or event to onboarding. V6 must be additive and must not mutate existing companies, subscriptions, payments, or onboarding state during migration.

### Configuration and secrets

Razorpay key, API secret, and webhook secret are configuration properties. Example production configuration currently has placeholder fallbacks, and the SDK bean is created unconditionally. Slice 3 should explicitly enable the provider, reject placeholder/missing secrets when enabled, allow a controlled test adapter, expose only the public checkout key, and never return or log either secret. Sandbox use in production must require an explicit opt-in.

### Refunds and cancellation

There is no verified refund implementation. The existing refund webhook handler is a logging placeholder. Slice 3 will not claim refund success. The payment intent will reserve nullable provider refund/reversal references for a later slice; completed onboarding payments before bootstrap require an operator/provider reconciliation path rather than a local status flip.

### Relationships

Generic payments reference ERP documents by enum plus numeric ID. Company subscriptions are independent records and can currently be client-created by their legacy controller. Slice 2 correctly removed onboarding use of both APIs. Slice 3 payment intents will link directly to the onboarding session and immutable active entitlement intent. No subscription will be created or activated.

### Frontend checkout

`CheckoutStep.vue` is empty. The Slice 2 wizard deliberately stops after plan decision. Other payment components use generic client-controlled payment contracts and cannot safely be copied. The onboarding checkout must consume only a backend-issued provider order, public key, amount/currency display, intent status, expiry, and permitted actions. Browser callbacks are evidence submission only and cannot complete payment without cryptographic/provider verification.

## Target design decisions

1. Add an immutable-history `onboarding_payment_intents` model. Failed, cancelled, or expired attempts are retained and a retry creates a new attempt; pending/completed attempts are reused. Only one nonterminal active attempt may exist per entitlement intent.
2. Use Razorpay through an `OnboardingPaymentProvider` adapter. Production uses the real SDK; tests use a controlled adapter. Provider amount uses exact minor-unit conversion with currency fraction validation.
3. Initiation accepts only expected onboarding version and requires an `Idempotency-Key`. The session, entitlement, company, owner, amount, currency, and provider are resolved server-side. A request hash prevents key reuse with different input.
4. Completion is driven by a signature-verified webhook or a signed browser callback whose `orderId|paymentId` signature is verified. Webhook processing validates provider order, event ID, merchant binding where supplied, amount, currency, event type, and captured status.
5. Persist a redacted event ledger containing event identity, safe type/status metadata, payload hash, processing outcome, and timestamps. Do not persist the raw financial payload or signature.
6. Add a reusable transactional outbox. Payment state and logical event are one transaction. Delivery uses database claiming with retry metadata; logical event IDs are unique.
7. On verified capture, transition the payment intent to `PAYMENT_COMPLETED` and the onboarding session directly to `TENANT_BOOTSTRAPPING`, while exposing payment completion in the persisted payment response. Do not execute bootstrap.
8. Free/trial entitlement intents reject payment initiation and remain in `TENANT_BOOTSTRAPPING`.
9. Status/resume includes the active/latest payment intent so refresh and cross-browser recovery remain server-authoritative.
10. Existing generic ERP payment APIs are not changed into onboarding APIs. Their insecure simulated/provider behavior is documented technical debt outside this slice unless a shared component is directly touched.

## Implementation plan

1. Add V6 schema, payment/event/outbox entities, enums, repositories, provider/config contracts, and migration tests.
2. Implement server-owned initiation, retry/state policy, status projection, structured errors, and authenticated onboarding endpoints.
3. Replace Razorpay signature handling and webhook dispatch for onboarding with constant-time verification, replay protection, relationship/amount/currency checks, and atomic outbox creation.
4. Implement the reusable outbox dispatcher with safe claiming, retry, and controlled publication tests.
5. Add the minimal onboarding checkout UI and authoritative restoration; do not reactivate later wizard steps.
6. Add unit, PostgreSQL concurrency/migration, provider-contract, webhook, recovery, architecture, and negative-security tests.
7. Run focused tests after each slice, then the full backend suite, clean backend build, frontend production build, warning comparison, and `git diff --check`.

## Known blockers resolved by this design

- The legacy strategies cannot prove provider completion; onboarding bypasses them through a verified adapter.
- The legacy webhook path lacks correct signatures and replay protection; V6 ledger plus corrected verification closes that gap.
- Direct Kafka publication is not atomic; the new outbox becomes the only Slice 3 publication path.
- The browser previously had no checkout contract; the new response is provider-safe and contains no secret or mutable commercial input.
