package com.brotherselectronics.orderregistration.inventory.repositories;

import com.brotherselectronics.orderregistration.inventory.domain.entities.InventoryItem;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.AggregationUpdate;
import org.springframework.data.mongodb.core.aggregation.ArithmeticOperators;
import org.springframework.data.mongodb.core.aggregation.ConditionalOperators;
import org.springframework.data.mongodb.core.aggregation.SetOperation;
import org.springframework.data.mongodb.core.query.Query;

import java.util.List;
import java.util.Optional;

import static org.springframework.data.mongodb.core.query.Criteria.where;
import static org.springframework.data.mongodb.core.query.Query.query;

/**
 * The only place that talks to MongoDB through {@link MongoTemplate}: a findAndModify with upsert and an
 * update pipeline, which neither derived queries nor {@code @Query}/{@code @Update} can express.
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
        Query query = query(where("_id").is(productId).and("reserved").lte(physical));
        AggregationUpdate update = AggregationUpdate.from(List.of(
                // stage 1: the new physical; a new document starts with nothing reserved
                SetOperation.builder().set("physical").toValue(physical)
                        .and().set("reserved").toValue(ConditionalOperators.ifNull("reserved").then(0)),
                // stage 2: sees the values stage 1 wrote, so available always matches them
                SetOperation.set("available").toValue(ArithmeticOperators.Subtract.valueOf("physical")
                        .subtract("reserved"))));
        try {
            return Optional.ofNullable(mongoTemplate.findAndModify(query, update,
                    FindAndModifyOptions.options().upsert(true).returnNew(true), InventoryItem.class));
        } catch (DuplicateKeyException e) {
            return Optional.empty();
        }
    }
}
