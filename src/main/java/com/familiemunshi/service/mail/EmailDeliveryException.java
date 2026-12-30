package com.familiemunshi.service.mail;

public class EmailDeliveryException extends RuntimeException {

    /** true when a later attempt may succeed (429, 5xx, network). */
    private final boolean retryable;

    public EmailDeliveryException(String message, boolean retryable) {
        super(message);
        this.retryable = retryable;
    }

    public EmailDeliveryException(String message, boolean retryable, Throwable cause) {
        super(message, cause);
        this.retryable = retryable;
    }

    public boolean isRetryable() {
        return retryable;
    }
}
