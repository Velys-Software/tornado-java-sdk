package io.tornadoapi.sdk.webhook;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.JsonNode;
import io.tornadoapi.sdk.model.ClipFile;
import io.tornadoapi.sdk.model.ContentNotice;
import io.tornadoapi.sdk.model.Failure;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A webhook payload. One class covers every documented shape; fields that do not apply to an
 * event are {@code null}.
 *
 * <ul>
 *   <li>Per-job webhooks ({@code webhook_url}): {@link #type()} is set ({@code job_completed},
 *       {@code job_failed}, {@code job_warning}, {@code job_skipped}, {@code job_processing},
 *       {@code batch_completed}, {@code progress}).</li>
 *   <li>Organization endpoints (dashboard): {@link #event()} is set ({@code job.completed},
 *       {@code job.failed}), with {@link #deliveryId()}, {@link #at()} and the job fields in
 *       {@link #data()}.</li>
 * </ul>
 *
 * <p>Deliveries can repeat: deduplicate before acting (per-job: event type + job or batch ID;
 * organization: {@code delivery_id}).
 *
 * @param type              per-job event type
 * @param jobId             job UUID
 * @param batchId           batch UUID ({@code batch_completed})
 * @param status            {@code processing}, {@code completed}, {@code failed}, {@code warning}, {@code skipped}, or a batch status
 * @param url               original source URL
 * @param message           human-readable message ({@code job_processing})
 * @param key               storage key of the file (not a download URL)
 * @param s3Url             delivery URL, may be {@code null}
 * @param folder            folder prefix
 * @param title             video or episode title
 * @param description       content description
 * @param releaseDate       ISO 8601 release date
 * @param subtitleKey       storage key of the subtitles
 * @param subtitleUrl       delivery URL of the subtitles
 * @param thumbnailKey      storage key of the thumbnail
 * @param thumbnailUrl      delivery URL of the thumbnail
 * @param clipFiles         excerpts of a multi-clip job, in request order
 * @param error             error message ({@code job_failed}, {@code job_warning})
 * @param failureKind       stable failure class, or {@code null}
 * @param failure           failure details, or {@code null}
 * @param reason            why the job was skipped ({@code job_skipped})
 * @param showUrl           original show or playlist URL ({@code batch_completed})
 * @param totalEpisodes     jobs in the batch
 * @param completedEpisodes completed jobs
 * @param failedEpisodes    failed jobs, content warnings included
 * @param skippedEpisodes   skipped jobs
 * @param stage             progress stage, for example {@code downloading}
 * @param progressPercent   progress percentage of the stage
 * @param event             organization event name, for example {@code job.completed}
 * @param deliveryId        organization delivery ID, for deduplication
 * @param at                organization delivery time
 * @param data              organization event data (job fields)
 * @param channel           name of the source channel, when available ({@code job_completed})
 * @param contentNotice     set when the file of a completed job does not start at the beginning of the video, otherwise {@code null} ({@code job_completed})
 * @param reencodingNotice  informational notice: a requested conversion was not applied ({@code job_completed})
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record WebhookEvent(
        @JsonProperty("type") String type,
        @JsonProperty("job_id") String jobId,
        @JsonProperty("batch_id") String batchId,
        @JsonProperty("status") String status,
        @JsonProperty("url") String url,
        @JsonProperty("message") String message,
        @JsonProperty("key") String key,
        @JsonProperty("s3_url") String s3Url,
        @JsonProperty("folder") String folder,
        @JsonProperty("title") String title,
        @JsonProperty("description") String description,
        @JsonProperty("release_date") String releaseDate,
        @JsonProperty("subtitle_key") String subtitleKey,
        @JsonProperty("subtitle_url") String subtitleUrl,
        @JsonProperty("thumbnail_key") String thumbnailKey,
        @JsonProperty("thumbnail_url") String thumbnailUrl,
        @JsonProperty("clip_files") List<ClipFile> clipFiles,
        @JsonProperty("error") String error,
        @JsonProperty("failure_kind") String failureKind,
        @JsonProperty("failure") Failure failure,
        @JsonProperty("reason") String reason,
        @JsonProperty("show_url") String showUrl,
        @JsonProperty("total_episodes") Integer totalEpisodes,
        @JsonProperty("completed_episodes") Integer completedEpisodes,
        @JsonProperty("failed_episodes") Integer failedEpisodes,
        @JsonProperty("skipped_episodes") Integer skippedEpisodes,
        @JsonProperty("stage") String stage,
        @JsonProperty("progress_percent") Double progressPercent,
        @JsonProperty("event") String event,
        @JsonProperty("delivery_id") String deliveryId,
        @JsonProperty("at") String at,
        @JsonProperty("data") JsonNode data,
        @JsonProperty("channel") String channel,
        @JsonProperty("content_notice") ContentNotice contentNotice,
        @JsonProperty("reencoding_notice") String reencodingNotice) {

    public WebhookEvent {
        clipFiles = clipFiles == null || clipFiles.isEmpty()
                ? List.of() : Collections.unmodifiableList(new ArrayList<>(clipFiles));
    }

    /** The components of version 0.1.0: the later ones are {@code null}. */
    public WebhookEvent(String type, String jobId, String batchId, String status, String url, String message,
            String key, String s3Url, String folder, String title, String description, String releaseDate,
            String subtitleKey, String subtitleUrl, String thumbnailKey, String thumbnailUrl,
            List<ClipFile> clipFiles, String error, String failureKind, Failure failure, String reason,
            String showUrl, Integer totalEpisodes, Integer completedEpisodes, Integer failedEpisodes,
            Integer skippedEpisodes, String stage, Double progressPercent, String event, String deliveryId, String at,
            JsonNode data) {
        this(type, jobId, batchId, status, url, message, key, s3Url, folder, title, description, releaseDate,
                subtitleKey, subtitleUrl, thumbnailKey, thumbnailUrl, clipFiles, error, failureKind, failure, reason,
                showUrl, totalEpisodes, completedEpisodes, failedEpisodes, skippedEpisodes, stage, progressPercent,
                event, deliveryId, at, data, null, null, null);
    }

    /** Typed view of {@link #type()}; {@link WebhookEventType#UNKNOWN} for organization events. */
    public WebhookEventType eventType() {
        return WebhookEventType.fromApiValue(type);
    }

    /** {@code true} for an organization endpoint delivery ({@code event} is set). */
    public boolean isOrganizationEvent() {
        return event != null;
    }
}
