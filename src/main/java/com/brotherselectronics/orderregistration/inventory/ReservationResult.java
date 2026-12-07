package com.brotherselectronics.orderregistration.inventory;

/** Outcome of {@link StockReservations#reserve}: either everything is held, or one product lacked stock. */
public sealed interface ReservationResult {

    /** Every item is held for the order. */
    record Reserved() implements ReservationResult {
    }

    /** Nothing is held: {@code productId} did not have enough available units. */
    record OutOfStock(String productId) implements ReservationResult {
    }
}
