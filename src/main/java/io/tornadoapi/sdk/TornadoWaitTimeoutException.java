package io.tornadoapi.sdk;

import io.tornadoapi.sdk.model.Batch;
import io.tornadoapi.sdk.model.Job;

import java.time.Duration;

/**
 * {@link TornadoClient#waitForJob} or {@link TornadoClient#waitForBatch} reached its maximum wait
 * before the job or batch finished.
 *
 * <p>The job is <strong>not</strong> cancelled: it keeps running on the server. Keep polling it, or
 * rely on a webhook, rather than cancelling and resubmitting (each cancelled attempt that already
 * downloaded data is billed).
 */
public class TornadoWaitTimeoutException extends TornadoException {
    private static final long serialVersionUID = 1L;

    private final String resourceId;
    private final Duration timeout;
    private final transient Job lastJob;
    private final transient Batch lastBatch;

    TornadoWaitTimeoutException(String resourceId, Duration timeout, Job lastJob, Batch lastBatch, String lastStatus) {
        super((lastJob != null ? "Job " : "Batch ") + resourceId + " did not finish within " + timeout
                + " (last status: " + lastStatus + ")");
        this.resourceId = resourceId;
        this.timeout = timeout;
        this.lastJob = lastJob;
        this.lastBatch = lastBatch;
    }

    /** Job ID or batch ID that was awaited. */
    public String getResourceId() {
        return resourceId;
    }

    /** Maximum wait that was exceeded. */
    public Duration getTimeout() {
        return timeout;
    }

    /** Last job state seen by {@code waitForJob}, or {@code null} for a batch wait. */
    public Job getLastJob() {
        return lastJob;
    }

    /** Last batch state seen by {@code waitForBatch}, or {@code null} for a job wait. */
    public Batch getLastBatch() {
        return lastBatch;
    }
}
