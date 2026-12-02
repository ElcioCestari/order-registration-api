package com.brotherselectronics.orderregistration.inventory.services;

import com.brotherselectronics.orderregistration.catalog.ProductCatalog;
import com.brotherselectronics.orderregistration.inventory.domain.entities.InventoryItem;
import com.brotherselectronics.orderregistration.inventory.dtos.InventoryResponseDTO;
import com.brotherselectronics.orderregistration.shared.exceptions.ConflictException;
import com.brotherselectronics.orderregistration.shared.exceptions.NotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.AggregationUpdate;
import org.springframework.data.mongodb.core.aggregation.ArithmeticOperators;
import org.springframework.data.mongodb.core.aggregation.ConditionalOperators;
import org.springframework.data.mongodb.core.aggregation.SetOperation;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

import static org.springframework.data.mongodb.core.query.Criteria.where;
import static org.springframework.data.mongodb.core.query.Query.query;

/**
 * Reads and adjusts the stock of a product. Every write is ONE conditional update on ONE document, which MongoDB
 * applies atomically: no read-then-write window where a concurrent reservation could be lost.
 */
@Service
@RequiredArgsConstructor
public class InventoryService {

    private final MongoTemplate mongoTemplate;
    private final ProductCatalog productCatalog;

    public InventoryResponseDTO findByProductId(String productId) {
        requireProduct(productId);
        InventoryItem item = Optional.ofNullable(mongoTemplate.findById(productId, InventoryItem.class))
                .orElseGet(() -> InventoryItem.empty(productId));
        return InventoryResponseDTO.from(item);
    }

    /**
     * Sets the physical quantity, creating the document on the first call (upsert).
     *
     * <p>The filter only matches when the new quantity still covers what is reserved. When it does not match,
     * the upsert tries to insert a second document with the same product id, which the unique {@code _id}
     * refuses: that duplicate key is how "below the reserved quantity" shows up, and it becomes a 409.
     */
    public InventoryResponseDTO setPhysical(String productId, int physical) {
        requireProduct(productId);
        Query query = query(where("_id").is(productId).and("reserved").lte(physical));
        AggregationUpdate update = AggregationUpdate.from(List.of(
                // stage 1: the new physical; a new document starts with nothing reserved
                SetOperation.builder().set("physical").toValue(physical)
                        .and().set("reserved").toValue(ConditionalOperators.ifNull("reserved").then(0)),
                // stage 2: sees the values stage 1 wrote, so available always matches them
                SetOperation.set("available").toValue(ArithmeticOperators.Subtract.valueOf("physical")
                        .subtract("reserved"))));
        try {
            InventoryItem item = mongoTemplate.findAndModify(query, update,
                    FindAndModifyOptions.options().upsert(true).returnNew(true), InventoryItem.class);
            return InventoryResponseDTO.from(item);
        } catch (DuplicateKeyException e) {
            throw new ConflictException("Physical quantity %d is below the %s units reserved for orders"
                    .formatted(physical, reservedOf(productId)));
        }
    }

    private String reservedOf(String productId) {
        InventoryItem item = mongoTemplate.findById(productId, InventoryItem.class);
        return item == null ? "?" : String.valueOf(item.getReserved());
    }

    private void requireProduct(String productId) {
        if (!productCatalog.exists(productId)) {
            throw new NotFoundException("Product not found with id: " + productId);
        }
    }
}
