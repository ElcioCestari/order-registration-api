package com.brotherselectronics.orderregistration.catalog.domain.entities;

import com.brotherselectronics.orderregistration.shared.domain.entities.BaseEntityImp;
import lombok.*;
import org.springframework.data.mongodb.core.mapping.Document;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Document("Products")
@Builder
@EqualsAndHashCode(callSuper = true)
public class Product extends BaseEntityImp {

    @NotBlank
    private String name;

    private String description;

    /** Cost price. Optional; only the ADMIN informs it (D3). */
    @DecimalMin(value = "0")
    @DecimalMax(value = "9999.99")
    private BigDecimal unitPurchasePrice;

    /** Sale price: what a customer pays and what an order keeps as its snapshot (D3). */
    @NotNull
    @DecimalMin(value = "0", inclusive = false)
    @DecimalMax(value = "9999.99")
    private BigDecimal unitPurchaseSale;

    @NotNull
    private boolean haveInStock;

    @NotNull
    private Category category;

    @NotNull
    private Stock stock;

    /** A new product is for sale; only activate/deactivate change it, never a PUT or PATCH. */
    @NotNull
    @Builder.Default
    private ProductStatus status = ProductStatus.ACTIVE;

    public void activate() {
        this.status = ProductStatus.ACTIVE;
    }

    public void deactivate() {
        this.status = ProductStatus.INACTIVE;
    }
}