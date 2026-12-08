# RBAC and ABAC

| Field | Value |
|---|---|
| Document status | Actual model Verified; proposed roles/policies Proposed |
| Last updated | 2026-12-08 |
| Baseline commit | `15755a8` |

## 1. Actual model (verified)

- **Permissions** are the enum `model/enums/PermissionType.java` (121 values) persisted in `permissions`; roles (`roles`, tenant-scoped, case-insensitive unique name per tenant — V3) aggregate permissions via `role_permissions`.
- **Users** belong to one company and have roles; non-owner users have warehouse assignments (`user_warehouses`). The tenant owner has tenant-wide warehouse access.
- **Enforcement points:**
  1. `BusinessApiAuthorizationManager` + `BusinessPermissionRules`: path prefix → permission per HTTP method (GET/HEAD read, POST create, PUT/PATCH update, DELETE delete; other methods denied). Unknown `/api/**` paths denied.
  2. Some controllers add `@PreAuthorize` checks.
  3. `WarehouseAccessService` for warehouse-scoped records.
  4. STOMP interceptor requires `SALE_POS` and matching user/warehouse topics.
  5. Frontend route `meta` permissions (UX only), kept consistent by `FrontendPermissionMappingTest`.
- **Roles that exist as data:** tenant owner role created at onboarding per tenant; other roles are tenant-defined. There is no built-in cashier/manager/accountant role template and no platform-admin role.

### 1.1 Permission families (from `PermissionType`)

Dashboard widgets (10), Product (6 incl. `PRINT_BARCODE`), Adjustment (5), Transfer (5), Expense (5), Quotation (5), Purchase (5), Sale (7 incl. `SALE_POS`, `SALE_SHIPMENT`), Sale return (5), Purchase return (5), Customer (5), Supplier (5), User (5), System settings (6 incl. payment gateway, SMTP, SMS, receipt, clear cache), Permission (4), Warehouse (4), Category (4), Brand (4), Currency (4), Unit (4), Backup (4), Reports (14).

### 1.2 Path → permission mapping (verified excerpt)

| Path prefix | Read | Create | Update | Delete |
|---|---|---|---|---|
| `/api/v1/products` | PRODUCT_LIST | PRODUCT_CREATE | PRODUCT_EDIT | PRODUCT_DELETE |
| `/api/v1/products/product-{stocks,prices,taxes}` | PRODUCT_VIEW | PRODUCT_EDIT | PRODUCT_EDIT | PRODUCT_EDIT |
| `/api/v1/sales` | SALE_LIST | SALE_CREATE | SALE_EDIT | SALE_DELETE |
| `/api/v1/pos`, `/api/v1/scanner` | SALE_POS | SALE_POS | SALE_POS | SALE_POS |
| `/api/v1/payments` | SALE_PAYMENT_REPORT | SALE_CREATE | SALE_EDIT | SALE_DELETE |
| `/api/v1/promotions`, `/api/v1/discounts` | SALE_VIEW | SALE_EDIT | SALE_EDIT | SALE_EDIT |
| `/api/v1/purchases` | PURCHASE_LIST | PURCHASE_CREATE | PURCHASE_EDIT | PURCHASE_DELETE |
| `/api/v1/users` | USER_LIST | USER_CREATE | USER_EDIT | USER_DELETE |
| `/api/v1/roles`, `/api/permissions` | PERMISSION_LIST | PERMISSION_CREATE | PERMISSION_EDIT | PERMISSION_DELETE |
| `/api/v1/warehouses` | WAREHOUSE_LIST | WAREHOUSE_CREATE | WAREHOUSE_EDIT | WAREHOUSE_DELETE |
| `/api/v1/media` | PRODUCT_VIEW | PRODUCT_EDIT | PRODUCT_EDIT | PRODUCT_EDIT |
| `/api/v1/payment-gateway` | SYSTEM_SETTING_PAYMENT_GATEWAY (all) | | | |
| `/api/v1/smtp` | SYSTEM_SETTING_SMTP_CONFIGURATION (all) | | | |
| `/api/v1/subscription-plans`, `/api/v1/companies`, most settings, `/api/v1/admin/verifications`, `/api/ai/admin` | SYSTEM_SETTING (all) | | | |
| `/api/dashboard`, `/api/ai`, `/api/v1/health` | DASHBOARD (all) | | | |

Full list: `security/authorization/BusinessPermissionRules.java`.

### 1.3 Observed weaknesses

- CRUD-verb mapping cannot express business actions (approve, post, refund, void, export) — partially handled by special prefixes (bulk-delete, import/export).
- Payments are guarded by sale permissions; no `PAYMENT_REFUND`, `SALE_VOID`, `PRICE_OVERRIDE`, `DISCOUNT_OVERRIDE`.
- Report permissions exist but report endpoints don't.
- Platform-level actions guarded by tenant `SYSTEM_SETTING` (SEC-F11).
- `SYSTEM_SETTING_CLEAR_CAHCE` misspelled (persisted value — rename needs migration).

## 2. Target model (proposed)

Decision = f(**Subject** {user, roles, permissions, tenant, assigned warehouses, platform flag}, **Action** {business verb}, **Resource** {type, id, tenant, warehouse, owner, state, amount}, **Tenant**, **Context** {channel POS/ERP/storefront, time, shift open, device}).

Layers:
1. **Tenant gate** — resource.tenant == subject.tenant (or platform role with audited support access).
2. **RBAC** — permission for action on resource type.
3. **ABAC constraints** — warehouse ∈ assigned warehouses; state allows action (e.g. posted sale not editable); amount ≤ subject's limit (discount/refund thresholds); own-records-only for some roles.
4. **Approval policies** — actions over threshold need a second user with approver permission.

Enforcement stays server-side in the security layer (path rules) plus service-level policy checks for ABAC; no new policy engine dependency proposed.

## 3. Proposed role templates (seeded per tenant; editable)

| Role | Scope | Key permissions |
|---|---|---|
| Platform administrator | Platform realm, not a tenant role | Plans, tenants, moderation, support access (audited, time-boxed) |
| Support operator | Platform realm | Read-only tenant view with ticket reference; no financial mutations |
| Tenant owner | Tenant-wide | All tenant permissions |
| Company administrator | Tenant-wide | Users, roles, settings; no ownership transfer |
| Branch manager | Assigned warehouses | Sales, returns approval, transfers, adjustments ≤ limit, reports for branch |
| Warehouse manager | Assigned warehouses | Stock, transfers, receipts, adjustments |
| Inventory operator | Assigned warehouses | Counts, receipts; adjustments need approval |
| Cashier | Assigned warehouse, open shift | `SALE_POS`, create sale, returns ≤ limit with approval above |
| Sales employee | Assigned warehouses | Quotations, customers, sales |
| Purchase manager | Tenant or warehouses | Suppliers, POs, receipts, purchase returns |
| Accountant | Tenant-wide | Payments, ledgers, reports, expenses; no stock mutation |
| Marketplace seller (M5) | Own tenant on marketplace | Listings, marketplace orders, settlements view |
| Customer (M4) | Own account | Own orders, addresses, returns |

## 4. Authorization matrix (proposed, key actions)

| Action | Owner | Admin | Branch mgr | WH mgr | Inv op | Cashier | Sales | Purchase mgr | Accountant |
|---|---|---|---|---|---|---|---|---|---|
| Manage users/roles | ✔ | ✔ | — | — | — | — | — | — | — |
| Configure tax/payment gateway | ✔ | ✔ | — | — | — | — | — | — | — |
| POS checkout | ✔ | ✔ | ✔ | — | — | ✔ (W) | ✔ (W) | — | — |
| Discount above limit | ✔ | ✔ | ✔ | — | — | approval | approval | — | — |
| Refund / return | ✔ | ✔ | ✔ | — | — | ≤ limit (W) | — | — | ✔ |
| Stock adjustment | ✔ | ✔ | ✔ (W) | ✔ (W) | approval | — | — | — | — |
| Transfer dispatch/receive | ✔ | ✔ | ✔ (W) | ✔ (W) | ✔ (W) | — | — | — | — |
| Create PO / receive goods | ✔ | ✔ | ✔ (W) | receive (W) | receive (W) | — | — | ✔ | — |
| Post/reverse journal | ✔ | — | — | — | — | — | — | — | ✔ |
| View financial reports | ✔ | ✔ | branch | — | — | — | — | — | ✔ |

(W) = only in assigned warehouses.

## 5. Negative test requirements

| Test ID | Scenario | Expected |
|---|---|---|
| TEST-SEC-001 | Tenant A user requests tenant B resource ID on every controller family | 404/403, no data |
| TEST-SEC-002 | User without permission calls endpoint | 403 |
| TEST-SEC-003 | Unmapped `/api/**` path | 403 (fail-closed) |
| TEST-SEC-004 | Non-owner accesses unassigned warehouse | 403 |
| TEST-SEC-005 | Client sends `companyId`/`X-Company-Id` of another tenant | Ignored or rejected |
| TEST-SEC-006 | Cashier refund above limit without approval | 403/409 |
| TEST-SEC-007 | Edit posted sale/journal | 409 |
| TEST-SEC-008 | Revoked token after logout/role change (Phase 02) | 401 |
| TEST-SEC-009 | STOMP subscribe to other user's topic | Rejected |
| TEST-SEC-010 | Platform support access without ticket/approval | Denied and audited |

TEST-SEC-001…005 and 009 have existing partial coverage (H-P1 tests); P01-008 extends 001 to all families.
