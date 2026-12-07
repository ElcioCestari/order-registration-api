package com.brotherselectronics.orderregistration.catalog;

import java.util.Collection;
import java.util.List;

/** What other modules may ask the catalog about a product. */
public interface ProductCatalog {

    /** True when the product exists, ACTIVE or not. */
    boolean exists(String productId);

    /** True when the product exists and is for sale (ACTIVE); false for an unknown or inactive id. */
    boolean isActive(String productId);

    /**
     * The products of {@code productIds} that are for sale (ACTIVE), with their current sale price. An unknown or
     * inactive id is simply absent from the result.
     */
    List<ProductSnapshot> findActive(Collection<String> productIds);
}
