package io.tornadoapi.sdk;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.tornadoapi.sdk.model.Batch;
import io.tornadoapi.sdk.model.BatchRename;
import io.tornadoapi.sdk.model.BatchStatus;
import io.tornadoapi.sdk.model.BulkJobItem;
import io.tornadoapi.sdk.model.BulkJobRequest;
import io.tornadoapi.sdk.model.BulkJobResponse;
import io.tornadoapi.sdk.model.IsShortResult;
import io.tornadoapi.sdk.model.Metadata;
import io.tornadoapi.sdk.model.RenameBatchJobsResponse;
import io.tornadoapi.sdk.model.SpotifyShowVideo;
import io.tornadoapi.sdk.model.StartBatchResponse;
import io.tornadoapi.sdk.model.Usage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BatchAndMetadataTest {
    private static final ObjectMapper JSON = new ObjectMapper();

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

    /** The loop of the README. */
    @Test
    void rejectedBulkItemsCanBeSubmittedAgain() throws Exception {
        server.reply(201, "{\"batch_id\":\"b\",\"total_jobs\":1,\"job_ids\":[\"1\"],\"rejected_jobs\":[1]}");
        server.reply(201, "{\"batch_id\":\"c\",\"total_jobs\":1,\"job_ids\":[\"2\"]}");
        List<BulkJobItem> items = List.of(BulkJobItem.of("https://youtube.com/watch?v=video1", "first"),
                BulkJobItem.of("https://youtube.com/watch?v=video2"));

        List<String> jobIds = new ArrayList<>();
        for (int round = 0; round < 3 && !items.isEmpty(); round++) {
            BulkJobResponse bulk = client.createBulkJobs(BulkJobRequest.builder().addJobs(items).build());
            jobIds.addAll(bulk.jobIds());
            items = bulk.rejectedJobs().stream().map(items::get).toList();
        }

        assertEquals(List.of("1", "2"), jobIds);
        assertEquals("https://youtube.com/watch?v=video2",
                JSON.readTree(server.lastRequest().body()).get("jobs").get(0).get("url").asText());
        assertEquals(2, server.requests().size());
    }

    @Test
    void bulkReportsRejectedItems() throws Exception {
        server.reply(201, "{\"batch_id\":\"b\",\"total_jobs\":1,\"job_ids\":[\"1\"],\"rejected_jobs\":[1]}");

        BulkJobResponse r = client.createBulkJobs(BulkJobRequest.builder()
                .addJob("https://youtube.com/watch?v=video1")
                .addJob("https://youtube.com/watch?v=video2")
                .build());

        assertEquals(List.of(1), r.rejectedJobs());
    }

    @Test
    void bulkSendsItemsAndSharedOptions() throws Exception {
        server.reply(201, "{\"batch_id\":\"b\",\"total_jobs\":3,\"job_ids\":[\"1\",\"2\",\"3\"]}");

        BulkJobResponse r = client.createBulkJobs(BulkJobRequest.builder()
                .addJob("https://youtube.com/watch?v=video1", "my-first-video")
                .addJob("https://youtube.com/watch?v=video2")
                .addJobs(List.of(BulkJobItem.of("https://youtube.com/watch?v=video3", "third")))
                .folder("music")
                .format("m4a")
                .audioOnly(true)
                .audioBitrate("320k")
                .maxResolution("1080")
                .webhookUrl("https://example.com/hook")
                .build());

        assertEquals("b", r.batchId());
        assertEquals(3, r.totalJobs());
        assertEquals(List.of("1", "2", "3"), r.jobIds());
        assertEquals(List.of(), r.rejectedJobs());

        MockServer.Recorded req = server.lastRequest();
        assertEquals("POST", req.method());
        assertEquals("/jobs/bulk", req.path());
        JsonNode body = JSON.readTree(req.body());
        assertEquals(3, body.get("jobs").size());
        assertEquals("my-first-video", body.get("jobs").get(0).get("filename").asText());
        assertFalse(body.get("jobs").get(1).has("filename"));
        assertEquals("music", body.get("folder").asText());
        assertEquals("m4a", body.get("format").asText());
        assertTrue(body.get("audio_only").asBoolean());
        assertEquals("320k", body.get("audio_bitrate").asText());
        assertEquals("1080", body.get("max_resolution").asText());
        assertEquals("https://example.com/hook", body.get("webhook_url").asText());
    }

    @Test
    void bulkRejectsEmptyAndOversizedRequests() {
        assertThrows(IllegalArgumentException.class, () -> BulkJobRequest.builder().build());
        BulkJobRequest.Builder b = BulkJobRequest.builder();
        for (int i = 0; i < 101; i++) {
            b.addJob("https://youtube.com/watch?v=" + i);
        }
        assertThrows(IllegalArgumentException.class, b::build);
    }

    @Test
    void getBatchParsesStatusAndCounters() {
        server.reply(200, "{\"id\":\"b\",\"show_url\":\"https://open.spotify.com/show/x\",\"status\":\"finished\","
                + "\"folder\":null,\"total_episodes\":142,\"completed_episodes\":140,\"failed_episodes\":1,"
                + "\"skipped_episodes\":1,\"episode_jobs\":[\"u1\",\"u2\"]}");

        Batch batch = client.getBatch("b");

        assertEquals("/batch/b", server.lastRequest().path());
        assertEquals(BatchStatus.FINISHED, batch.status());
        assertTrue(batch.isDone());
        assertEquals(142, batch.doneCount());
        assertEquals(100.0, batch.progressPercent());
        assertNull(batch.folder());
        assertEquals(List.of("u1", "u2"), batch.episodeJobs());
    }

    @Test
    void batchWithoutSkippedCounterStillWorks() {
        server.reply(200, "{\"id\":\"b\",\"status\":\"processing\",\"total_episodes\":4,\"completed_episodes\":1,"
                + "\"failed_episodes\":1,\"episode_jobs\":[]}");

        Batch batch = client.getBatch("b");

        assertEquals(BatchStatus.PROCESSING, batch.status());
        assertFalse(batch.isDone());
        assertEquals(50.0, batch.progressPercent());
    }

    @Test
    void renameAndStartBatch() throws Exception {
        server.reply(200, "{\"updated\":1,\"errors\":[\"Job xyz does not belong to this batch\"]}");
        server.reply(200, "{\"batch_id\":\"b\",\"started_jobs\":142,\"status\":\"processing\"}");

        RenameBatchJobsResponse renamed = client.renameBatchJobs("b", List.of(
                BatchRename.of("uuid-1", "01 - Introduction"), BatchRename.of("xyz", "02 - Other")));
        assertEquals(1, renamed.updated());
        assertEquals(List.of("Job xyz does not belong to this batch"), renamed.errors());
        MockServer.Recorded rename = server.lastRequest();
        assertEquals("PATCH", rename.method());
        assertEquals("/batch/b/jobs", rename.path());
        JsonNode body = JSON.readTree(rename.body());
        assertEquals("uuid-1", body.get("renames").get(0).get("job_id").asText());
        assertEquals("01 - Introduction", body.get("renames").get(0).get("filename").asText());

        StartBatchResponse started = client.startBatch("b");
        assertEquals(142, started.startedJobs());
        assertEquals(BatchStatus.PROCESSING, started.status());
        assertEquals("POST", server.lastRequest().method());
        assertEquals("/batch/b/start", server.lastRequest().path());
    }

    @Test
    void waitForBatchStopsWhenCountersReachTotal() {
        server.reply(200, "{\"id\":\"b\",\"status\":\"paused\",\"total_episodes\":2,\"completed_episodes\":0,\"failed_episodes\":0}");
        server.reply(200, "{\"id\":\"b\",\"status\":\"processing\",\"total_episodes\":2,\"completed_episodes\":1,\"failed_episodes\":0}");
        server.reply(200, "{\"id\":\"b\",\"status\":\"processing\",\"total_episodes\":2,\"completed_episodes\":1,\"failed_episodes\":0,\"skipped_episodes\":1}");

        Batch batch = client.waitForBatch("b", WaitOptions.of(Duration.ofSeconds(10), Duration.ofHours(1)));

        assertEquals(2, batch.doneCount());
        assertEquals(3, server.requests().size());
        assertEquals(List.of(Duration.ofSeconds(10), Duration.ofSeconds(10)), ticker.sleeps());
    }

    @Test
    void waitForBatchTimesOut() {
        for (int i = 0; i < 5; i++) {
            server.reply(200, "{\"id\":\"b\",\"status\":\"processing\",\"total_episodes\":2,\"completed_episodes\":0}");
        }

        TornadoWaitTimeoutException e = assertThrows(TornadoWaitTimeoutException.class,
                () -> client.waitForBatch("b", WaitOptions.of(Duration.ofSeconds(5), Duration.ofSeconds(5))));

        assertEquals(BatchStatus.PROCESSING, e.getLastBatch().status());
        assertNull(e.getLastJob());
        assertEquals(2, server.requests().size());
    }

    @Test
    void metadataIsShortAndSpotify() throws Exception {
        server.reply(200, "{\"title\":\"Rick Astley - Never Gonna Give You Up\",\"duration\":213.0,\"width\":1920,"
                + "\"height\":1080,\"extractor\":\"YouTube\",\"uploader\":\"Rick Astley\","
                + "\"thumbnail\":\"https://i.ytimg.com/vi/dQw4w9WgXcQ/maxresdefault.jpg\",\"description\":null,"
                + "\"view_count\":1500000000,\"like_count\":15000000,\"upload_date\":\"20091025\",\"filesize_approx\":52428800}");
        server.reply(200, "{\"is_short\":true,\"video_type\":\"short\",\"width\":1080,\"height\":1920,"
                + "\"aspect_ratio\":1.778,\"duration_seconds\":33}");
        server.reply(200, "{\"show_id\":\"11VjrLJfoiNvgjjqov4RWh\",\"has_video\":true,\"episodes_scanned\":100,"
                + "\"total_episodes\":100,\"determinate\":true,\"cached\":false}");

        Metadata meta = client.getMetadata("https://www.youtube.com/watch?v=dQw4w9WgXcQ");
        assertEquals("POST", server.lastRequest().method());
        assertEquals("/metadata", server.lastRequest().path());
        assertEquals("https://www.youtube.com/watch?v=dQw4w9WgXcQ", JSON.readTree(server.lastRequest().body()).get("url").asText());
        assertEquals(213.0, meta.duration());
        assertEquals(1500000000L, meta.viewCount());
        assertEquals("20091025", meta.uploadDate());
        assertNull(meta.description());

        IsShortResult shortResult = client.isShort("https://www.youtube.com/shorts/SXHMnicI6Pg");
        assertEquals("/is-short", server.lastRequest().path());
        assertTrue(shortResult.isShort());
        assertEquals("short", shortResult.videoType());
        assertEquals(1.778, shortResult.aspectRatio());
        assertEquals(33L, shortResult.durationSeconds());

        SpotifyShowVideo show = client.spotifyShowHasVideo("11VjrLJfoiNvgjjqov4RWh");
        assertEquals("GET", server.lastRequest().method());
        assertEquals("/spotify/show/11VjrLJfoiNvgjjqov4RWh/hasVideo", server.lastRequest().path());
        assertTrue(show.hasVideo());
        assertTrue(show.determinate());
        assertFalse(show.cached());
    }

    @Test
    void usageWithLimitsAndBilling() {
        server.reply(200, "{\"client_name\":\"Limited Key\",\"usage_count\":100,\"storage_usage_gb\":5.0,"
                + "\"storage_reserved_gb\":0.0,\"storage_effective_usage_gb\":5.0,\"billing_period_start\":1704067200,"
                + "\"billing_period_end\":1706745600,\"current_period_usage_gb\":12,\"max_resolution_limit\":\"1080\","
                + "\"max_duration_limit_seconds\":600,\"max_filesize_limit_bytes\":524288000,\"max_filesize_limit_mb\":500.0}");

        Usage usage = client.getUsage();

        assertEquals("/usage", server.lastRequest().path());
        assertEquals("Limited Key", usage.clientName());
        assertEquals(100L, usage.usageCount());
        assertEquals(5.0, usage.storageUsageGb());
        assertEquals(12L, usage.currentPeriodUsageGb());
        assertEquals("1080", usage.maxResolutionLimit());
        assertEquals(600L, usage.maxDurationLimitSeconds());
        assertEquals(500.0, usage.maxFilesizeLimitMb());
        assertNull(usage.storageLimitGb());
        assertNull(usage.note());
    }

    @Test
    void urlArgumentsAreValidated() {
        assertThrows(IllegalArgumentException.class, () -> client.getMetadata(" "));
        assertThrows(NullPointerException.class, () -> client.isShort(null));
        assertThrows(IllegalArgumentException.class, () -> client.getBatch(".."));
        assertThrows(IllegalArgumentException.class, () -> client.cancelJob("."));
        assertTrue(server.requests().isEmpty());
    }
}
