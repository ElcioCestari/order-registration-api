package com.brotherselectronics.orderregistration.ordering.repositories;

import com.brotherselectronics.orderregistration.ordering.domain.entities.OrderIdempotencyKey;

import java.time.Instant;

/** Conditional writes; implemented by {@link OrderIdempotencyKeyRepositoryCustomImpl}. */
public interface OrderIdempotencyKeyRepositoryCustom {

    /** Inserts the key unless the customer already has it; false means another request got there first. */
    boolean insertIfAbsent(OrderIdempotencyKey key);

    /**
     * Takes over a key whose request stopped: only an IN_PROGRESS key locked before {@code staleBefore} moves, and
     * only one caller moves it. False when the key is not stale (or not IN_PROGRESS).
     */
    boolean takeOver(String id, Instant staleBefore, Instant now);

    /** IN_PROGRESS → COMPLETED: the order exists. */
    void complete(String id);
}
