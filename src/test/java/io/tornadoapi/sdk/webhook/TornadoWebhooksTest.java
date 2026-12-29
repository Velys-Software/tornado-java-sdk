package io.tornadoapi.sdk.webhook;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TornadoWebhooksTest {
    private static final Instant NOW = Instant.ofEpochSecond(1_780_000_000L);

    @Test
    void simpleKeyVerification() {
        assertTrue(TornadoWebhooks.verifyKey("whk_saved_key", "whk_saved_key"));
        assertFalse(TornadoWebhooks.verifyKey("whk_saved_kez", "whk_saved_key"));
        assertFalse(TornadoWebhooks.verifyKey("whk_saved_key_longer", "whk_saved_key"));
        assertFalse(TornadoWebhooks.verifyKey(null, "whk_saved_key"));
        assertFalse(TornadoWebhooks.verifyKey("", ""));
        assertFalse(TornadoWebhooks.verifyKey("anything", null));
        assertEquals("X-Tornado-Webhook-Key", TornadoWebhooks.KEY_HEADER);
    }

    @Test
    void parsesSignatureHeader() {
        WebhookSignature sig = TornadoWebhooks.parseSignature(
                "t=" + NOW.getEpochSecond() + ",v1=ABCDEF0123", Duration.ofMinutes(5), NOW);

        assertEquals(NOW.getEpochSecond(), sig.timestamp());
        assertEquals(NOW, sig.signedAt());
        assertEquals(List.of("abcdef0123"), sig.signatures());
        assertTrue(sig.matches("abcdef0123"));
        assertTrue(sig.matches("ABCDEF0123"));
        assertFalse(sig.matches("abcdef0124"));
        assertFalse(sig.matches(""));
        assertFalse(sig.matches(null));
    }

    @Test
    void toleratesSpacesAndExtraEntries() {
        WebhookSignature sig = WebhookSignature.parse(" t = 100 , v1=aa , v0=zz-ignored , v1=bb ");

        assertEquals(100, sig.timestamp());
        assertEquals(List.of("aa", "bb"), sig.signatures());
        assertTrue(sig.matches("bb"));
    }

    @Test
    void rejectsTimestampsOutsideTheReplayWindow() {
        String old = "t=" + (NOW.getEpochSecond() - 301) + ",v1=aa";
        String future = "t=" + (NOW.getEpochSecond() + 301) + ",v1=aa";
        String edge = "t=" + (NOW.getEpochSecond() - 300) + ",v1=aa";

        assertThrows(WebhookVerificationException.class, () -> TornadoWebhooks.parseSignature(old, Duration.ofMinutes(5), NOW));
        assertThrows(WebhookVerificationException.class, () -> TornadoWebhooks.parseSignature(future, Duration.ofMinutes(5), NOW));
        assertEquals(NOW.getEpochSecond() - 300, TornadoWebhooks.parseSignature(edge, Duration.ofMinutes(5), NOW).timestamp());
    }

    @Test
    void rejectsMalformedHeaders() {
        for (String bad : new String[]{null, "", "  ", "v1=aa", "t=1", "t=abc,v1=aa", "t=1,v1=", "t=1,v1=xyz",
                "garbage", "t=1,t=2,v1=aa", "=1,v1=aa"}) {
            assertThrows(WebhookVerificationException.class, () -> WebhookSignature.parse(bad), String.valueOf(bad));
        }
    }

    @Test
    void parsesJobCompletedPayload() {
        String body = "{\"type\":\"job_completed\",\"job_id\":\"550e8400\",\"status\":\"completed\","
                + "\"url\":\"https://youtube.com/watch?v=x\",\"key\":\"videos/my-video.mp4\","
                + "\"s3_url\":\"https://my-bucket.s3.amazonaws.com/videos/my-video.mp4?X-Amz-Signature=x\","
                + "\"folder\":\"my-folder\",\"title\":\"My Video Title\",\"release_date\":\"2026-01-19T06:00:00Z\","
                + "\"channel\":\"My Channel\",\"reencoding_notice\":\"paid plan\","
                + "\"content_notice\":{\"code\":\"beginning_unavailable\",\"estimated_start_seconds\":1764.0},"
                + "\"subtitle_key\":null,\"subtitle_url\":null,"
                + "\"clip_files\":[{\"clip_start\":\"0\",\"clip_end\":\"10\",\"s3_key\":\"k\",\"s3_url\":\"u\",\"file_size\":5}]}";

        WebhookEvent event = TornadoWebhooks.parseEvent(body.getBytes(StandardCharsets.UTF_8));

        assertEquals(WebhookEventType.JOB_COMPLETED, event.eventType());
        assertEquals("550e8400", event.jobId());
        assertEquals("videos/my-video.mp4", event.key());
        assertEquals("my-folder", event.folder());
        assertNull(event.subtitleUrl());
        assertEquals("My Channel", event.channel());
        assertEquals("paid plan", event.reencodingNotice());
        assertEquals(1764.0, event.contentNotice().estimatedStartSeconds());
        assertEquals(1, event.clipFiles().size());
        assertFalse(event.isOrganizationEvent());
    }

    @Test
    void parsesFailureSkippedBatchAndProgressPayloads() {
        WebhookEvent warning = TornadoWebhooks.parseEvent("{\"type\":\"job_warning\",\"job_id\":\"j\",\"status\":\"warning\","
                + "\"error\":\"This video is private\",\"failure_kind\":\"private\",\"failure\":{\"kind\":\"private\","
                + "\"message\":\"This video is private\",\"detected_by\":\"native\"}}");
        assertEquals(WebhookEventType.JOB_WARNING, warning.eventType());
        assertEquals("private", warning.failure().kind());

        WebhookEvent failed = TornadoWebhooks.parseEvent("{\"type\":\"job_failed\",\"job_id\":\"j\",\"status\":\"failed\","
                + "\"error\":\"Video unavailable\",\"failure_kind\":null,\"failure\":null}");
        assertEquals(WebhookEventType.JOB_FAILED, failed.eventType());
        assertNull(failed.failureKind());

        WebhookEvent skipped = TornadoWebhooks.parseEvent("{\"type\":\"job_skipped\",\"job_id\":\"j\",\"status\":\"skipped\","
                + "\"reason\":\"Audio-only Spotify episode (DRM protected)\"}");
        assertEquals("Audio-only Spotify episode (DRM protected)", skipped.reason());

        WebhookEvent batch = TornadoWebhooks.parseEvent("{\"type\":\"batch_completed\",\"batch_id\":\"b\",\"status\":\"finished\","
                + "\"show_url\":\"https://open.spotify.com/show/x\",\"folder\":null,\"total_episodes\":142,"
                + "\"completed_episodes\":140,\"failed_episodes\":2,\"skipped_episodes\":0}");
        assertEquals(WebhookEventType.BATCH_COMPLETED, batch.eventType());
        assertEquals(140, batch.completedEpisodes());

        WebhookEvent progress = TornadoWebhooks.parseEvent("{\"type\":\"progress\",\"job_id\":\"j\",\"url\":\"u\","
                + "\"stage\":\"downloading\",\"progress_percent\":0}");
        assertEquals(WebhookEventType.PROGRESS, progress.eventType());
        assertEquals(0.0, progress.progressPercent());

        WebhookEvent future = TornadoWebhooks.parseEvent("{\"type\":\"job_teleported\",\"job_id\":\"j\"}");
        assertEquals(WebhookEventType.UNKNOWN, future.eventType());
    }

    @Test
    void rejectsATimestampWhoseDistanceOverflows() {
        Instant now = Instant.ofEpochSecond(1_700_000_000L);
        for (long t : new long[] {now.getEpochSecond() + Long.MIN_VALUE, Long.MIN_VALUE, Long.MAX_VALUE}) {
            assertThrows(WebhookVerificationException.class, () -> TornadoWebhooks.parseSignature(
                    "t=" + t + ",v1=00ff", Duration.ofMinutes(5), now), "t=" + t);
        }
    }

    @Test
    void parsesOrganizationEvent() {
        WebhookEvent event = TornadoWebhooks.parseEvent("{\"event\":\"job.completed\",\"delivery_id\":\"d-1\","
                + "\"at\":\"2026-12-01T10:00:00Z\",\"data\":{\"job_id\":\"j-1\"}}");

        assertTrue(event.isOrganizationEvent());
        assertEquals("job.completed", event.event());
        assertEquals("d-1", event.deliveryId());
        assertEquals("j-1", event.data().get("job_id").asText());
        assertEquals(WebhookEventType.UNKNOWN, event.eventType());
    }

    @Test
    void rejectsNonObjectBodies() {
        assertThrows(WebhookVerificationException.class, () -> TornadoWebhooks.parseEvent("not json"));
        assertThrows(WebhookVerificationException.class, () -> TornadoWebhooks.parseEvent("[1,2]"));
        assertThrows(WebhookVerificationException.class, () -> TornadoWebhooks.parseEvent((String) null));
    }
}
