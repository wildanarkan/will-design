package com.willone.willdesign.feature.detail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.willone.willdesign.core.domain.CatalogRepository
import com.willone.willdesign.core.domain.ModelAssetRepository
import com.willone.willdesign.core.model.Design
import com.willone.willdesign.core.model.ModelAssetState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface DetailUiState {
    data object Loading : DetailUiState
    data object NotFound : DetailUiState
    data class Loaded(val design: Design, val model: ModelAssetState) : DetailUiState
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class DetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val catalog: CatalogRepository,
    private val assets: ModelAssetRepository,
) : ViewModel() {

    val designId: String = checkNotNull(savedStateHandle[ARG_DESIGN_ID]) { "designId missing" }

    private val design = MutableStateFlow<Design?>(null)
    private val notFound = MutableStateFlow(false)

    init {
        viewModelScope.launch {
            val d = catalog.getDesign(designId)
            if (d == null) notFound.value = true else design.value = d
        }
    }

    val uiState: StateFlow<DetailUiState> = combine(
        design,
        notFound,
        design.filterNotNull().flatMapLatest { assets.observeState(it) }.onStart { emit(ModelAssetState.NotDownloaded) },
    ) { d, missing, model ->
        when {
            missing -> DetailUiState.NotFound
            d == null -> DetailUiState.Loading
            else -> DetailUiState.Loaded(d, model)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DetailUiState.Loading)

    fun download() { design.value?.let(assets::requestDownload) }

    fun cancel() { assets.cancelDownload(designId) }

    companion object {
        const val ARG_DESIGN_ID = "designId"
    }
}
