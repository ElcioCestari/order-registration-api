package com.brotherselectronics.orderregistration.payment.domain.entities;

/** How the customer pays. Simulated: no card data is asked for or kept. */
public enum PaymentMethod {
    PIX,
    CREDIT_CARD,
    DEBIT_CARD
}
