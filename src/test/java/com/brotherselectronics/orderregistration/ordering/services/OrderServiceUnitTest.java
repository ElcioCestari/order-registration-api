package com.brotherselectronics.orderregistration.ordering.services;

import com.brotherselectronics.orderregistration.catalog.ProductCatalog;
import com.brotherselectronics.orderregistration.catalog.ProductSnapshot;
import com.brotherselectronics.orderregistration.identity.UserDirectory;
import com.brotherselectronics.orderregistration.inventory.ReservationResult;
import com.brotherselectronics.orderregistration.inventory.StockReservations;
import com.brotherselectronics.orderregistration.ordering.domain.entities.Order;
import com.brotherselectronics.orderregistration.ordering.dtos.OrderItemRequestDTO;
import com.brotherselectronics.orderregistration.ordering.dtos.OrderRequestDTO;
import com.brotherselectronics.orderregistration.ordering.repositories.OrderIdempotencyKeyRepository;
import com.brotherselectronics.orderregistration.ordering.repositories.OrderRepository;
import com.brotherselectronics.orderregistration.shared.exceptions.ConflictException;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** The orders.placed counter, without a database. */
class OrderServiceUnitTest {
    private final OrderRepository orders = mock(OrderRepository.class);
    private final OrderIdempotencyKeyRepository keys = mock(OrderIdempotencyKeyRepository.class);
    private final ProductCatalog catalog = mock(ProductCatalog.class);
    private final UserDirectory users = mock(UserDirectory.class);
    private final StockReservations stock = mock(StockReservations.class);
    private final SimpleMeterRegistry registry = new SimpleMeterRegistry();
    private final OrderService service =
            new OrderService(orders, keys, catalog, users, stock, Clock.systemUTC(), registry);

    @Test
    void place_countsTheCreatedOrder() {
        acceptingEverythingBut(new ReservationResult.Reserved());

        place();

        assertThat(registry.counter("orders.placed").count()).isEqualTo(1);
    }

    @Test
    void place_whenOutOfStock_thenCountsNothing() {
        acceptingEverythingBut(new ReservationResult.OutOfStock("p1"));

        assertThatThrownBy(this::place).isInstanceOf(ConflictException.class);

        assertThat(registry.counter("orders.placed").count()).isZero();
    }

    private void place() {
        service.place("ana", "key-1", new OrderRequestDTO(List.of(new OrderItemRequestDTO("p1", 1))));
    }

    private void acceptingEverythingBut(ReservationResult reservation) {
        when(users.findIdByUsername("ana")).thenReturn(Optional.of("c1"));
        when(keys.insertIfAbsent(any())).thenReturn(true);
        when(catalog.findActive(any()))
                .thenReturn(List.of(new ProductSnapshot("p1", "Mouse", new BigDecimal("25.90"))));
        when(stock.reserve(any(), any())).thenReturn(reservation);
        when(orders.insert(any(Order.class))).thenAnswer(call -> call.getArgument(0));
    }
}
