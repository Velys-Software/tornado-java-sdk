package io.tornadoapi.sdk.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Response of {@code DELETE /jobs/{id}}.
 *
 * @param message human-readable outcome
 * @param jobId   the job ID
 * @param status  {@code cancelled} (the job was still queued and is gone) or {@code cancelling}
 *                (in flight: the worker aborts at its next checkpoint; poll the job for its final status)
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record CancelJobResponse(
        @JsonProperty("message") String message,
        @JsonProperty("job_id") String jobId,
        @JsonProperty("status") String status) {

    /** {@code true} when the job was in flight and the worker will stop at its next checkpoint. */
    public boolean isCancelling() {
        return "cancelling".equals(status);
    }
}
