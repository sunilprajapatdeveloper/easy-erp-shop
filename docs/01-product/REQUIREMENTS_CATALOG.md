# Requirements Catalog

| Field | Value |
|---|---|
| Document status | Canonical requirements register (Phase 00 initial population) |
| Last updated | 2026-12-08 |
| Baseline commit | `15755a8` |

Statuses use the vocabulary in [IMPLEMENTATION_GATES.md](../08-governance/IMPLEMENTATION_GATES.md). "Evidence" points at code paths (relative to `backend/src/main/java/nextpos/app/nextpos/` unless prefixed `frontend/`) or verification IDs in [CURRENT_STATE.md](../08-governance/CURRENT_STATE.md). Priorities are proposals until the owner approves the roadmap.

ID prefixes: `REQ-PLT` platform · `REQ-SEC` security · `REQ-ONB` onboarding/subscription · `REQ-ORG` organization (company, branch, warehouse, users) · `REQ-CAT` catalog · `REQ-INV` inventory · `REQ-POS` POS & sales · `REQ-PUR` procurement · `REQ-FIN` payments/finance · `REQ-CRM` customers · `REQ-ECO` storefront · `REQ-MKT` marketplace · `REQ-RPT` reporting · `REQ-INT` integrations/AI · `REQ-OPS` operations · `NFR-*` non-functional.

## 1. Functional requirements

| ID | Requirement | Pri | Status | Phase | Evidence / gap | Acceptance criteria (summary) |
|---|---|---|---|---|---|---|
| REQ-PLT-001 | Single deployable backend exposing versioned REST API `/api/v1` | P1 | IMPLEMENTED_UNVERIFIED | 01 | Some families lack `/v1` (`/api/permissions`, `/api/dashboard`, `/api/tax-settings`, `/api/settings/shipping-provider`, `/api/ai`) | All business APIs under one versioned prefix |
| REQ-PLT-002 | Uniform error contract with correlation ID | P1 | PARTIAL | 01 | Onboarding structured errors (H-P2-S1); `GlobalExceptionHandler` mixed | RFC 9457 body on every 4xx/5xx |
| REQ-PLT-003 | Schema built only from Flyway; app starts in `validate` | P0 | **BLOCKED** | 01 | V-06 failure; GAP-0001 | Parity test green |
| REQ-PLT-004 | Pagination/filter conventions | P2 | PARTIAL | 01 | `pagination/` package exists | Documented + consistent |
| REQ-SEC-001 | Tenant isolation for all tenant-owned data | P0 | VERIFIED | 02 | `TenantRepositoryArchitectureTest`, `MediaTenantIsolationIntegrationTest`, service security tests (V-01) | Cross-tenant negative tests per controller family |
| REQ-SEC-002 | Server-side, fail-closed RBAC on every `/api/**` endpoint | P0 | VERIFIED | 02 | `BusinessApiAuthorizationManager`, `BusinessPermissionRulesTest` | Unknown path denied; rule per endpoint |
| REQ-SEC-003 | Warehouse-level access enforcement | P0 | VERIFIED | 02 | `WarehouseAccessService`, `WarehouseAccessServiceTest` | Non-assigned user denied |
| REQ-SEC-004 | WebSocket scanner authorization | P1 | VERIFIED | 02 | `ScannerWebSocketSecurityInterceptorTest` | CONNECT requires JWT |
| REQ-SEC-005 | Login brute-force protection | P0 | NOT_STARTED | 02 | No limiter on `/api/v1/users/login` | Throttle per account+IP; lockout policy |
| REQ-SEC-006 | Token refresh, rotation, revocation | P0 | NOT_STARTED | 02 | `JwtUtils` access-only, subject only | Logout/role change invalidates tokens |
| REQ-SEC-007 | Password reset and change | P1 | NOT_STARTED | 02 | No endpoints | Verified-email reset; old sessions revoked |
| REQ-SEC-008 | Security headers & CSP | P1 | NOT_STARTED | 02 | Not configured | Headers asserted in test |
| REQ-SEC-009 | Security audit log | P1 | SCAFFOLDED | 02 | `audit/AuditLogger.java` 0 bytes | Append-only log of auth/permission/settings changes |
| REQ-SEC-010 | No secrets/OTP/PII in logs | P0 | PARTIAL | 01/02 | `OnboardingSecretLoggingArchitectureTest` covers onboarding only | Project-wide redaction test |
| REQ-ONB-001 | Durable email verification session | P0 | VERIFIED | 03 | H-P2-S1; V4; tests | — |
| REQ-ONB-002 | Company + owner creation bound to verified session | P0 | VERIFIED | 03 | `OnboardingCompanyRegistrationServiceTest`, `OnboardingOwnerRegistrationServiceTest` | — |
| REQ-ONB-003 | Server-authoritative plan selection, idempotent | P0 | VERIFIED | 03 | H-P2-S2; V5; `OnboardingPlanServiceImplTest` | — |
| REQ-ONB-004 | Onboarding payment via verified provider events | P0 | VERIFIED (automated) | 03 | H-P2-S3; V6; `OnboardingPaymentEventProcessorTest`, `RazorpaySignatureValidatorTest` | Sandbox smoke test pending |
| REQ-ONB-005 | Atomic/resumable tenant bootstrap | P0 | NOT_STARTED | 03 | H-P2-S4 | One tenant per session under retries |
| REQ-ONB-006 | Subscription activation, renewal, expiry, limits | P1 | PARTIAL | 03 | `CompanySubscription` entity/controller exist; activation not wired to onboarding | Limits enforced server-side |
| REQ-ONB-007 | Onboarding refund reconciliation | P1 | NOT_STARTED | 03/07 | `RazorpayRefundCreatedHandler` TODO | Verified refund updates state + outbox |
| REQ-ORG-001 | Company profile & settings | P1 | IMPLEMENTED_UNVERIFIED | 02 | `CompanyController`, settings controllers | — |
| REQ-ORG-002 | Warehouses (branches modeled as warehouses) | P1 | IMPLEMENTED_UNVERIFIED | 04 | `WarehouseController`; no separate branch entity | Decide branch vs warehouse (GLOSSARY) |
| REQ-ORG-003 | Users, roles, permissions per tenant | P1 | IMPLEMENTED_UNVERIFIED | 02 | `UserController`, `GroupController` (`/api/v1/roles`), V3 tenant role uniqueness | — |
| REQ-ORG-004 | Platform administrator separate from tenant admin | P1 | NOT_STARTED | 02 | Only tenant permissions exist; `SYSTEM_SETTING` guards global plans | Distinct platform role |
| REQ-CAT-001 | Products with category, brand, unit | P1 | IMPLEMENTED_UNVERIFIED | 04 | Product*, Category, Brand, ProductUnit controllers | — |
| REQ-CAT-002 | Per-warehouse price, tax, stock rows | P1 | IMPLEMENTED_UNVERIFIED | 04 | `ProductPrice`, `ProductTax`, `ProductStock` | — |
| REQ-CAT-003 | Variants | P1 | NOT_STARTED | 04 | No variant entity found | Variant SKU/barcode/price |
| REQ-CAT-004 | Batches and serial numbers | P2 | PARTIAL | 04 | `ProductBatch`, `ProductSerial` entities + tables | Lifecycle tied to movements |
| REQ-CAT-005 | Barcode generation/scanning | P1 | PARTIAL | 04/05 | ZXing, `BarcodeScannerController`, mobile scanner page | Tenant-unique barcodes |
| REQ-CAT-006 | Product import/export | P2 | **BLOCKED** | 01/04 | `importexport/*`; tables missing (GAP-0001) | Job runs on migrated DB |
| REQ-INV-001 | Authoritative stock with concurrency safety | P0 | PARTIAL | 04 | Read-modify-write in `ProductStockServiceImpl.adjustStock`, `StockValidationServiceImpl` | No oversell under parallel checkout |
| REQ-INV-002 | Immutable stock movement ledger | P0 | NOT_STARTED | 04 | GAP-0003 | Balance = Σ movements |
| REQ-INV-003 | Adjustments | P1 | PARTIAL | 04 | `controller/adjustment`, `AdjustmentServiceImpl` | Post movements |
| REQ-INV-004 | Transfers between warehouses | P1 | PARTIAL | 04 | `controller/transfer/TransferController`; UI routes commented; `controller/inventory/TransferController` empty | In-transit state, both sides posted |
| REQ-INV-005 | Stock reservations | P1 | SCAFFOLDED | 04 | `reservedQuantity` field only | Reservation lifecycle |
| REQ-INV-006 | Low-stock alerts | P3 | SCAFFOLDED | 11 | `StockAlert` entity, `StockAlertScheduler` empty | — |
| REQ-POS-001 | POS sale with server-side totals | P0 | PARTIAL | 05 | `PosServiceImpl`, `SaleServiceImpl`, calculation services | Client totals ignored |
| REQ-POS-002 | Idempotent checkout | P0 | NOT_STARTED | 05 | No idempotency on `createSale` | Retry → one sale |
| REQ-POS-003 | Split tender payments | P1 | PARTIAL | 05 | Separate `addPaymentToSale` | Atomic with sale |
| REQ-POS-004 | Receipts | P1 | SCAFFOLDED | 05 | `ReceiptTemplateEngine` 0 bytes; `generateReceipt` exists | Printable receipt per tenant numbering |
| REQ-POS-005 | Discounts & promotions | P1 | **BLOCKED** | 01/05 | Engines implemented; tables missing | Works on migrated DB |
| REQ-POS-006 | Quotations | P2 | PARTIAL | 05 | Backend present; UI routes commented | Convert to sale |
| REQ-POS-007 | Sales returns & refunds | P1 | PARTIAL | 05/07 | `SaleReturnServiceImpl`; no reversal postings | Stock + ledger reversal |
| REQ-POS-008 | Shifts / cash drawer | P2 | NOT_STARTED | 05 | — | Open/close with variance |
| REQ-POS-009 | Shipment & fulfillment | P2 | SCAFFOLDED | 09 | Shipment classes empty | — |
| REQ-PUR-001 | Purchase orders | P1 | PARTIAL | 06 | `PurchaseServiceImpl` | State machine |
| REQ-PUR-002 | Goods receipt | P1 | NOT_STARTED | 06 | No GRN entity | Partial receipts post movements |
| REQ-PUR-003 | Purchase returns | P2 | PARTIAL | 06 | `PurchaseReturnServiceImpl` | — |
| REQ-PUR-004 | Suppliers | P1 | IMPLEMENTED_UNVERIFIED | 06 | `SupplierController` | — |
| REQ-FIN-001 | Payment records with immutable history | P0 | PARTIAL | 07 | `Payment` entity; mutable update/delete (historical) | Reversal-only |
| REQ-FIN-002 | Real provider-backed payment methods only | P0 | PARTIAL | 07 | Strategies simulate success (H-P2-S3 analysis) | No simulated success in production |
| REQ-FIN-003 | Double-entry ledger | P0 | NOT_STARTED | 07-core | GAP-0004 | Every posting balances |
| REQ-FIN-004 | Invoices & credit notes (GST-ready) | P1 | NOT_STARTED | 07 | — | Sequential numbering; tax breakup |
| REQ-FIN-005 | Multi-currency with server-selected rates | P1 | PARTIAL | 07 | `ExchangeRateServiceImpl`, scheduler | Client rate ignored |
| REQ-FIN-006 | Expenses | P2 | IMPLEMENTED_UNVERIFIED | 07 | `ExpensesServiceImpl` | Posts to ledger |
| REQ-CRM-001 | Customers | P1 | IMPLEMENTED_UNVERIFIED | 08 | `CustomerController` | — |
| REQ-CRM-002 | Loyalty | P2 | PARTIAL | 08 | `LoyaltySettingsController` settings only | Accrual/redemption |
| REQ-ECO-001 | Public storefront | P1 (M4) | SCAFFOLDED | 09 | `frontend/src/pages/BestElectronicsShop/*` no API calls | — |
| REQ-ECO-002 | Cart, wishlist, checkout | P1 (M4) | SCAFFOLDED | 09 | UI only | Reuses POS checkout core |
| REQ-ECO-003 | Customer accounts & order tracking | P1 (M4) | NOT_STARTED | 09 | — | — |
| REQ-MKT-001 | Seller onboarding & listings | P1 (M5) | NOT_STARTED | 10 | — | DEC-0014 first |
| REQ-MKT-002 | Commission & settlements | P1 (M5) | NOT_STARTED | 10 | — | — |
| REQ-RPT-001 | Dashboard | P1 | SCAFFOLDED | 11 | `DashboardServiceImpl` commented out | Figures reconcile to ledger |
| REQ-RPT-002 | Sales/purchase/stock/P&L reports | P1 | SCAFFOLDED | 11 | Report classes 0 bytes; 16 routes commented | — |
| REQ-INT-001 | Email delivery | P1 | IMPLEMENTED_UNVERIFIED | 01/03 | Kafka verification email; SMTP settings | Outbox-backed |
| REQ-INT-002 | File storage (local + one cloud) | P2 | PARTIAL | 13 | 11 unsupported operations | Advertised ops all work |
| REQ-INT-003 | AI providers | P3 | **BLOCKED** | 13 | Tables missing; providers partial | Opt-in, audited |
| REQ-INT-004 | SMS | P3 | SCAFFOLDED | 13 | `SMSConfigController` empty | — |
| REQ-OPS-001 | Backup & restore | P0 (release) | PARTIAL | 01/14 | `scripts/backup.sh` wrong container names | Restore drill evidence |
| REQ-OPS-002 | CI pipeline | P0 | NOT_STARTED | 01 | none | Required checks |
| REQ-OPS-003 | Health/readiness probes | P1 | IMPLEMENTED_UNVERIFIED | 01 | actuator + `/api/v1/health`; V-06 blocked startup | Probe test |

## 2. Non-functional requirements

| ID | Requirement | Pri | Status | Target (proposed) |
|---|---|---|---|---|
| NFR-PERF-001 | POS checkout server latency | P1 | Unknown | p95 < 300 ms at pilot load (excluding gateway) |
| NFR-PERF-002 | Frontend initial bundle | P2 | Failing | Entry < 500 KiB gzip for ERP shell; currently 2.85 MiB uncompressed |
| NFR-AVAIL-001 | Pilot availability | P1 | Unknown | 99.5 % monthly (proposed) |
| NFR-DATA-001 | Money stored as `NUMERIC`/`BigDecimal` with explicit scale | P0 | PARTIAL | Sale/Payment use `BigDecimal`; quantities `Integer` (fractional units unsupported) |
| NFR-SEC-001 | Zero open Critical/High at release | P0 | Failing | See SECURITY.md |
| NFR-A11Y-001 | WCAG 2.2 AA for ERP, POS, storefront | P1 | Unknown | Audit in Phase 12 |
| NFR-MAINT-001 | Lint error-free frontend | P1 | Failing | 44 errors (V-03) |
| NFR-OBS-001 | Correlation ID in logs and errors | P1 | PARTIAL | Onboarding only |
| NFR-REC-001 | RPO/RTO | P1 | Not defined | Proposed RPO 15 min / RTO 4 h for pilot (owner approval) |

## Gap register

| ID | Gap | Severity | Evidence | Resolving task |
|---|---|---|---|---|
| GAP-0001 | 14 entity tables missing from Flyway migrations (plus column drift, DEC-0022) | Critical — fixed in working tree, uncommitted | V-06, V-10; CURRENT_STATE §7 | P01-007.1 |
| GAP-0002 | No CI | High | No workflow files | P01-010 |
| GAP-0003 | No stock movement ledger; unlocked stock updates | Critical (for POS release) | `ProductStockServiceImpl.adjustStock` | Phase 04 |
| GAP-0004 | No accounting ledger | Critical (for release) | No journal tables | Phase 07-core |
| GAP-0005 | Frontend lint: 44 errors | Medium | V-03 | P01-005.1 |
| GAP-0006 | 42 empty backend source files | Low | CURRENT_STATE §4; list below | P01-004 |
| GAP-0007 | No login throttling / token revocation | High | `JwtUtils`, SecurityConfig | Phase 02 |
| GAP-0008 | Simulated payment strategies | High | H-P2-S3 analysis | Phase 07 |
| GAP-0009 | Backup script container names wrong; no restore | High (release) | `scripts/backup.sh` | P01-013 |
| GAP-0010 | No frontend tests of any kind | High | none found | P01-009 |
| GAP-0011 | Hard-coded API URL and CORS | Medium | `services/api.ts`, `SecurityConfig` | P01-002 |
| GAP-0012 | Dashboard and reports scaffolded | High (for M1) | `DashboardServiceImpl`, report files | Phase 11 |

### GAP-0006 — empty files (0 bytes) at `15755a8`

`annotation/UniqueProductSKU`, `annotation/ValidExpenseCategory`, `audit/AuditLogger`, `config/DatabaseConfig`, `config/SwaggerConfig`, `controller/expenses/ExpenseCategoryController`, `controller/inventory/AdjustmentController`, `controller/inventory/TransferController`, `controller/report/InventoryReportController`, `controller/report/PurchaseReportController`, `controller/report/SalesReportController`, `controller/sales/ShipmentController`, `controller/settings/CacheController`, `controller/settings/SMSConfigController`, `exception/InventoryException`, `messaging/kafka/SalesEventConsumer`, `messaging/kafka/SalesEventProducer`, `model/dto/request/ReportFilterRequest`, `model/entity/PermissionGroup`, `model/entity/Shipment`, `model/entity/StockAdjustment`, `model/entity/StockAlert`, `repository/ExpenseCategoryRepository`, `repository/PermissionGroupRepository`, `repository/ShipmentRepository`, `repository/StockAdjustmentRepository`, `scheduler/BackupScheduler`, `scheduler/StockAlertScheduler`, `security/oauth2/CustomOAuth2User`, `security/permission/PermissionEvaluator`, `service/helper/ReceiptTemplateEngine`, `service/impl/CacheServiceImpl`, `service/impl/FinancialReportServiceImpl`, `service/impl/InventoryServiceImpl`, `service/impl/ReportServiceImpl`, `service/impl/ShipmentServiceImpl`, `service/interf/InventoryService`, `service/interf/ReportService`, `service/interf/ShipmentService`, `util/OfflineSyncManager`, `util/ReportGenerator`, `util/ShipmentAPIClient`.

## Traceability

Tasks reference requirement and gap IDs (e.g. P01-007.1 → REQ-PLT-003, GAP-0001). Tests should reference IDs in display names where practical (`TEST-SEC-001` style IDs are defined in [TESTING.md](../06-quality/TESTING.md)).
