package com.willone.willdesign.asset

import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import android.util.Log
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.willone.willdesign.core.database.CachedModelDao
import com.willone.willdesign.core.database.CachedModelEntity
import com.willone.willdesign.core.model.FailureReason
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import okhttp3.OkHttpClient

/**
 * Downloads one design's GLB inside a WorkManager foreground service (type dataSync),
 * so it survives the app going to the background and process death.
 */
@HiltWorker
class ModelDownloadWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val http: OkHttpClient,
    private val store: ModelFileStore,
    private val dao: CachedModelDao,
    private val evictor: CacheEvictor,
) : CoroutineWorker(context, params) {

    private val notifications = DownloadNotifications(context)

    override suspend fun doWork(): Result {
        val designId = inputData.getString(KEY_DESIGN_ID) ?: return Result.failure()
        val title = inputData.getString(KEY_TITLE) ?: designId
        val url = inputData.getString(KEY_URL) ?: return Result.failure()
        val size = inputData.getLong(KEY_SIZE, -1L)
        val sha = inputData.getString(KEY_SHA) ?: return Result.failure()
        val version = inputData.getInt(KEY_VERSION, 1)

        val part = store.partFile(designId, version)
        val target = store.finalFile(designId, version)

        // Enough space for the remaining bytes plus 10 % headroom?
        val remaining = size - (if (part.exists()) part.length() else 0L)
        val needed = (remaining * 1.1).toLong()
        if (size > 0 && store.freeBytes() < needed) {
            evictor.evictToFit(needed, exclude = designId)
            if (store.freeBytes() < needed) {
                return fail(designId, title, FailureReason.STORAGE_FULL, "needs ${needed / (1024 * 1024)} MB free")
            }
        }

        setForeground(foregroundInfo(designId, title, 0, size, ModelDownloader.Phase.PREPARING))
        store.pruneOtherVersions(designId, version)

        val outcome = ModelDownloader(http).download(url, part, store.etagFile(designId, version), size, sha) { done, total, phase ->
            setProgress(workDataOf(KEY_DONE to done, KEY_TOTAL to total, KEY_PHASE to phase.name))
            setForeground(foregroundInfo(designId, title, done, total, phase))
        }

        return when (outcome) {
            ModelDownloader.Outcome.Success -> {
                if (target.exists()) target.delete()
                if (!part.renameTo(target)) return fail(designId, title, FailureReason.STORAGE_FULL, "could not finalise file")
                val now = System.currentTimeMillis()
                dao.upsert(CachedModelEntity(designId, version, target.absolutePath, target.length(), sha.lowercase(), target.lastModified(), now))
                evictor.evictOverLimit(exclude = designId)
                notifications.completed(designId, title)
                Result.success()
            }
            is ModelDownloader.Outcome.Failed -> {
                Log.w(TAG, "Download $designId failed: ${outcome.reason} ${outcome.message} (attempt $runAttemptCount)")
                if (outcome.retryable && runAttemptCount < MAX_ATTEMPTS) {
                    Result.retry()
                } else {
                    fail(designId, title, outcome.reason, outcome.message)
                }
            }
        }
    }

    private fun fail(designId: String, title: String, reason: FailureReason, message: String?): Result {
        notifications.failed(designId, title, message ?: reason.name.lowercase())
        return Result.failure(workDataOf(KEY_FAILURE to reason.name, KEY_MESSAGE to message))
    }

    override suspend fun getForegroundInfo(): ForegroundInfo {
        val id = inputData.getString(KEY_DESIGN_ID).orEmpty()
        return foregroundInfo(id, inputData.getString(KEY_TITLE) ?: id, 0, 0, ModelDownloader.Phase.PREPARING)
    }

    private fun foregroundInfo(designId: String, title: String, done: Long, total: Long, phase: ModelDownloader.Phase): ForegroundInfo {
        val notification = notifications.progress(designId, title, done, total, phase)
        val id = notifications.progressId(designId)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(id, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(id, notification)
        }
    }

    companion object {
        private const val TAG = "ModelDownloadWorker"
        const val MAX_ATTEMPTS = 5
        const val KEY_DESIGN_ID = "designId"
        const val KEY_TITLE = "title"
        const val KEY_URL = "url"
        const val KEY_SIZE = "size"
        const val KEY_SHA = "sha"
        const val KEY_VERSION = "version"
        const val KEY_DONE = "done"
        const val KEY_TOTAL = "total"
        const val KEY_PHASE = "phase"
        const val KEY_FAILURE = "failure"
        const val KEY_MESSAGE = "message"

        fun uniqueName(designId: String) = "model-download-$designId"
    }
}
