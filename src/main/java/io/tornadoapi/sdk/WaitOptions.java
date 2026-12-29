package io.tornadoapi.sdk;

import java.time.Duration;
import java.util.Objects;

/**
 * Polling settings for {@link TornadoClient#waitForJob} and {@link TornadoClient#waitForBatch}.
 *
 * <p>Defaults: one status request every 3 seconds (the documentation suggests polling every 2 to
 * 5 seconds as a starting point), for at most 30 minutes.
 *
 * <p>The maximum wait also bounds the requests and their retries. Only the last request can pass it,
 * by 1 second at most.
 */
public final class WaitOptions {
    public static final Duration DEFAULT_POLL_INTERVAL = Duration.ofSeconds(3);
    public static final Duration DEFAULT_TIMEOUT = Duration.ofMinutes(30);

    private static final WaitOptions DEFAULTS = new WaitOptions(DEFAULT_POLL_INTERVAL, DEFAULT_TIMEOUT);

    private final Duration pollInterval;
    private final Duration timeout;

    private WaitOptions(Duration pollInterval, Duration timeout) {
        Objects.requireNonNull(pollInterval, "pollInterval");
        Objects.requireNonNull(timeout, "timeout");
        if (pollInterval.isNegative() || pollInterval.isZero()) {
            throw new IllegalArgumentException("pollInterval must be positive");
        }
        if (timeout.isNegative() || timeout.isZero()) {
            throw new IllegalArgumentException("timeout must be positive");
        }
        this.pollInterval = pollInterval;
        this.timeout = timeout;
    }

    /** Default settings: poll every 3 seconds, give up after 30 minutes. */
    public static WaitOptions defaults() {
        return DEFAULTS;
    }

    /** Poll every {@code pollInterval}, give up after {@code timeout}. */
    public static WaitOptions of(Duration pollInterval, Duration timeout) {
        return new WaitOptions(pollInterval, timeout);
    }

    /** Same poll interval, different maximum wait. */
    public WaitOptions withTimeout(Duration timeout) {
        return new WaitOptions(pollInterval, timeout);
    }

    /** Same maximum wait, different poll interval. */
    public WaitOptions withPollInterval(Duration pollInterval) {
        return new WaitOptions(pollInterval, timeout);
    }

    public Duration getPollInterval() {
        return pollInterval;
    }

    public Duration getTimeout() {
        return timeout;
    }

    @Override
    public String toString() {
        return "WaitOptions{pollInterval=" + pollInterval + ", timeout=" + timeout + '}';
    }
}
