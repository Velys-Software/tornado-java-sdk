package io.tornadoapi.sdk.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/**
 * A playlist, channel or Spotify show batch, as returned by {@code GET /batch/{id}}. Counters use
 * the historical "episodes" names for every kind of batch.
 *
 * @param id                batch UUID
 * @param showUrl           original playlist, channel or show URL
 * @param status            batch status
 * @param folder            folder prefix, or {@code null}
 * @param totalEpisodes     jobs in the batch
 * @param completedEpisodes jobs completed successfully
 * @param failedEpisodes    jobs that failed (content warnings included)
 * @param skippedEpisodes   jobs skipped
 * @param episodeJobs       job UUIDs
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record Batch(
        @JsonProperty("id") String id,
        @JsonProperty("show_url") String showUrl,
        @JsonProperty("status") BatchStatus status,
        @JsonProperty("folder") String folder,
        @JsonProperty("total_episodes") Integer totalEpisodes,
        @JsonProperty("completed_episodes") Integer completedEpisodes,
        @JsonProperty("failed_episodes") Integer failedEpisodes,
        @JsonProperty("skipped_episodes") Integer skippedEpisodes,
        @JsonProperty("episode_jobs") List<String> episodeJobs) {

    public Batch {
        if (status == null) {
            status = BatchStatus.UNKNOWN;
        }
        episodeJobs = ModelLists.copy(episodeJobs);
    }

    /** Completed + failed + skipped jobs. */
    public int doneCount() {
        return orZero(completedEpisodes) + orZero(failedEpisodes) + orZero(skippedEpisodes);
    }

    /**
     * {@code true} when the batch is over: status {@code completed} or {@code finished}, or
     * completed + failed + skipped reached the total (the documented completion rule).
     */
    public boolean isDone() {
        if (status == BatchStatus.COMPLETED || status == BatchStatus.FINISHED) {
            return true;
        }
        if (status == BatchStatus.PAUSED) {
            return false;
        }
        int total = orZero(totalEpisodes);
        return total > 0 && doneCount() >= total;
    }

    /** Progress in percent, 0 to 100, following the documented formula. 0 when the total is unknown. */
    public double progressPercent() {
        int total = orZero(totalEpisodes);
        if (total <= 0) {
            return 0.0;
        }
        return Math.min(100.0, doneCount() * 100.0 / total);
    }

    private static int orZero(Integer v) {
        return v == null ? 0 : v;
    }
}
