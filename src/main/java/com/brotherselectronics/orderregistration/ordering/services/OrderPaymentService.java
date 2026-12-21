package com.brotherselectronics.orderregistration.ordering.services;

import com.brotherselectronics.orderregistration.inventory.StockReservations;
import com.brotherselectronics.orderregistration.ordering.OrderPayments;
import com.brotherselectronics.orderregistration.ordering.OrderToPay;
import com.brotherselectronics.orderregistration.ordering.PendingOrder;
import com.brotherselectronics.orderregistration.ordering.domain.entities.Order;
import com.brotherselectronics.orderregistration.ordering.domain.entities.OrderStatus;
import com.brotherselectronics.orderregistration.ordering.repositories.OrderRepository;
import com.brotherselectronics.orderregistration.shared.exceptions.ConflictException;
import com.brotherselectronics.orderregistration.shared.exceptions.NotFoundException;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import static com.brotherselectronics.orderregistration.ordering.domain.entities.OrderStatus.CONFIRMED;
import static com.brotherselectronics.orderregistration.ordering.domain.entities.OrderStatus.EXPIRED;
import static com.brotherselectronics.orderregistration.ordering.domain.entities.OrderStatus.PAYMENT_FAILED;
import static com.brotherselectronics.orderregistration.ordering.domain.entities.OrderStatus.PENDING_PAYMENT;

/**
 * Finishes orders once the payment is decided. The stock moves first and the order status after it, so a call
 * that stops half way is finished by simply calling again: the stock step is idempotent and the status moves in
 * one conditional update.
 *
 * <p>When a payment and a refusal race for the same order, the stock reservation picks the winner: only one of
 * confirm and release succeeds, and the loser gets a ConflictException before touching the order.
 */
@Service
@RequiredArgsConstructor
public class OrderPaymentService implements OrderPayments {

    private final OrderRepository orderRepository;
    private final StockReservations stockReservations;
    private final MeterRegistry meterRegistry;

    @Override
    public Optional<OrderToPay> findCustomerOrder(String orderId, String customerId) {
        return orderRepository.findByIdAndCustomerId(orderId, customerId)
                .map(order -> new OrderToPay(order.getId(), order.getCustomerId(), order.getTotal(),
                        order.getStatus() == PENDING_PAYMENT));
    }

    @Override
    public List<PendingOrder> findAwaitingPayment(Instant placedBefore) {
        return orderRepository.findByStatusAndCreatedAtBeforeOrderByCreatedAtAsc(PENDING_PAYMENT, placedBefore)
                .stream()
                .map(order -> new PendingOrder(order.getId(), order.getCustomerId(), order.getCreatedAt()))
                .toList();
    }

    @Override
    public void markPaid(String orderId) {
        switch (statusOf(orderId)) {
            case CONFIRMED -> {
                return;
            }
            case PAYMENT_FAILED -> throw new ConflictException(
                    "The payment of order %s was refused; it cannot be paid".formatted(orderId));
            case EXPIRED -> throw new ConflictException(
                    "Order %s expired without payment; it cannot be paid".formatted(orderId));
            default -> {
                // PENDING_PAYMENT: finish it below
            }
        }
        stockReservations.confirm(orderId);
        finish(orderId, CONFIRMED);
    }

    @Override
    public void markPaymentFailed(String orderId) {
        giveTheStockBack(orderId, PAYMENT_FAILED);
    }

    @Override
    public void markExpired(String orderId) {
        giveTheStockBack(orderId, EXPIRED);
    }

    /** PENDING_PAYMENT → {@code to} (PAYMENT_FAILED or EXPIRED), releasing the stock first. */
    private void giveTheStockBack(String orderId, OrderStatus to) {
        OrderStatus current = statusOf(orderId);
        if (current == to) {
            return;
        }
        if (current != PENDING_PAYMENT) {
            throw new ConflictException("Order %s is %s; it cannot become %s".formatted(orderId, current, to));
        }
        stockReservations.release(orderId);
        finish(orderId, to);
    }

    /** Counts the order only for the call that moved it, so finishing twice counts once. */
    private void finish(String orderId, OrderStatus to) {
        if (orderRepository.transition(orderId, PENDING_PAYMENT, to)) {
            meterRegistry.counter("orders.finished", "status", to.name().toLowerCase(Locale.ROOT)).increment();
        }
    }

    private OrderStatus statusOf(String orderId) {
        return orderRepository.findById(orderId)
                .map(Order::getStatus)
                .orElseThrow(() -> new NotFoundException("Order not found with id: " + orderId));
    }
}
