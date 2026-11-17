package com.willone.willdesign.core.domain

import com.willone.willdesign.core.model.Design
import com.willone.willdesign.core.model.ModelAssetState
import com.willone.willdesign.core.model.Pin
import kotlinx.coroutines.flow.Flow

interface CatalogRepository {
    /** Emits the catalog; may emit again after a remote refresh. */
    fun observeDesigns(): Flow<CatalogResult>
    suspend fun refresh()
    suspend fun getDesign(id: String): Design?
}

sealed interface CatalogResult {
    data object Loading : CatalogResult
    data class Success(val designs: List<Design>, val fromCache: Boolean) : CatalogResult
    data class Error(val message: String) : CatalogResult
}

interface ModelAssetRepository {
    fun observeState(design: Design): Flow<ModelAssetState>
    /** Enqueue (or resume) a background download. Idempotent. */
    fun requestDownload(design: Design)
    fun cancelDownload(designId: String)
    /** Returns the validated local file path, or null if the cached copy is missing/stale. */
    suspend fun resolveLocalModel(design: Design): String?
    suspend fun markOpened(designId: String)
    suspend fun deleteCached(designId: String)
}

interface PinRepository {
    fun observePins(designId: String): Flow<List<Pin>>
    suspend fun addPin(designId: String, title: String, x: Float, y: Float, z: Float): Long
    suspend fun deletePin(id: Long)
}
