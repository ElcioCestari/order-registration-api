package com.brotherselectronics.orderregistration.inventory.services;

import com.brotherselectronics.orderregistration.inventory.ReservationItem;
import com.brotherselectronics.orderregistration.inventory.ReservationResult;
import com.brotherselectronics.orderregistration.inventory.domain.entities.StockReservation;
import com.brotherselectronics.orderregistration.inventory.domain.entities.StockReservation.Line;
import com.brotherselectronics.orderregistration.inventory.repositories.InventoryRepository;
import com.brotherselectronics.orderregistration.inventory.repositories.StockReservationRepository;
import com.mongodb.MongoException;
import org.springframework.data.mongodb.MongoDatabaseFactory;
import org.springframework.data.mongodb.MongoTransactionManager;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicInteger;

import static com.brotherselectronics.orderregistration.inventory.domain.entities.ReservationStatus.RESERVED;

/**
 * Step 16.3, for the ADR-0002 experiment only: reserving as ONE multi-document transaction instead of
 * compensation. Inserting the reservation and holding every item commit together or not at all, so there is no
 * RESERVING status and nothing for a routine to clean up after a crash.
 *
 * <p>The price shows under contention: two transactions writing the same stock document conflict, MongoDB aborts
 * one with a {@code WriteConflict} (label TransientTransactionError) and it has to run again from the start. Spring
 * does not retry on its own, so this class does, with a short random pause, and counts the retries.
 *
 * <p>It reuses the production repositories: {@code MongoTemplate} joins the transaction that the
 * {@link MongoTransactionManager} binds to the thread. It needs a replica set: a standalone MongoDB refuses
 * transactions, so the experiment starts its own.
 * Deliberately left out, as the experiment does not need them: answering a repeated order id, and recording the
 * product that lacked stock (a refused reservation leaves nothing behind).
 */
class TransactionalStockReservation {

    private static final int MAX_ATTEMPTS = 200;

    private final InventoryRepository inventory;
    private final StockReservationRepository reservations;
    private final TransactionTemplate transactions;
    private final AtomicInteger retries = new AtomicInteger();

    TransactionalStockReservation(InventoryRepository inventory, StockReservationRepository reservations,
                                  MongoDatabaseFactory databaseFactory) {
        this.inventory = inventory;
        this.reservations = reservations;
        this.transactions = new TransactionTemplate(new MongoTransactionManager(databaseFactory));
    }

    ReservationResult reserve(String orderId, List<ReservationItem> items) {
        for (int attempt = 1; ; attempt++) {
            try {
                return transactions.execute(status -> reserveInTransaction(orderId, items, status));
            } catch (RuntimeException e) {
                if (!isTransient(e) || attempt == MAX_ATTEMPTS) {
                    throw e;
                }
                retries.incrementAndGet();
                pause();
            }
        }
    }

    /** Transactions that had to run again since the last call. */
    int takeRetries() {
        return retries.getAndSet(0);
    }

    private ReservationResult reserveInTransaction(String orderId, List<ReservationItem> items,
                                                   TransactionStatus status) {
        Instant now = Instant.now();
        List<Line> lines = items.stream().map(item -> new Line(item.productId(), item.quantity())).toList();
        reservations.insert(StockReservation.builder()
                .orderId(orderId)
                .lines(lines)
                .status(RESERVED)
                .createdAt(now)
                .expiresAt(now.plus(Duration.ofMinutes(15)))
                .build());
        for (Line line : lines) {
            if (!inventory.reserve(line.productId(), orderId, line.quantity())) {
                // abort: the reservation and every item held so far disappear together
                status.setRollbackOnly();
                return new ReservationResult.OutOfStock(line.productId());
            }
        }
        return new ReservationResult.Reserved();
    }

    private static boolean isTransient(Throwable e) {
        for (Throwable cause = e; cause != null; cause = cause.getCause()) {
            if (cause instanceof MongoException mongo
                    && mongo.hasErrorLabel(MongoException.TRANSIENT_TRANSACTION_ERROR_LABEL)) {
                return true;
            }
        }
        return false;
    }

    /** 1 to 5 ms, so the transactions that lost do not all come back at the same instant. */
    private static void pause() {
        try {
            Thread.sleep(ThreadLocalRandom.current().nextInt(1, 6));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }
}
