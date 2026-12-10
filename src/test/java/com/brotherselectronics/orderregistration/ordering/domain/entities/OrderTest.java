package com.brotherselectronics.orderregistration.ordering.domain.entities;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OrderTest {

    @Test
    void place_computesSubtotalsAndTotalAndWaitsForPayment() {
        Instant now = Instant.parse("2026-12-07T12:00:00Z");
        Order order = Order.place("o1", "c1", List.of(
                OrderItem.of("p1", "Mouse", new BigDecimal("25.90"), 2),
                OrderItem.of("p2", "Cable", new BigDecimal("0.10"), 3)), now);

        assertThat(order.getItems()).extracting(OrderItem::subtotal)
                .containsExactly(new BigDecimal("51.80"), new BigDecimal("0.30"));
        assertThat(order.getTotal()).isEqualByComparingTo("52.10");
        assertThat(order.getStatus()).isEqualTo(OrderStatus.PENDING_PAYMENT);
        assertThat(order.getId()).isEqualTo("o1");
        assertThat(order.getCustomerId()).isEqualTo("c1");
        assertThat(order.getCreatedAt()).isEqualTo(now);
    }

    @Test
    void place_withoutItems_isRefused() {
        assertThatThrownBy(() -> Order.place("o1", "c1", List.of(), Instant.now()))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
