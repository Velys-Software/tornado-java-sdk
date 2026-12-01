package io.tornadoapi.sdk.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Response of {@code POST /is-short}: classification from the real video dimensions.
 *
 * @param isShort         {@code true} when the video is vertical (height greater than width)
 * @param videoType       {@code short}, {@code video} or {@code live}
 * @param width           width in pixels; may be {@code null} for a live stream
 * @param height          height in pixels; may be {@code null} for a live stream
 * @param aspectRatio     height / width; may be {@code null} when dimensions are missing
 * @param durationSeconds duration in seconds (informational, not used to classify)
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record IsShortResult(
        @JsonProperty("is_short") Boolean isShort,
        @JsonProperty("video_type") String videoType,
        @JsonProperty("width") Integer width,
        @JsonProperty("height") Integer height,
        @JsonProperty("aspect_ratio") Double aspectRatio,
        @JsonProperty("duration_seconds") Long durationSeconds) {
}
