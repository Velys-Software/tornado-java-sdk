package io.tornadoapi.sdk.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Body of {@code POST /jobs}. Immutable; build it with {@link #builder(String)}.
 *
 * <pre>{@code
 * CreateJobRequest request = CreateJobRequest.builder("https://www.youtube.com/watch?v=dQw4w9WgXcQ")
 *     .format("mp4")
 *     .maxResolution("1080")
 *     .webhookUrl("https://example.com/webhooks/tornado")
 *     .build();
 * }</pre>
 *
 * <p>Warning from the documentation: a URL that contains a genuine YouTube playlist ID
 * ({@code list=PL...}, {@code UU...}, {@code OL...}), a YouTube channel URL or a Spotify show URL
 * creates a batch with one job per video or episode.
 *
 * <p>{@link #toString()} never prints {@code cookies} or storage credentials.
 */
public final class CreateJobRequest {
    private final String url;
    private final InlineStorage storage;
    private final Map<String, Object> payload;

    private CreateJobRequest(Builder b) {
        this.url = b.url;
        this.storage = b.storage;
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("url", b.url);
        b.putShared(m);
        JobOptionsBuilder.put(m, "filename", b.filename);
        if (b.clips != null) {
            List<Map<String, Object>> clips = new ArrayList<>(b.clips.size());
            for (Clip c : b.clips) {
                clips.add(c.toPayload());
            }
            m.put("clips", Collections.unmodifiableList(clips));
        }
        JobOptionsBuilder.put(m, "enable_progress_webhook", b.enableProgressWebhook);
        if (b.storage != null) {
            m.put("storage", b.storage.toPayload());
        }
        if (b.storageProvider != null) {
            m.put("storage_provider", b.storageProvider.apiValue());
        }
        JobOptionsBuilder.put(m, "paused", b.paused);
        JobOptionsBuilder.put(m, "cookies", b.cookies);
        this.payload = Collections.unmodifiableMap(m);
    }

    /** Starts a request for {@code url} (video, playlist, channel or Spotify show URL). */
    public static Builder builder(String url) {
        return new Builder(url);
    }

    /** A request with only a URL: every option takes its server default. */
    public static CreateJobRequest of(String url) {
        return builder(url).build();
    }

    public String url() {
        return url;
    }

    /** The JSON object sent to the API. Contains cookies and credentials if they were set. */
    public Map<String, Object> toPayload() {
        return payload;
    }

    @Override
    public String toString() {
        Map<String, Object> safe = new LinkedHashMap<>(payload);
        if (safe.containsKey("cookies")) {
            safe.put("cookies", "[REDACTED]");
        }
        if (storage != null) {
            safe.put("storage", storage.toString());
        }
        return "CreateJobRequest" + safe;
    }

    /** Builder for {@link CreateJobRequest}. Not thread-safe. */
    public static final class Builder extends JobOptionsBuilder<Builder> {
        private final String url;
        private String filename;
        private List<Clip> clips;
        private Boolean enableProgressWebhook;
        private InlineStorage storage;
        private StorageProvider storageProvider;
        private Boolean paused;
        private String cookies;

        private Builder(String url) {
            Objects.requireNonNull(url, "url");
            if (url.isBlank()) {
                throw new IllegalArgumentException("url must not be blank");
            }
            this.url = url;
        }

        @Override
        Builder self() {
            return this;
        }

        /** Custom file name without extension. Max 255 characters; no {@code ..}, {@code /}, {@code \}. */
        public Builder filename(String filename) {
            this.filename = filename;
            return this;
        }

        /**
         * 1 to 100 excerpts delivered as separate files by one job (see {@code clip_files} in the
         * job status). Mutually exclusive with {@link #clipStart(String)} / {@link #clipEnd(String)}.
         */
        public Builder clips(List<Clip> clips) {
            this.clips = clips == null ? null : List.copyOf(clips);
            return this;
        }

        /** Same as {@link #clips(List)}. */
        public Builder clips(Clip... clips) {
            return clips(List.of(clips));
        }

        /** Progress webhooks at each stage ({@code downloading}, {@code muxing}, {@code uploading}). */
        public Builder enableProgressWebhook(boolean enableProgressWebhook) {
            this.enableProgressWebhook = enableProgressWebhook;
            return this;
        }

        /**
         * Inline storage credentials for this job. Validated by the server before the job is
         * accepted. Mutually exclusive with {@link #storageProvider(StorageProvider)}.
         */
        public Builder storage(InlineStorage storage) {
            this.storage = storage;
            return this;
        }

        /**
         * Deliver to one of your saved destinations, selected by provider. Mutually exclusive with
         * {@link #storage(InlineStorage)}. Omit it to use your default destination.
         */
        public Builder storageProvider(StorageProvider storageProvider) {
            this.storageProvider = storageProvider;
            return this;
        }

        /**
         * Spotify show batches only: create the batch paused, then rename with
         * {@code renameBatchJobs} and launch with {@code startBatch}.
         */
        public Builder paused(boolean paused) {
            this.paused = paused;
            return this;
        }

        /**
         * Netscape {@code cookies.txt} export of a signed-in, age-verified YouTube account, used only
         * for an age-restricted video (single YouTube video URL, 64 KiB max). Never printed by
         * {@link CreateJobRequest#toString()}. Retrying the job does not reuse them.
         */
        public Builder cookies(String cookies) {
            this.cookies = cookies;
            return this;
        }

        /**
         * Builds the request.
         *
         * @throws IllegalArgumentException when documented mutual exclusions are violated
         *                                  ({@code clips} with {@code clip_start}/{@code clip_end},
         *                                  {@code storage} with {@code storage_provider}) or when
         *                                  {@code clips} does not hold 1 to 100 items
         */
        public CreateJobRequest build() {
            if (clips != null) {
                if (clips.isEmpty() || clips.size() > 100) {
                    throw new IllegalArgumentException("clips must contain 1 to 100 items");
                }
                if (clipStart != null || clipEnd != null) {
                    throw new IllegalArgumentException("clips is mutually exclusive with clipStart/clipEnd");
                }
            }
            if (storage != null && storageProvider != null) {
                throw new IllegalArgumentException("storage and storageProvider are mutually exclusive");
            }
            return new CreateJobRequest(this);
        }
    }
}
