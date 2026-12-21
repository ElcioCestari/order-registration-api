package com.brotherselectronics.orderregistration.ordering.services;

import com.brotherselectronics.orderregistration.inventory.StockReservations;
import com.brotherselectronics.orderregistration.ordering.repositories.OrderIdempotencyKeyRepository;
import com.brotherselectronics.orderregistration.ordering.repositories.OrderRepository;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** The reconciliations counter for orphan reservations, without a database. */
class OrderReconciliationUnitTest {
    private final StockReservations stock = mock(StockReservations.class);
    private final OrderRepository orders = mock(OrderRepository.class);
    private final SimpleMeterRegistry registry = new SimpleMeterRegistry();
    private final OrderReconciliation reconciliation = new OrderReconciliation(stock, orders,
            mock(OrderIdempotencyKeyRepository.class), Clock.systemUTC(), registry);

    @Test
    void releaseOrphanReservations_countsOnlyTheReservationsWithNoOrder() {
        when(stock.findHeldPastExpiry(any())).thenReturn(List.of("orphan", "real"));
        when(orders.existsById("real")).thenReturn(true);

        reconciliation.releaseOrphanReservations();

        assertThat(registry.counter("reconciliations", "type", "orphan_reservation").count()).isEqualTo(1);
    }
}
