# Repository Architecture

| Field | Value |
|---|---|
| Document status | AS-IS Verified; proposed evolution Proposed |
| Last updated | 2026-12-08 |
| Baseline commit | `15755a8` |

## 1. Top-level layout (tracked)

```text
easy-erp-shop/
├── README.md                     project overview (updated in Phase 00)
├── AGENTS.md, CLAUDE.md          agent operating instructions (Phase 00)
├── .env.example                  environment variable names (placeholders)
├── .gitignore, .dockerignore
├── docker-compose.example.yml    local stack template (copy to ignored docker-compose.yml)
├── init-db/01-init.sql           Postgres init (uuid-ossp)
├── scripts/backup.sh             backup script (container names outdated — GAP-0009)
├── backend/                      Spring Boot (Gradle Kotlin DSL)
│   ├── build.gradle.kts, settings.gradle.kts (rootProject "nextpos")
│   ├── gradlew, gradlew.bat, gradle/wrapper/
│   ├── Dockerfile, wait-for-it.sh
│   └── src/main/java/nextpos/app/nextpos/…   src/main/resources/{db/migration, templates/email, static/images, *.example}
│       src/test/java/nextpos/app/nextpos/…
├── frontend/                     Vue 3 SPA (Vue CLI)
│   ├── package.json, package-lock.json, tsconfig.json, babel.config.js, .eslintrc.js, .browserslistrc
│   ├── vue.config.js (+ .example), nginx.conf, Dockerfile
│   ├── public/
│   ├── src/{pages, components, stores, services, types, enums, router, composables, constants, plugins, utils, assets}
│   ├── generate-structure.js, project-structure.txt, pages-components-structure.txt   (generated listings)
│   └── README.md
└── docs/
    ├── 01-product … 08-governance/   canonical documentation (Phase 00)
    ├── production-readiness-analysis.md, phase-1-security-audit.md, phase-2-*.md   historical evidence (unchanged)
    └── screenshots/                  16 UI screenshots
```

Ignored but present locally (not part of the repository): `.env`, `docker-compose.yml`, real `application*.properties|yml`, `backend/build`, `backend/uploads`, `backend/backend/`, `frontend/node_modules`, `frontend/dist`, `.gradle-cache`, `.vscode`, `.github/` (local tooling hooks only), `project_structure.txt`, `generate-full-structure.js`, empty `nextpos/` directory tree.

## 2. Backend package map (verified)

See [BACKEND_SCHEMA.md §1](../02-architecture/BACKEND_SCHEMA.md#1-package-responsibilities). Style: package-by-layer with feature sub-packages under `controller/`; self-contained feature packages `ai/` and `importexport/`.

Test layout mirrors main: `security/{access,architecture,authorization,context,integration,onboarding,websocket}`, `service/{impl,payment,queue}`, `util`.

## 3. Frontend organization (verified)

| Folder | Count | Convention |
|---|---|---|
| `pages/` | 96 files in feature folders (`Products`, `Sales`, `Purchases`, `Onboarding`, `Settings`, `Reports`, `BestElectronicsShop`, …) | Route views; some misspelled names noted in historical analysis |
| `components/` | 218 | Feature folders + `Layouts` |
| `stores/` | 47 Pinia stores | One per resource, wrapping a service |
| `services/` | 47 | Axios wrappers; `api.ts` shared instance |
| `types/`, `enums/`, `constants/` | 47 type files + enums | Mirror backend DTOs manually |
| `router/index.ts` | ~97 active route paths, 30 commented out | Permission metadata |
| `assets/` | SCSS, CSS build outputs (`*.css`, `*.css.map` committed alongside `.scss`), fonts, images | Generated CSS committed — candidate for cleanup |

## 4. Module boundaries — target (proposed, DEC-0002)

```text
nextpos.app.nextpos
├── shared/            (security context, errors, pagination, outbox, money types)
├── identity/          users, roles, permissions, auth
├── tenancy/           company, onboarding, subscription, plans
├── catalog/           products, categories, brands, units, prices, taxes, media links
├── inventory/         stock movements, balances, adjustments, transfers, reservations
├── sales/             POS checkout, sales, quotations, returns, discounts, promotions
├── procurement/       suppliers, purchases, receipts, purchase returns
├── payments/          payment intents, providers, webhooks, allocations
├── accounting/        accounts, journals, postings, invoices, credit notes
├── customers/         customers, loyalty
├── reporting/         read models, reports, dashboard
└── platform/          media storage, notifications, import/export, ai, settings infrastructure
```

Each module: `api` (public service interfaces + DTOs), `internal` (impl, repositories, entities), `web` (controllers). Rules (to enforce with source-based architecture tests, extending the existing `TenantRepositoryArchitectureTest` approach): no access to another module's `internal`; no cyclic module dependencies; reporting reads only.

## 5. Evolution rules

1. No big-bang reorganization. New modules (inventory ledger, accounting, checkout) start in the target structure.
2. A legacy feature moves when its roadmap phase substantially rewrites it.
3. Empty placeholder files (42) are deleted or implemented in P01-004 per owner decision — not left as false signals.
4. Generated structure listings (`frontend/*structure*.txt`, `generate-structure.js`) and committed compiled CSS are candidates for removal (owner decision; they are tracked today).
