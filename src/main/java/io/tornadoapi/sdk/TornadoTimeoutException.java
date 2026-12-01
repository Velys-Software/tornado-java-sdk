package io.tornadoapi.sdk;

/**
 * One HTTP request exceeded the configured request timeout
 * ({@link TornadoClient.Builder#requestTimeout(java.time.Duration)}).
 */
public class TornadoTimeoutException extends TornadoConnectionException {
    private static final long serialVersionUID = 1L;

    public TornadoTimeoutException(String message, Throwable cause) {
        super(message, cause);
    }
}
