package com.brotherselectronics.orderregistration.inventory;

import java.time.Instant;
import java.util.List;

/**
 * What other modules may do with stock: hold it for an order, then confirm or release it. Every operation is
 * keyed by the order id and is idempotent, so a retry never moves stock twice.
 */
public interface StockReservations {

    /**
     * Holds the stock of every item for the order, all or nothing: when one item lacks stock, the items already
     * held are given back. A repeated product has its quantities added up. Calling it again for the same order
     * changes nothing and answers the first outcome.
     */
    ReservationResult reserve(String orderId, List<ReservationItem> items);

    /**
     * Gives the held stock back (payment refused, order cancelled, reservation expired). Releasing again, or
     * releasing a reservation that failed, changes nothing.
     *
     * @throws com.brotherselectronics.orderregistration.shared.exceptions.NotFoundException no reservation
     * @throws com.brotherselectronics.orderregistration.shared.exceptions.ConflictException still in progress,
     *         or already confirmed (paid stock is not given back)
     */
    void release(String orderId);

    /**
     * The order is paid: the held units leave the shelf (reserved and physical go down; available was already
     * down). Confirming again changes nothing.
     *
     * @throws com.brotherselectronics.orderregistration.shared.exceptions.NotFoundException no reservation
     * @throws com.brotherselectronics.orderregistration.shared.exceptions.ConflictException still in progress,
     *         released or failed (that stock is no longer held)
     */
    void confirm(String orderId);

    /**
     * The order ids of reservations still holding stock (RESERVED) past their expiry: an order that was paid,
     * refused or expired no longer holds any, so these are the ones whose order may never have been saved.
     */
    List<String> findHeldPastExpiry(Instant now);
}
