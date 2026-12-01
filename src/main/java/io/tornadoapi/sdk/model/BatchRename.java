package io.tornadoapi.sdk.model;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.Objects;

/**
 * One rename of {@code PATCH /batch/{id}/jobs}.
 *
 * @param jobId    job UUID, which must belong to the batch
 * @param filename new file name without extension (sanitized by the server)
 */
public record BatchRename(@JsonProperty("job_id") String jobId, @JsonProperty("filename") String filename) {
    public BatchRename {
        Objects.requireNonNull(jobId, "jobId");
        Objects.requireNonNull(filename, "filename");
    }

    public static BatchRename of(String jobId, String filename) {
        return new BatchRename(jobId, filename);
    }
}
