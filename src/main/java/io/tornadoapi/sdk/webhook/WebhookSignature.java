package io.tornadoapi.sdk.webhook;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Parsed {@code X-Tornado-Signature} header of a per-job webhook, documented as
 * {@code t=<unix-seconds>,v1=<hex-hmac>}.
 *
 * <p>The documentation states the header format, that verification must use the exact raw request
 * bytes, and that timestamps outside your replay window must be rejected. It does not state the
 * HMAC algorithm nor the exact signed message, so this class does not compute the HMAC: compute it
 * as the signing contract given to your account describes, then call {@link #matches(String)},
 * which compares in constant time.
 *
 * @param timestamp  value of {@code t}, Unix seconds
 * @param signatures values of {@code v1}, lower-case hex
 */
public record WebhookSignature(long timestamp, List<String> signatures) {

    public WebhookSignature {
        signatures = List.copyOf(signatures);
    }

    /**
     * Parses a {@code t=<unix-seconds>,v1=<hex-hmac>} header value.
     *
     * @throws WebhookVerificationException when the header is missing or malformed
     */
    public static WebhookSignature parse(String headerValue) {
        if (headerValue == null || headerValue.isBlank()) {
            throw new WebhookVerificationException("Missing " + TornadoWebhooks.SIGNATURE_HEADER + " header");
        }
        Long t = null;
        List<String> v1 = new ArrayList<>();
        for (String part : headerValue.split(",")) {
            String p = part.trim();
            int eq = p.indexOf('=');
            if (eq <= 0) {
                throw new WebhookVerificationException("Malformed " + TornadoWebhooks.SIGNATURE_HEADER + " header");
            }
            String key = p.substring(0, eq).trim();
            String value = p.substring(eq + 1).trim();
            if (key.equals("t")) {
                if (t != null) {
                    throw new WebhookVerificationException("Duplicate t= in " + TornadoWebhooks.SIGNATURE_HEADER + " header");
                }
                try {
                    t = Long.parseLong(value);
                } catch (NumberFormatException e) {
                    throw new WebhookVerificationException("Invalid t= in " + TornadoWebhooks.SIGNATURE_HEADER + " header", e);
                }
            } else if (key.equals("v1")) {
                if (value.isEmpty() || !isHex(value)) {
                    throw new WebhookVerificationException("Invalid v1= in " + TornadoWebhooks.SIGNATURE_HEADER + " header");
                }
                v1.add(value.toLowerCase(Locale.ROOT));
            }
        }
        if (t == null) {
            throw new WebhookVerificationException("Missing t= in " + TornadoWebhooks.SIGNATURE_HEADER + " header");
        }
        if (v1.isEmpty()) {
            throw new WebhookVerificationException("Missing v1= in " + TornadoWebhooks.SIGNATURE_HEADER + " header");
        }
        return new WebhookSignature(t, v1);
    }

    /** Signing time as an {@link Instant}. */
    public Instant signedAt() {
        return Instant.ofEpochSecond(timestamp);
    }

    /** {@code true} when {@code |now - t| <= tolerance}. */
    public boolean isWithinTolerance(Duration tolerance, Instant now) {
        Objects.requireNonNull(tolerance, "tolerance");
        Objects.requireNonNull(now, "now");
        try {
            return Math.abs(Math.subtractExact(now.getEpochSecond(), timestamp)) <= tolerance.getSeconds();
        } catch (ArithmeticException e) {
            return false;
        }
    }

    /**
     * Rejects a timestamp outside the replay window.
     *
     * @throws WebhookVerificationException when {@code |now - t| > tolerance}
     */
    public void checkTimestamp(Duration tolerance, Instant now) {
        if (!isWithinTolerance(tolerance, now)) {
            throw new WebhookVerificationException("Webhook timestamp outside the accepted window of " + tolerance);
        }
    }

    /**
     * Compares, in constant time, a hex digest you computed with every {@code v1} value of the
     * header. Case-insensitive.
     */
    public boolean matches(String expectedHexDigest) {
        if (expectedHexDigest == null || expectedHexDigest.isEmpty()) {
            return false;
        }
        byte[] expected = expectedHexDigest.toLowerCase(Locale.ROOT).getBytes(StandardCharsets.US_ASCII);
        boolean match = false;
        for (String s : signatures) {
            match |= MessageDigest.isEqual(expected, s.getBytes(StandardCharsets.US_ASCII));
        }
        return match;
    }

    @Override
    public String toString() {
        return "WebhookSignature{timestamp=" + timestamp + ", signatures=" + signatures.size() + '}';
    }

    private static boolean isHex(String s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            boolean hex = (c >= '0' && c <= '9') || (c >= 'a' && c <= 'f') || (c >= 'A' && c <= 'F');
            if (!hex) {
                return false;
            }
        }
        return true;
    }
}
