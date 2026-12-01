package io.tornadoapi.sdk.webhook;

/**
 * {@code type} of a per-job webhook (the {@code webhook_url} given with a job).
 * Organization endpoints use their own {@code event} names, such as {@code job.completed}.
 */
public enum WebhookEventType {
    /** A worker picked up the job. */
    JOB_PROCESSING("job_processing"),
    /** The file was delivered. */
    JOB_COMPLETED("job_completed"),
    /** Technical failure. */
    JOB_FAILED("job_failed"),
    /** Content warning (private, geo-blocked, members-only...). */
    JOB_WARNING("job_warning"),
    /** The job was skipped. */
    JOB_SKIPPED("job_skipped"),
    /** Every job of a batch is done. */
    BATCH_COMPLETED("batch_completed"),
    /** Progress update (with {@code enable_progress_webhook}). */
    PROGRESS("progress"),
    /** Missing or unknown to this SDK version. */
    UNKNOWN(null);

    private final String apiValue;

    WebhookEventType(String apiValue) {
        this.apiValue = apiValue;
    }

    /** Value of the {@code type} field. */
    public String apiValue() {
        return apiValue;
    }

    /** Maps a {@code type} value; unknown or {@code null} values map to {@link #UNKNOWN}. */
    public static WebhookEventType fromApiValue(String value) {
        if (value != null) {
            for (WebhookEventType t : values()) {
                if (t.apiValue != null && t.apiValue.equals(value)) {
                    return t;
                }
            }
        }
        return UNKNOWN;
    }
}
