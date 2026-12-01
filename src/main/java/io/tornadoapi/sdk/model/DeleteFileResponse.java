package io.tornadoapi.sdk.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Response of {@code DELETE /jobs/{id}/file}.
 *
 * @param message      success message
 * @param jobId        the job ID
 * @param deletedKey   key deleted by the single-file path (absent for multi-clip jobs)
 * @param deletedFiles number of clip files deleted by the multi-clip path (absent for single files)
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record DeleteFileResponse(
        @JsonProperty("message") String message,
        @JsonProperty("job_id") String jobId,
        @JsonProperty("deleted_key") String deletedKey,
        @JsonProperty("deleted_files") Integer deletedFiles) {
}
