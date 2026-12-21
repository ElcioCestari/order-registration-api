package com.brotherselectronics.orderregistration.ordering.services;

import com.brotherselectronics.orderregistration.inventory.StockReservations;
import com.brotherselectronics.orderregistration.ordering.domain.entities.OrderIdempotencyKey;
import com.brotherselectronics.orderregistration.ordering.repositories.OrderIdempotencyKeyRepository;
import com.brotherselectronics.orderregistration.ordering.repositories.OrderRepository;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;

import static com.brotherselectronics.orderregistration.ordering.domain.entities.OrderIdempotencyKey.Status.IN_PROGRESS;
import static com.brotherselectronics.orderregistration.ordering.services.OrderService.STALE_AFTER;

/**
 * Step 15.3: gives back stock held for an order that was never saved.
 *
 * <p>Placing an order reserves the stock and then saves the order, with no transaction between them (a dual
 * write). If the process stops in between, and the customer never repeats the request with the same
 * Idempotency-Key, the reservation holds the stock with no order behind it. The payment reconciliation cannot
 * see it, since it starts from orders.
 *
 * <p>So this routine starts from the reservations still held past their expiry (15 minutes after reserving) and
 * releases those whose order does not exist. A repeat of the request could still resume that order with the same
 * key, so the routine first takes the key over, exactly as a repeat would: if a request holds it, the routine
 * leaves the reservation for the next run. Once the stock is back, the key is deleted, so a later repeat starts
 * over as a new order instead of resuming one with no stock.
 *
 * <p>Every action is conditional or idempotent, so running it again, or on two instances at once, changes
 * nothing. One reservation that fails does not stop the others; the next run tries it again.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OrderReconciliation {

    private final StockReservations stockReservations;
    private final OrderRepository orders;
    private final OrderIdempotencyKeyRepository idempotencyKeys;
    private final Clock clock;
    private final MeterRegistry meterRegistry;

    @Scheduled(fixedDelayString = "${app.ordering.reconciliation.interval}")
    public void releaseOrphanReservations() {
        Instant now = clock.instant();
        for (String orderId : stockReservations.findHeldPastExpiry(now)) {
            try {
                releaseIfOrphan(orderId, now);
            } catch (RuntimeException e) {
                log.error("Could not check the reservation of order {}", orderId, e);
            }
        }
    }

    private void releaseIfOrphan(String orderId, Instant now) {
        if (orders.existsById(orderId)) {
            // a real order: the payment reconciliation finishes it (paid, failed or expired)
            return;
        }
        Optional<OrderIdempotencyKey> key = idempotencyKeys.findByOrderId(orderId);
        if (key.isPresent() && !takeOver(key.get(), now)) {
            return;
        }
        if (orders.existsById(orderId)) {
            // the request that held the key saved the order just before the routine took it over
            return;
        }
        stockReservations.release(orderId);
        key.ifPresent(k -> idempotencyKeys.deleteById(k.getId()));
        meterRegistry.counter("reconciliations", "type", "orphan_reservation").increment();
        log.warn("Reservation of order {} had no order: stock released", orderId);
    }

    /** True when the routine now holds the key; false while a request is still placing the order. */
    private boolean takeOver(OrderIdempotencyKey key, Instant now) {
        return key.getStatus() == IN_PROGRESS && idempotencyKeys.takeOver(key.getId(), now.minus(STALE_AFTER), now);
    }
}
