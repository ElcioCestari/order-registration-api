package com.brotherselectronics.orderregistration.ordering.dtos;

import com.brotherselectronics.orderregistration.ordering.domain.entities.Order;
import com.brotherselectronics.orderregistration.ordering.domain.entities.OrderStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record OrderResponseDTO(String id, String customerId, OrderStatus status, List<OrderItemResponseDTO> items,
                               BigDecimal total, Instant createdAt) {

    public static OrderResponseDTO from(Order order) {
        return new OrderResponseDTO(order.getId(), order.getCustomerId(), order.getStatus(),
                order.getItems().stream().map(OrderItemResponseDTO::from).toList(),
                order.getTotal(), order.getCreatedAt());
    }
}
