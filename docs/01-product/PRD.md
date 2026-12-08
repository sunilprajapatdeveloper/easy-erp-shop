# Product Requirements Document

| Field | Value |
|---|---|
| Document status | Proposed (owner approval required) |
| Last updated | 2026-12-08 |
| Baseline commit | `15755a8` |
| Requirement register | [REQUIREMENTS_CATALOG.md](REQUIREMENTS_CATALOG.md) (canonical for IDs and status) |

## 1. Product surfaces

| Surface | Users | Current state | Code location |
|---|---|---|---|
| ERP administrative portal | Owner, managers, finance, warehouse staff | Largest part of the SPA; many modules partial | `frontend/src/pages/*` (except below) |
| POS application | Cashiers | Exists inside the same SPA (`pages/Sales`, POS components, mobile scanner page) | `frontend/src/pages/Sales`, `MobileScannerPage.vue` |
| Merchant storefront | Shoppers | Mock pages, no API calls | `frontend/src/pages/BestElectronicsShop` |
| Multi-vendor marketplace | Sellers, shoppers, platform ops | Not started | — |
| Customer portal | Customers | Not started | — |
| Platform administration | Platform operators | Not separated from tenant settings | `SubscriptionPlanController`, `VerificationAdminController` guarded by tenant `SYSTEM_SETTING` |

Proposed: ERP and POS remain one SPA for M1 with a dedicated POS layout/route group; storefront becomes a separate public app (SEO, performance, different auth) at M4.

## 2. Personas

| Persona | Goals | Key needs |
|---|---|---|
| Tenant owner | Set up business, see profit, control staff | Onboarding, dashboard, permissions |
| Store manager | Run a branch | Stock, transfers, staff, daily sales |
| Cashier | Bill quickly | Scanner/keyboard POS, split payment, receipts, returns |
| Warehouse operator | Accurate stock | Receipts, adjustments, transfers, counts |
| Purchase manager | Replenish | POs, receipts, supplier returns |
| Accountant | Correct books | Ledgers, invoices, GST data, reconciliation |
| Platform operator | Run the SaaS | Plans, tenants, support access with audit |
| Shopper (M4) | Buy online | Catalog, cart, checkout, tracking |
| Marketplace seller (M5) | Sell on platform | Listings, orders, settlements |

## 3. Core business workflows (M1 scope)

1. **Onboard**: verify email → company → owner → plan → pay/trial → bootstrap tenant (steps 1–5 VERIFIED; bootstrap NOT_STARTED).
2. **Configure**: warehouses, users/roles, taxes, currencies, POS settings.
3. **Catalog**: products, categories, brands, units, per-warehouse price/tax; import.
4. **Stock in**: PO → goods receipt → stock movement → supplier bill → payment.
5. **Sell (POS)**: scan → server-priced cart → discounts/promotions → split tender → sale + stock movement + journal + receipt in one idempotent command.
6. **Return/refund**: sale return → stock back → credit note/refund → reversal journal.
7. **Move stock**: adjustment, transfer (dispatch/receive).
8. **Report**: daily sales, stock valuation, P&L from ledgers.

## 4. Functional requirements by module

Summarized; IDs and statuses are canonical in the catalog.

| Module | M1 must-have | Later |
|---|---|---|
| Security & identity | REQ-SEC-001…010 | SSO, MFA |
| Onboarding & subscription | REQ-ONB-001…007 | Plan upgrades/downgrades, coupons |
| Organization | REQ-ORG-001…004 | Separate branch entity if needed |
| Catalog | REQ-CAT-001, -002, -005 | Variants (REQ-CAT-003) for apparel M3; batches/serials M3 |
| Inventory | REQ-INV-001…004 | Reservations for e-commerce (M4), alerts |
| POS & sales | REQ-POS-001…005, -007 | Quotations, shifts, shipment |
| Procurement | REQ-PUR-001, -002, -004 | Returns, landed cost |
| Finance | REQ-FIN-001…003 (core) | Full accounting, multi-currency posting |
| CRM | REQ-CRM-001 | Loyalty |
| Reporting | REQ-RPT-001, -002 (core set) | BI |
| Storefront / marketplace | — | M4 / M5 |

## 5. Non-functional requirements

See NFR table in the catalog and [TRD.md](../02-architecture/TRD.md). Highlights: server-authoritative money, tenant isolation, idempotency, WCAG 2.2 AA target, p95 latency targets, RPO/RTO proposals.

## 6. Module boundaries

Boundaries (target bounded contexts) are defined in [DOMAIN_MODEL.md](../02-architecture/DOMAIN_MODEL.md): Identity & Access, Tenancy & Subscription, Catalog, Inventory, Sales/POS, Procurement, Payments, Accounting, Customers/CRM, Storefront, Marketplace, Reporting, Platform services (media, notification, import/export, AI).

## 7. MVP scope (M1) and acceptance

M1 is accepted when, on a fresh install built from migrations:

- AC-M1-01: A new business completes onboarding and lands in a usable tenant without manual DB work.
- AC-M1-02: Two cashiers selling the last unit concurrently produce exactly one sale.
- AC-M1-03: Retrying a checkout request with the same idempotency key returns the original sale.
- AC-M1-04: Every sale, payment, refund and goods receipt produces balanced journal entries; trial balance = 0.
- AC-M1-05: Stock on hand for any product/warehouse equals the sum of its movements.
- AC-M1-06: No API accepts client-computed totals, tax or exchange rates as authoritative.
- AC-M1-07: Cross-tenant and cross-warehouse negative tests pass for every controller family.
- AC-M1-08: Core reports reconcile to ledgers.
- AC-M1-09: Release gates in IMPLEMENTATION_GATES §6 pass.

## 8. Future release scope

M3 adds variants, batches/serials workflows, GST-ready invoicing, multi-branch transfers polish, accessibility audit. M4 adds the storefront. M5 adds marketplace (after DEC-0014). M6 adds BI and AI. See [MASTER_ROADMAP.md](../07-planning/MASTER_ROADMAP.md).

## 9. Open product questions

| Question | Needed by |
|---|---|
| Is "branch" a warehouse, or a separate store entity owning one or more warehouses? | Phase 04 |
| Fractional quantities (kg, litres)? `ProductStock.quantity` is `Integer` today | Phase 04 |
| Offline POS required for pilot? | Phase 05 |
| Which payment methods at pilot (cash, UPI via Razorpay, card terminal)? | Phase 05 |
| Target pilot business type | M2 planning |
