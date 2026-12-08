# Design System

| Field | Value |
|---|---|
| Document status | Proposed |
| Last updated | 2026-12-08 |
| Baseline commit | `15755a8` |
| Tokens | [DESIGN_TOKENS.md](DESIGN_TOKENS.md) · Colors: [COLOR_SYSTEM.md](COLOR_SYSTEM.md) · Direction: [DESIGN.md](DESIGN.md) |

## 1. Foundation

Built on the existing stack: Bootstrap 5.3 + bootstrap-vue-next 0.7.3 + project SCSS. Components live in `frontend/src/components/` (218 files today, organized by feature: `Layouts`, page-specific folders). Proposed: a `components/ui/` folder for shared primitives named `Ees<Name>.vue` wrapping Bootstrap/BVN components where they add consistent behavior; feature components stay where they are.

## 2. Component catalog and required states

Every component documents: default, hover, focus-visible, active, disabled, loading, error, empty (where relevant), dark theme, RTL-safe spacing (logical properties), keyboard behavior, ARIA.

| Component | Variants | Specific states & rules |
|---|---|---|
| Button | primary, secondary (outline), ghost, danger, link; sizes md/lg/pos | Loading shows spinner + keeps width; icon-only requires `aria-label`; one primary per region |
| Input / textarea | text, number, money, search | Label always visible (no placeholder-as-label); helper + error text linked via `aria-describedby`; money input right-aligned, tabular |
| Select / combobox | single, multi (existing `vue-multiselect`), async search | Type-ahead; "no results" state; keyboard navigation |
| Date picker | date, range | Native `<input type="date">` first (already used); locale `en-IN` display |
| Search field | global, table filter | `/` shortcut; clear button; debounced server query |
| Dropdown menu | actions | Escape closes; focus returns to trigger |
| Data table | standard, compact, selectable | Sticky header; sortable column headers with `aria-sort`; numeric columns right-aligned; row actions menu; loading skeleton rows; empty state with CTA; error row with retry |
| Pagination | page, load-more | Shows range "1–25 of 312" |
| Filters | bar, drawer (mobile) | Applied filters as removable chips; URL-synced |
| Tabs | line | Arrow-key navigation (`role="tablist"`) |
| Card | default, KPI | KPI: label, value (display token), delta, period; never mock values |
| Modal / dialog | confirm, form | Focus trap; Escape closes unless destructive in progress; destructive confirm repeats object name |
| Drawer | right | Used for filters and quick edit |
| Alert | info/success/warning/danger | Icon + text; dismissible when non-blocking |
| Toast | success/info/error | `vue-toastification` (existing); errors needing action are not toasts |
| Badge / status pill | per document state | Text + color; state names from backend enums mapped to labels |
| Tooltip | — | Not the only carrier of essential info; keyboard reachable |
| Chart | bar, line, donut, sparkline | ApexCharts (existing); palette from COLOR_SYSTEM §7; accessible data table alternative |
| Skeleton loader | text, row, card | Shown after 300 ms |
| Empty state | — | Illustration optional; message + primary action |
| Error state | page, inline | Human message + correlation ID from problem details |
| Permission-denied state | page, inline | "You need *Sales: View* permission. Ask your administrator." |
| Stepper | onboarding | Driven by server `nextRequiredAction` |

## 3. Layout patterns

- **App shell:** top bar 56 px; left nav 240/64 px; content padding 24 px (16 px < 1024).
- **Page header:** title (h1), breadcrumb, primary action right-aligned.
- **List page**, **detail page**, **document editor** (header → lines → totals), **settings page** (left section nav + forms), **POS layout** (full-screen two-pane).
- **Forms:** label above field; 16 px vertical gap; group with section headings; two-column at ≥ 1024 for documents.
- **Dashboards:** KPI row (4 cards ≥ 1280, 2 ≤ 1024), then charts in 2 columns, then tables. Every widget has period selector and empty state.

## 4. Surface rules

| Surface | Density | Notes |
|---|---|---|
| ERP | Compact tables (40 px rows), 14 px body | Bulk actions, keyboard shortcuts |
| POS | Large targets (≥ 48 px), 16–32 px type | Scan field always focused after each action; totals always visible; no hover-only affordances; audible/visual scan feedback |
| Storefront | Comfortable, 16 px body | Product cards with image, title (2 lines max), price, stock badge; mobile sticky add-to-cart |
| Seller center / platform admin | ERP density | Platform admin header band to signal elevated context |

## 5. Accessibility (target WCAG 2.2 AA — proposed)

Key checks per component: contrast (1.4.3, 1.4.11), focus visible and not obscured (2.4.7, 2.4.11), target size minimum 24×24 px (2.5.8; POS uses 48 px), keyboard operability (2.1.1), labels/instructions (3.3.2), error identification (3.3.1), consistent help/navigation (3.2.6), redundant entry avoided in multi-step onboarding (3.3.7), accessible authentication without cognitive tests (3.3.8 — OTP copy-paste allowed). Tooling proposal: axe-core in Playwright tests (Phase 01 P01-009 decision).

## 6. Icons

Remix Icon (already bundled locally and imported twice — `assets/css/remixicon.css` and `remixicon/fonts/remixicon.css`; dedupe). Font Awesome used for 5 icons — replace with Remix equivalents in Phase 12. Icon size 16/20/24 px; decorative icons `aria-hidden="true"`.

## 7. Content style

Sentence case for labels and buttons; verbs on buttons ("Create sale", not "Submit"); numbers formatted by locale; dates `DD MMM YYYY` in UI, ISO in APIs; currency from tenant settings.

## 8. Governance

- New shared component → documented here with states before use in 2+ places.
- Raw hex values and ad-hoc spacing in new code are review failures.
- Figma library (if adopted) mirrors token names; code is the source of truth for values.
- Visual regression screenshots for key screens (dashboard, product list, create sale, POS, onboarding) captured before and after each design-system task.
