package io.tornadoapi.sdk.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.ArrayList;
import java.util.List;

/**
 * Response of {@code POST /jobs}. Three documented shapes:
 * <ul>
 *   <li>single video: only {@code jobId};</li>
 *   <li>Spotify show: {@code batchId}, {@code totalEpisodes}, {@code paused}, {@code episodes},
 *       {@code episodeJobs};</li>
 *   <li>YouTube playlist or channel: {@code batchId}, {@code totalVideos}, {@code videoJobs}, and
 *       for a channel {@code channelId} and {@code playlistId}.</li>
 * </ul>
 *
 * @param jobId         UUID of the created job (single video)
 * @param batchId       UUID of the created batch (show, playlist or channel)
 * @param totalEpisodes number of episodes in the Spotify show
 * @param paused        whether the Spotify batch was created paused
 * @param episodes      Spotify episodes with their job IDs
 * @param episodeJobs   job IDs of the Spotify episodes (legacy field)
 * @param totalVideos   number of videos in the playlist or channel
 * @param videoJobs     job IDs of the playlist or channel videos
 * @param channelId     YouTube channel ID (channel URL)
 * @param playlistId    uploads playlist ID (channel URL)
 * @param reencodingNotice informational notice: a requested conversion will not be applied because re-encoding needs a paid plan; not an error
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record CreateJobResponse(
        @JsonProperty("job_id") String jobId,
        @JsonProperty("batch_id") String batchId,
        @JsonProperty("total_episodes") Integer totalEpisodes,
        @JsonProperty("paused") Boolean paused,
        @JsonProperty("episodes") List<Episode> episodes,
        @JsonProperty("episode_jobs") List<String> episodeJobs,
        @JsonProperty("total_videos") Integer totalVideos,
        @JsonProperty("video_jobs") List<String> videoJobs,
        @JsonProperty("channel_id") String channelId,
        @JsonProperty("playlist_id") String playlistId,
        @JsonProperty("reencoding_notice") String reencodingNotice) {

    public CreateJobResponse {
        episodes = ModelLists.copy(episodes);
        episodeJobs = ModelLists.copy(episodeJobs);
        videoJobs = ModelLists.copy(videoJobs);
    }

    /** The components of version 0.1.0: the notice is {@code null}. */
    public CreateJobResponse(String jobId, String batchId, Integer totalEpisodes, Boolean paused,
            List<Episode> episodes, List<String> episodeJobs, Integer totalVideos, List<String> videoJobs,
            String channelId, String playlistId) {
        this(jobId, batchId, totalEpisodes, paused, episodes, episodeJobs, totalVideos, videoJobs, channelId,
                playlistId, null);
    }

    /** {@code true} when the URL created a batch (show, playlist or channel) instead of one job. */
    public boolean isBatch() {
        return batchId != null;
    }

    /**
     * Every job ID created by this request: the single job, or the jobs of the batch.
     */
    public List<String> allJobIds() {
        if (jobId != null) {
            return List.of(jobId);
        }
        if (!videoJobs.isEmpty()) {
            return videoJobs;
        }
        if (!episodeJobs.isEmpty()) {
            return episodeJobs;
        }
        List<String> ids = new ArrayList<>();
        for (Episode e : episodes) {
            if (e.jobId() != null) {
                ids.add(e.jobId());
            }
        }
        return List.copyOf(ids);
    }
}
