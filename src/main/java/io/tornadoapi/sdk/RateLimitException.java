package io.tornadoapi.sdk;

import com.fasterxml.jackson.databind.JsonNode;

import java.time.Duration;
import java.util.List;
import java.util.Map;

/** HTTP 429: request rate, server capacity or an account quota reached. {@link #getRetryAfter()} carries the server's retry advice when given. */
public class RateLimitException extends TornadoApiException {
    private static final long serialVersionUID = 1L;

    public RateLimitException(int statusCode, String errorCode, String apiMessage, String body,
                 JsonNode bodyJson, Duration retryAfter, Map<String, List<String>> headers) {
        super(statusCode, errorCode, apiMessage, body, bodyJson, retryAfter, headers);
    }
}
