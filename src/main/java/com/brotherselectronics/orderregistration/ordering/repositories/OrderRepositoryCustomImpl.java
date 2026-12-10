package com.brotherselectronics.orderregistration.ordering.repositories;

import com.brotherselectronics.orderregistration.ordering.domain.entities.Order;
import com.brotherselectronics.orderregistration.ordering.domain.entities.Order.Fields;
import com.brotherselectronics.orderregistration.ordering.domain.entities.OrderStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.support.PageableExecutionUtils;

/**
 * Optional filters combine freely (none, either, both), which would take one derived method per combination;
 * here each filter is added only when given.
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
}
