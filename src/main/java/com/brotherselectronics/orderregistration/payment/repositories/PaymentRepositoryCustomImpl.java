package com.brotherselectronics.orderregistration.payment.repositories;

import com.brotherselectronics.orderregistration.payment.domain.entities.Payment;
import com.brotherselectronics.orderregistration.payment.domain.entities.Payment.Fields;
import com.brotherselectronics.orderregistration.payment.domain.entities.PaymentStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Update;

import java.time.Instant;

import static com.brotherselectronics.orderregistration.payment.domain.entities.PaymentStatus.PROCESSING;
import static org.springframework.data.mongodb.core.query.Criteria.where;
import static org.springframework.data.mongodb.core.query.Query.query;

@RequiredArgsConstructor
class PaymentRepositoryCustomImpl implements PaymentRepositoryCustom {

    private final MongoTemplate mongoTemplate;

    @Override
    public boolean insertIfAbsent(Payment payment) {
        try {
            mongoTemplate.insert(payment);
            return true;
        } catch (DuplicateKeyException e) {
            return false;
        }
    }

    @Override
    public boolean decide(String orderId, PaymentStatus status, Instant decidedAt) {
        return mongoTemplate.updateFirst(
                query(where(Fields.orderId).is(orderId).and(Fields.status).is(PROCESSING)),
                Update.update(Fields.status, status).set(Fields.decidedAt, decidedAt),
                Payment.class).getModifiedCount() == 1;
    }
}
