package com.brotherselectronics.orderregistration.ordering.services;

import com.brotherselectronics.orderregistration.inventory.StockReservations;
import com.brotherselectronics.orderregistration.ordering.domain.entities.Order;
import com.brotherselectronics.orderregistration.ordering.domain.entities.OrderItem;
import com.brotherselectronics.orderregistration.ordering.domain.entities.OrderStatus;
import com.brotherselectronics.orderregistration.ordering.repositories.OrderRepository;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static com.brotherselectronics.orderregistration.ordering.domain.entities.OrderStatus.CONFIRMED;
import static com.brotherselectronics.orderregistration.ordering.domain.entities.OrderStatus.PENDING_PAYMENT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** The orders.finished counter, without a database. */
class OrderPaymentServiceUnitTest {
    private final OrderRepository orders = mock(OrderRepository.class);
    private final SimpleMeterRegistry registry = new SimpleMeterRegistry();
    private final OrderPaymentService service =
            new OrderPaymentService(orders, mock(StockReservations.class), registry);

    @Test
    void markPaid_countsTheOrderOnlyForTheCallThatMovedIt() {
        pendingOrder();
        when(orders.transition("o1", PENDING_PAYMENT, CONFIRMED)).thenReturn(true, false);

        service.markPaid("o1");
        service.markPaid("o1");

        assertThat(finished("confirmed")).isEqualTo(1);
    }

    @Test
    void markExpired_countsTheOrderByItsStatus() {
        pendingOrder();
        when(orders.transition("o1", PENDING_PAYMENT, OrderStatus.EXPIRED)).thenReturn(true);

        service.markExpired("o1");

        assertThat(finished("expired")).isEqualTo(1);
    }

    private void pendingOrder() {
        when(orders.findById("o1")).thenReturn(Optional.of(Order.place("o1", "c1",
                List.of(OrderItem.of("p1", "Mouse", BigDecimal.ONE, 1)), Instant.EPOCH)));
    }

    private double finished(String status) {
        return registry.counter("orders.finished", "status", status).count();
    }
}
