package io.tornadoapi.sdk;

/**
 * The request did not get a complete HTTP response: connection refused or reset, DNS failure, TLS
 * error, or the request timed out ({@link TornadoTimeoutException}).
 *
 * <p>For a request that creates jobs ({@code POST /jobs}, {@code POST /jobs/bulk},
 * {@code POST /jobs/{id}/retry}) the server may still have accepted it, and the message says so when
 * it is certain: list your jobs before submitting again.
 */
public class TornadoConnectionException extends TornadoException {
    private static final long serialVersionUID = 1L;

    public TornadoConnectionException(String message, Throwable cause) {
        super(message, cause);
    }
}
