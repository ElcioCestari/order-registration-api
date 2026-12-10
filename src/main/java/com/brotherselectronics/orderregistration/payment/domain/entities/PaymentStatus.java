package com.brotherselectronics.orderregistration.payment.domain.entities;

/** PROCESSING → APPROVED | REJECTED. */
public enum PaymentStatus {
    /** Recorded before the gateway answers; one that stays here was interrupted (step 15 reconciles it). */
    PROCESSING,
    /** The gateway approved the charge: the order is CONFIRMED. */
    APPROVED,
    /** The gateway refused the charge: the order is PAYMENT_FAILED. */
    REJECTED
}
