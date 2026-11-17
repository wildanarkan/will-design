# Technical Architecture

## 1. Starting point

- The repository was empty (no Flutter, no Gradle). Following the brief, the project is **native Android: Kotlin + Jetpack Compose**.
- The toolchain on the dev machine is JDK 21, an Android SDK in `%LOCALAPPDATA%\Android\Sdk`, and adb.
- minSdk 26, targetSdk 36, compileSdk 37 (required by current AndroidX). Toolchain: AGP 9.5.1 (built-in Kotlin), Kotlin 2.4.21, KSP 2.3.13, Gradle 9.6.1.

## 2. Stack

| Concern | Choice | Why |
|---|---|---|
| UI | Jetpack Compose + Material 3 | Required by the brief |
| Navigation | Navigation Compose (type-safe routes) | Single-activity stack Catalog → Detail → Viewer |
| DI | Hilt | Standard, lifecycle-aware |
| Async | Coroutines + Flow | |
| 3D engine | **Google Filament** (`filament-android`, `gltfio-android`, `filament-utils-android`) used directly | Official, actively maintained, full PBR, IBL, `View.pick()` for pin hit-testing. A wrapper would hide the camera and pick APIs we need |
| Networking | OkHttp | HTTP Range resume, streaming body |
| Background download | WorkManager `CoroutineWorker` + `setForeground` (type `dataSync`) | Matches the reference "Foreground Service" + notification. Survives process death |
| Local DB | Room | Cache index, pins, download state |
| Settings | DataStore | Cache size limit |
| Images | Coil 3 | Catalog photos with disk cache |
| JSON | kotlinx.serialization | Catalog manifest |

All versions are pinned in `gradle/libs.versions.toml`. **Filament is pinned to 1.71.6**: 1.72–1.80 crash with SIGSEGV in the camera transform JNI calls on 32-bit ARM (verified on the test device). No deprecated APIs (no `AsyncTask`, no `DownloadManager` for integrity-checked files, no Sceneform).

## 3. Module layout (Gradle modules)

```
:app                     Activity, NavHost, Hilt app, notifications entry
:core:designsystem       Theme, colours, Montserrat, shared components (EmptyState, pills…)
:core:model              Pure Kotlin domain models (Design, Spec, Pin, ModelAsset, DownloadState)
:core:domain             Use cases + repository interfaces (pure Kotlin)
:core:data               Repository implementations, catalog source, mappers
:core:database           Room DB, DAOs, entities
:core:network            OkHttp client, catalog API
:core:config             BuildConfig-driven AppConfig (catalog URL, cache limits)
:asset                   Download engine, cache store, integrity, eviction, WorkManager worker
:render                  Filament engine wrapper, GLB loader, camera controller, picking, pins projection
:feature:catalog         Catalog screen + VM
:feature:detail          Detail screen + VM
:feature:viewer          Viewer screen + VM (uses :render)
```

Dependencies point downward: `feature → domain → model`. `data`, `asset` and `render` implement interfaces from `domain`. UI never touches OkHttp, Room or Filament types directly, except that `:feature:viewer` hosts the `SurfaceView` that `:render` owns.

## 4. Data flow

- **Catalog**: `catalog.json` is bundled in assets. An optional remote URL in `AppConfig` overrides it, falling back to the bundled copy. Each design has `id, title, category, style, shortDescription, description, heroImage, specs[], model{url, sizeBytes, sha256, version}, furniture[]`.
- `CatalogRepository.observeDesigns(query, category)` combines the catalog with the cache state from Room, so each card knows whether its model is ready.
- `ModelAssetRepository.observeState(designId): Flow<DownloadState>` is fed by WorkManager progress plus the Room cache index.

## 5. Asset management (`:asset`)

**Goals:** handle GLB files of about 100 MB without holding them in the Java heap, never re-download a valid file, and recover from failure.

1. **Download** (`ModelDownloadWorker`, unique work per `designId`, `ExistingWorkPolicy.KEEP`):
   - Streams the OkHttp body to `no_backup/models/<id>/v<version>.glb.part` (excluded from backups, not wiped by "clear cache") through a 64 KB buffer. Only that buffer is held in RAM.
   - **Resume**: if `.part` exists, sends `Range: bytes=<len>-` together with `If-Range: <etag>`. A `206` appends to the file. A `200` restarts it.
   - Progress throttled to every 1 % or 250 ms. It is published through `setProgress` and the foreground notification ("Downloading <title>" … NN %).
   - **Retry**: WorkManager exponential backoff (30 s base, 5 attempts) on IO/5xx errors. 4xx and integrity failures fail immediately and show a manual Retry.
   - Checks free space before starting (size + 10 % margin).
2. **Integrity**: SHA-256 is computed while streaming, so the file is not read twice. The download also checks length against `sizeBytes`. On success it does an atomic rename from `.part` to `.glb` and writes a Room `CachedModel(id, version, path, size, sha256, lastAccess)` row. A mismatch deletes the file and returns `Failed(Integrity)`.
3. **Cache validation on open**: the Room row exists, the file exists, the length matches, and the version equals the catalog version. A full re-hash runs only when the length or mtime changed, so open stays fast. A version bump marks the cached file stale.
4. **Eviction**: LRU by `lastAccess` when the total exceeds a configurable limit (default 1 GB). Pinned-to-device or currently-open models are never evicted.
5. **Completion notification**: "Download Complete! 🚀 <title> is ready. Tap to view 3D model." The PendingIntent deep-links to `aimdesign://design/<id>`.

## 6. Rendering (`:render`)

- **One `Engine` per Viewer screen lifetime.** `ModelRenderer` owns the Engine, Renderer, Scene, View, Camera, `UiHelper(SurfaceView)`, `AssetLoader` (`UbershaderProvider`), `ResourceLoader` and IBL.
- **Loading without UI freeze**:
  - The GLB is memory-mapped (`FileChannel.map`, read-only) from the cache, which gives a direct `ByteBuffer` that is not on the Java heap. The OS pages it in on demand.
  - Filament needs every engine call on the thread that created the engine. A dedicated **render HandlerThread** owns the engine, so parsing (`createAsset`) and `ResourceLoader.asyncBeginLoad` + `asyncUpdateLoad` run there per frame. Textures decode progressively and the UI thread stays free.
  - `releaseSourceData()` runs after load, then the mapped buffer is dropped.
  - Load progress (`asyncGetLoadProgress`) is exposed as a Flow for the loading overlay.
- **Lighting**: a bundled 1K CC0 HDRI (`render/src/main/assets/env/environment.hdr`) is prefiltered on the GPU at start-up (`HDRLoader` + `IBLPrefilterContext`) into the specular IBL (no skybox; black clear colour as in the reference). One directional sun casts shadows. Exposure f/11, 1/125 s, ISO 100. Quality settings for low/mid GPUs: FXAA, SSAO, dynamic resolution (min scale 0.6), no MSAA.
- **First frame**: shaders compile synchronously (`disableParallelShaderCompile`). After the first frame with the model, the render thread `flushAndWait()`s before reporting Ready, so the UI never shows a half-uploaded black scene. On the test device the first open after install pays ~10 s of driver shader compilation; later opens take ~1.3 s.
- **Camera**: Filament `Manipulator` in ORBIT mode, sized from the asset bounding box.
  - 1-finger drag orbits, 2-finger drag pans, pinch zooms (clamped).
  - Double tap resets with an eased transition.
  - Play enables auto-rotate (yaw at 20°/s) until the user touches the screen or presses pause.
- **Picking (pins)**: Filament's GPU `View.pick()` returns no hits on PowerVR GE8320, so `GlbPicker` does CPU ray casting. When a model loads, the GLB's positions and indices are read once on a background thread (node transforms applied, per-primitive AABB) into compact arrays: about 10 MB for the 463 K-triangle model. A tap builds a ray from the inverse view-projection. Only front faces count, so taps pass through the culled walls exactly as they look. Hits are in **model-local** coordinates; those are what the dialog shows and what Room stores.
- **Pin overlay**: each frame the renderer projects pin world positions to screen space and emits `List<PinScreenPos>` (with a behind-camera / depth-occluded flag via pick depth comparison, throttled). Compose draws the markers. This keeps markers crisp and tappable without 3D UI.
- **Lifecycle**: the renderer belongs to the viewer screen's ViewModel (survives recomposition; released in `onCleared`). `ON_RESUME`/`ON_PAUSE` start and stop the Choreographer frame loop. On release, only the surface detach is synchronous; all GPU objects and the Engine are destroyed in reverse order on the render thread, which then quits, so the UI thread never waits on the GPU. Switching models destroys the old asset before loading the next one. Verified on device: GL memory returns from 583 MB to 64 MB, and LeakCanary stays clean.
- **Orientation**: the viewer requests `SCREEN_ORIENTATION_SENSOR_LANDSCAPE` and restores the previous orientation on exit. `configChanges` handling keeps the GL surface alive across rotation.

## 7. Future cloud rendering (prepared, not simulated)

- `:render` exposes `interface SceneRenderer { attach(surface); load(source: ModelSource); camera; pick(); release() }`.
- `sealed interface ModelSource { LocalFile(path) ; RemoteStream(sessionUrl) }`. Only `LocalFile` is implemented now. `FilamentSceneRenderer` implements it.
- A future `StreamingSceneRenderer` (WebRTC video + input channel, server renders) can plug in behind the same interface. The viewer VM chooses the renderer through `RendererFactory` based on `Design.model.delivery` (`DOWNLOAD` | `STREAM`). `STREAM` is currently rejected with a clear "not supported in this build" state instead of a fake implementation.

## 8. Demo content (legal)

The reference photos and models are **not** reused. `content/blender/build_scenes.py` assembles three rooms from Poly Haven **CC0** models, textures and HDRIs, renders their hero photos, and exports GLBs. The large scene (104 MB) uses lossless PNG textures and 2K maps on large surfaces, which gives a production-sized file whose decoded textures (~450 MB) still fit a 4 GB phone. `content/publish.mjs` writes `catalog.json` (with size, SHA-256 and an auto-bumped version per model). Credits: `ATTRIBUTION.md`.

## 9. Build hygiene

KSP2 twice left one feature module with empty Hilt output that Gradle then treated as up-to-date. That only surfaced at runtime as `NoSuchMethodException: <ViewModel>.<init>`. Mitigations: `ksp.incremental=false`, `org.gradle.parallel=false`, `org.gradle.caching=false`, and the `verifyHiltViewModels{Debug,Release}` task, which fails `assemble*` if any `@HiltViewModel` lacks generated bindings.

## 10. Testing plan (results: docs/TEST_REPORT.md)

- Unit tests: catalog filtering, download state machine, integrity check, LRU eviction, pin coordinate transforms.
- Instrumented tests: Room DAOs, worker with MockWebServer (resume, 206/200, corrupt payload, 5xx retry).
- Manual checks on device: small GLB (~2 MB) and large GLB (~100 MB). Rapid model switching. Rotate, background or kill the app during a download. Memory check with Android Studio Profiler / `dumpsys meminfo`. LeakCanary must stay clean.
