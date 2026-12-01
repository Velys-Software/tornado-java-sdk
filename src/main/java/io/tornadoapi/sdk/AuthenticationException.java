package io.tornadoapi.sdk;

import com.fasterxml.jackson.databind.JsonNode;

import java.time.Duration;
import java.util.List;
import java.util.Map;

/** HTTP 401: the {@code x-api-key} header is missing, or the key is unknown or revoked. */
public class AuthenticationException extends TornadoApiException {
    private static final long serialVersionUID = 1L;

    public AuthenticationException(int statusCode, String errorCode, String apiMessage, String body,
                 JsonNode bodyJson, Duration retryAfter, Map<String, List<String>> headers) {
        super(statusCode, errorCode, apiMessage, body, bodyJson, retryAfter, headers);
    }
}
