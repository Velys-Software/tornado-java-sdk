package io.tornadoapi.sdk;

import com.fasterxml.jackson.databind.JsonNode;

import java.time.Duration;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * The API answered with a non-2xx HTTP status.
 *
 * <p>The documented error body is a JSON object with an {@code error} field (either a stable code
 * such as {@code rate_limit_exceeded} or a human-readable sentence) and sometimes a {@code message}
 * and extra fields. Some rejections have no JSON body at all (empty body or plain text); in that
 * case {@link #getErrorCode()} is {@code null} and the plain text, if any, is in
 * {@link #getApiMessage()}.
 *
 * <p>Branch on {@link #getStatusCode()} first, then on {@link #getErrorCode()} when the endpoint
 * documents a stable code. Subclasses exist for the common statuses.
 */
public class TornadoApiException extends TornadoException {
    private static final long serialVersionUID = 1L;

    private final int statusCode;
    private final String errorCode;
    private final String apiMessage;
    private final String body;
    private final transient JsonNode bodyJson;
    private final Duration retryAfter;
    private final transient Map<String, List<String>> headers;

    public TornadoApiException(int statusCode, String errorCode, String apiMessage, String body,
                               JsonNode bodyJson, Duration retryAfter, Map<String, List<String>> headers) {
        super(buildMessage(statusCode, errorCode, apiMessage));
        this.statusCode = statusCode;
        this.errorCode = errorCode;
        this.apiMessage = apiMessage;
        this.body = body == null ? "" : body;
        this.bodyJson = bodyJson;
        this.retryAfter = retryAfter;
        this.headers = headers == null ? Collections.emptyMap() : headers;
    }

    private static String buildMessage(int statusCode, String errorCode, String apiMessage) {
        StringBuilder sb = new StringBuilder("HTTP ").append(statusCode);
        if (errorCode != null && !errorCode.isEmpty()) {
            sb.append(' ').append(errorCode);
        }
        if (apiMessage != null && !apiMessage.isEmpty()) {
            sb.append(": ").append(apiMessage);
        }
        return sb.toString();
    }

    /** HTTP status code returned by the API. */
    public int getStatusCode() {
        return statusCode;
    }

    /** Value of the {@code error} field of the JSON body, or {@code null} when there is none. */
    public String getErrorCode() {
        return errorCode;
    }

    /**
     * Value of the {@code message} field of the JSON body, or the plain-text body when the
     * response was not JSON. {@code null} when absent.
     */
    public String getApiMessage() {
        return apiMessage;
    }

    /** Raw response body (possibly empty). Any occurrence of the API key is redacted. */
    public String getBody() {
        return body;
    }

    /** Parsed JSON body, or {@code null} when the body is empty or not JSON. */
    public JsonNode getBodyJson() {
        return bodyJson;
    }

    /**
     * Retry advice from the {@code Retry-After} header or, when the header is absent, from the
     * {@code retry_after} field of the JSON body. {@code null} when the response gave none.
     */
    public Duration getRetryAfter() {
        return retryAfter;
    }

    /** Response headers (header names in lower case). */
    public Map<String, List<String>> getHeaders() {
        return headers;
    }

    static TornadoApiException of(int status, String errorCode, String apiMessage, String body,
                                  JsonNode bodyJson, Duration retryAfter, Map<String, List<String>> headers) {
        switch (status) {
            case 400:
            case 413:
            case 415:
            case 422:
                return new BadRequestException(status, errorCode, apiMessage, body, bodyJson, retryAfter, headers);
            case 401:
                return new AuthenticationException(status, errorCode, apiMessage, body, bodyJson, retryAfter, headers);
            case 403:
                return new PermissionDeniedException(status, errorCode, apiMessage, body, bodyJson, retryAfter, headers);
            case 404:
                return new NotFoundException(status, errorCode, apiMessage, body, bodyJson, retryAfter, headers);
            case 409:
                return new ConflictException(status, errorCode, apiMessage, body, bodyJson, retryAfter, headers);
            case 429:
                return new RateLimitException(status, errorCode, apiMessage, body, bodyJson, retryAfter, headers);
            default:
                if (status >= 500 && status <= 599) {
                    return new ServerException(status, errorCode, apiMessage, body, bodyJson, retryAfter, headers);
                }
                return new TornadoApiException(status, errorCode, apiMessage, body, bodyJson, retryAfter, headers);
        }
    }
}
