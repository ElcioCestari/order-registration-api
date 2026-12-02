package com.brotherselectronics.orderregistration.catalog;

/** What other modules may ask the catalog about a product. */
public interface ProductCatalog {

    /** True when the product exists and is for sale (ACTIVE); false for an unknown or inactive id. */
    boolean isActive(String productId);
}
