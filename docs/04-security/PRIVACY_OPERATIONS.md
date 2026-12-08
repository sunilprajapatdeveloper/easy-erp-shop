# Privacy Operations

| Field | Value |
|---|---|
| Document status | Proposed engineering policy; legal applicability **not verified** |
| Last updated | 2026-12-08 |
| Baseline commit | `15755a8` |

> **Limitation.** Phase 00 did not consult official legal texts or professionals. Laws listed in §8 are identified as *likely relevant* and must be confirmed against current official sources (e.g. MeitY, CBIC/GST Council, Department of Consumer Affairs, CERT-In, RBI publications) by a qualified adviser before any pilot (RISK-0007). This document separates **applicable law (to be confirmed)** from **proposed engineering policy**.

## 1. Roles

For tenant business data (customers, suppliers, employees of a tenant), the **tenant** decides purposes; EasyErpShop processes on its behalf (processor-like role). For onboarding/account data of tenant owners and platform users, EasyErpShop decides purposes (controller-like role). Marketplace (M5) changes this: shopper identities may be platform-controlled (DEC-0014).

## 2. Personal data inventory (verified fields)

| Data subject | Entity / table | Fields | Purpose |
|---|---|---|---|
| Tenant owner / employee | `User` / `users` | email, phone, password hash, password-changed-at, roles, warehouse assignments | Authentication, authorization |
| Tenant owner (prospect) | `OnboardingSession`, `EmailVerification` | normalized email, OTP hash, attempt counters, IP-derived data (verification attempts) | Verification, abuse prevention |
| Tenant (business, may include sole-proprietor personal data) | `Company` | name, phone, email, country, city, address, postal code | Account, invoicing |
| Customer of a tenant | `Customer` / `customers` | name, email, phone, country, city | Sales, receipts, loyalty |
| Supplier contact | `Supplier` / `supplier` | name, email, phone, country, city, address, tax number | Procurement |
| User profile | `UserProfile` / `user_profiles` (unmigrated) | Unknown — inspect in P01-007.1 | — |
| Payments | `payments`, onboarding payment intents, provider ledger | Provider references, amounts; **no card data** (provider-hosted checkout); ledger stores payload hash, not payload | Settlement, reconciliation |
| Media | `media` | Uploaded files (may contain personal data) | Product images, documents |
| Logs | application logs | Should contain IDs only; onboarding verified; rest unverified | Operations |
| AI | `ai_prompts`, `ai_usage_logs` (unmigrated) | Prompts may contain business/personal data | AI features |

## 3. Principles (proposed engineering policy)

1. **Minimization** — collect only fields needed for the stated purpose; optional fields stay optional.
2. **Purpose binding** — tenant data is used only to provide the service to that tenant; no cross-tenant analytics without anonymization and approval.
3. **Tenant isolation** — enforced technically (SECURITY.md).
4. **Transparency** — privacy notice for platform users; tenants provide notices to their customers (template to be offered).
5. **Consent where applicable** — marketing communications opt-in (`SocialMediaSettings`/email marketing not built yet); verification email is service-necessary.
6. **Security** — encryption in transit (TLS at edge, required), encryption at rest via disk/managed DB, hashed credentials and OTPs.

## 4. Data subject requests (proposed workflows)

| Request | Process | Constraints |
|---|---|---|
| Access/export | Tenant exports its customers' data via import/export (CSV/XLSX); platform users request their account data from platform support | Export jobs blocked until GAP-0001 fixed |
| Correction | Tenant edits records; platform users edit profile | Posted financial documents keep historical values; correction via new document |
| Deletion | Soft-delete + anonymize personal fields (name → "Deleted customer #id", contact fields null) | Statutory retention of invoices/ledgers overrides deletion; keep minimum data |
| Objection to marketing | Opt-out flag per customer (to build) | — |

Response target (proposed): acknowledge in 72 h, complete within the legally required window once confirmed.

## Retention schedule

| Data | Proposed retention | Basis |
|---|---|---|
| Onboarding sessions not completed | 30 days after expiry, then delete | Minimization |
| OTP hashes / verification attempts | 7 days | Abuse investigation |
| Financial documents, ledgers, invoices, payments | Statutory period for tax/accounting records (to confirm; commonly cited as several years under GST law) | Legal obligation (to confirm) |
| Tenant master data after offboarding | Export offered, then delete after 90 days except statutory records | Contract (proposed) |
| Application logs | 30–180 days (CERT-In direction applicability to confirm) | Security |
| Provider event ledger | Same as financial records | Reconciliation |
| Backups | 30 days rolling; deleted data disappears from backups by expiry | Operational |
| AI prompts/usage | 30 days unless tenant opts for longer; never used for model training by default | Minimization |

## 5. Tenant offboarding

1. Tenant owner requests closure (or subscription lapses beyond grace).
2. Read-only period with full export (proposed 30 days).
3. Anonymize personal data in non-statutory records; retain statutory records in restricted storage.
4. Delete media objects and caches; backups expire naturally.
5. Record completion in audit log.

## 6. Incident and breach response

- Detect → contain (rotate secrets, revoke tokens, disable feature) → assess scope (which tenants, which data) → notify as required (authorities and affected tenants within legal timelines — to confirm) → remediate → review.
- Current open incident-class finding: **SEC-F00 credentials in public Git history** — treat as an incident: rotate, check provider dashboards (OpenAI usage, SMTP account activity, Razorpay test dashboard) for misuse, record outcome.

## 7. Subprocessors (configured in code; actual use depends on deployment)

| Provider | Data shared | Status |
|---|---|---|
| Razorpay | Order amount, receipt ID; customer contact if provided at checkout | Optional |
| SMTP provider (tenant- or platform-configured) | Recipient email, message content | Required for verification |
| AWS S3 / Azure / GCS | Media files | Optional |
| OpenAI / Anthropic / DeepSeek / Ollama (self-hosted) | Prompts (may include business data) | Optional, disabled until policy exists |
| Exchange-rate provider | None personal | Optional |
| Google Fonts (client-side) | Visitor IP/user-agent to Google | Replace by self-hosting (SEC-F18) |

AI data boundary (proposed): opt-in per tenant; send minimum context; strip personal identifiers where feasible; record provider, model, token usage; contractual no-training settings; no AI calls on payment/credential data.

## 8. Legal and regulatory considerations (to confirm)

| Area | Instrument (to verify against official text) | Why it may apply | Engineering implication |
|---|---|---|---|
| Data protection (India) | Digital Personal Data Protection Act, 2023 and its implementing rules | Processing personal data of individuals in India | Notices, consent records where consent is the basis, data-principal requests, breach notification, retention limits, processor contracts |
| Cyber incidents | CERT-In directions under the IT Act, 2000 | Service provider in India | Incident reporting timelines; log retention; synchronized clocks |
| GST | CGST/SGST/IGST Acts and rules (invoice contents, e-invoicing thresholds) | Tenants issue tax invoices through the system | Invoice numbering, HSN/SAC, tax breakup, e-invoice (IRN) integration later, record retention |
| E-commerce | Consumer Protection (E-Commerce) Rules, 2020 | Storefront (M4) and marketplace (M5) | Seller information display, grievance officer, return/refund policy display, no manipulated pricing |
| Payments | RBI rules on card data storage and payment aggregators | Payments via Razorpay | Never store card data; use provider tokenization; reconcile settlements |
| Legal metrology / pricing display | Packaged commodities rules (MRP display) | Retail product data | MRP field and display (not modeled) |
| International | GDPR etc. | Only if EU/other markets are targeted | Out of scope until markets decided |

No compliance claim is made for any of these.
