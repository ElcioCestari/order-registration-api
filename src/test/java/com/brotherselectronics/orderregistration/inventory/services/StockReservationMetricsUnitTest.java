package com.brotherselectronics.orderregistration.inventory.services;

import com.brotherselectronics.orderregistration.inventory.ReservationItem;
import com.brotherselectronics.orderregistration.inventory.domain.entities.StockReservation;
import com.brotherselectronics.orderregistration.inventory.repositories.InventoryRepository;
import com.brotherselectronics.orderregistration.inventory.repositories.StockReservationRepository;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.util.List;

import static com.brotherselectronics.orderregistration.inventory.domain.entities.ReservationStatus.INTERRUPTED;
import static com.brotherselectronics.orderregistration.inventory.domain.entities.ReservationStatus.RESERVED;
import static com.brotherselectronics.orderregistration.inventory.domain.entities.ReservationStatus.RESERVING;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** The stock.reservations and interrupted reservation counters, without a database. */
class StockReservationMetricsUnitTest {
    private final InventoryRepository inventory = mock(InventoryRepository.class);
    private final StockReservationRepository reservations = mock(StockReservationRepository.class);
    private final SimpleMeterRegistry registry = new SimpleMeterRegistry();
    private final StockReservationService service = new StockReservationService(inventory, reservations,
            Clock.systemUTC(), Duration.ofMinutes(15), registry);

    @Test
    void reserve_whenEverythingIsHeld_thenCountsReserved() {
        when(reservations.insertIfAbsent(any())).thenReturn(true);
        when(inventory.reserve("p1", "o1", 1)).thenReturn(true);
        when(reservations.transition("o1", RESERVING, RESERVED)).thenReturn(true);

        service.reserve("o1", List.of(new ReservationItem("p1", 1)));

        assertThat(reservationsCounted("reserved")).isEqualTo(1);
    }

    @Test
    void reserve_whenStockIsShort_thenCountsOutOfStock() {
        when(reservations.insertIfAbsent(any())).thenReturn(true);

        service.reserve("o1", List.of(new ReservationItem("p1", 1)));

        assertThat(reservationsCounted("out_of_stock")).isEqualTo(1);
        assertThat(reservationsCounted("reserved")).isZero();
    }

    @Test
    void giveBack_countsTheInterruptedReservationItDeleted() {
        StockReservation stopped = StockReservation.builder()
                .orderId("o1").status(INTERRUPTED).lines(List.of()).build();
        when(reservations.findByStatus(INTERRUPTED)).thenReturn(List.of(stopped));
        when(reservations.deleteIfStatus("o1", INTERRUPTED)).thenReturn(true);

        new InterruptedReservations(reservations, inventory, Clock.systemUTC(), registry, Duration.ofMinutes(5))
                .giveBack();

        assertThat(registry.counter("reconciliations", "type", "interrupted_reservation").count()).isEqualTo(1);
    }

    private double reservationsCounted(String outcome) {
        return registry.counter("stock.reservations", "outcome", outcome).count();
    }
}
