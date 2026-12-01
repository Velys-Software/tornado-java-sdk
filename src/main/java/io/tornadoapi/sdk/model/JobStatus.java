package io.tornadoapi.sdk.model;

import com.fasterxml.jackson.annotation.JsonCreator;

/**
 * Job status, as returned in the {@code status} field of {@code GET /jobs/{id}} and
 * {@code GET /jobs}.
 *
 * <p>{@link #UNKNOWN} is an SDK-side fallback for a value this version does not know; it is never
 * sent to the API.
 */
public enum JobStatus {
    /** Queued, waiting for a worker. */
    PENDING("Pending", "pending", false),
    /** Being downloaded, processed or uploaded. */
    PROCESSING("Processing", "processing", false),
    /** The file was delivered. */
    COMPLETED("Completed", "completed", true),
    /** Processing failed (technical failure, destination refusal or account refusal at pickup). */
    FAILED("Failed", "failed", true),
    /** The source refused the content, or a worker-side limit was hit. */
    WARNING("Warning", "warning", true),
    /** Deliberately not processed (for example a DRM-protected audio-only Spotify episode). */
    SKIPPED("Skipped", "skipped", true),
    /** Cancelled by you with {@code DELETE /jobs/{id}}. */
    CANCELLED("Cancelled", "cancelled", true),
    /** Cancelled by a Tornado API operator. */
    CANCELLED_BY_ADMIN("CancelledByAdmin", "cancelled_by_admin", true),
    /** A status value unknown to this SDK version. */
    UNKNOWN(null, null, false);

    private final String apiValue;
    private final String filterValue;
    private final boolean terminal;

    JobStatus(String apiValue, String filterValue, boolean terminal) {
        this.apiValue = apiValue;
        this.filterValue = filterValue;
        this.terminal = terminal;
    }

    /** Value as written in job responses, for example {@code "CancelledByAdmin"}. */
    public String apiValue() {
        return apiValue;
    }

    /** Value accepted by the {@code status} filter of {@code GET /jobs}, for example {@code "cancelled_by_admin"}. */
    public String filterValue() {
        return filterValue;
    }

    /** {@code true} for a final status: the job will not change any more. */
    public boolean isTerminal() {
        return terminal;
    }

    /** Parses a status from a job response. Unknown values map to {@link #UNKNOWN}. */
    @JsonCreator
    public static JobStatus fromApiValue(String value) {
        if (value != null) {
            for (JobStatus s : values()) {
                if (s.apiValue != null && s.apiValue.equals(value)) {
                    return s;
                }
            }
        }
        return UNKNOWN;
    }
}
