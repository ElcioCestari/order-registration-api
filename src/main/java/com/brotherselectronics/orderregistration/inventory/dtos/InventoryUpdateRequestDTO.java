package com.brotherselectronics.orderregistration.inventory.dtos;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** Sets the physical quantity counted on the shelf; reserved and available follow from it. */
public record InventoryUpdateRequestDTO(@NotNull @Min(0) @Max(1_000_000) Integer physical) {
}
