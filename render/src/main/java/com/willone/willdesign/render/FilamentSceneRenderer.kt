package com.willone.willdesign.render

import android.content.Context
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.util.Log
import android.view.Choreographer
import android.view.Surface
import android.view.SurfaceView
import com.google.android.filament.Camera
import com.google.android.filament.ColorGrading
import com.google.android.filament.Engine
import com.google.android.filament.EntityManager
import com.google.android.filament.IndirectLight
import com.google.android.filament.LightManager
import com.google.android.filament.Renderer
import com.google.android.filament.Scene
import com.google.android.filament.SwapChain
import com.google.android.filament.Texture
import com.google.android.filament.View
import com.google.android.filament.Viewport
import com.google.android.filament.android.DisplayHelper
import com.google.android.filament.android.UiHelper
import com.google.android.filament.gltfio.AssetLoader
import com.google.android.filament.gltfio.FilamentAsset
import com.google.android.filament.gltfio.ResourceLoader
import com.google.android.filament.gltfio.UbershaderProvider
import com.google.android.filament.utils.HDRLoader
import com.google.android.filament.utils.IBLPrefilterContext
import com.google.android.filament.utils.Utils
import com.willone.willdesign.core.model.Vec3
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.MappedByteBuffer
import java.nio.channels.FileChannel
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * Local GLB renderer on Google Filament.
 *
 * Threading: every Filament call happens on one dedicated render thread ([thread]); the UI thread only posts
 * commands. GLB parsing therefore never blocks the UI, and texture decoding runs on Filament's job system
 * via [ResourceLoader.asyncBeginLoad].
 *
 * Memory: the GLB is memory-mapped (not read into the Java heap) and the mapping is dropped as soon as
 * gltfio has uploaded everything ([FilamentAsset.releaseSourceData]).
 */
class FilamentSceneRenderer(context: Context) : SceneRenderer {

    private val appContext = context.applicationContext
    private val thread = HandlerThread("filament-render").apply { start() }
    private val handler = Handler(thread.looper)
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _loadState = MutableStateFlow<RenderLoadState>(RenderLoadState.Idle)
    override val loadState: StateFlow<RenderLoadState> = _loadState.asStateFlow()
    private val _pinPositions = MutableStateFlow<List<PinScreenPosition>>(emptyList())
    override val pinPositions: StateFlow<List<PinScreenPosition>> = _pinPositions.asStateFlow()
    private val _autoRotating = MutableStateFlow(false)
    override val autoRotating: StateFlow<Boolean> = _autoRotating.asStateFlow()

    // ---- Render-thread state (only touched on [thread]) ----
    private lateinit var engine: Engine
    private lateinit var renderer: Renderer
    private lateinit var scene: Scene
    private lateinit var view: View
    private lateinit var camera: Camera
    private var cameraEntity = 0
    private var sunEntity = 0
    private lateinit var assetLoader: AssetLoader
    private lateinit var materialProvider: UbershaderProvider
    private lateinit var resourceLoader: ResourceLoader
    private var colorGrading: ColorGrading? = null
    private var indirectLight: IndirectLight? = null
    private var iblTexture: Texture? = null
    private var swapChain: SwapChain? = null
    private var displayHelper: DisplayHelper? = null
    private var choreographer: Choreographer? = null
    private var asset: FilamentAsset? = null
    private var mappedSource: MappedByteBuffer? = null
    private var addedToScene = false
    private var framesUntilReady = 0
    private var loadStartNs = 0L

    private fun elapsedMs() = (System.nanoTime() - loadStartNs) / 1_000_000
    private var viewportW = 1
    private var viewportH = 1
    private var lastFrameNanos = 0L
    private var running = false
    private var released = false
    private val orbit = OrbitCamera()
    private var picker: GlbPicker? = null
    private var pickerGeneration = 0
    private val pickExecutor = java.util.concurrent.Executors.newSingleThreadExecutor { r -> Thread(r, "glb-picker") }
    private var pins: List<ScenePin> = emptyList()
    private val projection = DoubleArray(16)
    private val viewMatrix = DoubleArray(16)

    // UI-thread state
    private var uiHelper: UiHelper? = null

    init {
        handler.post { setUpEngine() }
    }

    private fun setUpEngine() {
        Utils.init() // loads filament, gltfio and filament-utils JNI libraries
        // Synchronous shader compilation: with parallel compilation Filament skips objects whose programs are
        // not ready, which showed as a black first frame on PowerVR. The first frame is slower but complete.
        engine = Engine.Builder()
            .config(Engine.Config().apply { disableParallelShaderCompile = true })
            .build()
        renderer = engine.createRenderer()
        scene = engine.createScene()
        view = engine.createView()
        cameraEntity = EntityManager.get().create()
        // Camera.lookAt writes the entity's transform: the component must exist (crashed on 32-bit PowerVR without it).
        if (!engine.transformManager.hasComponent(cameraEntity)) engine.transformManager.create(cameraEntity)
        camera = engine.createCamera(cameraEntity)
        camera.setExposure(11f, 1f / 125f, 100f)
        view.scene = scene
        view.camera = camera

        renderer.clearOptions = Renderer.ClearOptions().apply {
            clear = true // default clear colour is black, matching the reference viewer
        }
        // Quality tuned for mid-range GPUs: FXAA + dynamic resolution + SSAO, MSAA off.
        view.antiAliasing = View.AntiAliasing.FXAA
        view.dynamicResolutionOptions = view.dynamicResolutionOptions.apply {
            enabled = true
            quality = View.QualityLevel.MEDIUM
            minScale = 0.6f
        }
        view.ambientOcclusionOptions = view.ambientOcclusionOptions.apply { enabled = true }

        materialProvider = UbershaderProvider(engine)
        assetLoader = AssetLoader(engine, materialProvider, EntityManager.get())
        resourceLoader = ResourceLoader(engine, true)

        sunEntity = EntityManager.get().create()
        LightManager.Builder(LightManager.Type.SUN)
            .color(1.0f, 0.96f, 0.9f)
            .intensity(40_000f)
            .direction(-0.4f, -1f, -0.3f)
            .castShadows(true)
            .build(engine, sunEntity)
        scene.addEntity(sunEntity)

        loadEnvironment()
        choreographer = Choreographer.getInstance() // render thread's Choreographer
    }

    /** Image-based lighting prefiltered on the GPU from a bundled CC0 HDRI (no skybox: black background as in the reference). */
    private fun loadEnvironment() {
        try {
            val bytes = appContext.assets.open("env/environment.hdr").use { it.readBytes() }
            val buffer = ByteBuffer.allocateDirect(bytes.size).order(ByteOrder.nativeOrder()).put(bytes).also { it.flip() }
            val equirect = HDRLoader.createTexture(engine, buffer) ?: error("HDR decode failed")
            val context = IBLPrefilterContext(engine)
            val toCube = IBLPrefilterContext.EquirectangularToCubemap(context)
            val specular = IBLPrefilterContext.SpecularFilter(context)
            val skybox = toCube.run(equirect)
            val reflections = specular.run(skybox)
            engine.destroyTexture(equirect)
            engine.destroyTexture(skybox)
            specular.destroy(); toCube.destroy(); context.destroy()
            iblTexture = reflections
            indirectLight = IndirectLight.Builder().reflections(reflections).intensity(26_000f).build(engine)
            scene.indirectLight = indirectLight
        } catch (e: Exception) {
            Log.w(TAG, "Environment lighting unavailable, using SH ambient", e)
            indirectLight = IndirectLight.Builder()
                .irradiance(1, floatArrayOf(0.7f, 0.68f, 0.65f))
                .intensity(20_000f)
                .build(engine)
            scene.indirectLight = indirectLight
        }
    }

    // ---------------------------------------------------------------- surface

    override fun attach(surfaceView: SurfaceView) {
        uiHelper?.detach()
        val helper = UiHelper(UiHelper.ContextErrorPolicy.DONT_CHECK)
        helper.renderCallback = object : UiHelper.RendererCallback {
            override fun onNativeWindowChanged(surface: Surface) {
                val display = surfaceView.display
                handler.post {
                    if (released) return@post
                    swapChain?.let { engine.destroySwapChain(it) }
                    swapChain = engine.createSwapChain(surface, helper.swapChainFlags)
                    displayHelper = (displayHelper ?: DisplayHelper(appContext, handler)).also { dh ->
                        if (display != null) dh.attach(renderer, display)
                    }
                }
            }

            override fun onDetachedFromSurface() {
                // Must not return before the swap chain is gone: the Surface is about to be destroyed.
                runOnRenderThreadBlocking {
                    displayHelper?.detach()
                    swapChain?.let {
                        engine.destroySwapChain(it)
                        engine.flushAndWait()
                    }
                    swapChain = null
                }
            }

            override fun onResized(width: Int, height: Int) {
                handler.post {
                    if (released) return@post
                    viewportW = width.coerceAtLeast(1)
                    viewportH = height.coerceAtLeast(1)
                    view.viewport = Viewport(0, 0, viewportW, viewportH)
                    updateProjection()
                }
            }
        }
        helper.attachTo(surfaceView)
        uiHelper = helper
    }

    private fun updateProjection() {
        val aspect = viewportW.toDouble() / viewportH
        camera.setProjection(orbit.fovDegrees, aspect, 0.05, 500.0, Camera.Fov.VERTICAL)
    }

    // ---------------------------------------------------------------- loading

    override fun load(source: ModelSource) {
        when (source) {
            is ModelSource.RemoteStream -> _loadState.value = RenderLoadState.Error("Cloud streaming is not supported in this build.")
            is ModelSource.LocalFile -> handler.post { loadLocal(source.path) }
        }
    }

    private fun loadLocal(path: String) {
        if (released) return
        destroyAsset() // switching models: old GPU resources go first
        _loadState.value = RenderLoadState.Loading(0f)
        loadStartNs = System.nanoTime()
        try {
            val file = File(path)
            if (!file.isFile) throw IllegalStateException("Model file is missing")
            val mapped = RandomAccessFile(file, "r").use { raf ->
                raf.channel.map(FileChannel.MapMode.READ_ONLY, 0, raf.length())
            }
            val loaded = assetLoader.createAsset(mapped) ?: throw IllegalStateException("Not a valid glTF binary (GLB) file")
            mappedSource = mapped
            asset = loaded
            buildPicker(mapped)
            if (!resourceLoader.asyncBeginLoad(loaded)) throw IllegalStateException("Could not start loading model resources")
            addedToScene = false
            frameAsset(loaded)
            Log.i(TAG, "Parsed ${file.length() / 1_048_576} MB GLB in ${elapsedMs()} ms")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load $path", e)
            destroyAsset()
            _loadState.value = RenderLoadState.Error(e.message ?: "Could not open this model")
        }
    }

    /** Parses triangles for hit-testing off the render thread; the viewer stays usable meanwhile. */
    private fun buildPicker(source: ByteBuffer) {
        picker = null
        val generation = ++pickerGeneration
        pickExecutor.execute {
            val built = try {
                GlbPicker.fromGlb(source)
            } catch (e: Exception) {
                Log.w(TAG, "Hit-testing unavailable for this model", e)
                null
            }
            handler.post { if (generation == pickerGeneration && !released) picker = built }
            built?.let { Log.i(TAG, "Picker ready: ${it.triangleCount} triangles") }
        }
    }

    private fun frameAsset(a: FilamentAsset) {
        val box = a.boundingBox
        val c = box.center
        val h = box.halfExtent
        orbit.frame(c[0].toDouble(), c[1].toDouble(), c[2].toDouble(), h[0].toDouble(), h[1].toDouble(), h[2].toDouble())
    }

    /** Called every frame while textures stream in. */
    private fun pumpLoading() {
        val a = asset ?: return
        if (addedToScene) return
        resourceLoader.asyncUpdateLoad()
        val progress = resourceLoader.asyncGetLoadProgress()
        if (progress >= 1f) {
            Log.i(TAG, "Textures decoded at ${elapsedMs()} ms")
            scene.addEntities(a.entities)
            a.releaseSourceData()
            mappedSource = null // allow the mapping to be unmapped
            addedToScene = true
            // Stay in "loading" until a frame with the model has actually been presented: the first frame
            // uploads all textures to the GPU and can take seconds on low-end devices.
            framesUntilReady = 2
            _loadState.value = RenderLoadState.Loading(1f)
        } else {
            _loadState.value = RenderLoadState.Loading(minOf(progress, 0.99f))
        }
    }

    private fun destroyAsset() {
        val a = asset ?: return
        resourceLoader.asyncCancelLoad()
        resourceLoader.evictResourceData()
        scene.removeEntities(a.entities)
        assetLoader.destroyAsset(a)
        asset = null
        mappedSource = null
        picker = null
        pickerGeneration++
        addedToScene = false
    }

    // ---------------------------------------------------------------- interaction

    override fun setPins(pins: List<ScenePin>) {
        handler.post { this.pins = pins }
    }

    override fun orbit(dx: Float, dy: Float) = post { orbit.orbit(dx, dy, viewportH); syncAutoRotate() }
    override fun pan(dx: Float, dy: Float) = post { orbit.pan(dx, dy, viewportH); syncAutoRotate() }
    override fun zoom(scale: Float) = post { orbit.zoom(scale); syncAutoRotate() }
    override fun resetCamera() = post { orbit.reset(); syncAutoRotate() }
    override fun setAutoRotate(enabled: Boolean) = post { orbit.autoRotate = enabled; syncAutoRotate() }

    private fun syncAutoRotate() { _autoRotating.value = orbit.autoRotate }

    override fun pick(x: Float, y: Float, callback: (Vec3?) -> Unit) {
        handler.post {
            val picker = this.picker
            val a = asset
            if (released || a == null || !addedToScene || picker == null) {
                mainHandler.post { callback(null) }
                return@post
            }
            // Snapshot camera + root transform on the render thread, raycast on the picking thread.
            val invViewProj = Mat4.invert(Mat4.multiply(projection, viewMatrix))
            val tm = engine.transformManager
            val rootWorld = FloatArray(16).also { tm.getWorldTransform(tm.getInstance(a.root), it) }
            val invRoot = Mat4.invert(DoubleArray(16) { rootWorld[it].toDouble() })
            val ndcX = 2.0 * x / viewportW - 1.0
            val ndcY = 1.0 - 2.0 * y / viewportH
            pickExecutor.execute {
                val hit = if (invViewProj == null || invRoot == null) null else {
                    val near = Mat4.transform(invViewProj, ndcX, ndcY, -1.0, 1.0)
                    val mid = Mat4.transform(invViewProj, ndcX, ndcY, 0.0, 1.0)
                    val o = Mat4.transform(invRoot, near[0] / near[3], near[1] / near[3], near[2] / near[3], 1.0)
                    val p = Mat4.transform(invRoot, mid[0] / mid[3], mid[1] / mid[3], mid[2] / mid[3], 1.0)
                    var dx = p[0] - o[0]; var dy = p[1] - o[1]; var dz = p[2] - o[2]
                    val len = kotlin.math.sqrt(dx * dx + dy * dy + dz * dz)
                    dx /= len; dy /= len; dz /= len
                    picker.raycast(o[0].toFloat(), o[1].toFloat(), o[2].toFloat(), dx.toFloat(), dy.toFloat(), dz.toFloat())
                }
                mainHandler.post { callback(hit?.let { Vec3(it[0], it[1], it[2]) }) }
            }
        }
    }

    private fun projectPins() {
        val a = asset
        if (pins.isEmpty() || a == null || !addedToScene) {
            if (_pinPositions.value.isNotEmpty()) _pinPositions.value = emptyList()
            return
        }
        val tm = engine.transformManager
        val rootWorld = FloatArray(16).also { tm.getWorldTransform(tm.getInstance(a.root), it) }
        val root = DoubleArray(16) { rootWorld[it].toDouble() }
        val viewProj = Mat4.multiply(projection, viewMatrix)
        _pinPositions.value = pins.map { pin ->
            val world = Mat4.transform(root, pin.local.x.toDouble(), pin.local.y.toDouble(), pin.local.z.toDouble(), 1.0)
            val clip = Mat4.transform(viewProj, world[0], world[1], world[2], 1.0)
            if (clip[3] <= 1e-6) {
                PinScreenPosition(pin.key, 0f, 0f, visible = false)
            } else {
                val nx = clip[0] / clip[3]
                val ny = clip[1] / clip[3]
                PinScreenPosition(
                    pin.key,
                    ((nx + 1) * 0.5 * viewportW).toFloat(),
                    ((1 - ny) * 0.5 * viewportH).toFloat(),
                    visible = nx in -1.2..1.2 && ny in -1.2..1.2,
                )
            }
        }
    }

    // ---------------------------------------------------------------- frame loop

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!running || released) return
            choreographer?.postFrameCallback(this)
            val dt = if (lastFrameNanos == 0L) 0.0 else (frameTimeNanos - lastFrameNanos) / 1e9
            lastFrameNanos = frameTimeNanos
            pumpLoading()
            orbit.update(dt.coerceIn(0.0, 0.1))
            val eye = orbit.eye()
            // Camera world transform computed here (equivalent to lookAt; keeps all camera math in OrbitCamera space).
            camera.setModelMatrix(lookAtModelMatrix(eye, orbit.targetX, orbit.targetY, orbit.targetZ))
            camera.getProjectionMatrix(projection)
            camera.getViewMatrix(viewMatrix)
            projectPins()
            val sc = swapChain ?: return
            if (renderer.beginFrame(sc, frameTimeNanos)) {
                renderer.render(view)
                renderer.endFrame()
                if (framesUntilReady > 0 && --framesUntilReady == 0) {
                    // endFrame() only submits work; wait until the GPU has finished the texture uploads and
                    // the frame is really on screen (render thread only, the UI keeps animating).
                    engine.flushAndWait()
                    Log.i(TAG, "First complete frame at ${elapsedMs()} ms")
                    _loadState.value = RenderLoadState.Ready
                }
            }
        }
    }

    override fun resume() = post {
        if (!running) {
            running = true
            lastFrameNanos = 0L
            choreographer?.postFrameCallback(frameCallback)
        }
    }

    override fun pause() = post {
        running = false
        choreographer?.removeFrameCallback(frameCallback)
    }

    /**
     * Only the surface detach is synchronous (the Surface is going away). Tearing down the engine can wait for
     * the GPU for seconds on low-end devices, so it runs on the render thread without blocking the UI thread.
     */
    override fun release() {
        uiHelper?.detach() // triggers onDetachedFromSurface → swap chain destroyed before returning
        uiHelper = null
        handler.post {
            if (released) return@post
            running = false
            choreographer?.removeFrameCallback(frameCallback)
            destroyAsset()
            resourceLoader.destroy()
            assetLoader.destroy()
            materialProvider.destroyMaterials()
            materialProvider.destroy()
            indirectLight?.let(engine::destroyIndirectLight)
            iblTexture?.let(engine::destroyTexture)
            colorGrading?.let(engine::destroyColorGrading)
            engine.destroyEntity(sunEntity)
            EntityManager.get().destroy(sunEntity)
            displayHelper?.detach()
            swapChain?.let(engine::destroySwapChain)
            engine.destroyRenderer(renderer)
            engine.destroyView(view)
            engine.destroyScene(scene)
            engine.destroyCameraComponent(cameraEntity)
            EntityManager.get().destroy(cameraEntity)
            engine.destroy()
            released = true
            thread.quitSafely()
        }
        pickExecutor.shutdownNow()
    }

    // ---------------------------------------------------------------- helpers

    private val modelMatrix = FloatArray(16)

    /** Camera-to-world matrix (column-major) for an eye looking at a target with world-up +Y. */
    private fun lookAtModelMatrix(eye: DoubleArray, tx: Double, ty: Double, tz: Double): FloatArray {
        var fx = tx - eye[0]; var fy = ty - eye[1]; var fz = tz - eye[2]
        val fl = kotlin.math.sqrt(fx * fx + fy * fy + fz * fz).coerceAtLeast(1e-9)
        fx /= fl; fy /= fl; fz /= fl
        // right = forward × up(0,1,0)
        var rx = -fz; var rz = fx
        val rl = kotlin.math.sqrt(rx * rx + rz * rz).coerceAtLeast(1e-9)
        rx /= rl; rz /= rl
        // up = right × forward
        val ux = -rz * fy; val uy = rz * fx - rx * fz; val uz = rx * fy
        val m = modelMatrix
        m[0] = rx.toFloat(); m[1] = 0f; m[2] = rz.toFloat(); m[3] = 0f
        m[4] = ux.toFloat(); m[5] = uy.toFloat(); m[6] = uz.toFloat(); m[7] = 0f
        m[8] = (-fx).toFloat(); m[9] = (-fy).toFloat(); m[10] = (-fz).toFloat(); m[11] = 0f
        m[12] = eye[0].toFloat(); m[13] = eye[1].toFloat(); m[14] = eye[2].toFloat(); m[15] = 1f
        return m
    }

    private inline fun post(crossinline block: () -> Unit) {
        handler.post { if (!released) block() }
    }

    private fun runOnRenderThreadBlocking(block: () -> Unit) {
        if (Looper.myLooper() == thread.looper) {
            block(); return
        }
        val latch = CountDownLatch(1)
        if (!handler.post { try { block() } finally { latch.countDown() } }) return
        if (!latch.await(3, TimeUnit.SECONDS)) Log.w(TAG, "Render thread did not respond in time")
    }

    private companion object {
        const val TAG = "FilamentSceneRenderer"
    }
}
