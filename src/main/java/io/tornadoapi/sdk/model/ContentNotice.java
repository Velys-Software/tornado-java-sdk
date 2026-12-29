package io.tornadoapi.sdk.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Tells that the file of a {@code Completed} full-video job does not start at the beginning of the
 * video, because the first part of a live replay could not be retrieved. The job is not a failure:
 * the rest of the video is delivered.
 *
 * @param code                  {@code beginning_unavailable}
 * @param message               English sentence for humans; use the other fields in code
 * @param estimatedStartSeconds estimated position in the video at which the file starts, in seconds
 * @param firstServedSegment    sequence number of the first segment served by the source ({@code 0} is the beginning)
 * @param deliveredSeconds      measured duration of the file, in seconds; set only when the source serves just the end of a replay that it is still processing
 * @param sourceDurationSeconds duration of the video announced by the source, in seconds; set with {@code deliveredSeconds} only
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ContentNotice(
        @JsonProperty("code") String code,
        @JsonProperty("message") String message,
        @JsonProperty("estimated_start_seconds") Double estimatedStartSeconds,
        @JsonProperty("first_served_segment") Long firstServedSegment,
        @JsonProperty("delivered_seconds") Double deliveredSeconds,
        @JsonProperty("source_duration_seconds") Long sourceDurationSeconds) {
}
