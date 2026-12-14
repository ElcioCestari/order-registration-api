package com.brotherselectronics.orderregistration.catalog.repositories;

import com.brotherselectronics.orderregistration.catalog.domain.entities.Product;
import com.brotherselectronics.orderregistration.catalog.domain.entities.ProductStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface ProductRepositoryCustom {

    /**
     * A page of products in the order a person expects: prices by value and names by the Portuguese alphabet.
     *
     * @param status only products with it; {@code null} means all of them
     */
    Page<Product> findPage(ProductStatus status, Pageable pageable);
}
