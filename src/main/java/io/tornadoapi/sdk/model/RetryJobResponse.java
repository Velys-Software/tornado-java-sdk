package io.tornadoapi.sdk.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Response of {@code POST /jobs/{id}/retry}: a new job was created, the original is unchanged.
 *
 * @param jobId         UUID of the new job
 * @param originalJobId UUID of the original job
 * @param message       success message
 * @param reencodingNotice informational notice: a requested conversion will not be applied because re-encoding needs a paid plan; not an error
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record RetryJobResponse(
        @JsonProperty("job_id") String jobId,
        @JsonProperty("original_job_id") String originalJobId,
        @JsonProperty("message") String message,
        @JsonProperty("reencoding_notice") String reencodingNotice) {

    /** The components of version 0.1.0: the notice is {@code null}. */
    public RetryJobResponse(String jobId, String originalJobId, String message) {
        this(jobId, originalJobId, message, null);
    }
}
