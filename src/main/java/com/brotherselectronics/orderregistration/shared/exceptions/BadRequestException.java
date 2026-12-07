package com.brotherselectronics.orderregistration.shared.exceptions;

/** The request is well formed but asks for something the rules refuse (HTTP 400). */
public class BadRequestException extends RuntimeException {
    public BadRequestException(String message) {
        super(message);
    }
}
