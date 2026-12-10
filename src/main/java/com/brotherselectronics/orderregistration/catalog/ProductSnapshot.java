package com.brotherselectronics.orderregistration.catalog;

import java.math.BigDecimal;

/** What an order copies from a product at the moment it is placed: later price or name changes don't reach it. */
public record ProductSnapshot(String productId, String name, BigDecimal unitPrice) {
}
