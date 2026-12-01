package io.tornadoapi.sdk.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/**
 * Response of {@code PATCH /batch/{id}/jobs}. Renames are processed one by one, so a successful
 * response can carry partial errors.
 *
 * @param updated number of jobs renamed
 * @param errors  error messages of the renames that failed
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record RenameBatchJobsResponse(
        @JsonProperty("updated") Integer updated,
        @JsonProperty("errors") List<String> errors) {

    public RenameBatchJobsResponse {
        errors = ModelLists.copy(errors);
    }
}
