package com.brotherselectronics.orderregistration.ordering.repositories;

import com.brotherselectronics.orderregistration.ordering.domain.entities.OrderIdempotencyKey;
import com.brotherselectronics.orderregistration.ordering.domain.entities.OrderIdempotencyKey.Fields;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Update;

import java.time.Instant;

import static com.brotherselectronics.orderregistration.ordering.domain.entities.OrderIdempotencyKey.Status.COMPLETED;
import static com.brotherselectronics.orderregistration.ordering.domain.entities.OrderIdempotencyKey.Status.IN_PROGRESS;
import static org.springframework.data.mongodb.core.query.Criteria.where;
import static org.springframework.data.mongodb.core.query.Query.query;

@RequiredArgsConstructor
class OrderIdempotencyKeyRepositoryCustomImpl implements OrderIdempotencyKeyRepositoryCustom {

    private final MongoTemplate mongoTemplate;

    @Override
    public boolean insertIfAbsent(OrderIdempotencyKey key) {
        try {
            mongoTemplate.insert(key);
            return true;
        } catch (DuplicateKeyException e) {
            return false;
        }
    }

    @Override
    public boolean takeOver(String id, Instant staleBefore, Instant now) {
        return mongoTemplate.updateFirst(
                query(where(Fields.id).is(id).and(Fields.status).is(IN_PROGRESS).and(Fields.lockedAt).lt(staleBefore)),
                Update.update(Fields.lockedAt, now),
                OrderIdempotencyKey.class).getModifiedCount() == 1;
    }

    @Override
    public void complete(String id) {
        mongoTemplate.updateFirst(
                query(where(Fields.id).is(id).and(Fields.status).is(IN_PROGRESS)),
                Update.update(Fields.status, COMPLETED),
                OrderIdempotencyKey.class);
    }
}
