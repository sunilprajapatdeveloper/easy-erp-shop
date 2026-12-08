# Definition of Done

| Field | Value |
|---|---|
| Document status | Proposed — binding on owner acceptance |
| Last updated | 2026-12-08 |
| Baseline commit | `15755a8` |

Implementation status, verification and owner acceptance are separate (see [IMPLEMENTATION_GATES.md](../08-governance/IMPLEMENTATION_GATES.md)). "Done" below means **Verified**; **Accepted** additionally needs the owner.

## 1. Task

- [ ] Authorized task ID; only authorized files changed; pre-existing changes untouched.
- [ ] Acceptance criteria in the task card met with evidence.
- [ ] Tests added/updated; they fail without the change; full backend suite green; frontend build green with no new warning category; lint clean for touched frontend files.
- [ ] Security: tenant/permission/warehouse negative tests for new or changed endpoints; no secrets or sensitive data in code, logs, fixtures.
- [ ] Data: migrations additive and tested (fresh + upgrade on PostgreSQL 15); money uses decimal with explicit scale; concurrency handled.
- [ ] API: problem-details errors; validation; idempotency for money/stock commands; pagination for lists.
- [ ] UI (if touched): tokens used; keyboard and focus; contrast; loading/empty/error/permission states; checked at desktop/tablet/mobile widths; no console errors; reduced motion honored.
- [ ] Observability: meaningful log lines with correlation ID; no sensitive data.
- [ ] Docs: CURRENT_STATE, REQUIREMENTS_CATALOG, MEMORY (if durable), DECISION_LOG (if decided), phase plan, NEXT_TASK updated.
- [ ] Regression: Phase 00 verification commands relevant to the area re-run and recorded.
- [ ] Agent stopped at the gate and proposed exactly one next task.

## 2. Module

- [ ] All module requirements in REQUIREMENTS_CATALOG at VERIFIED.
- [ ] Module invariants covered by critical tests ([TESTING.md](TESTING.md#critical-invariant-tests)).
- [ ] Cross-tenant negative tests for every endpoint family in the module.
- [ ] UI routes for the module enabled only when backend workflow tests pass (no commented-out or mock screens presented as working).
- [ ] Module documented in DOMAIN_MODEL/DATA_MODEL/BACKEND_SCHEMA.

## 3. Phase

- [ ] All tasks Verified; exit gates in the phase plan met with evidence.
- [ ] No open Critical; no new High security finding.
- [ ] Documentation reconciled; no contradictory claims.
- [ ] Owner acceptance recorded in PHASES.md.

## 4. Release (each milestone)

- [ ] All GATE-REL-001…007 satisfied.
- [ ] Hosted CI green on the release commit.
- [ ] Fresh install from migrations starts in `validate` mode.
- [ ] Backup/restore drill passed; rollback plan written.
- [ ] Monitoring and alerting active for the release topology.
- [ ] Accessibility checks on key flows passed (WCAG 2.2 AA target).
- [ ] Known limitations listed in README; no planned feature advertised as complete.
- [ ] Owner sign-off.
