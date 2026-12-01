package io.tornadoapi.sdk.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/**
 * A page of {@code GET /jobs}, newest first.
 *
 * @param jobs   jobs of this page
 * @param total  matching jobs before pagination
 * @param limit  page size requested
 * @param offset jobs skipped
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record JobList(
        @JsonProperty("jobs") List<Job> jobs,
        @JsonProperty("total") Long total,
        @JsonProperty("limit") Integer limit,
        @JsonProperty("offset") Integer offset) {

    public JobList {
        jobs = ModelLists.copy(jobs);
    }
}
