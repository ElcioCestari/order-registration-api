package com.brotherselectronics.orderregistration.inventory.services;

import com.brotherselectronics.orderregistration.inventory.domain.entities.InventoryItem;
import com.brotherselectronics.orderregistration.inventory.domain.entities.InventoryItem.Hold;
import com.brotherselectronics.orderregistration.inventory.domain.entities.ReservationStatus;
import com.brotherselectronics.orderregistration.inventory.domain.entities.StockReservation;
import com.brotherselectronics.orderregistration.inventory.domain.entities.StockReservation.Line;
import com.brotherselectronics.orderregistration.inventory.repositories.InventoryRepository;
import com.brotherselectronics.orderregistration.inventory.repositories.StockReservationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.time.Instant;
import java.util.List;

import static com.brotherselectronics.orderregistration.inventory.domain.entities.ReservationStatus.CONFIRMED;
import static com.brotherselectronics.orderregistration.inventory.domain.entities.ReservationStatus.RELEASED;
import static com.brotherselectronics.orderregistration.inventory.domain.entities.ReservationStatus.RESERVED;
import static org.assertj.core.api.Assertions.assertThat;

/** Stock written before the holds existed: units counted in reserved, with no order recorded. */
@SpringBootTest
class HoldsBackfillTest {

    @Autowired
    private HoldsBackfill backfill;
    @Autowired
    private StockReservationService service;
    @Autowired
    private InventoryRepository inventory;
    @Autowired
    private StockReservationRepository reservations;

    @BeforeEach
    void setUp() {
        inventory.deleteAll();
        reservations.deleteAll();
    }

    @Test
    void recordsTheHoldsOfReservationsWaitingForPayment_once() {
        inventory.save(new InventoryItem("p1", 10, 3, 7));
        saveReservation("waiting", RESERVED, 3);
        saveReservation("released", RELEASED, 4);
        saveReservation("confirmed", CONFIRMED, 5);

        backfill.afterSingletonsInstantiated();
        backfill.afterSingletonsInstantiated();

        InventoryItem item = inventory.findById("p1").orElseThrow();
        assertThat(item).isEqualTo(new InventoryItem("p1", 10, 3, 7));
        assertThat(item.getHolds()).containsExactly(new Hold("waiting", 3));
    }

    @Test
    void afterTheBackfill_anOldReservationCanBeReleased() {
        inventory.save(new InventoryItem("p1", 10, 3, 7));
        saveReservation("waiting", RESERVED, 3);

        backfill.afterSingletonsInstantiated();
        service.release("waiting");

        assertThat(inventory.findById("p1")).contains(new InventoryItem("p1", 10, 0, 10));
    }

    private void saveReservation(String orderId, ReservationStatus status, int quantity) {
        Instant now = Instant.now();
        reservations.save(StockReservation.builder()
                .orderId(orderId)
                .lines(List.of(new Line("p1", quantity)))
                .status(status)
                .createdAt(now)
                .expiresAt(now.plusSeconds(900))
                .build());
    }
}
