package com.brotherselectronics.orderregistration.ordering.repositories;

import com.brotherselectronics.orderregistration.ordering.domain.entities.OrderIdempotencyKey;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/** Idempotency keys of POST /orders; the conditional writes come from {@link OrderIdempotencyKeyRepositoryCustom}. */
@Repository
public interface OrderIdempotencyKeyRepository
        extends MongoRepository<OrderIdempotencyKey, String>, OrderIdempotencyKeyRepositoryCustom {

    Optional<OrderIdempotencyKey> findByCustomerIdAndKey(String customerId, String key);

    /** The key that chose this order id, if it has not expired. */
    Optional<OrderIdempotencyKey> findByOrderId(String orderId);
}
