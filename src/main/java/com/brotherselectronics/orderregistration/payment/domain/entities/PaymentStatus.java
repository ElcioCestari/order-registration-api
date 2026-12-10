package com.brotherselectronics.orderregistration.payment.domain.entities;

/** PROCESSING → APPROVED | REJECTED, or EXPIRED from the start. */
public enum PaymentStatus {
    /** Recorded before the gateway answers; one that stays here was interrupted (step 15 reconciles it). */
    PROCESSING,
    /** The gateway approved the charge: the order is CONFIRMED. */
    APPROVED,
    /** The gateway refused the charge: the order is PAYMENT_FAILED. */
    REJECTED,
    /**
     * Nobody paid within the payment window: recorded by the reconciliation, with no method and no charge, so
     * that a payment arriving at the same moment finds the order taken and gets a 409. The order is EXPIRED.
     */
    EXPIRED
}
