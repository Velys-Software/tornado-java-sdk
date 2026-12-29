package io.tornadoapi.sdk.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/**
 * A job, as returned by {@code GET /jobs/{id}} (and, with fewer fields, by {@code GET /jobs}).
 *
 * <p>Every field except {@code id} and {@code status} can be {@code null}: active jobs return only
 * the base fields, and fields with no value are omitted by the API. Performance and metadata fields
 * are present for jobs persisted after completion or failure.
 *
 * @param id                    job UUID
 * @param url                   original source URL
 * @param status                job status
 * @param step                  progress label for display ({@code Queued}, {@code Downloading}...); new labels can appear, use {@code status} for decisions
 * @param s3Url                 signed delivery URL (when completed); use it unchanged, query string included
 * @param s3Key                 storage object key (returned by {@code GET /jobs})
 * @param subtitleUrl           signed subtitle URL, when available
 * @param thumbnailUrl          signed thumbnail URL, when {@code download_thumbnail} was enabled
 * @param clipFiles             one entry per excerpt for a job created with {@code clips}, after delivery
 * @param error                 error message (Failed, Warning, Skipped)
 * @param errorType             {@code error} (technical) or {@code warning} (content)
 * @param failureKind           stable machine-readable failure class, set only when the cause is certain
 * @param failure               details of {@code failureKind}
 * @param reencodingNotice      informational notice: a requested conversion was not applied
 * @param title                 video or episode title
 * @param description           description from the source platform
 * @param releaseDate           release or upload date, ISO 8601
 * @param folder                folder prefix given at creation
 * @param batchId               parent batch UUID, if any
 * @param requestedQuality      requested resolution preference, for example {@code 1080} or {@code lowest}
 * @param actualQuality         delivered resolution, for example {@code 1080p}; null for audio-only jobs
 * @param fileSize              file size in bytes (sum of excerpts for a multi-clip job)
 * @param downloadSpeedMbps     download speed in MB/s
 * @param uploadSpeedMbps       upload speed in MB/s
 * @param extractDurationMs     metadata extraction duration
 * @param downloadDurationMs    download stage duration
 * @param muxDurationMs         mux stage duration
 * @param uploadDurationMs      upload stage duration
 * @param totalDurationMs       total pipeline duration
 * @param precheckDurationMs    pre-check duration
 * @param ioWaitMs              time waiting for the IO semaphore
 * @param cpuWaitMs             time waiting for the CPU semaphore
 * @param uploadWaitMs          time waiting for the upload semaphore
 * @param subtitleDurationMs    subtitle download duration
 * @param fileMoveMs            file move duration
 * @param queueWaitMs           time spent in the queue
 * @param nativeVideoCodec      source video codec, for example {@code avc1}
 * @param nativeAudioCodec      source audio codec, for example {@code mp4a}
 * @param downloadStrategy      download path that delivered the file: {@code primary}, {@code primary_alt}, {@code fallback_1}, {@code fallback_2}, {@code fallback_3} or {@code other}
 * @param cascadeTotalAttempts  total download attempts across strategies
 * @param downloadRetries       download retries
 * @param uploadRetries         upload retries
 * @param webhookStatus         webhook delivery status (when a {@code webhook_url} was set)
 * @param createdAt             creation time, milliseconds since epoch
 * @param finishedAt            completion time, milliseconds since epoch
 * @param format                echoed request option
 * @param videoCodec            echoed request option
 * @param audioCodec            echoed request option
 * @param audioBitrate          echoed request option
 * @param videoQuality          echoed request option
 * @param filename              echoed request option
 * @param audioOnly             echoed request option
 * @param downloadSubtitles     echoed request option
 * @param downloadThumbnail     echoed request option
 * @param qualityPreset         echoed request option
 * @param maxResolution         echoed request option
 * @param clipStart             echoed request option
 * @param clipEnd               echoed request option
 * @param liveRecording         echoed request option
 * @param liveFromStart         echoed request option
 * @param maxDuration           echoed request option (seconds)
 * @param waitForVideo          echoed request option
 * @param enableProgressWebhook echoed request option
 * @param contentNotice         set when the file of a completed job does not start at the beginning of the video, otherwise {@code null}
 * @param webhookAttempts       number of webhook delivery attempts
 * @param webhookLastError      last webhook delivery error
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record Job(
        @JsonProperty("id") String id,
        @JsonProperty("url") String url,
        @JsonProperty("status") JobStatus status,
        @JsonProperty("step") String step,
        @JsonProperty("s3_url") String s3Url,
        @JsonProperty("s3_key") String s3Key,
        @JsonProperty("subtitle_url") String subtitleUrl,
        @JsonProperty("thumbnail_url") String thumbnailUrl,
        @JsonProperty("clip_files") List<ClipFile> clipFiles,
        @JsonProperty("error") String error,
        @JsonProperty("error_type") String errorType,
        @JsonProperty("failure_kind") String failureKind,
        @JsonProperty("failure") Failure failure,
        @JsonProperty("reencoding_notice") String reencodingNotice,
        @JsonProperty("title") String title,
        @JsonProperty("description") String description,
        @JsonProperty("release_date") String releaseDate,
        @JsonProperty("folder") String folder,
        @JsonProperty("batch_id") String batchId,
        @JsonProperty("requested_quality") String requestedQuality,
        @JsonProperty("actual_quality") String actualQuality,
        @JsonProperty("file_size") Long fileSize,
        @JsonProperty("download_speed_mbps") Double downloadSpeedMbps,
        @JsonProperty("upload_speed_mbps") Double uploadSpeedMbps,
        @JsonProperty("extract_duration_ms") Long extractDurationMs,
        @JsonProperty("download_duration_ms") Long downloadDurationMs,
        @JsonProperty("mux_duration_ms") Long muxDurationMs,
        @JsonProperty("upload_duration_ms") Long uploadDurationMs,
        @JsonProperty("total_duration_ms") Long totalDurationMs,
        @JsonProperty("precheck_duration_ms") Long precheckDurationMs,
        @JsonProperty("io_wait_ms") Long ioWaitMs,
        @JsonProperty("cpu_wait_ms") Long cpuWaitMs,
        @JsonProperty("upload_wait_ms") Long uploadWaitMs,
        @JsonProperty("subtitle_duration_ms") Long subtitleDurationMs,
        @JsonProperty("file_move_ms") Long fileMoveMs,
        @JsonProperty("queue_wait_ms") Long queueWaitMs,
        @JsonProperty("native_video_codec") String nativeVideoCodec,
        @JsonProperty("native_audio_codec") String nativeAudioCodec,
        @JsonProperty("download_strategy") String downloadStrategy,
        @JsonProperty("cascade_total_attempts") Integer cascadeTotalAttempts,
        @JsonProperty("download_retries") Integer downloadRetries,
        @JsonProperty("upload_retries") Integer uploadRetries,
        @JsonProperty("webhook_status") String webhookStatus,
        @JsonProperty("created_at") Long createdAt,
        @JsonProperty("finished_at") Long finishedAt,
        @JsonProperty("format") String format,
        @JsonProperty("video_codec") String videoCodec,
        @JsonProperty("audio_codec") String audioCodec,
        @JsonProperty("audio_bitrate") String audioBitrate,
        @JsonProperty("video_quality") Integer videoQuality,
        @JsonProperty("filename") String filename,
        @JsonProperty("audio_only") Boolean audioOnly,
        @JsonProperty("download_subtitles") Boolean downloadSubtitles,
        @JsonProperty("download_thumbnail") Boolean downloadThumbnail,
        @JsonProperty("quality_preset") String qualityPreset,
        @JsonProperty("max_resolution") String maxResolution,
        @JsonProperty("clip_start") String clipStart,
        @JsonProperty("clip_end") String clipEnd,
        @JsonProperty("live_recording") Boolean liveRecording,
        @JsonProperty("live_from_start") Boolean liveFromStart,
        @JsonProperty("max_duration") Long maxDuration,
        @JsonProperty("wait_for_video") Boolean waitForVideo,
        @JsonProperty("enable_progress_webhook") Boolean enableProgressWebhook,
        @JsonProperty("content_notice") ContentNotice contentNotice,
        @JsonProperty("webhook_attempts") Integer webhookAttempts,
        @JsonProperty("webhook_last_error") String webhookLastError) {

    public Job {
        if (status == null) {
            status = JobStatus.UNKNOWN;
        }
        clipFiles = ModelLists.copy(clipFiles);
    }

    /** The components of version 0.1.0: the later ones are {@code null}. */
    public Job(String id, String url, JobStatus status, String step, String s3Url, String s3Key, String subtitleUrl,
            String thumbnailUrl, List<ClipFile> clipFiles, String error, String errorType, String failureKind,
            Failure failure, String reencodingNotice, String title, String description, String releaseDate,
            String folder, String batchId, String requestedQuality, String actualQuality, Long fileSize,
            Double downloadSpeedMbps, Double uploadSpeedMbps, Long extractDurationMs, Long downloadDurationMs,
            Long muxDurationMs, Long uploadDurationMs, Long totalDurationMs, Long precheckDurationMs, Long ioWaitMs,
            Long cpuWaitMs, Long uploadWaitMs, Long subtitleDurationMs, Long fileMoveMs, Long queueWaitMs,
            String nativeVideoCodec, String nativeAudioCodec, String downloadStrategy, Integer cascadeTotalAttempts,
            Integer downloadRetries, Integer uploadRetries, String webhookStatus, Long createdAt, Long finishedAt,
            String format, String videoCodec, String audioCodec, String audioBitrate, Integer videoQuality,
            String filename, Boolean audioOnly, Boolean downloadSubtitles, Boolean downloadThumbnail,
            String qualityPreset, String maxResolution, String clipStart, String clipEnd, Boolean liveRecording,
            Boolean liveFromStart, Long maxDuration, Boolean waitForVideo, Boolean enableProgressWebhook) {
        this(id, url, status, step, s3Url, s3Key, subtitleUrl, thumbnailUrl, clipFiles, error, errorType, failureKind,
                failure, reencodingNotice, title, description, releaseDate, folder, batchId, requestedQuality,
                actualQuality, fileSize, downloadSpeedMbps, uploadSpeedMbps, extractDurationMs, downloadDurationMs,
                muxDurationMs, uploadDurationMs, totalDurationMs, precheckDurationMs, ioWaitMs, cpuWaitMs,
                uploadWaitMs, subtitleDurationMs, fileMoveMs, queueWaitMs, nativeVideoCodec, nativeAudioCodec,
                downloadStrategy, cascadeTotalAttempts, downloadRetries, uploadRetries, webhookStatus, createdAt,
                finishedAt, format, videoCodec, audioCodec, audioBitrate, videoQuality, filename, audioOnly,
                downloadSubtitles, downloadThumbnail, qualityPreset, maxResolution, clipStart, clipEnd, liveRecording,
                liveFromStart, maxDuration, waitForVideo, enableProgressWebhook, null, null, null);
    }

    /** {@code true} when the status is final (Completed, Failed, Warning, Skipped, Cancelled, CancelledByAdmin). */
    public boolean isTerminal() {
        return status.isTerminal();
    }

    /** {@code true} when the file was delivered. */
    public boolean isCompleted() {
        return status == JobStatus.COMPLETED;
    }
}
