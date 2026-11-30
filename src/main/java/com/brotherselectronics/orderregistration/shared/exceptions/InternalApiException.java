package com.brotherselectronics.orderregistration.shared.exceptions;

public class InternalApiException extends RuntimeException {
    public InternalApiException() {
        super("Internal error in api");
    }

}
