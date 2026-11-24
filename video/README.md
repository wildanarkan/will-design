# Will Design — promo video (9:16)

A 30-second vertical motion-graphics promo for Will Design, built with [Remotion](https://www.remotion.dev) (React + TypeScript).
The 3D showcase renders the **real GLB models** from the content release with three.js (`@remotion/three`, React Three Fiber, drei).

| | |
|---|---|
| Composition | `WillDesignPromo` |
| Format | 1080 × 1920 (9:16), 30 fps, 900 frames (30 s), H.264 MP4 + AAC stereo audio (original, synthesised) |
| Output | [`out/will-design-promo-9x16.mp4`](out/will-design-promo-9x16.mp4), [`out/thumbnail.png`](out/thumbnail.png) |

## Storyboard

| Time | Scene | File |
|---|---|---|
| 0–3 s | Hook: isometric cube mark draws in, masked “WILL DESIGN” wordmark, tagline *Explore interiors in 3D* | `src/scenes/Hook.tsx` |
| 3–8 s | Problem → solution: kinetic *See the room before it’s built.*, docks to the top as the app (catalog) rises in | `src/scenes/Problem.tsx` |
| 8–18 s | 3D showcase: Industrial Loft Living Room, Modern Bed Room, Focus Studio Workspace — GLBs orbiting, title/style/specs from `catalog.json` | `src/scenes/Showcase.tsx` |
| 18–25 s | Features: real screenshots in a floating phone that turns to landscape for the viewer; *Resumable downloads*, *Orbit · Pan · Zoom*, *Pin furniture notes*, *Works offline*; furniture cut-outs float in parallax | `src/scenes/Features.tsx` |
| 25–30 s | Outro: logo lock-up, tagline, *Android · CC0 3D content*, fade out | `src/scenes/Outro.tsx` |

Everything is driven by `useCurrentFrame()` (springs, `interpolate`, deterministic grain seed); there are no CSS animations or timers.
Key text stays at least 150 px from the top and bottom edges for the TikTok / Reels / Shorts UI.

## Data and assets

Nothing is invented: titles, styles and specs come from the app catalog
(`core/data/src/main/assets/catalog.json`, imported directly by `src/catalog.ts`), and the brand palette and font
come from `core/designsystem` (`Color.kt`, `montserrat.ttf`).

`npm run fetch-assets` fills `public/` (git-ignored):

- copies the font, HDRI (`render/src/main/assets/env/environment.hdr`), hero images, furniture thumbnails and the
  screenshots from `docs/screenshots/` out of this repo;
- downloads the three GLBs from the URLs in `catalog.json`
  (GitHub Releases, `wildanarkan/will-design-content`, tag `content-v1`, ~146 MB in total) and verifies each SHA-256.
  Pass ids to fetch only some: `npm run fetch-assets -- modern-bed-room`.

## Sound

`scripts/make-audio.mjs` (run by `npm run fetch-assets`, or on its own with `node scripts/make-audio.mjs`) writes
`public/audio/`:

- `music.wav`: 30 s original track in D major at 100 BPM. Warm detuned pad (Dmaj9 → Bm9 → Gmaj9 → A6/9 → Dmaj9 → Gmaj9 → D),
  sidechained sub bass, soft kick, shaker and snaps, and a pluck arpeggio with ping-pong delay. Its sections follow the
  scenes: pad swell for the hook, a light pulse for the problem scene, the full groove for the 3D showcase and
  features, then a bell motif and fade for the outro.
- SFX: `whoosh`, `swish`, `pop`, `tick`, `chime`, `riser` and `boom`. Each is cued on the frame where its visual lands,
  in `src/Soundtrack.tsx`: scene cuts, headline lines, spec cards, phone rotation and the logo.

## Preview

```bash
cd video
npm install
npm run fetch-assets
npx remotion studio
```

## Render

```bash
npx remotion render WillDesignPromo out/will-design-promo-9x16.mp4 --codec=h264 --crf=18
npx remotion still WillDesignPromo out/thumbnail.png --frame=60
```

The 3D scenes need WebGL. `remotion.config.ts` selects `--gl=angle`, which works on GPU machines and also fell back
to software rendering in the headless cloud container this video was rendered in. If you get a blank or black canvas, add `--gl=swangle`.
If Remotion cannot download its headless Chrome (offline / proxy), point it at a local one with
`--browser-executable=/path/to/chrome-headless-shell`.

Review stills of every scene: `scripts/stills.sh` (writes `out/stills/`, override the list with `FRAMES="30 150 …"`).

## Attribution

See [`../ATTRIBUTION.md`](../ATTRIBUTION.md).

- **3D models, textures, furniture thumbnails and HDRI:** assembled from [Poly Haven](https://polyhaven.com) assets,
  **CC0 1.0** (public domain). Scenes built by `content/blender/build_scenes.py`. Environment lighting:
  [Lythwood Room](https://polyhaven.com/a/lythwood_room) HDRI (CC0).
- **Font:** [Montserrat](https://github.com/JulietaUla/Montserrat), SIL Open Font License 1.1
  (`core/designsystem/OFL-Montserrat.txt`).
- **Logo mark, layout and motion:** original, part of this repository.
- **Audio:** original. The music and every sound effect are synthesised from code by `scripts/make-audio.mjs`
  (oscillators, filtered seeded noise, a simple reverb): no samples, loops or downloaded audio, so there is
  nothing third-party to license. The output is deterministic.
