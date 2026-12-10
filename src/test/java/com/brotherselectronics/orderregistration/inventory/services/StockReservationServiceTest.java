package com.brotherselectronics.orderregistration.inventory.services;

import com.brotherselectronics.orderregistration.inventory.ReservationItem;
import com.brotherselectronics.orderregistration.inventory.ReservationResult;
import com.brotherselectronics.orderregistration.inventory.ReservationResult.OutOfStock;
import com.brotherselectronics.orderregistration.inventory.ReservationResult.Reserved;
import com.brotherselectronics.orderregistration.inventory.domain.entities.InventoryItem;
import com.brotherselectronics.orderregistration.inventory.domain.entities.InventoryItem.Hold;
import com.brotherselectronics.orderregistration.inventory.domain.entities.StockReservation;
import com.brotherselectronics.orderregistration.inventory.repositories.InventoryRepository;
import com.brotherselectronics.orderregistration.inventory.repositories.StockReservationRepository;
import com.brotherselectronics.orderregistration.shared.exceptions.ConflictException;
import com.brotherselectronics.orderregistration.shared.exceptions.NotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static com.brotherselectronics.orderregistration.inventory.domain.entities.ReservationStatus.CONFIRMED;
import static com.brotherselectronics.orderregistration.inventory.domain.entities.ReservationStatus.FAILED;
import static com.brotherselectronics.orderregistration.inventory.domain.entities.ReservationStatus.RELEASED;
import static com.brotherselectronics.orderregistration.inventory.domain.entities.ReservationStatus.RESERVED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Runs against a real MongoDB (Testcontainers): atomic conditional updates are what is under test. */
@SpringBootTest
class StockReservationServiceTest {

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
    void findHeldPastExpiry_returnsOnlyReservationsStillHeldAfterTheirExpiry() {
        inventory.setPhysical("p1", 10);
        final Instant now = Instant.now();
        service.reserve("held-expired", List.of(new ReservationItem("p1", 1)));
        service.reserve("held-fresh", List.of(new ReservationItem("p1", 1)));
        service.reserve("released-expired", List.of(new ReservationItem("p1", 1)));
        service.release("released-expired");
        service.reserve("confirmed-expired", List.of(new ReservationItem("p1", 1)));
        service.confirm("confirmed-expired");
        expireAt("held-expired", now.minusSeconds(60));
        expireAt("released-expired", now.minusSeconds(60));
        expireAt("confirmed-expired", now.minusSeconds(60));

        assertThat(service.findHeldPastExpiry(now)).containsExactly("held-expired");
    }

    @Test
    void reserve_whenThereIsStock_thenHoldsItAndExpiresIn15Minutes() {
        inventory.setPhysical("p1", 10);

        assertThat(service.reserve("o1", List.of(new ReservationItem("p1", 3)))).isEqualTo(new Reserved());

        assertThat(inventory.findById("p1")).contains(new InventoryItem("p1", 10, 3, 7));
        StockReservation saved = reservations.findById("o1").orElseThrow();
        assertThat(saved.getStatus()).isEqualTo(RESERVED);
        assertThat(saved.getLines()).containsExactly(new StockReservation.Line("p1", 3));
        assertThat(Duration.between(saved.getCreatedAt(), saved.getExpiresAt())).isEqualTo(Duration.ofMinutes(15));
    }

    @Test
    void reserve_whenOneItemLacksStock_thenNothingIsHeld() {
        inventory.setPhysical("p1", 5);
        inventory.setPhysical("p2", 1);

        ReservationResult result = service.reserve("o1",
                List.of(new ReservationItem("p1", 2), new ReservationItem("p2", 3)));

        assertThat(result).isEqualTo(new OutOfStock("p2"));
        // p1 was held first and then given back (compensation)
        assertThat(inventory.findById("p1")).contains(new InventoryItem("p1", 5, 0, 5));
        assertThat(inventory.findById("p1").orElseThrow().getHolds()).isEmpty();
        assertThat(inventory.findById("p2")).contains(new InventoryItem("p2", 1, 0, 1));
        assertThat(reservations.findById("o1").orElseThrow().getStatus()).isEqualTo(FAILED);
    }

    @Test
    void holds_recordTheOrderWhileItHoldsTheUnits() {
        inventory.setPhysical("p1", 10);
        service.reserve("released", List.of(new ReservationItem("p1", 3)));
        service.reserve("confirmed", List.of(new ReservationItem("p1", 2)));
        service.reserve("waiting", List.of(new ReservationItem("p1", 1)));

        assertThat(inventory.findById("p1").orElseThrow().getHolds()).containsExactlyInAnyOrder(
                new Hold("released", 3), new Hold("confirmed", 2), new Hold("waiting", 1));

        service.release("released");
        service.confirm("confirmed");

        InventoryItem item = inventory.findById("p1").orElseThrow();
        assertThat(item).isEqualTo(new InventoryItem("p1", 8, 1, 7));
        assertThat(item.getHolds()).containsExactly(new Hold("waiting", 1));
    }

    @Test
    void reserve_whenProductWasNeverStocked_thenOutOfStock() {
        assertThat(service.reserve("o1", List.of(new ReservationItem("never-stocked", 1))))
                .isEqualTo(new OutOfStock("never-stocked"));
    }

    @Test
    void reserve_whenProductRepeats_thenItsQuantitiesAddUp() {
        inventory.setPhysical("p1", 10);

        service.reserve("o1", List.of(new ReservationItem("p1", 2), new ReservationItem("p1", 3)));

        assertThat(inventory.findById("p1")).contains(new InventoryItem("p1", 10, 5, 5));
        assertThat(reservations.findById("o1").orElseThrow().getLines())
                .containsExactly(new StockReservation.Line("p1", 5));
    }

    @Test
    void reserve_whenCalledAgainForTheSameOrder_thenStockMovesOnlyOnce() {
        inventory.setPhysical("p1", 10);
        List<ReservationItem> items = List.of(new ReservationItem("p1", 3));

        assertThat(service.reserve("o1", items)).isEqualTo(new Reserved());
        assertThat(service.reserve("o1", items)).isEqualTo(new Reserved());

        assertThat(inventory.findById("p1")).contains(new InventoryItem("p1", 10, 3, 7));
    }

    @Test
    void reserve_whenFailedOrderIsRetried_thenAnswersTheSameFailure() {
        inventory.setPhysical("p1", 1);
        service.reserve("o1", List.of(new ReservationItem("p1", 2)));
        inventory.setPhysical("p1", 10);

        assertThat(service.reserve("o1", List.of(new ReservationItem("p1", 2)))).isEqualTo(new OutOfStock("p1"));
        assertThat(inventory.findById("p1")).contains(new InventoryItem("p1", 10, 0, 10));
    }

    @Test
    void reserve_whenThereAreNoItems_thenRefused() {
        assertThatThrownBy(() -> service.reserve("o1", List.of())).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ReservationItem("p1", 0)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void release_givesTheStockBackOnce() {
        inventory.setPhysical("p1", 10);
        service.reserve("o1", List.of(new ReservationItem("p1", 3)));

        service.release("o1");
        service.release("o1");

        assertThat(inventory.findById("p1")).contains(new InventoryItem("p1", 10, 0, 10));
        assertThat(reservations.findById("o1").orElseThrow().getStatus()).isEqualTo(RELEASED);
    }

    @Test
    void release_whenTheReservationFailed_thenNothingChanges() {
        inventory.setPhysical("p1", 1);
        service.reserve("o1", List.of(new ReservationItem("p1", 2)));

        service.release("o1");

        assertThat(inventory.findById("p1")).contains(new InventoryItem("p1", 1, 0, 1));
        assertThat(reservations.findById("o1").orElseThrow().getStatus()).isEqualTo(FAILED);
    }

    @Test
    void release_whenThereIsNoReservation_thenNotFound() {
        assertThatThrownBy(() -> service.release("unknown")).isInstanceOf(NotFoundException.class);
    }

    @Test
    void release_whenManyCallersReleaseTheSameOrder_thenStockGoesBackOnce() throws Exception {
        inventory.setPhysical("p1", 10);
        service.reserve("o1", List.of(new ReservationItem("p1", 4)));
        CountDownLatch start = new CountDownLatch(1);

        try (ExecutorService pool = Executors.newFixedThreadPool(10)) {
            List<Future<?>> calls = new ArrayList<>();
            for (int i = 0; i < 10; i++) {
                calls.add(pool.submit(() -> {
                    start.await();
                    service.release("o1");
                    return null;
                }));
            }
            start.countDown();
            for (Future<?> call : calls) {
                call.get();
            }
        }
        assertThat(inventory.findById("p1")).contains(new InventoryItem("p1", 10, 0, 10));
    }

    @Test
    void confirm_takesTheUnitsOffTheShelfOnce() {
        inventory.setPhysical("p1", 10);
        service.reserve("o1", List.of(new ReservationItem("p1", 3)));

        service.confirm("o1");
        service.confirm("o1");

        assertThat(inventory.findById("p1")).contains(new InventoryItem("p1", 7, 0, 7));
        assertThat(reservations.findById("o1").orElseThrow().getStatus()).isEqualTo(CONFIRMED);
    }

    @Test
    void confirm_whenReleased_thenConflictAndNothingChanges() {
        inventory.setPhysical("p1", 10);
        service.reserve("o1", List.of(new ReservationItem("p1", 3)));
        service.release("o1");

        assertThatThrownBy(() -> service.confirm("o1")).isInstanceOf(ConflictException.class);
        assertThat(inventory.findById("p1")).contains(new InventoryItem("p1", 10, 0, 10));
    }

    @Test
    void confirm_whenFailed_thenConflict() {
        inventory.setPhysical("p1", 1);
        service.reserve("o1", List.of(new ReservationItem("p1", 2)));

        assertThatThrownBy(() -> service.confirm("o1")).isInstanceOf(ConflictException.class);
    }

    @Test
    void release_whenConfirmed_thenConflictAndNothingChanges() {
        inventory.setPhysical("p1", 10);
        service.reserve("o1", List.of(new ReservationItem("p1", 3)));
        service.confirm("o1");

        assertThatThrownBy(() -> service.release("o1")).isInstanceOf(ConflictException.class);
        assertThat(inventory.findById("p1")).contains(new InventoryItem("p1", 7, 0, 7));
    }

    @Test
    void confirm_whenThereIsNoReservation_thenNotFound() {
        assertThatThrownBy(() -> service.confirm("unknown")).isInstanceOf(NotFoundException.class);
    }

    /** Payment approved and expiry at the same moment: exactly one wins, and the stock matches the winner. */
    @Test
    void confirmAndRelease_whenTheyRace_thenExactlyOneWins() throws Exception {
        for (int round = 0; round < 20; round++) {
            String orderId = "o" + round;
            inventory.setPhysical("p1", 10);
            service.reserve(orderId, List.of(new ReservationItem("p1", 2)));
            CountDownLatch start = new CountDownLatch(1);

            try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
                Future<?> confirm = pool.submit(() -> race(start, () -> service.confirm(orderId)));
                Future<?> release = pool.submit(() -> race(start, () -> service.release(orderId)));
                start.countDown();
                confirm.get();
                release.get();
            }

            var status = reservations.findById(orderId).orElseThrow().getStatus();
            var expected = status == CONFIRMED
                    ? new InventoryItem("p1", 8, 0, 8)
                    : new InventoryItem("p1", 10, 0, 10);
            assertThat(status).isIn(CONFIRMED, RELEASED);
            assertThat(inventory.findById("p1")).contains(expected);
            reservations.deleteAll();
            inventory.deleteAll();
        }
    }

    /** Runs the call once the race starts; losing it (a ConflictException) is an expected outcome. */
    private static Void race(CountDownLatch start, Runnable call) throws InterruptedException {
        start.await();
        try {
            call.run();
        } catch (ConflictException lostTheRace) {
            // the other call won
        }
        return null;
    }

    /** The portfolio evidence: 50 orders race for 10 units and exactly 10 win, with no negative stock. */
    @Test
    void reserve_whenManyOrdersRaceForTheLastUnits_thenExactlyTheStockIsSold() throws Exception {
        inventory.setPhysical("p1", 10);
        int orders = 50;
        CountDownLatch start = new CountDownLatch(1);
        List<Future<ReservationResult>> results = new ArrayList<>();

        try (ExecutorService pool = Executors.newFixedThreadPool(orders)) {
            for (int i = 0; i < orders; i++) {
                String orderId = "order-" + i;
                results.add(pool.submit(() -> {
                    start.await();
                    return service.reserve(orderId, List.of(new ReservationItem("p1", 1)));
                }));
            }
            start.countDown();

            long reserved = 0;
            for (Future<ReservationResult> result : results) {
                if (result.get() instanceof Reserved) {
                    reserved++;
                }
            }
            assertThat(reserved).isEqualTo(10);
        }
        assertThat(inventory.findById("p1")).contains(new InventoryItem("p1", 10, 10, 0));
        assertThat(reservations.findAll()).filteredOn(r -> r.getStatus() == RESERVED).hasSize(10);
    }

    private void expireAt(String orderId, Instant expiresAt) {
        StockReservation reservation = reservations.findById(orderId).orElseThrow();
        reservation.setExpiresAt(expiresAt);
        reservations.save(reservation);
    }
}
