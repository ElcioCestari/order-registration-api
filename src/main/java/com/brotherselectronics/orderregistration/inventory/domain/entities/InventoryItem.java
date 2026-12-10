package com.brotherselectronics.orderregistration.inventory.domain.entities;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.FieldNameConstants;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.util.ArrayList;
import java.util.List;

/**
 * The stock of one product, keyed by the product id (one document per product).
 *
 * <p>{@code available} is always {@code physical - reserved}. It is stored, not computed, because a reservation
 * (step 10) must be a single conditional update that filters on it ({@code available >= quantity}).
 *
 * <p>{@code holds} says which orders hold the {@code reserved} units, one entry per order, so {@code reserved} is
 * always the sum of their quantities. Holding and giving back filter on it, which makes both idempotent per order
 * and lets a reservation cut short by a crash be undone exactly (step 16).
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
    /** Left out of equality: comparing stock means comparing quantities; the holds are checked on their own. */
    @EqualsAndHashCode.Exclude
    private List<Hold> holds = new ArrayList<>();

    public InventoryItem(String productId, int physical, int reserved, int available) {
        this(productId, physical, reserved, available, new ArrayList<>());
    }

    /** A product nobody has stocked yet: no document exists, and it has nothing to sell. */
    public static InventoryItem empty(String productId) {
        return new InventoryItem(productId, 0, 0, 0);
    }

    /** Units of this product held for one order. */
    public record Hold(String orderId, int quantity) {
    }
}
