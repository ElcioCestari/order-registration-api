package com.brotherselectronics.orderregistration.inventory.repositories;

import com.brotherselectronics.orderregistration.inventory.domain.entities.ReservationStatus;
import com.brotherselectronics.orderregistration.inventory.domain.entities.StockReservation;
import com.brotherselectronics.orderregistration.inventory.domain.entities.StockReservation.Fields;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Update;

import static com.brotherselectronics.orderregistration.inventory.domain.entities.ReservationStatus.FAILED;
import static com.brotherselectronics.orderregistration.inventory.domain.entities.ReservationStatus.RESERVING;
import static org.springframework.data.mongodb.core.query.Criteria.where;
import static org.springframework.data.mongodb.core.query.Query.query;

@RequiredArgsConstructor
class StockReservationRepositoryCustomImpl implements StockReservationRepositoryCustom {

    private final MongoTemplate mongoTemplate;

    @Override
    public boolean insertIfAbsent(StockReservation reservation) {
        try {
            mongoTemplate.insert(reservation);
            return true;
        } catch (DuplicateKeyException e) {
            return false;
        }
    }

    @Override
    public boolean transition(String orderId, ReservationStatus from, ReservationStatus to) {
        return mongoTemplate.updateFirst(
                query(where(Fields.orderId).is(orderId).and(Fields.status).is(from)),
                Update.update(Fields.status, to),
                StockReservation.class).getModifiedCount() == 1;
    }

    @Override
    public void markFailed(String orderId, String productId) {
        mongoTemplate.updateFirst(
                query(where(Fields.orderId).is(orderId).and(Fields.status).is(RESERVING)),
                Update.update(Fields.status, FAILED).set(Fields.failedProductId, productId),
                StockReservation.class);
    }

    @Override
    public boolean deleteIfStatus(String orderId, ReservationStatus status) {
        return mongoTemplate.remove(
                query(where(Fields.orderId).is(orderId).and(Fields.status).is(status)),
                StockReservation.class).getDeletedCount() == 1;
    }
}
