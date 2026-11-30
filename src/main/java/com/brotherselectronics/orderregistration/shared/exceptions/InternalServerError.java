package com.brotherselectronics.orderregistration.shared.exceptions;

public class InternalServerError extends RuntimeException {

    public InternalServerError() {
        super("Ops! Algo deu errado, tente novamente mais tarde.");
    }
}
