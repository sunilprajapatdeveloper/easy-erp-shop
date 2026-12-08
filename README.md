# Easy ERP Shop

![Status](https://img.shields.io/badge/status-under%20development-orange)
![Java](https://img.shields.io/badge/Java-21-blue)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.4-green)
![Vue](https://img.shields.io/badge/Vue-3-brightgreen)
![License](https://img.shields.io/badge/license-All%20Rights%20Reserved-red)

A modern, cloud-native Point of Sale (POS) and Enterprise Resource Planning (ERP) platform built with Spring Boot, Vue.js, PostgreSQL, Redis, and Apache Kafka.

⚠️ Project Status: Under Active Development

> This repository is publicly available for portfolio, recruitment,
> technical evaluation, and demonstration purposes.
>
> The project is not currently accepting external contributions.

Easy ERP Shop is currently under active development and is not yet feature-complete.

Some modules, workflows, APIs, integrations, and user interfaces are still being implemented, refined, and tested. Features documented in this repository may change as development progresses.

Easy ERP Shop is designed for retail stores, wholesalers, distributors, and multi-branch businesses that require inventory management, sales processing, purchasing workflows, warehouse operations, customer management, accounting integrations, and advanced reporting from a single platform.

The platform focuses on correctness, maintainability, performance, and extensibility through a modular monolith built with Spring Boot, PostgreSQL, Redis, Apache Kafka, and Vue.js, designed so modules can be separated later if scale requires it.

---

## Project Status

> Status verified on 2026-12-08 at commit `15755a8` (Phase 00 recovery audit). Details: [docs/08-governance/CURRENT_STATE.md](docs/08-governance/CURRENT_STATE.md).

* **Not production-ready.** No deployment exists. A fresh database built from Flyway migrations cannot yet start the application in `validate` mode because 14 JPA entity tables have no migration (next planned task).
* Completed engineering milestones: multi-tenant security hardening (historical Phase 1) and durable onboarding with plan selection and Razorpay payment verification (historical Phase 2, slices 1–3).
* Backend: 67 automated tests pass (including PostgreSQL Testcontainers tests). Frontend: production build passes; no frontend tests yet; lint reports 44 errors.
* Development is organized in phases; see [docs/07-planning/PHASES.md](docs/07-planning/PHASES.md).

---

## Features

Status legend: ✅ implemented and covered by automated tests · 🟡 implemented or partial, not yet verified end-to-end · 🧩 UI or code scaffold only · 📋 planned.

| Area | Status | Notes |
|---|---|---|
| Multi-tenant isolation, server-side permissions, warehouse access control | ✅ | Fail-closed API authorization; tenant derived from authenticated user |
| Self-service onboarding: email OTP verification, company + owner registration, plan selection, onboarding payment (Razorpay, webhook-verified) | ✅ | Tenant bootstrap and subscription activation 📋 |
| Users, roles and granular permissions | 🟡 | Role templates and platform-admin role 📋 |
| Products, categories, brands, units, per-warehouse prices and taxes | 🟡 | Variants 📋; batch/serial entities exist 🟡 |
| Barcode generation and mobile barcode scanner (WebSocket) | 🟡 | |
| Warehouses, stock adjustments, warehouse transfers | 🟡 | Transfer UI routes disabled; stock movement ledger and valuation 📋 |
| POS billing and sales | 🟡 | Idempotent checkout, split tenders and receipts 📋 |
| Quotations, sales returns, purchases, purchase returns | 🟡 | Goods receiving 📋 |
| Discounts and promotion engine (coupons, automatic promotions) | 🟡 | Requires missing database migrations before use |
| Payments | 🟡 | Onboarding payments ✅; generic ERP payment methods partly simulated |
| Customers, suppliers, expenses | 🟡 | Customer groups/credit limits 📋 |
| Multi-currency and exchange rates | 🟡 | |
| Import/export (Excel, CSV, PDF with Spring Batch) | 🟡 | Requires missing database migrations before use |
| Email verification | 🟡 | |
| File storage: local, AWS S3, Azure Blob, Google Cloud Storage | 🟡 | Some provider operations not implemented |
| Dashboard and reports | 🧩 | Report services are placeholders; dashboard data not wired |
| Accounting (journals, invoices, credit notes) | 📋 | |
| Online storefront, cart and checkout | 🧩 | UI pages without backend integration |
| Multi-vendor marketplace | 📋 | |
| AI provider integration (OpenAI, DeepSeek, Claude, Ollama) | 🧩 | Requires missing database migrations; opt-in policy 📋 |

---

# Technology Stack

Verified versions and upgrade notes: [docs/05-engineering/TECH_STACK.md](docs/05-engineering/TECH_STACK.md).

## Backend

* Java 21 (Gradle toolchain), Gradle 8.12.1
* Spring Boot 3.4.3 (Spring Security 6.4, Spring Data JPA / Hibernate 6.6, Validation, Batch, Retry, WebSocket, WebFlux client)
* Flyway 10 migrations (V1–V6)
* JWT (jjwt 0.11.5)
* SpringDoc OpenAPI 2.6

## Frontend

* Vue 3.5, TypeScript 4.5
* Vue CLI 5 (webpack 5)
* Pinia, Vue Router, Axios
* Bootstrap 5.3, BootstrapVueNext, SCSS
* ApexCharts, Remix Icon

## Data, caching and messaging

* PostgreSQL 15
* Redis 7, Caffeine
* Apache Kafka (Confluent 7.6 images, with ZooKeeper)

## DevOps

* Docker, Docker Compose, nginx
* CI/CD: not set up yet (planned)

## Monitoring

* Spring Boot Actuator
* OpenTelemetry API/SDK dependencies (exporter not configured)

---

# Architecture

A modular-monolith-in-progress: one Spring Boot application and one PostgreSQL database serve a Vue single-page application through nginx. Redis provides caching; Kafka carries asynchronous jobs (verification email, import/export); a transactional outbox publishes onboarding payment events reliably.

```text
Vue 3 SPA  ──►  nginx  ──►  Spring Boot API  ──►  PostgreSQL 15
                               │   │   └──►  Redis (cache)
                               │   └──────►  Kafka (jobs, outbox events)
                               └──────────►  Razorpay · SMTP · S3/Azure/GCS · AI providers (optional)
```

Current and target architecture: [docs/02-architecture/ARCHITECTURE.md](docs/02-architecture/ARCHITECTURE.md).

---

# Project Structure

```text
easy-erp-shop/
├── frontend/                 Vue 3 SPA (src/, public/, Dockerfile, nginx.conf)
├── backend/                  Spring Boot (src/main, src/test, build.gradle.kts, Dockerfile)
├── docs/                     Product, architecture, design, security, engineering,
│                             quality, planning and governance documentation
├── scripts/                  Operational scripts (backup)
├── init-db/                  PostgreSQL init script
├── docker-compose.example.yml
├── .env.example
├── AGENTS.md, CLAUDE.md      Instructions for AI coding agents
└── README.md
```

A `LICENSE` file is not present yet; see the License section below.

---

# Prerequisites

* JDK 21 (Gradle toolchain)
* Node.js — the Docker build uses Node 18; a supported LTS version will be pinned in the engineering foundation phase
* Docker and Docker Compose (also required to run the PostgreSQL integration tests)
* For running outside Docker: PostgreSQL 15+, Redis 7+, Apache Kafka

---

# Environment Configuration

Copy the example files and fill in your own values (never commit them):

```bash
cp .env.example .env
cp docker-compose.example.yml docker-compose.yml
```

Backend example configurations live in `backend/src/main/resources/*.example` (copy to the same name without `.example`). Required values include database credentials and `JWT_SECRET`; AI, Razorpay and SMTP values are optional.

Known limitation: the frontend API base URL is currently set in `frontend/src/services/api.ts` (`http://localhost:9091/api/v1`); `VUE_APP_API_URL` is not yet applied.

---

# Running with Docker

```bash
docker compose up -d
docker compose logs -f
docker compose down
```

Known limitation: with the template's production settings (Flyway enabled, `ddl-auto=validate`) the backend currently fails to start on a new database until the missing migrations are added. The template also starts Ollama by default.

---

# Backend Development

```bash
cd backend
./gradlew bootRun          # run (Windows: gradlew.bat bootRun)
./gradlew clean build      # build
./gradlew clean test       # tests — Docker must be running for Testcontainers
```

---

# Frontend Development

```bash
cd frontend
npm ci                                  # install from lockfile
npm run serve                           # development server
npm run build                           # production build
npx vue-cli-service lint --no-fix       # lint without modifying files
```

---

# API Documentation

When the backend is running:

```text
http://localhost:9090/swagger-ui.html
http://localhost:9090/v3/api-docs
```

Endpoint inventory: [docs/02-architecture/BACKEND_SCHEMA.md](docs/02-architecture/BACKEND_SCHEMA.md).

---

# Storage Providers

Configured with `STORAGE_ACTIVE` (`LOCAL`, `AWS_S3`, `AZURE`, `GCS`). Local storage is the default; cloud providers have some unimplemented operations.

---

# AI Providers

OpenAI, DeepSeek, Claude and Ollama adapters exist (`OPENAI_API_KEY`, `DEEPSEEK_API_KEY`, `ANTHROPIC_API_KEY`). AI features are not yet usable on a migrated database and are planned as an opt-in capability.

---

# Security

Implemented:

* JWT authentication and BCrypt password hashing
* Tenant isolation derived from the authenticated user; fail-closed, permission-based API authorization; warehouse-level access control
* Hashed email OTP verification with attempt limits and signed onboarding context
* Verified Razorpay webhooks with replay protection; webhook and verification rate limiting

Planned: login throttling, token refresh/revocation, security headers/CSP, audit log. Security posture and open findings: [docs/04-security/SECURITY.md](docs/04-security/SECURITY.md).

---

# Docker Services

The compose template defines: PostgreSQL, Redis, ZooKeeper, Kafka, Backend API, Frontend (nginx) and Ollama.

---

# Repository Configuration

The repository includes example configuration only:

```text
.env.example
docker-compose.example.yml
backend/src/main/resources/application.properties.example
backend/src/main/resources/application-local.properties.example
backend/src/main/resources/application-production.properties.example
backend/src/main/resources/application-dev.yml.example
backend/src/main/resources/application-prod.yml.example
backend/src/main/resources/application-storage.yml.example
```

Sensitive values are intentionally excluded from version control.

---

# Documentation

| Area | Documents |
|---|---|
| Start here | [AGENTS.md](AGENTS.md) · [Current state](docs/08-governance/CURRENT_STATE.md) · [Next task](docs/08-governance/NEXT_TASK.md) |
| Product | [Vision](docs/01-product/VISION.md) · [PRD](docs/01-product/PRD.md) · [Business model](docs/01-product/BUSINESS_MODEL.md) · [Glossary](docs/01-product/GLOSSARY.md) · [Requirements](docs/01-product/REQUIREMENTS_CATALOG.md) |
| Architecture | [Architecture](docs/02-architecture/ARCHITECTURE.md) · [System context](docs/02-architecture/SYSTEM_CONTEXT.md) · [TRD](docs/02-architecture/TRD.md) · [Domain model](docs/02-architecture/DOMAIN_MODEL.md) · [Data model](docs/02-architecture/DATA_MODEL.md) · [Backend schema](docs/02-architecture/BACKEND_SCHEMA.md) · [Deployment](docs/02-architecture/DEPLOYMENT_ARCHITECTURE.md) |
| Design | [Design](docs/03-design/DESIGN.md) · [Design system](docs/03-design/DESIGN_SYSTEM.md) · [Tokens](docs/03-design/DESIGN_TOKENS.md) · [Colors](docs/03-design/COLOR_SYSTEM.md) |
| Security | [Security](docs/04-security/SECURITY.md) · [Privacy operations](docs/04-security/PRIVACY_OPERATIONS.md) · [RBAC/ABAC](docs/04-security/RBAC_ABAC.md) |
| Engineering | [Rules](docs/05-engineering/RULES.md) · [Memory](docs/05-engineering/MEMORY.md) · [Repository architecture](docs/05-engineering/REPOSITORY_ARCHITECTURE.md) · [Tech stack](docs/05-engineering/TECH_STACK.md) · [Dependency policy](docs/05-engineering/DEPENDENCY_POLICY.md) |
| Quality | [Testing](docs/06-quality/TESTING.md) · [CI/CD](docs/06-quality/CI_CD.md) · [Definition of done](docs/06-quality/DEFINITION_OF_DONE.md) |
| Planning & governance | [Phases](docs/07-planning/PHASES.md) · [Roadmap](docs/07-planning/MASTER_ROADMAP.md) · [Phase 01 plan](docs/07-planning/phases/PHASE-01-ENGINEERING-FOUNDATION.md) · [Implementation gates](docs/08-governance/IMPLEMENTATION_GATES.md) · [Decision log](docs/08-governance/DECISION_LOG.md) |
| Historical reports | [Production readiness analysis](docs/production-readiness-analysis.md) · [Phase 1 security audit](docs/phase-1-security-audit.md) · [Phase 2 onboarding analysis](docs/phase-2-onboarding-architecture-analysis.md) · Phase 2 slice reports [1](docs/phase-2-slice-1-completion-report.md), [2](docs/phase-2-slice-2-completion-report.md), [3](docs/phase-2-slice-3-completion-report.md), [payment analysis](docs/phase-2-slice-3-payment-architecture-analysis.md) |

---

# Known Limitations

* Application cannot start in `validate` mode on a fresh migrated database (missing migrations for discounts, promotions, import/export, AI and user-profile tables).
* No stock movement ledger or accounting ledger; concurrent stock updates are not yet protected.
* Dashboard, reports, shipments and storefront are scaffolds; several UI routes are disabled.
* No CI pipeline, no frontend tests, frontend lint errors outstanding.
* Frontend API URL and backend CORS origins are hard-coded.
* The bundled backup script references outdated container names and has no restore procedure.

---

# Screenshots

## Home Page

<img src="docs/screenshots/home-page.jpg" width="400">

## User Onboarding

### Email Verification

<img src="docs/screenshots/user-onboard-step-1-email-verification.jpg" width="400">

**Email Verification**

<img src="docs/screenshots/user-onboard-step-1-email-otp-verification.jpg" width="400">

**OTP Verification**

<img src="docs/screenshots/user-onboard-step-1-email-verified.jpg" width="400">

**Email Verified**

### Company Details

<img src="docs/screenshots/user-onboard-step-2-company-details.jpg" width="400">

### User Details

<img src="docs/screenshots/user-onboard-step-3-user-details.jpg" width="400">

### Plan Selection

<img src="docs/screenshots/user-onboard-step-4-plan-selection.jpg" width="400">

### Warehouse Setup

<img src="docs/screenshots/user-onboard-step-5-warehouse-setup-page1.jpg" width="400">

**Warehouse Setup - Step 1**

<img src="docs/screenshots/user-onboard-step-5-warehouse-setup-page2.jpg" width="400">

**Warehouse Setup - Step 2**

### POS General Configuration

<img src="docs/screenshots/user-onboard-step-6-pos-general-configuration-setting.jpg" width="400">

## Product Management

### Create Product

<img src="docs/screenshots/create-product-page.jpg" width="400">

### Import Products

<img src="docs/screenshots/import-products.jpg" width="400">

### Product List

<img src="docs/screenshots/imported-product-list.jpg" width="400">

## Sales

<img src="docs/screenshots/create-sale.jpg" width="400">

## Role & Permission Management

<img src="docs/screenshots/group-and-permission-creation.jpg" width="400">

## Dashboard

<img src="docs/screenshots/dashboard.jpg" width="400">

---

# License

Copyright (c) 2026 Sunil Prajapat

All Rights Reserved.

This repository is provided for portfolio, recruitment, evaluation,
and demonstration purposes only.

No permission is granted to copy, modify, distribute, sublicense,
or commercially use the source code without prior written permission
from the author.

---

# Disclaimer

This project is under active development.

Features, APIs, database structures, and integrations may change between releases.

---

# Author

Sunil Prajapat

Full Stack Developer

GitHub:
https://github.com/sunilprajapatdeveloper

Project Repository:
https://github.com/sunilprajapatdeveloper/easy-erp-shop
