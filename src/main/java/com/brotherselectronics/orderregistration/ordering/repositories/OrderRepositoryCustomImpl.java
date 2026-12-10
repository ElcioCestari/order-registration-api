package com.brotherselectronics.orderregistration.ordering.repositories;

import com.brotherselectronics.orderregistration.ordering.domain.entities.Order;
import com.brotherselectronics.orderregistration.ordering.domain.entities.Order.Fields;
import com.brotherselectronics.orderregistration.ordering.domain.entities.OrderStatus;
import com.brotherselectronics.orderregistration.shared.domain.entities.BaseEntityImp;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.data.support.PageableExecutionUtils;

/**
 * Optional filters combine freely (none, either, both), which would take one derived method per combination;
 * here each filter is added only when given. Status changes are conditional updates, so of two callers moving
 * the same order only one succeeds.
 */
@RequiredArgsConstructor
class OrderRepositoryCustomImpl implements OrderRepositoryCustom {

    private final MongoTemplate mongoTemplate;

    @Override
    public Page<Order> findAll(OrderStatus status, String customerId, Pageable pageable) {
        Criteria criteria = new Criteria();
        if (status != null) {
            criteria.and(Fields.status).is(status);
        }
        if (customerId != null) {
            criteria.and(Fields.customerId).is(customerId);
        }
        Query query = Query.query(criteria).with(pageable);
        return PageableExecutionUtils.getPage(mongoTemplate.find(query, Order.class), pageable,
                () -> mongoTemplate.count(Query.of(query).limit(-1).skip(-1), Order.class));
    }

    @Override
    public boolean transition(String id, OrderStatus from, OrderStatus to) {
        return mongoTemplate.updateFirst(
                Query.query(Criteria.where(BaseEntityImp.Fields.id).is(id).and(Fields.status).is(from)),
                Update.update(Fields.status, to),
                Order.class).getModifiedCount() == 1;
    }
}
