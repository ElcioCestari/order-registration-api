package com.brotherselectronics.orderregistration.payment.gateway;

import com.brotherselectronics.orderregistration.payment.domain.entities.PaymentMethod;

import java.math.BigDecimal;

/**
 * Port to whoever decides a charge. Today only {@link SimulatedPaymentGateway}; a real gateway would be another
 * adapter.
 *
 * <p>A real gateway would also need a way to ask for a charge's status: the reconciliation rejects a payment left
 * without an answer, which is safe only while no money moves. With real charges it would ask first, and reject
 * only what the gateway never charged.
 */
public interface PaymentGateway {

    /** Charges {@code amount} for the order and answers whether it was approved. */
    ChargeResult charge(String orderId, BigDecimal amount, PaymentMethod method);

    /** What the gateway answered. */
    enum ChargeResult {
        APPROVED,
        REJECTED
    }
}
