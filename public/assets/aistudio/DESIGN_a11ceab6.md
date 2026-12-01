---
name: Obsidian Content Dark
colors:
  surface: '#141313'
  surface-dim: '#141313'
  surface-bright: '#3b3939'
  surface-container-lowest: '#0f0e0e'
  surface-container-low: '#1d1b1b'
  surface-container: '#211f1f'
  surface-container-high: '#2b2a2a'
  surface-container-highest: '#363434'
  on-surface: '#e6e1e1'
  on-surface-variant: '#c9c6be'
  inverse-surface: '#e6e1e1'
  inverse-on-surface: '#323030'
  outline: '#939189'
  outline-variant: '#484740'
  surface-tint: '#c9c6c2'
  primary: '#c9c6c2'
  on-primary: '#31302e'
  primary-container: '#93908d'
  on-primary-container: '#2a2a27'
  inverse-primary: '#605e5b'
  secondary: '#c9c6c3'
  on-secondary: '#31302f'
  secondary-container: '#4a4947'
  on-secondary-container: '#bbb8b5'
  tertiary: '#c8c6c4'
  on-tertiary: '#31302f'
  tertiary-container: '#92908f'
  on-tertiary-container: '#2a2a29'
  error: '#ffb4ab'
  on-error: '#690005'
  error-container: '#93000a'
  on-error-container: '#ffdad6'
  primary-fixed: '#e6e2de'
  primary-fixed-dim: '#c9c6c2'
  on-primary-fixed: '#1c1c19'
  on-primary-fixed-variant: '#484744'
  secondary-fixed: '#e5e2df'
  secondary-fixed-dim: '#c9c6c3'
  on-secondary-fixed: '#1c1b1a'
  on-secondary-fixed-variant: '#484645'
  tertiary-fixed: '#e5e2e0'
  tertiary-fixed-dim: '#c8c6c4'
  on-tertiary-fixed: '#1c1c1b'
  on-tertiary-fixed-variant: '#474745'
  background: '#141313'
  on-background: '#e6e1e1'
  surface-variant: '#363434'
typography:
  display-lg:
    fontFamily: Plus Jakarta Sans
    fontSize: 40px
    fontWeight: '600'
    lineHeight: 48px
    letterSpacing: -0.02em
  display-lg-mobile:
    fontFamily: Plus Jakarta Sans
    fontSize: 32px
    fontWeight: '600'
    lineHeight: 40px
    letterSpacing: -0.02em
  headline-lg:
    fontFamily: Plus Jakarta Sans
    fontSize: 28px
    fontWeight: '600'
    lineHeight: 36px
    letterSpacing: -0.01em
  headline-lg-mobile:
    fontFamily: Plus Jakarta Sans
    fontSize: 24px
    fontWeight: '600'
    lineHeight: 32px
    letterSpacing: -0.01em
  headline-md:
    fontFamily: Plus Jakarta Sans
    fontSize: 20px
    fontWeight: '600'
    lineHeight: 28px
    letterSpacing: -0.01em
  title-lg:
    fontFamily: Plus Jakarta Sans
    fontSize: 18px
    fontWeight: '600'
    lineHeight: 24px
  title-md:
    fontFamily: Inter
    fontSize: 16px
    fontWeight: '600'
    lineHeight: 24px
  body-lg:
    fontFamily: Inter
    fontSize: 16px
    fontWeight: '400'
    lineHeight: 24px
  body-md:
    fontFamily: Inter
    fontSize: 14px
    fontWeight: '400'
    lineHeight: 20px
  body-sm:
    fontFamily: Inter
    fontSize: 12px
    fontWeight: '400'
    lineHeight: 16px
  label-lg:
    fontFamily: Inter
    fontSize: 14px
    fontWeight: '500'
    lineHeight: 20px
    letterSpacing: 0.01em
  label-md:
    fontFamily: Inter
    fontSize: 12px
    fontWeight: '500'
    lineHeight: 16px
    letterSpacing: 0.02em
  label-sm:
    fontFamily: Inter
    fontSize: 10px
    fontWeight: '600'
    lineHeight: 14px
    letterSpacing: 0.04em
rounded:
  sm: 0.5rem
  DEFAULT: 1rem
  md: 1.5rem
  lg: 2rem
  xl: 3rem
  full: 9999px
spacing:
  gutter: 1rem
  gutter-mobile: 0.75rem
  margin: 1.25rem
  margin-mobile: 1rem
  space-xs: 0.25rem
  space-sm: 0.5rem
  space-md: 1rem
  space-lg: 1.5rem
  space-xl: 2rem
---

## Brand & Style

This design system delivers an editorial, content-focused dark mode experience. Built upon deep neutral stone surfaces and subtle monochromatic tones, the aesthetic exudes calm minimalism, editorial focus, and readability.

### Personality & Emotional Tenor
- **Calm & Measured:** High-precision typography, zero visual clutter, and balanced typographic hierarchy.
- **Editorial Focus:** Evokes the feel of a refined digital publication or long-form reading environment.
- **Immersive Dark:** Interfaces prioritize deep, content-first dark values to reduce eye strain and emphasize content.

### Design Movement: Editorial Content Dark
The visual framework merges precise minimalist layouts with ambient dark-mode neutrality:
- Deep neutral stone pitch layers (`#1C1B19`, `#12141C`) ground the experience to maximize reading comfort.
- Muted monochromatic accents (`#797774`, `#797775`) guide user focus without artificial distraction.
- Subtle hairline containment preserves an uncluttered canvas tailored for reading and content consumption.

## Colors

The palette is tuned specifically for deep dark mode content-focused displays. High surface contrast is maintained without harsh pure whites, while warm stone neutrals communicate editorial calm.

### Role Allocations
- **Primary (`#797774`):** Muted stone. Dedicated to key selection accents, primary action buttons, and active indicators.
- **Secondary (`#797775`):** Slate stone. Deployed for subtle gradients, secondary badges, and focused state borders.
- **Tertiary (`#1B1B1A`):** Deep charcoal. Applied to high-emphasis contrast containers and background panels.
- **Neutral Surface Palette:**
  - Base Background (`#1C1B19`): Deep neutral base layer.
  - Surface Mid (`#12141C`): Sheet containers and navigation bar backgrounds.
  - Surface Elevated (`#282A32`): Interactive cards, modular widgets, and bottom drawer menus.
  - Neutral Wireline: Border highlights tinted with neutral tones (`rgba(121, 119, 116, 0.12)` to `rgba(121, 119, 116, 0.2)`).
- **Text & Content Contrast:**
  - Primary Text: `#F8FAFC` (Off-white crisp tone for reading clarity).
  - Secondary Text: `#94A3B8` (Muted cool slate grey for contextual timestamps and metadata).
  - Accent Text: `#797774` (Stone for keywords and key metrics).

## Typography

The type system blends the contemporary, geometric warmth of `Plus Jakarta Sans` for titles with the structural legibility of `Inter` for body parameters and data-dense lists.

### Typography Hierarchy & Rules
- **Headers & Identity:** Display and headline levels feature tighter tracking (`-0.01em` to `-0.02em`) to ground statements and section banners.
- **Content Body:** Assistant and editorial responses use `body-lg` (`16px/24px`) in `#F8FAFC` to guarantee quick scanning and readability.
- **Labels & Micro-UI:** Navigational labels and chip tags use `label-md` and `label-sm` with wider tracking (`0.02em` - `0.04em`) to ensure legibility.

## Layout & Spacing

Engineered specifically for fluid viewports, this layout employs an adaptive fluid single-column structure on standard handhelds, scaling into balanced multi-column arrangements.

### Spatial Rhythm
- **Base Metric:** 4px baseline grid with standard steps: `space-xs` (4px), `space-sm` (8px), `space-md` (16px), `space-lg` (24px), and `space-xl` (32px).
- **Edge Margins:** Canvas margins are locked at `1rem` (16px) on mobile viewports and expand to `1.25rem` (20px) on large screens.
- **Content Flow:** Content feeds prioritize vertical flow with explicit modular spacing (`space-md`) between distinct card entities, preventing visual crowding.

## Elevation & Depth

Visual hierarchy relies on tonal layering, subtle hairline borders, and neutral ambient tones rather than heavy drop shadows.

### Depth Layers
- **Level 0 (Canvas Base):** Flat `#1C1B19`.
- **Level 1 (Dock & Sheet Layer):** `#12141C` with a 1px top border of `rgba(121, 119, 116, 0.08)`.
- **Level 2 (Interactive Cards):** `#282A32` with 1px perimeter stroke of `rgba(121, 119, 116, 0.15)`.

## Shapes

The design system embraces a pill-shaped geometry to promote an ergonomic, pocket-friendly feel.

### Geometry Specifications
- **Pill Geometry (Full Capsule):** Chip selectors, prompts, filter tags, and primary CTAs leverage pure capsule radii (`9999px` / `3rem`).
- **Cards & Sheets (`rounded-xl` / 32px):** Structured curvature matching modern material surfaces.
- **Nested Inner Controls (`rounded-lg` / 2rem):** Nested containers maintain proportional corner concentricity.

## Components

### Bottom Navigation Bar
- **Structure:** Anchored bottom bar housing primary destinations.
- **Styling:** Grounded in `#12141C` with top hairline highlight `rgba(121, 119, 116, 0.12)` and backdrop blur.
- **Icons & Active States:** Inactive destinations use `#94A3B8` outline iconography. Active destination renders with filled `#797774` icon.

### Refined Card Lists & Modular Tiles
- **Container:** Dark cards (`#282A32`) with crisp perimeter rim `1px solid rgba(121, 119, 116, 0.14)`.
- **Typography:** Header row uses `title-md` (`#F8FAFC`), supporting text uses `body-md` (`#94A3B8`).

### Pill Chips & Filter Badges
- **Resting:** Capsule container with `#12141C` fill and `1px solid rgba(121, 119, 116, 0.18)` border; text rendered in `label-md` (`#94A3B8`).
- **Selected:** Filled with solid stone `#797774`, text inverted to `#1C1B19` with font weight `600`.