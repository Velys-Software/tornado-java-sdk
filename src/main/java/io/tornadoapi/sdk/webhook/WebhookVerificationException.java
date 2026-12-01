package io.tornadoapi.sdk.webhook;

import io.tornadoapi.sdk.TornadoException;

/** A webhook header is missing, malformed, outside the replay window, or does not match. */
public class WebhookVerificationException extends TornadoException {
    private static final long serialVersionUID = 1L;

    public WebhookVerificationException(String message) {
        super(message);
    }

    public WebhookVerificationException(String message, Throwable cause) {
        super(message, cause);
    }
}
