package io.tornadoapi.sdk;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** Time source that records sleeps and advances a virtual clock instead of waiting. */
final class FakeTicker implements Ticker {
    private final Instant start = Instant.parse("2026-12-01T10:00:00Z");
    private long elapsedNanos;
    private final List<Duration> sleeps = new ArrayList<>();

    @Override
    public synchronized long nanoTime() {
        return elapsedNanos;
    }

    @Override
    public synchronized Instant now() {
        return start.plusNanos(elapsedNanos);
    }

    @Override
    public synchronized void sleep(Duration duration) {
        sleeps.add(duration);
        elapsedNanos += duration.toNanos();
    }

    synchronized List<Duration> sleeps() {
        return List.copyOf(sleeps);
    }
}
