# Master Roadmap

| Field | Value |
|---|---|
| Document status | Proposed (requires owner approval) |
| Last updated | 2026-12-08 |
| Baseline commit | `15755a8` |
| Canonical for | Milestones, phase content, dependency order, risks, deferred capabilities |

Ordering is by dependency, not calendar. No dates are committed. Phase statuses: [PHASES.md](PHASES.md). Requirements: [REQUIREMENTS_CATALOG.md](../01-product/REQUIREMENTS_CATALOG.md).

## 1. Release milestones

| Milestone | Contents | Requires phases | Release gates |
|---|---|---|---|
| M0 Internal development baseline | Fresh install from migrations starts in `validate` mode; CI green; lint clean; reproducible local stack | 01 | GATE-REL-001, -002 |
| M1 ERP/POS MVP | Onboarding → tenant bootstrap; products/warehouses/stock ledger; POS checkout (cash + one gateway); purchases & GRN; minimal posting ledger; core reports | 01–07 (core slices), 11 (core) | All GATE-REL |
| M2 Pilot business deployment | M1 + operations: backups/restore drill, monitoring, support runbook, one real business on a staging-like production | M1 + 14 (pilot subset) | All GATE-REL + pilot agreement |
| M3 Production-ready ERP/POS | Pilot feedback fixed; multi-branch; returns/refunds; GST-ready invoicing; accessibility audit | M2 + 08, 12 | All GATE-REL |
| M4 Merchant e-commerce MVP | Public storefront per tenant using shared catalog/stock/checkout/payments | M3 + 09 | All GATE-REL |
| M5 Multi-vendor marketplace MVP | Seller onboarding, listings, order split, commission, settlements | M4 + 10 | All GATE-REL + legal review |
| M6 Advanced enterprise | BI, AI assistance, integrations, advanced automation | M3+ and 11, 13 | All GATE-REL |

## 2. Dependency graph

```mermaid
flowchart LR
  P00[00 Recovery] --> P01[01 Foundation]
  P01 --> P02[02 Security/Platform]
  P01 --> P03[03 Onboarding/Subscription]
  P02 --> P03
  P01 --> P07c[07-core Posting ledger]
  P03 --> P04[04 Product/Inventory]
  P04 --> P05[05 POS/Sales]
  P07c --> P05
  P04 --> P06[06 Procurement]
  P07c --> P06
  P05 --> P07[07 Finance full]
  P06 --> P07
  P05 --> P08[08 CRM]
  P05 --> P09[09 E-commerce]
  P07 --> P09
  P09 --> P10[10 Marketplace]
  P05 --> P11[11 Reports/BI]
  P06 --> P11
  P07 --> P11
  P01 --> P12[12 UI/UX system]
  P02 --> P13[13 AI/Integrations]
  P11 --> P14[14 Production release]
```

"07-core" is the minimal posting ledger (DEC-0009) pulled forward so POS and procurement post balanced entries from day one.

## 3. Phase content

Each phase lists: objective · business value · preserve · missing · tasks · security · testing · docs · risks · entry/exit. Acceptance authority for every phase is the owner.

### Phase 01 — Engineering foundation
Full plan: [PHASE-01-ENGINEERING-FOUNDATION.md](phases/PHASE-01-ENGINEERING-FOUNDATION.md).
- **Objective:** safe, reproducible, verifiable development. **Value:** every later phase becomes cheaper and less risky.
- **Preserve:** 67 passing tests, Flyway V1–V6, fail-closed security.
- **Missing:** schema parity (F-DB-01), CI, lint baseline, config standardization, API error contract, security regression in CI, design tokens, observability standards, restore drill.
- **Exit:** M0 achieved.

### Phase 02 — Security & platform foundation
- **Objective:** close remaining identity/platform gaps on top of H-P1.
- **Preserve:** `AuthenticatedUser`, `BusinessPermissionRules`, `WarehouseAccessService`, onboarding token service, tests.
- **Missing:** refresh tokens + rotation + revocation (token version), login and OTP throttling per account/IP, password reset & change flow, security headers/CSP, CORS from configuration, audit log of security-relevant actions, platform-administrator role separated from tenant `SYSTEM_SETTING`, finer permissions (refund, export) noted as H-P1 debt, session/device listing.
- **Security:** threat model updates; negative tests for every new path. **Testing:** auth integration tests on PostgreSQL.
- **Risks:** breaking existing clients when token model changes → versioned rollout.
- **Exit:** zero open High findings in [SECURITY.md](../04-security/SECURITY.md#open-findings) items SEC-F01…F06.

### Phase 03 — Tenant onboarding & subscription
- **Objective:** one idempotent path from email verification to an active, usable tenant.
- **Preserve:** H-P2-S1..S3 (sessions, entitlement intents, payment intents, provider ledger, outbox).
- **Missing:** H-P2-S4 tenant bootstrap (default role, base currency, warehouse, settings) as a resumable saga; subscription activation from verified payment/trial; plan limits enforcement (users, warehouses, terminals); renewal, expiry, grace, cancellation; refund reconciliation workflow; setup wizard driven by server state; removal of legacy verification compatibility endpoints; Razorpay sandbox smoke test.
- **Testing:** repeated/concurrent bootstrap yields one tenant; failure leaves no usable partial tenant.
- **Exit:** H-P2 exit gate from historical analysis met.

### Phase 04 — Product, warehouse & inventory
- **Objective:** authoritative, auditable stock.
- **Preserve:** product/price/stock/tax per warehouse model; tenant-scoped repositories; batches/serials entities.
- **Missing:** movement ledger + atomic balance (DEC-0008); reservations; "sellable" definition; variants (no variant entity found — verify in task); barcode uniqueness per tenant; transfers and adjustments posting movements; stock valuation method; reconciliation job.
- **Testing:** parallel decrement cannot oversell; balance = Σ movements.
- **Risks:** data migration of existing quantities into opening-balance movements.

### Phase 05 — POS & sales management
- **Objective:** a sale completes reliably in one server-owned command.
- **Preserve:** sale calculation services (`SaleCalculationServiceImpl`, `TaxCalculationServiceImpl`, `RoundingCalculationServiceImpl`, discount/promotion engines), scanner WebSocket security, POS UI.
- **Missing:** idempotent checkout command; server-side price/tax/discount authority; split tenders; receipt/invoice numbering per tenant/branch; quotations → sale conversion (UI routes restored only after tests); returns/refunds with reversal postings; shift/cash-drawer sessions; offline policy decision.
- **Dependencies:** Phase 04 ledger, 07-core posting.
- **Testing:** duplicate retry creates one sale; concurrent last-unit checkout; totals recomputed server-side.

### Phase 06 — Procurement & supplier management
- **Objective:** PO → goods receipt → supplier bill → payment, with returns.
- **Preserve:** purchase, purchase-return entities/services, supplier CRUD.
- **Missing:** explicit state machine; partial receipts; GRN posting stock movements; landed cost; supplier ledger.

### Phase 07 — Payments, finance & accounting
- **07-core (pulled forward):** tenant chart of accounts, journal entries (balanced, immutable, reversal-only), posting rules for sale/payment/refund/purchase/stock.
- **07-full:** payment allocations, credit notes, customer/supplier subledgers, bank/cash reconciliation, exchange gain/loss with server-selected rates, GST-ready tax invoices and returns data, period close, refund lifecycle for gateways (completing `RazorpayRefundCreatedHandler` TODO), retirement of simulated payment strategies.
- **Risks:** statutory requirements need professional review (see PRIVACY_OPERATIONS §legal).

### Phase 08 — CRM & customer management
Customer groups, loyalty accrual/redemption on ledger, communication preferences and consent, customer statements, privacy requests (export/correct/delete with retention exceptions).

### Phase 09 — E-commerce platform (merchant storefront)
Public tenant storefront (replacing `pages/BestElectronicsShop` mock pages), catalog API with sellability rules, cart/wishlist, guest and account checkout reusing Phase 05 checkout and Phase 07 payments, order lifecycle, shipping integration (current shipment code is empty), SEO, performance budgets.

### Phase 10 — Multi-vendor marketplace
Requires DEC-0014. Seller onboarding and verification, listing moderation, catalog matching, order split per seller, commission engine, seller payouts/settlements, disputes/returns, marketplace legal obligations review.

### Phase 11 — Reports & BI
Reports computed from journals and stock movements (placeholder report classes replaced), dashboard (currently commented out) on governed queries, exports, scheduled reports; reconciliation tests (report totals = ledger).

### Phase 12 — UI/UX & omnichannel
Apply [DESIGN_SYSTEM.md](../03-design/DESIGN_SYSTEM.md) across surfaces, POS keyboard-first redesign, storefront mobile-first, WCAG 2.2 AA audit, route-level code splitting, removal of duplicate CSS imports.

### Phase 13 — AI, automation & integrations
Fix AI schema (part of P01-007), define tenant data boundary and opt-in, cost/usage caps (tables exist in code), provider abstraction completion, audit of prompts/tool executions, integrations (accounting export, shipping, SMS).

### Phase 14 — Production readiness & release
HA topology decision, TLS, secret manager, monitoring/alerting/SLOs, backup encryption/offsite/PITR, DR drill, load and security testing, runbooks, launch checklist.

## 4. Prioritized workstreams (next ~3 phases)

| Order | Item | Priority | Reason |
|---|---|---|---|
| 1 | P01-007.1 schema parity | P0 | Production-mode startup impossible |
| 2 | P01-001/P01-010 reproducible build + CI | P0 | No automated gate exists |
| 3 | P01-005 lint error baseline | P1 | 44 lint errors incl. `no-undef`, `vue/no-dupe-keys` (possible real bugs) |
| 4 | P01-008 security regression baseline in CI | P0 | Protect H-P1/H-P2 guarantees |
| 5 | P01-002 config standardization | P1 | Hard-coded API URL/CORS, `show-details=always` |
| 6 | Phase 02 login throttling + token revocation | P0 for release | High findings |
| 7 | Phase 03 tenant bootstrap | P1 | Onboarding cannot produce a usable tenant end-to-end |
| 8 | 07-core + Phase 04 ledger | P0 for POS release | Financial/stock integrity |

## Risks

| ID | Risk | Likelihood | Impact | Mitigation | Owner |
|---|---|---|---|---|---|
| RISK-0001 | 14 commits (all H-P2 work) exist only locally | Medium | High | Owner pushes or backs up; agents may not push | Owner |
| RISK-0002 | Schema drift masked by `ddl-auto=update` | Certain (observed) | Critical | P01-007.1 + parity test in CI | Phase 01 |
| RISK-0003 | Stock oversell under concurrency | High in multi-terminal use | High | DEC-0008, Phase 04 | Phase 04 |
| RISK-0004 | Simulated payment strategies used in real sales | Medium | Critical | Disable/flag before any pilot; Phase 07 | Phase 05/07 |
| RISK-0005 | Single maintainer; knowledge loss | High | High | This documentation set; MEMORY.md discipline | Owner |
| RISK-0006 | Outdated runtimes (Spring Boot 3.4 line, Node 18) miss security fixes | High | Medium | P01-003 upgrade plan | Phase 01 |
| RISK-0007 | Statutory (GST, DPDP, e-commerce) requirements misread | Medium | High | Professional legal/tax review before M2/M4/M5 | Owner |
| RISK-0008 | Stash/branch work lost or re-implemented | Medium | Medium | DEC-0004 review | Owner |
| RISK-0009 | Scope breadth (ERP+POS+e-commerce+marketplace+AI) | High | High | Milestone discipline; marketplace and AI deferred until M3 | Owner |

## Deferred capabilities

| Capability | Deferred to | Reason |
|---|---|---|
| Marketplace | Phase 10 / M5 | Needs commerce, settlement and legal foundations |
| AI assistance | Phase 13 / M6 | Not on transaction path; schema currently broken |
| Microservice extraction | Only on criteria in ARCHITECTURE | No current need |
| Offline-first POS | Decision in Phase 05 | Large consistency cost; needs explicit requirement |
| Cloud storage providers beyond one | Phase 13 | 11 unsupported operations; keep one verified provider |
| SMS notifications | Phase 08/13 | Controller empty |
| Kubernetes / service mesh | Not planned | Operationally unjustified at current scale |
