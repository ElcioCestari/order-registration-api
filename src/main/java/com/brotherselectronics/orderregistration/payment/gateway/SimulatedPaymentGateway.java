package com.brotherselectronics.orderregistration.payment.gateway;

import com.brotherselectronics.orderregistration.payment.domain.entities.PaymentMethod;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/**
 * Answers every charge the same way, as configured in {@code app.payment.simulator.result} (APPROVE or REJECT,
 * default APPROVE). The result comes from the configuration only, never from the request, so a customer cannot
 * choose it; switching it takes a restart.
 */
@Component
public class SimulatedPaymentGateway implements PaymentGateway {

    private final ChargeResult result;

    public SimulatedPaymentGateway(@Value("${app.payment.simulator.result}") SimulatedResult result) {
        this.result = result == SimulatedResult.APPROVE ? ChargeResult.APPROVED : ChargeResult.REJECTED;
    }

    @Override
    public ChargeResult charge(String orderId, BigDecimal amount, PaymentMethod method) {
        return result;
    }

    /** The values {@code app.payment.simulator.result} accepts. */
    public enum SimulatedResult {
        APPROVE,
        REJECT
    }
}
