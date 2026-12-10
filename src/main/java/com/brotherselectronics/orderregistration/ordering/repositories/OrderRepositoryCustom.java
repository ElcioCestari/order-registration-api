package com.brotherselectronics.orderregistration.ordering.repositories;

import com.brotherselectronics.orderregistration.ordering.domain.entities.Order;
import com.brotherselectronics.orderregistration.ordering.domain.entities.OrderStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/** Queries with optional filters; implemented by {@link OrderRepositoryCustomImpl}. */
public interface OrderRepositoryCustom {

    /** Every order matching the filters that are not null; both null means every order. */
    Page<Order> findAll(OrderStatus status, String customerId, Pageable pageable);
}
