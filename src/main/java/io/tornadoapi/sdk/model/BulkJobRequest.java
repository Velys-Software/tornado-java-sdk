package io.tornadoapi.sdk.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Body of {@code POST /jobs/bulk}: up to 100 jobs in one HTTP request, sharing the same options.
 * Each item has a URL and an optional file name.
 *
 * <pre>{@code
 * BulkJobRequest request = BulkJobRequest.builder()
 *     .addJob("https://www.youtube.com/watch?v=dQw4w9WgXcQ", "never-gonna-give-you-up")
 *     .addJob("https://www.youtube.com/watch?v=9bZkp7q19f0")
 *     .folder("music-videos")
 *     .format("mp4")
 *     .build();
 * }</pre>
 *
 * <p>The route requires a direct API key and does not accept inline storage, clips, progress
 * webhooks or cookies.
 */
public final class BulkJobRequest {
    /** Maximum number of jobs per bulk request. */
    public static final int MAX_JOBS = 100;

    private final List<BulkJobItem> jobs;
    private final Map<String, Object> payload;

    private BulkJobRequest(Builder b) {
        this.jobs = List.copyOf(b.jobs);
        Map<String, Object> m = new LinkedHashMap<>();
        List<Map<String, Object>> items = new ArrayList<>(jobs.size());
        for (BulkJobItem item : jobs) {
            items.add(item.toPayload());
        }
        m.put("jobs", Collections.unmodifiableList(items));
        b.putShared(m);
        this.payload = Collections.unmodifiableMap(m);
    }

    public static Builder builder() {
        return new Builder();
    }

    public List<BulkJobItem> jobs() {
        return jobs;
    }

    /** The JSON object sent to the API. */
    public Map<String, Object> toPayload() {
        return payload;
    }

    @Override
    public String toString() {
        return "BulkJobRequest" + payload;
    }

    /** Builder for {@link BulkJobRequest}. Not thread-safe. */
    public static final class Builder extends JobOptionsBuilder<Builder> {
        private final List<BulkJobItem> jobs = new ArrayList<>();

        private Builder() {
        }

        @Override
        Builder self() {
            return this;
        }

        /** Adds a job whose file is named after the video title. */
        public Builder addJob(String url) {
            jobs.add(new BulkJobItem(url, null));
            return this;
        }

        /** Adds a job with a custom file name (without extension). */
        public Builder addJob(String url, String filename) {
            jobs.add(new BulkJobItem(url, filename));
            return this;
        }

        /** Adds several items. */
        public Builder addJobs(List<BulkJobItem> items) {
            for (BulkJobItem item : items) {
                jobs.add(Objects.requireNonNull(item, "item"));
            }
            return this;
        }

        /**
         * @throws IllegalArgumentException when there are no jobs or more than {@value BulkJobRequest#MAX_JOBS}
         */
        public BulkJobRequest build() {
            if (jobs.isEmpty()) {
                throw new IllegalArgumentException("A bulk request needs at least one job");
            }
            if (jobs.size() > MAX_JOBS) {
                throw new IllegalArgumentException("A bulk request accepts at most " + MAX_JOBS + " jobs, got " + jobs.size());
            }
            return new BulkJobRequest(this);
        }
    }
}
