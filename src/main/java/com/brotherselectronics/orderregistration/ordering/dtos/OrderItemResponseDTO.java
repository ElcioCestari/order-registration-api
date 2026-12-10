package com.brotherselectronics.orderregistration.ordering.dtos;

import com.brotherselectronics.orderregistration.ordering.domain.entities.OrderItem;

import java.math.BigDecimal;

public record OrderItemResponseDTO(String productId, String productName, BigDecimal unitPrice, int quantity,
                                   BigDecimal subtotal) {

    public static OrderItemResponseDTO from(OrderItem item) {
        return new OrderItemResponseDTO(item.productId(), item.productName(), item.unitPrice(), item.quantity(),
                item.subtotal());
    }
}
