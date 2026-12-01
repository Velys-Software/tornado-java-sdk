package io.tornadoapi.sdk

import com.sun.net.httpserver.HttpServer
import io.tornadoapi.sdk.model.CreateJobRequest
import io.tornadoapi.sdk.model.JobStatus
import io.tornadoapi.sdk.model.ListJobsParams
import io.tornadoapi.sdk.webhook.TornadoWebhooks
import io.tornadoapi.sdk.webhook.WebhookEventType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.net.InetAddress
import java.net.InetSocketAddress
import java.time.Duration
import java.util.ArrayDeque

/** Compiled with -Pkotlin: checks that the SDK reads naturally from Kotlin. */
class KotlinUsageTest {

    private fun withServer(vararg replies: Pair<Int, String>, block: (String) -> Unit) {
        val queue = ArrayDeque(replies.toList())
        val server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0)
        server.createContext("/") { exchange ->
            exchange.requestBody.readAllBytes()
            val (status, body) = queue.poll() ?: (599 to "")
            val bytes = body.toByteArray()
            exchange.sendResponseHeaders(status, if (bytes.isEmpty()) -1 else bytes.size.toLong())
            if (bytes.isNotEmpty()) exchange.responseBody.use { it.write(bytes) }
            exchange.close()
        }
        server.start()
        try {
            block("http://127.0.0.1:${server.address.port}")
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun createAndWaitFromKotlin() = withServer(
        201 to """{"job_id":"j-1"}""",
        200 to """{"id":"j-1","status":"Completed","s3_url":"https://files.example/v.mp4"}""",
    ) { baseUrl ->
        val tornado = TornadoClient.builder()
            .apiKey("tk_test_kotlin")
            .baseUrl(baseUrl)
            .build()

        val created = tornado.createJob(
            CreateJobRequest.builder("https://www.youtube.com/watch?v=dQw4w9WgXcQ")
                .format("mp4")
                .maxResolution("1080")
                .build()
        )
        val job = tornado.waitForJob(created.jobId, WaitOptions.of(Duration.ofMillis(10), Duration.ofSeconds(5)))

        // Record components read as Kotlin properties.
        assertEquals(JobStatus.COMPLETED, job.status)
        assertEquals("https://files.example/v.mp4", job.s3Url)
        assertNull(job.error)
        assertTrue(job.isTerminal)
    }

    @Test
    fun typedErrorsFromKotlin() = withServer(
        429 to """{"error":"rate_limit_exceeded","retry_after":120}""",
    ) { baseUrl ->
        val tornado = TornadoClient.builder().apiKey("tk_test_kotlin").baseUrl(baseUrl).build()

        val error = runCatching { tornado.listJobs(ListJobsParams.builder().status(JobStatus.FAILED).build()) }
            .exceptionOrNull()

        when (error) {
            is RateLimitException -> {
                assertEquals(429, error.statusCode)
                assertEquals("rate_limit_exceeded", error.errorCode)
                assertEquals(Duration.ofSeconds(120), error.retryAfter)
            }
            else -> throw AssertionError("expected RateLimitException, got $error")
        }
    }

    @Test
    fun webhooksFromKotlin() {
        val event = TornadoWebhooks.parseEvent("""{"type":"job_completed","job_id":"j","key":"videos/a.mp4"}""")
        val label = when (event.eventType()) {
            WebhookEventType.JOB_COMPLETED -> "done ${event.key}"
            else -> "other"
        }
        assertEquals("done videos/a.mp4", label)
        assertTrue(TornadoWebhooks.verifyKey("k", "k"))
    }
}
