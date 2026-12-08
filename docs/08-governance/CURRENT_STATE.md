# Current State — Verified Repository Baseline

| Field | Value |
|---|---|
| Document status | Phase 00 baseline (canonical source for "what is true now") |
| Audit date | 2026-12-08 |
| Audited commit | `15755a834bbead4b27bb55b8b11c88aee5788ca6` (`main`) |
| Audited by | Phase 00 recovery audit (AI agent, documentation-only authority) |
| Next review | After every task that changes code, schema, configuration or test evidence |

Labels used: **Verified** (reproduced on 2026-12-08 at the audited commit), **Historical** (claimed by an earlier report, not reproduced), **Finding** (new Phase 00 observation), **Unknown**. Status vocabulary is defined in [IMPLEMENTATION_GATES.md](IMPLEMENTATION_GATES.md#2-status-vocabulary).

---

## 1. Repository baseline (Verified)

| Item | Value |
|---|---|
| Repository root | `C:\MAIN\Projects\easy-erp-shop` |
| Remote | `origin` → `https://github.com/sunilprajapatdeveloper/easy-erp-shop.git` |
| Default branch | `main` (`origin/HEAD -> origin/main`) |
| Current branch | `main` |
| HEAD | `15755a8` — "test: verify onboarding payment integrity" (2026-08-01) |
| `origin/main` | `0f59b8a` — "Complete Phase 1 security hardening and multi-tenant foundation" |
| Ahead/behind | **14 commits ahead of `origin/main`, 0 behind** (remote not fetched during Phase 00; remote state as of last local fetch) |
| Total commits on `main` | 113 |
| Worktrees | 1 (the main checkout) |
| Tags | none |
| Tracked files | 1,612 |

### 1.1 Pre-existing working-tree changes (preserved, not touched)

| Path | Change | Owner decision needed |
|---|---|---|
| `backend/gradle/wrapper/gradle-wrapper.properties` | `networkTimeout` 10000 → 60000 (uncommitted) | Yes — keep/commit or discard (DEC-0003) |

### 1.2 Other local state (preserved, not touched)

- **13 stash entries** (`stash@{0}` … `stash@{12}`), oldest named "EMAIL VERIFICATION CODE", newest "DEVELOPMENT CODE". Contents were not applied or inspected in detail; they may contain unfinished work. Owner review required (DEC-0004).
- **Local branch `main-branch`** contains 1 commit not on `main`: `5277f86` "Fix discount engine date type and subtotal order and coupon Redis serialisation" (2026-05-29). Unknown whether it is still needed.
- **Local branch `development-branch-frontend`** is fully merged into `main`.
- **Ignored local files** exist and were not read for values: `.env`, `docker-compose.yml`, `backend/src/main/resources/application*.properties|yml` (non-example), `frontend/vue.config.js` is tracked. Root `nextpos/` contains only empty directories.
- **Risk:** the 14 unpushed commits (all historical Phase 2 work) exist only on this machine. See RISK-0001 in [MASTER_ROADMAP.md](../07-planning/MASTER_ROADMAP.md#risks).

---

## 2. Historical milestone reconciliation

| Historical item | Evidence | Phase 00 verification | Status |
|---|---|---|---|
| Production-readiness analysis (2026-08-01) | `docs/production-readiness-analysis.md` | Read in full; findings C1–C6, H1–H8 re-checked below | Historical report, preserved |
| Historical Phase 1 — security hardening & multi-tenant foundation | `docs/phase-1-security-audit.md`; commits `1fb60be`…`0f59b8a` (32 commits) | `0f59b8a` exists and **is an ancestor of HEAD**. Its test classes still exist and pass in the current suite (see §6). Fail-closed security chain present in `config/SecurityConfig.java`. | **VERIFIED** (test evidence reproduced; production-readiness claim of that report **not** accepted — see §8) |
| Historical Phase 2 — registration & setup wizard | `docs/phase-2-onboarding-architecture-analysis.md` | Read | Analysis, preserved |
| Phase 2 Slice 1 — durable onboarding session & verification | `docs/phase-2-slice-1-completion-report.md`; commits `b0896ff`…`85a371c`; `V4` | Tests present and passing; V4 applied on fresh PostgreSQL 15 | **VERIFIED** (local only, unpushed) |
| Phase 2 Slice 2 — plan selection & entitlement intent | `docs/phase-2-slice-2-completion-report.md`; `431a4b9`, `504281d`, `3e9102e`; `V5` | Tests present and passing; V5 applied | **VERIFIED** (local only, unpushed) |
| Phase 2 Slice 3 — onboarding Razorpay payment, webhook ledger, outbox | `docs/phase-2-slice-3-completion-report.md`; `ab3f5f0`, `3751afe`, `ea3bedd`, `15755a8`; `V6` | Tests present and passing; V6 applied. **No live/sandbox Razorpay call** made (by design). | **VERIFIED** for automated scope; sandbox smoke test NOT RUN |
| Phase 2 Slice 4 — tenant bootstrap, subscription activation | Slice 3 report: "Slice 4 has not started" | No implementation found | **NOT_STARTED** |

Note: the Phase 00 instructions stated "historical Phase 2 had not started". That was true at `0f59b8a` but is **out of date**: three Phase 2 slices were completed afterwards on local `main`. The mapping of historical phases to the new roadmap is in [PHASES.md](../07-planning/PHASES.md#historical-phase-mapping).

---

## 3. Technology baseline (Verified from manifests and resolution)

Full inventory: [TECH_STACK.md](../05-engineering/TECH_STACK.md). Summary of verified values:

| Area | Declared | Resolved / observed |
|---|---|---|
| Java toolchain | 21 (`build.gradle.kts`) | Eclipse Temurin 21.0.4 (detected by Gradle); shell `java` is OpenJDK 20 |
| Kotlin plugins | 1.9.10, `jvmTarget = "20"` | No Kotlin sources (`src/main/kotlin` absent) |
| Spring Boot | 3.4.3 | spring-core 6.2.3, Spring Security 6.4.3, Hibernate 6.6.8.Final, Flyway 10.20.1, Tomcat 10.1.36, Spring Batch 5.2.1, kafka-clients 3.8.1 |
| Gradle wrapper | 8.12.1 | Gradle 9 deprecation warnings emitted |
| Frontend | Vue CLI 5 (`@vue/cli-service` 5.0.8, webpack 5.89.0) | Vue 3.5.17, TypeScript 4.5.5, Bootstrap 5.3.7, bootstrap-vue-next 0.7.3, Pinia 3.0.3, Axios 1.10.0; lockfile v2 |
| README claim "Vite" | — | **Incorrect** — no Vite in manifests |
| Containers | `postgres:15-alpine`, `redis:7-alpine`, `confluentinc/cp-kafka:7.6.0` + ZooKeeper 7.6.0, `ollama/ollama:latest`, `node:18-alpine`, `nginx:alpine`, `eclipse-temurin:21-jdk/jre-jammy` | Several floating tags (see TECH_STACK) |
| Local tools at audit | Node v24.17.0, npm 10.9.0, Docker 27.2.0 | Frontend Dockerfile uses Node 18 (end of life) |

---

## 4. Source inventory (Verified counts at audited commit)

| Area | Count | Method |
|---|---|---|
| `@RestController` classes | 55 (54 business + `NextposApplication` `/test/**` demo controller, unreachable because non-`/api` paths are `denyAll`) | grep |
| Endpoint handler methods | 311 `@Get/Post/Put/Delete/PatchMapping` methods in REST controllers (309 business + 2 `/test/**`) | grep; Phase 1 reported 221 at `0f59b8a` — the difference comes from later onboarding/payment controllers and an unknown counting method in the historical report; not reconciled further |
| `*Controller.java` files | 65 (10 empty placeholders) | `git ls-files` |
| `*ServiceImpl` files | 67 | `git ls-files` |
| Repositories | 75 | `git ls-files` |
| `@Entity` classes | 90 | grep |
| Flyway migrations | V1–V6 (+ `V2…sql.conf`) | directory listing |
| Backend test classes | 26 files, 25 executed suites, 68 `@Test`/`@ParameterizedTest` annotations | build results |
| Frontend | 315 `.vue`, 194 `.ts`; 96 pages, 218 components, 47 stores, 47 services, 47 type files | `git ls-files` |
| Frontend tests | **0** | none found |
| CI workflows | **0** (`.github/` contains only ignored local tooling hooks) | listing |
| Empty (0-byte) backend source files | **42** (list in [REQUIREMENTS_CATALOG.md](../01-product/REQUIREMENTS_CATALOG.md#gap-register) GAP-0006) | `[ ! -s ]` |
| Commented-out frontend routes | 30 (transfers, quotations, shipments, 16 reports, legacy signup/setup) | `router/index.ts` |
| `TODO`/`FIXME` in Java | 1 (`RazorpayRefundCreatedHandler`) | grep |

---

## 5. Module readiness

Authoritative per-requirement status lives in [REQUIREMENTS_CATALOG.md](../01-product/REQUIREMENTS_CATALOG.md). Module summary:

| Module | Status | Key evidence / gap |
|---|---|---|
| Authentication (login, JWT) | IMPLEMENTED_UNVERIFIED | Access-token only (`JwtUtils`), no refresh/revocation, no login rate limit, no password reset |
| Tenant isolation & RBAC | VERIFIED | Phase 1 tests pass (`TenantRepositoryArchitectureTest`, `BusinessPermissionRulesTest`, …) |
| Onboarding: verification, company, owner, plan, payment | VERIFIED (automated) | Phase 2 slices 1–3 tests pass; tenant bootstrap NOT_STARTED |
| Subscription activation | NOT_STARTED | Slice 4 |
| Warehouses, users, roles | IMPLEMENTED_UNVERIFIED | Security-tested, functional tests absent |
| Product catalog, categories, brands, units, prices, taxes | IMPLEMENTED_UNVERIFIED | `ProductServiceSecurityTest` only |
| Batches / serials | PARTIAL | Entities + tables exist; workflow use unverified |
| Stock & inventory | PARTIAL | `ProductStock.quantity` is `Integer`, read-modify-write without lock or `@Version` (`ProductStockServiceImpl.adjustStock`) — oversell risk; no movement ledger |
| Adjustments, transfers | PARTIAL | Services exist; transfer routes commented out in UI |
| Sales / POS | PARTIAL | `SaleServiceImpl.createSale` deducts stock, no idempotency key; payment is a separate call |
| Quotations | PARTIAL | Backend present; UI routes commented out |
| Purchases, purchase returns, sales returns | PARTIAL | No unified state machine; security-tested only |
| Discounts & promotions | **BLOCKED** | Implemented in code, but tables `discounts`, `promotions`, `promotion_*`, `discount_products` have **no Flyway migration** |
| Payments (ERP generic) | PARTIAL | Strategies simulate success; client-supplied amounts (historical Slice 3 analysis) |
| Accounting / ledger / invoices / credit notes | NOT_STARTED | No journal tables or services |
| Expenses | IMPLEMENTED_UNVERIFIED | `ExpensesServiceImpl` |
| Customers, suppliers | IMPLEMENTED_UNVERIFIED | CRUD only |
| Currency & exchange rates | PARTIAL | Scheduler + services; posting rules absent |
| Dashboard | SCAFFOLDED | `DashboardServiceImpl` bodies commented out |
| Reports | SCAFFOLDED | Report controllers/services are 0-byte files; routes commented out |
| Shipment / fulfillment | SCAFFOLDED | `ShipmentController`, `ShipmentServiceImpl`, `Shipment` entity are empty |
| Import / export | **BLOCKED** | Implemented, but `import_export_jobs`, `import_errors` tables missing from migrations |
| Media / storage | PARTIAL | 11 `UnsupportedOperationException` sites across storage providers |
| Email | IMPLEMENTED_UNVERIFIED | Kafka-driven verification email; no outbox for it |
| AI providers | **BLOCKED** / SCAFFOLDED | `ai_*`, `tenant_ai_settings` tables missing from migrations; providers throw on unsupported operations |
| Online storefront | SCAFFOLDED | `pages/BestElectronicsShop/*` make no API calls |
| Cart / checkout / wishlist (customer) | SCAFFOLDED / NOT_STARTED | UI only |
| Marketplace / sellers | NOT_STARTED | No seller/vendor domain |
| Customer portal | NOT_STARTED | — |
| Backup & recovery | PARTIAL | `scripts/backup.sh` targets container names `erp-*` but compose uses `easy-erp-*` — would fail as written; no restore procedure |

---

## 6. Build and test evidence (Verified, 2026-12-08)

All commands run at commit `15755a8` with the pre-existing wrapper change present. No tracked file was modified by any command (`git status` re-checked after each).

| # | Command | Dir | Time (IST) | Exit | Result |
|---|---|---|---|---|---|
| V-01 | `gradlew.bat clean test --no-daemon --console=plain` | `backend/` | 18:19–18:21 | 0 | **BUILD SUCCESSFUL in 2m 8s. 25 suites, 67 tests, 0 failures, 0 errors, 0 skipped.** Includes Testcontainers PostgreSQL suites (`OnboardingMigrationIntegrationTest` 7 tests, `OnboardingConcurrencyIntegrationTest` 2 tests) actually executed. Warning: Gradle 9 deprecations. |
| V-02 | `npm run build` | `frontend/` | 18:20–18:21 | 0 | Build complete with **4 warnings**: invalid export `useCurrencySettingStore` (`EditPurchasePage.vue`), invalid export `ShipmentStatus` from `@/types/Transfer`, asset size, entrypoint size (`app` 2.85 MiB; `chunk-vendors` 1.27 MiB, `app.js` 877 KiB). Matches historical warnings. |
| V-03 | `npx vue-cli-service lint --no-fix` | `frontend/` | 18:21 | 1 | **FAILED: 1,009 problems — 44 errors, 965 warnings** (633 unused-vars, 253 explicit-any, 79 non-null assertions; errors: 25 `no-undef`, 6 `no-useless-escape`, 5 inferrable-types, 2 `vue/no-dupe-keys`, 2 empty-interface, 1 invalid template root, 1 component name, 1 parse error). `--no-fix` used; no files changed. |
| V-04 | `npx tsc --noEmit -p tsconfig.json` | `frontend/` | 18:21 | 0 | Passed (checks `.ts` only; `.vue` SFC types are not checked by this command — no `vue-tsc` installed). |
| V-05 | `docker compose --env-file .env.example -f docker-compose.example.yml config -q` | root | 18:24 | 0 | Compose template is syntactically valid. |
| V-06 | Disposable `postgres:15-alpine` on port 55432 + `gradlew.bat bootRun` with `SPRING_FLYWAY_ENABLED=true`, `SPRING_JPA_HIBERNATE_DDL_AUTO=validate`, synthetic credentials | `backend/` | 18:22–18:23 | 1 | **Flyway applied V1→V6 successfully on a fresh PostgreSQL 15 database (1.8 s)**, then **application startup FAILED**: `Schema-validation: missing table [ai_prompts]`. Container removed afterwards. |
| V-07 | `gradlew.bat dependencies --configuration runtimeClasspath` | `backend/` | 18:25 | 0 | Resolved versions recorded in §3 / TECH_STACK. |
| V-09 | `gradlew.bat clean test` with V7 + `SchemaParityIntegrationTest` (P01-007.1) | `backend/` | 22:45 | 1 | 26 suites, 69 tests: 67 pre-existing pass; 2 new parity tests fail on column drift (DEC-0022). Superseded by V-10. |
| V-10 | `gradlew.bat clean test` with V7 + V8; then `bootRun` (Flyway on, `validate`, disposable PostgreSQL 15, synthetic credentials) | `backend/` | 22:50–22:52 | 0 / stopped by timeout after start | 26 suites, 70 tests, 0 failures, 0 skipped. Boot: Flyway applied V1→V8, `Started NextposApplication in 13.978 seconds`. Container removed. |
| V-08 | `gradlew.bat -q javaToolchains` | `backend/` | 18:24 | 0 | JDK 21.0.4 (Temurin), 23, 25 (auto-provisioned), 20 present. |

### 6.1 Checks NOT RUN or BLOCKED

| Check | Status | Reason |
|---|---|---|
| Application health endpoint, OpenAPI document, smoke workflows | **BLOCKED** | Startup with the production-equivalent schema mode fails (V-06). Running with `ddl-auto=update` would hide the defect, so it was not used as evidence. |
| Hosted CI | NOT RUN | No CI exists. |
| Dependency / container vulnerability scanning | NOT RUN | No scanner installed; adding one is a dependency change outside Phase 00. |
| Razorpay sandbox, SMTP, cloud storage, AI providers | NOT RUN | Real external calls prohibited in Phase 00. |
| Frontend unit/E2E/accessibility tests | NOT RUN | None exist. |
| Full Hibernate-vs-schema column diff | NOT RUN | Hibernate validation stops at the first error; full diff belongs to the next task. |
| Upgrade-path migration test against a real legacy database | NOT RUN | No legacy database available; only the Testcontainers upgrade tests (V-01) ran. |

---

## 7. Database status (Verified)

- Migrations V1 (baseline, 4,026 lines, 63 tables, 47 FKs, 91 indexes, 44 CHECK clauses) through V6 apply cleanly to empty PostgreSQL 15.
- **Finding F-DB-01 (Critical, P0):** 14 JPA entity tables (explicit `@Table(name=…)`) have no migration: `ai_prompts`, `ai_tool_executions`, `ai_usage_logs`, `tenant_ai_settings`, `discounts`, `discount_products`, `promotions`, `promotion_categories`, `promotion_customer_groups`, `promotion_products`, `promotion_usages`, `import_export_jobs`, `import_errors`, `user_profiles`. With `ddl-auto=validate` — the configured production mode in `docker-compose.example.yml` and `application-production.properties.example` — the backend **cannot start** on a migrated database. **Update (P01-007.1, uncommitted):** V7 adds the 14 tables; V8 reconciles column drift in 15 V1-era tables (DEC-0022 option B). Production-mode startup on a fresh database now succeeds (V-10). F-DB-01 is resolved in the working tree, pending owner review and commit.
- Local/dev example configs default to `ddl-auto=update`, which silently creates these tables and masks the gap.
- Details: [DATA_MODEL.md](../02-architecture/DATA_MODEL.md).

## 8. Security posture summary

Historical Phase 1 controls are present and their tests pass. Open findings (full list: [SECURITY.md](../04-security/SECURITY.md#open-findings)):

- **Critical (SEC-F00): credentials in public Git history.** Commits reachable from `origin/main` contain secret-shaped literal values (values deliberately not reproduced): `.env` at `5f95d1a`/`ddb1786` (an `OPENAI_API_KEY` value matching the `sk-…` format, removed by `cd775ed` on 2026-05-29) and `backend/src/main/resources/application-local.properties` at commits from `0526110` through `ddb1786` (literal `spring.mail.password`, Razorpay **test** key ID, `razorpay.secret`, `razorpay.webhook-secret`). Other `.env` variables (`JWT_SECRET`, `DB_PASSWORD`, `REDIS_PASSWORD`, `ENCRYPTION_KEY`) were committed with non-empty values whose nature was not inspected. Deleting files later does not remove them from history. **Owner action: revoke/rotate every credential that ever appeared in these files, starting with the OpenAI key and SMTP password; then decide on history rewriting (DEC-0021).**
- High: no login/brute-force rate limiting; JWT has no revocation/refresh/token version; bearer token in `localStorage`; no CSP or security headers configured; `management.endpoint.health.show-details=always` in the base example config.
- High: generic ERP payment strategies simulate success and accept client-supplied amounts (outside onboarding).
- Medium: CORS hard-coded to `localhost:*` and ngrok wildcards; Ollama exposed on host port 11434 with `latest` tag; production example logs `com.easyerpshop` at DEBUG (package does not exist — dead setting).

The historical claim "Phase 1 is production-ready" is **not** carried forward as a product-level statement: the product is **not production-ready** (F-DB-01, absent accounting, stock concurrency, no CI).

## 9. UI state

- Vue 3 SPA, Bootstrap 5 template-derived styling, Inter font loaded from Google Fonts, class-based dark theme (`.theme-dark`, toggle persisted in `localStorage`).
- `bootstrap.css` and `bootstrap.min.css` are both imported in `main.ts` (duplicate CSS).
- Single 2.85 MiB entrypoint; no route-level code splitting.
- API base URL hard-coded `http://localhost:9091/api/v1` in `frontend/src/services/api.ts`; backend container listens on 9090 and nginx proxies `/api/` to `backend:9090` — environment-specific builds currently require source edits.
- Details: [DESIGN.md](../03-design/DESIGN.md).

## 10. Operational readiness

No verified deployment exists. No CI/CD, no monitoring, untested backup script with wrong container names, no restore drill. See [DEPLOYMENT_ARCHITECTURE.md](../02-architecture/DEPLOYMENT_ARCHITECTURE.md).

## 11. Open issues and blockers

| ID | Blocker | Severity | Owner action |
|---|---|---|---|
| SEC-F00 | Credentials committed in public Git history | Critical | **Rotate/revoke immediately** (owner-only); decide DEC-0021 |
| F-DB-01 | Entity tables missing from migrations; production-mode startup fails | Critical — fixed in working tree (V7, V8), uncommitted | Owner review of [NEXT_TASK.md](NEXT_TASK.md) |
| RISK-0001 | 14 commits exist only locally | High | Push or back up (owner-only; agents may not push) |
| DEC-0003 | Uncommitted wrapper timeout change | Low | Decide |
| DEC-0004 | 13 stashes + `main-branch` unique commit | Medium | Review and decide |
| GAP-0010 | No CI | High | Phase 01 |
| — | Legal/compliance applicability not reviewed against official sources | Medium | Owner/legal review (see PRIVACY_OPERATIONS) |

## 12. Phase 00 coverage limitations

- Backend: every package and file was inventoried; security, configuration, migrations, onboarding, sale/stock, payment and dashboard paths were read. Most CRUD service implementations were classified by structure, tests and historical reports rather than line-by-line reading.
- Frontend: structure, router, API client, styling and build were inspected; individual page logic was not traced component by component.
- Stash contents, `main-branch` commit and ignored local configuration values were deliberately not opened (privacy/safety).
