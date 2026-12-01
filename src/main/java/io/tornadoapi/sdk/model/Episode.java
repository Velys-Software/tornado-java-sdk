package io.tornadoapi.sdk.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * One Spotify episode of a show batch created by {@code POST /jobs}.
 *
 * @param jobId       job UUID of this episode
 * @param url         episode URL
 * @param title       episode title
 * @param description episode description (absent in paused mode)
 * @param releaseDate release date (absent in paused mode)
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record Episode(
        @JsonProperty("job_id") String jobId,
        @JsonProperty("url") String url,
        @JsonProperty("title") String title,
        @JsonProperty("description") String description,
        @JsonProperty("release_date") String releaseDate) {
}
