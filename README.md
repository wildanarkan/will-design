# Will Design: 3D Property & Interior Explorer (Android)

Native Android app (Kotlin + Jetpack Compose + Google Filament) for browsing interior designs and exploring them as interactive 3D models. It recreates the flow and visual language of the reference recording (see `docs/REFERENCE_ANALYSIS.md`) with original branding and openly licensed (CC0) content.

**Catalog → Detail → Download (foreground service, resumable, SHA-256 verified, cached) → 3D Viewer**

In the viewer you can orbit, pan, pinch-zoom, double-tap to reset and auto-rotate. You can switch between View and Editor mode, and in Editor mode tap the model surface to place labelled 3D pins (stored per design). Tapping a hotspot opens its furniture info sheet.

| Catalog | Detail (downloading) | Viewer | Pin dialog |
|---|---|---|---|
| ![](docs/screenshots/02_catalog_loaded.png) | ![](docs/screenshots/13_detail_downloading.png) | ![](docs/screenshots/04_viewer_view_mode.png) | ![](docs/screenshots/09_add_pin_filled.png) |

## Requirements

- JDK 17+ (built with JDK 21), Android SDK with **platform 37** (`platforms;android-37.0`), build-tools 36+
- Node.js 18+ (content server and publishing scripts)
- Blender 5.x (only to rebuild the demo content)
- A device or emulator running Android 8.0+ (API 26) with OpenGL ES 3.0. Tested on a Redmi 9C (Android 10, 32-bit, PowerVR GE8320).

## Run it

```bash
node tools/server/server.mjs
```

```bash
adb reverse tcp:8787 tcp:8787
```

```bash
./gradlew :app:installDebug
```

The app ships with the catalog bundled (it works offline for browsing). By default the catalog and 3D models come from the public content repo [wildanarkan/will-design-content](https://github.com/wildanarkan/will-design-content/releases) (GitHub Releases, HTTPS, Range-capable), so downloads work over any network. To use the local dev server instead, build with `-PcontentBaseUrl=http://127.0.0.1:8787/`, run `node tools/server/server.mjs` and `adb reverse tcp:8787 tcp:8787`.

`node tools/server/server.mjs --throttle-kbps 300` simulates a slow connection, so progress and resume are easy to watch.

### Release APK

```bash
./gradlew :app:assembleRelease
```

The output is `app/build/outputs/apk/release/app-release.apk`. It is R8-minified and signed with the debug key so it can be installed for testing; configure a real signing config before distributing it.

### Tests

```bash
./gradlew :core:domain:test :asset:testDebugUnitTest :render:testDebugUnitTest
```

There are 19 unit tests:
- catalog filtering;
- the downloader (full download, Range resume, server ignoring Range, corrupt payload, 5xx retry, size mismatch);
- orbit camera maths (zoom clamps, pitch limits, pan, reset, auto-rotate);
- CPU ray picking on a synthetic GLB.

Device test results are in [`docs/TEST_REPORT.md`](docs/TEST_REPORT.md).

## Configuration

| What | Where |
|---|---|
| Content server URL (Gradle property `contentBaseUrl`), cache size limit (default 1 GB) | `core/config/build.gradle.kts` |
| Cleartext HTTP allowed only for `127.0.0.1` / `localhost` | `app/src/main/res/xml/network_security_config.xml` |
| Library versions | `gradle/libs.versions.toml` (Filament pinned to **1.71.6**; see the architecture doc §6) |
| Build workarounds (KSP / Gradle) | `gradle.properties`, plus the `verifyHiltViewModels*` guard in `app/build.gradle.kts` |

**Publishing new content:** run `node content/publish.mjs --model-base https://github.com/wildanarkan/will-design-content/releases/download/<tag>/`, then upload `content/release/*` as release `<tag>` with `gh release create`. Apps pick up the new catalog from `releases/latest` without an update, and model versions bump automatically when a GLB changes. Any other HTTPS host with Range and ETag support works the same way.

## Content pipeline (CC0)

```bash
"C:/Program Files/Blender Foundation/Blender 5.2/blender.exe" -b --factory-startup --python content/blender/build_scenes.py -- content/build
```

```bash
node content/publish.mjs
```

- `build_scenes.py` downloads Poly Haven CC0 models, textures and HDRIs. It assembles three rooms, renders the hero photos and exports the GLBs, plus furniture hotspot positions.
- `publish.mjs` hashes each GLB (SHA-256 + size) and bumps the model version when the content changed. It writes `catalog.json` to both the app assets and the server, and copies the photos and thumbnails into the app.
- `node content/inspect_glb.mjs <file.glb>` prints triangle count, texture formats and the estimated GPU memory.

| Design | GLB | Triangles | Textures (GPU est.) |
|---|---|---|---|
| Industrial Loft Living Room | 17.2 MB | 141 K | 36 JPEG (~160 MB) |
| Modern Bed Room | 18.0 MB | 197 K | 30 JPEG (~140 MB) |
| Focus Studio Workspace | **104.2 MB** | 463 K | 66 PNG (~450 MB) |

Credits are in [`ATTRIBUTION.md`](ATTRIBUTION.md).

## Project layout

```
app/                Application, MainActivity, navigation, manifest
core/model          Domain models (pure Kotlin)
core/domain         Repository interfaces + use cases (pure Kotlin)
core/designsystem   Theme, colours, Montserrat, shared components
core/config         Build-time configuration
core/network        OkHttp
core/database       Room (cached models index, pins)
core/data           Catalog + pin repositories
asset/              Download worker, file store, integrity, eviction, notifications
render/             Filament renderer, orbit camera, GLB picker, SceneRenderer interface
feature/catalog     Catalog screen
feature/detail      Detail screen
feature/viewer      3D viewer screen
content/            Blender scene builder, publishing and inspection scripts
tools/              Dev content server, adb helpers (tap.sh, shot.sh)
docs/               Reference analysis, UI spec, architecture, test report, screenshots
```
