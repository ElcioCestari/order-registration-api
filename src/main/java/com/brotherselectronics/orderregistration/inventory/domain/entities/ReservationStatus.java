package com.brotherselectronics.orderregistration.inventory.domain.entities;

/**
 * Life of a stock reservation: RESERVING → RESERVED → CONFIRMED | RELEASED, or RESERVING → FAILED.
 * Only RESERVING and RESERVED change; the others are final. A reservation left in RESERVING because the process
 * stopped part way goes RESERVING → INTERRUPTED and is deleted once its stock is back (step 16.2).
 */
public enum ReservationStatus {
    /** Created; the items are being held one by one. */
    RESERVING,
    /** Every item is held and waits for payment. */
    RESERVED,
    /** An item lacked stock; whatever was held went back. Final. */
    FAILED,
    /** Given back before payment (refused, cancelled or expired). Final. */
    RELEASED,
    /** Paid: the units left the shelf. Final. */
    CONFIRMED,
    /**
     * Stopped part way through RESERVING: the routine gives back whatever it held, then deletes it so the order
     * can be reserved again.
     */
    INTERRUPTED
}
