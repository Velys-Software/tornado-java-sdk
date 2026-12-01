package io.tornadoapi.sdk.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Response of {@code POST /jobs/{id}/retry}: a new job was created, the original is unchanged.
 *
 * @param jobId         UUID of the new job
 * @param originalJobId UUID of the original job
 * @param message       success message
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record RetryJobResponse(
        @JsonProperty("job_id") String jobId,
        @JsonProperty("original_job_id") String originalJobId,
        @JsonProperty("message") String message) {
}
