package com.willone.willdesign.feature.catalog

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.willone.willdesign.core.domain.CatalogRepository
import com.willone.willdesign.core.domain.CatalogResult
import com.willone.willdesign.core.domain.FilterDesignsUseCase
import com.willone.willdesign.core.domain.ModelAssetRepository
import com.willone.willdesign.core.model.Design
import com.willone.willdesign.core.model.DesignCategory
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class CatalogUiState(
    val query: String = "",
    val category: DesignCategory? = null,
    val content: Content = Content.Loading,
) {
    sealed interface Content {
        data object Loading : Content
        data class Error(val message: String) : Content
        data class Loaded(val designs: List<Design>, val totalInCatalog: Int) : Content
    }
}

sealed interface CatalogEvent {
    data class OpenDetail(val designId: String) : CatalogEvent
    data class OpenViewer(val designId: String) : CatalogEvent
}

@HiltViewModel
class CatalogViewModel @Inject constructor(
    private val catalog: CatalogRepository,
    private val assets: ModelAssetRepository,
    private val filter: FilterDesignsUseCase,
) : ViewModel() {

    private val query = MutableStateFlow("")
    private val category = MutableStateFlow<DesignCategory?>(null)
    private val events = Channel<CatalogEvent>(Channel.BUFFERED)
    val eventFlow = events.receiveAsFlow()

    val uiState: StateFlow<CatalogUiState> = combine(catalog.observeDesigns(), query, category) { result, q, c ->
        CatalogUiState(
            query = q,
            category = c,
            content = when (result) {
                CatalogResult.Loading -> CatalogUiState.Content.Loading
                is CatalogResult.Error -> CatalogUiState.Content.Error(result.message)
                is CatalogResult.Success -> CatalogUiState.Content.Loaded(filter(result.designs, q, c), result.designs.size)
            },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CatalogUiState())

    fun onQueryChange(value: String) { query.value = value }

    fun onCategorySelected(value: DesignCategory?) { category.value = value }

    fun retry() { viewModelScope.launch { catalog.refresh() } }

    fun onOpenDetail(design: Design) { events.trySend(CatalogEvent.OpenDetail(design.id)) }

    /** "Tap to View 3D": straight to the viewer when the model is cached, otherwise to the download card. */
    fun onView3D(design: Design) {
        viewModelScope.launch {
            val ready = assets.resolveLocalModel(design) != null
            events.send(if (ready) CatalogEvent.OpenViewer(design.id) else CatalogEvent.OpenDetail(design.id))
        }
    }
}
