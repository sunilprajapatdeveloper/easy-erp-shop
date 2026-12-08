# Backend Schema — Packages, APIs and Contracts

| Field | Value |
|---|---|
| Document status | AS-IS Verified (generated inventory at `15755a8`); conventions Proposed |
| Last updated | 2026-12-08 |
| Baseline commit | `15755a8` |

Paths are relative to `backend/src/main/java/nextpos/app/nextpos/`.

## 1. Package responsibilities

| Package | Responsibility | Size / notes |
|---|---|---|
| `controller/<feature>` | REST endpoints by feature (`adjustment`, `company`, `dashboard`, `discount`, `expenses`, `inventory`, `media`, `onboarding`, `Payment`, `people`, `pos`, `products`, `promotion`, `purchase`, `quotation`, `report`, `sales`, `scanner`, `settings`, `transfer`, `verification`, `webhook`, `websocket`) | `Payment` is capitalized (package naming inconsistency) |
| `service/interf`, `service/impl` | Service interfaces and implementations | 67 implementations; `strategy/` (payment methods, Razorpay webhook handlers), `webhook/`, `queue/` (outbox dispatcher), `payment/` (onboarding provider/event processor), `helper/` |
| `repository` | Spring Data JPA repositories, tenant-qualified finders | 75; guarded by `TenantRepositoryArchitectureTest` |
| `model/entity`, `model/dto`, `model/enums` | JPA entities, request/response DTOs, enums | 90 entities; 59 enums |
| `security/*` | JWT, principal, authorization rules, warehouse access, onboarding token, rate limiting, WebSocket interceptor | See SECURITY.md |
| `config`, `config/storage` | Spring configuration (security, Kafka, Redis, cache, storage, WebSocket) | `DatabaseConfig`, `SwaggerConfig` empty |
| `importexport/*` | Self-contained import/export feature (controller, job entities, producers/consumers, strategies) | Tables unmigrated |
| `ai/*` | AI gateway: providers, orchestrator, prompts, tools, cost, monitoring | Tables unmigrated |
| `messaging/kafka` | Kafka producers/consumers | `SalesEvent*` empty |
| `exception` | `GlobalExceptionHandler`, `AiExceptionHandler`, custom exceptions | Mixed error shapes |
| `scheduler` | Exchange-rate sync, verification cleanup | Backup/stock-alert schedulers empty |
| `pagination`, `logging`, `metrics`, `health`, `runner`, `factory`, `event`, `util`, `annotation`, `audit` | Cross-cutting utilities | several empty files (GAP-0006) |

## 2. DTO and validation conventions (observed → proposed)

| Topic | Observed | Proposed rule |
|---|---|---|
| Request/response separation | `model/dto/request`, `model/dto/response` with `fromEntity` static mappers | Keep; never expose entities |
| Validation | Jakarta Validation annotations on many DTOs | `@Valid` on every request body; business validation in services |
| Tenant fields in DTOs | Some request DTOs still carry `companyId`; overwritten/rejected by services (H-P1) | Remove from request DTOs over time; never trust |
| Money in DTOs | `BigDecimal` | Keep; server recomputes |
| Errors | `GlobalExceptionHandler`; onboarding has structured error (code, correlationId, retryable, state, version) | Generalize onboarding error format (P01-006) |
| Mapping | Manual static mappers | Keep (no MapStruct needed) |

## 3. Service boundaries (selected, verified)

| Flow | Entry | Collaborators | Transaction |
|---|---|---|---|
| POS sale | `PosServiceImpl.createSale` → `SaleServiceImpl.createSale` | `SaleCalculationServiceImpl`, discount/promotion engines, `StockValidationServiceImpl.validateAndDeduct` | One `@Transactional`; payment added separately via `addPaymentToSale` |
| Sale update/delete | `SaleServiceImpl` | `reverseDeduction` then re-deduct | `@Transactional` |
| Stock adjust | `ProductStockServiceImpl.adjustStock` | repository | `@Transactional`, no lock |
| Onboarding | `OnboardingServiceImpl`, `OnboardingCompanyRegistrationService`, `OnboardingOwnerRegistrationService`, `OnboardingPlanServiceImpl`, `OnboardingPaymentServiceImpl` | `OnboardingTokenService`, provider adapter, outbox | Row/advisory locks, optimistic versions |
| Webhook | `RazorpayWebhookController` | `OnboardingPaymentEventProcessor`, provider event ledger | Ledger + state + outbox in one transaction |

## 4. Database table mapping

Canonical in [DATA_MODEL.md](DATA_MODEL.md). Notable naming: legacy singular tables (`sale`, `sale_product`, `purchase`, `purchase_product`, `quotation`, `supplier`, `transfer`) vs plural elsewhere. No renames planned (cost > benefit); new tables use plural snake_case.

## 5. Integration contracts

| Contract | Type | Notes |
|---|---|---|
| `X-Onboarding-Token` | Header, signed JWT | Session UUID, normalized email, purpose, nonce, version, expiry; rotated after company and owner creation |
| `Idempotency-Key` | Header | Required by onboarding plan selection and payment initiation |
| Razorpay webhook | `POST /api/v1/webhooks/razorpay`, `X-Razorpay-Signature` | Hex HMAC-SHA256 with webhook secret, constant-time compare, event ledger |
| STOMP `/ws-scanner` | WebSocket | JWT in CONNECT headers; SEND/SUBSCRIBE need `SALE_POS` and matching user/warehouse topic |
| Kafka topics | `verification-email` (configurable), `import-job`, `export-job`, `payment-processing-topic` | JSON (Jackson); no schema registry |
| Outbox | `transactional_outbox` rows | Unique logical event ID; dispatcher retries with backoff |

## 6. Public (unauthenticated) endpoints — verified from `SecurityConfig`

`OPTIONS /**`; `POST /api/v1/companies` (requires signed verified context in service); `GET /api/v1/subscription-plans/**`; `GET /api/v1/currencies/**`; `POST /api/v1/company-currencies/**` and `GET /api/v1/company-currencies` (signed context); `/api/v1/onboarding/**` (authenticated principal still required in service for plan/payment operations); `/api/v1/users/login`; `/api/v1/users/register`; `/api/v1/verifications/**` (compatibility adapter); `/actuator/health`; OpenAPI/Swagger UI paths; `/ws-scanner/**` handshake; `/api/v1/webhooks/razorpay`. Everything else under `/api/**` → `BusinessApiAuthorizationManager`; all other paths `denyAll` (so the `/test/**` handlers in `NextposApplication` are unreachable).

Observation: Swagger UI and API docs are public in all profiles — restrict in production (SECURITY.md SEC-F08).

## 7. Endpoint inventory (generated, currently exposed)

Planned APIs are **not** listed here; they appear in phase plans. Counts are handler methods per controller; empty controller files (10) have no endpoints.

| Base path | Controller | Methods | Verbs | Source |
|---|---|---|---|---|
| `/api/ai` | AiGatewayController | 3 | POSTx3 | `ai/controller/AiGatewayController.java` |
| `/api/ai/admin` | AiAdminController | 4 | GETx2 POSTx1 PUTx1 | `ai/controller/AiAdminController.java` |
| `/api/dashboard` | DashboardController | 5 | GETx5 | `controller/dashboard/DashboardController.java` |
| `/api/permissions` | PermissionController | 5 | DELETEx1 GETx2 POSTx1 PUTx1 | `controller/settings/PermissionController.java` |
| `/api/settings/shipping-provider` | ShippingProviderSettingsController | 5 | GETx3 POSTx1 PUTx1 | `controller/settings/ShippingProviderSettingsController.java` |
| `/api/tax-settings` | TaxSettingController | 6 | DELETEx1 GETx3 POSTx1 PUTx1 | `controller/settings/TaxSettingController.java` |
| `/api/v1/adjustment-types` | AdjustmentTypeController | 3 | GETx2 POSTx1 | `controller/adjustment/AdjustmentTypeController.java` |
| `/api/v1/adjustments` | AdjustmentController | 6 | DELETEx1 GETx3 POSTx1 PUTx1 | `controller/adjustment/AdjustmentController.java` |
| `/api/v1/admin/verifications` | VerificationAdminController | 3 | DELETEx1 GETx2 | `controller/verification/VerificationAdminController.java` |
| `/api/v1/branding-settings` | BrandingSettingsController | 5 | DELETEx1 GETx2 POSTx1 PUTx1 | `controller/settings/BrandingSettingsController.java` |
| `/api/v1/brands` | BrandController | 6 | DELETEx1 GETx3 POSTx1 PUTx1 | `controller/settings/BrandController.java` |
| `/api/v1/categories` | CategoryController | 6 | DELETEx1 GETx3 POSTx1 PUTx1 | `controller/settings/CategoryController.java` |
| `/api/v1/companies` | CompanyController | 4 | DELETEx1 GETx1 POSTx1 PUTx1 | `controller/company/CompanyController.java` |
| `/api/v1/company-currencies` | CompanyCurrencyController | 5 | DELETEx1 GETx2 POSTx1 PUTx1 | `controller/settings/CompanyCurrencyController.java` |
| `/api/v1/company-subscriptions` | CompanySubscriptionController | 5 | DELETEx1 GETx2 POSTx1 PUTx1 | `controller/settings/CompanySubscriptionController.java` |
| `/api/v1/currencies` | CurrencyController | 6 | DELETEx1 GETx3 POSTx1 PUTx1 | `controller/settings/CurrencyController.java` |
| `/api/v1/customers` | CustomerController | 8 | DELETEx1 GETx5 POSTx1 PUTx1 | `controller/people/CustomerController.java` |
| `/api/v1/discounts` | DiscountController | 6 | DELETEx1 GETx2 PATCHx1 POSTx1 PUTx1 | `controller/discount/DiscountController.java` |
| `/api/v1/exchange-rates` | ExchangeRateController | 6 | DELETEx1 GETx3 POSTx1 PUTx1 | `controller/settings/ExchangeRateController.java` |
| `/api/v1/expenses` | ExpensesController | 4 | DELETEx1 GETx1 POSTx1 PUTx1 | `controller/expenses/ExpensesController.java` |
| `/api/v1/health` | HealthController | 2 | GETx2 | `controller/media/HealthController.java` |
| `/api/v1/import-export` | ImportExportController | 6 | DELETEx1 GETx3 POSTx2 | `importexport/controller/ImportExportController.java` |
| `/api/v1/loyalty-settings` | LoyaltySettingsController | 4 | GETx2 POSTx1 PUTx1 | `controller/settings/LoyaltySettingsController.java` |
| `/api/v1/media` | MediaController | 14 | DELETEx2 GETx9 POSTx2 PUTx1 | `controller/media/MediaController.java` |
| `/api/v1/onboarding` | OnboardingController | 10 | GETx3 POSTx7 | `controller/onboarding/OnboardingController.java` |
| `/api/v1/online-ordering-settings` | OnlineOrderingSettingsController | 3 | GETx1 POSTx1 PUTx1 | `controller/settings/OnlineOrderingSettingsController.java` |
| `/api/v1/payment-gateway` | PaymentGatewaySettingsController | 11 | DELETEx2 GETx5 POSTx2 PUTx2 | `controller/settings/PaymentGatewaySettingsController.java` |
| `/api/v1/payments` | PaymentController | 6 | DELETEx1 GETx3 POSTx1 PUTx1 | `controller/Payment/PaymentController.java` |
| `/api/v1/pos` | PosController | 5 | GETx2 POSTx2 PUTx1 | `controller/pos/PosController.java` |
| `/api/v1/pos/settings` | POSGeneralSettingsController | 4 | DELETEx1 GETx1 POSTx1 PUTx1 | `controller/pos/POSGeneralSettingsController.java` |
| `/api/v1/products` | ProductController | 13 | DELETEx1 GETx7 POSTx4 PUTx1 | `controller/products/ProductController.java` |
| `/api/v1/products/product-prices` | ProductPriceController | 7 | DELETEx1 GETx4 POSTx1 PUTx1 | `controller/products/ProductPriceController.java` |
| `/api/v1/products/product-stocks` | ProductStockController | 7 | DELETEx1 GETx3 PATCHx1 POSTx1 PUTx1 | `controller/products/ProductStockController.java` |
| `/api/v1/products/product-taxes` | ProductTaxController | 8 | DELETEx1 GETx5 POSTx1 PUTx1 | `controller/products/ProductTaxController.java` |
| `/api/v1/promotions` | PromotionController | 7 | DELETEx1 GETx2 PATCHx1 POSTx2 PUTx1 | `controller/promotion/PromotionController.java` |
| `/api/v1/purchase-returns` | PurchaseReturnController | 6 | DELETEx1 GETx3 POSTx1 PUTx1 | `controller/purchase/PurchaseReturnController.java` |
| `/api/v1/purchases` | PurchaseController | 6 | DELETEx1 GETx3 POSTx1 PUTx1 | `controller/purchase/PurchaseController.java` |
| `/api/v1/quotations` | QuotationController | 4 | DELETEx1 GETx1 POSTx1 PUTx1 | `controller/quotation/QuotationController.java` |
| `/api/v1/roles` | GroupController | 5 | DELETEx1 GETx2 POSTx1 PUTx1 | `controller/settings/GroupController.java` |
| `/api/v1/sales` | SaleController | 6 | DELETEx1 GETx3 POSTx1 PUTx1 | `controller/sales/SaleController.java` |
| `/api/v1/sales-return` | SaleReturnController | 6 | DELETEx1 GETx3 POSTx1 PUTx1 | `controller/sales/SaleReturnController.java` |
| `/api/v1/scanner` | BarcodeScannerController | 4 | GETx1 POSTx3 | `controller/scanner/BarcodeScannerController.java` |
| `/api/v1/settings/security` | SecuritySettingsController | 4 | GETx2 POSTx1 PUTx1 | `controller/settings/SecuritySettingsController.java` |
| `/api/v1/smtp` | SMTPConfigController | 6 | DELETEx1 GETx1 POSTx3 PUTx1 | `controller/settings/SMTPConfigController.java` |
| `/api/v1/social-media-settings` | SocialMediaSettingsController | 4 | GETx2 POSTx1 PUTx1 | `controller/settings/SocialMediaSettingsController.java` |
| `/api/v1/subscription-plans` | SubscriptionPlanController | 5 | DELETEx1 GETx2 POSTx1 PUTx1 | `controller/settings/SubscriptionPlanController.java` |
| `/api/v1/suppliers` | SupplierController | 6 | DELETEx1 GETx3 POSTx1 PUTx1 | `controller/people/SupplierController.java` |
| `/api/v1/transfers` | TransferController | 6 | DELETEx1 GETx3 POSTx1 PUTx1 | `controller/transfer/TransferController.java` |
| `/api/v1/units` | ProductUnitController | 6 | DELETEx1 GETx3 POSTx1 PUTx1 | `controller/settings/ProductUnitController.java` |
| `/api/v1/users` | UserController | 9 | DELETEx1 GETx3 POSTx4 PUTx1 | `controller/people/UserController.java` |
| `/api/v1/verifications` | VerificationController | 5 | DELETEx1 GETx1 POSTx3 | `controller/verification/VerificationController.java` |
| `/api/v1/warehouse-currencies` | WarehouseCurrencyController | 6 | DELETEx1 GETx3 POSTx1 PUTx1 | `controller/settings/WarehouseCurrencyController.java` |
| `/api/v1/warehouses` | WarehouseController | 6 | DELETEx1 GETx3 POSTx1 PUTx1 | `controller/settings/WarehouseController.java` |
| `/api/v1/webhooks/razorpay` | RazorpayWebhookController | 1 | POSTx1 | `controller/webhook/RazorpayWebhookController.java` |
| `/test` | NextposApplication | 2 | GETx2 | `NextposApplication.java` |

Total: 55 controllers, 311 handler methods.

Regenerate with a script equivalent to: scan `@RestController` classes, read class-level `@RequestMapping`, count `@Get/Post/Put/Delete/PatchMapping`. Permission mapping per base path: `security/authorization/BusinessPermissionRules.java` (summarized in [RBAC_ABAC.md](../04-security/RBAC_ABAC.md)).
