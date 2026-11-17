package com.willone.willdesign.asset

import com.willone.willdesign.core.model.FailureReason
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.security.MessageDigest
import kotlin.random.Random

class ModelDownloaderTest {
    @get:Rule val tmp = TemporaryFolder()
    private val server = MockWebServer()
    private val payload = Random(42).nextBytes(300_000)
    private val sha = MessageDigest.getInstance("SHA-256").digest(payload).toHex()
    private val downloader = ModelDownloader(OkHttpClient())
    private val noProgress = ModelDownloader.ProgressListener { _, _, _ -> }

    @Before fun start() = server.start()

    @After fun stop() = server.close()

    private fun body(bytes: ByteArray) = Buffer().write(bytes)

    @Test fun `full download verifies hash`() = runTest {
        server.enqueue(MockResponse.Builder().code(200).body(body(payload)).addHeader("ETag", "\"v1\"").build())
        val part = tmp.newFile("m.part").also { it.delete() }
        val out = downloader.download(server.url("/m.glb").toString(), part, tmp.root.resolve("m.etag"), payload.size.toLong(), sha, noProgress)
        assertEquals(ModelDownloader.Outcome.Success, out)
        assertTrue(part.readBytes().contentEquals(payload))
    }

    @Test fun `resumes partial file with range request`() = runTest {
        val part = tmp.root.resolve("r.part").apply { writeBytes(payload.copyOfRange(0, 100_000)) }
        tmp.root.resolve("r.etag").writeText("\"v1\"")
        server.enqueue(
            MockResponse.Builder().code(206)
                .addHeader("Content-Range", "bytes 100000-${payload.size - 1}/${payload.size}")
                .body(body(payload.copyOfRange(100_000, payload.size))).build(),
        )
        val out = downloader.download(server.url("/m.glb").toString(), part, tmp.root.resolve("r.etag"), payload.size.toLong(), sha, noProgress)
        assertEquals(ModelDownloader.Outcome.Success, out)
        val request = server.takeRequest()
        assertEquals("bytes=100000-", request.headers["Range"])
        assertEquals("\"v1\"", request.headers["If-Range"])
        assertTrue(part.readBytes().contentEquals(payload))
    }

    @Test fun `server ignoring range restarts from zero`() = runTest {
        val part = tmp.root.resolve("s.part").apply { writeBytes(ByteArray(50_000)) } // stale garbage
        server.enqueue(MockResponse.Builder().code(200).body(body(payload)).build())
        val out = downloader.download(server.url("/m.glb").toString(), part, tmp.root.resolve("s.etag"), payload.size.toLong(), sha, noProgress)
        assertEquals(ModelDownloader.Outcome.Success, out)
        assertTrue(part.readBytes().contentEquals(payload))
    }

    @Test fun `corrupt payload fails integrity and is deleted`() = runTest {
        val corrupt = payload.copyOf().also { it[1234] = (it[1234] + 1).toByte() }
        server.enqueue(MockResponse.Builder().code(200).body(body(corrupt)).build())
        val part = tmp.root.resolve("c.part")
        val out = downloader.download(server.url("/m.glb").toString(), part, tmp.root.resolve("c.etag"), payload.size.toLong(), sha, noProgress)
        assertTrue(out is ModelDownloader.Outcome.Failed && out.reason == FailureReason.INTEGRITY && !out.retryable)
        assertFalse(part.exists())
    }

    @Test fun `5xx is retryable and keeps partial bytes`() = runTest {
        val part = tmp.root.resolve("e.part").apply { writeBytes(payload.copyOfRange(0, 10_000)) }
        server.enqueue(MockResponse.Builder().code(503).build())
        val out = downloader.download(server.url("/m.glb").toString(), part, tmp.root.resolve("e.etag"), payload.size.toLong(), sha, noProgress)
        assertTrue(out is ModelDownloader.Outcome.Failed && out.reason == FailureReason.SERVER && out.retryable)
        assertEquals(10_000L, part.length())
    }

    @Test fun `size mismatch from server is rejected`() = runTest {
        server.enqueue(MockResponse.Builder().code(200).body(body(payload.copyOf(1000))).build())
        val out = downloader.download(server.url("/m.glb").toString(), tmp.root.resolve("z.part"), tmp.root.resolve("z.etag"), payload.size.toLong(), sha, noProgress)
        assertTrue(out is ModelDownloader.Outcome.Failed && out.reason == FailureReason.INTEGRITY)
    }
}
