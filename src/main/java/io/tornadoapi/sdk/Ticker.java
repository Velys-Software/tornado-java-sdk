package io.tornadoapi.sdk;

import java.time.Duration;
import java.time.Instant;

/** Time source used for retries and polling. Replaceable in tests so no test sleeps for real. */
interface Ticker {
    long nanoTime();

    Instant now();

    void sleep(Duration duration) throws InterruptedException;

    Ticker SYSTEM = new Ticker() {
        @Override
        public long nanoTime() {
            return System.nanoTime();
        }

        @Override
        public Instant now() {
            return Instant.now();
        }

        @Override
        public void sleep(Duration duration) throws InterruptedException {
            if (!duration.isNegative() && !duration.isZero()) {
                Thread.sleep(duration.toMillis(), (int) (duration.toNanos() % 1_000_000L));
            }
        }
    };
}
