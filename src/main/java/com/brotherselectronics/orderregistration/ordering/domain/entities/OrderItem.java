package com.brotherselectronics.orderregistration.ordering.domain.entities;

import java.math.BigDecimal;

/**
 * One product of an order, copied from the catalog when the order was placed (snapshot): later changes to the
 * product's name or price never reach it.
 */
public record OrderItem(String productId, String productName, BigDecimal unitPrice, int quantity,
                        BigDecimal subtotal) {

    public static OrderItem of(String productId, String productName, BigDecimal unitPrice, int quantity) {
        return new OrderItem(productId, productName, unitPrice, quantity,
                unitPrice.multiply(BigDecimal.valueOf(quantity)));
    }
}
