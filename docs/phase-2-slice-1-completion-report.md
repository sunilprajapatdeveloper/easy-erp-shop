# Phase 2 Slice 1 Completion Report

## Executive summary

Slice 1 establishes PostgreSQL-backed onboarding state as the source of truth for registration email verification. A versioned session, validated state transitions, row locking, database uniqueness, signed session context, authoritative APIs, structured onboarding errors, and a security-preserving compatibility adapter now replace browser-owned verification authority.

Plan selection, payment, tenant-bootstrap expansion, and setup-wizard redesign were not implemented.

## Objective and root cause

The previous flow stored verification progress in the browser and created a company independently of durable verification state. OTP validation selected an unlocked challenge, concurrent attempts could lose updates, resends performed conflicting rate-limit checks, the raw OTP was logged, and the signed context identified a company rather than the verified registration session.

Slice 1 introduces one durable registration aggregate so every security decision is made from locked database state.

## Design decisions

- PostgreSQL is authoritative; Redis is not used for correctness.
- One active `PENDING_VERIFICATION` or `EMAIL_VERIFIED` session is permitted per normalized email and purpose.
- Session begin is serialized with a PostgreSQL transaction advisory lock, with a partial unique index as the final duplicate barrier.
- OTP validation and resend lock both the session and its single challenge row.
- Session and challenge entities use optimistic versions in addition to pessimistic workflow locking.
- The OTP challenge may expire while its parent session remains resumable; an expired session is terminal.
- The signed JWT identifies session UUID, normalized verified email, verification purpose, nonce, token version, and expiry. Company identity is nullable and backend-attached only after verified company creation.
- Context nonces rotate after company creation and again after owner creation. Old contexts fail closed.
- Existing company and owner services are reused inside transactional onboarding coordinators.
- Legacy verification endpoints temporarily delegate to the durable service and cannot bypass it.
- Existing V2 SQL is not rewritten. Its companion Flyway configuration executes its concurrent index statements outside a transaction, and PostgreSQL Flyway locking is configured accordingly.

## State model delivered

```text
PENDING_VERIFICATION -> EMAIL_VERIFIED
PENDING_VERIFICATION -> EXPIRED | REVOKED | LOCKED
EMAIL_VERIFIED       -> EXPIRED | REVOKED
```

Later commercial/setup states are intentionally deferred.

## Database changes

`V4__durable_onboarding_sessions.sql` adds:

- `onboarding_sessions` with opaque UUID, normalized email, purpose, state, expiry and lifecycle timestamps, request/validation counters, safe failure code, nonce/version, nullable future resource references, audit fields, and optimistic version;
- lookup and expiry indexes;
- partial unique index for active email/purpose sessions;
- challenge-to-session foreign key and one-challenge-per-session constraint;
- optimistic version on `email_verifications`;
- `companies.onboarding_lifecycle`, defaulting existing companies to `LEGACY_COMPLETE`.

The migration is additive. V1 was not modified.

Fresh strategy: V1 -> V2 -> V3 -> V4, with V2 configured for its existing non-transactional concurrent indexes.

Upgrade strategy: migrate an existing V3 database to V4. Existing companies receive `LEGACY_COMPLETE` and remain active/usable.

## API changes

New public, purpose-limited endpoints:

- `POST /api/v1/onboarding/sessions`
- `POST /api/v1/onboarding/sessions/{sessionId}/verification`
- `POST /api/v1/onboarding/sessions/{sessionId}/verification/resend`
- `POST /api/v1/onboarding/sessions/{sessionId}/verification/validate`
- `GET /api/v1/onboarding/sessions/{sessionId}`
- `GET /api/v1/onboarding/sessions/{sessionId}/resume`
- `POST /api/v1/onboarding/sessions/{sessionId}/revoke`

Responses expose the opaque session ID, normalized email, purpose, authoritative state/version, expiry, allowed actions, next required action, and retry metadata. A signed context is returned only after successful verification.

Structured onboarding errors include HTTP status, stable code, safe message, field-error container, correlation ID, retryability, retry-after, current state, and current version.

Compatibility changes:

- `/api/v1/verifications/**` delegates to the durable state service.
- `POST /api/v1/companies` requires the verified signed context and matching email.
- Company creation attaches company identity to the locked session and rotates context.
- Company currencies reject contexts without a backend-attached company.
- Owner registration requires the same session/company/email binding, attaches the admin user, and consumes the context through nonce rotation.

## Frontend changes

- Email verification stores only the backend-issued signed context after successful server validation.
- Company creation sends that context in `X-Onboarding-Token`.
- Missing verified context fails locally before the request.
- The rotated context returned after company creation replaces the prior context.

No plan, payment, or wizard step behavior was redesigned.

## Security verification

- Raw OTP INFO logging was removed.
- OTPs persist only as BCrypt hashes.
- Captured-log and source architecture tests reject OTP/credential logging.
- Email and purpose are cryptographically bound to the session context.
- Tampered, expired, revoked, rotated, stale-version, and state-mismatched contexts fail closed.
- A company cannot be created without verified session context or with a mismatched email/session proof.
- Verification proof is single-session and cannot be attached to another challenge.
- Concurrent validation has one successful consumer.
- Concurrent resend has one replacement challenge/email event.
- Maximum attempts atomically lock both challenge and session.
- Status/resume is derived from PostgreSQL state.

## Automated test evidence

Final clean backend build:

```text
gradlew.bat clean build --no-daemon
BUILD SUCCESSFUL
48 tests, 0 failures, 0 skipped
```

PostgreSQL Testcontainers coverage includes:

- fresh V1-to-V4 Flyway migration;
- V3-to-V4 upgrade with existing-company preservation;
- active-session uniqueness under concurrent inserts;
- concurrent OTP validation with exactly one winner;
- concurrent resend with exactly one email publication.

Unit/architecture coverage includes:

- repeated begin and email normalization;
- secure OTP hashing and captured-log secrecy;
- success, invalid OTP, maximum attempts, OTP/session expiry, resend cooldown;
- stale versions and illegal transitions;
- authoritative status/resume state;
- signed-context tampering, expiry, rotation, and revocation;
- company email/session binding and company-creation replay;
- owner binding and context consumption;
- compatibility adapter delegation;
- public-controller authorization documentation.

Frontend production build:

```text
npm.cmd run build
Build complete
```

The frontend build retains four existing warning groups: two unrelated missing exports, bundle-size limits, and existing toolchain/browser-data deprecations. Slice 1 introduced no new warning category.

## Commits

- `b0896ff` — durable onboarding session schema and persistence model.
- `e11075e` — state transitions, verification binding, authoritative APIs, signed context, structured errors, and secure compatibility routing.
- `d5d03fc` — frontend propagation of backend-issued verified context.
- `9d6e71e` — PostgreSQL migration/concurrency tests and Flyway compatibility correction.
- `06aea10` — owner-to-session binding and final context replay prevention.

## Performance and compatibility impact

- Begin uses one transaction-scoped advisory lock keyed by normalized email/purpose.
- Mutations use indexed row lookups and short pessimistic locks.
- BCrypt cost remains the configured verification encoder cost.
- Storage adds one session row and one reusable challenge row per registration attempt.
- Existing tenants are not disabled or forced through onboarding.
- Legacy verification request/validate/resend contracts remain temporarily available but use the new security model.

## Accepted limitations and next-slice boundary

- Durable email delivery/outbox and provider-independent retry delivery remain part of later reliability work; database verification correctness does not depend on Kafka delivery.
- The temporary verification compatibility endpoints should be removed after all clients adopt the versioned onboarding API.
- Existing project-wide Gradle 9 deprecation and `MailService` deprecation warnings predate Slice 1.
- Commercial plan/trial state, payment, expanded tenant bootstrap, and backend-owned setup steps remain explicitly out of scope.

## Exit decision

All Slice 1 security, migration, concurrency, build, frontend compatibility, and scope criteria pass. Slice 1 is complete and production-ready within its defined boundary. Slice 2 must not begin until this report is accepted.
