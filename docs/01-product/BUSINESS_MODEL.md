# Business Model (Proposal)

| Field | Value |
|---|---|
| Document status | Proposed — every price, limit and percentage is illustrative (DEC-0020) |
| Last updated | 2026-12-08 |
| Baseline commit | `15755a8` |

No market research, demand data, competitor revenue or financial projection was produced in Phase 00. This document structures the decisions the owner must make.

## 1. Customer segments

| Segment | Primary value | Likely plan |
|---|---|---|
| Single-store retailer | Fast POS + stock + simple books | Starter |
| Multi-branch retailer / supermarket | Warehouse control, transfers, consolidated reports | Business |
| Wholesaler / distributor | Credit customers, procurement, GST invoicing | Business / Enterprise |
| Online merchant (M4) | Storefront on same stock | Add-on |
| Marketplace seller (M5) | Reach without own site | Commission |

## 2. What exists in code today

- `SubscriptionPlan` (with features and regions), `CompanySubscription`, `BillingCycle`, `PlanStatus`, `SubscriptionStatus` enums.
- Onboarding plan selection with server-side price, currency, interval, trial eligibility (H-P2-S2) and Razorpay payment for onboarding (H-P2-S3).
- **Not present:** plan-limit enforcement, renewal billing, proration, invoices for subscription fees, marketplace commissions.

## 3. Monetization options

| Option | Description | Pros | Cons | Engineering dependency |
|---|---|---|---|---|
| Tiered SaaS subscription (monthly/annual) | Plans by feature set | Predictable | Needs limit enforcement | REQ-ONB-006 |
| Per-warehouse / per-branch pricing | Price scales with locations | Matches value | Metering needed | Warehouse count limit |
| Per POS terminal | Price per active register | Familiar to retail | Terminal identity not modeled | New terminal entity |
| Premium modules | E-commerce, advanced accounting, AI as add-ons | Upsell | Feature flags per tenant | Entitlement model |
| Marketplace commission | % of seller GMV + fixed fee | Scales with GMV | Settlement, tax and legal complexity | Phase 10 |
| Enterprise deployment | Dedicated instance/on-prem | High ACV | Support burden | Ops maturity (Phase 14) |
| Onboarding & integration services | Paid setup, data import | Early cash | Not scalable | Import/export fixed |

**Recommendation:** start with tiered subscription + per-warehouse limit for M2/M3; add premium e-commerce module at M4; commission only at M5.

## 4. Illustrative plan structure (placeholders, not prices)

| Plan | Warehouses | Users | POS terminals | Modules |
|---|---|---|---|---|
| Starter | 1 | 3 | 1 | POS, inventory, basic reports |
| Business | up to N | up to M | up to K | + procurement, transfers, accounting |
| Enterprise | custom | custom | custom | + API access, dedicated support |

Values N, M, K and prices: **owner decision**.

## 5. Cost drivers

| Driver | Notes |
|---|---|
| Hosting (DB, app, Redis, Kafka) | Kafka + ZooKeeper is the heaviest optional component (DEC-0010) |
| Object storage & bandwidth | Product images |
| Email / SMS | Per message |
| Payment gateway fees | Razorpay per-transaction fees; GST on fees |
| AI provider usage | Must be capped per tenant (usage tables exist in code but not migrated) |
| Backups & monitoring | Required for release gates |
| Support & onboarding labour | Single maintainer risk (RISK-0005) |
| Compliance reviews | Legal/tax/accounting professionals |

## 6. Business risks

- Scope breadth vs single maintainer (RISK-0009).
- Statutory obligations (GST invoicing, data protection, e-commerce rules) — professional review required (RISK-0007).
- Payment gateway onboarding/KYC for the platform itself.
- Marketplace introduces liabilities (seller verification, grievance handling) beyond SaaS.

## 7. Decisions requiring owner approval

| Decision | Reference |
|---|---|
| Plan tiers, prices, limits, trial length | DEC-0020 |
| Whether per-terminal pricing is used | — |
| Marketplace commission model and payout cycle | Phase 10, DEC-0014 |
| Licence for the codebase (affects enterprise deployments) | DEC-0013 |
| Supported regions/currencies at launch | Phase 03 |
