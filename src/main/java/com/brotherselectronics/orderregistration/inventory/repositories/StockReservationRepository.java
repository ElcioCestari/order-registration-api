package com.brotherselectronics.orderregistration.inventory.repositories;

import com.brotherselectronics.orderregistration.inventory.domain.entities.ReservationStatus;
import com.brotherselectronics.orderregistration.inventory.domain.entities.StockReservation;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;

@Repository
public interface StockReservationRepository
        extends MongoRepository<StockReservation, String>, StockReservationRepositoryCustom {

    /** Reservations in a status whose expiry is before {@code expiresBefore} (served by status_expires). */
    List<StockReservation> findByStatusAndExpiresAtBefore(ReservationStatus status, Instant expiresBefore);

    List<StockReservation> findByStatus(ReservationStatus status);

    /** Reservations in a status created before {@code createdBefore}. */
    List<StockReservation> findByStatusAndCreatedAtBefore(ReservationStatus status, Instant createdBefore);
}
