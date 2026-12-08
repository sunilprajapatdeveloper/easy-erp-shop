# Color System

| Field | Value |
|---|---|
| Document status | Existing colors Verified; proposed palette Proposed (not final until owner review) |
| Last updated | 2026-12-08 |
| Baseline commit | `15755a8` |

Contrast ratios below were computed with the WCAG 2.x relative-luminance formula on 2026-12-08.

## 1. Existing colors (from `assets/css/style.scss`)

| Variable / literal | Value | Usage (approx. occurrences) | Contrast on #FFFFFF |
|---|---|---|---|
| `--primaryColor`, `--blackColor` | `#1e293b` | Headings, sidebar | 14.63 ✔ |
| `--secondaryColor` | `#6366f1` | Accent (10) | 4.47 ✘ (just below 4.5 for text) |
| literal | `#4f46e5` | Buttons/active nav (13) | 6.29 ✔ |
| literal | `#03b288` | Teal accent (15, most used literal) | 2.72 ✘ |
| `--paraColor` | `#838a95` | Body paragraphs | 3.48 ✘ |
| `--optionalColor` | `#8d929a` | Secondary text | 3.13 ✘ |
| `--textColor` | `#6b7280` | Text | 4.83 ✔ |
| `--successColor` | `#10b981` | Success | 2.54 ✘ as text |
| `--warningColor` | `#f59e0b` | Warning | 2.15 ✘ as text |
| `--dangerColor` | `#ef4444` | Danger | 3.76 ✘ as text |
| `--redColor` | `#e30d24` | Errors | 4.83 ✔ |
| literal | `#ea3548` | Red accent (8) | 4.12 ✘ |
| `--ashColor`/`--grayColor` | `#f1f5f9` | Backgrounds | — |
| dark theme background | `#0E1622` | `.theme-dark` | `#cbcbcb` text on it: 11.19 ✔ |

**Findings:** body-text and semantic tokens fail AA as text on white; two competing accents (indigo and teal) plus two reds; dark theme defined by selector overrides rather than variables.

## 2. Decision on brand primary

The Phase 00 brief suggested blue `#2563EB` (5.17:1 on white). The existing product already uses **indigo `#4F46E5`** (6.29:1) for primary actions and charts, matching the logo screenshots. **Proposal: keep indigo as primary** for brand continuity; blue is used only as the info color. Owner may override (open item in DECISION_LOG DEC-0012).

## 3. Proposed light palette

| Role | Token | Value | Check |
|---|---|---|---|
| Background | `--ees-color-bg` | `#F8FAFC` | — |
| Surface | `--ees-color-surface` | `#FFFFFF` | — |
| Surface subtle | `--ees-color-surface-subtle` | `#F1F5F9` | — |
| Text primary | `--ees-color-text` | `#0F172A` | 17.85 ✔ |
| Text secondary | `--ees-color-text-muted` | `#475569` | 7.58 ✔ |
| Text tertiary / placeholder | `--ees-color-text-subtle` | `#64748B` | 4.76 ✔ |
| Border | `--ees-color-border` | `#E2E8F0` | decorative only (1.23) |
| Border strong (inputs) | `--ees-color-border-strong` | `#94A3B8` | 2.56 — **use `#64748B` (4.76) where the border is the only boundary cue** (WCAG 1.4.11) |
| Primary | `--ees-color-primary` | `#4F46E5` | 6.29 ✔ (white text on it 6.29 ✔) |
| Primary hover | `--ees-color-primary-hover` | `#4338CA` | 7.90 ✔ |
| Primary subtle bg | `--ees-color-primary-subtle` | `#EEF2FF` | — |
| Focus ring | `--ees-color-focus` | `#4F46E5` 2 px + 2 px offset | ≥ 3:1 vs bg |

## 4. Semantic pairs (light) — foreground on background

| State | Solid (text/icon on white) | Ratio | Subtle bg + fg | Ratio |
|---|---|---|---|---|
| Success | `#15803D` | 5.02 ✔ | `#DCFCE7` + `#166534` | 6.49 ✔ |
| Warning | `#B45309` | 5.02 ✔ | `#FEF3C7` + `#92400E` | 6.37 ✔ |
| Danger | `#B91C1C` | 6.47 ✔ | `#FEE2E2` + `#991B1B` | 6.80 ✔ |
| Info | `#0369A1` | 5.93 ✔ | `#E0F2FE` + `#075985` | 6.59 ✔ |

Never convey state by color alone: pair with icon and text.

## 5. Proposed dark palette

| Role | Value | Check |
|---|---|---|
| Background | `#0B1120` | — |
| Surface | `#111827` | — |
| Text primary | `#F1F5F9` on bg | 17.19 ✔ |
| Text on surface | `#E2E8F0` on `#111827` | 14.39 ✔ |
| Text muted | `#94A3B8` on `#111827` | 6.92 ✔ |
| Primary (dark) | `#818CF8` (indigo-400) on `#111827` | 5.95 ✔ (dark text `#111827` on it for filled buttons: 5.95 ✔) |
| Success / warning / danger / info | `#4ADE80` 10.18 · `#FBBF24` 10.63 · `#F87171` 6.41 · `#38BDF8` 8.28 (all on `#111827`) | ✔ |

Theme selection: `system` (default, `prefers-color-scheme`) · `light` · `dark`; stored per user (server profile later, `localStorage` now). Implement by switching token values on `[data-theme]`, not by per-component overrides.

## 6. Interactive states

| State | Rule |
|---|---|
| Hover | Primary → `--ees-color-primary-hover`; neutral buttons → `surface-subtle` |
| Active/pressed | One step darker than hover |
| Focus-visible | 2 px solid focus ring + 2 px offset; never removed |
| Disabled | `--ees-color-text-subtle` on `surface-subtle` (4.34:1; disabled controls are exempt from WCAG contrast minimums but should stay legible), `aria-disabled`/`disabled`, `cursor: not-allowed`; avoid blanket opacity |
| Selected rows | `--ees-color-primary-subtle` background + left 3 px primary bar |

## 7. Chart palette (categorical, ordered)

`#4F46E5` indigo · `#0891B2` cyan-600 · `#D97706` amber-600 · `#059669` emerald-600 · `#DB2777` pink-600 · `#7C3AED` violet-600 · `#475569` slate-600. Use direct labels where possible; for sequential data use indigo ramp `#EEF2FF → #312E81`. Validate final palette for color-vision deficiency during Phase 12 (not done in Phase 00). Existing charts use purple/pink (`ApexCharts` defaults overridden ad hoc).

## 8. Migration from existing variables

| Existing | Maps to |
|---|---|
| `--primaryColor` (#1e293b) | `--ees-color-text` (headings) / sidebar surface |
| `--secondaryColor` (#6366f1), `#4f46e5` | `--ees-color-primary` |
| `--paraColor`, `--optionalColor` | `--ees-color-text-muted` |
| `--successColor`, `--warningColor`, `--dangerColor`, `--redColor` | semantic tokens above |
| `#03b288` teal | retire (or `success` where meaning is success) |
