package com.brotherselectronics.orderregistration.catalog.domain.entities;

/**
 * Whether a product is for sale. A product is never physically deleted: the ADMIN deactivates it, which takes
 * it out of the catalog and out of new orders, and may activate it again later.
 */
public enum ProductStatus {
    ACTIVE,
    INACTIVE
}
