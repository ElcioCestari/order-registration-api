package com.brotherselectronics.orderregistration.catalog.services;

import com.brotherselectronics.orderregistration.catalog.ProductCatalog;
import com.brotherselectronics.orderregistration.catalog.ProductSnapshot;
import com.brotherselectronics.orderregistration.catalog.repositories.ProductRepository;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.List;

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

    @Override
    public List<ProductSnapshot> findActive(Collection<String> productIds) {
        return productRepository.findAllByIdInAndStatus(productIds, ACTIVE).stream()
                .map(product -> new ProductSnapshot(product.getId(), product.getName(), product.getUnitPurchaseSale()))
                .toList();
    }
}
