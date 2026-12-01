package io.tornadoapi.sdk.model;

import com.fasterxml.jackson.annotation.JsonCreator;

/** Batch status returned by {@code GET /batch/{id}}. */
public enum BatchStatus {
    /** Created with {@code paused: true}, waiting for {@code POST /batch/{id}/start}. */
    PAUSED("paused"),
    /** Episodes or videos are being downloaded. */
    PROCESSING("processing"),
    /** Every job finished successfully (no failure, nothing skipped). */
    COMPLETED("completed"),
    /** Every job is done, but some failed or were skipped. */
    FINISHED("finished"),
    /** A status value unknown to this SDK version. */
    UNKNOWN(null);

    private final String apiValue;

    BatchStatus(String apiValue) {
        this.apiValue = apiValue;
    }

    /** Value as written by the API, for example {@code "finished"}. */
    public String apiValue() {
        return apiValue;
    }

    /** Parses a status from a batch response. Unknown values map to {@link #UNKNOWN}. */
    @JsonCreator
    public static BatchStatus fromApiValue(String value) {
        if (value != null) {
            for (BatchStatus s : values()) {
                if (s.apiValue != null && s.apiValue.equals(value)) {
                    return s;
                }
            }
        }
        return UNKNOWN;
    }
}
