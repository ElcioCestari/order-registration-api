package com.brotherselectronics.orderregistration.ordering.dtos;


import com.brotherselectronics.orderregistration.ordering.constraints.ActiveProduct;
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
    @ActiveProduct
    private String productId;

    @NotNull
    @Min(value = 1)
    private int quantity;
}