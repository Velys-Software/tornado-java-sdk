package io.tornadoapi.sdk.model;

import java.util.Map;

/**
 * Options shared by {@code POST /jobs} and {@code POST /jobs/bulk}. Unset options are not sent,
 * so the server default applies. Values are passed through as documented; the server validates
 * them.
 *
 * <p>This class cannot be extended outside the SDK; use {@link CreateJobRequest#builder(String)}
 * or {@link BulkJobRequest#builder()}.
 *
 * @param <B> the concrete builder type
 */
public abstract class JobOptionsBuilder<B extends JobOptionsBuilder<B>> {
    String folder;
    String format;
    String videoCodec;
    String audioCodec;
    String audioBitrate;
    Integer videoQuality;
    Boolean audioOnly;
    Boolean downloadSubtitles;
    Boolean downloadThumbnail;
    String qualityPreset;
    String maxResolution;
    String clipStart;
    String clipEnd;
    Boolean liveRecording;
    Boolean liveFromStart;
    Integer maxDuration;
    Boolean waitForVideo;
    String webhookUrl;

    JobOptionsBuilder() {
    }

    abstract B self();

    /** Storage folder prefix. Max 200 characters; no {@code ..}, no leading {@code /} or {@code \}. */
    public B folder(String folder) {
        this.folder = folder;
        return self();
    }

    /**
     * Output container. Video: {@code mp4}, {@code mkv}, {@code webm}, {@code mov}. Audio:
     * {@code m4a}, {@code mp3}, {@code ogg}, {@code opus}.
     */
    public B format(String format) {
        this.format = format;
        return self();
    }

    /** Video codec: {@code copy}, {@code h264}, {@code h265}/{@code hevc}, {@code vp9}, {@code vp8}. */
    public B videoCodec(String videoCodec) {
        this.videoCodec = videoCodec;
        return self();
    }

    /** Audio codec: {@code copy}, {@code aac}, {@code opus}, {@code mp3}, {@code vorbis}. */
    public B audioCodec(String audioCodec) {
        this.audioCodec = audioCodec;
        return self();
    }

    /** Audio bitrate when transcoding, for example {@code 128k} or {@code 320k}. */
    public B audioBitrate(String audioBitrate) {
        this.audioBitrate = audioBitrate;
        return self();
    }

    /** Video quality CRF, 0 to 51 (lower is better). Only used when the video codec is not {@code copy}. */
    public B videoQuality(int videoQuality) {
        this.videoQuality = videoQuality;
        return self();
    }

    /** Extract the audio track only. */
    public B audioOnly(boolean audioOnly) {
        this.audioOnly = audioOnly;
        return self();
    }

    /** Download subtitles when available. */
    public B downloadSubtitles(boolean downloadSubtitles) {
        this.downloadSubtitles = downloadSubtitles;
        return self();
    }

    /**
     * Download the thumbnail. The documentation warns that a YouTube request can accept this option
     * without producing a thumbnail URL.
     */
    public B downloadThumbnail(boolean downloadThumbnail) {
        this.downloadThumbnail = downloadThumbnail;
        return self();
    }

    /** Quality preset: {@code highest}, {@code high}, {@code medium}, {@code low}, {@code lowest}. */
    public B qualityPreset(String qualityPreset) {
        this.qualityPreset = qualityPreset;
        return self();
    }

    /**
     * Resolution preference: {@code best}, {@code lowest}, {@code 2160}, {@code 1440}, {@code 1080},
     * {@code 720}, {@code 480}, {@code 360}, {@code 240}, {@code 144}.
     */
    public B maxResolution(String maxResolution) {
        this.maxResolution = maxResolution;
        return self();
    }

    /** Clip start: seconds, {@code MM:SS} or {@code HH:MM:SS}. */
    public B clipStart(String clipStart) {
        this.clipStart = clipStart;
        return self();
    }

    /** Clip end: seconds, {@code MM:SS} or {@code HH:MM:SS}; must be greater than the start. */
    public B clipEnd(String clipEnd) {
        this.clipEnd = clipEnd;
        return self();
    }

    /** Live stream recording mode (auto-detected for live URLs on {@code POST /jobs}). */
    public B liveRecording(boolean liveRecording) {
        this.liveRecording = liveRecording;
        return self();
    }

    /** For live streams: record from the beginning instead of the live point. */
    public B liveFromStart(boolean liveFromStart) {
        this.liveFromStart = liveFromStart;
        return self();
    }

    /** Maximum recording duration in seconds (a safety cap for live streams). */
    public B maxDuration(int maxDurationSeconds) {
        this.maxDuration = maxDurationSeconds;
        return self();
    }

    /** Wait for a scheduled or upcoming stream to start before downloading. */
    public B waitForVideo(boolean waitForVideo) {
        this.waitForVideo = waitForVideo;
        return self();
    }

    /** URL that receives a {@code POST} notification when the job ends. */
    public B webhookUrl(String webhookUrl) {
        this.webhookUrl = webhookUrl;
        return self();
    }

    void putShared(Map<String, Object> m) {
        put(m, "folder", folder);
        put(m, "format", format);
        put(m, "video_codec", videoCodec);
        put(m, "audio_codec", audioCodec);
        put(m, "audio_bitrate", audioBitrate);
        put(m, "video_quality", videoQuality);
        put(m, "audio_only", audioOnly);
        put(m, "download_subtitles", downloadSubtitles);
        put(m, "download_thumbnail", downloadThumbnail);
        put(m, "quality_preset", qualityPreset);
        put(m, "max_resolution", maxResolution);
        put(m, "clip_start", clipStart);
        put(m, "clip_end", clipEnd);
        put(m, "live_recording", liveRecording);
        put(m, "live_from_start", liveFromStart);
        put(m, "max_duration", maxDuration);
        put(m, "wait_for_video", waitForVideo);
        put(m, "webhook_url", webhookUrl);
    }

    static void put(Map<String, Object> m, String key, Object value) {
        if (value != null) {
            m.put(key, value);
        }
    }
}
