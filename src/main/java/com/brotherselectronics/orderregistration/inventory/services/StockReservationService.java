package com.brotherselectronics.orderregistration.inventory.services;

import com.brotherselectronics.orderregistration.inventory.ReservationItem;
import com.brotherselectronics.orderregistration.inventory.ReservationResult;
import com.brotherselectronics.orderregistration.inventory.StockReservations;
import com.brotherselectronics.orderregistration.inventory.domain.entities.StockReservation;
import com.brotherselectronics.orderregistration.inventory.domain.entities.StockReservation.Line;
import com.brotherselectronics.orderregistration.inventory.repositories.InventoryRepository;
import com.brotherselectronics.orderregistration.inventory.repositories.StockReservationRepository;
import com.brotherselectronics.orderregistration.shared.exceptions.ConflictException;
import com.brotherselectronics.orderregistration.shared.exceptions.NotFoundException;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.brotherselectronics.orderregistration.inventory.domain.entities.ReservationStatus.CONFIRMED;
import static com.brotherselectronics.orderregistration.inventory.domain.entities.ReservationStatus.RELEASED;
import static com.brotherselectronics.orderregistration.inventory.domain.entities.ReservationStatus.RESERVED;
import static com.brotherselectronics.orderregistration.inventory.domain.entities.ReservationStatus.RESERVING;

/**
 * Holds stock for orders. No multi-document transaction: each stock change is one atomic conditional update,
 * and a failure part way through is undone by compensation (giving back what was already held).
 *
 * <p>If the process dies between holding items and marking the reservation, the held units stay held under a
 * RESERVING reservation. Each stock document records which orders hold its units, so
 * {@link InterruptedReservations} can give them back exactly and delete the reservation.
 */
@Service
public class StockReservationService implements StockReservations {

    private final InventoryRepository inventory;
    private final StockReservationRepository reservations;
    private final Clock clock;
    private final MeterRegistry meterRegistry;
    private final Duration ttl;

    public StockReservationService(InventoryRepository inventory, StockReservationRepository reservations,
                                   Clock clock, @Value("${app.inventory.reservation-ttl}") Duration ttl,
                                   MeterRegistry meterRegistry) {
        this.inventory = inventory;
        this.reservations = reservations;
        this.clock = clock;
        this.ttl = ttl;
        this.meterRegistry = meterRegistry;
    }

    @Override
    public ReservationResult reserve(String orderId, List<ReservationItem> items) {
        if (items == null || items.isEmpty()) {
            throw new IllegalArgumentException("a reservation needs at least one item");
        }
        Instant now = clock.instant();
        StockReservation reservation = StockReservation.builder()
                .orderId(orderId)
                .lines(addUpRepeatedProducts(items))
                .status(RESERVING)
                .createdAt(now)
                .expiresAt(now.plus(ttl))
                .build();

        // the unique order id lets only the first call through; a retry answers what the first one got
        if (!reservations.insertIfAbsent(reservation)) {
            return outcomeOf(orderId);
        }

        List<Line> held = new ArrayList<>();
        for (Line line : reservation.getLines()) {
            if (!inventory.reserve(line.productId(), orderId, line.quantity())) {
                held.forEach(h -> inventory.unreserve(h.productId(), orderId, h.quantity()));
                reservations.markFailed(orderId, line.productId());
                count("out_of_stock");
                return new ReservationResult.OutOfStock(line.productId());
            }
            held.add(line);
        }
        if (!reservations.transition(orderId, RESERVING, RESERVED)) {
            // so slow that the routine took the reservation as interrupted: give back what this call held
            // (giving back is idempotent per order, so it does not matter that the routine does it too)
            held.forEach(h -> inventory.unreserve(h.productId(), orderId, h.quantity()));
            throw new ConflictException(
                    "The reservation of order %s was interrupted; place the order again".formatted(orderId));
        }
        count("reserved");
        return new ReservationResult.Reserved();
    }

    @Override
    public void release(String orderId) {
        StockReservation reservation = find(orderId);
        // only the caller that moves RESERVED -> RELEASED gives the stock back, so it goes back exactly once
        if (reservations.transition(orderId, RESERVED, RELEASED)) {
            reservation.getLines().forEach(line -> inventory.unreserve(line.productId(), orderId, line.quantity()));
            return;
        }
        switch (find(orderId).getStatus()) {
            case RESERVING, INTERRUPTED -> throw inProgress(orderId);
            case CONFIRMED -> throw new ConflictException(
                    "The stock of order %s is paid and cannot be released".formatted(orderId));
            default -> {
                // FAILED or RELEASED: nothing is held, nothing to do
            }
        }
    }

    @Override
    public void confirm(String orderId) {
        StockReservation reservation = find(orderId);
        // only the caller that moves RESERVED -> CONFIRMED takes the units off the shelf, exactly once
        if (reservations.transition(orderId, RESERVED, CONFIRMED)) {
            reservation.getLines().forEach(line -> inventory.consume(line.productId(), orderId, line.quantity()));
            return;
        }
        switch (find(orderId).getStatus()) {
            case RESERVING, INTERRUPTED -> throw inProgress(orderId);
            case RELEASED, FAILED -> throw new ConflictException(
                    "The stock of order %s is no longer held and cannot be confirmed".formatted(orderId));
            default -> {
                // CONFIRMED: already done
            }
        }
    }

    private void count(String outcome) {
        meterRegistry.counter("stock.reservations", "outcome", outcome).increment();
    }

    private static ConflictException inProgress(String orderId) {
        return new ConflictException("The reservation of order %s is still in progress".formatted(orderId));
    }

    private StockReservation find(String orderId) {
        return reservations.findById(orderId)
                .orElseThrow(() -> new NotFoundException("No stock reservation for order " + orderId));
    }

    @Override
    public List<String> findHeldPastExpiry(Instant now) {
        return reservations.findByStatusAndExpiresAtBefore(RESERVED, now).stream()
                .map(StockReservation::getOrderId)
                .toList();
    }

    private ReservationResult outcomeOf(String orderId) {
        // gone when the routine deleted an interrupted reservation since the insert: the next try starts over
        StockReservation existing = reservations.findById(orderId).orElseThrow(() -> inProgress(orderId));
        return switch (existing.getStatus()) {
            // INTERRUPTED: the routine deletes it in a moment, and then the order can be reserved again
            case RESERVING, INTERRUPTED -> throw inProgress(orderId);
            case FAILED -> new ReservationResult.OutOfStock(existing.getFailedProductId());
            default -> new ReservationResult.Reserved();
        };
    }

    /** In the order the products first appear, so the same order always holds them in the same sequence. */
    private static List<Line> addUpRepeatedProducts(List<ReservationItem> items) {
        Map<String, Integer> quantities = new LinkedHashMap<>();
        items.forEach(item -> quantities.merge(item.productId(), item.quantity(), Integer::sum));
        return quantities.entrySet().stream().map(e -> new Line(e.getKey(), e.getValue())).toList();
    }
}
