# Design System – Anandham Night Food Monitor

## 1. Visual Direction
Designed for hostel students coordinating daily night-meal preparation and cleaning duties:
- **Warm & Grounded:** Parchment canvas (`#FAF8F5`), crisp white work surfaces (`#FFFFFF`), and warm stone borders (`#E5E0D8`).
- **Clear Semantic Roles:**
  - **Deep Forest (`#1E4D3B`):** Primary brand actions, active navigation, trust, organization.
  - **Warm Amber (`#B45309`):** Cooking schedules and evening meal highlights.
  - **Clean Teal (`#0F766E`):** Kitchen cleaning and hygiene responsibilities.
- **Restrained & Functional:** Crisp `1px` borders, subtle `1–2px` shadows, modest corner radii (`6px` controls, `10px` cards), zero decorative gradients or glassmorphism.

## 2. Color Tokens (`tokens.css`)
| Token | Value | Usage |
| :--- | :--- | :--- |
| `--color-bg-canvas` | `#FAF8F5` | Application page background |
| `--color-bg-subtle` | `#F3EFE9` | Sidebar surface, table headers, secondary fills |
| `--color-surface` | `#FFFFFF` | Cards, panels, inputs, modals |
| `--color-primary` | `#1E4D3B` | Primary CTA buttons, active navigation state |
| `--color-primary-hover` | `#163A2C` | Hover state for primary actions |
| `--color-primary-soft` | `#E9F2EE` | Active nav pill / subtle highlight |
| `--color-secondary` | `#B45309` | Cooking badges & accents |
| `--color-accent-teal` | `#0F766E` | Cleaning badges & accents |
| `--color-text-primary` | `#1C1917` | Headings, table text, primary labels |
| `--color-text-secondary` | `#57534E` | Secondary descriptions, nav labels |
| `--color-text-muted` | `#78716C` | Timestamps, placeholders, captions |
| `--color-border` | `#E5E0D8` | Card, table, and divider hairlines |

## 3. Typography
- **Font Family:** `'Plus Jakarta Sans', -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif`
- **Monospace (IDs & tabular figures):** `ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace`
- **Scale:** `12px` (captions/badges), `14px` (controls/table cells), `15px` (body), `18px` (card titles), `22px` (section headers), `26px` (page titles).

## 4. Layout & Navigation
- **Desktop (`>= 960px`):** Fixed `248px` left sidebar + scrollable main workspace (`max-width: 1200px`, `24px–32px` padding).
- **Tablet & Mobile (`< 960px`):** Sticky top header with slide-over drawer navigation and full-width responsive stacked cards / scrollable data tables.
