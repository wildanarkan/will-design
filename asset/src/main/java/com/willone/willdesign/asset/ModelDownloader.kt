package com.willone.willdesign.asset

import com.willone.willdesign.core.model.FailureReason
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.RandomAccessFile
import java.security.MessageDigest
import kotlin.coroutines.coroutineContext

/**
 * Streams a (possibly 100 MB+) file to disk with constant memory use:
 * - resumes `.part` files with HTTP Range / If-Range (ETag),
 * - computes SHA-256 while streaming (no second pass over the data),
 * - verifies size + hash before reporting success.
 * The caller owns the final atomic rename.
 */
class ModelDownloader(private val http: OkHttpClient) {

    enum class Phase { PREPARING, DOWNLOADING, VERIFYING }

    sealed interface Outcome {
        data object Success : Outcome
        data class Failed(val reason: FailureReason, val message: String?, val retryable: Boolean) : Outcome
    }

    fun interface ProgressListener {
        suspend fun onProgress(done: Long, total: Long, phase: Phase)
    }

    suspend fun download(
        url: String,
        part: File,
        etagFile: File,
        expectedSize: Long,
        expectedSha256: String,
        listener: ProgressListener,
    ): Outcome = withContext(Dispatchers.IO) {
        part.parentFile?.mkdirs()
        val digest = MessageDigest.getInstance("SHA-256")
        var existing = if (part.exists()) part.length() else 0L
        if (expectedSize > 0 && existing > expectedSize) {
            part.delete(); etagFile.delete(); existing = 0L
        }
        val etag = etagFile.takeIf { it.exists() }?.readText()?.takeIf { it.isNotBlank() }

        // Resuming: fold the bytes already on disk into the digest (one sequential read of the partial file).
        if (existing > 0) {
            listener.onProgress(existing, expectedSize, Phase.PREPARING)
            if (!hashPrefix(part, existing, digest)) {
                part.delete(); etagFile.delete(); existing = 0L; digest.reset()
            }
        }

        val request = Request.Builder().url(url).apply {
            if (existing > 0) {
                header("Range", "bytes=$existing-")
                if (etag != null) header("If-Range", etag)
            }
        }.build()

        try {
            http.newCall(request).execute().use { response ->
                val append: Boolean
                when {
                    response.code == 206 && existing > 0 -> append = true
                    response.code == 200 -> { append = false; existing = 0L; digest.reset() }
                    response.code == 416 && existing == expectedSize -> append = true // already complete
                    response.code == 416 -> {
                        part.delete(); etagFile.delete()
                        return@withContext Outcome.Failed(FailureReason.SERVER, "Range not satisfiable", retryable = true)
                    }
                    response.code in 500..599 || response.code == 429 ->
                        return@withContext Outcome.Failed(FailureReason.SERVER, "HTTP ${response.code}", retryable = true)
                    else -> return@withContext Outcome.Failed(FailureReason.SERVER, "HTTP ${response.code}", retryable = false)
                }
                response.header("ETag")?.let { etagFile.writeText(it) }

                if (response.code != 416) {
                    val bodyLength = response.body.contentLength()
                    val total = if (bodyLength >= 0) existing + bodyLength else expectedSize
                    if (expectedSize > 0 && total != expectedSize) {
                        part.delete(); etagFile.delete()
                        return@withContext Outcome.Failed(FailureReason.INTEGRITY, "Server size $total ≠ expected $expectedSize", retryable = false)
                    }
                    val source = response.body.byteStream()
                    FileOutputStream(part, append).use { out ->
                        val buffer = ByteArray(BUFFER_SIZE)
                        var done = existing
                        var lastReport = 0L
                        var lastFraction = -1
                        while (true) {
                            coroutineContext.ensureActive()
                            val n = source.read(buffer)
                            if (n < 0) break
                            out.write(buffer, 0, n)
                            digest.update(buffer, 0, n)
                            done += n
                            val now = System.nanoTime()
                            val fraction = if (total > 0) (done * 100 / total).toInt() else 0
                            if (fraction != lastFraction || now - lastReport > REPORT_INTERVAL_NS) {
                                listener.onProgress(done, total, Phase.DOWNLOADING)
                                lastReport = now; lastFraction = fraction
                            }
                        }
                        out.fd.sync()
                    }
                }
            }
        } catch (e: IOException) {
            // Partial bytes stay on disk for the next attempt.
            return@withContext Outcome.Failed(FailureReason.NETWORK, e.message, retryable = true)
        }

        listener.onProgress(part.length(), expectedSize, Phase.VERIFYING)
        if (expectedSize > 0 && part.length() != expectedSize) {
            return@withContext Outcome.Failed(FailureReason.NETWORK, "Incomplete file (${part.length()} of $expectedSize bytes)", retryable = true)
        }
        val actual = digest.digest().toHex()
        if (!actual.equals(expectedSha256, ignoreCase = true)) {
            part.delete(); etagFile.delete()
            return@withContext Outcome.Failed(FailureReason.INTEGRITY, "SHA-256 mismatch", retryable = false)
        }
        etagFile.delete()
        Outcome.Success
    }

    private fun hashPrefix(file: File, length: Long, digest: MessageDigest): Boolean = try {
        RandomAccessFile(file, "r").use { raf ->
            val buffer = ByteArray(BUFFER_SIZE)
            var remaining = length
            while (remaining > 0) {
                val n = raf.read(buffer, 0, minOf(buffer.size.toLong(), remaining).toInt())
                if (n < 0) return false
                digest.update(buffer, 0, n)
                remaining -= n
            }
        }
        true
    } catch (_: IOException) {
        false
    }

    companion object {
        const val BUFFER_SIZE = 64 * 1024
        private const val REPORT_INTERVAL_NS = 250_000_000L

        fun sha256(file: File): String {
            val digest = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { input ->
                val buffer = ByteArray(BUFFER_SIZE)
                while (true) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    digest.update(buffer, 0, n)
                }
            }
            return digest.digest().toHex()
        }
    }
}

internal fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }
