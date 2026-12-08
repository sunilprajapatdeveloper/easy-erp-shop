# Domain Model

| Field | Value |
|---|---|
| Document status | AS-IS from entities (Verified); bounded contexts, aggregates and state machines Proposed |
| Last updated | 2026-12-08 |
| Baseline commit | `15755a8` |

## 1. Bounded contexts and current entities

| Context (target module) | Entities today (`model/entity`) | Notes |
|---|---|---|
| Identity & Access | `User`, `Role`, `Permission`, user-warehouse link, `UserProfile` (unmigrated) | Roles per tenant (V3) |
| Tenancy & Subscription | `Company`, `CompanySubscription`, `SubscriptionPlan` (+ features/regions), `OnboardingSession`, `EmailVerification`, `OnboardingEntitlementIntent`, `OnboardingPaymentIntent` | Onboarding is the most mature context |
| Organization settings | `Warehouse`, `CompanyCurrency`, `WarehouseCurrency`, `Currency`, `ExchangeRate`, settings entities (branding, security, SMTP, SMS, tax, shipping provider, social media, online ordering, POS general/receipt, loyalty, cache, payment gateway) | Many settings aggregates |
| Catalog | `Product`, `Category`, `Brand`, `ProductUnit`, `ProductPrice`, `ProductTax`, `ProductBatch`, `ProductSerial`, `Media` | Price/tax per warehouse |
| Inventory | `ProductStock`, `Adjustment`/`AdjustmentProduct`/`AdjustmentType`, `Transfer`/`TransferProduct` | `StockAdjustment`, `StockAlert` are empty files |
| Sales / POS | `Sale`, `SaleProduct`, `SaleReturn`, `SaleReturnProduct`, `Quotation`, `QuotationProduct`, `BarcodeScanner`, `Discount*`, `Promotion*` (unmigrated) | `Shipment` empty |
| Procurement | `Purchase`, `PurchaseProduct`, `PurchaseReturn`, `PurchaseReturnProduct`, `Supplier` | No GRN |
| Payments | `Payment`, `PaymentTransactionLog`, `PaymentGatewaySettings`, provider event ledger, outbox | Generic + onboarding paths |
| Accounting | — | Not started |
| Customers | `Customer`, `Expense` (finance) | — |
| Platform | `ImportExportJob`, `ImportError` (unmigrated), AI entities (unmigrated) | — |

## 2. Proposed aggregates and invariants

| Aggregate (root) | Contains | Invariants |
|---|---|---|
| Tenant (`Company`) | settings references | All tenant data carries its `company_id`; lifecycle `onboarding_lifecycle` |
| OnboardingSession | challenge, entitlement intents, payment intents | One active session per email/purpose; one active entitlement; transitions validated; version checked |
| Product | prices/taxes per warehouse, media refs | SKU/barcode unique per tenant; sellable = active + warehouse mapping with price & tax |
| StockItem (product × warehouse) | balance projection | on_hand ≥ 0 unless negative-stock policy allows; on_hand = Σ movements |
| StockMovement | — | Immutable; references authorized source document; idempotency key unique |
| Sale | lines, applied discounts, tenders | Totals computed server-side; posted sale immutable; returns reference original lines and cannot exceed sold qty |
| Purchase / GoodsReceipt | lines | Received ≤ ordered (unless over-receipt policy) |
| Payment | allocations | Σ allocations ≤ amount; provider-confirmed state only from verified events |
| JournalEntry | lines | Σ debit = Σ credit; immutable after posting |
| SellerSettlement (future) | lines | Payout = sales − commission − refunds − fees, reconciled |

## 3. Value objects (proposed)

`Money(amount: BigDecimal, currency: ISO-4217)`, `Quantity(value, uom)`, `TaxBreakdown(components[])`, `ExchangeRate(from, to, rate, effectiveAt, source)`, `IdempotencyKey`, `TenantId`, `WarehouseId`, `Sku`, `Barcode`, `EmailAddress (normalized)`.

## 4. Domain events (proposed; dispatched via outbox)

`TenantBootstrapped`, `SubscriptionActivated`, `ProductCreated`, `StockMoved`, `StockReserved`, `SaleCompleted`, `SaleReturned`, `PaymentCaptured`, `PaymentRefunded`, `GoodsReceived`, `JournalPosted`, `OrderPlaced` (storefront), `SellerSettlementCreated`. Existing: onboarding payment completed/failed events (H-P2-S3).

## 5. State machines

### 5.1 Onboarding (Verified, H-P2-S1..S3)

```mermaid
stateDiagram-v2
  [*] --> PENDING_VERIFICATION
  PENDING_VERIFICATION --> EMAIL_VERIFIED
  PENDING_VERIFICATION --> EXPIRED
  PENDING_VERIFICATION --> REVOKED
  PENDING_VERIFICATION --> LOCKED
  EMAIL_VERIFIED --> PLAN_SELECTED
  EMAIL_VERIFIED --> EXPIRED
  EMAIL_VERIFIED --> REVOKED
  PLAN_SELECTED --> PAYMENT_PENDING: amount due
  PLAN_SELECTED --> TENANT_BOOTSTRAPPING: free / trial
  PAYMENT_PENDING --> TENANT_BOOTSTRAPPING: verified capture
  TENANT_BOOTSTRAPPING --> ACTIVE_proposed: Slice 4 (not started)
```

Exact enum values: `model/enums/OnboardingState.java` (`PENDING_VERIFICATION, EMAIL_VERIFIED, PLAN_SELECTED, PAYMENT_PENDING, PAYMENT_COMPLETED, TENANT_BOOTSTRAPPING, EXPIRED, REVOKED, LOCKED`) and `OnboardingPaymentState.java` (`PAYMENT_INITIATING … PAYMENT_EXPIRED`). There is no completed/active onboarding state yet; `ACTIVE_proposed` is a Phase 03 proposal.

### 5.2 Sale (Proposed)

```mermaid
stateDiagram-v2
  [*] --> DRAFT
  DRAFT --> COMPLETED: checkout command (stock + tenders + journal)
  DRAFT --> CANCELLED
  COMPLETED --> PARTIALLY_RETURNED
  PARTIALLY_RETURNED --> RETURNED
  COMPLETED --> RETURNED
```

Existing enums `SaleStatus`, `OrderStatus`, `PaymentStatus` must be reconciled to this in Phase 05. Finding: `SaleStatus` and `PurchaseStatus` are identical lists (`PENDING, PROCESSING, SHIPPED, IN_TRANSIT, DELIVERED, COMPLETED, CANCELLED, RETURNED`) — they mix document state with fulfilment state and give purchases shipping states.

### 5.3 Purchase (Proposed)

`DRAFT → ORDERED → PARTIALLY_RECEIVED → RECEIVED → BILLED → PAID`, with `CANCELLED` from DRAFT/ORDERED. Existing `PurchaseStatus` to be mapped.

### 5.4 Transfer (Proposed)

`DRAFT → DISPATCHED (movement out, in-transit) → RECEIVED (movement in) | CANCELLED (reversal)`.

### 5.5 Payment (Proposed for ERP; onboarding already implements an equivalent)

`CREATED → PENDING_PROVIDER → CAPTURED → (PARTIALLY_)REFUNDED`; `FAILED`, `EXPIRED`. Cash: `CREATED → CAPTURED` immediately. Only verified provider evidence moves to CAPTURED/REFUNDED.

## 6. Relationships (high level)

```mermaid
erDiagram
  COMPANY ||--o{ WAREHOUSE : owns
  COMPANY ||--o{ USER : employs
  USER }o--o{ WAREHOUSE : assigned
  COMPANY ||--o{ PRODUCT : owns
  PRODUCT ||--o{ PRODUCT_PRICE : "per warehouse"
  PRODUCT ||--o{ PRODUCT_TAX : "per warehouse"
  PRODUCT ||--o{ PRODUCT_STOCK : "per warehouse"
  WAREHOUSE ||--o{ SALE : records
  SALE ||--o{ SALE_PRODUCT : lines
  CUSTOMER ||--o{ SALE : buys
  SALE ||--o{ PAYMENT : "settled by (reference_type/id)"
  SUPPLIER ||--o{ PURCHASE : supplies
  PURCHASE ||--o{ PURCHASE_PRODUCT : lines
```

Payments reference documents polymorphically (`PaymentSourceType` + `reference_id`) — no foreign key; integrity relies on service code (see DATA_MODEL).
