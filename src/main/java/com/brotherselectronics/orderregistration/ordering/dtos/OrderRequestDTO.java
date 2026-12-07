package com.brotherselectronics.orderregistration.ordering.dtos;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Everything a customer sends to place an order. Any other field (price, total, user, status) is ignored: the
 * server decides those.
 */
public record OrderRequestDTO(@NotNull @Size(min = 1, max = OrderLimits.MAX_ITEMS)
                              List<@NotNull @Valid OrderItemRequestDTO> items) {
}
