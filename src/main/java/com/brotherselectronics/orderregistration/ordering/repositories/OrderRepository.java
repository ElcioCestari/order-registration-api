package com.brotherselectronics.orderregistration.ordering.repositories;

import com.brotherselectronics.orderregistration.ordering.domain.entities.Order;
import com.brotherselectronics.orderregistration.ordering.domain.entities.OrderStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public interface OrderRepository extends MongoRepository<Order, String>, OrderRepositoryCustom {

    /** One customer's orders (served by the customer_newest_first index). */
    Page<Order> findByCustomerId(String customerId, Pageable pageable);

    /**
     * The order only if it belongs to the customer: ownership is part of the query, so another customer's order
     * is never loaded at all.
     */
    Optional<Order> findByIdAndCustomerId(String id, String customerId);

    /** Orders in a status placed before {@code createdBefore}, oldest first (served by status_oldest_first). */
    List<Order> findByStatusAndCreatedAtBeforeOrderByCreatedAtAsc(OrderStatus status, Instant createdBefore);
}
