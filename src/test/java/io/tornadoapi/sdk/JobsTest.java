package io.tornadoapi.sdk;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.tornadoapi.sdk.model.BatchStatus;
import io.tornadoapi.sdk.model.BulkJobRequest;
import io.tornadoapi.sdk.model.CancelJobResponse;
import io.tornadoapi.sdk.model.Clip;
import io.tornadoapi.sdk.model.ContentNotice;
import io.tornadoapi.sdk.model.CreateJobRequest;
import io.tornadoapi.sdk.model.CreateJobResponse;
import io.tornadoapi.sdk.model.DeleteFileResponse;
import io.tornadoapi.sdk.model.InlineStorage;
import io.tornadoapi.sdk.model.Job;
import io.tornadoapi.sdk.model.JobList;
import io.tornadoapi.sdk.model.JobStatus;
import io.tornadoapi.sdk.model.ListJobsParams;
import io.tornadoapi.sdk.model.RetryJobResponse;
import io.tornadoapi.sdk.model.StorageProvider;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JobsTest {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String JOB_ID = "550e8400-e29b-41d4-a716-446655440000";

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

    @Test
    void createJobSendsDocumentedFieldsAndHeaders() throws Exception {
        server.reply(201, "{\"job_id\":\"" + JOB_ID + "\"}");

        CreateJobResponse response = client.createJob(CreateJobRequest
                .builder("https://www.youtube.com/watch?v=dQw4w9WgXcQ")
                .format("mkv")
                .videoCodec("h265")
                .audioCodec("opus")
                .audioBitrate("256k")
                .videoQuality(20)
                .filename("my-video")
                .folder("music-videos")
                .webhookUrl("https://example.com/webhook")
                .audioOnly(false)
                .maxResolution("720")
                .qualityPreset("high")
                .clips(Clip.of("00:00:10", "00:00:20"), Clip.of("90", "120"))
                .enableProgressWebhook(true)
                .storageProvider(StorageProvider.GCS)
                .build());

        assertEquals(JOB_ID, response.jobId());
        assertFalse(response.isBatch());
        assertEquals(List.of(JOB_ID), response.allJobIds());

        MockServer.Recorded req = server.lastRequest();
        assertEquals("POST", req.method());
        assertEquals("/jobs", req.path());
        assertEquals(MockServer.TEST_KEY, req.header("x-api-key"));
        assertEquals(TornadoClient.USER_AGENT, req.header("User-Agent"));
        assertEquals("application/json", req.header("Content-Type"));

        JsonNode body = JSON.readTree(req.body());
        assertEquals("https://www.youtube.com/watch?v=dQw4w9WgXcQ", body.get("url").asText());
        assertEquals("mkv", body.get("format").asText());
        assertEquals("h265", body.get("video_codec").asText());
        assertEquals("opus", body.get("audio_codec").asText());
        assertEquals("256k", body.get("audio_bitrate").asText());
        assertEquals(20, body.get("video_quality").asInt());
        assertEquals("my-video", body.get("filename").asText());
        assertEquals("music-videos", body.get("folder").asText());
        assertEquals("https://example.com/webhook", body.get("webhook_url").asText());
        assertFalse(body.get("audio_only").asBoolean());
        assertEquals("720", body.get("max_resolution").asText());
        assertEquals("high", body.get("quality_preset").asText());
        assertEquals(2, body.get("clips").size());
        assertEquals("90", body.get("clips").get(1).get("clip_start").asText());
        assertEquals("120", body.get("clips").get(1).get("clip_end").asText());
        assertTrue(body.get("enable_progress_webhook").asBoolean());
        assertEquals("gcs", body.get("storage_provider").asText());
        assertFalse(body.has("storage"));
        assertFalse(body.has("cookies"));
        assertFalse(body.has("paused"));
    }

    @Test
    void createJobWithOnlyUrlSendsOnlyUrl() throws Exception {
        server.reply(201, "{\"job_id\":\"" + JOB_ID + "\"}");

        client.createJob("https://www.youtube.com/watch?v=dQw4w9WgXcQ");

        JsonNode body = JSON.readTree(server.lastRequest().body());
        assertEquals(1, body.size());
        assertEquals("https://www.youtube.com/watch?v=dQw4w9WgXcQ", body.get("url").asText());
    }

    @Test
    void createJobSendsInlineStorageAndCookies() throws Exception {
        server.reply(201, "{\"job_id\":\"" + JOB_ID + "\"}");

        client.createJob(CreateJobRequest.builder("https://www.youtube.com/watch?v=VIDEO_ID")
                .storage(InlineStorage.s3("https://s3.us-east-1.amazonaws.com", "my-videos", "us-east-1",
                        "AKIAEXAMPLE", "secretEXAMPLE").withFolderPrefix("downloads/").withBaseFolder("videos"))
                .cookies("# Netscape HTTP Cookie File\n.youtube.com\tTRUE\t/\tTRUE\t0\tSID\tabc")
                .build());

        JsonNode body = JSON.readTree(server.lastRequest().body());
        JsonNode storage = body.get("storage");
        assertEquals("s3", storage.get("provider").asText());
        assertEquals("https://s3.us-east-1.amazonaws.com", storage.get("endpoint").asText());
        assertEquals("my-videos", storage.get("bucket").asText());
        assertEquals("us-east-1", storage.get("region").asText());
        assertEquals("AKIAEXAMPLE", storage.get("access_key").asText());
        assertEquals("secretEXAMPLE", storage.get("secret_key").asText());
        assertEquals("downloads/", storage.get("folder_prefix").asText());
        assertEquals("videos", storage.get("base_folder").asText());
        assertTrue(body.get("cookies").asText().contains("SID"));
    }

    @Test
    void createJobParsesSpotifyShowBatch() {
        server.reply(201, "{\"batch_id\":\"b-1\",\"total_episodes\":2,\"paused\":true,"
                + "\"episodes\":[{\"job_id\":\"uuid-1\",\"url\":\"https://open.spotify.com/episode/abc\",\"title\":\"Episode 1\"},"
                + "{\"job_id\":\"uuid-2\",\"url\":\"https://open.spotify.com/episode/def\",\"title\":\"Episode 2\","
                + "\"description\":\"A deep dive\",\"release_date\":\"2024-01-22\"}],"
                + "\"episode_jobs\":[\"uuid-1\",\"uuid-2\"]}");

        CreateJobResponse r = client.createJob(CreateJobRequest.builder("https://open.spotify.com/show/x").paused(true).build());

        assertTrue(r.isBatch());
        assertNull(r.jobId());
        assertEquals("b-1", r.batchId());
        assertEquals(2, r.totalEpisodes());
        assertTrue(r.paused());
        assertEquals(2, r.episodes().size());
        assertEquals("Episode 2", r.episodes().get(1).title());
        assertEquals("2024-01-22", r.episodes().get(1).releaseDate());
        assertEquals(List.of("uuid-1", "uuid-2"), r.allJobIds());
    }

    @Test
    void createJobParsesChannelBatch() {
        server.reply(201, "{\"batch_id\":\"b-2\",\"total_videos\":3,\"video_jobs\":[\"j1\",\"j2\",\"j3\"],"
                + "\"channel_id\":\"UCHnyfMqiRRG1u-2MsSQLbXA\",\"playlist_id\":\"UUHnyfMqiRRG1u-2MsSQLbXA\"}");

        CreateJobResponse r = client.createJob("https://www.youtube.com/@veritasium");

        assertTrue(r.isBatch());
        assertEquals(3, r.totalVideos());
        assertEquals(List.of("j1", "j2", "j3"), r.allJobIds());
        assertEquals("UCHnyfMqiRRG1u-2MsSQLbXA", r.channelId());
        assertEquals("UUHnyfMqiRRG1u-2MsSQLbXA", r.playlistId());
    }

    @Test
    void getJobParsesCompletedJob() {
        server.reply(200, "{\"id\":\"" + JOB_ID + "\",\"url\":\"https://youtube.com/watch?v=dQw4w9WgXcQ\","
                + "\"status\":\"Completed\",\"s3_url\":\"https://cdn.example.com/videos/video.mp4?X-Amz-Algorithm=x\","
                + "\"subtitle_url\":null,\"error\":null,\"step\":\"Finished\",\"title\":\"Rick Astley\","
                + "\"release_date\":\"2009-10-25T00:00:00Z\",\"folder\":\"music-videos\",\"download_speed_mbps\":45.2,"
                + "\"total_duration_ms\":8050,\"file_size\":52428800,\"native_video_codec\":\"avc1\","
                + "\"download_strategy\":\"native\",\"requested_quality\":\"best\",\"actual_quality\":\"1080p\","
                + "\"webhook_status\":\"delivered\",\"created_at\":1705507200000,\"finished_at\":1705507260000,"
                + "\"format\":\"mp4\",\"video_quality\":23,\"audio_only\":false,"
                + "\"clip_files\":[{\"clip_start\":\"10\",\"clip_end\":\"20\",\"s3_key\":\"videos/a.mp4\","
                + "\"s3_url\":\"https://cdn.example.com/a.mp4\",\"file_size\":1000}],"
                + "\"some_future_field\":{\"x\":1}}");

        Job job = client.getJob(JOB_ID);

        assertEquals("/jobs/" + JOB_ID, server.lastRequest().path());
        assertEquals("GET", server.lastRequest().method());
        assertNull(server.lastRequest().header("Content-Type"));
        assertEquals(JobStatus.COMPLETED, job.status());
        assertTrue(job.isTerminal());
        assertTrue(job.isCompleted());
        assertEquals("https://cdn.example.com/videos/video.mp4?X-Amz-Algorithm=x", job.s3Url());
        assertEquals("Finished", job.step());
        assertEquals(45.2, job.downloadSpeedMbps());
        assertEquals(52428800L, job.fileSize());
        assertEquals("1080p", job.actualQuality());
        assertEquals(1705507260000L, job.finishedAt());
        assertEquals(23, job.videoQuality());
        assertFalse(job.audioOnly());
        assertEquals(1, job.clipFiles().size());
        assertEquals("videos/a.mp4", job.clipFiles().get(0).s3Key());
        assertNull(job.subtitleUrl());
        assertNull(job.failure());
    }

    @Test
    void getJobParsesNoticesAndWebhookDelivery() {
        server.reply(200, "{\"id\":\"j\",\"status\":\"Completed\",\"reencoding_notice\":\"paid plan\","
                + "\"content_notice\":{\"code\":\"beginning_unavailable\",\"message\":\"The file starts later.\","
                + "\"estimated_start_seconds\":33037.998,\"first_served_segment\":16519,\"delivered_seconds\":9862.002,"
                + "\"source_duration_seconds\":42900},\"webhook_status\":\"failed\",\"webhook_attempts\":3,"
                + "\"webhook_last_error\":\"HTTP 500\"}");

        Job job = client.getJob("j");

        assertEquals(new ContentNotice("beginning_unavailable", "The file starts later.", 33037.998, 16519L, 9862.002, 42900L),
                job.contentNotice());
        assertEquals("paid plan", job.reencodingNotice());
        assertEquals(3, job.webhookAttempts());
        assertEquals("HTTP 500", job.webhookLastError());
    }

    @Test
    void creationResponsesCarryTheReencodingNotice() {
        server.reply(201, "{\"job_id\":\"j\",\"reencoding_notice\":\"single\"}");
        server.reply(201, "{\"batch_id\":\"b\",\"video_jobs\":[\"j\"],\"reencoding_notice\":\"batch\"}");
        server.reply(201, "{\"batch_id\":\"b\",\"total_jobs\":1,\"job_ids\":[\"j\"],\"reencoding_notice\":\"bulk\"}");
        server.reply(201, "{\"job_id\":\"j2\",\"original_job_id\":\"j\",\"reencoding_notice\":\"retry\"}");

        assertEquals("single", client.createJob("https://youtube.com/watch?v=x").reencodingNotice());
        assertEquals("batch", client.createJob("https://youtube.com/playlist?list=PLx").reencodingNotice());
        assertEquals("bulk", client.createBulkJobs(
                BulkJobRequest.builder().addJob("https://youtube.com/watch?v=x").build()).reencodingNotice());
        assertEquals("retry", client.retryJob("j").reencodingNotice());
    }

    @Test
    void getJobParsesWarningWithTypedFailure() {
        server.reply(200, "{\"id\":\"" + JOB_ID + "\",\"url\":\"https://youtube.com/watch?v=x\",\"status\":\"Warning\","
                + "\"error\":\"This video is geo-restricted\",\"error_type\":\"warning\",\"failure_kind\":\"geo_blocked\","
                + "\"failure\":{\"kind\":\"geo_blocked\",\"message\":\"This video is geo-restricted\","
                + "\"allowed_countries\":[\"US\",\"CA\"],\"detected_by\":\"precheck\"},\"step\":\"Warning\"}");

        Job job = client.getJob(JOB_ID);

        assertEquals(JobStatus.WARNING, job.status());
        assertTrue(job.isTerminal());
        assertEquals("geo_blocked", job.failureKind());
        assertEquals(List.of("US", "CA"), job.failure().allowedCountries());
        assertEquals(List.of(), job.failure().blockedCountries());
        assertEquals("precheck", job.failure().detectedBy());
    }

    @Test
    void unknownStatusMapsToUnknownAndIsNotTerminal() {
        server.reply(200, "{\"id\":\"" + JOB_ID + "\",\"status\":\"Teleporting\"}");

        Job job = client.getJob(JOB_ID);

        assertEquals(JobStatus.UNKNOWN, job.status());
        assertFalse(job.isTerminal());
    }

    @Test
    void everyDocumentedStatusIsParsed() {
        String[] values = {"Pending", "Processing", "Completed", "Failed", "Warning", "Skipped", "Cancelled", "CancelledByAdmin"};
        boolean[] terminal = {false, false, true, true, true, true, true, true};
        for (int i = 0; i < values.length; i++) {
            JobStatus s = JobStatus.fromApiValue(values[i]);
            assertEquals(values[i], s.apiValue());
            assertEquals(terminal[i], s.isTerminal(), values[i]);
        }
        assertEquals("cancelled_by_admin", JobStatus.CANCELLED_BY_ADMIN.filterValue());
    }

    @Test
    void listJobsSendsQueryAndParsesPage() {
        server.reply(200, "{\"jobs\":[{\"id\":\"a\",\"url\":\"u\",\"status\":\"Completed\",\"s3_key\":\"videos/my-video.mp4\","
                + "\"error\":null,\"error_type\":null,\"step\":\"Finished\",\"created_at\":1,\"finished_at\":2,\"file_size\":3},"
                + "{\"id\":\"b\",\"url\":\"u2\",\"status\":\"Processing\",\"s3_key\":null,\"finished_at\":null,\"file_size\":null}],"
                + "\"total\":142,\"limit\":50,\"offset\":100}");

        JobList page = client.listJobs(ListJobsParams.builder().limit(50).offset(100).status(JobStatus.CANCELLED_BY_ADMIN).build());

        MockServer.Recorded req = server.lastRequest();
        assertEquals("/jobs", req.path());
        assertEquals("limit=50&offset=100&status=cancelled_by_admin", req.rawQuery());
        assertEquals(142L, page.total());
        assertEquals(2, page.jobs().size());
        assertEquals("videos/my-video.mp4", page.jobs().get(0).s3Key());
        assertEquals(JobStatus.PROCESSING, page.jobs().get(1).status());
        assertNull(page.jobs().get(1).fileSize());
    }

    @Test
    void listJobsWithoutParamsSendsNoQuery() {
        server.reply(200, "{\"jobs\":[],\"total\":0,\"limit\":20,\"offset\":0}");

        JobList page = client.listJobs();

        assertNull(server.lastRequest().rawQuery());
        assertTrue(page.jobs().isEmpty());
    }

    @Test
    void listJobsParamsRejectInvalidValues() {
        assertThrows(IllegalArgumentException.class, () -> ListJobsParams.builder().limit(0));
        assertThrows(IllegalArgumentException.class, () -> ListJobsParams.builder().offset(-1));
        assertThrows(IllegalArgumentException.class, () -> ListJobsParams.builder().status(JobStatus.UNKNOWN));
    }

    @Test
    void cancelRetryAndDeleteFile() throws Exception {
        server.reply(200, "{\"message\":\"Cancellation requested\",\"job_id\":\"" + JOB_ID + "\",\"status\":\"cancelling\"}");
        server.reply(201, "{\"job_id\":\"new-id\",\"original_job_id\":\"" + JOB_ID + "\",\"message\":\"Job re-queued successfully\"}");
        server.reply(200, "{\"message\":\"File deleted successfully\",\"job_id\":\"" + JOB_ID + "\",\"deleted_key\":\"videos/my-video.mp4\"}");
        server.reply(200, "{\"message\":\"Clips deleted successfully\",\"job_id\":\"" + JOB_ID + "\",\"deleted_files\":2}");

        CancelJobResponse cancel = client.cancelJob(JOB_ID);
        assertTrue(cancel.isCancelling());
        assertEquals("DELETE", server.lastRequest().method());
        assertEquals("/jobs/" + JOB_ID, server.lastRequest().path());

        RetryJobResponse retry = client.retryJob(JOB_ID);
        assertEquals("new-id", retry.jobId());
        assertEquals(JOB_ID, retry.originalJobId());
        assertEquals("POST", server.lastRequest().method());
        assertEquals("/jobs/" + JOB_ID + "/retry", server.lastRequest().path());
        assertEquals("", server.lastRequest().body());

        DeleteFileResponse deleted = client.deleteJobFile(JOB_ID);
        assertEquals("videos/my-video.mp4", deleted.deletedKey());
        assertEquals("/jobs/" + JOB_ID + "/file", server.lastRequest().path());
        assertEquals("", server.lastRequest().body());

        DeleteFileResponse clips = client.deleteJobFile(JOB_ID, InlineStorage.s3(
                "https://ACCOUNT.r2.cloudflarestorage.com", "bucket", "auto", "AK", "SK"));
        assertEquals(2, clips.deletedFiles());
        assertEquals("DELETE", server.lastRequest().method());
        JsonNode body = JSON.readTree(server.lastRequest().body());
        assertEquals("s3", body.get("storage").get("provider").asText());
        assertEquals("auto", body.get("storage").get("region").asText());
    }

    @Test
    void jobIdIsEncodedAsOnePathSegment() {
        server.reply(200, "{\"id\":\"x\",\"status\":\"Pending\"}");

        client.getJob("../usage?x=1");

        assertEquals("/jobs/..%2Fusage%3Fx%3D1", server.lastRequest().path());
        assertNull(server.lastRequest().rawQuery());
        assertThrows(IllegalArgumentException.class, () -> client.getJob(" "));
        assertThrows(NullPointerException.class, () -> client.getJob(null));
    }

    @Test
    void waitForJobPollsUntilTerminal() {
        server.reply(200, "{\"id\":\"j\",\"status\":\"Pending\",\"step\":\"Queued\"}");
        server.reply(200, "{\"id\":\"j\",\"status\":\"Processing\",\"step\":\"Downloading\"}");
        server.reply(200, "{\"id\":\"j\",\"status\":\"Completed\",\"step\":\"Finished\",\"s3_url\":\"https://x/y\"}");

        Job job = client.waitForJob("j", WaitOptions.of(Duration.ofSeconds(2), Duration.ofMinutes(1)));

        assertEquals(JobStatus.COMPLETED, job.status());
        assertEquals(3, server.requests().size());
        assertEquals(List.of(Duration.ofSeconds(2), Duration.ofSeconds(2)), ticker.sleeps());
    }

    @Test
    void waitForJobReturnsFailedJobWithoutThrowing() {
        server.reply(200, "{\"id\":\"j\",\"status\":\"Failed\",\"error\":\"Video unavailable\",\"error_type\":\"error\"}");

        Job job = client.waitForJob("j");

        assertEquals(JobStatus.FAILED, job.status());
        assertEquals("Video unavailable", job.error());
        assertTrue(ticker.sleeps().isEmpty());
    }

    @Test
    void waitForJobTimesOutWithLastJobAndDoesNotCancel() {
        for (int i = 0; i < 10; i++) {
            server.reply(200, "{\"id\":\"j\",\"status\":\"Processing\",\"step\":\"Downloading\"}");
        }

        TornadoWaitTimeoutException e = assertThrows(TornadoWaitTimeoutException.class,
                () -> client.waitForJob("j", WaitOptions.of(Duration.ofSeconds(1), Duration.ofMillis(2500))));

        assertEquals("j", e.getResourceId());
        assertEquals(Duration.ofMillis(2500), e.getTimeout());
        assertEquals(JobStatus.PROCESSING, e.getLastJob().status());
        assertTrue(e.getMessage().contains("Processing"));
        // Polls at t=0, 1, 2 and 2.5 s, the last sleep shortened to the remaining time.
        assertEquals(4, server.requests().size());
        assertEquals(List.of(Duration.ofSeconds(1), Duration.ofSeconds(1), Duration.ofMillis(500)), ticker.sleeps());
        assertTrue(server.requests().stream().allMatch(r -> r.method().equals("GET")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"job", "batch"})
    void waitDoesNotOutliveItsTimeoutOnRetries(String kind) {
        server.reply(200, "{\"id\":\"x\",\"status\":\"" + (kind.equals("job") ? "Processing" : "processing") + "\"}");
        for (int i = 0; i < 4; i++) {
            server.reply(503, "{\"error\":\"unavailable\",\"retry_after\":30}");
        }

        TornadoWaitTimeoutException e = assertThrows(TornadoWaitTimeoutException.class,
                () -> waitFor(kind, client, WaitOptions.of(Duration.ofSeconds(1), Duration.ofSeconds(5))));

        if (kind.equals("job")) {
            assertEquals(JobStatus.PROCESSING, e.getLastJob().status());
        } else {
            assertEquals(BatchStatus.PROCESSING, e.getLastBatch().status());
        }
        assertInstanceOf(ServerException.class, e.getCause());
        assertEquals(List.of(Duration.ofSeconds(1), Duration.ofSeconds(4)), ticker.sleeps());
        assertEquals(2, server.requests().size());
    }

    @ParameterizedTest
    @ValueSource(strings = {"job", "batch"})
    void waitDoesNotOutliveItsTimeoutOnAResponseThatStalls(String kind) {
        server.replyCut(200, 10_000);
        TornadoClient realClock = server.clientBuilder(ticker).ticker(Ticker.SYSTEM)
                .requestTimeout(Duration.ofSeconds(5)).build();

        TornadoWaitTimeoutException e = assertTimeoutPreemptively(Duration.ofSeconds(2),
                () -> assertThrows(TornadoWaitTimeoutException.class,
                        () -> waitFor(kind, realClock, WaitOptions.of(Duration.ofMillis(50), Duration.ofMillis(300)))));

        assertInstanceOf(TornadoTimeoutException.class, e.getCause());
        assertEquals(1, server.requests().size());
    }

    @Test
    void lastReadOfAWaitHasTimeToFinish() {
        server.reply(200, "{\"id\":\"j\",\"status\":\"Completed\"}", Map.of(), 300);
        TornadoClient realClock = server.clientBuilder(ticker).ticker(Ticker.SYSTEM).build();

        assertTrue(realClock.waitForJob("j", WaitOptions.of(Duration.ofMillis(10), Duration.ofMillis(10))).isCompleted());
    }

    private static void waitFor(String kind, TornadoClient client, WaitOptions options) {
        if (kind.equals("job")) {
            client.waitForJob("x", options);
        } else {
            client.waitForBatch("x", options);
        }
    }

    @Test
    void waitTimeoutBeforeAnyAnswerHasNoLastState() {
        server.reply(503, "", Map.of("Retry-After", "30"));
        server.reply(503, "", Map.of("Retry-After", "30"));
        WaitOptions options = WaitOptions.of(Duration.ofSeconds(1), Duration.ofSeconds(5));

        TornadoWaitTimeoutException job = assertThrows(TornadoWaitTimeoutException.class, () -> client.waitForJob("j", options));
        TornadoWaitTimeoutException batch = assertThrows(TornadoWaitTimeoutException.class, () -> client.waitForBatch("b", options));

        assertEquals("Job j did not finish within PT5S (last status: unknown)", job.getMessage());
        assertNull(job.getLastJob());
        assertEquals("Batch b did not finish within PT5S (last status: unknown)", batch.getMessage());
        assertNull(batch.getLastBatch());
    }

    @Test
    void waitWithAPracticallyInfiniteTimeout() {
        WaitOptions forever = WaitOptions.of(Duration.ofSeconds(2), Duration.ofSeconds(Long.MAX_VALUE));
        server.reply(200, "{\"id\":\"j\",\"status\":\"Processing\"}");
        server.reply(200, "{\"id\":\"j\",\"status\":\"Completed\"}");
        server.reply(200, "{\"id\":\"b\",\"status\":\"processing\",\"total_episodes\":2}");
        server.reply(200, "{\"id\":\"b\",\"status\":\"completed\",\"total_episodes\":2}");

        assertEquals(JobStatus.COMPLETED, client.waitForJob("j", forever).status());
        assertTrue(client.waitForBatch("b", forever).isDone());
        assertEquals(List.of(Duration.ofSeconds(2), Duration.ofSeconds(2)), ticker.sleeps());
    }

    @Test
    void waitOptionsValidation() {
        assertThrows(IllegalArgumentException.class, () -> WaitOptions.of(Duration.ZERO, Duration.ofSeconds(1)));
        assertThrows(IllegalArgumentException.class, () -> WaitOptions.of(Duration.ofSeconds(1), Duration.ofSeconds(-1)));
        WaitOptions d = WaitOptions.defaults();
        assertSame(d, WaitOptions.defaults());
        assertEquals(Duration.ofSeconds(3), d.getPollInterval());
        assertEquals(Duration.ofMinutes(30), d.getTimeout());
        assertEquals(Duration.ofHours(2), d.withTimeout(Duration.ofHours(2)).getTimeout());
    }
}
