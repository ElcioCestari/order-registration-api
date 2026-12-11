package com.brotherselectronics.orderregistration.inventory.repositories;

import com.brotherselectronics.orderregistration.inventory.domain.entities.ReservationStatus;
import com.brotherselectronics.orderregistration.inventory.domain.entities.StockReservation;

/** Conditional writes on a reservation; implemented by {@link StockReservationRepositoryCustomImpl}. */
public interface StockReservationRepositoryCustom {

    /** Inserts the reservation; false when one already exists for that order (nothing changes). */
    boolean insertIfAbsent(StockReservation reservation);

    /**
     * Moves the reservation from {@code from} to {@code to} in one conditional update.
     *
     * @return true for the one caller that made the move; false when it was not in {@code from} any more
     */
    boolean transition(String orderId, ReservationStatus from, ReservationStatus to);

    /** RESERVING → FAILED, remembering which product lacked stock. */
    void markFailed(String orderId, String productId);

    /** Deletes the reservation only while it is in {@code status}; false when it was not (nothing changes). */
    boolean deleteIfStatus(String orderId, ReservationStatus status);
}
