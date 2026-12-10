package com.brotherselectronics.orderregistration.shared.exceptions;

/**
 * The request is well formed but cannot be processed as sent, such as an Idempotency-Key reused with a different
 * body (HTTP 422).
 */
public class UnprocessableEntityException extends RuntimeException {
    public UnprocessableEntityException(String message) {
        super(message);
    }
}
