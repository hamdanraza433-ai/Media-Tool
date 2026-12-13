# Brand guidelines

MediaFlow is a **download-first creative studio**. The visual language should feel like a precision instrument: deep midnight surfaces, cool indigo-to-cyan energy, crisp white geometry, and a lot of quiet space. Avoid rainbow gradients, drop-shadow-heavy cards, and stock-photo collage.

## Logo

| Asset | Use |
|---|---|
| `logo.svg` | Master tile logo. Scales to any size. |
| `logo-1024.png` | High-resolution raster master for store listings and print. |
| `logo-512.png` | Repository, README and social avatars. |
| `logo-mark.svg` | Transparent orbital mark for dark backgrounds. |
| `../icons/app-icon-192.png` | Actual Android launcher icon export. |
| `../icons/app-icon-512.png` | Marketing icon export. |

**Construction.** A white download arrow sits inside three orbital arcs that sweep from cyan (`#22D3EE`) through indigo (`#6366F1`) to violet (`#A855F7`). The tile is a midnight rounded square with a 1.5 px inner highlight.

**Clear space.** Keep at least 25% of the mark's width free on every side. Never place text inside that space.

**Minimum size.** 32 px for the mark, 96 px for the full tile. Below 32 px, use the arrow only.

**Don't:** recolor the arrow, rotate the tile, stretch it non-uniformly, add outer glows beyond the supplied SVG, place the transparent mark on a light background, or crop the orbital arcs.

## Colour

### Brand accents

| Token | Hex | Usage |
|---|---|---|
| Flow Indigo | `#6366F1` | Primary actions, selected states |
| Flow Indigo Light | `#818CF8` | Secondary accents, charts |
| Flow Indigo Dark | `#4338CA` | Pressed states, depth |
| Flow Cyan | `#06B6D4` | Highlights, links, download energy |
| Flow Emerald | `#10B981` | Success, completed downloads |
| Flow Rose | `#F43F5E` | Errors, destructive actions |
| Flow Amber | `#F59E0B` | Warnings, processing |

### Surfaces

| Token | Hex | Usage |
|---|---|---|
| Midnight | `#090D16` | App and banner background |
| Surface | `#121826` | Cards, sheets |
| Surface Elevated | `#1A2234` | Raised controls |
| Surface Highlight | `#242E44` | Hover and selection fill |
| Border | `#26334A` | Card outlines |
| Border Subtle | `#1C2638` | Dividers |
| Text Primary | `#F8FAFC` | Headlines |
| Text Secondary | `#E2E8F0` | Body |
| Text Muted | `#94A3B8` | Captions |

### Light surfaces

| Token | Hex |
|---|---|
| Background | `#F8FAFC` |
| Surface | `#FFFFFF` |
| Border | `#E2E8F0` |

Gradients should move diagonally from cyan to indigo to violet. Never place body text directly on a saturated gradient.

## Typography

The app uses the platform UI font (Roboto / system sans). Marketing artwork uses **Segoe UI Variable Display** with fallbacks to Segoe UI, Arial, and system sans.

| Role | Size | Weight | Tracking |
|---|---|---|---|
| Hero | 66–78 px | 700 | −2 px |
| Section title | 24–33 px | 700 | −0.8 px |
| Body | 14.5–19 px | 400 | 0 |
| Eyebrow | 11–14 px | 600–700 | +4 to +7 px |
| Chip | 10.5–12 px | 700 | +1.4 to +1.6 px |

Uppercase is reserved for eyebrows, chips, and badges. Never letterspace body copy.

## Artwork

| Asset | Dimensions | Purpose |
|---|---|---|
| `../banners/readme-header.svg` / `.png` | 1600 × 440 | README hero |
| `../banners/social-preview.svg` / `.png` | 1280 × 640 | GitHub social preview |
| `../banners/feature-graphic.svg` / `.png` | 1600 × 900 | Releases, store listing, docs hero |

The SVG files are the source of truth. Raster exports are rendered at 1× with a transparent page background where appropriate. Keep the SVG and PNG in sync when editing.

## Repository presentation

- Set the GitHub social preview to `assets/banners/social-preview.png`.
- Use `assets/banners/readme-header.png` as the first image in `README.md`.
- Use the feature graphic on release pages and in `docs/`.
- Screenshots must be captured from a real device or emulator. Never present a mockup as a screenshot. See [`../../screenshots/README.md`](../../screenshots/README.md).
