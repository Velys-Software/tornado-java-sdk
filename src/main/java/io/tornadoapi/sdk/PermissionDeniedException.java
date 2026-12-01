package io.tornadoapi.sdk;

import com.fasterxml.jackson.databind.JsonNode;

import java.time.Duration;
import java.util.List;
import java.util.Map;

/** HTTP 403: for example a trial that ended, a paused key, a paused budget, a suspended subscription, an IP not allowed, or a storage quota reached. See {@link #getErrorCode()}. */
public class PermissionDeniedException extends TornadoApiException {
    private static final long serialVersionUID = 1L;

    public PermissionDeniedException(int statusCode, String errorCode, String apiMessage, String body,
                 JsonNode bodyJson, Duration retryAfter, Map<String, List<String>> headers) {
        super(statusCode, errorCode, apiMessage, body, bodyJson, retryAfter, headers);
    }
}
