package com.brotherselectronics.orderregistration.catalog.dtos;

import com.brotherselectronics.orderregistration.catalog.domain.entities.Category;
import com.brotherselectronics.orderregistration.catalog.domain.entities.Stock;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * A product as the catalog shows it to every profile. It has no cost price ({@code unitPurchasePrice}): only
 * {@link ProductResponseDTO}, served under {@code /admin/products}, carries it (D3).
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class CatalogProductResponseDTO implements Serializable {

    private String id;
    private String name;
    private String description;
    private String unitPurchaseSale;
    private boolean haveInStock;
    private Category category;
    private Stock stock;
}
