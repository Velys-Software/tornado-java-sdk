package io.tornadoapi.sdk.model;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Query parameters of {@code GET /jobs}. Unset values are not sent: the server returns 20 jobs from
 * offset 0, every status, newest first.
 *
 * <pre>{@code
 * ListJobsParams params = ListJobsParams.builder().limit(50).status(JobStatus.FAILED).build();
 * }</pre>
 */
public final class ListJobsParams {
    private static final ListJobsParams NONE = new ListJobsParams(null, null, null);

    private final Integer limit;
    private final Integer offset;
    private final JobStatus status;

    private ListJobsParams(Integer limit, Integer offset, JobStatus status) {
        this.limit = limit;
        this.offset = offset;
        this.status = status;
    }

    /** No parameter: server defaults. */
    public static ListJobsParams none() {
        return NONE;
    }

    public static Builder builder() {
        return new Builder();
    }

    public Integer limit() {
        return limit;
    }

    public Integer offset() {
        return offset;
    }

    public JobStatus status() {
        return status;
    }

    /** Query string parameters, in a stable order. */
    public Map<String, String> toQuery() {
        Map<String, String> q = new LinkedHashMap<>();
        if (limit != null) {
            q.put("limit", Integer.toString(limit));
        }
        if (offset != null) {
            q.put("offset", Integer.toString(offset));
        }
        if (status != null) {
            q.put("status", status.filterValue());
        }
        return q;
    }

    @Override
    public String toString() {
        return "ListJobsParams" + toQuery();
    }

    /** Builder for {@link ListJobsParams}. */
    public static final class Builder {
        private Integer limit;
        private Integer offset;
        private JobStatus status;

        private Builder() {
        }

        /** Number of jobs to return, at least 1. The server caps values above 100 at 100. */
        public Builder limit(int limit) {
            if (limit < 1) {
                throw new IllegalArgumentException("limit must be at least 1");
            }
            this.limit = limit;
            return this;
        }

        /** Number of jobs to skip, at least 0. */
        public Builder offset(int offset) {
            if (offset < 0) {
                throw new IllegalArgumentException("offset must not be negative");
            }
            this.offset = offset;
            return this;
        }

        /** Only jobs with this status. */
        public Builder status(JobStatus status) {
            if (status == JobStatus.UNKNOWN) {
                throw new IllegalArgumentException("UNKNOWN cannot be used as a filter");
            }
            this.status = status;
            return this;
        }

        public ListJobsParams build() {
            return new ListJobsParams(limit, offset, status);
        }
    }
}
