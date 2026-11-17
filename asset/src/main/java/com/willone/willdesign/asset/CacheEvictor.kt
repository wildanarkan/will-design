package com.willone.willdesign.asset

import android.util.Log
import com.willone.willdesign.core.config.AppConfig
import com.willone.willdesign.core.database.CachedModelDao
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/** Least-recently-opened eviction for cached models. */
@Singleton
class CacheEvictor @Inject constructor(
    private val dao: CachedModelDao,
    private val store: ModelFileStore,
    private val config: AppConfig,
) {
    /** Keeps the total cache under [AppConfig.modelCacheLimitBytes]. */
    suspend fun evictOverLimit(exclude: String?) {
        val entries = dao.allByLeastRecent()
        var total = entries.sumOf { it.sizeBytes }
        for (e in entries) {
            if (total <= config.modelCacheLimitBytes) break
            if (e.designId == exclude) continue
            evict(e.designId, e.path)
            total -= e.sizeBytes
        }
    }

    /** Frees space for an incoming download when the device is short on storage. */
    suspend fun evictToFit(neededBytes: Long, exclude: String?) {
        for (e in dao.allByLeastRecent()) {
            if (store.freeBytes() >= neededBytes) break
            if (e.designId == exclude) continue
            evict(e.designId, e.path)
        }
    }

    private suspend fun evict(designId: String, path: String) {
        Log.i("CacheEvictor", "Evicting cached model $designId")
        // Deleting a file that is memory-mapped by the renderer is safe on Linux: the inode lives until unmapped.
        File(path).delete()
        store.deleteAll(designId)
        dao.delete(designId)
    }
}
