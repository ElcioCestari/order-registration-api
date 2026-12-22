package com.brotherselectronics.orderregistration.payment.services;

import com.brotherselectronics.orderregistration.identity.UserDirectory;
import com.brotherselectronics.orderregistration.ordering.OrderPayments;
import com.brotherselectronics.orderregistration.ordering.OrderToPay;
import com.brotherselectronics.orderregistration.payment.domain.entities.Payment;
import com.brotherselectronics.orderregistration.payment.domain.entities.PaymentStatus;
import com.brotherselectronics.orderregistration.payment.dtos.PaymentRequestDTO;
import com.brotherselectronics.orderregistration.payment.dtos.PaymentResponseDTO;
import com.brotherselectronics.orderregistration.payment.gateway.PaymentGateway;
import com.brotherselectronics.orderregistration.payment.gateway.PaymentGateway.ChargeResult;
import com.brotherselectronics.orderregistration.payment.repositories.PaymentRepository;
import com.brotherselectronics.orderregistration.shared.exceptions.ConflictException;
import com.brotherselectronics.orderregistration.shared.exceptions.NotFoundException;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.util.Locale;

import static com.brotherselectronics.orderregistration.payment.domain.entities.PaymentStatus.APPROVED;
import static com.brotherselectronics.orderregistration.payment.domain.entities.PaymentStatus.EXPIRED;
import static com.brotherselectronics.orderregistration.payment.domain.entities.PaymentStatus.PROCESSING;
import static com.brotherselectronics.orderregistration.payment.domain.entities.PaymentStatus.REJECTED;

@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentService {

    private final PaymentRepository payments;
    private final PaymentGateway gateway;
    private final OrderPayments orderPayments;
    private final OrderFinisher orderFinisher;
    private final UserDirectory userDirectory;
    private final Clock clock;
    private final MeterRegistry meterRegistry;

    /**
     * Pays one of the logged-in customer's orders: one attempt per order, for the order total.
     *
     * <p>Order of the steps: the payment is recorded (PROCESSING) before the gateway is called, the gateway's
     * answer is recorded, and only then is the order finished. The unique order id lets a single call through,
     * so two calls at the same moment never charge twice. If the process dies part way, {@link
     * PaymentReconciliation} finishes the order later.
     *
     * @throws NotFoundException an unknown order, or another customer's (answered alike)
     * @throws ConflictException the order does not wait for payment, already has a payment, expired a moment ago
     *     (the reconciliation claimed it first), or the reconciliation rejected this payment while the gateway
     *     took too long
     */
    public PaymentResponseDTO pay(String username, PaymentRequestDTO request) {
        String orderId = request.orderId();
        OrderToPay order = orderPayments.findCustomerOrder(orderId, customerIdOf(username))
                .orElseThrow(() -> new NotFoundException("Order not found with id: " + orderId));
        if (!order.awaitingPayment()) {
            throw new ConflictException("Order %s does not wait for payment".formatted(orderId));
        }

        Payment payment = Payment.builder()
                .orderId(orderId)
                .customerId(order.customerId())
                .method(request.method())
                .amount(order.total())
                .status(PROCESSING)
                .createdAt(clock.instant())
                .build();
        if (!payments.insertIfAbsent(payment)) {
            // the reconciliation claims an unpaid order with an EXPIRED payment
            boolean expired = payments.findById(orderId).map(Payment::getStatus).orElse(null) == EXPIRED;
            String reason = expired ? "Order %s expired without payment" : "Order %s already has a payment";
            throw new ConflictException(reason.formatted(orderId));
        }

        ChargeResult result = gateway.charge(orderId, order.total(), request.method());
        PaymentStatus status = result == ChargeResult.APPROVED ? APPROVED : REJECTED;
        if (!payments.decide(orderId, status, clock.instant())) {
            // the reconciliation decided it first (no answer for too long): its decision stands
            throw new ConflictException("Payment of order %s was already decided".formatted(orderId));
        }
        meterRegistry.counter("payments.decided", "result", status.name().toLowerCase(Locale.ROOT)).increment();
        log.info("Payment of order {} decided: {}, amount {}", orderId, status, order.total());
        orderFinisher.finish(orderId, status);
        payment.setStatus(status);
        return PaymentResponseDTO.from(payment);
    }

    /**
     * CUSTOMER: the payment of one of their own orders. Another customer's answers exactly like an order with no
     * payment (404), so trying ids reveals nothing.
     */
    public PaymentResponseDTO findMine(String username, String orderId) {
        return payments.findByOrderIdAndCustomerId(orderId, customerIdOf(username))
                .map(PaymentResponseDTO::from)
                .orElseThrow(() -> paymentNotFound(orderId));
    }

    /** ADMIN: the payment of any order. */
    public PaymentResponseDTO findByOrderId(String orderId) {
        return payments.findById(orderId)
                .map(PaymentResponseDTO::from)
                .orElseThrow(() -> paymentNotFound(orderId));
    }

    private String customerIdOf(String username) {
        return userDirectory.findIdByUsername(username)
                .orElseThrow(() -> new NotFoundException("No user named " + username));
    }

    private static NotFoundException paymentNotFound(String orderId) {
        return new NotFoundException("No payment for order " + orderId);
    }
}
