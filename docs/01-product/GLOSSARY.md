# Glossary

| Field | Value |
|---|---|
| Document status | Canonical terminology (Proposed resolutions marked) |
| Last updated | 2026-12-08 |
| Baseline commit | `15755a8` |

## 1. Terminology conflicts found in source and their resolution

| Concept | Names in code | Canonical term (proposed) | Notes |
|---|---|---|---|
| Tenant | `Company`, `companyId`, `X-Company-Id` header | **Tenant** (business concept) = `Company` (code) | Keep `company` in code; "tenant" in docs |
| Role | `Role` entity, `GroupController` at `/api/v1/roles`, UI "Group & Permission", empty `PermissionGroup` | **Role** | "Group" in UI to be renamed in Phase 12 |
| Branch | Not modeled; warehouses carry location | **Warehouse** (stock location); **Branch** undefined | Open question in PRD §9 |
| Sale vs order | `Sale`, `SaleSource`, `SalesChannel`, `OrderStatus` | **Sale** (completed commercial document); **Order** (online, may precede sale) | Formalize in Phase 09 |
| Return | `sale_return`, `/api/v1/sales-return`, `purchase_return` | **Sales return**, **Purchase return** | Table names singular legacy |
| Product unit | `ProductUnit`, `/api/v1/units`, `UnitType` | **Unit of measure (UoM)** | — |
| Code naming | Backend group `nextpos.app`, Gradle project `nextpos`, frontend package `EasyERPShop`, README "Easy ERP Shop" | Product name **EasyErpShop**; package rename **not** planned (cost > value) | Record only |
| Service interfaces | package `service/interf` | — | Legacy naming retained |

## 2. Business terms

| Term | Definition |
|---|---|
| Tenant | A subscribing business; owns all its data; identified by `company_id`. |
| Tenant owner | User who created the tenant; tenant-wide access (bypasses warehouse assignment). |
| Platform operator | Staff of the SaaS provider; must not use tenant roles (role not yet modeled). |
| Warehouse | A physical or logical stock location with its own prices, taxes, currencies, staff assignment. |
| Warehouse assignment | Link `user_warehouses` granting a non-owner access to a warehouse. |
| SKU | Tenant-unique stock-keeping identifier of a sellable item. |
| Variant | A sellable variation (size/colour) of a product with own SKU (not implemented). |
| Batch / lot | Group of units with shared expiry/manufacture data (`ProductBatch`). |
| Serial number | Identifier of one unit (`ProductSerial`). |
| Stock on hand | Physical quantity in a warehouse. |
| Reserved quantity | Quantity promised to open orders, not yet shipped. |
| Available quantity | On hand − reserved (− safety stock, if configured). |
| Stock movement | Immutable record of a quantity change with reason and source document (proposed DEC-0008). |
| Adjustment | Movement correcting stock for damage, count variance, etc. |
| Transfer | Movement pair: dispatch from source, receive at destination, with in-transit state. |
| Purchase order (PO) | Commitment to buy from a supplier. |
| Goods receipt (GRN) | Record of goods physically received against a PO. |
| Quotation | Price offer to a customer; may convert to a sale. |
| POS | Point-of-sale counter application for cashiers. |
| Tender | A payment method used to settle a sale (cash, card, UPI…); split tender = several. |
| Checkout command | Single idempotent server operation creating sale, movements, payments, postings. |
| Idempotency key | Client-supplied key making retries return the original result. |
| Entitlement intent | Immutable record of a plan decision during onboarding (H-P2-S2). |
| Payment intent | Onboarding payment attempt bound to an entitlement (H-P2-S3). |
| Outbox | Table where events are written in the same transaction as the state change, then dispatched. |
| Provider event ledger | Record of processed gateway webhook events for replay protection. |

## 3. Finance & tax terms

| Term | Definition |
|---|---|
| Base currency | Tenant's accounting currency. |
| Transaction currency | Currency of a document; converted with a server-selected exchange rate. |
| Journal entry | Set of debit/credit lines that must balance; immutable once posted. |
| Posting | Creating journal entries from a business document. |
| Reversal | New entry negating a posted one; replaces deletion. |
| Credit note | Document reducing an invoiced amount (returns, discounts after sale). |
| Allocation | Assignment of a payment to one or more documents. |
| Settlement | Payout to a marketplace seller after commission and adjustments. |
| GST | India's Goods and Services Tax (CGST/SGST/IGST components); `TaxCategory`, `TaxInclusionType` exist in code. |
| HSN/SAC | Classification codes for goods/services on GST invoices. |
| Rounding | Final total adjustment (`RoundingCalculationServiceImpl`, `roundingAmount`). |

## 4. Security & engineering terms

| Term | Definition |
|---|---|
| Fail-closed | Unknown or unmapped requests are denied (`BusinessApiAuthorizationManager`). |
| IDOR/BOLA | Accessing another tenant's object by guessing its ID; prevented by tenant-qualified queries. |
| RBAC / ABAC | Role-based / attribute-based access control (see RBAC_ABAC.md). |
| Signed onboarding context | Short-lived JWT for unauthenticated onboarding steps (`OnboardingTokenService`). |
| Schema parity | Database built from migrations matches JPA mappings (`validate` passes). |
| H-P1, H-P2-S1… | Historical phase identifiers (DEC-0005). |
| Phase 00…14, P01-001 | New roadmap phases and tasks. |
