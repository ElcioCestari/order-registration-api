package com.brotherselectronics.orderregistration.inventory.dtos;

import com.brotherselectronics.orderregistration.inventory.domain.entities.InventoryItem;

/** Stock of one product: physical = on the shelf, reserved = held for orders, available = physical - reserved. */
public record InventoryResponseDTO(String productId, int physical, int reserved, int available) {

    public static InventoryResponseDTO from(InventoryItem item) {
        return new InventoryResponseDTO(item.getProductId(), item.getPhysical(), item.getReserved(),
                item.getAvailable());
    }
}
