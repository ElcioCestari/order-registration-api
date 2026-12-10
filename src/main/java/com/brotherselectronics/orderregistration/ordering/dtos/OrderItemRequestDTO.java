package com.brotherselectronics.orderregistration.ordering.dtos;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

/** A product and how many units; name and price come from the catalog, never from the request. */
public record OrderItemRequestDTO(@NotBlank String productId, @Min(1) @Max(OrderLimits.MAX_QUANTITY) int quantity) {
}
