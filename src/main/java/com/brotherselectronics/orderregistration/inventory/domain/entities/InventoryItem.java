package com.brotherselectronics.orderregistration.inventory.domain.entities;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.FieldNameConstants;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * The stock of one product, keyed by the product id (one document per product).
 *
 * <p>{@code available} is always {@code physical - reserved}. It is stored, not computed, because a reservation
 * (step 10) must be a single conditional update that filters on it ({@code available >= quantity}).
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Document("Inventory")
@FieldNameConstants
public class InventoryItem {

    @Id
    private String productId;
    private int physical;
    private int reserved;
    private int available;

    /** A product nobody has stocked yet: no document exists, and it has nothing to sell. */
    public static InventoryItem empty(String productId) {
        return new InventoryItem(productId, 0, 0, 0);
    }
}
