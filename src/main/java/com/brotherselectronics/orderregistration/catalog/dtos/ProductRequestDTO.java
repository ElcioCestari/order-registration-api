package com.brotherselectronics.orderregistration.catalog.dtos;

import com.brotherselectronics.orderregistration.catalog.domain.entities.Category;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class ProductRequestDTO {

    @NotEmpty
    @Size(max = 120)
    private String name;

    @Size(max = 2000)
    private String description;

    /** Cost price. Optional; only the ADMIN informs it (D3). */
    @DecimalMin(value = "0")
    @DecimalMax(value = "9999.99")
    @Digits(integer = 4, fraction = 2)
    private BigDecimal unitPurchasePrice;

    /** Sale price: what a customer pays and what an order keeps as its snapshot (D3). */
    @NotNull
    @DecimalMin(value = "0", inclusive = false)
    @DecimalMax(value = "9999.99")
    @Digits(integer = 4, fraction = 2)
    private BigDecimal unitPurchaseSale;

    @NotNull
    private Category category;

    private LocalDateTime registrationTime;
}