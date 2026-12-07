package com.brotherselectronics.orderregistration.inventory.repositories;

import com.brotherselectronics.orderregistration.inventory.domain.entities.StockReservation;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

/** Reservation documents; the conditional writes come from {@link StockReservationRepositoryCustom}. */
@Repository
public interface StockReservationRepository
        extends MongoRepository<StockReservation, String>, StockReservationRepositoryCustom {
}
