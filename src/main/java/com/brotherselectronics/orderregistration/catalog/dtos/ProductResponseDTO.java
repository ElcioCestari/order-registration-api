package com.brotherselectronics.orderregistration.catalog.dtos;

import com.brotherselectronics.orderregistration.catalog.domain.entities.Category;
import com.brotherselectronics.orderregistration.catalog.domain.entities.ProductStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class ProductResponseDTO implements Serializable {

    private String id;
    private String name;
    private String description;
    private String unitPurchasePrice;
    private String unitPurchaseSale;
    private Category category;
    private ProductStatus status;
}