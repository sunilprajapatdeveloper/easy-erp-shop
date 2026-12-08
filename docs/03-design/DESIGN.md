# Design — UI/UX Direction

| Field | Value |
|---|---|
| Document status | Existing UI: Verified (code + screenshots); direction: Proposed |
| Last updated | 2026-12-08 |
| Baseline commit | `15755a8` |
| Related | [DESIGN_SYSTEM.md](DESIGN_SYSTEM.md) · [DESIGN_TOKENS.md](DESIGN_TOKENS.md) · [COLOR_SYSTEM.md](COLOR_SYSTEM.md) |

No UI change is made in Phase 00.

## 1. Existing UI assessment

Sources: `frontend/src/assets/css/style.scss` (2,061 lines), `responsive.scss` (712), `dark-theme.scss` (237), `components/Layouts/*`, screenshots in `docs/screenshots/` (dashboard, create sale, product, import, onboarding steps 1–6, roles).

| Aspect | Observation | Impact |
|---|---|---|
| Foundation | Bootstrap 5.3 + bootstrap-vue-next, template-derived SCSS, CSS variables `--primaryColor`, `--secondaryColor`, … | Good base to tokenize; not a framework swap candidate |
| Typography | Inter from Google Fonts (`@import url(...)`), `--fontSize: 16px` | Sound choice; remote font request (privacy/CSP/perf) |
| Navigation | Dark navy sidebar of large stacked icon tiles (~115 px tall each); ~6 items visible at 1080 p; module list long | Slow scanning; poor density for ERP with 15+ modules |
| Header | Logo text, burger, POS button, fullscreen, notifications (static badge "3"), avatar, settings | Reasonable; notification count appears hard-coded |
| Cards & layout | White cards on `#eef3fa`-like background, generous padding | Clean but low density for operational screens |
| Forms | White inputs with no visible border on light background (create sale) | Weak affordance; fails WCAG 1.4.11 non-text contrast for field boundaries |
| Data | Dashboard shows static/mock values ("Top Selling Products (2023)", `$` amounts) while `DashboardServiceImpl` is commented out | Misleading; must show real data or empty states |
| Currency | `$` hard-coded in sale form and dashboard | Wrong for INR-first product; must use tenant/warehouse currency |
| Page title | Browser title "EasyERPShop - Vue.js Inventory…" (template leftover) | Branding polish |
| Dark theme | `.theme-dark` class on `body`, toggle in `LightDarkSwtich.vue` (file name typo), persisted in `localStorage`; no `prefers-color-scheme` | Partial; overrides by selector, not tokens |
| Motion | AOS (animate on scroll) initialized in a global mixin on every component mount | Unnecessary for an ERP; costs performance; no reduced-motion handling found |
| Performance | 2.85 MiB entry bundle; duplicate Bootstrap CSS import | Slow first load (NFR-PERF-002) |
| Accessibility | Not audited; icon-only buttons in header need labels (verify); low-contrast text tokens (see COLOR_SYSTEM) | WCAG 2.2 AA target not met yet |

## 2. Art direction

**"LEDGER CLEAR — Operational Indigo Enterprise."** Calm, precise, data-first. Indigo is kept from the existing brand as the single accent; everything else is neutral slate. Hierarchy comes from typography weight, alignment and spacing — not from color, shadows or gradients.

| Element | Direction |
|---|---|
| Visual concept | Instrument panel for a shop: quiet surfaces, strong numbers, one accent for action |
| Typography | Inter (self-hosted), tabular numerals for money and quantities; 14 px base for dense ERP tables, 16 px for forms/storefront |
| Color | Slate neutrals + indigo primary (`#4F46E5`, existing brand) + semantic set; no decorative gradients |
| Layout/grid | 12-column fluid grid, 24 px gutters desktop, 16 px tablet/mobile; max content width 1440 px for ERP pages, full-bleed for POS |
| Spacing | 4 px base unit, 8 px rhythm |
| Radius | 6 px controls, 8 px cards, 12 px dialogs; pills only for status badges |
| Depth | Borders first (1 px slate-200), shadows only for overlays (menus, dialogs, toasts) |
| Motion | 120–200 ms ease-out for state feedback; no scroll-triggered animation in ERP/POS; honor `prefers-reduced-motion` |
| Iconography | One icon set (Remix Icon already used); Font Awesome kept only where already used, removal later |
| Imagery | Product photos square 1:1 on neutral background; storefront hero imagery only on storefront |

## 3. Application surfaces

| Surface | Priority | Layout | Notes |
|---|---|---|---|
| ERP portal | Clarity + density | Collapsible left nav (240 px expanded / 64 px rail) grouped by domain (Sell, Stock, Buy, Money, People, Reports, Settings); top bar with tenant/warehouse switcher, search, user menu | Replace icon tiles with list items 40 px tall |
| POS | Speed | Full-screen, no sidebar; left: cart (60 %), right: tenders/keypad (40 %); persistent scan input focus; F-key shortcuts; 48 px touch targets | Separate route group with its own layout |
| Storefront (M4) | Discovery + conversion | Mobile-first, tenant-branded, image-led | Separate public app |
| Marketplace seller center (M5) | Operational workflows | Reuses ERP shell with seller-specific nav | — |
| Platform admin | Safety | Distinct visual marker (header color band) to avoid confusion with tenant context | — |
| Onboarding wizard | Trust | Stepper driven by server state (H-P2) | Already restructured server-side |

## 4. Navigation architecture (ERP, proposed)

```
Dashboard
Sell: POS · Sales · Quotations · Returns · Customers · Promotions & Discounts
Stock: Products · Categories/Brands/Units · Stock levels · Adjustments · Transfers · Import/Export
Buy: Purchases · Goods receipts · Purchase returns · Suppliers
Money: Payments · Expenses · Accounting (Phase 07) · Currencies
Reports: Sales · Purchases · Stock · Finance
Settings: Company · Warehouses · Users & roles · Taxes · Payment gateways · POS · Email/SMS · Branding · Security
```
Items appear only if the user holds the permission (UX only; backend enforces).

## 5. Interaction patterns

- List pages: filter bar + table + bulk actions + pagination; row click opens detail; destructive actions confirm with the object name.
- Forms: single column ≤ 640 px for simple entities; two columns for documents; sticky footer with primary action; inline validation from server field errors (problem details).
- Documents (sale, purchase): header (party, warehouse, date) → lines table → totals panel computed by server preview endpoint.
- Feedback: toasts for success, inline alerts for errors that need action, skeletons for loading > 300 ms, explicit empty states with next action, permission-denied state explains which permission is missing.
- Keyboard: `/` focus search, `Ctrl+K` command palette (later), POS F-keys (F2 search, F4 customer, F8 pay, F9 hold, Esc cancel).

## 6. Responsive behavior

| Breakpoint | ERP | POS | Storefront |
|---|---|---|---|
| ≥ 1440 | Expanded nav, max-width content | Two panes | 4-col product grid |
| 1024–1439 | Rail nav | Two panes | 3-col |
| 768–1023 | Overlay nav; tables scroll horizontally with sticky first column | Stacked panes, tenders in drawer | 2-col |
| < 768 | Read-mostly; key flows (approvals, stock lookup) | Not supported for cashier use (scanner page exists) | 2-col / 1-col |

## 7. Design acceptance criteria

- DA-01: Every screen uses tokens only (no raw hex in components) after migration of that screen.
- DA-02: Text contrast ≥ 4.5:1 (≥ 3:1 for ≥ 24 px or 18.66 px bold); field borders/focus ≥ 3:1.
- DA-03: Visible focus ring on every interactive element; full keyboard operation of POS checkout.
- DA-04: Currency symbol and number format from tenant/warehouse settings (INR default formatting `en-IN`).
- DA-05: No mock data shown as real; empty/loading/error states exist for each data region.
- DA-06: `prefers-reduced-motion` disables non-essential motion; AOS removed from ERP/POS.
- DA-07: Checked at 1440, 1280, 1024, 768, 375 widths; no horizontal page overflow.
