package com.willone.willdesign.feature.viewer

import android.app.Application
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.willone.willdesign.core.domain.CatalogRepository
import com.willone.willdesign.core.domain.ModelAssetRepository
import com.willone.willdesign.core.domain.PinRepository
import com.willone.willdesign.core.model.Design
import com.willone.willdesign.core.model.FurnitureItem
import com.willone.willdesign.core.model.ModelDelivery
import com.willone.willdesign.core.model.Pin
import com.willone.willdesign.core.model.Vec3
import com.willone.willdesign.render.FilamentSceneRenderer
import com.willone.willdesign.render.ModelSource
import com.willone.willdesign.render.SceneRenderer
import com.willone.willdesign.render.ScenePin
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class ViewerMode { VIEW, EDITOR }

/** A marker shown over the scene: either a user pin or a catalog furniture hotspot. */
data class ViewerPin(val key: String, val title: String, val local: Vec3, val userPinId: Long?, val furniture: FurnitureItem?)

sealed interface ViewerSetup {
    data object Resolving : ViewerSetup
    data class Ready(val design: Design) : ViewerSetup
    data class Unavailable(val message: String) : ViewerSetup
}

data class ViewerUiState(
    val setup: ViewerSetup = ViewerSetup.Resolving,
    val mode: ViewerMode = ViewerMode.VIEW,
    val pins: List<ViewerPin> = emptyList(),
    val pendingPin: Vec3? = null,
    val selectedPin: ViewerPin? = null,
    val message: String? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ViewerViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    application: Application,
    private val catalog: CatalogRepository,
    private val assets: ModelAssetRepository,
    private val pinRepository: PinRepository,
) : ViewModel() {

    val designId: String = checkNotNull(savedStateHandle[ARG_DESIGN_ID])

    /** Lives as long as this screen's back-stack entry; released in [onCleared]. */
    val renderer: SceneRenderer = FilamentSceneRenderer(application)

    private val setup = MutableStateFlow<ViewerSetup>(ViewerSetup.Resolving)
    private val local = MutableStateFlow(ViewerUiState())

    val uiState: StateFlow<ViewerUiState> = combine(
        local,
        setup,
        setup.flatMapLatest { s -> if (s is ViewerSetup.Ready) pinRepository.observePins(s.design.id) else emptyFlow() },
    ) { l, s, userPins ->
        val design = (s as? ViewerSetup.Ready)?.design
        l.copy(setup = s, pins = buildPins(design, userPins))
    }.stateIn(viewModelScope, SharingStarted.Eagerly, ViewerUiState())

    init {
        viewModelScope.launch { resolve() }
        // Keep the renderer's pin list in sync with the UI list.
        uiState.onEach { s -> renderer.setPins(s.pins.map { ScenePin(it.key, it.local) }) }.launchIn(viewModelScope)
    }

    private suspend fun resolve() {
        val design = catalog.getDesign(designId)
        when {
            design == null -> setup.value = ViewerSetup.Unavailable("This design is no longer in the catalog.")
            design.model.delivery == ModelDelivery.STREAM ->
                setup.value = ViewerSetup.Unavailable("Cloud streaming is not supported in this build.")
            else -> {
                val path = assets.resolveLocalModel(design)
                if (path == null) {
                    setup.value = ViewerSetup.Unavailable("The 3D model isn't on this device yet. Download it from the design page.")
                } else {
                    assets.markOpened(design.id)
                    renderer.load(ModelSource.LocalFile(path))
                    setup.value = ViewerSetup.Ready(design)
                }
            }
        }
    }

    private fun buildPins(design: Design?, userPins: List<Pin>): List<ViewerPin> {
        if (design == null) return emptyList()
        val furniture = design.furniture.mapIndexedNotNull { i, f ->
            f.position?.let { ViewerPin("item:$i", f.name, it, userPinId = null, furniture = f) }
        }
        val user = userPins.map { p ->
            val match = design.furniture.firstOrNull { it.name.equals(p.title, ignoreCase = true) }
            ViewerPin("user:${p.id}", p.title, Vec3(p.x, p.y, p.z), userPinId = p.id, furniture = match)
        }
        return furniture + user
    }

    fun setMode(mode: ViewerMode) = local.update { it.copy(mode = mode, selectedPin = null, pendingPin = null) }

    /** A tap on empty scene area. In editor mode it asks the renderer what surface was hit. */
    fun onSceneTap(x: Float, y: Float) {
        if (local.value.mode != ViewerMode.EDITOR) {
            local.update { it.copy(selectedPin = null) }
            return
        }
        renderer.pick(x, y) { hit ->
            if (hit == null) {
                local.update { it.copy(message = "Tap on the model surface to place a pin.") }
            } else {
                local.update { it.copy(pendingPin = hit) }
            }
        }
    }

    fun onPinTap(pin: ViewerPin) {
        if (local.value.mode == ViewerMode.EDITOR) {
            val id = pin.userPinId
            if (id != null) {
                viewModelScope.launch { pinRepository.deletePin(id) }
            } else {
                local.update { it.copy(message = "Catalog hotspots can't be removed.") }
            }
        } else {
            local.update { it.copy(selectedPin = pin) }
        }
    }

    fun confirmPin(title: String) {
        val design = (setup.value as? ViewerSetup.Ready)?.design ?: return
        val p = local.value.pendingPin ?: return
        if (title.isBlank()) return
        viewModelScope.launch { pinRepository.addPin(design.id, title, p.x, p.y, p.z) }
        local.update { it.copy(pendingPin = null) }
    }

    fun dismissPinDialog() = local.update { it.copy(pendingPin = null) }

    fun dismissSheet() = local.update { it.copy(selectedPin = null) }

    fun consumeMessage() = local.update { it.copy(message = null) }

    override fun onCleared() {
        renderer.release()
    }

    companion object {
        const val ARG_DESIGN_ID = "designId"
    }
}
