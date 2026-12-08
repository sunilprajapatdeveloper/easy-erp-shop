# Product Vision — EasyErpShop

| Field | Value |
|---|---|
| Document status | Proposed (owner approval required) |
| Last updated | 2026-12-08 |
| Baseline commit | `15755a8` |

## Vision

One operating system for a growing retail business in India: run the store counter, the warehouse, the books and the online shop from a single source of truth — and later, sell through a shared marketplace without re-keying stock or orders.

## Mission

Give small and mid-sized retailers, wholesalers and distributors enterprise-grade correctness (stock that reconciles, money that balances, data that stays private) with the simplicity of a modern SaaS product.

## Problems solved

1. **Fragmented tools.** POS, inventory spreadsheets, accounting software and a separate web shop disagree with each other. EasyErpShop keeps one stock ledger and one financial ledger behind every channel.
2. **Untrustworthy numbers.** Oversold stock, double-charged retries and edited invoices. The platform treats idempotency, concurrency safety and immutable postings as product features.
3. **Multi-branch complexity.** Warehouse-scoped access, transfers and per-warehouse pricing/tax are first-class (already modeled: `ProductPrice`, `ProductTax`, `ProductStock` per warehouse).
4. **Cost of entry.** SaaS onboarding with self-service verification, plan selection and payment (built in historical Phase 2 slices 1–3).

## Target customers

| Segment | Fit now | Notes |
|---|---|---|
| Single-store retailer | Primary (M1) | POS + inventory + basic books |
| Multi-branch retailer / supermarket | Primary (M3) | Warehouse access control exists |
| Wholesaler / distributor | Secondary (M3) | Needs procurement, credit customers, GST invoicing |
| Online merchant | M4 | Storefront currently mock UI |
| Marketplace seller | M5 | Not started |

## Product pillars

1. **Correctness first** — tenant isolation, server-authoritative totals, ledgers.
2. **Fast operations** — POS optimized for scanner and keyboard.
3. **One catalog, many channels** — POS, storefront and marketplace share products, stock and payments.
4. **Self-service SaaS** — onboarding, subscription, configuration without vendor intervention.
5. **Assistive automation** — AI and automation only where it removes work and with tenant consent.

## Long-term objectives

- Reach M1 (ERP/POS MVP) and run one pilot business (M2) before expanding scope.
- Become production-ready for multi-branch retail (M3).
- Add merchant storefront (M4) and marketplace (M5) on the same commerce core.

## Differentiators (hypotheses — not validated by market research)

- Warehouse-level pricing/tax/stock and permissions out of the box.
- Commerce correctness (idempotent checkout, verified payments, immutable ledger) designed in, not retrofitted.
- Single platform from counter to marketplace for the Indian SMB context.

No market-size, demand or competitor figures are claimed; none were researched in Phase 00.

## Success indicators (proposed)

| Indicator | Measure |
|---|---|
| Correctness | 0 unreconciled stock or ledger differences in pilot |
| Operational speed | Median POS checkout ≤ 10 s for 5 scanned items (pilot measurement) |
| Onboarding | Self-service tenant ready to sell without support intervention |
| Reliability | Pilot availability target met (NFR-AVAIL-001) |
| Engineering health | CI green on `main`; zero open Critical/High security findings |

## Explicit non-goals

- Replicating Amazon/Flipkart infrastructure, scale or proprietary designs.
- Microservices, Kubernetes or multi-region deployment before a measured need.
- Payroll/HR, manufacturing (BOM/MRP) and full statutory filing automation in the current roadmap.
- Offline-first POS until a requirement and consistency design are approved.
- Supporting every cloud storage/AI provider simultaneously.

## Related

[PRD.md](PRD.md) · [BUSINESS_MODEL.md](BUSINESS_MODEL.md) · [MASTER_ROADMAP.md](../07-planning/MASTER_ROADMAP.md)
