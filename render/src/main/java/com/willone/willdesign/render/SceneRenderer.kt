package com.willone.willdesign.render

import android.view.SurfaceView
import com.willone.willdesign.core.model.Vec3
import kotlinx.coroutines.flow.StateFlow

/** Where the 3D content comes from. Only [LocalFile] is implemented; see docs/TECHNICAL_ARCHITECTURE.md §7. */
sealed interface ModelSource {
    data class LocalFile(val path: String) : ModelSource

    /** Reserved: server-side rendering streamed as video, with input sent back. Not implemented. */
    data class RemoteStream(val sessionUrl: String) : ModelSource
}

sealed interface RenderLoadState {
    data object Idle : RenderLoadState
    /** [progress] in 0..1 (texture decoding/upload). */
    data class Loading(val progress: Float) : RenderLoadState
    data object Ready : RenderLoadState
    data class Error(val message: String) : RenderLoadState
}

/** A pin anchored in model-local space, as drawn by the UI overlay. */
data class ScenePin(val key: String, val local: Vec3)

/** Projected screen position (pixels, top-left origin) of a pin, or null when behind the camera. */
data class PinScreenPosition(val key: String, val x: Float, val y: Float, val visible: Boolean)

/**
 * Renderer contract used by the viewer. A future cloud-streaming implementation can provide the same
 * surface/camera/pick operations backed by a remote session instead of a local Filament engine.
 */
interface SceneRenderer {
    val loadState: StateFlow<RenderLoadState>
    val pinPositions: StateFlow<List<PinScreenPosition>>
    val autoRotating: StateFlow<Boolean>

    fun attach(surfaceView: SurfaceView)
    fun load(source: ModelSource)
    fun setPins(pins: List<ScenePin>)

    fun orbit(dx: Float, dy: Float)
    fun pan(dx: Float, dy: Float)
    fun zoom(scale: Float)
    fun resetCamera()
    fun setAutoRotate(enabled: Boolean)

    /** Hit-tests the rendered scene at a view pixel; [callback] gets model-local coordinates or null (on main thread). */
    fun pick(x: Float, y: Float, callback: (Vec3?) -> Unit)

    fun resume()
    fun pause()
    fun release()
}
