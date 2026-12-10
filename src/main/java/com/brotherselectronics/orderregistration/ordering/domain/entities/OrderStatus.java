package com.brotherselectronics.orderregistration.ordering.domain.entities;

/** PENDING_PAYMENT → CONFIRMED | PAYMENT_FAILED | EXPIRED. Payment (steps 13 and 15) makes the transitions. */
public enum OrderStatus {
    /** Placed: the stock is reserved and waits for payment. */
    PENDING_PAYMENT,
    /** Paid: the reserved stock left the shelf. */
    CONFIRMED,
    /** Payment refused: the reserved stock went back. */
    PAYMENT_FAILED,
    /** Nobody paid within the payment window (app.inventory.reservation-ttl): the reserved stock went back. */
    EXPIRED
}
