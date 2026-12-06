package com.brotherselectronics.orderregistration.inventory.repositories;

import com.brotherselectronics.orderregistration.inventory.domain.entities.InventoryItem;

import java.util.Optional;

/** Atomic conditional writes on one stock document; implemented by {@link InventoryRepositoryCustomImpl}. */
public interface InventoryRepositoryCustom {

    /**
     * Sets the physical quantity and recomputes available, creating the document on the first call.
     *
     * @return the stock as saved, or empty when {@code physical} is below the reserved quantity (nothing changes)
     */
    Optional<InventoryItem> setPhysical(String productId, int physical);
}
