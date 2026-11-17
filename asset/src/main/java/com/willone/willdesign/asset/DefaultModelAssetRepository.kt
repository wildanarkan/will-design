package com.willone.willdesign.asset

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.willone.willdesign.core.database.CachedModelDao
import com.willone.willdesign.core.database.CachedModelEntity
import com.willone.willdesign.core.domain.ModelAssetRepository
import com.willone.willdesign.core.model.Design
import com.willone.willdesign.core.model.FailureReason
import com.willone.willdesign.core.model.ModelAssetState
import com.willone.willdesign.core.model.ModelDelivery
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DefaultModelAssetRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dao: CachedModelDao,
    private val store: ModelFileStore,
) : ModelAssetRepository {

    private val workManager get() = WorkManager.getInstance(context)

    override fun observeState(design: Design): Flow<ModelAssetState> {
        if (design.model.delivery == ModelDelivery.STREAM) {
            return flowOf(ModelAssetState.Failed(FailureReason.UNSUPPORTED))
        }
        val cached = dao.observe(design.id).map { entity -> entity?.takeIf { isUsable(it, design) } }.flowOn(Dispatchers.IO)
        val work = workManager.getWorkInfosForUniqueWorkFlow(ModelDownloadWorker.uniqueName(design.id)).map { it.lastOrNull() }
        return combine(cached, work) { entity, info -> merge(entity, info, design) }.distinctUntilChanged()
    }

    private fun merge(entity: CachedModelEntity?, info: WorkInfo?, design: Design): ModelAssetState = when (info?.state) {
        WorkInfo.State.RUNNING -> {
            val done = info.progress.getLong(ModelDownloadWorker.KEY_DONE, 0L)
            val total = info.progress.getLong(ModelDownloadWorker.KEY_TOTAL, design.model.sizeBytes)
            when (info.progress.getString(ModelDownloadWorker.KEY_PHASE)) {
                ModelDownloader.Phase.VERIFYING.name -> ModelAssetState.Verifying
                else -> ModelAssetState.Downloading(done, if (total > 0) total else design.model.sizeBytes)
            }
        }
        WorkInfo.State.ENQUEUED, WorkInfo.State.BLOCKED -> ModelAssetState.Queued(info.runAttemptCount)
        else -> when {
            entity != null -> ModelAssetState.Ready(entity.path, entity.sizeBytes)
            info?.state == WorkInfo.State.FAILED -> {
                val reason = info.outputData.getString(ModelDownloadWorker.KEY_FAILURE)
                    ?.let { runCatching { FailureReason.valueOf(it) }.getOrNull() } ?: FailureReason.UNKNOWN
                ModelAssetState.Failed(reason, info.outputData.getString(ModelDownloadWorker.KEY_MESSAGE))
            }
            else -> ModelAssetState.NotDownloaded
        }
    }

    /** Cheap validation used for UI state: right version, file present, size matches. */
    private fun isUsable(e: CachedModelEntity, design: Design): Boolean =
        e.version == design.model.version && e.sha256.equals(design.model.sha256, ignoreCase = true) &&
            File(e.path).let { it.isFile && it.length() == e.sizeBytes }

    override fun requestDownload(design: Design) {
        if (design.model.delivery != ModelDelivery.DOWNLOAD) return
        val request = OneTimeWorkRequestBuilder<ModelDownloadWorker>()
            .setInputData(
                workDataOf(
                    ModelDownloadWorker.KEY_DESIGN_ID to design.id,
                    ModelDownloadWorker.KEY_TITLE to design.title,
                    ModelDownloadWorker.KEY_URL to design.model.url,
                    ModelDownloadWorker.KEY_SIZE to design.model.sizeBytes,
                    ModelDownloadWorker.KEY_SHA to design.model.sha256,
                    ModelDownloadWorker.KEY_VERSION to design.model.version,
                ),
            )
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            .addTag(TAG_DOWNLOAD)
            .build()
        // KEEP: tapping Download twice never starts a second transfer; finished/failed work is replaced.
        workManager.enqueueUniqueWork(ModelDownloadWorker.uniqueName(design.id), ExistingWorkPolicy.KEEP, request)
    }

    override fun cancelDownload(designId: String) {
        // The .part file is kept so a later download resumes instead of starting over.
        workManager.cancelUniqueWork(ModelDownloadWorker.uniqueName(designId))
    }

    /**
     * Full validation before rendering. Re-hashes only when the file changed on disk since it was verified
     * (mtime differs), so normal opens stay instant even for 100 MB files.
     */
    override suspend fun resolveLocalModel(design: Design): String? = withContext(Dispatchers.IO) {
        val e = dao.get(design.id) ?: return@withContext null
        val file = File(e.path)
        val valid = isUsable(e, design) && (file.lastModified() == e.lastModified || ModelDownloader.sha256(file) == e.sha256)
        if (!valid) {
            dao.delete(design.id)
            store.deleteAll(design.id)
            return@withContext null
        }
        e.path
    }

    override suspend fun markOpened(designId: String) = withContext(Dispatchers.IO) {
        dao.touch(designId, System.currentTimeMillis())
    }

    override suspend fun deleteCached(designId: String) = withContext(Dispatchers.IO) {
        workManager.cancelUniqueWork(ModelDownloadWorker.uniqueName(designId))
        dao.delete(designId)
        store.deleteAll(designId)
    }

    companion object {
        const val TAG_DOWNLOAD = "model-download"
    }
}
