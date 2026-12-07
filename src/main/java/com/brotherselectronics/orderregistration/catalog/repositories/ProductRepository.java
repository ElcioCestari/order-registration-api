package com.brotherselectronics.orderregistration.catalog.repositories;

import com.brotherselectronics.orderregistration.catalog.domain.entities.Product;
import com.brotherselectronics.orderregistration.catalog.domain.entities.ProductStatus;
import com.brotherselectronics.orderregistration.catalog.projection.PriceProductProjection;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface ProductRepository extends MongoRepository<Product, String> {

    Page<Product> findAllByStatus(ProductStatus status, Pageable pageable);

    List<Product> findAllByStatus(ProductStatus status);

    Optional<Product> findByIdAndStatus(String id, ProductStatus status);

    boolean existsByIdAndStatus(String id, ProductStatus status);

    List<Product> findAllByIdInAndStatus(Collection<String> ids, ProductStatus status);

    @Query("{}")
    List<PriceProductProjection> findPriceProduct();
}