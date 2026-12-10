package com.brotherselectronics.orderregistration.payment.gateway;

import com.brotherselectronics.orderregistration.payment.domain.entities.PaymentMethod;

import java.math.BigDecimal;

/**
 * Port to whoever decides a charge. Today only {@link SimulatedPaymentGateway}; a real gateway would be another
 * adapter, and nothing else in the module would change.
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
