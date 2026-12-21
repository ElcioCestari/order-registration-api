package com.brotherselectronics.orderregistration.inventory.services;

import com.brotherselectronics.orderregistration.inventory.ReservationItem;
import com.brotherselectronics.orderregistration.inventory.ReservationResult.Reserved;
import com.brotherselectronics.orderregistration.inventory.domain.entities.InventoryItem;
import com.brotherselectronics.orderregistration.inventory.domain.entities.InventoryItem.Hold;
import com.brotherselectronics.orderregistration.inventory.domain.entities.StockReservation;
import com.brotherselectronics.orderregistration.inventory.domain.entities.StockReservation.Line;
import com.brotherselectronics.orderregistration.inventory.repositories.InventoryRepository;
import com.brotherselectronics.orderregistration.inventory.repositories.StockReservationRepository;
import com.brotherselectronics.orderregistration.shared.exceptions.ConflictException;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static com.brotherselectronics.orderregistration.inventory.domain.entities.ReservationStatus.FAILED;
import static com.brotherselectronics.orderregistration.inventory.domain.entities.ReservationStatus.INTERRUPTED;
import static com.brotherselectronics.orderregistration.inventory.domain.entities.ReservationStatus.RESERVED;
import static com.brotherselectronics.orderregistration.inventory.domain.entities.ReservationStatus.RESERVING;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.AdditionalAnswers.delegatesTo;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;

/**
 * Step 16.2 against a real MongoDB. Each test leaves a reservation as a request that stopped part way through
 * reserving would (RESERVING, some items held), dates it in the past and runs the routine directly: the schedule
 * is off in the tests.
 */
@SpringBootTest
class InterruptedReservationsTest {

    private static final Duration STALE = Duration.ofMinutes(10);

    @Autowired
    private InterruptedReservations routine;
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
        inventory.setPhysical("p1", 10);
        inventory.setPhysical("p2", 10);
    }

    @Test
    void giveBack_whenTheRequestStoppedPartWay_thenTheStockGoesBackAndTheOrderCanBeReservedAgain() {
        stoppedAfterHoldingP1("o1", STALE);
        assertThatThrownBy(() -> service.reserve("o1", bothItems())).isInstanceOf(ConflictException.class);

        routine.giveBack();

        assertThat(inventory.findById("p1")).contains(new InventoryItem("p1", 10, 0, 10));
        assertThat(inventory.findById("p1").orElseThrow().getHolds()).isEmpty();
        assertThat(reservations.findById("o1")).isEmpty();

        assertThat(service.reserve("o1", bothItems())).isEqualTo(new Reserved());
        assertThat(inventory.findById("p1")).contains(new InventoryItem("p1", 10, 2, 8));
        assertThat(inventory.findById("p2")).contains(new InventoryItem("p2", 10, 3, 7));
        assertThat(reservations.findById("o1").orElseThrow().getStatus()).isEqualTo(RESERVED);
    }

    @Test
    void giveBack_givesBackOnlyWhatTheInterruptedOrderHeld() {
        service.reserve("other", List.of(new ReservationItem("p1", 4)));
        stoppedAfterHoldingP1("o1", STALE);

        routine.giveBack();
        routine.giveBack();

        InventoryItem p1 = inventory.findById("p1").orElseThrow();
        assertThat(p1).isEqualTo(new InventoryItem("p1", 10, 4, 6));
        assertThat(p1.getHolds()).containsExactly(new Hold("other", 4));
        assertThat(inventory.findById("p2")).contains(new InventoryItem("p2", 10, 0, 10));
    }

    @Test
    void giveBack_whenTheRequestIsWithinFiveMinutes_thenLeavesIt() {
        stoppedAfterHoldingP1("o1", Duration.ofMinutes(4));

        routine.giveBack();

        assertThat(inventory.findById("p1")).contains(new InventoryItem("p1", 10, 2, 8));
        assertThat(reservations.findById("o1").orElseThrow().getStatus()).isEqualTo(RESERVING);
    }

    @Test
    void giveBack_whenAnEarlierRunStoppedHalfWay_thenFinishesIt() {
        stoppedAfterHoldingP1("o1", Duration.ofMinutes(1));
        reservations.transition("o1", RESERVING, INTERRUPTED);

        routine.giveBack();

        assertThat(inventory.findById("p1")).contains(new InventoryItem("p1", 10, 0, 10));
        assertThat(reservations.findById("o1")).isEmpty();
    }

    @Test
    void giveBack_leavesFinishedReservationsAlone() {
        service.reserve("held", List.of(new ReservationItem("p1", 2)));
        service.reserve("failed", List.of(new ReservationItem("p2", 11)));
        dateBack("held", STALE);
        dateBack("failed", STALE);

        routine.giveBack();

        assertThat(reservations.findById("held").orElseThrow().getStatus()).isEqualTo(RESERVED);
        assertThat(reservations.findById("failed").orElseThrow().getStatus()).isEqualTo(FAILED);
        assertThat(inventory.findById("p1")).contains(new InventoryItem("p1", 10, 2, 8));
    }

    /**
     * A request so slow that the routine runs while it is still holding items: it must not mark the reservation
     * RESERVED, and what it held must go back.
     */
    @Test
    void reserve_whenTheRoutineTookItOverMeanwhile_thenGivesBackWhatItHeldAndAnswersConflict() {
        InventoryRepository slowInventory = mock(InventoryRepository.class, delegatesTo(inventory));
        doAnswer(call -> {
            // the request stalls before holding p2; meanwhile the routine finds it stopped
            dateBack("o1", STALE);
            routine.giveBack();
            return inventory.reserve(call.getArgument(0), call.getArgument(1), call.getArgument(2));
        }).when(slowInventory).reserve(eq("p2"), anyString(), anyInt());
        StockReservationService slowService =
                new StockReservationService(slowInventory, reservations, Clock.systemUTC(), Duration.ofMinutes(15),
                        new SimpleMeterRegistry());

        assertThatThrownBy(() -> slowService.reserve("o1", bothItems())).isInstanceOf(ConflictException.class);

        assertThat(inventory.findById("p1")).contains(new InventoryItem("p1", 10, 0, 10));
        assertThat(inventory.findById("p2")).contains(new InventoryItem("p2", 10, 0, 10));
        assertThat(inventory.findById("p1").orElseThrow().getHolds()).isEmpty();
        assertThat(inventory.findById("p2").orElseThrow().getHolds()).isEmpty();
        assertThat(reservations.findById("o1")).isEmpty();
        assertThat(service.reserve("o1", bothItems())).isEqualTo(new Reserved());
    }

    private static List<ReservationItem> bothItems() {
        return List.of(new ReservationItem("p1", 2), new ReservationItem("p2", 3));
    }

    /** What a request that stopped after holding p1, and before holding p2, leaves behind. */
    private void stoppedAfterHoldingP1(String orderId, Duration ago) {
        Instant createdAt = Instant.now().minus(ago);
        reservations.insert(StockReservation.builder()
                .orderId(orderId)
                .lines(List.of(new Line("p1", 2), new Line("p2", 3)))
                .status(RESERVING)
                .createdAt(createdAt)
                .expiresAt(createdAt.plus(Duration.ofMinutes(15)))
                .build());
        inventory.reserve("p1", orderId, 2);
    }

    private void dateBack(String orderId, Duration ago) {
        StockReservation reservation = reservations.findById(orderId).orElseThrow();
        reservation.setCreatedAt(Instant.now().minus(ago));
        reservations.save(reservation);
    }
}
