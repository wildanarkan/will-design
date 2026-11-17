package com.willone.willdesign.core.data.catalog

import android.content.Context
import android.util.Log
import com.willone.willdesign.core.config.AppConfig
import com.willone.willdesign.core.domain.CatalogRepository
import com.willone.willdesign.core.domain.CatalogResult
import com.willone.willdesign.core.model.Design
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Catalog source of truth:
 * 1. last successfully fetched remote catalog (files/catalog.json), else
 * 2. the catalog bundled in assets.
 * A remote refresh from [AppConfig.contentBaseUrl] runs on first observation; failure keeps the local copy.
 */
@Singleton
class DefaultCatalogRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val config: AppConfig,
    private val http: OkHttpClient,
) : CatalogRepository {

    private val json = Json { ignoreUnknownKeys = true }
    private val state = MutableStateFlow<CatalogResult>(CatalogResult.Loading)
    private val mutex = Mutex()
    private var loaded = false
    private val savedFile get() = File(context.filesDir, "catalog.json")

    private val modelUrl = UrlResolver(config::resolve)
    private val imageUrl = UrlResolver { p ->
        if (p.startsWith("http://") || p.startsWith("https://")) p else "file:///android_asset/" + p.trimStart('/')
    }

    override fun observeDesigns(): Flow<CatalogResult> = state.asStateFlow().onStart { ensureLoaded() }

    override suspend fun getDesign(id: String): Design? {
        ensureLoaded()
        return (state.value as? CatalogResult.Success)?.designs?.firstOrNull { it.id == id }
    }

    override suspend fun refresh() {
        withContext(Dispatchers.IO) {
            try {
                val request = Request.Builder().url(config.resolve("catalog.json")).build()
                val body = http.newCall(request).execute().use { r ->
                    if (!r.isSuccessful) error("HTTP ${r.code}")
                    r.body.string()
                }
                val designs = parse(body) // validate before persisting
                savedFile.writeText(body)
                state.value = CatalogResult.Success(designs, fromCache = false)
            } catch (e: Exception) {
                Log.w(TAG, "Remote catalog refresh failed, keeping local copy", e)
                if (state.value !is CatalogResult.Success) state.value = CatalogResult.Error(e.message ?: "Unknown error")
            }
        }
    }

    private suspend fun ensureLoaded() = mutex.withLock {
        if (loaded) return@withLock
        loaded = true
        withContext(Dispatchers.IO) {
            val local = runCatching { parse(savedFile.readText()) }.getOrNull()
                ?: runCatching { parse(context.assets.open("catalog.json").bufferedReader().use { it.readText() }) }
                    .onFailure { Log.e(TAG, "Bundled catalog unreadable", it) }
                    .getOrNull()
            state.value = if (local != null) CatalogResult.Success(local, fromCache = true) else CatalogResult.Loading
        }
        // Network refresh must not delay the first (local) emission.
        scope.launch { refresh() }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private fun parse(text: String): List<Design> = json.decodeFromString<CatalogDto>(text).toDomain(modelUrl, imageUrl)

    private companion object {
        const val TAG = "CatalogRepository"
    }
}
