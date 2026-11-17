# Test Report

**Device:** Xiaomi Redmi 9C (M2006C3MG), MediaTek Helio G35, PowerVR GE8320 (OpenGL ES 3.2), 4 GB RAM, Android 10 (MIUI 12), **32-bit userspace (armeabi-v7a)**, 720×1600. This is a low-end device, below the "mid-range" target.
**Builds:** debug and release (R8) from this repository, 2026-11-14. **Content server:** `tools/server/server.mjs` over `adb reverse`.

## Unit tests (`./gradlew :core:domain:test :asset:testDebugUnitTest :render:testDebugUnitTest`)

| Suite | Tests | Result |
|---|---|---|
| FilterDesignsUseCaseTest | 4 | pass |
| ModelDownloaderTest (MockWebServer: full, Range resume + If-Range, 200-restart, corrupt hash, 503 retry, size mismatch) | 6 | pass |
| OrbitCameraTest (zoom clamp, pitch clamp, pan plane, reset animation, auto-rotate) | 6 | pass |
| GlbPickerTest (hit, back-face pass-through, miss; node transform) | 3 | pass |

## Device tests

| # | Scenario | Result | Evidence |
|---|---|---|---|
| 1 | Release cold start to catalog | **1.2 s** (0.9 s warm), cards shown immediately | `am start -W` |
| 2 | Catalog: chips filter, search, empty state, clear | pass | 19, 20 |
| 3 | Detail: not downloaded → Download → progress "Foreground Service (N%)" + notification → "Download Complete! 🚀" → View in 3D | pass (18 MB in ~6–8 s on Wi-Fi) | 12, 13, 14 |
| 4 | Notification deep link opens the design | pass | manual (your phone) |
| 5 | **104 MB** download, server killed at 35 % | Worker `RETRY`, `.part` kept (38.6 MB), UI shows reconnecting state | 17 |
| 6 | Resume after server restart | `Range: bytes=38567700-` → 206, SHA-256 verified, atomic rename to `v1.glb` (109,259,600 B) | server log |
| 7 | Cache validation: catalog bumps model version | cached v1 treated as stale → "Download 3D Model"; reverting → "View in 3D" | — |
| 8 | Viewer: Industrial Loft (17 MB) | renders; orbit, auto-rotate (▶/⏸), double-tap reset | 04 |
| 9 | Editor mode: tap floor → dialog with local coordinates `(-0.961, -0.000, 0.791)` → Add Pin | pass; pin persisted across app restarts | 08, 09, 10 |
| 10 | View mode: tap hotspot → info sheet → "View Furniture" opens the asset's source page | pass | 11 |
| 11 | Switch models (loft → bedroom → workspace) | no crash; each viewer gets its own engine, released on exit | 15, 18 |
| 12 | **104 MB** model in the viewer | loads, renders and orbits; first frame after **8–17 s** (see below) | 18 |
| 13 | Memory after leaving the 104 MB viewer | GL memory **583 MB → 64 MB**; no LeakCanary retained objects (debug build) | `dumpsys meminfo` |
| 14 | Leaving the viewer doesn't block the UI | no main-thread wait (engine teardown moved to the render thread) | logcat |

### Load timing (release build, 17 MB model)

| Phase | First open after install | Later opens |
|---|---|---|
| Parse GLB (memory-mapped) | 112 ms | 90 ms |
| Decode textures | 455 ms | 520 ms |
| First complete frame on screen | 10.9 s | **1.3–1.5 s** |

The one-time cost is GPU shader compilation for the glTF ubershaders on this PowerVR driver. After that, the driver's shader cache makes later opens fast, even after an app restart. During this phase the overlay says "Optimizing shaders for this device…".

## Device-specific problems found and fixed

| Problem | Cause | Fix |
|---|---|---|
| Viewer crashed instantly (SIGSEGV in `Camera.nLookAt` / `nSetModelMatrix`) | Filament 1.72+ fails on 32-bit ARM on this device | Pinned Filament **1.71.6** |
| Tapping the model never placed a pin | `View.pick()` returns no hits on PowerVR GE8320 | CPU ray picking against the GLB's triangles (`GlbPicker`), front faces only |
| Black frame after "ready" on large models | Parallel shader compile skips unready objects; GPU still uploading | Synchronous shader compile, plus `flushAndWait()` after the first frame before showing the scene |
| `NoSuchMethodException: ViewerViewModel.<init>` / `DetailViewModel` | KSP2 left one module with empty Hilt output, which Gradle then treated as up-to-date | `ksp.incremental=false`, parallel builds and build cache off, plus the `verifyHiltViewModels*` build guard |
| 3 s UI freeze when leaving the viewer | Engine teardown waited for the GPU on the main thread | Asynchronous teardown on the render thread |
| Scene too dark; white walls invisible against black | Exposure | f/11, IBL 26 k |

## Not verified / known limitations

- **Pinch-zoom and two-finger pan** can't be injected with `adb input` (single pointer only). The camera maths is unit-tested, but the gesture needs a manual check on the phone.
- **Cache eviction** (LRU above 1 GB) only triggers above the limit, and three models total 140 MB. The logic is in `CacheEvictor` but wasn't exercised on device.
- A **mid-range device** wasn't available. Results above are from a low-end phone, so a mid-range GPU should be faster.
- The info sheet is translucent (as in the reference), so pins behind it stay faintly visible.
