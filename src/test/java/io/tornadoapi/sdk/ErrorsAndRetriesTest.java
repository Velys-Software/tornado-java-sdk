package io.tornadoapi.sdk;

import io.tornadoapi.sdk.model.BulkJobRequest;
import io.tornadoapi.sdk.model.CancelJobResponse;
import io.tornadoapi.sdk.model.CreateJobResponse;
import io.tornadoapi.sdk.model.InlineStorage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ErrorsAndRetriesTest {
    private MockServer server;
    private FakeTicker ticker;
    private TornadoClient client;

    @BeforeEach
    void setUp() {
        server = MockServer.start();
        ticker = new FakeTicker();
        client = server.clientBuilder(ticker).build();
    }

    @AfterEach
    void tearDown() {
        server.close();
    }

    // ----- typed errors -----------------------------------------------------------------------

    @Test
    void badRequestCarriesStatusCodeAndMessage() {
        server.reply(400, "{\"error\":\"Invalid resolution '4k'\"}");

        BadRequestException e = assertThrows(BadRequestException.class, () -> client.createJob("https://youtube.com/watch?v=x"));

        assertEquals(400, e.getStatusCode());
        assertEquals("Invalid resolution '4k'", e.getErrorCode());
        assertNull(e.getApiMessage());
        assertEquals("HTTP 400 Invalid resolution '4k'", e.getMessage());
        assertEquals(1, server.requests().size());
    }

    @Test
    void permissionDeniedWithStableCodeAndExtraFields() {
        server.reply(403, "{\"error\":\"budget_paused\",\"message\":\"Monthly budget reached.\","
                + "\"billing_url\":\"https://dash.tornadoapi.io/dashboard/billing\"}");

        PermissionDeniedException e = assertThrows(PermissionDeniedException.class, () -> client.getUsage());

        assertEquals("budget_paused", e.getErrorCode());
        assertEquals("Monthly budget reached.", e.getApiMessage());
        assertEquals("https://dash.tornadoapi.io/dashboard/billing", e.getBodyJson().get("billing_url").asText());
        assertEquals("HTTP 403 budget_paused: Monthly budget reached.", e.getMessage());
    }

    @Test
    void cloudflarePlainText403IsKeptAsMessage() {
        server.reply(403, "error code: 1010", Map.of("Content-Type", "text/plain"));

        PermissionDeniedException e = assertThrows(PermissionDeniedException.class, () -> client.getUsage());

        assertNull(e.getErrorCode());
        assertEquals("error code: 1010", e.getApiMessage());
        assertNull(e.getBodyJson());
    }

    @Test
    void plainTextStartingWithANumberIsNotMistakenForJson() {
        server.reply(413, "413 Payload Too Large", Map.of("Content-Type", "text/plain"));

        BadRequestException e = assertThrows(BadRequestException.class, () -> client.createJob("https://youtube.com/watch?v=x"));

        assertEquals(413, e.getStatusCode());
        assertEquals("413 Payload Too Large", e.getApiMessage());
    }

    @Test
    void unauthorizedWithEmptyBody() {
        server.reply(401, "");

        AuthenticationException e = assertThrows(AuthenticationException.class, () -> client.getUsage());

        assertEquals(401, e.getStatusCode());
        assertNull(e.getErrorCode());
        assertEquals("", e.getBody());
        assertEquals("HTTP 401", e.getMessage());
    }

    @Test
    void notFoundWithJsonNullBody() {
        server.reply(404, "null");

        NotFoundException e = assertThrows(NotFoundException.class, () -> client.getJob("missing"));

        assertNull(e.getErrorCode());
        assertNull(e.getBodyJson());
        assertEquals(1, server.requests().size());
    }

    @Test
    void conflictAndOtherStatuses() {
        server.reply(409, "{\"error\":\"The stored object is not proven to belong to this job; it was not deleted\"}");
        server.reply(302, "", Map.of("Location", "https://elsewhere.example/steal"));

        assertInstanceOf(ConflictException.class, assertThrows(TornadoApiException.class, () -> client.deleteJobFile("j")));
        TornadoApiException redirect = assertThrows(TornadoApiException.class, () -> client.getUsage());
        assertEquals(302, redirect.getStatusCode());
        // The redirect is not followed: the key is never sent to another host.
        assertEquals(2, server.requests().size());
    }

    // ----- retries ----------------------------------------------------------------------------

    @Test
    void retriesRateLimitRespectingRetryAfterHeader() {
        server.reply(429, "{\"error\":\"rate_limit_exceeded\",\"retry_after\":1}", Map.of("Retry-After", "2"));
        server.reply(200, "{\"client_name\":\"x\",\"usage_count\":1,\"storage_usage_gb\":0.0}");

        client.getUsage();

        assertEquals(2, server.requests().size());
        assertEquals(List.of(Duration.ofSeconds(2)), ticker.sleeps());
    }

    @Test
    void retryAfterFromJsonBodyWhenHeaderMissing() {
        server.reply(503, "{\"error\":\"Service is draining, try another node\",\"retry_after\":30}");
        server.reply(201, "{\"job_id\":\"j\"}");

        CreateJobResponse r = client.createJob("https://youtube.com/watch?v=x");

        assertEquals("j", r.jobId());
        assertEquals(List.of(Duration.ofSeconds(30)), ticker.sleeps());
    }

    @Test
    void retryAfterAsHttpDate() {
        String date = DateTimeFormatter.RFC_1123_DATE_TIME.format(ticker.now().plusSeconds(7).atZone(ZoneOffset.UTC));
        server.reply(429, "{\"error\":\"Server is at capacity, please retry later\"}", Map.of("Retry-After", date));
        server.reply(200, "{\"id\":\"j\",\"status\":\"Pending\"}");

        client.getJob("j");

        assertEquals(1, ticker.sleeps().size());
        Duration slept = ticker.sleeps().get(0);
        assertTrue(slept.compareTo(Duration.ofSeconds(6)) >= 0 && slept.compareTo(Duration.ofSeconds(7)) <= 0, slept.toString());
    }

    @Test
    void serverErrorsUseIncreasingBackoffThenGiveUp() {
        for (int i = 0; i < 4; i++) {
            server.reply(502, "{\"error\":\"Unable to determine video dimensions from YouTube, please retry\"}");
        }

        ServerException e = assertThrows(ServerException.class, () -> client.isShort("https://youtube.com/watch?v=x"));

        assertEquals(502, e.getStatusCode());
        assertEquals(4, server.requests().size());
        List<Duration> sleeps = ticker.sleeps();
        assertEquals(3, sleeps.size());
        assertBetween(sleeps.get(0), 500, 600);
        assertBetween(sleeps.get(1), 1000, 1200);
        assertBetween(sleeps.get(2), 2000, 2400);
    }

    @Test
    void jobCreationIsNotRetriedOn5xxWithoutRetryAdvice() {
        server.reply(500, "{\"error\":\"internal_error\"}");
        server.reply(503, "{\"error\":\"billing_status_unavailable\"}");
        server.reply(504, "{\"error\":\"Spotify show extraction timed out.\"}");
        server.reply(201, "{\"job_id\":\"must-not-be-reached\"}");

        assertThrows(ServerException.class, () -> client.createJob("https://youtube.com/watch?v=x"));
        assertThrows(ServerException.class, () -> client.createBulkJobs(
                BulkJobRequest.builder().addJob("https://youtube.com/watch?v=y").build()));
        assertThrows(ServerException.class, () -> client.retryJob("j"));

        // One request per call: a blind resend could create a duplicate job.
        assertEquals(3, server.requests().size());
        assertTrue(ticker.sleeps().isEmpty());
    }

    @Test
    void jobCreationIsNotResentAfterAGatewayErrorEvenWithRetryAdvice() {
        server.reply(504, "{\"error\":\"gateway timeout\"}", Map.of("Retry-After", "1"));
        server.reply(201, "{\"job_id\":\"duplicate\"}");

        // The gateway gave up waiting: the API may have created the job.
        ServerException e = assertThrows(ServerException.class, () -> client.createJob("https://youtube.com/watch?v=x"));

        assertEquals(Duration.ofSeconds(1), e.getRetryAfter());
        assertEquals(1, server.requests().size());
    }

    @Test
    void readsAreRetriedOn5xxWithoutRetryAdvice() {
        server.reply(500, "{\"error\":\"Database query failed\"}");
        server.reply(200, "{\"jobs\":[],\"total\":0}");

        client.listJobs();

        assertEquals(2, server.requests().size());
        assertEquals(1, ticker.sleeps().size());
    }

    @Test
    void createJobIsRetriedOnRateLimit() {
        server.reply(429, "{\"error\":\"rate_limit_exceeded\"}", Map.of("Retry-After", "1"));
        server.reply(201, "{\"job_id\":\"j\"}");

        assertEquals("j", client.createJob("https://youtube.com/watch?v=x").jobId());
        assertEquals(List.of(Duration.ofSeconds(1)), ticker.sleeps());
    }

    @Test
    void retryAfterLongerThanMaxRetryDelayIsNotShortened() {
        server.reply(429, "{\"error\":\"Server is at capacity, please retry later\",\"queue_depth\":5000,\"retry_after\":120}");

        RateLimitException e = assertThrows(RateLimitException.class, () -> client.getUsage());

        assertEquals(Duration.ofSeconds(120), e.getRetryAfter());
        assertEquals(1, server.requests().size());
        assertTrue(ticker.sleeps().isEmpty());
    }

    @Test
    void maxRetriesZeroDisablesRetries() {
        TornadoClient noRetry = server.clientBuilder(ticker).maxRetries(0).build();
        server.reply(503, "{\"error\":\"rate_limiter_unavailable\"}", Map.of("Retry-After", "1"));

        assertThrows(ServerException.class, noRetry::getUsage);
        assertEquals(1, server.requests().size());
    }

    @Test
    void notImplementedIsNotRetried() {
        server.reply(501, "");

        assertThrows(ServerException.class, () -> client.getUsage());
        assertEquals(1, server.requests().size());
    }

    @Test
    void clientErrorsAreNotRetried() {
        server.reply(422, "missing field `url`", Map.of("Content-Type", "text/plain"));

        BadRequestException e = assertThrows(BadRequestException.class, () -> client.getMetadata("https://youtube.com/watch?v=x"));
        assertEquals("missing field `url`", e.getApiMessage());
        assertEquals(1, server.requests().size());
    }

    // ----- requests that an earlier attempt may have carried out --------------------------------

    private static final String ALREADY_FINISHED = "{\"error\":\"Job cannot be cancelled (already finished)\"}";

    @Test
    void cancelWhoseAnswerStalledIsRecognizedAsDone() {
        TornadoClient fast = server.clientBuilder(ticker).requestTimeout(Duration.ofMillis(500)).build();
        server.replyCut(200, 5000);
        server.reply(400, ALREADY_FINISHED);
        server.reply(200, "{\"id\":\"j\",\"status\":\"Cancelled\"}");

        CancelJobResponse cancelled = fast.cancelJob("j");

        assertEquals("j", cancelled.jobId());
        assertEquals("cancelled", cancelled.status());
        assertEquals(List.of("DELETE", "DELETE", "GET"), methods());
    }

    @Test
    void cancelAfterAnAmbiguousFailureStillReportsAJobThatEndedAnotherWay() {
        server.reply(502, "");
        server.reply(400, ALREADY_FINISHED);
        server.reply(200, "{\"id\":\"j\",\"status\":\"Completed\"}");

        BadRequestException e = assertThrows(BadRequestException.class, () -> client.cancelJob("j"));

        assertEquals("Job cannot be cancelled (already finished)", e.getErrorCode());
        assertEquals(List.of("DELETE", "DELETE", "GET"), methods());
    }

    @Test
    void cancelRefusalIsThrownWhenTheJobCannotBeRead() {
        server.reply(502, "");
        server.reply(400, ALREADY_FINISHED);
        server.reply(404, "null");

        assertThrows(BadRequestException.class, () -> client.cancelJob("j"));
    }

    @Test
    void cancelRefusedWithoutAnAmbiguousFailureIsNotReadAgain() {
        server.reply(429, "", Map.of("Retry-After", "1"));
        server.reply(400, ALREADY_FINISHED);

        assertThrows(BadRequestException.class, () -> client.cancelJob("j"));

        assertEquals(List.of("DELETE", "DELETE"), methods());
    }

    @Test
    void deleteFileReportsTheFirstFailureInsteadOfAMissingFile() {
        String noFile = "{\"error\":\"Job has no file to delete\"}";
        server.reply(504, "{\"error\":\"Storage delete timed out\"}").reply(400, noFile);
        server.replyCut(200, 0).reply(400, noFile);
        server.reply(400, noFile);
        InlineStorage storage = InlineStorage.s3("https://s3.example.com", "bucket", "auto", "AK", "SK");

        assertEquals(504, assertThrows(ServerException.class, () -> client.deleteJobFile("j")).getStatusCode());
        assertThrows(TornadoConnectionException.class, () -> client.deleteJobFile("j", storage));
        assertThrows(BadRequestException.class, () -> client.deleteJobFile("j"));
        assertEquals(5, server.requests().size());
    }

    @Test
    void confirmedCreationIsNeverResentAndSaysThatTheIdIsLost() {
        TornadoClient fast = server.clientBuilder(ticker).requestTimeout(Duration.ofMillis(500)).build();
        server.replyCut(201, 0).replyCut(201, 5000).reply(201, "<html>");

        TornadoException cut = assertThrows(TornadoConnectionException.class, () -> fast.createJob("https://youtube.com/watch?v=x"));
        TornadoException stalled = assertThrows(TornadoTimeoutException.class, () -> fast.retryJob("j"));
        TornadoException unreadable = assertThrows(TornadoException.class, () -> fast.createBulkJobs(
                BulkJobRequest.builder().addJob("https://youtube.com/watch?v=y").build()));

        for (TornadoException e : List.of(cut, stalled, unreadable)) {
            assertTrue(e.getMessage().contains("was created but its ID was lost"), e.getMessage());
        }
        assertEquals(3, server.requests().size());
    }

    @Test
    void creationWithoutAnAnswerDoesNotClaimThatTheJobExists() {
        server.replyCut(502, 0);

        TornadoException e = assertThrows(TornadoConnectionException.class, () -> client.createJob("https://youtube.com/watch?v=x"));

        assertFalse(e.getMessage().contains("was created"), e.getMessage());
        assertEquals(1, server.requests().size());
    }

    private List<String> methods() {
        return server.requests().stream().map(MockServer.Recorded::method).toList();
    }

    // ----- network errors and timeouts --------------------------------------------------------

    @Test
    void connectionErrorsAreRetriedForReadsOnly() throws Exception {
        int closedPort;
        try (ServerSocket s = new ServerSocket(0)) {
            closedPort = s.getLocalPort();
        }
        TornadoClient offline = TornadoClient.builder()
                .apiKey(MockServer.TEST_KEY)
                .baseUrl("http://127.0.0.1:" + closedPort)
                .ticker(ticker)
                .build();

        TornadoConnectionException read = assertThrows(TornadoConnectionException.class, () -> offline.getJob("j"));
        assertEquals(3, ticker.sleeps().size());
        assertTrue(read.getMessage().startsWith("GET /jobs/j failed"), read.getMessage());

        assertThrows(TornadoConnectionException.class, () -> offline.createJob("https://youtube.com/watch?v=x"));
        assertEquals(3, ticker.sleeps().size(), "job creation must not be resent after a network error");
    }

    @Test
    void requestTimeoutIsConfigurable() {
        TornadoClient fast = server.clientBuilder(ticker).requestTimeout(Duration.ofMillis(300)).maxRetries(0).build();
        server.reply(200, "{\"id\":\"j\",\"status\":\"Pending\"}", Map.of(), 3000);

        TornadoTimeoutException e = assertThrows(TornadoTimeoutException.class, () -> fast.getJob("j"));

        assertTrue(e.getMessage().contains("timed out"), e.getMessage());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "HTTP/1.1 200 OK\r\nContent-Length: 500\r\n\r\n{\"id\":"})
    void requestTimeoutCoversAResponseThatStalls(String received) throws Exception {
        CountDownLatch closedByClient = new CountDownLatch(1);
        try (ServerSocket stalling = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            Thread serving = new Thread(() -> {
                try (Socket s = stalling.accept()) {
                    s.getInputStream().read();
                    s.getOutputStream().write(received.getBytes(StandardCharsets.US_ASCII));
                    s.getOutputStream().flush();
                    while (s.getInputStream().read() != -1) {
                        // drain the request until the client closes the connection
                    }
                } catch (IOException ignored) {
                    // a reset is a close too
                }
                closedByClient.countDown();
            });
            serving.setDaemon(true);
            serving.start();
            TornadoClient fast = TornadoClient.builder().apiKey(MockServer.TEST_KEY)
                    .baseUrl("http://127.0.0.1:" + stalling.getLocalPort())
                    .requestTimeout(Duration.ofMillis(300)).maxRetries(0).ticker(ticker).build();

            TornadoTimeoutException e = assertTimeoutPreemptively(Duration.ofSeconds(5),
                    () -> assertThrows(TornadoTimeoutException.class, () -> fast.getJob("j")));

            assertTrue(e.getMessage().contains("timed out"), e.getMessage());
            assertTrue(closedByClient.await(5, TimeUnit.SECONDS), "the stalled connection must be closed");
        }
    }

    @Test
    void interruptionStopsARequestAndKeepsTheInterruptFlag() {
        server.reply(200, "{\"id\":\"j\",\"status\":\"Pending\"}", Map.of(), 3000);
        Thread.currentThread().interrupt();
        try {
            assertThrows(TornadoException.class, () -> client.getJob("j"));
            assertTrue(Thread.currentThread().isInterrupted());
        } finally {
            Thread.interrupted();
        }
        assertTrue(ticker.sleeps().isEmpty());
    }

    @Test
    void successfulResponseWithUnexpectedBody() {
        server.reply(200, "");
        server.reply(200, "not json");

        assertThrows(TornadoException.class, () -> client.getUsage());
        TornadoException e = assertThrows(TornadoException.class, () -> client.getUsage());
        assertNotNull(e.getMessage());
    }

    @Test
    void builderValidation() {
        assertThrows(IllegalArgumentException.class, () -> TornadoClient.builder().build());
        assertThrows(IllegalArgumentException.class, () -> TornadoClient.builder().apiKey("  ").build());
        assertThrows(IllegalArgumentException.class, () -> TornadoClient.builder().baseUrl("ftp://x"));
        assertThrows(IllegalArgumentException.class, () -> TornadoClient.builder().maxRetries(-1));
        assertThrows(IllegalArgumentException.class, () -> TornadoClient.builder().requestTimeout(Duration.ZERO));
        TornadoClient c = TornadoClient.builder().apiKey("k").baseUrl("https://api.example.test///").build();
        assertEquals("https://api.example.test", c.baseUrl());
        assertEquals(TornadoClient.DEFAULT_BASE_URL, TornadoClient.create("k").baseUrl());
    }

    private static void assertBetween(Duration d, long minMillis, long maxMillis) {
        assertTrue(d.toMillis() >= minMillis && d.toMillis() <= maxMillis, d + " not in [" + minMillis + ", " + maxMillis + "] ms");
    }
}
