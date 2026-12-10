package com.brotherselectronics.orderregistration.payment.gateway;

import com.brotherselectronics.orderregistration.payment.gateway.PaymentGateway.ChargeResult;
import com.brotherselectronics.orderregistration.payment.gateway.SimulatedPaymentGateway.SimulatedResult;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static com.brotherselectronics.orderregistration.payment.domain.entities.PaymentMethod.CREDIT_CARD;
import static com.brotherselectronics.orderregistration.payment.domain.entities.PaymentMethod.PIX;
import static org.assertj.core.api.Assertions.assertThat;

class SimulatedPaymentGatewayTest {

    @Test
    void charge_whenConfiguredToApprove_thenApprovesEveryCharge() {
        SimulatedPaymentGateway gateway = new SimulatedPaymentGateway(SimulatedResult.APPROVE);

        assertThat(gateway.charge("o1", new BigDecimal("10.00"), PIX)).isEqualTo(ChargeResult.APPROVED);
        assertThat(gateway.charge("o2", new BigDecimal("99999.99"), CREDIT_CARD)).isEqualTo(ChargeResult.APPROVED);
    }

    @Test
    void charge_whenConfiguredToReject_thenRejectsEveryCharge() {
        SimulatedPaymentGateway gateway = new SimulatedPaymentGateway(SimulatedResult.REJECT);

        assertThat(gateway.charge("o1", new BigDecimal("10.00"), PIX)).isEqualTo(ChargeResult.REJECTED);
        assertThat(gateway.charge("o2", new BigDecimal("0.01"), CREDIT_CARD)).isEqualTo(ChargeResult.REJECTED);
    }
}
