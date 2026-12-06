package com.brotherselectronics.orderregistration.inventory.repositories;

import com.brotherselectronics.orderregistration.inventory.domain.entities.InventoryItem;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

/**
 * Stock documents. Simple reads come from {@link MongoRepository}; the atomic conditional writes, which derived
 * queries cannot express, come from {@link InventoryRepositoryCustom}.
 */
@Repository
public interface InventoryRepository extends MongoRepository<InventoryItem, String>, InventoryRepositoryCustom {
}
