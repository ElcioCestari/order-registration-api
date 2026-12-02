package com.brotherselectronics.orderregistration.catalog.services;

import com.brotherselectronics.orderregistration.catalog.ProductCatalog;
import com.brotherselectronics.orderregistration.catalog.repositories.ProductRepository;
import org.springframework.stereotype.Service;

import static com.brotherselectronics.orderregistration.catalog.domain.entities.ProductStatus.ACTIVE;

@Service
public class ProductCatalogService implements ProductCatalog {

    private final ProductRepository productRepository;

    public ProductCatalogService(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    @Override
    public boolean exists(String productId) {
        return this.productRepository.existsById(productId);
    }

    @Override
    public boolean isActive(String productId) {
        return this.productRepository.existsByIdAndStatus(productId, ACTIVE);
    }
}
