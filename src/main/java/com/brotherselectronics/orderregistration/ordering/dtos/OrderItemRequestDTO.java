package com.brotherselectronics.orderregistration.ordering.dtos;


import com.brotherselectronics.orderregistration.ordering.constraints.ExistingProduct;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class OrderItemRequestDTO {

    @NotEmpty
    @ExistingProduct
    private String productId;

    @NotNull
    @Min(value = 1)
    private int quantity;
}