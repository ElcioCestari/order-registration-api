package com.brotherselectronics.orderregistration.payment.services;

import com.brotherselectronics.orderregistration.ordering.OrderPayments;
import com.brotherselectronics.orderregistration.ordering.PendingOrder;
import com.brotherselectronics.orderregistration.payment.domain.entities.Payment;
import com.brotherselectronics.orderregistration.payment.domain.entities.PaymentStatus;
import com.brotherselectronics.orderregistration.payment.repositories.PaymentRepository;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Optional;

import static com.brotherselectronics.orderregistration.payment.domain.entities.PaymentStatus.EXPIRED;
import static com.brotherselectronics.orderregistration.payment.domain.entities.PaymentStatus.PROCESSING;
import static com.brotherselectronics.orderregistration.payment.domain.entities.PaymentStatus.REJECTED;

/**
 * Step 15: finishes every order left waiting for payment, so no reservation stays held forever.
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
 *   <li>no payment, and the order older than {@code unpaid-after}: nobody paid in time, so the order expires and
 *   the stock goes back (15.2);</li>
 *   <li>anything newer: the request may still be finishing it, so it waits for the next run.</li>
 * </ul>
 *
 * <p>Expiring races with a payment arriving at the same moment. The payment document (keyed by the order id)
 * decides: the routine claims it with an EXPIRED payment, and only one of the two inserts can win. If the
 * routine wins, POST /payments answers 409; if the payment wins, the routine leaves the order to it.
 *
 * <p>Nothing else is marked: the pending order and its payment are the whole state. Every action is a
 * conditional write or an idempotent call, so running it again, or on two instances at once, changes nothing.
 * One order that fails does not stop the others; the next run tries it again.
 */
@Slf4j
@Service
public class PaymentReconciliation {

    private final OrderPayments orderPayments;
    private final PaymentRepository payments;
    private final OrderFinisher orderFinisher;
    private final Clock clock;
    private final MeterRegistry meterRegistry;
    private final Duration decidedGrace;
    private final Duration unansweredAfter;
    private final Duration unpaidAfter;

    PaymentReconciliation(OrderPayments orderPayments, PaymentRepository payments, OrderFinisher orderFinisher,
                          Clock clock, MeterRegistry meterRegistry,
                          @Value("${app.payment.reconciliation.decided-grace}") Duration decidedGrace,
                          @Value("${app.payment.reconciliation.unanswered-after}") Duration unansweredAfter,
                          @Value("${app.payment.reconciliation.unpaid-after}") Duration unpaidAfter) {
        this.orderPayments = orderPayments;
        this.payments = payments;
        this.orderFinisher = orderFinisher;
        this.clock = clock;
        this.meterRegistry = meterRegistry;
        this.decidedGrace = decidedGrace;
        this.unansweredAfter = unansweredAfter;
        this.unpaidAfter = unpaidAfter;
    }

    @Scheduled(fixedDelayString = "${app.payment.reconciliation.interval}")
    public void reconcile() {
        Instant now = clock.instant();
        // a payment always comes after its order, so a younger order cannot have anything to finish yet
        for (PendingOrder order : orderPayments.findAwaitingPayment(now.minus(decidedGrace))) {
            try {
                Optional<Payment> payment = payments.findById(order.orderId());
                if (payment.isPresent()) {
                    reconcile(payment.get(), now);
                } else if (order.placedAt().isBefore(now.minus(unpaidAfter))) {
                    expire(order, now);
                }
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
                countPayment(REJECTED);
                orderFinisher.finish(orderId, REJECTED);
                countAction("unanswered_payment");
            }
        } else if (payment.getStatus() == EXPIRED || payment.getDecidedAt().isBefore(now.minus(decidedGrace))) {
            // an EXPIRED payment is only written by this routine, so nobody else is finishing its order
            orderFinisher.finish(orderId, payment.getStatus());
            countAction("unfinished_order");
            log.warn("Order {} finished by the reconciliation: payment {}", orderId, payment.getStatus());
        }
    }

    /** Claims the order with an EXPIRED payment; only if that insert wins is the order expired. */
    private void expire(PendingOrder order, Instant now) {
        Payment expired = Payment.builder()
                .orderId(order.orderId())
                .customerId(order.customerId())
                .status(EXPIRED)
                .createdAt(now)
                .decidedAt(now)
                .build();
        if (payments.insertIfAbsent(expired)) {
            countPayment(EXPIRED);
            orderFinisher.finish(order.orderId(), EXPIRED);
            countAction("expired_order");
            log.info("Order {} placed at {} was not paid in time: expired", order.orderId(), order.placedAt());
        }
        // otherwise a payment arrived first: it finishes the order, or the next run reconciles it
    }

    private void countPayment(PaymentStatus result) {
        meterRegistry.counter("payments.decided", "result", result.name().toLowerCase(Locale.ROOT)).increment();
    }

    private void countAction(String type) {
        meterRegistry.counter("reconciliations", "type", type).increment();
    }
}
