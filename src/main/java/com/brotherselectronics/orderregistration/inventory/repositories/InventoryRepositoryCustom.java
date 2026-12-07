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

    /**
     * Holds {@code quantity} units: available goes down, reserved goes up, in one conditional update that only
     * matches while {@code available >= quantity}. Of two requests for the last unit, exactly one gets it.
     *
     * @return true when the units were held; false when there was not enough available stock (nothing changes)
     */
    boolean reserve(String productId, int quantity);

    /** Gives back {@code quantity} held units: reserved goes down, available goes up. */
    void unreserve(String productId, int quantity);

    /** Takes {@code quantity} held units off the shelf: reserved and physical go down, available stays. */
    void consume(String productId, int quantity);
}
