package io.tornadoapi.sdk;

import com.fasterxml.jackson.databind.JsonNode;

import java.time.Duration;
import java.util.List;
import java.util.Map;

/** HTTP 400, 413, 415 or 422: the request was refused as invalid (bad parameter, body too large, wrong content type). */
public class BadRequestException extends TornadoApiException {
    private static final long serialVersionUID = 1L;

    public BadRequestException(int statusCode, String errorCode, String apiMessage, String body,
                 JsonNode bodyJson, Duration retryAfter, Map<String, List<String>> headers) {
        super(statusCode, errorCode, apiMessage, body, bodyJson, retryAfter, headers);
    }
}
