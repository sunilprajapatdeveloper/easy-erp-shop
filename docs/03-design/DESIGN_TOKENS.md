# Design Tokens

| Field | Value |
|---|---|
| Document status | Proposed (DEC-0012); not implemented |
| Last updated | 2026-12-08 |
| Baseline commit | `15755a8` |

Naming: CSS custom properties prefixed `--ees-` (EasyErpShop). Figma variable names mirror them with `/` separators (e.g. `color/text/muted`). Three tiers: **primitive** (raw scale) → **semantic** (meaning) → **component** (specific use). Components consume semantic or component tokens only.

## 1. Primitive tokens

```css
:root {
  /* Slate */
  --ees-slate-50:#F8FAFC; --ees-slate-100:#F1F5F9; --ees-slate-200:#E2E8F0; --ees-slate-300:#CBD5E1;
  --ees-slate-400:#94A3B8; --ees-slate-500:#64748B; --ees-slate-600:#475569; --ees-slate-700:#334155;
  --ees-slate-800:#1E293B; --ees-slate-900:#0F172A; --ees-slate-950:#0B1120;
  /* Indigo (brand) */
  --ees-indigo-50:#EEF2FF; --ees-indigo-100:#E0E7FF; --ees-indigo-400:#818CF8;
  --ees-indigo-600:#4F46E5; --ees-indigo-700:#4338CA; --ees-indigo-900:#312E81;
  /* Semantic bases */
  --ees-green-100:#DCFCE7; --ees-green-700:#15803D; --ees-green-800:#166534; --ees-green-400:#4ADE80;
  --ees-amber-100:#FEF3C7; --ees-amber-700:#B45309; --ees-amber-800:#92400E; --ees-amber-400:#FBBF24;
  --ees-red-100:#FEE2E2;   --ees-red-700:#B91C1C;   --ees-red-800:#991B1B;   --ees-red-400:#F87171;
  --ees-sky-100:#E0F2FE;   --ees-sky-700:#0369A1;   --ees-sky-800:#075985;   --ees-sky-400:#38BDF8;
}
```

## 2. Semantic tokens

```css
:root, [data-theme="light"] {
  --ees-color-bg: var(--ees-slate-50);
  --ees-color-surface: #FFFFFF;
  --ees-color-surface-subtle: var(--ees-slate-100);
  --ees-color-text: var(--ees-slate-900);
  --ees-color-text-muted: var(--ees-slate-600);
  --ees-color-text-subtle: var(--ees-slate-500);
  --ees-color-border: var(--ees-slate-200);
  --ees-color-border-strong: var(--ees-slate-500);
  --ees-color-primary: var(--ees-indigo-600);
  --ees-color-primary-hover: var(--ees-indigo-700);
  --ees-color-primary-subtle: var(--ees-indigo-50);
  --ees-color-on-primary: #FFFFFF;
  --ees-color-success: var(--ees-green-700);  --ees-color-success-bg: var(--ees-green-100);  --ees-color-success-fg: var(--ees-green-800);
  --ees-color-warning: var(--ees-amber-700);  --ees-color-warning-bg: var(--ees-amber-100);  --ees-color-warning-fg: var(--ees-amber-800);
  --ees-color-danger:  var(--ees-red-700);    --ees-color-danger-bg:  var(--ees-red-100);    --ees-color-danger-fg:  var(--ees-red-800);
  --ees-color-info:    var(--ees-sky-700);    --ees-color-info-bg:    var(--ees-sky-100);    --ees-color-info-fg:    var(--ees-sky-800);
  --ees-color-focus: var(--ees-indigo-600);
}
[data-theme="dark"] {
  --ees-color-bg: var(--ees-slate-950);
  --ees-color-surface: #111827;
  --ees-color-surface-subtle: var(--ees-slate-800);
  --ees-color-text: var(--ees-slate-100);
  --ees-color-text-muted: var(--ees-slate-400);
  --ees-color-border: var(--ees-slate-700);
  --ees-color-primary: var(--ees-indigo-400); /* 5.95:1 on #111827 */
  --ees-color-on-primary: #111827;
  --ees-color-success: var(--ees-green-400); --ees-color-warning: var(--ees-amber-400);
  --ees-color-danger: var(--ees-red-400);   --ees-color-info: var(--ees-sky-400);
}
@media (prefers-color-scheme: dark) { :root:not([data-theme="light"]) { /* same values as [data-theme="dark"] */ } }
```

## 3. Typography

| Token | Size / line-height | Weight | Use |
|---|---|---|---|
| `--ees-font-family` | `"Inter", system-ui, -apple-system, "Segoe UI", Roboto, sans-serif` | — | All UI (self-hosted Inter) |
| `--ees-font-numeric` | `font-variant-numeric: tabular-nums` | — | Money, quantities, tables |
| `--ees-text-display` | 30 px / 38 px | 600 | Dashboard KPI values, storefront hero |
| `--ees-text-h1` | 24 px / 32 px | 600 | Page titles |
| `--ees-text-h2` | 20 px / 28 px | 600 | Section headings |
| `--ees-text-h3` | 16 px / 24 px | 600 | Card titles |
| `--ees-text-body` | 14 px / 20 px | 400 | ERP body, tables |
| `--ees-text-body-lg` | 16 px / 24 px | 400 | Forms, storefront |
| `--ees-text-label` | 13 px / 18 px | 500 | Form labels, table headers (no all-caps letter-spacing tricks below 12 px) |
| `--ees-text-caption` | 12 px / 16 px | 400 | Helper text, timestamps |
| `--ees-text-pos-total` | 32 px / 40 px | 700 | POS grand total |

Weights limited to 400/500/600/700.

## 4. Spacing (4 px base)

`--ees-space-0:0; -1:4px; -2:8px; -3:12px; -4:16px; -5:20px; -6:24px; -8:32px; -10:40px; -12:48px; -16:64px`. Layout rhythm uses multiples of 8 px.

## 5. Radius, borders, shadows

| Token | Value |
|---|---|
| `--ees-radius-sm` | 4 px (badges, checkboxes) |
| `--ees-radius-md` | 6 px (inputs, buttons) |
| `--ees-radius-lg` | 8 px (cards) |
| `--ees-radius-xl` | 12 px (dialogs, drawers) |
| `--ees-radius-full` | 9999 px (status pills, avatars) |
| `--ees-border-width` | 1 px |
| `--ees-shadow-sm` | `0 1px 2px rgb(15 23 42 / .06)` (sticky headers) |
| `--ees-shadow-md` | `0 4px 12px rgb(15 23 42 / .10)` (menus, popovers) |
| `--ees-shadow-lg` | `0 12px 32px rgb(15 23 42 / .16)` (dialogs) |

## 6. Breakpoints and widths

`--ees-bp-sm:576px; --ees-bp-md:768px; --ees-bp-lg:1024px; --ees-bp-xl:1280px; --ees-bp-2xl:1440px` (aligned with Bootstrap's 576/768/992/1200/1400 where possible; 992→1024 and 1200→1280 deviation is deliberate for laptop layouts — confirm in P01-011). Content max width `--ees-content-max: 1440px`; form max `--ees-form-max: 640px`.

## 7. Motion

`--ees-duration-fast:120ms; --ees-duration-base:200ms; --ees-duration-slow:300ms; --ees-ease-out:cubic-bezier(.2,.8,.2,1)`. Animate `opacity`/`transform` only. Under `@media (prefers-reduced-motion: reduce)` durations become `0ms` except essential progress indicators.

## 8. Z-index layers

`--ees-z-base:0; --ees-z-sticky:100; --ees-z-nav:200; --ees-z-dropdown:1000; --ees-z-drawer:1040; --ees-z-modal:1050; --ees-z-popover:1070; --ees-z-toast:1090` (compatible with Bootstrap's modal/popover/toast z-indices).

## 9. Component tokens (examples)

```css
:root {
  --ees-button-height-md: 36px; --ees-button-height-lg: 44px; --ees-button-height-pos: 56px;
  --ees-input-height: 36px; --ees-input-border: var(--ees-color-border-strong);
  --ees-table-row-height: 40px; --ees-table-row-height-compact: 32px;
  --ees-nav-width: 240px; --ees-nav-rail-width: 64px; --ees-topbar-height: 56px;
  --ees-pos-touch-target: 48px;
}
```

## 10. Bootstrap bridge

Map Bootstrap Sass variables to tokens at build time (`$primary: #4F46E5` etc.) and set Bootstrap 5.3 CSS variables (`--bs-primary`, `--bs-body-color`, `--bs-border-color`, `--bs-body-font-family`) from `--ees-*` so existing components inherit the system without rewrites.
