package io.tornadoapi.sdk.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Response of {@code GET /spotify/show/{id}/hasVideo}.
 *
 * @param showId          the Spotify show ID queried
 * @param hasVideo        {@code true} when at least one episode has a video variant
 * @param episodesScanned episodes inspected
 * @param totalEpisodes   episodes listed by the show
 * @param determinate     {@code true} when the answer is authoritative; when {@code false}, a
 *                        {@code hasVideo == false} only covers the inspected portion
 * @param cached          {@code true} when served from the server-side cache (not billed)
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record SpotifyShowVideo(
        @JsonProperty("show_id") String showId,
        @JsonProperty("has_video") Boolean hasVideo,
        @JsonProperty("episodes_scanned") Integer episodesScanned,
        @JsonProperty("total_episodes") Integer totalEpisodes,
        @JsonProperty("determinate") Boolean determinate,
        @JsonProperty("cached") Boolean cached) {
}
