package com.brotherselectronics.orderregistration.inventory.repositories;

import com.brotherselectronics.orderregistration.inventory.domain.entities.InventoryItem;
import com.brotherselectronics.orderregistration.inventory.domain.entities.InventoryItem.Fields;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.AggregationUpdate;
import org.springframework.data.mongodb.core.aggregation.ArithmeticOperators;
import org.springframework.data.mongodb.core.aggregation.ConditionalOperators;
import org.springframework.data.mongodb.core.aggregation.SetOperation;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;

import java.util.List;
import java.util.Optional;

import static org.springframework.data.mongodb.core.query.Criteria.where;
import static org.springframework.data.mongodb.core.query.Query.query;

/**
 * The atomic conditional writes on a stock document, through {@link MongoTemplate}: they need filters on the
 * current quantities, upserts and update pipelines, which derived queries cannot express.
 * Spring Data finds this class by its name (fragment interface + {@code Impl}) and merges it into
 * {@link InventoryRepository}.
 */
@RequiredArgsConstructor
class InventoryRepositoryCustomImpl implements InventoryRepositoryCustom {

    private final MongoTemplate mongoTemplate;

    /**
     * ONE conditional update on ONE document, which MongoDB applies atomically: no read-then-write window where
     * a concurrent reservation could be lost.
     *
     * <p>The filter only matches when the new quantity still covers what is reserved. When it does not match, the
     * upsert tries to insert a second document with the same product id, which the unique {@code _id} refuses:
     * that duplicate key is how "below the reserved quantity" shows up.
     */
    @Override
    public Optional<InventoryItem> setPhysical(String productId, int physical) {
        Query query = query(where(Fields.productId).is(productId).and(Fields.reserved).lte(physical));
        AggregationUpdate update = AggregationUpdate.from(List.of(
                // stage 1: the new physical; a new document starts with nothing reserved
                SetOperation.builder().set(Fields.physical).toValue(physical)
                        .and().set(Fields.reserved).toValue(ConditionalOperators.ifNull(Fields.reserved).then(0)),
                // stage 2: sees the values stage 1 wrote, so available always matches them
                SetOperation.set(Fields.available).toValue(ArithmeticOperators.Subtract.valueOf(Fields.physical)
                        .subtract(Fields.reserved))));
        try {
            return Optional.ofNullable(mongoTemplate.findAndModify(query, update,
                    FindAndModifyOptions.options().upsert(true).returnNew(true), InventoryItem.class));
        } catch (DuplicateKeyException e) {
            return Optional.empty();
        }
    }

    @Override
    public boolean reserve(String productId, int quantity) {
        return mongoTemplate.updateFirst(
                query(where(Fields.productId).is(productId).and(Fields.available).gte(quantity)),
                new Update().inc(Fields.available, -quantity).inc(Fields.reserved, quantity),
                InventoryItem.class).getModifiedCount() == 1;
    }

    @Override
    public void unreserve(String productId, int quantity) {
        // the filter keeps reserved from going negative if a bug ever gave back more than was held
        mongoTemplate.updateFirst(
                query(where(Fields.productId).is(productId).and(Fields.reserved).gte(quantity)),
                new Update().inc(Fields.reserved, -quantity).inc(Fields.available, quantity),
                InventoryItem.class);
    }

    @Override
    public void consume(String productId, int quantity) {
        mongoTemplate.updateFirst(
                query(where(Fields.productId).is(productId).and(Fields.reserved).gte(quantity)),
                new Update().inc(Fields.reserved, -quantity).inc(Fields.physical, -quantity),
                InventoryItem.class);
    }
}
