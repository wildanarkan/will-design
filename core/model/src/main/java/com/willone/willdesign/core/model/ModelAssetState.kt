package com.willone.willdesign.core.model

/** Lifecycle of a design's 3D model on this device. */
sealed interface ModelAssetState {
    data object NotDownloaded : ModelAssetState
    /** Waiting for WorkManager; [retryAttempt] > 0 means a previous attempt failed and will resume automatically. */
    data class Queued(val retryAttempt: Int = 0) : ModelAssetState
    data class Downloading(val bytesDone: Long, val bytesTotal: Long) : ModelAssetState {
        val fraction: Float get() = if (bytesTotal > 0) (bytesDone.toFloat() / bytesTotal).coerceIn(0f, 1f) else 0f
        val percent: Int get() = (fraction * 100).toInt()
    }
    data object Verifying : ModelAssetState
    data class Ready(val localPath: String, val sizeBytes: Long) : ModelAssetState
    data class Failed(val reason: FailureReason, val message: String? = null) : ModelAssetState
}

enum class FailureReason { NETWORK, SERVER, STORAGE_FULL, INTEGRITY, UNSUPPORTED, UNKNOWN }
