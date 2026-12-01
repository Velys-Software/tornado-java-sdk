package io.tornadoapi.sdk.webhook;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;

/**
 * Helpers to receive Tornado API webhooks, limited to what the documentation describes.
 *
 * <h2>Organization endpoints with "Simple key" verification</h2>
 * Accept a request only when its {@value #KEY_HEADER} header equals the key shown once when the
 * endpoint was created:
 * <pre>{@code
 * if (!TornadoWebhooks.verifyKey(request.getHeader(TornadoWebhooks.KEY_HEADER), savedKey)) {
 *     return 401;
 * }
 * WebhookEvent event = TornadoWebhooks.parseEvent(rawBody);
 * }</pre>
 *
 * <h2>Per-job signature</h2>
 * When signing is enabled, the {@value #SIGNATURE_HEADER} header has the form
 * {@code t=<unix-seconds>,v1=<hex-hmac>}. {@link #parseSignature(String, Duration)} parses it and
 * rejects timestamps outside your replay window; compare the HMAC you compute over the raw body
 * with {@link WebhookSignature#matches(String)}. The documentation does not publish the HMAC
 * algorithm nor the exact signed message, so the SDK does not guess them.
 */
public final class TornadoWebhooks {
    /** Header carrying the shared key of an organization endpoint in "Simple key" mode. */
    public static final String KEY_HEADER = "X-Tornado-Webhook-Key";
    /** Header carrying the per-job signature, {@code t=<unix-seconds>,v1=<hex-hmac>}. */
    public static final String SIGNATURE_HEADER = "X-Tornado-Signature";
    /** A common replay window for {@link #parseSignature(String, Duration)}; choose your own. */
    public static final Duration DEFAULT_TOLERANCE = Duration.ofMinutes(5);

    private static final ObjectMapper MAPPER = JsonMapper.builder()
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

    private TornadoWebhooks() {
    }

    /**
     * Constant-time check of the {@value #KEY_HEADER} header against your saved key.
     *
     * @param receivedHeaderValue value of the header as received (may be {@code null})
     * @param expectedKey         the key saved when the endpoint was created
     * @return {@code false} when the header is missing, the expected key is missing or empty, or
     * the values differ
     */
    public static boolean verifyKey(String receivedHeaderValue, String expectedKey) {
        if (expectedKey == null || expectedKey.isEmpty() || receivedHeaderValue == null) {
            return false;
        }
        return MessageDigest.isEqual(
                receivedHeaderValue.getBytes(StandardCharsets.UTF_8),
                expectedKey.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Parses the {@value #SIGNATURE_HEADER} header and rejects a timestamp outside
     * {@code tolerance} of the current time.
     *
     * @throws WebhookVerificationException when the header is missing, malformed or too old/new
     */
    public static WebhookSignature parseSignature(String headerValue, Duration tolerance) {
        return parseSignature(headerValue, tolerance, Instant.now());
    }

    /** Same as {@link #parseSignature(String, Duration)} with an explicit current time. */
    public static WebhookSignature parseSignature(String headerValue, Duration tolerance, Instant now) {
        WebhookSignature signature = WebhookSignature.parse(headerValue);
        signature.checkTimestamp(tolerance, now);
        return signature;
    }

    /**
     * Parses a webhook body (per-job or organization shape).
     *
     * @throws WebhookVerificationException when the body is not a JSON object
     */
    public static WebhookEvent parseEvent(byte[] rawBody) {
        if (rawBody == null) {
            throw new WebhookVerificationException("Empty webhook body");
        }
        try {
            JsonNode node = MAPPER.readTree(rawBody);
            return toEvent(node);
        } catch (IOException e) {
            throw new WebhookVerificationException("Webhook body is not valid JSON", e);
        }
    }

    /** Same as {@link #parseEvent(byte[])} for a body already decoded as UTF-8 text. */
    public static WebhookEvent parseEvent(String rawBody) {
        if (rawBody == null) {
            throw new WebhookVerificationException("Empty webhook body");
        }
        return parseEvent(rawBody.getBytes(StandardCharsets.UTF_8));
    }

    private static WebhookEvent toEvent(JsonNode node) throws JsonProcessingException {
        if (node == null || !node.isObject()) {
            throw new WebhookVerificationException("Webhook body is not a JSON object");
        }
        return MAPPER.treeToValue(node, WebhookEvent.class);
    }
}
