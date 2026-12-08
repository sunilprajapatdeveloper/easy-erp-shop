# Phase Register

| Field | Value |
|---|---|
| Document status | Canonical phase register (Proposed numbering, DEC-0005) |
| Last updated | 2026-12-08 |
| Baseline commit | `15755a8` |

Detailed scope, dependencies and risks: [MASTER_ROADMAP.md](MASTER_ROADMAP.md). Gates: [IMPLEMENTATION_GATES.md](../08-governance/IMPLEMENTATION_GATES.md).

## Historical phase mapping

Historical phases come from `docs/production-readiness-analysis.md` (2026-08-01). They keep their IDs with an **H-** prefix. Historical completion is never downgraded because the new numbering differs.

| Historical ID | Historical name | Historical result | Phase 00 verification | Maps to new phase |
|---|---|---|---|---|
| H-P0 | Release containment & reproducible baseline | Partly done inside H-P1 (V1 baseline, compose without credential defaults, Flyway `validate`) | Flyway works; `validate` startup fixed in working tree by V7/V8 (F-DB-01, uncommitted); no CI | Phase 01 |
| H-P1 | Identity, tenancy & authorization | Complete, 2026-08-01, commits `1fb60be`…`0f59b8a` (32) | VERIFIED — ancestor of HEAD; tests pass in current suite | Phase 02 (completed baseline; remaining items in Phase 02) |
| H-P2-S1 | Durable onboarding session & email verification | Complete (local) | VERIFIED (automated) | Phase 03 |
| H-P2-S2 | Plan selection & entitlement intent | Complete (local) | VERIFIED (automated) | Phase 03 |
| H-P2-S3 | Onboarding payment, webhook ledger, outbox | Complete (local), "ready for acceptance" | VERIFIED (automated); Razorpay sandbox NOT RUN | Phase 03 |
| H-P2-S4 | Tenant bootstrap & subscription activation | Not started | NOT_STARTED | Phase 03 |
| H-P3 | Product-to-warehouse & inventory ledger | Not started | NOT_STARTED | Phase 04 |
| H-P4 | POS checkout & centralized payments | Not started | NOT_STARTED | Phase 05 + Phase 07 (invariants) |
| H-P5 | Purchases, returns, accounting, multi-currency | Not started | NOT_STARTED | Phase 06 + Phase 07 |
| H-P6 | Reporting, online store, secondary modules | Not started | NOT_STARTED | Phases 09, 11, 13 |
| H-P7 | Production operations | Not started | NOT_STARTED | Phase 14 (gates apply from every release) |

**Owner acceptance of historical work:** the H-P2-S1 report says "Slice 2 must not begin until this report is accepted" and S3 says "ready for acceptance". No acceptance record was found in the repository. Recorded as an open owner action (accept H-P1, H-P2-S1..S3 formally).

## Phase register

| Phase | Name | Status | Depends on | Entry gate (summary) | Exit gate (summary) | Acceptance authority |
|---|---|---|---|---|---|---|
| 00 | Project recovery & master planning | **Ready for Owner Review** | — | Owner authorization (given) | 37 canonical docs, verified baseline, one next task | Owner |
| 01 | Engineering foundation | Planned | 00 | Phase 00 accepted; NEXT_TASK authorized | Validate-mode startup on fresh DB; CI green; lint error-free; security regression suite in CI; local deploy + restore verified | Owner |
| 02 | Security & platform foundation | PARTIAL (H-P1 done) | 01 | Foundation CI in place | Refresh/revocation, login throttling, security headers/CSP, audit log, secrets policy, platform-admin role | Owner |
| 03 | Tenant onboarding & subscription | PARTIAL (S1–S3 done) | 01, 02 (auth items) | H-P2 slices accepted | Atomic/resumable tenant bootstrap, subscription activation, refund reconciliation path, setup wizard on server state | Owner |
| 04 | Product, warehouse & inventory | PARTIAL | 01, 03 | Schema parity | Movement ledger, atomic availability, variants/batches/serials rules, transfers/adjustments on ledger, concurrency tests | Owner |
| 05 | POS & sales management | PARTIAL | 04, 07-core | Ledger + pricing engine | Idempotent server-owned checkout, split tenders, receipts, returns/refunds, offline policy | Owner |
| 06 | Procurement & supplier management | PARTIAL | 04, 07-core | Ledger | PO → GRN → supplier invoice → payment state machine; purchase returns | Owner |
| 07 | Payments, finance & accounting | NOT_STARTED (core) | 01 | — | Chart of accounts, balanced journals, allocations, credit notes, GST-ready invoices, reconciliation | Owner |
| 08 | CRM & customer management | PARTIAL | 05 | — | Customer 360, loyalty on ledger, consent/privacy ops | Owner |
| 09 | E-commerce platform (merchant storefront) | SCAFFOLDED | 04, 05, 07 | Shared checkout | Public catalog, cart, checkout reuse, order lifecycle, customer accounts | Owner |
| 10 | Multi-vendor marketplace | NOT_STARTED | 09, DEC-0014 | Identity boundary decided | Seller onboarding/KYC, listings, order split, commission, settlements | Owner |
| 11 | Reports & business intelligence | SCAFFOLDED | 05, 06, 07 | Governed sources | Reports from ledgers/movements with reconciliation tests | Owner |
| 12 | UI/UX & omnichannel experience | PARTIAL | 01 (tokens) | Design tokens adopted | Design system applied to ERP/POS/storefront, WCAG 2.2 AA audit | Owner |
| 13 | AI, automation & integrations | SCAFFOLDED / BLOCKED | 01, 02 | Schema parity; data-boundary policy | Opt-in AI with tenant data boundaries, cost limits, audit | Owner |
| 14 | Production readiness & release | NOT_STARTED | all released scopes | Release gates | Operational runbooks, monitoring, DR drill, pen-test, launch | Owner |

Phase 12 is not "do UI last": token and component foundations start in Phase 01 (P01-011), and each feature phase applies them to the screens it touches. Security, testing, data integrity and design are cross-cutting requirements in every phase.

## Phase 00 — acceptance evidence

| Gate (from Phase 00 brief) | Status | Evidence |
|---|---|---|
| Repository baseline documented | Met | [CURRENT_STATE §1](../08-governance/CURRENT_STATE.md) |
| Source areas inspected / limitations recorded | Met with limitations | CURRENT_STATE §4, §12 |
| Historical docs reconciled, H-P1 preserved | Met | Table above; historical files unchanged |
| Architecture reconstructed | Met | [ARCHITECTURE.md](../02-architecture/ARCHITECTURE.md) |
| Module statuses evidence-based | Met | [REQUIREMENTS_CATALOG.md](../01-product/REQUIREMENTS_CATALOG.md) |
| Versions recorded | Met | [TECH_STACK.md](../05-engineering/TECH_STACK.md) |
| Build/test recorded accurately | Met | CURRENT_STATE §6 |
| DB/migration findings | Met | [DATA_MODEL.md](../02-architecture/DATA_MODEL.md) |
| Security/privacy findings | Met; legal applicability not verified against official sources | [SECURITY.md](../04-security/SECURITY.md), [PRIVACY_OPERATIONS.md](../04-security/PRIVACY_OPERATIONS.md) |
| UI/UX & design planning | Met | `docs/03-design/` |
| Product requirements & release boundaries | Met | [PRD.md](../01-product/PRD.md) |
| Roadmap with dependencies | Met | [MASTER_ROADMAP.md](MASTER_ROADMAP.md) |
| 37 canonical docs | Met | Validated at end of Phase 00 |
| One next task | Met | [NEXT_TASK.md](../08-governance/NEXT_TASK.md) |
| Application source unchanged; no unauthorized Git ops | Met | Final `git status`: only new docs + pre-existing wrapper change |
| Blockers and owner decisions listed | Met | CURRENT_STATE §11, DECISION_LOG |
