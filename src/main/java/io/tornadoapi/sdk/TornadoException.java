package io.tornadoapi.sdk;

/**
 * Base class of every exception thrown by the SDK.
 *
 * <p>All SDK exceptions are unchecked, so they can be caught selectively from Java and
 * behave naturally in Kotlin. Messages never contain the API key.
 */
public class TornadoException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public TornadoException(String message) {
        super(message);
    }

    public TornadoException(String message, Throwable cause) {
        super(message, cause);
    }
}
