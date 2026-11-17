# Reference Analysis

**Source:** LinkedIn post by Adi Ilham Maulana (#interiordesign #androiddev), short link `https://lnkd.in/p/eZHV64zp`.
The post contains a single 1:40 screen recording (720×1600, portrait Android phone, Android 14/15-style system UI) of a proof-of-concept app named **AIM DESIGN**.

Frames were captured from the video (signed-in browser, 2026-11-14) and stored in [`reference/frames/`](../reference/frames). File names carry the timestamp (`_tNN` = seconds).
They are only for internal design reference. **No assets from the reference (photos, 3D models, icons) are reused in the app.**

Post text (summary): a POC Android platform for property & interior design exploration, with interactive 3D rendering and an asset-caching system tuned for GLB files of about 100 MB. "What's next": stream rendering from a cloud server so heavier production models can be shown without hurting phone performance.

---

## 1. Screen inventory

| # | Screen | Frames | Orientation |
|---|--------|--------|-------------|
| S1 | Catalog (home) | 01, 02, 03 | Portrait |
| S2 | Design detail: not downloaded | 04, 05 | Portrait |
| S3 | Design detail: downloading | 06, 07 | Portrait |
| S4 | System notification: download progress / complete | 08, 09 | – |
| S5 | Design detail: cached (ready) | 10 | Portrait |
| S6 | 3D viewer: loading | 11 | Landscape |
| S7 | 3D viewer: View mode | 12, 13, 18, 20 | Landscape |
| S8 | 3D viewer: Editor mode + pins | 15, 16 | Landscape |
| S9 | "Add 3D Furniture Pin" dialog | 14, 17 | Landscape |
| S10 | Pin info sheet (furniture detail) | 19 | Landscape |

No bottom navigation, drawer or tab bar exists. The app is a single linear stack: **Catalog → Detail → Viewer**.

## 2. Screen-by-screen

### S1. Catalog (t=0–5 s)
- **Header**: an isometric cube logo (outlined box, grey/brown) on the left. Next to it is the title **"AIM DESIGN"** (bold, letter-spaced, ~22 sp, dark taupe) and below it the subtitle "Interior & Architectural Catalog" (~10 sp, semi-bold, muted grey). There is no app bar background. The header sits directly on the page background.
- **Search field**: full width, ~56 dp tall, fully rounded (~16 dp radius), near-white fill, 1 dp light outline. It has a leading magnifier icon and the placeholder "Search design title…".
- **Category chips**: horizontally scrollable, pill-shaped. The options are `All`, `Living Room`, `Bed Room`, `Workspace`. The selected chip has a darker taupe fill with white bold text. Unselected chips have a light taupe fill with dark text. Tapping a chip filters the list immediately (frames 02, 03).
- **Design card** (one per design, vertical list, ~16 dp side margins, ~16 dp gap):
  - Rounded card (~20 dp radius), near-white surface, soft shadow.
  - Top: a ~200 dp tall photo (cropped, top corners rounded).
    - Top-left overlay: a category badge (semi-transparent dark taupe pill with white text, e.g. "Living Room").
    - Bottom-right overlay: a pill with "⛶ Tap to View 3D" (translucent dark pill, 3D/AR viewfinder icon, white text).
  - Body: title (bold, ~17 sp), a two-line description (regular, ~14 sp, grey), then a row with "Style: Industrial Loft" (small, medium weight, grey) on the left and an **"Explore Details →"** tonal pill button on the right.
- Catalog contents seen: *Industrial Loft Living Room* (Living Room), *Modern Bed Room* (Bed Room), *Vintage Living Room* (Workspace). Filtering to a category leaves a single card.
- Interactions: tapping the card / "Explore Details" opens the Detail screen. "Tap to View 3D" is presumably a shortcut to the viewer (or to the detail screen when the model is not cached; this is not shown in the video).

### S2. Detail: not downloaded (t=6–10 s)
- **Top bar**: back arrow plus the design title (~20 sp, semi-bold) on the page background. It stays pinned while scrolling.
- **Hero image**: full-bleed, ~190 dp tall, with the category badge bottom-left. As the user scrolls, it collapses into a thin strip under the top bar (frames 06, 07, 10). This is a parallax/collapsing header.
- **Title block**: large title (~26 sp, semi-bold) and a short description (~16 sp).
- **"3D Interactive Model" card** (white rounded card, ~20 dp radius):
  - Label "3D Interactive Model" (semi-bold).
  - Status text: "3D model file needs to be downloaded before viewing."
  - Full-width filled button, taupe (#988880), white text, **cloud-download icon + "Download 3D Model"**.
- **"Design Description"** section heading (~20 sp, semi-bold) and a paragraph.
- **"Architectural Specifications"** heading and a vertical list of spec tiles. Each tile is a white rounded card (~16 dp) holding:
  - a ~40 dp circular light-taupe icon container with a dark icon,
  - a small grey label (`Dimensions`, `Design Style`, `Primary Materials`, `Lighting Setup`),
  - a value in medium/semi-bold dark text (`6.0m x 4.8m x 2.8m`, `Minimalist Modern`, `Anodized Aluminum, Walnut, Matte Acrylic`, `Direct Task Lighting & RGB LED Accent Strips`).
  - Icons: set-square/ruler, paint palette / swatch, diagonal hatching (material), light bulb.

### S3. Detail: downloading (t=11–16 s)
- The button is replaced inline by the status text **"Downloading 3D model in Foreground Service (NN%)…"** and a linear progress bar. The bar is rounded, has a taupe fill and a lighter taupe track, and shows a gap/stop indicator in Material 3 style.
- The download continues when the user leaves the app (S4).

### S4. Notifications (t=17–23 s)
- Ongoing notification: app name "AIM Design", title **"Downloading Vintage Living Room"**, text "Downloading 3D model… 34%", determinate progress bar.
- On completion: **"Download Complete! 🚀"** with "Vintage Living Room is ready. Tap to view 3D model." Tapping it deep-links back to the design.

### S5. Detail: cached (t=24–26 s)
- Status text: **"3D model is downloaded and cached locally on device."**
- Button: **⛶ "View in 3D"** (same taupe filled style, viewfinder/AR icon).

### S6. Viewer: loading (t=27 s)
- The activity switches to **landscape** with a black background while the GLB is parsed. Overlay controls are already visible. No spinner is visible, so the loading is short for this model.

### S7. Viewer: View mode (t=28–40 s, 78–100 s)
- Full-screen Filament-style render of the interior with PBR materials, lights and shadows. The background is black outside the model.
- **Top-left**: circular translucent dark back button (←).
- **Top-right**:
  - A translucent dark pill containing an eye icon, the label **"View Mode"** and a switch (off).
  - A circular translucent **play ▶** button. When pressed it turns into **pause ⏸** and the camera auto-orbits around the model (frames 18 → 20, t=90–100).
- Gestures: one-finger drag orbits (yaw + pitch, including a near top-down view in frame 13). Pinch zooms. Two-finger drag pans (implied by framing changes).
- Pins (after they are added) render as **white circular location markers** anchored to 3D positions. They follow the model as the camera moves.
- **Tapping a pin** opens the S10 info sheet.

### S8. Viewer: Editor mode (t=41–76 s)
- Switch on → the pill shows a **pencil icon + "Editor Mode"** with a red/coral switch.
- **Tapping on the model surface** opens the S9 dialog for the hit point.
- Existing pins are shown as **red circular markers with ×**. Tapping one deletes it (inferred from the × affordance).

### S9. "Add 3D Furniture Pin" dialog
- Dark translucent rounded dialog (~28 dp radius), centered over the scene.
- Title **"Add 3D Furniture Pin"**, helper text "Enter a label for this pin location:".
- Outlined text field, label "Pin Title", placeholder "e.g. Cushion, Leg, Armrest".
- Small grey text **"Local Coordinates: (x, y, z)"** showing the hit point in model-local space with 3 decimals, e.g. `(-0.607, 2.984, -0.457)`.
- Actions: `Cancel` (text button) and `Add Pin` (tonal button, disabled while the field is empty).
- Examples entered in the video: "Cabinet", "Desk".

### S10. Pin info sheet (t=86–89 s)
- A translucent warm-taupe rounded panel near the bottom of the landscape screen, with a × close button top-right.
- Title (pin label, e.g. **"Cabinet"**).
- Row: a square thumbnail placeholder (image icon) and a 3-line description (lorem ipsum in the POC).
- Full-width button: 🛒 **"Buy Furniture - $499"** in a light translucent style.

## 3. Visual language

- **Palette**: a warm neutral "greige/taupe" scheme on a cool light-grey background. Sampled values are in the UI spec. There are no saturated accents except the red editor-mode switch and pins.
- **Typography**: a geometric sans (Montserrat-like) is used throughout. Headings are semi-bold or bold, body text is regular, and the logo is wide-tracked bold. We will use **Montserrat (OFL)** bundled with the app.
- **Shape**: large radii everywhere (cards 20 dp, tiles 16 dp, buttons/chips fully rounded).
- **Elevation**: subtle, soft single-layer shadows on cards. The flat page background has none.
- **Icons**: Material Symbols Rounded style (search, arrow_back, cloud_download, view_in_ar, square_foot, palette, texture, lightbulb, visibility, edit, play_arrow, pause, location_on, close, shopping_cart, image).
- **Motion**: chip filtering animates the list. Detail uses a collapsing hero image. The progress bar fills smoothly. The viewer rotates to landscape on entry.

## 4. Inferred user flow

```
Catalog ──tap card / Explore Details──▶ Detail
   │ search / filter chips                 │ Download 3D Model ─▶ foreground download (+ notification)
   │                                       │       └─ complete ─▶ "View in 3D"
   └─tap "Tap to View 3D"─▶ (cached? Viewer : Detail)
Detail ──View in 3D──▶ Viewer (landscape)
Viewer: orbit/pan/zoom · play=auto-rotate · View/Editor toggle
        Editor: tap surface ─▶ Add Pin dialog ─▶ pin saved (red ×) · tap red pin ─▶ delete
        View:   tap white pin ─▶ info sheet (Buy Furniture)
Notification "Download Complete" ─tap─▶ Detail of that design
```

## 5. Gaps / interpretation decisions

| Unknown in the video | Decision | Reason |
|---|---|---|
| Empty-state / error-state UI | Use the same visual language: centered icon + message + taupe button | The video never shows a failure |
| What "Tap to View 3D" does when the model is not cached | Open Detail and scroll to the 3D card | Avoids a dead path |
| "Buy Furniture" destination | Open the furniture's product URL from catalog data, if present. Otherwise hide the button | Rule: no decorative buttons |
| Pin persistence | Stored locally per design (Room) | Pins survived mode changes in the video |
| Where the catalog comes from | A JSON manifest (bundled + optional remote URL) | The POC clearly has a small fixed catalog |
| Photos & 3D models | Openly licensed substitutes (see TECHNICAL_ARCHITECTURE §8) | Reference assets cannot be reused |
