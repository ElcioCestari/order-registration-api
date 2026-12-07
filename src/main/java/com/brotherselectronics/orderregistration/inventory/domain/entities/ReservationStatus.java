package com.brotherselectronics.orderregistration.inventory.domain.entities;

/**
 * Life of a stock reservation: RESERVING → RESERVED → CONFIRMED | RELEASED, or RESERVING → FAILED.
 * Only RESERVING and RESERVED change; the others are final.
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
    CONFIRMED
}
