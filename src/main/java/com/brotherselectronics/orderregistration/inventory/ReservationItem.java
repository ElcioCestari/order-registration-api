package com.brotherselectronics.orderregistration.inventory;

/** One line to reserve: a product and how many units (at least 1). */
public record ReservationItem(String productId, int quantity) {

    public ReservationItem {
        if (productId == null || productId.isBlank()) {
            throw new IllegalArgumentException("productId is required");
        }
        if (quantity < 1) {
            throw new IllegalArgumentException("quantity must be at least 1, was " + quantity);
        }
    }
}
