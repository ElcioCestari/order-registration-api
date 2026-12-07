package com.brotherselectronics.orderregistration.inventory;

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
}
