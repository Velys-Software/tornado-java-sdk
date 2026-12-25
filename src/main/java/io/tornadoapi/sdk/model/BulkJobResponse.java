package io.tornadoapi.sdk.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/**
 * Response of {@code POST /jobs/bulk}.
 *
 * <p>The {@code batchId} is for reference only: it does not create a {@code GET /batch/{id}}
 * resource. Follow each job with {@code GET /jobs/{id}}. Compare {@code totalJobs} with the number
 * of submitted items: individual enqueue failures can produce a smaller count.
 *
 * @param batchId      grouping ID
 * @param totalJobs    number of jobs accepted
 * @param jobIds       IDs of the accepted jobs
 * @param rejectedJobs positions in the submitted jobs (from 0) of the items that could not be queued; submit them again. Empty when every item was accepted
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record BulkJobResponse(
        @JsonProperty("batch_id") String batchId,
        @JsonProperty("total_jobs") Integer totalJobs,
        @JsonProperty("job_ids") List<String> jobIds,
        @JsonProperty("rejected_jobs") List<Integer> rejectedJobs) {

    public BulkJobResponse {
        jobIds = ModelLists.copy(jobIds);
        rejectedJobs = ModelLists.copy(rejectedJobs);
    }

    /** A response whose items were all accepted. */
    public BulkJobResponse(String batchId, Integer totalJobs, List<String> jobIds) {
        this(batchId, totalJobs, jobIds, null);
    }
}
