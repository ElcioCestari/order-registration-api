package com.brotherselectronics.orderregistration.payment.services;

import com.brotherselectronics.orderregistration.ordering.OrderPayments;
import com.brotherselectronics.orderregistration.ordering.PendingOrder;
import com.brotherselectronics.orderregistration.payment.domain.entities.Payment;
import com.brotherselectronics.orderregistration.payment.repositories.PaymentRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

import static com.brotherselectronics.orderregistration.payment.domain.entities.PaymentStatus.PROCESSING;
import static com.brotherselectronics.orderregistration.payment.domain.entities.PaymentStatus.REJECTED;

/**
 * Step 15: finishes payments that stopped half way, so no order waits forever and no reservation stays held.
 *
 * <p>Paying writes the payment and then the order, with no transaction between them (a dual write). Whatever
 * stops in between leaves the order PENDING_PAYMENT, so the routine compares each pending order with its
 * payment and finishes what disagrees:
 *
 * <ul>
 *   <li>decided more than {@code decided-grace} ago: the order is finished as the payment says;</li>
 *   <li>PROCESSING for more than {@code unanswered-after} (no answer from the gateway): the payment is rejected
 *   and the order fails, giving the stock back. Safe with the simulator, which moves no money; a real gateway
 *   would be asked for the charge's status first (see {@code PaymentGateway});</li>
 *   <li>anything newer: the request may still be finishing it, so it waits for the next run.</li>
 * </ul>
 *
 * <p>Nothing is marked: the pending order and its payment are the whole state. Every action is a conditional
 * update or an idempotent call, so running it again, or on two instances at once, changes nothing. One order
 * that fails does not stop the others; the next run tries it again.
 */
@Slf4j
@Service
public class PaymentReconciliation {

    private final OrderPayments orderPayments;
    private final PaymentRepository payments;
    private final OrderFinisher orderFinisher;
    private final Clock clock;
    private final Duration decidedGrace;
    private final Duration unansweredAfter;

    PaymentReconciliation(OrderPayments orderPayments, PaymentRepository payments, OrderFinisher orderFinisher,
                          Clock clock,
                          @Value("${app.payment.reconciliation.decided-grace}") Duration decidedGrace,
                          @Value("${app.payment.reconciliation.unanswered-after}") Duration unansweredAfter) {
        this.orderPayments = orderPayments;
        this.payments = payments;
        this.orderFinisher = orderFinisher;
        this.clock = clock;
        this.decidedGrace = decidedGrace;
        this.unansweredAfter = unansweredAfter;
    }

    @Scheduled(fixedDelayString = "${app.payment.reconciliation.interval}")
    public void reconcile() {
        Instant now = clock.instant();
        // a payment always comes after its order, so a younger order cannot have anything to finish yet
        for (PendingOrder order : orderPayments.findAwaitingPayment(now.minus(decidedGrace))) {
            try {
                payments.findById(order.orderId()).ifPresent(payment -> reconcile(payment, now));
            } catch (RuntimeException e) {
                log.error("Could not reconcile order {}", order.orderId(), e);
            }
        }
    }

    private void reconcile(Payment payment, Instant now) {
        String orderId = payment.getOrderId();
        if (payment.getStatus() == PROCESSING) {
            boolean unanswered = payment.getCreatedAt().isBefore(now.minus(unansweredAfter));
            if (unanswered && payments.decide(orderId, REJECTED, now)) {
                log.warn("Payment of order {} had no answer since {}: rejected", orderId, payment.getCreatedAt());
                orderFinisher.finish(orderId, REJECTED);
            }
        } else if (payment.getDecidedAt().isBefore(now.minus(decidedGrace))) {
            orderFinisher.finish(orderId, payment.getStatus());
            log.warn("Order {} finished by the reconciliation: payment {}", orderId, payment.getStatus());
        }
    }
}
