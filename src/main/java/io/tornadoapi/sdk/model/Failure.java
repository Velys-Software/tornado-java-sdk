package io.tornadoapi.sdk.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/**
 * The {@code failure} object of a job, present when {@code failure_kind} is set.
 *
 * @param kind               same value as {@code failure_kind}, for example {@code geo_blocked}
 * @param message            same text as the job's {@code error}
 * @param detectedBy         {@code precheck}, {@code native}, {@code destination} or {@code worker}
 * @param allowedCountries   {@code geo_blocked} only: ISO codes where the video is available
 * @param blockedCountries   {@code geo_blocked} only: ISO codes where the video is blocked
 * @param scheduledStartUnix {@code live_upcoming} only: scheduled start, Unix seconds UTC
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record Failure(
        @JsonProperty("kind") String kind,
        @JsonProperty("message") String message,
        @JsonProperty("detected_by") String detectedBy,
        @JsonProperty("allowed_countries") List<String> allowedCountries,
        @JsonProperty("blocked_countries") List<String> blockedCountries,
        @JsonProperty("scheduled_start_unix") Long scheduledStartUnix) {

    public Failure {
        allowedCountries = ModelLists.copy(allowedCountries);
        blockedCountries = ModelLists.copy(blockedCountries);
    }
}
