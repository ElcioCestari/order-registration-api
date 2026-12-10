package com.brotherselectronics.orderregistration.payment.repositories;

import com.brotherselectronics.orderregistration.payment.domain.entities.Payment;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/** Payment documents; the conditional writes come from {@link PaymentRepositoryCustom}. */
@Repository
public interface PaymentRepository extends MongoRepository<Payment, String>, PaymentRepositoryCustom {

    /**
     * The payment only if its order belongs to the customer: ownership is part of the query, so another
     * customer's payment is never loaded at all.
     */
    Optional<Payment> findByOrderIdAndCustomerId(String orderId, String customerId);
}
