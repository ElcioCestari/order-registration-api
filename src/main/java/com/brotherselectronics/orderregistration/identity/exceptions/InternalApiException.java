package com.brotherselectronics.orderregistration.identity.exceptions;

public class InternalApiException extends RuntimeException {
    public InternalApiException() {
        super("Internal error in api");
    }

}
