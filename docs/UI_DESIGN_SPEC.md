# UI Design Spec (AIM Design replica)

All values come from frames in `reference/frames/` (video 720×1600 px ≈ 360×800 dp, so **1 dp ≈ 2 video px**). Colours were sampled from decoded video pixels and rounded, so allow for compression error of about ±3.

## 1. Colour tokens

| Token | Hex | Used for |
|---|---|---|
| `background` | `#E0E2E4` | Page background (catalog, detail), status bar |
| `surface` | `#F6F5F8` | Cards, search field, spec tiles |
| `outlineVariant` | `#E6E3E6` | Search field outline, card hairline |
| `primary` | `#988880` | Filled buttons (Download / View in 3D), progress fill |
| `onPrimary` | `#FFFFFF` | |
| `chipSelected` | `#958A85` | Selected filter chip |
| `secondaryContainer` | `#C8BAB6` | Unselected chip, "Explore Details" pill, progress track |
| `onSecondaryContainer` | `#4A403C` | Text on the above |
| `iconContainer` | `#C9BDB8` | Spec tile icon circle |
| `textPrimary` | `#5F5552` | Titles ("AIM DESIGN", card titles, headings) |
| `textSecondary` | `#6E6866` | Body / description |
| `textTertiary` | `#8D8784` | Subtitle, "Style:" line, spec labels |
| `scrimBadge` | `#8C837D` @ 85 % | Category badge on photos |
| `scrimPill` | `#3A3431` @ 70 % | "Tap to View 3D" pill |
| Viewer `overlay` | `#2B2624` @ 70 % | Back / play buttons, mode pill |
| Viewer `dialog` | `#3B3532` @ 92 % | Add Pin dialog |
| Viewer `sheet` | `#8C7F78` @ 85 % | Pin info sheet |
| Viewer `editorAccent` | `#F0524F` | Editor switch track, editor pins |
| Viewer `pinView` | `#FFFFFF` / glyph `#5F5552` | View-mode pins |
| Viewer `background` | `#000000` | Render clear colour |

The app is light-only, as in the reference. The viewer is always dark-on-black.

## 2. Typography: Montserrat (bundled, SIL OFL)

| Style | Size / line | Weight | Usage |
|---|---|---|---|
| `logo` | 22 / 26 sp, +1.5 sp tracking | Bold 700 | "AIM DESIGN" |
| `logoSub` | 10 / 14 sp | SemiBold 600 | "Interior & Architectural Catalog" |
| `displayTitle` | 26 / 32 sp | SemiBold 600 | Detail title |
| `topBarTitle` | 20 / 26 sp | SemiBold 600 | Detail top bar |
| `sectionTitle` | 20 / 26 sp | SemiBold 600 | "Design Description", "Architectural Specifications" |
| `cardTitle` | 17 / 22 sp | Bold 700 | Card title |
| `body` | 14 / 20 sp | Regular 400 | Card description, paragraphs |
| `bodyLarge` | 16 / 23 sp | Regular 400 | Detail lead description |
| `label` | 13 / 16 sp | SemiBold 600 | Chips, buttons, "Style:" |
| `caption` | 11 / 14 sp | Medium 500 | Spec labels, badges, Local Coordinates |
| `specValue` | 15 / 20 sp | SemiBold 600 | Spec values |

## 3. Shape and elevation

- Card: 20 dp radius, elevation about 2 dp (soft ambient shadow, `#000` at 8 %).
- Spec tile and 3D-model card: 16–20 dp radius, elevation 1 dp.
- Search field: 16 dp radius, 1 dp outline, height 56 dp.
- Chips, buttons, badges, pills: fully rounded (50 %).
- Dialog: 28 dp radius. Info sheet: 20 dp radius.

## 4. Spacing

- Screen horizontal padding: 16 dp.
- Header: logo 32 dp, gap 12 dp. Header top padding 16 dp, bottom 20 dp.
- Search → chips: 16 dp. Chips height 36 dp, horizontal padding 16 dp, gap 8 dp.
- Chips → first card: 20 dp. Card gap: 16 dp.
- Card photo height: 200 dp. Card body padding: 16 dp. Title → description: 6 dp. Description → footer: 16 dp.
- Detail hero height: 220 dp. Section spacing: 24 dp. Spec tile height: about 64 dp, gap 10 dp, icon circle 40 dp.
- Viewer overlay inset: 16 dp from the safe area. Buttons are 44 dp circles. The mode pill is 44 dp tall.

## 5. Components (Compose)

| Component | Notes |
|---|---|
| `AimHeader` | Logo vector (isometric cube, drawn in-house) + title/subtitle |
| `SearchField` | `BasicTextField` with a custom decoration. Clear button appears when there is text |
| `CategoryChipRow` | `LazyRow` of `FilterPill(selected)`. Colour and text animate with `animateColorAsState` |
| `DesignCard` | Photo (Coil) + `CategoryBadge` + `View3DPill` + body + `ExplorePill` |
| `DetailTopBar` | Back + title, pinned. Hero collapses with `nestedScroll` / scroll offset |
| `ModelStatusCard` | States: `NotDownloaded`, `Queued`, `Downloading(pct)`, `Verifying`, `Ready`, `Failed(msg)` with Retry |
| `SpecTile` | Icon circle + label + value |
| `ViewerOverlay` | Back button, `ModeTogglePill`, `PlayPauseButton`, loading indicator, error panel |
| `PinMarker` | Compose overlay projected from the 3D position each frame. View style (white) / Editor style (red ×) |
| `AddPinDialog` | Custom dark dialog, `OutlinedTextField`, coordinates caption, Cancel / Add Pin |
| `PinInfoSheet` | Translucent panel: title, thumbnail, description, "Buy Furniture - $price" (only if a URL exists) |
| `EmptyState` / `ErrorState` | Icon + title + message + taupe action button |

## 6. States not shown in the reference (same visual language)

- **Catalog empty search**: "No designs match "<query>"" with a "Clear search" pill.
- **Catalog load error**: "Couldn't load catalog" with a "Retry" filled button.
- **Download failed**: the status card shows a red-tinted message (`#B3261E`), the reason (network / storage / integrity), and a **Retry** button. Partial bytes are kept for resume.
- **Insufficient storage**: the message states the required size.
- **Viewer load error**: a centered dark panel with "Couldn't open this model", plus "Re-download" and "Back".
- **Viewer loading**: a centered circular progress over black with the text "Preparing 3D scene…".

## 7. Motion

- Navigation: shared-axis X (slide + fade, 300 ms) between Catalog → Detail. Fade-through into the Viewer.
- Chip filter: `animateItem()` on list items.
- Hero collapse: translationY = -scroll × 0.5, alpha fade as the hero leaves.
- Progress: `animateFloatAsState` (250 ms).
- Viewer: auto-rotate at 20°/s yaw. Camera reset eases over 600 ms. Pins scale in (spring).
- Mode pill: switch thumb + icon cross-fade (pencil ↔ eye).
