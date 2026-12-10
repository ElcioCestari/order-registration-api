package com.brotherselectronics.orderregistration.payment.services;

import com.brotherselectronics.orderregistration.ordering.OrderPayments;
import com.brotherselectronics.orderregistration.payment.domain.entities.PaymentStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Finishes an order as its decided payment says. Used by the payment itself and by the reconciliation; the
 * order side is idempotent, so finishing twice changes nothing.
 */
@Component
@RequiredArgsConstructor
class OrderFinisher {

    private final OrderPayments orderPayments;

    void finish(String orderId, PaymentStatus decided) {
        switch (decided) {
            case APPROVED -> orderPayments.markPaid(orderId);
            case REJECTED -> orderPayments.markPaymentFailed(orderId);
            case EXPIRED -> orderPayments.markExpired(orderId);
            default -> throw new IllegalArgumentException(
                    "Payment of order %s is %s, not decided".formatted(orderId, decided));
        }
    }
}
