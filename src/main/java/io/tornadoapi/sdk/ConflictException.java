package io.tornadoapi.sdk;

import com.fasterxml.jackson.databind.JsonNode;

import java.time.Duration;
import java.util.List;
import java.util.Map;

/** HTTP 409: for example a stored file that cannot be proven to belong to the job on {@code DELETE /jobs/{id}/file}. */
public class ConflictException extends TornadoApiException {
    private static final long serialVersionUID = 1L;

    public ConflictException(int statusCode, String errorCode, String apiMessage, String body,
                 JsonNode bodyJson, Duration retryAfter, Map<String, List<String>> headers) {
        super(statusCode, errorCode, apiMessage, body, bodyJson, retryAfter, headers);
    }
}
