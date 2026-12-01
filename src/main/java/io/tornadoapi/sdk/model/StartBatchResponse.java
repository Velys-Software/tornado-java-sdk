package io.tornadoapi.sdk.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Response of {@code POST /batch/{id}/start}.
 *
 * @param batchId     the batch UUID
 * @param startedJobs jobs newly resumed or parked by this call (can be 0 on a repeated start)
 * @param status      new batch status ({@code processing})
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record StartBatchResponse(
        @JsonProperty("batch_id") String batchId,
        @JsonProperty("started_jobs") Integer startedJobs,
        @JsonProperty("status") BatchStatus status) {
}
