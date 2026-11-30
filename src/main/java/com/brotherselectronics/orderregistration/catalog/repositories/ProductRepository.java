package com.brotherselectronics.orderregistration.catalog.repositories;

import com.brotherselectronics.orderregistration.catalog.domain.entities.Product;
import com.brotherselectronics.orderregistration.catalog.projection.PriceProductProjection;
import com.brotherselectronics.orderregistration.shared.repositories.BaseRepository;
import org.springframework.data.mongodb.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ProductRepository extends BaseRepository<Product, String> {

    @Override
    default Class<Product> getEntityClass() {
        return Product.class;
    }

    @Query("{}")
    List<PriceProductProjection> findPriceProduct();
}