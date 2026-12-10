package com.brotherselectronics.orderregistration.inventory.repositories;

import com.brotherselectronics.orderregistration.inventory.domain.entities.InventoryItem;

import java.util.Optional;

/**
 * Atomic conditional writes on one stock document; implemented by {@link InventoryRepositoryCustomImpl}.
 *
 * <p>Holding, giving back and consuming are keyed by the order, so each one moves the stock at most once per
 * order however many times it is called.
 */
public interface InventoryRepositoryCustom {

    /**
     * Sets the physical quantity and recomputes available, creating the document on the first call.
     *
     * @return the stock as saved, or empty when {@code physical} is below the reserved quantity (nothing changes)
     */
    Optional<InventoryItem> setPhysical(String productId, int physical);

    /**
     * Holds {@code quantity} units for the order: available goes down, reserved goes up and the order joins the
     * holds, in one conditional update that only matches while {@code available >= quantity} and the order holds
     * nothing yet. Of two requests for the last unit, exactly one gets it.
     *
     * @return true when the order holds the units after the call (held now or by an earlier call);
     *         false when there was not enough available stock (nothing changes)
     */
    boolean reserve(String productId, String orderId, int quantity);

    /**
     * Gives back the units the order holds: reserved goes down, available goes up, the order leaves the holds.
     *
     * @return true when this call gave them back; false when the order held nothing here (nothing changes)
     */
    boolean unreserve(String productId, String orderId, int quantity);

    /**
     * Takes the units the order holds off the shelf: reserved and physical go down, available stays, the order
     * leaves the holds.
     *
     * @return true when this call consumed them; false when the order held nothing here (nothing changes)
     */
    boolean consume(String productId, String orderId, int quantity);

    /**
     * Records that the order holds {@code quantity} units without moving any quantity: for units counted in
     * reserved before the holds existed. Does nothing when the order is already recorded.
     */
    void recordHold(String productId, String orderId, int quantity);
}
