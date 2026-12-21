package com.brotherselectronics.orderregistration.inventory.services;

import com.brotherselectronics.orderregistration.inventory.domain.entities.StockReservation;
import com.brotherselectronics.orderregistration.inventory.repositories.InventoryRepository;
import com.brotherselectronics.orderregistration.inventory.repositories.StockReservationRepository;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static com.brotherselectronics.orderregistration.inventory.domain.entities.ReservationStatus.INTERRUPTED;
import static com.brotherselectronics.orderregistration.inventory.domain.entities.ReservationStatus.RESERVING;

/**
 * Step 16.2: gives back the stock of reservations that stopped part way through.
 *
 * <p>Reserving holds the items one by one and then marks the reservation RESERVED. If the process stops in
 * between, the reservation stays RESERVING: some items are held, nobody knows which, and repeating the request
 * answers "in progress" for ever. A request is taken to have stopped once its reservation has been RESERVING for
 * longer than {@code app.inventory.interrupted-reservations.stale-after} (5 minutes, well past the minute after
 * which an Idempotency-Key may be resumed).
 *
 * <p>For each one, the routine first claims it (RESERVING → INTERRUPTED), so a request that was only slow can no
 * longer mark it RESERVED: that request sees the claim, gives back what it held and answers 409. Then the routine
 * gives back, product by product, whatever the order holds (each stock document records which orders hold its
 * units, and giving back is idempotent per order), and deletes the reservation, so repeating the order reserves
 * it again from scratch.
 *
 * <p>Every action is conditional or idempotent: running it again, on two instances at once, or after a stop half
 * way (the reservation stays INTERRUPTED and the next run finishes it) changes nothing twice. One reservation that
 * fails does not stop the others.
 *
 * <p>Known limit, accepted with the 5-minute premise: holds are keyed by the order, not by the attempt. A request
 * still alive after the routine deleted its reservation, racing a repeat of the same order (same Idempotency-Key),
 * could give back units the repeat had just held; the repeat's reservation would then count units that are back on
 * the shelf. It takes a request stalled for over 5 minutes that wakes at the exact moment of the repeat.
 */
@Slf4j
@Service
public class InterruptedReservations {

    private final StockReservationRepository reservations;
    private final InventoryRepository inventory;
    private final Clock clock;
    private final MeterRegistry meterRegistry;
    private final Duration staleAfter;

    public InterruptedReservations(StockReservationRepository reservations, InventoryRepository inventory,
                                   Clock clock, MeterRegistry meterRegistry,
                                   @Value("${app.inventory.interrupted-reservations.stale-after}")
                                   Duration staleAfter) {
        this.reservations = reservations;
        this.inventory = inventory;
        this.clock = clock;
        this.meterRegistry = meterRegistry;
        this.staleAfter = staleAfter;
    }

    @Scheduled(fixedDelayString = "${app.inventory.interrupted-reservations.interval}")
    public void giveBack() {
        // the ones a previous run claimed but did not finish, then the newly stopped ones
        List<StockReservation> stopped = new ArrayList<>(reservations.findByStatus(INTERRUPTED));
        stopped.addAll(reservations.findByStatusAndCreatedAtBefore(RESERVING, clock.instant().minus(staleAfter)));
        for (StockReservation reservation : stopped) {
            try {
                giveBack(reservation);
            } catch (RuntimeException e) {
                log.error("Could not give back the interrupted reservation of order {}", reservation.getOrderId(), e);
            }
        }
    }

    private void giveBack(StockReservation reservation) {
        String orderId = reservation.getOrderId();
        if (reservation.getStatus() == RESERVING && !reservations.transition(orderId, RESERVING, INTERRUPTED)) {
            // the request finished it (RESERVED or FAILED) since the read: nothing was interrupted
            return;
        }
        reservation.getLines().forEach(line -> inventory.unreserve(line.productId(), orderId, line.quantity()));
        if (reservations.deleteIfStatus(orderId, INTERRUPTED)) {
            meterRegistry.counter("reconciliations", "type", "interrupted_reservation").increment();
            log.warn("Reservation of order {} was interrupted: stock given back", orderId);
        }
    }
}
